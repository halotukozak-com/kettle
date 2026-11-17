---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 39
subsystem: registry-audit
tags: [audit, closing, docs, partial]
requirements: [UNSUP-ZERO-01]
status: partial
completed: 2026-11-17
---

# Phase 151 Plan 39: registry audit and phase close Summary (PARTIAL)

UNSUP-ZERO-01 is NOT ticked. The audit shows the end state does not hold: 9 of 18 entries are retired, 9 remain, and
the remaining 9 are not all proven (c). Details in `151-REGISTRY-AUDIT.md`.

## What was done

- `151-REGISTRY-AUDIT.md`: all 18 original entries with final state, closing commit or proof, CI-confirm state; a
  second table for the lift and evidence plans (28, 36-38, 40-42, 45-69); the mandatory rows; CI and open-PR state read
  with `gh`; the PARTIAL split. Verified against `origin/main` `UnsupportedFeature.kt` (9 entries) and by grep of
  `src/main` (production hits for the 9 live names, none for the 9 retired).
- `151-FOLLOWUPS.md`: 21 follow-up candidates (registry residuals, KType macro, Array<T> erasure gap, unverified
  suspend over value class, orphan `KEnumEntry.hasBodyOverride`, stale `ExpectActualDefaultExtractionTest`,
  out-of-registry refusals, open PRs).
- Docs reconciled in PR #166 (`docs/registry-audit`, commit `73c8b3cd5`, not merged): retired-category sections removed
  from `docs/guide/unsupported-constructs.md`, sealed and nested text restated, two lifted deferred rows dropped from
  `docs/guide/feature-parity.md`, fixture-name citations removed, one guide test anchor updated.
- Bookkeeping: REQUIREMENTS.md and ROADMAP.md record PARTIAL with the split; STATE.md untouched.

## Deviations

- The plan names `docs/UNSUPPORTED_CONSTRUCTS.md`, `docs/FEATURE_PARITY.md`, `docs/SUPPORT.md`; on main only
  `docs/guide/unsupported-constructs.md` and `docs/guide/feature-parity.md` exist. `SUPPORT.md` has no counterpart and
  was skipped. The plan 38 DSL row was not added (plan 38 produced no code; the user decided to document only the forms
  that work today).
- The `checkpoint:human-verify` was not run as a blocking stop: the audit itself shows the end state fails, so the
  decision defaults to PARTIAL (the plan's own rule). The orchestrator should confirm.
- No verifier run (`gsd-verifier`) was performed.

## Not verified

- CI status of the head `0567968cd` run (queued when read). The last completed green main run is 44112178629.
- PR #162's failure was read only as a failing `plugin on Kotlin 1.9` / `test-plugin` check; the log was not read.
- Real-library counts (arrow, sqldelight, http4k) were not re-measured; testkit proofs are `@Disabled`.
- No Gradle run locally (CI is the authority); PR #166 CI was not awaited.

## Known stubs

None.

## Self-Check: PASSED

Audit, follow-ups and this summary exist; commit `73c8b3cd5` on `docs/registry-audit` exists; PR #166 open.
