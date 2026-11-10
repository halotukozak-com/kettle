package dev.kettle.testkit.consumer

import java.io.File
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

/** The files named by the Gradle-provided [systemProperty], a path-separator-joined list. */
internal fun collisionFilesFor(systemProperty: String): List<Path> = (
    System.getProperty(systemProperty)
        ?: error("$systemProperty is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

/** The single file in [files] named exactly [exactFileName]. */
internal fun collisionSelectHeadline(files: List<Path>, exactFileName: String): Path =
    files.singleOrNull { it.fileName.toString() == exactFileName }
        ?: error("expected exactly one $exactFileName in the resolved file list: $files")
