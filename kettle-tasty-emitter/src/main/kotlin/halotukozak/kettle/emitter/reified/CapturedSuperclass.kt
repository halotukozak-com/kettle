package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.FieldVisitor
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.ParsingOptions
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/**
 * Recognizes the class kotlinc writes for an object expression `object : Super<T>() {}` inside an inline function
 * with a reified `T`: a class with no fields, no interfaces, one no-argument constructor and nothing else, whose
 * generic superclass is `Super<T>` with the type variable of the reified parameter. The library reads the type back
 * from that generic superclass, so a copy of the function can carry the type of a call site only by instantiating
 * a copy of this class with the generic superclass rewritten (`kettle-runtime`'s `CapturedClasses`).
 */
internal object CapturedSuperclass {
    private val SIGNATURE = Regex("""L([^<;>]+)<T[^;<>]+;>;""")
    private val CONSTRUCTOR = NES("<init>")

    /** The superclass of the class in [bytes] when it has that shape, else null. */
    fun of(bytes: ByteArray): JvmInternalName? {
        var fromSignature: String? = null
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
                    fromSignature = signature?.let { SIGNATURE.matchEntire(it)?.groupValues?.get(1) }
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
                    if (name != CONSTRUCTOR || descriptor.toString() != "()V") plain = false
                    return null
                }
            },
            ParsingOptions.SKIP_DEBUG or ParsingOptions.SKIP_FRAMES,
        )
        return declared?.takeIf { plain && it.toString() == fromSignature }
    }
}
