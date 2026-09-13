package dev.kettle.testkit.consumer

import dev.kettle.testkit.ScalaOracle
import java.nio.file.Files
import java.nio.file.Path

/**
 * Phase 38's OWN per-matrix-leg evidence recorder — the exact structural twin of [DataObjectEvidence],
 * differing only in the directory system property it reads.
 *
 * Writes into `<kettle.companionEvidence.dir>` (wired by `kettle-testkit/build.gradle.kts`'s
 * `tasks.test`, 38-01 Task 1) — Phase 38's own `evidence/` directory — so a Phase 38 run NEVER writes
 * into Phase 31's verdict-cited `evidence/` directory (`kettle.dataObjectEvidence.dir` is a known-stale
 * property; see STATE.md Blockers/Concerns, 37-03).
 *
 * Do NOT modify, generalise or delete [DataObjectEvidence] — Phase 31's own evidence files cite it.
 */
internal object CompanionEvidence {
    const val DIR_PROPERTY: String = "kettle.companionEvidence.dir"

    /** Writes `<dir>/<baseName>-scala-<version>.txt` and returns the path. */
    fun record(
        baseName: String,
        content: String,
    ): Path {
        val dirProperty =
            requireNotNull(System.getProperty(DIR_PROPERTY)) {
                "$DIR_PROPERTY is not set -- see tasks.test in kettle-testkit/build.gradle.kts (38-01 Task 1)"
            }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve("$baseName-scala-${ScalaOracle.scalaVersion}.txt")
        Files.writeString(file, content)
        return file
    }
}
