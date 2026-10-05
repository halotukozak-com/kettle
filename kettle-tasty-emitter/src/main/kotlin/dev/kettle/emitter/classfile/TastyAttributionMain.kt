package dev.kettle.emitter.classfile

import java.nio.file.Path

/**
 * Entry point for running [TastyAttributionPass] out of process.
 *
 * The Gradle plugin (03-09) invokes this via `JavaExec` on its own resolved configuration, deliberately
 * keeping `tasty-core` and `scala3-library` off Gradle's buildscript classpath.
 *
 * Usage: `TastyAttributionMain <classesDir> [<classesDir> ...]`
 */
object TastyAttributionMain {
    @JvmStatic
    fun main(args: Array<String>) {
        require(args.isNotEmpty()) { "usage: TastyAttributionMain <classesDir> [<classesDir> ...]" }
        for (arg in args) {
            val report = TastyAttributionPass.run(Path.of(arg))
            println(
                "Kettle: attributed $arg — backed=${report.runtimeBacking.backed.size} " +
                    "skipped=${report.skipped.size + report.runtimeBacking.skipped.size} " +
                    "patched=${report.patched.size} " +
                    "created=${report.created.size} unchanged=${report.alreadyAttributed.size}",
            )
            report.skipped.forEach { println("Kettle: $it") }
            report.runtimeBacking.skipped.forEach { println("Kettle: $it") }
        }
    }
}
