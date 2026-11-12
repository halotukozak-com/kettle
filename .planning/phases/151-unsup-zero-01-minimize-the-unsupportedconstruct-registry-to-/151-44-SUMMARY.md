# Phase 151 Plan 44: Retire dead UnsupportedConstruct entries Summary

Removed APPLIED_GENERIC_TYPE, TYPE_ALIAS and SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING from the registry; tests and docs retargeted.

## What was done
- Commit 2da53a48 (already on master when this plan was picked up) deleted the three enum constants, retargeted `UnsupportedFeatureTest`, `UnsupportedFeatureMatchersTest`, `TypeAliasExtractionTest`, updated `ARROW-COVERAGE-BASELINE.md` and `docs/UNSUPPORTED_CONSTRUCTS.md` (15 categories).
- Re-verified: `git grep` for the three names outside `.planning` finds nothing.
- SUSPEND_VALUE_CLASS_COMPOUNDING untouched (plan 13).

## Verification
- Detached worktree: `:kettle-model:test --tests *UnsupportedFeatureTest --tests *UnsupportedFeatureMatchersTest` and `:kettle-compiler-plugin:compileTestKotlin`: BUILD SUCCESSFUL.
- No tolerant decoding needed (no persisted format names enum constants).

## Deviations
None. REQUIREMENTS.md not ticked (no CI confirmation yet).

## What still fails after this lands
Nothing new; no behaviour changed.
