package dev.kettle.metadata

import dev.kettle.util.nn
import dev.kettle.util.nullable
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode

/**
 * The one place this module reads a JVM-level fact that `@Metadata` genuinely does not carry: `SourceFile`,
 * `InnerClasses` nesting/static-ness, `PermittedSubclasses`, `ACC_SYNTHETIC`/`ACC_BRIDGE` screening. Erased
 * descriptors / `@JvmName` / mangled names are not here — they are free off the metadata signature objects;
 * see `JvmSignatureFacts.kt`. [permittedSubclassesOf] feeds `KClassDecl.permittedSubclasses`, cross-checked
 * against `@Metadata`'s own sealed-subclass list by the mapper.
 */
object AsmClassFacts {
    /** [outerInternalName] the enclosing class's own JVM internal name; [innerSimpleName] the nested
     * class's simple name (`null` for a local/anonymous entry); [isStatic] whether the nesting is static. */
    data class Nesting(
        val outerInternalName: String,
        val innerSimpleName: String?,
        val isStatic: Boolean,
    )

    /** The `.kt` source file this class was compiled from, or `""` if it carries no `SourceFile` attribute
     * at all. Never throws. */
    fun sourceFileOf(node: ClassNode): String = node.sourceFile ?: ""

    /** The `InnerClasses` entry whose `.name` is this class's own internal name — `null` for a top-level
     * class (no matching entry) or a local/anonymous class (a matching entry with a `null` `.outerName`,
     * which this front-end does not model as nesting). */
    fun nestingOf(node: ClassNode): Nesting? = nullable {
        val entry = node.innerClasses?.firstOrNull { it.name == node.name }.nn()
        val outerName = entry.outerName.nn()
        Nesting(outerName, entry.innerName, (entry.access and Opcodes.ACC_STATIC) != 0)
    }

    /** Every nested/inner class's own internal name found in this class's `InnerClasses` table — the fallback
     * `KEnumEntry.hasBodyOverride` reads when `@Metadata` cannot distinguish a bodied enum entry. */
    fun innerClassNamesOf(node: ClassNode): List<String> = node.innerClasses.orEmpty().map { it.name }

    /** The `PermittedSubclasses` attribute (JEP 409, Java 17+), or an empty list when absent — never throws.
     * Feeds `KClassDecl.permittedSubclasses`, cross-checked against `@Metadata`'s own sealed-subclass list
     * by the mapper. */
    fun permittedSubclassesOf(node: ClassNode): List<String> = node.permittedSubclasses.orEmpty()

    /** Whether a member's `access` bitmask carries `ACC_SYNTHETIC` or `ACC_BRIDGE`. */
    fun isSyntheticOrBridge(access: Int): Boolean =
        (access and Opcodes.ACC_SYNTHETIC) != 0 || (access and Opcodes.ACC_BRIDGE) != 0
}
