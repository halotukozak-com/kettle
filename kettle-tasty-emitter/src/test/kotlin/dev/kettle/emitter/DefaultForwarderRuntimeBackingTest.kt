package dev.kettle.emitter

import dev.kettle.emitter.DefaultForwarderRuntimeBackingTest.TRAILING_DROP_INSTRUCTIONS
import dev.kettle.emitter.classfile.BackingResult
import dev.kettle.emitter.classfile.DefaultForwarderRuntimeBacking
import dev.kettle.emitter.classfile.DefaultForwarderRuntimeBacking.emitBody
import dev.kettle.emitter.classfile.DefaultReceiverSource
import dev.kettle.emitter.classfile.RootBytesWithSkips
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.util.Name
import dev.kettle.util.asInstanceOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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
    private class Recorder : MethodVisitor(Opcodes.ASM9) {
        val insns = mutableListOf<String>()

        override fun visitVarInsn(opcode: Int, varIndex: Int) {
            insns += "${opcodeName(opcode)} $varIndex"
        }

        override fun visitInsn(opcode: Int) {
            insns += opcodeName(opcode)
        }

        override fun visitLdcInsn(value: Any?) {
            insns += "LDC $value"
        }

        override fun visitFieldInsn(
            opcode: Int,
            owner: String,
            name: String,
            descriptor: String,
        ) {
            insns += "GETFIELD-LIKE $owner.$name"
        }

        override fun visitMethodInsn(
            opcode: Int,
            owner: String,
            name: String,
            descriptor: String,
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
        private fun opcodeName(op: Int): String = when (op) {
            Opcodes.ALOAD -> "ALOAD"
            Opcodes.ILOAD -> "ILOAD"
            Opcodes.LLOAD -> "LLOAD"
            Opcodes.ICONST_0 -> "ICONST_0"
            Opcodes.LCONST_0 -> "LCONST_0"
            Opcodes.FCONST_0 -> "FCONST_0"
            Opcodes.DCONST_0 -> "DCONST_0"
            Opcodes.ACONST_NULL -> "ACONST_NULL"
            Opcodes.IRETURN -> "IRETURN"
            Opcodes.LRETURN -> "LRETURN"
            Opcodes.ARETURN -> "ARETURN"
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
    fun `a trailing single drop emits byte-identical bytecode to the pre-DEFARG-02 shape`() {
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = Name("f"),
            descriptor = Name("(I)I"),
            hostInternalName = Name("kettle/sample/F"),
            defaultMethodDescriptor = Name("(IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.NONE,
            mask = 2,
            droppedParamDescriptors = ["I"],
        )
        assertEquals(TRAILING_DROP_INSTRUCTIONS, emit(forwarder))
    }

    @Test
    fun `a NON-trailing single drop puts the dummy at the dropped parameter's original position`() {
        // fun f(a: Int, b: Int = 1, c: Int) dropping b: the dummy sits BETWEEN the two loads, and the
        // second supplied parameter is read from slot 2, not slot 3.
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = Name("f"),
            descriptor = Name("(II)I"),
            hostInternalName = Name("kettle/sample/F"),
            defaultMethodDescriptor = Name("(IIIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.NONE,
            mask = 2,
            droppedParamDescriptors = listOf("I"),
        )
        assertEquals(
            listOf(
                "ILOAD 1",
                "ICONST_0",
                "ILOAD 2",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/F.f$default(IIIILjava/lang/Object;)I",
                "IRETURN",
            ),
            emit(forwarder),
        )
    }

    @Test
    fun `a non-trailing drop of a wide (long) parameter advances local slots correctly`() {
        // fun f(a: Long, b: Long = 1L, c: Long) dropping b: the second supplied parameter must be at slot 3,
        // not slot 2, because a long occupies two slots. This catches a naive `slot = i + 1` implementation.
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = Name("f"),
            descriptor = Name("(JJ)J"),
            hostInternalName = Name("kettle/sample/F"),
            defaultMethodDescriptor = Name("(JJJILjava/lang/Object;)J"),
            receiverSource = DefaultReceiverSource.NONE,
            mask = 2,
            droppedParamDescriptors = listOf("J"),
        )
        assertEquals(
            listOf(
                "LLOAD 1",
                "LCONST_0",
                "LLOAD 3",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/F.f$default(JJJILjava/lang/Object;)J",
                "LRETURN",
            ),
            emit(forwarder),
        )
    }

    @Test
    fun `an instance-method forwarder still loads its receiver first`() {
        // Same as the non-trailing Int case but an instance method: receiverCount = 1 offsets defaultArgTypes
        // indexing but NOT the local-slot counter (slot 0 is this new method's own `this`, supplied params
        // still start at slot 1).
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = Name("f"),
            descriptor = Name("(II)I"),
            hostInternalName = Name("kettle/sample/Box"),
            defaultMethodDescriptor = Name("(Lkettle/sample/Box;IIIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.ALOAD_THIS,
            mask = 2,
            droppedParamDescriptors = ["I"],
        )
        assertEquals(
            listOf(
                "ALOAD 0",
                "ILOAD 1",
                "ICONST_0",
                "ILOAD 2",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/Box.f$default(Lkettle/sample/Box;IIIILjava/lang/Object;)I",
                "IRETURN",
            ),
            emit(forwarder),
        )
    }

    @Test
    fun `an extension-function forwarder loads its own receiver from local slot 1, never this or GETSTATIC -- DEFAULTBRIDGE-01`() {
        // fun Box.f(a: Int, b: Int = 1): Int, dropping b (mask=2): the receiver is THIS NEW METHOD's own
        // first declared parameter, loaded via ALOAD from slot 1 -- the supplied param `a` must come from
        // slot 2, not slot 1, the exact off-by-one this test exists to catch.
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = Name("f"),
            descriptor = Name("(Lkettle/sample/Box;I)I"),
            hostInternalName = Name("kettle/sample/F"),
            defaultMethodDescriptor = Name("(Lkettle/sample/Box;IIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.LOAD_LEADING_PARAM,
            mask = 2,
            droppedParamDescriptors = ["I"],
        )
        assertEquals(
            listOf(
                "ALOAD 1",
                "ILOAD 2",
                "ICONST_0",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/F.f$default(Lkettle/sample/Box;IIILjava/lang/Object;)I",
                "IRETURN",
            ),
            emit(forwarder),
        )
    }

    @Test
    fun `a NON-trailing drop through an extension receiver keeps the dummy at its original position, slots shifted by the receiver`() {
        // fun Box.f(a: Int, b: Int = 1, c: Int): Int, dropping b: receiver first (slot 1), `a` from slot 2,
        // dummy for `b`, then `c` from slot 3 -- not appended, not collapsed onto the receiver's slot.
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = Name("f"),
            descriptor = Name("(Lkettle/sample/Box;II)I"),
            hostInternalName = Name("kettle/sample/F"),
            defaultMethodDescriptor = Name("(Lkettle/sample/Box;IIIILjava/lang/Object;)I"),
            receiverSource = DefaultReceiverSource.LOAD_LEADING_PARAM,
            mask = 2,
            droppedParamDescriptors = ["I"],
        )
        assertEquals(
            listOf(
                "ALOAD 1",
                "ILOAD 2",
                "ICONST_0",
                "ILOAD 3",
                "LDC 2",
                "ACONST_NULL",
                $$"INVOKESTATIC kettle/sample/F.f$default(Lkettle/sample/Box;IIIILjava/lang/Object;)I",
                "IRETURN",
            ),
            emit(forwarder),
        )
    }

    /**
     * [apply]-level proof that the augmented method itself is a real, non-abstract, ACC_PUBLIC JVM default
     * method, and that its `INVOKESTATIC` carries the correct `itf` flag — an interface host needs `itf ==
     * true` (the `$default` bridge is itself an interface method); a class host stays `itf == false`.
     */
    private fun buildRoot(isInterface: Boolean, internalName: String): ByteArray = with(ClassWriter(0)) {
        val classAccess = if (isInterface) {
            Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT or Opcodes.ACC_INTERFACE
        } else {
            Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER
        }
        visit(Opcodes.V1_8, classAccess, internalName, null, "java/lang/Object", null)
        if (!isInterface) {
            with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
                visitCode()
                visitVarInsn(Opcodes.ALOAD, 0)
                visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
                visitInsn(Opcodes.RETURN)
                visitMaxs(1, 1)
                visitEnd()
            }
        }
        val barAccess = if (isInterface) Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT else Opcodes.ACC_PUBLIC
        visitMethod(barAccess, "bar", "(I)Ljava/lang/String;", null, null)?.visitEnd()
        with(
            visitMethod(
                Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
                "bar\$default",
                "(L$internalName;IILjava/lang/Object;)Ljava/lang/String;",
                null,
                null,
            ),
        ) {
            visitCode()
            visitInsn(Opcodes.ACONST_NULL)
            visitInsn(Opcodes.ARETURN)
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
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? = if (name != inMethod || descriptor != inDescriptor) {
                    null
                } else {
                    object : MethodVisitor(Opcodes.ASM9) {
                        override fun visitMethodInsn(
                            opcode: Int,
                            owner: String,
                            insnName: String,
                            insnDescriptor: String,
                            isInterface: Boolean,
                        ) {
                            if (opcode == Opcodes.INVOKESTATIC && insnName == targetName) {
                                found = isInterface
                            }
                        }
                    }
                }
            },
            0,
        )
        return found
    }

    private fun defaultForwarderSpec(rootInternalName: String): RuntimeBackingSpec.DefaultForward =
        RuntimeBackingSpec.DefaultForward(
            rootInternalName = Name(rootInternalName),
            moduleInternalName = null,
            simpleName = Name("Svc"),
            defaultForwarders = [
                RuntimeBackingSpec.DefaultForwarder(
                    name = Name("bar"),
                    descriptor = Name("()Ljava/lang/String;"),
                    hostInternalName = Name(rootInternalName),
                    defaultMethodDescriptor = Name("(L$rootInternalName;IILjava/lang/Object;)Ljava/lang/String;"),
                    receiverSource = DefaultReceiverSource.ALOAD_THIS,
                    mask = 1,
                    droppedParamDescriptors = ["I"],
                ),
            ],
        )

    @Test
    fun `a DEFAULT_FORWARD spec applied to an interface root emits a non-abstract method whose INVOKESTATIC is interface-flagged`() {
        val root = Name("kettle/sample/Svc")
        val spec = defaultForwarderSpec(root.toString())
        val result = DefaultForwarderRuntimeBacking.apply(spec, buildRoot(isInterface = true, internalName = root.toString()))
        val backed = result.asInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
            ?: error("expected Backed, got $result")

        val facts = ClassFileFacts.read(backed.value.rootBytes)
        val bar = facts.methods.single { it.name == "bar" && it.descriptor == "()Ljava/lang/String;" }
        assertTrue(bar.access and Opcodes.ACC_PUBLIC != 0, "expected ACC_PUBLIC")
        assertFalse(bar.access and Opcodes.ACC_ABSTRACT != 0, "expected a concrete (non-abstract) method")

        val itf = invokestaticItf(backed.value.rootBytes, "bar", "()Ljava/lang/String;", "bar\$default")
        assertEquals(true, itf, "expected an interface-flagged INVOKESTATIC on an interface host")
    }

    @Test
    fun `the same DEFAULT_FORWARD spec applied to a CLASS root still emits itf = false -- regression guard`() {
        val root = Name("kettle/sample/Box")
        val spec = defaultForwarderSpec(root.toString())
        val result = DefaultForwarderRuntimeBacking.apply(spec, buildRoot(isInterface = false, internalName = root.toString()))
        val backed = result.asInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
            ?: error("expected Backed, got $result")

        val itf = invokestaticItf(backed.value.rootBytes, "bar", "()Ljava/lang/String;", "bar\$default")
        assertEquals(false, itf, "a class host's INVOKESTATIC must never be interface-flagged")
    }

    /** owner+name of the single INVOKESTATIC inside [inMethod], or null when [inMethod] has none. */
    private fun singleInvokestaticTarget(
        classBytes: ByteArray,
        inMethod: String,
        inDescriptor: String,
    ): Pair<String, String>? {
        var found: Pair<String, String>? = null
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? = if (name != inMethod || descriptor != inDescriptor) {
                    null
                } else {
                    object : MethodVisitor(Opcodes.ASM9) {
                        override fun visitMethodInsn(
                            opcode: Int,
                            owner: String,
                            insnName: String,
                            insnDescriptor: String,
                            isInterface: Boolean,
                        ) {
                            if (opcode == Opcodes.INVOKESTATIC) {
                                found = owner to insnName
                            }
                        }
                    }
                }
            },
            0,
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
        visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, internalName, null, "java/lang/Object", null)
        with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
            visitInsn(Opcodes.RETURN)
            visitMaxs(1, 1)
            visitEnd()
        }
        with(visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, methodName, descriptor, null, null)) {
            visitCode()
            visitInsn(Opcodes.ACONST_NULL)
            visitInsn(Opcodes.ARETURN)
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
        val root = Name("kettle/sample/CfgFactoryKt")
        val spec = RuntimeBackingSpec.DefaultForward(
            rootInternalName = root,
            moduleInternalName = null,
            simpleName = Name("Cfg"),
            defaultForwarders = [
                RuntimeBackingSpec.DefaultForwarder(
                    name = Name("apply"),
                    hostName = Name("Cfg"),
                    descriptor = Name("(I)Lkettle/sample/Cfg;"),
                    hostInternalName = root,
                    defaultMethodDescriptor = Name("(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;"),
                    receiverSource = DefaultReceiverSource.NONE,
                    mask = 1,
                    droppedParamDescriptors = ["Lkettle/sample/Cfg;"],
                ),
            ],
        )
        val rootBytes = classWithStaticMethod(
            root.toString(),
            $$"Cfg$default",
            "(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;",
        )
        val result = DefaultForwarderRuntimeBacking.apply(spec, rootBytes)
        val backed = result.asInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
            ?: error("expected Backed, got $result")

        val facts = ClassFileFacts.read(backed.value.rootBytes)
        val applyMethod = facts.methods.single { it.name == "apply" && it.descriptor == "(I)Lkettle/sample/Cfg;" }
        assertTrue(applyMethod.access and Opcodes.ACC_PUBLIC != 0, "expected ACC_PUBLIC")

        val target = singleInvokestaticTarget(backed.value.rootBytes, "apply", "(I)Lkettle/sample/Cfg;")
        assertEquals(root.toString() to $$"Cfg$default", target)
    }

    @Test
    fun `verify looks up hostName's default, not name's`() {
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = Name("apply"),
            hostName = Name("Cfg"),
            descriptor = Name("(I)Lkettle/sample/Cfg;"),
            hostInternalName = Name("kettle/sample/CfgFactoryKt"),
            defaultMethodDescriptor = Name("(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;"),
            receiverSource = DefaultReceiverSource.NONE,
            mask = 1,
            droppedParamDescriptors = ["Lkettle/sample/Cfg;"],
        )
        val correctHostBytes = classWithStaticMethod(
            "kettle/sample/CfgFactoryKt",
            $$"Cfg$default",
            "(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;",
        )
        assertNull(DefaultForwarderRuntimeBacking.verify(forwarder, correctHostBytes))

        val wrongHostBytes = classWithStaticMethod(
            "kettle/sample/CfgFactoryKt",
            $$"apply$default",
            "(Lkettle/sample/Cfg;IILjava/lang/Object;)Lkettle/sample/Cfg;",
        )
        val reason = DefaultForwarderRuntimeBacking.verify(forwarder, wrongHostBytes)
        assertNotNull(reason)
        assertTrue(reason!!.contains($$"Cfg$default"), "reason was: $reason")
    }
}
