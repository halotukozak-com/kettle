@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.Label

/**
 * The "is this member overridden" checks of [root], answered once per receiver class. Each checked method gets a
 * static `ClassValue` on a synthetic sibling class of [root], so a repeated call does no reflection and a receiver
 * class is not kept alive by the cache.
 */
internal class OverrideChecks(private val root: JvmInternalName) {
    val holderInternalName = JvmInternalName("$root\$kettleOverrides")
    private val fields = mutableMapOf<Pair<String, String>, NonEmptyString>()

    fun isEmpty(): Boolean = fields.isEmpty()

    /**
     * Jumps to [elsewhere] unless a virtual call of [name] with [descriptor]'s parameters on `this` resolves to a
     * method declared by [root], that is, unless no subclass or implementor overrides it.
     */
    fun MethodVisitor.emitJumpIfOverridden(
        name: NonEmptyString,
        descriptor: Descriptor,
        elsewhere: Label,
    ) {
        val field = fields.getOrPut("$name" to "$descriptor") { NES("check${fields.size}") }
        visitFieldInsn(Opcode.GETSTATIC, holderInternalName, field, CLASS_VALUE_DESCRIPTOR)
        visitVarInsn(Opcode.ALOAD, 0)
        visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            JvmTypes.OBJECT,
            NES("getClass"),
            Descriptor("()Ljava/lang/Class;"),
            false,
        )
        visitMethodInsn(
            Opcode.INVOKEVIRTUAL,
            CLASS_VALUE,
            NES("get"),
            Descriptor("(Ljava/lang/Class;)Ljava/lang/Object;"),
            false,
        )
        visitTypeInsn(Opcode.CHECKCAST, BOOLEAN)
        visitMethodInsn(Opcode.INVOKEVIRTUAL, BOOLEAN, NES("booleanValue"), Descriptor("()Z"), false)
        visitJumpInsn(Opcode.IFNE, elsewhere)
    }

    /** The class file of the holder; call once every check has been emitted. */
    fun holderClassBytes(): ByteArray = with(
        ClassWriter(
            ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS,
            commonSuperClass = { _, _ -> JvmTypes.OBJECT },
        ),
    ) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.FINAL or AccessFlag.SUPER or AccessFlag.SYNTHETIC,
            holderInternalName,
            superName = CLASS_VALUE,
        )
        val instanceField = AccessFlag.PRIVATE or AccessFlag.FINAL
        visitField(instanceField, METHOD_NAME, JvmTypes.STRING_DESCRIPTOR)
        visitField(instanceField, METHOD_DESCRIPTOR, JvmTypes.STRING_DESCRIPTOR)
        for (field in fields.values) {
            visitField(AccessFlag.STATIC or AccessFlag.FINAL, field, CLASS_VALUE_DESCRIPTOR)
        }
        emitConstructor()
        emitClassInitializer()
        emitComputeValue()
        visitEnd()
        toByteArray()
    }

    private fun ClassWriter.emitConstructor() {
        val descriptor = Descriptor("(Ljava/lang/String;Ljava/lang/String;)V")
        visitMethod(AccessFlag.PRIVATE, CONSTRUCTOR_NAME, descriptor)?.run {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, CLASS_VALUE, CONSTRUCTOR_NAME, JvmNames.NO_ARG_VOID_DESCRIPTOR, false)
            for ([slot, field] in [METHOD_NAME, METHOD_DESCRIPTOR].withIndex()) {
                visitVarInsn(Opcode.ALOAD, 0)
                visitVarInsn(Opcode.ALOAD, slot + 1)
                visitFieldInsn(Opcode.PUTFIELD, holderInternalName, field, JvmTypes.STRING_DESCRIPTOR)
            }
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
    }

    private fun ClassWriter.emitClassInitializer() {
        visitMethod(AccessFlag.STATIC, JvmNames.CLINIT, JvmNames.NO_ARG_VOID_DESCRIPTOR)?.run {
            visitCode()
            for ([method, field] in fields) {
                visitTypeInsn(Opcode.NEW, holderInternalName)
                visitInsn(Opcode.DUP)
                visitLdcInsn(method.first)
                visitLdcInsn(method.second)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    holderInternalName,
                    CONSTRUCTOR_NAME,
                    Descriptor("(Ljava/lang/String;Ljava/lang/String;)V"),
                    false,
                )
                visitFieldInsn(Opcode.PUTSTATIC, holderInternalName, field, CLASS_VALUE_DESCRIPTOR)
            }
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
    }

    /** `type.getMethod(name, <parameters of descriptor>).getDeclaringClass() != root`. */
    private fun ClassWriter.emitComputeValue() {
        val access = AccessFlag.PROTECTED
        visitMethod(access, NES("computeValue"), Descriptor("(Ljava/lang/Class;)Ljava/lang/Object;"))?.run {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 1)
            visitVarInsn(Opcode.ALOAD, 0)
            visitFieldInsn(Opcode.GETFIELD, holderInternalName, METHOD_NAME, JvmTypes.STRING_DESCRIPTOR)
            visitVarInsn(Opcode.ALOAD, 0)
            visitFieldInsn(Opcode.GETFIELD, holderInternalName, METHOD_DESCRIPTOR, JvmTypes.STRING_DESCRIPTOR)
            visitLdcInsn(Type.getObjectType(root))
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                JvmTypes.CLASS,
                NES("getClassLoader"),
                Descriptor("()Ljava/lang/ClassLoader;"),
                false,
            )
            visitMethodInsn(
                Opcode.INVOKESTATIC,
                JvmTypes.METHOD_TYPE,
                NES("fromMethodDescriptorString"),
                Descriptor("(Ljava/lang/String;Ljava/lang/ClassLoader;)Ljava/lang/invoke/MethodType;"),
                false,
            )
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                JvmTypes.METHOD_TYPE,
                NES("parameterArray"),
                Descriptor("()[Ljava/lang/Class;"),
                false,
            )
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                JvmTypes.CLASS,
                NES("getMethod"),
                Descriptor("(Ljava/lang/String;[Ljava/lang/Class;)Ljava/lang/reflect/Method;"),
                false,
            )
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                JvmInternalName("java/lang/reflect/Method"),
                NES("getDeclaringClass"),
                Descriptor("()Ljava/lang/Class;"),
                false,
            )
            visitLdcInsn(Type.getObjectType(root))
            val inherited = Label()
            visitJumpInsn(Opcode.IF_ACMPEQ, inherited)
            visitFieldInsn(Opcode.GETSTATIC, BOOLEAN, NES("TRUE"), BOOLEAN_DESCRIPTOR)
            visitInsn(Opcode.ARETURN)
            visitLabel(inherited)
            visitFieldInsn(Opcode.GETSTATIC, BOOLEAN, NES("FALSE"), BOOLEAN_DESCRIPTOR)
            visitInsn(Opcode.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
    }

    companion {
        private val CLASS_VALUE = JvmInternalName("java/lang/ClassValue")
        private val BOOLEAN = JvmInternalName("java/lang/Boolean")
        private val CLASS_VALUE_DESCRIPTOR = Descriptor("Ljava/lang/ClassValue;")
        private val BOOLEAN_DESCRIPTOR = Descriptor("Ljava/lang/Boolean;")
        private val METHOD_NAME = NES("methodName")
        private val METHOD_DESCRIPTOR = NES("methodDescriptor")
    }
}
