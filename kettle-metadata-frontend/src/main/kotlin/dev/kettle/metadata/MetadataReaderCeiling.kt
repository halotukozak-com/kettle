package dev.kettle.metadata

import kotlin.metadata.jvm.JvmMetadataVersion

/**
 * The `@Metadata` format ceiling of the `kotlin-metadata-jvm` version Kettle pins
 * (`kotlinMetadataJvm` in `gradle/libs.versions.toml`).
 *
 * `KotlinClassMetadata`'s strict reader accepts formats up to [LATEST_STABLE_SUPPORTED] + 1; its lenient
 * reader reads beyond that, silently dropping proto fields the reader does not know. Kettle's consumer path
 * always uses the lenient reader (`MetadataReader.kt` is the one call site).
 *
 * Pinned (measured against `kotlinMetadataJvm = "2.4.0"`): [LATEST_STABLE_SUPPORTED] = `[2, 4, 0]`. The
 * strict reader therefore accepts up to metadata version `2.5.0` (observed exception text: "Provided
 * Metadata instance has version 99.0.0, while maximum supported version is 2.5.0."). If bumping
 * `kotlinMetadataJvm` moves this value, `MetadataVersionGroundTruthTest`'s first test fails loudly —
 * re-verify the skew matrix before bumping.
 */
object MetadataReaderCeiling {
    /** The reader ceiling reported by the pinned `kotlin-metadata-jvm`, read at runtime. */
    val LATEST_STABLE_SUPPORTED: IntArray
        get() =
            JvmMetadataVersion.LATEST_STABLE_SUPPORTED.let {
                intArrayOf(it.major, it.minor, it.patch)
            }
}
