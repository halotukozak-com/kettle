package dev.kettle.plugin

import dev.kettle.model.intermediate.KModule
import dev.kettle.plugin.ir.IrModuleExtractor
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment

/**
 * Kettle's single compiler hook. Fires once per module, after Fir2Ir and BEFORE any JVM lowering — which
 * is why `IrFile.declarations` still holds top-level functions/properties directly and no `FooKt` facade
 * class exists yet (03-RESEARCH.md Pitfall A).
 *
 * [onModuleExtracted] is a test seam: plan 03-07 replaces the default no-op with the map-and-emit
 * pipeline, and tests use it to assert on what was extracted without reaching into the compiler.
 */
class KettleIrGenerationExtension(
    private val configuration: CompilerConfiguration,
    private val onModuleExtracted: (KModule) -> Unit = {},
) : IrGenerationExtension {

    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        onModuleExtracted(IrModuleExtractor().extract(moduleFragment))
    }
}
