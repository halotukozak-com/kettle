# 152: decisions revised 2026-11-13 (user)

Supersede the corresponding text in `152-0*-PLAN.md`, the ROADMAP goal and `REQUIREMENTS.md` (CI-COST-01).

1. **The three push Scala legs stay.** Push and pull-request runs keep 3.3.9, 3.9.0 and `next` (phase 145-04,
   proven green on master run 43416897582). The earlier decision "one Scala leg on push" is withdrawn, so plan
   152-03 no longer narrows the Scala matrix on push.
2. **The goal is the wall-clock time of the whole workflow, not billable minutes.** The metric is the run duration
   (run `createdAt` to `updatedAt`, from `gh run view`), the critical path through the job graph (build, then the
   parallel test jobs, then collect-reports), and queue time on the three self-hosted runners. Job minutes stay a
   secondary figure, since the jobs share only three runners and total minutes feed queueing. Baseline for the new
   metric: master runs 43416897582 (21 min 23 s, three legs, no nightly running beside it) and later ones; the old
   baseline 43198161861 (73 job minutes, one leg) no longer applies.
3. **Unchanged:** `CI_RUNNER` repository variable with default `self-hosted` (plan 01), the audited `paths-ignore`
   widening and its guard (plan 04), no path filters on `test-rest` or `test-gradle-plugin`.

## Open (ask the user before re-planning 152-03)

The earlier approval also moved `test-kt19..24` and `test-gradle-plugin` to a nightly schedule. Only the Scala-leg
part was withdrawn above. Whether those two groups still move to nightly (shortens the push critical path but
delays regressions on older Kotlin lines and in the nested Gradle plugin builds by a day) is not decided.

## Plans to revise before execution

- 152-02: replace the job-minute baseline by the wall-clock and critical-path baseline.
- 152-03: drop the one-Scala-leg narrowing; keep only what the open question above decides.
- 152-05: prove the result with wall-clock data, not job minutes.

## Reconciliation 2026-11-14 (planner, against origin/main 2a3f308d8)

Main moved on while 152 waited: the selective test selector (Phase 160, `.github/scripts/select_tests.py`), the
runner-label routing and `max-parallel: 2` (Phase 161, PR #50), `scala_legs.py` matrix generation, a nightly
`schedule` plus `workflow_dispatch` in ci.yml, push and pull_request `paths` (`**`, `!**.md`,
`docs/COMPATIBILITY.md`), and the `JDK21_HOME` capture in `showcase`.

4. **Supersedes item 3, first clause.** There is no `CI_RUNNER` variable. Routing is by the two repository variables
   `CI_FAST_RUNNER` (= `ci-fast`) and `CI_LONG_RUNNER` (= `ci-long`), each with fallback `self-hosted`. Plan 01 does
   not touch `runs-on`.
5. Plans 01 to 05 are rewritten to the delta only; see each plan's `<objective>`. Anything already on main
   (`scripts` location `.github/scripts/`, `scala_legs.py`, selector, schedule trigger, markdown filter, JDK capture)
   is not planned again. New helper scripts and their tests go under `.github/scripts/` because the `matrix` job runs
   `unittest discover -s .github/scripts -p 'test_*.py'`; `scripts/` is outside that discovery.
6. Still open, now decided by plan 03 Task 1 (checkpoint): whether `test-kt` and `test-gradle-plugin` leave the push
   path for the nightly. Plans 04 and 05 do not depend on the answer.
7. **No timing tool.** The user rejected committing a timing script and tests (2026-11-14; Phase 159 was dropped for the
   same reason). Wall-clock, critical path and queue numbers are taken ad hoc with `gh api` / `gh run view` commands
   written inline in plans 02 and 05 and recorded in 152-BASELINE.md and 152-RESULT.md; nothing is added to the code repo for it.
