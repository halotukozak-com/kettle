package dev.kettle.testkit.consumer

import dev.kettle.testkit.ScalaOracle
import java.nio.file.Files
import java.nio.file.Path

/**
 * Phase 39's OWN per-matrix-leg evidence recorder -- the exact structural twin of [CompanionEvidence],
 * differing only in the directory system property it reads.
 *
 * Writes into `<kettle.defaultBridgeEvidence.dir>` (wired by `kettle-testkit/build.gradle.kts`'s
 * `tasks.test`, 39-02 Task 1) -- Phase 39's own `evidence/` directory -- so a Phase 39 run NEVER writes
 * into Phase 38's own `evidence/` directory.
 *
 * Do NOT modify, generalise or delete [CompanionEvidence] -- Phase 38's own evidence files cite it.
 */
internal object DefaultBridgeEvidence {
    const val DIR_PROPERTY: String = "kettle.defaultBridgeEvidence.dir"

    /** Writes `<dir>/<baseName>-scala-<version>.txt` and returns the path. */
    fun record(
        baseName: String,
        content: String,
    ): Path {
        val dirProperty =
            requireNotNull(System.getProperty(DIR_PROPERTY)) {
                "$DIR_PROPERTY is not set -- see tasks.test in kettle-testkit/build.gradle.kts (39-02 Task 1)"
            }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve("$baseName-scala-${ScalaOracle.scalaVersion}.txt")
        Files.writeString(file, content)
        return file
    }
}
