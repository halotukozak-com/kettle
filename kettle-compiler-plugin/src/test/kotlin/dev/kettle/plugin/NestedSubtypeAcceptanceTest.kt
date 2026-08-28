package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Rung 3 of 08-07's nested-class work: a real Kotlin sealed generic class whose subclasses are declared
 * INSIDE its body — Arrow's `Either`/`Ior` shape exactly — compiled through the real Kettle plugin, mapped
 * as members of the outer's companion object (08-03's GO-WITH-CAVEAT verdict, as resolved by this plan's own
 * revision), and then constructed, exhaustively pattern-matched, and EXECUTED from a real Scala 3 consumer.
 *
 * The `Outcome` fixture below is a deliberate miniature of Arrow's `Ior` — THREE nested children rather than
 * `Either`'s two, per 08-RESEARCH.md's own note that `Ior` is the better real-world test of Phase 5's
 * exhaustiveness work.
 *
 * The fixture deliberately declares NO Kotlin `companion object`, so this class also exercises Task 3's
 * companion-synthesis path: the Scala consumer's `Outcome.Success`/`Outcome.Failure`/`Outcome.Partial` all
 * resolve against a companion object Kettle invented, not one Kotlin declared.
 *
 * **What this class does NOT prove:** anything about Arrow's actual vendored source — 08-08 covers that; and
 * nothing about genuine Scala INNER classes — a Kotlin `inner` class is a different construct (it captures an
 * outer instance) and stays out of scope, still refused with a registry diagnostic.
 */
class NestedSubtypeAcceptanceTest {
    private fun consumerResult(
        out: KettleEmittedOutput,
        tmp: Path,
        source: String,
    ): ScalaCompileResult =
        ScalaOracle.compile(
            mapOf("C.scala" to source),
            Files.createTempDirectory(tmp, "scala-out"),
            extraClasspath = listOf(out.classesDir),
            options = listOf("-Werror"),
        )

    /** For the pure-rejection legs: an error is expected, not a warning, so `-Werror` is not needed. */
    private fun consumerResultWithoutWerror(
        out: KettleEmittedOutput,
        tmp: Path,
        source: String,
    ): ScalaCompileResult =
        ScalaOracle.compile(
            mapOf("D.scala" to source),
            Files.createTempDirectory(tmp, "scala-out"),
            extraClasspath = listOf(out.classesDir),
        )

    private fun outcomeFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Nested.kt" to
                //language=kotlin
                """
                package kettle.sample

                sealed class Outcome<out A, out B> {
                    data class Failure<out A>(val error: A) : Outcome<A, Nothing>()
                    data class Success<out B>(val value: B) : Outcome<Nothing, B>()
                    data class Partial<out A, out B>(val error: A, val value: B) : Outcome<A, B>()
                }
                """.trimIndent(),
        )

    @Test
    fun `a nested subtype tasty is emitted`(
        @TempDir tmp: Path,
    ) {
        val out = outcomeFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)

        // NESTED_CLASS_TASTY_FILE_LAYOUT (08-03): exactly one .tasty file for the outer class, carrying
        // every nested class's TYPEDEF plus every nested companion pair inside its own TEMPLATE.
        assertTrue(out.files.contains("kettle/sample/Outcome.tasty"), "files were: " + out.files)
        assertFalse(out.files.contains("kettle/sample/Outcome\$Failure.tasty"), "files were: " + out.files)
        assertFalse(out.files.contains("kettle/sample/Outcome\$Success.tasty"), "files were: " + out.files)
        assertFalse(out.files.contains("kettle/sample/Outcome\$Partial.tasty"), "files were: " + out.files)

        // kotlinc's own real nested-class JVM naming, byte-identical to Scala's own object-member flatname
        // (RuntimeBackingSpec's KDoc, Task 4) -- the fact the whole companion-object model rests on.
        listOf("Failure", "Success", "Partial").forEach { inner ->
            assertTrue(
                out.files.contains("kettle/sample/Outcome\$$inner.class"),
                "expected a real kotlinc-emitted nested class file for $inner, files were: " + out.files,
            )
            assertTrue(
                out.files.contains("kettle/sample/Outcome\$$inner\$.class"),
                "expected a Kettle-backed nested module class for $inner, files were: " + out.files,
            )
        }
    }

    @Test
    fun `a scala 3 consumer constructs a nested subtype and executes`(
        @TempDir tmp: Path,
    ) {
        val out = outcomeFixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-construct"))
        //language=Scala
        val consumer =
            """
            package kettle.consumer.nested
            import kettle.sample.Outcome

            object NestedConsumer:
              def run: String = Outcome.Success[Int](7).value.toString
            """.trimIndent()
        val compiled =
            ScalaOracle.compile(
                mapOf("NestedConsumer.scala" to consumer),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir),
                "kettle.consumer.nested.NestedConsumer",
                "run",
            ) as String
        // An unbacked Outcome$Success$.apply fails here with NoSuchMethodError -- this is Task 4's nested
        // case-class runtime backing, exercised for the first time against real kotlinc bytecode.
        assertEquals("7", result, "expected the constructed nested subtype's own value back; got: $result")
    }

    @Test
    fun `an exhaustive match over all three nested cases compiles under -Werror and executes`(
        @TempDir tmp: Path,
    ) {
        val out = outcomeFixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("consumer-match"))
        //language=Scala
        val consumer =
            """
            package kettle.consumer.nested
            import kettle.sample.Outcome

            object MatchConsumer:
              def describe(o: Outcome[String, Int]): String = o match
                case Outcome.Failure(e) => "failure:" + e
                case Outcome.Success(v) => "success:" + v
                case Outcome.Partial(e, v) => "partial:" + e + "/" + v

              def run: String =
                val f: Outcome[String, Int] = Outcome.Failure[String]("boom")
                val s: Outcome[String, Int] = Outcome.Success[Int](7)
                val p: Outcome[String, Int] = Outcome.Partial[String, Int]("boom", 7)
                List(describe(f), describe(s), describe(p)).mkString("|")
            """.trimIndent()
        val compiled =
            ScalaOracle.compile(
                mapOf("MatchConsumer.scala" to consumer),
                consumerOut,
                extraClasspath = listOf(out.classesDir),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "exhaustive match over Failure/Success/Partial rejected under -Werror:\n" + compiled.output)

        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir),
                "kettle.consumer.nested.MatchConsumer",
                "run",
            ) as String
        assertEquals(
            "failure:boom|success:7|partial:boom/7",
            result,
            "expected all three nested cases to dispatch and execute correctly; got: $result",
        )
    }

    @Test
    fun `a match missing one nested case is genuinely diagnosed`(
        @TempDir tmp: Path,
    ) {
        val out = outcomeFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object C {
              def describe(o: kettle.sample.Outcome[String, Int]): Int = o match {
                case f: kettle.sample.Outcome.Failure[String] => 0
                case s: kettle.sample.Outcome.Success[Int] => 1
              }
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        // Without this negative control, the previous test would prove nothing about SEALED/@Child ever
        // reaching the TASTY -- an always-exhaustive match would pass for the wrong reason.
        assertFalse(ok.success, "expected a match missing Partial to fail under -Werror:\n" + ok.output)
        assertTrue(
            ok.output.contains("exhaustiv", ignoreCase = true) || ok.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + ok.output,
        )
    }

    @Test
    fun `applied type arguments on a nested subtype reach scalac`(
        @TempDir tmp: Path,
    ) {
        val out = outcomeFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer.bad
            import kettle.sample.Outcome

            object D {
              val x: Outcome[String, String] = Outcome.Success[Int](7)
            }
            """.trimIndent()
        val bad = consumerResultWithoutWerror(out, tmp, consumer)
        // Success[Int] extends Outcome[Nothing, Int]; Int is not <: String, so this must be rejected. If it
        // ever typechecks, the nested subtype's own type parameter (or its applied parent) was erased rather
        // than genuinely emitted.
        assertFalse(bad.success, "expected an ill-typed nested-subtype assignment to be rejected:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }
}
