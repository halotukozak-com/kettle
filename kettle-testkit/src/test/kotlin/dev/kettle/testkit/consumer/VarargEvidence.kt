package dev.kettle.testkit.consumer

import dev.kettle.testkit.ScalaOracle
import java.nio.file.Files
import java.nio.file.Path

/**
 * Per-matrix-leg evidence recorder, structurally a twin of [DefaultBridgeEvidence], differing only in the
 * directory system property it reads.
 *
 * Writes into `<kettle.varargEvidence.dir>` (wired by `kettle-testkit/build.gradle.kts`'s
 * `tasks.test`) -- its own `evidence/` directory, distinct from [DefaultBridgeEvidence]'s.
 *
 * Do NOT modify, generalise or delete [DefaultBridgeEvidence]/[CompanionEvidence] -- their own evidence
 * files cite them.
 */
internal object VarargEvidence {
    const val DIR_PROPERTY: String = "kettle.varargEvidence.dir"

    /** Writes `<dir>/<baseName>-scala-<version>.txt` and returns the path. */
    @IgnorableReturnValue
    fun record(baseName: String, content: String): Path {
        val dirProperty = requireNotNull(System.getProperty(DIR_PROPERTY)) {
            "$DIR_PROPERTY is not set -- see tasks.test in kettle-testkit/build.gradle.kts (40-01 Task 1)"
        }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve("$baseName-scala-${ScalaOracle.scalaVersion}.txt")
        Files.writeString(file, content)
        return file
    }
}
