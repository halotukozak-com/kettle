package dev.kettle.plugin.support

import com.tschuchort.compiletesting.JvmCompilationResult
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import dev.kettle.model.intermediate.KModule
import dev.kettle.plugin.KettleCommandLineProcessor
import dev.kettle.plugin.KettleConfigurationKeys
import dev.kettle.plugin.KettlePluginRegistrar
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Path
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment

/** Result of compiling Kotlin sources with the Kettle plugin attached. */
data class KettleCompilationResult(
    val result: JvmCompilationResult,
    val extractedModules: List<KModule>,
) {
    val success: Boolean get() = result.exitCode == KotlinCompilation.ExitCode.OK
    val messages: String get() = result.messages
    val outputDirectory: File get() = result.outputDirectory
    val outputDirectoryPath: Path get() = result.outputDirectory.toPath()
}

/**
 * Runs a real kotlinc in-process with Kettle's own registrar attached (kctfork 0.13.0).
 *
 * kctfork 0.13.0 exposes the K2 names `compilerPluginRegistrars` / `commandLineProcessors`. The
 * `compilerPlugins` / `ComponentRegistrar` fields the public README shows are stale K1 API and do not
 * exist — verified by javap during Phase 3 planning (03-RESEARCH.md Open Question 3).
 *
 * [KettlePluginRegistrar] takes `onModuleExtracted` as a constructor parameter rather than being
 * subclassed here — simpler than an anonymous `ExtensionStorage.registerExtensions` override, and it
 * keeps this test harness from re-implementing registration.
 */
object KettleCompilation {
    fun compile(
        vararg sources: Pair<String, String>,
        workingDir: File? = null,
        outputDir: File? = null,
        onIrModule: (IrModuleFragment) -> Unit = {},
    ): KettleCompilationResult {
        val extracted = mutableListOf<KModule>()
        val compilation =
            KotlinCompilation().apply {
                this.sources = sources.map { (name, text) -> SourceFile.kotlin(name, text) }
                compilerPluginRegistrars =
                    listOf(
                        KettlePluginRegistrar(
                            onModuleExtracted = { extracted.add(it) },
                            configure = { configuration ->
                                outputDir?.let {
                                    configuration.put(KettleConfigurationKeys.OUTPUT_DIR, it.absolutePath)
                                }
                            },
                            onIrModule = onIrModule,
                        ),
                    )
                commandLineProcessors = listOf(KettleCommandLineProcessor())
                inheritClassPath = true
                messageOutputStream = ByteArrayOutputStream()
                workingDir?.let { this.workingDir = it }
            }
        return KettleCompilationResult(compilation.compile(), extracted)
    }
}
