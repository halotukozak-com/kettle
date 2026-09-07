---
gsd_state_version: 1.0
milestone: v1.3
milestone_name: Build-Tool Delivery Beyond Gradle
status: executing
stopped_at: Completed 26-05-PLAN.md
last_updated: "2026-09-07T13:10:00.000Z"
last_activity: "2026-09-07 — executed 26-05 (closing plan): wrote 26-SPIKE-VERDICT.md sections 1-5 (section 1 PASS on tool-classpath isolation, section 2 CONFIRMED sbt 1.x/2.x mutual incompatibility with LOCKED: v1.3 Phase 27 targets sbt 1.x, section 3 NO-GO on the shadow-Maven-repo idea, section 4 seven-row SBT/MILL scoping re-check -- both phases remain independently well-scoped, section 5 evidence index); ran the phase gate (spike suite --rerun then full :kettle-gradle-plugin:test, both green, sequential); confirmed the Phase-26-own frozen boundary byte-unchanged since the last Phase-25 commit; ticked TSPIKE-01/02 Validated in REQUIREMENTS.md (the only requirement IDs Phase 26 ticks); hand-edited ROADMAP.md (Phase 26 5/5 Complete, Milestone column and row alignment verified) and STATE.md; Phase 26 CLOSED"
progress:
  total_phases: 5
  completed_phases: 2
  total_plans: 8
  completed_plans: 8
  percent: 40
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

**Current focus:** Phase 26 (Foundation Spikes — sbt/Mill Scope-Lock) CLOSED 2026-09-07 (5/5 plans;
`26-SPIKE-VERDICT.md`; TSPIKE-01/02 Validated). Phase 27 (sbt Delivery) is next, gated on the verdict's
`LOCKED: v1.3 Phase 27 targets sbt 1.x` and the measured hidden-Ivy-config + forked-subprocess isolation
mechanism.

## Current Position

Phase: 26 of 29 (Foundation Spikes — sbt/Mill Scope-Lock) — CLOSED
Plan: 5 of 5 in phase 26 complete (26-01, 26-02, 26-03, 26-04, 26-05)
Status: Phase 26 CLOSED — `26-SPIKE-VERDICT.md` records section 1 PASS (tool-classpath isolation, hidden Ivy
`config("kettle-tool").hide` + `Fork.java`, `extraProjects` not needed), section 2 CONFIRMED
(`LOCKED: v1.3 Phase 27 targets sbt 1.x`), section 3 NO-GO (shadow-Maven-repo idea; coursier per-coordinate
stickiness once warm plus a checksum hard-fail on mismatch), and section 4 (seven-row SBT/MILL scoping
re-check — both phases remain independently well-scoped). TSPIKE-01/02 are the only requirement IDs ticked.
Phase 27 (sbt Delivery) next.
Last activity: 2026-09-07 — executed 26-05 (closing plan): wrote all five verdict sections from 26-02/03/04's
measured evidence (every claim cited to a real file under `evidence/`); ran the phase gate STRICTLY
SEQUENTIALLY — `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*" --rerun` (13/13
spike tests green, `BUILD SUCCESSFUL in 12m 30s`), then `./gradlew :kettle-gradle-plugin:test` (full suite,
`BUILD SUCCESSFUL`, up-to-date/from-cache since nothing changed since the rerun); confirmed the frozen
six-module `src/main` + `kettle-gradle-plugin/src/main` boundary byte-unchanged for Phase 26's own scope
(verified against the last Phase-25 commit `589876b`; the plan's literal `8fcd9b2` anchor predates Phase 25's
own execution and is a pre-existing plan-authoring bug, documented in the SUMMARY rather than silently
worked around); verified via `git log`/`grep` that no earlier Phase-26 commit touched REQUIREMENTS.md and all
four earlier plans carried `requirements: []`; ticked TSPIKE-01/02 Validated (checkbox + traceability row +
Coverage block, `git diff --numstat` 8/8 symmetric); hand-edited ROADMAP.md/STATE.md, no `gsd-tools`
state-mutation command used.

Progress: [████░░░░░░] 40% (phases, 2/5)

### Phase 26 close (26-05, 2026-09-07)

- **`26-SPIKE-VERDICT.md` written** (`.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md`,
  5 sections) — the TSPIKE-01/02 deliverable, mirroring `19-SPIKE-VERDICT.md`'s structure. Every claim cites a
  real committed file under `evidence/`.
- **Section 1 — tool-classpath isolation: PASS.** Mechanism that worked: sbt hidden Ivy `config("kettle-tool").hide`
  + a genuine `Fork.java` subprocess (`extraProjects` — Pattern 2 — was NOT needed). FC-1.1 (0 denylist hits on
  `Compile`/`Runtime` fullClasspath), FC-1.2 (isolated scope genuinely resolves `asm`/`kotlin-metadata-jvm`),
  FC-1.3 (forked derivation produces a real `.tasty`-carrying jar), FC-1.4 (hostile-neighbor control unaffected)
  all PASS. Mill isolation explicitly DEFERRED to Phase 28 (a named question, transcribed verbatim, not a gap).
- **Section 2 — sbt major-version scope-lock: CONFIRMED.** `LOCKED: v1.3 Phase 27 targets sbt 1.x` (floor
  ~1.10.x, head 1.12.0) — both the 1.x and 2.x legs ran LIVE in this environment (neither environment-blocked);
  the measured cross-suffix split (`_2.12_1.0` published vs `_sbt2_3` requested, correcting 26-RESEARCH's
  assumed `_3_2.0`) is first-hand proof of mutual incompatibility.
- **Section 3 — shadow-Maven-repo feasibility: NO-GO.** Specific blocker: coursier's per-coordinate stickiness
  once a coordinate is warm-cached (FC-2.3 `ORIGINAL-STILL-WINS-WARM`), plus a hard checksum failure on any
  mismatch (FC-2.2 `CHECKSUM-HARD-FAIL (exit=1)`) — even though a cold cache with matching checksums DOES let
  the shadow win (FC-2.1 `FC-2.1 winner: SHADOW`). `CONFIRMED: Phases 27 and 28 each implement their own
  classpath-task / target override.` Mill line for Phase 28 DECIDED = 1.0.6 (not the installed 0.12.5), with a
  working `runClasspath` override.
- **Section 4 — Phase 27/28 scoping re-check.** All seven SBT-01..04/MILL-01..03 rows given a verdict:
  SBT-01/SBT-03/SBT-04/MILL-03 `unchanged`, MILL-02 `easier` (a measured-working `PathRef`/`Task.dest` template
  now exists), SBT-02 `needs-rewording` (its "sbt 2.x native content-hash task caching if TSPIKE-01 puts sbt
  2.x in scope" clause is now dead text — proposed replacement wording given inline in the verdict), MILL-01
  `harder` (the deferred Mill-isolation question folds into its own scope). `Both phases remain independently
  well-scoped: yes`.
- **TSPIKE-01 and TSPIKE-02 are the ONLY requirement IDs Phase 26 ticks** — verified via `git log --oneline --
  .planning/REQUIREMENTS.md` (no earlier Phase-26 commit touched it since Phase 25's `c13ad3e`) and
  `grep -c 'requirements: \[\]'` on all four earlier plans (each = 1) BEFORE ticking. `git diff --numstat` on
  REQUIREMENTS.md: 8 lines added / 8 removed, confined to the two TSPIKE rows, the Coverage block, and the
  Last-updated line.
- **Zero production code changed.** `git status --porcelain -- '*/src/*'` empty throughout. The phase gate ran
  STRICTLY SEQUENTIALLY: `--tests "dev.kettle.gradle.spike.*" --rerun` (13/13 green, 12m30s) then the full
  `:kettle-gradle-plugin:test` (green). Phase 26's OWN frozen boundary (six modules' `src/main` +
  `kettle-gradle-plugin/src/main`) is verified byte-unchanged against `589876b` (the last commit before Phase
  26 began) — a genuine, disclosed deviation from the plan's literal `git diff --stat 8fcd9b2..HEAD` anchor,
  which predates Phase 25's own execution and shows Phase 25's (not Phase 26's) two new
  `kettle-consumer-support/src/main` files as a non-empty diff; see `26-05-SUMMARY.md`.
- **Bookkeeping:** REQUIREMENTS.md / ROADMAP.md / STATE.md hand-edited directly — `gsd-tools` NOT invoked for
  any state-mutating command.

### Phase 26 progress (26-04, 2026-09-07)

- **Shadow-Maven-repo idea (TSPIKE-02) — MEASURED NO-GO, specific blocker identified:**
  (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ShadowMavenRepoProbeTest.kt`, 3 tests).
  FC-2.1: a genuinely byte-divergent shadow jar prepended over the original DOES win on a cold cache with
  self-consistent checksums (`FC-2.1 winner: SHADOW`) — the mechanism is not structurally blocked. FC-2.2: a
  shadow jar carrying the original's published `.sha1` produces a hard coursier checksum failure
  (`CHECKSUM-HARD-FAIL exit=1`) — no way to impersonate a "refreshed" original. FC-2.3 (the decisive one):
  once the coordinate is already cached, prepending the shadow repo changes nothing
  (`ORIGINAL-STILL-WINS-WARM`) — coursier's eager per-coordinate caching makes the substitution invisible on
  every build after the first. **Conclusion: Phases 27/28 each need their own classpath-task/target
  override; the shadow-repo idea cannot unify them.**
- **Mill line for Phase 28 — DECIDED: 1.0.6.** Used Context7 (`/websites/mill-build_mill`) before writing
  the build file. The 1.x `repositoriesTask`/`Task {}`+`PathRef(Task.dest)` override idiom compiled and ran
  unmodified from the 26-01 template on a real bootstrapped 1.0.6 — no fallback to the installed 0.12.5
  needed. `mill show probe.runClasspath` returned valid non-empty JSON; the derived jar's `PathRef` points
  into the task's own `runClasspath.dest` (PITFALLS #7); `probe.compile` green.
- **Two real Mill-bootstrap corrections:** (1) the installed Homebrew `mill` (0.12.5) does not self-bootstrap
  other pinned versions — it warns and keeps running 0.12.5; the genuine self-bootstrapping launcher is
  `com.lihaoyi:mill-dist:1.0.6`. (2) `.mill-version` needed the `-jvm` suffix (`1.0.6-jvm`) — the default
  native-image `mac-amd64` launcher aborts under Rosetta on this Apple-Silicon machine's x86_64 test JVM
  (missing AVX2 etc.).
- **Recovery note:** the executing agent hit a weekly rate limit mid-verification, after all 3 tasks' code
  was already committed. The in-flight `./gradlew :kettle-gradle-plugin:test` full-suite run was confirmed
  genuinely progressing (not hung) via the Gradle daemon's own log timestamp tracking wall-clock time, and
  was watched to a clean `BUILD SUCCESSFUL in 20m 35s` rather than killed — no lost or corrupted work. The
  full-suite re-run regenerated the four `26-04-*` evidence files with fresh (cosmetic-only) content; same
  measured outcomes.
- **No requirement ticks this plan** (26-04 carries `requirements: []`); TSPIKE-01/02 tick in 26-05.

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
- **26 — Foundation Spikes: sbt/Mill Scope-Lock** (TSPIKE-01/02): DONE 2026-09-07 — `26-SPIKE-VERDICT.md`
  LOCKED sbt 1.x, NO-GO on the shadow-Maven-repo idea, Mill line for Phase 28 = 1.0.6.
- **27 — sbt Delivery** (SBT-01/02/03/04): `kettle-sbt-plugin`, one `addSbtPlugin` line, both Compile/Runtime
  classpaths, forked-subprocess isolation, cached, validated against real published Arrow.
- **28 — Mill Delivery** (MILL-01/02/03): `kettle-mill-plugin`, one trait mixin, both compileClasspath/
  runClasspath targets, `PathRef`-cached, validated against real published Arrow.
- **29 — scala-cli — Honest Answer** (SCALACLI-01): documented `scala-cli export --sbt|--mill` redirect,
  proven to actually work end-to-end.

## Performance Metrics

**Velocity:**
- Total plans completed: 8 (v1.3)
- Average duration: ~35 min
- Total execution time: ~281 min

**By Phase:**

| Phase | Plans | Total   | Avg/Plan |
|-------|-------|---------|----------|
| 25    | 3/3   | 33 min  | 11 min   |
| 26    | 5/5   | ~248 min | ~50 min |

**Recent Trend:**
- Last 5 plans: 26-01 (27 min), 26-02 (52 min), 26-03 (48 min), 26-04 (~66 min execution + a 20m35s
  full-suite verification interrupted by a weekly rate limit and completed unattended), 26-05 (~55 min —
  five-section verdict document + a sequential ~13min phase gate)
- Trend: 26-04 was the largest plan (3 tasks, sbt + Mill both, a Context7 lookup) and the first to hit a
  hard session interruption mid-run; recovered cleanly by watching the still-progressing daemon rather than
  restarting. 26-05 (closing verdict, doc-only) was the shortest of the phase's later plans, as predicted.
  Phase 26 now CLOSED — Phase 27 (sbt Delivery) begins next.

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
- [Phase 26 / 26-04]: shadow-Maven-repo idea MEASURED NO-GO — wins cold (FC-2.1), hard-fails on a checksum-carrying mismatch (FC-2.2), and is invisible once the coordinate is warm-cached (FC-2.3, the decisive blocker for any real repeat-build workflow); Phases 27/28 each need their own classpath-task/target override, confirming the pattern 26-02/26-04 already used
- [Phase 26 / 26-04]: Mill line for Phase 28 DECIDED = 1.0.6 (not the installed 0.12.5) — the 1.x runClasspath-override idiom (repositoriesTask + Task{}/PathRef(Task.dest)) worked unmodified from the 26-01 template on a real bootstrap; Homebrew's installed mill (0.12.5) does not self-bootstrap other pinned versions, so Phase 28 must fetch com.lihaoyi:mill-dist:1.0.6 (the `-jvm` variant — the native-image mac-amd64 launcher aborts under Rosetta on this machine) itself, same as this probe did
- [Phase 26 / 26-05]: Phase 26 CLOSED — `26-SPIKE-VERDICT.md` LOCKED sbt 1.x (section 2 CONFIRMED), NO-GO on the shadow-Maven-repo idea (section 3), all seven SBT/MILL requirement IDs re-checked against sections 1-3 (section 4: SBT-02 needs-rewording — its sbt-2.x-caching clause is now dead text; MILL-01 harder — the deferred Mill-isolation question folds into its scope; MILL-02 easier — a measured-working PathRef/Task.dest template now exists; the rest unchanged); both Phase 27/28 confirmed independently well-scoped
- [Phase 26 / 26-05]: the plan's own `git diff --stat 8fcd9b2..HEAD` frozen-boundary anchor is a pre-existing authoring bug — `8fcd9b2` predates Phase 25's own execution (not just Phase 26's), so it non-emptily shows Phase 25's two new `kettle-consumer-support/src/main` files; the corrected anchor for "Phase 26 made zero production changes" is `589876b` (the last commit before Phase 26 began), confirmed byte-unchanged; documented rather than silently worked around, per `26-05-SUMMARY.md`

### Pending Todos

None yet.

### Blockers/Concerns

- **RESOLVED** (was: sbt/Mill mechanisms were assumed from research/documentation alone, unmeasured — the
  reason Phase 26 existed in the first place).
  All four of Phase 26's foundational unknowns are now MEASURED and recorded in
  `26-SPIKE-VERDICT.md`: tool-classpath isolation is PASS (hidden Ivy `config("kettle-tool").hide` + a
  genuine `Fork.java` subprocess, `extraProjects` not needed, hostile-neighbor control PASS); sbt
  major-version scope is CONFIRMED mutually incompatible with `LOCKED: v1.3 Phase 27 targets sbt 1.x`
  (both majors measured live, neither environment-blocked); the shadow-Maven-repo idea is NO-GO (coursier's
  per-coordinate stickiness once warm-cached, plus a checksum hard-fail on any mismatch); the Mill line for
  Phase 28 is DECIDED = 1.0.6 with a working `runClasspath` override. Phase 27 (sbt Delivery) can begin
  planning directly from the verdict document without re-measuring anything.
- **New concern surfaced by the spike (carry forward to Phase 28 planning):** the Mill-isolation question is
  explicitly DEFERRED, not measured — does a forked `os.proc`/`Jvm.callProcess` invocation of `ConsumerMain`
  from a Mill task keep ASM/`kotlin-metadata-jvm` out of the Mill daemon's classloader, given a conflicting
  version present as another module's `mvnDeps`? Section 4 of the verdict folds this into MILL-01's own
  scope (marked `harder`) rather than treating it as settled.
- Community demand for build-tool-specific Kotlin-jar consumption is genuinely thin per research (one
  skeptical counter-signal found); noted for awareness, not treated as a scope blocker.

## Session Continuity

Last session: 2026-09-07T13:10:00.000Z
Resume file: None
Stopped at: Completed 26-05-PLAN.md (Phase 26 CLOSED — `26-SPIKE-VERDICT.md` written, phase gate green,
TSPIKE-01/02 Validated). Next: `/gsd:plan-phase 27` (sbt Delivery — SBT-01/02/03/04, gated on
`LOCKED: v1.3 Phase 27 targets sbt 1.x`).
