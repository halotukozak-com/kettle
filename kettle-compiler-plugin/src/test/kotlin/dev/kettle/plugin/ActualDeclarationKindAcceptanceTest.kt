package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Real kotlinc(-Xmulti-platform) -> Kettle -> scalac -Werror -> JVM round trip, one test per `actual`
 * declaration kind (class, fun, val, object, interface, annotation class), plus a plain-JVM tasty-parity
 * check: the multiplatform compile must derive the exact same `.tasty` set as the same source with every
 * `actual` keyword removed.
 */
class ActualDeclarationKindAcceptanceTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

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

        val out = KettleEmittedClasspath.fromFiles(tmp, listOf(common, jvm))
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
        val out = KettleEmittedClasspath.fromFiles(tmp, listOf(plainJvm))
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings on the plain control; got: ${out.kettleWarnings}")
        return out
    }

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = emit(tmp.resolve("kmp"))

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled = ScalaOracle.compile(
            mapOf("$name.scala" to source),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.kmpkinds.$name",
            "run",
        )
    }

    @Test
    fun `actual class with actual constructor, actual val and actual companion object`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ClassKind",
            //language=Scala
            """
            package kettle.consumer.kmpkinds

            object ClassKind:
              def run: String =
                new kettle.kmpkinds.Greeter("x").greet() + "|" +
                  new kettle.kmpkinds.Greeter("x").name + "|" +
                  kettle.kmpkinds.Greeter.standard().greet()
            """.trimIndent(),
        )
        println("KMP-02-CLASS: $result")
        assertEquals(
            "hello x|x|hello world",
            result,
            "expected Greeter's constructor, instance members and companion factory to all execute; got: $result",
        )
    }

    @Test
    fun `actual fun`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "FunKind",
            //language=Scala
            """
            package kettle.consumer.kmpkinds
            import kettle.kmpkinds.platformName

            object FunKind:
              def run: String = platformName()
            """.trimIndent(),
        )
        println("KMP-02-FUN: $result")
        assertEquals("jvm", result, "expected platformName() to return the real jvm actual value; got: $result")
    }

    @Test
    fun `actual val`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ValKind",
            //language=Scala
            """
            package kettle.consumer.kmpkinds
            import kettle.kmpkinds.CONSTANT

            object ValKind:
              def run: String = CONSTANT.toString
            """.trimIndent(),
        )
        println("KMP-02-VAL: $result")
        assertEquals("42", result, "expected CONSTANT to read the real jvm actual value 42; got: $result")
    }

    @Test
    fun `actual object`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ObjectKind",
            //language=Scala
            """
            package kettle.consumer.kmpkinds
            import kettle.kmpkinds.Registry

            object ObjectKind:
              def run: String = Registry.lookup("k")
            """.trimIndent(),
        )
        println("KMP-02-OBJECT: $result")
        assertEquals("jvm:k", result, "expected Registry.lookup(\"k\") to return the real jvm actual value; got: $result")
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

    @Test
    fun `actual interface implemented from Scala and passed back to Kotlin`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "InterfaceKind",
            //language=Scala
            """
            package kettle.consumer.kmpkinds

            object Upper extends kettle.kmpkinds.Formatter:
              def format(value: Int): String = "v" + value

            object InterfaceKind:
              def run: String = kettle.kmpkinds.render(Upper, 7) + "|" + Upper.format(3)
            """.trimIndent(),
        )
        println("KMP-02-INTERFACE: $result")
        assertEquals(
            "[v7]|v3",
            result,
            "expected render(Upper, 7) to forward through the actual interface, and Upper.format(3) to execute directly; got: $result",
        )
    }

    @Test
    fun `actual annotation class is applied and reflectively readable, with no tasty on either side`(
        @TempDir tmp: Path,
    ) {
        val kmp = emit(tmp.resolve("kmp"))
        val plain = plainControl(tmp.resolve("plain"))
        for ((label, out) in listOf("kmp" to kmp, "plain" to plain)) {
            assertTrue(
                "kettle/kmpkinds/MyAnno.class" in out.files,
                "expected MyAnno.class present in the $label output; got: ${out.files}",
            )
            assertFalse(
                "kettle/kmpkinds/MyAnno.tasty" in out.files,
                "expected no MyAnno.tasty in the $label output (annotation classes are not Kettle-derived); got: ${out.files}",
            )
        }

        val consumerOut = Files.createDirectories(tmp.resolve("AnnotationKind"))
        //language=Scala
        val source = """
            package kettle.consumer.kmpkinds

            object AnnotationKind:
              def run: String =
                classOf[kettle.kmpkinds.Tagged].isAnnotationPresent(classOf[kettle.kmpkinds.MyAnno]).toString + "|" +
                  classOf[kettle.kmpkinds.Untagged].isAnnotationPresent(classOf[kettle.kmpkinds.MyAnno]).toString
            """.trimIndent()
        val compiled = ScalaOracle.compile(
            mapOf("AnnotationKind.scala" to source),
            consumerOut,
            extraClasspath = listOf(kmp.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        val result = ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, kmp.classesDir, kotlinStdlibJar),
            "kettle.consumer.kmpkinds.AnnotationKind",
            "run",
        )
        println("KMP-02-ANNOTATION: $result")
        assertEquals(
            "true|false",
            result,
            "expected Tagged to carry MyAnno at RUNTIME retention and Untagged not to; got: $result",
        )
    }
}
