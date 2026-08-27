package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * EXT-02, proven the way ROADMAP.md words it: from REAL Kotlin source, through the real Kettle compiler
 * plugin, into TASTY a real Scala 3 compiler resolves multi-source same-named extensions without spurious
 * ambiguity errors — not from hand-built fixtures.
 *
 * **What this class proves:** two Kettle-emitted extension methods sharing the simple name `describe`/`show`
 * but declared on different receiver types, imported together into one real Scala 3 consumer file, both
 * resolve with no ambiguity error — in both the package-level (two sibling `.kt` files, each wrapping its own
 * extension in a Kotlin `object`, imported together via two explicit wildcard imports) and object-level (a
 * single file with two Kotlin `object`s, two explicit wildcard imports) shapes. It is the permanent,
 * per-CI-matrix-leg proof PITFALLS.md Pitfall 7 / 06-RESEARCH.md Pitfall 5 asked for, so a future Scala 3
 * version bump that regresses SIP-54 multi-source extension resolution is caught automatically rather than by
 * re-reading a research document.
 *
 * **Fixture-design finding (Rule 1, measured against real scalac 3.8.4 during this plan's own execution):**
 * SIP-54 multi-source resolution requires each extension-method candidate to come from its own EXPLICIT
 * import of a NAMED container (an `object`, per 06-01/06-03's own `AExt`/`BExt`/`BoxExt`/`MoneyExt`
 * precedent) — never from a single wildcard `import kettle.sample.*` that flattens two same-named top-level
 * (bare, non-`object`-wrapped) extension functions from two different files into one scope. Measured directly
 * (both via a hand-written pure-Scala reproduction and via the real Kettle pipeline): a single flattening
 * import does not trigger SIP-54's multi-candidate resolution at all — it just resolves to whichever
 * same-named top-level symbol wins ordinary shadowing, producing a plain "not a member" / wrong-receiver-type
 * failure instead of either success or an "Ambiguous extension methods" diagnostic. This is a genuine,
 * permanent fact about how SIP-54 candidate sets are gathered (from imports, not from a merged package
 * scope), independent of the separate 3.3.8-vs-3.4.0 LTS-floor gap documented above. The package-level fixture
 * below is therefore built from two Kotlin `object`s (one per file) with two explicit imports, never a bare
 * top-level extension function relying on a single wildcard import — the only shape that is both faithful to
 * EXT-02's "multiple generated extension methods... imported together" wording and actually resolvable by a
 * real Scala 3 compiler.
 *
 * **Scope decision (STATE.md RESOLVED, 2026-08-26, user decision):** the project's documented Scala 3 LTS
 * floor stays 3.3.8 (NOT bumped to >=3.4.0). 06-01's `ExtensionGroundTruthTest` measured, against a full
 * local dotty git history checkout, that SIP-54 ("Multi-Source Extension Overloads", dotty commit
 * `9464bf0086`, "Make SIP 54 ... a standard feature (#17441)", 2023-10-03) first shipped in the **3.4.0**
 * release line and was **never backported** to the 3.3.x LTS maintenance branch
 * (`git merge-base --is-ancestor 9464bf0086 3.3.8` fails; the same check against `3.8.4` succeeds). This is a
 * firm, permanent, architectural fact about the 3.3.x line, not a transient "still evolving" situation.
 *
 * Consequently, EXT-02's core ambiguity-resolution assertions below ([SIP54_SKIP_REASON]) run and assert
 * REAL multi-source resolution ONLY on Scala >= 3.4.0 (the project's `-PscalaTestVersion=3.8.4` "Next" CI
 * matrix leg). On the 3.3.8 LTS leg they are explicitly, visibly SKIPPED via a JUnit5 `Assumption` carrying
 * this exact reason string — never silently skipped, never asserted against a false uniform expectation. This
 * is an ACCEPTED, PERMANENT, DOCUMENTED limitation of EXT-02 on the 3.3.8 floor specifically, not a bug and
 * not a regression. General configurability of the Scala/Kotlin versions Kettle builds/tests against
 * (including symbolic `3.LTS`/`3.NEXT` channel aliases that would let this gap resolve itself automatically
 * once `3.LTS` naturally advances past 3.4.0) is deferred to Phase 9 ("Configurable Scala & Kotlin
 * Versions") — not this plan's job.
 *
 * The very first test below (`out.kettleWarnings`/`out.files`, no scalac consumer involved) is genuinely
 * version-independent — it proves Kettle's OWN mapper/pickler emitted both same-named extension methods
 * rather than deduplicating one away, which has nothing to do with the target compiler's SIP-54 support — so
 * it runs and asserts on BOTH matrix legs, unconditionally.
 *
 * **What this class does NOT prove:**
 *  - EXT-01 (dot-syntax resolution itself, unrelated to multi-source ambiguity) — see
 *    `ExtensionAcceptanceTest`, proven on both matrix legs there since it never involves same-named
 *    multi-source extensions
 *  - runtime execution — Phase 7/BODY-01
 *  - that a GENUINE same-name/same-receiver collision is still correctly rejected by dotc — 06-01's
 *    `ExtensionGroundTruthTest` already pins that at the ground-truth layer; not Kettle's problem to work
 *    around
 *
 * Task 3 of `06-06-PLAN.md` is the only place EXT-02 may be ticked in `.planning/REQUIREMENTS.md`.
 */
class ExtensionAmbiguityAcceptanceTest {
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

    /** For the pure-rejection leg: an error is expected, not a warning, so `-Werror` is not needed. */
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

    private fun packageLevelFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "BoxExt.kt" to
                //language=kotlin
                """
                package kettle.sample

                class Box(val value: Int)

                object BoxExt {
                    fun Box.describe(): Int = value
                }
                """.trimIndent(),
            "MoneyExt.kt" to
                //language=kotlin
                """
                package kettle.sample

                class Money(val cents: Int)

                object MoneyExt {
                    fun Money.describe(): Int = cents
                }
                """.trimIndent(),
        )

    private fun objectLevelFixture(tmp: Path): KettleEmittedOutput =
        KettleEmittedClasspath.from(
            tmp,
            "Exts.kt" to
                //language=kotlin
                """
                package kettle.sample

                class A(val x: Int)
                class B(val y: Int)

                object AExt { fun A.show(): Int = x }
                object BExt { fun B.show(): Int = y }
                """.trimIndent(),
        )

    @Test
    fun `two same-named extensions on different receivers compile through the real plugin with no Kettle diagnostics`(
        @TempDir tmp: Path,
    ) {
        val out = packageLevelFixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "unexpected Kettle diagnostics: " + out.kettleWarnings)
        assertTrue(out.files.contains("kettle/sample/BoxExt.tasty"), "files were: " + out.files)
        assertTrue(out.files.contains("kettle/sample/MoneyExt.tasty"), "files were: " + out.files)
    }

    @Test
    fun `two same-named extensions from different files are importable together and both resolve`(
        @TempDir tmp: Path,
    ) {
        assumeTrue(currentScalaHasSip54(), SIP54_SKIP_REASON)
        val out = packageLevelFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            import kettle.sample.BoxExt.*
            import kettle.sample.MoneyExt.*

            object C {
              def a(b: kettle.sample.Box): Int = b.describe()
              def m(x: kettle.sample.Money): Int = x.describe()
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(ok.success, "scalac rejected importing two same-named extensions from different files:\n" + ok.output)
        assertTrue(ok.output.isBlank(), "expected zero warnings, got:\n" + ok.output)
        assertFalse(ok.output.contains("Ambiguous"), "expected no ambiguity, got:\n" + ok.output)
    }

    @Test
    fun `two same-named extensions in different Kotlin objects are wildcard-importable together`(
        @TempDir tmp: Path,
    ) {
        assumeTrue(currentScalaHasSip54(), SIP54_SKIP_REASON)
        val out = objectLevelFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            import kettle.sample.AExt.*
            import kettle.sample.BExt.*

            object E {
              def one(a: kettle.sample.A): Int = a.show()
              def two(b: kettle.sample.B): Int = b.show()
            }
            """.trimIndent()
        val ok = consumerResult(out, tmp, consumer)
        assertTrue(
            ok.success,
            "scalac rejected wildcard-importing two same-named extensions from different objects:\n" + ok.output,
        )
        assertFalse(ok.output.contains("Ambiguous"), "expected no ambiguity, got:\n" + ok.output)
    }

    @Test
    fun `the receiver type genuinely discriminates so the wrong result type is rejected`(
        @TempDir tmp: Path,
    ) {
        assumeTrue(currentScalaHasSip54(), SIP54_SKIP_REASON)
        val out = packageLevelFixture(tmp)
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            import kettle.sample.BoxExt.*
            import kettle.sample.MoneyExt.*

            object D {
              def bad(b: kettle.sample.Box): String = b.describe()
            }
            """.trimIndent()
        val ok = consumerResultWithoutWerror(out, tmp, consumer)
        assertFalse(
            ok.success,
            "expected describe() on a Box (returns Int) to be rejected as a String, proving the compiler " +
                "really resolved the Box-receiver overload specifically:\n" + ok.output,
        )
    }

    private companion object {
        /**
         * Real dotty commit `9464bf0086` ("Make SIP 54 (Multi-Source Extension Overloads) a standard
         * feature (#17441)", 2023-10-03) first shipped in the 3.4.0 release line and was NEVER backported
         * to the 3.3.x LTS maintenance branch — measured directly against a full local dotty git history
         * checkout by 06-01's `ExtensionGroundTruthTest` (same module cannot be referenced here: this test
         * lives in `kettle-compiler-plugin`, which does not depend on `kettle-tasty-emitter`'s test
         * source set, so the constant is duplicated by value, not by reference).
         */
        val MEASURED_SIP54_MINIMUM_SCALA_MINOR: Pair<Int, Int> = 3 to 4

        /**
         * Grep-findable, permanent explanation for why three of this class's four tests report SKIPPED
         * (never silently) on the `-PscalaTestVersion=3.3.8` CI matrix leg: SIP-54 multi-source extension
         * resolution is architecturally absent below Scala 3.4.0 (dotty commit `9464bf0086`, first shipped
         * 3.4.0, never backported to 3.3.x) — an accepted, permanent limitation for EXT-02 specifically on
         * the project's documented 3.3.8 LTS floor, per the RESOLVED STATE.md decision dated 2026-08-26 that
         * keeps 3.3.8 as the floor and scopes EXT-02's acceptance to the 3.8.4 ("Next") leg only. This is
         * NOT a regression and NOT an unexplained skip.
         */
        const val SIP54_SKIP_REASON: String =
            "EXT-02 multi-source extension resolution (SIP-54, dotty commit 9464bf0086) is architecturally " +
                "absent on Scala 3.3.8 (first shipped 3.4.0, never backported to 3.3.x) -- accepted, " +
                "permanent limitation per STATE.md RESOLVED decision 2026-08-26; asserted on the 3.8.4 " +
                "\"Next\" matrix leg only"

        /** True when [ScalaOracle.scalaVersion] is at or above [MEASURED_SIP54_MINIMUM_SCALA_MINOR]. */
        fun currentScalaHasSip54(): Boolean {
            val parts = ScalaOracle.scalaVersion.split(".").mapNotNull { it.toIntOrNull() }
            val major = parts.getOrElse(0) { 0 }
            val minor = parts.getOrElse(1) { 0 }
            val (floorMajor, floorMinor) = MEASURED_SIP54_MINIMUM_SCALA_MINOR
            return major > floorMajor || (major == floorMajor && minor >= floorMinor)
        }
    }
}
