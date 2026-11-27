package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.util.IO
import halotukozak.kettle.util.NonEmptyList
import halotukozak.kettle.util.toNonEmpty
import java.nio.file.Path

/**
 * Entry point for running [TastyAttributionPass] out of process.
 *
 * The Gradle plugin invokes this via `JavaExec` on its own resolved configuration, deliberately
 * keeping `tasty-core` and `scala3-library` off Gradle's buildscript classpath.
 *
 * Usage: `TastyAttributionMain <classesDir> [<classesDir> ...]`
 */
internal object TastyAttributionMain {
    @JvmStatic
    public fun main(args: Array<String>): Unit = context(IO.System) {
        require(args.isNotEmpty()) { "usage: TastyAttributionMain <classesDir> [<classesDir> ...]" }
        main(args.map { Path.of(it) }.toNonEmpty())
    }

    context(io: IO)
    public fun main(classesDirs: NonEmptyList<Path>) {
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
            for (it in report.runtimeBacking.skipped + report.refusedVariantUnits) {
                io.println("Kettle: $it")
            }
        }
    }
}
