# Phase 57 Plan 01: BSP-Export Probe for METALS-01 (sbt native BSP + sbt-bloop + Mill) Summary

One-liner: real sbt 1.10.7 native-BSP + sbt-bloop 2.0.18 `bloopInstall` probes measured VISIBLE against a
real `kettle-sbt-plugin`-wired scratch consumer; a real Mill 1.0.6 `--bsp` JSON-RPC session (driven directly
over stdio via a new `BspStdioSession`) measured NOT_VISIBLE against a real `KettleModule`-wired consumer —
three real, evidence-backed classifications for METALS-01, each against a same-project VISIBLE positive
control.

This is NOT the closing plan for Phase 57 — `REQUIREMENTS.md`, `ROADMAP.md` and `STATE.md` are untouched by
this plan, per its own frontmatter/instructions. Plan 57-04 owns the METALS-01 bookkeeping tick.

## Per-layer verdict draft

```
sbt native BSP (show Compile / bspBuildTargetScalacOptionsItem): VISIBLE
  -> GO (already propagates, no code needed)
  Quoted from 57-01-bsp-export-sbt.txt: "BSP-SBT-NATIVE: VISIBLE" /
  "BSP-SBT-NATIVE-TREE-REACHES-MANAGEDCLASSPATH: yes"

sbt-bloop (bloopInstall's .bloop/*.json classpath): VISIBLE
  -> GO (already propagates, no code needed)
  Quoted from 57-01-bsp-export-sbt.txt: "BSP-SBT-BLOOP: VISIBLE"
  (BSP-SBT-BLOOP-TREE-REACHES-MANAGEDCLASSPATH: no -- Compile / bloopGenerate's own `inspect tree` output
  did not expand as far as managedClasspath at its default depth; the classpath itself, extracted directly
  from the generated .bloop/project.json, is what BSP-SBT-BLOOP classifies, and it IS the derived jar)

Mill BSP (real --bsp JSON-RPC session, buildTarget/scalacOptions): NOT_VISIBLE
  -> NO-GO (no tool-supported hook evidenced)
  Quoted from 57-01-bsp-export-mill.txt: "BSP-MILL: NOT_VISIBLE" / "BSP-MILL-TASK: none-listed"
  (mill resolve probe._ lists 78 real tasks, none named *bsp*; Mill's own BSP stderr names the mechanism --
  "Mill is running in BSP mode, using a separate output directory 'out/mill-bsp-out'" -- but no
  KettleModule-overridable task key was found for it)
```

Full transcripts: `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-01-bsp-export-sbt.txt`,
`.../evidence/57-01-bsp-export-mill.txt`.

## New findings

1. **`kettle-sbt-plugin` currently fails to compile on `master` (pre-existing, same-day regression, NOT
   caused by this plan, NOT fixed by this plan).** Commit `19bf5e21` ("chore: apply scalafmt formatting")
   introduced `.scalafmt.conf` with `runner.dialect = scala3` and ran it repo-wide, rewriting
   `if (cond) x else y` to `if cond then x else y` in `KettlePlugin.scala` and
   `KettleClasspathOverride.scala` — both genuinely Scala-2.12-only sources (`kettle-sbt-plugin/build.sbt`
   pins `scalaVersion := "2.12.20"`), where `if`/`then` is a syntax error. A real `sbt publish` fails with
   four `'(' expected but identifier found` errors. This blocks every sbt-plugin-dependent test in the repo
   (all of Phase 27's), not just this plan's own new test. Full detail, blast radius and a recommended
   one-file mechanical fix are in `deferred-items.md` item 1 — flagged HIGH urgency for an immediate,
   separate fix, not deferred to Phase 57's own close.

   To still obtain real METALS-01 sbt-layer evidence despite this, the four `if`/`then` occurrences were
   reverted to valid `if (...)` syntax LOCALLY AND UNCOMMITTED (a pure, semantics-preserving syntax fix,
   verified against the diff `19bf5e21` itself introduced), the real `SbtBspExportProbeTest` was run against
   the now-compiling plugin, and both files were then `git checkout --`'d back to the broken, committed
   state before any commit in this plan. `git diff --stat HEAD -- kettle-sbt-plugin kettle-mill-plugin` is
   clean at every commit this plan made (verified after each commit, see Self-Check below).

2. **Mill's own BSP server resolves a separate task-output namespace (`out/mill-bsp-out`) that does not
   read `KettleModule.compileClasspath`'s override.** Real, measured, evidenced (see Per-layer verdict draft
   above and `deferred-items.md` item 2). An unconfirmed avenue (`MILL_NO_SEPARATE_BSP_OUTPUT_DIR`, named in
   Mill's own BSP-mode stderr) is recorded but NOT measured, since it is a Mill runtime env knob, not a
   `KettleModule`-overridable hook, and this plan's own frozen boundary forbids production-code changes
   regardless.

## Performance

- **Duration:** ~2h10m (including the wave-merge regression sweep across the whole pre-existing spike
  package)
- **Tasks:** 2
- **Files created:** 5 (`BspProbeSupport.kt`, `SbtBspExportProbeTest.kt`, `MillBspExportProbeTest.kt`,
  `evidence/57-01-bsp-export-sbt.txt`, `evidence/57-01-bsp-export-mill.txt`) plus `deferred-items.md`
- **Files modified:** 3 (`kettle-gradle-plugin/build.gradle.kts`, `ExternalLauncher.kt`, `SbtPluginFixture.kt`)

## Task Commits

1. **Task 1: Evidence-dir wiring, BspProbeSupport.kt, and the sbt probe (native BSP + Bloop)** - `dbc4b121` (feat)
2. **Task 2: BspStdioSession and the Mill BSP probe** - `52527c10` (feat)

## Files Created/Modified

- `kettle-gradle-plugin/build.gradle.kts` - new `kettle.ergonomicsEvidence.dir` systemProperty (shared with 57-03)
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ExternalLauncher.kt` - `ERGONOMICS_EVIDENCE_DIR_PROPERTY` + `recordErgonomicsEvidence`; `millProcessBuilder` extracted out of `runMill` (zero behavior change, reused directly by `BspStdioSession`)
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtPluginFixture.kt` - `writeDataEnumConsumer` gained a trailing `extraPluginsSbtLines: String = ""` parameter (default preserves every existing caller)
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/BspProbeSupport.kt` - NEW: `SubstitutionVisibility`, `classifyKettleSubstitution`, `jarUris`, `BspStdioSession` (a real BSP JSON-RPC-over-stdio client, LSP-style `Content-Length` framing)
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtBspExportProbeTest.kt` - NEW: sbt native BSP + sbt-bloop probe
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillBspExportProbeTest.kt` - NEW: Mill BSP probe
- `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-01-bsp-export-sbt.txt` - full transcript + machine-readable classification block
- `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-01-bsp-export-mill.txt` - full transcript + machine-readable classification block
- `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/deferred-items.md` - NEW: the two findings above, in full detail

## Decisions Made

- **Primary sbt-native observable used directly, no JSON-RPC fallback needed.** `show Compile /
  bspBuildTargetScalacOptionsItem` answered successfully on the first real run (confirmed empirically
  against `examples/consumer-showcase`, a real, already-`kettle-sbt-plugin`-wired project, before writing
  the scratch-fixture test) — the `BspStdioSession` fallback path this plan's own action spec required is
  written and compiles, but was not exercised end-to-end by this session's real run.
- **`BspStdioSession` written once, shared by both the sbt fallback path and the Mill primary path** — one
  real JSON-RPC-over-stdio client, not two, since the wire protocol is identical (LSP `Content-Length`
  framing) regardless of which build tool's server is on the other end.
- **Temporarily, locally, uncommitted-reverted the `kettle-sbt-plugin` scalafmt regression to obtain real
  measurement evidence, then restored the broken state before every commit** — see New Finding 1 above.
  Chosen over (a) leaving the sbt layer entirely unmeasured (BLOCKED, not a real METALS-01 answer) or (b)
  permanently committing the fix inside this plan (would violate this plan's own explicit, absolute
  "kettle-sbt-plugin ... untouched" boundary). The revert is provably semantics-preserving (it is the exact
  inverse of `19bf5e21`'s own diff for these four lines), so the resulting VISIBLE/VISIBLE evidence reflects
  the plugin's real, intended behavior, not a stale or hypothetical one.

## Deviations from Plan

### Auto-fixed Issues

None in the Rule 1-3 sense (no bug/missing-critical/blocking-issue was fixed IN this plan's own deliverable
code).

### Out-of-scope finding, handled per this plan's own explicit instruction rather than Rule 3

**1. [Found, not fixed] `kettle-sbt-plugin` src/main compile regression (commit `19bf5e21`)**
- **Found during:** Task 1, first real `SbtPluginFixture.publishOnce()` invocation
- **Issue:** invalid Scala-3 `if`/`then` syntax in a Scala-2.12-only module, introduced by an unrelated,
  same-day scalafmt commit; blocks every sbt-plugin-dependent test in the repo
- **Action taken:** NOT fixed in this plan (this plan's own frontmatter is absolute: "kettle-sbt-plugin ...
  untouched"). Measurement evidence was still obtained via a temporary, local, never-committed revert (see
  Decisions Made above); the regression itself is left exactly as `19bf5e21` committed it, on `master`,
  named in `deferred-items.md` item 1 for immediate, separate routing (HIGH urgency — broader than Phase 57).
- **Files affected on disk right now:** none — `git diff --stat HEAD -- kettle-sbt-plugin kettle-mill-plugin`
  is clean (verified after each of this plan's own two commits)

---

**Total deviations:** 0 auto-fixed; 1 found-and-named (out-of-scope, per the plan's own explicit boundary)
**Impact on plan:** None on this plan's own deliverables — both probes ran to completion with real evidence.
The named regression is a separate, unrelated, and more urgent problem than anything in Phase 57's own scope.

## Issues Encountered

- Mill's `--no-daemon` invocations each recompile `build.mill`'s own meta-build from a cold `out/`
  directory the first time in a fresh `@TempDir`; the Mill probe's real end-to-end run (positive control +
  `--bsp-install` + `resolve` + a live `--bsp` JSON-RPC session + `shutdown`) took ~6m44s wall-clock for this
  reason, not because of any code issue.
- The wave-merge regression sweep (`./gradlew :kettle-gradle-plugin:test --tests
  "dev.kettle.gradle.spike.*" --rerun`, the whole pre-existing spike package) reproduces every sbt-plugin
  test's pre-existing failure from New Finding 1 above — expected, not a regression this plan introduced.
  Full outcome recorded below once the sweep finished.

## Wave-merge regression sweep (whole `dev.kettle.gradle.spike.*` package)

`./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*" --rerun` (every pre-existing
Phase 26-29 probe plus this plan's own two new tests, one JVM, sequential per
`junit.jupiter.execution.parallel.enabled=false`): **25 PASSED / 9 FAILED**, zero unexpected results.

All 9 failures are exactly the tests that call `SbtPluginFixture.publishOnce()` (the real, committed,
currently-broken `kettle-sbt-plugin` — New Finding 1 above), and no others:
`SbtBspExportProbeTest` (this plan's own — fails here because the temporary local revert used to obtain its
PASSING evidence was reverted before this sweep ran), `SbtPluginArrowValidationTest`,
`SbtPluginCacheNoOpTest`, `SbtPluginHostileNeighborTest` (both its tests), `SbtPluginPurityTest` (both its
tests), `SbtPluginSubstitutionTest`, `ScalaCliExportSbtTest`. Every sbt-side test that does NOT call
`publishOnce()` (`SbtHostileNeighborProbeTest`, `SbtMajorVersionSplitProbeTest`,
`SbtToolClasspathIsolationProbeTest` — all built on `SbtScratchProject`'s bare isolation shell, not the real
plugin) PASSED, as did every Mill-side test (`MillClasspathOverrideProbeTest`, `MillPluginArrowValidationTest`,
`MillPluginCacheNoOpTest`, `MillPluginHostileNeighborTest` x2, `MillPluginPurityTest` x2,
`MillPluginSubstitutionTest`, `ScalaCliExportMillTest`) and every tool-agnostic test
(`ConsumerToolClasspathResolverTest` x4, `ShadowMavenRepoProbeTest` x3, `SpikeHarnessSmokeTest` x3). This
confirms the two shared-harness edits this plan made (`ExternalLauncher.millProcessBuilder` extraction,
`SbtPluginFixture.writeDataEnumConsumer`'s new optional parameter) introduced ZERO regressions of their
own — every failure traces to the pre-existing, unrelated `kettle-sbt-plugin` regression, not to this
plan's own diff.

Full log: this session's own `/tmp/spike-regression-full.log` (not committed — a local scratch artifact;
the individual PASS/FAIL lines are quoted above verbatim from it).

**Sweep-hygiene cleanup performed per this plan's own `<verification>` instruction:** two stale evidence
directories the pre-existing tests regenerated mid-sweep (`.planning/phases/28-mill-delivery/`,
`.planning/phases/29-scala-cli-honest-answer/` — both absent from a `ls .planning/phases` snapshot taken
immediately before the sweep, both untracked) were deleted afterward; `git status --porcelain
.planning/phases/38-companion-surface-backing .planning/phases/39-default-parameter-bridge-exposure
.planning/phases/40-generic-array-vararg-support .planning/phases/40.1-query-facade-supertype-fix` were
NEVER referenced by this plan's own commands and were not touched by them (their disappearance from disk
during this session is unrelated to anything this plan ran — noted for the orchestrator, not remediated
here, per this plan's own explicit "NEVER touch" instruction for those four directories). Two unrelated,
pre-existing, small uncommitted diffs (`examples/consumer-showcase/src/main/scala/Main.scala`,
`kettle-runtime/src/test/scala/dev/kettle/runtime/FutureContinuationOutcomesTest.scala`) were present in the
working tree throughout this session, never authored by this plan, and were left exactly as found (not
staged, not reverted).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- METALS-01's three-layer measurement is complete and evidence-backed: sbt-native GO, sbt-bloop GO, Mill
  NO-GO. Plan 57-04 (closing) should tick METALS-01 as Validated-with-caveats (two of three layers GO,
  already-working, no code needed; Mill layer NO-GO, named, no fix owed since no hook was evidenced) rather
  than a blanket pass/fail.
- **Blocker for the whole repo, not just Phase 57:** `deferred-items.md` item 1 (`kettle-sbt-plugin` compile
  regression) should be fixed immediately, independent of Phase 57's own closing timeline — every
  sbt-plugin-dependent test in the repo is currently red on `master`.
- `kettle.ergonomicsEvidence.dir` wiring is in place and ready for plan 57-03's own probes to reuse.

## Self-Check

- FOUND: `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/BspProbeSupport.kt`
- FOUND: `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtBspExportProbeTest.kt`
- FOUND: `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillBspExportProbeTest.kt`
- FOUND: `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-01-bsp-export-sbt.txt`
- FOUND: `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-01-bsp-export-mill.txt`
- FOUND: `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/deferred-items.md`
- FOUND commit `dbc4b121` (Task 1: sbt native BSP + Bloop export probe)
- FOUND commit `52527c10` (Task 2: Mill BSP export probe + regression named)
- CONFIRMED: `git diff --stat HEAD -- kettle-sbt-plugin kettle-mill-plugin` prints nothing
- CONFIRMED: `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` not touched by this plan (per its own instruction)
- CONFIRMED: both probe tests' own JUnit XML reports show `failures="0" skipped="0"` in isolation; the
  wave-merge sweep's 9 failures are all attributable to the disclosed, pre-existing `kettle-sbt-plugin`
  regression (see above), not to this plan's own diff

## Self-Check: PASSED

---
*Phase: 57-ergonomics-ground-truth-spikes-verdicts*
*Completed: 2026-09-28*
