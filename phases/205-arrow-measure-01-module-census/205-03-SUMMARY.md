---
phase: 205-arrow-measure-01-module-census
plan: 03
requirements: [ARROW-01]
completed: 2026-11-15
---

# 205-03 Summary: dashboard scratch test and measurement script over all modules

ARROW-01 stays unticked; plan 04 completes it.

## Delivered

- `ScratchArrowConsumerDumpTest.kt` is a `@TestFactory` with one dynamic test per module listed in `-Dkettle.arrowCensus.modules`. Jar selection follows the plan: `<artifact>-jvm-<release>.jar` for `kmp` modules, `<artifact>-<release>.jar` for `jvm-only`.
- A failure or a 20-minute timeout in one module is caught and written as a single `ERROR<TAB><exception class><TAB><first line>` line in that module's file, and the dynamic test is then rethrown so JUnit reports it failed. An unresolved probe is written as `ERROR<TAB>unresolved<TAB>...`. One failing module no longer stops the others.
- `consumer-arrow-core.txt` and `consumer-arrow-fx-coroutines.txt` keep their names and line format.
- `measure-arrow.sh` takes an optional `<git-ref>` (default `origin/main`, fetched only for the default) and exits 2 with a clear message when `arrow-census-modules.txt` is missing at that ref. `GRADLE_EXTRA` is appended to the Gradle command line and `*ArrowCensusWiringTest` joins the consumer `--tests` list.
- The isolation test was written first and was red on the old test (the exception escaped and no `ERROR` line was written), then green after the rewrite.

## Verification run

- `measure-arrow.sh` on `origin/main` produced 26 `consumer-*.txt` files, one per non-excluded census module, none with an `ERROR` line; all dynamic tests passed and the proof tests ran 32 with 0 failures.
- The numbers match the baseline: arrow-core 43 emitted / 110 refused, arrow-fx-coroutines 23 / 13.

## Not covered

- The 20-minute timeout path and a run with `GRADLE_EXTRA=-PkettleArrowRelease=2.2.3` were not exercised.
- `arrow-build.py` does not read the per-module files yet (plan 04).
- The files live outside the repository (`~/gsd-dashboard`), so there is no PR.
