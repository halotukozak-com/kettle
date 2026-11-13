---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 01
subsystem: testing
tags: [kotest, junit, census, measurement]
requires: []
provides:
  - per-file JUnit census at HEAD e37ead50
  - drift verdict for the frozen batch lists
  - measured Kotest 6.2.6 behaviour (overrides 150-RULES.md where noted)
affects: [150-02, 150-21, 150-22]
key-files:
  created:
    - 150-census.tsv
    - 150-DRIFT.md
    - 150-helpers.md
    - 150-dotted.txt
    - 150-MEASUREMENTS.md
metrics:
  completed: 2026-11-11
---

# Phase 150 Plan 01: Census, drift check and Kotest measurements Summary

Measured census (2872 JUnit calls in 269 files, unchanged from planning), a clean drift check (one expected UNLISTED line,
QualifiedNameTest.kt), a helper catalogue, the dotted-infix list (18 real + 9 kept, as planned) and Kotest 6.2.6
measurements, one of which overturns the numeric-type premise in 150-RULES section 7. No source file changed.

## What was done

- Census at HEAD e37ead50: 269 files, 2872 calls, per-kind and per-module numbers identical to planning time.
- `check-lists.py`: no MISSING, no CHANGED; one UNLISTED: kettle-util QualifiedNameTest.kt (4 assertEquals), now clean.
  Proposal: plan 150-21 takes it. `batch-lists.tsv` was not edited.
- Helper catalogue (150-helpers.md), delta-assertion count 0.
- Dotted finder: 27 lines = 18 real + 9 kept (8 in compiled-as-input Scala strings, 1 in a comment).
- Kotest measurements via a throwaway scratch test in a detached worktree (deleted before commit).

## Measurements that override or amend 150-RULES.md

1. Numeric: `shouldBe` is lenient across Int/Long/Short/Byte/Float/Double and `Long shouldBe 1` passes; `shouldNotBe` across numeric
   types fails (not vacuous). RULES section 7 premise is wrong; ledger priorities change (see MEASUREMENTS item 5).
2. `List`/`Set`/`Array` cross comparisons pass under `shouldBe` (weaker than JUnit); `NonEmptyString shouldNotBe String` is vacuous.
3. Map needs `io.kotest.matchers.maps.shouldHaveSize/shouldBeEmpty`; Sequence has no such matcher (`.toList()` first).
4. `shouldThrow` "nothing thrown" text is "no exception was thrown" (helper's pinned text is "nothing was thrown"): plan 150-21 must
   adapt AssertThrowsTest or keep the helper message; also needs Kotest on kettle-util testFixtures because the helper is inline.
5. All tried matchers compile infix, including `shouldBeInstanceOf KClass`; `shouldBe [..]` collection literal compiles.

## Census caveat

AssertThrowsTest's 8 `assertThrows` are the repo helper, counted by `census.py` (file imports `assertSame`); real JUnit count 2.
Plan 21 list unchanged.

## Deviations from Plan

None. Gradle ran only in a detached worktree under the scratchpad (`--no-daemon`).

## Unverified

- IDE inspections; behaviour in modules other than kettle-mapper (the same Kotest jar and flags apply, collection-literal result is
  per-module).
- Failure-message text of float/delta forms (no sites).
