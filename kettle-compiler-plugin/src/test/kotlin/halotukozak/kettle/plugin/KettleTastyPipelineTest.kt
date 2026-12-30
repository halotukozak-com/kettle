package halotukozak.kettle.plugin

import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.shouldCompile
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldStartWith
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSourceLocation
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.AbstractCliOption
import org.jetbrains.kotlin.compiler.plugin.CliOptionProcessingException
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.JVMConfigurationKeys
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Verifies the extractor -> mapper -> pickler -> on-disk `.tasty` chain end to end. Every test drives a
 * real kotlinc through [KettleCompilation], proving `.tasty` lands next to `.class` for each declaration
 * shape rather than trusting the emitter in isolation.
 */
class KettleTastyPipelineTest {
    // --- Configuration-resolution unit tests: no compiler invocation needed ---

    @Test
    fun `OUTPUT_DIR is a string key and the command line processor exposes the outputDir and features options`() {
        val options = KettleCommandLineProcessor().pluginOptions
        options shouldHaveSize 2
        options.map { it.optionName } shouldEqual ["outputDir", "features"]
        KettleCommandLineProcessor.OUTPUT_DIR_OPTION shouldEqual "outputDir"
    }

    @Test
    fun `processOption stores the outputDir value and throws on any other option`() {
        val processor = KettleCommandLineProcessor()
        val configuration = CompilerConfiguration()
        processor.processOption(
            processor.pluginOptions.first { it.optionName == KettleCommandLineProcessor.OUTPUT_DIR_OPTION },
            "/some/path",
            configuration,
        )
        configuration[KettleConfigurationKeys.OUTPUT_DIR] shouldEqual "/some/path"

        val unknown = object : AbstractCliOption {
            override val optionName = "notARealOption"
            override val valueDescription = ""
            override val description = ""
            override val required = false
            override val allowMultipleOccurrences = false
        }
        val ex = shouldThrow<CliOptionProcessingException> {
            processor.processOption(unknown, "x", configuration)
        }
        ex.message.shouldNotBeNull() shouldContain "notARealOption"
    }

    @Test
    fun `resolveOutputDir prefers the Kettle option, falls back to OUTPUT_DIRECTORY, else null`() {
        val empty = CompilerConfiguration()
        KettleTastyPipeline(empty).resolveOutputDir().shouldBeNull()

        val fallback = CompilerConfiguration()
        fallback.put(JVMConfigurationKeys.OUTPUT_DIRECTORY, java.io.File("/fallback/dir"))
        KettleTastyPipeline(fallback).resolveOutputDir() shouldEqual Path.of("/fallback/dir")

        val both = CompilerConfiguration()
        both.put(JVMConfigurationKeys.OUTPUT_DIRECTORY, java.io.File("/fallback/dir"))
        both.put(KettleConfigurationKeys.OUTPUT_DIR, "/kettle/dir")
        KettleTastyPipeline(both).resolveOutputDir() shouldEqual Path.of("/kettle/dir")
    }

    @Test
    fun `with no resolvable output directory the pipeline warns once, writes nothing, and never throws`() {
        val messages = mutableListOf<Pair<CompilerMessageSeverity, String>>()
        val collector = object : MessageCollector {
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
        configuration.kettleMessageCollector = collector

        val module = KModule(files = [KFileDecl(packageName = NES("a.b"), fileName = NES("Widget.kt"))])
        val report = KettleTastyPipeline(configuration).run(module)

        report.skippedNoOutputDir.shouldBeTrue()
        report.writtenFiles.shouldBeEmpty()
        messages shouldHaveSize 1
        messages.single().first shouldEqual CompilerMessageSeverity.WARNING
        messages.single().second shouldStartWith "Kettle:"
    }

    // --- Real-compiler tests, through kctfork ---

    @Test
    fun `a plain class produces a tasty beside its class file, and the compilation reports OK`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val widgetSource = """
            package a.b

            class Widget
        """.trimIndent()
        val [result, files] = compileAndList(tmp, "Widget.kt" to widgetSource)
        result.shouldCompile()
        files shouldContain "a/b/Widget.class"
        files shouldContain "a/b/Widget.tasty"
    }

    @Test
    fun `an interface hierarchy produces a tasty per declaration`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val shapesSource = """
            package a.b

            interface Shape
            class Circle : Shape
        """.trimIndent()
        val [result, files] = compileAndList(
            tmp,
            "Shapes.kt" to shapesSource,
        )
        result.shouldCompile()
        files shouldContain "a/b/Shape.tasty"
        files shouldContain "a/b/Circle.tasty"
    }

    @Test
    fun `a variance-annotated generic class produces a tasty`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val boxSource = """
            package a.b

            class Box<out A>
        """.trimIndent()
        val [result, files] = compileAndList(tmp, "Box.kt" to boxSource)
        result.shouldCompile()
        files shouldContain "a/b/Box.tasty"
    }

    @Test
    fun `an object produces a tasty and a Kettle-authored module class`(
        @TempDir tmp: Path,
    ) {
        //language=kotlin
        val soloSource = """
            package a.b

            object Solo {
              fun greet(): String = ""
            }
        """.trimIndent()
        val [result, files] = compileAndList(
            tmp,
            "Solo.kt" to soloSource,
        )
        result.shouldCompile()
        files shouldContain "a/b/Solo.tasty"
        files shouldContain "a/b/Solo.class"
    }

    @Test
    fun `a companion pair produces exactly one tasty plus a module class file`(
        @TempDir tmp: Path,
    ) {
        val [result, files] = compileAndList(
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
        result.shouldCompile()
        files shouldContain "a/b/Pair.tasty"
        files shouldNotContain "a/b/Pair$.tasty"
        files shouldContain "a/b/Pair$.class"
    }

    @Test
    fun `top-level declarations produce the package facade while kotlinc's own facade is untouched`(
        @TempDir tmp: Path,
    ) {
        val [result, files] = compileAndList(
            tmp,
            "Tops.kt" to
                //language=kotlin
                """
                package a.b

                fun topFun(x: Int): Int = x
                val topVal: Int = 2
                """.trimIndent(),
        )
        result.shouldCompile()
        files shouldContain $$"a/b/Tops$package.tasty"
        val classBytes = Files.readAllBytes(
            resolveOutDir(tmp).resolve($$"a/b/Tops$package.class"),
        )
        classBytes.toString(Charsets.ISO_8859_1) shouldContain "TASTY"
        files shouldContain $$"a/b/Tops$package$.class"
        files shouldContain "a/b/TopsKt.class"
    }

    @Test
    fun `an unrepresentable declaration is reported as a warning and does not fail the build`(
        @TempDir tmp: Path,
    ) {
        // Single- and multi-upper-bound type parameters are representable (the latter as a Scala 3
        // intersection bound); a REIFIED type parameter is not, so this fixture uses one to hit the
        // genuinely-unsupported path (UnsupportedConstruct.REIFIED_TYPE_PARAMETER).
        val [result] = compileAndList(
            tmp,
            "G.kt" to
                //language=kotlin
                """
                package a.b

                object G {
                  suspend inline fun <reified T> id(x: T): String = T::class.simpleName ?: "?"
                }
                """.trimIndent(),
        )
        result.shouldCompile()
        result.messages shouldContain "Kettle:"
    }

    // --- Helpers ---

    private fun resolveOutDir(tmp: Path): Path = tmp.resolve("classes")

    private fun compileAndList(
        tmp: Path,
        vararg sources: Pair<String, String>,
    ): Pair<halotukozak.kettle.plugin.support.KettleCompilationResult, List<String>> {
        val out = resolveOutDir(tmp).also(Files::createDirectories)
        val result = KettleCompilation.compile(*sources, workingDir = tmp.toFile(), outputDir = out.toFile())
        result.shouldCompile()
        val listing = Files.walk(out).use { s ->
            s
                .filter { Files.isRegularFile(it) }
                .map { out.relativize(it).toString() }
                .sorted()
                .toList()
        }
        return result to listing
    }
}
