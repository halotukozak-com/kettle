---
phase: 205-arrow-measure-01-module-census
plan: 04
requirements: [ARROW-01]
completed: 2026-11-15
---

# 205-04 Summary: one lane per module, census run, per-module table

ARROW-01 is ticked (its requirement line lives in the "v0.32 Requirements" list of ROADMAP.md; REQUIREMENTS.md holds no ARROW rows and is unchanged). All plans 205-01..04 are done.

## Delivered (outside the repository, `~/gsd-dashboard`)

- `arrow-build.py` takes the census list as a fifth argument and builds one lane per coordinate: 31 coordinates give 31 consumer lanes (26 measured, 5 excluded with their reason) plus `plugin-source` and `proof-tests`, 33 lanes. Legacy ids `consumer-arrow-core`, `consumer-arrow-fx`, `plugin-source`, `proof-tests` and their summary keys are kept; titles take the release from the raw `LANE` line. A coordinate without a raw file fails the build naming it; an `ERROR` raw file becomes an unmeasured lane with the error as reason. The stale "other modules are not wired" note is replaced by the list of unmeasured modules (none this run).
- Unknown labels become causes with `status: "new"` and a top-level `new_causes` list. Beyond the plan's Kettle-construct labels, front-end reasons other than the extension-property one and the runtime-backing `SKIP` lines are grouped as NEW causes too, because the census otherwise had no name for them (the legacy lanes arrow-core and arrow-fx are unaffected: their numbers are unchanged).
- Fixed a baseline bug found on the way: the plugin lane regex required a `; tracked as ...` suffix the compiler plugin no longer prints, so the whole lane collapsed into one `-` cause of 104; it is back to value-class 92, reified 9, value-class-ctor 2, sealed-child 1.
- `measure-arrow.sh` now passes the census list to `arrow-build.py` (it was not passed after plan 205-03, so the first run crashed at the build step; the Gradle dumps themselves were fine).
- `arrow-scratch/test_arrow_build.py` (8 tests, `python3 -I test_arrow_build.py`) with fixtures in `arrow-scratch/fixtures/` (the two real legacy dumps, synthetic unknown label, ERROR module, excluded entry, a real plugin excerpt, a copy of the census list). Red before the script change (3 failures, 2 errors), green after.
- `205-CENSUS.md`: per-module table, causes with examples, NEW causes, spot checks, and the final-scope question put to the user.

## Census run

Measured SHA `152a97f957c334c9ded64052a8ae05d3e44da0b4` (origin/main), `~/.kettle/consumer-cache` cleared first, Arrow 2.3.0 for every census module. 26 measured modules, none with an `ERROR` line; totals 236 emitted, 203 refused, 141 front-end diagnostics, 18 classes skipped, 52 runtime-backing skips; proof tests 32 run, 0 failed.

Legacy-lane check at the same SHA with `GRADLE_EXTRA=-PkettleArrowRelease=2.2.3`: arrow-core 43 emitted / 110 refused, and the raw dump is byte-identical (except the `LANE` line) to the 2026-11-15 dump of `f62c58ee1`, so there is no difference to attribute. arrow-core at 2.3.0 also gives 43 / 110 with identical lines. arrow-fx-coroutines at 2.3.0 gives 23 / 13, as before.

## NEW causes

No Kettle construct label beyond the known seven. NEW: front-end unresolved classifier / supertype classifier on the classpath (72: retrofit 66, arrow-functions 3, fx-stm 2, resilience 1) and runtime-backing skips (52: signature mismatch 49, missing host member 3). Rows are in ROADMAP Phase 214 and `214-CONTEXT.md`; none were turned into code.

## Not covered

- The 20-minute module timeout path and the `ERROR`-line path on a real module were not exercised by the run (no module failed); the `ERROR` path is covered by a fixture only.
- Whether the classifier diagnostics are a Kettle gap or a lane classpath gap is not determined.
- The dashboard server needed no restart (it reads the JSON per request); the page was not opened in a browser, only the `/api/x/arrow` JSON was fetched.
- Phase 205 itself is not ticked in the ROADMAP phase list (phase verification is separate).
- `kettle-testkit` and the kettle source tree were not touched; no PR.
