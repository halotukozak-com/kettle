package halotukozak.kettle.util

import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path

/** A [URLClassLoader] over [paths], in order, delegating to [parent] first (`null` = the bootstrap loader). */
public fun urlClassLoaderOf(paths: List<Path>, parent: ClassLoader?): URLClassLoader =
    URLClassLoader(paths.map { it.toUri().toURL() }.toTypedArray(), parent)

/** Writes each `internalName -> bytes` entry of [classes] as `<internalName>.class` under [dir], then returns a
 *  [urlClassLoaderOf] over [dir] so the classes resolve each other by ordinary lazy classloading. */
public fun urlClassLoaderOfClasses(
    dir: Path,
    classes: Map<String, ByteArray>,
    parent: ClassLoader?
): URLClassLoader {
    for ((internalName, bytes) in classes) {
        val classFile = dir.resolve("$internalName.class")
        Files.createDirectories(classFile.parent)
        Files.write(classFile, bytes)
    }
    return urlClassLoaderOf(listOf(dir), parent)
}
