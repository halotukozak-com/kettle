package halotukozak.kettle.gradle

import halotukozak.kettle.gradle.support.KettleSampleProject
import halotukozak.kettle.gradle.support.ciMirrorArgs
import halotukozak.kettle.gradle.testing.shouldBeUpToDate
import halotukozak.kettle.gradle.testing.shouldHaveSucceeded
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.writeText

/**
 * Running a Gradle build on a Kotlin module with the plugin applied produces a `.tasty` file alongside the
 * normal `.class` output.
 *
 * This is the only test in the repository that runs a real Gradle build. kctfork proves the compiler-plugin
 * half in process; it cannot prove that the Gradle plugin puts the compiler plugin on kotlinc's classpath,
 * passes the right output directory, or orders the attribution task correctly.
 */
class KettleGradlePluginFunctionalTest {
    /** TASTY magic, as written by TastyFileWriter.assemble. */
    private val tastyMagic = byteArrayOf(0x5C, 0xA1.toByte(), 0xAB.toByte(), 0x1F)

    @Test
    fun `a gradle build produces a tasty file beside every class file`(
        @TempDir projectDir: Path,
    ) {
        val result = build(projectDir)

        result shouldHaveSucceeded ":compileKotlin"
        result shouldHaveSucceeded ":kettleAttachTastyMain"

        val produced = outputListing(projectDir)
        // The literal success criterion: the .class and the .tasty, same directory, same build.
        produced shouldContain "com/example/Widget.class"
        produced shouldContain "com/example/Widget.tasty"
        produced shouldContain "com/example/Greeter.tasty"
        produced shouldContain "com/example/Circle.tasty"
        produced shouldContain "com/example/Solo.tasty"
        // The object is kotlinc's own single-instance class; Kettle authors the holder class kotlinc never emits.
        produced shouldContain "com/example/Solo.class"
        produced shouldContain $$"com/example/Solo$object$package.class"
        produced shouldContain $$"com/example/Solo$object$package.tasty"
    }

    @Test
    fun `a project on an older Java toolchain still gets its class files attributed`(
        @TempDir projectDir: Path,
    ) {
        KettleSampleProject.write(projectDir, jvmToolchain = 8)

        val result = runner(projectDir).build()

        result shouldHaveSucceeded ":kettleAttachTastyMain"
        val widgetClass = Files.readAllBytes(
            projectDir
                .resolve(KettleSampleProject.CLASSES_DIR)
                .resolve(KettleSampleProject.PACKAGE_DIR)
                .resolve("Widget.class"),
        )
        widgetClass.toString(StandardCharsets.ISO_8859_1) shouldContain "TASTY"
    }

    @Test
    fun `a reified function calling into another module still gets its evidence variant`(
        @TempDir projectDir: Path,
    ) {
        KettleSampleProject.write(projectDir)
        projectDir.resolve("settings.gradle.kts").appendText("\ninclude(\"util\")\n")
        projectDir.resolve("build.gradle.kts").appendText("\ndependencies { implementation(project(\":util\")) }\n")
        Files.createDirectories(projectDir.resolve("util/src/main/kotlin/com/example/util"))
        projectDir
            .resolve("util/build.gradle.kts")
            .writeText("plugins { kotlin(\"jvm\") }\nkotlin { jvmToolchain(25) }\n")
        projectDir.resolve("util/src/main/kotlin/com/example/util/Names.kt").writeText(
            "package com.example.util\n\nfun simpleNameOf(type: Class<*>): String = type.simpleName\n",
        )
        projectDir.resolve("src/main/kotlin").resolve(KettleSampleProject.PACKAGE_DIR).resolve("Reified.kt").writeText(
            "package com.example\n\nimport com.example.util.simpleNameOf\n\n" +
                "inline fun <reified T> nameOf(): String = simpleNameOf(T::class.java)\n",
        )

        val result = runner(projectDir).build()

        result shouldHaveSucceeded ":kettleAttachTastyMain"
        result.output
            .lines()
            .filter { "Kettle:" in it && "Kettle: attributed" !in it }
            .shouldBeEmpty()
    }

    @Test
    fun `the emitted tasty is a real TASTY file and its class file was attributed`(
        @TempDir projectDir: Path,
    ) {
        build(projectDir)
        val classesDir = projectDir
            .resolve(KettleSampleProject.CLASSES_DIR)
            .resolve(KettleSampleProject.PACKAGE_DIR)

        val tasty = Files.readAllBytes(classesDir.resolve("Widget.tasty"))
        tasty.copyOfRange(0, 4).toList() shouldEqual tastyMagic.toList()

        val widgetClass = Files.readAllBytes(classesDir.resolve("Widget.class")).toString(StandardCharsets.ISO_8859_1)
        withClue("kotlinc's own Widget.class was never attributed, so scalac would silently ignore Widget.tasty") {
            widgetClass shouldContain "TASTY"
        }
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
        warnings.shouldBeEmpty()
    }

    @Test
    fun `a second build changes neither the tasty nor the attributed class file`(
        @TempDir projectDir: Path,
    ) {
        KettleSampleProject.write(projectDir)
        val classesDir = projectDir
            .resolve(KettleSampleProject.CLASSES_DIR)
            .resolve(KettleSampleProject.PACKAGE_DIR)

        runner(projectDir).build()
        val tastyAfterFirst = Files.readAllBytes(classesDir.resolve("Widget.tasty"))
        val classAfterFirst = Files.readAllBytes(classesDir.resolve("Widget.class"))

        val second = runner(projectDir).build()

        second shouldBeUpToDate ":compileKotlin"
        second shouldHaveSucceeded ":kettleAttachTastyMain"
        Files.readAllBytes(classesDir.resolve("Widget.tasty")).toList() shouldEqual tastyAfterFirst.toList()
        withClue(
            "the TASTY attributes were appended a second time — TastyAttributionPass is not idempotent " +
                "across builds",
        ) {
            Files.readAllBytes(classesDir.resolve("Widget.class")).toList() shouldEqual classAfterFirst.toList()
        }
    }

    @Test
    fun `the assembled jar carries the tasty files alongside the class files`(
        @TempDir projectDir: Path,
    ) {
        build(projectDir)
        val jar = projectDir.resolve("build/libs/kettle-sample.jar")
        jar.shouldExist()

        val entries = java.util.zip.ZipFile(jar.toFile()).use { zip ->
            zip
                .stream()
                .map { it.name }
                .sorted()
                .toList()
        }
        entries shouldContain "com/example/Widget.class"
        entries shouldContain "com/example/Widget.tasty"
        entries shouldContain "com/example/Solo.class"
        entries shouldContain $$"com/example/Solo$object$package.class"
    }

    @Test
    fun `the curriedInline feature decides whether the tasty names a curried twin`(
        @TempDir withTwin: Path,
        @TempDir withoutTwin: Path,
    ) {
        for (dir in listOf(withTwin, withoutTwin)) {
            KettleSampleProject.write(dir)
            dir.resolve("src/main/kotlin").resolve(KettleSampleProject.PACKAGE_DIR).resolve("Labels.kt").writeText(
                "package com.example\n\nfun labelled(label: String, block: (String) -> String): String = block(label)\n",
            )
        }
        withoutTwin.resolve("build.gradle.kts").appendText("\nkettle { features { curriedInline = false } }\n")

        runner(withTwin).build()
        runner(withoutTwin).build()

        fun tasty(dir: Path): String = Files
            .readAllBytes(
                dir
                    .resolve(KettleSampleProject.CLASSES_DIR)
                    .resolve(KettleSampleProject.PACKAGE_DIR)
                    .resolve($$"Labels$package.tasty"),
            ).toString(StandardCharsets.ISO_8859_1)
        withClue("the default build must keep the curried twin") { tasty(withTwin) shouldContain $$"labelled$curried" }
        withClue("curriedInline = false must leave the twin out") {
            tasty(withoutTwin) shouldNotContain $$"labelled$curried"
        }
    }

    private fun runner(projectDir: Path): GradleRunner =
        // No withPluginClasspath(): id("com.halotukozak.kettle") is resolved by Maven coordinate from the build-local
        // test repo, exactly like a real consumer, since TestKit injection isolates the injected plugin
        // classloader from the Kotlin Gradle Plugin's own classes (see KettleSampleProject's kdoc).
        GradleRunner
            .create()
            .withProjectDir(projectDir.toFile())
            .withArguments(*ciMirrorArgs, "build", "--stacktrace")
            .forwardOutput()

    @IgnorableReturnValue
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
