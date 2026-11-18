package halotukozak.kettle.plugin

import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.plugin.support.ArrowEmittedClasspath
import halotukozak.kettle.plugin.support.ArrowSourceFixture
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

/**
 * **What this test is NOT: evidence that Arrow works with Kettle.** It asserts only that the whole vendored
 * arrow-core module processes without aborting and that every gap Kettle could not represent is accounted
 * for by a categorised, located registry entry — a binary "it compiled" sweep proves nothing about
 * behaviour. Behavioural
 * evidence — real construction, exhaustive matching, and EXECUTION with exact runtime values — lives in
 * `ArrowEitherAcceptanceTest`, `ArrowOptionAcceptanceTest`, `ArrowIorAcceptanceTest` and
 * `ArrowExtensionFunctionAcceptanceTest`. This class's whole job is to turn "what does Kettle not
 * yet support in real Arrow" from a research question into an enforced, ratcheted build artifact.
 */
class ArrowModuleCompileSmokeTest {
    @Test
    fun `the whole vendored arrow module compiles and kettle does not abort`() {
        // ArrowEmittedClasspath.output resolving at all proves non-abort: KettleEmittedClasspath.finish's own
        // `check(result.success)` / `check(attribution.total > 0)` guards would have thrown otherwise, and
        // ArrowEmittedClasspath's KDoc is explicit that such a throw means the vendored fixture or the
        // pipeline regressed, never something an assertion here should paper over.
        val out = ArrowEmittedClasspath.output
        val vendoredKotlinFileCount = ArrowSourceFixture
            .sources()
            .size
        val emittedClassFileCount = out.files.count { it.endsWith(".class") }
        withClue(
            "expected kotlinc's own .class output to exceed the vendored .kt " +
                "file count -- Kettle's own architectural promise is that nothing " +
                "it does can or should alter kotlinc's .class output, so a healthy compile emits at least " +
                "one .class per source file plus every synthetic class (companions, module facades, ...)",
        ) {
            emittedClassFileCount shouldBeGreaterThan vendoredKotlinFileCount
        }
    }

    @Test
    fun `every kettle warning is a categorised, located registry entry`() {
        val out = ArrowEmittedClasspath.output
        val knownLabels = UnsupportedConstruct.entries.map { it.label }
        out.kettleWarnings.forAll { warning ->
            warning shouldContain "[at "
            warning shouldContain Regex("\\[[^\\]]+]$")
            withClue("a free-text warning that escaped the registry must fail here") {
                knownLabels.shouldExist { "[$it]" in warning }
            }
        }
    }

    @Test
    fun `no kettle-backing sidecar survived into the output`() {
        val out = ArrowEmittedClasspath.output
        val leakedSidecars = out.files.filter { it.endsWith(".kettle-backing") }
        withClue(
            "expected zero leaked .kettle-backing sidecars (RuntimeBackingPass's own " +
                "`finally { Files.deleteIfExists(sidecar) }` promise) -- at real-library scale, with many " +
                "sidecars, a leak here would ship inside a jar",
        ) {
            leakedSidecars.shouldBeEmpty()
        }
    }

    /**
     * The mechanism "excluding Raise" rests on: `arrow.core.raise` MUST be compiled by kotlinc
     * (`Either.kt` imports `arrow.core.raise.Raise`/`either`/`fold` directly, so excluding
     * the package at the source-selection level was never possible), and is excluded only at the
     * TASTY-EMISSION layer. `ArrowSourceFixture.raiseSources()`/`nonRaiseSources()` document exactly this
     * split ("used only for assertions about what SHOULD emit TASTY").
     */
    @Test
    fun `arrow raise source is compiled by kotlinc but accounted for in the tasty output`() {
        val out = ArrowEmittedClasspath.output
        val raiseClassFiles = out.files.filter { it.startsWith("arrow/core/raise/") && it.endsWith(".class") }
        withClue(
            "expected kotlinc to compile arrow.core.raise (Either.kt imports Raise/either/fold directly, " +
                "08-01's finding) -- found no arrow/core/raise/*.class; files: ${out.files}",
        ) {
            raiseClassFiles.shouldNotBeEmpty()
        }
        // MEASURED (real run, not a hand-built expectation): the raise package is NOT wholesale absent from
        // TASTY. Some of its declarations have no function-typed member of their own -- the bare `Raise`
        // interface itself, and several $package facades whose non-function-typed members survive -- and
        // ARE representable, so their .tasty genuinely exists (arrow/core/raise/Raise.tasty among them).
        // What "excluding Raise" actually rests on is narrower than "no raise .tasty at all": it
        // is that every raise-DSL member whose signature carries a Raise-context function-typed parameter
        // (the actual mechanism a caller invokes the DSL through, e.g. `SingletonRaise.recover`,
        // `ResultRaise.invoke`) is refused via the registry -- proven below by a real, located warning
        // naming one -- rather than pickled as broken TASTY.
        val raiseTastyFiles = out.files.filter { it.startsWith("arrow/core/raise/") && it.endsWith(".tasty") }
        withClue(
            "expected SOME arrow/core/raise/*.tasty (plain, function-type-free raise declarations, e.g. the " +
                "bare Raise interface, are representable); files: ${out.files}",
        ) {
            raiseTastyFiles.shouldNotBeEmpty()
        }
        val raiseWarnings = out.kettleWarnings.filter { ".raise." in it || "/raise/" in it }
        withClue(
            "expected at least one located, categorised warning naming an arrow.core.raise declaration " +
                "Kettle refused -- the actual mechanism the 'excluding Raise' behaviour rests on; found none. " +
                "warnings were: ${out.kettleWarnings}",
        ) {
            raiseWarnings.shouldNotBeEmpty()
        }
    }

    /**
     * The RATCHET: emitted-TASTY count may only rise, unsupported count may only fall, relative to a
     * committed baseline -- so a future regression that silently drops Arrow coverage fails CI instead of
     * going unnoticed. Never asserts equality: an improvement must not fail the build.
     *
     * Also sanity-checks the baseline file itself: every category counted in its per-construct table is a
     * REAL [UnsupportedConstruct] label, and the table's total matches [ArrowCoverageBaseline.unsupportedCount]
     * -- so the committed baseline cannot silently drift out of sync with the registry it documents.
     */
    @Test
    fun `arrow coverage does not regress`() {
        val out = ArrowEmittedClasspath.output
        val baseline = ArrowCoverageBaseline.load()
        withClue(
            "the baseline was measured for another Arrow pin; re-measure it and update its 'pin:' line together " +
                "with kettleArrowPin in gradle.properties",
        ) {
            baseline.pin shouldEqual ArrowSourceFixture.arrowPin
        }
        val emittedTastyCount = out.files.count { it.endsWith(".tasty") }
        withClue(
            "emitted-TASTY count REGRESSED below the baseline. If this drop is intended (e.g. a stricter, " +
                "more correct refusal), update ARROW-COVERAGE-BASELINE.md deliberately. Otherwise investigate " +
                "the regression -- Arrow declarations that used to emit usable TASTY silently stopped.",
        ) {
            emittedTastyCount shouldBeGreaterThanOrEqualTo baseline.emittedTastyCount
        }
        withClue(
            "unsupported-construct warning count REGRESSED (rose) above the baseline. If this rise is intended " +
                "(e.g. a newly-added, correctly diagnosing refusal), update ARROW-COVERAGE-BASELINE.md " +
                "deliberately. Otherwise investigate -- Kettle started refusing more of real Arrow than before.",
        ) {
            out.kettleWarnings.size shouldBeLessThanOrEqualTo baseline.unsupportedCount
        }

        val knownLabels = UnsupportedConstruct.entries.map { it.label }.toSet()
        knownLabels shouldContainAll baseline.perConstructCounts.keys
        baseline.perConstructCounts.values.sum() shouldEqual baseline.unsupportedCount
    }
}

/**
 * Parses `src/test/resources/arrow-baseline/ARROW-COVERAGE-BASELINE.md`'s pin line, its two machine-readable
 * numbers and its per-construct table. Test-only: this is measurement plumbing for [ArrowModuleCompileSmokeTest], not
 * production code.
 */
private class ArrowCoverageBaseline(
    val pin: String,
    val emittedTastyCount: Int,
    val unsupportedCount: Int,
    val perConstructCounts: Map<String, Int>,
) {
    companion {
        fun load(): ArrowCoverageBaseline {
            val text = withClue(
                "src/test/resources/arrow-baseline/ARROW-COVERAGE-BASELINE.md was not found on the test classpath",
            ) {
                ArrowModuleCompileSmokeTest::class.java
                    .getResourceAsStream("/arrow-baseline/ARROW-COVERAGE-BASELINE.md")
                    .shouldNotBeNull()
            }
                .bufferedReader()
                .readText()

            val pin = withClue("ARROW-COVERAGE-BASELINE.md is missing 'pin: <tag>:<commit>'") {
                Regex("^pin:\\s*(\\S+)", RegexOption.MULTILINE).find(text).shouldNotBeNull()
            }.groupValues[1]

            val emittedTastyCount = withClue("ARROW-COVERAGE-BASELINE.md is missing 'emittedTastyCount: <N>'") {
                Regex("emittedTastyCount:\\s*(\\d+)").find(text).shouldNotBeNull()
            }.groupValues[1].toInt()

            val unsupportedCount = withClue("ARROW-COVERAGE-BASELINE.md is missing 'unsupportedCount: <M>'") {
                Regex("unsupportedCount:\\s*(\\d+)").find(text).shouldNotBeNull()
            }.groupValues[1].toInt()

            val perConstructCounts = Regex("^\\|\\s*([^|]+?)\\s*\\|\\s*(\\d+)\\s*\\|$", RegexOption.MULTILINE)
                .findAll(text)
                .map { it.groupValues[1].trim() to it.groupValues[2].trim().toInt() }
                .filter { [label, _] -> label != "UnsupportedConstruct" && !label.startsWith("---") }
                .toMap()

            return ArrowCoverageBaseline(pin, emittedTastyCount, unsupportedCount, perConstructCounts)
        }
    }
}
