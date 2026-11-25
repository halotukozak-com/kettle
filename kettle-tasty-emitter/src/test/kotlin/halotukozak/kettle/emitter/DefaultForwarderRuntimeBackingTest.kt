package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.classfile.BackingResult
import halotukozak.kettle.emitter.classfile.DefaultForwarderRuntimeBacking
import halotukozak.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.emitBody
import halotukozak.kettle.emitter.classfile.DefaultReceiverSource
import halotukozak.kettle.emitter.classfile.RootBytesWithSkips
import halotukozak.kettle.emitter.classfile.RuntimeBackingPass
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.render
import halotukozak.kettle.testkit.ClassFileFacts
import halotukozak.kettle.testkit.shouldHaveAccessFlag
import halotukozak.kettle.testkit.shouldNotHaveAccessFlag
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldNotExist
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * ASM-level proof for [DefaultForwarderRuntimeBacking.emitBody]: every dropped
 * parameter's dummy is interleaved at its ORIGINAL declaration position, driven by
 * [RuntimeBackingSpec.DefaultForwarder.mask] + the real `$default` descriptor, and local slots advance by
 * the real JVM argument size (a `long` occupies two).
 *
 * These tests assert on a concrete, printable instruction list (opcode + var-slot index), never on "it
 * worked". [TRAILING_DROP_INSTRUCTIONS] is the output for a strict trailing drop before the interleaved-drop
 * generalization: that generalization is provably a no-op for the strict-trailing-drop mechanism, so any
 * future change that breaks byte-identity for a trailing drop fails HERE first.
 */
class DefaultForwarderRuntimeBackingTest {
    /** Records the exact instruction stream [DefaultForwarderRuntimeBacking.emitBody] writes, as printable strings. */
    private class Recorder : MethodVisitor(APIVersion.ASM9) {
        val insns = mutableListOf<String>()

        override fun visitVarInsn(opcode: Opcode, varIndex: Int) {
            insns += "${opcodeName(opcode)} $varIndex"
        }

        override fun visitInsn(opcode: Opcode) {
            insns += opcodeName(opcode)
        }

        override fun visitLdcInsn(value: Any?) {
            insns += "LDC $value"
        }

        override fun visitFieldInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
        ) {
            insns += "GETFIELD-LIKE $owner.$name"
        }

        override fun visitMethodInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
            isInterface: Boolean,
        ) {
            insns += "INVOKESTATIC $owner.$name$descriptor"
        }
    }

    private fun emit(forwarder: RuntimeBackingSpec.DefaultForwarder): List<String> {
        val recorder = Recorder()
        recorder.emitBody(forwarder)
        return recorder.insns
    }

    companion {
        private fun opcodeName(op: Opcode): String = when (op) {
            Opcode.ALOAD -> "ALOAD"
            Opcode.ILOAD -> "ILOAD"
            Opcode.LLOAD -> "LLOAD"
            Opcode.ICONST_0 -> "ICONST_0"
            Opcode.LCONST_0 -> "LCONST_0"
            Opcode.FCONST_0 -> "FCONST_0"
            Opcode.DCONST_0 -> "DCONST_0"
            Opcode.ACONST_NULL -> "ACONST_NULL"
            Opcode.IRETURN -> "IRETURN"
            Opcode.LRETURN -> "LRETURN"
            Opcode.ARETURN -> "ARETURN"
            else -> "OP_$op"
        }

        /**
         * The exact instruction list `emitBody` emitted for a strict trailing single drop before the
         * per-position interleaving generalization (`fun f(a: Int, b: Int = 1)` dropping `b`): load the
         * one supplied param, push one dummy, mask, marker, invoke, return. The interleaving generalization
         * MUST reproduce this byte-for-byte — a regression in the strict-trailing-drop mechanism fails this
         * assertion first.
         */
        private val TRAILING_DROP_INSTRUCTIONS = [
            "ILOAD 1",
            "ICONST_0",
            "LDC 2",
            "ACONST_NULL",
            $$"INVOKESTATIC kettle/sample/F.f$default(IIILjava/lang/Object;)I",
            "IRETURN",
        ]
    }

    @Test
    fun `a trailing single drop emits byte-identical bytecode to the earlier shape`() {
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = NES("f"),
            descriptor = Descriptor("(I)I"),
            hostInternalName = JvmInternalName("kettle/sample/F"),
            defaultMethodDescriptor = Descriptor("(IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.NONE,
            mask = 2,
            droppedParamDescriptors = [Descriptor("I")],
        )
        emit(forwarder) shouldEqual TRAILING_DROP_INSTRUCTIONS
    }

    @Test
    fun `a NON-trailing single drop puts the dummy at the dropped parameter's original position`() {
        // fun f(a: Int, b: Int = 1, c: Int) dropping b: the dummy sits BETWEEN the two loads, and the
        // second supplied parameter is read from slot 2, not slot 3.
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = NES("f"),
            descriptor = Descriptor("(II)I"),
            hostInternalName = JvmInternalName("kettle/sample/F"),
            defaultMethodDescriptor = Descriptor("(IIIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.NONE,
            mask = 2,
            droppedParamDescriptors = listOf(Descriptor("I")),
        )
        emit(forwarder) shouldEqual
            listOf(
                "ILOAD 1",
                "ICONST_0",
                "ILOAD 2",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/F.f$default(IIIILjava/lang/Object;)I",
                "IRETURN",
            )
    }

    @Test
    fun `a supplied direct Result parameter is unboxed and a direct Result return is boxed around the host call`() {
        // fun f(r: Result<Int>, b: Int = 1): Result<Int> dropping b: kotlinc compiles both Result positions of
        // `f$default` as bare Object, so the new method unboxes its parameter and boxes the raw return.
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = NES("f"),
            descriptor = Descriptor("(Lkotlin/Result;)Lkotlin/Result;"),
            hostInternalName = JvmInternalName("kettle/sample/F"),
            defaultMethodDescriptor = Descriptor("(Ljava/lang/Object;IILjava/lang/Object;)Ljava/lang/Object;"),
            receiverSource = DefaultReceiverSource.NONE,
            mask = 2,
            droppedParamDescriptors = listOf(Descriptor("I")),
        )
        emit(forwarder) shouldEqual
            listOf(
                "ALOAD 1",
                "INVOKESTATIC kotlin/Result.unbox-impl()Ljava/lang/Object;",
                "ICONST_0",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/F.f$default(Ljava/lang/Object;IILjava/lang/Object;)Ljava/lang/Object;",
                "INVOKESTATIC kotlin/Result.box-impl(Ljava/lang/Object;)Lkotlin/Result;",
                "ARETURN",
            )
    }

    @Test
    fun `a non-trailing drop of a wide (long) parameter advances local slots correctly`() {
        // fun f(a: Long, b: Long = 1L, c: Long) dropping b: the second supplied parameter must be at slot 3,
        // not slot 2, because a long occupies two slots. This catches a naive `slot = i + 1` implementation.
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = NES("f"),
            descriptor = Descriptor("(JJ)J"),
            hostInternalName = JvmInternalName("kettle/sample/F"),
            defaultMethodDescriptor = Descriptor("(JJJILjava/lang/Object;)J"),
            receiverSource = DefaultReceiverSource.NONE,
            mask = 2,
            droppedParamDescriptors = listOf(Descriptor("J")),
        )
        emit(forwarder) shouldEqual
            listOf(
                "LLOAD 1",
                "LCONST_0",
                "LLOAD 3",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/F.f$default(JJJILjava/lang/Object;)J",
                "LRETURN",
            )
    }

    @Test
    fun `an instance-method forwarder still loads its receiver first`() {
        // Same as the non-trailing Int case but an instance method: receiverCount = 1 offsets defaultArgTypes
        // indexing but NOT the local-slot counter (slot 0 is this new method's own `this`, supplied params
        // still start at slot 1).
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = NES("f"),
            descriptor = Descriptor("(II)I"),
            hostInternalName = JvmInternalName("kettle/sample/Box"),
            defaultMethodDescriptor = Descriptor("(Lkettle/sample/Box;IIIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
            mask = 2,
            droppedParamDescriptors = [Descriptor("I")],
        )
        emit(forwarder) shouldEqual
            listOf(
                "ALOAD 0",
                "ILOAD 1",
                "ICONST_0",
                "ILOAD 2",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/Box.f$default(Lkettle/sample/Box;IIIILjava/lang/Object;)I",
                "IRETURN",
            )
    }

    @Test
    fun `an extension-function forwarder loads its own receiver from local slot 1, never this or GETSTATIC`() {
        // fun Box.f(a: Int, b: Int = 1): Int, dropping b (mask=2): the receiver is THIS NEW METHOD's own
        // first declared parameter, loaded via ALOAD from slot 1 -- the supplied param `a` must come from
        // slot 2, not slot 1, the exact off-by-one this test exists to catch.
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = NES("f"),
            descriptor = Descriptor("(Lkettle/sample/Box;I)I"),
            hostInternalName = JvmInternalName("kettle/sample/F"),
            defaultMethodDescriptor = Descriptor("(Lkettle/sample/Box;IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.LOAD_LEADING_PARAM,
            mask = 2,
            droppedParamDescriptors = [Descriptor("I")],
        )
        emit(forwarder) shouldEqual
            listOf(
                "ALOAD 1",
                "ILOAD 2",
                "ICONST_0",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/F.f$default(Lkettle/sample/Box;IIILjava/lang/Object;)I",
                "IRETURN",
            )
    }

    @Test
    fun `a NON-trailing drop through an extension receiver keeps the dummy at its original position, slots shifted by the receiver`() {
        // fun Box.f(a: Int, b: Int = 1, c: Int): Int, dropping b: receiver first (slot 1), `a` from slot 2,
        // dummy for `b`, then `c` from slot 3 -- not appended, not collapsed onto the receiver's slot.
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = NES("f"),
            descriptor = Descriptor("(Lkettle/sample/Box;II)I"),
            hostInternalName = JvmInternalName("kettle/sample/F"),
            defaultMethodDescriptor = Descriptor("(Lkettle/sample/Box;IIIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.LOAD_LEADING_PARAM,
            mask = 2,
            droppedParamDescriptors = [Descriptor("I")],
        )
        emit(forwarder) shouldEqual
            listOf(
                "ALOAD 1",
                "ILOAD 2",
                "ICONST_0",
                "ILOAD 3",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/F.f$default(Lkettle/sample/Box;IIIILjava/lang/Object;)I",
                "IRETURN",
            )
    }

    /**
     * [apply]-level proof that the augmented method itself is a real, non-abstract, ACC_PUBLIC JVM default
     * method, and that its `INVOKESTATIC` carries the correct `itf` flag — an interface host needs `itf ==
     * true` (the `$default` bridge is itself an interface method); a class host stays `itf == false`.
     */
    private fun buildRoot(isInterface: Boolean, internalName: String): ByteArray = with(ClassWriter(0)) {
        val classAccess = if (isInterface) {
            AccessFlag.PUBLIC or AccessFlag.ABSTRACT or AccessFlag.INTERFACE
        } else {
            AccessFlag.PUBLIC or AccessFlag.SUPER
        }
        visit(
            ClassFileVersion.V1_8,
            classAccess,
            JvmInternalName(internalName),
            superName = JvmInternalName("java/lang/Object"),
        )
        if (!isInterface) {
            with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("()V")).shouldNotBeNull()) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    JvmInternalName("java/lang/Object"),
                    NES("<init>"),
                    Descriptor("()V"),
                    false,
                )
                visitInsn(Opcode.RETURN)
                visitMaxs(1, 1)
                visitEnd()
            }
        }
        val barAccess = if (isInterface) AccessFlag.PUBLIC or AccessFlag.ABSTRACT else AccessFlag.PUBLIC
        visitMethod(barAccess, NES("bar"), Descriptor("(I)Ljava/lang/String;"))?.visitEnd()
        with(
            visitMethod(
                AccessFlag.PUBLIC or AccessFlag.STATIC,
                NES("bar\$default"),
                Descriptor("(L$internalName;IILjava/lang/Object;)Ljava/lang/String;"),
            ).shouldNotBeNull(),
        ) {
            visitCode()
            visitInsn(Opcode.ACONST_NULL)
            visitInsn(Opcode.ARETURN)
            visitMaxs(1, 4)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    /** True/false/null (not found) for [name]+[descriptor]'s `INVOKESTATIC ... itf` flag inside [inMethod]. */
    private fun invokestaticItf(
        classBytes: ByteArray,
        inMethod: String,
        inDescriptor: String,
        targetName: String,
    ): Boolean? {
        var found: Boolean? = null
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? = if (name.toString() != inMethod || descriptor.toString() != inDescriptor) {
                    null
                } else {
                    object : MethodVisitor(APIVersion.ASM9) {
                        override fun visitMethodInsn(
                            opcode: Opcode,
                            owner: JvmInternalName,
                            name: NonEmptyString,
                            descriptor: Descriptor,
                            isInterface: Boolean,
                        ) {
                            if (opcode == Opcode.INVOKESTATIC && name.toString() == targetName) {
                                found = isInterface
                            }
                        }
                    }
                }
            },
        )
        return found
    }

    private fun defaultForwarderSpec(rootInternalName: String): RuntimeBackingSpec.DefaultForward =
        RuntimeBackingSpec.DefaultForward(
            rootInternalName = JvmInternalName(rootInternalName),
            moduleInternalName = null,
            simpleName = NES("Svc"),
            defaultForwarders = [
                RuntimeBackingSpec.DefaultForwarder(
                    name = NES("bar"),
                    descriptor = Descriptor("()Ljava/lang/String;"),
                    hostInternalName = JvmInternalName(rootInternalName),
                    defaultMethodDescriptor = Descriptor("(L$rootInternalName;IILjava/lang/Object;)Ljava/lang/String;"),
                    receiverSource = DefaultReceiverSource.ALOAD_THIS,
                    mask = 1,
                    droppedParamDescriptors = [Descriptor("I")],
                ),
            ],
        )

    @Test
    fun `a DEFAULT_FORWARD spec applied to an interface root emits a non-abstract method whose INVOKESTATIC is interface-flagged`() {
        val root = JvmInternalName("kettle/sample/Svc")
        val spec = defaultForwarderSpec(root.toString())
        val result =
            DefaultForwarderRuntimeBacking.apply(spec, buildRoot(isInterface = true, internalName = root.toString()))
        val backed = result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()

        val facts = ClassFileFacts.read(backed.value.rootBytes)
        val bar = facts.methods.single { it.name == NES("bar") && it.descriptor == Descriptor("()Ljava/lang/String;") }
        bar shouldHaveAccessFlag AccessFlag.PUBLIC.underlying
        bar shouldNotHaveAccessFlag AccessFlag.ABSTRACT.underlying

        val itf = invokestaticItf(backed.value.rootBytes, "bar", "()Ljava/lang/String;", "bar\$default")
        itf shouldEqual true
    }

    @Test
    fun `the same DEFAULT_FORWARD spec applied to a CLASS root still emits itf = false -- regression guard`() {
        val root = JvmInternalName("kettle/sample/Box")
        val spec = defaultForwarderSpec(root.toString())
        val result =
            DefaultForwarderRuntimeBacking.apply(spec, buildRoot(isInterface = false, internalName = root.toString()))
        val backed = result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()

        val itf = invokestaticItf(backed.value.rootBytes, "bar", "()Ljava/lang/String;", "bar\$default")
        itf shouldEqual false
    }

    /** owner+name of the single INVOKESTATIC inside [inMethod], or null when [inMethod] has none. */
    private fun singleInvokestaticTarget(
        classBytes: ByteArray,
        inMethod: String,
        inDescriptor: String,
    ): Pair<String, String>? {
        var found: Pair<String, String>? = null
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? = if (name.toString() != inMethod || descriptor.toString() != inDescriptor) {
                    null
                } else {
                    object : MethodVisitor(APIVersion.ASM9) {
                        override fun visitMethodInsn(
                            opcode: Opcode,
                            owner: JvmInternalName,
                            name: NonEmptyString,
                            descriptor: Descriptor,
                            isInterface: Boolean,
                        ) {
                            if (opcode == Opcode.INVOKESTATIC) {
                                found = owner.toString() to name.toString()
                            }
                        }
                    }
                }
            },
        )
        return found
    }

    /** A plain class declaring one public static method under [methodName]/[descriptor] -- the minimal
     *  real-bytes host [DefaultForwarderRuntimeBacking.verify]/[DefaultForwarderRuntimeBacking.apply] read. */
    private fun classWithStaticMethod(
        internalName: String,
        methodName: String,
        descriptor: String,
    ): ByteArray = with(ClassWriter(0)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.SUPER,
            JvmInternalName(internalName),
            superName = JvmInternalName("java/lang/Object"),
        )
        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("()V")).shouldNotBeNull()) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("java/lang/Object"),
                NES("<init>"),
                Descriptor("()V"),
                false,
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(1, 1)
            visitEnd()
        }
        with(
            visitMethod(AccessFlag.PUBLIC or AccessFlag.STATIC, NES(methodName), Descriptor(descriptor))
                .shouldNotBeNull(),
        ) {
            visitCode()
            visitInsn(Opcode.ACONST_NULL)
            visitInsn(Opcode.ARETURN)
            visitMaxs(1, 4)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    @Test
    fun `the default call targets hostName while the method keeps its own name`() {
        // The relocated-apply shape: the emitted method must stay named "apply" (the Scala-visible identity
        // the mapper gave it), while its body must INVOKESTATIC the REAL host's "Cfg$default", never an
        // "apply$default" that kotlinc never compiles.
        val root = JvmInternalName("kettle/sample/CfgFactoryKt")
        val spec = RuntimeBackingSpec.DefaultForward(
            rootInternalName = root,
            moduleInternalName = null,
            simpleName = NES("Cfg"),
            defaultForwarders = [
                RuntimeBackingSpec.DefaultForwarder(
                    name = NES("apply"),
                    hostName = NES("Cfg"),
                    descriptor = Descriptor("(I)Lkettle/sample/Cfg;"),
                    hostInternalName = root,
                    defaultMethodDescriptor =
                        Descriptor("(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;"),
                    receiverSource = DefaultReceiverSource.NONE,
                    mask = 1,
                    droppedParamDescriptors = [Descriptor("Lkettle/sample/Cfg;")],
                ),
            ],
        )
        val rootBytes = classWithStaticMethod(
            root.toString(),
            $$"Cfg$default",
            "(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;",
        )
        val result = DefaultForwarderRuntimeBacking.apply(spec, rootBytes)
        val backed = result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()

        val facts = ClassFileFacts.read(backed.value.rootBytes)
        val applyMethod = facts.methods.single {
            it.name == NES("apply") && it.descriptor == Descriptor("(I)Lkettle/sample/Cfg;")
        }
        applyMethod shouldHaveAccessFlag AccessFlag.PUBLIC.underlying

        val target = singleInvokestaticTarget(backed.value.rootBytes, "apply", "(I)Lkettle/sample/Cfg;")
        target shouldEqual (root.toString() to $$"Cfg$default")
    }

    @Test
    fun `verify looks up hostName's default, not name's`() {
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = NES("apply"),
            hostName = NES("Cfg"),
            descriptor = Descriptor("(I)Lkettle/sample/Cfg;"),
            hostInternalName = JvmInternalName("kettle/sample/CfgFactoryKt"),
            defaultMethodDescriptor =
                Descriptor("(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;"),
            receiverSource = DefaultReceiverSource.NONE,
            mask = 1,
            droppedParamDescriptors = [Descriptor("Lkettle/sample/Cfg;")],
        )
        val correctHostBytes = classWithStaticMethod(
            "kettle/sample/CfgFactoryKt",
            $$"Cfg$default",
            "(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;",
        )
        DefaultForwarderRuntimeBacking.verify(forwarder, correctHostBytes).shouldBeNull()

        val wrongHostBytes = classWithStaticMethod(
            "kettle/sample/CfgFactoryKt",
            $$"apply$default",
            "(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;",
        )
        val reason = DefaultForwarderRuntimeBacking.verify(forwarder, wrongHostBytes)
        reason.shouldNotBeNull() shouldContain $$"Cfg$default"
    }

    @Test
    fun `pass integration -- RuntimeBackingPass dispatches a DEFAULT_FORWARD sidecar to DefaultForwarderRuntimeBacking`(
        @TempDir tempDir: Path,
    ) {
        val root = JvmInternalName("kettle/sample/Box")
        val spec = defaultForwarderSpec(root.toString())
        val rootBytes = buildRoot(isInterface = false, internalName = root.toString())
        val classFile = tempDir.resolve("$root.class")
        Files.createDirectories(classFile.parent)
        Files.write(classFile, rootBytes)

        val hostClassBytes = { host: JvmInternalName ->
            tempDir.resolve("$host.class").takeIf(Files::exists)?.let(Files::readAllBytes)
        }
        val expected = DefaultForwarderRuntimeBacking.apply(spec, rootBytes, hostClassBytes)
        expected.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()

        val sidecar = tempDir.resolve("$root.default_forward.${RuntimeBackingSpec.SIDECAR_EXTENSION}")
        Files.write(sidecar, RuntimeBackingSpec.render(spec).toByteArray())

        val report = RuntimeBackingPass.run(tempDir)
        sidecar.shouldNotExist()
        report.verified.shouldBeEmpty()
        report.backed shouldEqual listOf(classFile)
        report.skipped shouldEqual expected.value.skipped
        Files.readAllBytes(classFile).toList() shouldEqual expected.value.rootBytes.toList()
    }
}
