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
 * class declaring the public member. A JDK superclass missing from [classBytes] (`java.lang.Enum` above an enum
 * of the input) is read from the running JVM.
 */
internal class ClassAccess(private val classBytes: (JvmInternalName) -> ByteArray?) {
    fun isTrusted(owner: JvmInternalName): Boolean = TRUSTED_PREFIXES.any { owner.startsWith(it) }

    fun isPublicClass(owner: JvmInternalName): Boolean =
        classBytes(owner)?.let { ClassReader(it).access.isPublic } ?: false

    /**
     * The owner is a public class and the first class or interface up its superclass chain and its superinterfaces
     * that declares the member declares it public, which is how the JVM resolves the reference. A class whose bytes
     * are unknown ends the walk as refused.
     */
    fun isPublicMember(
        owner: JvmInternalName,
        name: NonEmptyString,
        descriptor: Descriptor,
        isField: Boolean,
    ): Boolean {
        if (!isPublicClass(owner)) return false
        val pending = ArrayDeque(listOf(owner))
        val seen = mutableSetOf<JvmInternalName>()
        while (pending.isNotEmpty()) {
            val declaring = pending.removeFirst()
            if (!seen.add(declaring)) continue
            val bytes = bytesOf(declaring) ?: return false
            declaredAccess(bytes, name, descriptor, isField)?.let { return it.isPublic }
            if (declaring == OBJECT) continue
            val reader = ClassReader(bytes)
            pending += reader.superName
            pending += reader.interfaces
        }
        return false
    }

    private fun bytesOf(name: JvmInternalName): ByteArray? = classBytes(name) ?: platformBytesOf(name)

    private fun platformBytesOf(name: JvmInternalName): ByteArray? {
        if (PLATFORM_PREFIXES.none { name.startsWith(it) }) return null
        return ClassLoader.getPlatformClassLoader().getResourceAsStream("$name.class")?.use { it.readBytes() }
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
        val PLATFORM_PREFIXES = listOf("java/", "javax/")
        val TRUSTED_PREFIXES = PLATFORM_PREFIXES + "kotlin/"
        val OBJECT = JvmInternalName("java/lang/Object")
    }
}
