---
phase: 147-ci-par-01-parallel-ci-jobs
plan: 01
subsystem: ci
tags: [github-actions, ci, parallelism]
requires: []
provides: [lint, build, test-kt matrix, test-default, collect-reports jobs]
key-files:
  modified: [.github/workflows/ci.yml]
requirements: [CI-PAR-01]
status: complete (gate PASS, 147-01-GATE-EVIDENCE.md)
---

# Phase 147 Plan 01: split ci.yml into parallel jobs Summary

ci.yml now runs `lint`, `build` (compile only), `test-kt` (6 Kotlin lines x Scala matrix) and `test-default` concurrently after `matrix`, with `collect-reports` re-publishing the canonical `test-reports-scala-<ver>` artifact.

## Task 1 findings (read-only, no scratch file kept)
- `registerKotlinLineTestTask` creates plain Gradle source sets `mainKt<line>` / `testKt<line>`, so the java plugin's lifecycle tasks are `mainKt<line>Classes` and `testKt<line>Classes` (compile tasks `compileMainKt<line>Kotlin`, `compileTestKt<line>Kotlin`). `testKt<line>Classes` pulls in the main compilation through `associateWith`. The build job uses `:kettle-compiler-plugin:testKt19Classes ... testKt24Classes`.
- setup-gradle caching: the docs could not be fetched (no WebFetch or ctx7 available). The conclusion is from prior knowledge, UNVERIFIED. The key is per workflow/job/matrix, with restore keys falling back to workflow level and then the bare prefix, so read-only jobs in another job id can restore a writer's cache. By default only the default branch writes. Conclusion used: "readers can restore writer cache".

## Task 2 result
Jobs: `matrix` (unchanged), `lint` (the four assertion steps verbatim, read-only cache, no stagger), `build` (`assemble testClasses` plus the six `testKt<N>Classes`, `--continue`, stagger kept, cache writer on master/main), `test-kt` (matrix scala x kt 19-24, `testKt<N> --continue`, uploads `reports-test-kt<N>-scala-<v>`, read-only cache), `test-default` (`build --continue`, scala-cli plus feature-showcase kept, stagger, cache writer on master/main, uploads `reports-test-default-scala-<v>`), `collect-reports` (needs matrix, test-default, test-kt; `if: !cancelled()`; downloads `reports-*-scala-<v>` with merge-multiple into `collected`, asserts `collected/kettle-compiler-plugin/build/reports/tests/test`, uploads `collected` as `test-reports-scala-<v>`).
The arrow-showcase step was already removed in f4725a92, so only the feature-showcase remains in test-default.
Validated: YAML parses, six jobs, needs/artifact names consistent, `--continue` in 3 Gradle test steps, exactly one upload named `test-reports-scala-`, `git diff --stat` touches only ci.yml. Not run: any Gradle or CI.

## Task 3: gate closed, VERDICT PASS (see 147-01-GATE-EVIDENCE.md; CI run 42853684303 vs 42812021957)
Structure identical, 8 of 12 modules identical, every remaining case difference traced to test-source changes between the shas (0 unexplained), fixture count reconciles exactly (261 -> 417 PluginDeriveFixtureFactoryTest cases = 261 -> 417 fixture dirs). setup-gradle docs conclusion is now confirmed from logs: read-only jobs restore from restore-key hits. The original steps are kept below for reference.
After the orchestrator pushes the commit containing ci.yml and the run completes:
1. `gh run list --workflow CI --branch master --json databaseId,headSha,status,conclusion --limit 20` -> NEW = newest completed run whose headSha contains the ci.yml commit; OLD = newest completed run before it with the single old `build` job (artifact of the same name).
2. `gh run view <NEW> --json jobs`: confirm lint, build, test-kt x6, test-default, collect-reports exist, ran concurrently, and collect-reports succeeded.
3. For each of NEW, OLD, with fresh empty dirs `$D/new` and `$D/old`: `gh run download <id> -n test-reports-scala-3.9.0 -D $D/<new|old>` (use the real version from gradle.properties kettleScalaLatestVersion).
4. For module in kettle-compiler-plugin kettle-testkit kettle-tasty-emitter: `python3 -I -B .planning/phases/140-fixture-02b-closing-final-re-grep/scripts/html_cases.py "$D/new/$module" | LC_ALL=C sort > new-$module.cases`, the same for old, then `diff`. Differences must be explained by `git diff --name-only <oldsha>..<newsha> -- '*/src/test'`.
5. Record per-job wall times, total vs old total, setup-gradle cache hit/miss lines (writer build/test-default vs read-only lint/test-kt), and write 147-01-GATE-EVIDENCE.md with `CI run: <id> sha: <40-hex>`, `OLD run: <id> sha: <40-hex>`, `VERDICT: PASS|FAIL`.
Note: the old artifact also contained testKt* report dirs; html_cases.py reads only the `test` task dir by default, so parity holds on that dir.

## Deviations
None to the YAML design. Task 1 notes were not kept as a file (plan says not an output); task-1 cache conclusion is unverified (docs unreachable).

## Risks
- Cache: if restore keys do not reach across job ids, test-kt legs run cache-cold (slower, not wrong). Check logs in the gate.
- Branch protection referencing `build (Scala 3 3.9.0)`: that check now means compile-only; test-default is a new required-check name to add.
- Six kt legs plus others on shared runner quota may queue.
- If `kettle-compiler-plugin:test` crashes entirely, collect-reports' layout guard fails (reporting job only).
- `build` and `test-default` do not depend on each other; the fast build is a signal, not a gate.
- `testKt<N>Classes` task names inferred from Gradle source-set conventions, not run; if wrong, the build job fails fast on first CI run.
