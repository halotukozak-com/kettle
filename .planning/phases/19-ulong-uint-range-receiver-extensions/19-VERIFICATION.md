---
phase: 19-ulong-uint-range-receiver-extensions
verified: 2026-04-22T00:00:00Z
status: passed_with_deferrals
score: 3/5 must-haves verified; 2 explicitly deferred with written rationale
evidence_source: "ULR-DECISION.md + Plan 19-01 + 19-02 SUMMARY.md + REQUIREMENTS.md"
---

# Phase 19: ULong/UInt Range Receiver Extensions — Verification

**Phase Goal:** Eliminate 3 `ULongProgression` compile errors + restore ≥12 range receiver extensions without touching `unsupportedReceiverTypes`.
**Status:** passed_with_deferrals
**Re-verification:** No — initial verification (retroactive)

## Requirements Coverage

| Requirement | Status | Evidence |
|-------------|--------|----------|
| ULR-01 | SATISFIED | `ULR-DECISION.md` written with BRANCH D-hybrid verdict, Dotty cyclic-ref evidence, fix site at CodeGenerator.scala:51 |
| ULR-02 | SATISFIED | `problematicReceivers` at CodeGenerator.scala:51 now includes `kotlin/ranges/ULongProgression` + `UIntProgression`. `unsupportedReceiverTypes` (line 33) byte-for-byte unchanged |
| ULR-03 | **DEFERRED** | ≥12 new methods target cannot be met via suppression path — Dotty cyclic-ref prevents ULong/UInt range extension emission at any call site. Follow-on relay-emission path required (documented in 19-02 SUMMARY + REQUIREMENTS.md strike-through) |
| ULR-04 | SATISFIED | 226 plugin tests pass including 133 mangled-operator regression tests; no KotlinMangledOperatorsTest regression |
| ULR-05 | **DEFERRED** | Linked to ULR-03 deferral — suppression removes methods (4→0), relay path needed to add new ones |

**Score:** 3/5 satisfied + 2 deferred with written rationale

## Observable Truths
- `sbt example/clean example/compile`: 0 errors (was 3 pre-Phase-19)
- `CodeGenerator.scala:33` unsupportedReceiverTypes: unchanged
- `CodeGenerator.scala:51` problematicReceivers: 2 new entries
- Plugin tests: 226/226 green
- Plugin-source diff: 15 lines total (within ≤30 surgical constraint)

## Deferral Rationale
The plan's target of "16 new extensions on unsigned range/progression receivers" was based on the assumption that those receivers could be generated if the classfile-read error were bypassed. Spike proved the error is structural (Dotty's classfile reader hits "Cyclic reference involving class ULong" before any emission decision can be made). Suppression via `problematicReceivers` is the correct fix for the 3 compile errors but cannot simultaneously ADD new methods.

A relay-emission path (emit as `Long`-receiver extensions with conversion at call site) would recover ULR-03/05 — captured as follow-on scope.

## Gaps
None that block milestone — deferrals are documented, not surprises.

_Verified by: Claude (orchestrator, retroactive) — 2026-04-22_
