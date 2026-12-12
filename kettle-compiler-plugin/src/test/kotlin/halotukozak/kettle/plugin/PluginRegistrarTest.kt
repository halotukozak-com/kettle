package halotukozak.kettle.plugin

import com.tschuchort.compiletesting.KotlinCompilation
import halotukozak.kettle.model.KettlePluginCoordinates
import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.shouldCompile
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.junit.jupiter.api.Test
import java.util.ServiceLoader

/**
 * Proves a real kotlinc, driven by kctfork, loads [KettlePluginRegistrar] through service-loader
 * discovery and calls Kettle's `IrGenerationExtension` exactly once per module.
 */
class PluginRegistrarTest {
    @Test
    fun `plugin id is the single shared constant`() {
        KettlePluginRegistrar().pluginId shouldEqual KettlePluginCoordinates.PLUGIN_ID
        KettleCommandLineProcessor().pluginId shouldEqual KettlePluginCoordinates.PLUGIN_ID
    }

    @Test
    fun `service loader instantiates the registrar and the command line processor`() {
        ServiceLoader
            .load(CompilerPluginRegistrar::class.java)
            .map { it::class.java }
            .shouldContain(KettlePluginRegistrar::class.java)
        ServiceLoader
            .load(CommandLineProcessor::class.java)
            .map { it::class.java }
            .shouldContain(KettleCommandLineProcessor::class.java)
    }

    @Test
    fun `registrar declares K2 support`() {
        KettlePluginRegistrar().supportsK2.shouldBeTrue()
    }

    @Test
    fun `command line processor takes the outputDir and features options`() {
        val options = KettleCommandLineProcessor().pluginOptions
        options shouldHaveSize 2
        options.map { it.optionName } shouldEqual
            [KettleCommandLineProcessor.OUTPUT_DIR_OPTION, KettleCommandLineProcessor.FEATURES_OPTION]
    }

    @Test
    fun `the features option lands in the compiler configuration in its rendered form`() {
        val configuration = CompilerConfiguration()
        val processor = KettleCommandLineProcessor()
        processor.processOption(
            processor.pluginOptions.first { it.optionName == KettleCommandLineProcessor.FEATURES_OPTION },
            "curriedInline=false",
            configuration,
        )
        configuration[KettleConfigurationKeys.FEATURES] shouldEqual "curriedInline=false"
    }

    @Test
    fun `an unknown feature in the features option is refused when the option is read`() {
        val processor = KettleCommandLineProcessor()
        shouldThrow<IllegalArgumentException> {
            processor.processOption(
                processor.pluginOptions.first { it.optionName == KettleCommandLineProcessor.FEATURES_OPTION },
                "curriedInlne=false",
                CompilerConfiguration(),
            )
        }
    }

    @Test
    fun `compiling a valid source succeeds`() {
        val result = KettleCompilation.compile("Foo.kt" to "class Foo")
        result.result.exitCode shouldEqual KotlinCompilation.ExitCode.OK
    }

    @Test
    fun `the IrGenerationExtension is invoked exactly once per compilation`() {
        // KettleIrGenerationExtension.generate has a non-nullable IrPluginContext parameter, so the
        // Kotlin type system itself guarantees the plugin can never be invoked with a null context.
        val result = KettleCompilation.compile("Foo.kt" to "class Foo")
        result.shouldCompile()
        result.extractedModules shouldHaveSize 1
    }

    @Test
    fun `a genuine syntax error still fails the compilation`() {
        val result = KettleCompilation.compile("Bad.kt" to "class Bad {")
        result.result.exitCode shouldNotEqual KotlinCompilation.ExitCode.OK
    }

    @Test
    fun `META-INF service files register the registrar and processor by fully-qualified name`() {
        val registrarService = PluginRegistrarTest::class.java.classLoader
            .getResource("META-INF/services/org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar")
            ?.readText()
            ?.trim()
        val processorService = PluginRegistrarTest::class.java.classLoader
            .getResource("META-INF/services/org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor")
            ?.readText()
            ?.trim()
        registrarService shouldEqual "halotukozak.kettle.plugin.KettlePluginRegistrar"
        processorService shouldEqual "halotukozak.kettle.plugin.KettleCommandLineProcessor"
    }
}
