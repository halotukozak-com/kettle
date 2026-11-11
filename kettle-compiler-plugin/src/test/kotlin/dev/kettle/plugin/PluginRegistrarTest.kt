package dev.kettle.plugin

import com.tschuchort.compiletesting.KotlinCompilation
import dev.kettle.model.KettlePluginCoordinates
import dev.kettle.plugin.support.KettleCompilation
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

/**
 * Proves a real kotlinc, driven by kctfork, loads [KettlePluginRegistrar] through service-loader
 * discovery and calls Kettle's `IrGenerationExtension` exactly once per module.
 */
class PluginRegistrarTest {
    @Test
    fun `plugin id is the single shared constant`() {
        assertEquals(KettlePluginCoordinates.PLUGIN_ID, KettlePluginRegistrar().pluginId)
        assertEquals(KettlePluginCoordinates.PLUGIN_ID, KettleCommandLineProcessor().pluginId)
    }

    @Test
    fun `registrar declares K2 support`() {
        KettlePluginRegistrar().supportsK2.shouldBeTrue()
    }

    @Test
    fun `command line processor takes exactly one option, outputDir`() {
        val options = KettleCommandLineProcessor().pluginOptions
        assertEquals(1, options.size)
        assertEquals(KettleCommandLineProcessor.OUTPUT_DIR_OPTION, options.single().optionName)
    }

    @Test
    fun `compiling a valid source succeeds`() {
        val result = KettleCompilation.compile("Foo.kt" to "class Foo")
        assertEquals(KotlinCompilation.ExitCode.OK, result.result.exitCode)
    }

    @Test
    fun `the IrGenerationExtension is invoked exactly once per compilation`() {
        // KettleIrGenerationExtension.generate has a non-nullable IrPluginContext parameter, so the
        // Kotlin type system itself guarantees the plugin can never be invoked with a null context.
        val result = KettleCompilation.compile("Foo.kt" to "class Foo")
        withClue(result.messages) { result.success.shouldBeTrue() }
        assertEquals(1, result.extractedModules.size)
    }

    @Test
    fun `a genuine syntax error still fails the compilation`() {
        val result = KettleCompilation.compile("Bad.kt" to "class Bad {")
        assertNotEquals(KotlinCompilation.ExitCode.OK, result.result.exitCode)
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
        assertEquals("dev.kettle.plugin.KettlePluginRegistrar", registrarService)
        assertEquals("dev.kettle.plugin.KettleCommandLineProcessor", processorService)
    }
}
