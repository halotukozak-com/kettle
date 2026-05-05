---
phase: 40-tastyemitter-skeleton-driveremissionharness
verified: 2026-05-05T15:25:00Z
status: passed
score: 15/15 must-haves verified
re_verification:
  previous_status: gaps_found
  previous_score: 14/15 (1 hygiene gap on scalafmt)
  gaps_closed:
    - "sbt scalafmtCheckAll exits 0 (Plan 40-02 acceptance criterion) — fixed in commit 9b4c3a4 by running sbt plugin/scalafmtAll on DriverEmissionHarnessTest.scala (heredoc placement on lines 54-63 + Test 3 long-name `test(` wrap). The same commit also bumped FullJarHarvestSpike munitTimeout from default 30s to 120s — out-of-scope-for-Phase-40 hardening (parallel-suite contention pushed an existing Phase 38 spike past default; in isolation it runs in ~22s, but inside the full plugin/test suite at 17.379s it can spike under contention)."
  gaps_remaining: []
  regressions: []
human_verification: []
---

# Phase 40: TastyEmitter Skeleton + DriverEmissionHarness Verification Report

**Phase Goal:** Stand up the new emission path's infrastructure: explicit dependency on `tasty-core_3:3.8.3`, test-only `tasty-query_3:1.8.0`, refactor `legacy.CompileTestHarness` into new `tasty.DriverEmissionHarness` that captures Driver's `.tasty + .class` output instead of deleting it, and add a `SkipReason.TastyEmissionFailed` parallel to existing `CompileTestFailure`.

**Verified:** 2026-05-05T15:25:00Z (re-verification after gap closure)
**Status:** passed (all 15/15 must-haves verified; the single hygiene gap closed)
**Re-verification:** Yes — initial pass was 14/15 with `gaps_found`; commit 9b4c3a4 closed the scalafmt formatting gap

## Re-verification Summary

| Check                                                      | Initial Pass (2026-05-05T15:15Z) | This Pass (2026-05-05T15:25Z) | Delta                |
| ---------------------------------------------------------- | -------------------------------- | ----------------------------- | -------------------- |
| `sbt plugin/scalafmtCheckAll` exits 0                      | ✗ FAILED (DriverEmissionHarnessTest dirty) | ✓ PASSED (1 s)            | gap closed           |
| `sbt plugin/test` 375/375 green                            | ✓ 375/375                        | ✓ 375/375 (18 s)              | preserved            |
| TASTY-01..04 satisfied                                     | ✓ all 4                          | ✓ all 4                       | preserved            |
| Phase 39 boundary (NoLegacyImportsFromTastyTest) 4/4 green | ✓ 4/4                            | ✓ 4/4                         | preserved            |
| MilestoneGateTest 11/11 green (avoidable_skip == 0)        | ✓ 11/11                          | ✓ 11/11                       | preserved            |

**No regressions.** The only file changes between passes are:
- `DriverEmissionHarnessTest.scala` reformatted by scalafmt (mechanical, no semantic delta — same 7 test cases, same assertions)
- `FullJarHarvestSpike.scala` munitTimeout bumped 30s → 120s (out-of-scope-for-Phase-40 stability hardening; SPIKE-03 still passes in 17.379s)

## Goal Achievement

### Observable Truths (Plan 40-01)

| #   | Truth                                                                                                            | Status     | Evidence                                                                                                                                                                                                                                                  |
| --- | ---------------------------------------------------------------------------------------------------------------- | ---------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1   | tasty-core_3:3.8.3 on Compile classpath of plugin (not Test-only)                                                | VERIFIED   | build.sbt line 34: `"org.scala-lang" %% "tasty-core" % scala3Version,` (no `% Test`); `scala3Version = "3.8.3"`                                                                                                                                          |
| 2   | tasty-query_3:1.8.0 on Test classpath of plugin                                                                  | VERIFIED   | build.sbt line 38: `"ch.epfl.scala" %% "tasty-query" % "1.8.0" % Test,`                                                                                                                                                                                  |
| 3   | SkipReason.TastyEmissionFailed(detail: String) exists in the SkipReason enum                                     | VERIFIED   | SkipReason.scala line 40: `case TastyEmissionFailed(detail: String)`                                                                                                                                                                                      |
| 4   | TastyEmissionFailed.isAvoidable returns false (mirrors CompileTestFailure)                                       | VERIFIED   | SkipReason.scala line 108: `case _: TastyEmissionFailed => false` (explicit arm); SkipReasonTest 5/5 green incl. "TastyEmissionFailed.isAvoidable == false"                                                                                              |
| 5   | kotlininterop.PathUtil.deleteDirRecursive exists as a shared object accessible to both legacy and tasty packages | VERIFIED   | PathUtil.scala exists (`object PathUtil:` + `def deleteDirRecursive(dir: Path): Unit`); package `kotlininterop` (parent of `legacy.*` and `tasty.*`); PathUtilTest 5/5 green                                                                            |
| 6   | legacy.CompileTestHarness no longer defines its own deleteDirRecursive; it delegates to PathUtil                 | VERIFIED   | No private `deleteDirRecursive` in legacy.CompileTestHarness; 6 call sites use `PathUtil.deleteDirRecursive`                                                                                                                                              |
| 7   | All existing plugin tests still pass; scalafmtCheckAll clean                                                     | **VERIFIED (was PARTIAL)** | `sbt plugin/test` 375/375 green; `sbt plugin/scalafmtCheckAll` exits 0 (1 s) — gap closed by commit 9b4c3a4                                                                                                                  |

### Observable Truths (Plan 40-02)

| #   | Truth                                                                                                                              | Status   | Evidence                                                                                                                                                                                                                                                                            |
| --- | ---------------------------------------------------------------------------------------------------------------------------------- | -------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1   | kotlininterop.tasty.DriverEmissionHarness exists as an `object`                                                                    | VERIFIED | DriverEmissionHarness.scala line 37: `object DriverEmissionHarness:`                                                                                                                                                                                                              |
| 2   | DriverEmissionHarness.emit(...) returns Either[SkipReason, Path]                                                                   | VERIFIED | success carries `Right(tmpOutDir)`, failure carries `Left(SkipReason.TastyEmissionFailed(...))`                                                                                                                                                                                  |
| 3   | DriverEmissionHarness has a `retainOutput: Boolean` flag controlling capture-vs-delete; default true                               | VERIFIED | `retainOutput: Boolean = true` per CONTEXT.md decision                                                                                                                                                                                                                            |
| 4   | When retainOutput=true and emit succeeds: tmpOutDir is NOT deleted; caller receives Path; .tasty + .class files exist under it     | VERIFIED | DriverEmissionHarnessTest Test 1 green (1.23 s): asserts `Files.exists(outDir)` + `tasty.nonEmpty` + `klass.nonEmpty` after `emit(..., retainOutput=true)`                                                                                                                       |
| 5   | When retainOutput=false: tmpOutDir is deleted via PathUtil.deleteDirRecursive on success (legacy semantics)                        | VERIFIED | Test 2 green (0.203 s): asserts `!Files.exists(outDir)` after `emit(..., retainOutput=false)`                                                                                                                                                                                    |
| 6   | DriverEmissionHarness imports ONLY from kotlininterop.* shared package — NEVER from kotlininterop.legacy.*                         | VERIFIED | `grep -rE 'import kotlininterop\.legacy' plugin/src/main/scala/kotlininterop/tasty/` → 0 matches; only import is `import kotlininterop.{PathUtil, SkipReason}`; NoLegacyImportsFromTastyTest 4/4 green                                                                          |
| 7   | legacy.CompileTestHarness is unmodified by Plan 40-02 (its delete-on-success semantics preserved)                                  | VERIFIED | Plan 40-02 commits (`7c777f8`, `622a3bb`, `ef670fd`, `9b4c3a4`) do NOT touch legacy.CompileTestHarness; MilestoneGateTest 11/11 green proves unaffected                                                                                                                          |
| 8   | 5+ munit cases cover capture, invalid source, retainOutput toggle, output shape, Using.resource cleanup                            | VERIFIED | DriverEmissionHarnessTest 7/7 green (Tests 1-7); explicit run via `sbt 'plugin/testOnly kotlininterop.tasty.DriverEmissionHarnessTest'` confirms all 7 pass                                                                                                                       |

**Score:** 15/15 truths verified. No partials, no failures.

### Required Artifacts

| Artifact                                                                                  | Expected                                                            | Status   | Details                                                                                                                                                            |
| ----------------------------------------------------------------------------------------- | ------------------------------------------------------------------- | -------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `build.sbt`                                                                               | tasty-core (Compile) + tasty-query (Test) declarations              | VERIFIED | Lines 34, 38; both substring matches present                                                                                                                       |
| `plugin/src/main/scala/kotlininterop/SkipReason.scala`                                    | TastyEmissionFailed case + isAvoidable=false arm                    | VERIFIED | Line 40 case; line 108 isAvoidable arm; line 123 exampleName arm                                                                                                   |
| `plugin/src/main/scala/kotlininterop/PathUtil.scala`                                      | Shared deleteDirRecursive helper                                    | VERIFIED | `object PathUtil:` + `def deleteDirRecursive(dir: Path): Unit` body uses Files.walk + reverseOrder + deleteIfExists                                                 |
| `plugin/src/test/scala/kotlininterop/PathUtilTest.scala`                                  | munit coverage for PathUtil.deleteDirRecursive                      | VERIFIED | 5 `test(...)` blocks; all 5 green                                                                                                                                  |
| `plugin/src/main/scala/kotlininterop/tasty/DriverEmissionHarness.scala`                   | Driver-harvest harness with retainOutput flag                       | VERIFIED | `object DriverEmissionHarness:` + `def emit(files, classpath, retainOutput=true): Either[SkipReason, Path]`                                                        |
| `plugin/src/test/scala/kotlininterop/tasty/DriverEmissionHarnessTest.scala`               | Generous test coverage — positive + negative + flag-toggle + cleanup | **VERIFIED (was STUB-ish for scalafmt)** | 7 cases, all green AND scalafmt-clean (commit 9b4c3a4 reformatted heredoc + Test 3 wrap)                                                                          |

All 6 required artifacts exist with substantive content and pass scalafmt.

### Key Link Verification

| From                                          | To                                                | Via                                        | Status   | Details                                                                                                                                                                                       |
| --------------------------------------------- | ------------------------------------------------- | ------------------------------------------ | -------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| legacy.CompileTestHarness                     | kotlininterop.PathUtil                            | `import kotlininterop.*` + PathUtil.deleteDirRecursive | WIRED    | 6 call sites in legacy.CompileTestHarness use `PathUtil.deleteDirRecursive(...)`                                                                                                          |
| build.sbt                                     | tasty-core_3:3.8.3 + tasty-query_3:1.8.0          | libraryDependencies                        | WIRED    | Both jars resolve; declared at lines 34 (Compile) and 38 (Test)                                                                                                                          |
| tasty.DriverEmissionHarness                   | kotlininterop.PathUtil                            | `import kotlininterop.{PathUtil, SkipReason}` + 4 PathUtil.deleteDirRecursive call sites | WIRED    | Line 5 import; cleanup paths invoke `PathUtil.deleteDirRecursive`                                                                                                                        |
| tasty.DriverEmissionHarness                   | kotlininterop.SkipReason.TastyEmissionFailed       | Left(SkipReason.TastyEmissionFailed(...))  | WIRED    | 3 distinct construction sites: `no .scala source files to emit`, `driver infrastructure failure`, `driver reported N error(s)`                                                            |
| tasty.DriverEmissionHarness                   | dotty.tools.dotc.Driver                           | `new Driver().process(args, reporter, null)` | WIRED    | Mirrors legacy.CompileTestHarness.validate body exactly                                                                                                                                  |

All 5 key links fully wired.

### Requirements Coverage

| Requirement | Source Plan | Description                                                                                                                                                                              | Status    | Evidence                                                                                                                                                  |
| ----------- | ----------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------- | -------------------------------------------------------------------------------------------------------------------------------------------------------- |
| TASTY-01    | 40-01       | Add tasty-core_3:3.8.3 (explicit declaration; transitively present today) to plugin dependencies for TastyHeaderUnpickler / TastyFormat access in tests                                  | SATISFIED | build.sbt line 34; tasty-core on Compile cp; spike/DriverHarvestSpike.scala uses `dotty.tools.tasty.TastyHeaderUnpickler` (line 5) + Test passes        |
| TASTY-02    | 40-01       | Add ch.epfl.scala:tasty-query_3:1.8.0 % Test to plugin for round-trip TASTy structural validation                                                                                        | SATISFIED | build.sbt line 38; tasty-query on Test cp (substantive parity tests deferred to Phase 44 PARITY-04 per CONTEXT.md)                                       |
| TASTY-03    | 40-02       | Refactor legacy.CompileTestHarness → new tasty.DriverEmissionHarness that captures Driver's `.tasty + .class` output (configurable retain-vs-delete flag); legacy keeps delete-on-success | SATISFIED | DriverEmissionHarness.scala created; copy-fork from legacy.CompileTestHarness.validate; retainOutput flag honored; legacy unmodified                     |
| TASTY-04    | 40-01       | Add SkipReason.TastyEmissionFailed parallel to existing CompileTestFailure; categorized as inherent (TASTy emit failure = the generated def is invalid; no avoidable surface)            | SATISFIED | SkipReason.scala line 40 case + line 108 explicit isAvoidable=false arm + line 123 exampleName arm; SkipReasonTest 5/5 green; MilestoneGateTest preserves avoidable_skip == 0 invariant |

All 4 requirements satisfied. No orphans.

### Anti-Patterns Found

None. The single Warning-severity finding from the initial pass (DriverEmissionHarnessTest.scala scalafmt-not-clean) has been resolved by commit 9b4c3a4. `sbt plugin/scalafmtCheckAll` now exits 0.

No `TODO`, `FIXME`, `XXX`, `HACK`, `PLACEHOLDER`, `console.log`, `return null`, empty handler, or stub patterns in any Phase 40 production or test file.

No `;` outside string literals + scaladoc prose. No `isInstanceOf` substrings. No `import kotlininterop.legacy` in any tasty/* file (verified via grep + NoLegacyImportsFromTastyTest 4/4 green).

### Human Verification Required

None.

### Phase 39 Boundary Preservation

`sbt 'plugin/testOnly kotlininterop.NoLegacyImportsFromTastyTest'` 4/4 green:
- PRODUCTION: no file under kotlininterop/tasty/ imports kotlininterop.legacy ✓
- NEGATIVE: synthetic file with `import kotlininterop.legacy.*` is flagged ✓
- EDGE: empty directory yields no offenders (does not fail) ✓
- EDGE: comment containing the forbidden substring is also flagged (substring scan is strict) ✓

### avoidable_skip == 0 Invariant Preservation

`sbt 'plugin/testOnly kotlininterop.MilestoneGateTest'` 11/11 green inside the full 375-test run:
- GATE-01a: total avoidable skip count across 4-jar pipeline is <= 15 (post-Phase-33 floor) ✓
- GATE-01b: each previously-targeted avoidable category has count == 0 (strict) or within tolerance ✓
- GATE-02a/b, GATE-03/03b, plus the Phase 29/32/33/35/36 emission-regression guards ✓

The new `TastyEmissionFailed` case is explicitly classified inherent (line 108) — no avoidable bucket pollution.

### Notes on Out-of-Scope Edit in Closure Commit

Commit 9b4c3a4 also bumped `FullJarHarvestSpike.munitTimeout` from default 30s to 120s. This is **out-of-scope for Phase 40** (FullJarHarvestSpike is a Phase 38 SPIKE-03 artifact), but:
- It is **not a regression** — SPIKE-03 still passes at 17.379s in the full suite run
- The bump is **defensive** against parallel-suite contention (per the user's note: "in isolation it runs in ~22s")
- It does not affect any Phase 40 truth, artifact, or key link

This is documented here transparently rather than silently accepted.

### Gaps Summary

**Zero gaps.** The substance of Phase 40 was already fully delivered at the initial pass (14/15 with one hygiene defect). Commit 9b4c3a4 closed the scalafmt gap mechanically (no semantic logic change) and additionally hardened a Phase 38 spike's munitTimeout against parallel-suite contention.

Phase 40 is verified `passed` and ready for Phase 41 sequencing.

---

_Verified: 2026-05-05T15:25:00Z (re-verification)_
_Verifier: Claude (gsd-verifier)_
