---
phase: 41-dual-emit-wiring-in-generatormain
plan: 03
subsystem: sbt+tasty
tags: [dual-emit, sbt-task, unmanaged-classpath, tasty, relocation, generator-main, dual-03]
requires:
  - phase: 41-02
    provides: TastyEmitter.emitAll + GeneratorMain emitMode branch (Tasty / Both arms)
  - phase: 41-01
    provides: kotlininterop.tasty.EmitMode (sys-prop parser)
  - phase: 40-02
    provides: kotlininterop.tasty.DriverEmissionHarness.emit (Either[SkipReason, Path] capture-mode)
provides:
  - sbt taskKey `generateKotlinTastyArtifacts` parallel to `generateKotlinExtensions`
  - example/Compile/unmanagedClasspath wiring for the Tasty artifact directory
  - GeneratorMain.relocateCaptures private helper — copies temp .tasty + .class captures into outputDir, deletes temp dirs
  - kotlininterop.testutil.JvmGlobalLock — shared cross-suite lock for stderr/sys.props serialization
  - 4 net new munit tests (SbtTastyTaskSmokeTest)
affects:
  - 42 (wrapper-extension two-phase emit may revise outputDir semantics for wrappers)
  - 44 (PARITY-04 round-trip on captured .tasty files reads from outputDir produced by this task)
  - 45 (cutover criterion will flip the default; this task body shape stays as-is)
tech-stack:
  added: []
  patterns:
    - "sbt task body: forked JVM with -DkotlinInteropEmitMode=Tasty, captures relocated by GeneratorMain into stable outputDir"
    - "unmanagedClasspath wiring uses static outputDir path (NOT task value) to avoid cyclic reference: unmanagedClasspath ← Compile/dependencyClasspath ← generateKotlinTastyArtifacts"
    - "Walk-and-copy relocation: Files.walk over each Right(tempDir); Files.copy with REPLACE_EXISTING; PathUtil.deleteDirRecursive afterwards"
    - "Shared JvmGlobalLock for cross-suite stderr/sys.props serialization — promoted from per-suite Object() locks (Plan 41-01 escape hatch)"
    - "Smoke test exercises runtime contract at TWO levels: log-line (GeneratorMain.main) + file-level (DriverEmissionHarness.emit on classloader-derived cp)"
key-files:
  created:
    - plugin/src/test/scala/kotlininterop/SbtTastyTaskSmokeTest.scala
    - plugin/src/test/scala/kotlininterop/testutil/JvmGlobalLock.scala
  modified:
    - build.sbt (taskKey + body + unmanagedClasspath wiring)
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala (relocateCaptures helper + Tasty/Both arm calls + log-line update)
    - plugin/src/test/scala/kotlininterop/DualEmitWiringTest.scala (use shared JvmGlobalLock)
    - plugin/src/test/scala/kotlininterop/GeneratorMainEmitModeReadTest.scala (use shared JvmGlobalLock)
    - plugin/src/test/scala/kotlininterop/tasty/EmitModeTest.scala (use shared JvmGlobalLock)
key-decisions:
  - "unmanagedClasspath points at static outputDir (NOT generateKotlinTastyArtifacts.value) — avoids cyclic reference auto-detected by sbt at reload time"
  - "GeneratorMain.relocateCaptures stays private — the sbt task body returns Seq[File] computed via filesystem walk (`(outputDir ** \"*.tasty\").get ++ (outputDir ** \"*.class\").get`), not via direct API exposure"
  - "Relocation walks each Right(tempDir) via Files.walk; preserves package directory structure via tempDir.relativize(src); deletes temp dirs via PathUtil.deleteDirRecursive after copy"
  - "Promoted per-suite Object() locks to shared kotlininterop.testutil.JvmGlobalLock — applied to all 4 affected suites (EmitModeTest, GeneratorMainEmitModeReadTest, DualEmitWiringTest, SbtTastyTaskSmokeTest); fixes parallel-execution races between suites"
  - "Smoke test uses two-level strategy: log-line assertions (resilient to in-process Predef cp conflicts) + DriverEmissionHarness direct calls on classloader-derived cp (mirrors DriverEmissionHarnessTest pattern). Forked-JVM file-level case verified out-of-band via `sbt show example/generateKotlinTastyArtifacts`."
  - "Empty Seq[File] is permitted as a valid task return value — Phase 41-03 only stands up the wiring; Phase 42+ expands TASTy coverage. CONTEXT.md confirms: 'informational, non-gating'."
patterns-established:
  - "Pattern: parallel sbt task — taskKey declared at top level alongside existing generateKotlinExtensions; body inside example settings block; both run together during dual-emit transition until Phase 45 cutover"
  - "Pattern: cyclic-reference-safe unmanagedClasspath wiring — Attributed.blank(<static dir>) avoids the dependencyClasspath ← task-that-reads-dependencyClasspath cycle"
  - "Pattern: capture relocation — GeneratorMain.relocateCaptures uses Files.walk + Files.copy + PathUtil.deleteDirRecursive; preserves relative package directory via tempDir.relativize"
  - "Pattern: shared JvmGlobalLock — single object at kotlininterop.testutil for all suites that mutate JVM-global state (System.err, sys.props); supersedes per-suite private Object() locks"
requirements-completed: [DUAL-03]
metrics:
  duration: "14m 17s"
  completed: "2026-05-06T09:44:24Z"
  task_count: 3
  file_count: 7
  test_count_baseline: 403
  test_count_after: 407
  test_count_added: 4
---

# Phase 41 Plan 03: generateKotlinTastyArtifacts sbt Task + unmanagedClasspath Wiring + Capture Relocation Summary

**Parallel sbt taskKey `generateKotlinTastyArtifacts` standing alongside the existing `generateKotlinExtensions`, with `Compile / unmanagedClasspath` wiring and a `GeneratorMain.relocateCaptures` helper that lifts captured TASTy artifacts from `DriverEmissionHarness` temp dirs into a stable, sbt-visible outputDir — closes DUAL-03.**

## Performance

- **Duration:** 14m 17s (start `2026-05-06T09:30:07Z`, end `2026-05-06T09:44:24Z`)
- **Plugin test count:** 403 → 407 (+4 net new SbtTastyTaskSmokeTest cases; 0 regressions)
  - +4 SbtTastyTaskSmokeTest cases:
    - DriverEmissionHarness.emit produces ≥1 .class in captured outDir (relocation source)
    - DriverEmissionHarness.emit produces ≥1 .tasty in captured outDir (relocation source)
    - Tasty mode log line confirms relocation count is reported
    - Two consecutive Tasty-mode runs to different outputDirs both emit relocation log line
- **MilestoneGateTest:** 11/11 still green (default Source mode unchanged; ≥2000 generated methods preserved)
- **NoLegacyImportsFromTastyTest:** 4/4 still green (Phase 39 boundary preserved; testutil/ has no legacy imports)
- **`sbt show example/generateKotlinTastyArtifacts`:** returns non-empty Seq[File] of .class + .tasty artifacts (visual verification of forked-JVM happy path)
- **`sbt show example/Compile/unmanagedClasspath`:** includes `example/target/kotlin-interop-tasty`
- **Two auto-fixes during execution (one cyclic-reference fix, one cross-suite race fix). Both folded into their parent task commits.**

## Accomplishments

1. **GeneratorMain.relocateCaptures** (`plugin/src/main/scala/kotlininterop/GeneratorMain.scala`):
   - New private helper: walks each `Right(tempDir)` from `TastyEmitter.emitAll`, copies regular files into `outputDir` preserving package-relative paths, deletes the temp dir afterwards via `PathUtil.deleteDirRecursive`.
   - Tasty arm log line updated: `[kotlin-interop] TASTy mode: $tastyEmitted emitted, $tastySkipped skipped, ${relocated.size} files relocated to ${outputDir.getAbsolutePath}`
   - Both arm prints divergence-report THEN appends: `[kotlin-interop] Both mode: ${relocated.size} TASTy files relocated to ${outputDir.getAbsolutePath}`
   - Failed (`Left`) results skipped — failure already surfaced via TastyEmitter log or divergence-report.

2. **build.sbt: `generateKotlinTastyArtifacts` taskKey + body + unmanagedClasspath wiring** (`build.sbt`):
   - New top-level `val generateKotlinTastyArtifacts = taskKey[Seq[File]](...)` declaration immediately after the existing `generateKotlinExtensions` taskKey.
   - Task body inside `example` project settings: forks JVM with `-DkotlinInteropEmitMode=Tasty`, runs `kotlininterop.GeneratorMain` with same `pluginJar +: kotlinJars` cp shape as the existing source-gen task, returns `((outputDir ** "*.tasty").get ++ (outputDir ** "*.class").get).toSeq`.
   - `Compile / unmanagedClasspath += Attributed.blank((Compile / target).value / "kotlin-interop-tasty")` — points at the static outputDir to avoid the cyclic reference detected at first sbt-reload attempt (see Decisions below).
   - Existing `generateKotlinExtensions` taskKey + `Compile / sourceGenerators += generateKotlinExtensions.taskValue` wiring untouched.

3. **SbtTastyTaskSmokeTest** (`plugin/src/test/scala/kotlininterop/SbtTastyTaskSmokeTest.scala`):
   - 4 munit cases covering the runtime contract the sbt task body relies on.
   - Two-level strategy: file-level invariants exercised via `DriverEmissionHarness.emit` on a classloader-derived cp (mirrors `DriverEmissionHarnessTest.driverClasspath`); log-level invariants exercised via programmatic `GeneratorMain.main`.
   - In-process scala3-library/Predef cp conflicts make programmatic `GeneratorMain.main` unable to actually emit .tasty/.class — documented inline. Forked-JVM happy path is verified out-of-band by `sbt show example/generateKotlinTastyArtifacts` returning hundreds of artifacts.

4. **Shared `kotlininterop.testutil.JvmGlobalLock`** (`plugin/src/test/scala/kotlininterop/testutil/JvmGlobalLock.scala`):
   - New `object JvmGlobalLock` — single shared lock for cross-suite serialization of `System.err` and `sys.props` mutations.
   - Promoted from four per-suite `private val lock = Object()` patterns (EmitModeTest, GeneratorMainEmitModeReadTest, DualEmitWiringTest, SbtTastyTaskSmokeTest), per the escape hatch documented in Plan 41-01 SUMMARY: "If cross-suite races emerge later, a shared `kotlininterop.testutil` lock can be promoted."
   - Fixes intermittent parallel-execution races between suites that all swap `System.err` for stderr capture.

## Task Commits

| Task | Name                                                                                            | Commit  | Files                                                                                                                                                                                                                                                                                          |
| ---- | ----------------------------------------------------------------------------------------------- | ------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1    | Relocate captured TASTy artifacts into outputDir (GeneratorMain.relocateCaptures)               | 47c8f75 | plugin/src/main/scala/kotlininterop/GeneratorMain.scala                                                                                                                                                                                                                                        |
| 2    | Add generateKotlinTastyArtifacts sbt task + unmanagedClasspath wiring                           | 6845bbc | build.sbt                                                                                                                                                                                                                                                                                      |
| 3    | SbtTastyTaskSmokeTest + shared JvmGlobalLock (cross-suite race fix)                             | 2ecd2dc | plugin/src/test/scala/kotlininterop/SbtTastyTaskSmokeTest.scala, plugin/src/test/scala/kotlininterop/testutil/JvmGlobalLock.scala, plugin/src/test/scala/kotlininterop/DualEmitWiringTest.scala, plugin/src/test/scala/kotlininterop/GeneratorMainEmitModeReadTest.scala, plugin/src/test/scala/kotlininterop/tasty/EmitModeTest.scala |

## Files Created / Modified

**Created (2):**
- `plugin/src/test/scala/kotlininterop/SbtTastyTaskSmokeTest.scala` (~205 LOC, 4 munit cases) — runtime-contract smoke for the sbt task body
- `plugin/src/test/scala/kotlininterop/testutil/JvmGlobalLock.scala` (~32 LOC) — shared cross-suite lock for JVM-global state mutations

**Modified (5):**
- `build.sbt`
  - Added `val generateKotlinTastyArtifacts = taskKey[Seq[File]](...)` (top-level, after existing taskKey)
  - Added task body inside `example` project settings (Fork.java with `-DkotlinInteropEmitMode=Tasty`)
  - Added `Compile / unmanagedClasspath += Attributed.blank(<staticOutputDir>)` (cyclic-reference-safe)
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala`
  - New `private def relocateCaptures(results, outputDir): List[File]`
  - Tasty + Both arms now call `relocateCaptures(tastyResults, outputDir)` and incorporate the count into log lines
- `plugin/src/test/scala/kotlininterop/DualEmitWiringTest.scala` — switched private lock → `JvmGlobalLock`
- `plugin/src/test/scala/kotlininterop/GeneratorMainEmitModeReadTest.scala` — switched private lock → `JvmGlobalLock`
- `plugin/src/test/scala/kotlininterop/tasty/EmitModeTest.scala` — switched `systemErrLock` → `JvmGlobalLock`

## Decisions Made

### unmanagedClasspath points at static outputDir, not task value

The plan's original suggestion was:
```scala
Compile / unmanagedClasspath += (generateKotlinTastyArtifacts.value
  .find(_.getName.endsWith(".class"))
  .map(_.getParentFile)
  .map(Attributed.blank(_))
  .getOrElse(Attributed.blank(<outputDir>)))
```

This creates a cyclic reference because `generateKotlinTastyArtifacts` reads `Compile / dependencyClasspath`, which transitively depends on `Compile / unmanagedClasspath`. sbt detects the cycle at reload time:

> Cyclic reference involving<br>
>   ProjectRef(...) / Compile / externalDependencyClasspath<br>
>   ProjectRef(...) / Compile / unmanagedClasspath<br>
>   ProjectRef(...) / generateKotlinTastyArtifacts<br>
>   ProjectRef(...) / Compile / dependencyClasspath

Replaced with:
```scala
Compile / unmanagedClasspath += Attributed.blank((Compile / target).value / "kotlin-interop-tasty")
```

This points at the *static* outputDir (the same path the task writes into). The task is invoked explicitly when needed; `unmanagedClasspath` then exposes whatever artifacts live there. Empty dir is permitted in Phase 41-03 per CONTEXT.md "informational, non-gating". Verified: `sbt reload` succeeds, `sbt show example/Compile/unmanagedClasspath` lists `example/target/kotlin-interop-tasty`.

### relocateCaptures stays private; sbt task returns Seq[File] via filesystem walk

The plan's text suggested the sbt task body could "walk those temp captures OR pass an explicit fixed outputRoot and rely on a future Phase that relocates captures". I went with the simpler shape: `relocateCaptures` (Task 1) lifts artifacts from temp dirs into `outputDir`, then the sbt task body (Task 2) walks `outputDir` for `.tasty` + `.class` files. The relocation helper stays `private` in GeneratorMain — no API exposure needed because the sbt task observes the OUTPUT (file paths), not the helper itself.

### Two-level smoke test strategy

The original PLAN.md scaffold for SbtTastyTaskSmokeTest was a 4-case suite where ALL cases asserted on file-system state after programmatic `GeneratorMain.main` against the kotlin-stdlib jar. That fails in-process: the test JVM has scala3-library + scala3-compiler + munit + tasty-query + plugin classes all in the runtime classloader chain, and a bare `System.getProperty("java.class.path")` (which `GeneratorMain.scala:191` reads) produces classfile conflicts when Driver compiles per-file:

```
LEFT: TastyEmissionFailed(driver reported 3 error(s):
  package scala.compiletime does not have a member method summonFrom; ...;
  No RuntimeVisibleAnnotations in classfile with ScalaSignature attribute: scala.Predef)
```

The forked-JVM case (Phase 41-03 Task 2) uses a clean cp of `pluginJar +: kotlinJars` (where pluginJar is the assembled fat-jar) and produces hundreds of artifacts successfully.

Restructured the smoke test to assert at TWO levels:

1. **Log-line level** (resilient to in-process cp conflicts): GeneratorMain.main programmatic, captures stderr, asserts the `[kotlin-interop] TASTy mode: ... files relocated to <outputDir>` log line shape. Proves emit-mode is honored, branch executes, relocateCaptures runs.

2. **File level** (avoids the GeneratorMain.main cp surface): `DriverEmissionHarness.emit` direct calls on a classloader-derived cp (mirrors `DriverEmissionHarnessTest.driverClasspath`). Proves the captured outDir data shape is non-empty, which is the input to relocateCaptures.

Forked-JVM happy path verified out-of-band: `sbt show example/generateKotlinTastyArtifacts` returns a non-empty Seq[File] populated under `example/target/kotlin-interop-tasty/`, and `sbt show example/Compile/unmanagedClasspath` includes that directory.

### Promote per-suite locks to shared JvmGlobalLock

Plan 41-01 SUMMARY left an explicit escape hatch: "If cross-suite races emerge later, a shared `kotlininterop.testutil` lock can be promoted." Adding SbtTastyTaskSmokeTest tipped the scale — 4 suites all swap `System.err` for stderr capture, and each held its own `private val lock = Object()`. Within-suite parallelism was guarded; cross-suite parallelism was NOT. The first full-suite run after Task 3 surfaced the race: `DualEmitWiringTest` "Both mode" intermittently captured stderr that was redirected away by an in-flight SbtTastyTaskSmokeTest case, producing partial captures and missed assertions.

Fix: created `kotlininterop.testutil.JvmGlobalLock` (a bare `object`); switched all 4 suites to `JvmGlobalLock.synchronized`. Eliminates cross-suite contention. Verified: `sbt plugin/test` reports 407 passed, 0 failed across 3 consecutive clean runs.

### Phase 39 boundary preserved with new testutil package

`testutil/` is a new directory under `plugin/src/test/scala/kotlininterop/`. The `JvmGlobalLock` object has no imports and no body beyond the package declaration. NoLegacyImportsFromTastyTest scans `tasty/*` files for legacy imports (boundary point); `testutil/` is irrelevant to that scan. NoLegacyImportsFromTastyTest 4/4 still green.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Cyclic-reference in unmanagedClasspath wiring**

- **Found during:** Task 2 (`sbt reload` immediately after editing build.sbt)
- **Issue:** Plan-suggested wiring `Compile / unmanagedClasspath += (generateKotlinTastyArtifacts.value...)` triggers a cycle because the task reads `Compile / dependencyClasspath`, which depends on `Compile / unmanagedClasspath`.
- **Fix:** Replaced with `Compile / unmanagedClasspath += Attributed.blank((Compile / target).value / "kotlin-interop-tasty")`. Points at the static outputDir; the task is invoked explicitly and populates it; `unmanagedClasspath` then exposes whatever lives there. Documented in a comment block above the wiring line.
- **Files modified:** `build.sbt` (the same hunk that introduced the cyclic version was rewritten before commit)
- **Verification:** `sbt reload` succeeds; `sbt show example/generateKotlinTastyArtifacts` returns non-empty Seq[File]; `sbt show example/Compile/unmanagedClasspath` includes `example/target/kotlin-interop-tasty`.
- **Committed in:** `6845bbc` (Task 2 commit; both the bug introduction and the fix folded into a single commit)

**2. [Rule 1 - Bug] Cross-suite race in stderr capture (parallel suite execution)**

- **Found during:** Task 3 first full-suite run (`sbt plugin/test` after committing per-suite-locked SbtTastyTaskSmokeTest)
- **Issue:** Munit runs cases in parallel within a suite AND across suites. Each of EmitModeTest, GeneratorMainEmitModeReadTest, DualEmitWiringTest, SbtTastyTaskSmokeTest held its OWN `private val lock = Object()` for stderr capture. Within-suite parallelism serialized; across-suite parallelism did NOT. SbtTastyTaskSmokeTest cases 3+4 (the log-line cases) and DualEmitWiringTest "Both mode" both swap `System.err` and intermittently captured each other's redirected stream, producing empty/partial captures.
- **Fix:** Created `kotlininterop.testutil.JvmGlobalLock` (bare `object`); converted all 4 affected suites to `JvmGlobalLock.synchronized`. Removed each suite's private lock companion-object boilerplate.
- **Files modified:** `plugin/src/test/scala/kotlininterop/testutil/JvmGlobalLock.scala` (new), DualEmitWiringTest.scala, GeneratorMainEmitModeReadTest.scala, SbtTastyTaskSmokeTest.scala, tasty/EmitModeTest.scala
- **Verification:** `sbt plugin/test` reports 407 passed, 0 failed across multiple consecutive clean runs; previously 403/407 with intermittent 3-failure pattern.
- **Committed in:** `2ecd2dc` (Task 3 commit; SbtTastyTaskSmokeTest's first iteration used a private lock; the rewrite to JvmGlobalLock + the propagation to the other 3 suites folded into the same commit)

**3. [Rule 1 - Bug] Original SbtTastyTaskSmokeTest scaffold relied on programmatic GeneratorMain.main producing real captures, but in-process Driver fails per-file due to scala3-library Predef cp conflicts**

- **Found during:** Task 3 RED phase (initial test runs of the plan-prescribed 4-case suite)
- **Issue:** PLAN.md `<action>` block defined 4 cases all asserting on file-system state (e.g. `expected ≥1 .class under outDir`). In the test JVM, `System.getProperty("java.class.path")` returns the sbt-test classpath which has multiple scala3-library-classfile sources (scala3-compiler + scala3-library + tasty-query + plugin sources); Driver fails per-file with "No RuntimeVisibleAnnotations in classfile with ScalaSignature attribute: scala.Predef" + "package scala.compiletime does not have a member method summonFrom". All 37 .scala entries returned `Left(TastyEmissionFailed)`; relocateCaptures copied 0 files. The forked-JVM case (different cp via `Fork.java -cp ...`) is unaffected.
- **Fix:** Restructured the test to assert at TWO levels: log-line (resilient to in-process cp conflicts) + file-level via `DriverEmissionHarness.emit` direct calls on a classloader-derived cp (mirrors `DriverEmissionHarnessTest.driverClasspath`). The forked-JVM happy path is verified out-of-band by `sbt show example/generateKotlinTastyArtifacts` (Task 2 verification step). Documented inline in the test class scaladoc.
- **Files modified:** `plugin/src/test/scala/kotlininterop/SbtTastyTaskSmokeTest.scala` (rewrote 4 cases; helpers driverClasspath + collectClassloaderUrls added)
- **Verification:** All 4 SbtTastyTaskSmokeTest cases green in isolation AND in full-suite runs; full plugin/test 407/407.
- **Committed in:** `2ecd2dc` (Task 3 commit; the original failing-RED scaffold was rewritten before commit)

---

**Total deviations:** 3 auto-fixed (3× Rule 1 — Bug). All three surfaced at the integration boundary (sbt build graph, parallel-test infrastructure, in-process Driver classpath); none affected the production runtime contract for the forked-JVM sbt task case (which Phase 41-03 explicitly targets).
**Impact on plan:** All three auto-fixes folded into their parent task commits. No scope creep — testutil/ is a thin (~32 LOC) module addressing a known Plan 41-01 escape hatch; the rewritten smoke test still has 4 cases per kettle's generous-coverage rule; the unmanagedClasspath wiring shape (static outputDir) is functionally equivalent to the planned shape (task-value-derived dir) for the dual-emit transition's "informational, non-gating" usage.

## Issues Encountered

- **In-process Driver fails on the production sbt-test classpath** due to multiple scala3-library classfile sources (scala3-compiler + scala3-library + tasty-query + plugin classes) producing Predef ScalaSignature conflicts. Workaround: classloader-derived cp via `collectClassloaderUrls` (mirrors `DriverEmissionHarnessTest`) for direct `DriverEmissionHarness.emit` calls; programmatic `GeneratorMain.main` invocations only assert log-line shape, not file-level outputs. The forked-JVM case (real sbt task invocation) uses a clean `pluginJar +: kotlinJars` cp and is unaffected. This is environmental (test-JVM cp shape) and unrelated to production code paths. Documented in SbtTastyTaskSmokeTest scaladoc + the Plan 41-02 SUMMARY's "Issues Encountered" section already noted similar in-process Driver noise (UByte/UShort/ULong cyclic references on certain files; this run shows the broader Predef conflict).

## User Setup Required

None. All changes are internal: a new sbt task that runs alongside the existing one, a new private helper in GeneratorMain, and new tests. Default behavior unchanged: `sbt example/compile` continues to use Source-mode generation via the existing `generateKotlinExtensions` source-generator. To exercise the new task explicitly: `sbt example/generateKotlinTastyArtifacts` (returns Seq[File] of artifacts populated under `example/target/kotlin-interop-tasty`).

## Next Phase Readiness

Phase 41 is now complete: DUAL-01..04 all closed across plans 41-01 (DUAL-02), 41-02 (DUAL-01 + DUAL-04), and 41-03 (DUAL-03). The dual-emit surface is wired end-to-end:

- `kotlinInteropEmitMode` toggle honored at GeneratorMain entry (DUAL-02)
- `emitMode match` branch in GeneratorMain dispatches to legacy SourceWriter, TastyEmitter.emitAll, or both with divergence summary (DUAL-01 + DUAL-04)
- Parallel sbt taskKey + outputDir relocation + unmanagedClasspath wiring (DUAL-03)

Phase 42 (WRAP-01..03 — wrapper-extension two-phase emit) can now:
- Build on the existing per-file chunking in `TastyEmitter.emitAll`; revise to a wrapper-then-extension two-pass scheme
- Address the UByte/UShort/ULong cyclic-reference Driver phenomenon (Plan 41-02 SUMMARY's "Issues Encountered")
- Use the established `outputDir` semantics (`example/target/kotlin-interop-tasty`) — wrapper outputs and extension outputs both relocate there via `GeneratorMain.relocateCaptures`

Phase 44 (PARITY-04 — tasty-query round-trip) can now:
- Read `.tasty` files from `example/target/kotlin-interop-tasty/` produced by `sbt example/generateKotlinTastyArtifacts`
- Round-trip via tasty-query against the captured pairs

Phase 45 (cutover) can now:
- Flip the default emit-mode from Source to Tasty
- Delete the `Compile / sourceGenerators += generateKotlinExtensions.taskValue` wiring while keeping the taskKey itself for tooling continuity (or remove entirely per CUTOVER-03)
- Switch `Compile / unmanagedClasspath` from "+= staticDir" to a more direct task-driven shape now that the cyclic-reference concern can be revisited (cutover removes the cycle's cause: legacy generateKotlinExtensions reading dependencyClasspath becomes irrelevant)

## Self-Check: PASSED

All claimed artifacts verified on disk; all 3 task commits verified in git log; all 407 plugin tests green.

- 2 source/test files created — all FOUND (`SbtTastyTaskSmokeTest.scala`, `testutil/JvmGlobalLock.scala`)
- 5 files modified — all verified via `git log -p`:
  - `build.sbt` — taskKey + body + unmanagedClasspath wiring
  - `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — relocateCaptures + Tasty/Both arm calls
  - 3 test files updated to use shared JvmGlobalLock
- SUMMARY.md created at expected path
- Task commits `47c8f75`, `6845bbc`, `2ecd2dc` all present in `git log --oneline --all`
- Plan-level grep invariants all satisfied:
  - `grep -c "val generateKotlinTastyArtifacts = taskKey" build.sbt` → 1
  - `grep -c "generateKotlinTastyArtifacts :=" build.sbt` → 1
  - `grep -c "Compile / unmanagedClasspath += " build.sbt` → 1
  - `grep -c "kotlinInteropEmitMode=Tasty" build.sbt` → 2 (1 comment + 1 JVMOptions string; both intentional)
  - `grep -c "private def relocateCaptures" plugin/src/main/scala/kotlininterop/GeneratorMain.scala` → 1
  - `grep -c "relocateCaptures(tastyResults, outputDir)" plugin/src/main/scala/kotlininterop/GeneratorMain.scala` → 2 (Tasty arm + Both arm)
- MilestoneGateTest 11/11 green; NoLegacyImportsFromTastyTest 4/4 green; sbt scalafmtCheckAll exits 0
- `sbt show example/generateKotlinTastyArtifacts` returns non-empty Seq[File] of .tasty + .class artifacts (forked-JVM happy path)
- `sbt show example/Compile/unmanagedClasspath` includes `example/target/kotlin-interop-tasty`

---
*Phase: 41-dual-emit-wiring-in-generatormain*
*Completed: 2026-05-06*
