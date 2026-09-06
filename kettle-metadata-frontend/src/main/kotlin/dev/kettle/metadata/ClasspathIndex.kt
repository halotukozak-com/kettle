package dev.kettle.metadata

import kotlin.metadata.ClassKind
import kotlin.metadata.KmClass
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.kind
import org.objectweb.asm.Opcodes
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap
import java.util.stream.Collectors
import java.util.zip.ZipFile

/** Where a `.class` entry physically lives: a jar entry, or a file under an exploded directory root. */
data class ClassLocation(val root: Path, val entryName: String)

/**
 * A classifier resolved off an N-root classpath. `isInterface` (EXTRACT-03's class-vs-interface question) is
 * answered per 19-SPIKE-VERDICT.md §5/20-RESEARCH.md's Pattern 3: `KmClass.kind` is authoritative for a
 * Kotlin-authored classifier (no ASM read needed); ASM `ACC_INTERFACE` is the fallback ONLY for a
 * `@Metadata`-less (Java-authored, or metadata-stripped) classifier.
 */
sealed interface ResolvedClassifier {
    val internalName: String
    val isInterface: Boolean
    val classFile: KotlinClassFile

    data class KotlinAuthored(
        override val internalName: String,
        val kmClass: KmClass,
        override val classFile: KotlinClassFile,
    ) : ResolvedClassifier {
        override val isInterface: Boolean get() = kmClass.kind == ClassKind.INTERFACE
    }

    data class JavaOrMetadataless(
        override val internalName: String,
        override val classFile: KotlinClassFile,
    ) : ResolvedClassifier {
        override val isInterface: Boolean get() = (classFile.node.access and Opcodes.ACC_INTERFACE) != 0
    }
}

/**
 * Indexes every `.class` entry across N classpath roots (jars and/or exploded directories) up front — ONE
 * table-of-contents pass per root, no `.class` bytes read at index time (EXTRACT-03: "indexing every entry
 * in the dependency jar up front"). Resolution itself stays lazy and memoized: [resolve] only reads and
 * parses a classifier's bytes the first time something references it.
 *
 * `resolve` NEVER throws for an unresolved name — it returns `null`. Per EXTRACT-03's "located
 * skip-with-warning, never a crash", pairing that `null` with a [MetadataDiagnostics.skip] call naming the
 * missing classifier is the CALLER's job, not this index's.
 *
 * `kotlin/Any` is kept resolvable like any other classifier here — the extractor (a later plan) is the one
 * that FILTERS the implicit `kotlin/Any` supertype rather than resolving it, mirroring `IrModuleExtractor`'s
 * own measured rule.
 */
class ClasspathIndex private constructor(
    private val entries: Map<String, ClassLocation>,
    val roots: List<Path>,
    val duplicates: List<String>,
) {
    private val cache = ConcurrentHashMap<String, Optional<ResolvedClassifier>>()

    /** Every internal name indexed under [root], sorted and deterministic. */
    fun internalNames(root: Path): List<String> = entries.filterValues { it.root == root }.keys.sorted()

    /** Raw `.class` bytes for [internalName], or `null` if it was never indexed. */
    fun bytesOf(internalName: String): ByteArray? = entries[internalName]?.let(::readBytes)

    /** Resolves [internalName] via [MetadataReader], memoized. Never throws — `null` means unresolved. */
    fun resolve(internalName: String): ResolvedClassifier? = cache.computeIfAbsent(internalName) { name -> Optional.ofNullable(resolveUncached(name)) }.orElse(null)

    /** Convenience over [resolve] for the common "I just need the `KmClass`" case. */
    fun kmClassOf(internalName: String): KmClass? = (resolve(internalName) as? ResolvedClassifier.KotlinAuthored)?.kmClass

    private fun resolveUncached(internalName: String): ResolvedClassifier? {
        val bytes = bytesOf(internalName) ?: bootstrapBytesOf(internalName) ?: return null
        val classFile = MetadataReader.read(bytes)
        val metadata = classFile.metadata
        return if (metadata is KotlinClassMetadata.Class) {
            ResolvedClassifier.KotlinAuthored(internalName, metadata.kmClass, classFile)
        } else {
            ResolvedClassifier.JavaOrMetadataless(internalName, classFile)
        }
    }

    /**
     * Phase 24 / 24-02 (CVALID-01, forced by real Arrow's own `ArrowCoreInternalException : RuntimeException`
     * / `Comparison.kt`'s `java.util.Comparator` usage): a genuinely real JDK class -- `java/` or `javax/`
     * only, deliberately narrow -- is NEVER packaged into any jar this project's own `classpath` roots would
     * carry (the JDK ships no `rt.jar`; its own classes live in the run-time image's `java.base` module), yet
     * a plain, arbitrary published Kotlin jar routinely extends/references one directly. Rather than a
     * per-classifier name guess at `isInterface` (unsafe -- `java.util.Comparator` is an interface,
     * `java.lang.RuntimeException` is not), this is a genuine, real classfile read off the CURRENTLY RUNNING
     * JVM's own platform classloader (which always has `java.base` etc. on it, regardless of what jars this
     * index was built from) through the exact same [MetadataReader.read] pipeline every other entry uses --
     * so [ResolvedClassifier.JavaOrMetadataless.isInterface]'s ASM `ACC_INTERFACE` read is exactly as
     * authoritative as it is for any indexed jar entry. Scoped to `java/`/`javax/` ONLY: a name outside those
     * prefixes (e.g. an incomplete third-party classpath) must still diagnose as genuinely unresolved, never
     * silently paper over a real classpath gap.
     */
    private fun bootstrapBytesOf(internalName: String): ByteArray? {
        if (!(internalName.startsWith("java/") || internalName.startsWith("javax/"))) return null
        return ClassLoader.getPlatformClassLoader().getResourceAsStream("$internalName.class")?.use { it.readBytes() }
    }

    companion object {
        /** Performs one up-front TOC pass per root. First root wins on a duplicate internal name (classpath
         * first-match semantics); every shadowed root is recorded in [duplicates] for diagnostics. */
        fun of(roots: List<Path>): ClasspathIndex {
            val entries = LinkedHashMap<String, ClassLocation>()
            val duplicates = mutableListOf<String>()
            for (root in roots) {
                for ((internalName, entryName) in tocOf(root)) {
                    if (entries.containsKey(internalName)) {
                        duplicates += internalName
                    } else {
                        entries[internalName] = ClassLocation(root, entryName)
                    }
                }
            }
            return ClasspathIndex(entries, roots, duplicates)
        }

        private fun tocOf(root: Path): List<Pair<String, String>> =
            if (Files.isDirectory(root)) {
                Files.walk(root).use { stream ->
                    stream
                        .filter { !Files.isDirectory(it) && it.toString().endsWith(".class") }
                        .map { path ->
                            val entryName = root.relativize(path).toString().replace(File.separatorChar, '/')
                            entryName.removeSuffix(".class") to entryName
                        }
                        .collect(Collectors.toList())
                }
            } else {
                ZipFile(root.toFile()).use { zip ->
                    zip.entries().asSequence()
                        .filter { !it.isDirectory && it.name.endsWith(".class") }
                        .map { it.name.removeSuffix(".class") to it.name }
                        .toList()
                }
            }
    }
}

private fun readBytes(location: ClassLocation): ByteArray =
    if (Files.isDirectory(location.root)) {
        Files.readAllBytes(location.root.resolve(location.entryName))
    } else {
        ZipFile(location.root.toFile()).use { zip ->
            val entry = zip.getEntry(location.entryName) ?: error("no entry '${location.entryName}' in ${location.root}")
            zip.getInputStream(entry).use { it.readBytes() }
        }
    }
