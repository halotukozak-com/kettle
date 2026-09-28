---
phase: 58-contained-mapper-consumer-path-fixes
plan: 06
subsystem: consumer-tooling
tags: [sbt, mill, gradle, scala, kettle-consumer-support, doctor, diagnostics, scalafmt]

# Dependency graph
requires:
  - phase: 58-contained-mapper-consumer-path-fixes
    plan: 05
    provides: "KettleDoctorReport.report/render/of, LINE_PREFIX, ROW_PATTERN (kettle-consumer-support); gradle kettleDoctor task"
provides:
  - "sbt kettleDoctor: a taskKey[Unit] printing the shared report for Compile and Runtime, via a fresh Classpaths.managedJars(...) read that never triggers substitution"
  - "mill <module>.kettleDoctor: a Task.Command printing the shared report for compile and runtime, via new kettleRawCompileClasspath / kettleDoctorRunEntries raw-read tasks that never trigger substitution"
  - "kettle-sbt-plugin compiling under Scala 2.12 again, with .scalafmt.conf permanently scoped to scala212 for that module"
  - "a real three-tool (Gradle/sbt/Mill) subprocess test proving all three print an identical-shaped report with identical decisions for the same real dependency set (ROADMAP SC4)"
affects: [58-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "sbt/Mill doctor tasks call KettleDoctorReport.report(...) directly (Kotlin @JvmStatic, callable from Scala without .INSTANCE) -- same shared decision/line-format function every delivery layer uses, never reimplemented"
    - "Mill: a separate doctor-only raw-classpath task (kettleDoctorRunEntries = resolvedRunMvnDeps()) is required wherever the real substituting override's own raw-read (super.runClasspath()) would transitively trigger compile() -> the substituting compileClasspath override -- reusing the real override's raw-read for a read-only command silently derives"

key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/KettleDoctorCrossToolTest.kt
  modified:
    - kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala
    - kettle-mill-plugin/src/dev/kettle/mill/KettleModule.scala

key-decisions:
  - "sbt kettleDoctor reads Classpaths.managedJars(config, classpathTypes.value, update.value) directly -- the exact same non-cyclic construction scopedOverride already uses -- rather than depending on managedClasspath.value, so the task can never trigger the substituting override"
  - "Mill's kettleDoctor cannot reuse the real overrides' own raw-classpath tasks for the runtime scope: kettleRawRunClasspath (super.runClasspath()) pulls in this module's own compiled output, which transitively calls compile() -> compileClasspath() -- dynamically dispatched to the SUBSTITUTING override. A new kettleDoctorRunEntries task (JavaModule's own resolvedRunMvnDeps(), no compile() anywhere in its graph) is doctor's dedicated, compile-free view; the real runClasspath override is untouched"
  - "kettleRawCompileClasspath (super.compileClasspath()) IS safe to share between the real override and kettleDoctor -- JavaModule's compileClasspath is pure dependency resolution (resolvedMvnDeps + local compile inputs), it never calls compile()"

requirements-completed: [DOCTOR-01]

# Metrics
duration: ~100min
completed: 2026-09-28
---

# Phase 58 Plan 06: sbt/Mill kettleDoctor + real three-tool identical-shape proof Summary

**`sbt kettleDoctor` and `mill <module>.kettleDoctor` now print the same shared `KettleDoctorReport` Gradle's `kettleDoctor` already printed, proven identical-shaped and identically-decisioned across all three tools by one real three-subprocess JUnit test with committed transcripts (ROADMAP SC4), plus the kettle-sbt-plugin Scala 2.12 compile fix confirmed already in place.**

## Performance

- **Duration:** ~100 min (dominated by real sbt/Mill/Gradle subprocess builds -- 6 full test runs totaling ~52 min of Gradle test-task wall time alone)
- **Completed:** 2026-09-28
- **Tasks:** 3
- **Files modified:** 4 (2 created, 2 modified; 1 evidence file copied from test output)

## Accomplishments
- `sbt kettleDoctor`: a real `taskKey[Unit]` in `kettle-sbt-plugin` printing `KettleDoctorReport.report("sbt", ...)` for both `Compile` and `Runtime`, reading a fresh `Classpaths.managedJars(...)` call (never `managedClasspath.value`), proven via a real `sbt publish` + real consumer (`SbtPluginSubstitutionTest`, unchanged substitution behavior).
- `mill <module>.kettleDoctor`: a real `Task.Command` in `kettle-mill-plugin` printing `KettleDoctorReport.report("mill", ...)` for both `compile` and `runtime`, proven via a real Mill publish + real consumer (`MillPluginSubstitutionTest`, unchanged substitution behavior).
- A genuine bug found and fixed while building the cross-tool proof: Mill's `runClasspath` transitively depends on `compile()` (via `localRunClasspath` pulling in `compile().classes`), and `compile()` itself depends on `compileClasspath()` -- which Scala/Mill dynamically dispatches to `KettleModule`'s own SUBSTITUTING override. Reusing the real `runClasspath` override's raw-read task for `kettleDoctor` therefore silently derived and cached the fixture jar on the very first "before any build" doctor call. Fixed with a dedicated, compile-free `kettleDoctorRunEntries` task (`resolvedRunMvnDeps()`, JavaModule's own pure runtime-scope dependency resolution) used only by `kettleDoctor`; the real `runClasspath` override is untouched.
- `KettleDoctorCrossToolTest`: one real, `@Timeout(45, MINUTES)` subprocess test building a Gradle consumer, an sbt consumer (doctor -> compile -> doctor), and a Mill consumer (doctor -> compile -> doctor) against the SAME real dependency set (`com.example:kettle-dataenum-fixture:1.0` + `kotlin-stdlib`), asserting: every row from every tool matches `KettleDoctorReport.ROW_PATTERN`; the fixture jar is `WOULD_SUBSTITUTE` and kotlin-stdlib is `WOULD_SKIP_KOTLIN_RUNTIME` on all three tools, both scopes; Gradle's fixture row is always `cache=TOOL_MANAGED`; sbt/Mill's fixture row is `cache=MISS` before the first real compile and `cache=HIT` after; and the first sbt/Mill doctor call derives nothing (empty cache dir, no derivation banner in its output). Verbatim transcripts of all 5 doctor runs + a comparison table are committed as evidence.
- Confirmed (not re-fixed) that the kette-sbt-plugin Scala 2.12 regression from Phase 57's `deferred-items.md` §1 was already resolved earlier in this session (commit `84df7023`, outside any plan) -- see "New findings" below.

## Task Commits

1. **Task 1: sbt kettleDoctor task** - `26a0fe8f` (feat)
2. **Task 2: mill kettleDoctor command** - `db56d32d` (feat)
3. **Task 3: cross-tool identical-shape proof (includes the runClasspath/compile() fix)** - `95e1bdec` (test)

**Plan metadata:** this SUMMARY's own commit (not yet created).

_Note: Task 1's `if...then` restoration and `.scalafmt.conf` scoping (the plan's own step 1-2) required NO new commit -- both were already present on disk, done in this same session outside any plan (commit `84df7023`). See "New findings"._

## Files Created/Modified
- `kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala` - added the `kettleDoctor` `taskKey[Unit]` + `kettleDoctorSetting`, calling `KettleDoctorReport.report("sbt", ...)` for `Compile`/`Runtime` via a fresh `Classpaths.managedJars(...)` read
- `kettle-mill-plugin/src/dev/kettle/mill/KettleModule.scala` - added `kettleDoctor(): Command[Unit]`, `kettleDoctorRunEntries` (doctor-only compile-free runtime-scope read), and documented why `kettleRawCompileClasspath` is shareable but `kettleRawRunClasspath` is not
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/KettleDoctorCrossToolTest.kt` - the real three-tool identical-shape proof test
- `.planning/phases/58-contained-mapper-consumer-path-fixes/evidence/58-06-doctor-cross-tool.txt` - verbatim doctor output from all 5 runs (Gradle x1, sbt x2, Mill x2) + comparison table, copied from the test's own `build/doctor-evidence/` output, header already included by the test itself (date, gradle/sbt/mill/scala/kotlin/kettle versions, launcher paths)

## Decisions Made
- See `key-decisions` in frontmatter above (sbt's fresh-read pattern; Mill's dedicated doctor-only runtime-scope task and why it's required; why compile-scope IS safely shareable).
- `.scalafmt.conf`'s existing `fileOverride` glob (`glob:**/kettle-sbt-plugin/src/main/**`, scoping `runner.dialect = scala212`) was left as-is rather than widened to the plan's suggested `**/kettle-sbt-plugin/**`: `kettle-sbt-plugin` has no `src/test` directory at all (`ls kettle-sbt-plugin/src/` shows only `main/`), so the narrower glob already covers the entire module. Widening it would have been a no-op change with no behavioral difference.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Mill `kettleDoctor` silently derived on its first "before compile" call**
- **Found during:** Task 3, running `KettleDoctorCrossToolTest` for the first time
- **Issue:** `kettleDoctor`'s runtime-scope entries came from `kettleRawRunClasspath` (`super.runClasspath()`), which -- via `JavaModule.localRunClasspath` pulling in `compile().classes` -- transitively calls `compile()`, which needs `compileClasspath()`, dynamically dispatched to `KettleModule`'s own SUBSTITUTING `compileClasspath` override. The very first "before any build" `probe.kettleDoctor` call therefore derived and cached the fixture jar as a side effect, and the test caught it: `[mill/compile] fixture row before compile is not cache=MISS: ... cache=HIT ...`.
- **Fix:** Added a new `kettleDoctorRunEntries: T[Seq[PathRef]] = Task { resolvedRunMvnDeps() }` task -- `JavaModule`'s own pure runtime-scope coursier resolution, with no `compile()` call anywhere in its dependency graph -- and pointed `kettleDoctor`'s runtime-scope read at it instead of `kettleRawRunClasspath`. The real `runClasspath` override (and `kettleRawRunClasspath`, still used only by that override) is completely unchanged, so `probe.run`'s classpath (which legitimately needs the module's own compiled output) still works exactly as before.
- **Files modified:** `kettle-mill-plugin/src/dev/kettle/mill/KettleModule.scala`
- **Verification:** `KettleDoctorCrossToolTest` passed after the fix (all 5 doctor runs: correct MISS-before/HIT-after on sbt and Mill, TOOL_MANAGED on Gradle, zero derivation on the first sbt/Mill doctor call); `MillPluginSubstitutionTest` re-run afterward and still passes (real substitution on both `compileClasspath` and `runClasspath` unchanged).
- **Committed in:** `95e1bdec` (Task 3 commit, since the bug was found and fixed while writing that task's own test)

---

**Total deviations:** 1 auto-fixed (Rule 3 - blocking). Root cause was specific to Mill's task-dependency graph (dynamic dispatch of an internally-called `compileClasspath()` from within `super.runClasspath()`'s own default body) -- not something a static read of the plan's suggested code could have caught without actually running it. No scope creep: the fix only added one new read-only task; the real substitution overrides are byte-for-byte unchanged from before this plan.

## New findings

- The kettle-sbt-plugin Scala 2.12 regression recorded in `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/deferred-items.md` §1 (a repo-wide scalafmt run had rewritten `if (c) ...` to `if c then ...` in 5 sites across `KettleClasspathOverride.scala`/`KettlePlugin.scala`, breaking Scala 2.12 compilation) was **already fixed before this plan started**, in the same session but outside any plan, via commit `84df7023` ("fix(kettle-sbt-plugin): revert scala3 if/then syntax broken under Scala 2.12", found during Phase 57's 57-01 BSP-export probe). That commit also already added the `.scalafmt.conf` `fileOverride` scoping `scala212` to `kettle-sbt-plugin/src/main/**`. This plan's Task 1 step 1 (`grep -nE "\bif .* then\b|\bthen$" kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/*.scala`) found nothing to fix, exactly as the plan anticipated ("If the grep finds nothing, skip this step and say so in the SUMMARY") -- confirmed by direct compile (`sbt compile` in `kettle-sbt-plugin/`, clean) and by `SbtPluginSubstitutionTest` passing.
- Gradle's `kettleDoctor` (from 58-05) reports `cache=TOOL_MANAGED` by design for every would-substitute row -- Gradle's own `@CacheableTransform` cache is authoritative and not inspectable without resolving the transform. This is disclosed, not a defect; confirmed identical across all 3 tools' would-substitute DECISION even though the cache VALUE differs by design.

## Issues Encountered

- Two of the five real Gradle test-task invocations in this plan were interrupted by external, unrelated causes and simply re-run: one hit a `Gradle build daemon has been stopped: stop command received` mid-build (a concurrent GSD agent elsewhere in this working tree stopped the shared Gradle daemon), the other predated the Mill fix above and failed on the real assertion the fix addresses. Both are accounted for above; the final full plan `<verification>` command (`SbtPluginSubstitutionTest` + `MillPluginSubstitutionTest` + all `KettleDoctor*` tests together) ran clean in one pass with zero failures/skips.
- No unexpected git-index conflicts were hit while committing this plan's three task commits (unlike 58-05's documented contention) -- each `git add`/`git status`/`git commit` cycle showed only this plan's own intended files staged.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `sbt kettleDoctor` and `mill <module>.kettleDoctor` are real, tested entry points delegating to the same `KettleDoctorReport` Gradle's `kettleDoctor` (58-05) already uses -- no delivery layer has its own reimplementation of the decision logic or line format.
- ROADMAP SC4 is proven with real evidence: `.planning/phases/58-contained-mapper-consumer-path-fixes/evidence/58-06-doctor-cross-tool.txt` (verbatim transcripts of all 5 doctor runs + comparison table, `DOCTOR-SHAPE-IDENTICAL: yes`).
- Per this plan's own instructions, `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, and `.planning/STATE.md` were deliberately NOT touched, and no `gsd-tools` state/roadmap/requirements-mutating subcommand was run -- 58-07 (the phase's closing plan) does all bookkeeping by hand, including marking `DOCTOR-01` complete and recording the cache=TOOL_MANAGED disclosure and the Mill `compile()`-dispatch finding above if useful context for that closing writeup.

---
*Phase: 58-contained-mapper-consumer-path-fixes*
*Completed: 2026-09-28*

## Self-Check: PASSED

All 5 created/modified files verified present on disk; all 3 task commit hashes
(`26a0fe8f`, `db56d32d`, `95e1bdec`) verified present in `git log --oneline --all`.
