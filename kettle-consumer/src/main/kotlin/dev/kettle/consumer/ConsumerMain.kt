package dev.kettle.consumer

import java.nio.file.Files
import java.nio.file.Path

/**
 * Headless entry point for [DerivedJarAssembler], mirroring
 * [dev.kettle.emitter.classfile.TastyAttributionMain]'s shape. No build-tool dependency here -- wiring this
 * into a build's own task graph is Phase 23's job (`TastyAttributionMain.kt`'s own "needs a v1.2 caller"
 * open item, `19-SPIKE-VERDICT.md` §6, discharged by this class).
 *
 * Usage: `ConsumerMain <plainJar> <outJar> [<classpathRoot> ...]`
 */
object ConsumerMain {
    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size >= 2) { "usage: ConsumerMain <plainJar> <outJar> [<classpathRoot> ...]" }
        val derived =
            DerivedJarAssembler.assemble(
                plainJar = Path.of(args[0]),
                classpath = args.drop(2).map { Path.of(it) },
                workRoot = Files.createTempDirectory("kettle-consumer"),
                outJar = Path.of(args[1]),
            )
        println(
            "Kettle: derived ${args[1]} — patched=${derived.report.patched.size} " +
                "created=${derived.report.created.size} backed=${derived.report.runtimeBacking.backed.size} " +
                "skipped=${derived.skipped.size}",
        )
        // Each skipped runtime-backing forwarder and each front-end diagnostic is printed on its own line --
        // a silent skip is the exact failure mode this entry point exists to prevent.
        derived.skipped.forEach { println("Kettle: skipped $it") }
        derived.frontEndDiagnostics.forEach { println("Kettle: $it") }
    }
}
