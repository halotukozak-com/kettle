---
gsd_state_version: 1.0
milestone: v0.29
milestone_name: CI Speed-Up
status: planning
last_updated: "2026-11-18T22:00:00.000Z"
last_activity: 2026-11-18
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
**Current focus:** v0.26 and v0.30 shipped 2026-11-19 (v0.23 closed PARTIAL 2026-11-17). v0.22 shipped (Phase 158 PARTIAL). Several milestones run in parallel on main: v0.29 CI Speed-Up
(Phases 160-165), v0.26 refactor/audit (Phases 185-192), v0.32 Full Arrow Support (Phases 205-215), plus follow-ups
from v0.23 (closed PARTIAL 2026-11-17, Phase 151: all 70 plans have a SUMMARY, UNSUP-ZERO-01 pending). Carry-over requirements (145, 148, 151, 152, 153) are in
`.planning/milestones/v0.22-ROADMAP.md` and ROADMAP Phase Details.

## Current Position

Updated 2026-11-20. v0.23 is closed PARTIAL (2026-11-17), v0.29 is closed PARTIAL (2026-11-20, owner decision), v0.25, v0.26, v0.27, v0.30 and v0.33 are shipped (2026-11-19 and 2026-11-20; archives and audits in `milestones/`). The "in progress" wording about v0.26 and v0.30 in the older positions below is historical.

(Previous position, 2026-11-18, kept below.)

Updated 2026-11-18 (evening). Merged since 2026-11-17: ktlint 2.0 bump and mass format (#200), ktlint docs and list cleanup (#204), detekt rule sets and baseline ratchet (#202), shouldEqual migration (#201), source-unit factory removal (#203, last IDIOM-07 plan), detekt LongMethod fix (#205). Plan summaries written 2026-11-18: 226-02, 226-03, 227-03, 224-04, 224-05, 216-02, 203-04a, 189-03, 190-02 (no change needed), 169-01 (scan, report only). Open: PR #206 (203-04, JvmInternalName as CharSequence, CI running), old drafts #137 and #87. Closed unmerged by the user: #207 and #208 (checkers with no consumer yet; branches `ci/publication-coordinates` and `runner-safety-secret-scope` kept; plans 170-01 and 197-01 wait for a publishing workflow). The main CI run after #205 had not finished at the time of writing, so KTLINT-02, DETEKT-01 and IDIOM-07 are NOT ticked. Milestones added: v0.35 Suppress Removal (228-230) and v0.36 Repository Tidy-Up (231-234), both scope not approved and not planned. Waiting on the user: 204-03, 206-04, 206-05, 162-04, 170-04. Public-readiness scan (169-01): no real secrets; the pushed `origin/planning` branch, the personal author e-mail, runner names in ci docs and process wording in main commit messages go to the history purge.

(Older position, 2026-11-17, kept below.)

Updated 2026-11-17. v0.23 is closed (Phase 151: all 70 plans have a SUMMARY; CLOSED PARTIAL 2026-11-17 by user decision, UNSUP-ZERO-01 pending). Milestones in progress in parallel on main (all still listed PLANNED in ROADMAP): v0.26 (185, 186, 187, 192 done; 188 partly), v0.29 (160, 161, 163 done;
152, 162, 164 open), v0.30 (199 and 200 done, 201 half), v0.32 (205 done, 206 not started) and v0.34 (220 and 221 done; 222 has
three plan summaries but is not ticked; its scope is still marked not approved in ROADMAP). Phases whose plans all have a SUMMARY: 145,
148, 160, 161, 163, 165, 166, 177, 178, 179, 180, 182, 185, 186, 187, 199, 200, 205, 222. Written VERIFICATION.md (status): 145 passed, 148 passed,
161 partial, 163 partial, 166 partial, 177 partial, 178 passed, 179 partial, 180 passed, 185 partial, 199 partial, 205 partial; the other
finished phases (160, 165, 182, 186, 187, 200, 222) have none yet. Phase 186 merged as PR #136 on 2026-11-17 10:34Z;
the CI run on that merge commit was cancelled by newer pushes, and the main run 1d7416d34 (PR #148) failed in
`test-launchers (Scala 3.9.0)`. Main run 44546793073 on fe2b45727 (2026-11-19, includes the CI Maven mirror change and the nested data class copy fix) passed all 38 jobs, `test-launchers` included; the user decided on 2026-11-19 that this one green run settles the earlier HTTP 429 failures. 151-38: spike done, the user decided variant A on
2026-11-17 (document only, no context-function mapper). Open PRs are tracked on the dashboard, not here.

## Standing Rules (user decisions)

- No local full test runs: push and read GitHub CI; keep advancing GSD plans meanwhile.
- Shared git index holds foreign entries: commit only with explicit pathspec / temporary index, never
  `git reset`, `git add -A`, `gsd-tools commit --files`.

- No new known gaps (user decision 2026-11-19, dashboard `known-gap-mechanism-after-zero`): once the own-work pin budget is 0, nobody adds a `KNOWN-GAP` marker, `@Disabled` or pin. A gap is fixed in the same PR, or at least filed as an issue and left unmarked. The marker-counting guard and its budget files are removed in a follow-up PR after the conversion PR is merged; this rule is then the only control.
- Deferred by the user on 2026-11-19: all kettle-runtime work (v0.34, PR #137 stays draft) and the landing page / documentation improvement milestones (v0.31 Documentation Site only; v0.24 Public-Ready Documentation is NOT deferred, dashboard `defer-scope-v024` = v031-only) wait until later; do not start, plan or execute them without the user's go-ahead. Ordinary documentation edits that accompany a code change (guide pages, FEATURE_PARITY, contributor docs) are allowed. Plans and executors update the docs they affect as they go (user, 2026-11-19); only the landing page and the docs-site milestones wait.
- Partial community libraries (COMMUNITY2-05/07/08: Okio, SQLDelight, arrow-fx) must not be ticked.
- Scala: only the newest Scala LTS (no LTS + nightly matrix).
- GSD agents pinned to Sonnet, at most 4-5 in parallel; Gradle in agent worktrees uses `--no-daemon`, never `--stop`.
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

Last session: 2026-11-18. Resume with `/gsd:progress`; next: write VERIFICATION.md for the fully summarised phases, then close milestones whose phases are all verified.

### Roadmap Evolution

- Phase 164 added (2026-11-14): ZERO-SKIP-01, zero skipped tests and the full Scala/Kotlin matrix on every run.
- Milestone v0.32 Full Arrow Support drafted (2026-11-15): Phases 205-215, requirements ARROW-01..ARROW-11; measurement first (205-206), clusters 207-214, closure 215; scope approved by the user 2026-11-15.
