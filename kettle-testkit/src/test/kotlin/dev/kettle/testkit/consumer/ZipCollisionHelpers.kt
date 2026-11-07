package dev.kettle.testkit.consumer

import dev.kettle.util.ZipFile
import java.nio.file.Path

/**
 * Every real `.class`/`.tasty` entry inside [jar] (excluding `META-INF/`) -- the file-identity shape two
 * jars on the same classpath would shadow each other over if either carried the same entry path.
 */
internal fun classAndTastyEntries(jar: Path): Set<String> = ZipFile(jar.toFile()).use { zip ->
    (zip.classFiles().names + zip.tastyFiles().names).filterTo(mutableSetOf()) { !it.startsWith("META-INF/") }
}

/**
 * The set of Scala packages (as `.tasty` directory paths) that receive a `$package` facade from [jar] --
 * the shape Scala 3 refuses to merge when two jars each pickle their OWN `$package` facade contributing a
 * top-level name to the SAME package (Dotty's "Toplevel definition ... is defined in ... and also in
 * ..." error), independent of whether the two facades' own member names happen to collide.
 */
internal fun packageFacadeDirectories(jar: Path): Set<String> = ZipFile(jar.toFile()).use { zip ->
    zip.tastyFiles().names
        .filter { it.endsWith($$"$package.tasty") }
        .map { it.substringBeforeLast('/', missingDelimiterValue = "") }
        .toSet()
}
