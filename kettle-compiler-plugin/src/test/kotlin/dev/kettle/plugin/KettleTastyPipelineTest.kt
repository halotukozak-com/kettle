@file:OptIn(CompilerConfiguration.Internals::class)

package dev.kettle.plugin

import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.plugin.support.KettleCompilation
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.CliOptionProcessingException
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.JVMConfigurationKeys
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Closes the two "NOT WIRED" key links 03-VERIFICATION.md identified: extractor -> mapper -> pickler, and
 * pickler -> an on-disk `.tasty`. Every real-compilation test drives a real kotlinc through
 * [KettleCompilation], proving `.tasty` lands next to `.class` for every Phase 3 shape rather than trusting
 * the emitter in isolation.
 */
class KettleTastyPipelineTest {
    // --- Configuration-resolution unit tests: no compiler invocation needed ---

    @Test
    fun `OUTPUT_DIR is a string key and the command line processor exposes exactly one option named outputDir`() {
        val options = KettleCommandLineProcessor().pluginOptions
        assertEquals(1, options.size)
        assertEquals(KettleCommandLineProcessor.OUTPUT_DIR_OPTION, options.single().optionName)
        assertEquals("outputDir", KettleCommandLineProcessor.OUTPUT_DIR_OPTION)
    }

    @Test
    fun `processOption stores the outputDir value and throws on any other option`() {
        val processor = KettleCommandLineProcessor()
        val configuration = CompilerConfiguration()
        processor.processOption(processor.pluginOptions.single(), "/some/path", configuration)
        assertEquals("/some/path", configuration[KettleConfigurationKeys.OUTPUT_DIR])

        val unknown =
            object : org.jetbrains.kotlin.compiler.plugin.AbstractCliOption {
                override val optionName = "notARealOption"
                override val valueDescription = ""
                override val description = ""
                override val required = false
                override val allowMultipleOccurrences = false
            }
        val ex =
            assertThrows(CliOptionProcessingException::class.java) {
                processor.processOption(unknown, "x", configuration)
            }
        assertTrue(ex.message!!.contains("notARealOption"), ex.message)
    }

    @Test
    fun `resolveOutputDir prefers the Kettle option, falls back to OUTPUT_DIRECTORY, else null`() {
        val empty = CompilerConfiguration()
        assertNull(KettleTastyPipeline(empty).resolveOutputDir())

        val fallback = CompilerConfiguration()
        fallback.put(JVMConfigurationKeys.OUTPUT_DIRECTORY, java.io.File("/fallback/dir"))
        assertEquals(Path.of("/fallback/dir"), KettleTastyPipeline(fallback).resolveOutputDir())

        val both = CompilerConfiguration()
        both.put(JVMConfigurationKeys.OUTPUT_DIRECTORY, java.io.File("/fallback/dir"))
        both.put(KettleConfigurationKeys.OUTPUT_DIR, "/kettle/dir")
        assertEquals(Path.of("/kettle/dir"), KettleTastyPipeline(both).resolveOutputDir())
    }

    @Test
    fun `with no resolvable output directory the pipeline warns once, writes nothing, and never throws`() {
        val messages = mutableListOf<Pair<CompilerMessageSeverity, String>>()
        val collector =
            object : MessageCollector {
                override fun clear() {}

                override fun hasErrors(): Boolean = false

                override fun report(
                    severity: CompilerMessageSeverity,
                    message: String,
                    location: CompilerMessageSourceLocation?,
                ) {
                    messages += severity to message
                }
            }
        val configuration = CompilerConfiguration()
        configuration.put(CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY, collector)

        val module = KModule(files = listOf(KFileDecl(packageName = "a.b", fileName = "Widget.kt")))
        val report = KettleTastyPipeline(configuration).run(module)

        assertTrue(report.skippedNoOutputDir)
        assertTrue(report.writtenFiles.isEmpty())
        assertEquals(1, messages.size)
        assertEquals(CompilerMessageSeverity.WARNING, messages.single().first)
        assertTrue(messages.single().second.startsWith("Kettle:"), messages.single().second)
    }

    // --- Real-compiler tests: every Phase 3 shape, through kctfork ---

    @Test
    fun `a plain class produces a tasty beside its class file, and the compilation reports OK`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val widgetSource =
            """
            package a.b

            class Widget
            """.trimIndent()
        val (result, files) = compileAndList(tmp, "Widget.kt" to widgetSource)
        assertTrue(result.success, result.messages)
        assertTrue(files.contains("a/b/Widget.class"), "kotlinc's own output must still be there: $files")
        assertTrue(files.contains("a/b/Widget.tasty"), "the .tasty must sit beside it: $files")
    }

    @Test
    fun `an interface hierarchy produces a tasty per declaration`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val shapesSource =
            """
            package a.b

            interface Shape
            class Circle : Shape
            """.trimIndent()
        val (result, files) =
            compileAndList(
                tmp,
                "Shapes.kt" to shapesSource,
            )
        assertTrue(result.success, result.messages)
        assertTrue(files.contains("a/b/Shape.tasty"), "files were: $files")
        assertTrue(files.contains("a/b/Circle.tasty"), "files were: $files")
    }

    @Test
    fun `a variance-annotated generic class produces a tasty`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val boxSource =
            """
            package a.b

            class Box<out A>
            """.trimIndent()
        val (result, files) = compileAndList(tmp, "Box.kt" to boxSource)
        assertTrue(result.success, result.messages)
        assertTrue(files.contains("a/b/Box.tasty"), "files were: $files")
    }

    @Test
    fun `an object produces a tasty and a Kettle-authored module class`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val soloSource =
            """
            package a.b

            object Solo {
              fun greet(): String = ""
            }
            """.trimIndent()
        val (result, files) =
            compileAndList(
                tmp,
                "Solo.kt" to soloSource,
            )
        assertTrue(result.success, result.messages)
        assertTrue(files.contains("a/b/Solo.tasty"), "files were: $files")
        assertTrue(files.contains($$"a/b/Solo$.class"), "files were: $files")
    }

    @Test
    fun `a companion pair produces exactly one tasty plus a module class file`(
        @TempDir tmp: Path,
    ) {
        val (result, files) =
            compileAndList(
                tmp,
                "Pair.kt" to
                    //language=kotlin
                    """
                    package a.b

                    class Pair {
                      companion object {
                        fun make(): Pair = Pair()
                      }
                    }
                    """.trimIndent(),
            )
        assertTrue(result.success, result.messages)
        assertTrue(files.contains("a/b/Pair.tasty"), "files were: $files")
        assertFalse(files.any { it == $$"a/b/Pair$.tasty" }, "a companion must not get its own .tasty: $files")
        assertTrue(files.contains($$"a/b/Pair$.class"), "files were: $files")
    }

    @Test
    fun `top-level declarations produce the package facade while kotlinc's own facade is untouched`(
        @TempDir tmp: Path,
    ) {
        val (result, files) =
            compileAndList(
                tmp,
                "Tops.kt" to
                    //language=kotlin
                    """
                    package a.b

                    fun topFun(x: Int): Int = x
                    val topVal: Int = 2
                    """.trimIndent(),
            )
        assertTrue(result.success, result.messages)
        assertTrue(files.contains($$"a/b/Tops$package.tasty"), "files were: $files")
        val classBytes =
            Files.readAllBytes(
                resolveOutDir(tmp).resolve($$"a/b/Tops$package.class"),
            )
        assertTrue(
            String(classBytes, Charsets.ISO_8859_1).contains("TASTY"),
            "the facade root class must be attributed",
        )
        assertTrue(files.contains($$"a/b/Tops$package$.class"), "files were: $files")
        assertTrue(files.contains("a/b/TopsKt.class"), "kotlinc's own facade must be left alone: $files")
    }

    @Test
    fun `an unrepresentable declaration is reported as a warning and does not fail the build`(
        @TempDir tmp: Path,
    ) {
        // 08-06 made a function's own single-bound type parameter representable and BOUNDS-01 (Phase 15)
        // made a multi-upper-bound one representable (emitted as a Scala 3 intersection bound) -- this
        // fixture uses a REIFIED type parameter instead, still genuinely unrepresentable in v1
        // (UnsupportedConstruct.REIFIED_TYPE_PARAMETER, tracked as FUTURE-01).
        val (result, _) =
            compileAndList(
                tmp,
                "G.kt" to
                    //language=kotlin
                    """
                    package a.b

                    class G {
                      inline fun <reified T> id(x: T): String = T::class.simpleName ?: "?"
                    }
                    """.trimIndent(),
            )
        assertTrue(result.success, result.messages)
        assertTrue(result.messages.contains("Kettle:"), "messages were:\n" + result.messages)
    }

    // --- Helpers ---

    private fun resolveOutDir(tmp: Path): Path = tmp.resolve("classes")

    private fun compileAndList(
        tmp: Path,
        vararg sources: Pair<String, String>,
    ): Pair<dev.kettle.plugin.support.KettleCompilationResult, List<String>> {
        val out = resolveOutDir(tmp).also { Files.createDirectories(it) }
        val result = KettleCompilation.compile(*sources, workingDir = tmp.toFile(), outputDir = out.toFile())
        check(result.success) { "compilation failed:\n" + result.messages }
        val listing =
            Files.walk(out).use { s ->
                s
                    .filter { Files.isRegularFile(it) }
                    .map { out.relativize(it).toString() }
                    .sorted()
                    .toList()
            }
        return result to listing
    }
}
