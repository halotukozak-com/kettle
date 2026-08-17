package dev.kettle.gradle

import dev.kettle.gradle.support.KettleSampleProject
import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * TYPE-01 / ROADMAP Success Criterion 1: "Running a Gradle build on a Kotlin module with the plugin applied
 * produces a `.tasty` file alongside the normal `.class` output."
 *
 * This is the only test in the repository that runs a real Gradle build. kctfork (03-07) proves the
 * compiler-plugin half in process; it cannot prove that the Gradle plugin puts the compiler plugin on
 * kotlinc's classpath, passes the right output directory, or orders the attribution task correctly.
 */
class KettleGradlePluginFunctionalTest {
    /** TASTY magic, as written by TastyFileWriter.assemble. */
    private val tastyMagic = byteArrayOf(0x5C, 0xA1.toByte(), 0xAB.toByte(), 0x1F)

    @Test
    fun `a gradle build produces a tasty file beside every class file`(
        @TempDir projectDir: Path,
    ) {
        val result = build(projectDir)

        assertEquals(TaskOutcome.SUCCESS, result.task(":compileKotlin")?.outcome, result.output)
        assertEquals(
            TaskOutcome.SUCCESS,
            result.task(":kettleAttachTastyMain")?.outcome,
            "the attribution task did not run — check compileAllTaskName wiring\n" + result.output,
        )

        val produced = outputListing(projectDir)
        // The literal success criterion: the .class and the .tasty, same directory, same build.
        assertTrue("com/example/Widget.class" in produced, "produced: $produced")
        assertTrue("com/example/Widget.tasty" in produced, "produced: $produced")
        assertTrue("com/example/Greeter.tasty" in produced, "produced: $produced")
        assertTrue("com/example/Circle.tasty" in produced, "produced: $produced")
        assertTrue("com/example/Solo.tasty" in produced, "produced: $produced")
        // Kettle authors the module class kotlinc never emits.
        assertTrue($$"com/example/Solo$.class" in produced, "produced: $produced")
    }

    @Test
    fun `the emitted tasty is a real TASTY file and its class file was attributed`(
        @TempDir projectDir: Path,
    ) {
        build(projectDir)
        val classesDir =
            projectDir
                .resolve(KettleSampleProject.CLASSES_DIR)
                .resolve(KettleSampleProject.PACKAGE_DIR)

        val tasty = Files.readAllBytes(classesDir.resolve("Widget.tasty"))
        assertArrayEquals(
            tastyMagic,
            tasty.copyOfRange(0, 4),
            "not a TASTY file — first bytes were " + tasty.take(4).joinToString { "%02X".format(it) },
        )

        val widgetClass =
            String(
                Files.readAllBytes(classesDir.resolve("Widget.class")),
                StandardCharsets.ISO_8859_1,
            )
        assertTrue(
            widgetClass.contains("TASTY"),
            "kotlinc's own Widget.class was never attributed, so scalac would silently ignore Widget.tasty",
        )
    }

    @Test
    fun `no declaration in the sample is reported as unrepresentable`(
        @TempDir projectDir: Path,
    ) {
        val result = build(projectDir)
        // "Kettle:" alone is too broad a substring: TastyAttributionMain also logs a benign "Kettle:
        // attributed ... patched=N created=N unchanged=N" success line on every run, which is not a
        // diagnostic. Only lines other than that one are unrepresentable-declaration warnings.
        val warnings = result.output.lines().filter { "Kettle:" in it && "Kettle: attributed" !in it }
        assertTrue(
            warnings.isEmpty(),
            "the sample should be fully representable, but the build reported:\n" + warnings.joinToString("\n"),
        )
    }

    @Test
    fun `a second build changes neither the tasty nor the attributed class file`(
        @TempDir projectDir: Path,
    ) {
        KettleSampleProject.write(projectDir)
        val classesDir =
            projectDir
                .resolve(KettleSampleProject.CLASSES_DIR)
                .resolve(KettleSampleProject.PACKAGE_DIR)

        runner(projectDir).build()
        val tastyAfterFirst = Files.readAllBytes(classesDir.resolve("Widget.tasty"))
        val classAfterFirst = Files.readAllBytes(classesDir.resolve("Widget.class"))

        val second = runner(projectDir).build()

        assertEquals(TaskOutcome.UP_TO_DATE, second.task(":compileKotlin")?.outcome, second.output)
        assertEquals(
            TaskOutcome.SUCCESS,
            second.task(":kettleAttachTastyMain")?.outcome,
            "attribution must re-run even when compilation is up to date\n" + second.output,
        )
        assertArrayEquals(tastyAfterFirst, Files.readAllBytes(classesDir.resolve("Widget.tasty")))
        assertArrayEquals(
            classAfterFirst,
            Files.readAllBytes(classesDir.resolve("Widget.class")),
            "the TASTY attributes were appended a second time — TastyAttributionPass is not idempotent " +
                "across builds",
        )
    }

    @Test
    fun `the assembled jar carries the tasty files alongside the class files`(
        @TempDir projectDir: Path,
    ) {
        build(projectDir)
        val jar = projectDir.resolve("build/libs/kettle-sample.jar")
        assertTrue(Files.exists(jar), "no jar was produced by the build")

        val entries =
            java.util.zip.ZipFile(jar.toFile()).use { zip ->
                zip
                    .stream()
                    .map { it.name }
                    .sorted()
                    .toList()
            }
        assertTrue("com/example/Widget.class" in entries, "jar entries: $entries")
        assertTrue("com/example/Widget.tasty" in entries, "jar entries: $entries")
        assertTrue($$"com/example/Solo$.class" in entries, "jar entries: $entries")
    }

    private fun runner(projectDir: Path): GradleRunner =
        // No withPluginClasspath(): id("dev.kettle") is resolved by Maven coordinate from the build-local
        // test repo, exactly like a real consumer, since TestKit injection isolates the injected plugin
        // classloader from the Kotlin Gradle Plugin's own classes (see KettleSampleProject's kdoc).
        GradleRunner
            .create()
            .withProjectDir(projectDir.toFile())
            .withArguments("build", "--stacktrace")
            .forwardOutput()

    private fun build(projectDir: Path): BuildResult {
        KettleSampleProject.write(projectDir)
        return runner(projectDir).build()
    }

    private fun outputListing(projectDir: Path): List<String> {
        val classesDir = projectDir.resolve(KettleSampleProject.CLASSES_DIR)
        return Files.walk(classesDir).use { stream ->
            stream
                .filter { Files.isRegularFile(it) }
                .map { classesDir.relativize(it).toString().replace('\\', '/') }
                .sorted()
                .toList()
        }
    }
}
