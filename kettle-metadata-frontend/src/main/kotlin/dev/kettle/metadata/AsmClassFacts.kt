package dev.kettle.metadata

import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode

/**
 * The ONE place this module reads a JVM-level fact that `@Metadata` genuinely does not carry
 * (19-SPIKE-VERDICT.md §5 row 3: `SourceFile`, `InnerClasses` nesting/static-ness, `PermittedSubclasses`,
 * `ACC_SYNTHETIC`/`ACC_BRIDGE` screening). Erased descriptors / `@JvmName` / mangled names are NOT here —
 * they are free off the metadata signature objects; see [JvmSignatureFacts]. [permittedSubclassesOf] is
 * captured (EXTRACT-02 names `PermittedSubclasses` explicitly) but not yet CONSUMED by any mapping logic —
 * the primary, version-independent source for sealed subclasses is `KmClass.sealedSubclasses` (Audit 1);
 * this ASM cross-check becomes load-bearing in Phase 21 alongside the sealed-hierarchy construct itself.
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
    fun nestingOf(node: ClassNode): Nesting? {
        val entry = (node.innerClasses ?: emptyList()).firstOrNull { it.name == node.name } ?: return null
        val outerName = entry.outerName ?: return null
        return Nesting(outerName, entry.innerName, (entry.access and Opcodes.ACC_STATIC) != 0)
    }

    /** Every nested/inner class's own internal name found in this class's `InnerClasses` table — the fallback
     * `KEnumEntry.hasBodyOverride` (Phase 21) reads when `@Metadata` cannot distinguish a bodied enum entry. */
    fun innerClassNamesOf(node: ClassNode): List<String> = (node.innerClasses ?: emptyList()).map { it.name }

    /** The `PermittedSubclasses` attribute (JEP 409, Java 17+), or an empty list when absent — never throws.
     * NOT consumed by any mapping logic yet; `KmClass.sealedSubclasses` is the primary, version-independent
     * source (Audit 2) — this is a Phase-21 cross-check wired now, per EXTRACT-02's literal wording. */
    fun permittedSubclassesOf(node: ClassNode): List<String> = node.permittedSubclasses ?: emptyList()

    /** Whether a member's `access` bitmask carries `ACC_SYNTHETIC` or `ACC_BRIDGE`. */
    fun isSyntheticOrBridge(access: Int): Boolean = (access and Opcodes.ACC_SYNTHETIC) != 0 || (access and Opcodes.ACC_BRIDGE) != 0
}
