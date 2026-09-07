---
gsd_state_version: 1.0
milestone: v1.3
milestone_name: Build-Tool Delivery Beyond Gradle
status: executing
stopped_at: Completed 26-03-PLAN.md
last_updated: "2026-09-07T11:53:00.000Z"
last_activity: "2026-09-07 — executed 26-03: sbt 1.x/2.x major-version-split measurement (FC-1.5a CONFIRMED, both legs live -- scalaVersion 2.12.20 under sbt 1.10.7, 3.8.4 under sbt 2.0.4, neither environment-blocked) + cross-major addSbtPlugin resolution (FC-1.5b CONFIRMED FAILED-AS-EXPECTED -- real publish measured _2.12_1.0 cross-suffix, real sbt 2.x consumer requested _sbt2_3 and failed resolution); RECOMMENDED LOCK v1.3 Phase 27 targets sbt 1.x only; full :kettle-gradle-plugin:test green; frozen boundary byte-unchanged"
progress:
  total_phases: 5
  completed_phases: 1
  total_plans: 6
  completed_plans: 6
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

**Current focus:** Phase 26 (Foundation Spikes — sbt/Mill Scope-Lock) executing. 26-01 (Wave 0 harness),
26-02 (sbt tool-classpath isolation + hostile-neighbor), and 26-03 (sbt major-version split) complete;
26-04 (shadow-repo + Mill) and 26-05 (closing verdict) remain.

## Current Position

Phase: 26 of 29 (Foundation Spikes — sbt/Mill Scope-Lock) — executing
Plan: 3 of 5 in phase 26 complete (26-01, 26-02, 26-03)
Status: 26-03 complete — sbt 1.x/2.x major-version-split MEASURED CONFIRMED (FC-1.5a/1.5b); both sbt-2.x
legs ran live in this environment (not environment-blocked); RECOMMENDED LOCK v1.3 Phase 27 targets sbt
1.x only. 26-04 (shadow-repo + Mill) next.
Last activity: 2026-09-07 — executed 26-03: SbtMajorVersionSplitProbeTest (FC-1.5a: the identical trivial
AutoPlugin source measured scalaVersion=2.12.20 under sbt.version=1.10.7 and scalaVersion=3.8.4 under
sbt.version=2.0.4, both legs genuinely bootstrapped and compiled -- neither environment-blocked; FC-1.5b:
the sbt 1.x shell published via `publish` to a file:// repo measured a real _2.12_1.0 cross-suffix on disk;
a real sbt 2.x consumer's addSbtPlugin requested `..._sbt2_3` (a genuine correction to research's assumed
_3_2.0) and failed resolution with a captured ResolveException -- FAILED-AS-EXPECTED, confirming mutual
incompatibility) + two forced auto-fixes (Rule 3: sbt 2.x's thin-client server UNIX-domain-socket path
exceeded macOS's ~104-byte limit under JUnit's deep @TempDir -- fixed via a short /tmp-rooted isolation
root local to this test; Rule 1: writePluginShell's original Classpath-typed task-value setting failed a
real sbt 2.0.4 compile with a JsonFormat build-value-caching error -- simplified to a plain String setting
`name := name.value`); full :kettle-gradle-plugin:test green; frozen boundary byte-unchanged;
REQUIREMENTS.md untouched (this plan carries no requirement IDs).

Progress: [███░░░░░░░] 20% (phase 26 plans, 3/5)

### Phase 26 progress (26-03, 2026-09-07)

- **sbt 1.x/2.x major-version split — MEASURED CONFIRMED, both legs live**
  (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtMajorVersionSplitProbeTest.kt`, 2 tests):
  the identical trivial `AutoPlugin` source measured `scalaVersion=2.12.20` under `sbt.version=1.10.7` and
  `scalaVersion=3.8.4` under `sbt.version=2.0.4` — neither leg was environment-blocked; this environment
  bootstraps sbt 2.0.4 + Scala 3.8.4-for-sbt live over the network on demand.
- **Cross-major addSbtPlugin resolution — MEASURED CONFIRMED FAILED-AS-EXPECTED:** the sbt 1.x shell
  published (`publish`, not `publishLocal`) to a `file://` repo measured a real on-disk `_2.12_1.0`
  cross-suffix (matches research exactly). A real sbt 2.x consumer build's `addSbtPlugin` requested
  `dev.kettle.probe:kettle-sbt-probe_sbt2_3:0.1.0-SNAPSHOT` — a genuine correction to research's assumed
  `_3_2.0` suffix — and failed with a captured `sbt.librarymanagement.ResolveException`. sbt 1.x/2.x plugin
  artifacts are mutually incompatible, measured first-hand on both sides.
- **RECOMMENDED LOCK for 26-05's verdict §2: `v1.3 Phase 27 targets sbt 1.x only`** (floor ~1.10.x, current
  head 1.12.0) — matches research's working recommendation, now backed by two real successful sbt 2.x
  invocations (compile + publish/resolve cycle), not a documentation citation.
- **Two auto-fixed deviations, both Rule 1/3, no architectural changes:**
  (1) sbt 2.x's thin-client/server mode binds a UNIX-domain socket under `<sbt.global.base>/server/<hash>/
  sock`; JUnit's default `@TempDir` path exceeded macOS's ~104-byte `sun_path` limit, producing a
  `"socket file absolute path too long"` error AFTER a fully successful sbt 2.0.4 bootstrap — a naive
  marker match on "Connection" would have wrongly classified this as `ENVIRONMENT-BLOCKED`. Fixed by
  rooting both sbt-2.x-targeting legs' isolation directory under `/tmp` instead (local to this test file
  only; `ExternalLauncher.kt` unchanged). (2) `writePluginShell`'s original
  `Compile / externalDependencyClasspath := (Compile / externalDependencyClasspath).value` setting failed a
  real sbt 2.0.4 compile with a `sjsonnew.JsonFormat` build-value-caching error (all three sbt-suggested
  opt-outs are sbt-2.x/Scala-3-only syntax, incompatible with a source meant to compile identically on both
  majors) — simplified to `name := name.value` (a String, already JSON-serializable).
- **No requirement ticks this plan** (26-03 carries `requirements: []`); TSPIKE-01/02 tick in 26-05 once
  26-04's measurement is in too.

### Phase 26 progress (26-02, 2026-09-07)

- **sbt tool-classpath isolation — MEASURED PASS** (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/`):
  `SbtToolClasspathIsolationProbeTest` (2 tests) proves the hidden `config("kettle-tool").hide` Ivy
  configuration keeps `asm-`/`kotlin-metadata`/`kettle-consumer`/`kettle-metadata-frontend`/
  `kettle-tasty-emitter`/`kettle-mapper`/`kettle-model` off both `Compile` and `Runtime` fullClasspath (0
  hits) while the fixture jar remains present and the isolated scope itself genuinely resolves `asm` +
  `kotlin-metadata-jvm`; a genuinely forked `Fork.java` subprocess (never sbt's in-process `run`-task
  sandbox) writes a `.tasty`-carrying derived jar. Pattern 1 sufficed on the first real run — 26-RESEARCH
  Open Question 1 answered: `extraProjects` is NOT needed.
- **Hostile-neighbor negative control — MEASURED PASS:** `SbtHostileNeighborProbeTest` installs a real
  conflicting `org.ow2.asm:asm:7.0` as a GLOBAL sbt plugin dependency, proves sbt genuinely loaded it (a
  resolved `asm-7.0.jar` found in the isolated coursier cache, not just declared), then re-confirms both
  the classpath-cleanliness and forked-derivation outcomes are unchanged. Direct evidence for Phase 27's
  SBT-03 "fork, don't shade" scoping.
- **Snapshot-resolution finding:** sbt/coursier resolves a Gradle-published UNIQUE-VERSIONED snapshot
  coordinate from a `file://` repo directly — no Phase-27 release-version publication requirement forced by
  this. The `fallbackToolJars` mechanism (26-01) is fully wired and reused by every 26-02 test but was not
  exercised by a genuine failure in this environment.
- **Deviation:** the hostile-neighbor global-plugins path needed correcting from `<gb>/1.0/plugins/` to
  `<gb>/plugins/` — measured via direct manual sbt reproduction before the test file was ever committed (an
  explicit `-Dsbt.global.base` override already supplies the fully-versioned directory).
- **No requirement ticks this plan** (26-02 carries `requirements: []`); TSPIKE-01/02 tick in 26-05 once
  26-03/04's measurements are in too.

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
- Total plans completed: 6 (v1.3)
- Average duration: 27 min
- Total execution time: 160 min

**By Phase:**

| Phase | Plans | Total   | Avg/Plan |
|-------|-------|---------|----------|
| 25    | 3/3   | 33 min  | 11 min   |
| 26    | 3/5   | 127 min | 42 min   |

**Recent Trend:**
- Last 5 plans: 25-03 (15 min), 26-01 (27 min), 26-02 (52 min), 26-03 (48 min)
- Trend: 26-02/26-03 both driven by real, repeated external-launcher invocations (sbt 1.x AND sbt 2.x
  bootstraps, each needing its own isolation root) plus required full-module-suite verification runs;
  expect 26-04 (shadow-repo + Mill) to hold a similar shape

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
- [Phase 26 / 26-02]: sbt tool-classpath isolation MEASURED PASS — Pattern 1 (hidden `config("kettle-tool").hide` + genuine `Fork.java` subprocess) sufficed on the first real run; `extraProjects` (Pattern 2) is NOT needed for Phase 27's isolation mechanism (26-RESEARCH Open Question 1 answered)
- [Phase 26 / 26-02]: sbt genuinely resolved the Gradle-published UNIQUE-VERSIONED snapshot coordinate from `kettle.testRepo` directly — `usedFallback=false`; Phase 27 does not need a release-version publication requirement for this to work
- [Phase 26 / 26-02]: sbt's global-plugins directory under an explicit `-Dsbt.global.base` override is `<override>/plugins/`, not `<override>/<binVersion>/plugins/` — the binary-version segment is already baked into sbt's default global-base computation; measured via direct manual sbt reproduction
- [Phase 26 / 26-02]: a real, provably-loaded conflicting `org.ow2.asm:asm:7.0` global sbt plugin dependency changes neither the isolated classpath nor the forked-derivation outcome — direct evidence for Phase 27's SBT-03 "fork, don't shade" scoping
- [Phase 26 / 26-03]: sbt 1.x/2.x plugin artifacts MEASURED mutually incompatible, both sides live — sbt-1.x pin=1.10.7 scalaVersion=2.12.20, sbt-2.x pin=2.0.4 scalaVersion=3.8.4; neither leg environment-blocked, this environment bootstraps sbt 2.0.4 + Scala 3.8.4-for-sbt live over the network
- [Phase 26 / 26-03]: the real sbt-2.x-requested cross-suffix is `_sbt2_3`, NOT `_3_2.0` as research assumed — measured from a real `addSbtPlugin` resolution attempt's error output, corrects 26-RESEARCH
- [Phase 26 / 26-03]: RECOMMENDED LOCK — `v1.3 Phase 27 targets sbt 1.x only` (floor ~1.10.x, current head 1.12.0); sbt 2.x deferred to a later milestone; measured, not cited
- [Phase 26 / 26-03]: sbt 2.x's thin-client/server mode requires a short isolation-root path (macOS UNIX-domain-socket `sun_path` ~104-byte limit) — any future sbt-2.x-targeting probe must root its isolation dir under a short path (e.g. `/tmp`), not JUnit's default deep `@TempDir` tree
- [Phase 26 / 26-03]: sbt 2.x's new persistent build-value caching model requires task-value types to carry a sjsonnew `JsonFormat` (or an sbt-2.x/Scala-3-only opt-out) — a plugin source meant to compile byte-identically under both sbt majors must stick to trivially-serializable setting types (e.g. `String`)

### Pending Todos

None yet.

### Blockers/Concerns

- sbt tool-classpath isolation is now MEASURED (26-02: PASS, Pattern 1 sufficed, hostile-neighbor PASS).
  sbt major-version scope is now MEASURED (26-03: CONFIRMED mutual incompatibility, lock recommendation
  `sbt 1.x only`). Shadow-Maven-repo feasibility (26-04) remains documentation-grounded only (MEDIUM-HIGH
  research confidence, not yet measured) — this is exactly why Phase 26 exists before Phase 27/28 commit to
  an implementation approach. Not a blocker yet, a known unknown 26-04 will close.
- Community demand for build-tool-specific Kotlin-jar consumption is genuinely thin per research (one
  skeptical counter-signal found); noted for awareness, not treated as a scope blocker.

## Session Continuity

Last session: 2026-09-07T11:53:00.000Z
Resume file: None
Stopped at: Completed 26-03-PLAN.md (sbt 1.x/2.x major-version split FC-1.5a/1.5b both CONFIRMED, both sbt
legs live, real publish + real cross-major addSbtPlugin resolution attempt, RECOMMENDED LOCK sbt 1.x only).
Next: 26-04 (shadow-Maven-repo + Mill classpath-override probe).
