package dev.kettle.testkit.consumer

import dev.kettle.testkit.ScalaOracle
import java.nio.file.Files
import java.nio.file.Path

/**
 * Per-matrix-leg evidence recorder — the exact structural twin of [CorruptEvidence], [DataObjectEvidence]
 * and [RequestBodyEvidence], differing only in the directory system property it reads.
 *
 * Writes into `<kettle.multifileEvidence.dir>` (wired by `kettle-testkit/build.gradle.kts`'s
 * `tasks.test`) — its own `evidence/` directory — so a run here NEVER writes into the other recorders'
 * `evidence/` directories. The running matrix leg's Scala version is baked into the file name, so a
 * `3.3.8` run never overwrites a `3.8.4` run's evidence for the same base name.
 *
 * Named `MultiFileEvidence`, not `KotlinxDatetimeEvidence`, because this covers BOTH a synthetic half
 * (`MultiFileFacadeFixtureTest`) and a real-library half (`KotlinxDatetimeConsumerProofTest`) sharing this
 * ONE recorder — the same precedent as [RequestBodyEvidence], which serves both
 * `RequestBodyFixtureTest`'s synthetic half and `RequestBodyConsumerProofTest`'s real-library half from
 * the one object.
 *
 * Do NOT modify, generalise or delete [CorruptEvidence], [DataObjectEvidence] or [RequestBodyEvidence] —
 * their own evidence files and gate documents cite them.
 */
internal object MultiFileEvidence {
    const val DIR_PROPERTY: String = "kettle.multifileEvidence.dir"

    /** Writes `<dir>/<baseName>-scala-<version>.txt` and returns the path. */
    @IgnorableReturnValue
    fun record(baseName: String, content: String): Path {
        val dirProperty = requireNotNull(System.getProperty(DIR_PROPERTY)) {
            "$DIR_PROPERTY is not set -- see tasks.test in kettle-testkit/build.gradle.kts"
        }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve("$baseName-scala-${ScalaOracle.scalaVersion}.txt")
        Files.writeString(file, content)
        return file
    }
}
