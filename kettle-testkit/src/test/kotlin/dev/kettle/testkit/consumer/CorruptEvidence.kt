package dev.kettle.testkit.consumer

import dev.kettle.testkit.ScalaOracle
import java.nio.file.Files
import java.nio.file.Path

/**
 * Evidence recorder, the `kettle-testkit` twin of `ExternalLauncher.recordEvidence`/
 * `recordScalaCliEvidence`, scoped to its own `evidence/` directory so it never writes into another
 * recorder's verdict-cited dirs.
 *
 * Writes into `<kettle.corruptEvidence.dir>` (wired by `kettle-testkit/build.gradle.kts`'s `tasks.test`)
 * with the running matrix leg's Scala version baked into the file name, so a `3.3.8` run never overwrites
 * a `3.8.4` run's evidence for the same base name.
 */
internal object CorruptEvidence {
    const val DIR_PROPERTY: String = "kettle.corruptEvidence.dir"

    /** Writes `<dir>/<baseName>-scala-<version>.txt` and returns the path. */
    @IgnorableReturnValue
    fun record(baseName: String, content: String): Path {
        val dirProperty = requireNotNull(System.getProperty(DIR_PROPERTY)) {
            "$DIR_PROPERTY is not set -- see tasks.test in kettle-testkit/build.gradle.kts (30-01 Task 1)"
        }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve("$baseName-scala-${ScalaOracle.scalaVersion}.txt")
        Files.writeString(file, content)
        return file
    }
}
