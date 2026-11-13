---
gsd_state_version: 1.0
milestone: v2.12
milestone_name: v2.12 Community Build Round 2 & v2.11 Residual Cleanup
status: "v2.12 shipped 2026-11-13; next: v2.13 (repository move and rename)"
stopped_at: "v2.12 archived, tagged v2.12 locally"
last_updated: "2026-11-13T14:00:00.000Z"
last_activity: "2026-11-13 - v2.12 audited (tech_debt) and archived; 145/148/152/999.8-10 to v2.15, 151 to v2.14"
progress:
  total_phases: 20
  completed_phases: 20
  total_plans: 0
  completed_plans: 0
  percent: 100
---

# Project State

Full pre-trim history (v1.x-v2.11 decisions, per-session logs): `.planning/milestones/v2.12-STATE-archive-pre-trim-2026-11-10.md`.
Open and skipped work: `.planning/BACKLOG.md`.

## Project Reference

See: `.planning/PROJECT.md`.

**Core value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it
directly from Kettle-generated TASTY, no Java-interop fallback needed.
**Current focus:** v2.12 is shipped. Next milestone v2.13: repository move (999.1), package and group rename (999.6),
`.planning` to its own branch with a history purge (999.7). Open items carried out of v2.12: Phase 145, 148, 152 (v2.15),
Phase 151 (v2.14); see `.planning/REQUIREMENTS.md`.

## Current Position

- v2.12 closed; push CI run 43420717375 for d19f5271 had lint and build green, three jobs died when the self-hosted
  runners went offline and were re-run (result not yet recorded; it belongs to Phase 148 in v2.15).
- Nightly Run 2 (43420728744) recorded: tests ran on all three nightly lines.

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
