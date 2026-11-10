package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Plain-JVM tasty-parity check: the real kotlinc(-Xmulti-platform) -> Kettle compile must derive the exact
 * same `.tasty` set as the same source with every `actual` keyword removed. The per-`actual`-kind Scala
 * consumer round trips live as folders under `pluginDeriveFixtures/`.
 */
class ActualDeclarationKindAcceptanceTest {
    companion {
        //language=kotlin
        const val COMMON_SOURCE = """
            package kettle.kmpkinds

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
            """

        //language=kotlin
        const val JVM_SOURCE = """
            package kettle.kmpkinds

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

            fun render(f: Formatter, v: Int): String = "[" + f.format(v) + "]"

            @MyAnno
            class Tagged

            class Untagged
            """
    }

    /** Compiles [COMMON_SOURCE]/[JVM_SOURCE] as a real `-Xmulti-platform` pair under [tmp]. */
    private fun emit(tmp: Path): KettleEmittedOutput {
        val common = Files.createDirectories(tmp.resolve("common")).resolve("Api.kt")
        val jvm = Files.createDirectories(tmp.resolve("jvm")).resolve("ApiJvm.kt")
        Files.writeString(common, COMMON_SOURCE.trimIndent())
        Files.writeString(jvm, JVM_SOURCE.trimIndent())

        val out = KettleEmittedClasspath.fromFiles(tmp, [common, jvm])
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )
        return out
    }

    /** [JVM_SOURCE] with every `actual ` keyword stripped, compiled alone (no common file, no `-Xmulti-platform`). */
    private fun plainControl(tmp: Path): KettleEmittedOutput {
        val plainJvm = Files.createDirectories(tmp.resolve("src")).resolve("ApiJvm.kt")
        Files.writeString(plainJvm, JVM_SOURCE.trimIndent().replace("actual ", ""))
        val out = KettleEmittedClasspath.fromFiles(tmp, [plainJvm])
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "expected no Kettle warnings on the plain control; got: ${out.kettleWarnings}",
        )
        return out
    }

    @Test
    fun `multiplatform compile derives the same tasty set as a plain-JVM control`(
        @TempDir tmp: Path,
    ) {
        val kmp = emit(tmp.resolve("kmp"))
        val plain = plainControl(tmp.resolve("plain"))
        val kmpTasty = kmp.files.filter { it.endsWith(".tasty") }
        val plainTasty = plain.files.filter { it.endsWith(".tasty") }
        println("KMP-02-PARITY-TASTY: kmp=$kmpTasty plain=$plainTasty")
        assertEquals(
            plainTasty,
            kmpTasty,
            "expected the multiplatform compile's .tasty set to equal the plain-JVM control's; kmp=$kmpTasty plain=$plainTasty",
        )
    }
}
