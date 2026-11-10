package dev.kettle.testkit.consumer

import java.nio.file.Path

/** The artifact identity of a jar file name, with its trailing `-<version>.jar` suffix stripped. */
internal fun collisionArtifactKey(fileName: String): String {
    val withoutExt = fileName.removeSuffix(".jar")
    val match = Regex("^(.*?)-\\d.*$").matchEntire(withoutExt)
    return match?.groupValues?.get(1) ?: withoutExt
}

/** De-duplicates [paths] to one entry per [collisionArtifactKey], keeping the lexicographically highest file name. */
internal fun collisionDedupeByHighestVersion(paths: List<Path>): List<Path> = paths
    .distinct()
    .groupBy { collisionArtifactKey(it.fileName.toString()) }
    .map { [_, group] -> group.maxByOrNull { it.fileName.toString() }!! }
