---
phase: 145-scala-nightly-01-track-newest-scala-3-lts
verified: 2026-11-16
status: passed
score: 5/5 success criteria verified (two with noted caveats)
---

# Phase 145 Verification: SCALA-NIGHTLY-01

Goal: CI exercises Kettle on three Scala legs on every push and PR, plus three manual-only nightly legs.
Checked against origin/main 27f487d3d (fetched 2026-11-16). No Gradle or test suite was run.

## Success criteria

| # | Criterion | Status | Evidence |
|---|-----------|--------|----------|
| 1 | Push/PR run the legs in `kettleScalaPushLegs`; `matrix` fails on malformed list | VERIFIED | `gradle.properties` on main: `kettleScalaPushLegs=3.3.9,3.9.0,next`. `.github/scripts/scala_legs.py` (256 lines) exists. CI run 43837390092 (push to main, head d4613e65) shows test-plugin, test-rest, test-gradle-plugin, showcase green on 3.3.9, 3.9.0 and 3.10.1. Caveat: `kettleScalaNonBlockingLegs=` is now empty (docs/contributing/ci.md says `next` blocks); the roadmap text still says 3-next is `continue-on-error`. The mechanism exists, the setting was changed after 145-06 greened the 3.10.1 leg. Not recorded as a user decision in the files I read. |
| 2 | `lint`, `build`, six `test-kt` run once on the LTS leg | VERIFIED | Run 43837390092: `lint (Scala 3.9.0)`, `build (Scala 3.9.0)`, `plugin on Kotlin x.y` jobs carry a single Scala label each; ci.yml lint steps gated on `primary-versions[0]`. |
| 3 | Measurement before fixes; exclusions in ledger; no hardcoded 3.9.0 oracle; zero failures on blocking legs; unchanged 3.9.0 counts | VERIFIED with caveats | 145-MEASUREMENT.md exists. 145-03-SUMMARY says no ledger entry was needed, so `scala-line-exclusions/scala-3.3.txt` does not exist on main (confirmed by `git ls-tree`); this is consistent with "measured failures only" but differs from the roadmap wording. Leg-aware goldens `expected.scala-3.3.check` are on main. Zero failures on blocking legs: run 43837390092 all suite jobs green on all three legs. NOT verified: "unchanged 3.9.0 test counts" (rests on 145-03-GATE-EVIDENCE.md; I did not recompute). 145-03's own CI gate did not complete (shared runners lost jobs); the later master proof 145-MASTER-GREEN-EVIDENCE.md (run 43416897582) and the current run cover it. |
| 4 | Manual-only nightly workflow, real dispatch run recorded | VERIFIED | `.github/workflows/scala-nightly.yml` on main (140 lines): triggers only `workflow_dispatch` (grep for push/pull_request/schedule/cron finds nothing). Run 43420728744 (2026-11-13, success, all 3 lines) recorded in 145-05-NIGHTLY-RUN.md; run 43420079078 is recorded as a mechanism failure (Central 429) fixed by commit f560a4ad1. `gh run list --workflow scala-nightly.yml` lists exactly those two dispatches. Note: the run is `continue-on-error`, so its green conclusion is not a suite verdict; the recorded per-line failure counts (e.g. 3.9-nightly 73/852) are real nightly findings, untriaged. |
| 5 | Docs describe exactly these legs; nothing claimed on 3-next or nightlies | VERIFIED (partial check) | docs/contributing/ci.md ("Manual Scala nightly run" section, legs paragraph) and docs/COMPATIBILITY.md (3.3.9 floor, 3-next, facade-statics rows) match. README, FEATURE_PARITY, version-configuration and tasty-version-target were not read line by line; lint job step "Assert the compatibility table lists every tested version" is green in run 43837390092. |

## Commits on main
867517f5b, 453c6004c, f560a4ad1 (145-05); 0cfbbe465 (145-04); d32ae2247 (145-03); 83730dd38 (145-06). All present in `git log origin/main`.

## Gaps and notes
- Roadmap documents `docs/CI.md`; the file is now `docs/contributing/ci.md` (path drift only).
- The decision to make `next` blocking (empty `kettleScalaNonBlockingLegs`) deviates from criterion 1 wording; roadmap should be updated or a decision recorded.
- 3.9.0 test-count parity and the README/FEATURE_PARITY text were not independently checked.
- Open follow-up (not part of this phase): triaging nightly failures.
