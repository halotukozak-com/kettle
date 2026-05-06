---
phase: 41-dual-emit-wiring-in-generatormain
verified: 2026-05-06T09:53:45Z
status: passed
score: 19/19 must-haves verified
re_verification: null
gaps: []
human_verification: []
notes:
  - "Cosmetic deviation (non-blocking): scalafmtCheckAll currently reports drift in plugin/src/test/scala/kotlininterop/SbtTastyTaskSmokeTest.scala — does not affect goal achievement; flagged below."
---

# Phase 41: Dual-Emit Wiring in GeneratorMain — Verification Report

**Phase Goal:** Wire both emission paths into `GeneratorMain` post-verification, expose
`kotlinInteropEmitMode=Source|Tasty|Both` toggle (default `Source`), publish a parallel sbt task
`generateKotlinTastyArtifacts` feeding `Compile / unmanagedClasspath`. `Both` mode runs both
pipelines and logs (non-gating) divergence for cutover-criterion measurement.

**Verified:** 2026-05-06T09:53:45Z
**Status:** passed
**Re-verification:** No — initial verification

---

## Goal Achievement

### Observable Truths

| #   | Truth                                                                                                                                | Status     | Evidence                                                                                                                                                                                                          |
| --- | ------------------------------------------------------------------------------------------------------------------------------------ | ---------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1   | EmitMode enum exists with `Source`, `Tasty`, `Both` cases                                                                            | VERIFIED   | `EmitMode.scala:12-13`: `enum EmitMode: case Source, Tasty, Both`                                                                                                                                                 |
| 2   | GeneratorMain reads `kotlinInteropEmitMode` once at run entry, defaults to `Source`, never throws on invalid                          | VERIFIED   | `GeneratorMain.scala:20`: `val emitMode = EmitMode.parse(sys.props.get("kotlinInteropEmitMode"))`; `EmitMode.parse` returns `Source` for None / unknown / empty with WARN log                                       |
| 3   | Invalid emitMode value (e.g., `Banana`) emits WARN to stderr and falls back to Source                                                 | VERIFIED   | `EmitMode.scala:39-43`; `EmitModeTest`: 6/6 green; DualEmitWiringTest: "Invalid emitMode (Banana) → fallback to Source with WARN line" green                                                                       |
| 4   | `legacy.SourceWriter.writeAll` exists and centralizes the previously-inlined Step 5 .scala write loop                                 | VERIFIED   | `SourceWriter.scala:33-58`; SourceWriterTest 4/4 green; GeneratorMain delegates to `SourceWriter.writeAll(...)` in Source + Both arms                                                                              |
| 5   | GeneratorMain branches at Step 5 post-validation on `emitMode`; both pipelines consume the SAME `validatedFiles` corpus               | VERIFIED   | `GeneratorMain.scala:213-237`: `emitMode match` with three arms; all arms reference the same `validatedFiles: Map[String, String]` from `compileResult.cleanedFiles` (line 203)                                    |
| 6   | `tasty.TastyEmitter.emitAll(files, classpath, outputRoot): Seq[Either[SkipReason, Path]]` orchestrator over DriverEmissionHarness     | VERIFIED   | `TastyEmitter.scala:43-61`; per-file Driver invocation; `TastyEmitterTest` 5/5 green                                                                                                                              |
| 7   | `tasty.DivergenceReport.format(...)` produces frozen `[KETTLE-DUAL-EMIT] divergence-report` block as first line                       | VERIFIED   | `DivergenceReport.scala:57`; `DivergenceReportTest` 6/6 green (incl. "Format starts with frozen prefix [KETTLE-DUAL-EMIT] divergence-report")                                                                       |
| 8   | Both mode runs SourceWriter THEN TastyEmitter sequentially and prints divergence summary at end                                      | VERIFIED   | `GeneratorMain.scala:225-237`; DualEmitWiringTest "Both mode → .scala files AND [KETTLE-DUAL-EMIT] divergence-report line" green                                                                                  |
| 9   | Default Source mode behavior unchanged — `MilestoneGateTest` 11/11 green                                                              | VERIFIED   | `sbt plugin/testOnly kotlininterop.MilestoneGateTest` → 12 GATE cases reported, all green; GATE-03 confirms ≥2000 generated method count                                                                          |
| 10  | Phase 39 boundary preserved: `NoLegacyImportsFromTastyTest` 4/4 green                                                                 | VERIFIED   | `sbt plugin/testOnly kotlininterop.NoLegacyImportsFromTastyTest` → 4/4 green; `grep -c "import kotlininterop.legacy" tasty/{EmitMode,DivergenceReport,TastyEmitter}.scala` → 0/0/0                                  |
| 11  | v2.5 STATE-01..07 invariant preserved: zero `@volatile var` introduced in GeneratorMain.scala                                         | VERIFIED   | `grep -c "@volatile var" GeneratorMain.scala` → 0; emitMode threaded as local val into the match expression                                                                                                       |
| 12  | sbt declares `generateKotlinTastyArtifacts` taskKey (camelCase) parallel to `generateKotlinExtensions`                                | VERIFIED   | `build.sbt:91`: `val generateKotlinTastyArtifacts = taskKey[Seq[File]](...)`                                                                                                                                       |
| 13  | sbt task forks JVM with `-DkotlinInteropEmitMode=Tasty` and runs `kotlininterop.GeneratorMain`                                        | VERIFIED   | `build.sbt:166`: `.withRunJVMOptions(Vector("-DkotlinInteropEmitMode=Tasty"))`                                                                                                                                     |
| 14  | `Compile / unmanagedClasspath` includes the Tasty artifact directory                                                                 | VERIFIED   | `build.sbt:188`: `Compile / unmanagedClasspath += Attributed.blank((Compile / target).value / "kotlin-interop-tasty")`; `sbt show example/Compile/unmanagedClasspath` includes `example/target/kotlin-interop-tasty` |
| 15  | Existing `generateKotlinExtensions` task + `Compile / sourceGenerators` wiring untouched                                              | VERIFIED   | `build.sbt:83` taskKey + `:149`: `Compile / sourceGenerators += generateKotlinExtensions.taskValue` both unchanged                                                                                                |
| 16  | TASTy captures relocated from temp dirs into stable outputDir via `relocateCaptures`                                                  | VERIFIED   | `GeneratorMain.scala:361-388`; called from Tasty arm (line 219) and Both arm (line 228); deletes temp dirs after copy                                                                                              |
| 17  | SbtTastyTaskSmokeTest 4-case suite verifies the runtime contract                                                                     | VERIFIED   | `SbtTastyTaskSmokeTest.scala`; `sbt plugin/testOnly kotlininterop.SbtTastyTaskSmokeTest` → 4/4 green                                                                                                              |
| 18  | DualEmitWiringTest covers all 5 modes: default, explicit Source, Tasty, Both, invalid (Banana) fallback                              | VERIFIED   | `DualEmitWiringTest.scala`; `sbt plugin/testOnly kotlininterop.DualEmitWiringTest` → 5/5 green                                                                                                                     |
| 19  | All Phase 41 task commits documented in SUMMARYs are present in git log                                                              | VERIFIED   | `git log --oneline` shows: a94a8d3, 5644d5b, 9503c91 (41-01); 7b1972a, 88de851, b6711a2 (41-02); 47c8f75, 6845bbc, 2ecd2dc (41-03)                                                                                  |

**Score:** 19/19 truths verified

---

### Required Artifacts

| Artifact                                                                  | Expected                                                                | Status     | Details                                                                              |
| ------------------------------------------------------------------------- | ----------------------------------------------------------------------- | ---------- | ------------------------------------------------------------------------------------ |
| `plugin/src/main/scala/kotlininterop/tasty/EmitMode.scala`                | `enum EmitMode` + `parse(Option[String]): EmitMode`                     | VERIFIED   | 43 LOC; both required APIs present; no legacy import; no isInstanceOf                |
| `plugin/src/main/scala/kotlininterop/legacy/SourceWriter.scala`           | `object SourceWriter` + `def writeAll(...)`                             | VERIFIED   | 65 LOC; writeAll + private writeOne; Step 5 cluster fully extracted                  |
| `plugin/src/main/scala/kotlininterop/tasty/TastyEmitter.scala`            | `def emitAll(files, cp, outputRoot): Seq[Either[SkipReason, Path]]`     | VERIFIED   | 62 LOC; per-file Driver invocation orchestrator; placeholder fully filled            |
| `plugin/src/main/scala/kotlininterop/tasty/DivergenceReport.scala`        | `object DivergenceReport.format(...)` with frozen `[KETTLE-DUAL-EMIT]` | VERIFIED   | 80 LOC; pure helper; histogram-sorted; Phase 39 boundary preserved                   |
| `plugin/src/main/scala/kotlininterop/GeneratorMain.scala`                 | `emitMode match` branch + relocateCaptures + `EmitMode.parse` read     | VERIFIED   | All three present; lines 20 (read), 213-237 (branch), 361-388 (relocate)             |
| `build.sbt`                                                               | taskKey + body + unmanagedClasspath wiring                             | VERIFIED   | All three present; lines 91 (taskKey), 150-179 (body), 188 (unmanagedClasspath)      |
| `plugin/src/test/scala/kotlininterop/tasty/EmitModeTest.scala`            | 6+ munit cases                                                          | VERIFIED   | 6/6 cases green                                                                       |
| `plugin/src/test/scala/kotlininterop/legacy/SourceWriterTest.scala`       | 4+ munit cases                                                          | VERIFIED   | 4/4 cases green                                                                       |
| `plugin/src/test/scala/kotlininterop/tasty/TastyEmitterTest.scala`        | 5+ munit cases                                                          | VERIFIED   | 5/5 cases green                                                                       |
| `plugin/src/test/scala/kotlininterop/tasty/DivergenceReportTest.scala`    | 5+ munit cases                                                          | VERIFIED   | 6/6 cases green                                                                       |
| `plugin/src/test/scala/kotlininterop/DualEmitWiringTest.scala`            | 5 munit cases (default/Source/Tasty/Both/invalid)                       | VERIFIED   | 5/5 cases green                                                                       |
| `plugin/src/test/scala/kotlininterop/SbtTastyTaskSmokeTest.scala`         | 4+ munit cases                                                          | VERIFIED   | 4/4 cases green                                                                       |
| `plugin/src/test/scala/kotlininterop/GeneratorMainEmitModeReadTest.scala` | 2 munit cases (Tasty explicit + Source default log)                     | VERIFIED   | 2/2 cases green                                                                       |
| `plugin/src/test/scala/kotlininterop/testutil/JvmGlobalLock.scala`        | Shared cross-suite lock                                                | VERIFIED   | Object exists; used by 4 suites (DualEmitWiringTest, GeneratorMainEmitModeReadTest, SbtTastyTaskSmokeTest, EmitModeTest) |

---

### Key Link Verification

| From                      | To                                          | Via                                                       | Status      | Details                                                                                            |
| ------------------------- | ------------------------------------------- | --------------------------------------------------------- | ----------- | -------------------------------------------------------------------------------------------------- |
| `GeneratorMain.scala:8`   | `kotlininterop.tasty.{DivergenceReport, EmitMode, TastyEmitter}` | enumerated import group                                  | WIRED       | `import kotlininterop.tasty.{DivergenceReport, EmitMode, TastyEmitter}` present                    |
| `GeneratorMain.scala:7`   | `kotlininterop.legacy.SourceWriter`         | enumerated import group                                  | WIRED       | `legacy.{... , SourceWriter, ...}` import present                                                  |
| `GeneratorMain.scala:20`  | `EmitMode.parse(sys.props.get("kotlinInteropEmitMode"))` | run-entry single read                                | WIRED       | Read once at entry; `[kotlin-interop] emit mode: $emitMode` log line                              |
| `GeneratorMain.scala:215` | `SourceWriter.writeAll(outputDir, validatedFiles, compileResult.failures)` | Source arm of emitMode match                       | WIRED       | Arm body delegates to legacy.SourceWriter; behavior unchanged from pre-refactor Source mode        |
| `GeneratorMain.scala:218` | `TastyEmitter.emitAll(validatedFiles, cp, outputRoot)` | Tasty arm                                            | WIRED       | Same `validatedFiles` consumed; `cp` is the same classpath used by Step 5b CompileTestHarness     |
| `GeneratorMain.scala:227` | `TastyEmitter.emitAll(...)`                 | Both arm                                                  | WIRED       | Sequential after `SourceWriter.writeAll` (legacy first, tasty second per CONTEXT.md ordering)     |
| `GeneratorMain.scala:229` | `DivergenceReport.format(sourceEmitCount, sourceSkips, tastyResults)` | Both arm divergence summary                  | WIRED       | Wrapped by `System.err.println(report)` on line 234 — divergence emitted on stderr                |
| `TastyEmitter.scala:57`   | `DriverEmissionHarness.emit(files, classpath, retainOutput=true)` | per-file delegation                                | WIRED       | `scalaEntries.toSeq.map: (name, content) => DriverEmissionHarness.emit(...)` aggregates Eithers   |
| `GeneratorMain.scala:219` | `relocateCaptures(tastyResults, outputDir)` | Tasty arm capture relocation                              | WIRED       | Walks each `Right(tempDir)`; copies regular files into outputDir; deletes temp dir                |
| `GeneratorMain.scala:228` | `relocateCaptures(tastyResults, outputDir)` | Both arm capture relocation                               | WIRED       | Same helper called in Both arm                                                                     |
| `build.sbt:166`           | `kotlininterop.GeneratorMain`               | `Fork.java(...)` with `-DkotlinInteropEmitMode=Tasty`     | WIRED       | sbt task forks JVM with the system property + cp = `pluginJar +: kotlinJars`                       |
| `build.sbt:188`           | `Compile / unmanagedClasspath`              | `Attributed.blank((Compile / target).value / "kotlin-interop-tasty")` | WIRED | Static outputDir wiring (cyclic-reference-safe per Plan 41-03 Decision); verified via `sbt show example/Compile/unmanagedClasspath` |

All key links verified WIRED.

---

### Requirements Coverage

| Requirement | Source Plan | Description                                                                                                                                  | Status      | Evidence                                                                                                          |
| ----------- | ----------- | -------------------------------------------------------------------------------------------------------------------------------------------- | ----------- | ----------------------------------------------------------------------------------------------------------------- |
| DUAL-01     | 41-02       | `GeneratorMain` orchestrator branches at Step 7 (post-verification) → Step 8 (emission); both pipelines consume the same verified corpus    | SATISFIED   | `GeneratorMain.scala:213-237` `emitMode match` branch over shared `validatedFiles`; DualEmitWiringTest 5/5 green |
| DUAL-02     | 41-01       | System-property toggle `kotlinInteropEmitMode=Source|Tasty|Both` (default Source) read at entry                                              | SATISFIED   | `EmitMode.scala` enum + parse helper; `GeneratorMain.scala:20` single read; EmitModeTest 6/6 + GeneratorMainEmitModeReadTest 2/2 green |
| DUAL-03     | 41-03       | New sbt task `generateKotlinTastyArtifacts` parallel to `generateKotlinExtensions`; output → `Compile / unmanagedClasspath`; per-task cache | SATISFIED   | `build.sbt:91` taskKey + `:150` body + `:188` unmanagedClasspath wiring; SbtTastyTaskSmokeTest 4/4 green; `sbt show` confirms |
| DUAL-04     | 41-02       | Both mode runs both pipelines; emission counts + skip reasons compared at end-of-run; divergence logged (informational, non-gating)         | SATISFIED   | `DivergenceReport.scala` frozen format; `GeneratorMain.scala:225-237` Both-arm prints summary; DivergenceReportTest 6/6 + DualEmitWiringTest "Both mode" green |

All four requirements declared in plan frontmatter (DUAL-01, DUAL-02, DUAL-03, DUAL-04) are SATISFIED. Cross-reference against `.planning/REQUIREMENTS.md` line 142-145 confirms all four already marked Complete in REQUIREMENTS.md and ROADMAP.md (line 213: Phase 41 row "3/3 Complete 2026-05-06"). No orphaned requirements detected.

---

### Anti-Patterns Found

| File                                                                  | Line | Pattern                                                | Severity   | Impact                                                                                                                                  |
| --------------------------------------------------------------------- | ---- | ------------------------------------------------------ | ---------- | --------------------------------------------------------------------------------------------------------------------------------------- |
| `plugin/src/test/scala/kotlininterop/SbtTastyTaskSmokeTest.scala`     | 113-122, 189-194 | scalafmt drift (multi-line stripMargin + 2× long-arg `assert`) | Warning    | Cosmetic only — `sbt scalafmtCheckAll` reports 1 file needs reformatting. Does NOT affect goal achievement, test passing, or production runtime. SUMMARY 41-03 claims `scalafmtCheckAll exits 0` — this claim is incorrect for the current working tree. |

No TODO/FIXME/PLACEHOLDER, `console.log` placeholders, or stub implementations found in production sources. Zero `@volatile var` introductions in `GeneratorMain.scala` (v2.5 STATE-01..07 lock honored). Zero `isInstanceOf` in any of the 5 modified production files. Zero `import kotlininterop.legacy` in any tasty/* file (Phase 39 boundary preserved).

---

### Human Verification Required

None — all goal-defining behaviors are programmatically verified by automated tests. The cosmetic scalafmt drift noted above is auto-fixable via `sbt scalafmtAll` and is not blocking goal achievement.

---

### Gaps Summary

No goal-level gaps. Phase 41 goal achieved: dual-emit infrastructure is wired end-to-end through GeneratorMain with all three modes (Source default / Tasty / Both) functioning, the parallel sbt task is wired into `Compile / unmanagedClasspath`, and the `[KETTLE-DUAL-EMIT] divergence-report` summary block is emitted in Both mode with the frozen format that Phase 45 cutover criterion will grep.

The single deviation (scalafmt drift in `SbtTastyTaskSmokeTest.scala`) is cosmetic, contradicts the SUMMARY 41-03 self-check claim, but does not affect any of the 19 observable truths or 4 requirements. It is one `sbt scalafmtAll` away from clean.

**Boundary checks (all preserved):**
- Phase 39 boundary: `NoLegacyImportsFromTastyTest` 4/4 green; zero legacy imports in tasty/* files.
- v2.5 STATE-01..07 lock: zero `@volatile var` in GeneratorMain.scala.
- Default Source mode unchanged: `MilestoneGateTest` GATE-01a..03b all green; GATE-03 confirms ≥2000 generated methods preserved; AVOIDABLE-skip count unchanged on Source path.

---

_Verified: 2026-05-06T09:53:45Z_
_Verifier: Claude (gsd-verifier)_
