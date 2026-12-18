package halotukozak.kettle.testkit

import halotukozak.kettle.util.ZipFile
import java.io.File
import java.nio.file.Path
import kotlin.io.path.isRegularFile
import kotlin.system.exitProcess

/**
 * `<derived jar> <known-gaps file or "-"> <classpath entry>...`: prints each member the TASTy declares and no class file
 * provides, except the ones the known-gaps file lists (`<member>|#<issue>` per line), and exits 1 if any is left or
 * a listed one that belongs to this jar is provided after all. A library with several jars shares one known-gaps
 * file, so a listed member whose class is in another jar is left alone.
 */
fun main(args: Array<String>) {
    val jar = Path.of(args[0])
    val known = args[1]
        .takeIf { it != "-" }
        ?.let { Path.of(it).toFile().readLines() }
        .orEmpty()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .map { it.substringBefore('|') }
        .toSet()
    // tasty-query cannot read the generic signatures of some real stdlib classes, such as kotlin.Result, so the
    // derived stdlib on this process's own classpath goes before the real one.
    val derivedStdlib = System
        .getProperty("java.class.path")
        .orEmpty()
        .split(File.pathSeparator)
        .map { Path.of(it) }
        .filter { it.fileName.toString() == "kotlin-stdlib-derived.jar" }
    val classpath = derivedStdlib + args.drop(2).map { Path.of(it) }.filter { it.isRegularFile() }
    val report = TastyMemberExistence.check(jar, classpath)
    val missing = report.misses
        .map { it.id }
        .distinct()
        .sorted()
    println("checked=${report.checked} misses=${missing.size} skips=${report.skipCounts}")
    val unknown = missing.filter { it !in known }
    val ownedByJar = ZipFile(jar.toFile()).use { zip ->
        known.filter { zip[it.removePrefix("class ").substringBefore('.') + ".class"] != null }
    }
    val fixed = ownedByJar.filter { it !in missing }
    unknown.forEach { println("MISSING $it") }
    fixed.forEach { println("PROVIDED NOW, delete from the known gaps: $it") }
    if (unknown.isNotEmpty() || fixed.isNotEmpty()) exitProcess(1)
}
