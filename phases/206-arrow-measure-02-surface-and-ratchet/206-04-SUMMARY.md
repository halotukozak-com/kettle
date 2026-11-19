---
phase: 206-arrow-measure-02-surface-and-ratchet
plan: 04
subsystem: dashboard-pipeline
tags: [arrow, measurement, schema-v2, dashboard]
requirements: [ARROW-02]
status: complete
---

# Phase 206 Plan 04: Schema v2 pipeline Summary (2026-11-19)

No kettle repository file changed (files live under `~/gsd-dashboard`; no PR). Gate: PRs #179, #180, #181 were all merged (verified through `gh pr list`); `arrow-failures.json` mtime was Nov 18 09:54, no other writer active.

## What changed

- `arrow-build.py`: `schema_version: 2`; every lane has `lane, measured, emitted, refused, scalac_failures, runtime_failures` (null with `*_reason` when a helper did not complete, never 0), `surface` (members/ok/failed/unreferenced), `smoke` (packages/ok/threw/linkage/compile_failed/no_candidate); six `build-tool-<tool>-<artifact>` lanes read from `raw/build-tools/*.tsv` (absent file: `measured:false, reason:not-run`; `launcher-missing` kept as its own reason); top-level `exempt` array; the five excluded lanes carry `exempt:true` with their exclusion reason. The two stale not-measured notes are emitted only when the data is absent.
- Raw format additions per module file: `SCALACSUM`, `SCALAC`, `SCALAC_ERROR`, `SMOKESUM`, `SMOKE`, `SMOKE_ERROR` (tab separated). Smoke outcome strings: `ok`, `threw:`, `linkage:`, `compile-failed:`, `no-candidate`. Only `linkage:` is a runtime failure; scalac failures are distinct members over `SCALAC` lines plus smoke `compile-failed:` members.
- `ScratchArrowConsumerDumpTest.kt`: after the existing dump, `DerivedSurfaceScalac` and `DerivedSurfaceSmoke` each run under the 20 minute module bound with their own catch (a helper failure is one `*_ERROR` line, base data and other modules survive). Compile-checked with `:kettle-testkit:compileTestKotlin` in a throwaway worktree of origin/main (BUILD SUCCESSFUL), worktree removed.
- `measure-arrow.sh`: third Gradle invocation (`:kettle-gradle-plugin:test` for the three second-module build-tool classes, `-PexternalLaunchers=true`, `-PsbtLauncher`/`-PmillLauncher` only when found on PATH), tsv copy into `$RAW/build-tools`.
- `server.py` (not in the plan's file list) and `index.html`: the Luki tab lane table gets two columns (`scalac_failures`, `runtime_failures`, `-` for null) and a build-tool block. Backups: `index.before-206.html`, `server.before-206.py`. The running server was not restarted, so the new columns appear only after a restart.

## Fixes found by the first real run (plan 05)

- The dump test must put the kettle-runtime jar on the derive classpath too (without it the first run failed every module with `NoSuchFileException: private`), and helper errors now record the root cause class, message and top frame.
- The Mill test downloads its launcher without following the redirect of the Maven mirror, so `measure-arrow.sh` runs the build-tool invocation with `KETTLE_MAVEN_MIRROR_URL` unset (otherwise Mill is recorded `launcher-missing`).

## Tests

`arrow-scratch/test_arrow_build.py`: 11 new cases (class `SchemaV2Test`) on new fixtures (`fixtures/raw-v2`, `fixtures/modules-v2.txt`); RED first (10 of 19 failed or errored), then 19/19 green; the 8 legacy tests unchanged (43/110 and 23/13 still reproduce). Run command: `python3 -I test_arrow_build.py` (the plan's `python3 -I -m unittest test_arrow_build.py` cannot import the module because `-I` removes the cwd from the path).

## Deviations

- [Rule 3] `server.py` edited: the Arrow tab data comes from `_gaps()`, which passed only emitted/refused per lane.
- [Rule 1] Scalac and runtime causes are in lane key `surface_causes` (kind `scalac` or `runtime`), not in `causes`: `server.py` sums every cause of every counted lane as an Arrow refusal, so mixing them would inflate the refusal counts on the live dashboard. `causes` keeps refusals (now with `kind: "refusal"` and `label`); build-tool lanes keep their causes in `causes` (kind `build-tool`) because their `summary` is empty and the server does not count them.
- Decision `arrow-unmeasured-lanes` was answered `measure-plugin-jars` on 2026-11-16, not the default `keep-exempt` this plan implements. Measuring the two optics plugin jars needs a change to `kettle-testkit/arrow-census-modules.txt` and the probe (in-repo), which this plan must not touch; the five lanes stay exempt. Open for a follow-up.

## Not verified

- The page was not opened in a browser (server not restarted; the JS block passes `node --check`).
- `server.py`'s `_gaps()` was exercised by importing it against the new JSON (239 / 122 totals, 33 module-and-plugin lanes, 6 build-tool entries); the HTTP endpoint itself was not queried.

## Self-Check: PASSED
