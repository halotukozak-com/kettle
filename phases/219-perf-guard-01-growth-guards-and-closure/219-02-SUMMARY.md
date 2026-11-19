---
phase: 219-perf-guard-01-growth-guards-and-closure
plan: 02
subsystem: docs
tags: [performance, contributor-docs, census-closure]
requires: [219-01, 218-02, 218-03, 218-04]
metrics:
  completed: 2026-11-19
---

# Phase 219 Plan 02: contributor rules and census closure

PR 240 (non-draft, not merged, no comments posted): https://github.com/halotukozak-com/kettle/pull/240, branch docs/performance-rules, commit ad8485a2a, based on origin/main c47e428ce. Files: `docs/contributing/performance.md` (new), `docs/README.md` (one index entry). No source or test change.

CI on the PR: only CodeRabbit reported (pass, review rate limited) at the time of writing; the documentation-only change triggered no other job yet.

## Closure counts (219-02-CENSUS-CLOSURE.md)

By distinct ranked row: fixed 8 (ranks 1, 2, 4, 5, 6, 7, 8, 11), accepted 5 (3, 9, 12, 13, 19), closed 11 (10, 14 to 18, 21 to 25), OPEN 1 (rank 20). Fix list F1 to F7 and pipeline list P1 to P5 are all closed (fixed, accepted or closed as decided).

OPEN row: rank 20, `kettleAttachTasty` with `upToDateWhen { false }`. No accept or fix decision exists in any 218 file; only a fresh-JVM figure (71 to 75 ms) and no Gradle-side measurement. Needs an owner decision.

## Verification

- Every backticked path in the page exists on origin/main (12 of 12, git cat-file loop).
- No phase, plan, requirement id or planning wording in added lines, commit message or PR body (grep clean).
- Docs worktree removed.

## Not done / not verified

- PERF-04 is NOT ticked; it is complete only after PR 240 and PR 239 are merged by the user, main is green and rank 20 is decided. REQUIREMENTS.md, ROADMAP.md and STATE.md untouched.
- The unmeasured limit "type-argument depth on real inputs" is stated on the page. Gradle, sbt and Mill cold and warm runs were proven on CI (218-04), so that limit is not listed.
- Numbers in the page come from commit messages of the fix commits and from 217-02-SUMMARY, 217-03-MEASUREMENTS, 218-02-ACCEPTED, 218-03-MEASUREMENTS and the guard sources.
