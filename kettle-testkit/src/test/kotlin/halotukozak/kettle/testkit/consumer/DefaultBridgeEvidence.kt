package halotukozak.kettle.testkit.consumer

import java.nio.file.Path

/**
 * Per-matrix-leg evidence recorder, structurally a twin of [CompanionEvidence], differing only in the
 * directory system property it reads.
 *
 * Writes into `<kettle.defaultBridgeEvidence.dir>` (wired by `kettle-testkit/build.gradle.kts`'s
 * `tasks.test`) -- its own `evidence/` directory, distinct from [CompanionEvidence]'s.
 *
 * Do NOT modify, generalise or delete [CompanionEvidence] -- its own evidence files cite it.
 */
internal object DefaultBridgeEvidence {
    const val DIR_PROPERTY: String = "kettle.defaultBridgeEvidence.dir"

    @IgnorableReturnValue
    fun record(baseName: String, content: String): Path = recordEvidence(DIR_PROPERTY, baseName, content)
}
