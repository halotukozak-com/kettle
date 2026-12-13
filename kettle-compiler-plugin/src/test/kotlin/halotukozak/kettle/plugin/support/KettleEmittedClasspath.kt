package halotukozak.kettle.plugin.support

import halotukozak.kettle.emitter.classfile.TastyAttributionPass
import halotukozak.kettle.model.KettleFeatures
import io.kotest.assertions.withClue
import io.kotest.matchers.comparables.shouldBeGreaterThan
import java.nio.file.Files
import java.nio.file.Path

/** A Kotlin compilation's output, after Kettle emitted TASTY into it and attributed the class files. */
class KettleEmittedOutput(
    val classesDir: Path,
    val compilerMessages: String,
    val attribution: TastyAttributionPass.Report,
) {
    /** Relative paths of every file in [classesDir], sorted — the whole observable outcome, for assertions. */
    val files: List<String> by lazy {
        Files.walk(classesDir).use { stream ->
            stream
                .filter { Files.isRegularFile(it) }
                .map { classesDir.relativize(it).toString().replace('\\', '/') }
                .sorted()
                .toList()
        }
    }

    /** Kettle's own diagnostics, if any. A clean fixture must produce none. */
    val kettleWarnings: List<String> = compilerMessages.lines().filter { "Kettle:" in it }
}

/**
 * Runs the complete Kettle pipeline over Kotlin source and returns a directory a real `scalac` can consume.
 *
 * Three steps, in this order, because the order is forced by the compiler:
 *  1. a real kotlinc (kctfork) with `KettlePluginRegistrar` attached — `IrGenerationExtension` extracts,
 *     maps and writes `.tasty` files, plus the class files kotlinc will never produce
 *  2. kotlinc finishes and writes its own `.class` files
 *  3. [TastyAttributionPass] patches those class files with the `TASTY`+`Scala` attributes — it cannot run
 *     earlier, because at step 1 no `.class` file exists yet
 *
 * Without step 3 the emitted `.tasty` is silently ignored by scalac 3.3.8 and every
 * acceptance test below would pass for entirely the wrong reason.
 */
object KettleEmittedClasspath {
    fun from(
        tmp: Path,
        vararg sources: Pair<String, String>,
        jvmTarget: String? = null,
        extraArgs: List<String> = [],
        features: KettleFeatures = KettleFeatures.DEFAULT,
    ): KettleEmittedOutput {
        val classesDir = Files.createDirectories(tmp.resolve("classes"))
        val result = KettleCompilation.compile(
            *sources,
            workingDir = tmp.toFile(),
            outputDir = classesDir.toFile(),
            jvmTarget = jvmTarget,
            extraArgs = extraArgs,
            features = features,
        )
        return finish(classesDir, result)
    }

    /** [from], but over real `.kt` files on disk. See [KettleCompilation.compileFiles]. */
    fun fromFiles(
        tmp: Path,
        files: List<Path>,
        features: KettleFeatures = KettleFeatures.DEFAULT,
    ): KettleEmittedOutput {
        val classesDir = Files.createDirectories(tmp.resolve("classes"))
        val result = KettleCompilation.compileFiles(
            files,
            workingDir = tmp.toFile(),
            outputDir = classesDir.toFile(),
            features = features,
        )
        return finish(classesDir, result)
    }

    private fun finish(classesDir: Path, result: KettleCompilationResult): KettleEmittedOutput {
        withClue("the Kotlin fixture did not compile — fix the fixture, not the assertion") { result.shouldCompile() }
        val attribution = TastyAttributionPass.run(classesDir)
        withClue(
            { "no .tasty was found under $classesDir; the plugin wrote nothing. Compiler said:\n" + result.messages },
        ) {
            attribution.total shouldBeGreaterThan 0
        }
        return KettleEmittedOutput(classesDir, result.messages, attribution)
    }
}
