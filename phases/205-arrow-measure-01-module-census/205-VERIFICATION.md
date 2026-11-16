---
phase: 205-arrow-measure-01-module-census
verified: 2026-11-16
status: partial
score: 2/3 roadmap criteria fully verified, 1 with gaps
---

# Phase 205 verification: ARROW-MEASURE-01 module census

Goal: every `io.arrow-kt` module published at the pinned release is listed from Maven metadata and measured by the consumer lane. Verified against `origin/main` (fetched 2026-11-16), `~/gsd-dashboard` and `.planning/`. No Gradle and no full suites were run; the census itself was not re-run.

## Requirement table

| Item | Status | Evidence |
|---|---|---|
| SC1: module list generated from Maven metadata, committed with its release, each module classified | VERIFIED | On main: `.github/scripts/arrow_modules.py` (163 lines), `.github/scripts/test_arrow_modules.py` (21 tests; 21 `def test_`), `kettle-testkit/arrow-census-modules.txt` (`release 2.3.0`, 31 coordinates: 4 excluded for BOM, catalog, compiler-plugin, ksp-plugin, plus `arrow-optics-compose` excluded as `compose-runtime-not-on-maven-central`; the rest `candidate`). `gradle.properties` has `kettleArrowRelease=2.3.0`. Merged by PR #83 (merge `4a3b7337d`, 2026-11-15T15:59Z); all CI checks SUCCESS. `ci.yml` line 66 runs `unittest discover -s .github/scripts`, so the generator tests run in CI. Gap: the Maven fetch itself was not re-run; the committed list was only cross-checked against SUMMARY and 205-MODULES.md. |
| SC2: every in-scope module wired into the consumer lane; legacy arrow-core and arrow-fx-coroutines still report 43/110 and 23/13 | VERIFIED (partly outside the repo) | On main: `kettle-testkit/build.gradle.kts` reads the census file (`arrowCensusModules`, one `arrowCensusProbe-<artifact>` per module, lenient artifact view), `ArrowCensusWiringTest.kt` exists, `kettleArrowCoreProofRelease=2.2.3` and `kettleArrowFxProofRelease=2.3.0` keep the legacy proofs. PR #85 (merge `f1853f991`, 2026-11-15T19:23Z) all CI checks SUCCESS. `measure-arrow.sh`, `ScratchArrowConsumerDumpTest.kt` (dynamic per-module, per-module failure isolation) and `arrow-build.py` exist in `~/gsd-dashboard` (not in the repo, no PR, not versioned). `~/gsd-dashboard/arrow-scratch/test_arrow_build.py` re-run: 8 tests OK. Legacy numbers 43/110 and 23/13 appear in 205-CENSUS.md at measured SHA `152a97f957c334c9ded64052a8ae05d3e44da0b4`, which is an ancestor of `origin/main`; not re-measured by this verification. |
| SC3: per-module table of emitted / refused / front-end diagnostics / skipped / failed, causes grouped with examples; causes outside the known seven listed as NEW with a Phase 214 row | VERIFIED (evidence is a hand-off document) | `205-CENSUS.md` has the table for 26 measured modules plus 5 excluded (totals 236 emitted, 203 refused, 141 diagnostics, 18 skipped, 52 runtime-backing skips, 0 failed), causes with examples per module, and NEW causes (classifier on classpath 72, runtime-backing skips 52). `~/gsd-dashboard/arrow-failures.json` has 33 lanes and a `new_causes` list. 205-CENSUS.md says Phase 214 rows were added; ROADMAP Phase 214 content was not read here. |
| ARROW-01 requirement | VERIFIED (bookkeeping) | ROADMAP.md line 1843 ticks `ARROW-01`; plans 205-01..04 are `[x]`. The Phase 205 line in the phase list (ROADMAP ~811) is still `[ ]`, pending this verification. |

## Gaps and cautions

1. The measurement ran outside the repo (dashboard scripts, scratch test). Only the generator, the census list and the wiring are on main; the census numbers cannot be reproduced from the repository alone, and no CI run executes the census. The dashboard JSON was regenerated on 2026-11-16 11:19, after the recorded census, so it no longer proves the 2026-11-15 numbers by itself; 205-CENSUS.md is the stable record.
2. Not exercised (per 205-03/205-04 summaries): the 20-minute module timeout and a real-module `ERROR` path; only fixtures cover the latter.
3. Two modules' scope is a pending user decision: `arrow-optics-compose` exclusion needs the user's confirmation (decision (b) of v0.32); the lane never measured it.
4. Whether the 72 classifier diagnostics (retrofit 66) are a Kettle gap or a lane classpath gap is undetermined; NEW causes are listed, not analyzed.
5. SUMMARY 205-01 says "27 candidates (22 multiplatform, 5 JVM-only) and 4 exclusions"; the committed file now has 26 candidates and 5 exclusions after the compose change. Consistent with 205-02, not stale evidence, but the 205-01 SUMMARY number is superseded.
6. The proposed-module-list claim "31 coordinates" matches the file (31 lines after the release line).

Status is partial because the repository side (list, pin, wiring, CI) is fully verified on main with green CI, but the measurement and its numbers live only outside the repo and were not independently reproduced.
