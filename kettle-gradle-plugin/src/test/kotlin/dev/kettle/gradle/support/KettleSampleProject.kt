package dev.kettle.gradle.support

import java.nio.file.Files
import java.nio.file.Path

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
        return projectDir
    }

    private fun write(
        file: Path,
        content: String,
    ) {
        Files.createDirectories(file.parent)
        Files.writeString(file, content)
    }
}
