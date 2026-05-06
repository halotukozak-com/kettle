---
phase: 41-dual-emit-wiring-in-generatormain
plan: 02
subsystem: tasty/dual-emit
tags: [dual-emit, tasty-emitter, divergence-report, generator-main, branch, dual-01, dual-04]
requires:
  - phase: 41-01
    provides: kotlininterop.tasty.EmitMode (enum + parse helper)
  - phase: 41-01
    provides: kotlininterop.legacy.SourceWriter.writeAll (Step 5 file-write sink)
  - phase: 40-02
    provides: kotlininterop.tasty.DriverEmissionHarness.emit (Either[SkipReason, Path] capture-mode)
provides:
  - kotlininterop.tasty.TastyEmitter.emitAll (per-file orchestrator over DriverEmissionHarness)
  - kotlininterop.tasty.DivergenceReport.format (frozen [KETTLE-DUAL-EMIT] divergence summary)
  - GeneratorMain.main `emitMode match` branch at Step 5 site (Source / Tasty / Both)
  - 16 net new munit tests (6 DivergenceReportTest + 5 TastyEmitterTest + 5 DualEmitWiringTest)
affects:
  - 41-03 (sbt task generateKotlinTastyArtifacts uses TastyEmitter.emitAll output shape)
  - 42 (wrapper-extension two-phase emit will revise per-file chunking)
  - 44 (parity coverage on 5 jars consumes DivergenceReport categorical-divergence count)
  - 45 (cutover criterion will grep [KETTLE-DUAL-EMIT] divergence-report lines)
tech-stack:
  added: []
  patterns:
    - "Per-file Driver invocation in TastyEmitter.emitAll (one-file-per-emit chunking)"
    - "Aggregated Seq[Either[SkipReason, Path]] error-accumulation pattern"
    - "Frozen-prefix log format ([KETTLE-DUAL-EMIT] divergence-report) as Phase 45 grep anchor"
    - "Pure-helper format computation (DivergenceReport) — caller prints to stderr"
    - "Reuse System.setErr stderr-capture pattern from Plan 41-01 (Console.withErr does not redirect System.err)"
key-files:
  created:
    - plugin/src/main/scala/kotlininterop/tasty/DivergenceReport.scala
    - plugin/src/test/scala/kotlininterop/tasty/DivergenceReportTest.scala
    - plugin/src/test/scala/kotlininterop/tasty/TastyEmitterTest.scala
    - plugin/src/test/scala/kotlininterop/DualEmitWiringTest.scala
  modified:
    - plugin/src/main/scala/kotlininterop/tasty/TastyEmitter.scala (placeholder filled with emitAll orchestrator)
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala (emitMode branch at Step 5 site)
key-decisions:
  - "TastyEmitter chunking: one-file-per-emit (per-file Driver invocation; one captured outDir per call). Phase 44 may revise."
  - "DivergenceReport sorts skip-category histograms by descending count for stable, scannable output."
  - "outputRoot parameter on TastyEmitter.emitAll is informational/logged-only in 41-02; Phase 42 may relocate captured artifacts."
  - "Both-arm runs SourceWriter first, then TastyEmitter (sequential — locked in 41-CONTEXT.md per shared-resource thread-safety)."
  - "Steps 6/7/7b/7c/8 (data classes, sealed mirrors, relays, auto-import) stay outside the emitMode branch in 41-02 — fire on ALL three arms (Tasty mode .scala-file count is non-zero by design until Phase 42+ relocates them)."
  - "DualEmitWiringTest assertions on Tasty mode key on `TASTy mode:` log line (not zero .scala-file count) per the above scope decision; .scala-files written under Tasty mode are post-Step-5 conveniences, not validatedFiles."
  - "Reused System.setErr capture pattern from Plan 41-01 (System.err is JVM-global; production uses System.err.println; Console.withErr only redirects scala-stdlib Console.err)."
  - "v2.5 STATE-01..07 invariant preserved: emitMode threaded as local val into match expression; zero `@volatile var` in GeneratorMain.scala."
patterns-established:
  - "Pattern: Per-file Driver chunking — TastyEmitter.emitAll iterates validatedFiles entries; each entry → independent DriverEmissionHarness.emit call returning Either[SkipReason, Path]"
  - "Pattern: Frozen-prefix divergence log — [KETTLE-DUAL-EMIT] divergence-report (informational, non-gating) anchors a structured 6-line block that downstream phases (45) grep verbatim"
  - "Pattern: Aggregate Either error-accumulation — caller (GeneratorMain Both-arm) consumes `Seq[Either[SkipReason, Path]]` to compute emit-count, skip-category histogram, divergence delta"
  - "Pattern: Branch-coordinator lives in shared package — GeneratorMain (in `kotlininterop.*`) imports both legacy.* and tasty.*; tasty/* files stay isolated from legacy/* (NoLegacyImportsFromTastyTest enforces)"
requirements-completed: [DUAL-01, DUAL-04]
metrics:
  duration: "8m 19s"
  completed: "2026-05-06T09:24:33Z"
  task_count: 3
  file_count: 6
  test_count_baseline: 387
  test_count_after: 403
  test_count_added: 16
---

# Phase 41 Plan 02: TastyEmitter.emitAll + GeneratorMain Dual-Emit Branch + DivergenceReport Summary

**Per-file Driver-harvest orchestrator + GeneratorMain `emitMode match` branch (Source/Tasty/Both) + frozen `[KETTLE-DUAL-EMIT]` divergence summary closing DUAL-01 and DUAL-04.**

## Performance

- **Duration:** 8m 19s (start `2026-05-06T09:16:14Z`, end `2026-05-06T09:24:33Z`)
- **Plugin test count:** 387 → 403 (+16 net new across Plan 41-02; 0 regressions)
  - +6 DivergenceReportTest (equal counts, source>tasty, tasty>source, all-zeros, disjoint categories, frozen-prefix)
  - +5 TastyEmitterTest (empty map, one valid source, two-package, invalid source, non-.scala filter)
  - +5 DualEmitWiringTest (default Source, explicit Source, Tasty, Both, invalid Banana → fallback)
- **MilestoneGateTest:** 11/11 still green (default Source mode unchanged; ≥2000 generated methods preserved)
- **NoLegacyImportsFromTastyTest:** 4/4 still green (Phase 39 boundary preserved; both new files in tasty/ have zero legacy imports)
- **Single round of fix-after-RED on Task 1 (munit assert single-arg form requires clue param); 0 functional deviations on Tasks 2-3**

## Accomplishments

1. **DivergenceReport pure helper** (`plugin/src/main/scala/kotlininterop/tasty/DivergenceReport.scala`):
   - `def format(sourceEmitCount, sourceSkips, tastyResults): String` — pure computation + multi-line formatted output
   - First line is the frozen anchor `[KETTLE-DUAL-EMIT] divergence-report (informational, non-gating):` — Phase 45 cutover criterion grep target
   - Body: `source-emit-count`, `tasty-emit-count`, `delta`, `source-skip-categories: { Cat1: n, Cat2: m }`, `tasty-skip-categories: { ... }`, `categorical-divergence: D reasons differ between paths`
   - Histograms sorted by descending count for stable, scannable output
   - Categorical-divergence: count of category names appearing in only one of the two paths (symmetric difference)
   - Phase 39 boundary preserved (no `import kotlininterop.legacy`)

2. **TastyEmitter.emitAll orchestrator** (`plugin/src/main/scala/kotlininterop/tasty/TastyEmitter.scala`):
   - `def emitAll(files, classpath, outputRoot): Seq[Either[SkipReason, Path]]` filling the Phase 39 placeholder
   - One-file-per-emit chunking — each `(name, content)` pair becomes a single `DriverEmissionHarness.emit` call with `retainOutput=true`
   - Empty input fast-path: returns `Nil` without invoking Driver; logs `[kotlin-interop] TastyEmitter.emitAll: no files to emit (outputRoot=...)`
   - Non-`.scala` entries silently filtered out (e.g., `compile-failures.txt` from the legacy SourceWriter map)
   - Phase 39 boundary preserved (no `import kotlininterop.legacy`)

3. **GeneratorMain emitMode branch** (modified, Step 5 site):
   - Added `import kotlininterop.tasty.{DivergenceReport, EmitMode, TastyEmitter}` (merged with prior 41-01 EmitMode import)
   - Replaced single `SourceWriter.writeAll(...)` call with `emitMode match` (3 arms):
     - `EmitMode.Source` → `SourceWriter.writeAll(outputDir, validatedFiles, compileResult.failures)` (unchanged behavior)
     - `EmitMode.Tasty` → `outputDir.mkdirs()` + `TastyEmitter.emitAll(validatedFiles, cp, outputRoot)` + log `[kotlin-interop] TASTy mode: N emitted, M skipped`
     - `EmitMode.Both` → both pipelines sequentially + `DivergenceReport.format(...)` + `System.err.println(report)` (Both-arm prints divergence summary to stderr)
   - `emitMode` threaded as parameter (no `@volatile var`; v2.5 STATE-01..07 invariant preserved)
   - Steps 6/7/7b/7c/8 unchanged (auto-import, data classes, sealed mirrors, relays — fire on all three arms; Phase 41-02 explicitly out of scope per CONTEXT.md)

## Task Commits

| Task | Name                                                          | Commit  | Files                                                                                                                                                                |
| ---- | ------------------------------------------------------------- | ------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1    | DivergenceReport pure helper (TDD RED→GREEN)                  | 7b1972a | plugin/src/main/scala/kotlininterop/tasty/DivergenceReport.scala, plugin/src/test/scala/kotlininterop/tasty/DivergenceReportTest.scala                               |
| 2    | TastyEmitter.emitAll orchestrator (TDD RED→GREEN)             | 88de851 | plugin/src/main/scala/kotlininterop/tasty/TastyEmitter.scala, plugin/src/test/scala/kotlininterop/tasty/TastyEmitterTest.scala, DivergenceReport.scala (scalafmt-norm) |
| 3    | GeneratorMain emitMode branch + DualEmitWiringTest 5-case     | b6711a2 | plugin/src/main/scala/kotlininterop/GeneratorMain.scala, plugin/src/test/scala/kotlininterop/DualEmitWiringTest.scala                                                |

## Files Created / Modified

**Created (4):**
- `plugin/src/main/scala/kotlininterop/tasty/DivergenceReport.scala` (~80 LOC) — pure-helper format function with frozen `[KETTLE-DUAL-EMIT]` prefix
- `plugin/src/test/scala/kotlininterop/tasty/DivergenceReportTest.scala` (~99 LOC, 6 cases)
- `plugin/src/test/scala/kotlininterop/tasty/TastyEmitterTest.scala` (~117 LOC, 5 cases)
- `plugin/src/test/scala/kotlininterop/DualEmitWiringTest.scala` (~141 LOC, 5 cases)

**Modified (2):**
- `plugin/src/main/scala/kotlininterop/tasty/TastyEmitter.scala` — placeholder (~16 LOC) replaced with full `emitAll` orchestrator (~62 LOC)
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala`
  - Import update: `kotlininterop.tasty.EmitMode` → `kotlininterop.tasty.{DivergenceReport, EmitMode, TastyEmitter}`
  - Step 5 site: replaced single `SourceWriter.writeAll(...)` line with `emitMode match` block (Source / Tasty / Both arms; Both-arm prints divergence summary)
  - `private def writeFile` UNCHANGED (Steps 6/7/7b/7c/8 still call it)

## Decisions Made

### TastyEmitter chunking strategy: one-file-per-emit

Chose per-file Driver invocation (each `validatedFiles` entry → one `DriverEmissionHarness.emit` call with `retainOutput=true`). Trade-offs accepted:
- **Pro:** Crisp failure mode — one bad file produces one `Left(TastyEmissionFailed)`, not a cascade across the whole batch.
- **Pro:** Trivial to implement — straightforward `scalaEntries.toSeq.map(...)` over the filtered map.
- **Pro:** Matches the existing `DriverEmissionHarnessTest` shape; no new compositional patterns.
- **Con:** Slow — Driver startup ~200ms + per-file compile time. Bounded though, and Phase 44 will optimize once the parity surface is proven (per PROJECT.md "v3.0 correctness > speed").
- **Con:** N captured `outDir` paths to clean up vs one. Mitigated by the existing `Using.Releasable[Path]` pattern documented in `DriverEmissionHarnessTest` Test 7 (Plan 40-02).

### outputRoot is informational-only in 41-02

The `outputRoot: Path` parameter on `TastyEmitter.emitAll` is currently logged for observability but not used to relocate captured artifacts (those come from temp dirs created by `DriverEmissionHarness.emit`). Plan 41-03 (sbt task wiring) and Phase 42 (wrapper-extension two-phase) may revise this — relocation under outputRoot is a Phase 42+ concern. Documented in TastyEmitter scaladoc.

### Both-arm runs SourceWriter first, TastyEmitter second

Sequential ordering locked in 41-CONTEXT.md per shared-resource thread-safety (`MetadataReader` cache, `CodeGenerator` state). Plan 41-02 honors this verbatim. The divergence summary print happens AFTER both pipelines complete — the report references `compileTestSkips` (legacy path skips) and `tastyResults` (tasty path Eithers). No interleaving.

### Steps 6+ stay outside the emitMode branch

Plan 41-02 deliberately keeps Steps 6/7/7b/7c/8 (data class extractors, sealed mirrors, relays, auto-import) outside the `emitMode match` block. They fire on ALL three arms — including `Tasty` mode. Reasoning:
- These steps write convenience `.scala` files via the local `writeFile` helper, not through `SourceWriter.writeAll`.
- Phase 41 scope is DUAL-01..04 (the dual-emit toggle for Step 5 verified-extension emission). Moving Step 6+ into the branch is a Phase 42+ scope creep concern.
- Consequence: under `Tasty` mode, `validatedFiles → outputDir` is skipped (no .scala files for verified extensions), but Steps 6+ still write data-class extractors / sealed mirrors / relays / auto-import. The DualEmitWiringTest Tasty case asserts on the `TASTy mode: N emitted, M skipped` log line and the absence of the `[KETTLE-DUAL-EMIT]` divergence summary, NOT on a zero `.scala`-file count. This is intentional and documented inline in the test.

### Reused System.setErr stderr-capture pattern from Plan 41-01

The original PLAN.md scaffold suggested `Console.withErr(ps)(body)`, but Plan 41-01's mid-flight discovery already established that `Console.withErr` only redirects scala-stdlib `Console.err`, NOT `System.err`. Production code uses `System.err.println` directly (consistent with the `[kotlin-interop]` log-line family). Switched all stderr capture in `DualEmitWiringTest` to the proven `System.setErr(ps)` + try/finally + per-suite `Object()` lock pattern.

### munit assert single-arg form requires clue parameter

Discovered RED-side in Task 1: this version of munit (in the kettle build) types `assert` as `(cond: => Boolean, clue: => Any)(implicit loc: munit.Location): Unit` — single-arg `assert(cond)` does not type-check. Added a `clue` argument (`report` itself) to every assert. Folded into the same Task 1 RED→GREEN cycle (no separate commit). Same convention applied proactively to Tasks 2 and 3.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Test scaffold used single-arg `assert(cond)`; this munit requires `assert(cond, clue)`**

- **Found during:** Task 1 RED phase (compile error before any Task 1 test ran)
- **Issue:** `assert(report.contains("..."))` does not compile because `munit.Assertions.assert` requires both `cond: => Boolean` and `clue: => Any`. The Plan's test-scaffold template used the unary form; existing project tests use the binary form (e.g., `EmitModeTest.scala:46`).
- **Fix:** Added `clue` argument (`report` itself) to every `assert` in `DivergenceReportTest`. Same convention applied proactively to Tasks 2 and 3 (no recompile errors there).
- **Files modified:** `plugin/src/test/scala/kotlininterop/tasty/DivergenceReportTest.scala`
- **Verification:** Compile succeeds; all 6 cases run; all green.
- **Committed in:** 7b1972a (folded into Task 1 commit; same RED→GREEN cycle)

**2. [Rule 1 - Bug] scalafmt reformat of DivergenceReport.scala**

- **Found during:** Task 2 verify (sbt scalafmtCheckAll)
- **Issue:** Original DivergenceReport.scala formatHistogram used a multi-line chain (`hist.toList.sortBy(-_._2).map: (k, v) => ...`) that scalafmt prefers to split across three lines (`.toList\n.sortBy(...)\n.map: (k, v) => ...`). The Task 1 commit slipped this past because scalafmtCheckAll was not invoked then.
- **Fix:** Ran `sbt scalafmtAll` to rewrite DivergenceReport.scala into the canonical chained form; folded into the Task 2 commit alongside the new TastyEmitter.scala.
- **Files modified:** `plugin/src/main/scala/kotlininterop/tasty/DivergenceReport.scala`
- **Verification:** sbt scalafmtCheckAll exits 0.
- **Committed in:** 88de851 (folded into Task 2 commit)

---

**Total deviations:** 2 auto-fixed (2× Rule 1 — Bug). Both surface only at the test-scaffold or formatter layers — neither affects functional behavior.
**Impact on plan:** Both auto-fixes folded into the same RED→GREEN cycle as their parent task. No scope creep.

## Issues Encountered

- Dotty parser emits diagnostic noise (`exception caught when loading class UByte: Cyclic reference involving class UByte`) on stderr during the DualEmitWiringTest Tasty/Both cases when Driver attempts to emit files referencing `kotlin.UByte` / `kotlin.UShort` / `kotlin.ULong` / their Array variants. Per-file emission produces a `Left(TastyEmissionFailed("driver reported N error(s): ..."))` for those files; the test passes regardless because the assertion only requires the log lines (`TASTy mode: N emitted, M skipped` / `[KETTLE-DUAL-EMIT] divergence-report`) to be present. This UByte/UShort/ULong cyclic-reference behavior is the v3.0 milestone-known phenomenon scoped to Phase 42 (WRAP-01..03 wrapper-extension two-phase emit) — Plan 41-02 deliberately does not address it.

## User Setup Required

None. All changes are internal: a new pure helper, a placeholder filled with implementation, and a `match` branch in the orchestrator. Default behavior unchanged: running the generator without `-DkotlinInteropEmitMode=...` continues to use Source mode and emit `.scala` files exactly as before. New log line per run: `[kotlin-interop] emit mode: Source` (already added in Plan 41-01); Tasty / Both modes add their own log lines + (in Both mode) the divergence summary block.

## Next Phase Readiness

Plan 41-03 (DUAL-03 — sbt task `generateKotlinTastyArtifacts` + `Compile / unmanagedClasspath` wiring) can now:
- Invoke `kotlininterop.GeneratorMain.main` with `-DkotlinInteropEmitMode=Tasty` and trust the Tasty arm to call `TastyEmitter.emitAll`
- Walk the captured `outDir` paths returned by `TastyEmitter.emitAll` to assemble the `Seq[File]` for `unmanagedClasspath`
- (Optionally) consume the `[KETTLE-DUAL-EMIT] divergence-report` log line to compute Phase 45 cutover-criterion metrics

Phase 42 (WRAP-01..03) can now:
- Revise the per-file chunking in `TastyEmitter.emitAll` to a two-phase wrapper-then-extension scheme — replace the inner `scalaEntries.toSeq.map` with the wrapper-classpath-augmenting two-pass call shape from `legacy.CompileTestHarness.validateWithWrappers`
- Address the UByte/UShort/ULong cyclic-reference Driver phenomenon documented in "Issues Encountered" above

Phase 44 (PARITY-01..05) can now:
- Run dual-emit `Both` mode across all 5 v2.6 production jars; consume the divergence-summary numbers (`source-emit-count`, `tasty-emit-count`, `categorical-divergence`) to assert parity invariants
- Round-trip TASTy via `tasty-query` against the captured `Seq[Path]` from `emitAll` Right results

## Self-Check: PASSED

All claimed artifacts verified on disk; all 3 task commits verified in git log; all 16 net-new tests green; full plugin test suite at 403/403 (0 regressions vs the 387 Plan 41-01 baseline).

- 4 source/test files created — all FOUND
- 2 files modified (TastyEmitter.scala placeholder filled; GeneratorMain.scala Step 5 branch) — verified via `git log -p`
- SUMMARY.md created at expected path
- Task commits 7b1972a, 88de851, b6711a2 all present in `git log --oneline --all`
- MilestoneGateTest 11/11 green; NoLegacyImportsFromTastyTest 4/4 green; sbt scalafmtCheckAll exits 0

---
*Phase: 41-dual-emit-wiring-in-generatormain*
*Completed: 2026-05-06*
