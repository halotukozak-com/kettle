package halotukozak.kettle.testkit.consumer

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

    @IgnorableReturnValue
    fun record(baseName: String, content: String): Path = recordEvidence(DIR_PROPERTY, baseName, content)
}
