---
phase: 204-idiom-06-guard-and-closure
plan: 02
status: partial
requirements: [IDIOM-06]
completed: 2026-11-19
---

# 204-02 Summary: closing census (PARTIAL)

Status: PARTIAL. The census part of Task 1 is done; the roadmap tick part is not, by user decision. The orchestrator ticks the IDIOM lines and Phase 199-204 lines in ROADMAP.md after a green main run. ROADMAP.md, REQUIREMENTS.md and STATE.md were not touched.

## Done

- `CLOSING-CENSUS.md` written: census of origin/main `91d5bf979` against the BASELINE.md commit `bea0ddf0b` (baseline re-measured with the same script and reproduces BASELINE.md), per-module table with deltas, attribution of the four named rises to PRs and commits, deferred items with reasons and recommended routes.
- Census ran in detached scratch worktrees under the session scratchpad; removed at the end.

## Findings

- Totals: `as?` 31 to 41, `else -> error/throw` 6 to 8 (both reproduce the requested figures); `mutable*Of` 87 to 117 and `.let {` 105 to 131 (the requested 108 and 128 were not reproduced).
- The window is 555 commits of general main work, so rises come from feature, fix, perf and testkit code, not from the idiom slices.

## Not verified / not done

- Test counts after: not measured (no existing evidence file for current main; no suites run). The "identical test counts" success criterion is unverified.
- Residual: one `mutable*Of` point unattributed; commits 88c8c2154 and 90a594b6f are a likely duplicate (not confirmed).
- Deferred routes are recommendations, not user decisions; MetadataDiagnostic.subject outcome and string_name_param not re-audited.
- ROADMAP ticks: pending, orchestrator.
