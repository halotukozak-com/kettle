package dev.kettle.plugin

import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.plugin.support.ArrowEmittedClasspath
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * **What this test is NOT: evidence that Arrow works with Kettle.** It asserts only that the whole vendored
 * arrow-core module processes without aborting and that every gap Kettle could not represent is accounted
 * for by a categorised, located registry entry — a binary "it compiled" sweep proves nothing about
 * behaviour (08-RESEARCH.md Anti-Pattern 1, `.planning/research/PITFALLS.md` Pitfall 10). Behavioural
 * evidence — real construction, exhaustive matching, and EXECUTION with exact runtime values — lives in
 * `ArrowEitherAcceptanceTest`, `ArrowOptionAcceptanceTest`, `ArrowIorAcceptanceTest` (08-08) and
 * `ArrowExtensionFunctionAcceptanceTest` (08-09). This class's whole job is to turn "what does Kettle not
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
        val vendoredKotlinFileCount = dev.kettle.plugin.support.ArrowSourceFixture.sources().size
        val emittedClassFileCount = out.files.count { it.endsWith(".class") }
        assertTrue(
            emittedClassFileCount > vendoredKotlinFileCount,
            "expected kotlinc's own .class output ($emittedClassFileCount files) to exceed the vendored .kt " +
                "file count ($vendoredKotlinFileCount) -- Kettle's own architectural promise is that nothing " +
                "it does can or should alter kotlinc's .class output, so a healthy compile emits at least " +
                "one .class per source file plus every synthetic class (companions, module facades, ...)",
        )
    }

    @Test
    fun `every kettle warning is a categorised, located registry entry`() {
        val out = ArrowEmittedClasspath.output
        val knownLabels = UnsupportedConstruct.entries.map { it.label }
        for (warning in out.kettleWarnings) {
            assertTrue(
                warning.contains("[at "),
                "expected every warning to carry a real source location (\"[at <file>:<line>]\"); " +
                    "warning was: $warning",
            )
            assertTrue(
                Regex("; tracked as [^\\]]+]$").containsMatchIn(warning),
                "expected every warning to end with '; tracked as <requirement>]'; warning was: $warning",
            )
            val matchedLabel = knownLabels.any { warning.contains("[$it; tracked as") }
            assertTrue(
                matchedLabel,
                "expected the warning's construct label to be one of $knownLabels; warning was: $warning " +
                    "-- a free-text warning that escaped the registry must fail here",
            )
        }
    }

    @Test
    fun `no kettle-backing sidecar survived into the output`() {
        val out = ArrowEmittedClasspath.output
        val leakedSidecars = out.files.filter { it.endsWith(".kettle-backing") }
        assertTrue(
            leakedSidecars.isEmpty(),
            "expected zero leaked .kettle-backing sidecars (RuntimeBackingPass's own " +
                "`finally { Files.deleteIfExists(sidecar) }` promise) -- at real-library scale, with many " +
                "sidecars, a leak here would ship inside a jar; leaked files: $leakedSidecars",
        )
    }

    /**
     * The mechanism ARROW-02's "excluding Raise" rests on: `arrow.core.raise` MUST be compiled by kotlinc
     * (08-01's finding — `Either.kt` imports `arrow.core.raise.Raise`/`either`/`fold` directly, so excluding
     * the package at the source-selection level was never possible), and is excluded only at the
     * TASTY-EMISSION layer. `ArrowSourceFixture.raiseSources()`/`nonRaiseSources()` document exactly this
     * split ("used only for assertions about what SHOULD emit TASTY").
     */
    @Test
    fun `arrow raise source is compiled by kotlinc but accounted for in the tasty output`() {
        val out = ArrowEmittedClasspath.output
        val raiseClassFiles = out.files.filter { it.startsWith("arrow/core/raise/") && it.endsWith(".class") }
        assertTrue(
            raiseClassFiles.isNotEmpty(),
            "expected kotlinc to compile arrow.core.raise (Either.kt imports Raise/either/fold directly, " +
                "08-01's finding) -- found no arrow/core/raise/*.class; files: ${out.files}",
        )
        // MEASURED (real run, not a hand-built expectation): the raise package is NOT wholesale absent from
        // TASTY. Some of its declarations have no function-typed member of their own -- the bare `Raise`
        // interface itself, and several $package facades whose non-function-typed members survive -- and
        // ARE representable, so their .tasty genuinely exists (arrow/core/raise/Raise.tasty among them).
        // What ARROW-02's "excluding Raise" actually rests on is narrower than "no raise .tasty at all": it
        // is that every raise-DSL member whose signature carries a Raise-context function-typed parameter
        // (the actual mechanism a caller invokes the DSL through, e.g. `SingletonRaise.recover`,
        // `ResultRaise.invoke`) is refused via the registry -- proven below by a real, located warning
        // naming one -- rather than pickled as broken TASTY.
        val raiseTastyFiles = out.files.filter { it.startsWith("arrow/core/raise/") && it.endsWith(".tasty") }
        assertTrue(
            raiseTastyFiles.isNotEmpty(),
            "expected SOME arrow/core/raise/*.tasty (plain, function-type-free raise declarations, e.g. the " +
                "bare Raise interface, are representable); files: ${out.files}",
        )
        val raiseWarnings = out.kettleWarnings.filter { it.contains(".raise.") || it.contains("/raise/") }
        assertTrue(
            raiseWarnings.isNotEmpty(),
            "expected at least one located, categorised warning naming an arrow.core.raise declaration " +
                "Kettle refused -- the actual mechanism ARROW-02's 'excluding Raise' rests on; found none. " +
                "warnings were: ${out.kettleWarnings}",
        )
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
        val emittedTastyCount = out.files.count { it.endsWith(".tasty") }
        assertTrue(
            emittedTastyCount >= baseline.emittedTastyCount,
            "emitted-TASTY count REGRESSED: baseline was ${baseline.emittedTastyCount}, now " +
                "$emittedTastyCount. If this drop is intended (e.g. a stricter, more correct refusal), " +
                "update ARROW-COVERAGE-BASELINE.md deliberately. Otherwise investigate the regression -- " +
                "Arrow declarations that used to emit usable TASTY silently stopped.",
        )
        assertTrue(
            out.kettleWarnings.size <= baseline.unsupportedCount,
            "unsupported-construct warning count REGRESSED (rose): baseline was ${baseline.unsupportedCount}, " +
                "now ${out.kettleWarnings.size}. If this rise is intended (e.g. a newly-added, correctly " +
                "diagnosing refusal), update ARROW-COVERAGE-BASELINE.md deliberately. Otherwise investigate " +
                "-- Kettle started refusing more of real Arrow than before.",
        )

        val knownLabels = UnsupportedConstruct.entries.map { it.label }.toSet()
        for (label in baseline.perConstructCounts.keys) {
            assertTrue(label in knownLabels, "baseline names unknown construct label '$label'; known: $knownLabels")
        }
        assertEquals(
            baseline.unsupportedCount,
            baseline.perConstructCounts.values.sum(),
            "baseline's per-construct table (sum=${baseline.perConstructCounts.values.sum()}) does not add " +
                "up to its own committed unsupportedCount (${baseline.unsupportedCount})",
        )
    }
}

/**
 * Parses `src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md`'s two machine-readable numbers plus its
 * per-construct table. Test-only: this is measurement plumbing for [ArrowModuleCompileSmokeTest], not
 * production code.
 */
private data class ArrowCoverageBaseline(
    val emittedTastyCount: Int,
    val unsupportedCount: Int,
    val perConstructCounts: Map<String, Int>,
) {
    companion object {
        fun load(): ArrowCoverageBaseline {
            val text =
                requireNotNull(
                    ArrowModuleCompileSmokeTest::class.java.getResourceAsStream("/arrow/ARROW-COVERAGE-BASELINE.md"),
                ) { "src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md was not found on the test classpath" }
                    .bufferedReader()
                    .readText()

            val emittedTastyCount =
                requireNotNull(Regex("emittedTastyCount:\\s*(\\d+)").find(text)) {
                    "ARROW-COVERAGE-BASELINE.md is missing 'emittedTastyCount: <N>'"
                }.groupValues[1].toInt()

            val unsupportedCount =
                requireNotNull(Regex("unsupportedCount:\\s*(\\d+)").find(text)) {
                    "ARROW-COVERAGE-BASELINE.md is missing 'unsupportedCount: <M>'"
                }.groupValues[1].toInt()

            val perConstructCounts =
                Regex("^\\|\\s*([^|]+?)\\s*\\|\\s*(\\d+)\\s*\\|$", RegexOption.MULTILINE)
                    .findAll(text)
                    .map { it.groupValues[1].trim() to it.groupValues[2].trim().toInt() }
                    .filter { (label, _) -> label != "UnsupportedConstruct" && !label.startsWith("---") }
                    .toMap()

            return ArrowCoverageBaseline(emittedTastyCount, unsupportedCount, perConstructCounts)
        }
    }
}
