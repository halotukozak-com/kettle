@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.emitter

import dev.kettle.emitter.asm.APIVersion
import dev.kettle.emitter.asm.AccessFlag
import dev.kettle.emitter.asm.ClassFileVersion
import dev.kettle.emitter.asm.ClassReader
import dev.kettle.emitter.asm.ClassVisitor
import dev.kettle.emitter.asm.ClassWriter
import dev.kettle.emitter.asm.MethodVisitor
import dev.kettle.emitter.asm.Opcode
import dev.kettle.emitter.asm.ParsingOptions.Companion.SKIP_CODE
import dev.kettle.emitter.asm.ParsingOptions.Companion.SKIP_DEBUG
import dev.kettle.emitter.asm.ParsingOptions.Companion.SKIP_FRAMES
import dev.kettle.emitter.classfile.BackingResult
import dev.kettle.emitter.classfile.CompanionFieldRuntimeBacking
import dev.kettle.emitter.classfile.CompanionFieldRuntimeBacking.emitBody
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test


/**
 * Proves [CompanionFieldRuntimeBacking]: a `@JvmField`-hoisted Kotlin companion constant's
 * real runtime backing is `GETSTATIC <outer>.<field> <descriptor>`, emitted ONLY after the real host class
 * bytes confirm that field genuinely exists as an `ACC_STATIC` field with the exact expected name and
 * descriptor -- never bytecode that lies. Mirrors [OperatorAliasRuntimeBackingTest]'s own hand-built-host
 * idiom; no `companionFixture` jar dependency, since `kettle-tasty-emitter` has no fixture wiring.
 */
class CompanionFieldRuntimeBackingTest {
    private val signalInternalName = "kettle/companion/Signal"
    private val signalDescriptor = "L$signalInternalName;"

    private val forwarder = RuntimeBackingSpec.FieldForwarder(
        name = NES("READY"),
        descriptor = NES("()Lkettle/companion/Signal;"),
        fieldOwnerInternalName = NES(signalInternalName),
        fieldName = NES("READY"),
    )

    /** `kettle/companion/Signal`: declares one field, shape controlled by the arguments below. */
    private fun signalHostBytes(
        fieldName: String = "READY",
        fieldDescriptor: String = signalDescriptor,
        isStatic: Boolean = true,
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.SUPER,
            NES(signalInternalName),
            superName = NES("java/lang/Object"),
        )
        val access = AccessFlag.PUBLIC or AccessFlag.FINAL or (if (isStatic) AccessFlag.STATIC else AccessFlag(0))
        visitField(access, NES(fieldName), NES(fieldDescriptor))
        visitEnd()
        toByteArray()
    }

    /** Records the exact instruction stream [CompanionFieldRuntimeBacking.emitBody] writes, as printable strings. */
    private class Recorder : MethodVisitor(APIVersion.ASM9) {
        val insns = mutableListOf<String>()

        override fun visitFieldInsn(
            opcode: Opcode,
            owner: NonEmptyString,
            name: NonEmptyString,
            descriptor: NonEmptyString,
        ) {
            insns += "${opcodeName(opcode)} $owner.$name $descriptor"
        }

        override fun visitInsn(opcode: Opcode) {
            insns += opcodeName(opcode)
        }

        companion {
            private fun opcodeName(op: Opcode): String = when (op) {
                Opcode.GETSTATIC -> "GETSTATIC"
                Opcode.ARETURN -> "ARETURN"
                Opcode.IRETURN -> "IRETURN"
                else -> "OP_$op"
            }
        }
    }

    /** True when [classBytes] declares a method named [name] with exactly [descriptor], read without code. */
    private fun declaresMethod(
        classBytes: ByteArray,
        name: String,
        descriptor: String,
    ): Boolean {
        var found = false
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    mName: NonEmptyString,
                    mDescriptor: NonEmptyString,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    if (mName.toString() == name && mDescriptor.toString() == descriptor) found = true
                    return null
                }
            },
            SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES,
        )
        return found
    }

    // ---- verify(): every distinct skip reason ----

    @Test
    fun `verify accepts a genuinely-declared public static field with the exact name and descriptor`() {
        assertNull(CompanionFieldRuntimeBacking.verify(forwarder, signalHostBytes()))
    }

    @Test
    fun `verify reports a field that genuinely does not exist on the host`() {
        val reason = CompanionFieldRuntimeBacking.verify(forwarder, signalHostBytes(fieldName = "DONE"))
        assertNotNull(reason)
        reason.shouldNotBeNull() shouldContain "READY"
        reason shouldContain signalInternalName
    }

    @Test
    fun `verify reports a descriptor mismatch -- never emit bytecode that lies`() {
        val reason = CompanionFieldRuntimeBacking.verify(
            forwarder,
            signalHostBytes(fieldDescriptor = "Ljava/lang/String;"),
        )
        assertNotNull(reason)
        reason.shouldNotBeNull() shouldContain "READY"
    }

    @Test
    fun `verify reports a field that exists with the right name and descriptor but is not ACC_STATIC`() {
        val reason = CompanionFieldRuntimeBacking.verify(forwarder, signalHostBytes(isStatic = false))
        assertNotNull(reason)
        reason.shouldNotBeNull() shouldContain "READY"
    }

    @Test
    fun `verify reports a null host class file`() {
        val reason = CompanionFieldRuntimeBacking.verify(forwarder, null)
        assertNotNull(reason)
        reason.shouldNotBeNull() shouldContain "no compiled class file"
    }

    // ---- emitBody(): the exact opcode sequence ----

    @Test
    fun `emitBody emits exactly GETSTATIC owner-field-descriptor then ARETURN`() {
        val recorder = Recorder()
        recorder.emitBody(forwarder)
        assertEquals(
            listOf(
                "GETSTATIC $signalInternalName.READY $signalDescriptor",
                "ARETURN",
            ),
            recorder.insns,
        )
    }

    // ---- End-to-end through ModuleFacadeRuntimeBacking.apply ----

    @Test
    fun `ModuleFacadeRuntimeBacking really emits a field-backed forwarder with no skips`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = NES(signalInternalName),
            moduleInternalName = NES($$"kettle/companion/Signal$Companion$"),
            simpleName = NES("Signal"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                fieldForwarders = [forwarder],
            ),
        )
        val hostBytes = signalHostBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == NES(signalInternalName)) {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        result.value.skippedMembers.shouldBeEmpty()
        withClue("module class did not declare READY()Lkettle/companion/Signal;") {
            declaresMethod(result.value.moduleBytes, "READY", "()Lkettle/companion/Signal;").shouldBeTrue()
        }
    }
}
