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
than forced. **v1.2** added a third TASTY-generation path: a consumer points Kettle at an already-published, *plain*
Kotlin jar (`.class` + `kotlin-metadata-jvm`, no cooperation from the library author) and gets
Kettle-quality TASTY out — a new `@Metadata`+bytecode extraction front-end feeding the unchanged
`kettle-mapper` / `kettle-tasty-emitter` cores, a derived-jar emitter (the dependency's `.class` files patched
with a `TASTY` attribute + the generated `.tasty` + runtime-backing classes), and a Gradle artifact-transform
delivery step — gated by a measurement-first feasibility spike and validated against Arrow consumed as its own
published jars. **v1.3** extends delivery beyond Gradle: the already build-tool-agnostic `kettle-consumer`
headless CLI (unchanged from v1.2) gets a shared, tool-agnostic classifier/cache-key module, then new sbt and
Mill plugins that hook each tool's own classpath-producing step the way the Gradle artifact transform did, plus
an honest, documented answer for scala-cli (which exposes no post-resolution extension point at all) — gated by
the same measurement-first spike discipline v1.2's Phase 19 established, this time for two new build tools
instead of one. **v1.4** turns inward: five real Kettle engine gaps found while building `examples/
consumer-showcase/` against real, unmodified Kotlin libraries (http4k, kotlinx-datetime, OkHttp) during v1.3 —
a `data object` derivation crash, an unreplicated JVM multi-file-class merge, a `ByteArray` reference that
poisons overload resolution for its whole method name, wrongly-abstract TASTY flags, and a genuinely corrupted
derived classfile — get root-caused and fixed, deliberately lifting the `kettle-model`/`kettle-mapper`/
`kettle-tasty-emitter`/`kettle-metadata-frontend` frozen-engine boundary for the first time since v1.2 Phase 22;
a separately-discovered sixth family (the "A1" TASTY tag-confusion bug) is fixed too, and the milestone closes
by bringing the Scala 3 test matrix current with the newly-released Scala 3.9.0 LTS. **v1.5** turns to the five
real gaps navigated around (not fixed) in `examples/consumer-showcase` during v1.4, plus two closely-related,
already-diagnosed items from the same generics/erasure and robustness surface — a per-unit `try/catch`
robustness fix, http4k's typed `Lens` API's `owner = null` emission bug plus a bounded-method-type-parameter
erasure mismatch, two companion-surface backing gaps (`Status`/`Response`), an unexposed Kotlin
`$default`/`OverloadMarker` default-parameter bridge, and a `kotlin.Array<T>` generic-vararg gap — then removes
every workaround from `examples/consumer-showcase` so its code is genuinely Kotlin-idiomatic end-to-end. **v1.7** closed
the one remaining silent, unsound gap both front-ends shared: neither ever read `isSuspend`, so a Kotlin `suspend fun`
derived as if it were an ordinary function instead of matching its real, CPS-transformed JVM ABI (`Continuation[T]`
appended as a trailing context parameter, return type `T | COROUTINE_SUSPENDED`) — plus a new `kettle-runtime` bridge
module so Scala code can actually invoke the derived facade. Scoped to "Level 1": any plain `suspend fun` mapped
mechanically to its compiled ABI, with full `kotlinx-coroutines` primitives (`CoroutineScope`, `launch`/`async`, `Flow`,
structured concurrency) explicitly deferred to v2.

## Milestones

- ✅ **v1.0 Kotlin-to-Scala 3 TASTY Bridge** — Phases 1-10 (shipped 2026-08-28) — see
  [`.planning/milestones/v1.0-ROADMAP.md`](milestones/v1.0-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- ✅ **v1.1 Extended Kotlin Fidelity** — Phases 11-18 (SHIPPED 2026-09-04)
- ✅ **v1.2 Consumer-Side TASTY Generation** — Phases 19-24 (SHIPPED 2026-09-06)
- ✅ **v1.3 Build-Tool Delivery Beyond Gradle** — Phases 25-29 (SHIPPED 2026-09-09)
- ✅ **v1.4 Engine Hardening** — Phases 30-35 + 34.1 (SHIPPED 2026-09-12)
- ✅ **v1.5 Engine Gap Closure** — Phases 36-41 + 40.1 inserted (SHIPPED 2026-09-17)
- ✅ **v1.6 Docs & Test Speed** — Phases 42-48 (SHIPPED 2026-09-23)
- ✅ **v1.7 Suspend Function Support** — Phases 49-55 (SHIPPED 2026-09-25)
- ✅ **v2.0 Deferred-to-v2 Closure** — Phases 56-69 (SHIPPED 2026-10-01) — see
  [`.planning/milestones/v2.0-ROADMAP.md`](milestones/v2.0-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.1 Kotlin Multiplatform `expect`/`actual` (JVM-actual-only)** — Phases 70-73 (SHIPPED 2026-10-08) —
  see [`.planning/milestones/v2.1-ROADMAP.md`](milestones/v2.1-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- 🚧 **v2.2 Kotlin Version Matrix** — Phases 74-77 (IN PROGRESS, started 2026-10-08)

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
- [x] Phase 16: Generic-Constructor Type Inference & F-Bounds (4/4 plans) — completed 2026-09-03 (BOUNDS-02 deferred to
  v2)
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
- [x] Phase 24: Arrow Plain-Jar Validation + v1.1 Fidelity Reach (7/7 plans) — completed 2026-09-06 (CVALID-01/02 +
  CPARITY-06 closed here — the milestone's falsifiable acceptance bar)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.2-ROADMAP.md`](milestones/v1.2-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.2-MILESTONE-AUDIT.md`](milestones/v1.2-MILESTONE-AUDIT.md).

</details>

<details>
<summary>✅ v1.3 Build-Tool Delivery Beyond Gradle (Phases 25-29) — SHIPPED 2026-09-09</summary>

- [x] Phase 25: Shared Consumer-Support Extraction (3/3 plans) — completed 2026-09-07
- [x] Phase 26: Foundation Spikes — sbt/Mill Scope-Lock (5/5 plans) — completed 2026-09-07
- [x] Phase 27: sbt Delivery (5/5 plans) — completed 2026-09-08
- [x] Phase 28: Mill Delivery (6/6 plans) — completed 2026-09-09
- [x] Phase 29: scala-cli — Honest Answer (3/3 plans) — completed 2026-09-09

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.3-ROADMAP.md`](milestones/v1.3-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.3-MILESTONE-AUDIT.md`](milestones/v1.3-MILESTONE-AUDIT.md).

</details>

<details>
<summary>✅ v1.4 Engine Hardening (Phases 30-35 + 34.1) — SHIPPED 2026-09-12</summary>

- [x] Phase 30: Corrupted Classfile — Root-Cause & Fix (4/4 plans) — completed 2026-09-09
- [x] Phase 31: Data Object Derivation (6/6 plans) — completed 2026-09-09
- [x] Phase 32: RequestBody Fidelity — ByteArray & Abstract (6/6 plans) — completed 2026-09-10
- [x] Phase 33: Multi-File-Class Facade Merging (6/6 plans) — completed 2026-09-10
- [x] Phase 34: Milestone Acceptance — Real-Library Showcase (5/5 plans) — completed 2026-09-11
- [x] Phase 34.1: A1 Tag-Confusion Family Fix (INSERTED) (8/8 plans) — completed 2026-09-12
- [x] Phase 35: Scala 3.9 LTS Matrix Bump (6/6 plans) — completed 2026-09-12

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.4-ROADMAP.md`](milestones/v1.4-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.4-MILESTONE-AUDIT.md`](milestones/v1.4-MILESTONE-AUDIT.md).

</details>

<details>
<summary>✅ v1.5 Engine Gap Closure (Phases 36-41 + 40.1 inserted) — SHIPPED 2026-09-17</summary>

- [x] Phase 36: Per-Unit Derivation Robustness (2/2 plans) — completed 2026-09-12
- [x] Phase 37: Lens & F-Bound Erasure Fixes (7/7 plans) — completed 2026-09-13
- [x] Phase 38: Companion-Surface Backing (6/6 plans) — completed 2026-09-14
- [x] Phase 39: Default-Parameter Bridge Exposure (4/4 plans) — completed 2026-09-16
- [x] Phase 40: Generic-Array Vararg Support (11/11 plans) — completed 2026-09-16
- [x] Phase 40.1: Query$ Facade Supertype Fix (INSERTED) (4/4 plans) — completed 2026-09-16
- [x] Phase 41: Milestone Acceptance — Consumer-Showcase Rewrite (5/5 plans) — completed 2026-09-17 (SC1-3 PASS / SC4-5
  PARTIAL, EXAMPLE-02 left honestly Pending — the milestone's own falsifiable
  acceptance bar, measured not forced)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.5-ROADMAP.md`](milestones/v1.5-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.5-MILESTONE-AUDIT.md`](milestones/v1.5-MILESTONE-AUDIT.md) (status: tech_debt, no
critical blockers — two new, unassigned engine findings surfaced for the next milestone's scoping).

</details>

<details>
<summary>✅ v1.6 Docs & Test Speed (Phases 42-48) — SHIPPED 2026-09-23</summary>

- [x] Phase 42: Core Docs Refresh (ARCHITECTURE/USAGE/MODULES) (4/4 plans) — completed 2026-09-17,
  DOCS-01/02/03 Validated
- [x] Phase 43: Feature Parity Tables (Grounded Audit) (4/4 plans) — completed 2026-09-18, DOCS-04/05
  Validated
- [x] Phase 44: Blanket Gate Consolidation & Worktree Parallelism (3/3 plans) — completed 2026-09-17,
  SPEED-01/02 Validated
- [x] Phase 45: Test Execution Speedups (Flake Fix, JUnit5 Parallel, Config Cache) (4/4 plans) — completed
  2026-09-22, SPEED-03 Validated — SPEED-04/05 left honestly Pending, closed by Phases 47/48
- [x] Phase 46: dotc Context-Reuse Canary Spike (High-Risk, Canary-Gated) (3/3 plans) — completed
  2026-09-22, SPEED-06 Validated (spike verdict **NO-GO**, mechanism not applied repo-wide)
- [x] Phase 47: JUnit5 Parallel Wall-Clock Gap Closure (SPEED-04) (3/3 plans) — completed 2026-09-22,
  SPEED-04 Validated (real, honestly-scoped win found conditional on JVM architecture, zero repo diff)
- [x] Phase 48: Configuration-Cache Full-Gate Fix (SPEED-05) (4/4 plans) — completed 2026-09-23, SPEED-05
  Validated (`kettleConsumerTool` deleted and replaced with test-execution-time resolution; persistent
  configuration-cache opt-in re-earned and proven both-legs)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.6-ROADMAP.md`](milestones/v1.6-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.6-MILESTONE-AUDIT.md`](milestones/v1.6-MILESTONE-AUDIT.md) (status: passed, 11/11
requirements Validated — the tech-debt-driven SPEED-04/05 gap the first audit found honestly Pending was
closed by Phases 47/48 before this milestone shipped).

</details>

<details>
<summary>✅ v1.7 Suspend Function Support (Phases 49-55) — SHIPPED 2026-09-25</summary>

- [x] Phase 49: Ground-Truth Spike & Suspend Detection (3/3 plans) — completed 2026-09-23,
  SUSPEND-01 Validated
- [x] Phase 50: kettle-runtime — Real Type Bindings & Future Adapter (4/4 plans) — completed 2026-09-24,
  SUSPEND-06/07 Validated
- [x] Phase 51: Suspend ABI Construction — Base Mapping (4/4 plans) — completed 2026-09-24,
  SUSPEND-02 Validated
- [x] Phase 52: Suspend Extension Functions (2/2 plans) — completed 2026-09-24, SUSPEND-03 Validated
- [x] Phase 53: Suspend Class/Interface Members (3/3 plans) — completed 2026-09-24, SUSPEND-04 Validated (scope widened
  during discuss-phase to include interface default methods and open/override dispatch)
- [x] Phase 54: Overloaded Suspend/Non-Suspend Pairs (3/3 plans) — completed 2026-09-24,
  SUSPEND-05 Validated
- [x] Phase 55: Milestone Acceptance — Real End-to-End Proof (2/2 plans) — completed 2026-09-25,
  SUSPEND-08 Validated

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.7-ROADMAP.md`](milestones/v1.7-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.7-MILESTONE-AUDIT.md`](milestones/v1.7-MILESTONE-AUDIT.md) (status: tech_debt, no
critical blockers — 8/8 requirements Validated; tech debt carried forward: a disclosed out-of-scope
`kettle-runtime` Unit-boxing gap, a confirmed-harmless `JvmErasure.overloadKey` latent trap, and an
out-of-pipeline network-outage-class gate finding on the LTS leg).

</details>

<details>
<summary>✅ v2.0 Deferred-to-v2 Closure (Phases 56-69, with 62.1/62.2 inserted) — SHIPPED 2026-10-01</summary>

- [x] Phase 56: Tech-Debt Paydown (kettle-runtime + JvmErasure) (2/2 plans) — completed 2026-09-28,
  RUNTIME-01/ERASURE-01 Validated
- [x] Phase 57: Ergonomics Ground-Truth Spikes & Verdicts (4/4 plans) — completed 2026-09-28, METALS-01/
  DELIVER-02/SCALACLI-02 Validated
- [x] Phase 58: Contained Mapper & Consumer-Path Fixes (7/7 plans) — completed 2026-09-28, DEFARG-04/
  EXTRACT-07/FIDELITY-15/DOCTOR-01 Validated
- [x] Phase 59: Bounds & Intersection-Type Erasure Fix (5/5 plans) — completed 2026-09-28, BOUNDS-01
  Validated
- [x] Phase 60: F-Bounded Class-Level Type Parameter Pickler Fix (4/4 plans) — completed 2026-09-29,
  BOUNDS-02 class-level half closed (method-level half stays Pending, an open scope decision)
- [x] Phase 61: Inner-Class-of-Generic-Outer & Value-Class-in-Generic-Position (7/7 plans) — completed
  2026-09-29, INNER-02/VALCLASS-06/VALCLASS-08 Validated
- [x] Phase 62: Value-Class Deep-Cut (7/7 plans) — completed 2026-09-29, VALCLASS-03/04 Validated
- [x] Phase 62.1: Value-Class Operator/Member Bridging (INSERTED) (4/4 plans) — completed 2026-09-30,
  VALCLASS-07 Validated
- [x] Phase 62.2: kotlin.Result Suspend Continuation (INSERTED) (4/4 plans) — completed 2026-10-01,
  VALCLASS-05 Validated
- [x] Phase 63: Unsigned Arithmetic Semantics (2/2 plans) — completed 2026-10-01, UNSIGNED-01 Validated
- [x] Phase 64: Coroutines Ground-Truth Spike (1/1 plan) — completed 2026-09-29, GO verdict recorded
- [x] Phase 65: kettle-coroutines-runtime Module & Real Type Bindings (4/4 plans) — completed 2026-09-30,
  COROUTINES-02 engineering complete, gate Pending (environmental: Maven Central 429)
- [x] Phase 66: launch/async Reverse Bridge (3/3 plans) — completed 2026-09-30, COROUTINES-03 engineering
  complete, gate Pending (environmental)
- [x] Phase 67: Flow/FlowCollector Support (3/3 plans) — completed 2026-10-01, COROUTINES-04 engineering
  complete, gate Pending (environmental)
- [x] Phase 68: Structured Concurrency & Cancellation (2/2 plans) — completed 2026-10-01, COROUTINES-05
  Validated, blanket gate PASSED clean on the first attempt
- [x] Phase 69: Coroutines Milestone Acceptance (2/2 plans) — completed 2026-10-01, COROUTINES-06 Validated
  (closed the PHASE only, not the milestone — see milestone audit)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.0-ROADMAP.md`](milestones/v2.0-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.0-MILESTONE-AUDIT.md`](milestones/v2.0-MILESTONE-AUDIT.md) (status: gaps_found,
20/24 requirements Validated — `COROUTINES-02/03/04` engineering-complete but gate-Pending on an external
Maven Central rate-limit condition, `BOUNDS-02` method-level half a pre-existing open scope decision; neither
is a new engineering gap, so the milestone completed with both recorded as known gaps rather than forcing a
tick or a gap-closure phase).

</details>

<details>
<summary>✅ v2.1 Kotlin Multiplatform `expect`/`actual` (JVM-actual-only) (Phases 70-73) — SHIPPED 2026-10-08</summary>

- [x] Phase 70: Ground-Truth Spike — Real Gradle KMP Build (4/4 plans) — completed 2026-10-07, KMP-01
  Validated (zero `expect` IR nodes reach `IrModuleExtractor`, confirmed via a real `./gradlew` build)
- [x] Phase 71: Engine Fixes — Default-Value Fidelity & Typealias Alias-Name Preservation (6/6 plans) —
  completed 2026-10-07, KMP-04 (premise measured false, zero code change) and KMP-05 (real fix: jar-local
  `abbreviatedType` handling) both Validated
- [x] Phase 72: Regression Fixtures & Real-Library Validation Sweep (6/6 plans) — completed 2026-10-08,
  KMP-02/KMP-03/KMP-06 all Validated (found and fixed one masked dotted-source-file-facade gap along the way)
- [x] Phase 73: Scope Documentation (1/1 plan) — completed 2026-10-08, KMP-07 Validated (docs-only, zero
  code files)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.1-ROADMAP.md`](milestones/v2.1-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.1-MILESTONE-AUDIT.md`](milestones/v2.1-MILESTONE-AUDIT.md) (status: passed, 7/7
requirements Validated, zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring).

</details>

### 🚧 v2.2 Kotlin Version Matrix (In Progress)

**Milestone Goal:** Replace the single pinned `kettleKotlinVersion=2.4.0` (overridable via `-PkotlinVersion`,
but only ever exercised one value at a time in CI) with a genuine, multi-Kotlin-version CI test matrix —
proving Kettle actually works across real Kotlin compiler releases, not just the one currently pinned.
User-confirmed scope (2026-10-08): three real Kotlin lines — `1.9.x` (already used for v1.2's own
version-skew validation at `1.9.25`), `2.0.x`, and `2.4.x` (the current pin) — crossed with the FULL existing
Scala 3 matrix (LTS + latest), a genuine 3x2 Cartesian product, each leg running the full representative test
package (real `kotlinc` → Kettle derivation → real `scalac` → real JVM execution for a representative fixture
subset). Research (`.planning/research/SUMMARY.md`, confidence MEDIUM-HIGH) converged, across all four
research passes, on one load-bearing open question driving this milestone's phase order: `kettle-compiler-
plugin`'s `IrModuleExtractor.kt` already uses the unified `IrFunction.parameters`/`IrParameterKind` API
(KT-68003, ~Kotlin 2.2.0+), which does not exist in either the `1.9.x` or `2.0.x` line — meaning the
compiler-plugin path's own `src/main` may not even compile against two of the three target Kotlin lines, as
currently written. A dedicated ground-truth spike comes first, matching this project's own repeated precedent
(CSPIKE-01, TSPIKE-01/02, COROUTINES-01, Phase 70), and its GO/NO-GO/ADJUST-SCOPE verdict explicitly scopes
Phase 76. The consumer-side path (`kettle-metadata-frontend`) is architecturally decoupled from this risk
(confirmed via `checkFrontendPurity`'s own denylist forbidding `kotlin-compiler`/`kctfork` on its classpath)
and proceeds in parallel, not gated on the spike.

- [x] Phase 74: Ground-Truth Spike — Kotlin Version Compatibility — CLOSED 2026-10-08, verdict NO-GO (see `74-VERDICT.md`)
- [x] Phase 75: Version Matrix Core & Consumer-Path Skew Extension — CLOSED 2026-10-09
- [x] Phase 76: Compiler-Plugin Multi-Version Support — CLOSED 2026-10-09
- [x] Phase 77: CI/Gate Matrix Finalization & Compatibility Docs — CLOSED 2026-10-09

#### Phase 74: Ground-Truth Spike — Kotlin Version Compatibility

**Goal**: Measure, via real `./gradlew` compiles and kctfork-driven differential tests — not reasoned from
docs — whether `kettle-compiler-plugin`'s `src/main` actually compiles and runs correctly against real Kotlin
`1.9.25`/`2.0.21` compiler coordinates, whether kctfork `0.4.1`/`0.6.0` actually drive `KettlePluginRegistrar`
correctly, and whether the rest of the module graph compiles cleanly under Kotlin Gradle Plugin
`1.9.25`/`2.0.21` — producing a GO/NO-GO/ADJUST-SCOPE verdict that scopes Phase 76's actual work, mirroring
this project's own established spike-first precedent (CSPIKE-01, TSPIKE-01/02, COROUTINES-01, Phase 70).
**Depends on**: Nothing (first phase of the milestone)
**Requirements**: KSPIKE-01, KSPIKE-02, KSPIKE-03, KSPIKE-04, KSPIKE-05
**Success Criteria** (what must be TRUE):
  1. A real `./gradlew :kettle-compiler-plugin:compileKotlin -PkotlinVersion=1.9.25` (and separately
     `=2.0.21`) run result is recorded — compiles cleanly, or fails with a located, diagnosed compile error
     citing the exact missing/changed API.
  2. At least one differential acceptance test runs through kctfork `0.4.1` (paired with the `1.9.25` leg)
     and kctfork `0.6.0` (paired with the `2.0.21` leg), with pass/fail recorded per line, including whether
     forcing kctfork `0.4.1`'s bundled `kotlin-compiler-embeddable:1.9.23` up to the target `1.9.25`
     (same-minor-line) works cleanly.
  3. The full module graph's (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-gradle-plugin`,
     etc.) compile status under Kotlin Gradle Plugin `1.9.25`/`2.0.21` is recorded per module.
  4. Existing IR-shape-sensitive tests (e.g. `DataClassIrOriginTest`) are run for real against `1.9.x` and
     compared against `2.0.x`/`2.4.x`, with any K1/K2 declaration-origin divergence documented.
  5. A written GO/NO-GO/ADJUST-SCOPE verdict document exists, explicitly naming Phase 76's actual required
     scope (kctfork-pinning only vs. kctfork-pinning + per-Kotlin-major source variants).
**Plans**: 5 plans

Plans:
- [x] 74-01-PLAN.md — API-isolated compile of kettle-compiler-plugin src/main against kotlin-compiler 1.9.25/2.0.21 + throwaway compat-patch delta and single-source probe (KSPIKE-01) [wave 1]
- [x] 74-02-PLAN.md — literal SC1 `-PkotlinVersion` commands + per-module lockstep compile census under KGP 1.9.25/2.0.21, Gradle-vs-KGP peeled in scratch (KSPIKE-03, KSPIKE-01) [wave 1]
- [x] 74-03-PLAN.md — kctfork 0.4.1 (1.9.23 natural + 1.9.25 forced) and 0.6.0 (2.0.21) driving KettlePluginRegistrar through the differential test, vs 2.4.0 baseline and cross-major control (KSPIKE-02) — measured: both pairings resolve as documented and are UNCLEAN-API-FAILURE-free on their own lines (cross-major control throws a clean NoSuchMethodError, confirming per-line pinning is load-bearing), but a new classpath/metadata-version-ceiling finding (inheritClassPath=true vs. kotlin-stdlib's real 2.4.0 pin) means none of the forced-older legs reach Kettle's own plugin logic in this repo's current module-graph shape — see `74-03-SUMMARY.md` [wave 2]
- [x] 74-04-PLAN.md — K1/K2 IR-shape divergence: IR-shape-sensitive tests + declaration-origin/KModule dump diff on 1.9.x/2.0.21/2.4.0, full-suite census (KSPIKE-04) — measured: at full-suite scale both forced-older lines are almost universally blocked by 74-03's own classpath/metadata-ceiling root cause (99/100 classes fail on 2.0.21, 98/99 on 1.9.x, zero genuine UNCLEAN-API-FAILURE or behavioural ASSERTION divergence among 1038 combined failures), but a genuine, narrower K1-vs-K2 divergence is measured beneath it: 1.9.25's own stdlib-metadata-read ceiling is crossed by ordinary bare-data-class synthesis alone (DataClassIrOriginTest 1/7 PASS) while 2.0.21's wider ceiling tolerates it (5/7 PASS) — `KSPIKE04-K1-K2-DIVERGENCE: observed` — see `74-04-SUMMARY.md` [wave 3]
- [x] 74-05-PLAN.md — 74-VERDICT.md with rule-derived GO/NO-GO/ADJUST-SCOPE + Phase 76 scope, bookkeeping close (KSPIKE-05) — delivered: `KSPIKE-VERDICT: NO-GO` (both lines `dropped`, the kctfork differential FAILs on both per 74-03's own classpath ceiling), `PHASE76-SCOPE: kctfork-pinning+per-major-source-variants+k1-behavioural-handling` PLUS a new, unmeasured classpath/stdlib-ceiling fix Phase 76 must also solve — see `74-VERDICT.md` [wave 4]

#### Phase 75: Version Matrix Core & Consumer-Path Skew Extension

**ARCHITECTURE CORRECTION (2026-10-08, user-identified mid-phase):** this phase's original Success Criteria
2/3 (below, struck through) encoded a scope conflation — "rebuild the WHOLE repo under `-PkotlinVersion`"
confuses "which `kotlinc` compiled the Kotlin **input** being derived" (the real matrix question) with
"which Kotlin Gradle Plugin version builds Kettle's own tool" (irrelevant — Kettle's own modules always
build with Kettle's own current/latest pinned Kotlin version, full stop). Only two things actually vary per
Kotlin line: the out-of-process `kotlinc` that compiles consumer-path skew fixtures (KSKEW-01, already
correct), and the in-process compiler kctfork drives for `kettle-compiler-plugin`'s differential tests
(KPLUG, Phase 76 — the one place real coupling is unavoidable, because the plugin's own compiled bytecode is
loaded INTO that specific live compiler, exactly as in a real consumer's build). Plans 75-02 (`$$` rewrite)
and 75-03 (`context(...)` rewrite), executed under the incorrect model, were reverted (commits `fdba2afa`,
`11283ca3`, `dfb87791`, `c9b57fdc`) — Kettle's own source may freely use its current Kotlin version's full
syntax. Plans 75-04 through 75-09 (never executed) are superseded by this correction and need replanning.
**Goal**: Build the Kotlin-version-matrix test mechanism (driving per-line input production, NOT per-line
Kettle-module rebuilds) and extend the consumer path's already-proven version-skew mechanism (CVALID-02's
`skewFixture`) to three real Kotlin lines — entirely independent of Phase 74's verdict, since this track
touches neither `kctfork` nor `kettle-compiler-plugin`'s `src/main`.
**Depends on**: Nothing (parallel to Phase 74, not gated on its verdict)
**Phase 74 finding (now informational only, not an action item):** `kettle-util`'s `context(...)` params and
`kettle-model`/`kettle-testkit`'s `$$` multi-dollar interpolation block the module graph under KGP
`1.9.25`/`2.0.21` — this was measured as real, but per the architecture correction above, Kettle's own
modules never build under those KGP lines, so there is nothing to fix here (see `74-VERDICT.md`).
**Requirements**: KOTVER-01, KOTVER-02, KOTVER-03, KOTVER-04, KOTVER-05, KOTVER-06, KSKEW-01
**Success Criteria** (what must be TRUE):
  1. `gradle.properties` carries three named Kotlin-line properties (`1.9.25`/`2.0.21`/current verified
     latest `2.4.x` patch) as NEW additive keys driving only (a) skew-fixture production and (b) kctfork
     pinning — `kettleKotlinVersion` itself (Kettle's own build-time pin) is untouched by the matrix.
  2. ~~CI's matrix-generation job computes the full 3 Kotlin x 2 Scala = 6-leg Cartesian product as an
     `include` list...~~ **CORRECTED:** a test-generation mechanism drives, per Kotlin line, the
     consumer-path skew tests and the compiler-plugin's kctfork-driven differential tests, crossed with the
     existing Scala LTS/latest dimension only on the TASTY-consuming side — zero hardcoded version literals,
     extending VERSCFG-01/03.
  3. ~~Each of the 6 legs runs CI's existing `build --continue` scope... parameterized by `-PkotlinVersion`
     and `-PscalaTestVersion`~~ **CORRECTED:** each Kotlin line's input-side tests run via the appropriate
     out-of-process/kctfork mechanism — explicitly NOT a `-PkotlinVersion`-parameterized full rebuild of the
     whole repo, and explicitly NOT `blanket-gate.sh`.
  4. Each Kotlin line's test coverage includes a curated fixture per major construct category (data class,
     sealed hierarchy, generics, suspend fn, value class, KMP `expect`/`actual`) as a legible, traceable
     subset.
  5. `kettle-testkit`'s `skewFixture`/`skewFixtureKt19Jar` mechanism runs against all 3 real kotlinc versions
     (not 2) via the existing out-of-process `JavaExec` invocation, zero kctfork dependency.
**Plans**: 4 plans (75-01..75-04), complete

Plans:
- [x] 75-01-PLAN.md — Kotlin-line keys in gradle.properties + bump to verified latest 2.4.x with kctfork in lockstep, default-leg regression check (KOTVER-01, KOTVER-02) — delivered: kettleKotlinLine19Version=1.9.25/kettleKotlinLine20Version=2.0.21 added (still valid: these drive skewFixture/kctfork, not a Kettle-module rebuild), kettleKotlinVersion bumped 2.4.0 -> 2.4.20 (2.4.21 exists but has no exact kctfork match; fell back per plan's own rule), kctfork bumped 0.13.0 -> 0.14.0 in lockstep in the same commit; real default-leg build run and classified (2 known pre-existing, 1 new bump-regression in kettle-compiler-plugin/src/main left unfixed per this plan's own scope boundary — still relevant to Phase 76, unrelated to the matrix) — see `75-01-SUMMARY.md` [wave 1]
- [ ] 75-02 through 75-09 (REVERTED/SUPERSEDED 2026-10-08) — executed/planned under the incorrect "rebuild Kettle under -PkotlinVersion" model; source changes reverted, remaining plans need replanning against the corrected scope above (test-mechanism-only, no Kettle-module rebuild)
- [x] 75-02-PLAN.md — third real kotlinc line (2.0.x) for the version-skew fixture via the existing JavaExec/K2JVMCompiler route, older-line coordinates read from gradle.properties (fixes the hardcoded 1.9.25), three-jar hygiene + consumer proofs, RED-first (KSKEW-01, KOTVER-04, KOTVER-05) — delivered: `registerRealKotlincSkewBuild` shared helper, kt20 line added, zero literal `1.9.25`/`2.0.21` remain in `kettle-testkit/build.gradle.kts`, three-jar hygiene/consumer proofs green — see `75-02-SUMMARY.md` [wave 1]
- [x] 75-03-PLAN.md — suspend fn, value class and KMP expect/actual added to the skew fixture; all three lines (pinned line included) compiled by one multiplatform JavaExec route; per-line x per-category proof (KOTVER-06, KSKEW-01) — delivered: all seven construct categories proven on all three lines (7x3 outcome table, zero findings), pinned line moved onto the shared `registerRealKotlincSkewBuild` route, plus a genuine pre-existing `KotlinToScala3Mapper` value-class-alias bug found and fixed along the way — see `75-03-SUMMARY.md` [wave 2]
- [x] 75-04-PLAN.md — CLOSING: anti-hardcode CI guard extended to the Kotlin matrix keys, docs/gradle.properties corrected to the input-side model + what-runs-where section, compiler-plugin per-line hand-off to Phase 76, gate evidence, REQUIREMENTS/ROADMAP/STATE bookkeeping (KOTVER-01..06, KSKEW-01) — delivered: guard now covers all five version keys (proven clean + proven to fail on planted line-19/line-20 literals), docs rewritten to the corrected input-side model with a new "what runs where" section, Phase 76 kctfork hand-off written into `deferred-items.md`, gate PASS on both Scala legs (only the two known pre-existing failures), REQUIREMENTS/ROADMAP/STATE hand-edited — see `75-04-SUMMARY.md` [wave 3]

#### Phase 76: Compiler-Plugin Multi-Version Support (scope gated on Phase 74's verdict)

**Goal**: Make the compiler-plugin (IR) path actually compile and pass its acceptance/differential suite
against all three target Kotlin lines — or an honestly disclosed partial subset — with its real scope
(kctfork-pinning only vs. kctfork-pinning + per-Kotlin-major source variants) determined by Phase 74's
measured verdict, not assumed in advance.
**Depends on**: Phase 74 (verdict determines actual scope — conditional, not a fixed plan)
**Scope (measured by Phase 74):** kctfork-pinning+per-major-source-variants+k1-behavioural-handling —
lines 1.9=dropped, 2.0=dropped; kctfork 1.9=none (recommended pairing proven clean in isolation: 0.4.1),
2.0=none (recommended pairing proven clean in isolation: 0.6.0) (see 74-VERDICT.md). `KSPIKE-VERDICT: NO-GO`
— Phase 76 must ALSO solve a newly-surfaced, unmeasured classpath/stdlib-metadata-ceiling problem
(`inheritClassPath=true` vs. this repo's own 2.4.0 stdlib) before KPLUG-03's differential suite can pass on
either older line; kctfork-pinning + per-major source variants alone are measured-insufficient.
**User decision (2026-10-08, after the NO-GO verdict):** proceed with the full originally-confirmed scope —
attempt the classpath/stdlib-ceiling fix (candidate directions per 74-VERDICT.md: explicit non-inherited
classpath with a version-matched stdlib, or out-of-process `kotlinc` CLI invocation instead of in-process
kctfork) rather than quietly dropping the `1.9.x`/`2.0.x` legs from the compiler-plugin's differential suite.
If, after a real attempt, the ceiling genuinely cannot be solved, that is itself a finding to disclose
honestly (per KPLUG-03's own "or an honestly disclosed partial subset" clause) — not a reason to skip the
attempt.
**Inherits from Phase 75:** KOTVER-03(b)/KOTVER-05(b) -- per-Kotlin-line compiler-plugin (kctfork) test
wiring; see Phase 75 `deferred-items.md` (selector must not be `-PkotlinVersion`).
**Requirements**: KPLUG-01, KPLUG-02, KPLUG-03
**Success Criteria** (what must be TRUE):
  1. `gradle/libs.versions.toml`'s `kctfork` entry becomes matrix-indexed (per-Kotlin-line), matched exactly
     to Phase 74's measured kctfork-to-Kotlin-line pairing — extending VERSCFG-02's "lockstep consumption
     sites" rule to a kctfork axis.
  2. IF Phase 74 found a real compile break: `kettle-compiler-plugin` gains per-Kotlin-major source variants
     behind `IrModuleExtractor`'s existing internal seam, scoped to exactly what Phase 74 measured as broken,
     with no speculative generalization beyond the measured gap. IF Phase 74 found no compile break: this
     phase ships kctfork-pinning only, documented as the smaller, actually-needed scope. (Which branch
     applies is unknown until Phase 74 closes — this success criterion is deliberately conditional.)
  3. The compiler-plugin path's acceptance/differential test suite runs and passes against all three target
     Kotlin lines, or an honestly disclosed partial subset with reasons recorded, per Phase 74's verdict.
**Plans**: 6 plans (76-01..76-06), complete

Plans:
- [x] 76-01-PLAN.md — Default-leg unblock: fix the two Kotlin 2.4.20-bump regressions in src/main (MessageCollectorAccess opt-in, JvmStandardClassIds ClassId hasAnnotation), full default suite green incl. the five Phase-74-excluded test files (KPLUG-02, KPLUG-03) [wave 1] — delivered: 601/601 tests, 0 failures, all five excluded files restored and passing (`4b2ce2c7`) — see `76-01-SUMMARY.md`
- [x] 76-02-PLAN.md — Compat seam behind IrModuleExtractor (compatKt24 / compatPre22 / compatKt19 / compatKt20), mainKt19/mainKt20 source sets compiling shared src/main against each line's kotlin-compiler (KPLUG-02) [wave 2] — delivered: version-neutral `src/main/kotlin`, three main compile tasks green (`26c1d266`/`c98fcb01`) — see `76-02-SUMMARY.md`
- [x] 76-03-PLAN.md — Matrix-indexed kctfork (kctfork-core-kt19=0.4.1, -kt20=0.6.0), testKt19/testKt20 source sets + tasks (no -PkotlinVersion), exclusion-ledger mechanism, portable IR-touching tests, ceiling RED recorded (KPLUG-01, KPLUG-02) [wave 3] — delivered: KPLUG-01's catalog aliases, 4 of 5 excluded files made portable, expected ceiling RED recorded for 76-04 (`8bdec76a`/`35bb90fe`) — see `76-03-SUMMARY.md`
- [x] 76-04-PLAN.md — Classpath/stdlib-ceiling fix (inheritClassPath=false + all five kctfork stdlib-family overrides from version-matched detached configs), PluginRegistrarTest RED->GREEN per line, full per-line census classified (KPLUG-03) [wave 4] — delivered: ceiling crossed on the first real attempt, zero escalation, full per-line census classified 76/62 failures (`59dff527`/`ef264eae`) — see `76-04-SUMMARY.md`
- [x] 76-05-PLAN.md — Rule-bound remediation inside the compat seam, completed per-line ledgers (disclosed partial subset), testKt19/testKt20 green on both Scala legs (KPLUG-02, KPLUG-03) [wave 5] — delivered: the one remaining CEILING bypass fixed, ledgers completed, testKt19/testKt20 514/514 and 528/528 green on both Scala legs (`8c377317`/`882b6010`) — see `76-05-SUMMARY.md`
- [x] 76-06-PLAN.md — CLOSING: docs + stale-skill corrections, hand-offs (CI placement, production per-line artifact delivery), gate at HEAD, hand-edited REQUIREMENTS/ROADMAP/STATE bookkeeping (KPLUG-01..03, KOTVER-03/05) [wave 6] — delivered: docs/skills corrected, Phase 76 `deferred-items.md` hand-offs written, fresh gate PASS at closing HEAD (`76-GATE-EVIDENCE.md`), REQUIREMENTS/ROADMAP/STATE hand-edited — see `76-06-SUMMARY.md`

#### Phase 77: CI/Gate Matrix Finalization & Compatibility Docs

**Goal**: Finalize the full Kotlin-line x Scala-line test matrix (or disclosed-partial subset) — per the
2026-10-08 architecture correction, this is Kettle's own module build running once per Scala version plus
per-Kotlin-line input-production/differential-test steps, NOT a naive 6x full-repo rebuild — with a
designed-in-from-the-start Maven Central 429 mitigation (not retrofitted after a first failure, per the
already-documented 2-leg hazard in `RETROSPECTIVE.md` — 5 of 7 v2.0 closing-gate attempts hit it), confirm
GitHub Actions concurrency headroom, and publish a user-facing compatibility table.
**Depends on**: Phase 76 (depends on the settled leg count/shape from the compiler-plugin phase)
**Phase 74 finding (MOOT as of the 2026-10-08 architecture correction):** `kettle-gradle-plugin` cannot
compile against Gradle 9.6.1 with KGP `1.9.25`/`2.0.21` — this was measured as real, but per Phase 75's
architecture correction, `kettle-gradle-plugin` (like every other Kettle module outside the compiler-plugin
path) never needs to build under those older KGP lines at all — it always builds with Kettle's own
current/latest Kotlin pin. No workaround, exclusion, or per-leg Gradle-version pinning is needed; this
finding requires no action from this phase. (Superseded note, kept for history: an earlier version of this
entry asked Phase 77 to investigate a Gradle-pinning workaround before falling back to disclosed exclusion —
that premise no longer applies.)
**Requirements**: KGATE-01, KGATE-02, KDOC-01
**Success Criteria** (what must be TRUE):
  1. The 6-leg CI matrix runs green (or honestly discloses a partial/adjusted leg count per Phase 74's
     verdict) with a documented mitigation for Maven Central 429s at 6-leg scale (pre-resolved/cached
     coordinates and/or staggered leg starts).
  2. GitHub Actions' concurrent-job quota for the account/org tier is confirmed sufficient for 6 simultaneous
     jobs before the matrix is finalized, or the job count/concurrency is adjusted to fit, documented either
     way.
  3. A documented, user-facing compatibility table (`docs/version-configuration.md` or a new
     `docs/COMPATIBILITY.md`) states exactly which Kotlin/Scala combinations are tested and what
     "representative line" means (deliberately-pinned historical lines for `1.9.x`/`2.0.x`, not "currently
     maintained" in JetBrains' own support sense).

**Correction (77-RESEARCH.md):** at plan time `kettleScalaLtsVersion == kettleScalaLatestVersion` (both
`3.9.0`), so the "6-leg"/"6 simultaneous jobs" wording above (SC1/SC2) was written assuming 2 Scala legs ×
3 Kotlin lines as 6 parallel JOBS. The real shape measured during execution is **N Scala legs × 3 Kotlin-line
TEST TASKS** (N=1 today, max 2 if the Scala keys diverge again) — the Kotlin dimension is task-level
(`test`/`testKt19`/`testKt20` inside one `./gradlew build` invocation per leg), never job-level, so "6
simultaneous jobs" never actually applies; see `77-GATE-EVIDENCE.md` SC1/SC2 for the measured numbers.
**Plans**: 4 plans (77-01..77-04), complete

Plans:
- [x] 77-01-PLAN.md — CI wiring: testKt19/testKt20 added to each Scala-leg job's single `./gradlew build` invocation (not `check`), `strategy.job-index` stagger + per-ref concurrency group as the designed-in 429 mitigation for the new ordinary-resolution path; KGATE-02 measured peak jobs/run vs the 20-job Free-tier floor (KGATE-01, KGATE-02) [wave 1] — delivered: `ccc2009a` (ci wiring) + `32f18f83` (KGATE-02 measurement, PEAK=1/WORST_CASE=2 vs 20-job floor, SUFFICIENT) — see `77-01-SUMMARY.md`
- [x] 77-02-PLAN.md — `docs/COMPATIBILITY.md` table per delivery path + "representative line" definition; stale LTS/Kotlin/kctfork values corrected in `docs/version-configuration.md`/`README.md`; CI layout + both 429 mechanisms documented (KDOC-01, KGATE-01) [wave 1] — delivered: `f3a2ece2` (docs/COMPATIBILITY.md) + `a6ad2604` (version-configuration.md/README.md corrections, CI-layout/429 section) — see `77-02-SUMMARY.md`
- [x] 77-03-PLAN.md — CI drift guard for the compatibility table (proven red on planted failures); exact CI command run locally per leg, failures/429s classified, `77-GATE-EVIDENCE.md` local half (KGATE-01, KDOC-01) [wave 2] — delivered: `cdda0c32` (drift guard) + `cf706a1a` (local gate evidence, `PHASE77-LOCAL-GATE: PASS`, zero untraced new failures) — see `77-03-SUMMARY.md`
- [x] 77-04-PLAN.md — CLOSING: user checkpoint on pushing for a real GitHub Actions run, final `PHASE77-GATE` verdict, validation sign-off, hand-edited REQUIREMENTS/ROADMAP/STATE bookkeeping (KGATE-01, KGATE-02, KDOC-01) [wave 3, checkpoint] — delivered: user chose option-a (local evidence only, no push); `8a453000` final verdict `PHASE77-GATE: PASS (disclosed: local CI-equivalent only, real Actions run not yet observed)` + validation sign-off; this bookkeeping commit — see `77-04-SUMMARY.md`

## Progress

**v2.2 started 2026-10-08.** Phase 74 (Ground-Truth Spike — Kotlin Version Compatibility) CLOSED 2026-10-08,
all 5/5 plans complete, 5/5 requirements (KSPIKE-01..05) Validated. Verdict: `KSPIKE-VERDICT: NO-GO` — see
`74-VERDICT.md`. Phase 75 (Version Matrix Core & Consumer-Path Skew Extension) CLOSED 2026-10-09, 4/4 plans
complete. Plan 75-01 (KOTVER-01/02) delivered the three-key Kotlin matrix and the lockstep Kotlin/kctfork
bump (2.4.0 -> 2.4.20 / 0.13.0 -> 0.14.0). Plan 75-02 (KSKEW-01, KOTVER-04/05) added the third real kotlinc
line (2.0.x) via a new shared `registerRealKotlincSkewBuild` helper and closed a pre-existing hardcoded
`"1.9.25"` literal. Plan 75-03 (KOTVER-06, KSKEW-01) grew the skew fixture to all seven construct categories,
moved the pinned line onto the same shared helper, and fixed a genuine pre-existing `KotlinToScala3Mapper`
value-class-alias bug the new assertions surfaced. Plan 75-04 (closing) extended the VERSCFG-03 anti-hardcode
guard to all five Kotlin-matrix version keys, corrected every doc/comment still describing the superseded
`-PkotlinVersion`-per-line model, wrote the Phase 76 compiler-plugin hand-off into `deferred-items.md`, ran
the phase gate (`PHASE75-GATE: PASS`, only the two known pre-existing `:kettle-testkit:test` failures on
both Scala legs, zero Kettle production module touched by this plan's own commits, zero new CI matrix axis),
and ticked KOTVER-01/02/04/06 + KSKEW-01 Validated — KOTVER-03/05 stay honestly Partial, their
compiler-plugin kctfork half carried to Phase 76. Phase 76 (Compiler-Plugin Multi-Version Support) CLOSED
2026-10-09, 6/6 plans complete. Plan 76-01 fixed the two Kotlin 2.4.20-bump regressions in `src/main` and
restored the full default-leg suite (601/601, incl. all five Phase-74-excluded test files). Plan 76-02 moved
every version-specific compiler symbol behind a one-file-per-symbol-family compat seam and stood up
`mainKt19`/`mainKt20` compiling the shared `src/main/kotlin` against real `1.9.25`/`2.0.21` compiler
coordinates. Plan 76-03 matrix-indexed kctfork (KPLUG-01: `kctfork-core-kt19`/`-kt20`) and stood up
`testKt19`/`testKt20` Gradle tasks (distinct TASK NAMES, never `-PkotlinVersion`) plus the exclusion-ledger
mechanism, making 4 of the 5 Phase-74-excluded files portable and recording the expected classpath-ceiling
RED. Plan 76-04 fixed that classpath/stdlib-metadata ceiling for real on the first attempt (zero escalation)
and classified the full per-line census (76/62 failures, zero genuinely unfixable beyond the measured
categories). Plan 76-05 closed the one remaining CEILING bypass and completed both ledgers, proving
`testKt19`/`testKt20` green on both Scala legs (514/514, 528/528). Plan 76-06 (closing) corrected the
stale docs/skills, wrote the Phase 76 `deferred-items.md` hand-offs (CI placement to Phase 77/KGATE;
production per-line artifact delivery, an open user decision; closed ledger review), re-ran the phase gate
fresh at the closing HEAD (`PHASE76-GATE: PASS`, disclosed partial subset, zero untraced new failures in
`./gradlew build --continue`), and ticked KPLUG-01..03 + KOTVER-03/05 (now fully) Validated. Phase 77 (CI/Gate
Matrix Finalization & Compatibility Docs) CLOSED 2026-10-09, 4/4 plans complete. Plan 77-01 wired
`testKt19`/`testKt20` into each Scala-leg job's existing `./gradlew build` invocation with a per-ref
concurrency group and a `strategy.job-index` stagger as the designed-in Maven Central 429 mitigation for the
new ordinary-resolution path, and closed KGATE-02 with a measured 1-job (worst-case 2) peak against the
20-job Free-tier floor. Plan 77-02 published `docs/COMPATIBILITY.md` (one table per delivery path, a
"representative line" definition that never calls 1.9.x/2.0.x "currently maintained") and corrected stale
version/CI-placement claims in `docs/version-configuration.md`/`README.md`. Plan 77-03 added a CI drift guard
proving the compatibility table can't silently drift (red on two planted failures, restored byte-identical),
then ran the exact combined `build + testKt19 + testKt20` CI command locally for the one real Scala leg the
matrix generates today, finding zero untraced new failures (`PHASE77-LOCAL-GATE: PASS`). Plan 77-04
(closing) presented the user a checkpoint on whether to observe a real GitHub Actions run (requires pushing;
local `master` was 376 commits ahead of `origin/master`); the user chose option-a (local evidence only, no
push), so the real-CI question is disclosed, not hidden: "real GitHub Actions run not yet observed, push is
user-controlled." Final gate verdict: `PHASE77-GATE: PASS (disclosed: local CI-equivalent only, real Actions
run not yet observed)`. REQUIREMENTS/ROADMAP/STATE hand-edited; KGATE-01/02 + KDOC-01 ticked Validated.
**All four v2.2 phases (74-77) closed; 18/18 requirements Validated. NEXT: `/gsd:audit-milestone` for v2.2.**
