package halotukozak.kettle.plugin

import halotukozak.kettle.emitter.Scala3TastyEmitter
import halotukozak.kettle.emitter.classfile.refusingEveryReifiedVariant
import halotukozak.kettle.mapper.MappedUnit
import halotukozak.kettle.mapper.mapped
import halotukozak.kettle.model.KettleFeatures
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.UnsupportedFeature
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.JVMConfigurationKeys
import java.nio.file.Path

/**
 * The map-and-emit half of Kettle: a [KModule] in, `.tasty` files on disk out.
 *
 * `KettleIrGenerationExtension.generate` used to hand the extracted module to a no-op lambda and discard
 * it; this closes that gap.
 *
 * Never throws on user code. A Kotlin construct Kettle cannot represent is reported as a WARNING through
 * the compiler's own [org.jetbrains.kotlin.cli.common.messages.MessageCollector] and skipped; failing the
 * user's Kotlin build because Kettle cannot describe one declaration in Scala 3 terms would be the wrong
 * trade. The [UnsupportedFeature] registry
 * NEVER escalates past [CompilerMessageSeverity.WARNING] — a diagnosable gap must not fail a user's build.
 */
internal class KettleTastyPipeline(private val configuration: CompilerConfiguration) {
    /** What one module produced. Returned so tests can assert without reading the filesystem. */
    internal data class Report(
        val writtenFiles: List<Path>,
        val diagnostics: List<String>,
        val unsupported: List<UnsupportedFeature> = [],
        val skippedNoOutputDir: Boolean,
    )

    @IgnorableReturnValue
    internal fun run(module: KModule): Report = when (val outDir = resolveOutputDir()) {
        null -> {
            warn(
                "no output directory available (neither the '${KettleCommandLineProcessor.OUTPUT_DIR_OPTION}' " +
                    "plugin option nor JVMConfigurationKeys.OUTPUT_DIRECTORY is set); no .tasty was written",
            )
            Report([], [], skippedNoOutputDir = true)
        }

        else -> {
            val mapped = module.mapped(features())
            for (feature in mapped.unsupported) {
                warn(feature.render())
            }
            val emitter = Scala3TastyEmitter()
            val written = mapped.units.flatMap { mappedUnit ->
                emitter.writeTo(
                    unit = mappedUnit.unit,
                    outDir = outDir,
                    createRootClassFile = mappedUnit.kettleMustCreateRootClassFile,
                )
            }
            writeFallbacks(module, mapped.units, emitter, outDir)
            Report(written, mapped.diagnostics, unsupported = mapped.unsupported, skippedNoOutputDir = false)
        }
    }

    /**
     * The reified marker scan decides from IR whether the bytecode rewrite can replay a host body, before the bytes
     * exist. Each unit declaring a reified variant therefore also gets a fallback without one, which
     * `TastyAttributionPass` puts in place when the rewrite refuses a variant of that unit.
     */
    private fun writeFallbacks(
        module: KModule,
        units: List<MappedUnit>,
        emitter: Scala3TastyEmitter,
        outDir: Path
    ) {
        val refusing = module.refusingEveryReifiedVariant()
        if (refusing == module) return
        val emitted = units.associate { it.unit.tastyPath to it.unit }
        for (fallback in refusing.mapped(features()).units) {
            val original = emitted[fallback.unit.tastyPath]
            if (original != null && original != fallback.unit) emitter.writeFallbackTo(fallback.unit, outDir)
        }
    }

    /**
     * Kettle's explicit option wins over the compiler's own key: the Gradle plugin passes the exact Kotlin
     * classes directory, which is the directory the `.tasty` must sit in, whereas `OUTPUT_DIRECTORY` is
     * whatever the invocation happened to set.
     */
    internal fun resolveOutputDir(): Path? = configuration[KettleConfigurationKeys.OUTPUT_DIR]?.let(Path::of)
        ?: configuration[JVMConfigurationKeys.OUTPUT_DIRECTORY]?.toPath()

    private fun features(): KettleFeatures =
        configuration[KettleConfigurationKeys.FEATURES]?.let(KettleFeatures::parse) ?: KettleFeatures.DEFAULT

    private fun warn(message: String) {
        configuration.kettleMessageCollector.report(CompilerMessageSeverity.WARNING, "Kettle: $message", null)
    }
}
