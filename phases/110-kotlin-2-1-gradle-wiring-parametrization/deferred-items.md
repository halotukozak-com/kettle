# Deferred items -- Phase 110 (Kotlin 2.1.x Line + Gradle-Wiring Parametrization)

## Pre-existing failures (measured before the refactor, not fixed in this phase)

Fresh `--rerun` baseline runs of `testKt19` and `testKt20` (plan 110-01, Task 1) both show the same
pre-existing pair of failures in `ResultValueClassRuntimeRoundTripTest`, on an unmodified
`kettle-compiler-plugin/build.gradle.kts`:

- `ResultValueClassRuntimeRoundTripTest # Result receivers execute from a real Scala call(Path)` -- FAILED
- `ResultValueClassRuntimeRoundTripTest # Result receivers derive with zero skips and zero warnings(Path)` -- FAILED

First line of each failure message (identical on both lines):
`java.lang.IllegalStateException: the Kotlin fixture did not compile — fix the fixture, not the assertion:`

Root compile error inside the generated fixture (`OrdinaryResult.kt:10:12 Expecting comma or ')'`, followed by
`Expecting a top level declaration` and `Unresolved reference: tag`) -- a fixture-source defect, not a
derivation or Gradle-wiring defect. `testKt24` has zero failures on the same tree.

This reproduces the stale 2026-10-25 XML counts the plan's own "Baseline facts" section named
(`testKt19` tests=579/2 failures, `testKt20` tests=593/2 failures) -- re-measured fresh here rather than
trusted from the old file. Out of scope for this phase (Gradle-wiring refactor only, no fixture-source
edits); the equivalence bar for this plan is identical pre/post results, not zero failures. Not ledgered in
`kotlin-line-exclusions/kt19.txt` or `kt20.txt` per this plan's own scope guard.
