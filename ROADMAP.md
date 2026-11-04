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
- ✅ **v2.2 Kotlin Version Matrix** — Phases 74-77 (SHIPPED 2026-10-09) — see
  [`.planning/milestones/v2.2-ROADMAP.md`](milestones/v2.2-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.3 Kotlin Reflect Support** — Phases 78-79 (SHIPPED 2026-10-10) — see
  [`.planning/milestones/v2.3-ROADMAP.md`](milestones/v2.3-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.4 Engine Bug Fixes** — Phases 80-82 (SHIPPED 2026-10-13) — see
  [`.planning/milestones/v2.4-ROADMAP.md`](milestones/v2.4-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.5 Fidelity Gap Closure** — Phases 83-88 (SHIPPED 2026-10-18) — see
  [`.planning/milestones/v2.5-ROADMAP.md`](milestones/v2.5-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.6 Community Build** — Phases 89-93 (SHIPPED 2026-10-20) — see
  [`.planning/milestones/v2.6-ROADMAP.md`](milestones/v2.6-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.7 Community Build Gap Fixes** — Phases 94-102 (SHIPPED 2026-10-24) — see
  [`.planning/milestones/v2.7-ROADMAP.md`](milestones/v2.7-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.8 kotlinx-html/kotlinx-datetime Residual Gap Fixes** — Phases 103-107 (SHIPPED 2026-10-27) — see
  [`.planning/milestones/v2.8-ROADMAP.md`](milestones/v2.8-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- 🚧 **v2.9 Kotlin Version Matrix Extension** — Phases 108-113 (in progress)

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

<details>
<summary>✅ v2.2 Kotlin Version Matrix (Phases 74-77) — SHIPPED 2026-10-09</summary>

- [x] Phase 74: Ground-Truth Spike — Kotlin Version Compatibility (5/5 plans) — completed 2026-10-08,
  KSPIKE-01..05 Validated, verdict `KSPIKE-VERDICT: NO-GO` (see `74-VERDICT.md`)
- [x] Phase 75: Version Matrix Core & Consumer-Path Skew Extension (4/4 plans) — completed 2026-10-09,
  KOTVER-01/02/04/06 + KSKEW-01 Validated (KOTVER-03/05 split with Phase 76, both halves Validated)
- [x] Phase 76: Compiler-Plugin Multi-Version Support (6/6 plans) — completed 2026-10-09, KPLUG-01..03
  Validated (classpath/stdlib-metadata-ceiling fix succeeded on the first real attempt)
- [x] Phase 77: CI/Gate Matrix Finalization & Compatibility Docs (4/4 plans) — completed 2026-10-09,
  KGATE-01/02 + KDOC-01 Validated, `PHASE77-GATE: PASS (disclosed: local CI-equivalent only, real Actions
  run not yet observed)`

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.2-ROADMAP.md`](milestones/v2.2-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.2-MILESTONE-AUDIT.md`](milestones/v2.2-MILESTONE-AUDIT.md) (status: passed, 18/18
requirements Validated, zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring).

</details>

<details>
<summary>✅ v2.3 Kotlin Reflect Support (Phases 78-79) — SHIPPED 2026-10-10</summary>

- [x] Phase 78: KFunctionN Type-Mapping Fix & Reflect Fallthrough Confirmation (2/2 plans) — completed
  2026-10-09, KREFLECT-01/02/03 Complete (mapper fix mirrored on a second, independently-discovered
  generation-path layer; both-path and present/absent-jar boundary acceptance tests)
- [x] Phase 79: Documentation Corrections (1/1 plan) — completed 2026-10-10, KREFLECT-04/05 Complete
  (docs/USAGE.md kotlin-reflect section; docs/FEATURE_PARITY.md row corrected via surgical git-blob commit
  preserving the project owner's unrelated uncommitted edit)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.3-ROADMAP.md`](milestones/v2.3-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.3-MILESTONE-AUDIT.md`](milestones/v2.3-MILESTONE-AUDIT.md) (status: passed, 5/5
requirements satisfied, zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring).

</details>

<details>
<summary>✅ v2.4 Engine Bug Fixes (Phases 80-82) — SHIPPED 2026-10-13</summary>

- [x] Phase 80: Lens Companion-Factory Construction Fix (3/3 plans) — completed 2026-10-11, PATHOF-01 Complete
- [x] Phase 81: JSON Any-Candidate-Completion Crash Fix (4/4 plans) — completed 2026-10-12, JSONCOMPLETION-01 Complete
- [x] Phase 82: Arrow Package-Facade Overload-Matching Fix (4/4 plans) — completed 2026-10-13, ARROWFACADE-01 Complete (SC1 original four-symptom wording corrected to the one confirmed match; the other three recorded as distinct, measured `docs/FEATURE_PARITY.md` gaps)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.4-ROADMAP.md`](milestones/v2.4-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.4-MILESTONE-AUDIT.md`](milestones/v2.4-MILESTONE-AUDIT.md) (status: tech_debt, 3/3
requirements satisfied, zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring — a
combined real-JVM acceptance run across all three phases' own suites confirmed no cross-phase interaction
regression).

</details>


<details>
<summary>✅ v2.5 Fidelity Gap Closure (Phases 83-88) — SHIPPED 2026-10-18</summary>

- [x] Phase 83: Value-Class Position Reach (3/3 plans) — completed 2026-10-16, VALCLASS-09/VALCLASS-11 Complete
- [x] Phase 84: Value-Class Member/Property/Ctor-Param Reach (4/4 plans) — completed 2026-10-16, VALCLASS-13 Complete
- [x] Phase 85: Bounded Vararg Element Erasure (2/2 plans) — completed 2026-10-16, VARARG-02 Complete
- [x] Phase 86: Nothing-to-Void Erasure (2/2 plans) — completed 2026-10-17, ERASURE-02 Complete
- [x] Phase 87: Default-Argument Arbitrary-Subset Omission (3/3 plans) — completed 2026-10-17, DEFARG-06 Complete
- [x] Phase 88: Raise DSL & kotlin.Result Direct-Position Reach (4/4 plans) — completed 2026-10-18, RAISE-01/VALCLASS-12 Complete

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.5-ROADMAP.md`](milestones/v2.5-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.5-MILESTONE-AUDIT.md`](milestones/v2.5-MILESTONE-AUDIT.md) (status: passed, 8/8
requirements satisfied, 6/6 phases, zero critical cross-phase gaps, Nyquist-compliant — a real, cache-cleared
end-to-end re-derivation of `arrow-core-jvm:2.2.3` with all six phases' fixes together passes 22/22
`ArrowConsumerProofTest` methods, including an explicit "zero runtime-backing skips" assertion).

</details>

<details>
<summary>✅ v2.6 Community Build (Phases 89-93) — SHIPPED 2026-10-20</summary>

- [x] Phase 89: Foundation, Candidate Lock & Harness (2/2 plans) — completed 2026-10-18, COMMUNITY-01/02 Complete
- [x] Phase 90: Sweep Wave 1 — JSON & Reflective-Construction Diversity (6/6 plans) — completed 2026-10-19, COMMUNITY-03/04/05/06 Complete (PARTIAL/PARTIAL/BLOCKED/PARTIAL)
- [x] Phase 91: Sweep Wave 2 — Collections, Logging, HTML DSL & the Reified-Generics Boundary (5/5 plans) — completed 2026-10-19, COMMUNITY-07/08/09/10 Complete (PARTIAL/PARTIAL/PARTIAL/PARTIAL)
- [x] Phase 92: Sweep Wave 3 — Coroutines & Datetime Re-confirmation (3/3 plans) — completed 2026-10-20, COMMUNITY-11/12 Complete (FULL PASS/FULL PASS)
- [x] Phase 93: Closing — Disclosure, Full Collision Check & Blanket Gate (2/2 plans) — completed 2026-10-20, COMMUNITY-13 Complete (CONFIRMED)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.6-ROADMAP.md`](milestones/v2.6-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.6-MILESTONE-AUDIT.md`](milestones/v2.6-MILESTONE-AUDIT.md) (status: passed, 13/13
requirements satisfied, 5/5 phases, zero critical cross-phase gaps, Nyquist-compliant — a milestone-wide,
2-source-independent zero-engine-fix check across the whole `b95c2945..HEAD` range found exactly 3
pre-existing-bug-fix commits and zero sweep-disclosure fixes). 12 real Kettle engine gaps disclosed in
`docs/FEATURE_PARITY.md` per the milestone's binding Rule-1/Rule-3 scope override — not fixed in-milestone,
by design.

</details>

<details>
<summary>✅ v2.7 Community Build Gap Fixes (Phases 94-102) — SHIPPED 2026-10-24</summary>

- [x] Phase 94: Shared Test-Infra Resolution & Derived-Stdlib Self-Consistency (3/3 plans) — completed 2026-10-21, TESTINFRA-01/STDLIB-01 Complete
- [x] Phase 95: kotlinx-serialization-json — Json.Default Name-Collision Fix (4/4 plans) — completed 2026-10-22, SERFIX-01 Complete
- [x] Phase 96: kotlinx-serialization-json — Interface-Delegation Member Exposure (4/4 plans) — completed 2026-10-22, SERFIX-02 Complete
- [x] Phase 97: exposed-core — Dangling Nested-Type Reference Fixes (7/7 plans) — completed 2026-10-22, EXPOSED-01/02 Complete
- [x] Phase 98: moshi-kotlin — Whole-Jar Derivation Robustness (4/4 plans) — completed 2026-10-23, REFLECT-01 Complete
- [x] Phase 99: kotlinx-collections-immutable — Supertype-Classifier Member Visibility (4/4 plans) — completed 2026-10-23, COLL-01 Complete
- [x] Phase 100: koin-core — Static-Only Object Runtime-Backing Forwarder (7/7 plans) — completed 2026-10-23, DI-01 Complete
- [x] Phase 101: kotlin-logging — scalac Compiler-Crash Research & Fix/Disclosure (4/4 plans) — completed 2026-10-23, LOGCRASH-01 Complete
- [x] Phase 102: kotlinx-html — Package-Facade Merge Collision & Hyphen Sanitization (4/4 plans) — completed 2026-10-24, HTMLDSL-01/02 Complete

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.7-ROADMAP.md`](milestones/v2.7-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.7-MILESTONE-AUDIT.md`](milestones/v2.7-MILESTONE-AUDIT.md) (status: tech_debt,
12/12 requirements satisfied, 9/9 phases verified, zero critical cross-phase gaps, 9/9 Nyquist-compliant —
one disclosed, non-blocking tech-debt item, `ArrowModuleCompileSmokeTest`'s Arrow coverage ratchet baseline
stale by one (34 vs. measured 33) after Phase 102's merge fix correctly consolidated a genuine pre-existing
collision in Arrow's own vendored `arrow.atomic` module, plus five kotlinx-html residuals explicitly scoped
out of Phase 102 itself). Closed 10 of the 12 real Kettle engine gaps v2.6's Community Build sweep disclosed
in Phases 90-92; the remaining two (`jackson-module-kotlin`'s reified family, `kotlin.time.Instant`'s
mangled-method reachability) are permanent boundaries, not Kettle gaps, per `REQUIREMENTS.md`'s own Scope
Note.

</details>

<details>
<summary>✅ v2.8 kotlinx-html/kotlinx-datetime Residual Gap Fixes (Phases 103-107) — SHIPPED 2026-10-27</summary>

- [x] Phase 103: kotlinx-html — Generic-Receiver Default-Bridge Erasure Fix (3/3 plans) — completed 2026-10-24, HTMLDSL-03 Complete
- [x] Phase 104: kotlinx-html — HTML-Receiver Constructor Parameter Mismatch Fix (4/4 plans) — completed 2026-10-24, HTMLDSL-06 Complete
- [x] Phase 105: kotlinx-html — Property/Function Name-Split Resolution or Disclosure (2/2 plans) — completed 2026-10-25, HTMLDSL-05 Complete
- [x] Phase 106: kotlinx-html — html/FIDELITY-01 Curried-Call-Shape Mechanism (Research-Gated) (4/4 plans) — completed 2026-10-26, HTMLDSL-04 Complete (narrowed, pre-authorized)
- [x] Phase 107: kotlinx-datetime/ktor-client-core — UtcOffset/HttpClient Reachability (Research-First) (2/2 plans) — completed 2026-10-26, DATETIME-01 Complete (confirmed non-defect)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.8-ROADMAP.md`](milestones/v2.8-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.8-MILESTONE-AUDIT.md`](milestones/v2.8-MILESTONE-AUDIT.md) (status: passed, 5/5
requirements satisfied, 5/5 phases independently verified — this milestone's first-ever fresh `gsd-verifier`
pass on every phase — zero critical cross-phase gaps, 5/5 Nyquist-compliant. One disclosed, non-blocking
tech-debt item: no test exercises the specific intersection of Phase 106's trailing-block overload shape and
Phase 105's cross-file merge). Closed all 5 real Kettle engine gap residuals Phase 102 itself disclosed but
deliberately did not fix in v2.7, each reaching far beyond its originally-measured scope once fixed.

</details>

### 🚧 v2.9 Kotlin Version Matrix Extension (Phases 108-113) — In Progress

**Milestone Goal:** Extend Kettle's tested Kotlin version matrix to cover every minor line from 1.9 through
2.5 — representative lines for 2.1.x/2.2.x/2.3.x (currently "not covered" in `docs/COMPATIBILITY.md`), plus
freezing 2.4.x as its own representative line now that the "current line" slot has moved to 2.5.0-Beta2 —
matching the rigor v2.2's Kotlin Version Matrix milestone (Phases 74-77) established for 1.9.25/2.0.21/
current-line.

**Phase grouping rationale (per `research/SUMMARY.md`):** a standalone stale-docs fix comes first (zero
dependency on any new line). The 2.4.x freeze comes next — it reuses an already-measured, already-passing
configuration, the fastest confirmation the overall mechanism still works before spending effort on genuinely
unknown lines. 2.1.x is sequenced to host the Gradle-wiring parametrization refactor (KTMATRIX-05): it is the
lowest-research-risk of the three genuinely new lines and the safest one to validate the refactored helper
against, before a third and fourth hand-copied block would otherwise be created. 2.2.x must precede 2.3.x
because the `-Xcontext-parameters` opt-in-flag decision (KTMATRIX-03) is made once and reused, not
independently re-decided. A final CI+docs wrap-up phase closes every line's CI-guard/compatibility-table
coverage together (including KTMATRIX-09's current-line kctfork/Kotlin skew disclosure), since the enforced
drift guard can only be satisfied by already-observed, not projected, results.

- [x] **Phase 108: Stale-Docs Correctness Fix** - `docs/COMPATIBILITY.md`'s "current line" row and
  `docs/version-configuration.md`'s property references are corrected to the real, current `gradle.properties`
  state. CLOSED 2026-11-03.
- [x] **Phase 109: Kotlin 2.4.x Freeze** - 2.4.x becomes its own permanently frozen representative line
  (`testKt24`), independent of wherever the "current line" moves next. CLOSED 2026-11-04.
- [x] **Phase 110: Kotlin 2.1.x Line + Gradle-Wiring Parametrization** - 2.1.x is tested as a new
  representative line, added through one shared parametrized Gradle mechanism instead of hand-duplicated
  copy-paste.
- [x] **Phase 111: Kotlin 2.2.x Line + Opt-In-Flag Decision** - 2.2.x is tested as a new representative line,
  with an explicit, documented decision on the `-Xcontext-parameters` opt-in flag. CLOSED 2026-11-04.
- [x] **Phase 112: Kotlin 2.3.x Line** - 2.3.x is tested as a new representative line, applying Phase 111's
  opt-in-flag decision consistently. CLOSED 2026-11-04.
- [x] **Phase 113: CI + Docs Wrap-Up** - every tested Kotlin line is uniformly enforced by CI and accurately
  reflected in `docs/COMPATIBILITY.md`, with the current line's own kctfork/Kotlin skew honestly disclosed.
  CLOSED 2026-11-04.

### Phase 108: Stale-Docs Correctness Fix

**Goal**: Kettle's docs accurately describe the current Kotlin-line configuration, no longer referencing
superseded version literals.
**Depends on**: Nothing (first phase; standalone, no dependency on any new line's research or
implementation)
**Requirements**: KTMATRIX-08
**Success Criteria** (what must be TRUE):
  1. `docs/COMPATIBILITY.md`'s "current line" row shows `2.5.0-Beta2` with its real paired kctfork version,
     not the stale `2.4.20`/kctfork-`0.14.0` reference.
  2. `docs/version-configuration.md` carries no stale `2.4.20` value in its default-value cell or its
     `printResolvedVersions` worked example (corrected during Phase 108 planning: `kettleKotlinGradlePluginStdlib`/
     `kettleKotlinMatrix` were never `gradle.properties` keys — they are current, unchanged output-label
     strings of the `printResolvedVersions` Gradle task and must not be renamed or removed).
  3. A reader following either doc to configure the Kotlin version matrix never hits a reference to a
     superseded version number.
**Plans**: 1 plan

Plans:
- [x] 108-01-PLAN.md — Value-only 2.4.20 -> 2.5.0-Beta2 fix in COMPATIBILITY.md, version-configuration.md, README.md toolchain row; docs-wide sweep + local CI-gate reproduction. COMPLETE 2026-11-03: all three success criteria met (KTMATRIX-08 delivered); one pre-existing, out-of-scope CI-gate offender (`gradle/libs.versions.toml:48`, unrelated to this fix) logged in `deferred-items.md`, not fixed. See `108-01-SUMMARY.md`.

### Phase 109: Kotlin 2.4.x Freeze

**Goal**: Kotlin 2.4.x is tested as its own permanently frozen representative line, independent of whatever
version the "current line" slot moves to next.
**Depends on**: Nothing (reuses an already-measured, already-passing configuration; no dependency on Phase
108's docs fix or any new-line research)
**Requirements**: KTMATRIX-01
**Success Criteria** (what must be TRUE):
  1. `./gradlew testKt24` runs the full kctfork differential suite against Kotlin `2.4.21`-paired kctfork
     `0.14.0`, passing with zero new exclusions beyond what the pre-existing "current line" configuration
     already showed.
  2. `kotlin-line-exclusions/kt24.txt` exists as its own named exclusion ledger, populated from this phase's
     real observed run (expected near-empty), not copied from `kt19.txt`/`kt20.txt`.
  3. `testKt24` keeps selecting Kotlin 2.4.x even after a later session moves `kettleKotlinVersion` to a newer
     "current line" value — the two are independently selectable Gradle tasks.
**Plans**: 1 plan

Plans:
- [x] 109-01-PLAN.md — kettleKotlinLine24Version/kctfork-core-kt24 pins, header-only kt24.txt, mainKt24/testKt24
  wiring (both opt-ins on testKt24), and a real measured `testKt24 --rerun` run populating kt24.txt. COMPLETE
  2026-11-04: `BUILD SUCCESSFUL in 11m 30s`, JUnit XML 666 tests/0 failures/0 errors, kt24.txt stays
  header-only (zero new exclusions, reproducing the already-green 2.4.20 configuration at 2.4.21). See
  `109-01-SUMMARY.md`.

### Phase 110: Kotlin 2.1.x Line + Gradle-Wiring Parametrization

**Goal**: Kotlin 2.1.x is tested as a new representative line, added through one shared, parametrized Gradle
mechanism rather than a fifth hand-duplicated copy-paste block.
**Depends on**: Phase 109 (confirms the existing per-line mechanism still works before refactoring it)
**Requirements**: KTMATRIX-02, KTMATRIX-05
**Success Criteria** (what must be TRUE):
  1. `kettle-compiler-plugin/build.gradle.kts`'s per-line wiring (source sets, dependency-version override,
     test task, exclusion-ledger read) is defined once via a shared parametrized function, used by every line
     including the pre-existing 1.9/2.0 lines and the new 2.4.x line — not copy-pasted per line.
  2. `./gradlew testKt21` runs the full suite against Kotlin `2.1.21` paired with kctfork `0.7.1`, producing a
     real, measured consumer-side (all seven fixture construct categories) and author-side pass/exclude count.
  3. `kotlin-line-exclusions/kt21.txt` exists as its own empirically-populated exclusion ledger, not copied
     from `kt19.txt`/`kt20.txt`.
  4. Adding a further Kotlin line after this phase requires only one call to the shared helper with new
     parameters, not duplicating a ~60-line block.
**Plans**: 4 plans (strictly sequential, waves 1-4 -- every plan runs real Gradle test tasks in the same tree)

Plans:
- [x] 110-01-PLAN.md — Fresh pre-refactor baseline for testKt19/20/24, collapse the three per-line blocks into one `registerKotlinLineTestTask` function, prove identical dependency graph + per-testcase results. COMPLETE 2026-11-04: fresh pre-refactor baselines (testKt19 579/2 failures, testKt20 593/2 failures -- both the pre-existing `ResultValueClassRuntimeRoundTripTest` pair, logged in `deferred-items.md`; testKt24 666/0) and fresh post-refactor re-runs are per-testcase IDENTICAL on all three lines; dependency-graph diff empty; `--dry-run` cache-clean; `--rerun-tasks --no-build-cache` compile of all eight touched compilations green. See `110-01-SUMMARY.md`.
- [x] 110-02-PLAN.md — Add the 2.1.21 line by one call (compatPre22 + reused compatKt20, UnsafeDuringIrConstructionAPI-only opt-ins), run testKt21 for real, populate kt21.txt from observed failures. COMPLETE 2026-11-04: resumed after Task 1 (`80f29dca`) and the `AbstractMethodError` blocker (601/644 failures, see `deferred-items.md`). Task 2 fixed the real root cause -- a classpath-ORDER accident unique to this line (19/20 already resolve `kotlin-compiler-embeddable` first; 24's kctfork `0.14.0` has no `ComponentRegistrar` bridge at all) -- via one defaulted `embeddableCompilerOnlyAtTestRuntime` parameter on the Kt21 call only (excludes plain `kotlin-compiler` from `testKt21RuntimeClasspath`), re-pinned `kctfork-core-kt21` 0.7.0 -> 0.7.1, and proved testKt19/20/24 byte-identical (dependency trees, classpath order, per-testcase results 579/2, 593/2, 666/0) before and after. Task 3 then measured the real `testKt21 --rerun` (666 tests/68 failures/0 errors, zero `AbstractMethodError`), populated a 31-entry `kt21.txt` (`ExperimentalExtendedContracts`/`context(...)` syntax, both Kotlin-2.2-only, plus the standing K1-BEHAVIOURAL trio; one disclosed new finding on `ResultValueClassRuntimeRoundTripTest`'s receiver pair, genuinely different from the kt19/kt20 pre-existing bug), then re-ran to `BUILD SUCCESSFUL` 598/0. Neither KTMATRIX-02 nor KTMATRIX-05 ticked here -- only 110-04 ticks them. See `110-02-SUMMARY.md`.
- [x] 110-03-PLAN.md — Consumer side: real kotlinc 2.1.21 skew-fixture jar in kettle-testkit (seven construct categories), SkewFixtureHygieneTest/VersionSkewConsumerProofTest extended TDD-first. COMPLETE 2026-11-04: Task 1 (RED) extended both skew-fixture test classes to demand `kt21JarPath`/`kt21Jar` (mirroring `kt20`, `mv=[2, 1, 0]`, pairwise-different set size 3 -> 4, `"kt21"` added to both `@ValueSource` lists); confirmed `BUILD FAILED` for the right reason (`kettle.skewFixture.kt21.jar is not set`, zero compile errors). Task 2 (GREEN) wired `kettle-testkit/build.gradle.kts`'s fourth `registerRealKotlincSkewBuild("Kt21", ...)` call, a byte-for-byte mirror of the `kt20` call site at every wiring point (the helper itself and the `kt24` lines untouched). Measured: `skewFixtureKt21Jar` `BUILD SUCCESSFUL` (12 `kettle/skew/` entries); config-cache dry-run clean; the targeted rerun `BUILD SUCCESSFUL` (`SkewFixtureHygieneTest` 6/0, `VersionSkewConsumerProofTest` 8/0); both parametrized kt21 cases land in **OUTCOME (a) CONSUMED CORRECTLY** (`2|2|7|A3|By|6|5|jvm`) under `-Werror` and `-Werror -Ycheck:all` -- all seven construct categories round-trip through the real `DerivedJarAssembler` and a real Scala 3 consumer; `kt24`/`kt20`/`kt19` unchanged. Neither `KTMATRIX-02` nor `KTMATRIX-05` ticked here -- only 110-04 ticks them. See `110-03-SUMMARY.md`.
- [x] 110-04-PLAN.md — Fresh four-line gate on the final tree, 110-GATE-EVIDENCE.md, finalized 110-VALIDATION.md, hand-off list for the CI/docs wrap-up phase. COMPLETE 2026-11-04: same-tree fresh `--rerun` of testKt19/20/24/21 reproduced every established baseline byte-for-byte (579/2, 593/2, 666/0, 598/0); scope-guard diff (docs/.github/build.gradle.kts/buildSrc/README.md/kt19.txt/kt20.txt/kt24.txt) empty since before 110-01; `110-GATE-EVIDENCE.md` written with a `PHASE110-GATE: PASS` verdict covering all four ROADMAP success criteria; `110-VALIDATION.md` finalized (`status: complete`, every row green, kctfork-core-kt21 corrected 0.7.0 -> 0.7.1); hand-off list (testAllKotlinLines, CI grep gates, docs/COMPATIBILITY.md, printResolvedVersions) recorded in both `110-VALIDATION.md` and `deferred-items.md` for Phase 113. KTMATRIX-02 and KTMATRIX-05 ticked in REQUIREMENTS.md. See `110-04-SUMMARY.md`.

### Phase 111: Kotlin 2.2.x Line + Opt-In-Flag Decision

**Goal**: Kotlin 2.2.x is tested as a new representative line, with one explicit, documented decision on
whether to thread the `-Xcontext-parameters` opt-in flag.
**Depends on**: Phase 110 (reuses the parametrized Gradle helper)
**Requirements**: KTMATRIX-03
**Success Criteria** (what must be TRUE):
  1. `./gradlew testKt22` runs the full suite against Kotlin `2.2.21` paired with kctfork `0.9.0`, via the
     shared parametrized Gradle helper.
  2. `kotlin-line-exclusions/kt22.txt` exists as its own empirically-populated exclusion ledger, reflecting one
     explicit decision on whether context-parameter-gated construct categories are included (flag threaded) or
     excluded (flag omitted) — never silently defaulted.
  3. That decision and its reasoning are recorded in a durable, discoverable location (docs or a code comment
     at the flag's own call site), not encoded only in which tests happen to be excluded.
**Plans**: 3 plans

Plans:
- [x] 111-01-PLAN.md — Wire testKt22 (2.2.21 + kctfork 0.9.0) via the shared helper; jar re-probe, -Xcontext-parameters smoke, default-test baseline, flag-off first run classified. COMPLETE 2026-11-04: fifth `registerKotlinLineTestTask(line = "22", ...)` call site added (reusing `compatPre22`+`compatKt20`), one extra opt-in marker the real jar required beyond the research's prediction (`deprecatedForRemovalCompilerApiOptIn`), the same classpath-collision fix Phase 110 found on line 21 (`embeddableCompilerOnlyAtTestRuntime = true`), fresh default-test baseline (666/0, none existed before this phase), flag-off testKt22 first run classified CTXFLAG=32/OTHER=36. See `111-01-SUMMARY.md`.
- [x] 111-02-PLAN.md — Decision: thread -Xcontext-parameters on 2.2.x via a per-line contextParametersNeedFlag parameter + one shared reader used by the six context-fixture helpers; flag-on testKt22 green with an empirical kt22.txt. COMPLETE 2026-11-04: `contextParametersNeedFlag` parameter added with its decision comment at `registerKotlinLineTestTask`'s own definition, `contextParametersFlagArgs()` added to `KettleCompilation.kt`, six context-fixture helpers routed through it, 31/32 flag-gated failures recovered, `kt22.txt` empirically populated (12 entries: 1 CONSTRUCT-ABSENT, 3 K1-BEHAVIOURAL, 8 OTHER covering the unrelated vendored-Arrow `holdsIn`-contract gate), `testKt22` re-run green (629/0). See `111-02-SUMMARY.md`.
- [x] 111-03-PLAN.md — Correct kt21.txt's "stable from 2.2" prose; fresh six-run no-regression gate (19/20/21/24/default flag off, 22 flag on); GATE-EVIDENCE + VALIDATION finalized. COMPLETE 2026-11-04: `kt21.txt`'s two context-parameter entries corrected to the verified Preview-2.2.0/Stable-2.4.0 timeline (prose-only, exclusion targets/categories byte-identical); same-tree fresh `--rerun` of testKt19/20/21/24/default reproduced every baseline byte-for-byte (579/2, 593/2, 598/0, 666/0, 666/0) and testKt22 reproduced its final green result (629/0); scope-guard diff (docs/.github/build.gradle.kts/buildSrc/README.md/kt19.txt/kt20.txt/kt24.txt, `testAllKotlinLines` block, `src/main`, `IrParameterKind` in any compat seam) clean across the whole phase; `111-GATE-EVIDENCE.md` written (`PHASE111-GATE: PASS`, SC1-SC3 each with quoted evidence); `111-VALIDATION.md` finalized (`status: complete`, every row green); hand-off sections appended to `deferred-items.md` for Phase 112 (`contextParametersNeedFlag = true` on line 23, same decision block on `kt23.txt`, the unthreaded `-Xallow-holdsin-contract` gate) and Phase 113 (CI/docs wrap-up). KTMATRIX-03 ticked in REQUIREMENTS.md. See `111-03-SUMMARY.md`.

### Phase 112: Kotlin 2.3.x Line

**Goal**: Kotlin 2.3.x is tested as a new representative line, applying Phase 111's opt-in-flag decision
consistently rather than re-litigating it.
**Depends on**: Phase 111 (the opt-in-flag decision is made once and reused)
**Requirements**: KTMATRIX-04
**Success Criteria** (what must be TRUE):
  1. `./gradlew testKt23` runs the full suite against Kotlin `2.3.21` forced over kctfork `0.12.1`'s bundled
     `2.3.0` (a 3-patch override, the largest attempted in this matrix), confirmed by a real run to actually
     compile and execute rather than assumed to work by analogy with smaller patch gaps.
  2. `kotlin-line-exclusions/kt23.txt` exists as its own empirically-populated exclusion ledger, applying the
     same context-parameter opt-in-flag treatment Phase 111 decided, with zero unexplained inconsistency
     between the two lines' treatment of that construct category.
**Plans**: 4 plans

Plans:
- [x] 112-01-PLAN.md — Re-probe 2.2.21/2.3.21/2.4.21 jars; move the override `pluginId` RegistrarCompat.kt into shared `src/compatPluginIdOverride` (default main + line 24); prove testKt24 and default test unchanged (666/0) before line 23 exists. COMPLETE 2026-11-04: `getPluginId()` jar re-probe confirmed the 2.3+ cliff (absent at 2.2.21, abstract at 2.3.21/2.4.21); override registrar moved out of `compatKt24` into the new shared `compatPluginIdOverride`, wiring both pre-existing consumers (default `main`, `testKt24`); fresh `testKt24`/default `test` reruns matched Phase 111's 666/0 baselines byte-for-byte. See `112-01-SUMMARY.md`.
- [x] 112-02-PLAN.md — Move the non-override `pluginId` RegistrarCompat.kt out of `compatPre22` into shared `src/compatPluginIdDirect` (lines 19-22) and prove testKt19/20/21/22 unchanged; then pin 2.3.21 + kctfork 0.12.1, header-only kt23.txt, sixth registerKotlinLineTestTask call (no flags); first real testKt23 run, classpath-collision verdict, every failure classified. COMPLETE 2026-11-04 (plan revised mid-flight after an earlier attempt hit `CLASSIFIER_REDECLARATION`): the split-before-wire ordering removed the collision; lines 19-22 reproduced their baselines byte-for-byte before line 23 was wired; first real `testKt23` run (no flags) measured `666/32`, zero classpath collision, all 32 failures classified `family=CONTEXT-PARAMETERS`, zero UNEXPLAINED. See `112-02-SUMMARY.md`.
- [x] 112-03-PLAN.md — Smoke-measure -Xallow-holdsin-contract and decide; thread contextParametersNeedFlag (inherited) on line 23; decision records; fresh no-regression proof on 19/20/21/22/24/default. COMPLETE 2026-11-04: a real kotlinc 2.3.21/2.4.21/2.5.0-Beta2 smoke measured `-Xallow-holdsin-contract` already redundant on every version (`DECISION: NOT NEEDED`, diverging from the plan's own predicted THREAD outcome -- genuine measurement discipline, no mechanism built); `contextParametersNeedFlag = true` threaded onto line 23 reusing Phase 111's exact mechanism, recovering all 8 `ContextParameterAcceptanceTest` cases; fresh six-run no-regression gate (19/20/21/22/24/default) reproduced every established baseline byte-for-byte. See `112-03-SUMMARY.md`.
- [x] 112-04-PLAN.md — Flag-on testKt23 run, kt23.txt from measured failures, green re-run; scope guard, GATE-EVIDENCE, VALIDATION finalized, Phase 113 hand-off, KTMATRIX-04 tick. COMPLETE 2026-11-04: fresh flag-on `testKt23 --rerun` measured `666/1` (only `ContextParameterIrProbeTest`'s own deliberately flag-free probe); `kt23.txt` populated with that single `CONSTRUCT-ABSENT` entry (identical target/category to `kt22.txt`'s own entry); re-run green (`665/0`) -- every K1-BEHAVIOURAL and vendored-Arrow testcase that `kt22.txt` excludes instead PASSED unflagged on 2.3.21, a measured, disclosed divergence. Phase-wide scope guard (docs/.github/buildSrc/README.md/build.gradle.kts/kt19-22,24 ledgers/`testAllKotlinLines`/`src/main`/`IrParameterKind`) empty; the `compatPre22`->`compatPluginIdDirect` rename confirmed exactly `R100`. `112-GATE-EVIDENCE.md` written (`PHASE112-GATE: PASS`, SC1/SC2 each with quoted evidence); `112-VALIDATION.md` finalized (`status: complete`, every row green); hand-off sections appended to `deferred-items.md` for Phase 113 (CI/docs wrap-up) and a candidate follow-up (re-measure `-Xallow-holdsin-contract` on line 22). KTMATRIX-04 ticked in REQUIREMENTS.md. See `112-04-SUMMARY.md`.

### Phase 113: CI + Docs Wrap-Up

**Goal**: Every tested Kotlin line (1.9.25/2.0.21/2.1.21/2.2.21/2.3.21/2.4.21 plus the current line) is
uniformly enforced by CI and accurately reflected in `docs/COMPATIBILITY.md`, with the current line's own
kctfork/Kotlin version skew honestly disclosed rather than silently left undocumented.
**Depends on**: Phase 112 (every line must exist before CI/docs can uniformly cover all of them)
**Requirements**: KTMATRIX-06, KTMATRIX-07, KTMATRIX-09
**Success Criteria** (what must be TRUE):
  1. CI's existing grep-assertion gates ("no Kotlin or Scala 3 version literal hardcoded outside
     `gradle.properties`"; "the compatibility table lists every tested version") pass for all six Kotlin lines
     plus the current line.
  2. `./gradlew testAllKotlinLines` runs all six line suites together in one invocation.
  3. `docs/COMPATIBILITY.md`'s table shows real, measured (never estimated) pass/exclude counts for
     2.1.x/2.2.x/2.3.x/2.4.x, in the same format as the existing 1.9.25/2.0.21/current-line rows.
  4. `docs/COMPATIBILITY.md` explicitly discloses, with the actually-measured resolved test classpath, that
     the current line's kctfork `0.14.0` bundles `kotlin-compiler-embeddable:2.4.20` rather than the pinned
     `kettleKotlinVersion=2.5.0-Beta2` — a known, out-of-scope gap, not silently left undocumented.
**Plans**: 3 plans

Plans:
- [x] 113-01-PLAN.md — testAllKotlinLines and printResolvedVersions over every line; CI grep gates and Build and test step over testKt19-24 (plus rewording the comments that keep the literal gate red); one testAllKotlinLines run in a clean worktree reproducing all seven baselines; fresh current-line classpath measurement. COMPLETE 2026-11-04: `testAllKotlinLines` now `dependsOn` all seven test tasks (dry-run confirms 7, 0 config-cache problems); `printResolvedVersions` prints the full seven-entry `kettleKotlinMatrix`; both CI grep gates widened to all six lines, the literal gate green for the first time since the `kettleKotlinVersion` bump (fixed by rewording four literal-bearing comments, mechanism untouched); one real `testAllKotlinLines` run in a detached worktree (`BUILD FAILED in 1h 8m 22s`, failure caused only by the known testKt19/testKt20 pair) reproduced every Phase 112 baseline byte-for-byte (579/2, 593/2, 598/0, 629/0, 665/0, 666/0, 666/0); fresh current-line classpath evidence confirmed the predicted kctfork 0.14.0/kotlin-compiler-embeddable:2.4.20 skew. See `113-01-SUMMARY.md`.
- [x] 113-02-PLAN.md — COMPATIBILITY.md seven measured rows (new 2.1-2.4 rows, current 601->666, 1.9/2.0 rows re-measured), current-line kctfork skew disclosure, CI section; version-configuration.md Kotlin-line rewrite (six lines, six seam dirs); README kctfork row and key table. COMPLETE 2026-11-04: `docs/COMPATIBILITY.md` rewritten to a seven-row measured table (every author-side cell traced through a new `doc-counts.txt` to a committed evidence file: 598/68, 629/37, 665/1, 666/0, plus corrected current-line 666 and corrected 1.9.25/2.0.21 rows 579/593), a "Known gap" section disclosing the current-line kctfork-vs-pin skew with the measured classpath quoted; `docs/version-configuration.md`'s Kotlin-line sections and seam-directory table rewritten for six frozen lines; `README.md`'s kctfork toolchain row and key table extended to all six lines; the CI compat-table gate exits 0 against the rewritten table. See `113-02-SUMMARY.md`.
- [x] 113-03-PLAN.md — Final local CI gates, whole-phase scope guard, GATE-EVIDENCE, VALIDATION finalized, hand-offs; hand-edited KTMATRIX-06/07/09 ticks and ROADMAP/STATE close. COMPLETE 2026-11-04: both CI grep gates re-run on the final tree, both `exit=0`; `printResolvedVersions` reconfirmed the seven-entry matrix; the whole-phase scope guard (`452e0176..HEAD`) confirmed exactly the seven allowed files changed (`ci.yml`, `README.md`, both `build.gradle.kts` files, both docs, `libs.versions.toml`), zero `src/`/ledger/`buildSrc`/`gradle.properties` edits, and nothing under the peer session's `classfile/` directory; plan 01's seven-line gate commit (`cd2f87f1`) confirmed still valid (`git diff --stat cd2f87f1..HEAD` outside `.planning`/`docs`/`README.md` empty). `113-GATE-EVIDENCE.md` written (`PHASE113-GATE: PASS`, all four ROADMAP success criteria PASS with quoted evidence, seven-row no-regression table); `113-VALIDATION.md` finalized (`status: complete`, every row green, Measured Results + Scope Decision added); `deferred-items.md` written (six disclosed, out-of-scope items). KTMATRIX-06/07/09 ticked Validated in `REQUIREMENTS.md` (coverage 6/9 -> 9/9, v2.9 fully satisfied). See `113-03-SUMMARY.md`.

## Progress

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 103. kotlinx-html — Generic-Receiver Default-Bridge Erasure Fix | 3/3 | Complete | 2026-10-24 |
| 104. kotlinx-html — HTML-Receiver Constructor Parameter Mismatch Fix | 4/4 | Complete | 2026-10-24 |
| 105. kotlinx-html — Property/Function Name-Split Resolution or Disclosure | 2/2 | Complete | - |
| 106. kotlinx-html — html/FIDELITY-01 Curried-Call-Shape Mechanism (Research-Gated) | 4/4 | Complete | 2026-10-26 |
| 107. kotlinx-datetime/ktor-client-core — UtcOffset/HttpClient Reachability (Research-First) | 2/2 | Complete | 2026-10-26 |
| 108. Stale-Docs Correctness Fix | 1/1 | Complete | 2026-11-03 |
| 109. Kotlin 2.4.x Freeze | 1/1 | Complete | 2026-11-04 |
| 110. Kotlin 2.1.x Line + Gradle-Wiring Parametrization | 4/4 | Complete | 2026-11-04 |
| 111. Kotlin 2.2.x Line + Opt-In-Flag Decision | 3/3 | Complete | 2026-11-04 |
| 112. Kotlin 2.3.x Line | 4/4 | Complete | 2026-11-04 |
| 113. CI + Docs Wrap-Up | 3/3 | Complete | 2026-11-04 |
