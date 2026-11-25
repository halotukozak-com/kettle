package halotukozak.kettle.emitter.reified

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.abort

/**
 * Decides whether bytecode copied out of the input into another class may still reach a class or member:
 * platform, `javax` and kotlin stdlib classes always can, anything else only when [classBytes] shows a public
 * class declaring the public member.
 */
internal class ClassAccess(private val classBytes: (JvmInternalName) -> ByteArray?) {
    fun isTrusted(owner: JvmInternalName): Boolean = TRUSTED_PREFIXES.any { owner.startsWith(it) }

    fun isPublicClass(owner: JvmInternalName): Boolean =
        classBytes(owner)?.let { ClassReader(it).access.isPublic } ?: false

    /**
     * The owner is a public class and the first class up its superclass chain that declares the member
     * declares it public, which is how the JVM resolves the reference. A class whose bytes are unknown
     * ends the walk as refused.
     */
    fun isPublicMember(
        owner: JvmInternalName,
        name: NonEmptyString,
        descriptor: Descriptor,
        isField: Boolean,
    ): Boolean {
        if (!isPublicClass(owner)) return false
        var declaring: JvmInternalName = owner
        while (true) {
            val bytes = classBytes(declaring) ?: return false
            declaredAccess(bytes, name, descriptor, isField)?.let { return it.isPublic }
            if (declaring == OBJECT) return false
            declaring = ClassReader(bytes).superName
        }
    }

    private fun declaredAccess(
        bytes: ByteArray,
        name: NonEmptyString,
        descriptor: Descriptor,
        isField: Boolean,
    ): AccessFlag? {
        var found: AccessFlag? = null
        ClassReader(bytes).visit(
            onField = { access, n, d ->
                if (isField && n == name && d == descriptor) {
                    found = access
                    abort()
                }
            },
            onMethod = { access, n, d ->
                if (!isField && n == name && d == descriptor) {
                    found = access
                    abort()
                }
            },
        )
        return found
    }

    private companion object {
        val TRUSTED_PREFIXES = listOf("java/", "javax/", "kotlin/")
        val OBJECT = JvmInternalName("java/lang/Object")
    }
}
