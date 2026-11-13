# Requirements: Kettle (v0.29 CI Speed-Up)

v0.22 is archived in `milestones/v0.22-REQUIREMENTS.md`. Research behind this milestone: `research/ci-speedup/{A-ci-timing-audit,B-test-suite-and-module-graph,C-industry-practices}.md`.

## v0.29 Requirements

- [ ] **CI-BASE-01**: A measured baseline (per job and per run, from `gh run view`, runner type recorded) exists before any change is claimed, and `docs/CI.md` carries before and after numbers: median PR wall-clock and p90 `main` wall-clock.
- [ ] **CI-COST-01** (Phase 152, revised 2026-11-13): The default Kotlin line runs per push or pull request and all lines run nightly and on `workflow_dispatch`; the three push Scala legs stay; `runs-on` is overridable by `CI_RUNNER`; `paths-ignore`/path filters contain only audit-proven unread paths, guarded by a unit-tested script.
- [ ] **CI-SELECT-01**: A pull request runs only the module and test sets its changed paths can affect (module graph plus a hand-written override table for `kettle-testkit`, consumer fixtures, expected.check folders, `docs/COMPATIBILITY.md`); anything touching `buildSrc`, `gradle/`, `ci.yml`, version pins or an unmapped path runs everything; `main`, the nightly and `workflow_dispatch` run everything.
- [ ] **CI-PROOF-01**: A periodic full run proves selection never hid a failure: a deliberately broken change in each mapped area is caught by its selected subset, recorded in a result file.
- [ ] **CI-QUEUE-01**: Short jobs (lint, `build`, `collect-reports`, pull-request jobs) never wait behind a long suite: runner labels (for example `ci-fast`), `max-parallel` on matrices, and a decision on a scheduler, measured by queue-wait median and p90.
- [ ] **CI-SPEED-01**: Fail-fast ordering, Gradle build and compile caches that actually hit on the self-hosted runners, test sharding for `test-plugin` and `test-gradle-plugin`, and a flaky-test retry policy that does not hide real failures, each with a measured effect.
- [ ] **TEST-ENABLE-01** (Phase 999.4): The 16 `@Disabled` gradle-plugin test classes (sbt, Mill, scala-cli) and the Kotlin/Native probe run in CI as a nightly or labelled-runner job, with the launchers installed on the runners.

### Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| CI-BASE-01 | 159 | Pending |
| CI-COST-01 | 152 | Pending |
| CI-SELECT-01 | 160 | Pending |
| CI-PROOF-01 | 160 | Pending |
| CI-QUEUE-01 | 161 | Pending |
| CI-SPEED-01 | 162 | Pending |
| TEST-ENABLE-01 | 163 | Pending |

## Carried over (not part of v0.29)

SCALA-NIGHTLY-01 (145), LINT-01 (148), WARN-ZERO-01 (153) stay with v0.24; UNSUP-ZERO-01 (151) with v0.23. They are re-listed when their milestones start.

## Out of Scope

- Branch protection, rulesets, secret scanning: blocked on the private free plan, owned by v1.0.0.
- GitHub-hosted runners for the test jobs: all jobs stay on the self-hosted runners.
