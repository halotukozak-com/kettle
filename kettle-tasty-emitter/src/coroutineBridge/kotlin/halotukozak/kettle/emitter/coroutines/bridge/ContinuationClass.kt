package halotukozak.kettle.emitter.coroutines.bridge

import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.JvmTypes
import org.jetbrains.kotlin.codegen.ClassBuilder
import org.jetbrains.org.objectweb.asm.AnnotationVisitor
import org.jetbrains.org.objectweb.asm.ClassWriter
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type
import java.lang.reflect.Proxy

/**
 * The class a state machine keeps its label, its resumption result and the values it spills in. The transformer
 * only asks its [builder] for the name of the class and for each spill field; [generate] writes the class, whose
 * `invokeSuspend` re-enters the transformed method through [helperName].
 */
internal class ContinuationClass(
    private val name: String,
    private val helperOwner: String,
    private val helperName: String,
    private val layout: HostLayout,
) {
    private val spillFields = linkedMapOf<String, String>()
    private val annotations = mutableListOf<RecordedAnnotation>()
    private val owner = Type.getObjectType(helperOwner)
    private val continuation = Type.getObjectType(JvmTypes.CONTINUATION.toString())
    private val objectType = Type.getObjectType(JvmTypes.OBJECT.toString())
    private val invokeDescriptor = Type.getMethodDescriptor(objectType, objectType)
    private val result = JvmNames.CONTINUATION_RESULT_FIELD.toString()
    private val label = JvmNames.CONTINUATION_LABEL_FIELD.toString()
    private val outer = JvmNames.OUTER_INSTANCE_FIELD.toString()

    val builder: ClassBuilder = Proxy.newProxyInstance(
        ClassBuilder::class.java.classLoader,
        arrayOf(ClassBuilder::class.java),
    ) { _, method, arguments ->
        when (method.name) {
            "getThisName" -> name

            "newField" -> {
                spillFields[arguments[FIELD_NAME_ARGUMENT] as String] = arguments[FIELD_TYPE_ARGUMENT] as String
                null
            }

            "newAnnotation" -> RecordedAnnotation(arguments[0] as String).also { annotations += it }

            else -> null
        }
    } as ClassBuilder

    fun generate(): ByteArray {
        val writer = ClassWriter(ClassWriter.COMPUTE_MAXS)
        writer.visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SYNTHETIC,
            name,
            null,
            JvmTypes.CONTINUATION_IMPL.toString(),
            null,
        )
        for (annotation in annotations) {
            val target = writer.visitAnnotation(annotation.descriptor, true)
            annotation.replayOn(target)
            target.visitEnd()
        }
        writer.visitField(0, result, objectType.descriptor, null, null)
        writer.visitField(0, label, Type.INT_TYPE.descriptor, null, null)
        for ((fieldName, descriptor) in spillFields) writer.visitField(0, fieldName, descriptor, null, null)
        if (!layout.isStatic) writer.visitField(0, outer, owner.descriptor, null, null)
        writeConstructor(writer.visitMethod(0, CONSTRUCTOR, constructorDescriptor(), null, null))
        writeInvokeSuspend(writer.visitMethod(INVOKE_ACCESS, invokeSuspend, invokeDescriptor, null, null))
        writer.visitEnd()
        return writer.toByteArray()
    }

    private fun constructorDescriptor(): String = Type
        .getMethodDescriptor(
            Type.VOID_TYPE,
            *listOfNotNull(owner.takeUnless { layout.isStatic }, continuation).toTypedArray(),
        )

    private fun writeConstructor(code: MethodVisitor) {
        code.visitCode()
        if (!layout.isStatic) {
            code.visitVarInsn(Opcodes.ALOAD, 0)
            code.visitVarInsn(Opcodes.ALOAD, 1)
            code.visitFieldInsn(Opcodes.PUTFIELD, name, outer, owner.descriptor)
        }
        code.visitVarInsn(Opcodes.ALOAD, 0)
        code.visitVarInsn(Opcodes.ALOAD, if (layout.isStatic) 1 else 2)
        code.visitMethodInsn(
            Opcodes.INVOKESPECIAL,
            JvmTypes.CONTINUATION_IMPL.toString(),
            CONSTRUCTOR,
            Type.getMethodDescriptor(Type.VOID_TYPE, continuation),
            false,
        )
        code.visitInsn(Opcodes.RETURN)
        code.visitMaxs(0, 0)
        code.visitEnd()
    }

    private fun writeInvokeSuspend(code: MethodVisitor) {
        code.visitCode()
        code.visitVarInsn(Opcodes.ALOAD, 0)
        code.visitVarInsn(Opcodes.ALOAD, 1)
        code.visitFieldInsn(Opcodes.PUTFIELD, name, result, objectType.descriptor)
        code.visitVarInsn(Opcodes.ALOAD, 0)
        code.visitInsn(Opcodes.DUP)
        code.visitFieldInsn(Opcodes.GETFIELD, name, label, Type.INT_TYPE.descriptor)
        code.visitLdcInsn(Int.MIN_VALUE)
        code.visitInsn(Opcodes.IOR)
        code.visitFieldInsn(Opcodes.PUTFIELD, name, label, Type.INT_TYPE.descriptor)
        if (!layout.isStatic) {
            code.visitVarInsn(Opcodes.ALOAD, 0)
            code.visitFieldInsn(Opcodes.GETFIELD, name, outer, owner.descriptor)
        }
        for (argument in layout.arguments) code.visitInsn(defaultValueOf(argument))
        code.visitVarInsn(Opcodes.ALOAD, 0)
        repeat(layout.evidenceCount) { code.visitInsn(Opcodes.ACONST_NULL) }
        for (argument in layout.trailing) code.visitInsn(defaultValueOf(argument))
        code.visitMethodInsn(
            if (layout.isStatic) Opcodes.INVOKESTATIC else Opcodes.INVOKEVIRTUAL,
            helperOwner,
            helperName,
            layout.descriptor,
            false,
        )
        code.visitInsn(Opcodes.ARETURN)
        code.visitMaxs(0, 0)
        code.visitEnd()
    }

    private fun defaultValueOf(type: Type): Int = when (type.sort) {
        Type.LONG -> Opcodes.LCONST_0
        Type.DOUBLE -> Opcodes.DCONST_0
        Type.FLOAT -> Opcodes.FCONST_0
        Type.OBJECT, Type.ARRAY -> Opcodes.ACONST_NULL
        else -> Opcodes.ICONST_0
    }

    /** An annotation kotlinc builds on the continuation class (`@DebugMetadata`), kept to be written onto the class. */
    private class RecordedAnnotation(val descriptor: String) : AnnotationVisitor(Opcodes.API_VERSION) {
        private val values = mutableListOf<Pair<String?, Any?>>()

        override fun visit(name: String?, value: Any?) {
            values += name to value
        }

        override fun visitArray(name: String?): AnnotationVisitor {
            val elements = RecordedAnnotation(descriptor)
            values += name to elements
            return elements
        }

        fun replayOn(target: AnnotationVisitor) {
            for ((name, value) in values) {
                if (value is RecordedAnnotation) {
                    val array = target.visitArray(name)
                    value.replayOn(array)
                    array.visitEnd()
                } else {
                    target.visit(name, value)
                }
            }
        }
    }

    private companion object {
        val CONSTRUCTOR = JvmNames.CONSTRUCTOR.toString()
        const val INVOKE_ACCESS = Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL
        val invokeSuspend = JvmNames.INVOKE_SUSPEND.toString()
        const val FIELD_NAME_ARGUMENT = 2
        const val FIELD_TYPE_ARGUMENT = 3
    }
}
