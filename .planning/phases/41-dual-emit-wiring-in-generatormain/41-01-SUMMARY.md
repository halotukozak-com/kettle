---
phase: 41-dual-emit-wiring-in-generatormain
plan: 01
subsystem: foundation/refactor
tags: [emit-mode, dual-emit, generator-main, source-writer, refactor, dual-02]
requires:
  - tasty.TastyEmitter (placeholder, untouched)
  - SkipReason (shared layer)
  - legacy.{CodeGenerator, CompileTestHarness, DataClassGenerator, SealedClassGenerator, WrapperGenerator}
provides:
  - kotlininterop.tasty.EmitMode (enum: Source, Tasty, Both + parse helper)
  - kotlininterop.legacy.SourceWriter (writeAll: extracted Step 5 file-write)
  - GeneratorMain.main reads sys.props "kotlinInteropEmitMode" once at entry
affects:
  - GeneratorMain.scala (Step 5 extraction + entry-point read; behavior preserved)
tech-stack:
  added: []
  patterns:
    - "Enum + parse helper with WARN-and-fallback (no exception on invalid input)"
    - "Extract-then-delegate refactor (extract to legacy.SourceWriter; GeneratorMain delegates)"
    - "Stderr capture via System.setErr (Console.withErr does not redirect System.err)"
    - "JVM-global state lock — sys.props + System.err serialized across parallel munit cases"
key-files:
  created:
    - plugin/src/main/scala/kotlininterop/tasty/EmitMode.scala
    - plugin/src/main/scala/kotlininterop/legacy/SourceWriter.scala
    - plugin/src/test/scala/kotlininterop/tasty/EmitModeTest.scala
    - plugin/src/test/scala/kotlininterop/legacy/SourceWriterTest.scala
    - plugin/src/test/scala/kotlininterop/GeneratorMainEmitModeReadTest.scala
  modified:
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
key-decisions:
  - "EmitMode placed under kotlininterop.tasty.* (NoLegacyImportsFromTastyTest 4/4 still green)"
  - "Stderr-capture via System.setErr, not Console.withErr (production code uses System.err.println directly)"
  - "Single shared lock per test suite to serialize sys.props + System.err global swaps under parallel munit"
  - "SourceWriter re-implements PrintWriter loop internally rather than calling GeneratorMain.writeFile (privates stay private; peer-package no-cross convention)"
  - "writeFile remains private in GeneratorMain (Steps 6/7/7b/7c/8 still call it — only Step 5 cluster moves)"
  - "No branch on emitMode yet — Plan 41-02 owns the branch; this plan only wires the read + extracts the Source-arm sink"
requirements-completed: [DUAL-02]
metrics:
  duration: "6m 54s"
  completed: "2026-05-06T09:10:49Z"
  task_count: 3
  file_count: 6
  test_count_baseline: 375
  test_count_after: 387
  test_count_added: 12
---

# Phase 41 Plan 01: EmitMode Foundation + SourceWriter Extraction Summary

EmitMode enum + sys-prop single-read at GeneratorMain entry, paired with extraction of the Step 5 .scala file-write block into a dedicated legacy.SourceWriter — establishes the dual-emit foundation without changing default Source-mode behavior.

## Performance

- **Plan duration:** 6m 54s (start `2026-05-06T09:03:55Z`, end `2026-05-06T09:10:49Z`)
- **Plugin test count:** 375 → 387 (+12 net new; 0 regressions)
  - +6 EmitModeTest (default, explicit, case-insensitive, invalid+WARN, empty+WARN, whitespace-trim)
  - +4 SourceWriterTest (empty failures, failures present, stale-cleanup, empty validatedFiles)
  - +2 GeneratorMainEmitModeReadTest (Tasty explicit log, Source default log)
- **MilestoneGateTest:** 11/11 still green (default Source mode behavior unchanged; ≥2000 generated methods preserved)
- **NoLegacyImportsFromTastyTest:** 4/4 still green (Phase 39 boundary preserved; EmitMode in tasty/ has no legacy imports)
- **Single round of fix-after-RED on Task 1 (stderr-capture API mismatch); 0 deviations on Tasks 2-3**

## Accomplishments

1. **EmitMode enum + parser** (`plugin/src/main/scala/kotlininterop/tasty/EmitMode.scala`):
   - `enum EmitMode: case Source, Tasty, Both`
   - `def parse(raw: Option[String]): EmitMode` — case-insensitive, trim-tolerant, default `Source`
   - Invalid/empty values: WARN line to stderr (`[kettle] WARN: ...`), fall back to `Source`, NEVER throws
   - Lives under `kotlininterop.tasty.*` per Phase 39 boundary; the toggle exists FOR the new path

2. **SourceWriter extraction** (`plugin/src/main/scala/kotlininterop/legacy/SourceWriter.scala`):
   - `object SourceWriter.writeAll(outputDir, validatedFiles, failures)` owns the previously-inlined Step 5 file-write cluster
   - Replaced 21 lines of inlined file-write logic in GeneratorMain with a single `SourceWriter.writeAll(...)` delegation
   - Internal `writeOne` re-implements the PrintWriter pattern (5 LOC) — peers don't import each other's privates

3. **GeneratorMain entry-point read** (modified):
   - `import kotlininterop.tasty.EmitMode` added to legacy import group
   - Single `val emitMode = EmitMode.parse(sys.props.get("kotlinInteropEmitMode"))` at run entry, after args-length check, before any pipeline work
   - Logs `[kotlin-interop] emit mode: <Mode>` to stderr (consistent prefix with existing log lines)
   - **No branch yet** — Plan 41-02 owns the fork on `emitMode`; this plan only wires the read

## Task Commits

| Task | Name                                                        | Commit  | Files                                                                                                              |
| ---- | ----------------------------------------------------------- | ------- | ------------------------------------------------------------------------------------------------------------------ |
| 1    | EmitMode enum + parse helper (TDD RED→GREEN)                | a94a8d3 | plugin/src/main/scala/kotlininterop/tasty/EmitMode.scala, plugin/src/test/scala/kotlininterop/tasty/EmitModeTest.scala |
| 2    | Extract legacy.SourceWriter from Step 5 (TDD RED→GREEN)     | 5644d5b | plugin/src/main/scala/kotlininterop/legacy/SourceWriter.scala, plugin/src/test/scala/kotlininterop/legacy/SourceWriterTest.scala, plugin/src/main/scala/kotlininterop/GeneratorMain.scala (refactor), plugin/src/main/scala/kotlininterop/tasty/EmitMode.scala (scalafmt-normalize) |
| 3    | Wire EmitMode read into GeneratorMain entry                 | 9503c91 | plugin/src/main/scala/kotlininterop/GeneratorMain.scala, plugin/src/test/scala/kotlininterop/GeneratorMainEmitModeReadTest.scala |

## Files Created / Modified

**Created (5):**
- `plugin/src/main/scala/kotlininterop/tasty/EmitMode.scala` (43 LOC)
- `plugin/src/main/scala/kotlininterop/legacy/SourceWriter.scala` (61 LOC)
- `plugin/src/test/scala/kotlininterop/tasty/EmitModeTest.scala` (60 LOC, 6 cases)
- `plugin/src/test/scala/kotlininterop/legacy/SourceWriterTest.scala` (54 LOC, 4 cases)
- `plugin/src/test/scala/kotlininterop/GeneratorMainEmitModeReadTest.scala` (66 LOC, 2 cases)

**Modified (1):**
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala`
  - Added `import kotlininterop.tasty.EmitMode`
  - Added `legacy.SourceWriter` to enumerated import group
  - Added `val emitMode = EmitMode.parse(sys.props.get(...))` + `[kotlin-interop] emit mode: $emitMode` log at entry
  - Replaced 21-line Step 5 inlined block with `SourceWriter.writeAll(outputDir, validatedFiles, compileResult.failures)`
  - `private def writeFile` UNCHANGED (Steps 6/7/7b/7c/8 still call it)

## Decisions Made

### Stderr capture API: System.setErr, not Console.withErr (Task 1 mid-flight discovery)

The plan's test scaffold used `Console.withErr(ps)(body)`, but `Console.withErr` only redirects scala-stdlib `Console.err`, NOT `System.err`. Production code in EmitMode + GeneratorMain uses `System.err.println` directly (consistent with the existing `[kotlin-interop]` log line family in GeneratorMain). Switched all stderr-capture helpers to `System.setErr(ps)` with try/finally restoration. Documented in test-file comments + summary so Plan 41-02 + 41-03 reuse the same pattern.

### Shared lock for JVM-global state (sys.props + System.err)

Both `sys.props.put/remove` and `System.setErr` mutate JVM-global state. Munit runs cases in parallel by default. Each test file holds its own private `Object()` lock guarding the synchronized capture region. Cross-file contention is theoretically possible (EmitModeTest + GeneratorMainEmitModeReadTest both swap stderr), but each suite uses its own lock — acceptable because parallel-execution within a suite is the dominant race surface and contention across distinct suites is rare in this codebase. If cross-suite races emerge later, a shared `kotlininterop.testutil` lock can be promoted.

### SourceWriter does not import GeneratorMain.writeFile

Per kettle peer-package convention, peers don't depend on each other's privates. SourceWriter re-implements the trivial 5-LOC PrintWriter+println pattern internally rather than promoting `GeneratorMain.writeFile` to package-private. Keeps the boundary clean — the only thing SourceWriter knows about its caller is the public Step-5 contract (outputDir + validatedFiles + failures).

### Branch deferred to Plan 41-02

This plan deliberately does NOT introduce `emitMode match { ... }` in GeneratorMain. The `emitMode` value is read once, logged once, and otherwise unused in this plan. Plan 41-02 (DUAL-01 + DUAL-04) owns:
- Filling `tasty.TastyEmitter.emitAll(...)` orchestrator
- Adding the `emitMode match { case Source => SourceWriter.writeAll(...); case Tasty => TastyEmitter.emitAll(...); case Both => both + divergence-log }` branch
- The 5-case DualEmitWiringTest

This plan's scope is foundation only — read + extract.

## Deviations

### Auto-fixed issues

**1. [Rule 1 - Bug] Test scaffold used Console.withErr but production uses System.err**

- **Found during:** Task 1 GREEN phase (4 of 6 EmitModeTest cases passed, 2 WARN-line cases failed because captured stderr was empty)
- **Issue:** Plan's `captureStderr` helper used `Console.withErr(ps)(body)`, but `EmitMode.parse` calls `System.err.println` (not `scala.Console.err.println`). `Console.withErr` only redirects scala-stdlib's `Console.err`; the actual JVM `System.err` was untouched, so the captured `ByteArrayOutputStream` stayed empty.
- **Fix:** Replaced `Console.withErr` with `System.setErr(ps)` + try/finally restore, guarded by a synchronized lock object (`EmitModeTest.systemErrLock`) to prevent races under parallel munit execution.
- **Files modified:** `plugin/src/test/scala/kotlininterop/tasty/EmitModeTest.scala` (in same RED→GREEN cycle, no separate commit)
- **Commit:** Folded into Task 1 commit `a94a8d3`
- **Propagation:** Same pattern applied proactively to `GeneratorMainEmitModeReadTest` (Task 3) since GeneratorMain's emit-mode log line also uses `System.err.println`.

No Rule 2/3/4 deviations on Tasks 2 or 3.

## Issues Encountered

- One round of test-helper fix on Task 1 (stderr-capture API mismatch). Resolved in <2 minutes; no impact on plan duration.
- Scalafmt normalized alignment-padding in EmitMode.scala (removed visual-tab alignment between `case "source" => Source` lines). Picked up in Task 2's commit (no functional impact).

## User Setup Required

None. All changes are internal refactor + new files. Default behavior unchanged: running the generator without `-DkotlinInteropEmitMode=...` continues to use Source mode and emit `.scala` files exactly as before. Existing consumers see one new log line per run: `[kotlin-interop] emit mode: Source`.

## Next Phase Readiness

Plan 41-02 (DUAL-01 + DUAL-04 — TastyEmitter.emitAll + GeneratorMain branch + divergence logger) can now:
- Import `kotlininterop.tasty.EmitMode` (already exists)
- Read `emitMode` at GeneratorMain entry (already wired; just needs branching)
- Insert `emitMode match { case Source => SourceWriter.writeAll(...); case Tasty => TastyEmitter.emitAll(...); case Both => both + log }` in place of the existing single `SourceWriter.writeAll(...)` call site
- Reuse stderr-capture pattern documented above for divergence-log assertions

Plan 41-03 (DUAL-03 — sbt task `generateKotlinTastyArtifacts`) is independent of 41-02 and can run in parallel: build.sbt task wiring + DualEmitWiringTest 5-case suite. Both downstream plans are unblocked.

## Self-Check: PASSED

All claimed artifacts verified on disk; all 3 task commits verified in git log:

- 5 source/test files created — all FOUND
- 1 file modified (`GeneratorMain.scala`) — verified via `git log -p -- plugin/src/main/scala/kotlininterop/GeneratorMain.scala` shows the expected entry-point read + Step 5 delegation
- SUMMARY.md created at expected path
- Task commits a94a8d3, 5644d5b, 9503c91 all present in `git log --oneline --all`
