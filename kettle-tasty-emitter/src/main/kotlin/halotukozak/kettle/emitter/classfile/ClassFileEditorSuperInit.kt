package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.classfile.ClassFileEditor.SuperCtorArg
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES

internal fun MethodVisitor.loadSuperInitArg(arg: SuperCtorArg) = when (arg) {
    is SuperCtorArg.ConstNull -> visitInsn(Opcode.ACONST_NULL)
    is SuperCtorArg.HostGetter -> loadHostGetter(arg)
    is SuperCtorArg.HostStaticAccessor -> loadHostStaticAccessor(arg)
    is SuperCtorArg.HostPrivateField -> loadHostPrivateField(arg)
}

private fun MethodVisitor.loadHostGetter(arg: SuperCtorArg.HostGetter) {
    visitFieldInsn(
        Opcode.GETSTATIC,
        arg.hostInternalName,
        JvmNames.INSTANCE,
        Descriptor("L${arg.hostInternalName};"),
    )
    visitMethodInsn(
        Opcode.INVOKEVIRTUAL,
        arg.hostInternalName,
        arg.getterName,
        arg.descriptor.asNoArgMethodDescriptor(),
        false,
    )
}

private fun MethodVisitor.loadHostStaticAccessor(arg: SuperCtorArg.HostStaticAccessor) {
    visitFieldInsn(
        Opcode.GETSTATIC,
        arg.hostInternalName,
        JvmNames.INSTANCE,
        Descriptor("L${arg.hostInternalName};"),
    )
    visitMethodInsn(
        Opcode.INVOKESTATIC,
        arg.ownerInternalName,
        arg.accessorName,
        Descriptor("(L${arg.paramInternalName};)${arg.descriptor}"),
        false,
    )
}

private fun MethodVisitor.loadHostPrivateField(arg: SuperCtorArg.HostPrivateField) {
    visitLdcInsn(Type.getObjectType(arg.ownerInternalName))
    visitLdcInsn(arg.fieldName)
    visitMethodInsn(
        Opcode.INVOKEVIRTUAL,
        JvmInternalName("java/lang/Class"),
        NES("getDeclaredField"),
        Descriptor("(Ljava/lang/String;)Ljava/lang/reflect/Field;"),
        false,
    )
    visitInsn(Opcode.DUP)
    visitInsn(Opcode.ICONST_1)
    visitMethodInsn(
        Opcode.INVOKEVIRTUAL,
        JvmInternalName("java/lang/reflect/Field"),
        NES("setAccessible"),
        Descriptor("(Z)V"),
        false,
    )
    visitFieldInsn(
        Opcode.GETSTATIC,
        arg.hostInternalName,
        JvmNames.INSTANCE,
        Descriptor("L${arg.hostInternalName};"),
    )
    visitMethodInsn(
        Opcode.INVOKEVIRTUAL,
        JvmInternalName("java/lang/reflect/Field"),
        NES("get"),
        Descriptor("(Ljava/lang/Object;)Ljava/lang/Object;"),
        false,
    )
    visitTypeInsn(Opcode.CHECKCAST, Type.getType(arg.descriptor).internalName)
}
