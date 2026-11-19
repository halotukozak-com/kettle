package halotukozak.kettle.consumer

import halotukozak.kettle.util.IO
import java.nio.file.Files
import java.nio.file.Path

/**
 * Headless entry point for [DerivedJarAssembler]. No build-tool dependency here -- wiring this into a
 * build's own task graph is left to the caller.
 *
 * Usage: `ConsumerMain <plainJar> <outJar> [<classpathRoot> ...]`
 */
public object ConsumerMain {
    @JvmStatic
    public fun main(args: Array<String>) {
        require(args.size >= 2) { "usage: ConsumerMain <plainJar> <outJar> [<classpathRoot> ...]" }
        context(IO.System) {
            main(
                plainJar = Path.of(args[0]),
                outJar = Path.of(args[1]),
                *args.drop(2).map(Path::of).toTypedArray(),
            )
        }
    }

    context(io: IO)
    public fun main(
        plainJar: Path,
        outJar: Path,
        vararg classpathRoots: Path,
    ) {
        val derived = DerivedJarAssembler.assemble(
            plainJar = plainJar,
            classpath = classpathRoots.toList(),
            workRoot = Files.createTempDirectory("kettle-consumer"),
            outJar = outJar,
        )
        io.println(
            "Kettle: derived $outJar — patched=${derived.report.patched.size} " +
                "created=${derived.report.created.size} backed=${derived.report.runtimeBacking.backed.size} " +
                "skipped=${derived.skipped.size}",
        )
        // Print each skip/diagnostic on its own line rather than swallowing it -- a silent skip is the
        // failure mode this entry point exists to prevent.
        for (it in derived.skipped) {
            io.println("Kettle: skipped $it")
        }
        for (it in derived.frontEndDiagnostics) {
            io.println("Kettle: $it")
        }
    }
}
