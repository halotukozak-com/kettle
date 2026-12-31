package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.util.IO
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NonEmptyList
import halotukozak.kettle.util.ZipFile
import halotukozak.kettle.util.toNonEmpty
import java.nio.file.Path
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.readBytes
import kotlin.io.path.readLines

/**
 * Entry point for running [TastyAttributionPass] out of process.
 *
 * The Gradle plugin invokes this via `JavaExec` on its own resolved configuration, deliberately
 * keeping `tasty-core` and `scala3-library` off Gradle's buildscript classpath.
 *
 * Usage: `TastyAttributionMain [--classpath-file <file>] <classesDir> [<classesDir> ...]`
 *
 * The file lists the compilation's dependencies, one jar or class directory per line: the reified rewriter reads
 * classes from them to check that a function body only calls public members of other modules.
 */
internal object TastyAttributionMain {
    private const val CLASSPATH_FILE_OPTION = "--classpath-file"

    @JvmStatic
    public fun main(args: Array<String>): Unit = context(IO.System) {
        val hasClasspath = args.firstOrNull() == CLASSPATH_FILE_OPTION
        val classpath = if (hasClasspath) Path.of(args[1]).readLines().map { Path.of(it) } else []
        val classesDirs = args.drop(if (hasClasspath) 2 else 0)
        require(classesDirs.isNotEmpty()) {
            "usage: TastyAttributionMain [$CLASSPATH_FILE_OPTION <file>] <classesDir> [<classesDir> ...]"
        }
        DependencyClasses(classpath).use { dependencies ->
            main(classesDirs.map { Path.of(it) }.toNonEmpty(), dependencies::bytesOf, classpath)
        }
    }

    context(io: IO)
    public fun main(
        classesDirs: NonEmptyList<Path>,
        externalClassBytes: (JvmInternalName) -> ByteArray? = { null },
        compilerClasspath: List<Path> = [],
    ) {
        for (arg in classesDirs) {
            val report = TastyAttributionPass.run(arg, compilerClasspath, externalClassBytes)
            io.println(
                "Kettle: attributed $arg — backed=${report.runtimeBacking.backed.size} " +
                    "skipped=${report.skipped.size + report.runtimeBacking.skipped.size} " +
                    "patched=${report.patched.size} " +
                    "created=${report.created.size} unchanged=${report.alreadyAttributed.size}",
            )
            for (it in report.skipped) {
                io.println("Kettle: $it")
            }
            for (it in report.runtimeBacking.skipped + report.refusedVariantUnits) {
                io.println("Kettle: $it")
            }
        }
    }
}

/** Class files of a dependency classpath, jars opened once for the length of the run. */
private class DependencyClasses(classpath: List<Path>) : AutoCloseable {
    private val directories = classpath.filter { it.isDirectory() }
    private val jars = classpath.filter { it.isRegularFile() }.map { ZipFile(it.toFile()) }

    fun bytesOf(name: JvmInternalName): ByteArray? {
        val entry = "$name.class"
        return directories.firstNotNullOfOrNull { directory ->
            directory.resolve(entry).takeIf { it.isRegularFile() }?.readBytes()
        } ?: jars.firstNotNullOfOrNull { it.getBytes(entry) }
    }

    override fun close() {
        for (jar in jars) jar.close()
    }
}
