package dev.kettle.testkit.consumer

import dev.kettle.testkit.ScalaOracle
import java.nio.file.Files
import java.nio.file.Path

/**
 * Phase 31's OWN per-matrix-leg evidence recorder — the exact structural twin of Phase 30's
 * [CorruptEvidence], differing only in the directory system property it reads.
 *
 * Writes into `<kettle.dataObjectEvidence.dir>` (wired by `kettle-testkit/build.gradle.kts`'s
 * `tasks.test`, 31-01 Task 1) — Phase 31's own `evidence/` directory — so a Phase 31 run NEVER writes
 * into Phase 30's verdict-cited `evidence/` directory. The running matrix leg's Scala version is baked
 * into the file name, so a `3.3.8` run never overwrites a `3.8.4` run's evidence for the same base name.
 *
 * Do NOT modify, generalise or delete [CorruptEvidence] — Phase 30's evidence files and its gate
 * document cite it.
 */
internal object DataObjectEvidence {
    const val DIR_PROPERTY: String = "kettle.dataObjectEvidence.dir"

    /** Writes `<dir>/<baseName>-scala-<version>.txt` and returns the path. */
    fun record(
        baseName: String,
        content: String,
    ): Path {
        val dirProperty =
            requireNotNull(System.getProperty(DIR_PROPERTY)) {
                "$DIR_PROPERTY is not set -- see tasks.test in kettle-testkit/build.gradle.kts (31-01 Task 1)"
            }
        val dir = Path.of(dirProperty)
        Files.createDirectories(dir)
        val file = dir.resolve("$baseName-scala-${ScalaOracle.scalaVersion}.txt")
        Files.writeString(file, content)
        return file
    }
}
