package halotukozak.kettle.testkit.consumer

import java.nio.file.Path

/**
 * Per-matrix-leg evidence recorder, structurally a twin of [VarargEvidence]/[DefaultBridgeEvidence], differing
 * only in the directory system property it reads.
 *
 * Writes into `<kettle.queryFacadeEvidence.dir>` (wired by `kettle-testkit/build.gradle.kts`'s
 * `tasks.test`) -- its own `evidence/` directory, distinct from every other evidence recorder's.
 *
 * Do NOT modify, generalise or delete [VarargEvidence]/[DefaultBridgeEvidence]/[CompanionEvidence] -- their
 * own evidence files cite them.
 */
internal object QueryFacadeEvidence {
    const val DIR_PROPERTY: String = "kettle.queryFacadeEvidence.dir"

    @IgnorableReturnValue
    fun record(baseName: String, content: String): Path = recordEvidence(DIR_PROPERTY, baseName, content)
}
