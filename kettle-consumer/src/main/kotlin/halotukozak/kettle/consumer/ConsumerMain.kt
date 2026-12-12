package halotukozak.kettle.consumer

import halotukozak.kettle.model.KettleFeatures
import halotukozak.kettle.util.IO
import java.nio.file.Files
import java.nio.file.Path

/**
 * Headless entry point for [DerivedJarAssembler]. No build-tool dependency here -- wiring this into a
 * build's own task graph is left to the caller.
 *
 * Usage: `ConsumerMain [--features=<name=value,...>] <plainJar> <outJar> [<classpathRoot> ...]`, where the
 * features are the [KettleFeatures.render] form.
 */
public object ConsumerMain {
    @JvmStatic
    public fun main(args: Array<String>) {
        val [flags, positional] = args.partition { it.startsWith(FEATURES_FLAG) }
        require(positional.size >= 2) {
            "usage: ConsumerMain [$FEATURES_FLAG<name=value,...>] <plainJar> <outJar> [<classpathRoot> ...]"
        }
        val features = flags
            .lastOrNull()
            ?.removePrefix(FEATURES_FLAG)
            ?.let(KettleFeatures::parse)
            ?: KettleFeatures.DEFAULT
        context(IO.System) {
            main(
                plainJar = Path.of(positional[0]),
                outJar = Path.of(positional[1]),
                features = features,
                classpathRoots = positional.drop(2).map(Path::of).toTypedArray(),
            )
        }
    }

    context(io: IO)
    public fun main(
        plainJar: Path,
        outJar: Path,
        vararg classpathRoots: Path,
        features: KettleFeatures = KettleFeatures.DEFAULT,
    ) {
        val derived = DerivedJarAssembler.assemble(
            plainJar = plainJar,
            classpath = classpathRoots.toList(),
            workRoot = Files.createTempDirectory("kettle-consumer"),
            outJar = outJar,
            features = features,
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

    private const val FEATURES_FLAG: String = "--features="
}
