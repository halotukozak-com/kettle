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
