package dev.kettle.testkit.consumer

import dev.kettle.testkit.ScalaOracle
import java.nio.file.Files
import java.nio.file.Path

/**
 * Phase 33's OWN per-matrix-leg evidence recorder — the exact structural twin of Phase 30's
 * [CorruptEvidence], Phase 31's [DataObjectEvidence] and Phase 32's [RequestBodyEvidence], differing only
 * in the directory system property it reads.
 *
 * Writes into `<kettle.multifileEvidence.dir>` (wired by `kettle-testkit/build.gradle.kts`'s
 * `tasks.test`, 33-01 Task 1) — Phase 33's own `evidence/` directory — so a Phase 33 run NEVER writes into
 * Phase 30's, Phase 31's or Phase 32's verdict-cited `evidence/` directories. The running matrix leg's
 * Scala version is baked into the file name, so a `3.3.8` run never overwrites a `3.8.4` run's evidence for
 * the same base name.
 *
 * Named `MultiFileEvidence`, not `KotlinxDatetimeEvidence` (33-RESEARCH.md's own "e.g." suggestion),
 * because Phase 33 has BOTH a synthetic half (`MultiFileFacadeFixtureTest`, 33-02) and a real-library half
 * (`KotlinxDatetimeConsumerProofTest`, 33-03) sharing this ONE recorder — the Phase 32 precedent, where
 * [RequestBodyEvidence] served both `RequestBodyFixtureTest`'s synthetic half and
 * `RequestBodyConsumerProofTest`'s real-library half from the one object.
 *
 * Do NOT modify, generalise or delete [CorruptEvidence], [DataObjectEvidence] or [RequestBodyEvidence] —
 * Phases 30, 31 and 32's evidence files and their gate documents cite them.
 */
internal object MultiFileEvidence {
    const val DIR_PROPERTY: String = "kettle.multifileEvidence.dir"

    /** Writes `<dir>/<baseName>-scala-<version>.txt` and returns the path. */
    fun record(
        baseName: String,
        content: String,
    ): Path {
        val dirProperty =
            requireNotNull(System.getProperty(DIR_PROPERTY)) {
                "$DIR_PROPERTY is not set -- see tasks.test in kettle-testkit/build.gradle.kts (33-01 Task 1)"
            }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve("$baseName-scala-${ScalaOracle.scalaVersion}.txt")
        Files.writeString(file, content)
        return file
    }
}
