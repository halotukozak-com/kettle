package halotukozak.kettle.testkit.consumer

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

    @IgnorableReturnValue
    fun record(baseName: String, content: String): Path = recordEvidence(DIR_PROPERTY, baseName, content)
}
