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
 * [onModuleExtracted] is purely an observation seam: tests use it to assert on what was extracted without
 * reaching into the compiler. The extracted module is no longer discarded — [KettleTastyPipeline] runs
 * unconditionally, mapping it to Scala 3 shapes and writing `.tasty` output.
 */
class KettleIrGenerationExtension(
    private val configuration: CompilerConfiguration,
    private val onModuleExtracted: (KModule) -> Unit = {},
) : IrGenerationExtension {
    /** The most recent pipeline result, for tests that assert without touching the filesystem. */
    var lastReport: KettleTastyPipeline.Report? = null
        private set

    override fun generate(
        moduleFragment: IrModuleFragment,
        pluginContext: IrPluginContext,
    ) {
        val module = IrModuleExtractor().extract(moduleFragment)
        onModuleExtracted(module)
        lastReport = KettleTastyPipeline(configuration).run(module)
    }
}
