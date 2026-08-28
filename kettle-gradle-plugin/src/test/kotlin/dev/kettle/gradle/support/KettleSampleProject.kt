package dev.kettle.gradle.support

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.name
import kotlin.streams.asSequence

/**
 * A minimal, self-contained Kotlin Gradle project that applies the Kettle plugin — the subject of
 * TYPE-01's functional test.
 *
 * Resolution: both the Gradle plugin and the compiler plugin are resolved by Maven coordinate from
 * [testRepo], the build-local repository the outer build publishes into — the same route a real consumer
 * would use. (`withPluginClasspath()` TestKit injection was tried first per 03-10 `<testkit_facts>` 1, but
 * it isolates the injected `dev.kettle` plugin classloader from the Kotlin Gradle Plugin's own classes —
 * `kotlin-gradle-plugin-api` is deliberately `compileOnly` — producing a `NoClassDefFoundError` on
 * `KotlinCompilerPluginSupportPlugin`; see 03-10-SUMMARY.md.)
 */
object KettleSampleProject {
    const val PACKAGE_DIR: String = "com/example"

    /** Where the Kotlin compile task writes, and therefore where every `.tasty` must land. */
    const val CLASSES_DIR: String = "build/classes/kotlin/main"

    /** Where the `jar` task writes the assembled artifact. */
    const val JAR_DIR: String = "build/libs"

    fun write(
        projectDir: Path,
        testRepo: String =
            requireNotNull(System.getProperty("kettle.testRepo")) {
                "kettle.testRepo is not set — see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            },
        kotlinVersion: String =
            requireNotNull(System.getProperty("kettle.kotlinVersion")) {
                "kettle.kotlinVersion is not set — see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            },
        kettleVersion: String =
            requireNotNull(System.getProperty("kettle.version")) {
                "kettle.version is not set — see tasks.test in kettle-gradle-plugin/build.gradle.kts"
            },
    ): Path {
        val repoUri = Path.of(testRepo).toUri().toString()

        write(
            projectDir.resolve("settings.gradle.kts"),
            //language=kotlin
            """
            pluginManagement {
                repositories {
                    maven { url = uri("$repoUri") }
                    gradlePluginPortal()
                    mavenCentral()
                }
            }

            plugins {
                id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
            }

            dependencyResolutionManagement {
                repositories {
                    maven { url = uri("$repoUri") }
                    mavenCentral()
                }
            }

            rootProject.name = "kettle-sample"
            """.trimIndent(),
        )

        write(
            projectDir.resolve("build.gradle.kts"),
            //language=kotlin
            """
            plugins {
                kotlin("jvm") version "$kotlinVersion"
                id("dev.kettle") version "$kettleVersion"
            }

            kotlin {
                jvmToolchain(21)
            }

            // dev.kettle:* are -SNAPSHOT, i.e. changing modules, republished by every outer build. Without
            // this the TestKit Gradle user home would serve a copy cached up to 24 hours ago and this test
            // would silently assert against stale Kettle code.
            configurations.all {
                resolutionStrategy.cacheChangingModulesFor(0, "seconds")
            }

            // Explicit, so the jar name is deterministic and self-documenting rather than an accident of
            // rootProject.name. Deliberately NO explicit `version` here (unlike 08-10-PLAN.md's literal text):
            // this project's `version` already defaults to Gradle's "unspecified", which the `jar` task omits
            // from the archive file name, producing plain "kettle-sample.jar" -- exactly what
            // KettleGradlePluginFunctionalTest's "the assembled jar carries the tasty files alongside the
            // class files" test already hardcodes (`build/libs/kettle-sample.jar`). Setting a real version
            // would rename the jar to "kettle-sample-0.1.0.jar" and break that already-passing, must-keep-passing
            // test. jarFile() below globs for the single `*.jar` under build/libs so it is robust to either name.
            base {
                archivesName.set("kettle-sample")
            }
            """.trimIndent(),
        )

        val sources = projectDir.resolve("src/main/kotlin").resolve(PACKAGE_DIR)
        write(
            sources.resolve("Widget.kt"),
            //language=kotlin
            """
            package com.example

            class Widget
            """.trimIndent() + "\n",
        )
        write(
            sources.resolve("Greeter.kt"),
            //language=kotlin
            """
            package com.example

            interface Greeter

            class Circle : Greeter
            """.trimIndent() + "\n",
        )
        write(
            sources.resolve("Solo.kt"),
            //language=kotlin
            """
            package com.example

            object Solo {
                fun greet(): String = "solo"
            }
            """.trimIndent() + "\n",
        )
        // Shapes chosen precisely because Java-interop reading of the same jar could NOT provide them to
        // Scala 3 -- ScalaConsumerDependencyTest's no-Java-interop-fallback discriminator (ARROW-01):
        //  - Point as a real Scala 3 case class needs `unapply` in TASTY (DATA-01) plus real Point$.MODULE$
        //    runtime backing (04-11) for `case Point(x, y) =>` with binding.
        //  - Point.manhattan() is an extension function, needing the TASTY EXTENSION flag for dot-syntax
        //    (EXT-01) plus 08-05's MODULE$ facade forwarder to execute.
        //  - describe is a plain top-level function, needing 08-05's facade forwarder too.
        write(
            sources.resolve("Library.kt"),
            //language=kotlin
            """
            package com.example

            data class Point(val x: Int, val y: Int)

            fun Point.manhattan(): Int = kotlin.math.abs(x) + kotlin.math.abs(y)

            fun describe(p: Point): String = "point"
            """.trimIndent() + "\n",
        )
        return projectDir
    }

    /**
     * Finds the single `*.jar` the `jar` task assembled under [JAR_DIR]. This object writes only the
     * KOTLIN project -- the Scala consumer source lives in the test class, compiled in-process by
     * `ScalaOracle` against this jar, not by Gradle.
     */
    fun jarFile(projectDir: Path): Path {
        val jarDir = projectDir.resolve(JAR_DIR)
        val jars =
            Files.list(jarDir).use { stream ->
                stream.asSequence().filter { it.exists() && it.name.endsWith(".jar") }.toList()
            }
        require(jars.size == 1) {
            "expected exactly one jar under $jarDir, found ${jars.size}: ${jars.map { it.name }}"
        }
        return jars.single()
    }

    private fun write(
        file: Path,
        content: String,
    ) {
        Files.createDirectories(file.parent)
        Files.writeString(file, content)
    }
}
