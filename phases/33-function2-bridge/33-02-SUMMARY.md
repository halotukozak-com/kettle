---
phase: 33
plan: 33-02
status: complete
completed: 2026-04-29
requirements: [FUNC2-04]
---

# Plan 33-02 — Threshold Ratchet + isAvoidable Flip + Function3+ Deferral + Hardcoded Test Updates

## What Shipped

Atomic close-out for Phase 33:

1. **`SkipReductionTest.PostPhaseAvoidableThreshold`** — `17` → `15` (post-Phase-33 floor; 5 tolerance over 10 = 15)
2. **`MilestoneGateTest.GATE-01a`** total avoidable threshold — `<= 17` → `<= 15`
3. **`MilestoneGateTest.GATE-01b`** MissingFacadeMethod-specific — `<= 12` → `<= 10`
4. **`SkipReason.MissingFacadeMethod.isAvoidable`** flipped `true` → `false` (production-scope cases all closed: zip/zipWithNext via Function2 bridge in Phase 33; inputStream/elementAt/sumOf via InlineDecompiler in Phase 32)
5. **PROJECT.md Out-of-Scope** added Function3+ Kotlin lambda bridges entry — bridge infrastructure latent (`CodeGenerator.scala:902` supports arity ≤ 22); deferred to v3 per FUNCN-01

## Hardcoded Test Updates (Auto-Fixes — Rule 1)

Three test files had hardcoded assertions on `MissingFacadeMethod.isAvoidable == true` that needed updating to match the Phase 33 reclassification:

- `SkipReportTest.scala` — moved `MissingFacadeMethod` from avoidable list to inherent list with Phase 33 rationale comment
- `SkipReportTest.scala` `formatSkipReport counts MissingFacadeMethod under AVOIDABLE section` — renamed/updated to assert INHERENT placement post-Phase-33
- `SkipReasonReductionTest.scala` `MissingFacadeMethod.isAvoidable is true` — renamed/updated to assert `!isAvoidable` with Phase 33 rationale
- `SkipReportIntegrationTest.scala` — relaxed AVOIDABLE SKIPS section assertion (may be absent when 0 avoidable entries; INHERENT remains required)

## Test Results

- Plugin: 347/347 ✓
- Runtime: 274/274 ✓
- Example: 608/608 ✓
- Total: 1229 tests, 0 failures

## Commits

- `ca6714c` feat(33-02): threshold ratchet 17→15, isAvoidable flip, Function3+ out-of-scope
- `51cd101` fix(33-02): enable zip/zipWithNext transform variant generation in real pipeline
- (followup) hardcoded test assertions updated to reflect MissingFacadeMethod reclassification

## Notes

The `51cd101` follow-up commit fixed a pipeline-side issue with zip/zipWithNext transform variant generation that surfaced after the Plan 33-02 changes. PROJECT.md was updated by user to add the Function3+ Out-of-Scope entry directly; commit `ca6714c` captured the test/code threshold ratchet.
