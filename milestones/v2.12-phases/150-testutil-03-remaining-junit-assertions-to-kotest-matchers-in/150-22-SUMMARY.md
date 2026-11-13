---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 22
subsystem: testing
tags: [kotest, junit, verification, withClue, closing-plan]
requires:
  - phase: 150
    provides: plans 01 .. 36 landed on master
provides:
  - 150-VERIFICATION.md (closing greps, light-module full parity, withClue baseline, CI hand-off)
  - last JUnit assertion file migrated (QualifiedNameTest)
affects: [TESTUTIL-03 closure after green CI]
key-files:
  created:
    - .planning/phases/150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in/150-VERIFICATION.md
    - .planning/phases/150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in/150-baselines/withclue-final.tsv
  modified:
    - kettle-util/src/test/kotlin/dev/kettle/util/QualifiedNameTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterIrProbeTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionReceiverIrProbeTest.kt
requirements-completed: []
completed: 2026-11-11
---

# Phase 150 Plan 22: Closing verification Summary

The last four JUnit `assertEquals` calls (QualifiedNameTest) are Kotest, the repo-wide greps show no live JUnit assertion call, six
light modules pass a full-module per-testcase comparison against the commit before Phase 150, and 150-VERIFICATION.md records the
withClue baseline (610 calls in 166 files) and the CI hand-off for the four heavy modules.

## What changed

- `QualifiedNameTest.kt`: 4 `assertEquals(expected, a dot b)` became `(a dot b) shouldBe expected` (parenthesised: two named infix
  calls). The main tree was clean at the start, so the file was no longer foreign-dirty and is migrated rather than deferred.
  Scripted with a one-off regex, proven by compile (`e:` 0, `w:` 0) and the scoped parity (4 cases PASS before and after).
- `ContextParameterIrProbeTest.kt` (4) and `ExtensionReceiverIrProbeTest.kt` (1): five `withClue("expected A to precede B")` wrappers
  around `a shouldBeLessThan b` dropped (pure restatement, section 8) together with the unused import. The tail of the
  withClue reconciliation found 12 more survivors in files no kept TSV lists; those are named in the VERIFICATION and kept.
- `150-baselines/withclue-final.tsv` (166 files, TOTAL 610), six `{module}-150-22-full.{before,after}` snapshot pairs and the
  scoped `kettle-util-150-22` pair.
- `150-VERIFICATION.md`.

## Evidence

Worktrees cut from master d3e77dff (after) and PRE f6b3560d (before). Totals tests/failures/errors/skipped:

| Module | PRE | HEAD |
|--------|-----|------|
| kettle-util | 19/0/0/0 | 16/0/0/0 |
| kettle-model | 178/0/0/0 | 229/0/0/0 |
| kettle-mapper | 439/0/0/0 | 453/0/0/0 |
| kettle-metadata-frontend | 152/0/0/0 | 163/0/0/0 |
| kettle-consumer-support | 29/0/0/0 | 40/0/0/0 |
| kettle-consumer | 45/0/0/0 | 45/0/0/0 |

`compare` with all added classes allowed: model, mapper, metadata-frontend, consumer-support exit 0. kettle-util and kettle-consumer
exit 1 only because commit 76fee5bc (non-150: dropped the `assertThrows` helper) removed 5 `AssertThrowsTest` cases and renamed one
consumer case; `DeepRecursiveTest` (+2) and the matcher/Deep test classes are additions by Phase 149 and 150. Compile: `e:` 0 on
both sides in all six; `w:` 66 -> 10 overall (the one new `w:` in kettle-consumer, "Unused return value of 'toInt'", comes from
76fee5bc). Scoped QualifiedNameTest compare exit 0.

## Residual grep

`git grep` for JUnit assertion imports and calls: 0 in live sources; the single hit is the archived uncompiled
`.planning/milestones/v2.0-phases/63-unsigned-arithmetic-semantics/evidence/63-00-Spike.kt`. Details in the VERIFICATION.

## Type ledger

4 `assertEquals` sites checked (QualifiedNameTest), both operands `NonEmptyString`; no mismatched-type site found.

## Non-infix matchers

None added here. Finding for the phase: about 170 dotted single-argument call sites of repo matchers declared without `infix`
(plans 23-33, 36); listed in the VERIFICATION under criterion 3 as a follow-up. This is the one closing criterion that does not
pass as worded (the plan expected only nine source-string hits; the finder prints 220 lines, see the breakdown).

## Matchers used from the catalogue

None.

## Kept sites

12 withClue calls in files no TSV lists (ClassFileEditorTest 4, RuntimeBackingSpecTest 5, Scala3ShapeGroundTruthTest 1,
HostStateMatchers 1, SkewFixtureHygieneTest 1), categories reason/dump/loop, kept. 25 loops outside `150-35-loops-kept.tsv`: 1
vendored resource, 22 arrange/branch/state loops, 2 helper-reference `forEach` in KettleDoctorCrossToolTest that are still
convertible (named in the VERIFICATION).

## Deferred: foreign-dirty

None (main tree clean at start).

## Deviations

- [Rule 2 - closing criterion] The plan expected the dotted-infix finder to print nine lines; it prints 220. Explained and
  classified in the VERIFICATION instead of changing about 170 call sites across heavy modules that cannot be compiled locally.
- Dropped 5 restating `withClue` messages in two kettle-compiler-plugin files (the plan allows pruning files that escaped the pass).
- Class-scoped run for QualifiedNameTest was cut from the full kettle-util run (same JUnit XML, same `compare`) instead of a
  separate `scope-tests.py` run.

## Unverified

Heavy modules (tasty-emitter, compiler-plugin, testkit, gradle-plugin) were not compiled or tested: Maven Central returned HTTP 429
for `scala-library-3.8.4.pom` and offline mode has no cache, so even `:kettle-compiler-plugin:compileTestKotlin` could not run.
The 5-clue removal in kettle-compiler-plugin is therefore compile-unverified (trivial unwrap). Not run: IDE inspections, failure
render of the matcher texts, CI. CI hand-off command in the VERIFICATION; known baseline failure `SbtPluginArrowValidationTest`.

## Self-Check: PASSED

VERIFICATION, SUMMARY and baseline files exist in the after worktree before the commit.
