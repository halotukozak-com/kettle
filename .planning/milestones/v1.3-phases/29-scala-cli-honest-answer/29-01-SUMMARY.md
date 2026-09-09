---
phase: 29-scala-cli-honest-answer
plan: 01
subsystem: testing
tags: [scala-cli, sbt, kettle-sbt-plugin, tasty, integration-test, external-launcher]

# Dependency graph
requires:
  - phase: 27-sbt-delivery
    provides: SbtPluginFixture.publishOnce (real published kettle-sbt-plugin), ExternalLauncher.runSbt, TASTY-only construct + KETTLE-SBT-RUN pattern
  - phase: 26-foundation-spikes-sbt-mill-scope-lock
    provides: ExternalLauncher subprocess harness, isolationRoot, publishFixture, extractClasspathLine, TOOL_LEAK_DENYLIST, LocalMavenRepoFixture
provides:
  - "ExternalLauncher.runScalaCli + SCALA_CLI_LAUNCHER_PROPERTY + SCALA_CLI_EVIDENCE_DIR_PROPERTY + recordScalaCliEvidence"
  - "isolationRoot now also creates a per-run scalacli/ dir (SCALA_CLI_HOME isolation)"
  - "kettle.scalaCliLauncher + kettle.scalaCliEvidence.dir wired in kettle-gradle-plugin tasks.test"
  - "ScalaCliExportSbtTest — real scala-cli export --sbt -> kettle-sbt-plugin retrofit -> forked-JVM run, with a genuinely-failing negative control"
  - "Three committed evidence files (export tree, negative control, forked-JVM run output)"
affects: [29-02, 29-03, scala-cli, docs-USAGE]

# Tech tracking
tech-stack:
  added: [scala-cli 1.16.0 (test-time external tool)]
  patterns:
    - "runScalaCli covers ONLY the export subcommand; everything downstream is driven by the existing runSbt/runMill against the EXPORTED dir"
    - "phase-scoped evidence dir + recordScalaCliEvidence twin, never touching Phase 26/27/28 verdict-cited evidence"
    - "export invocation passes --power explicitly (isolated SCALA_CLI_HOME does not inherit global power config)"

key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ScalaCliExportSbtTest.kt
    - .planning/phases/29-scala-cli-honest-answer/evidence/29-01-export-sbt-tree.txt
    - .planning/phases/29-scala-cli-honest-answer/evidence/29-01-export-sbt-negative-control.txt
    - .planning/phases/29-scala-cli-honest-answer/evidence/29-01-export-sbt-run-output.txt
  modified:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ExternalLauncher.kt
    - kettle-gradle-plugin/build.gradle.kts

key-decisions:
  - "runScalaCli passes --power explicitly on every invocation — scala-cli gates `export` behind power mode and the per-run isolated SCALA_CLI_HOME does not inherit any global `power` config (29-RESEARCH's manual run used a warmed, non-isolated home)"
  - "Verified against sbt only (CONTEXT.md's lower-risk default); Mill redirect is a separate later plan"

patterns-established:
  - "runScalaCli: real scala-cli subprocess for `export` only, COURSIER_CACHE + SCALA_CLI_HOME isolated per run, JAVA_OPTS stripped, JAVA_HOME kept"
  - "recordScalaCliEvidence: Phase-29 twin of recordEvidence writing to kettle.scalaCliEvidence.dir"

requirements-completed: []

# Metrics
duration: ~40min wall (mostly the 32-min full-spike regression run)
completed: 2026-09-09
---

# Phase 29 Plan 01: scala-cli export --sbt Honest-Answer Proof Summary

**A real `scala-cli export --sbt` of a scala-cli project carrying the plain `kettle-dataenum-fixture` jar, retrofitted with the freshly-published `kettle-sbt-plugin` (three measured edits), compiles a TASTY-only Scala 3 construct and prints `KETTLE-SCALACLI-RUN=8` from a real forked JVM — with a negative control that genuinely fails without the plugin.**

## Performance

- **Duration:** ~40 min wall clock (the standalone acceptance test runs in ~85 s; the mandated full-spike regression run took 31 min 47 s)
- **Started:** 2026-09-09T11:55:00Z (approx)
- **Completed:** 2026-09-09T12:40:00Z (approx)
- **Tasks:** 2
- **Files modified:** 2 modified, 4 created

## Accomplishments

- `ExternalLauncher.runScalaCli` + `recordScalaCliEvidence` + `SCALA_CLI_LAUNCHER_PROPERTY` + `SCALA_CLI_EVIDENCE_DIR_PROPERTY` added; `isolationRoot` now creates a `scalacli/` per-run dir wired to `SCALA_CLI_HOME`.
- `kettle.scalaCliLauncher` (default `/opt/homebrew/bin/scala-cli`) and `kettle.scalaCliEvidence.dir` wired into `kettle-gradle-plugin`'s `tasks.test`.
- `ScalaCliExportSbtTest` — passes (not skipped) against real scala-cli 1.16.0 + real sbt 1.10.7. The exported project's `Runtime / fullClasspath` carries the derived TASTY jar `f73cae8f…-0.1.0-SNAPSHOT-3.8.4.jar` and NOT `kettle-dataenum-fixture-1.0.jar`; `KETTLE-SCALACLI-RUN=8` printed from `[info] running (fork) kettle.consumer.transform.TransformMain`.
- Negative control (exported project, no plugin) genuinely fails to compile the TASTY-only construct — the test is not a no-op.
- Full `dev.kettle.gradle.spike.*` suite still green (BUILD SUCCESSFUL, 31m47s); the `isolationRoot` addition disturbed nothing.
- Frozen nine-path `src/main` boundary byte-unchanged; Phase 26/27/28 evidence dirs reverted after the full-suite run cosmetically regenerated them (established 26-05 precedent).

## Task Commits

1. **Task 1: runScalaCli + scala-cli evidence dir + Gradle wiring** — `6b5cb5b` (feat)
2. **Task 2: ScalaCliExportSbtTest (real export + negative control + forked run)** — `bccb337` (test)

## Files Created/Modified

- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ExternalLauncher.kt` — added `runScalaCli`, `recordScalaCliEvidence`, two constants; `isolationRoot` gains `scalacli/`.
- `kettle-gradle-plugin/build.gradle.kts` — two new `systemProperty` lines in `tasks.test` (`kettle.scalaCliLauncher`, `kettle.scalaCliEvidence.dir`).
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ScalaCliExportSbtTest.kt` — the SCALACLI-01 sbt-redirect acceptance test.
- `.planning/phases/29-scala-cli-honest-answer/evidence/29-01-export-sbt-tree.txt` — measured exported tree + verbatim exported `build.sbt`/`build.properties` + full export output.
- `.planning/phases/29-scala-cli-honest-answer/evidence/29-01-export-sbt-negative-control.txt` — negative control command, exit 1, full compiler errors, `FAILED-AS-EXPECTED`.
- `.planning/phases/29-scala-cli-honest-answer/evidence/29-01-export-sbt-run-output.txt` — final plugins.sbt/build.sbt, rewritten Main.scala, derived jar zip entries, Runtime classpath, compile+classpath+run outputs, `PASS`.

## Measured Evidence (for 29-02 / 29-03 to build on)

### Exported `sbt.version`
`scala-cli export --power --sbt` (scala-cli 1.16.0) writes **`sbt.version=2.0.1`** into `project/build.properties` — exactly the sbt-2.x pitfall 29-RESEARCH measured. Patched by hand to `1.10.7` before any sbt invocation.

### Exported tree (exactly 3 files, nothing else)
```
build.sbt
project/build.properties
src/main/scala/Main.scala
```
- No `project/plugins.sbt` (must be created from scratch — confirmed absent).
- `build.sbt` translates the scala-cli directives correctly: `scalaVersion := "3.8.4"`, a `resolvers ++= Seq("repo-0" at "file://…/fixture-repo")` line, and TWO `libraryDependencies ++= Seq(...)` blocks (one default-scope, one auto-duplicated `% Test`). Plain Kotlin dep + custom file-repo both survive export.
- No `Compile / run / fork := true` (added by hand).

### Negative control actual error text (exported project, no Kettle plugin, `sbt compile`, exit 1)
```
[error] method copy in class Money: (x$0: Int, x$1: String): kettle.dataenum.Money does not have a parameter amount
[error] [E127] Pattern Match Error: kettle.dataenum.Money cannot be used as an extractor in a pattern
        because it lacks an unapply or unapplySeq method with the appropriate signature
[error] [E006] Not Found Error: Not found: amount
[error] three errors found
[error] (Compile / compileIncremental) Compilation failed
```

### Successful retrofitted run
- `sbt compile`: `Kettle: deriving [compile] kettle-dataenum-fixture-1.0.jar (cache miss …)` → `Kettle: derived …/kettle-derived/f73cae8f…-0.1.0-SNAPSHOT-3.8.4.jar — patched=9 created=0 backed=14 skipped=0`.
- `sbt export Runtime / fullClasspath`: `Kettle: cache hit [runtime]` / `[compile]`; derived jar present, plain fixture jar absent.
- `sbt run`: `[info] running (fork) kettle.consumer.transform.TransformMain` → `KETTLE-SCALACLI-RUN=8` → `[success] Total time: 2 s`.

### Wall-clock costs (from the full-spike run; sbt/scala-cli caches cold per-run @TempDir isolation)
| Step | Cost |
|---|---|
| Whole `ScalaCliExportSbtTest` (JUnit `time=`) | **84.7 s** |
| `scala-cli export --power --sbt` (cold isolated COURSIER_CACHE — downloads scala3-compiler + sbt bridge + jline + kotlin-stdlib) | ~30–40 s of the 84.7 s |
| Negative-control `sbt compile` | sbt-reported 8 s + first-invocation sbt boot |
| Retrofitted `sbt compile` (incl. out-of-process Kettle derivation) | sbt-reported 9 s |
| `sbt export Runtime / fullClasspath` | < 5 s (cache hit) |
| Forked `sbt run` | sbt-reported 2 s |

Note: standalone (outside the spike suite) the test additionally pays a one-time `SbtPluginFixture.publishOnce()` real `sbt publish` of `kettle-sbt-plugin` (~20–40 s, shared across the whole test JVM). Budget 29-02/29-03 against ~85 s per scala-cli-export-then-sbt integration test + one shared plugin publish.

## Decisions Made

- **`--power` on every `runScalaCli` export call.** scala-cli's `export` subcommand is power-gated; the isolated per-run `SCALA_CLI_HOME` does not carry the machine's global `scala-cli config power true`, so the flag must be explicit. 29-RESEARCH did not hit this because its manual run used the warmed, non-isolated home. 29-02 (Mill redirect) must do the same.
- **sbt only for this plan.** CONTEXT.md's stated lower-risk default; the Mill redirect is 29-02's job.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] scala-cli `export` requires `--power`**
- **Found during:** Task 2 (first real test run)
- **Issue:** `scala-cli export --sbt …` exited 1 with `Unrecognized argument: The --sbt option is restricted. You can run it with the --power flag`. The isolated `SCALA_CLI_HOME` set by `runScalaCli` does not inherit the machine's global `power` config.
- **Fix:** Added `--power` to the export args list in `ScalaCliExportSbtTest` (`listOf("export", "--power", "--sbt", "-o", …)`), with an explanatory comment. `runScalaCli` itself unchanged — the flag belongs to the caller's arg list, consistent with the harness design (runScalaCli covers only "the export subcommand").
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ScalaCliExportSbtTest.kt`
- **Verification:** Test passed on the very next run; full-spike suite green.
- **Committed in:** `bccb337` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (1 blocking).
**Impact on plan:** Necessary to run the real tool at all. No scope creep — one CLI flag. Flagged for 29-02.

### Plan/acceptance-criteria inconsistency (not a deviation, noted for the record)

The plan's Task 1 acceptance list says `grep -c 'SCALA_CLI_HOME' ExternalLauncher.kt` == 1, but the plan's own verbatim `runScalaCli` KDoc text (given to copy exactly) itself contains the literal `SCALA_CLI_HOME`, so the true count is 2 (one in KDoc prose, one in code). Followed the plan's verbatim code text; the count-1 criterion is a plan authoring slip, not a code issue. Every other Task 1 acceptance criterion passes exactly.

## Issues Encountered

- The mandated full `dev.kettle.gradle.spike.*` regression run cosmetically rewrote all Phase 26/27/28 evidence files (their tests re-record on every run). Reverted with `git checkout --` per the established 26-05 precedent; the frozen nine-path `src/main` boundary was never touched.

## User Setup Required

None — scala-cli 1.16.0 is already installed at `/opt/homebrew/bin/scala-cli`; the launcher path is overridable with `-PscalaCliLauncher`.

## Next Phase Readiness

- **29-02 (Mill redirect):** harness pattern proven. Reuse `runScalaCli` with `--power`; expect `.mill-version` pin `1.1.7` → needs `1.0.6-jvm`, and the broken bare `repositories` idiom to rewrite (29-RESEARCH Pitfall 2). Its own evidence dir property already exists (`kettle.scalaCliEvidence.dir`).
- **29-03 (docs + gate):** all measured numbers for the `docs/USAGE.md` scala-cli-section rewrite are in the three evidence files — exported `sbt.version=2.0.1`, the 3-file tree, the exact three edits, the `--power` requirement, and the experimental-subcommand banner. SCALACLI-01 stays unticked until 29-03 (per this project's multi-plan-requirement discipline).
- No blockers.

## Self-Check: PASSED

- All created files present on disk (ScalaCliExportSbtTest.kt, 3 evidence files, SUMMARY.md).
- Task commits `6b5cb5b` and `bccb337` present in git history.
- Frozen nine-path `src/main` boundary: `git diff --stat` prints nothing.
- Phase 26/27/28 evidence dirs: `git status --porcelain` prints nothing.

---
*Phase: 29-scala-cli-honest-answer*
*Completed: 2026-09-09*
