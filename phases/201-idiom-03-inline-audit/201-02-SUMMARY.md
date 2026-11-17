---
phase: 201-idiom-03-inline-audit
plan: 02
subsystem: audit
tags: [inline, bytecode-size, allocation]
requirements: [IDIOM-03]
key-files:
  modified:
    - kettle-util/src/main/kotlin/halotukozak/kettle/util/IO.kt
metrics:
  completed: 2026-11-17
---

# Phase 201 Plan 02: Apply inline verdicts Summary

One change applied (`IO.capture` loses `inline`); every other audit candidate was measured and kept as is. PR #155 (`idiom/201-02-inline`, branched from origin/main 8fff3c7a0), commit f5d762b34.

## Applied

- `IO.capture` (kettle-util): `inline` removed, `Capture` helper made private (`@PublishedApi internal` was only there for the inline body). Number: compiled `ConsumerMainTest*.class` 25302 B (7 files) before, 20492 B (5 files) after (-4810 B; each inlined site emitted a `$$inlined$capture$1` class). Non-inline body is 50 B (was 59 B inline). `:kettle-consumer:test --tests '*ConsumerMainTest*'` BUILD SUCCESSFUL, 5 tests, 0 failures. P1: `javap -public -s` of `IO$Companion` identical before/after; the only listing difference is `IO$Companion$Capture`, no longer public (no reference outside IO.kt).

## Measured and kept (verdict change: keep, with reason)

- `NonEmptyList.map`: zero call sites in all `kettle-*/src` (main and test) and no importer of `halotukozak.kettle.util.map` anywhere, so removing `inline` changes no measurable number. Kept inline.
- `isCheck`, `cast`, `filterVerified`, `resolveBacked` (the four add-candidates): applied together in a scratch build, whole-derivation allocation harness, frozen input jar, two JVM runs each (N=15, warm-up 5): baseline medians 19,613,160 / 19,920,600 B, with adds 19,608,424 / 19,922,408 B. Deltas -4.7 KB and +1.8 KB, far inside the spread (~0.3-0.45 MB). Reverted, not committed. `resolveBacked` additionally needs `crossinline` for the `Sequence.mapNotNull` lambda, and that lambda is still allocated, so inlining cannot save the object by construction.

## Allocation

Original 201-01 baseline 20,324,184 B (input jar built from older main). The input jar changed with the IO edit (the private class), so the comparison above uses a frozen input jar. Final state of the branch: median 19,457,056 B (single run); the run-to-run variation between JVM launches (19.61 vs 19.92 MB on identical code) is larger than any candidate delta. No claim of an allocation win; "not worse than baseline" holds only within that noise.

## Deviations

- Harness input drift (above): re-baselined on a frozen jar.
- CI skips draft pull requests (`ci.yml` `draft != true`), so the PR was marked ready for review to get a run. Not merged, no comments posted.
- Tests-first not applicable: removing `inline` has no failing-first test; the proof is the byte counts and the existing test.
- Plan verify command `ktlintCheck` run as root task (`./gradlew ktlintCheck`: BUILD SUCCESSFUL); `:kettle-util:compileTestKotlin` BUILD SUCCESSFUL.

## Not verified

P2 across all modules and P3 fixtures rely on CI of PR #155. Test call sites of non-IO functions unmeasured.
