package dev.kettle.plugin

import dev.kettle.emitter.Scala3TastyEmitter
import dev.kettle.mapper.KotlinToScala3Mapper
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.intermediate.UnsupportedFeature
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.JVMConfigurationKeys
import java.nio.file.Path

/**
 * The map-and-emit half of Kettle: a [KModule] in, `.tasty` files on disk out.
 *
 * This is the link 03-VERIFICATION.md found missing — before it existed,
 * `KettleIrGenerationExtension.generate` handed the extracted module to a no-op lambda and discarded it.
 *
 * Never throws on user code. A Kotlin construct Phase 3 cannot represent is reported as a WARNING through
 * the compiler's own [MessageCollector] and skipped; failing the user's Kotlin build because Kettle cannot
 * describe one declaration in Scala 3 terms would be the wrong trade. This is a hard rule (08-04): the
 * [UnsupportedFeature] registry NEVER escalates past [CompilerMessageSeverity.WARNING] — a diagnosable gap
 * must not fail a user's Kotlin build.
 */
class KettleTastyPipeline(
    private val configuration: CompilerConfiguration,
) {
    /** What one module produced. Returned so tests can assert without reading the filesystem. */
    data class Report(
        val writtenFiles: List<Path>,
        val diagnostics: List<String>,
        val unsupported: List<UnsupportedFeature> = emptyList(),
        val skippedNoOutputDir: Boolean,
    ) {
        /** Grouped by category — what 08-10's Arrow-scale smoke test asserts against. */
        val unsupportedByConstruct: Map<UnsupportedConstruct, List<UnsupportedFeature>>
            get() = unsupported.groupBy { it.construct }
    }

    fun run(module: KModule): Report {
        val outDir = resolveOutputDir()
        if (outDir == null) {
            warn(
                "no output directory available (neither the '${KettleCommandLineProcessor.OUTPUT_DIR_OPTION}' " +
                    "plugin option nor JVMConfigurationKeys.OUTPUT_DIRECTORY is set); no .tasty was written",
            )
            return Report(emptyList(), emptyList(), skippedNoOutputDir = true)
        }
        val mapped = KotlinToScala3Mapper().map(module)
        mapped.unsupported.forEach { warn(it.render()) }
        val emitter = Scala3TastyEmitter()
        val written =
            mapped.units.flatMap { mappedUnit ->
                emitter.writeTo(
                    unit = mappedUnit.unit,
                    outDir = outDir,
                    createRootClassFile = mappedUnit.kettleMustCreateRootClassFile,
                )
            }
        return Report(written, mapped.diagnostics, unsupported = mapped.unsupported, skippedNoOutputDir = false)
    }

    /**
     * Kettle's explicit option wins over the compiler's own key: the Gradle plugin (03-09) passes the exact
     * Kotlin classes directory, which is the directory the `.tasty` must sit in, whereas
     * `OUTPUT_DIRECTORY` is whatever the invocation happened to set.
     */
    internal fun resolveOutputDir(): Path? =
        configuration[KettleConfigurationKeys.OUTPUT_DIR]?.let { Path.of(it) }
            ?: configuration[JVMConfigurationKeys.OUTPUT_DIRECTORY]?.toPath()

    private fun warn(message: String) {
        val collector =
            configuration[CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY]
                ?: MessageCollector.NONE
        collector.report(CompilerMessageSeverity.WARNING, "Kettle: $message", null)
    }
}
