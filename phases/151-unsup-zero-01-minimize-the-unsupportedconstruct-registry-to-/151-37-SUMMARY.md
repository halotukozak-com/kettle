---
phase: 151
plan: 37
subsystem: reified
tags: [reified, lane-close, docs, kdoc]
requires: [151-65, 151-66, 151-67, 151-68, 151-69]
provides: reified lane documented; REIFIED_TYPE_PARAMETER KDoc and guide pages state what derives and what is still refused
requirements: [UNSUP-ZERO-01]
completed: 2026-11-17
status: partial
---

# Phase 151 Plan 37: reified lane close Summary (2026-11-17)

Executed on 2026-11-17 by a subagent; the PR is open and not merged.

## What shipped

- PR #150 (`chore/reified-lane-close`): KDoc for `REIFIED_TYPE_PARAMETER` (call-site inlining recorded as a measured limit that is UNCONFIRMED on a CI compiler; the still-refused shapes recorded as deferred, not proven impossible), the reified section and table row of `docs/guide/unsupported-constructs.md` rewritten, `docs/guide/feature-parity.md` narrowed (the word "permanent" removed for jackson, koin and kotest; their counts marked as measured before the ClassTag variants; kotest: 51 variants, 1 refusal).
- `UnsupportedFeatureTest` pins the guide section (test written first, committed separately).

## Evidence

- RED `:kettle-model:test --tests '*UnsupportedFeatureTest*'`: BUILD FAILED; GREEN `--tests '*UnsupportedFeature*'`: BUILD SUCCESSFUL; `ktlintCheck`: BUILD SUCCESSFUL (logs in the session scratchpad).
- Preconditions: reified plans 65-69 have SUMMARY files; their PRs #86, #99, #102 and #149 are merged (plan 65: no PR number found, taken from its SUMMARY).

## Not done

- The CI-PENDING and CI-confirm rows in `151-37-GREP-TABLE.md` stay UNRESOLVED: no green main run is mapped to a fixture that measures inlining, so the lane stays PARTIAL.
- koin, jackson, ktor and mockk counts not re-measured.
- The plan names `docs/UNSUPPORTED_CONSTRUCTS.md`, `docs/FEATURE_PARITY.md` and `docs/SUPPORT.md`; on main only the two files under `docs/guide/` exist, and `SUPPORT.md` was skipped.
- CI on PR #150 had not finished at the time of writing.

## Requirement bookkeeping

UNSUP-ZERO-01 is not completed by this plan; only plan 39 may complete it.
