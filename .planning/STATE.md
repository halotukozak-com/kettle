---
gsd_state_version: 1.0
milestone: v1.3
milestone_name: Build-Tool Delivery Beyond Gradle
status: executing
stopped_at: Completed 26-01-PLAN.md
last_updated: "2026-09-07T10:00:32.000Z"
last_activity: "2026-09-07 — executed 26-01: spike harness foundation (ExternalLauncher, SbtScratchProject, MillScratchProject, LocalMavenRepoFixture) + SpikeHarnessSmokeTest green against real sbt 1.10.7 and real mill 0.12.5; full :kettle-gradle-plugin:test green (30+4=34 tests, 0/0); frozen boundary byte-unchanged"
progress:
  total_phases: 5
  completed_phases: 1
  total_plans: 4
  completed_plans: 4
  percent: 20
---

# Project State

## Project Reference

See: `.planning/PROJECT.md` (updated 2026-09-06 — v1.2 shipped; v1.3 roadmap created).

**Core value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it directly
from Kettle-generated TASTY, no Java-interop fallback needed. **v1.3 extends** the "one plugin/config line, no
manual step" delivery experience v1.2 proved on Gradle to sbt and Mill, and gives scala-cli an honest,
documented answer — reusing the unchanged, already-shipped `kettle-consumer` headless CLI contract
(`ConsumerMain <plainJar> <outJar> [classpathRoot...]`) as a frozen boundary. Kotlin-fidelity coverage itself
is NOT re-validated this milestone; only delivery correctness is.

**Current focus:** Phase 26 (Foundation Spikes — sbt/Mill Scope-Lock) executing. 26-01 (Wave 0 harness)
complete; 26-02/03/04 (measurement probes) and 26-05 (closing verdict) remain.

## Current Position

Phase: 26 of 29 (Foundation Spikes — sbt/Mill Scope-Lock) — executing
Plan: 1 of 5 in phase 26 complete (26-01)
Status: 26-01 complete — Wave-0 harness proven against real sbt/mill; TSPIKE-01/02 measurement probes next
Last activity: 2026-09-07 — executed 26-01: ExternalLauncher (ProcessBuilder-only sbt/mill runner, per-run
sbt.global.base/sbt.boot.directory/sbt.ivy.home/COURSIER_CACHE/MILL_HOME/XDG_CACHE_HOME isolation) +
SbtScratchProject (4 writers) + MillScratchProject (0.12/1.x templates) + LocalMavenRepoFixture (MATCHING/
MISMATCHED checksum publisher) + SpikeHarnessSmokeTest (4 tests green against real sbt 1.10.7 / real mill
0.12.5); fixed a real blocker in the plan's own verbatim repositories{} text (needed mavenCentral() too,
not just the kettle-test-repo maven entry); full :kettle-gradle-plugin:test green (30+4=34, 0/0); frozen
six-module src/main boundary + kettle-gradle-plugin/src/main byte-unchanged; REQUIREMENTS.md untouched
(this plan carries no requirement IDs).

Progress: [██░░░░░░░░] 20% (phase 26 plans, 1/5)

### Phase 26 progress (26-01, 2026-09-07)

- **Wave-0 spike harness** (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/`):
  `ExternalLauncher` (ProcessBuilder-only, per-run isolation of sbt.global.base/sbt.boot.directory/
  sbt.ivy.home/COURSIER_CACHE/MILL_HOME/XDG_CACHE_HOME, `assumeLauncherPresent` the only sanctioned
  skip), `SbtScratchProject` (4 writers: isolation probe w/ hidden `kettle-tool` Ivy config + forked
  `ConsumerMain`, sbt-major plugin shell, cross-suffix plugin consumer, shadow-repo probe),
  `MillScratchProject` (0.12/`build.sc` + 1.x/`build.mill` `runClasspath`-override templates),
  `LocalMavenRepoFixture` (MATCHING/MISMATCHED/NONE checksum jar+POM publisher, in-JVM marker-jar
  builder).
- **Proven, not assumed:** `SpikeHarnessSmokeTest` (4 tests) ran real `sbt 1.10.7` (resolved
  `kettle-dataenum-fixture-1.0.jar` off a `file://` repo) and real `mill 0.12.5` (reported its
  version) on the first try — evidence committed under `.planning/phases/26-.../evidence/`.
- **Deviation:** the plan's own verbatim blocker-fix text (a project-level `repositories {}` pointing
  only at `kettle-test-repo`) measured to break `compileKotlin` itself — Gradle drops ALL
  settings-level repos once a project declares its own. Fixed by adding `mavenCentral()` alongside it.
- **No requirement ticks this plan** (26-01 carries `requirements: []`); TSPIKE-01/02 tick in a later
  26-0x plan once the actual measurement probes run.

### Phase 25 close (25-03, 2026-09-07)

- **New module `kettle-consumer-support`** (25-01/25-02): `dev.kettle.consumer.support.KotlinJarClassifier`
  (verbatim Gradle-free hoist of `KettleDerivedJarTransform`'s `carriesKotlinMetadata` + `isKotlinRuntimeJar`
  three-signal denylist, 11 real hand-built-jar tests) + `DerivedJarCache` (new `(jarContentHash,
  kettleVersion, scalaVersion)`-keyed on-disk cache, SHA-256 + temp-then-`ATOMIC_MOVE`, 8 real `@TempDir`
  round-trip tests). ZERO project-internal deps; own `checkConsumerSupportPurity` gate.
- **Delegation (25-03):** `KettleDerivedJarTransform.transform()` now calls
  `KotlinJarClassifier.isKotlinRuntimeJar`/`.carriesKotlinMetadata`; its private `carriesKotlinMetadata` /
  `indexOfBytes` + companion `isKotlinRuntimeJar` + 5 denylist constants DELETED (grep → 0 residual; file
  −91 lines). `kettle-gradle-plugin` gained `implementation(project(":kettle-consumer-support"))` +
  `:kettle-consumer-support` in `kettleTestRepoPublishTasks`.
- **Zero-regression proof (SHARE-03):** `./gradlew :kettle-gradle-plugin:test --rerun` `BUILD SUCCESSFUL in
  8m 11s` — 10 classes / 30 tests / 0 failures / 0 errors, forced fresh. All four purity gates green.
- **Boundary proof:** `git diff --stat 8645f99..HEAD` on `kettle-model` / `kettle-mapper` /
  `kettle-tasty-emitter` / `kettle-metadata-frontend` / `kettle-consumer` `src/main` — COMPLETELY EMPTY.
- **Ticks:** SHARE-01, SHARE-02, SHARE-03 Validated in `REQUIREMENTS.md` (3 Validated / 10 Pending), cited
  to `25-GATE-EVIDENCE.md` (SC1-SC4 + boundary). The only requirement tick of Phase 25.
- **Bookkeeping:** REQUIREMENTS.md / ROADMAP.md / STATE.md hand-edited directly — `gsd-tools` NOT invoked
  (its STATE/ROADMAP corruption bug avoided by not running `state advance-plan` / `phase complete`).

**Phase structure:**
- **25 — Shared Consumer-Support Extraction** (SHARE-01/02/03): DONE 2026-09-07 — new `kettle-consumer-support`
  module, transform delegates, zero regression on the existing Gradle delivery suite.
- **26 — Foundation Spikes: sbt/Mill Scope-Lock** (TSPIKE-01/02): real scratch-project probes settle sbt
  major-version scope and shadow-Maven-repository cross-tool feasibility before implementation begins.
- **27 — sbt Delivery** (SBT-01/02/03/04): `kettle-sbt-plugin`, one `addSbtPlugin` line, both Compile/Runtime
  classpaths, forked-subprocess isolation, cached, validated against real published Arrow.
- **28 — Mill Delivery** (MILL-01/02/03): `kettle-mill-plugin`, one trait mixin, both compileClasspath/
  runClasspath targets, `PathRef`-cached, validated against real published Arrow.
- **29 — scala-cli — Honest Answer** (SCALACLI-01): documented `scala-cli export --sbt|--mill` redirect,
  proven to actually work end-to-end.

## Performance Metrics

**Velocity:**
- Total plans completed: 4 (v1.3)
- Average duration: 15 min
- Total execution time: 60 min

**By Phase:**

| Phase | Plans | Total  | Avg/Plan |
|-------|-------|--------|----------|
| 25    | 3/3   | 33 min | 11 min   |
| 26    | 1/5   | 27 min | 27 min   |

**Recent Trend:**
- Last 5 plans: 25-01 (12 min), 25-02 (6 min), 25-03 (15 min), 26-01 (27 min)
- Trend: 26-01 slower than v1.2-close plans — real external-tool (sbt/mill) invocations plus a real
  javap-verified accessor lookup add wall-clock time beyond pure-JVM plans; expected to hold for
  26-02/03/04 too (each drives a real external launcher)

*Updated after each plan completion*

## Accumulated Context

### Decisions

Full decision log lives in `.planning/PROJECT.md` (Key Decisions table). Recent decisions affecting v1.3:

- Roadmap: 5 phases derived directly from research's proposed structure (shared extraction → foundation
  spikes → sbt → Mill → scala-cli-docs) — requirements mapped cleanly onto it with no adjustment needed.
- Frozen-engine boundary carried forward with NO exception this milestone (matching v1.2 Phases 23-24's
  precedent, stricter than the earlier Phase 20-22 pickler-boundary exceptions) — every new delivery layer is
  purely an out-of-process adapter over `kettle-consumer`'s existing CLI contract.
- Phase 26 (spikes) sequenced before Phase 27/28 (implementation) deliberately, mirroring v1.2 Phase 19's
  foundation-blocker discipline — sbt-major-split and shadow-repo feasibility are unmeasured going in.
- [Phase 25]: KotlinJarClassifier is a verbatim hoist of KettleDerivedJarTransform's classifier (reformatting + internal->public only), not a re-derivation; duplicate left in the transform until 25-03 wires delegation
- [Phase 25]: DerivedJarCache uses the (jarContentHash SHA-256, kettleVersion, scalaVersion) triple — same axes Gradle's transform keys on — with flat <hash>-<kettle>-<scala>.jar naming and temp-then-ATOMIC_MOVE writes; not wired into kettle-gradle-plugin (SHARE-03), exists for Phases 27/28
- [Phase 25 / 25-03]: SC2's "cache-key logic" half is satisfied by REUSABILITY (proven by SC4's on-disk round-trip), NOT by Gradle adoption — kettle-gradle-plugin deliberately keeps Gradle's own @CacheableTransform cache; there is no extractable duplicated cache-key code in the transform to replace
- [Phase 26 / 26-01]: a project-level `repositories {}` block makes Gradle ignore ALL settings-level dependencyResolutionManagement repos for that project, not just add to them — measured directly when the plan's own verbatim blocker-fix text (kettle-test-repo-only) broke compileKotlin; mavenCentral() must be repeated alongside any project-level repo addition
- [Phase 26 / 26-01]: sbt launcher 1.10.7 bootstraps its own runtime on Scala 2.12.20 while compiling a scalaVersion=3.8.4 scratch project without conflict — sbt's own implementation language and the project's build-definition language are independent axes
- [Phase 26 / 26-01]: whether sbt/coursier resolves a Gradle-published UNIQUE-VERSIONED snapshot from kettle.testRepo is still unmeasured (deferred to 26-02); SbtScratchProject.writeIsolationProbe's fallbackToolJars param (backed by the new kettleConsumerTool ground-truth configuration) is the documented fallback if that resolution fails

### Pending Todos

None yet.

### Blockers/Concerns

- sbt/Mill mechanisms are documentation-grounded only (MEDIUM-HIGH research confidence, not yet measured with
  a live build in this repo) — this is exactly why Phase 26 exists before Phase 27/28 commit to an
  implementation approach. Not a blocker yet, a known unknown Phase 26 is designed to close.
- Community demand for build-tool-specific Kotlin-jar consumption is genuinely thin per research (one
  skeptical counter-signal found); noted for awareness, not treated as a scope blocker.

## Session Continuity

Last session: 2026-09-07T10:00:32.000Z
Resume file: None
Stopped at: Completed 26-01-PLAN.md (Wave-0 spike harness, green against real sbt/mill). Next: 26-02
(tool-classpath isolation probe, TSPIKE-01).
