package dev.kettle.emitter.classfile

import dev.kettle.util.IO
import dev.kettle.util.NonEmptyList
import dev.kettle.util.toNonEmpty
import java.nio.file.Path

/**
 * Entry point for running [TastyAttributionPass] out of process.
 *
 * The Gradle plugin invokes this via `JavaExec` on its own resolved configuration, deliberately
 * keeping `tasty-core` and `scala3-library` off Gradle's buildscript classpath.
 *
 * Usage: `TastyAttributionMain <classesDir> [<classesDir> ...]`
 */
object TastyAttributionMain {
    @JvmStatic
    fun main(args: Array<String>) = context(IO.System) {
        require(args.isNotEmpty()) { "usage: TastyAttributionMain <classesDir> [<classesDir> ...]" }
        main(args.map { Path.of(it) }.toNonEmpty())
    }

    context(io: IO)
    fun main(classesDirs: NonEmptyList<Path>) {
        for (arg in classesDirs) {
            val report = TastyAttributionPass.run(arg)
            io.println(
                "Kettle: attributed $arg — backed=${report.runtimeBacking.backed.size} " +
                    "skipped=${report.skipped.size + report.runtimeBacking.skipped.size} " +
                    "patched=${report.patched.size} " +
                    "created=${report.created.size} unchanged=${report.alreadyAttributed.size}",
            )
            for (it in report.skipped) {
                io.println("Kettle: $it")
            }
            for (it in report.runtimeBacking.skipped) {
                io.println("Kettle: $it")
            }
        }
    }
}
