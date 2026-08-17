package dev.kettle.plugin

import dev.kettle.model.KettlePluginCoordinates
import dev.kettle.model.intermediate.KModule
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment

/**
 * kotlinc's entry point into Kettle, discovered via
 * `META-INF/services/org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar`.
 *
 * Only ONE extension point is used: `IrGenerationExtension`. No FIR extension is registered — Kettle
 * reads a finished IR module rather than participating in resolution (ARCHITECTURE.md), which keeps the
 * plugin off Kotlin's most volatile API surface (PITFALLS.md Pitfall 8).
 *
 * [onModuleExtracted] is a test seam, threaded through to [KettleIrGenerationExtension]: tests pass a
 * lambda to observe what was extracted from a real compilation without reaching into the compiler. It
 * defaults to a no-op so ServiceLoader discovery (which requires a no-arg-compatible constructor call
 * via `Class.newInstance`) keeps working in a real kotlinc invocation.
 *
 * [onIrModule] is a second, OPTIONAL test seam (04-03), threaded through to [KettleIrGenerationExtension]:
 * unlike [onModuleExtracted] it hands back the raw `IrModuleFragment` itself, before any Kettle extraction
 * runs, for tests (`DataClassIrOriginTest`) that need to inspect real Kotlin IR directly. Defaults to a
 * no-op for the same ServiceLoader reason as [onModuleExtracted].
 *
 * [configure] is a third test seam: kctfork constructs this registrar directly, bypassing CLI option
 * parsing, so tests that need `KettleConfigurationKeys.OUTPUT_DIR` set (e.g. to pin where `.tasty` lands)
 * have no other way to populate the [CompilerConfiguration] before [KettleIrGenerationExtension] reads it.
 * It runs before the extension is registered and defaults to a no-op.
 */
class KettlePluginRegistrar(
    private val onModuleExtracted: (KModule) -> Unit = {},
    private val configure: (CompilerConfiguration) -> Unit = {},
    private val onIrModule: (IrModuleFragment) -> Unit = {},
) : CompilerPluginRegistrar() {
    override val pluginId: String get() = KettlePluginCoordinates.PLUGIN_ID

    override val supportsK2: Boolean get() = true

    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        configure(configuration)
        IrGenerationExtension.registerExtension(
            KettleIrGenerationExtension(configuration, onModuleExtracted, onIrModule),
        )
    }
}
