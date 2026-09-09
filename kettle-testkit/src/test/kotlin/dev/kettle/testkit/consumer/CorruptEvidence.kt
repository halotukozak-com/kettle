package dev.kettle.testkit.consumer

import dev.kettle.testkit.ScalaOracle
import java.nio.file.Files
import java.nio.file.Path

/**
 * Phase 30 evidence recorder — the `kettle-testkit` twin of Phase 26-29's
 * `ExternalLauncher.recordEvidence`/`recordScalaCliEvidence` family, scoped to this phase's own
 * `evidence/` directory so a Phase 30 run never writes into Phase 26/27/28/29's verdict-cited dirs.
 *
 * Writes into `<kettle.corruptEvidence.dir>` (wired by `kettle-testkit/build.gradle.kts`'s `tasks.test`,
 * 30-01 Task 1) with the running matrix leg's Scala version baked into the file name, so a `3.3.8` run
 * never overwrites a `3.8.4` run's evidence for the same base name.
 */
internal object CorruptEvidence {
    const val DIR_PROPERTY: String = "kettle.corruptEvidence.dir"

    /** Writes `<dir>/<baseName>-scala-<version>.txt` and returns the path. */
    fun record(
        baseName: String,
        content: String,
    ): Path {
        val dirProperty =
            requireNotNull(System.getProperty(DIR_PROPERTY)) {
                "$DIR_PROPERTY is not set -- see tasks.test in kettle-testkit/build.gradle.kts (30-01 Task 1)"
            }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve("$baseName-scala-${ScalaOracle.scalaVersion}.txt")
        Files.writeString(file, content)
        return file
    }
}
