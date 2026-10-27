package dev.kettle.consumer

import dev.kettle.emitter.classfile.CompanionClassWriter
import dev.kettle.emitter.classfile.TastyAttributionPass
import dev.kettle.util.assume
import dev.kettle.util.nullable
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.nameWithoutExtension

/**
 * Patches every `META-INF/versions/<N>/<relpath>.class` copy that [TastyAttributionPass]'s own walk cannot
 * see.
 *
 * `TastyAttributionPass.run` / `RuntimeBackingPass.run` match a `.tasty` to its sibling `.class` by
 * directory-relative path only, and the emitter only ever writes a `.tasty` at a class's base package path.
 * A `META-INF/versions/9/kettle/mrjar/Coupon.class` has no `META-INF/versions/9/kettle/mrjar/Coupon.tasty`
 * sibling and is therefore structurally invisible to the attribution pass. On a JDK >= N a real JVM loads
 * the versioned copy instead of the base (JEP 238), so shipping it un-attributed would make the generated
 * `.tasty` invisible to scalac exactly where it matters.
 *
 * This component runs after [TastyAttributionPass.run], reading the same base `.tasty` UUIDs the pass just
 * wrote and replicating only the `TASTY` attribute onto each versioned copy via
 * [CompanionClassWriter.addTastyAttributes]. It never re-reads or re-writes the base copy, never parses a
 * UUID by hand ([TastyAttributionPass.uuidOf] owns that), and is a byte-for-byte no-op for a jar with no
 * `META-INF/versions/` entries.
 *
 * Scoped deliberately to the TASTY attribute alone, not runtime-backing bytecode replication: a versioned
 * copy whose member set genuinely diverges from the base would need the same verify-then-emit
 * runtime-backing discipline applied independently -- out of scope here, and such a copy simply lands in
 * [Report.alreadyAttributed] / [Report.skippedNoBaseTasty] or is TASTY-patched, never silently mangled.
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
    fun patchVersionedCopies(rootDir: Path): Report = nullable {
        assume(Files.isDirectory(rootDir))
        val versionsRoot = rootDir.resolve("META-INF").resolve("versions")
        assume(Files.isDirectory(versionsRoot))

        val patched = mutableListOf<Path>()
        val alreadyAttributed = mutableListOf<Path>()
        val skippedNoBaseTasty = mutableListOf<Path>()

        Files.walk(versionsRoot).use { stream ->
            stream
                .filter { Files.isRegularFile(it) && it.extension == "class" }
                .sorted()
                .forEach { versionedClass ->
                    val fromVersions = versionsRoot.relativize(versionedClass)
                    if (fromVersions.nameCount < 2) {
                        // malformed: no <N>/ version segment
                    } else {
                        val relPath = fromVersions.subpath(1, fromVersions.nameCount)
                        val baseClass = rootDir.resolve(relPath)
                        val baseTasty = baseClass.resolveSibling(baseClass.nameWithoutExtension + ".tasty")

                        if (!Files.exists(baseTasty)) {
                            skippedNoBaseTasty.add(versionedClass)
                        } else {
                            val versionedBytes = Files.readAllBytes(versionedClass)
                            if (versionedBytes.hasTastyAttribute()) {
                                alreadyAttributed.add(versionedClass)
                            } else {
                                val uuid = TastyAttributionPass.uuidOf(Files.readAllBytes(baseTasty))
                                Files.write(
                                    versionedClass,
                                    CompanionClassWriter.addTastyAttributes(versionedBytes, uuid),
                                )
                                patched.add(versionedClass)
                            }
                        }
                    }
                }
        }
        Report(patched, alreadyAttributed, skippedNoBaseTasty)
    } ?: Report()

    /** Mirrors [TastyAttributionPass]'s own `alreadyAttributed` check: a fresh `TASTY` UTF8 constant
     *  anywhere in the byte stream is a sufficient, cheap signal that the class is already attributed. */
    private fun ByteArray.hasTastyAttribute(): Boolean =
        String(this, Charsets.ISO_8859_1).contains(TASTY_ATTRIBUTE_NAME)
}
