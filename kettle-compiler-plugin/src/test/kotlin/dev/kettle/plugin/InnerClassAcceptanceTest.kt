package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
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
 * INNER-01 (`.planning/REQUIREMENTS.md`): a single-level Kotlin `inner class` is constructible from Scala
 * with a correctly-wired outer-instance reference, and executes correctly. Rung-3 proof — real kotlinc →
 * real Kettle plugin → real scalac → real JVM execution, on both matrix legs, under `-Werror`.
 *
 * **Option B shipped** (`.planning/phases/13-inner-classes/13-INNER-VERDICT.md`, `inner option: B`): every
 * row of the decision table measured `yes` against real kotlinc 2.4.0 / scala3-compiler_3 — the outer-first
 * `Outer$Inner.<init>` descriptor, `Solo$Bare`'s clean outer-only isolation, exactly one pre-lowering
 * `IrParameterKind.DispatchReceiver` constructor parameter reachable at the extractor's own vantage point,
 * a resolved non-generic outer type for the monomorphic fixture, a JVM- and extraction-level-distinguishable
 * static-nested control, and no dependency on any unwritten `SELECTtpt` pickler node. 13-02
 * (`IrModuleExtractor`) folds that `DispatchReceiver` parameter into `primaryConstructorParams` as a
 * collision-safe leading value parameter (`OUTER_BASE_NAME = "outer"`), instead of silently dropping it —
 * `Scala3TreePickler.kt` needed ZERO changes, since the outer instance now rides the SAME
 * companion-hosted-nested-class / ordinary-constructor-parameter pickler paths every other nested class and
 * constructor parameter already uses.
 *
 * This is deliberately NOT Scala's own native path-dependent `outer.Inner` model (`InnerClassGroundTruthTest`,
 * 13-01) — that shape needs `SELECTtpt`, never written by this pickler, and stays deferred to v2. Instead the
 * outer instance is an ordinary LEADING constructor argument: `new Outer.Inner(o, 5)`, the exact shape
 * `InnerClassShapeAcceptanceTest` (13-02, tasty-emitter module) already proved real scalac resolves over a
 * hand-built `Scala3SourceUnit`. THIS test drives the real end-to-end pipeline instead: real kotlinc IR
 * extraction, the real mapper's refusal branch, real TASTY emission, and real JVM execution.
 *
 * **Sub-cases 13-02 refuses** (located `INNER_CLASS` diagnostic, never silently dropped, never aborting the
 * module — tracked as deferred v2+ scope in `.planning/REQUIREMENTS.md`'s own "Deferred (v2+)" note for
 * INNER-01): `inner class` of a generic outer with captured outer type parameters
 * (`(irClass.parent as? IrClass)?.typeParameters?.isNotEmpty()`), `inner data class`, multi-level nested
 * `inner` (`Outer.Middle.Inner`), and `inner` declared inside a companion/`object`. None of those sub-cases
 * are exercised here — this file proves the single-level Option-B happy path INNER-01's literal text
 * requires.
 *
 * The dual-channel assertion pair (`kettleWarnings.isEmpty()` AND `runtimeBacking.skipped.isEmpty()`) at
 * every fixture-emission site is the Phase 11 discipline (`11-01-PLAN.md`), inherited via
 * `InterfaceDelegationAcceptanceTest`'s own `run()` helper structure. Do not weaken an assertion, drop
 * `-Werror`, or replace `invokeObjectMethod` with a typecheck-only assertion — a red test here is a
 * production finding to triage, not a test to adjust.
 */
class InnerClassAcceptanceTest {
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
        const val FIXTURE_SOURCE =
            """
            package kettle.sample

            class Outer(val label: String) {
                inner class Inner(val n: Int) {
                    fun describe(): String = label + ":" + n
                }
            }

            class Sibling(val tag: String) {
                fun read(): String = "sibling:" + tag
            }
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Inner.kt" to FIXTURE_SOURCE.trimIndent())

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled =
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.inner.$name",
            "run",
        )
    }

    /**
     * The headline test: a Scala consumer constructs the Kotlin `inner class` via the folded-in leading
     * outer parameter and calls a method reading BOTH outer state (`label`) and inner state (`n`).
     * `"L:5"` is the same observable value 13-01's native-Scala reference (`InnerClassGroundTruthTest`)
     * produced through the opposite (prefix-based) call syntax — proof the outer wiring is CORRECT, not
     * merely present: `"L"` can only come from the outer instance's own `label`, `5` only from the inner's
     * own `n`. A `NullPointerException` here would mean the `$outer` field was never assigned
     * (`PITFALLS.md` Pitfall 5's exact trap); `":5"` or `"null:5"` would mean a stale or null outer. Do not
     * catch, do not soften — a red result here is a production finding to triage.
     */
    @Test
    fun `a Scala consumer constructs a Kotlin inner class with the outer instance and reads BOTH outer and inner state`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "InnerProbe",
                //language=Scala
                """
                package kettle.consumer.inner

                object InnerProbe:
                  def run: String =
                    val o = new kettle.sample.Outer("L")
                    val i = new kettle.sample.Outer.Inner(o, 5)
                    i.describe()
                """.trimIndent(),
            )
        assertEquals(
            "L:5",
            result,
            "expected the inner method to read the correctly-wired outer label and its own n; got: $result",
        )
    }

    /**
     * The identity control, and the single strongest assertion in this file: two `Inner` instances built
     * from two DIFFERENT `Outer` instances must not share an outer. A shared/stale outer would produce
     * `"B:1|B:2"` or `"A:1|A:2"` instead of the correct `"A:1|B:2"` — an outer-wiring bug test 1 alone
     * cannot catch (a single outer instance can't distinguish "correctly wired" from "always wired to the
     * last-constructed Outer").
     */
    @Test
    fun `two inner instances of two different outers do not share an outer`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "TwoOuters",
                //language=Scala
                """
                package kettle.consumer.inner

                object TwoOuters:
                  def run: String =
                    val a = new kettle.sample.Outer("A")
                    val b = new kettle.sample.Outer("B")
                    val i1 = new kettle.sample.Outer.Inner(a, 1)
                    val i2 = new kettle.sample.Outer.Inner(b, 2)
                    i1.describe() + "|" + i2.describe()
                """.trimIndent(),
            )
        assertEquals("A:1|B:2", result, "expected each Inner to keep its own distinct outer; got: $result")
    }

    /**
     * The arity control, and the direct positive proof INNER-01's silent runtime trap is closed: omitting
     * the outer instance is now a scalac COMPILE-time error, not the undiagnosed `NoSuchMethodError` a
     * Scala consumer used to hit at runtime against the previous (outer-dropped) shape. This test
     * DELIBERATELY asserts a compilation FAILURE — do not "fix" it.
     */
    @Test
    fun `omitting the outer instance is a compile-time error, not a runtime NoSuchMethodError`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("MissingOuter"))
        //language=Scala
        val source =
            """
            package kettle.consumer.inner.bad

            object MissingOuter:
              def run: Int = new kettle.sample.Outer.Inner(5).n
            """.trimIndent()
        val compiled =
            ScalaOracle.compile(
                mapOf("MissingOuter.scala" to source),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            )
        assertFalse(
            compiled.success,
            "expected omitting the outer argument to fail scalac compilation, the compile-time replacement for " +
                "the old silent wrong-arity NoSuchMethodError:\n" + compiled.output,
        )
        assertTrue(compiled.errorCount >= 1)
    }

    /**
     * Non-interference: a sibling top-level declaration in the SAME source file still executes correctly,
     * proving the inner-class extraction/mapper path did not disturb the rest of the file's emission.
     */
    @Test
    fun `a sibling declaration in the same file is unaffected`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "SiblingProbe",
                //language=Scala
                """
                package kettle.consumer.inner

                object SiblingProbe:
                  def run: String = new kettle.sample.Sibling("x").read()
                """.trimIndent(),
            )
        assertEquals("sibling:x", result, "expected the sibling declaration to execute unaffected; got: $result")
    }
}
