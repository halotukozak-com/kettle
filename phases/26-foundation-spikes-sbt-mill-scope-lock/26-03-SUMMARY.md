---
phase: 26-foundation-spikes-sbt-mill-scope-lock
plan: 03
subsystem: testing
tags: [sbt, scala-3, coursier, junit5, gradle, spike, cross-version-publishing]

# Dependency graph
requires:
  - phase: 26-foundation-spikes-sbt-mill-scope-lock (26-01)
    provides: "ExternalLauncher (isolated ProcessBuilder wrapper), SbtScratchProject scaffolding"
  - phase: 26-foundation-spikes-sbt-mill-scope-lock (26-02)
    provides: "sbt tool-classpath isolation pattern (not directly reused here, but confirms sbt 1.10.7 launcher behaviour)"
provides:
  - "MEASURED CONFIRMATION of FC-1.5: sbt 1.x and sbt 2.x plugin artifacts are mutually incompatible -- both legs ran for real (no environment block)"
  - "sbt-1.x pin=1.10.7 scalaVersion=2.12.20; sbt-2.x pin=2.0.4 scalaVersion=3.8.4 -- the identical trivial AutoPlugin source, measured"
  - "First-hand published cross-suffix: _2.12_1.0 (matches research's prediction exactly)"
  - "First-hand sbt-2.x-side requested cross-suffix: _sbt2_3 (CORRECTS research's assumed _3_2.0 -- a genuine measured finding)"
  - "FC-1.5b outcome: FAILED-AS-EXPECTED -- addSbtPlugin of the 1.x artifact on a real sbt 2.x consumer build fails resolution with a captured 'Error downloading ... not found' after a successful sbt 2.x engine bootstrap"
  - "RECOMMENDED LOCK for verdict §2: v1.3 Phase 27 targets sbt 1.x only (floor ~1.10.x, current head 1.12.0); sbt 2.x deferred -- both majors measured directly, not cited from docs"
  - "SbtMajorVersionSplitProbeTest.kt (2 @Test, both green) + two committed evidence files"
affects: [26-05-verdict, 27-sbt-delivery]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "sbt 2.x thin-client/server mode binds a UNIX-domain socket under <sbt.global.base>/server/<hash>/sock -- macOS's ~104-byte sun_path limit is exceeded by JUnit's deep default @TempDir path; any sbt-2.x-targeting probe must root its isolation dir under a short path (this plan uses /tmp/k26sbt2x*-<random>, cleaned up in a finally block) rather than the JUnit @TempDir tree"
    - "classify a failed external-tool run by what banner/output it DID produce, not by brittle single-word substring markers -- 'welcome to sbt <version>' printed BEFORE plugin/project loading is a reliable signal the engine itself bootstrapped, letting a later failure be classified as a real resolution failure rather than an environment/bootstrap block"
    - "sbt 2.x's new persistent build-value caching model requires task-value types to carry a sjsonnew JsonFormat (or opt out via @transient / Def.uncached / a given instance, all Scala-3-only syntax) -- a plugin source meant to compile byte-identically under sbt 1.x AND sbt 2.x must stick to trivially-JSON-serializable setting types (e.g. String) to avoid needing major-specific syntax"

key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtMajorVersionSplitProbeTest.kt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-03-fc15-scala-versions.txt
    - .planning/phases/26-foundation-spikes-sbt-mill-scope-lock/evidence/26-03-fc15-cross-major-resolution.txt
  modified:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtScratchProject.kt

key-decisions:
  - "writePluginShell's plugin source simplified from a Compile/externalDependencyClasspath task-value setting to a plain 'name := name.value' String setting -- the original setting compiled under sbt 1.10.7 but FAILED under real sbt 2.0.4 with a JsonFormat build-value-caching error; all three sbt-suggested opt-outs (@transient, Def.uncached, a given instance) are sbt-2.x/Scala-3-only syntax that cannot appear in a source file meant to be byte-identical across both sbt majors"
  - "Both sbt-2.x-targeting legs (the plugin-shell compile and the plugin-consumer resolution attempt) root their isolation directory under /tmp instead of JUnit's default @TempDir tree, to stay under macOS's UNIX-domain-socket path-length limit that sbt 2.x's thin-client/server mode requires -- this is local to SbtMajorVersionSplitProbeTest.kt only, ExternalLauncher.kt's isolationRoot/runSbt contracts are unchanged"
  - "RECOMMENDED LOCK: v1.3 Phase 27 targets sbt 1.x only, matching research's working recommendation -- but now backed by a real, successful sbt 2.x build+publish+resolve-attempt cycle rather than a documentation citation"

patterns-established:
  - "Short-path /tmp isolation root (with a finally-block recursive cleanup helper) is the required pattern for any future probe/plan that drives a real sbt 2.x invocation from a JUnit @TempDir-based test on macOS"

requirements-completed: []

# Metrics
duration: 48min
completed: 2026-09-07
---

# Phase 26 Plan 03: sbt 1.x/2.x Major-Version-Split Measurement Summary

**Two real sbt builds of the identical trivial `AutoPlugin` source confirm sbt 1.x (scalaVersion 2.12.20) and sbt 2.x (scalaVersion 3.8.4) are mutually incompatible plugin targets — a real `addSbtPlugin` of the 1.x-published `_2.12_1.0` artifact on a real sbt 2.x consumer fails resolution as expected, with both legs running live (neither environment-blocked)**

## Performance

- **Duration:** 48 min
- **Started:** 2026-09-07T11:05:00+02:00 (approx.)
- **Completed:** 2026-09-07T11:53:00+02:00 (approx.)
- **Tasks:** 2/2 completed
- **Files modified:** 0 production files; 1 new test file, 1 modified test-support file, 2 evidence files

## Accomplishments

- **FC-1.5a CONFIRMED, both legs live:** the identical trivial `AutoPlugin` source, pinned via `project/build.properties`, measured `scalaVersion=2.12.20` under `sbt.version=1.10.7` and `scalaVersion=3.8.4` under `sbt.version=2.0.4`. The sbt 2.x leg was **not** environment-blocked — it genuinely bootstrapped (`[info] welcome to sbt 2.0.4 (Homebrew Java 21.0.10)`) and compiled, downloading `org.scala-sbt sbt 2.0.4` and `Scala 3.8.4 (for sbt)` live over the network in this environment.
- **FC-1.5b CONFIRMED — FAILED-AS-EXPECTED:** the sbt 1.x shell published to a `file://` repo with `publish` (not `publishLocal`); the real on-disk artifact layout carries the `_2.12_1.0` cross-suffix exactly as research predicted (`dev/kettle/probe/kettle-sbt-probe_2.12_1.0/0.1.0-SNAPSHOT/kettle-sbt-probe_2.12_1.0-0.1.0-SNAPSHOT.jar`). A real sbt 2.x consumer build then attempted `addSbtPlugin("dev.kettle.probe" % "kettle-sbt-probe" % "0.1.0-SNAPSHOT")` against that `file://` repo; sbt 2.x's own dependency machinery requested `dev.kettle.probe:kettle-sbt-probe_sbt2_3:0.1.0-SNAPSHOT` — a suffix that does not exist in the 1.x-published layout — and failed with `sbt.librarymanagement.ResolveException: Error downloading ... not found`.
- **Genuine correction to 26-RESEARCH:** the sbt-2.x-side cross-suffix a consumer build actually requests is `_sbt2_3`, **not** the `_3_2.0` research assumed. Recorded as measured fact in the committed evidence, not cited from documentation — this is exactly the kind of finding this measurement spike exists to surface.
- **RECOMMENDED LOCK (verdict §2 input): `v1.3 Phase 27 targets sbt 1.x only`** (floor ~1.10.x, current head 1.12.0), sbt 2.x deferred to a later milestone. This matches research's working recommendation, but is now backed by two real, successful sbt 2.x invocations (a full compile AND a full publish-then-resolve cycle) in this environment, not a documentation citation.

## Task Commits

1. **Task 1: FC-1.5a — same AutoPlugin shell measured under sbt 1.x and sbt 2.x** - `d40c526` (test)
2. **Task 2: FC-1.5b — 1.x-published plugin fails addSbtPlugin resolution on sbt 2.x** - `98764ff` (test)

**Plan metadata:** (this commit, following SUMMARY.md creation)

## Files Created/Modified

- `.../spike/SbtMajorVersionSplitProbeTest.kt` — 2 `@Test`s: the major-split compile-target measurement (FC-1.5a) and the cross-major publish/resolve measurement (FC-1.5b); package-private `extractLastVersionLine`, `extractWelcomeLine`, `deleteRecursively` helpers
- `.../spike/SbtScratchProject.kt` — `writePluginShell`'s plugin source simplified from a `Classpath`-typed task-value setting to a plain String setting (see Deviations) — the ONLY change to this shared file this plan
- `.planning/.../evidence/26-03-fc15-scala-versions.txt` — both legs' pin, measured `scalaVersion`, and actual launcher banner
- `.planning/.../evidence/26-03-fc15-cross-major-resolution.txt` — the real published artifact layout (cross-suffix) + the full captured sbt 2.x consumer failure output + the sanctioned outcome line

## Decisions Made

- Kept `SbtScratchProject.writeConsumerWithPlugin` completely untouched — the forced correction was entirely in `writePluginShell`'s plugin source and in this plan's own isolation-directory choice, not in the consumer-build writer.
- Chose to fix the socket-path-length blocker (via a short `/tmp`-rooted isolation dir, local to this test file) rather than accept the resulting failure as "environment-blocked" — the raw error occurred AFTER a fully successful sbt 2.0.4 + Scala-3.8.4-for-sbt bootstrap, so classifying it as a network/bootstrap block would have been factually wrong and would have hidden the real (and more valuable) finding that sbt 2.x runs fine here.
- Evidence intentionally omits the transient `26-03-fc15-sbt2x-environment-blocked.txt` file from the first (buggy) run — that file documented a since-fixed local path-length bug, not a real environment block, and leaving it committed would have misrepresented the final measured outcome.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] sbt 2.x's thin-client server socket path exceeded macOS's UNIX-domain-socket length limit**
- **Found during:** Task 1, first real sbt 2.x run
- **Issue:** `ExternalLauncher.runSbt` sets `-Dsbt.global.base=<isolation>/gb`; sbt 2.x's experimental thin-client/server mode binds a socket at `<sbt.global.base>/server/<hash>/sock`. Under JUnit's default `@TempDir` (`/var/folders/.../T/junit-<19-digit-number>/isolation-2x/gb/server/<hash>/sock`), the full path exceeded macOS's ~104-byte `sun_path` limit. Captured error: `java.lang.RuntimeException: socket file absolute path too long; either switch to another connection type or define a short "SBT_GLOBAL_SERVER_DIR" value` — printed AFTER `[info] welcome to sbt 2.0.4 (Homebrew Java 21.0.10)`, proving the real bootstrap (binary + Scala-3.8.4-for-sbt download) had already succeeded. A naive substring match on "Connection" (one of the plan's own suggested bootstrap-failure markers) would have wrongly classified this as `ENVIRONMENT-BLOCKED`, silently hiding a real, fixable local issue.
- **Fix:** Both sbt-2.x-targeting legs (the plugin-shell compile in Task 1, the plugin-consumer resolution attempt in Task 2) now create their isolation root under `/tmp` via `Files.createTempDirectory(Path.of("/tmp"), "k26sbt2x*-")` instead of JUnit's `@TempDir` tree, with a `finally`-block recursive cleanup. `ExternalLauncher.kt`'s `isolationRoot`/`runSbt` contracts are unchanged — the fix is entirely in where this test hands them a root path.
- **Files modified:** `SbtMajorVersionSplitProbeTest.kt` (both `@Test`s)
- **Verification:** Re-run after the fix — the 2.x leg genuinely bootstrapped, compiled, and measured `scalaVersion=3.8.4`; the second `@Test`'s consumer leg genuinely bootstrapped and reached real plugin resolution.
- **Committed in:** `d40c526` (Task 1), `98764ff` (Task 2's isolation root uses the identical pattern)

**2. [Rule 1 - Bug] `writePluginShell`'s original task-value setting failed to compile under real sbt 2.0.4**
- **Found during:** Task 1, after the socket-path fix let the 2.x leg's `compile` step actually run
- **Issue:** `Compile / externalDependencyClasspath := (Compile / externalDependencyClasspath).value` compiled fine under sbt 1.10.7 but failed under sbt 2.0.4 with: `given evidence sjsonnew.JsonFormat[sbt.Keys.Classpath] is not found; opt out of caching by annotating the key with @transient, or as foo := Def.uncached(...), or provide a given value`. sbt 2.x's new persistent build-value caching model requires a `JsonFormat` instance for non-trivially-serializable task-value types. All three sbt-suggested opt-outs (`@transient` macro annotation, `Def.uncached`, a Scala-3 `given`) are sbt-2.x/Scala-3-only syntax and cannot appear in a source file required to compile byte-identically under sbt 1.x's Scala-2.12 parser too.
- **Fix:** Simplified the setting to `name := name.value` — a plain `String` value, which sjson-new already has a built-in `JsonFormat` for. Still a genuine `AutoPlugin` / `projectSettings` task-value reference (exercising the settings-delegation macro), which is all FC-1.5a needs to measure (major-split compile target); classpath plumbing itself was already proven by 26-02's FC-1.1/1.2.
- **Files modified:** `SbtScratchProject.kt` (`writePluginShell`'s plugin source only)
- **Verification:** Re-run — both legs compiled successfully with this source.
- **Committed in:** `d40c526`

**3. [Rule 3 - Blocking] Two doc comments accidentally broke the plan's `grep -c '@Test'` == 2 acceptance check**
- **Found during:** Task 2 acceptance-criteria verification
- **Issue:** Explanatory comments referencing "the first @Test" contained the literal substring `@Test` outside an annotation, making `grep -c '@Test'` print 4 instead of the required 2.
- **Fix:** Reworded to "the first test method above" / "the first test method's".
- **Files modified:** `SbtMajorVersionSplitProbeTest.kt`
- **Verification:** `grep -c '@Test' SbtMajorVersionSplitProbeTest.kt` now prints `2`.
- **Committed in:** `98764ff`

---

**Total deviations:** 3 auto-fixed (2 blocking, 1 bug) — all Rule 1/3, no architectural changes, no user decision required.
**Impact on plan:** All three fixes were necessary to let the 2.x leg run for real rather than being misclassified as environment-blocked or failing to compile at all. `ExternalLauncher.kt` and `SbtScratchProject.writeConsumerWithPlugin` needed zero changes — only `writePluginShell`'s plugin source (one setting) and this plan's own test file (isolation-root choice + two comment wordings).

## Issues Encountered

None beyond the three auto-fixed deviations above. Both `@Test`s passed on real, non-mocked runs against `/opt/homebrew/bin/sbt` 1.10.7 bootstrapping both `sbt.version=1.10.7` and `sbt.version=2.0.4`. The full `:kettle-gradle-plugin:test` suite (57 actionable tasks, all pre-existing tests plus this plan's 2 new ones) ran green in ~17 minutes.

## User Setup Required

None — no external service configuration required. Continues to use the already-installed `/opt/homebrew/bin/sbt` launcher, which bootstrapped both `sbt.version=1.10.7` and `sbt.version=2.0.4` live over the network in this environment.

## Next Phase Readiness

**Measured findings for 26-05's closing verdict §2:**

- **FC-1.5a: CONFIRMED, both legs live.** `sbt-1.x pin=1.10.7 scalaVersion=2.12.20`; `sbt-2.x pin=2.0.4 scalaVersion=3.8.4`. Neither leg was environment-blocked — this environment can bootstrap sbt 2.0.4 (and Scala 3.8.4 for sbt) over the network on demand.
- **FC-1.5b: CONFIRMED — FAILED-AS-EXPECTED.** Real publish → real cross-suffix (`_2.12_1.0`, matches research) → real sbt 2.x `addSbtPlugin` attempt → real resolution failure (`Error downloading dev.kettle.probe:kettle-sbt-probe_sbt2_3:0.1.0-SNAPSHOT ... not found`). sbt 1.x/2.x plugin artifacts are mutually incompatible, measured first-hand on both sides of the boundary.
- **Genuine correction to carry forward:** the sbt-2.x-requested cross-suffix is `_sbt2_3`, not `_3_2.0` — if Phase 27's own documentation or tooling ever needs to describe or predict an sbt-2.x plugin coordinate, use the measured suffix.
- **RECOMMENDED LOCK: `v1.3 Phase 27 targets sbt 1.x only`** (floor ~1.10.x, current head 1.12.0). sbt 2.x support is out of scope for v1.3, deferred to a later milestone — this is now a measured decision, not a documentation citation.
- **New reusable pattern for any future sbt-2.x probe:** root the isolation directory under a short path (e.g. `/tmp`) rather than JUnit's default `@TempDir` tree, to avoid macOS's UNIX-domain-socket path-length limit on sbt 2.x's thin-client/server mode.
- 26-04 (shadow-repo + Mill) can proceed independently; this plan's evidence and the `SbtMajorVersionSplitProbeTest` pattern are available in-package if useful, though 26-04's own scope does not require them.

---
*Phase: 26-foundation-spikes-sbt-mill-scope-lock*
*Completed: 2026-09-07*

## Self-Check: PASSED

All 5 referenced files verified present on disk; both task commit hashes (`d40c526`, `98764ff`)
verified present in `git log --all`.
