package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Proves Kettle's identity-`unapply` shape for data classes: real Kotlin data-class source, through the
 * real Kettle plugin, destructured by a real Scala 3 compiler both by `val` and by pattern match --
 * including negative legs (wrong arity, wrong types) that prove the arity scalac reads really comes from
 * the emitted TASTY, not merely that some `unapply` compiles.
 *
 * The direct discriminator that Kettle emits Scala 3's identity `unapply` shape (`def unapply(x$1: T): T`)
 * and NOT Scala 2's `Option[T]`-wrapping one: `Point.unapply(p): Point` typechecks ONLY for the identity
 * shape -- with an `Option`-returning `unapply` this exact assignment would fail to compile.
 *
 * **What this proves:** the TASTY representation for destructuring resolves correctly for `val`
 * destructuring, pattern matching, and a direct `unapply` call.
 *
 * **What this does NOT prove:** runtime behaviour. `Point.unapply(p)` typechecks here but would throw
 * `NoSuchMethodError` if actually EXECUTED, because Kettle authors `Point$.class` as an empty carrier with
 * no real `unapply` body yet -- runtime backing for the companion is separate work.
 */
class DataClassUnapplyAcceptanceTest {
    private fun consumerResult(
        out: KettleEmittedOutput,
        tmp: Path,
        source: String,
    ): ScalaCompileResult = ScalaOracle.compile(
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
    ): ScalaCompileResult = ScalaOracle.compile(
        mapOf("D.scala" to source),
        Files.createTempDirectory(tmp, "scala-out"),
        extraClasspath = listOf(out.classesDir),
    )

    private fun pointFixture(tmp: Path): KettleEmittedOutput = KettleEmittedClasspath.from(
        tmp,
        "Point.kt" to
            //language=kotlin
            """
                package kettle.sample

                data class Point(val x: Int, val y: Int)
            """.trimIndent(),
    )

    private fun shapesFixture(tmp: Path): KettleEmittedOutput = KettleEmittedClasspath.from(
        tmp,
        "Shapes.kt" to
            //language=kotlin
            """
                package kettle.sample

                data class Point(val x: Int, val y: Int)
                data class Line(val from: Point, val to: Point)
            """.trimIndent(),
    )

    @Test
    fun `a val destructuring binds both fields`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer
            object C {
              val p = kettle.sample.Point(1, 2)
              val kettle.sample.Point(a, b) = p: @unchecked
              val sum: Int = a + b
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected a val-destructuring of the emitted data class:\n" + ok.output)
    }

    @Test
    fun `a pattern match destructures the data class`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer
            object C {
              val p = kettle.sample.Point(1, 2)
              val sum: Int = p match {
                case kettle.sample.Point(a, b) => a + b
              }
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected pattern-matching the emitted data class:\n" + ok.output)
    }

    @Test
    fun `a match with the wrong arity does not compile`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        val bad = consumerResultWithoutWerror(
            out,
            tmp,
            //language=Scala
            """
            package kettle.consumer.bad
            object D {
              val p = kettle.sample.Point(1, 2)
              val a: Int = p match {
                case kettle.sample.Point(x) => x
              }
            }
            """.trimIndent(),
        )
        assertFalse(bad.success, "a wrong-arity pattern must be rejected:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }

    // `case Point(a: String, b) =>` -- a typed sub-pattern naming an unrelated type -- only TYPECHECKS with
    // an "unreachable"-style warning, never a hard error: Scala's pattern-typing leniency for
    // `isInstanceOf`-style type tests applies uniformly to every case class, so it can't discriminate
    // whether TASTY's real field types are being read (a stub `unapply` would pass too). The honest
    // discriminator is a plain assignment of the destructured field to an incompatible type -- ordinary
    // assignment has no such leniency, so `val bad: String = a` only compiles if `a`'s inferred type
    // genuinely came from TASTY as `Int`.
    @Test
    fun `a destructured field keeps its real TASTY type, not Any`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        val bad = consumerResultWithoutWerror(
            out,
            tmp,
            //language=Scala
            """
            package kettle.consumer.bad
            object D {
              val p = kettle.sample.Point(1, 2)
              val kettle.sample.Point(a, b) = p: @unchecked
              val bad: String = a
            }
            """.trimIndent(),
        )
        assertFalse(bad.success, "a destructured Int field must not be assignable to String:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }

    @Test
    fun `unapply is callable directly and returns the class itself`(
        @TempDir tmp: Path,
    ) {
        val out = pointFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer
            object C {
              val p = kettle.sample.Point(1, 2)
              val q: kettle.sample.Point = kettle.sample.Point.unapply(p)
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(
            ok.success,
            "scalac rejected calling unapply directly as an identity function returning Point:\n" + ok.output,
        )
    }

    @Test
    fun `nested destructuring works`(
        @TempDir tmp: Path,
    ) {
        val out = shapesFixture(tmp)
        assertTrue(out.files.contains("kettle/sample/Point.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains("kettle/sample/Line.tasty"), "files were: " + out.files)

        //language=Scala
        val consumer =
            """
            package kettle.consumer
            object C {
              val line = kettle.sample.Line(kettle.sample.Point(1, 2), kettle.sample.Point(3, 4))
              val sum: Int = line match {
                case kettle.sample.Line(kettle.sample.Point(x1, y1), kettle.sample.Point(x2, y2)) =>
                  x1 + y1 + x2 + y2
              }
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected nested destructuring of the emitted data classes:\n" + ok.output)
    }
}
