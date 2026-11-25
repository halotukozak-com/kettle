package halotukozak.kettle.emitter.stdlib

import halotukozak.kettle.emitter.model.QualifiedRef
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.substringAfterLast
import halotukozak.kettle.util.substringBeforeLast
import halotukozak.kettle.util.toNonEmpty
import tastyquery.Contexts
import tastyquery.Symbols
import tastyquery.jdk.ClasspathLoaders
import java.net.URI
import java.nio.file.FileSystems
import java.nio.file.Path

/**
 * Read-only view over a real Scala 3 standard library, used to confirm the shape of every external
 * reference the emitter writes.
 *
 * Nothing here ends up in the emitted bytes except a dotted name split into package and simple name —
 * TASTY resolves external references by name at the consumer's unpickling time. What the lookup buys is
 * *correctness of that name*, plus arity and trait-ness the pickler would otherwise have to guess.
 */
internal class StdlibSymbols private constructor(
    private val context: Contexts.Context,
    private val classpathSize: Int
) {
    /** Resolves [ref] into a verified shape, or throws [StdlibResolutionException]. */
    internal fun resolve(ref: QualifiedRef): ResolvedStdlibRef {
        val symbol = try {
            lookup(ref.dottedName)
        } catch (e: Throwable) {
            throw StdlibResolutionException(ref.dottedName, classpathSize, e)
        }
        val owner = symbol.owner()
            ?: throw StdlibResolutionException(ref.dottedName, classpathSize)
        require(owner is Symbols.PackageSymbol) {
            "only package-owned stdlib references are supported; '${ref.dottedName}' is owned by $owner"
        }
        val dotted = symbol.displayFullName().toNonEmpty()
        return ResolvedStdlibRef(
            dottedName = dotted,
            packageName = dotted.substringBeforeLast('.'),
            simpleName = dotted.substringAfterLast('.'),
            typeParamCount = symbol.typeParams().size(),
            isTrait = symbol.isTrait(),
            requestedName = ref.dottedName,
        )
    }

    private fun lookup(dottedName: NonEmptyString): Symbols.ClassSymbol = when (dottedName.toString()) {
        "scala.Any" -> context.defn().AnyClass()

        // `scala.AnyRef` is a type alias for java.lang.Object in Scala 3; there is no AnyRef class
        // symbol to find, and dotc itself pickles java.lang.Object. Verified during planning.
        "scala.AnyRef", "java.lang.Object" -> context.defn().ObjectClass()

        "scala.AnyVal" -> context.defn().AnyValClass()

        "scala.Unit" -> context.defn().UnitClass()

        "scala.Product" -> context.defn().ProductClass()

        "java.lang.String" -> context.defn().StringClass()

        else -> context.findTopLevelClass(dottedName.toString())
    }

    companion {
        /** The JDK's own `java.base` module, required to resolve `java.lang.*`. */
        internal fun javaBaseModulePath(): Path =
            FileSystems.getFileSystem(URI.create("jrt:/")).getPath("modules", "java.base")

        /**
         * Opens a resolver over [classpathEntries].
         *
         * Pass the WHOLE Scala oracle classpath, not just a single library jar: on the 3.3.8 leg the
         * stdlib is split across scala3-library_3 and scala-library 2.13, and on the 3.8.4 leg
         * scala3-library_3 is an empty shim whose real content lives in `org.scala-lang:scala-library`.
         * Passing a subset resolves `scala.Any` fine and then fails on `scala.Product` — measured
         * directly.
         */
        internal fun open(classpathEntries: List<Path>): StdlibSymbols {
            // NOTE: must be `classpathEntries + listOf(javaBaseModulePath())`, not `+ javaBaseModulePath()`.
            // `java.nio.file.Path` implements `Iterable<Path>` over its own name segments, so the
            // single-element overload of `+` is ambiguous with the Iterable-flattening one; Kotlin silently
            // picks the latter, splitting the module path into bogus root-relative segments instead of
            // appending it as one classpath entry (documented in TastyInspector.kt).
            val paths = (classpathEntries + listOf(javaBaseModulePath())).distinct()
            val classpath = ClasspathLoaders.read(paths.toScalaList())
            return StdlibSymbols(Contexts.Context.initialize(classpath), paths.size)
        }
    }
}
