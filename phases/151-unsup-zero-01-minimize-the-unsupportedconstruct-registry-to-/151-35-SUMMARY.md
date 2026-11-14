---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 35
subsystem: model, docs
tags: [DEFAULT_ARGUMENT, FBOUND]
requirements: [UNSUP-ZERO-01]
status: merged via PR #45; main CI run not yet confirmed green
completed: 2026-11-14
---

# Phase 151 Plan 35: close the bounds and default-argument lane Summary

KDoc only: `DEFAULT_ARGUMENT`, `CLASS_LEVEL_APPLIED_FBOUND` and `FBOUNDED_METHOD_TYPE_PARAMETER` now describe only the shapes still refused and say they are open lifts.

## What landed

- No proof of a genuine limit exists for any of the three, so none is classed (c).
- Follow-up lifts needed (postponed by the user): class-level multi-interface applied bound; class-member multi-bound f-bounded parameter.
- Local: `kettle-model` `UnsupportedFeature` tests and `compileKotlin`.
