package halotukozak.kettle.gradle

import halotukozak.kettle.gradle.support.KettleConsumerSampleProject
import halotukozak.kettle.gradle.support.ciMirrorArgs
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.writeText

/**
 * A `library("group:artifact") { }` block reaches the consumer-side transform of exactly that dependency, and wins over
 * the global `features { }` block. The dependency is a plain Kotlin jar with a trailing-lambda function, built once
 * by a nested Gradle build, so the derived jar's TASTy either names the curried twin or does not.
 */
class KettleLibraryFeaturesFunctionalTest {
    @Test
    fun `a library that is off beats a global that is on, and a library that is on beats a global that is off`(
        @TempDir work: Path,
    ) {
        val dslJar = buildDslJar(work.resolve("dsl"))

        withClue("global on, library off") {
            derivedDslTasty(work.resolve("a"), dslJar, kettleBlock = LIBRARY_OFF_GLOBAL_ON) shouldNotContain CURRIED
        }
        withClue("global off, library on") {
            derivedDslTasty(work.resolve("b"), dslJar, kettleBlock = LIBRARY_ON_GLOBAL_OFF) shouldContain CURRIED
        }
        withClue("nothing configured leaves the twin out") {
            derivedDslTasty(work.resolve("c"), dslJar, kettleBlock = "") shouldNotContain CURRIED
        }
    }

    @Test
    fun `a library coordinate that matches no dependency is reported with a warning and changes nothing`(
        @TempDir work: Path,
    ) {
        val dslJar = buildDslJar(work.resolve("dsl"))
        val (tasty, output) = derive(
            work.resolve("a"),
            dslJar,
            kettleBlock = "kettle { library(\"org.nowhere:missing\") { features { curriedInline = true } } }",
        )
        output shouldContain "kettle { library(\"org.nowhere:missing\") } matches no dependency"
        tasty shouldNotContain CURRIED
    }

    private fun derivedDslTasty(
        projectDir: Path,
        dslJar: Path,
        kettleBlock: String
    ): String = derive(projectDir, dslJar, kettleBlock).first

    private fun derive(
        projectDir: Path,
        dslJar: Path,
        kettleBlock: String
    ): Pair<String, String> {
        KettleConsumerSampleProject.write(
            projectDir,
            extraImplementationCoordinates = ["${KettleConsumerSampleProject.FIXTURE_GROUP}:$DSL_NAME:$DSL_VERSION"],
        )
        Files.copy(dslJar, projectDir.resolve("libs/$DSL_NAME-$DSL_VERSION.jar"))
        projectDir.resolve("build.gradle.kts").appendText("\n$kettleBlock\n")

        val result = GradleRunner
            .create()
            .withProjectDir(projectDir.toFile())
            .withArguments(*ciMirrorArgs, "kettleResolveRuntimeClasspath", "--stacktrace")
            .forwardOutput()
            .build()

        val resolved = KettleConsumerSampleProject.resolvedRuntimeClasspathDir(projectDir)
        val derived = Files
            .list(resolved)
            .use { it.toList() }
            .single {
                it.fileName.toString().startsWith("$DSL_NAME-") &&
                    it.fileName.toString().endsWith("-kettle-derived.jar")
            }
        val zip = ZipFile(derived.toFile())
        val tastyName = zip.names.single { it.endsWith("Labels\$package.tasty") }
        val tasty = zip.getBytes(tastyName).shouldNotBeNull().toString(StandardCharsets.ISO_8859_1)
        return tasty to result.output
    }

    private fun buildDslJar(dir: Path): Path {
        val kotlinVersion = System.getProperty("kettle.kotlinVersion").shouldNotBeNull()
        val testRepo = Path.of(System.getProperty("kettle.testRepo").shouldNotBeNull()).toUri()
        Files.createDirectories(dir.resolve("src/main/kotlin/com/example/dsl"))
        dir.resolve("settings.gradle.kts").writeText(
            """
            pluginManagement {
                repositories {
                    maven { url = uri("$testRepo") }
                    gradlePluginPortal()
                    mavenCentral()
                }
            }
            plugins {
                id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
            }
            dependencyResolutionManagement {
                repositories { mavenCentral() }
            }
            rootProject.name = "$DSL_NAME"
            """.trimIndent(),
        )
        dir.resolve("build.gradle.kts").writeText(
            """
            plugins { kotlin("jvm") version "$kotlinVersion" }
            kotlin { jvmToolchain(25) }
            """.trimIndent(),
        )
        dir.resolve("src/main/kotlin/com/example/dsl/Labels.kt").writeText(
            "package com.example.dsl\n\nfun labelled(label: String, block: (String) -> String): String = block(label)\n",
        )
        GradleRunner
            .create()
            .withProjectDir(dir.toFile())
            .withArguments(*ciMirrorArgs, "jar", "--stacktrace")
            .forwardOutput()
            .build()
        return Files.list(dir.resolve("build/libs")).use { it.toList() }.single { it.toString().endsWith(".jar") }
    }

    private companion object {
        const val DSL_NAME = "kettle-dsl-fixture"
        const val DSL_VERSION = "1.0"
        const val CURRIED = "labelled\$curried"
        const val LIBRARY = "com.example:kettle-dsl-fixture"

        val LIBRARY_OFF_GLOBAL_ON = """
            kettle {
                features { curriedInline = true }
                library("$LIBRARY") { features { curriedInline = false } }
            }
        """.trimIndent()

        val LIBRARY_ON_GLOBAL_OFF = """
            kettle {
                features { curriedInline = false }
                library("$LIBRARY") { features { curriedInline = true } }
            }
        """.trimIndent()
    }
}
