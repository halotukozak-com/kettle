package dev.kettle.plugin

import dev.kettle.plugin.support.ArrowEmittedClasspath
import org.junit.jupiter.api.Assertions.assertTrue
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
 * once-per-JVM compile of the real vendored Arrow source (08-01) through the real Kettle pipeline — this is
 * runtime-value evidence, not merely typecheck-success (08-05's KDoc on `ExtensionRuntimeRoundTripTest`
 * explains why that distinction matters: `ExtensionAcceptanceTest`/`TopLevelAndObjectAcceptanceTest` only ever
 * asserted typecheck success, which is exactly how the `MODULE$` gap survived CI for four phases).
 *
 * **What this class does NOT prove:** anything about `Either`/`Ior`, higher-order Arrow members (`.map`,
 * `.fold`, `.flatMap` — 08-09's own reachability survey), or `Raise`/context-receiver APIs (explicitly
 * excluded from this class's scope).
 *
 * The consumer-side cases (construct/read, match, variance, execution) live in the `arrowoption-*` folders under
 * `pluginDeriveFixtures/`; the tests here inspect the emitted file list and diagnostics.
 */
class ArrowOptionAcceptanceTest {
    @Test
    fun `what kettle emitted for arrow Option`() {
        val warnings = ArrowEmittedClasspath.warningsMentioning("Option")
        assertTrue(
            ArrowEmittedClasspath.emittedTasty("Option"),
            "expected arrow/core/Option.tasty to be emitted; warnings mentioning Option: $warnings; " +
                "files: " + ArrowEmittedClasspath.output.files,
        )
        assertTrue(
            ArrowEmittedClasspath.emittedTasty("Some"),
            "expected arrow/core/Some.tasty (Some is TOP-LEVEL in Option.kt); warnings: $warnings",
        )
        assertTrue(
            ArrowEmittedClasspath.emittedTasty("None"),
            "expected arrow/core/None.tasty (None is TOP-LEVEL in Option.kt); warnings: $warnings",
        )
    }
}
