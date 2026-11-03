package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Real kotlinc(-Xmulti-platform) -> Kettle -> scalac -Werror -> JVM round trip: proves an `actual fun`'s
 * expect-side-only default is optional from Scala, and the full-arity call is unchanged. Supported subset
 * only (fetch/scale/Conn are refused identically for ordinary Kotlin too -- see
 * [ExpectActualDefaultExtractionTest]'s Test D).
 */
class ExpectActualDefaultAcceptanceTest {
    companion {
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
            package kettle.kmpdefault
            expect fun greet(name: String = "world"): String
            expect fun sum3(a: Int, b: Int = 10, c: Int = 100): Int
            expect fun middle(a: Int, b: Int = 1, c: Int): Int
            expect class Greeter(prefix: String = "hi") { fun hello(name: String = "common-default"): String }
            """

        //language=kotlin
        const val JVM_SOURCE = """
            package kettle.kmpdefault
            actual fun greet(name: String): String = "hello, " + name
            actual fun sum3(a: Int, b: Int, c: Int): Int = a + b + c
            actual fun middle(a: Int, b: Int, c: Int): Int = a + b + c
            actual class Greeter actual constructor(private val prefix: String) {
                actual fun hello(name: String): String = prefix + ", " + name
            }
            """
    }

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val common = Files.createDirectories(tmp.resolve("common")).resolve("Api.kt")
        val jvm = Files.createDirectories(tmp.resolve("jvm")).resolve("ApiJvm.kt")
        Files.writeString(common, COMMON_SOURCE.trimIndent())
        Files.writeString(jvm, JVM_SOURCE.trimIndent())

        val out = KettleEmittedClasspath.fromFiles(tmp, [common, jvm])
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled = ScalaOracle.compile(
            mapOf("$name.scala" to source),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.kmpdefault.$name",
            "run",
        )
    }

    @Test
    fun `greet is callable with and without the expect-only default`(
        @TempDir tmp: Path,
    ) {
        val omitted = run(
            tmp,
            "GreetOmitted",
            //language=Scala
            """
            package kettle.consumer.kmpdefault
            import kettle.kmpdefault.greet

            object GreetOmitted:
              def run: String = greet()
            """.trimIndent(),
        )
        assertEquals(
            "hello, world",
            omitted,
            "expected greet() to use the real expect-side default \"world\"; got: $omitted",
        )

        val explicit = run(
            tmp,
            "GreetExplicit",
            //language=Scala
            """
            package kettle.consumer.kmpdefault
            import kettle.kmpdefault.greet

            object GreetExplicit:
              def run: String = greet("bob")
            """.trimIndent(),
        )
        assertEquals(
            "hello, bob",
            explicit,
            "expected greet(\"bob\") to use the explicit value unchanged; got: $explicit",
        )
    }

    @Test
    fun `Greeter's constructor and hello() are both callable with and without their expect-only defaults`(
        @TempDir tmp: Path,
    ) {
        val omitted = run(
            tmp,
            "GreeterOmitted",
            //language=Scala
            """
            package kettle.consumer.kmpdefault

            object GreeterOmitted:
              def run: String = new kettle.kmpdefault.Greeter().hello()
            """.trimIndent(),
        )
        assertEquals(
            "hi, common-default",
            omitted,
            "expected new Greeter().hello() to use both real expect-side defaults; got: $omitted",
        )

        val explicit = run(
            tmp,
            "GreeterExplicit",
            //language=Scala
            """
            package kettle.consumer.kmpdefault

            object GreeterExplicit:
              def run: String = new kettle.kmpdefault.Greeter("yo").hello("x")
            """.trimIndent(),
        )
        assertEquals(
            "yo, x",
            explicit,
            "expected new Greeter(\"yo\").hello(\"x\") to use the explicit values unchanged; got: $explicit",
        )
    }

    @Test
    fun `sum3 is callable with zero, one, and two of its trailing expect-only defaults supplied`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "Sum3Omitted",
            //language=Scala
            """
            package kettle.consumer.kmpdefault
            import kettle.kmpdefault.sum3

            object Sum3Omitted:
              def run: String =
                val zero = sum3(1)
                val one = sum3(1, 2)
                val two = sum3(1, 2, 3)
                zero.toString + "," + one.toString + "," + two.toString
            """.trimIndent(),
        )
        assertEquals(
            "111,103,6",
            result,
            "expected sum3(1)=1+10+100=111, sum3(1,2)=1+2+100=103, sum3(1,2,3)=6; got: $result",
        )
    }

    @Test
    fun `middle's non-trailing expect-only default can be omitted POSITIONALLY and BY NAME`(
        @TempDir tmp: Path,
    ) {
        val positional = run(
            tmp,
            "MiddlePositional",
            //language=Scala
            """
            package kettle.consumer.kmpdefault
            import kettle.kmpdefault.middle

            object MiddlePositional:
              def run: Int = middle(1, 3)
            """.trimIndent(),
        )
        assertEquals(5, positional, "expected middle(1, 3) = 1 + real default 1 + 3 = 5; got: $positional")

        val named = run(
            tmp,
            "MiddleNamed",
            //language=Scala
            """
            package kettle.consumer.kmpdefault
            import kettle.kmpdefault.middle

            object MiddleNamed:
              def run: Int = middle(a = 1, c = 3)
            """.trimIndent(),
        )
        assertEquals(5, named, "expected middle(a = 1, c = 3) = 5; got: $named")

        val fullArity = run(
            tmp,
            "MiddleFullArity",
            //language=Scala
            """
            package kettle.consumer.kmpdefault
            import kettle.kmpdefault.middle

            object MiddleFullArity:
              def run: Int = middle(1, 2, 3)
            """.trimIndent(),
        )
        assertEquals(6, fullArity, "expected middle(1, 2, 3) = 6; got: $fullArity")
    }
}
