@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_CODE
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_DEBUG
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_FRAMES
import halotukozak.kettle.emitter.classfile.BackingResult
import halotukozak.kettle.emitter.classfile.CompanionFieldRuntimeBacking
import halotukozak.kettle.emitter.classfile.CompanionFieldRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.parse
import halotukozak.kettle.emitter.classfile.render
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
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
        descriptor = Descriptor("()Lkettle/companion/Signal;"),
        fieldOwnerInternalName = JvmInternalName(signalInternalName),
        fieldName = NES("READY"),
    )

    /** `kettle/companion/Signal`: declares one field, shape controlled by the arguments below. */
    private fun signalHostBytes(
        fieldName: String = "READY",
        fieldDescriptor: String = signalDescriptor,
        isStatic: Boolean = true,
        isFinal: Boolean = true,
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.SUPER,
            JvmInternalName(signalInternalName),
            superName = JvmInternalName("java/lang/Object"),
        )
        val access = AccessFlag.PUBLIC or
            (if (isFinal) AccessFlag.FINAL else AccessFlag(0)) or
            (if (isStatic) AccessFlag.STATIC else AccessFlag(0))
        visitField(access, NES(fieldName), Descriptor(fieldDescriptor))
        visitEnd()
        toByteArray()
    }

    /** Records the exact instruction stream [CompanionFieldRuntimeBacking.emitBody] writes, as printable strings. */
    private class Recorder : MethodVisitor(APIVersion.ASM9) {
        val insns = mutableListOf<String>()

        override fun visitFieldInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
        ) {
            insns += "${opcodeName(opcode)} $owner.$name $descriptor"
        }

        override fun visitInsn(opcode: Opcode) {
            insns += opcodeName(opcode)
        }

        override fun visitVarInsn(opcode: Opcode, varIndex: Int) {
            insns += "${opcodeName(opcode)} $varIndex"
        }

        companion {
            private fun opcodeName(op: Opcode): String = when (op) {
                Opcode.GETSTATIC -> "GETSTATIC"
                Opcode.PUTSTATIC -> "PUTSTATIC"
                Opcode.ILOAD -> "ILOAD"
                Opcode.RETURN -> "RETURN"
                Opcode.ARETURN -> "ARETURN"
                Opcode.IRETURN -> "IRETURN"
                else -> "OP_$op"
            }
        }
    }

    /** True when [classBytes] declares a method named [methodName] with exactly [methodDescriptor], read without code. */
    private fun declaresMethod(
        classBytes: ByteArray,
        methodName: String,
        methodDescriptor: String,
    ): Boolean {
        var found = false
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    if (name.toString() == methodName && descriptor.toString() == methodDescriptor) found = true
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
        CompanionFieldRuntimeBacking.verify(forwarder, signalHostBytes()).shouldBeNull()
    }

    @Test
    fun `verify reports a field that genuinely does not exist on the host`() {
        val reason = CompanionFieldRuntimeBacking.verify(forwarder, signalHostBytes(fieldName = "DONE"))
        reason.shouldNotBeNull() shouldContain "READY"
        reason shouldContain signalInternalName
    }

    @Test
    fun `verify reports a descriptor mismatch -- never emit bytecode that lies`() {
        val reason = CompanionFieldRuntimeBacking.verify(
            forwarder,
            signalHostBytes(fieldDescriptor = "Ljava/lang/String;"),
        )
        reason.shouldNotBeNull() shouldContain "READY"
    }

    @Test
    fun `an unsigned accessor is verified against the primitive field and boxed on read`() {
        val unsigned = forwarder.copy(descriptor = Descriptor("()Lkotlin/UInt;"))
        unsigned.fieldDescriptor shouldEqual Descriptor("I")
        CompanionFieldRuntimeBacking.verify(unsigned, signalHostBytes(fieldDescriptor = "I")).shouldBeNull()
        CompanionFieldRuntimeBacking.verify(unsigned, signalHostBytes()).shouldNotBeNull()
    }

    @Test
    fun `verify reports a field that exists with the right name and descriptor but is not ACC_STATIC`() {
        val reason = CompanionFieldRuntimeBacking.verify(forwarder, signalHostBytes(isStatic = false))
        reason.shouldNotBeNull() shouldContain "READY"
    }

    @Test
    fun `verify reports a null host class file`() {
        val reason = CompanionFieldRuntimeBacking.verify(forwarder, null)
        reason.shouldNotBeNull() shouldContain "no compiled class file"
    }

    // ---- emitBody(): the exact opcode sequence ----

    @Test
    fun `emitBody emits exactly GETSTATIC owner-field-descriptor then ARETURN`() {
        val recorder = Recorder()
        recorder.emitBody(forwarder)
        recorder.insns shouldEqual
            listOf(
                "GETSTATIC $signalInternalName.READY $signalDescriptor",
                "ARETURN",
            )
    }

    // ---- End-to-end through ModuleFacadeRuntimeBacking.apply ----

    @Test
    fun `ModuleFacadeRuntimeBacking really emits a field-backed forwarder with no skips`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName(signalInternalName),
            moduleInternalName = JvmInternalName($$"kettle/companion/Signal$Companion$"),
            simpleName = NES("Signal"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                fieldForwarders = [forwarder],
            ),
        )
        val hostBytes = signalHostBytes()
        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName(signalInternalName)) {
                hostBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()
        declaresMethod(result.value.moduleBytes, "READY", "()Lkettle/companion/Signal;").shouldBeTrue()
    }

    private val setter = RuntimeBackingSpec.FieldForwarder(
        name = NES("level_\$eq"),
        descriptor = Descriptor("(I)V"),
        fieldOwnerInternalName = JvmInternalName(signalInternalName),
        fieldName = NES("level"),
        isSetter = true,
    )

    @Test
    fun `a setter's emitBody loads the argument, stores it with PUTSTATIC and returns void`() {
        val recorder = Recorder()
        recorder.emitBody(setter)
        recorder.insns shouldEqual listOf("ILOAD 1", "PUTSTATIC $signalInternalName.level I", "RETURN")
    }

    @Test
    fun `a setter's field is the parameter type, and verify accepts it on a matching static field`() {
        setter.fieldDescriptor shouldEqual Descriptor("I")
        CompanionFieldRuntimeBacking
            .verify(setter, signalHostBytes(fieldName = "level", fieldDescriptor = "I", isFinal = false))
            .shouldBeNull()
    }

    @Test
    fun `verify refuses a setter whose field is final`() {
        val reason = CompanionFieldRuntimeBacking.verify(
            setter,
            signalHostBytes(fieldName = "level", fieldDescriptor = "I", isFinal = true),
        )
        reason.shouldNotBeNull() shouldContain "level"
    }

    @Test
    fun `a setter forwarder round-trips through the sidecar`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName(signalInternalName),
            moduleInternalName = JvmInternalName(signalInternalName),
            simpleName = NES("Signal"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
                fieldForwarders = [forwarder, setter],
            ),
        )
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }
}
