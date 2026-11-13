# Phase 147 closing summary (2026-11-12)

Docs-only closing on the user's decision "domykamy": no further CI splits, no ci.yml change, no Gradle, no CI runs.

- Delivered: 147-01 (lint / build / test-kt matrix / collect-reports), 147-02 (showcase job), 147-03 (timings, docs/CI.md), 147-07 (test-plugin / test-rest split). Cold wall 2053 s to 1030 s (single runs).
- Closed deferred: 147-04 (experiment harness), 147-05 (superseded by 147-07), 147-06 (fixture sharding). Fork lever not attempted.
- Written: 147-EXPERIMENTS.md (negative result, deferred candidates, billable cost 51 vs 35 minutes), 147-VERIFICATION.md (criteria 1-5, 147-07 gate retired as mis-calibrated).
- CI-PAR-01 in REQUIREMENTS.md stays Pending: criterion 3 is verified only statically, criterion 5 has no rule-based measurement, and ci.yml on master contains a `test-gradle-plugin` job (3fca855b) that no evidence file covers. Tick it once the user accepts that state.
- Inconsistencies: the "+31 percent" is the wall-minute sum; billable minutes are 51 vs 35 (about +46 percent). The roadmap says ci.yml is unchanged on a negative result, but 3fca855b changed it after the 147-07 evidence.
