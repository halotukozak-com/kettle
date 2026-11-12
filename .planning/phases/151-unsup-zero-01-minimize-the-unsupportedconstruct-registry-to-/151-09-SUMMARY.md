---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 09
subsystem: planning
tags: [reified, decision, census]
requires: [151-04, 151-05]
provides: [151-REIFIED-DECISION.md]
affects: [151-36, 151-37, 151-39]
key-files:
  created:
    - .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-REIFIED-DECISION.md
decisions:
  - "route-a: NO-GO (autonomous default adopted 2026-11-12 pending user objection; revisable, not user-confirmed)"
  - "A marker-scan lift plan (new plan 40) is required for the reified-parameter-unused-by-body shape, which SPIKE-C classes (b) with no owning plan"
metrics:
  completed: 2026-11-12
---

# Phase 151 Plan 09: Reified go/no-go decision Summary

Recorded `route-a: NO-GO` for the Class-taking bytecode rewrite: the census shows 162/413 simple markers (39.2 percent), target libraries 43/102 (42.2 percent strict, 83.3 percent lenient) against a 90 percent threshold, and ktor-server-core 0/25.

## Checkpoint handling

The plan's `checkpoint:decision` was resolved without the user: the orchestrator told the user the NO-GO recommendation would be adopted unless they object, and the user asked for autonomous continuation. The record states this explicitly and never claims user confirmation. The decision is revisable by flipping the single `route-a:` line.

## Findings and required follow-up

SPIKE-C classes the reified type parameter unused by the host body as (b) with no owning plan. Per 151-RULES section 6 that shape must be lifted, so the decision doc specifies a new marker-scan lift plan (number 40) and lists the amendments to plans 37 (`depends_on` plus wave, narrowed KDoc classification), 39 (`depends_on`, audit row) and a consistency check on 36/38. Plans 36 and 37 need no gating-text change for NO-GO. No plan file was edited (plan 09 does not authorise it).

## Deviations from Plan

The decision checkpoint was resolved autonomously on the orchestrator's instruction (see above). Tasks 1 and 2 were combined into a single document write and one commit.

## Verification

No production code touched. `route-a: NO-GO` appears exactly once; no `PENDING` remains.

## Known Stubs

None.
