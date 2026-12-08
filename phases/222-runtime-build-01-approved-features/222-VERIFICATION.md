---
phase: 222-runtime-build-01-approved-features
verified: 2026-12-08
status: gaps_found
verdict: NOT VERIFIED
score: 0/2 PASS
requirements: [RUNTIME-04]
---

# Phase 222 (RUNTIME-BUILD-01) Verification

Verified against `origin/main` fc66ab69e.

## Cited commits and PRs

| Item | State |
|---|---|
| PR #137 "Add Flow helpers, collection converters and a Unit given to the runtime" | OPEN and DRAFT, branch `feat/runtime-v034-build`, head 5ffbb0b5e (last update 2026-12-03); not merged |
| 80663b4bb, 2e9eed491, fa91faeba, a54396ffd, 91253641b, c118e5aa9, 3be337db2 | exist as objects, NONE is an ancestor of origin/main |

## Deliverables at origin/main

| Deliverable | On main? |
|---|---|
| `kettle-coroutines-runtime/.../FlowOps.scala`, `FlowOpsTest.scala` | NO (only on the PR head) |
| `kettle-coroutines-runtime/.../UnitConversion.scala`, `UnitConversionTest.scala` | NO (PR head only) |
| `kettle-coroutines-runtime/.../CollectionConvertersDerivedJarTest.scala` | NO (PR head only) |
| collection converters source (`collections.scala`, `CollectionsTest`) in `kettle-runtime` | NO, not even on the PR head under that name (`git ls-tree` finds no `runtime/collections*`); the summary's file name could not be located |

`kettle-runtime` on main contains only `CoroutineSuspended`, `FutureContinuation`, `conversions`, `extractors`, `suspend`.

## Success criteria

| # | Criterion | Verdict | Evidence |
|---|---|---|---|
| 1 | Each approved feature has failing tests first, then an implementation that compiles on every Scala leg in `kettleScalaPushLegs` | FAIL | None of the three features exists on main. Test-first order is visible in the PR branch history (RED commits precede feat commits) but nothing is merged. The SUMMARYs themselves state 3.10.1/next is "CI only"; PR checks were not retrievable (`statusCheckRollup` empty). |
| 2 | Each feature is exercised from Scala against a derived real jar | NOT PROVEN | Tests that do so exist only on the unmerged PR head. Test counts quoted in the SUMMARYs (FlowOpsTest 6, CollectionsTest 8, CollectionConvertersDerivedJarTest 3, UnitConversionTest 8) could not be checked on main; I did not run the PR branch. |

## Other findings

- The PR has grown beyond 222's scope (later commits add Sequence extensions, unit conversion moved to top level), so the SUMMARY descriptions may no longer match the PR head.
- ROADMAP correctly shows Phase 222 as `[ ]`.

## Requirements

- RUNTIME-04: NOT delivered. Do not tick; wait for PR #137 to merge and re-verify.
