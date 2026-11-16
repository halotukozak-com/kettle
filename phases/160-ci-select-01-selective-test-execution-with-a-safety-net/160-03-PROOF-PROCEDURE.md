# 160-03 proof procedure (needs the user's go-ahead: throwaway PRs that fail CI on purpose)

Nothing here has been run. Executing it creates `proof/160-<area>` branches and draft PRs on GitHub and occupies the three shared self-hosted runners. Never merge, never comment, close with `gh pr close <n> --delete-branch`.

## Preconditions (checked 2026-11-16)

- The selector is on `main` (merged earlier). The matrix job reads it via `.github/scripts/select_tests.py`; the plan's "user merges the selector PR" step is already satisfied. Verify with `gh run list --workflow ci.yml --branch main --limit 3` that a post-selector `main` run is green, and record its id.
- Rule table now also narrows test-only changes (`src/test` of each module -> `test-rest`; compiler-plugin `src/test` -> `test-plugin`, `test-kt`). The row list below reflects the live `RULES`, not the older list in the plan.
- At most 2 draft PRs open at once. Start every branch from `origin/main`. A break must compile and pass ktlint/scalafmt, and break behaviour an existing test asserts (flip an expected value or invert a condition).

## Rows

Record per row: file and line broken, expected failing test, selected jobs (from the `matrix` job output), failed jobs in the PR run (run id), failed jobs in a full `workflow_dispatch` run on the same branch (run id), verdict. PASS = at least one selected job fails and every failing job is selected; the subset check passes if failed(full) is a subset of selected(PR) (job name, ignoring Scala leg).

| # | Area (changed path) | Minimal break | Selected jobs | Expected failing job |
|---|---|---|---|---|
| 1 | `kettle-consumer-support/src/main` | invert one branch in `KotlinJarClassifier.kt` that `KotlinJarClassifierTest` asserts | test-rest, test-gradle-plugin, showcase | test-rest |
| 2 | `kettle-compiler-plugin/src/test` | flip one expected value in an existing test there | test-plugin, test-kt | test-plugin (and test-kt legs) |
| 3 | `kettle-compiler-plugin/src/main` | return a wrong constant in code a plugin test asserts | test-plugin, test-kt, test-gradle-plugin, showcase | test-plugin |
| 4 | `kettle-gradle-plugin/src/main` | wrong constant in code `KettleGradlePluginTest` asserts | test-gradle-plugin, showcase | test-gradle-plugin |
| 5 | `kettle-sbt-plugin/src/main` (and a second branch for `kettle-mill-plugin`) | edit a source line a `Sbt*`/`Mill*` test checks | test-gradle-plugin | EXPECTED TO STAY GREEN, see finding F1 |
| 6 | `kettle-testkit/src/test` | flip one assertion in an existing test | test-rest | test-rest |
| 7 | `kettle-testkit/src/main` or a `*Fixture` source set | change a fixture value a metadata-frontend/consumer test asserts | test-plugin, test-kt, test-rest, test-gradle-plugin | test-rest |
| 8 | `kettle-runtime/src/main` | wrong constant a `kettle-runtime` test asserts | test-plugin, test-kt, test-rest | test-rest |
| 9 | `kettle-coroutines-runtime/src/test` | flip one assertion | test-rest | test-rest |
| 10 | `examples/feature-showcase/scala-consumer/Main.scala` | reference a non-existent member (scalac error under `-Werror`); only feature-showcase runs in CI, other examples have no job | showcase | showcase |
| 11 | `docs/COMPATIBILITY.md` | delete one pinned version number (lint greps it) | none (lint only) | lint |
| 12 | selecting-everything areas (model, mapper, metadata-frontend, tasty-emitter, consumer, `kettle-util` main) | one wrong constant in `kettle-mapper/src/main` that a mapper test asserts | all | test-rest |
| 13 | per-module `src/test` of model/mapper/metadata-frontend/tasty-emitter/consumer/util (new, from the tightening) | flip one assertion in `kettle-mapper/src/test` | test-rest | test-rest |

Full-run comparison (`gh workflow run ci.yml --ref proof/160-<area>`): rows 1 to 4, 6, 8, 9, 10, 13; rows 3, 7 only if the queue is idle (else record "full run skipped: queue"). Flake rule from the plan applies: rerun an unexpected failing job once and compare to the green main dispatch run before counting FAIL.

Row 5 and F1: do this row as a demonstration, not as a PASS attempt. Branch from main, break `kettle-sbt-plugin/src/main`, open the draft PR, record that `test-gradle-plugin` stays green, then run the `external-tools.yml` dispatch (`gh workflow run external-tools.yml --ref <branch>`) and record that it fails. That is the evidence for F1.

## Closing

After each row: `gh pr close <n> --delete-branch`, delete the local branch. At the end `gh pr list --state open --search "proof:"` must be empty. Nightly net: `gh run list --workflow ci.yml --event schedule --limit 3 --json databaseId,conclusion,createdAt`; also `external-tools.yml` schedule (cron `41 2 * * *`). Write the results to `160-PROOF.md` (table above plus run ids), then update REQUIREMENTS.md only if no FAIL row, and re-read it afterwards (known executor bookkeeping bug).

## Finding F1 to decide before running (found locally, 2026-11-16)

The rules map `kettle-sbt-plugin/**` and `kettle-mill-plugin/**` to `test-gradle-plugin`, but every test that exercises those two modules is tagged `external-launcher`, and `kettle-gradle-plugin/build.gradle.kts` excludes that tag unless `-PexternalLaunchers=true`, which only `external-tools.yml` passes (nightly/dispatch). A grep of `kettle-gradle-plugin/src/test` finds no sbt/mill test without the tag. So a broken sbt or mill plugin change passes every PR job and surfaces only in the nightly external-tools run. Options for the user: (a) accept and document it in docs/CI.md; (b) run external-tools on PRs that touch those two paths; (c) keep the mapping but record it as a known nightly-only area. Row 5 then proves whichever is chosen.
