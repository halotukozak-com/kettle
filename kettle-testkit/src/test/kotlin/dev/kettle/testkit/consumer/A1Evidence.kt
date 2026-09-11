package dev.kettle.testkit.consumer

import dev.kettle.testkit.ScalaOracle
import java.nio.file.Files
import java.nio.file.Path

/**
 * Phase 34.1's OWN per-matrix-leg evidence recorder — the fifth structural twin of Phase 30's
 * [CorruptEvidence], Phase 31's [DataObjectEvidence], Phase 32's [RequestBodyEvidence] and Phase 33's
 * [MultiFileEvidence], differing only in the directory system property it reads.
 *
 * Writes into `<kettle.a1Evidence.dir>` (wired by `kettle-testkit/build.gradle.kts`'s `tasks.test`,
 * 34.1-01 Task 1) — Phase 34.1's own `evidence/` directory — so a Phase 34.1 run NEVER writes into
 * Phase 30's, Phase 31's, Phase 32's or Phase 33's verdict-cited `evidence/` directories. The running
 * matrix leg's Scala version is baked into the file name, so a `3.3.8` run never overwrites a `3.8.4` run's
 * evidence for the same base name.
 *
 * Do NOT modify, generalise or delete [CorruptEvidence], [DataObjectEvidence], [RequestBodyEvidence] or
 * [MultiFileEvidence] — Phases 30, 31, 32 and 33's evidence files and their gate documents cite them.
 */
internal object A1Evidence {
    const val DIR_PROPERTY: String = "kettle.a1Evidence.dir"

    /** Writes `<dir>/<baseName>-scala-<version>.txt` and returns the path. */
    fun record(
        baseName: String,
        content: String,
    ): Path {
        val dirProperty =
            requireNotNull(System.getProperty(DIR_PROPERTY)) {
                "$DIR_PROPERTY is not set -- see tasks.test in kettle-testkit/build.gradle.kts (34.1-01 Task 1)"
            }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve("$baseName-scala-${ScalaOracle.scalaVersion}.txt")
        Files.writeString(file, content)
        return file
    }
}
