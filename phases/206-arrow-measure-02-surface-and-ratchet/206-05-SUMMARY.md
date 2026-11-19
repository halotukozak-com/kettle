---
phase: 206-arrow-measure-02-surface-and-ratchet
plan: 05
subsystem: measurement
tags: [arrow, measurement, ratchet, dashboard]
requirements: [ARROW-02]
status: task-1-complete, task-2-skipped-by-decision
---

# Phase 206 Plan 05: Full measurement Summary (2026-11-19)

## Task 1: full run and record (done)

- One full `measure-arrow.sh` run on `origin/main` `380414222500097113ffa103fb73812143650f0c`, Arrow 2.3.0: `~/gsd-dashboard/arrow-failures.json` is schema version 2 with 26 measured module lanes, `plugin-source`, `proof-tests`, six build-tool lanes (all ok: Gradle, sbt, Mill on arrow-core and arrow-fx-coroutines) and 5 `exempt` entries. Previous JSON backed up as `arrow-failures.before-206.json.bak1`.
- Totals (consumer lanes): emitted 239, refused 122, scalac failures 77, runtime failures 1; smoke 41 packages: ok 16, linkage 1, no-candidate 24. arrow-collectors scalac failures are `null` (scalac assertion `Bad superClass for class Collectors`), not 0.
- Full record, causes, NEW-causes table and questions: `206-SURFACE.md`. Spot check of three modules against the raw dump matches (recorded there). Earlier runs of the script in this session (first two aborted by scratch-test defects, third measured `f68dc6b30` with identical totals) are described in the 206-04 summary.
- Refusal columns differ from the 2026-11-15 census (203 to 122); attributed in `206-SURFACE.md` to the value-class, reified-default and extension-property commits by `git log`; per-module split not re-verified; arrow-core 44 to 43 against the previous JSON unexplained.

## Task 2: snapshot generator (skipped)

Decision `arrow-ratchet-location` was answered `dashboard-only` on 2026-11-16 (checked in `decisions.json`, not modified), so no `arrow_ratchet_snapshot.py`, no `kettle-testkit/arrow-ratchet.json` and no PR. CI cannot enforce the ratchet; the baseline is the dashboard JSON only.

## Deviations

- [Rule 1] Two scratch-test defects fixed (kettle-runtime jar on the derive classpath; unwrapped helper root cause), and the Mill redirect workaround in `measure-arrow.sh`; see the 206-04 summary.
- Decision `arrow-unmeasured-lanes` is `measure-plugin-jars`, not the plan default; the five lanes stayed exempt (needs in-repository module list change). Open question Q-D in `206-SURFACE.md`.

## Not verified

- The derived output of the scalac failures was not inspected (derived jars are not kept by the script); classification in `206-SURFACE.md` is by error text and marked probable.
- The reason each of the 24 no-candidate packages has no representative is not in the dump.
- The Arrow tab was not opened in a browser.

## Self-Check: PASSED
