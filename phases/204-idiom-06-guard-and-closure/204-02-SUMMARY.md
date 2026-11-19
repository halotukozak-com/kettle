---
phase: 204-idiom-06-guard-and-closure
plan: 02
status: complete
requirements: [IDIOM-06]
completed: 2026-11-19
---

# 204-02 Summary: closing census

Status: complete (2026-11-19). The census is done and the roadmap ticks were made by the orchestrator (IDIOM-01..06 and phases 199-204 in commits cb27df599 and a993f4a58).

## Done

- `CLOSING-CENSUS.md` written: census of origin/main `91d5bf979` against the BASELINE.md commit `bea0ddf0b` (baseline re-measured with the same script and reproduces BASELINE.md), per-module table with deltas, attribution of the four named rises to PRs and commits, deferred items with reasons and recommended routes.
- Census ran in detached scratch worktrees under the session scratchpad; removed at the end.

## Findings

- Totals: `as?` 31 to 41, `else -> error/throw` 6 to 8 (both reproduce the requested figures); `mutable*Of` 87 to 117 and `.let {` 105 to 131 (the requested 108 and 128 were not reproduced).
- The window is 555 commits of general main work, so rises come from feature, fix, perf and testkit code, not from the idiom slices.

## Resolved by user decisions (2026-11-19)

- The "identical test counts" criterion is waived: not measurable across 555 commits that also added features and tests.
- The idiom guard PR #171 was closed unmerged; the three rules live in `.planning/CONVENTIONS.md`, which satisfies the guard criterion.
- The merge of explicit-API PR #217 counts as approval of the API diff, including the second narrowing pass (about 78 declarations made internal; no regenerated API-DIFF.md).
- Main CI runs 44524652767 and 44529663196: 37 of 38 jobs green, the red job is a Maven Central HTTP 429, unrelated.

## Still open (tech debt, listed in the milestone audit)

- One `mutable*Of` point unattributed; commits 88c8c2154 and 90a594b6f are a likely duplicate (not confirmed).
- Deferred routes in CLOSING-CENSUS.md are recommendations; MetadataDiagnostic.subject outcome and string_name_param were not re-audited.
