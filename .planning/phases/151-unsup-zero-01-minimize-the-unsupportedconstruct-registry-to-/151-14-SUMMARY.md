# Phase 151 Plan 14: Non-last vararg decision record Summary

Decision record D-3 for the non-last vararg call shape: encoding A (`Array[T]` at the original position) adopted as an autonomous default on 2026-11-12, pending user objection, revisable; not user-confirmed.

## Tasks

1. Decision brief: written from 151-SPIKE-B.md section 3 (descriptors, call-shape cost, alternatives, unblocked libraries).
2. Decision checkpoint: not presented interactively. The orchestrator relayed the user's "continue autonomously"; the encoding line was set to `array-original-position` and labelled as an autonomous default, never as user-confirmed.
3. Record and commit: `151-VARARG-DECISION.md` and this file in one commit.

## Output

- `.planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-VARARG-DECISION.md` (line `encoding: array-original-position`)

## Deviations from Plan

The plan's checkpoint:decision expected an explicit user selection and a "user's wording and date"; replaced by the orchestrator-directed autonomous default with an explicit pending-objection marker. No production code touched (`git diff --stat` over `*/src/main/*` is empty).

## Amendments required (not applied; plan files untouched)

- Plan 16: proceeds with encoding A; must state the decision is an unconfirmed default.
- Plan 18: P1 on facades, P2 for relocated companions (decision doc, D-3b).
- Plan 28: SPIKE-B 1.3 shows value-class vararg is rejected by kotlinc (verdict a), so the lift is vacuous; amend to a compile-failure measurement/fixture.

## What still fails after this lands

Everything: this plan changes no code. The non-last vararg refusal remains until plan 16.
