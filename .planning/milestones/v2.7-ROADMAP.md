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
- 🚧 **v2.7 Community Gap Closure** — Phases 94-102 (in progress)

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

**🚧 v2.7 Community Gap Closure (Phases 94-102) — IN PROGRESS**

Fix 12 real, disclosed Kettle engine gaps v2.6's Community Build sweep found (not fixed) in Phases 90-92 —
`kotlinx-serialization-json`'s `Json.Default` name collision and `JsonObject` interface-delegation member
invisibility; `exposed-core`'s `Table`-subclass and `ComparisonOp`-upcast compile failures; `moshi-kotlin`'s
whole-jar derivation abort; `kotlinx-collections-immutable`'s `kotlin.collections.*`-supertype member
invisibility; `kotlin-logging`'s `scalac`-internal-compiler-assertion crash; `kotlinx-html`'s package-facade
toplevel-merge collision and hyphen-sanitization bug; `koin-core`'s `KoinJavaComponent` static-only-object
runtime-backing gap; and the shared `kettle-testkit` test-infra mis-resolution plus the derived-stdlib
`ArrayDeque`/`AbstractMutableList` self-inconsistency it revealed — mirroring v2.4's Arrow-sweep →
v2.5 fix-milestone sequencing already established for this project. Two permanent-boundary items
(`jackson-module-kotlin`'s reified family, `koin-core`'s 7 reified refusals) and one confirmed-not-a-
Kettle-gap item (`kotlin.time.Instant`'s mangled-method reachability) are explicitly out of scope, per
`REQUIREMENTS.md`'s Scope Note.

**Grouping rationale:** Phase 94 is foundation-first and runs before every other phase: the
`ConsumerJarOracle.kotlinStdlibJar` test-infra mis-resolution and the derived-stdlib
`ArrayDeque`/`AbstractMutableList` self-inconsistency it reveals are cross-cutting — any later phase's own
new real-library proof test could silently inherit either problem if it isn't closed first (already
confirmed recurring: two separate v2.6 sweep-wave tests hit the same stdlib-pair crash independently).
Phases 95-102 are each scoped to the narrowest genuine root-cause/mechanism boundary, verified against the
real codebase rather than assumed from `docs/FEATURE_PARITY.md`'s prose alone, not by library convenience:
`SERFIX-01` (a package-facade term-resolution name collision, mapper-level) and `SERFIX-02` (an
interface-delegation member dropped by the metadata front-end's member classifier,
`MetadataMemberExtractor.kt`'s `MemberKind.DELEGATION` filter) are confirmed to live in two different
modules with two different mechanisms, despite sharing a library — kept as two separate phases, the same
test this project already applied to `VARARG-02`/`ERASURE-02` in v2.5. `COLL-01`'s own mechanism
(`MetadataClassExtractor.kt`'s "unresolved supertype classifier" member-dropping) is confirmed to be a third,
independent code path from both `SERFIX-02`'s delegation filter and `REFLECT-01`'s assembler-level
whole-jar-abort guard and `DI-01`'s runtime-backing instance-dispatch assumption — four structurally
distinct single-mechanism findings, so `REFLECT-01`/`COLL-01`/`DI-01` each get their own single-themed
phase, mirroring this project's v2.4 precedent (three independently-diagnosed bugs as three separate
phases, not one combined fix). `EXPOSED-01`/`EXPOSED-02` are kept in ONE phase despite the research's own
"reproduces even without a Table subclass" independence note, because both are shaped identically — a
derived TASTY signature dangling-references a nested type (`UuidVersion`, `OpBoolean`) that Kettle's own
representability check already refused elsewhere — and this phase's own research, not this ROADMAP, decides
whether one shared fix or two independent ones actually closes both (the "measure before designing a fix"
discipline this project applied to v2.5 Phases 86/87/88). `LOGCRASH-01` gets its own dedicated,
research-heavy phase: the root cause (Kettle-side TASTY emission vs. an upstream `scalac`/Dotty
compiler-phase-ordering bug) is genuinely unknown until measured, and an honest "disclosed as an upstream
limitation, not fixed" outcome — mirroring how `BOUNDS-02` was handled project-wide — is an acceptable close
for this phase if real measurement confirms it. `HTMLDSL-01`/`HTMLDSL-02` are kept together in one phase:
both block the exact same library's own canonical DSL entry point and this phase's research will confirm
whether they share a mechanism, but regardless, fixing one without the other still leaves the DSL unusable,
so there is no value in splitting the close across two phases.

- [x] **Phase 94: Shared Test-Infra Resolution & Derived-Stdlib Self-Consistency** - `ConsumerJarOracle.
  kotlinStdlibJar` resolves the real `kotlin-stdlib` jar even inside `kettle-testkit` itself, and the derived
  `ArrayDeque`/`AbstractMutableList` pair stops throwing `IncompatibleClassChangeError` — closed first since
  later phases' own real-library proof tests may depend on it.
- [x] **Phase 95: kotlinx-serialization-json — Json.Default Name-Collision Fix** (completed 2026-10-22) -
  `Json.Default` is reachable from Scala (bare reference and `import`), resolving the derived-package name
  collision with the builder function `Json(...)`, zero regression to its default-argument forwarding.
- [x] **Phase 96: kotlinx-serialization-json — Interface-Delegation Member Exposure** (completed 2026-10-22) -
  `JsonObject`'s Map-style members (`get`/`containsKey`/`size`), inherited via `by content` interface
  delegation, are reachable from Scala.
- [x] **Phase 97: exposed-core — Dangling Nested-Type Reference Fixes** (completed 2026-10-22) - A Scala
  `Table` subclass compiles and an `Op<Boolean>` upcast to `ComparisonOp` compiles, resolving two
  dangling-nested-type-reference failures confirmed by research to be two independent fixes, not one shared
  mechanism.
- [x] **Phase 98: moshi-kotlin — Whole-Jar Derivation Robustness** (completed 2026-10-23) - A real published
  jar whose every class is plain (zero runtime-backing sidecars is the genuinely correct outcome) derives
  successfully instead of aborting whole-jar derivation.
- [x] **Phase 99: kotlinx-collections-immutable — Supertype-Classifier Member Visibility** (completed
  2026-10-23) - A member inherited only through an unresolved `kotlin.collections.*` supertype classifier is
  visible from Scala, matching the real JVM bytecode.
- [x] **Phase 100: koin-core — Static-Only Object Runtime-Backing Forwarder** (completed 2026-10-23) - A
  Kotlin `object` whose members compile static-only has a working runtime-backed forwarder, instead of
  `NoSuchMethodError`.
- [x] **Phase 101: kotlin-logging — scalac Compiler-Crash Research & Fix/Disclosure** (completed 2026-10-23) -
  Root-caused Kettle-side (not an upstream `scalac`/Dotty limitation): the pickler's own module-class path
  never paired a module/object's own mutable value with a sibling setter the way its class-body sibling
  already did; fixed by pairing the two and backing the paired setter with a real JVM forwarder.
- [x] **Phase 102: kotlinx-html — Package-Facade Merge Collision & Hyphen Sanitization** (completed
  2026-10-24) - The duplicate-toplevel-definition collision and the hyphenated-source-file sanitization bug
  are both fixed; the underlying `body`/`div`/`p` resolution is proven end to end on the real jar, with a
  dated premise correction on the literal curried SC3 call shape and the already-tracked `html`
  default-argument collision (`FIDELITY-01`) confirmed unchanged.

### Phase 94: Shared Test-Infra Resolution & Derived-Stdlib Self-Consistency

**Goal**: `kettle-testkit`'s shared `ConsumerJarOracle.kotlinStdlibJar` helper resolves the real published
`kotlin-stdlib` jar even inside a module whose own project dependency on `kettle-runtime` would otherwise
shadow it, and the derived-stdlib `kotlin.collections.ArrayDeque`/`AbstractMutableList` pair it silently
substituted is made internally consistent — closed first since this bug is cross-cutting and later phases'
own new real-library proof tests may otherwise inherit it silently.
**Depends on**: Nothing (first phase of the milestone)
**Requirements**: TESTINFRA-01, STDLIB-01
**Success Criteria** (what must be TRUE):
  1. `ConsumerJarOracle.kotlinStdlibJar`, invoked from inside `kettle-testkit`'s own test JVM (where the
     `kettle-runtime` project dependency previously shadowed it), resolves and returns the real published
     `kotlin-stdlib` jar by sha256 identity, not `kettle-runtime`'s own derived copy — proven by a dedicated
     regression test asserting the returned jar's hash matches the real Gradle-resolved artifact.
  2. A real call path that constructs and mutates a derived `kotlin.collections.ArrayDeque` through its
     `AbstractMutableList` supertype (e.g. `size`, add/remove) executes on a real JVM without
     `IncompatibleClassChangeError`, on both Scala 3 matrix legs. (2026-10-20: single leg --
     `kettleScalaLtsVersion` and `kettleScalaLatestVersion` are both 3.9.0.)
  3. The real-library proof tests that previously worked around this bug locally (e.g. `koin-core`'s
     `ThreadLocal<ArrayDeque<ParametersHolder>>` smoke test) no longer need their workaround — removing it
     and re-running still passes.
  4. A fresh, cache-cleared re-run of the affected `kettle-testkit` suite shows zero remaining
     `ConsumerJarOracle`-shadowing or `ArrayDeque`/`AbstractMutableList` inconsistency anywhere in the suite.
**Plans**: 3 plans (sequential: 01 → 02 → 03)

Plans:
- [x] 94-01-PLAN.md — TESTINFRA-01: `ConsumerJarOracle.kotlinStdlibJar` resolves the real stdlib jar by filename shape from the JVM classpath (sha256-identity RED/GREEN test), and the 18 private `Unit::class.java.protectionDomain` stdlib lookups in kettle-testkit route through it
- [x] 94-02-PLAN.md — STDLIB-01: `PlainAccessorRuntimeBacking` skips any accessor an ancestor already declares final (superclass walk via `RuntimeBackingPass`'s `hostClassBytes` reader); RED/GREEN via synthetic class chains, a whole-derived-stdlib load scan, and a Scala `ArrayDeque`-through-`AbstractMutableList` consumer; fresh `--rerun-tasks` re-derivation + report diff; generality measurement on derived real-library jars
- [x] 94-03-PLAN.md — Closing: remove the koin-core and kotlinx-serialization-json local stdlib workarounds (SC3), fresh cache-cleared module runs with base attribution (SC4, 94-GATE-EVIDENCE.md), FEATURE_PARITY disclosure, VALIDATION finalize, hand-ticked bookkeeping

### Phase 95: kotlinx-serialization-json — Json.Default Name-Collision Fix

**Goal**: A bare, qualified reference to `kotlinx.serialization.json.Json.Default`, and an explicit `import`
of it, both resolve from a real Scala 3 caller against the real published `kotlinx-serialization-json-jvm`
jar, without disturbing the already-correct `Json(builderAction)` default-argument forwarding.
**Depends on**: Phase 94; independent of Phases 96-102
**Requirements**: SERFIX-01
**Success Criteria** (what must be TRUE):
  1. A real Scala 3 caller resolves a bare, qualified reference to `Json.Default` against the real published
     `kotlinx-serialization-json-jvm:1.11.0` jar, compiling clean under `-Werror`.
  2. The same real caller resolves an explicit `import kotlinx.serialization.json.Json.Default` (or
     equivalent) without an `Ambiguous overload` error.
  3. The existing derived `Json(builderAction)` top-level builder function's own default-argument forwarding
     (`from: Json = Json.Default`) still compiles and executes correctly — zero regression to the
     already-working overload.
  4. A real, value-asserted JVM execution proof exercises both the qualified-reference and import call
     shapes on both Scala 3 matrix legs
     (`kettle-testkit/.../KotlinxSerializationJsonRealLibraryConsumerProofTest.kt`). (2026-10-21: single leg --
     `kettleScalaLtsVersion` and `kettleScalaLatestVersion` are both 3.9.0.)
  Premise correction (2026-10-21, planning): research measured the cause as a package-level facade function
  `Json(...)` sitting next to the companion object `Json`, a pair Scala itself forbids. It is not the
  term-before-type resolution order that docs/FEATURE_PARITY.md describes. The fix re-homes such functions onto
  the companion as `apply`. Kettle's companion handle `Default` has a member-less type, so SC1/SC4 value
  assertions read the real singleton via `getClass`, identity, and `.asInstanceOf[Json]`. Member access
  through the handle (`Json.Default.configuration`) is measured separately, and it is not an SC of this phase.
**Plans**: 4 plans (01 and 02 in parallel in wave 1, then 03, then 04)

Plans:
- [x] 95-01-PLAN.md — RED-first end-to-end contract: a synthetic compiler-plugin fixture (a companion named `Default` plus a same-named defaulted factory across files, with enum and no-companion controls) and the real-library proof test (`Json.Default` tripwire flipped to value assertions, import, both builder arities, `JsonPrimitive` generality, dead forbidden entry fixed); zero production change
- [x] 95-02-PLAN.md — Runtime backing: `DefaultForwarder.hostName` (the `$default` target can differ from the emitted method name), populated from `jvmMethodName`, used by verify/emitBody, with a render/parse sidecar round trip; byte-identical when the names match
- [x] 95-03-PLAN.md — Mapper: a module-wide post-pass re-homes same-named facade functions onto a non-enum companion as `apply` (JVM-erasure collision guard, located diagnostics for ineligible shapes, empty facades dropped); unit tests RED then GREEN; 95-01's tests to GREEN on the real jar plus javap of `Json$`
- [x] 95-04-PLAN.md — Closing: RED proof at base `79209c60`, half-revert proof, regression surface (kotlinx-datetime pins table, skip-line diffs on every touched real library, stdlib/coroutines generality measured), fresh module gate with attribution, FEATURE_PARITY disclosure, VALIDATION finalize, hand-ticked bookkeeping

### Phase 96: kotlinx-serialization-json — Interface-Delegation Member Exposure

**Goal**: `JsonObject`'s own Map-style element access, inherited via Kotlin interface delegation (`by
content`), is reachable from a real Scala 3 caller against the real published jar — the metadata front-end's
member classifier no longer drops a `MemberKind.DELEGATION` member outright.
**Depends on**: Phase 94; independent of Phase 95 and Phases 97-102
**Requirements**: SERFIX-02
**Success Criteria** (what must be TRUE):
  1. A real Scala 3 caller invokes `JsonObject.get("key")` against the real published
     `kotlinx-serialization-json-jvm:1.11.0` jar and gets the correct `JsonElement?` value back on a real
     JVM, both Scala matrix legs.
     (2026-10-21 premise correction: single Scala leg -- kettleScalaLtsVersion and kettleScalaLatestVersion
     are both 3.9.0.)
  2. `containsKey`/`size` (and any other inherited Map-style member reached only via `by content` interface
     delegation) are likewise visible and correctly dispatch at runtime.
  3. `JsonPrimitive.getContent()` (a genuinely declared, non-delegated member) remains unaffected and
     continues to compile/execute correctly — zero regression.
     (2026-10-21 premise correction: from Scala this member is spelled `prim.content`; `getContent()` is
     "not a member" there -- the proof asserts `.content`, measured.)
  4. A bare regression fixture exercising a plain Kotlin `class X(...) : Interface by delegate` shape (not
     just this one real library) confirms the fix generalizes to interface delegation broadly, not a one-off
     patch for `JsonObject` alone.
**Plans**: 4 plans (01 and 02 parallel in wave 1 → 03 → 04)

Plans:
- [x] 96-01-PLAN.md — RED-first contract tests in kettle-compiler-plugin/kettle-metadata-frontend: shared `compilePlainFixtureJar` helper, bare `InterfaceDelegationMetadataPathAcceptanceTest` (Map/List/List<Int>/CharSequence/Function1/delegated var/Box<Int>/Cell<Int> + Comparator/generic-user-iface controls), DELEGATION unit cases with negative controls, CachingRepo/IntRepo IR-parity differential
- [x] 96-02-PLAN.md — RED-first kettle-testkit tests: JsonObject tripwire flipped to a real-JVM value assertion (+ JsonArray), FidelityReachProofTest DELEGATION slack tightened to isEmpty(), stale benign-drop comments (shares the kotlinx-serialization-json proof file with Phase 95 — sequential only)
- [x] 96-03-PLAN.md — The fix in kettle-metadata-frontend: (1) stop skipping MemberKind.DELEGATION, (2) isOverride on delegated properties, (3) own-box descriptor flag for primitive-bound generic returns, plus ListIterator built-in cleanup
- [x] 96-04-PLAN.md — Closing: fresh full-suite gate with base attribution (96-GATE-EVIDENCE.md), FEATURE_PARITY disclosure incl. the Phase 99 java.util.* upcast residual, ROADMAP premise corrections, VALIDATION finalize, SERFIX-02 tick

### Phase 97: exposed-core — Dangling Nested-Type Reference Fixes

**Goal**: Both of exposed-core's measured compile failures — a Scala `Table` subclass's self-type-completion
failure (dangling reference to the refused nested `UuidVersion`) and a `ComparisonOp` upcast's failure
(dangling reference to `Op`'s nested `OpBoolean` type parameter) — are resolved. This phase's own research,
run before any fix is written, determines whether one shared fix (a general mechanism for patching/
completing a derived TASTY signature's dangling reference to an already-refused nested type) closes both, or
whether they genuinely need two independent fixes.
(2026-10-22 premise correction: `OpBoolean` has zero type parameters, in both Kotlin metadata and real
bytecode. The actual mechanism is a visibility-based silent exclusion from mapping candidacy — `Op.OpBoolean`
is a Kotlin-`internal` nested interface, JVM-public bytecode — not a type-parameter TASTY encoding bug. dotc's
own `"refers to OpBoolean/T"` error fragment is its own unpickler-failure rendering, not evidence of an
applied type reference.)
**Depends on**: Phase 94; independent of Phases 95-96 and 98-102
**Requirements**: EXPOSED-01, EXPOSED-02
**Success Criteria** (what must be TRUE):
  1. A real Scala 3 `object X extends Table("...")` (or any class-based subclass) compiles clean under
     `-Werror` against the real published `exposed-core:1.6.0` jar, with zero dangling reference to
     `Table`'s nested `UuidVersion`.
  2. Declaring at least one column and performing a real `eq`/`+` DSL call on that `Table` subclass executes
     correctly on a real JVM.
  3. Upcasting a real `Op<Boolean>` result (e.g. `Users.id eq 5`) to `ComparisonOp` compiles clean and
     `expr1`/`expr2`/`opSign` are readable at runtime, with zero dangling reference to `Op`'s nested
     `OpBoolean` type parameter.
     (2026-10-22 premise correction: `OpBoolean` has zero type parameters in both Kotlin metadata and real
     bytecode — see the Goal's own dated correction above for the measured mechanism.)
  4. This phase's own research records, in writing, whether SC1/SC2 and SC3 ended up sharing one fix
     mechanism or needed two independent ones — decided by measurement, not assumed here.
     (Measured answer: two independent fixes — see `97-GATE-EVIDENCE.md`'s SC4 section.)
  5. Both Scala 3 matrix legs pass a real, value-asserted JVM execution proof for both call shapes together
     in the same compile unit, confirming zero interaction regression between the two fixes
     (`kettle-testkit/.../ExposedCoreRealLibraryConsumerProofTest.kt`).
     (2026-10-22 premise correction: single Scala leg only — `kettleScalaLtsVersion` and
     `kettleScalaLatestVersion` are both `3.9.0` per `gradle.properties`. No `-PscalaTestVersion` override was
     run or needed.)
**Plans**: 7 plans (01 and 02 parallel in wave 1 → 03 → 04 → 05 → 06 → 07; 06 and 07 were unplanned
regression-fix/closing plans added after 05's gate found two regressions)

Plans:
- [x] 97-01-PLAN.md — RED-first unit contract for Fix 1 (NestedTypeReferenceRefusalAcceptanceTest: same-class and cross-class refusal-propagation, ordinary-nested-class-reference control), hand-built KClassDecl/KModule fixtures
- [x] 97-02-PLAN.md — RED-first unit contract for Fix 2 (InternalNestedInterfaceAcceptanceTest: internal nested interface admission, internal nested OBJECT negative control, public nested interface true control)
- [x] 97-03-PLAN.md — The fix in kettle-mapper/KotlinToScala3Mapper.kt: (1) a refused-nested-type registry consulted by refuseAndAbortIfUnrepresentable, (2) a narrowed nestedDecls visibility filter admitting internal CLASS/INTERFACE
- [x] 97-04-PLAN.md — Flip ExposedCoreRealLibraryConsumerProofTest.kt's three pinned-gap tests to real value assertions against a fresh, cache-cleared real-jar derivation
- [x] 97-05-PLAN.md — Closing attempt: fresh full-suite gate with base attribution (97-GATE-EVIDENCE.md), FEATURE_PARITY disclosure incl. the ForUpdateOption/delegated-property-DSL/other-NESTED_CLASS residuals; found `PHASE97-GATE: FAIL` (two regressions), left EXPOSED-01/EXPOSED-02 Pending per its own FAIL-branch instruction
- [x] 97-06-PLAN.md — Fixed Regression 1 (`SealedHierarchyAcceptanceTest`): corrected `nestedDecls`'s boolean-precedence bug (admit PUBLIC, or INTERNAL CLASS/INTERFACE only — never PRIVATE/PROTECTED). Investigated and reattributed Regression 2 (`Http4kConsumerProofTest`) to a pre-existing test-oracle defect, not this filter
- [x] 97-07-PLAN.md — Corrected `Http4kConsumerProofTest`'s false `ParamMeta`-sealed-hierarchy premise (it is an ordinary `open class`, confirmed via `javap`); re-ran the fresh full-suite gate (`PHASE97-GATE: PASS`); closed the phase — ROADMAP premise corrections, EXPOSED-01/EXPOSED-02 tick

### Phase 98: moshi-kotlin — Whole-Jar Derivation Robustness

**Goal**: A real published jar whose every class is plain (no constructor property, companion, enum, or
default/operator member) derives successfully — `DerivedJarAssembler.assemble`'s whole-jar guard
distinguishes "zero runtime-backing sidecars is the genuinely correct outcome" from "the mapper silently
produced nothing" instead of aborting on the former.
**Depends on**: Phase 94; independent of Phases 95-97 and 99-102
**Requirements**: REFLECT-01
**Success Criteria** (what must be TRUE):
  1. Deriving the real published `moshi-kotlin:1.15.2` jar no longer throws `IllegalStateException: emitter
     wrote no runtime-backing sidecar into <work> -- RuntimeBackingPass would silently no-op` —
     `DerivedJarAssembler.assemble` returns a normal report.
  2. The guard correctly distinguishes the two cases above — proven by a regression fixture for EACH (a
     plain-only jar that should pass with zero sidecars, and a jar engineered to genuinely trigger the
     mapper's silent-no-op failure mode, which must still be caught, not silently waved through).
  3. Both of moshi-kotlin's two real classes derive a valid, loadable `.tasty` and are reachable and usable
     from a real Scala 3 consumer (e.g. `KotlinJsonAdapterFactory`), compiling under `-Werror` and executing
     on a real JVM, both Scala matrix legs
     (`kettle-testkit/.../MoshiKotlinRealLibraryConsumerProofTest.kt`).
**Plans**: 4 plans (sequential: 01 -> 02 -> 03 -> 04)

Plans:
- [x] 98-01-PLAN.md — Wave 0: wire the plainOnlyFixture jar end-to-end, add Fixture A's RED proof (DerivedJarAssembler still aborts on a genuinely all-plain jar), and measure RuntimeBackingSpec.allFor over moshi-kotlin's real units at exactly 0 (closes Open Question 1)
- [x] 98-02-PLAN.md — The fix in kettle-consumer/DerivedJarAssembler.kt: gate the whole-jar guard on RuntimeBackingSpec.allFor's own positive signal, extracted into a directly unit-testable function; Fixture B's positive/negative regression controls
- [x] 98-03-PLAN.md — Flip MoshiKotlinRealLibraryConsumerProofTest.kt's 4 pinned-gap tests to real value assertions wired through ConsumerJarOracle/ScalaOracle (SC1, SC3)
- [x] 98-04-PLAN.md — Closing: fresh cache-cleared full-suite gate with attribution (98-GATE-EVIDENCE.md), FEATURE_PARITY disclosure, VALIDATION finalize, REFLECT-01 tick

### Phase 99: kotlinx-collections-immutable — Supertype-Classifier Member Visibility

**Goal**: A member a Kotlin interface inherits ONLY through an unresolved
`kotlin.collections.{Collection,List,Map,Set,MutableList,MutableMap,MutableSet}` supertype classifier is
visible to a real Scala 3 consumer, matching the real JVM bytecode which already implements the equivalent
`java.util.*` interface directly — the metadata front-end's class extractor stops dropping it.
**Depends on**: Phase 94; independent of Phases 95-98 and 100-102
**Requirements**: COLL-01
**Success Criteria** (what must be TRUE):
  1. `PersistentList.Builder.add`, `PersistentList.size`, `PersistentMap.containsKey`, and
     `PersistentMap.get` are all visible and correctly callable from a real Scala 3 consumer against the
     real published `kotlinx-collections-immutable-jvm:0.5.2` jar, on a real JVM.
  2. The fix generalizes across all six named `kotlin.collections.*` classifiers, not just the two this
     library happens to exercise — proven by a bare regression fixture covering at least two classifiers
     this real library does NOT itself exercise.
  3. An explicitly, directly declared member on the same type (`PersistentList.add(E)`, `PersistentMap.put`)
     remains unaffected — zero regression.
  4. Both Scala 3 matrix legs pass a real, value-asserted JVM execution proof touching all four named call
     sites (`kettle-testkit/.../KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`).
**Plans**: 4 plans (sequential: 01 -> 02 -> 03 -> 04)

Plans:
- [x] 99-01-PLAN.md — RED-first regression fixture (BareListSupertype/BareSetSupertype/ExplicitOverrideOnBareListSupertype, new local collectionSupertypeFixture source set) + stability control, measured RED/GREEN on current HEAD
- [x] 99-02-PLAN.md — The fix in kettle-metadata-frontend: widen MetadataTypeMapper.KOTLIN_BUILTIN_INTERFACES to internal, add COLLECTION_SUPERTYPE_CLASSIFIERS + new supertype-candidate when-branch in MetadataClassExtractor.kt
- [x] 99-03-PLAN.md — Flip KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt's 2 pinned-gap tests (Builder.add/size, containsKey/get) to real value assertions against a fresh real-jar derivation
- [x] 99-04-PLAN.md — Closing: fresh cache-cleared full-suite gate across 7 modules with cross-library behavior-change check (99-GATE-EVIDENCE.md), FEATURE_PARITY disclosure preserving the CharSequence/Function1 residual, VALIDATION finalize, COLL-01 tick

### Phase 100: koin-core — Static-Only Object Runtime-Backing Forwarder

**Goal**: A Kotlin `object` whose own members compile STATIC-ONLY, with zero instance-dispatchable form at
any arity, gets a working runtime-backed forwarder — Kettle's object-member runtime-backing mechanism stops
assuming an instance-dispatchable form always exists.
**Depends on**: Phase 94; independent of Phases 95-99, 101-102
**Requirements**: DI-01
**Success Criteria** (what must be TRUE):
  1. `KoinJavaComponent.get(Class)` (and its `getOrNull`/`inject`/`injectOrNull`/`getKoin` siblings, at every
     arity) is callable from a real Scala 3 consumer against the real published `koin-core-jvm:4.2.2` jar
     without `NoSuchMethodError`, on a real JVM.
  2. The fix is a distinct, recognized runtime-backing case (static-only object members), not a one-off
     patch for `KoinJavaComponent` alone — proven by a bare regression fixture for a purpose-built
     static-only Kotlin `object`.
  3. `GlobalContext`/`Koin.get(KClass, ...)` (the already-working, genuinely instance-dispatched alternative)
     remains unaffected — zero regression.
  4. Both Scala 3 matrix legs pass a real, value-asserted JVM execution proof
     (`kettle-testkit/.../KoinCoreRealLibraryConsumerProofTest.kt`).
**Plans**: 7 plans (sequential: 01 -> 02 -> 03 -> 04 -> 05 -> 06 -> 07)

Plans:
- [x] 100-01-PLAN.md — RED-first regression fixture (StaticOnlyObject/MixedStaticAndInstanceObject, new local staticOnlyObjectFixture source set) + companion stability control, measured RED/GREEN on current HEAD
- [x] 100-02-PLAN.md — The fix (part 1): widen MetadataClassExtractor.kt's hasDispatchableTwin gate to kmClass.isValue || kind == KDeclKind.OBJECT; KotlinToScala3Mapper.kt's mapObjectDef reads jvmOwnerIsStatic = !it.hasDispatchableTwin instead of hardcoded false
- [x] 100-03-PLAN.md — The fix (part 2, discovered mid-phase): KotlinToScala3Mapper.kt's KFunctionDecl.map had an unguarded VALUE_CLASS_MEMBER_BRIDGE refusal gate (missing the ownerIsValueClass check its two siblings already have) that 100-02's widened fact-collection newly exposed, wrongly refusing KoinJavaComponent.get/.getOrNull/.inject/.injectOrNull's default-valued-parameter shape; scoped the gate to ownerIsValueClass && !hasDispatchableTwin, matching its siblings
- [x] 100-04-PLAN.md — Flip KoinCoreRealLibraryConsumerProofTest.kt's dedicated gap test (get/getOrNull/inject/injectOrNull/getKoin) and the main smoke test's koinJavaComponentSkips assertion to real value assertions against a fresh real-jar derivation
- [x] 100-05-PLAN.md — Closing attempt: fresh cache-cleared full-suite gate found a genuine 21-test cross-library regression (ArrowConsumerProofTest/CompanionFixtureTest/Http4kConsumerProofTest/JsonCompletionConsumerProofTest, all companion-@JvmName-renamed-function shapes) and correctly BLOCKED — DI-01 not ticked, bookkeeping untouched; 100-GATE-EVIDENCE.md records the full diagnosis and pre-phase-base reproduction
- [x] 100-06-PLAN.md — The fix (part 3, discovered by 100-05's own gate): MetadataClassExtractor.kt's functions-side hasDispatchableTwin lookup checked only the bare declared name (decl.name), missing a real @JvmName divergence (Arrow/http4k companion renames) — first fix attempt (checking jvmMethodName alone) introduced a SECOND regression (VersionSkewConsumerProofTest's Meters fixture, whose equals/hashCode/toString have jvmMethodName pointing at an unrelated static "-impl" companion, not a genuine rename); corrected to check BOTH names (decl.name first, then jvmMethodName as fallback), confirmed via a fresh full 7-module gate (2490 tests, 0 failures)
- [x] 100-07-PLAN.md — Closing (retry): own fresh cache-cleared full-suite gate re-confirming both cross-library regressions stay fixed, the IrModuleExtractor.kt:429 Scope Decision, FEATURE_PARITY disclosure preserving the seven-reified-refusals bullet, VALIDATION finalize, DI-01 tick

### Phase 101: kotlin-logging — scalac Compiler-Crash Research & Fix/Disclosure

**Goal**: Research FIRST, before any fix is attempted, determines whether assigning a mutable `var` property
on a Kettle-derived Kotlin `object` crashing `scalac` itself with an internal compiler assertion is rooted in
Kettle's own TASTY emission (fixable) or in `scalac`/Dotty's own compiler-phase bookkeeping (not fixable from
Kettle's side) — fixed if the former, precisely diagnosed and disclosed as an upstream limitation
(mirroring how `BOUNDS-02` was handled project-wide) if the latter. An honest "disclosed, not fixed" outcome
is an acceptable close for this phase if real measurement confirms it.
**Depends on**: Phase 94; independent of Phases 95-100, 102
**Requirements**: LOGCRASH-01
**Success Criteria** (what must be TRUE):
  1. A minimal, isolated regression fixture (not the full `kotlin-logging` library) reproduces the exact
     `AssertionError: assertion failed: setter ..._= entered ... at undeclared phase getters` crash,
     confirming it is general (any Kettle-derived `object`'s mutable `var` property), not specific to
     `KotlinLoggingConfiguration`.
  2. This phase's own research records, in writing and BEFORE any fix is attempted, whether the root cause
     is located in Kettle's own TASTY emission or in `scalac`/Dotty's own compiler-phase bookkeeping — citing
     the exact phase/file/assertion responsible either way.
  3. If Kettle-side: assigning `KotlinLoggingConfiguration.loggerFactory = DirectLoggerFactory` against the
     real published `kotlin-logging-jvm:8.0.4` jar compiles and executes correctly on a real JVM, both Scala
     matrix legs, with zero regression to the already-working read path and to
     `KotlinLogging.logger(...)`/`logger { }`.
  4. If upstream: the limitation is precisely disclosed in `docs/FEATURE_PARITY.md` with the exact assertion
     text, the located root-cause file/phase, and — if one exists — a real upstream issue-tracker reference;
     `LOGCRASH-01` is left honestly Pending rather than forced
     (`kettle-testkit/.../KotlinLoggingRealLibraryConsumerProofTest.kt`).
**Plans**: 4 plans (sequential: 01 -> 02 -> 03 -> 04)

Plans:
- [x] 101-01-PLAN.md -- LOGCRASH-01 (SC1): RED-first regression fixture (`MutableObjectFixture`/`MixedMutableAndImmutableObjectFixture` in a new local `mutableObjectFixture` Gradle source set in kettle-tasty-emitter), a read-path baseline, 2 measured RED write-path crash tests, plus a permanent real-scalac object-body ground-truth assertion
- [x] 101-02-PLAN.md -- LOGCRASH-01 (SC2/SC3): the fix -- both locations together (`Scala3TreePickler.kt`'s `moduleClass` widened to pair a mutable value with a setter DEFDEF; `RuntimeBackingSpec.kt`'s `facadeForwarders` gains a matching setter forwarder), flipping 101-01's 2 RED tests to real value-asserted round trips
- [x] 101-03-PLAN.md -- LOGCRASH-01 (SC3): flips `KotlinLoggingRealLibraryConsumerProofTest.kt`'s `SetterGapProbe` from a compiler-crash tripwire to a real value assertion against the real, unmodified `kotlin-logging-jvm:8.0.4` jar
- [x] 101-04-PLAN.md -- Closing: fresh cache-cleared full-suite gate with cross-library behavior-change check and both Open-Question Scope Decisions, `docs/FEATURE_PARITY.md` disclosure, VALIDATION finalize, hand-ticked bookkeeping

### Phase 102: kotlinx-html — Package-Facade Merge Collision & Hyphen Sanitization

**Goal**: `kotlinx-html`'s own canonical receiver-lambda tag-builder DSL is reachable from Scala for its two
in-scope disclosed causes — the duplicate-toplevel-definition merge refusal, and the hyphenated-source-file
package-object name mismatch — without touching the already-tracked, explicitly out-of-scope `html`
default-argument-overload collision (`FIDELITY-01`).
**Depends on**: Phase 94; independent of Phases 95-101
**Requirements**: HTMLDSL-01, HTMLDSL-02
**Success Criteria** (what must be TRUE):
  1. Referencing any of the nearly-universally-duplicated tag names (e.g. `body`, `div`, `p`) against the
     real published `kotlinx-html-jvm:0.12.0` jar no longer triggers dotty's TASTY-unpickler toplevel-merge
     refusal (`Toplevel definition ... is defined in ... and also in ...`).
  2. The derived package-object backing class for a hyphenated Kotlin source file name is sanitized the same
     way kotlinc sanitizes it (hyphen to underscore, e.g. `Gen_consumer_tagsKt`), not the literal
     un-sanitized name, eliminating the `NoClassDefFoundError` at real JVM execution.
  3. A real Scala 3 consumer exercises kotlinx-html's own canonical receiver-lambda tag-builder DSL
     end-to-end (`createHTML().html { body { p { ... } } }`) against the real published jar, compiling under
     `-Werror` and executing correctly on a real JVM, both Scala matrix legs.
     (2026-10-20: single leg — `kettleScalaLtsVersion` and `kettleScalaLatestVersion` are both `3.9.0`.)
     Premise correction (2026-10-24, measured): the literal `createHTML().html { body { p { ... } } }`
     call shape is NOT reachable — it is blocked by `html`'s own block-overload collision, the out-of-scope
     default-argument collision named in SC4, generalized by a second, independent mechanism (Kettle derives
     a default-argument function's defaulted trailing parameters into ONE combined argument list, never two
     curried lists, so the curried call shape this criterion names resolves against the wrong-arity overload
     first). The underlying `body`/`div`/`p` resolution this criterion exists to demonstrate IS proven
     end-to-end, rooted at the generic `body` overload instead
     (`consumerFixtures/kotlinx-html-nested-chain-generic-body-root`, measured `true|true|true`); the
     html-rooted chain stays pinned as a tripwire on the newly-measured mechanism, not re-opening SC1's own
     fix.
  4. The already-tracked, explicitly out-of-scope `html` default-argument-overload collision (`FIDELITY-01`)
     is confirmed still present and still out of scope after this phase closes — not accidentally fixed
     (scope creep) and not regressed
     (`kettle-testkit/.../KotlinxHtmlRealLibraryConsumerProofTest.kt`).
**Plans**: 4 plans (01 and 02 in parallel in wave 1, then 03, then 04)

Plans:
- [x] 102-01-PLAN.md — HTMLDSL-02: `KFileDecl.facadeBaseName` sanitizes `-` to `_` like kotlinc (RED-first `KotlinDeclsTest`), and the hyphenated-facade `html(String, String)` fixture flips from a `NoClassDefFoundError` tripwire to a measured real-JVM result (`<html xmlns="en">wrapper</html>`, no residual gap)
- [x] 102-02-PLAN.md — HTMLDSL-01: new `mergeCrossFileToplevelCollisions` mapper pass co-locates every overload of a top-level name declared by several files of one package into one `$package` facade, keeping each overload's own JVM owner (RED-first `CrossFileToplevelMergeTest`, 10/10 green; measured bonus: also consolidates a real pre-existing Arrow `arrow.atomic` cross-file collision, disclosed not fixed in `ARROW-COVERAGE-BASELINE.md`)
- [x] 102-03-PLAN.md — HTMLDSL-01 proven end to end on the real jar: `body`/`div`/`p` resolve from one derived package object (`true|true|true`, new `kotlinx-html-nested-chain-generic-body-root` fixture), using Kettle's own measured single-argument-list call shape rather than a curried one; the pre-existing `NestedProbe`/`DivProbe` fixtures' own literal curried call shape still fails, re-pinned under a second, independent, newly-measured mechanism (generalizes FIDELITY-01, does not reopen it); new `kotlinx-html-generic-receiver-omitted-default-gap` isolates the separate generic-receiver `$default`-erasure gap; cross-library sweep found and fixed one real regression (Arrow's `flatMap` bridge now reads `EitherKt$package$`, not `Result$package$`)
- [x] 102-04-PLAN.md — Closing: whole-jar gate (sanitized names, single-host co-location, unchanged FIDELITY-01 count), fresh cache-cleared 7-module gate (`PHASE102-GATE: PASS`), disclosure docs, and HTMLDSL-01/HTMLDSL-02 bookkeeping

## Progress

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 89. Foundation, Candidate Lock & Harness | 2/2 | Complete | 2026-10-18 |
| 90. Sweep Wave 1 — JSON & Reflective-Construction Diversity | 6/6 | Complete | 2026-10-19 |
| 91. Sweep Wave 2 — Collections, Logging, HTML DSL & Reified-Generics Boundary | 5/5 | Complete | 2026-10-20 |
| 92. Sweep Wave 3 — Coroutines & Datetime Re-confirmation | 3/3 | Complete | 2026-10-20 |
| 93. Closing — Disclosure, Full Collision Check & Blanket Gate | 2/2 | Complete | 2026-10-20 |
| 94. Shared Test-Infra Resolution & Derived-Stdlib Self-Consistency | 3/3 | Complete | 2026-10-21 |
| 95. kotlinx-serialization-json — Json.Default Name-Collision Fix | 4/4 | Complete | 2026-10-22 |
| 96. kotlinx-serialization-json — Interface-Delegation Member Exposure | 4/4 | Complete | 2026-10-22 |
| 97. exposed-core — Dangling Nested-Type Reference Fixes | 7/7 | Complete | 2026-10-22 |
| 98. moshi-kotlin — Whole-Jar Derivation Robustness | 4/4 | Complete | 2026-10-23 |
| 99. kotlinx-collections-immutable — Supertype-Classifier Member Visibility | 4/4 | Complete | 2026-10-23 |
| 100. koin-core — Static-Only Object Runtime-Backing Forwarder | 7/7 | Complete | 2026-10-23 |
| 101. kotlin-logging — scalac Compiler-Crash Research & Fix/Disclosure | 4/4 | Complete | 2026-10-23 |
| 102. kotlinx-html — Package-Facade Merge Collision & Hyphen Sanitization | 4/4 | Complete | 2026-10-24 |
