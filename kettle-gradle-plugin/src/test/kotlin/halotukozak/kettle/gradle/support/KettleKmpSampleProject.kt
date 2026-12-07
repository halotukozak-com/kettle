package halotukozak.kettle.gradle.support

import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import java.nio.file.Files
import java.nio.file.Path

/**
 * A real `kotlin("multiplatform")` fixture — the throwaway KMP sample project driven through a real
 * `GradleRunner` build — plus a differential, plain `kotlin("jvm")` control sharing the exact same
 * actual-side declarations (same seven declaration kinds, same file names) so a structural comparison of
 * the two derived outputs is meaningful.
 *
 * Same settings.gradle.kts shape as [KettleSampleProject] (testRepo maven repo + gradlePluginPortal +
 * mavenCentral, foojay, dependencyResolutionManagement) and the same `cacheChangingModulesFor(0, "seconds")`
 * workaround for resolving SNAPSHOT com.halotukozak artifacts across repeated builds.
 */
object KettleKmpSampleProject {
    enum class NonJvmTarget(
        val dsl: String,
        val sourceSet: String,
        val platformName: String,
    ) {
        JS("js { nodejs() }", "jsMain", "js"),
        LINUX_X64("linuxX64()", "linuxX64Main", "linuxX64"),
    }

    const val PACKAGE_DIR: String = "com/example"

    /** Predicted JVM-target output dir for a multiplatform module; pinned against the real build elsewhere. */
    const val KMP_JVM_CLASSES_DIR: String = "build/classes/kotlin/jvm/main"

    /** Where the plain-JVM control's compile task writes. */
    const val PLAIN_CLASSES_DIR: String = "build/classes/kotlin/main"

    @IgnorableReturnValue
    fun write(
        projectDir: Path,
        nonJvmTarget: NonJvmTarget? = null,
        testRepo: String = withClue(
            "kettle.testRepo is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
        ) {
            System.getProperty("kettle.testRepo").shouldNotBeNull()
        },
        kotlinVersion: String = withClue(
            "kettle.kotlinVersion is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
        ) {
            System.getProperty("kettle.kotlinVersion").shouldNotBeNull()
        },
        kettleVersion: String = withClue(
            "kettle.version is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
        ) {
            System.getProperty("kettle.version").shouldNotBeNull()
        },
    ): Path {
        writeSettings(projectDir, testRepo, "kettle-kmp-sample")

        val nonJvmLine = nonJvmTarget?.dsl.orEmpty()
        writeFile(
            projectDir.resolve("build.gradle.kts"),
            //language=kotlin
            """
            plugins {
                kotlin("multiplatform") version "$kotlinVersion"
                id("com.halotukozak.kettle") version "$kettleVersion"
            }

            kotlin {
                jvmToolchain(25)
                jvm()
                $nonJvmLine
            }

            configurations.all {
                resolutionStrategy.cacheChangingModulesFor(0, "seconds")
            }
            """.trimIndent(),
        )

        val commonMain = projectDir.resolve("src/commonMain/kotlin").resolve(PACKAGE_DIR)
        writeFile(commonMain.resolve("Api.kt"), EXPECT_API)
        writeFile(commonMain.resolve("Common.kt"), COMMON_HELPER)

        val jvmMain = projectDir.resolve("src/jvmMain/kotlin").resolve(PACKAGE_DIR)
        writeFile(jvmMain.resolve("ApiJvm.kt"), ACTUAL_API_JVM)

        if (nonJvmTarget != null) {
            val suffix = if (nonJvmTarget == NonJvmTarget.JS) "Js" else "LinuxX64"
            val nonJvmSource = projectDir.resolve("src/${nonJvmTarget.sourceSet}/kotlin").resolve(PACKAGE_DIR)
            writeFile(nonJvmSource.resolve("Api$suffix.kt"), actualApiFor(nonJvmTarget))
        }

        return projectDir
    }

    @IgnorableReturnValue
    fun writePlainJvmControl(
        projectDir: Path,
        testRepo: String = withClue(
            "kettle.testRepo is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
        ) {
            System.getProperty("kettle.testRepo").shouldNotBeNull()
        },
        kotlinVersion: String = withClue(
            "kettle.kotlinVersion is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
        ) {
            System.getProperty("kettle.kotlinVersion").shouldNotBeNull()
        },
        kettleVersion: String = withClue(
            "kettle.version is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
        ) {
            System.getProperty("kettle.version").shouldNotBeNull()
        },
    ): Path {
        writeSettings(projectDir, testRepo, "kettle-kmp-control")

        writeFile(
            projectDir.resolve("build.gradle.kts"),
            //language=kotlin
            """
            plugins {
                kotlin("jvm") version "$kotlinVersion"
                id("com.halotukozak.kettle") version "$kettleVersion"
            }

            kotlin {
                jvmToolchain(25)
            }

            configurations.all {
                resolutionStrategy.cacheChangingModulesFor(0, "seconds")
            }
            """.trimIndent(),
        )

        // Same file NAMES as the KMP side on purpose: Kettle names top-level facades after the source
        // file (ApiJvm$package, Common$package), so identical names make the two outputs comparable.
        val sources = projectDir.resolve("src/main/kotlin").resolve(PACKAGE_DIR)
        writeFile(sources.resolve("Common.kt"), COMMON_HELPER)
        writeFile(sources.resolve("ApiJvm.kt"), PLAIN_API_JVM)

        return projectDir
    }

    /** Sorted, `/`-separated relative paths of every regular file under [classesDir]. */
    fun classesListing(classesDir: Path): List<String> = Files.walk(classesDir).use { stream ->
        stream
            .filter { Files.isRegularFile(it) }
            .map { classesDir.relativize(it).toString().replace('\\', '/') }
            .sorted()
            .toList()
    }

    private fun writeSettings(
        projectDir: Path,
        testRepo: String,
        rootProjectName: String,
    ) {
        val repoUri = Path.of(testRepo).toUri().toString()
        writeFile(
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

            rootProject.name = "$rootProjectName"
            """.trimIndent(),
        )
    }

    private fun actualApiFor(target: NonJvmTarget): String = """
        package com.example

        actual class Greeter actual constructor(actual val name: String) {
            actual fun greet(): String = "hello " + name
            actual companion object {
                actual fun standard(): Greeter = Greeter("world")
            }
        }

        actual fun platformName(): String = "${target.platformName}"

        actual val CONSTANT: Int = 42

        actual interface Formatter {
            actual fun format(value: Int): String
        }

        actual annotation class MyAnno actual constructor()

        actual object Registry {
            actual fun lookup(key: String): String = "${target.platformName}:" + key
        }

        actual class AliasTarget
        """.trimIndent() + "\n"

    // expect-only -- must produce NO JVM output (the negative half of the falsifiability control).
    private val EXPECT_API: String = """
        package com.example

        expect class Greeter(name: String) {
            val name: String
            fun greet(): String
            companion object {
                fun standard(): Greeter
            }
        }

        expect fun platformName(): String

        expect val CONSTANT: Int

        expect interface Formatter {
            fun format(value: Int): String
        }

        expect annotation class MyAnno()

        expect object Registry {
            fun lookup(key: String): String
        }

        expect class AliasTarget
    """.trimIndent() + "\n"

    // Positive control -- plain common code that MUST appear in every target's own derived output.
    private val COMMON_HELPER: String = """
        package com.example

        fun commonHelper(): String = "common-" + platformName()
    """.trimIndent() + "\n"

    private val ACTUAL_API_JVM: String = """
        package com.example

        actual class Greeter actual constructor(actual val name: String) {
            actual fun greet(): String = "hello " + name
            actual companion object {
                actual fun standard(): Greeter = Greeter("world")
            }
        }

        actual fun platformName(): String = "jvm"

        actual val CONSTANT: Int = 42

        actual interface Formatter {
            actual fun format(value: Int): String
        }

        actual annotation class MyAnno actual constructor()

        actual object Registry {
            actual fun lookup(key: String): String = "jvm:" + key
        }

        actual typealias AliasTarget = java.util.concurrent.atomic.AtomicInteger
    """.trimIndent() + "\n"

    // Every `actual `/`actual constructor` keyword removed from ACTUAL_API_JVM -- otherwise identical, so
    // the derived shape of the two sides is directly comparable.
    private val PLAIN_API_JVM: String = """
        package com.example

        class Greeter(val name: String) {
            fun greet(): String = "hello " + name
            companion object {
                fun standard(): Greeter = Greeter("world")
            }
        }

        fun platformName(): String = "jvm"

        val CONSTANT: Int = 42

        interface Formatter {
            fun format(value: Int): String
        }

        annotation class MyAnno

        object Registry {
            fun lookup(key: String): String = "jvm:" + key
        }

        typealias AliasTarget = java.util.concurrent.atomic.AtomicInteger
    """.trimIndent() + "\n"
}
