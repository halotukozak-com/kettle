package dev.kettle.metadata

import kotlin.metadata.jvm.JvmMetadataVersion

/**
 * The `@Metadata` format ceiling of the `kotlin-metadata-jvm` version Kettle pins
 * (`kotlinMetadataJvm` in `gradle/libs.versions.toml`).
 *
 * Phase 19 / CSPIKE-01 (Blocker B). `KotlinClassMetadata.readStrict` accepts formats up to
 * [LATEST_STABLE_SUPPORTED] + 1; `readLenient` reads BEYOND that, silently dropping proto fields the
 * reader does not know. Kettle's consumer path always uses `readLenient` — see
 * `MetadataVersionGroundTruthTest` (19-03), which pins the observed behaviour at every skew point.
 *
 * SKELETON: this module carries no extraction logic yet (EXTRACT-01/02/03 land in Phase 20).
 */
object MetadataReaderCeiling {
    /** The reader ceiling reported by the pinned `kotlin-metadata-jvm`, read at runtime. */
    val LATEST_STABLE_SUPPORTED: IntArray
        get() =
            JvmMetadataVersion.LATEST_STABLE_SUPPORTED.let {
                intArrayOf(it.major, it.minor, it.patch)
            }
}
