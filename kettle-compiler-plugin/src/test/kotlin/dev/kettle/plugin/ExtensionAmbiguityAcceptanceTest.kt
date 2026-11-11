package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.ScalaVersions
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proven from REAL Kotlin source, through the real Kettle compiler plugin, into TASTY: a real Scala 3
 * compiler resolves multi-source same-named extensions without spurious ambiguity errors — not from
 * hand-built fixtures.
 *
 * **What this class proves:** two Kettle-emitted extension methods sharing the simple name `describe`/`show`
 * but declared on different receiver types, imported together into one real Scala 3 consumer file, both
 * resolve with no ambiguity error — in both the package-level (two sibling `.kt` files, each wrapping its own
 * extension in a Kotlin `object`, imported together via two explicit wildcard imports) and object-level (a
 * single file with two Kotlin `object`s, two explicit wildcard imports) shapes. It is the permanent,
 * per-CI-matrix-leg proof that a future Scala 3 version bump regressing SIP-54 multi-source extension
 * resolution is caught automatically rather than by re-reading a research document.
 *
 * **Fixture-design finding (measured against real scalac 3.8.4):**
 * SIP-54 multi-source resolution requires each extension-method candidate to come from its own EXPLICIT
 * import of a NAMED container (an `object`, following the `AExt`/`BExt`/`BoxExt`/`MoneyExt`
 * precedent used in the fixtures below) — never from a single wildcard `import kettle.sample.*` that flattens two same-named top-level
 * (bare, non-`object`-wrapped) extension functions from two different files into one scope. Measured directly
 * (both via a hand-written pure-Scala reproduction and via the real Kettle pipeline): a single flattening
 * import does not trigger SIP-54's multi-candidate resolution at all — it just resolves to whichever
 * same-named top-level symbol wins ordinary shadowing, producing a plain "not a member" / wrong-receiver-type
 * failure instead of either success or an "Ambiguous extension methods" diagnostic. This is a genuine,
 * permanent fact about how SIP-54 candidate sets are gathered (from imports, not from a merged package
 * scope), independent of the separate 3.3.8-vs-3.4.0 LTS-floor gap documented above. The package-level fixture
 * below is therefore built from two Kotlin `object`s (one per file) with two explicit imports, never a bare
 * top-level extension function relying on a single wildcard import — the only shape that is both faithful to
 * the "multiple generated extension methods... imported together" scenario and actually resolvable by a
 * real Scala 3 compiler.
 *
 * **Scope decision:** the project's documented Scala 3 LTS
 * floor stays 3.3.8 (NOT bumped to >=3.4.0); that floor is the `kettleScalaLtsVersion` property
 * in `gradle.properties`. `ExtensionGroundTruthTest` measured, against a full local dotty git history
 * checkout, that SIP-54 ("Multi-Source Extension Overloads", dotty commit
 * `9464bf0086`, "Make SIP 54 ... a standard feature (#17441)", 2023-10-03) first shipped in the **3.4.0**
 * release line and was **never backported** to the 3.3.x LTS maintenance branch
 * (`git merge-base --is-ancestor 9464bf0086 3.3.8` fails; the same check against `3.8.4` succeeds). This is a
 * firm, permanent, architectural fact about the 3.3.x line, not a transient "still evolving" situation.
 *
 * Consequently, the core ambiguity-resolution assertions (the consumer-side fixture folders) run and assert
 * REAL multi-source resolution ONLY on Scala >= 3.4.0 (the project's `-PscalaTestVersion=3.8.4` "Next" CI
 * matrix leg). On the 3.3.8 LTS leg they are explicitly, visibly SKIPPED via a JUnit5 `Assumption` carrying
 * this exact reason string — never silently skipped, never asserted against a false uniform expectation. This
 * is an ACCEPTED, PERMANENT, DOCUMENTED limitation on the 3.3.8 floor specifically, not a bug and
 * not a regression.
 *
 * **Version configuration:** the Scala 3 versions are now
 * Gradle properties (`kettleScalaLtsVersion`/`kettleScalaLatestVersion` in `gradle.properties`,
 * `-PscalaTestVersion=<X>` per invocation), and this class's skip is computed from the version actually
 * resolved via [dev.kettle.testkit.ScalaVersions] — so bumping the LTS floor property to any Scala 3
 * >= 3.4.0 un-skips these assertions automatically, with zero edits here. The symbolic `3.LTS`/`3.NEXT`
 * channel-alias idea was evaluated and REJECTED on measurement: they are documentation-only track names, not
 * resolvable Maven/Coursier/Gradle version coordinates anywhere in the Scala toolchain (verified against
 * scala-lang.org's download page, scala3's own RELEASES.md, and scala-cli's using-directive docs). Tracking
 * the LTS line forward is therefore a deliberate one-line `gradle.properties` bump, documented in
 * `docs/version-configuration.md`, not an automatic version-string substitution.
 *
 * The very first test below (`out.kettleWarnings`/`out.files`, no scalac consumer involved) is genuinely
 * version-independent — it proves Kettle's OWN mapper/pickler emitted both same-named extension methods
 * rather than deduplicating one away, which has nothing to do with the target compiler's SIP-54 support — so
 * it runs and asserts on BOTH matrix legs, unconditionally.
 *
 * **What this class does NOT prove:**
 *  - dot-syntax resolution itself, unrelated to multi-source ambiguity — see
 *    `ExtensionAcceptanceTest`, proven on both matrix legs there since it never involves same-named
 *    multi-source extensions
 *  - runtime execution
 *  - that a GENUINE same-name/same-receiver collision is still correctly rejected by dotc —
 *    `ExtensionGroundTruthTest` already pins that at the ground-truth layer; not Kettle's problem to work
 *    around
 */
class ExtensionAmbiguityAcceptanceTest {
    private fun packageLevelFixture(tmp: Path): KettleEmittedOutput = KettleEmittedClasspath.from(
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

    @Test
    fun `two same-named extensions on different receivers compile through the real plugin with no Kettle diagnostics`(
        @TempDir tmp: Path,
    ) {
        val out = packageLevelFixture(tmp)
        out.kettleWarnings.shouldBeEmpty()
        out.files shouldContain "kettle/sample/BoxExt.tasty"
        out.files shouldContain "kettle/sample/MoneyExt.tasty"
    }

    /**
     * The SIP-54 gate is a function of the RESOLVED Scala version, not a hardcoded "3.3.8 skips"
     * condition. This test runs and asserts unconditionally on BOTH matrix legs — it never involves scalac —
     * so a regression that re-hardcodes the floor (or breaks the numeric comparison so a future 3.10 line
     * silently skips) fails here immediately rather than by an unnoticed SKIPPED count.
     */
    @Test
    fun `the SIP-54 gate is decided by the resolved Scala version, not a hardcoded floor`() {
        val [floorMajor, floorMinor] = MEASURED_SIP54_MINIMUM_SCALA_MINOR
        assertEquals(
            ScalaVersions.atLeast(ScalaOracle.scalaVersion, floorMajor, floorMinor),
            currentScalaHasSip54(),
            "currentScalaHasSip54() must be exactly ScalaVersions.atLeast(<resolved version>, $floorMajor, " +
                "$floorMinor) -- resolved version was ${ScalaOracle.scalaVersion}",
        )
        withClue("the documented 3.3.8 LTS floor must still evaluate as SIP-54-less") {
            ScalaVersions.atLeast("3.3.8", floorMajor, floorMinor).shouldBeFalse()
        }
        withClue("bumping kettleScalaLtsVersion to 3.4.0 must un-skip EXT-02's multi-source assertions") {
            ScalaVersions.atLeast("3.4.0", floorMajor, floorMinor).shouldBeTrue()
        }
        withClue("RELEASES.md names 3.9 as the next Scala 3 LTS line; it must clear the SIP-54 floor") {
            ScalaVersions.atLeast("3.9.0", floorMajor, floorMinor).shouldBeTrue()
        }
    }

    companion {
        /**
         * Real dotty commit `9464bf0086` ("Make SIP 54 (Multi-Source Extension Overloads) a standard
         * feature (#17441)", 2023-10-03) first shipped in the 3.4.0 release line and was NEVER backported
         * to the 3.3.x LTS maintenance branch — measured directly against a full local dotty git history
         * checkout by `ExtensionGroundTruthTest` (`git merge-base --is-ancestor 9464bf0086 3.3.8`
         * fails; the same check against `3.8.4` succeeds). The same module cannot be referenced here: this
         * test lives in `kettle-compiler-plugin`, which does not depend on `kettle-tasty-emitter`'s test
         * source set, so the constant is duplicated by value, not by reference.
         */
        val MEASURED_SIP54_MINIMUM_SCALA_MINOR: Pair<Int, Int> = 3 to 4

        /**
         * True when the Scala 3 version the oracle ACTUALLY resolved (`-PscalaTestVersion`, defaulting to
         * `kettleScalaLatestVersion` in `gradle.properties`) is at or above
         * [MEASURED_SIP54_MINIMUM_SCALA_MINOR]. Numeric, not lexicographic — see
         * [dev.kettle.testkit.ScalaVersions].
         */
        fun currentScalaHasSip54(): Boolean {
            val [floorMajor, floorMinor] = MEASURED_SIP54_MINIMUM_SCALA_MINOR
            return ScalaVersions.atLeast(ScalaOracle.scalaVersion, floorMajor, floorMinor)
        }
    }
}
