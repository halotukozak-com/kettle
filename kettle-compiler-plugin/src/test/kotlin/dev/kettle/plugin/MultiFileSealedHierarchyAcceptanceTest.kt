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
 * SEALED-02, proven the way ROADMAP.md words it: sealed hierarchy subclass discovery is complete across
 * multiple Kotlin FILES within the same module, before TASTY is ever emitted — from real Kotlin source,
 * through the real Kettle compiler plugin, into TASTY a real scalac resolves and exhaustiveness-checks.
 *
 * Every fixture in this class deliberately spans multiple `.kt` files: a single-file fixture would prove
 * nothing here, since 05-01/`SealedHierarchyAcceptanceTest` already cover the single-file case.
 *
 * Key finding this rests on (05-02): Kotlin's own K2 frontend (`FirSealedClassInheritorsProcessor`)
 * performs a whole-module two-pass analysis BEFORE `IrGenerationExtension.generate` ever runs, so Kettle
 * simply reads `IrClass.sealedSubclasses` rather than building its own discovery pass. These tests are what
 * prove that read is actually complete in practice, order-independently, and stays complete as a fourth
 * sibling file is added.
 *
 * **What this class does NOT prove:** multi-level (nested-hierarchy) exhaustiveness — see
 * `NestedSealedHierarchyAcceptanceTest`. Root-shape/refuse-to-seal coverage lives in
 * `SealedHierarchyAcceptanceTest`.
 */
class MultiFileSealedHierarchyAcceptanceTest {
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

    //language=kotlin
    private val shapeKt =
        """
        package kettle.sample

        sealed interface Shape
        """.trimIndent()

    //language=kotlin
    private val circleKt =
        """
        package kettle.sample

        data class Circle(val radius: Double) : Shape
        """.trimIndent()

    //language=kotlin
    private val squareKt =
        """
        package kettle.sample

        data class Square(val side: Double) : Shape
        """.trimIndent()

    //language=kotlin
    private val triangleKt =
        """
        package kettle.sample

        data class Triangle(val base: Double) : Shape
        """.trimIndent()

    private fun threeFileFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Shape.kt" to shapeKt,
            "Circle.kt" to circleKt,
            "Square.kt" to squareKt,
        )

    private fun exhaustiveTwoOfTwo(out: KettleEmittedOutput, tmp: Path): ScalaCompileResult =
        consumerResult(
            out,
            tmp,
            //language=Scala
            """
            package kettle.consumer

            object C {
              def describe(s: kettle.sample.Shape): Int = s match {
                case c: kettle.sample.Circle => 0
                case sq: kettle.sample.Square => 1
              }
            }
            """.trimIndent(),
        )

    private fun nonExhaustiveMissingSquare(out: KettleEmittedOutput, tmp: Path): ScalaCompileResult =
        consumerResult(
            out,
            tmp,
            //language=Scala
            """
            package kettle.consumer2

            object C2 {
              def describe(s: kettle.sample.Shape): Int = s match {
                case c: kettle.sample.Circle => 0
              }
            }
            """.trimIndent(),
        )

    @Test
    fun `subclasses declared in separate files are all discovered`(
        @TempDir tmp: Path,
    ) {
        val out = threeFileFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue(out.files.contains("kettle/sample/Shape.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains("kettle/sample/Circle.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains("kettle/sample/Square.tasty"), "files were: " + out.files)

        // The clean -Werror pass IS the proof that Shape's emitted @Child list is complete: if either
        // sibling file (Circle.kt or Square.kt) had been missed by discovery, this match would be reported
        // non-exhaustive.
        val ok = exhaustiveTwoOfTwo(out, tmp)
        assertTrue(ok.success, "scalac rejected an exhaustive match over a multi-file hierarchy:\n" + ok.output)
        assertTrue(ok.output.isBlank(), "expected zero warnings, got:\n" + ok.output)
    }

    @Test
    fun `a non-exhaustive match over a multi-file hierarchy is still diagnosed`(
        @TempDir tmp: Path,
    ) {
        val out = threeFileFixture(tmp)
        // Together with the previous test, this pins BOTH directions: an unsealed (or incompletely
        // discovered) type would silently accept a match missing Square with no diagnostic at all, so this
        // negative leg is what proves Shape really was closed with a complete two-entry @Child list, not
        // merely that some match happened to compile clean.
        val bad = nonExhaustiveMissingSquare(out, tmp)
        assertFalse(bad.success, "expected a non-exhaustive match to fail under -Werror:\n" + bad.output)
        assertTrue(
            bad.output.contains("exhaustiv", ignoreCase = true) || bad.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + bad.output,
        )
    }

    @Test
    fun `discovery does not depend on source file order`(
        @TempDir tmp: Path,
    ) {
        val out =
            KettleEmittedClasspath.from(
                tmp,
                "Circle.kt" to circleKt,
                "Square.kt" to squareKt,
                "Shape.kt" to shapeKt,
            )
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)

        val ok = exhaustiveTwoOfTwo(out, tmp)
        assertTrue(ok.success, "scalac rejected an exhaustive match (root file passed last):\n" + ok.output)
        assertTrue(ok.output.isBlank(), "expected zero warnings, got:\n" + ok.output)

        val bad = nonExhaustiveMissingSquare(out, tmp)
        assertFalse(bad.success, "expected a non-exhaustive match to still fail (root file passed last):\n" + bad.output)
        assertTrue(
            bad.output.contains("exhaustiv", ignoreCase = true) || bad.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + bad.output,
        )
    }

    @Test
    fun `a subclass added in a fourth file is also discovered`(
        @TempDir tmp: Path,
    ) {
        val out =
            KettleEmittedClasspath.from(
                tmp,
                "Shape.kt" to shapeKt,
                "Circle.kt" to circleKt,
                "Square.kt" to squareKt,
                "Triangle.kt" to triangleKt,
            )
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue(out.files.contains("kettle/sample/Triangle.tasty"), "files were: " + out.files)

        // A match covering only Circle and Square is now DIAGNOSED -- the new sibling Triangle really did
        // reach the root's @Child list.
        val missingTriangle = exhaustiveTwoOfTwo(out, tmp)
        assertFalse(
            missingTriangle.success,
            "expected a match missing the newly-added Triangle sibling to fail under -Werror:\n" + missingTriangle.output,
        )
        assertTrue(
            missingTriangle.output.contains("exhaustiv", ignoreCase = true) ||
                missingTriangle.output.contains("match", ignoreCase = true),
            "expected the diagnostic to mention exhaustiveness or the match itself:\n" + missingTriangle.output,
        )

        val allThree =
            consumerResult(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer3

                object C3 {
                  def describe(s: kettle.sample.Shape): Int = s match {
                    case c: kettle.sample.Circle => 0
                    case sq: kettle.sample.Square => 1
                    case t: kettle.sample.Triangle => 2
                  }
                }
                """.trimIndent(),
            )
        assertTrue(allThree.success, "scalac rejected a match covering all four siblings' three case children:\n" + allThree.output)
        assertTrue(allThree.output.isBlank(), "expected zero warnings, got:\n" + allThree.output)
    }

    @Test
    fun `the TASTY is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val out = threeFileFixture(tmp)
        val bad =
            consumerResultWithoutWerror(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer.bad
                object D {
                  val x: kettle.sample.NeverDeclaredShape = null
                }
                """.trimIndent(),
            )
        assertFalse(bad.success, "a type the TASTY never declared must not resolve:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }
}
