# Roadmap: Kettle

## Overview

Kettle builds a Kotlin compiler plugin that emits Scala 3 TASTY, letting a Scala 3 project depend on a Kotlin library
with native fidelity. Because no public TASTY writer exists, the journey started by proving a verification harness and a
standalone emitter could each be trusted in isolation, then built a Kotlin IR pipeline through progressively harder
mappings (core types, data classes, sealed hierarchies, extension functions, method bodies), closed with a real-world
stress test against Arrow, made the Scala/Kotlin version matrix configurable, and finished with context parameters and
`Mirror` support. **v1.1** deepened per-construct fidelity: formalized the post-v1.0 gap-closure work as tracked
requirements, finished default argument values, added new constructs (`typealias`, interface delegation, `inner class`,
complex type bounds), shipped value-class / unsigned pass-through, and resolved the generic-constructor
type-inference gap — with two genuinely hard sub-cases (BOUNDS-01/BOUNDS-02) formally deferred to v2 rather
than forced. **v1.2** added a third TASTY-generation path: a consumer points Kettle at an already-published,
*plain* Kotlin jar (`.class` + `kotlin-metadata-jvm`, no cooperation from the library author) and gets
Kettle-quality TASTY out — a new `@Metadata`+bytecode extraction front-end feeding the unchanged
`kettle-mapper` / `kettle-tasty-emitter` cores, a derived-jar emitter (the dependency's `.class` files patched
with a `TASTY` attribute + the generated `.tasty` + runtime-backing classes), and a Gradle artifact-transform
delivery step — gated by a measurement-first feasibility spike and validated against Arrow consumed as its own
published jars. **v1.3** extends delivery beyond Gradle: the already build-tool-agnostic `kettle-consumer`
headless CLI (unchanged from v1.2) gets a shared, tool-agnostic classifier/cache-key module, then new sbt and
Mill plugins that hook each tool's own classpath-producing step the way the Gradle artifact transform did, plus
an honest, documented answer for scala-cli (which exposes no post-resolution extension point at all) — gated by
the same measurement-first spike discipline v1.2's Phase 19 established, this time for two new build tools
instead of one.

## Milestones

- ✅ **v1.0 Kotlin-to-Scala 3 TASTY Bridge** — Phases 1-10 (shipped 2026-08-28) — see
  [`.planning/milestones/v1.0-ROADMAP.md`](milestones/v1.0-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- ✅ **v1.1 Extended Kotlin Fidelity** — Phases 11-18 (SHIPPED 2026-09-04)
- ✅ **v1.2 Consumer-Side TASTY Generation** — Phases 19-24 (SHIPPED 2026-09-06)
- 🚧 **v1.3 Build-Tool Delivery Beyond Gradle** — Phases 25-29 (all 5 phases complete 2026-09-09; 13/13
  requirements Validated — milestone ship pending)

## Phases

<details>
<summary>✅ v1.0 Kotlin-to-Scala 3 TASTY Bridge (Phases 1-10) — SHIPPED 2026-08-28</summary>

- [x] Phase 1: Foundation & Test Harness (5/5 plans) — completed 2026-08-01
- [x] Phase 2: TASTY Emitter Core (5/5 plans) — completed 2026-08-02
- [x] Phase 3: Kotlin IR Extraction & Core Type Mapping (10/10 plans) — completed 2026-08-15
- [x] Phase 4: Data Classes & Enums (13/13 plans) — completed 2026-08-24
- [x] Phase 5: Sealed Hierarchies (6/6 plans) — completed 2026-08-25
- [x] Phase 6: Extension Functions & Objects (6/6 plans) — completed 2026-08-26
- [x] Phase 7: Method-Body IR Translation (2/2 plans) — completed 2026-08-27
- [x] Phase 8: Arrow Real-World Validation (11/11 plans) — completed 2026-08-28
- [x] Phase 9: Configurable Scala & Kotlin Versions (4/4 plans) — completed 2026-08-28
- [x] Phase 10: Context Receivers & Mirror Support (6/6 plans) — completed 2026-08-28

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.0-ROADMAP.md`](milestones/v1.0-ROADMAP.md).

</details>

<details>
<summary>✅ v1.1 Extended Kotlin Fidelity (Phases 11-18) — SHIPPED 2026-09-04</summary>

- [x] Phase 11: Retroactive Formalization & Row 27 Spike (3/3 plans) — completed 2026-08-30
- [x] Phase 12: Type Aliases & Interface Delegation (3/3 plans) — completed 2026-09-02
- [x] Phase 13: Inner Classes (3/3 plans) — completed 2026-09-03
- [x] Phase 14: Default Argument Values (Full) (5/5 plans) — completed 2026-09-03
- [x] Phase 15: Complex Type-Parameter Bounds (3/3 plans) — completed 2026-09-03 (BOUNDS-01 deferred to v2)
- [x] Phase 16: Generic-Constructor Type Inference & F-Bounds (4/4 plans) — completed 2026-09-03 (BOUNDS-02 deferred to v2)
- [x] Phase 17: Value Classes & Unsigned Primitives (4/4 plans) — completed 2026-09-04
- [x] Phase 18: Milestone Validation (4/4 plans) — completed 2026-09-04

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.1-ROADMAP.md`](milestones/v1.1-ROADMAP.md).

</details>

<details>
<summary>✅ v1.2 Consumer-Side TASTY Generation (Phases 19-24) — SHIPPED 2026-09-06</summary>

- [x] Phase 19: Consumer-Side Feasibility Spike (4/4 plans) — completed 2026-09-04 (GO verdict)
- [x] Phase 20: Core v1.0 Surface Parity from a Plain Jar (7/7 plans) — completed 2026-09-05
- [x] Phase 21: Data / Enum / Sealed + Derived-Jar Assembly (6/6 plans) — completed 2026-09-05
- [x] Phase 22: Extensions / Context Params / Mirror / Version-Skew Policy (7/7 plans) — completed 2026-09-05
- [x] Phase 23: Gradle Artifact-Transform Delivery + Caching (5/5 plans) — completed 2026-09-06
- [x] Phase 24: Arrow Plain-Jar Validation + v1.1 Fidelity Reach (7/7 plans) — completed 2026-09-06
  (CVALID-01/02 + CPARITY-06 closed here — the milestone's falsifiable acceptance bar)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.2-ROADMAP.md`](milestones/v1.2-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.2-MILESTONE-AUDIT.md`](milestones/v1.2-MILESTONE-AUDIT.md).

</details>

### 🚧 v1.3 Build-Tool Delivery Beyond Gradle — Phases 25-29 (Planned)

**Milestone Goal:** The same "one config line, no manual step" delivery experience v1.2 proved on Gradle now
also holds for sbt and Mill, and scala-cli users get an honest, documented answer instead of silence. Every
new delivery layer is a thin adapter in front of the unchanged, already-shipped `kettle-consumer` headless CLI
contract (`ConsumerMain <plainJar> <outJar> [classpathRoot...]`) — Kotlin-fidelity coverage itself is NOT
re-validated this milestone; only delivery correctness is.

**Cross-cutting rules for every v1.3 phase:**

- **Frozen-engine boundary, no exception.** `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` /
  `kettle-metadata-frontend` / `kettle-consumer`'s own `src/main` are a "do not touch" boundary for this whole
  milestone — matching v1.2 Phases 23-24's precedent (a Gradle-plugin-only delivery milestone), NOT the earlier
  Phase 20-22 pickler-boundary exceptions. Every new delivery layer only ever invokes `kettle-consumer` as an
  out-of-process CLI, exactly as the Gradle artifact transform already does.
- **Real-tool rung-3 evidence for every requirement tick.** A real sbt/Mill build (never a mocked/faked
  build-tool API) → a real Kettle-derived jar → a real `scalac` compile → real JVM execution — never
  `.compile().success` alone, and never typecheck-only. Mirrors v1.0-v1.2's founding "measured, not assumed"
  discipline, applied to two new build tools instead of Kotlin-fidelity constructs.
- **Sequential plan execution within every phase** — concurrent-build-tool-daemon hazard, generalizing v1.2's
  "never run two full Gradle builds concurrently against the same non-worktree checkout" finding to sbt's own
  lock files and Mill's own long-lived daemon.
- **Only a phase's designated closing plan ticks its requirement IDs** — measurement/spike plans carry none;
  every ROADMAP / STATE / REQUIREMENTS edit hand-verified before commit (the real, repeatedly-observed
  `gsd-tools` corruption bug tracked across every prior milestone).
- **Spike before commit.** Any sbt-major-split, cross-tool-substitution-mechanism, or classloader-isolation
  claim is settled by a real scratch-project measurement (Phase 26) before the corresponding implementation
  phase (27/28) begins — mirrors v1.2 Phase 19's foundation-blocker discipline.

- [x] **Phase 25: Shared Consumer-Support Extraction** — `kettle-consumer-support`, a new tool-agnostic module
  hoisting the jar classifier and cache-key logic out of `kettle-gradle-plugin`, so sbt/Mill don't each grow
  their own copy of a denylist that has already drifted once (v1.2 24-03) — **Requirements**: SHARE-01,
  SHARE-02, SHARE-03 — **COMPLETE 2026-09-07** (3/3 plans; `25-GATE-EVIDENCE.md`)
- [x] **Phase 26: Foundation Spikes — sbt/Mill Scope-Lock** — real scratch-project probes settle which sbt
  major(s) are in scope and whether a single GAV-identical shadow-Maven-repository substitution mechanism can
  serve multiple tools, before either implementation phase begins — **Requirements**: TSPIKE-01, TSPIKE-02 —
  **COMPLETE 2026-09-07** (5/5 plans; `26-SPIKE-VERDICT.md` — `LOCKED: v1.3 Phase 27 targets sbt 1.x`;
  shadow-Maven-repo NO-GO)
- [x] **Phase 27: sbt Delivery** — `kettle-sbt-plugin`, one `addSbtPlugin` line substitutes derived jars on
  both `Compile` and `Runtime` classpaths, isolated via a forked subprocess, cached, validated against real
  published Arrow — **Requirements**: SBT-01, SBT-02, SBT-03, SBT-04 —
  **COMPLETE 2026-09-08** (5/5 plans; `27-GATE-EVIDENCE.md`; SBT-01..04 Validated)
- [x] **Phase 28: Mill Delivery** — `kettle-mill-plugin`, one trait mixin substitutes derived jars on both
  `compileClasspath` and `runClasspath` targets, `PathRef`-cached via Mill's own task-caching model, validated
  against real published Arrow — **Requirements**: MILL-01, MILL-02, MILL-03 —
  **COMPLETE 2026-09-09** (6/6 plans; `28-GATE-EVIDENCE.md`; MILL-01..03 Validated)
- [x] **Phase 29: scala-cli — Honest Answer** — documentation states the honest, measured scala-cli answer
  (`scala-cli export --sbt|--mill` then apply the new plugin), proven to actually work end-to-end, not just
  asserted — **Requirements**: SCALACLI-01 —
  **COMPLETE 2026-09-09** (3/3 plans; `29-GATE-EVIDENCE.md`; SCALACLI-01 Validated)

### Phase 25: Shared Consumer-Support Extraction

**Goal**: Jar-classification and cache-key logic used by every future build-tool integration lives in one new,
tool-agnostic module — never copy-pasted per tool — and the existing, shipped Gradle delivery mechanism is
unaffected by the refactor.
**Depends on**: Phase 24 (v1.2 complete; this milestone's first phase)
**Requirements**: SHARE-01, SHARE-02, SHARE-03
**Success Criteria** (what must be TRUE):
  1. A new `kettle-consumer-support` module exists, containing the jar classifier (`carriesKotlinMetadata`/
     `isKotlinRuntimeJar`, hoisted out of `kettle-gradle-plugin`) and a derived-jar cache-key/path helper
     keyed on `(jarContentHash, kettleVersion, scalaVersion)`, each with its own unit test suite exercised
     against real jar fixtures, not mocks.
  2. `kettle-gradle-plugin`'s consumer-side artifact transform calls into `kettle-consumer-support` for both
     classification and cache-key logic instead of its own private, previously-duplicated implementation.
  3. `kettle-gradle-plugin`'s full existing test suite — including the v1.2 rung-3 Gradle consumer tests and
     the real-Arrow CVALID-01/02 tests — passes unmodified after the refactor: zero regression.
  4. The shared cache format `(jarContentHash, kettleVersion, scalaVersion) → derivedJarPath` is exercised by
     a real on-disk write-then-read round-trip test, independent of any specific build tool, proving it is
     genuinely reusable by sbt/scala-cli (which lack their own native content-hash cache equivalent).
**Plans**: TBD

### Phase 26: Foundation Spikes — sbt/Mill Scope-Lock

**Goal**: Before any sbt- or Mill-specific delivery code is written, the sbt major-version scope and the
feasibility of a single cross-tool substitution mechanism are settled by real, measured scratch-project probes
— not assumed from documentation, mirroring v1.2 Phase 19's foundation-blocker discipline for a new pair of
build tools.
**Depends on**: Phase 25 (spikes reuse `kettle-consumer-support`'s classifier/cache-key shape when probing
tool-classpath isolation)
**Requirements**: TSPIKE-01, TSPIKE-02
**Success Criteria** (what must be TRUE):
  1. A real, disposable sbt scratch project exists (in-repo or in testkit) exercising a candidate
     tool-classpath-isolation pattern (e.g. `extraProjects`), with its own resolved classpath inspected to
     confirm `kettle-consumer`'s own tool dependencies (ASM, `kotlin-metadata-jvm`) do NOT leak onto the host
     build's or a neighboring plugin's classpath.
  2. A written scope-lock verdict document records which sbt major(s) v1.3 targets (1.x only, 2.x only, or
     both) and why — backed by that measured probe, not documentation citations alone; sbt 1.x/2.x plugin
     mutual incompatibility is confirmed or refuted with evidence, not assumed.
  3. A real scratch probe against at least one build tool attempts the "GAV-identical shadow Maven repository"
     substitution idea, and a written go/no-go verdict is recorded; a "no" is an acceptable, valid outcome
     that simply confirms three separate task/target-override implementations are needed.
  4. The verdicts from criteria 2-3 leave Phase 27 (sbt) and Phase 28 (Mill) each independently well-scoped —
     confirmed by re-reading their requirements against the recorded verdicts before either phase starts
     planning.
**Plans**: 5 plans
- [x] 26-01-PLAN.md — Wave-0 harness: ExternalLauncher (isolated ProcessBuilder over real sbt/mill),
  SbtScratchProject / MillScratchProject writers, LocalMavenRepoFixture, spike test-task system properties —
  completed 2026-09-07 (real sbt 1.10.7 + real Mill 0.12.5 driven end to end on the first try)
- [x] 26-02-PLAN.md — sbt tool-classpath isolation (FC-1.1/1.2/1.3) + the hostile-neighbour negative
  control (FC-1.4): hidden Ivy `config("kettle-tool").hide` + a genuinely forked ConsumerMain — completed
  2026-09-07 (Pattern 1 sufficed, no extraProjects needed; hostile-neighbour PASS)
- [x] 26-03-PLAN.md — sbt major-version split (FC-1.5): the same AutoPlugin shell under sbt 1.x and 2.x,
  plus a real cross-major `addSbtPlugin` resolution attempt — completed 2026-09-07 (both legs CONFIRMED,
  neither environment-blocked; FAILED-AS-EXPECTED cross-major resolution; RECOMMENDED LOCK sbt 1.x only)
- [x] 26-04-PLAN.md — GAV-identical shadow Maven repo (FC-2.1/2.2/2.3, clean / mismatched-checksum /
  warm-cache) + the Mill-line decision and a working `runClasspath` override — completed 2026-09-07
  (NO-GO on the shadow repo: wins cold, hard-fails on mismatched checksum, invisible once warm-cached;
  Mill line for Phase 28 DECIDED = 1.0.6, runClasspath override WORKS)
- [x] 26-05-PLAN.md — closing plan: `26-SPIKE-VERDICT.md` sections 1-4 + evidence index, phase gate,
  tick TSPIKE-01/02 (the only plan that touches REQUIREMENTS.md) — completed 2026-09-07 (section 1 PASS,
  section 2 CONFIRMED with `LOCKED: v1.3 Phase 27 targets sbt 1.x`, section 3 NO-GO on the shadow repo,
  section 4 seven-row scoping table — both phases remain independently well-scoped)

### Phase 27: sbt Delivery

**Goal**: A Scala 3 sbt project gets Gradle-equivalent "one config line, no manual step" delivery: adding a
single `addSbtPlugin(...)` line automatically substitutes plain Kotlin dependencies with Kettle-derived jars on
both `Compile` and `Runtime` classpaths, isolated from the host build's own classloader, cached across builds,
and validated against a real published Kotlin library.
**Depends on**: Phase 25 (shared classifier/cache module), Phase 26 (scope-lock verdict determines which sbt
major to target and confirms the isolation pattern)
**Requirements**: SBT-01, SBT-02, SBT-03, SBT-04
**Success Criteria** (what must be TRUE):
  1. A real, from-scratch sbt project with a single `addSbtPlugin(...)` line and no other Kettle-specific
     setting resolves a plain Kotlin dependency such that BOTH the `Compile`- and `Runtime`-scoped classpaths
     contain the Kettle-derived jar in place of the original — confirmed by inspecting the actual resolved
     classpath contents, not merely a successful compile.
  2. Running the same real sbt build twice in a row (two genuine subprocess sbt invocations) shows the second
     run reuses the cached derived jar with no re-derivation — proven via a log/timestamp-based no-op check,
     not inferred from wall-clock speed alone.
  3. A hostile-neighboring-plugin negative-control test proves the host build's classpath and a neighboring
     plugin's classpath never gain `kettle-consumer`'s own tool dependencies (ASM, `kotlin-metadata-jvm`,
     `tasty-core`), and a separate test proves derivation runs via a genuine forked subprocess — never sbt's
     in-process `run`-task classloader-sandbox shortcut.
  4. Real published `io.arrow-kt:arrow-core` (zero Kettle anywhere in Arrow's own build), added to a real sbt
     project via only the new plugin, compiles and its `Either`/`Option`/extension-function usage executes
     correctly on a real JVM — the sbt-delivery analogue of v1.2's CVALID-01, scoped to delivery correctness.
**Plans**: 5 plans
- [x] 27-01-PLAN.md — module scaffold (`kettle-sbt-plugin`, sbt 1.10.7, outside the Gradle build) + a real
  `sbt publish` of the REAL module dir, measuring the plugin's-own-classpath purity (27-RESEARCH Open
  Question 1) and the injected-resolver bare-`addSbtPlugin` path (Pitfall A) — completed 2026-09-07
  (Maven-POM published as `kettle-sbt-plugin_2.12_1.0`; Open Question 1 CONFIRMED — 0 tool-leak on the
  plugin's own 86-entry classpath; Pitfall A CLOSED — bare `addSbtPlugin` resolves the hidden config)
- [x] 27-02-PLAN.md — SBT-01: `KettleClasspathOverride` (classify → cache → `Fork.java` → substitute) wired
  into BOTH `Compile` and `Runtime`, proven by a real from-scratch consumer that compiles a TASTY-only
  construct and executes on a forked JVM — completed 2026-09-07 (`SbtPluginSubstitutionTest`: derived jar
  content-identified on both scopes, original plain jar absent from both, `kotlin-stdlib` byte-identical,
  real `compile` + real forked-JVM `run` printing `KETTLE-SBT-RUN=8`; MEASURED that `managedClasspath`,
  not `dependencyClasspath`, is the override point that reaches `run`'s forked classpath)
- [x] 27-03-PLAN.md — SBT-02 cache no-op (3 runs) + SBT-03 hostile neighbour and out-of-process fork
  proof — completed 2026-09-07 (`SbtPluginCacheNoOpTest`: byte-identical mtime on the warm no-op run;
  `SbtPluginHostileNeighborTest`: hostile `asm-7.0` global plugin changes nothing, `KETTLE-FORK-PROOF`
  confirms `ConsumerMain`/`kotlin-metadata` unloadable from sbt's own JVM, plus an explicit tasty-core
  absence check)
- [x] 27-04-PLAN.md — SBT-04: real published Arrow, both scopes derived, executed on a real JVM —
  completed 2026-09-07 (`SbtPluginArrowValidationTest`: real Maven Central `arrow-core-jvm:2.2.3`, derived
  on both scopes, `KETTLE-SBT-ARROW=...` byte-identical to the v1.2 Gradle precedent)
- [x] 27-05-PLAN.md — closing plan: `27-GATE-EVIDENCE.md`, phase gate, tick SBT-01..04 (the only plan
  that touches REQUIREMENTS.md) — completed 2026-09-08

### Phase 28: Mill Delivery

**Goal**: A Scala 3 Mill module gets the same delivery bar via Mill's own idiom: mixing in one trait
automatically substitutes plain Kotlin `mvnDeps` with Kettle-derived jars on both `compileClasspath` and
`runClasspath` targets, participating correctly in Mill's own content-hash task caching, and validated against
a real published Kotlin library.
**Depends on**: Phase 25 (shared classifier/cache module), Phase 26 (isolation-pattern lessons carried forward;
sequenced after sbt per the research's architecture-shape/validation-target ordering rationale)
**Requirements**: MILL-01, MILL-02, MILL-03
**Success Criteria** (what must be TRUE):
  1. A real, from-scratch Mill module with one header-import line plus one trait mixin and no other
     Kettle-specific setting resolves a plain Kotlin `mvnDep` such that BOTH the `compileClasspath` and
     `runClasspath` targets contain the Kettle-derived jar in place of the original — confirmed by inspecting
     the actual target output, not merely a successful compile.
  2. The derivation target returns a `PathRef`-wrapped result (never a bare `os.Path`), and running the same
     real Mill build twice in a row shows the second run is a genuine cache hit with no re-derivation —
     confirmed via Mill's own task-caching output/logs, not wall-clock speed alone.
  3. Real published `io.arrow-kt:arrow-core` (zero Kettle anywhere in Arrow's own build), added to a real Mill
     module via only the new mixin trait, compiles and its `Either`/`Option`/extension-function usage executes
     correctly on a real JVM — the Mill-delivery analogue of CVALID-01, scoped to delivery correctness.
**Plans**: 6 plans
- [x] 28-01-PLAN.md — module scaffold (`kettle-mill-plugin`, self-hosted Mill 1.0.6, outside the Gradle
  build) + a real self-bootstrapped Mill publish of the REAL module dir, measuring the plugin's-own-classpath
  purity (28-RESEARCH Open Question 3) and the bare header-import + mixin path — completed 2026-09-08
  (Open Question 3 CONFIRMED — 0 tool-leak on the plugin's own compileClasspath; Open Question 2 answered:
  `publishM2Local-arg`; MILL-01 header-import + mixin path CLOSED; measured coordinate
  `dev.kettle:kettle-mill-plugin_mill1_3:0.1.0-SNAPSHOT`)
- [x] 28-02-PLAN.md — MILL-01 core mechanism: `KettleClasspathOverride`/`KettleModule`, BOTH
  `compileClasspath` and `runClasspath` wired, proven by a real from-scratch Mill consumer that compiles a
  TASTY-only construct and executes on a real JVM — completed 2026-09-08 (`MillPluginSubstitutionTest`: both
  targets content-identified derived, original absent, kotlin-stdlib byte-identical, zero tool-leak hits,
  real compile + real forked-JVM `KETTLE-MILL-RUN=8`)
- [x] 28-03-PLAN.md — MILL-01's isolation measurement: a real hostile-neighboring Mill module + a decisive
  fork-proof run against Mill's own PERSISTENT daemon across separate CLI invocations — the phase's one
  genuinely open question (26-SPIKE-VERDICT.md's Mill-isolation deferral) — completed 2026-09-08 (CLOSED:
  Mill's persistent daemon does NOT defeat Jvm.callProcess's isolation — measured architecturally identical
  to sbt's already-measured PASS. `MillPluginHostileNeighborTest`: Test A — a real, provably-resolved
  `asm-7.0` on a sibling `hostile` module across two invocations sharing one persistent daemon leaves
  `probe`'s compileClasspath/runClasspath tool-clean and substitution intact; Test B — a THIRD invocation
  against a daemon that just performed a real derivation shows `consumerMain=absent kotlinMetadata=absent
  consumerSupport=present`, decisive out-of-process-fork proof)
- [x] 28-04-PLAN.md — MILL-02: three-run cache no-op proof (cold/warm/cache-deleted) plus the per-jar
  cache-granularity decision (28-RESEARCH Open Question 4) — completed 2026-09-08 (`MillPluginCacheNoOpTest`:
  cold derives, warm run leaves the cached entry's mtime/SHA-256 byte-identical, cache-deleted control
  genuinely re-derives; MEASURED FINDING that Mill's OWN Task-level evaluator cache, not just
  DerivedJarCache, drives the warm no-op, requiring a `mill clean` step to genuinely re-test the negative
  control; Open Question 4 CLOSED — Rung 1 fired, monolithic Task shape retained, recorded in-source)
- [x] 28-05-PLAN.md — MILL-03: real published Arrow, both targets derived, executed on a real JVM —
  completed 2026-09-09 (`MillPluginArrowValidationTest`: real Maven Central `arrow-core-jvm:2.2.3` resolved
  on the first attempt, zero Kettle in Arrow's own build, both targets content-identified derived, original
  absent, kotlin-stdlib byte-identical, zero `Kettle: skipped` lines, real compile of Arrow's exhaustive
  matching/variance/`swap()` + real forked-JVM `KETTLE-MILL-ARROW=...` byte-identical to the v1.2 Gradle /
  SBT-04 precedent; all three of Phase 28's requirement bars now have real measured evidence on disk)
- [x] 28-06-PLAN.md — closing plan: `28-GATE-EVIDENCE.md`, phase gate, verify the frozen EIGHT-path boundary,
  tick MILL-01..03 (the only plan that touches REQUIREMENTS.md) — completed 2026-09-09 (frozen boundary
  byte-unchanged against anchor `f8ab52b`; spike suite `BUILD SUCCESSFUL in 36m 6s`, full suite `BUILD
  SUCCESSFUL in 39m 15s`, 26 classes / 57 tests / 0 failures; MILL-01/02/03 Validated)

### Phase 29: scala-cli — Honest Answer

**Goal**: A scala-cli user who reaches for Kettle gets a correct, documented, and PROVEN-to-work answer
instead of silence or a false promise of automatic integration — matching TSPIKE research's finding that
scala-cli exposes no post-resolution extension point of any kind.
**Depends on**: Phase 26 (TSPIKE research already established scala-cli's architectural limit), Phase 27,
Phase 28 (the documented redirect targets must actually exist and work)
**Requirements**: SCALACLI-01
**Success Criteria** (what must be TRUE):
  1. Kettle's documentation contains a scala-cli section stating plainly that no automatic in-process
     integration exists, with the architectural reason given (no post-resolution extension point), matching
     TSPIKE-01/02's measured finding rather than an unverified assumption.
  2. The documentation gives the concrete, copy-pasteable redirect: run `scala-cli export --sbt` or
     `--mill`, then apply the corresponding new Kettle plugin (Phase 27 or 28) to the exported project.
  3. A real scala-cli project with a plain Kotlin dependency is exported via `scala-cli export --sbt` (or
     `--mill`), and the resulting exported project — with the new Kettle plugin applied — actually compiles
     and executes against a real JVM, proving the documented path is real, not merely theoretical.
**Plans**: 3 plans
- [x] 29-01-PLAN.md — Wave-0 harness (`ExternalLauncher.runScalaCli`, `kettle.scalaCliLauncher` +
  Phase 29 evidence dir) + `ScalaCliExportSbtTest`: real `scala-cli export --sbt`, a genuinely-failing
  negative control, then a real forked-JVM `KETTLE-SCALACLI-RUN=8` — completed 2026-09-09
- [x] 29-02-PLAN.md — `ScalaCliExportMillTest` (real `scala-cli export --mill`, exported project's own
  self-bootstrapped Mill 1.0.6, `KETTLE-SCALACLI-MILL-RUN=8`) + the `docs/USAGE.md` honest-answer rewrite
  and the `docs/FEATURE_PARITY.md` consistency pass — completed 2026-09-09
- [x] 29-03-PLAN.md — closing plan: `29-GATE-EVIDENCE.md`, phase gate, frozen NINE-path boundary, tick
  SCALACLI-01 (the only plan that touches REQUIREMENTS.md) — completed 2026-09-09

## Progress

**Execution order:** Phases execute in numeric order: 1 → 2 → ... → 10 (v1.0, complete); 11 → 12 → ... → 18
(v1.1, complete); 19 → 20 → 21 → 22 → 23 → 24 (v1.2, complete); 25 → 26 → 27 → 28 → 29 (v1.3, planned).

| Phase                                             | Milestone | Plans Complete | Status      | Completed  |
|---------------------------------------------------|-----------|----------------|-------------|------------|
| 1. Foundation & Test Harness                      | v1.0      | 5/5            | Complete    | 2026-08-01 |
| 2. TASTY Emitter Core                             | v1.0      | 5/5            | Complete    | 2026-08-02 |
| 3. Kotlin IR Extraction & Core Type Mapping       | v1.0      | 10/10          | Complete    | 2026-08-15 |
| 4. Data Classes & Enums                           | v1.0      | 13/13          | Complete    | 2026-08-24 |
| 5. Sealed Hierarchies                             | v1.0      | 6/6            | Complete    | 2026-08-25 |
| 6. Extension Functions & Objects                  | v1.0      | 6/6            | Complete    | 2026-08-26 |
| 7. Method-Body IR Translation                     | v1.0      | 2/2            | Complete    | 2026-08-27 |
| 8. Arrow Real-World Validation                    | v1.0      | 11/11          | Complete    | 2026-08-28 |
| 9. Configurable Scala & Kotlin Versions           | v1.0      | 4/4            | Complete    | 2026-08-28 |
| 10. Context Receivers & Mirror Support            | v1.0      | 6/6            | Complete    | 2026-08-28 |
| 11. Retroactive Formalization & Row 27 Spike      | v1.1      | 3/3            | Complete    | 2026-08-30 |
| 12. Type Aliases & Interface Delegation           | v1.1      | 3/3            | Complete    | 2026-09-02 |
| 13. Inner Classes                                 | v1.1      | 3/3            | Complete    | 2026-09-03 |
| 14. Default Argument Values (Full)                | v1.1      | 5/5            | Complete    | 2026-09-03 |
| 15. Complex Type-Parameter Bounds                 | v1.1      | 3/3            | Complete*   | 2026-09-03 |
| 16. Generic-Constructor Type Inference & F-Bounds | v1.1      | 4/4            | Complete*   | 2026-09-03 |
| 17. Value Classes & Unsigned Primitives           | v1.1      | 4/4            | Complete    | 2026-09-04 |
| 18. Milestone Validation                          | v1.1      | 4/4            | Complete    | 2026-09-04 |
| 19. Consumer-Side Feasibility Spike               | v1.2      | 4/4            | Complete    | 2026-09-04 |
| 20. Core v1.0 Surface Parity from a Plain Jar     | v1.2      | 7/7            | Complete    | 2026-09-05 |
| 21. Data / Enum / Sealed + Derived-Jar Assembly   | v1.2      | 6/6            | Complete    | 2026-09-05 |
| 22. Extensions / Context Params / Skew Policy     | v1.2      | 7/7            | Complete    | 2026-09-05 |
| 23. Gradle Artifact-Transform Delivery + Caching  | v1.2      | 5/5            | Complete    | 2026-09-06 |
| 24. Arrow Plain-Jar Validation + v1.1 Reach       | v1.2      | 7/7            | Complete    | 2026-09-06 |
| 25. Shared Consumer-Support Extraction            | v1.3      | 3/3            | Complete    | 2026-09-07 |
| 26. Foundation Spikes — sbt/Mill Scope-Lock       | v1.3      | 5/5            | Complete    | 2026-09-07 |
| 27. sbt Delivery                                  | v1.3      | 5/5            | Complete    | 2026-09-08 |
| 28. Mill Delivery                                 | v1.3      | 6/6            | Complete    | 2026-09-09 |
| 29. scala-cli — Honest Answer                     | v1.3      | 3/3            | Complete    | 2026-09-09 |

**v1.0: 10/10 phases, 68/68 plans, 100% complete.**
**v1.1: 8/8 phases, 29 plans complete — MILESTONE COMPLETE.** (*Phase 15 closed with BOUNDS-01 deferred to v2 —
emission shipped; Phase 16 closed with GENINFER-02 shipped and BOUNDS-02 deferred to v2 in full — both
class-level and method-level f-bounds refused; Phase 17 closed FULL SHIP — VALCLASS-01/02 shipped, value-class
deep-cut deferred to v2 with located diagnostics; Phase 18 ran the milestone's single both-legs gate
(3.3.8 + 3.8.4, zero 3.3.8-only regressions found) and discharged every "fast-leg-provisional" tick from
Phases 14-17 — DEFARG-01/02/03, GENINFER-02, VALCLASS-01/02 all confirmed on both matrix legs, VALID-01
ticked. v1.1 "Extended Kotlin Fidelity" SHIPPED 2026-09-04: 22/22 tickable requirements Validated, BOUNDS-01/02
deferred to v2.)
**v1.2: 6/6 phases, 36 plans complete — SHIPPED 2026-09-06 (started 2026-09-04).** "Consumer-Side TASTY
Generation" — 22/22 requirements Validated, 0 Pending. Phase 24's closing gate (`24-GATE-EVIDENCE.md`): full
downstream gate + 5-class differential-equivalence suite green both legs (1492 tests / 0 / 0), real published
`io.arrow-kt:arrow-core:2.2.3` (zero Kettle in its own build) compiles `-Werror` + executes both legs
(`-Ycheck:all` both legs, CVALID-01), a real two-kotlinc-major version-skew slice (1.9.25 vs 2.4.0) consumed
correctly both legs (`-Ycheck:all` both legs, CVALID-02), the v1.1 fidelity surface layered on additively
("refuse more, ship less" for CPARITY-06 — full detail in `24-REACH-LEDGER.md`), zero pickler-boundary
exception at Phases 23 and 24. Milestone audit PASSED 2026-09-06 (`.planning/milestones/v1.2-MILESTONE-AUDIT.md`):
zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring. Archived to
`.planning/milestones/v1.2-ROADMAP.md` / `v1.2-REQUIREMENTS.md`; git-tagged `v1.2`. Full per-phase detail in
the archived roadmap and each phase's `*-GATE-EVIDENCE.md`.
**v1.3: 5/5 phases, 22 plans complete — 13/13 requirements Validated (started 2026-09-07).** "Build-Tool Delivery Beyond
Gradle" — 13/13 requirements mapped across Phases 25-29 (SHARE-01/02/03 → 25; TSPIKE-01/02 → 26;
SBT-01/02/03/04 → 27; MILL-01/02/03 → 28; SCALACLI-01 → 29), zero orphaned requirements. Phase 25
(Shared Consumer-Support Extraction) CLOSED 2026-09-07: new `kettle-consumer-support` module
(`KotlinJarClassifier` verbatim hoist + Gradle-free `DerivedJarCache`), `KettleDerivedJarTransform`
delegates with zero duplicate left behind, full `:kettle-gradle-plugin` suite green unmodified (30 tests,
0/0 — SHARE-03 zero regression), frozen five-module `src/main` boundary byte-unchanged
(`25-GATE-EVIDENCE.md`). SHARE-01/02/03 Validated. Phase 26 (Foundation Spikes — sbt/Mill Scope-Lock) CLOSED
2026-09-07: real scratch-project probes `LOCKED: v1.3 Phase 27 targets sbt 1.x` (sbt 1.x/2.x plugin mutual
incompatibility CONFIRMED, both legs measured live) and returned a NO-GO on the GAV-identical shadow-Maven-repo
idea (coursier's per-coordinate stickiness once warm-cached, plus a checksum hard-fail on any mismatch — Phases
27/28 each implement their own classpath-task/target override), with the Mill line for Phase 28 DECIDED = 1.0.6
(`26-SPIKE-VERDICT.md`). TSPIKE-01/02 Validated. Phase 27 (sbt Delivery) CLOSED 2026-09-08: 27-01 (2026-09-07)
created the real `kettle-sbt-plugin/` sbt-native module (sbt 1.10.7, outside `settings.gradle.kts`, hidden
`config("kettle-tool").hide` + injected resolver, no substitution logic yet), published it for real as a
Maven-POM `kettle-sbt-plugin_2.12_1.0`, and MEASURED both of 27-RESEARCH's open items: Open Question 1
CONFIRMED (the plugin's own 86-entry `Compile / dependencyClasspath` carries `kettle-consumer-support` and
ZERO `kettle-consumer`/ASM/`kotlin-metadata-jvm`/engine-module entries) and Pitfall A CLOSED (a from-scratch
consumer with no Kettle line in its own `build.sbt` resolves the hidden `kettle-tool` config via the plugin's
injected resolver). `SbtPluginFixture` (publish-the-real-module + scratch-consumer harness) is now the base
for 27-02..05. No requirement IDs ticked (27-01 carries `requirements: []`). 27-02 (2026-09-07, SBT-01)
wrote the phase's core new mechanism: `KettleClasspathOverride.substitute` (classify via `KotlinJarClassifier`
→ cache via `DerivedJarCache` → derive via a real `sbt.Fork.java` subprocess → substitute) wired into BOTH
`Compile` and `Runtime` in `KettlePlugin.scala`. MEASURED: the primary non-cyclic override form
(`dependencyClasspath`) loaded with no cyclic-reference error and fed `compile`, but a real `sbt run`
proved sbt's forked-run classpath is built from a DIFFERENT task pair (`fullClasspathAsJars` /
`dependencyClasspathAsJars`) that bypasses `dependencyClasspath` — fixed, still non-cyclically, by
overriding `managedClasspath` instead. `SbtPluginSubstitutionTest`: a bare `addSbtPlugin` consumer gets the
derived `.tasty`-carrying jar (content-identified) on BOTH scoped classpaths, the original plain jar absent
from both, `kotlin-stdlib` byte-identical, a real TASTY-only `compile`, and a real forked-JVM `run` printing
`KETTLE-SBT-RUN=8`. Full spike suite 16/16 green. No requirement IDs ticked (27-02 carries
`requirements: []`; SBT-01..04 tick in 27-05). 27-03 (2026-09-07, SBT-02/SBT-03) proved a three-run cache
no-op (byte-identical mtime cold→warm, fresh mtime + identical SHA256 on cache-deleted re-derive) and a
hostile-neighbouring-plugin negative control plus a `KETTLE-FORK-PROOF` `Class.forName`-based proof that
derivation runs out-of-process. 27-04 (2026-09-07, SBT-04) derived real published `arrow-core-jvm:2.2.3`
from Maven Central on both scopes and executed it on a real forked JVM, output byte-identical to the v1.2
Gradle precedent. 27-05 (2026-09-08, closing) wrote `27-GATE-EVIDENCE.md`, ran the phase gate STRICTLY
SEQUENTIALLY (diagnosed and resolved two purely-environmental findings along the way — a genuinely-hung
subprocess in an unrelated Phase 26 negative-control test, traced to host memory exhaustion from 14
orphaned `sbt-launch.jar` processes accumulated across the day, and one `@TempDir`-cleanup flake with zero
assertion failure, both fully resolved and re-verified green; see `27-GATE-EVIDENCE.md` §5 for the full
diagnosis), confirmed the frozen seven-path boundary byte-unchanged against anchor `bb20f36`, and ticked
SBT-01/02/03/04 Validated. Phase 28 (Mill Delivery) CLOSED 2026-09-09: 28-01 (2026-09-08) created the real
`kettle-mill-plugin/` self-hosted Mill 1.0.6 module (outside `settings.gradle.kts`), published it via a real
`publishM2Local-arg` run (measured coordinate `dev.kettle:kettle-mill-plugin_mill1_3:0.1.0-SNAPSHOT`), and
CONFIRMED 28-RESEARCH Open Question 3 (zero tool-leak on the plugin's own compileClasspath) plus the bare
header-import + mixin path CLOSED. 28-02 (2026-09-08, MILL-01 core) wrote `KettleClasspathOverride.substitute`
(classify via `KotlinJarClassifier` → cache via `DerivedJarCache` → derive via a real `Jvm.callProcess`
subprocess → substitute) wired into BOTH `compileClasspath` and `runClasspath` from the start;
`MillPluginSubstitutionTest` proved both-target content-identified derivation, original absent, kotlin-stdlib
byte-identical, and a real forked-JVM run printing `KETTLE-MILL-RUN=8`. 28-03 (2026-09-08) closed the phase's
one genuinely open architectural question — the Mill-isolation deferral `26-SPIKE-VERDICT.md` §1 explicitly
left for this phase: does Mill's own PERSISTENT daemon (unlike sbt's per-invocation model) change the
isolation picture? MEASURED: it does not. A real hostile-neighboring sibling module across two invocations
sharing one daemon left the `KettleModule`-mixed consumer tool-clean, and a decisive `KETTLE-MILL-FORK-PROOF`
line from a THIRD invocation against a daemon that had just performed a real derivation confirmed
`ConsumerMain`/`kotlin-metadata-jvm` remain unloadable from the daemon's own classloader — architecturally
identical to sbt's already-measured PASS, not a weaker guarantee. 28-04 (2026-09-08, MILL-02) proved a
three-run cache no-op (cold derives, warm run byte-identical mtime/SHA-256, cache-deleted-plus-`mill clean`
control genuinely re-derives) and closed 28-RESEARCH Pitfall 6 with a measured finding that Mill's OWN
Task-level evaluator cache, not just `DerivedJarCache`, drives the warm no-op; Open Question 4 (per-jar cache
granularity) CLOSED with the monolithic Task shape retained. 28-05 (2026-09-09, MILL-03) derived real
published `arrow-core-jvm:2.2.3` from Maven Central on both targets (zero Kettle in Arrow's own build,
resolved on the first attempt) and executed it on a real forked JVM, output byte-identical to the v1.2 Gradle
and Phase 27 sbt precedents; zero `Kettle: skipped` lines. 28-06 (2026-09-09, closing) wrote
`28-GATE-EVIDENCE.md`, ran the phase gate STRICTLY SEQUENTIALLY (spike suite `BUILD SUCCESSFUL in 36m 6s`,
full suite `BUILD SUCCESSFUL in 39m 15s`, 26 classes / 57 tests / 0 failures — both green on the first
attempt, no hang or environmental blocker this time beyond one routine idle-orphaned-sbt-2.x-process cleanup),
confirmed the frozen EIGHT-path boundary (seven-plus-one, `kettle-sbt-plugin/src/main` now joining the frozen
set) byte-unchanged against anchor `f8ab52b`, and ticked MILL-01/02/03 Validated. (Disclosed correction: this
close's own plan text assumed a 5-plan phase and cites "18 plans complete" in its literal acceptance check —
Phase 28 actually ran 6 plans, 28-01 through 28-06, confirmed by `ls .planning/phases/28-mill-delivery/*-PLAN.md`;
the true cumulative v1.3 total is 3+5+5+6 = 19 plans, used above instead of the plan's own miscounted 18,
mirroring this project's established disclosed-correction precedent for anchor/wording authoring bugs.)
Phase 29 (scala-cli — Honest Answer) CLOSED 2026-09-09: 29-01 (2026-09-09) built
`ExternalLauncher.runScalaCli` (real scala-cli subprocess for `export` only, `--power` required since the
isolated per-run `SCALA_CLI_HOME` does not inherit the machine's global power config) and
`ScalaCliExportSbtTest` — a real `scala-cli export --sbt` of a project carrying the plain
`kettle-dataenum-fixture` jar, retrofitted with `kettle-sbt-plugin` (three measured edits: exported
`sbt.version=2.0.1` patched to `1.10.7`, a hand-created `project/plugins.sbt`, `Compile / run / fork := true`
appended), compiled a TASTY-only construct and printed `KETTLE-SCALACLI-RUN=8` from a real forked JVM, backed
by a negative control that genuinely fails to compile without the plugin. 29-02 (2026-09-09) proved the Mill
leg — `ScalaCliExportMillTest`: real `scala-cli export --mill` (exported `.mill-version=1.1.7` patched to
`1.0.6-jvm`, the exported broken `coursier.maven.MavenRepository(...)` `repositories` idiom rewritten to the
working function-call form, an explicit `mainClass` added), compiled and executed on the exported project's
OWN self-bootstrapped Mill 1.0.6, printing `KETTLE-SCALACLI-MILL-RUN=8` — then rewrote `docs/USAGE.md`'s
scala-cli section to state the honest answer with its architectural reason (no post-resolution extension
point) and both copy-pasteable redirects, citing the two real test classes, removing the prior "not a
validated recipe" caveat entirely; `docs/FEATURE_PARITY.md`'s delivery table brought into agreement (scala-cli
row → Shipped, validated). 29-03 (2026-09-09, closing) wrote `29-GATE-EVIDENCE.md` (three `## Verdict: PASS`
sections quoting the committed evidence verbatim), derived the frozen-boundary anchor `32e14d0` via `git log`
filtered on the whole phase directory (sanity-checked: its ancestor is Phase 28's own close commit `0463b15`),
confirmed the frozen NINE-path boundary (the prior eight plus `kettle-mill-plugin/src/main`, newly frozen
since it predates Phase 29) byte-unchanged, ran the phase gate STRICTLY SEQUENTIALLY (an initial non-`--rerun`
spike-set command returned a cached `UP-TO-DATE` no-op — fixed by appending `--rerun`, the same flag the
plan's own second command already mandated — spike set `BUILD SUCCESSFUL in 35m 15s` / 18 classes / 29 tests,
full suite `BUILD SUCCESSFUL in 40m 41s` / 28 classes / 59 tests / 0 failures / 0 errors, both green with no
hang), and ticked **SCALACLI-01 Validated** — the ONLY requirement ID Phase 29 ticks. This makes v1.3's
requirement coverage **13/13 Validated, 0 Pending** — recorded here; declaring or shipping the v1.3 milestone
(audit, archive, git tag) is the ship-milestone workflow's job, not this phase's.
