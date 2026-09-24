package dev.kettle.testkit

import tastyquery.Contexts
import tastyquery.Symbols
import tastyquery.jdk.ClasspathLoaders
import java.net.URI
import java.nio.file.FileSystems
import java.nio.file.Path

/**
 * Read-only semantic view over a set of classpath entries, backed by tasty-query.
 *
 * Tier 1/2 of the verification pyramid: this is how emitted TASTY is inspected structurally
 * and semantically without involving a full compiler run.
 */
class TastyInspector private constructor(val context: Contexts.Context) {
    /** Resolves a top-level class by fully-qualified name, e.g. "com.example.Foo". Throws if absent. */
    fun topLevelClass(fqn: String): Symbols.ClassSymbol = context.findTopLevelClass(fqn)

    /** Resolves the module (companion object) class for [fqn]. Throws if absent. */
    fun moduleClass(fqn: String): Symbols.ClassSymbol = context.findTopLevelModuleClass(fqn)

    /** Declared member names of [cls], in declaration order. */
    fun declaredNames(cls: Symbols.ClassSymbol): List<String> =
        cls.declarations(context).toKotlinList().map { it.name().toString() }

    /** String rendering of [cls]'s parent types — sufficient for asserting hierarchy linkage. */
    fun parentNames(cls: Symbols.ClassSymbol): List<String> = cls.parents(context).toKotlinList().map { it.toString() }

    /** Erased signed names of every term member of [cls] declared as [name], in declaration order. */
    fun signedNamesOf(cls: Symbols.ClassSymbol, name: String): List<String> =
        cls.declarations(context).toKotlinList()
            .filterIsInstance<Symbols.TermSymbol>()
            .filter { it.name().toString() == name }
            .map { it.signedName(context).toString() }

    companion object {
        /** The JDK's own `java.base` module, required for resolving java.lang.* references. */
        fun javaBaseModulePath(): Path = FileSystems.getFileSystem(URI.create("jrt:/")).getPath("modules", "java.base")

        /**
         * Opens an inspector over [entries] (directories of .tasty/.class output and/or jars).
         * The JDK's java.base module is always appended.
         */
        fun open(entries: List<Path>): TastyInspector {
            // NOTE: must be `entries + listOf(javaBaseModulePath())`, not `entries + javaBaseModulePath()`.
            // `java.nio.file.Path` implements `Iterable<Path>` (its own name segments), so the
            // single-element overload of `+` is ambiguous with the Iterable-flattening one; Kotlin
            // silently picks the latter, splitting "modules/java.base" into two bogus root-relative
            // entries ("modules", "java.base") instead of appending it as a single classpath entry.
            val paths = (entries + listOf(javaBaseModulePath())).distinct()
            val classpath = ClasspathLoaders.read(paths.toScalaList())
            return TastyInspector(Contexts.Context.initialize(classpath))
        }
    }
}
