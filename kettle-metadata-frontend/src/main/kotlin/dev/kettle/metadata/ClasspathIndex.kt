@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.metadata

import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString
import dev.kettle.util.asInstanceOf
import dev.kettle.util.assumeNotNull
import dev.kettle.util.nullable
import dev.kettle.util.removeSuffix
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile
import kotlin.metadata.ClassKind
import kotlin.metadata.KmClass
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.kind
import kotlin.streams.asSequence

/** Where a `.class` entry physically lives: a jar entry, or a file under an exploded directory root. */
data class ClassLocation(val root: Path, val entryName: NonEmptyString)

/**
 * A classifier resolved off an N-root classpath. `isInterface` (the class-vs-interface question) is
 * answered by: `KmClass.kind` is authoritative for a Kotlin-authored classifier (no ASM read needed); ASM
 * `ACC_INTERFACE` is the fallback only for a `@Metadata`-less (Java-authored, or metadata-stripped)
 * classifier.
 */
sealed interface ResolvedClassifier {
    val internalName: NonEmptyString
    val isInterface: Boolean
    val classFile: KotlinClassFile

    data class KotlinAuthored(
        override val internalName: NonEmptyString,
        val kmClass: KmClass,
        override val classFile: KotlinClassFile,
    ) : ResolvedClassifier {
        override val isInterface: Boolean get() = kmClass.kind == ClassKind.INTERFACE
    }

    data class JavaOrMetadataless(override val internalName: NonEmptyString, override val classFile: KotlinClassFile) :
        ResolvedClassifier {
        override val isInterface: Boolean get() = classFile.node.isInterfaceFlag
    }
}

/**
 * Indexes every `.class` entry across N classpath roots (jars and/or exploded directories) up front — one
 * table-of-contents pass per root, no `.class` bytes read at index time. Resolution itself stays lazy and
 * memoized: [resolve] only reads and parses a classifier's bytes the first time something references it.
 *
 * `resolve` never throws for an unresolved name — it returns `null`. Pairing that `null` with a
 * [MetadataDiagnostics.skip] call naming the missing classifier is the caller's job, not this index's.
 *
 * `kotlin/Any` is kept resolvable like any other classifier here — the extractor is the one that filters
 * the implicit `kotlin/Any` supertype rather than resolving it, mirroring `IrModuleExtractor`'s own rule.
 */
class ClasspathIndex private constructor(
    private val entries: Map<NonEmptyString, ClassLocation>,
    val roots: List<Path>,
    val duplicates: List<NonEmptyString>,
) {
    private val cache = ConcurrentHashMap<NonEmptyString, Optional<ResolvedClassifier>>()

    /** Every internal name indexed under [root], sorted and deterministic. */
    fun internalNames(root: Path): List<NonEmptyString> = entries.filterValues { it.root == root }.keys.sorted()

    /** Raw `.class` bytes for [internalName], or `null` if it was never indexed. */
    fun bytesOf(internalName: NonEmptyString): ByteArray? = entries[internalName]?.let(::readBytes)

    /** Resolves [internalName] via [MetadataReader], memoized. Never throws — `null` means unresolved. */
    fun resolve(internalName: NonEmptyString): ResolvedClassifier? = cache
        .computeIfAbsent(internalName) { name ->
            Optional.ofNullable(resolveUncached(name))
        }.orElse(null)

    /** Convenience over [resolve] for the common "I just need the `KmClass`" case. */
    fun kmClassOf(internalName: NonEmptyString): KmClass? =
        resolve(internalName).asInstanceOf<ResolvedClassifier.KotlinAuthored>()?.kmClass

    private fun resolveUncached(internalName: NonEmptyString): ResolvedClassifier? = nullable {
        val bytes = bytesOf(internalName) ?: bootstrapBytesOf(internalName)
        assumeNotNull(bytes)
        val classFile = MetadataReader.read(bytes)
        return when (val metadata = classFile.metadata) {
            is KotlinClassMetadata.Class -> ResolvedClassifier.KotlinAuthored(internalName, metadata.kmClass, classFile)
            else -> ResolvedClassifier.JavaOrMetadataless(internalName, classFile)
        }
    }

    /**
     * A genuinely real JDK class -- `java/` or `javax/` only, deliberately narrow -- is never packaged into
     * any jar this project's own `classpath` roots would carry (the JDK ships no `rt.jar`; its own classes
     * live in the run-time image's `java.base` module), yet a plain, arbitrary published Kotlin jar
     * routinely extends/references one directly. Rather than a per-classifier name guess at `isInterface`
     * (unsafe -- `java.util.Comparator` is an interface, `java.lang.RuntimeException` is not), this reads a
     * genuine, real classfile off the currently running JVM's own platform classloader (which always has
     * `java.base` etc. on it, regardless of what jars this index was built from) through the exact same
     * [MetadataReader.read] pipeline every other entry uses -- so
     * [ResolvedClassifier.JavaOrMetadataless.isInterface]'s ASM `ACC_INTERFACE` read is exactly as
     * authoritative as it is for any indexed jar entry. Scoped to `java/`/`javax/` only: a name outside those
     * prefixes (e.g. an incomplete third-party classpath) must still diagnose as genuinely unresolved, never
     * silently paper over a real classpath gap.
     */
    private fun bootstrapBytesOf(internalName: NonEmptyString): ByteArray? = ifOrNull(
        internalName.startsWith("java/") || internalName.startsWith("javax/"),
    ) {
        ClassLoader
            .getPlatformClassLoader()
            .getResourceAsStream("$internalName.class")
            ?.use { it.readBytes() }
    }

    companion {
        /** Performs one up-front TOC pass per root. First root wins on a duplicate internal name (classpath
         * first-match semantics); every shadowed root is recorded in [duplicates] for diagnostics. */
        fun of(roots: List<Path>): ClasspathIndex {
            val entries = LinkedHashMap<NonEmptyString, ClassLocation>()
            val duplicates = mutableListOf<NonEmptyString>()
            for (root in roots) {
                for ([internalName, entryName] in tocOf(root)) {
                    if (entries.containsKey(internalName)) {
                        duplicates += internalName
                    } else {
                        entries[internalName] = ClassLocation(root, entryName)
                    }
                }
            }
            return ClasspathIndex(entries, roots, duplicates)
        }

        private fun tocOf(root: Path): List<Pair<NonEmptyString, NonEmptyString>> = if (Files.isDirectory(root)) {
            Files.walk(root).use { stream ->
                stream.asSequence()
                    .filter { !Files.isDirectory(it) && it.toString().endsWith(".class") }
                    .map { path -> NES(root.relativize(path).toString().replace(File.separatorChar, '/')) }
                    .map { entryName -> entryName.removeSuffix(".class") to entryName }
                    .toList()
            }
        } else {
            ZipFile(root.toFile()).use { zip ->
                zip
                    .entries()
                    .asSequence()
                    .filter { !it.isDirectory && it.name.endsWith(".class") }
                    .map { NES(it.name) }
                    .map { it.removeSuffix(".class") to it }
                    .toList()
            }
        }
    }
}

private fun readBytes(location: ClassLocation): ByteArray = if (Files.isDirectory(location.root)) {
    Files.readAllBytes(location.root.resolve(location.entryName.toString()))
} else {
    ZipFile(location.root.toFile()).use { zip ->
        val entry =
            zip.getEntry(location.entryName.toString()) ?: error("no entry '${location.entryName}' in ${location.root}")
        zip.getInputStream(entry).use { it.readBytes() }
    }
}
