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
 * DATA-02 acceptance for the two Kotlin enum constructs `SimpleEnumAcceptanceTest`'s parameterless `Color`
 * does not exercise: entries with constructor arguments, and entries with a per-entry anonymous-class body
 * override (04-RESEARCH.md Pitfall 1).
 *
 * The name `EnumClassCaseAcceptanceTest` is inherited from 04-VALIDATION.md's verification map and is kept
 * for traceability, but its subject changed: this class does NOT test the Scala 3 "class case" TASTY shape
 * (04-02 Decision A rejected that shape outright — every Kotlin enum entry, including a parameterised one
 * or one with a body override, is emitted as a plain companion `val`, never a nested case class). It tests
 * the two Kotlin constructs that would plausibly have needed the class-case shape, proving they both still
 * flow through the real pipeline under the simple-case shape Kettle actually emits, and it pins Decision A
 * itself with a negative assertion (Test 6): if a future contributor reintroduces the class-case shape,
 * that test fails.
 *
 * **What this class proves:** DATA-02's TASTY-representation half for parameterised entries and dropped
 * body overrides — real Kotlin source, through the real plugin, into TASTY a real scalac resolves and
 * typechecks.
 *
 * **What this class does NOT prove:** runtime behaviour. `Planet.EARTH.mass` and `State.WAITING` all
 * TYPECHECK here but would throw `NoSuchMethodError` if actually EXECUTED, because Kettle authors
 * `Planet$.class`/`State$.class` as empty carriers with no `MODULE$` and no method bodies. 04-09 is the plan
 * that gives the companion a real runtime backing and makes these calls actually runnable.
 *
 * DATA-02 therefore stays `[ ]` Pending in REQUIREMENTS.md after this plan.
 */
class EnumClassCaseAcceptanceTest {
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

    private fun planetFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Planet.kt" to
                //language=kotlin
                """
                package kettle.sample

                enum class Planet(val mass: Double, val radius: Double) {
                    EARTH(5.97e24, 6.37e6), MARS(6.42e23, 3.39e6)
                }
                """.trimIndent(),
        )

    private fun stateFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "State.kt" to
                //language=kotlin
                """
                package kettle.sample

                enum class State {
                    WAITING { override fun signal(): State = TALKING },
                    TALKING { override fun signal(): State = WAITING };
                    abstract fun signal(): State
                }
                """.trimIndent(),
        )

    private fun onlyFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Only.kt" to
                //language=kotlin
                """
                package kettle.sample

                enum class Only { SOLE }
                """.trimIndent(),
        )

    @Test
    fun `an enum with constructor arguments emits a tasty and exposes its properties`(
        @TempDir tmp: Path,
    ) {
        val out = planetFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue(out.files.contains("kettle/sample/Planet.tasty"), "files were: " + out.files)

        //language=Scala
        val consumer =
            """
            package kettle.consumer
            object C {
              val m: Double = kettle.sample.Planet.EARTH.mass
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected reading Planet.EARTH.mass:\n" + ok.output)
    }

    @Test
    fun `a match over a parameterised enum is exhaustive`(
        @TempDir tmp: Path,
    ) {
        val out = planetFixture(tmp)
        //language=Scala
        val exhaustive =
            """
            package kettle.consumer

            object C {
              def describe(p: kettle.sample.Planet): Double = p match {
                case kettle.sample.Planet.EARTH => p.mass
                case kettle.sample.Planet.MARS => p.mass
              }
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, exhaustive)
        assertTrue(ok.success, "scalac rejected an exhaustive match over Planet under -Werror:\n" + ok.output)

        //language=Scala
        val nonExhaustive =
            """
            package kettle.consumer.bad

            object D {
              def describe(p: kettle.sample.Planet): Double = p match {
                case kettle.sample.Planet.EARTH => p.mass
              }
            }
            """.trimIndent()
        val bad = consumerResult(out, tmp, nonExhaustive)
        assertFalse(bad.success, "expected a non-exhaustive Planet match to fail under -Werror:\n" + bad.output)
    }

    @Test
    fun `an enum with a per-entry body override still emits, and reports a diagnostic`(
        @TempDir tmp: Path,
    ) {
        val out = stateFixture(tmp)
        assertTrue(out.files.contains("kettle/sample/State.tasty"), "files were: " + out.files)
        assertTrue(
            out.kettleWarnings.count { it.contains("anonymous-class body is dropped") } >= 2,
            "expected one dropped-body diagnostic per entry, got: " + out.kettleWarnings,
        )
    }

    @Test
    fun `the overriding enum's cases are still nameable and matchable from Scala 3`(
        @TempDir tmp: Path,
    ) {
        val out = stateFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer
            object C {
              val w: kettle.sample.State = kettle.sample.State.WAITING
              def describe(s: kettle.sample.State): Int = s match {
                case kettle.sample.State.WAITING => 0
                case kettle.sample.State.TALKING => 1
              }
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected naming/matching State's cases:\n" + ok.output)
    }

    @Test
    fun `the enum's abstract member is still declared`(
        @TempDir tmp: Path,
    ) {
        val out = stateFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer
            object C {
              val s: kettle.sample.State = kettle.sample.State.WAITING.signal()
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected calling State.WAITING.signal():\n" + ok.output)
    }

    @Test
    fun `no nested case-class type is emitted for any entry`(
        @TempDir tmp: Path,
    ) {
        val out = stateFixture(tmp)
        // Kotlin itself still compiles WAITING's anonymous body override into its own
        // `State$WAITING.class` -- that .class is authored by kotlinc, not Kettle, and 04-05 Decision A is
        // about the TASTY shape Kettle chooses to WRITE for the case, not about suppressing kotlinc's own
        // bytecode. The absence of a Kettle-authored `.tasty` for it is the load-bearing assertion: Kettle
        // never picks entries[i] and writes it as a nested case-class type.
        assertFalse(
            out.files.contains($$"kettle/sample/State$WAITING.tasty"),
            "files were: " + out.files,
        )

        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)
        val module = inspector.moduleClass("kettle.sample.State")
        val declared = inspector.declaredNames(module)
        assertTrue("WAITING" in declared, "declared were: $declared")

        // Positive/negative pair for 04-02 Decision A: WAITING is a member (a val), not a type -- treating
        // it as a type must fail to compile.
        val badAsType =
            consumerResultWithoutWerror(
                out,
                tmp,
                //language=Scala
                """
                package kettle.consumer.bad
                object D {
                  val w: kettle.sample.State.WAITING = kettle.sample.State.WAITING
                }
                """.trimIndent(),
            )
        assertFalse(
            badAsType.success,
            "State.WAITING must not resolve as a TYPE -- 04-02 Decision A rejects the class-case shape:\n" +
                badAsType.output,
        )
    }

    @Test
    fun `an enum with a single entry works`(
        @TempDir tmp: Path,
    ) {
        val out = onlyFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object C {
              def describe(o: kettle.sample.Only): Int = o match {
                case kettle.sample.Only.SOLE => 0
              }
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected a single-entry exhaustive match under -Werror:\n" + ok.output)
    }
}
