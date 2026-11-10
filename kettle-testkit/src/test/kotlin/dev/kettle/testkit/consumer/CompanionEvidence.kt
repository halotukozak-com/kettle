package dev.kettle.testkit.consumer

import dev.kettle.testkit.ScalaOracle
import java.nio.file.Files
import java.nio.file.Path

/**
 * Per-matrix-leg evidence recorder, structurally a twin of [DataObjectEvidence], differing only in the
 * directory system property it reads.
 *
 * Writes into `<kettle.companionEvidence.dir>` (wired by `kettle-testkit/build.gradle.kts`'s
 * `tasks.test`) -- its own `evidence/` directory, distinct from [DataObjectEvidence]'s.
 *
 * Do NOT modify, generalise or delete [DataObjectEvidence] -- its own evidence files cite it.
 */
internal object CompanionEvidence {
    const val DIR_PROPERTY: String = "kettle.companionEvidence.dir"

    /** Writes `<dir>/<baseName>-scala-<version>.txt` and returns the path. */
    @IgnorableReturnValue
    fun record(baseName: String, content: String): Path {
        val dirProperty = requireNotNull(System.getProperty(DIR_PROPERTY)) {
            "$DIR_PROPERTY is not set -- see tasks.test in kettle-testkit/build.gradle.kts (38-01 Task 1)"
        }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve("$baseName-scala-${ScalaOracle.scalaVersion}.txt")
        Files.writeString(file, content)
        return file
    }
}
