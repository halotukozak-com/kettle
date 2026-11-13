package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.ArrowEmittedClasspath
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import org.junit.jupiter.api.Test

/**
 * **What this proves:** real `arrow.core.Option` — the FIRST test in this repository to
 * execute a Scala 3 consumer against a REAL external Kotlin library compiled by Kettle. `Option` is the
 * exemplar of the three Arrow types this suite covers because its subtypes `None` and `Some` are TOP-LEVEL declarations in
 * `Option.kt` (unlike `Either.Left`/`Either.Right` and `Ior.Left`/`Ior.Right`/`Ior.Both`, which are nested),
 * so this class exercises the sealed hierarchy without depending on companion-object-member
 * nested-class work at all — see `ArrowEitherAcceptanceTest`/`ArrowIorAcceptanceTest` for those.
 *
 * Every positive leg constructs, pattern-matches, and EXECUTES on a real JVM against `ArrowEmittedClasspath`'s
 * once-per-JVM compile of the real vendored Arrow source through the real Kettle pipeline — this is
 * runtime-value evidence, not merely typecheck-success (`ExtensionRuntimeRoundTripTest`'s KDoc
 * explains why that distinction matters: `ExtensionAcceptanceTest`/`TopLevelAndObjectAcceptanceTest` only ever
 * asserted typecheck success, which is exactly how the `MODULE$` gap survived CI for four phases).
 *
 * **What this class does NOT prove:** anything about `Either`/`Ior`, higher-order Arrow members (`.map`,
 * `.fold`, `.flatMap`), or `Raise`/context-receiver APIs (explicitly
 * excluded from this class's scope).
 *
 * The consumer-side cases (construct/read, match, variance, execution) live in the `arrowoption-*` folders under
 * `pluginDeriveFixtures/`; the tests here inspect the emitted file list and diagnostics.
 */
class ArrowOptionAcceptanceTest {
    @Test
    fun `what kettle emitted for arrow Option`() {
        val warnings = ArrowEmittedClasspath.warningsMentioning("Option")
        withClue(
            "expected arrow/core/Option.tasty to be emitted; warnings mentioning Option: $warnings; " +
                "files: " + ArrowEmittedClasspath.output.files,
        ) {
            ArrowEmittedClasspath.emittedTasty("Option").shouldBeTrue()
        }
        withClue("expected arrow/core/Some.tasty (Some is TOP-LEVEL in Option.kt); warnings: $warnings") {
            ArrowEmittedClasspath.emittedTasty("Some").shouldBeTrue()
        }
        withClue("expected arrow/core/None.tasty (None is TOP-LEVEL in Option.kt); warnings: $warnings") {
            ArrowEmittedClasspath.emittedTasty("None").shouldBeTrue()
        }
    }
}
