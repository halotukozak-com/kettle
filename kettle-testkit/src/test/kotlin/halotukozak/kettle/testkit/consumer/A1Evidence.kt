package halotukozak.kettle.testkit.consumer

import java.nio.file.Path

/**
 * Per-matrix-leg evidence recorder, structurally a twin of [CorruptEvidence], [DataObjectEvidence],
 * [RequestBodyEvidence] and [MultiFileEvidence], differing only in the directory system property it reads.
 *
 * Writes into `<kettle.a1Evidence.dir>` (wired by `kettle-testkit/build.gradle.kts`'s `tasks.test`) so it
 * never writes into those other recorders' `evidence/` directories. The running matrix leg's Scala version
 * is baked into the file name, so a `3.3.8` run never overwrites a `3.8.4` run's evidence for the same
 * base name.
 *
 * Do NOT modify, generalise or delete [CorruptEvidence], [DataObjectEvidence], [RequestBodyEvidence] or
 * [MultiFileEvidence] -- their own evidence files are cited elsewhere.
 */
internal object A1Evidence {
    const val DIR_PROPERTY: String = "kettle.a1Evidence.dir"

    @IgnorableReturnValue
    fun record(baseName: String, content: String): Path = recordEvidence(DIR_PROPERTY, baseName, content)
}
