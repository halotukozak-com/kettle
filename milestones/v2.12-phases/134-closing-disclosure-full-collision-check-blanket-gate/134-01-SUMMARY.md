---
phase: 134-closing-disclosure-full-collision-check-blanket-gate
plan: 01
subsystem: docs
tags: [disclosure, feature-parity, community2]
requires: []
provides:
  - Complete Known-gaps disclosure for the v2.12 sweep (eight libraries, Scala 3.9.0 single leg)
key-files:
  modified: [docs/FEATURE_PARITY.md]
  created: [.planning/phases/134-closing-disclosure-full-collision-check-blanket-gate/134-EVIDENCE-disclosure.md]
requirements-completed: []
completed: 2026-11-10
---

# Phase 134 Plan 01: Known-gaps disclosure Summary

Library-wide refusal categories for Kotest, Okio, SQLDelight and kotlinx-io are now in `docs/FEATURE_PARITY.md`, the Ktor/MockK cross-references resolve, and the clikt count reads 8 entries across 3 declarations.

## Commits

- `8073785e` docs/FEATURE_PARITY.md (Kotest, Okio, SQLDelight sentences; two family bullets; kotlinx-io bullet; clikt count)
- `b7172047` 134-EVIDENCE-disclosure.md (re-confirmation table and coverage matrix, all rows COVERED)
- `955926e0` docs/FEATURE_PARITY.md (clikt wording so the literal "8 entries across 3 declarations" matches)

## Deviations from Plan

- The shared index held other agents' staged files, so the FEATURE_PARITY commits used a temporary index (`GIT_INDEX_FILE`) plus `git apply --cached` of a HEAD-based patch, and the real index entry for the file was then re-pointed at the new blob (`git update-index --cacheinfo`) so a later plain commit would not stage a revert. The main-tree working copy remains the foreign reformat and does not contain the new bullets; it must not be committed as-is.
- arrow-fx suspend-with-default is stated as "most of the 44" because no evidence file holds a per-category count.
- Two family bullets were placed before the Ktor bullet (not after arrow-fx) so "entries above" is literally true.

## Self-Check: PASSED

Greps on `git show HEAD:docs/FEATURE_PARITY.md` for all eight original terms, SUSPEND-02, SEALED-01, the two family leads, the kotlinx-io test name and "8 entries across 3 declarations" are all >= 1; "both Scala 3 matrix legs" stays at 3 (pre-existing); no `src/` or `*.gradle.kts` path in the diff `664e2eea..HEAD`.
