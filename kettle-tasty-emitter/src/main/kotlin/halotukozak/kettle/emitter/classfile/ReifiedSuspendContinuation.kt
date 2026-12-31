package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.asDescriptor
import org.objectweb.asm.Label

/**
 * The continuation a reified `suspend inline` function needs once its body is a real state machine.
 *
 * kotlinc compiles such a function into one linear method with no continuation class of its own, so Kettle
 * synthesizes the class kotlinc would have generated for a plain suspend function: a `ContinuationImpl` subclass
 * that keeps the evidence of the variant it belongs to, the spilled locals and the `label`, and whose
 * `invokeSuspend` re-enters the variant method with that evidence and dummy values for the original arguments.
 * The variant method itself is rewritten with the emit helpers of this object.
 */
internal object ReifiedSuspendContinuation {
    private val INVOKE_SUSPEND = NES("invokeSuspend")
    private val RESULT = NES("result")
    private val LABEL = NES("label")
    private val RECEIVER = NES("receiver")
    private val THROW_ON_FAILURE = NES("throwOnFailure")
    private val OBJECT_TO_VOID = Descriptor("(${JvmTypes.OBJECT_DESCRIPTOR})${JvmTypes.VOID_PRIMITIVE}")
    private val STRING_TO_VOID = Descriptor("(${JvmTypes.STRING_DESCRIPTOR})${JvmTypes.VOID_PRIMITIVE}")
    private val OBJECT_TO_OBJECT = Descriptor("(${JvmTypes.OBJECT_DESCRIPTOR})${JvmTypes.OBJECT_DESCRIPTOR}")
    private val CONTINUATION_TO_VOID = Descriptor("(${JvmTypes.CONTINUATION_DESCRIPTOR})${JvmTypes.VOID_PRIMITIVE}")
    private const val RESUMED_BIT = Int.MIN_VALUE
    private const val RESUMED_BEFORE_INVOKED = "call to 'resume' before 'invoke' with coroutine"

    /** The kinds of local a suspension spills, with the field name prefix kotlinc gives each. */
    enum class SpillKind(
        val descriptor: Descriptor,
        val load: Opcode,
        val store: Opcode,
        val prefix: String
    ) {
        INT(Descriptor("I"), Opcode.ILOAD, Opcode.ISTORE, "I$"),
        LONG(Descriptor("J"), Opcode.LLOAD, Opcode.LSTORE, "J$"),
        FLOAT(Descriptor("F"), Opcode.FLOAD, Opcode.FSTORE, "F$"),
        DOUBLE(Descriptor("D"), Opcode.DLOAD, Opcode.DSTORE, "D$"),
        OBJECT(JvmTypes.OBJECT_DESCRIPTOR, Opcode.ALOAD, Opcode.ASTORE, "L$"),
    }

    /** The [index]th spill field of a [kind]. */
    data class Spill(val kind: SpillKind, val index: Int) {
        val fieldName: NonEmptyString get() = NES("${kind.prefix}$index")
    }

    /**
     * Where a variant method keeps what the prologue sets up: [continuationParameter] is the `Continuation` it was
     * called with, [continuationSlot] the generated continuation, [resultSlot] its `result`, and [evidenceSlots] the
     * evidence parameters in the order of [Layout.evidence].
     */
    data class Frame(
        val continuationParameter: Int,
        val continuationSlot: Int,
        val resultSlot: Int,
        val evidenceSlots: List<Int>,
    )

    /**
     * A generated continuation class [name] for the variant [variantName] of [host], called as [hostIsStatic] says.
     * A variant that is a method of an instance of [host] and not of its module object has that instance kept in the
     * continuation, when [storesReceiver] is set, and is re-entered on it.
     * The variant takes one value per [arguments] descriptor, then the `Continuation`, then the [evidence] values,
     * then the [trailing] ones (the mask and marker of a `$default` bridge, which a resumption passes as dummies),
     * and returns `Object`. [spills] are the locals a suspension keeps in the continuation.
     */
    class Layout(
        val name: JvmInternalName,
        val host: JvmInternalName,
        val variantName: NonEmptyString,
        val hostIsStatic: Boolean,
        val storesReceiver: Boolean = false,
        val evidence: List<Descriptor>,
        val arguments: List<Descriptor>,
        val spills: Set<Spill>,
        val trailing: List<Descriptor> = emptyList(),
    ) {
        init {
            require(evidence.all { it.isReference() }) { "evidence of a variant is a reference: $evidence" }
        }

        val variantDescriptor: Descriptor
            get() = Descriptor(
                "(${arguments.joinToString("")}${JvmTypes.CONTINUATION_DESCRIPTOR}${evidence.joinToString("")}" +
                    "${trailing.joinToString("")})${JvmTypes.OBJECT_DESCRIPTOR}",
            )

        val constructorDescriptor: Descriptor
            get() = Descriptor(
                "(${JvmTypes.CONTINUATION_DESCRIPTOR}${if (storesReceiver) host.asDescriptor() else ""}" +
                    "${evidence.joinToString("")})${JvmTypes.VOID_PRIMITIVE}",
            )

        private val ownDescriptor: Descriptor get() = name.asDescriptor()

        fun evidenceField(index: Int): NonEmptyString = NES("evidence$index")

        fun generate(): ByteArray {
            val writer = ClassWriter(
                ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS,
                commonSuperClass = { _, _ -> JvmTypes.OBJECT },
            )
            with(writer) {
                visit(
                    ClassFileVersion.V1_8,
                    AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER or AccessFlag.SYNTHETIC,
                    name,
                    superName = JvmTypes.CONTINUATION_IMPL,
                )
                declareFields()
                declareConstructor()
                declareInvokeSuspend()
                visitEnd()
            }
            return writer.toByteArray()
        }

        private fun ClassWriter.declareFields() {
            val synthetic = AccessFlag.PUBLIC or AccessFlag.SYNTHETIC
            visitField(synthetic, RESULT, JvmTypes.OBJECT_DESCRIPTOR)
            visitField(synthetic, LABEL, SpillKind.INT.descriptor)
            if (storesReceiver) visitField(synthetic, RECEIVER, host.asDescriptor())
            evidence.forEachIndexed { index, descriptor -> visitField(synthetic, evidenceField(index), descriptor) }
            spills.forEach { visitField(synthetic, it.fieldName, it.kind.descriptor) }
        }

        private fun ClassWriter.declareConstructor() {
            visitMethod(AccessFlag.PUBLIC, CONSTRUCTOR_NAME, constructorDescriptor)?.run {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitVarInsn(Opcode.ALOAD, 1)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    JvmTypes.CONTINUATION_IMPL,
                    CONSTRUCTOR_NAME,
                    CONTINUATION_TO_VOID,
                    false,
                )
                var slot = 2
                if (storesReceiver) {
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitVarInsn(Opcode.ALOAD, slot++)
                    visitFieldInsn(Opcode.PUTFIELD, name, RECEIVER, host.asDescriptor())
                }
                evidence.forEachIndexed { index, descriptor ->
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitVarInsn(Opcode.ALOAD, slot++)
                    visitFieldInsn(Opcode.PUTFIELD, name, evidenceField(index), descriptor)
                }
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
        }

        private fun ClassWriter.declareInvokeSuspend() {
            visitMethod(AccessFlag.PUBLIC or AccessFlag.FINAL, INVOKE_SUSPEND, OBJECT_TO_OBJECT)?.run {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitVarInsn(Opcode.ALOAD, 1)
                visitFieldInsn(Opcode.PUTFIELD, name, RESULT, JvmTypes.OBJECT_DESCRIPTOR)
                visitVarInsn(Opcode.ALOAD, 0)
                visitVarInsn(Opcode.ALOAD, 0)
                visitFieldInsn(Opcode.GETFIELD, name, LABEL, SpillKind.INT.descriptor)
                visitLdcInsn(RESUMED_BIT)
                visitInsn(Opcode.IOR)
                visitFieldInsn(Opcode.PUTFIELD, name, LABEL, SpillKind.INT.descriptor)
                when {
                    hostIsStatic -> Unit

                    storesReceiver -> {
                        visitVarInsn(Opcode.ALOAD, 0)
                        visitFieldInsn(Opcode.GETFIELD, name, RECEIVER, host.asDescriptor())
                    }

                    else -> visitFieldInsn(Opcode.GETSTATIC, host, JvmNames.MODULE_FIELD, host.asDescriptor())
                }
                arguments.forEach { pushDummy(it) }
                visitVarInsn(Opcode.ALOAD, 0)
                evidence.forEachIndexed { index, descriptor ->
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitFieldInsn(Opcode.GETFIELD, name, evidenceField(index), descriptor)
                }
                trailing.forEach { pushDummy(it) }
                visitMethodInsn(
                    if (hostIsStatic) Opcode.INVOKESTATIC else Opcode.INVOKEVIRTUAL,
                    host,
                    variantName,
                    variantDescriptor,
                    false,
                )
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
        }

        /**
         * The start of a variant method: reuses the continuation it is resumed with, or allocates one around the one
         * it was called with, loads its `result`, and dispatches on its `label` to [labels], whose first entry is the
         * start of the body. A label no entry covers throws.
         */
        fun MethodVisitor.emitPrologue(frame: Frame, labels: List<Label>) {
            require(frame.evidenceSlots.size == evidence.size) { "one slot per evidence parameter" }
            require(labels.isNotEmpty()) { "at least the label of the start of the body" }
            val fresh = Label()
            val dispatch = Label()
            val unexpected = Label()
            visitVarInsn(Opcode.ALOAD, frame.continuationParameter)
            visitTypeInsn(Opcode.INSTANCEOF, name)
            visitJumpInsn(Opcode.IFEQ, fresh)
            visitVarInsn(Opcode.ALOAD, frame.continuationParameter)
            visitTypeInsn(Opcode.CHECKCAST, name)
            visitVarInsn(Opcode.ASTORE, frame.continuationSlot)
            loadLabel(frame)
            visitLdcInsn(RESUMED_BIT)
            visitInsn(Opcode.IAND)
            visitJumpInsn(Opcode.IFEQ, fresh)
            visitVarInsn(Opcode.ALOAD, frame.continuationSlot)
            loadLabel(frame)
            visitLdcInsn(RESUMED_BIT)
            visitInsn(Opcode.ISUB)
            visitFieldInsn(Opcode.PUTFIELD, name, LABEL, SpillKind.INT.descriptor)
            visitJumpInsn(Opcode.GOTO, dispatch)
            visitLabel(fresh)
            visitTypeInsn(Opcode.NEW, name)
            visitInsn(Opcode.DUP)
            visitVarInsn(Opcode.ALOAD, frame.continuationParameter)
            if (storesReceiver) visitVarInsn(Opcode.ALOAD, 0)
            frame.evidenceSlots.forEach { visitVarInsn(Opcode.ALOAD, it) }
            visitMethodInsn(Opcode.INVOKESPECIAL, name, CONSTRUCTOR_NAME, constructorDescriptor, false)
            visitVarInsn(Opcode.ASTORE, frame.continuationSlot)
            visitLabel(dispatch)
            visitVarInsn(Opcode.ALOAD, frame.continuationSlot)
            visitFieldInsn(Opcode.GETFIELD, name, RESULT, JvmTypes.OBJECT_DESCRIPTOR)
            visitVarInsn(Opcode.ASTORE, frame.resultSlot)
            loadLabel(frame)
            visitTableSwitchInsn(0, labels.lastIndex, unexpected, *labels.toTypedArray())
            visitLabel(unexpected)
            visitTypeInsn(Opcode.NEW, JvmTypes.ILLEGAL_STATE_EXCEPTION)
            visitInsn(Opcode.DUP)
            visitLdcInsn(NES(RESUMED_BEFORE_INVOKED))
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmTypes.ILLEGAL_STATE_EXCEPTION,
                CONSTRUCTOR_NAME,
                STRING_TO_VOID,
                false,
            )
            visitInsn(Opcode.ATHROW)
        }

        /** Stores the local in [localSlot] into the continuation's [spill] field. */
        fun MethodVisitor.emitSpill(
            frame: Frame,
            spill: Spill,
            localSlot: Int
        ) {
            require(spill in spills) { "$spill is not a field of $name" }
            visitVarInsn(Opcode.ALOAD, frame.continuationSlot)
            visitVarInsn(spill.kind.load, localSlot)
            visitFieldInsn(Opcode.PUTFIELD, name, spill.fieldName, spill.kind.descriptor)
        }

        /**
         * Loads the continuation's [spill] field into the local [localSlot], narrowed to [narrowTo] when the local
         * holds a reference of a more specific type than the field's.
         */
        fun MethodVisitor.emitReload(
            frame: Frame,
            spill: Spill,
            localSlot: Int,
            narrowTo: JvmInternalName? = null,
        ) {
            emitReloadOntoStack(frame, spill, narrowTo)
            visitVarInsn(spill.kind.store, localSlot)
        }

        /** Loads the continuation's [spill] field onto the operand stack, narrowed to [narrowTo] like [emitReload]. */
        fun MethodVisitor.emitReloadOntoStack(
            frame: Frame,
            spill: Spill,
            narrowTo: JvmInternalName? = null,
        ) {
            require(spill in spills) { "$spill is not a field of $name" }
            visitVarInsn(Opcode.ALOAD, frame.continuationSlot)
            visitFieldInsn(Opcode.GETFIELD, name, spill.fieldName, spill.kind.descriptor)
            if (narrowTo != null && narrowTo != JvmTypes.OBJECT) visitTypeInsn(Opcode.CHECKCAST, narrowTo)
        }

        /** Records in the continuation which suspension point the variant is about to reach. */
        fun MethodVisitor.emitSetLabel(frame: Frame, label: Int) {
            visitVarInsn(Opcode.ALOAD, frame.continuationSlot)
            visitLdcInsn(label)
            visitFieldInsn(Opcode.PUTFIELD, name, LABEL, SpillKind.INT.descriptor)
        }

        /** Loads the generated continuation, which a suspending call is handed in place of the variant's own. */
        fun MethodVisitor.emitLoadContinuation(frame: Frame) {
            visitVarInsn(Opcode.ALOAD, frame.continuationSlot)
        }

        /** On the way in from a suspension: fails when the callee delivered a failure, as the host would. */
        fun MethodVisitor.emitThrowOnFailure(frame: Frame) {
            visitVarInsn(Opcode.ALOAD, frame.resultSlot)
            visitMethodInsn(Opcode.INVOKESTATIC, JvmTypes.RESULT_KT, THROW_ON_FAILURE, OBJECT_TO_VOID, false)
        }

        private fun MethodVisitor.loadLabel(frame: Frame) {
            visitVarInsn(Opcode.ALOAD, frame.continuationSlot)
            visitFieldInsn(Opcode.GETFIELD, name, LABEL, SpillKind.INT.descriptor)
        }

        private fun Descriptor.isReference(): Boolean = toString().let { it.startsWith("L") || it.startsWith("[") }
    }

    /** With the value a suspending call returned on the stack: returns it from the variant when it is `COROUTINE_SUSPENDED`. */
    fun MethodVisitor.emitReturnIfSuspended() {
        val resumed = Label()
        visitInsn(Opcode.DUP)
        visitMethodInsn(
            Opcode.INVOKESTATIC,
            JvmTypes.COROUTINE_INTRINSICS,
            SuspendRuntimeBacking.GET_COROUTINE_SUSPENDED,
            SuspendRuntimeBacking.GET_COROUTINE_SUSPENDED_DESCRIPTOR,
            false,
        )
        visitJumpInsn(Opcode.IF_ACMPNE, resumed)
        visitInsn(Opcode.ARETURN)
        visitLabel(resumed)
    }
}
