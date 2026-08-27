package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * TYPE-02 and TYPE-03, proven the way ROADMAP.md words them: from REAL Kotlin source, through the real
 * Kettle compiler plugin, into TASTY a real Scala 3 compiler resolves and typechecks.
 *
 * 03-03's `ClassShapeAcceptanceTest` proved the same shapes from hand-built `Scala3ClassDef` values, which
 * 03-VERIFICATION.md correctly scored as PARTIAL (fixture-only). The difference here is the input.
 *
 * The variance matrix is the load-bearing part. A test asserting "a COVARIANT byte is present" would pass
 * for a file scalac cannot read at all; only the compile/reject pair proves the flag was written from
 * Kotlin's `out` AND interpreted by the consumer.
 */
class InheritanceAndVarianceAcceptanceTest {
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

    // ---- inheritance hierarchy --------------------------------------------------------------

    @Test
    fun `a multi-level Kotlin interface hierarchy is consumable from Scala 3`(
        @TempDir tmp: Path,
    ) {
        val out =
            KettleEmittedClasspath.from(
                tmp,
                "Shapes.kt" to
                    //language=kotlin
                    """
                    package kettle.sample

                    interface Shape
                    interface Round : Shape
                    class Circle : Round
                    """.trimIndent(),
            )
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)

        val ok =
            consumerResult(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer
                object C {
                  val c: kettle.sample.Circle = new kettle.sample.Circle
                  val r: kettle.sample.Round = c
                  val s: kettle.sample.Shape = c
                }
                """.trimIndent(),
            )
        assertTrue(
            ok.success,
            "scalac rejected TASTY generated from Kotlin:\n" + ok.output + "\nemitted files: " + out.files,
        )

        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)
        val circle = inspector.topLevelClass("kettle.sample.Circle")
        assertTrue(
            inspector.parentNames(circle).any { it.contains("Round") },
            "Circle's parents were: " + inspector.parentNames(circle),
        )
        val round = inspector.topLevelClass("kettle.sample.Round")
        assertTrue(
            inspector.parentNames(round).any { it.contains("Shape") },
            "Round's parents were: " + inspector.parentNames(round),
        )
    }

    @Test
    fun `the supertype direction is enforced, not merely present`(
        @TempDir tmp: Path,
    ) {
        val out =
            KettleEmittedClasspath.from(
                tmp,
                "Shapes.kt" to
                    //language=kotlin
                    """
                    package kettle.sample

                    interface Shape
                    interface Round : Shape
                    class Circle : Round
                    """.trimIndent(),
            )
        val bad =
            consumerResultWithoutWerror(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer.bad
                object D {
                  def f(s: kettle.sample.Shape): kettle.sample.Circle = s
                }
                """.trimIndent(),
            )
        assertFalse(bad.success, "a Shape must not be assignable to a Circle:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }

    @Test
    fun `a Kotlin class with a superclass and an interface is usable as both`(
        @TempDir tmp: Path,
    ) {
        val out =
            KettleEmittedClasspath.from(
                tmp,
                "Mixed.kt" to
                    //language=kotlin
                    """
                    package kettle.sample

                    open class Base
                    interface Marker
                    class Sub : Base(), Marker
                    """.trimIndent(),
            )
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)

        val ok =
            consumerResult(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer
                object C {
                  val b: kettle.sample.Base = new kettle.sample.Sub
                  val m: kettle.sample.Marker = new kettle.sample.Sub
                }
                """.trimIndent(),
            )
        assertTrue(ok.success, "scalac rejected a class with both a superclass and an interface:\n" + ok.output)
    }

    // ---- variance matrix -------------------------------------------------------------------
    // | Kotlin declaration    | X[String] widens to X[Any] | X[Any] narrows to X[String] |
    // |------------------------|-----------------------------|--------------------------------|
    // | class Cov<out A>      | compiles                    | rejected                       |
    // | class Con<in A>       | rejected                    | compiles                       |
    // | class Inv<A>          | rejected                    | rejected                       |

    private fun varianceFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Variance.kt" to
                //language=kotlin
                """
                package kettle.sample

                class Cov<out A>
                class Con<in A>
                class Inv<A>
                """.trimIndent(),
        )

    private fun widen(
        out: KettleEmittedOutput,
        tmp: Path,
        boxName: String,
    ): ScalaCompileResult =
        consumerResult(
            out,
            tmp,
            //language=Scala
            """
            package kettle.consumer
            object C {
              def widen(x: kettle.sample.$boxName[String]): kettle.sample.$boxName[Any] = x
            }
            """.trimIndent(),
        )

    private fun narrow(
        out: KettleEmittedOutput,
        tmp: Path,
        boxName: String,
    ): ScalaCompileResult =
        consumerResult(
            out,
            tmp,
            //language=Scala
            """
            package kettle.consumer
            object C {
              def narrow(x: kettle.sample.$boxName[Any]): kettle.sample.$boxName[String] = x
            }
            """.trimIndent(),
        )

    @Test
    fun `Cov widen - covariant Cov of String widens to Cov of Any`(
        @TempDir tmp: Path,
    ) {
        val result = widen(varianceFixture(tmp), tmp, "Cov")
        assertTrue(result.success, "Cov widen: widening a covariant Cov must compile:\n" + result.output)
    }

    @Test
    fun `Cov narrow - covariant Cov of Any does not narrow to Cov of String`(
        @TempDir tmp: Path,
    ) {
        val result = narrow(varianceFixture(tmp), tmp, "Cov")
        assertFalse(result.success, "Cov narrow: narrowing a covariant Cov must be rejected:\n" + result.output)
        assertTrue(result.errorCount >= 1)
    }

    @Test
    fun `Con widen - contravariant Con of String does not widen to Con of Any`(
        @TempDir tmp: Path,
    ) {
        val result = widen(varianceFixture(tmp), tmp, "Con")
        assertFalse(result.success, "Con widen: widening a contravariant Con must be rejected:\n" + result.output)
        assertTrue(result.errorCount >= 1)
    }

    @Test
    fun `Con narrow - contravariant Con of Any narrows to Con of String`(
        @TempDir tmp: Path,
    ) {
        val result = narrow(varianceFixture(tmp), tmp, "Con")
        assertTrue(result.success, "Con narrow: narrowing a contravariant Con must compile:\n" + result.output)
    }

    @Test
    fun `Inv widen - invariant Inv of String does not widen to Inv of Any`(
        @TempDir tmp: Path,
    ) {
        val result = widen(varianceFixture(tmp), tmp, "Inv")
        assertFalse(result.success, "Inv widen: widening an invariant Inv must be rejected:\n" + result.output)
        assertTrue(result.errorCount >= 1)
    }

    @Test
    fun `Inv narrow - invariant Inv of Any does not narrow to Inv of String`(
        @TempDir tmp: Path,
    ) {
        val result = narrow(varianceFixture(tmp), tmp, "Inv")
        assertFalse(result.success, "Inv narrow: narrowing an invariant Inv must be rejected:\n" + result.output)
        assertTrue(result.errorCount >= 1)
    }
}
