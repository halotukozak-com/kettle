package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.FieldVisitor
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.ParsingOptions
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.Handle
import org.objectweb.asm.Label

/**
 * Recognizes the class kotlinc writes for an object expression `object : Super<T>() {}` inside an inline function
 * with a reified `T`: a class with no fields, no interfaces, one no-argument constructor and nothing else, whose
 * generic superclass is `Super<T>` with the type variable of the reified parameter. The library reads the type back
 * from that generic superclass, so the copy of the function takes the object from its caller, which creates it where
 * the type is known, and the `new` of this class is replaced by that argument.
 */
internal object CapturedSuperclass {
    /** `aload_0`, `invokespecial` of the superclass constructor and `return`. */
    private const val BARE_CONSTRUCTOR_INSTRUCTIONS = 3

    private val SIGNATURE = Regex("""L([^<;>]+)<T([^;<>]+);>;""")

    /** The superclass of a class of that shape and the name of the type variable it is applied to. */
    data class Captured(val superclass: JvmInternalName, val typeVariable: NonEmptyString)

    /** The superclass of the class in [bytes] and its type variable when it has that shape, else null. */
    fun of(bytes: ByteArray): Captured? {
        var fromSignature: String? = null
        var typeVariable: String? = null
        var declared: JvmInternalName? = null
        var plain = true
        ClassReader(bytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visit(
                    version: ClassFileVersion,
                    access: AccessFlag,
                    name: JvmInternalName,
                    signature: String?,
                    superName: JvmInternalName?,
                    interfaces: List<JvmInternalName>,
                ) {
                    val match = signature?.let { SIGNATURE.matchEntire(it) }
                    fromSignature = match?.groupValues?.get(1)
                    typeVariable = match?.groupValues?.get(2)
                    declared = superName
                    if (interfaces.isNotEmpty()) plain = false
                }

                override fun visitField(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? {
                    plain = false
                    return null
                }

                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    if (name != CONSTRUCTOR_NAME || descriptor != JvmNames.NO_ARG_VOID_DESCRIPTOR) {
                        plain = false
                        return null
                    }
                    return object : MethodVisitor(APIVersion.ASM9) {
                        private var instructions = 0

                        override fun visitVarInsn(opcode: Opcode, varIndex: Int) {
                            instructions++
                        }

                        override fun visitMethodInsn(
                            opcode: Opcode,
                            owner: JvmInternalName,
                            name: NonEmptyString,
                            descriptor: Descriptor,
                            isInterface: Boolean,
                        ) {
                            instructions++
                        }

                        override fun visitInsn(opcode: Opcode) {
                            instructions++
                        }

                        override fun visitFieldInsn(
                            opcode: Opcode,
                            owner: JvmInternalName,
                            name: NonEmptyString,
                            descriptor: Descriptor,
                        ) {
                            plain = false
                        }

                        override fun visitLdcInsn(value: Any?) {
                            plain = false
                        }

                        override fun visitTypeInsn(opcode: Opcode, typeName: JvmInternalName) {
                            plain = false
                        }

                        override fun visitIntInsn(opcode: Opcode, operand: Int) {
                            plain = false
                        }

                        override fun visitJumpInsn(opcode: Opcode, label: Label) {
                            plain = false
                        }

                        override fun visitInvokeDynamicInsn(
                            name: NonEmptyString,
                            descriptor: Descriptor,
                            bootstrapMethodHandle: Handle?,
                            vararg bootstrapMethodArguments: Any?,
                        ) {
                            plain = false
                        }

                        override fun visitEnd() {
                            if (instructions != BARE_CONSTRUCTOR_INSTRUCTIONS) plain = false
                        }
                    }
                }
            },
            ParsingOptions.SKIP_DEBUG or ParsingOptions.SKIP_FRAMES,
        )
        val superclass = declared?.takeIf { plain && it.toString() == fromSignature } ?: return null
        return typeVariable?.let { Captured(superclass, NES(it)) }
    }
}
