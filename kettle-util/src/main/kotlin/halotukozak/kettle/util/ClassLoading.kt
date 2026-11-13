package halotukozak.kettle.util

import java.net.URLClassLoader
import java.nio.file.Path

/** A [URLClassLoader] over [paths], in order, delegating to [parent] first (`null` = the bootstrap loader). */
fun urlClassLoaderOf(paths: List<Path>, parent: ClassLoader?): URLClassLoader =
    URLClassLoader(paths.map { it.toUri().toURL() }.toTypedArray(), parent)
