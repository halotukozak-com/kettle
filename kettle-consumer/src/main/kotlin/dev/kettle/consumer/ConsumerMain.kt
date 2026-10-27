package dev.kettle.consumer

import java.nio.file.Files
import java.nio.file.Path

/**
 * Headless entry point for [DerivedJarAssembler]. No build-tool dependency here -- wiring this into a
 * build's own task graph is left to the caller.
 *
 * Usage: `ConsumerMain <plainJar> <outJar> [<classpathRoot> ...]`
 */
object ConsumerMain {
    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size >= 2) { "usage: ConsumerMain <plainJar> <outJar> [<classpathRoot> ...]" }
        val derived = DerivedJarAssembler.assemble(
            plainJar = Path.of(args[0]),
            classpath = args.drop(2).map(Path::of),
            workRoot = Files.createTempDirectory("kettle-consumer"),
            outJar = Path.of(args[1]),
        )
        println(
            "Kettle: derived ${args[1]} — patched=${derived.report.patched.size} " +
                "created=${derived.report.created.size} backed=${derived.report.runtimeBacking.backed.size} " +
                "skipped=${derived.skipped.size}",
        )
        // Print each skip/diagnostic on its own line rather than swallowing it -- a silent skip is the
        // failure mode this entry point exists to prevent.
        for (it in derived.skipped) {
            println("Kettle: skipped $it")
        }
        for (it in derived.frontEndDiagnostics) {
            println("Kettle: $it")
        }
    }
}
