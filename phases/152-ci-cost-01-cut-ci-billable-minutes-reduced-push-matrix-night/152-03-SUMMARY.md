# 152-03 Summary

Owner answer to the checkpoint (2026-11-20): `test-kt` (Kotlin 1.9-2.4) and `test-gradle-plugin` move off push to the nightly. Owner also approved fixing the selector gap (`fix-in-152`).

Delta against main b78a5d9f2: the selector already had `EVERYTHING_ON_MAIN` and every non-PR event already selected everything; ci.yml already had `schedule` and `workflow_dispatch`. Missing: an event suffix on the concurrency group and a guard on the gradle-plugin layout assertion in collect-reports.

PR #245 (branch `ci/push-defer-kotlin-lines-and-plugin-to-nightly`, commit fe231f055, open, CI pending at write time):
- `select_tests.py`: `PUSH_DEFERRED` = `test-kt`, `test-gradle-plugin`; push selects everything else; schedule and dispatch select everything; PR selection unchanged. `LICENSE*`, `NOTICE`, `.editorconfig`, `.scalafmt.conf`, `config/**` now select everything on a PR.
- `ci.yml`: concurrency group ends in `-nightly` or `-ci`; the gradle-plugin layout assertion runs only when that job ran.
- `docs/contributing/ci.md`: push skips the two groups; next-day surfacing; on-demand `gh workflow run ci.yml`.
- Tests first (14 red), then green: 170 unit tests, actionlint clean; no Gradle run (reported by the executor).
- Trade-off recorded in the PR body: this narrows what runs on push; the three push Scala legs stay and `build` still compiles every `testKt<N>Classes`.

Hand-back note: the executor's sandbox could not write this file; it was written by the orchestrator from the verified PR.

Status: complete once #245 is merged and main is green.
