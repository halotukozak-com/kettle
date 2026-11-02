package dev.kettle.emitter

import dev.kettle.emitter.classfile.BackingResult
import dev.kettle.emitter.classfile.CompanionFieldRuntimeBacking
import dev.kettle.emitter.classfile.CompanionFieldRuntimeBacking.emitBody
import dev.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.util.Name
import dev.kettle.util.ifOrNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

/**
 * Proves [CompanionFieldRuntimeBacking] (COMPANION-01): a `@JvmField`-hoisted Kotlin companion constant's
 * real runtime backing is `GETSTATIC <outer>.<field> <descriptor>`, emitted ONLY after the real host class
 * bytes confirm that field genuinely exists as an `ACC_STATIC` field with the exact expected name and
 * descriptor -- never bytecode that lies. Mirrors [OperatorAliasRuntimeBackingTest]'s own hand-built-host
 * idiom; no `companionFixture` jar dependency, since `kettle-tasty-emitter` has no fixture wiring.
 */
class CompanionFieldRuntimeBackingTest {
    private val signalInternalName = "kettle/companion/Signal"
    private val signalDescriptor = "L$signalInternalName;"

    private val forwarder = RuntimeBackingSpec.FieldForwarder(
        name = "READY",
        descriptor = "()Lkettle/companion/Signal;",
        fieldOwnerInternalName = signalInternalName,
        fieldName = "READY",
    )

    /** `kettle/companion/Signal`: declares one field, shape controlled by the arguments below. */
    private fun signalHostBytes(
        fieldName: String = "READY",
        fieldDescriptor: String = signalDescriptor,
        isStatic: Boolean = true,
    ): ByteArray {
        return with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                Opcodes.V1_8,
                Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
                signalInternalName,
                null,
                "java/lang/Object",
                null,
            )
            val access = Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or (if (isStatic) Opcodes.ACC_STATIC else 0)
            visitField(access, fieldName, fieldDescriptor, null, null)
            visitEnd()
            toByteArray()
        }
    }

    /** Records the exact instruction stream [CompanionFieldRuntimeBacking.emitBody] writes, as printable strings. */
    private class Recorder : MethodVisitor(Opcodes.ASM9) {
        val insns = mutableListOf<String>()

        override fun visitFieldInsn(
            opcode: Int,
            owner: String,
            name: String,
            descriptor: String,
        ) {
            insns += "${opcodeName(opcode)} $owner.$name $descriptor"
        }

        override fun visitInsn(opcode: Int) {
            insns += opcodeName(opcode)
        }

        companion object {
            private fun opcodeName(op: Int): String = when (op) {
                Opcodes.GETSTATIC -> "GETSTATIC"
                Opcodes.ARETURN -> "ARETURN"
                Opcodes.IRETURN -> "IRETURN"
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
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    mName: String,
                    mDescriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (mName == name && mDescriptor == descriptor) found = true
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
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
        assertTrue(reason!!.contains("READY"), "reason was: $reason")
        assertTrue(reason.contains(signalInternalName), "reason was: $reason")
    }

    @Test
    fun `verify reports a descriptor mismatch -- never emit bytecode that lies`() {
        val reason = CompanionFieldRuntimeBacking.verify(
            forwarder,
            signalHostBytes(fieldDescriptor = "Ljava/lang/String;"),
        )
        assertNotNull(reason)
        assertTrue(reason!!.contains("READY"), "reason was: $reason")
    }

    @Test
    fun `verify reports a field that exists with the right name and descriptor but is not ACC_STATIC`() {
        val reason = CompanionFieldRuntimeBacking.verify(forwarder, signalHostBytes(isStatic = false))
        assertNotNull(reason)
        assertTrue(reason!!.contains("READY"), "reason was: $reason")
    }

    @Test
    fun `verify reports a null host class file`() {
        val reason = CompanionFieldRuntimeBacking.verify(forwarder, null)
        assertNotNull(reason)
        assertTrue(reason!!.contains("no compiled class file"), "reason was: $reason")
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
            rootInternalName = Name(signalInternalName),
            moduleInternalName = Name($$"kettle/companion/Signal$Companion$"),
            simpleName = Name("Signal"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                fieldForwarders = [forwarder],
            ),
        )
        val hostBytes = signalHostBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == signalInternalName) {
                hostBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skippedMembers.isEmpty(), "unexpected skips: ${result.value.skippedMembers}")
        assertTrue(
            declaresMethod(result.value.moduleBytes, "READY", "()Lkettle/companion/Signal;"),
            "module class did not declare READY()Lkettle/companion/Signal;",
        )
    }
}
