---
phase: 160-ci-select-01-selective-test-execution-with-a-safety-net
plan: 03
subsystem: ci
requirements: [CI-PROOF-01]
status: partial (local checks done; live proof PRs await the user's go-ahead)
completed: 2026-11-16
---

# Phase 160 Plan 03: proof of selective execution (partial)

## Done

- Script tests: `python3 -I -m unittest discover -s .github/scripts -p 'test_*.py'` ran 146 tests, OK.
- Replay: the selector was run (`--event pull_request --paths-file`) on the changed paths of the 59 most recent merged PRs that have a merge commit (merge-base to second parent). Everything else selected the full set (build files, `.github/**`, model/mapper/tasty-emitter/metadata-frontend/consumer main). The 14 narrowed PRs (docs only, compiler-plugin `src/test` only, gradle-plugin `src/test`, mill build file plus root docs/licence, mixed test-only) were compared with what they touched: every selection covered the modules whose code or tests changed.
- Dependency cross-check against each module's `build.gradle.kts` and `ci.yml`: the showcase job publishes exactly model, util, mapper, tasty-emitter, compiler-plugin, gradle-plugin, consumer, metadata-frontend, consumer-support, which matches the rules; `kettle-runtime` is not consumed by gradle-plugin or showcase (only by compiler-plugin, testkit tests, coroutines-runtime), which matches its rule; `test-rest` excludes compiler-plugin and gradle-plugin tests, which matches the per-module `src/test` rules.

## Finding (hidden failure)

`kettle-sbt-plugin/**` and `kettle-mill-plugin/**` select `test-gradle-plugin`, but all tests exercising them carry the `external-launcher` tag, which `test-gradle-plugin` excludes (only the nightly `external-tools.yml` passes `-PexternalLaunchers=true`). A broken sbt or mill plugin change therefore passes every PR job. Details and options in `160-03-PROOF-PROCEDURE.md` (F1). Not yet confirmed by a live run.

Minor: only `examples/feature-showcase` has a CI job, so a break in other `examples/*` is never caught, selected or not.

## Not done

Task 1 (post-merge main run record), Task 2 (throwaway PR per area, full-run subset check), Task 3 (nightly record, `160-PROOF.md`, requirement ticks) need real CI and the user's go-ahead. The exact procedure is in `160-03-PROOF-PROCEDURE.md`. REQUIREMENTS.md and ROADMAP.md untouched.
