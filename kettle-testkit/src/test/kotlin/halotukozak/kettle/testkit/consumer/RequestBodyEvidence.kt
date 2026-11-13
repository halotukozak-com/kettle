package halotukozak.kettle.testkit.consumer

import java.nio.file.Path

/**
 * The RequestBody suite's own per-matrix-leg evidence recorder — the exact structural twin of
 * [CorruptEvidence] and [DataObjectEvidence], differing only in the directory system property it reads.
 *
 * Writes into `<kettle.requestBodyEvidence.dir>` (wired by `kettle-testkit/build.gradle.kts`'s
 * `tasks.test`) — this suite's own `evidence/` directory — so a run here NEVER writes into
 * [CorruptEvidence]'s or [DataObjectEvidence]'s directories. The running matrix leg's Scala version is
 * baked into the file name, so a `3.3.8` run never overwrites a `3.8.4` run's evidence for the same base
 * name.
 *
 * Do NOT modify, generalise or delete [CorruptEvidence] or [DataObjectEvidence] — other suites' evidence
 * files and gate documents cite them.
 */
internal object RequestBodyEvidence {
    const val DIR_PROPERTY: String = "kettle.requestBodyEvidence.dir"

    @IgnorableReturnValue
    fun record(baseName: String, content: String): Path = recordEvidence(DIR_PROPERTY, baseName, content)
}
