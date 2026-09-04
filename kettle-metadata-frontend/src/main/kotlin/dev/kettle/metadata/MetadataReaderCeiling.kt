package dev.kettle.metadata

import kotlin.metadata.jvm.JvmMetadataVersion

/**
 * The `@Metadata` format ceiling of the `kotlin-metadata-jvm` version Kettle pins
 * (`kotlinMetadataJvm` in `gradle/libs.versions.toml`).
 *
 * Phase 19 / CSPIKE-01 (Blocker B). `KotlinClassMetadata`'s strict reader accepts formats up to
 * [LATEST_STABLE_SUPPORTED] + 1; its lenient reader reads BEYOND that, silently dropping proto fields the
 * reader does not know. Kettle's consumer path always uses the lenient reader — see
 * `MetadataVersionGroundTruthTest` (19-03), which pins the observed behaviour at every skew point. Phase 20's
 * `MetadataReader.kt` is the ONE call site for that lenient read (see its own KDoc).
 *
 * SKELETON: this module carries no extraction logic yet (EXTRACT-01/02/03 land in Phase 20).
 *
 * PINNED (measured 2026-09-04, `MetadataVersionGroundTruthTest`, `kotlinMetadataJvm = "2.4.0"`):
 * [LATEST_STABLE_SUPPORTED] = `[2, 4, 0]`. The strict reader therefore accepts up to metadata version `2.5.0`
 * (observed exception text: "Provided Metadata instance has version 99.0.0, while maximum supported
 * version is 2.5.0."). If bumping `kotlinMetadataJvm` moves this value, `MetadataVersionGroundTruthTest`'s
 * first test fails loudly — re-run Phase 19's Blocker B matrix and update `19-SPIKE-VERDICT.md` before
 * bumping.
 */
object MetadataReaderCeiling {
    /** The reader ceiling reported by the pinned `kotlin-metadata-jvm`, read at runtime. */
    val LATEST_STABLE_SUPPORTED: IntArray
        get() =
            JvmMetadataVersion.LATEST_STABLE_SUPPORTED.let {
                intArrayOf(it.major, it.minor, it.patch)
            }
}
