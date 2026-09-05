package dev.kettle.consumer

import dev.kettle.emitter.classfile.CompanionClassWriter
import dev.kettle.emitter.classfile.TastyAttributionPass
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.nameWithoutExtension

/**
 * DJAR-04's multi-release-jar half: patch every `META-INF/versions/<N>/<relpath>.class` copy that
 * [TastyAttributionPass]'s own walk cannot see.
 *
 * `TastyAttributionPass.run` / `RuntimeBackingPass.run` match a `.tasty` to its sibling `.class` by
 * DIRECTORY-RELATIVE PATH ONLY (`tasty.resolveSibling(nameWithoutExtension + ".class")`), and the emitter
 * only ever writes a `.tasty` at a class's BASE package path. A `META-INF/versions/9/kettle/mrjar/Coupon.class`
 * has no `META-INF/versions/9/kettle/mrjar/Coupon.tasty` sibling and is therefore structurally invisible to
 * the attribution pass (22-RESEARCH.md Finding 6 / Pattern 4, confirmed by direct code read). On a JDK >= N
 * a real JVM loads the versioned copy instead of the base (JEP 238), so shipping it un-attributed would make
 * the generated `.tasty` invisible to scalac (02-01 ground truth) exactly where it matters.
 *
 * This component runs AFTER [TastyAttributionPass.run] (step 6.5 in [DerivedJarAssembler]), reading the SAME
 * base `.tasty` UUIDs the pass just wrote and replicating ONLY the `TASTY` attribute onto each versioned
 * copy via [CompanionClassWriter.addTastyAttributes] -- the exact primitive the attribution pass itself
 * uses. It never re-reads or re-writes the base copy (already patched in step 6), never parses a UUID by
 * hand ([TastyAttributionPass.uuidOf] owns that), and is a byte-for-byte no-op for a jar with no
 * `META-INF/versions/` entries.
 *
 * Scoped deliberately to the TASTY attribute alone, NOT runtime-backing bytecode replication
 * (22-RESEARCH.md Open Question 2): the toy MRJAR fixture is a plain class with no Kettle-synthesized
 * methods, so a versioned copy needs only the attribute. A future MRJAR whose versioned copy genuinely
 * diverges from the base member set would need the same verify-then-emit runtime-backing discipline applied
 * independently -- out of scope here, and such a copy simply lands in [Report.alreadyAttributed] /
 * [Report.skippedNoBaseTasty] or is TASTY-patched, never silently mangled.
 */
object MultiReleaseJarSupport {
    private const val TASTY_ATTRIBUTE_NAME = "TASTY"

    /** What the pass did. Every list entry is an absolute path to a `META-INF/versions/<N>/` class copy.
     *  [skippedNoBaseTasty] is a versioned copy whose base sibling class was never Kettle-mapped (e.g. an
     *  unrelated Java-only helper copied verbatim) -- left alone, never an error. */
    data class Report(
        val patched: List<Path> = emptyList(),
        val alreadyAttributed: List<Path> = emptyList(),
        val skippedNoBaseTasty: List<Path> = emptyList(),
    ) {
        val total: Int get() = patched.size + alreadyAttributed.size + skippedNoBaseTasty.size
    }

    /**
     * Walks `[rootDir]/META-INF/versions` for every `<N>/<relpath>.class` entry and, when the base
     * `[rootDir]/<relpath>` has a sibling `.tasty`, patches the versioned copy with that `.tasty`'s UUID.
     */
    fun patchVersionedCopies(rootDir: Path): Report {
        if (!Files.isDirectory(rootDir)) return Report()
        val versionsRoot = rootDir.resolve("META-INF").resolve("versions")
        if (!Files.isDirectory(versionsRoot)) return Report()

        val patched = mutableListOf<Path>()
        val alreadyAttributed = mutableListOf<Path>()
        val skippedNoBaseTasty = mutableListOf<Path>()

        Files.walk(versionsRoot).use { stream ->
            stream
                .filter { Files.isRegularFile(it) && it.extension == "class" }
                .sorted()
                .forEach { versionedClass ->
                    // META-INF/versions/<N>/<relpath>.class -> <relpath>.class
                    val fromVersions = versionsRoot.relativize(versionedClass)
                    if (fromVersions.nameCount < 2) return@forEach // malformed: no <N>/ version segment
                    val relPath = fromVersions.subpath(1, fromVersions.nameCount)
                    val baseClass = rootDir.resolve(relPath)
                    val baseTasty = baseClass.resolveSibling(baseClass.nameWithoutExtension + ".tasty")

                    if (!Files.exists(baseTasty)) {
                        skippedNoBaseTasty.add(versionedClass)
                        return@forEach
                    }

                    val versionedBytes = Files.readAllBytes(versionedClass)
                    if (hasTastyAttribute(versionedBytes)) {
                        alreadyAttributed.add(versionedClass)
                        return@forEach
                    }

                    val uuid = TastyAttributionPass.uuidOf(Files.readAllBytes(baseTasty))
                    Files.write(versionedClass, CompanionClassWriter.addTastyAttributes(versionedBytes, uuid))
                    patched.add(versionedClass)
                }
        }
        return Report(patched, alreadyAttributed, skippedNoBaseTasty)
    }

    /** Mirrors [TastyAttributionPass]'s own `alreadyAttributed` check: a fresh `TASTY` UTF8 constant
     *  anywhere in the byte stream is a sufficient, cheap signal that the class is already attributed. */
    private fun hasTastyAttribute(classBytes: ByteArray): Boolean =
        String(classBytes, Charsets.ISO_8859_1).contains(TASTY_ATTRIBUTE_NAME)
}
