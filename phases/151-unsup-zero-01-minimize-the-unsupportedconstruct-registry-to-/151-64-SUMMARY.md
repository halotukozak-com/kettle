---
phase: 151
plan: 64
subsystem: value-class
tags: [value-class, lane-close, partial]
requires: [151-61, 151-62, 151-63]
provides: lane close recorded as partial; residual generic value-class positions listed
requirements: [UNSUP-ZERO-01]
completed: 2026-11-17
status: partial
---

# Phase 151 Plan 64: value-class lane close Summary (partial, 2026-11-17)

Written from an executor run that stopped under RULES section 6; no code change was made.

## What was found

- Preconditions hold: plans 60-63 have SUMMARY files and their PRs (#98, #101) are merged into `origin/main`.
- The retirement of `VALUE_CLASS_MEMBER_BRIDGE` is already on `main`: PR #120 ("Close the value-class refusal lane", merged 2026-11-16 10:57 UTC) removed it. `UnsupportedFeature.kt` has no such entry; the remaining hits of the name are the separate runtime-backing kind and its tests.
- The `VALUE_CLASS` KDoc on `main` is stale. It still says a generic value class in a direct parameter, return, receiver or property position is refused, which plan 62 (#101) lifted.
- The plan's closing condition (only the vararg guard and the `private` constructor remain) is NOT met. According to the plan 62 summary and the #101 body, generic value classes are still refused in: constructor parameters and supertypes, `var`, abstract and overriding properties, suspend and abstract functions, default-valued parameters and varargs, nullable positions, context parameters and `@JvmField`. Nullable return, receiver and property positions were lifted separately in #121; the list was not re-measured here.
- These residual shapes are (b) candidates, not proven (a) or (c).

## Not done

- No PR, no KDoc rewrite: narrowing the KDoc to two shapes would be false while the shapes above are refused.
- Plan 39 must not run before the residual shapes are either lifted (new plans) or recorded with committed (c) proof.

## Requirement bookkeeping

UNSUP-ZERO-01 is not completed by this plan; only plan 39 may complete it. `REQUIREMENTS.md` lists it as assigned to v0.23, unticked.
