---
phase: 23-ulr-relay-emission
plan: 01
subsystem: code-generator
tags: [kotlin-stdlib, classfile, scala3, dotty, ulong, uint, relay, investigation, cellar]

# Dependency graph
requires:
  - phase: 19-ulong-uint-range-receiver-extensions
    provides: "BRANCH D-hybrid: problematicReceivers suppresses ULongProgression+UIntProgression; ULR-03/05 deferred"
provides:
  - "ULR-RELAY-DECISION.md: chose-hand-written relay (Option A — type alias receivers + reflection)"
  - "ULR-RELAY-01 closed: architectural decision documented with compile-probe evidence"
  - "20-method JVM name table for Plan 23-02 implementation"
  - "Fix-site pointer: runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala (new file)"
affects:
  - 23-02 (implementation — reads ULR-RELAY-DECISION.md Section 6 for exact method list and file path)
  - requirements.md ULR-RELAY-02..06

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Type-alias relay: type X = kotlin.ranges.ULongProgression compiles cleanly in Dotty (no cyclic-ref), alias-receiver extensions also compile — bypasses Dotty classfile reader cyclic bug"
    - "Compile probe pattern: write minimal .scala probe to runtime/src, run sbt runtime/compile, delete probe — valid feasibility evidence"
    - "Cellar + javap cross-validation: cellar get-external for member list, javap for JVM-level method names including mangled suffixes"

key-files:
  created:
    - ".planning/phases/23-ulr-relay-emission/ULR-RELAY-DECISION.md"
  modified: []

key-decisions:
  - "BRANCH chose-hand-written: type alias to kotlin.ranges.ULongProgression compiles in Scala 3.8.3; extension on alias also compiles; full relay is feasible without any plugin source change"
  - "Option D confirmed INFEASIBLE: ULongProgression not @JvmInline, never enters WrapperGenerator pipeline — Phase 19 evidence reused"
  - "Options B and C rejected as ergonomically inferior to A: B loses extension syntax, C adds opaque boundary with no benefit"
  - "ULR relay will live in runtime/ (not example/src_managed/) — zero generator involvement, visible to all consumers"
  - "40 tractable method slots across 4 types; minimum 12 required; recommended 20 (all 4 receiver types)"

patterns-established:
  - "Type-alias relay pattern: use type alias to bypass Dotty cyclic-ref on regular Kotlin classes whose chain includes @JvmInline types"

requirements-completed: [ULR-RELAY-01]

# Metrics
duration: 22min
completed: 2026-04-27
---

# Phase 23 Plan 01: ULR Relay Investigation Spike Summary

**Type-alias relay on kotlin.ranges.ULongProgression compiles cleanly in Scala 3.8.3 — chose hand-written runtime relay (Option A) with 40 tractable method slots across 4 receiver types**

## Performance

- **Duration:** ~22 min
- **Started:** 2026-04-27T16:00:00Z
- **Completed:** 2026-04-27T16:22:42Z
- **Tasks:** 4
- **Files modified:** 1 (DECISION.md created)

## Accomplishments

- Confirmed Option A feasibility via 3 successive compile probes: type alias to `kotlin.ranges.ULongProgression`, extension on alias, return type as alias — all compile with `sbt runtime/compile` exiting 0.
- Inventoried 40 tractable method slots across ULongProgression (7), UIntProgression (7), ULongRange (11), UIntRange (11) via cellar + javap against kotlin-stdlib:2.0.0.
- Documented all 4 options with evidence-backed verdicts; chose hand-written runtime relay (Option A) as both feasible and ergonomically optimal.
- Produced 20-method JVM name table with exact mangled method names for Plan 23-02 implementation.

## Task Commits

1. **Tasks 1-4 (investigation + decision write)** - `1283b6a` (docs: ULR-RELAY-DECISION.md)

## Files Created/Modified

- `.planning/phases/23-ulr-relay-emission/ULR-RELAY-DECISION.md` — 494-line decision document with compile-probe evidence, method inventory table, prior-art comparison, per-option verdicts, fix-site pointer

## Decisions Made

- Chose Option A (hand-written relay with type alias receivers): type alias `type ULongProgressionRelay = kotlin.ranges.ULongProgression` bypasses Dotty cyclic-ref; alias-based extension blocks compile cleanly.
- Fix-site: new file `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala` (zero plugin diff).
- Options B/C feasible but rejected: B loses extension syntax, C adds opaque ceremony with no benefit.
- Option D: confirmed structurally infeasible (ULongProgression not @JvmInline; confirmed by Phase 19 + WrapperGenerator.scala:398-420 code inspection).

## Deviations from Plan

None — plan executed exactly as written. Probe file created and deleted within Task 3 as specified.

## Issues Encountered

None. The critical unknown (does a type alias to ULongProgression compile?) resolved positively on the first probe attempt.

## Next Phase Readiness

Plan 23-02 has everything it needs:
- Chosen option: hand-written relay in `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala`
- 20-method JVM name table with exact mangled names and reflection strategies
- Zero plugin source changes required
- Test file path: `runtime/src/test/scala/kotlin/interop/ULongRangeRelayTest.scala`
- Acceptance gates: 8 explicit gates in DECISION.md Section 7

---
*Phase: 23-ulr-relay-emission*
*Completed: 2026-04-27*
