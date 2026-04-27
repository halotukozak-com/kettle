---
phase: 23-ulr-relay-emission
verified: 2026-04-27T00:00:00Z
status: passed
score: 6/6 must-haves verified
evidence_source: "ULR-RELAY-DECISION.md + 23-01 + 23-02 SUMMARY.md + REQUIREMENTS.md"
---

# Phase 23: ULR Relay Emission — Verification

**Phase Goal:** Implement relay path so ULong/UInt range/progression methods reachable despite Dotty cyclic-ref blocker. Closes v2.2 ULR-03/05.
**Status:** passed (retroactive)

## Requirements Coverage

| Req | Status | Evidence |
|-----|--------|----------|
| ULR-RELAY-01 | SATISFIED | `ULR-RELAY-DECISION.md` written; BRANCH = chose-hand-written (Option A type-alias relay); Section 6 lists 20-method JVM name table |
| ULR-RELAY-02 | SATISFIED | Implementation in `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala`. Plugin source diff: 0 lines. unsupportedReceiverTypes byte-for-byte unchanged. problematicReceivers byte-for-byte unchanged. |
| ULR-RELAY-03 | SATISFIED | 26 extension method definitions across 4 receiver types (ULongProgression, UIntProgression, ULongRange, UIntRange) — exceeds ≥12 target |
| ULR-RELAY-04 | SATISFIED | KotlinMangledOperatorsTest 32-test family + Phase 14 cross-type operator tests still 100% green; plugin 261/261 |
| ULR-RELAY-05 | SATISFIED | `sbt example/clean example/compile` exits 0 |
| ULR-RELAY-06 | SATISFIED | `ULongRangeRelayTest` (147 tests) passes — exercises end-to-end call sites including reflection-based static method dispatch |

**Score:** 6/6

## Observable Truths
- New file present (grep-verified)
- Plugin source diff confirmed 0 lines (`git diff` empty for plugin/src/main/)
- runtime 147 + plugin 261 + example 578 = 986 tests green
- Auto-fixes documented in 23-02 SUMMARY: rawStart/rawEndInclusive renames to avoid ClosedRange<ULong> shadowing; setAccessible(true) for JDK 21 IllegalAccessException; package-level type alias import scope

## Closes v2.2 deferrals
ULR-03 + ULR-05 (Phase 19 deferred — relay-emission path) now CLOSED in v2.3 via Option A hand-written runtime relay.

## Gaps
None.

_Verified by: Claude (orchestrator, retroactive) — 2026-04-27_
