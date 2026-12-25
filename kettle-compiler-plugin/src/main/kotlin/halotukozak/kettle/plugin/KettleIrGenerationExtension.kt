package halotukozak.kettle.plugin

import halotukozak.kettle.metadata.ClasspathExpectActuals
import halotukozak.kettle.metadata.InlineCalleeReader
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.plugin.ir.IrModuleExtractor
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.cli.jvm.config.jvmClasspathRoots
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import java.io.File

/**
 * Kettle's single compiler hook. Fires once per module, after Fir2Ir and BEFORE any JVM lowering — which
 * is why `IrFile.declarations` still holds top-level functions/properties directly and no `FooKt` facade
 * class exists yet.
 *
 * [onModuleExtracted] is purely an observation seam: tests use it to assert on what was extracted without
 * reaching into the compiler. The extracted module is no longer discarded — [KettleTastyPipeline] runs
 * unconditionally, mapping it to Scala 3 shapes and writing `.tasty` output.
 *
 * [onIrModule] is a second, optional observation seam: unlike [onModuleExtracted], which only sees the
 * already-converted [KModule], this hands back the raw `IrModuleFragment` itself — used by
 * `DataClassIrOriginTest` to inspect real `IrDeclarationOrigin`/`IrEnumEntry` shapes directly. Defaults to
 * a no-op so no production behaviour changes and no existing call site breaks.
 */
internal class KettleIrGenerationExtension(
    private val configuration: CompilerConfiguration,
    private val onModuleExtracted: (KModule) -> Unit = {},
    private val onIrModule: (IrModuleFragment) -> Unit = {},
) : IrGenerationExtension {
    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        onIrModule(moduleFragment)
        val classpath = configuration.jvmClasspathRoots.map(File::toPath)
        val module = IrModuleExtractor(
            ClasspathExpectActuals(classpath)::actualOf,
            InlineCalleeReader(classpath),
        ).extract(moduleFragment)
        onModuleExtracted(module)
        KettleTastyPipeline(configuration).run(module)
    }
}
