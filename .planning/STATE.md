---
gsd_state_version: 1.0
milestone: v2.12
milestone_name: v2.12 Community Build Round 2 & v2.11 Residual Cleanup
status: "Phase 140 executing (plans 01-06 landed, 07-08 in flight, 09-10 pending); Phase 139 closed and verified; CI green on master"
stopped_at: "Phase 140 wave 3 (plans 07, 08) in flight, 2026-11-10"
last_updated: "2026-11-10T14:00:00.000Z"
last_activity: "2026-11-10 - Phase 139 verified; 140-01..06 landed; Phases 142, 145, 147 planned; ci.yml split (147-01) pushed"
progress:
  total_phases: 17
  completed_phases: 11
  total_plans: 0
  completed_plans: 0
  percent: 65
---

# Project State

Full pre-trim history (v1.x-v2.11 decisions, per-session logs): `.planning/milestones/v2.12-STATE-archive-pre-trim-2026-11-10.md`.
Open and skipped work: `.planning/BACKLOG.md`.

## Project Reference

See: `.planning/PROJECT.md`.

**Core value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it
directly from Kettle-generated TASTY, no Java-interop fallback needed.
**Current focus:** v2.12 Community Build Round 2 & v2.11 Residual Cleanup. Thread C (fixture migration):
FIXTURE-02b closes in Phase 140; DEDUP-11 (142), SCALA-NIGHTLY-01 (145, single newest-LTS leg),
CI-PAR-01 (147, parallel CI jobs) are planned; 143/144/146 remain (143-05, 10-24 blocked).

## Current Position

- Phases 131-139 and 141 complete. Phase 139 verifier: passed (CI run 42809423453 evidence, parity unexplained=0).
- Phase 140: plans 01-06 landed (99 fixture folders), 07 and 08 executing, 09 (emitter before/after from CI) and
  10 (closing gate, verdict PASS/FAIL from CI) pending. FIXTURE-02b and FIXTURE-03 stay Pending until 140-10.
- Phase 142 planned (13 plans; compiler-plugin plans gated on Phase 140 closed). Phase 145 planned (2 plans).
- Phase 147: 147-01 landed (`ci.yml` split into lint / build / test-kt matrix / test-default / collect-reports),
  its CI parity gate is pending a completed run; 147-02 and 147-03 pending.
- CI: green on master since commit f4725a92 (runs 42812021957, 42817056674). `arrow-showcase` step removed.

## Standing Rules (user decisions)

- No local full test runs: push and read GitHub CI; keep advancing GSD plans meanwhile.
- Shared git index holds foreign entries: commit only with explicit pathspec / temporary index, never
  `git reset`, `git add -A`, `gsd-tools commit --files`.
- Partial community libraries (COMMUNITY2-05/07/08: Okio, SQLDelight, arrow-fx) must not be ticked.
- Scala: only the newest Scala LTS (no LTS + nightly matrix).
- GSD agents pinned to Sonnet, at most 3 in parallel; Gradle in agent worktrees uses `--no-daemon`, never `--stop`.
- All replies to the user in Polish. Never post GitHub comments.

## Pending Todos

See `.planning/BACKLOG.md` (sections A-G) and `.planning/notes/`:
package/group rename to `com.halotukozak.kettle` / `com.halotukozak`; purge GSD from git history (with the
rename, single force-push, needs explicit user consent); real ktlint wiring; IDE-lint follow-ups.

## Blockers/Concerns

- Branch protection may reference the old `build (Scala 3 3.9.0)` check; after the 147-01 split that job only compiles.
- Local branch `wip/main-tree-dirty-2026-11-10` holds unapplied semantic WIP (ScalaVersion rename, AssertThrows deletion).
- `kt19/kt20/kt21` ledgers carry three stale entries for the deleted `ContextParameterAcceptanceTest` (140-10 reports them).

## Session Continuity

Last session: 2026-11-10. Resume with `/gsd:progress`; next: 140-07/08 results, push, 140-09, 140-10, then 147 gate evidence.
