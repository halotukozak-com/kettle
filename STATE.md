---
gsd_state_version: 1.0
milestone: v0.29
milestone_name: CI Speed-Up
status: planning
last_updated: "2026-11-13T16:46:09.620Z"
last_activity: 2026-11-13
progress:
  total_phases: 0
  completed_phases: 0
  total_plans: 0
  completed_plans: 0
  percent: 0
---

# Project State

Full pre-trim history (v1.x-v0.20 decisions, per-session logs): `.planning/milestones/v0.21-STATE-archive-pre-trim-2026-11-10.md`.
Open and skipped work: `.planning/BACKLOG.md`.

## Project Reference

See: `.planning/PROJECT.md`.

**Core value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it
directly from Kettle-generated TASTY, no Java-interop fallback needed.
**Current focus:** v0.22 is shipped (Phase 158 PARTIAL, ruleset/protection/scanning deferred to v1.0.0). Next milestone
v0.29 CI Speed-Up, then v0.23. Carry-over requirements (145, 148, 151, 152, 153) are in `.planning/milestones/v0.22-ROADMAP.md`
and ROADMAP Phase Details; `/gsd:new-milestone` re-creates REQUIREMENTS.md from them.

## Current Position

Phase: Not started (defining requirements)
Plan: —
Status: Defining requirements
Last activity: 2026-11-13 — Milestone v0.29 started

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

### Roadmap Evolution

- Phase 164 added (2026-11-14): ZERO-SKIP-01, zero skipped tests and the full Scala/Kotlin matrix on every run.
- Milestone v0.32 Full Arrow Support drafted (2026-11-15): Phases 205-215, requirements ARROW-01..ARROW-11; measurement first (205-206), clusters 207-214, closure 215; scope approved by the user 2026-11-15.
