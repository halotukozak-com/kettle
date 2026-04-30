---
phase: 32-inline-body-decomp-expansion
plan: "03"
subsystem: plugin/test + example/test (threshold ratchet + runtime test coverage)
tags: [inline-body, decomp, threshold-ratchet, runtime-tests, munit, skip-reduction]
requirements-completed: [DECOMP-06]

requires:
  - phase: 32-inline-body-decomp-expansion
    plan: "01"
    provides: "inputStream + elementAt generation via InlineDecompiler Constructor/Delegation patterns"
  - phase: 32-inline-body-decomp-expansion
    plan: "02"
    provides: "sumOf BigDecimal + BigInteger generation via verifiedHandTemplate + isSumOfHandTemplate"

provides:
  - "PostPhaseAvoidableThreshold ratcheted 22 → 17 (Phase 32 5-case drop verified)"
  - "GATE-01a threshold <= 22 → <= 17 (aligned with SkipReductionTest)"
  - "GATE-01b MissingFacadeMethod tolerance <= 17 → <= 12 (post-Phase-32 floor 10 + 2 tolerance)"
  - "FAC-04 threshold < 18 → < 13 (floor 10 + 2 tolerance + 1 safety margin)"
  - "SkipReason.MissingFacadeMethod comment updated — post-Phase-32 floor 2 (zip/zipWithNext only)"
  - "KotlinInlineBodyDecompTest: 30 munit runtime tests for DECOMP-01..05 (Phase 32 generated extensions)"
  - "DECOMP-06 closed: skip count drop verification + final runtime test coverage complete"

affects: [33-function2-bridge, future-threshold-updates]

tech-stack:
  added: []
  patterns:
    - "Atomic 4-file threshold ratchet (close-out triplet + comment update + new runtime test file): mirrors Phase 31-03 close-out pattern. Pre-conditions: Plans 32-01 + 32-02 must reduce avoidable skip count by exactly the expected amount (5 cases) before threshold tightening — verified by running gate tests at OLD threshold first, then updating, then re-running."
    - "Multi-package import for generated extensions: inputStream lives in kotlin.io._ktInterop, elementAt/sumOf in kotlin.text._ktInterop — test file imports both packages explicitly."

key-files:
  created:
    - example/src/test/scala/KotlinInlineBodyDecompTest.scala
  modified:
    - plugin/src/test/scala/kotlininterop/SkipReductionTest.scala
    - plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala
    - plugin/src/main/scala/kotlininterop/SkipReason.scala

key-decisions:
  - "Import kotlin.io._ktInterop.* + kotlin.text._ktInterop.{elementAt, sumOf} explicitly in runtime test file — inputStream lives in a different package than elementAt/sumOf; wildcard import kotlin._ktInterop.* alone is insufficient."
  - "Use assert(expr == value) rather than assertEquals(obtained, expected) for Int/Char comparisons from InputStream.read() in example tests — avoids Scala 3 overload ambiguity between 2-arg and 3-arg assertEquals signatures."
  - "Commit Task 2 threshold changes before running runtime/test — ULongRangeRelayTest asserts git diff HEAD is empty for plugin/src/main; uncommitted SkipReason.scala changes cause spurious failure."

patterns-established:
  - "Threshold ratchet ordering: commit Task 2 (threshold changes) before running full suite including runtime tests — runtime/ULongRangeRelayTest checks git diff HEAD on plugin/src/main; uncommitted changes cause false failure."

duration: 10min
completed: "2026-04-29"
---

# Phase 32 Plan 03: Threshold Ratchet + Runtime Test Coverage Summary

**Closes Phase 32 with 30 munit runtime tests for all 5 DECOMP extensions (inputStream/elementAt/sumOf) and a 4-file atomic threshold ratchet: PostPhaseAvoidableThreshold 22→17, GATE-01a 22→17, GATE-01b MissingFacadeMethod 17→12, FAC-04 18→13**

## Performance

- **Duration:** ~10 min
- **Started:** 2026-04-29T18:15:00Z
- **Completed:** 2026-04-29T18:25:00Z
- **Tasks:** 2
- **Files modified:** 5 (1 created, 4 updated)

## Accomplishments

- Created `KotlinInlineBodyDecompTest.scala` with 30 munit cases covering all 5 Phase 32 generated extensions (6 cases inputStream 0-arg, 5 cases inputStream 3-arg, 5 cases elementAt, 6 cases sumOf BigDecimal, 6 cases sumOf BigInteger, 2 cross-cutting integration)
- Ratcheted 4 coupled threshold assertions atomically: SkipReductionTest, MilestoneGateTest GATE-01a, MilestoneGateTest GATE-01b, SkipReportIntegrationTest FAC-04
- Updated SkipReason.MissingFacadeMethod comment to document post-Phase-32 floor of 2 (zip/zipWithNext only — Phase 33 Function2 bridge target)
- All suites green: plugin (346), example (608 = 578 + 30 new), runtime (274)

## Task Commits

1. **Task 1: KotlinInlineBodyDecompTest 30 munit cases** - `718a5f1` (feat)
2. **Task 2: Atomic threshold ratchet** - `037b9f2` (chore)

## Files Created/Modified

- `example/src/test/scala/KotlinInlineBodyDecompTest.scala` - 30 munit runtime tests for DECOMP-01..05
- `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` - PostPhaseAvoidableThreshold 22→17 with Phase 32 derivation comment
- `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` - GATE-01a <= 22→<= 17; GATE-01b MissingFacadeMethod <= 17→<= 12
- `plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala` - FAC-04 < 18→< 13
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` - MissingFacadeMethod comment: post-Phase-32 floor 2 cases

## Decisions Made

- Import both `kotlin.io._ktInterop.*` and `kotlin.text._ktInterop.{elementAt, sumOf}` in the runtime test — `import kotlin._ktInterop.*` alone does not expose IO extensions.
- Use `assert(is.read() == value)` instead of `assertEquals` for Int comparisons from `InputStream.read()` — avoids Scala 3 overload ambiguity in munit's assertEquals signature.
- Commit threshold changes (Task 2) before running `runtime/test` — `ULongRangeRelayTest` asserts `git diff HEAD -- plugin/src/main` is empty; uncommitted SkipReason.scala changes cause spurious failure.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Wrong import scope for inputStream extensions**
- **Found during:** Task 1 (initial compile of KotlinInlineBodyDecompTest)
- **Issue:** Plan template used `import kotlin._ktInterop.*` which does not include `kotlin.io._ktInterop.inputStream`; 50+ compile errors on all `arr.inputStream()` call sites.
- **Fix:** Added `import kotlin.io._ktInterop.*` and `import kotlin.text._ktInterop.{elementAt, sumOf}` to cover all 5 extensions' actual packages.
- **Files modified:** `example/src/test/scala/KotlinInlineBodyDecompTest.scala`
- **Committed in:** 718a5f1 (Task 1 commit)

**2. [Rule 1 - Bug] assertEquals type ambiguity on Int returns from InputStream.read()**
- **Found during:** Task 1 (same compile run as above)
- **Issue:** `assertEquals(is.read(), 42)` triggered Scala 3 overload ambiguity: compiler selected 3-arg form requiring `clue` parameter.
- **Fix:** Replaced all `assertEquals(intExpr, intLiteral)` calls with `assert(intExpr == intLiteral)` throughout the test file.
- **Files modified:** `example/src/test/scala/KotlinInlineBodyDecompTest.scala`
- **Committed in:** 718a5f1 (Task 1 commit)

---

**Total deviations:** 2 auto-fixed (2 × Rule 1 — Bug)
**Impact on plan:** Both fixes were import/syntax corrections with zero scope change. Test coverage and behavior unchanged from plan spec.

## Issues Encountered

- `ULongRangeRelayTest` asserts `git diff HEAD -- plugin/src/main` is empty; this test fails when `SkipReason.scala` has uncommitted changes. Resolved by committing Task 2 before running `runtime/test`. Documented in key-decisions.

## Next Phase Readiness

Phase 32 COMPLETE — all 6 requirements (DECOMP-01..06) closed.

**Handoff to Phase 33 (Function2 bridge generator):**
- MissingFacadeMethod floor is now 2 (zip + zipWithNext on StringsKt___StringsKt only)
- Post-Phase-32 avoidable skip count: ~10 (well under 17 ceiling)
- After Phase 33 closes the last 2 MissingFacadeMethod cases, Phase 34 success gate ratchets to total avoidable == 0

---
*Phase: 32-inline-body-decomp-expansion*
*Completed: 2026-04-29*

## Self-Check: PASSED

| Check | Result |
|-------|--------|
| 32-03-SUMMARY.md exists | FOUND |
| Commit 718a5f1 exists | FOUND |
| Commit 037b9f2 exists | FOUND |
| KotlinInlineBodyDecompTest.scala exists | FOUND |
| PostPhaseAvoidableThreshold = 17 | FOUND |
| GATE-01a <= 17 | FOUND |
| GATE-01b MissingFacadeMethod <= 12 | FOUND |
| FAC-04 < 13 | FOUND |
| example tests 608 (578 + 30 new) | PASSED |
| plugin tests 346 | PASSED |
| runtime tests 274 | PASSED |
