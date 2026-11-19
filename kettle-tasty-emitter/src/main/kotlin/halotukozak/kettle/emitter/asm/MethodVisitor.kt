package halotukozak.kettle.emitter.asm

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.Attribute
import org.objectweb.asm.Handle
import org.objectweb.asm.Label
import org.objectweb.asm.TypePath
import org.objectweb.asm.MethodVisitor as ASMMethodVisitor

internal open class MethodVisitor(internal val underlying: ASMMethodVisitor) {
    /**
     * The next visitor to chain to (used by default, un-overridden `open fun visitXxx` bodies below) is
     * [underlying] directly, never [Bridge] below -- `underlying` must stay a real ASM target (the next
     * chained visitor's own, or an empty no-op one), or a default body forwarding through [Bridge] would
     * call straight back into this same wrapper and recurse forever.
     */
    internal constructor(
        api: APIVersion,
        visitor: MethodVisitor? = null,
    ) : this(visitor?.underlying ?: object : ASMMethodVisitor(api.underlying) {})

    internal open fun visitParameter(name: NonEmptyString, access: AccessFlag) =
        underlying.visitParameter(name.toString(), access.underlying)

    internal open fun visitAnnotationDefault(): AnnotationVisitor? = underlying.visitAnnotationDefault()?.toKettle()

    internal open fun visitAnnotation(descriptor: Descriptor, visible: Boolean): AnnotationVisitor? =
        underlying.visitAnnotation(descriptor.toString(), visible)?.toKettle()

    internal open fun visitTypeAnnotation(
        typeRef: Int,
        typePath: TypePath,
        descriptor: Descriptor,
        visible: Boolean,
    ): AnnotationVisitor? =
        underlying.visitTypeAnnotation(typeRef, typePath, descriptor.toString(), visible)?.toKettle()

    internal open fun visitAnnotableParameterCount(parameterCount: Int, visible: Boolean) =
        underlying.visitAnnotableParameterCount(parameterCount, visible)

    internal open fun visitParameterAnnotation(
        parameter: Int,
        descriptor: Descriptor,
        visible: Boolean,
    ): AnnotationVisitor? = underlying.visitParameterAnnotation(parameter, descriptor.toString(), visible)?.toKettle()

    internal open fun visitAttribute(attribute: Attribute) = underlying.visitAttribute(attribute)

    internal open fun visitCode() = underlying.visitCode()

    internal open fun visitFrame(
        type: FrameType,
        numLocal: Int,
        local: Array<Any?>?,
        numStack: Int,
        stack: Array<Any?>?,
    ) = underlying.visitFrame(type.underlying, numLocal, local, numStack, stack)

    internal open fun visitInsn(opcode: Opcode) = underlying.visitInsn(opcode.underlying)

    internal open fun visitIntInsn(opcode: Opcode, operand: Int) = underlying.visitIntInsn(opcode.underlying, operand)

    internal open fun visitVarInsn(opcode: Opcode, varIndex: Int) = underlying.visitVarInsn(opcode.underlying, varIndex)

    internal open fun visitTypeInsn(opcode: Opcode, typeName: JvmInternalName) =
        underlying.visitTypeInsn(opcode.underlying, typeName.toString())

    internal fun visitTypeInsn(opcode: Opcode, type: Type) = visitTypeInsn(opcode, type.internalName)

    internal open fun visitFieldInsn(
        opcode: Opcode,
        owner: JvmInternalName,
        name: NonEmptyString,
        descriptor: Descriptor,
    ) = underlying.visitFieldInsn(opcode.underlying, owner.toString(), name.toString(), descriptor.toString())

    internal open fun visitMethodInsn(
        opcode: Opcode,
        owner: JvmInternalName,
        name: NonEmptyString,
        descriptor: Descriptor,
        isInterface: Boolean,
    ) = underlying.visitMethodInsn(
        opcode.underlying,
        owner.toString(),
        name.toString(),
        descriptor.toString(),
        isInterface,
    )

    internal open fun visitInvokeDynamicInsn(
        name: NonEmptyString,
        descriptor: Descriptor,
        bootstrapMethodHandle: Handle?,
        vararg bootstrapMethodArguments: Any?,
    ) = underlying.visitInvokeDynamicInsn(
        name.toString(),
        descriptor.toString(),
        bootstrapMethodHandle,
        *bootstrapMethodArguments,
    )

    internal open fun visitJumpInsn(opcode: Opcode, label: Label): Unit =
        underlying.visitJumpInsn(opcode.underlying, label)

    internal open fun visitLabel(label: Label): Unit = underlying.visitLabel(label)

    internal open fun visitLdcInsn(value: Any?): Unit = underlying.visitLdcInsn(value)

    internal fun visitLdcInsn(value: Int) = visitLdcInsn(value as Any)

    internal fun visitLdcInsn(name: NonEmptyString) = visitLdcInsn(name.toString() as Any)

    internal fun visitLdcInsn(type: Type) = visitLdcInsn(type.underlying as Any)

    internal open fun visitIincInsn(varIndex: Int, increment: Int): Unit = underlying.visitIincInsn(varIndex, increment)

    internal open fun visitTableSwitchInsn(
        min: Int,
        max: Int,
        dflt: Label,
        vararg labels: Label,
    ): Unit = underlying.visitTableSwitchInsn(min, max, dflt, *labels)

    internal open fun visitLookupSwitchInsn(
        dflt: Label,
        keys: IntArray?,
        labels: Array<Label>?,
    ): Unit = underlying.visitLookupSwitchInsn(dflt, keys, labels)

    internal open fun visitMultiANewArrayInsn(descriptor: Descriptor, numDimensions: Int): Unit =
        underlying.visitMultiANewArrayInsn(descriptor.toString(), numDimensions)

    internal open fun visitInsnAnnotation(
        typeRef: Int,
        typePath: TypePath?,
        descriptor: Descriptor,
        visible: Boolean,
    ): AnnotationVisitor? =
        underlying.visitInsnAnnotation(typeRef, typePath, descriptor.toString(), visible)?.toKettle()

    internal open fun visitTryCatchBlock(
        start: Label,
        end: Label,
        handler: Label,
        type: Type,
    ) = underlying.visitTryCatchBlock(start, end, handler, type.internalName.toString())

    internal open fun visitTryCatchAnnotation(
        typeRef: Int,
        typePath: TypePath?,
        descriptor: Descriptor,
        visible: Boolean,
    ): AnnotationVisitor? =
        underlying.visitTryCatchAnnotation(typeRef, typePath, descriptor.toString(), visible)?.toKettle()

    internal open fun visitLocalVariable(
        name: NonEmptyString,
        descriptor: Descriptor,
        signature: String?,
        start: Label,
        end: Label,
        index: Int,
    ) = underlying.visitLocalVariable(name.toString(), descriptor.toString(), signature, start, end, index)

    internal open fun visitLocalVariableAnnotation(
        typeRef: Int,
        typePath: TypePath?,
        start: Array<Label>?,
        end: Array<Label>?,
        index: IntArray?,
        descriptor: Descriptor,
        visible: Boolean,
    ): AnnotationVisitor? = underlying
        .visitLocalVariableAnnotation(
            typeRef,
            typePath,
            start,
            end,
            index,
            descriptor.toString(),
            visible,
        )?.toKettle()

    internal open fun visitLineNumber(line: Int, start: Label) = underlying.visitLineNumber(line, start)

    internal open fun visitMaxs(maxStack: Int, maxLocals: Int) = underlying.visitMaxs(maxStack, maxLocals)

    internal open fun visitEnd() = underlying.visitEnd()

    /**
     * The raw ASM object ASM's real traversal must call into, so that every Kotlin-level `override fun
     * visitXxx` this instance declares actually runs -- see [ClassVisitor.asInboundVisitor]'s own doc for
     * why this must be a separate object from [underlying].
     */
    internal fun asInboundVisitor(): ASMMethodVisitor = Bridge(this)

    private class Bridge(val wrapper: MethodVisitor) : ASMMethodVisitor(APIVersion.ASM9.underlying) {
        override fun visitParameter(name: String, access: Int) = wrapper.visitParameter(NES(name), AccessFlag(access))

        override fun visitAnnotationDefault() = wrapper.visitAnnotationDefault()?.underlying

        override fun visitAnnotation(descriptor: String, visible: Boolean) =
            wrapper.visitAnnotation(Descriptor(descriptor), visible)?.underlying

        override fun visitTypeAnnotation(
            typeRef: Int,
            typePath: TypePath?,
            descriptor: String,
            visible: Boolean,
        ) = typePath?.let { wrapper.visitTypeAnnotation(typeRef, it, Descriptor(descriptor), visible)?.underlying }

        override fun visitAnnotableParameterCount(parameterCount: Int, visible: Boolean) =
            wrapper.visitAnnotableParameterCount(parameterCount, visible)

        override fun visitParameterAnnotation(
            parameter: Int,
            descriptor: String,
            visible: Boolean,
        ) = wrapper.visitParameterAnnotation(parameter, Descriptor(descriptor), visible)?.underlying

        override fun visitAttribute(attribute: Attribute) = wrapper.visitAttribute(attribute)

        override fun visitCode() = wrapper.visitCode()

        override fun visitFrame(
            type: Int,
            numLocal: Int,
            local: Array<Any?>?,
            numStack: Int,
            stack: Array<Any?>?,
        ) = wrapper.visitFrame(FrameType(type), numLocal, local, numStack, stack)

        override fun visitInsn(opcode: Int) = wrapper.visitInsn(Opcode(opcode))

        override fun visitIntInsn(opcode: Int, operand: Int) = wrapper.visitIntInsn(Opcode(opcode), operand)

        override fun visitVarInsn(opcode: Int, varIndex: Int) = wrapper.visitVarInsn(Opcode(opcode), varIndex)

        override fun visitTypeInsn(opcode: Int, type: String) =
            wrapper.visitTypeInsn(Opcode(opcode), JvmInternalName(type))

        override fun visitFieldInsn(
            opcode: Int,
            owner: String,
            name: String,
            descriptor: String,
        ) = wrapper.visitFieldInsn(
            Opcode(opcode),
            JvmInternalName(owner),
            NES(name),
            Descriptor(descriptor),
        )

        override fun visitMethodInsn(
            opcode: Int,
            owner: String,
            name: String,
            descriptor: String,
            isInterface: Boolean,
        ) = wrapper.visitMethodInsn(
            Opcode(opcode),
            JvmInternalName(owner),
            NES(name),
            Descriptor(descriptor),
            isInterface,
        )

        override fun visitInvokeDynamicInsn(
            name: String,
            descriptor: String,
            bootstrapMethodHandle: Handle,
            vararg bootstrapMethodArguments: Any?,
        ) = wrapper.visitInvokeDynamicInsn(
            NES(name),
            Descriptor(descriptor),
            bootstrapMethodHandle,
            *bootstrapMethodArguments,
        )

        override fun visitJumpInsn(opcode: Int, label: Label) = wrapper.visitJumpInsn(Opcode(opcode), label)

        override fun visitLabel(label: Label) = wrapper.visitLabel(label)

        override fun visitLdcInsn(value: Any?) = wrapper.visitLdcInsn(value)

        override fun visitIincInsn(varIndex: Int, increment: Int) = wrapper.visitIincInsn(varIndex, increment)

        override fun visitTableSwitchInsn(
            min: Int,
            max: Int,
            dflt: Label,
            vararg labels: Label,
        ) = wrapper.visitTableSwitchInsn(min, max, dflt, *labels)

        override fun visitLookupSwitchInsn(
            dflt: Label,
            keys: IntArray?,
            labels: Array<Label>?,
        ) = wrapper.visitLookupSwitchInsn(dflt, keys, labels)

        override fun visitMultiANewArrayInsn(descriptor: String, numDimensions: Int) =
            wrapper.visitMultiANewArrayInsn(Descriptor(descriptor), numDimensions)

        override fun visitInsnAnnotation(
            typeRef: Int,
            typePath: TypePath?,
            descriptor: String,
            visible: Boolean,
        ) = typePath?.let { wrapper.visitInsnAnnotation(typeRef, it, Descriptor(descriptor), visible)?.underlying }

        override fun visitTryCatchBlock(
            start: Label,
            end: Label,
            handler: Label,
            type: String?,
        ) = wrapper.visitTryCatchBlock(
            start,
            end,
            handler,
            Type.getObjectType(JvmInternalName(type ?: "java/lang/Throwable")),
        )

        override fun visitTryCatchAnnotation(
            typeRef: Int,
            typePath: TypePath?,
            descriptor: String,
            visible: Boolean,
        ) = typePath?.let {
            wrapper
                .visitTryCatchAnnotation(
                    typeRef,
                    it,
                    Descriptor(descriptor),
                    visible,
                )?.underlying
        }

        override fun visitLocalVariable(
            name: String,
            descriptor: String,
            signature: String?,
            start: Label,
            end: Label,
            index: Int,
        ) = wrapper.visitLocalVariable(NES(name), Descriptor(descriptor), signature, start, end, index)

        override fun visitLocalVariableAnnotation(
            typeRef: Int,
            typePath: TypePath?,
            start: Array<Label>?,
            end: Array<Label>?,
            index: IntArray?,
            descriptor: String,
            visible: Boolean,
        ) = typePath?.let {
            wrapper
                .visitLocalVariableAnnotation(
                    typeRef,
                    it,
                    start,
                    end,
                    index,
                    Descriptor(descriptor),
                    visible,
                )?.underlying
        }

        override fun visitLineNumber(line: Int, start: Label) = wrapper.visitLineNumber(line, start)

        override fun visitMaxs(maxStack: Int, maxLocals: Int) = wrapper.visitMaxs(maxStack, maxLocals)

        override fun visitEnd() = wrapper.visitEnd()
    }
}

internal fun ASMMethodVisitor.toKettle(): MethodVisitor = MethodVisitor(this)
