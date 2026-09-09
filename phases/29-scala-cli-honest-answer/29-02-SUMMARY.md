---
phase: 29-scala-cli-honest-answer
plan: 02
subsystem: testing
tags: [scala-cli, mill, kettle-mill-plugin, tasty, integration-test, docs, feature-parity]

# Dependency graph
requires:
  - phase: 29-scala-cli-honest-answer (plan 01)
    provides: ExternalLauncher.runScalaCli + --power requirement, recordScalaCliEvidence, ScalaCliExportSbtTest sibling shape, measured sbt-redirect values
  - phase: 28-mill-delivery
    provides: MillPluginFixture.publishOnce / millLauncher / resolveClasspathPaths, kettle-mill-plugin (real published), KettleModule mixin
  - phase: 27-sbt-delivery
    provides: SbtPluginFixture.SBT_1X, publishFixture, TOOL_LEAK_DENYLIST, LocalMavenRepoFixture.sha256
provides:
  - "ScalaCliExportMillTest — real scala-cli export --mill -> kettle-mill-plugin retrofit -> exported project's own self-bootstrapped Mill 1.0.6 -> real JVM run printing KETTLE-SCALACLI-MILL-RUN=8"
  - "Two committed evidence files (29-02-export-mill-tree.txt, 29-02-export-mill-run-output.txt)"
  - "docs/USAGE.md: honest, proven scala-cli section (both sbt + Mill redirects) + a real Mill consumer-side section replacing the stale placeholder"
  - "docs/FEATURE_PARITY.md: sbt/Mill/scala-cli rows brought to Shipped, validated; stale bookkeeping note + in-progress bullets removed"
affects: [29-03, scala-cli, docs-USAGE, docs-FEATURE_PARITY]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "scala-cli export --mill redirect proven by driving the EXPORTED project's own generic self-bootstrapping ./mill launcher (not MillPluginFixture.millLauncher) — the documented user path"
    - "export invocation passes --power explicitly (same isolated-SCALA_CLI_HOME finding as 29-01)"
    - "docs written only AFTER both proofs exist so every recipe cites a real committed test class"

key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ScalaCliExportMillTest.kt
    - .planning/phases/29-scala-cli-honest-answer/evidence/29-02-export-mill-tree.txt
    - .planning/phases/29-scala-cli-honest-answer/evidence/29-02-export-mill-run-output.txt
  modified:
    - docs/USAGE.md
    - docs/FEATURE_PARITY.md

key-decisions:
  - "--power on the export arg list, same as 29-01 — carried forward, not re-discovered (the plan text already anticipated it)"
  - "Removed docs/FEATURE_PARITY.md's 'A live bookkeeping note' section entirely: it explained a SBT-01..04 Pending state that REQUIREMENTS.md no longer shows (all Validated since Phase 27/28 close)"
  - "Added MILL-01..03 and SCALACLI-01 bullets to FEATURE_PARITY's 'v1.3 delivery-breadth work so far' prose for parity with the status table (beyond the plan's literal 3 edits, for internal consistency)"

patterns-established:
  - "ScalaCliExportMillTest: no negative control (29-01 already measured the construct is TASTY-only against this exact fixture); the test's subject is the export shape + retrofit"

requirements-completed: []

# Metrics
duration: ~50min wall (mostly the mandated full-spike regression run)
completed: 2026-09-09
---

# Phase 29 Plan 02: scala-cli export --mill Honest-Answer Proof + Shipped Docs Summary

**A real `scala-cli export --mill` of a scala-cli project carrying the plain `kettle-dataenum-fixture` jar, retrofitted with the freshly-published `kettle-mill-plugin` (two measured edits), compiled a TASTY-only Scala 3 construct on the exported project's own self-bootstrapped Mill 1.0.6 and printed `KETTLE-SCALACLI-MILL-RUN=8` from a real JVM — and `docs/USAGE.md` now states the honest, proven scala-cli answer (both sbt and Mill redirects) with no "not yet proven" caveat left.**

## Performance

- **Duration:** ~50 min wall clock (standalone `ScalaCliExportMillTest` JUnit `time=` 125.7 s; the mandated full `dev.kettle.gradle.spike.*` regression run dominates the rest)
- **Tasks:** 2
- **Files modified:** 2 modified, 3 created

## Accomplishments

- `ScalaCliExportMillTest` — passes (not skipped) against real scala-cli 1.16.0 + the exported project's own self-bootstrapped Mill 1.0.6. The exported `project.runClasspath` carries the derived TASTY jar `f73cae8f…-0.1.0-SNAPSHOT-3.8.4.jar` (identical hash to 29-01's sbt run) and NOT `kettle-dataenum-fixture-1.0.jar`; zero `TOOL_LEAK_DENYLIST` hits; `kotlin-stdlib` byte-identical to the probe jar; `KETTLE-SCALACLI-MILL-RUN=8` printed (Mill prefixed it `[77] `).
- Two evidence files committed, including the verbatim broken exported `repositories` idiom and the real run output with the `SCALACLI-01 Mill redirect … : PASS` line.
- `docs/USAGE.md`: "What works today" rewritten; stale "## Mill — not yet available" replaced with a real "## Mill, consumer-side" section; the scala-cli section keeps its architectural first paragraph verbatim and now gives both copy-pasteable redirect recipes with their measured pitfalls, the experimental-subcommand caveat, and citations to both real test classes.
- `docs/FEATURE_PARITY.md`: sbt / Mill / scala-cli rows → **Shipped, validated**; stale "A live bookkeeping note" section and the "in progress / not started" bullets removed.

## Task Commits

1. **Task 1: ScalaCliExportMillTest + two evidence files** — `a69de9c` (test)
2. **Task 2: honest scala-cli answer in docs/USAGE.md + FEATURE_PARITY.md consistency** — `e11f1f7` (docs)

**Plan metadata:** (this SUMMARY + STATE session note) — final commit below

## Files Created/Modified

- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ScalaCliExportMillTest.kt` — the SCALACLI-01 Mill-redirect acceptance test (one `@Test`, `@Timeout(40, MINUTES)`).
- `.planning/phases/29-scala-cli-honest-answer/evidence/29-02-export-mill-tree.txt` — sorted exported tree, verbatim exported `.mill-version` (`1.1.7`), verbatim exported `build.mill` (broken `coursier.maven.MavenRepository` idiom), verbatim exported `project/src/Main.scala`, full `scala-cli export --mill` output.
- `.planning/phases/29-scala-cli-honest-answer/evidence/29-02-export-mill-run-output.txt` — patched `.mill-version`, rewritten `build.mill`, new `TransformConsumer.scala`, resolved `runClasspath`, derived-jar zip entries, both Mill invocations' full output, ending `SCALACLI-01 Mill redirect (real scala-cli export --mill -> kettle-mill-plugin applied -> real JVM run): PASS`.
- `docs/USAGE.md` — edits 1–3 per the plan.
- `docs/FEATURE_PARITY.md` — edits 1–4 per the plan, plus the stale bookkeeping-note removal.

## Measured Evidence (for 29-03's gate to cite)

| Thing | Measured value |
|---|---|
| Exported `.mill-version` | **`1.1.7`** (NOT the `1.0.6` `kettle-mill-plugin` targets — the documented Mill-major pitfall; test canary asserts `!startsWith("1.0.6")`) |
| Published Mill coordinate | **`dev.kettle:kettle-mill-plugin_mill1_3:0.1.0-SNAPSHOT`** (from `MillPluginFixture.publishOnce().coordinate`, never hardcoded; matches 28-01's measured value) |
| Verbatim broken exported `repositories` line | `  def repositories = super.repositories ++ Seq(coursier.maven.MavenRepository("file:///…/fixture-repo"))` — bare property (`super.repositories`, no `()`), constructing a `coursier.maven.MavenRepository` directly; the exact form Phase 28 measured does not compile on Mill 1.0.6 |
| Exported `./mill` launcher perms | **already executable (mode `rwxr-xr-x`) as scala-cli writes it** — the test's `if (!Files.isExecutable) chmod` guard did NOT fire; no chmod was needed |
| Exported `mill` launcher source | generic self-bootstrapping script downloaded from `github.com/com-lihaoyi/mill/raw/1.1.7/mill` — reads `.mill-version` at runtime, so overwriting it to `1.0.6-jvm` makes the same script bootstrap Mill 1.0.6 |
| Derived jar on `runClasspath` | `…/out/project/runClasspath.dest/f73cae8fe7f2021fdecae9be7600da0385e793a6e590d861f3e1d1240095bd48-0.1.0-SNAPSHOT-3.8.4.jar` (`.dest`-rooted `PathRef`), carries `kettle/dataenum/Money.class` + a `.tasty` entry |
| Run marker | `[77] KETTLE-SCALACLI-MILL-RUN=8` (Mill's `[<taskId>] ` prefix — substring match, as 28-02 established) |
| `ScalaCliExportMillTest` standalone JUnit `time=` | **125.7 s** |
| Documented version literals vs measurement | **no difference** — every literal the plan's docs text specified (`sbt.version=2.0.1`→`1.10.7`, `.mill-version` `1.1.7`→`1.0.6-jvm`, coordinate `_mill1_3`) matched this phase's measured evidence exactly |

### Wall-clock breakdown (approximate — the two Mill invocations were not individually instrumented)

The 125.7 s standalone run covers: one shared `MillPluginFixture.publishOnce()` real Mill publish (~24–36 s, amortised across the test JVM), one real `scala-cli export --mill` (cold isolated `COURSIER_CACHE` — downloads scala3-compiler + sbt compiler-interface + the generic `mill`/`mill.bat` launcher pair from GitHub, ~40–60 s), then two SEQUENTIAL `--no-daemon` Mill invocations against the exported project (`show project.runClasspath` then `project.run`, self-bootstrapping Mill 1.0.6 on the first call) — together roughly the remaining ~30–50 s.

## Decisions Made

- **`--power` carried forward from 29-01.** The plan text and the spawning orchestrator both flagged that the isolated per-run `SCALA_CLI_HOME` does not inherit global power config; the export arg list is `listOf("export", "--power", "--mill", "-o", exportDir, scalaCliSrc)`. Not a deviation — anticipated.
- **Removed `docs/FEATURE_PARITY.md`'s "A live bookkeeping note" section.** It explained a `SBT-01..04 = Pending` state that `.planning/REQUIREMENTS.md` no longer shows (all of SBT-01..04 and MILL-01..03 are `[x]` Validated since the Phase 27/28 closes). Leaving it would have been a fresh self-contradiction. The plan's edit-1 instruction explicitly permits updating/removing such a note.
- **Added MILL-01..03 + SCALACLI-01 bullets to FEATURE_PARITY's "v1.3 delivery-breadth work so far" prose.** Beyond the plan's literal three edits, but the section otherwise listed only SBT-01..04 while the status table now shows Mill and scala-cli shipped — an omission that reads as contradiction. Kept short, each citing real evidence.

## Deviations from Plan

None affecting task logic — the plan executed as written. `ScalaCliExportMillTest` passed on the **first** real run; `docs` verify printed `DOCS_OK` on the first attempt.

Two documentation-scope judgment calls (both disclosed above under Decisions): removing the now-false "live bookkeeping note" and adding two prose bullets to FEATURE_PARITY for internal consistency. Neither touches a bookkeeping file (`REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` untouched — 29-03 owns those).

## Issues Encountered

- One pre-existing orphaned sbt 2.x server process (`/tmp/k26sbt2x-…`, a Phase 26 `SbtMajorVersionSplitProbeTest` artifact, 0 % CPU) found running at plan start — killed as routine hygiene before any build, same precedent as every prior Phase 26/27/28 plan. No Mill daemon lingered after the test (`--no-daemon` on both invocations; `ps` confirmed zero).
- The mandated full `dev.kettle.gradle.spike.*` regression run cosmetically regenerates Phase 26/27/28 evidence files — reverted with `git checkout --` per the established 26-05 precedent. The frozen nine-path `src/main` boundary was never touched (`git diff --stat` on all nine: empty).

## User Setup Required

None — scala-cli 1.16.0 already installed at `/opt/homebrew/bin/scala-cli`; the exported project self-bootstraps Mill 1.0.6, so no Mill install is needed either.

## Next Phase Readiness

- **29-03 (docs close + gate + bookkeeping):** both redirect proofs now exist and are committed (`ScalaCliExportSbtTest` from 29-01, `ScalaCliExportMillTest` from 29-02). `docs/USAGE.md` and `docs/FEATURE_PARITY.md` are already consistent and caveat-free. 29-03 owns: `29-GATE-EVIDENCE.md`, the frozen-boundary anchor verification (via `git log`, never hardcoded), the full-suite gate, and ticking **SCALACLI-01** in `REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` (this plan deliberately left all three untouched).
- No blockers.

## Self-Check: PASSED

- `ScalaCliExportMillTest.kt`, `29-02-export-mill-tree.txt`, `29-02-export-mill-run-output.txt`, `29-02-SUMMARY.md` all present on disk.
- Task commits `a69de9c` (test) and `e11f1f7` (docs) present in `git log`.
- Full `dev.kettle.gradle.spike.*` suite: `BUILD SUCCESSFUL in 31m 37s`, all classes PASSED (both Phase 29 tests included), 0 skipped, on the first attempt with no hang.
- Frozen nine-path `src/main` boundary: `git diff --stat` on all nine prints nothing.
- Phase 26/27/28 evidence dirs (29 cosmetically-regenerated files) reverted via `git checkout --`; 29-01/29-02 evidence also reverted to their committed versions (cosmetic re-record only). Working tree carries only `29-02-SUMMARY.md` as new.
- No `gsd-tools` state-mutating command invoked; `REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` untouched (29-03 owns bookkeeping).

---
*Phase: 29-scala-cli-honest-answer*
*Completed: 2026-09-09*
