---
phase: 140-fixture-02b-closing-final-re-grep
plan: 10
subsystem: testing
tags: [ci-gate, fixture03, reconciliation]
requires: [140-01..09]
provides: [CI-based before/after parity, FIXTURE-03 re-grep, exception list]
affects: []
key-files:
  created: [140-AFTER-plugin.cases, 140-AFTER-emitter.cases, 140-GATE-EVIDENCE.md, 140-RECONCILIATION.md, 140-CLOSE-NOTES.md]
  modified: [140-EXCEPTIONS-EXTRA.tsv]
requirements-completed: [FIXTURE-02b, FIXTURE-03]
duration: n/a
completed: 2026-11-10
---

# Phase 140 Plan 10: Closing gate Summary

The closing gate ran against CI run 42853684303 (sha 9b216249, all jobs green) and was first RED on bookkeeping; after orchestrator-authorised manifest notes and documented waivers it is GREEN and FIXTURE-02b and FIXTURE-03 are ticked.

## What was done

- Rendered 140-AFTER-plugin.cases (746 PASS) and 140-AFTER-emitter.cases (748 PASS) from artifact test-reports-scala-3.9.0.
- Plugin parity vs 139-AFTER: removed 146, added 160, FAIL->PASS 0; the plan's command reports unexplained=5 (4 kept KReflect derive-only cases from 140-06, 1 removal by foreign commit d3324097). VERDICT: FAIL recorded.
- Emitter parity vs 140-BEFORE: 746 -> 748, removed 2 / added 4 all explained by 140-09.
- fixture03_check: 139 live sites in 51 files; after appending five SUMMARY-named residue rows nothing is outside the list, and the checker exits 0 once the two missing KEPT-IN-KOTLIN manifest notes were added.
- manifest_check --final OK for 140-01..08.

## Deviations from Plan

- [Rule 2 scope] Five residue rows appended to 140-EXCEPTIONS-EXTRA.tsv (each named in a plan SUMMARY with a reason), as the scope guard permits.
- [Orchestrator-authorised] KEPT-IN-KOTLIN notes added to 140-06-MANIFEST.tsv line 8 and 140-09-MANIFEST.tsv line 3; three waivers recorded in GATE-EVIDENCE; fixture03_check then exits 0.
- REQUIREMENTS.md amended and FIXTURE-02b/FIXTURE-03 ticked; ROADMAP Phase 140 ticked.
- Production diff since 140-01 is non-empty but comes only from foreign commits (listed in RECONCILIATION).

## Issues

See 140-CLOSE-NOTES.md for the remediation path and the ledger drift report (38 stale of 111 entries).

## Self-Check: PASSED (files exist, numbers taken from tool output)
