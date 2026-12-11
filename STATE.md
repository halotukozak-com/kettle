---
gsd_state_version: 1.0
milestone: v0.32
milestone_name: Full Arrow Support
status: in_progress
last_updated: "2026-12-11T12:00:00.000Z"
last_activity: 2026-12-11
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
**Current focus:** everything ships before the `v1.0.0` tag (user decision 2026-12-08): v0.32 (full Arrow, with Phase 243 one instance for Kotlin objects), v0.34, v0.35, v0.36 and v0.37. The repository has been public since 2026-12-08.

## Current Position

Updated 2026-12-11.

- **Public release:** the repository is public, the site is live at kettle.halotukozak.com, `v1.0.0-RC1` is on Maven Central. `release.yml` publishes on a `v*` tag after approval of the `release` environment; the Central deployment is AUTOMATIC. `v1.0.0-RC2` ran the whole workflow on 2026-12-09. Gradle approved the plugin id and `1.0.0-RC2` of both plugins is listed on the plugin portal and in Central (checked 2026-12-11). No `v1.0.0` tag yet.
- **v0.28:** shipped 2026-12-11 (phases 195-198, audit tech_debt, archive in `milestones/v0.28-*`). PUBLISH-04 was reworded to the real RC1 and RC2 publications (user decision); no milestone tag was created because a `v*` tag starts the release workflow.
- **v0.31:** closed PARTIAL 2026-12-08 (SITE-05 and SITE-06 open).
- **v0.32:** Phase 207 ticked. Verified PARTIAL on 2026-12-08: 206, 208, 209, 214 (see each `*-VERIFICATION.md`); ARROW-01, ARROW-03 and ARROW-07 are ticked (ARROW-07 on 2026-12-11); ARROW-06 awaits the merge of its docs PR #424, and ARROW-09 stays open by user decision (a `@PublishedApi internal` function should become derivable once public). Phases 210, 211, 213 and 215 have no plans. Phases 243 (OBJECT-INSTANCE-01, PR #402) and 208 (plan 208-04, PR #407) are closed 2026-12-09, with ARROW-04 and OBJ-01..04 ticked. The `@Serializable object` proof is PR #405.
- **v0.34:** Phase 222 NOT VERIFIED, its work is in draft PR #137 and not on main. Scope of v0.34, v0.35, v0.36 and v0.37 is not approved.
- **v0.29:** Phase 152 PARTIAL (only the push deferral stands).
- Main is protected by the required check `ci`; CI runs on GitHub-hosted runners only.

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

- Local branch `wip/main-tree-dirty-2026-11-10` holds unapplied semantic WIP (ScalaVersion rename, AssertThrows deletion).
- `kt19/kt20/kt21` ledgers carry three stale entries for the deleted `ContextParameterAcceptanceTest` (140-10 reports them).

## Session Continuity

Last session: 2026-12-08. Resume by checking the plan 243-02 executor result on branch `feat/kotlin-object-instance`, then plan 243-03. Open: the scope decision for v0.34-v0.37, and the 243-01 SUMMARY self-check (file is uncommitted).

### Roadmap Evolution

- Phase 164 added (2026-11-14): ZERO-SKIP-01, zero skipped tests and the full Scala/Kotlin matrix on every run.
- Milestone v0.32 Full Arrow Support drafted (2026-11-15): Phases 205-215, requirements ARROW-01..ARROW-11; measurement first (205-206), clusters 207-214, closure 215; scope approved by the user 2026-11-15.
