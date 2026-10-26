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
- 🚧 **v2.8 kotlinx-html/kotlinx-datetime Residual Gap Fixes** — Phases 103-107 (in progress)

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

### 🚧 v2.8 kotlinx-html/kotlinx-datetime Residual Gap Fixes (In Progress)

**Milestone Goal:** Fix the 5 real engine gap residuals disclosed (not fixed) during v2.7's own phase
closures — mirroring the v2.6-sweep → v2.7-fix sequencing one level deeper, since Phase 102 itself disclosed
these as its own explicit Scope Decisions rather than folding them into HTMLDSL-01/02.

**Phase grouping rationale (checked against the real source, not assumed):** a direct read of
`RuntimeBackingSpec.buildDefaultForwarder`/`JvmDescriptors.kt`/`JvmErasure.kt` (kettle-tasty-emitter/
kettle-mapper) and `KotlinToScala3Mapper.mergeCrossFileToplevelCollisions` before roadmapping confirmed
HTMLDSL-03/HTMLDSL-05/HTMLDSL-06 share NO common mechanism, so each gets its own single-themed phase instead
of being combined (mirroring this project's v2.4/v2.7 precedent of independently-diagnosed bugs as
independent phases): HTMLDSL-03's root cause is `buildDefaultForwarder` never threading a `typeParamBounds`
map through its `JvmDescriptors.descriptorOf`/`methodDescriptor` calls, so a generic receiver's own bounded
type parameter erases to `Object` instead of its `TagConsumer` bound when computing the `$default` descriptor
used to locate/verify the real compiled host method; HTMLDSL-05 is `mergeCrossFileToplevelCollisions`'s own
deliberate val/def refusal, a structurally different mapper pass; HTMLDSL-06's own root cause is left for its
own phase's research step (explored, never fixed, by Phase 102 — unexplored at code level by this roadmap).
Phases are ordered narrowest-and-already-root-caused first, through the two deliberately research-gated
phases last (HTMLDSL-04's engine-wide curried-call-shape risk, DATETIME-01's genuinely unmeasured
reachability) — mirroring Phase 101's research-first discipline, not a generic feature-phase template. No
phase technically depends on another (all 5 are independent real-engine fixes/measurements with no shared
prerequisite found in the code); Phases 106/107 are placed last by deliberate risk-based sequencing only.

- [x] **Phase 103: kotlinx-html — Generic-Receiver Default-Bridge Erasure Fix** (completed 2026-10-24) -
  `html`/`body`/`div`/`p`/`htmlObject`/`htmlVar`'s `$default` bridges resolve instead of being skipped, by
  threading the generic receiver's own `TagConsumer` bound through the `$default` descriptor computation
  instead of erasing it to `Object`.
- [x] **Phase 104: kotlinx-html — HTML-Receiver Constructor Parameter Mismatch Fix** (completed 2026-10-24) -
  A directly-constructed `HTML` receiver can reach `body` and the rest of the tag-builder DSL, because the
  derived constructor's own second parameter carries its real `TagConsumer`-parameterized type instead of a
  bare, unparameterized one.
- [x] **Phase 105: kotlinx-html — Property/Function Name-Split Resolution or Disclosure** (completed 2026-10-25) -
  A name colliding between a top-level property and a top-level function across files now genuinely merges
  (property's getter coexists with every differently-aritied function overload); only a genuinely same-arity
  (zero-argument) overload is a permanent Scala-side limitation, skipped and disclosed with a corrected
  diagnostic. Measured to reach two real libraries beyond the synthetic fixture (`ktor-client-core`'s `SSE`,
  merged; `kotlinx-serialization-core`'s `EmptySerializersModule`, narrowed to its zero-argument residual).
- [x] **Phase 106: kotlinx-html — `html`/FIDELITY-01 Curried-Call-Shape Mechanism (Research-Gated)** (completed 2026-10-26) - The
  mapper's own default-argument-overload derivation shape (flat single-combined-argument-list, never two
  curried lists) is fixed so the library's own canonical curried call shape resolves — or, if measurement
  shows the real fix is materially larger than this milestone's scope, narrowed and disclosed rather than
  forced.
- [x] **Phase 107: kotlinx-datetime/ktor-client-core — `UtcOffset`/`HttpClient` Reachability (Research-First)** (completed 2026-10-26) -
  `UtcOffset`'s producing factory and `HttpClient`'s co-located-name reachability were measured for the
  first time against the real published jars and disclosed as confirmed non-defects: `UtcOffset`'s four
  arities run end to end; `HttpClient`'s engine-factory overload is proven, and its two other overloads are
  blocked by the already-disclosed invariant star-projection limit, not by a name collision.

### Phase 103: kotlinx-html — Generic-Receiver Default-Bridge Erasure Fix

**Goal**: A generic-receiver kotlinx-html tag-builder function's defaulted trailing parameters (`html`/
`body`/`div`/`p`/`htmlObject`/`htmlVar`) resolve their real compiled `$default` bridge method instead of
being skipped, because the bridge's own JVM descriptor now erases the receiver's bounded type parameter to
its real bound (`TagConsumer`) instead of `java.lang.Object`.
**Depends on**: Nothing (first phase of the milestone; independent fix, narrowest scope, already root-caused
at the code level during roadmapping)
**Requirements**: HTMLDSL-03
**Success Criteria** (what must be TRUE):
  1. A RED-first regression-test fixture (a generic-receiver default-argument function with a bounded type
     parameter referenced by another parameter or by the receiver itself) demonstrates the `$default` skip
     before the fix and resolves correctly after it.
  2. A fresh, cache-cleared derivation of the real, unmodified `kotlinx-html-jvm:0.12.0` jar shows
     `skipped=0` `$default` entries for `html`/`body`/`div`/`p`/`htmlObject`/`htmlVar` (previously
     `skipped=2` each, per `102-GATE-EVIDENCE.md`'s own Scope Decision).
  3. A real Scala 3 caller invokes at least one of these tag-builder functions while omitting a defaulted
     trailing parameter, compiling under `-Werror` and executing on a real JVM with an asserted measured
     value, against the real published jar.
  4. A fresh run of the existing kotlinx-html/kotlinx-datetime/Arrow/http4k default-forwarder-dependent test
     suites shows zero new regressions.
**Plans**: 3 plans

Plans:
- [x] 103-01-PLAN.md — RED-first unit tests, then thread typeParamBounds through all five descriptor calls in buildDefaultForwarder
- [x] 103-02-PLAN.md — Real-jar proof: whole-jar gate flipped to no-skip, real Scala caller omitting trailing defaults, end-to-end RED
- [x] 103-03-PLAN.md — Fresh cache-cleared 7-module gate, cross-library $default diff, disclosure doc, bookkeeping

### Phase 104: kotlinx-html — HTML-Receiver Constructor Parameter Mismatch Fix

**Goal**: A directly-constructed `HTML` receiver (not obtained via `createHTML()`) can reach `body` and the
rest of the tag-builder DSL, because the derived `HTML` constructor's own second parameter carries its real
`TagConsumer[String]`-shaped type instead of a bare, unparameterized `TagConsumer`.
**Premise correction (2026-10-24, measured):** `javap -v` on the real jar shows the parameter's declared type is
the star projection `TagConsumer<*>`, not `TagConsumer<String>`; `TagConsumer<String>` is the value a caller
passes. Root cause (104-RESEARCH.md): both producer-side extractors (`MetadataTypeMapper.classifierRef`,
`IrModuleExtractor`'s `IrType.toKotlin`) drop a star argument, so the reference reaches the pickler unapplied. The
fix keeps the slot as `Any` (covariant, bounded only by `Any`) or `Nothing` (contravariant), so the parameter
derives as `TagConsumer[Any]`, which a covariant `TagConsumer[String]` satisfies; invariant stars, explicitly
bounded covariant stars and `kotlin`/`kotlin.*` targets stay dropped and are disclosed as residuals.
**Depends on**: Nothing (independent of Phase 103; may land in either order — no shared file or mechanism
found between the two during roadmapping)
**Requirements**: HTMLDSL-06
**Success Criteria** (what must be TRUE):
  1. The exact root cause of the derived constructor parameter's type is confirmed by direct measurement
     (which mapper/pickler step drops the type argument), not assumed from Phase 102's own exploratory note.
  2. A RED-first regression fixture directly constructing `HTML(...)` and calling `.body { ... }` fails
     before the fix (the measured type-mismatch compile error) and compiles + executes correctly after it.
  3. A real Scala 3 consumer reaches `body` via a directly-constructed `HTML` receiver end to end — real
     compile under `-Werror`, real JVM execution with an asserted value — against the real published
     `kotlinx-html-jvm:0.12.0` jar.
  4. A fresh run of the existing kotlinx-html consumer-proof suite and the broader generic-constructor-
     parameter test coverage shows zero regressions.
**Plans**: 4 plans

Plans:
- [x] 104-01-PLAN.md — RED-first: star-projected coreFixture use sites + failing extraction tests on both producer paths; plain-JVM lifecycle probe; real-jar and core consumer fixtures pinned as measured compile-error tripwires
- [x] 104-02-PLAN.md — GREEN fix: shared star-substitution rule in kettle-model, applied in MetadataTypeMapper and IrModuleExtractor (parity + Kotlin-line compile check)
- [x] 104-03-PLAN.md — Real-jar/real-JVM proof: flip both tripwires in place to measured successes; fresh kotlinx-html proof suite
- [x] 104-04-PLAN.md — Closing gate (fresh 7-module + Kotlin lines, cross-library reach), FEATURE_PARITY disclosure, VALIDATION, bookkeeping

### Phase 105: kotlinx-html — Property/Function Name-Split Resolution or Disclosure

**Goal**: A name colliding between a top-level property and a top-level function across two files of the
same package is either genuinely merged into one callable derived object, or confirmed as a permanent
Scala-side limitation (Scala cannot hold both a `val` and a `def` of one name in one object) and disclosed as
such, rather than left as a silent, unexplained refusal.
**Depends on**: Nothing (independent of Phases 103-104; `mergeCrossFileToplevelCollisions`'s val/def refusal
is a structurally different mapper-pass branch from either)
**Requirements**: HTMLDSL-05
**Success Criteria** (what must be TRUE):
  1. Research directly measures whether any Scala 3 mechanism (e.g. an eta-expanded/apply-shaped member, a
     synthetic wrapper) could let one derived object expose both a property-shaped and a function-shaped
     member of the same name, producing a written verdict (fixable vs. permanent limitation) before any
     production code change.
  2. If fixable: a regression fixture with a top-level property and a top-level function of the same name,
     declared across two files, resolves both members from the one derived object — real compile + real JVM
     execution, against a regression fixture (and the real published jar if a real kotlinx-html call site
     exercises this shape).
  3. If not fixable: the exact measured reasoning is recorded in `docs/FEATURE_PARITY.md` (or equivalent) as
     a confirmed permanent Scala-side limitation, and the existing refusal diagnostic is regression-tested to
     stay in place, not silently left undocumented.
     Premise correction (2026-10-24, measured by `105-RESEARCH.md` with real `scalac 3.9.0` compiles, a real
     JVM run and `javap -p`): one Scala 3 object CAN hold `val bar: Int` and `def bar(x: String): Boolean`
     together (two ordinary JVM overloads, `bar()I` and `bar(Ljava/lang/String;)Z`); the only genuine clash is a
     function overload that ALSO takes no arguments (same erased signature `bar()` as the getter, Dotty E120
     "Conflicting definitions"). The phase therefore lands BOTH outcomes: SC2 for every differently-aritied
     pairing (merged), SC3 narrowed to the zero-argument pairing only (that one function overload skipped
     with a corrected, located diagnostic; the property kept). The goal's parenthetical "Scala cannot hold
     both a `val` and a `def` of one name in one object" is the falsified premise, not the measured boundary.
     No real `kotlinx-html` call site exercises either shape (exhaustive `javap -p` sweep of all 28
     `kotlinx.html.*Kt` facades), so SC2's real-jar clause does not apply; a synthetic two-file plain-kotlinc
     fixture carries the real compile + JVM proof.
  4. The existing `mergeCrossFileToplevelCollisions` test suite and the kotlinx-html consumer-proof suite
     show zero regressions in a fresh run.
**Plans**: 2 plans

Plans:
- [x] 105-01-PLAN.md — RED-first mapper and real two-file fixture tests, then the overload-key-based property/function merge in `mergeCrossFileToplevelCollisions` (zero-argument clash skipped with a corrected diagnostic)
- [x] 105-02-PLAN.md — Fresh cache-cleared module gate, cross-library reach measurement, `docs/` disclosure correction, VALIDATION finalization and bookkeeping (ticks HTMLDSL-05)

### Phase 106: kotlinx-html — `html`/FIDELITY-01 Curried-Call-Shape Mechanism (Research-Gated)

**Goal**: Kettle's default-argument-overload derivation shape (currently always flat-arity overloads sharing
ONE combined argument list, never two curried lists) either genuinely supports a Scala-callable
two-curried-list shape so the library's own canonical curried call syntax resolves for `html` and every
duplicated tag name, or — if measurement shows the real fix is materially larger than this milestone's scope
— the scope is narrowed and the remainder precisely disclosed, mirroring Phase 101's research-first
discipline (treat this as a hypothesis to verify, not a guaranteed fix, per `REQUIREMENTS.md`'s own framing).
**Depends on**: Nothing (independent of Phases 103-105 — no code dependency found; placed after the other
three kotlinx-html phases purely by deliberate risk-based sequencing, since a fix here touches the mapper's
own default-argument-overload derivation shape engine-wide, not just kotlinx-html)
**Requirements**: HTMLDSL-04
**Success Criteria** (what must be TRUE):
  1. A dedicated research step measures the real blast radius of changing the overload-derivation shape
     across every existing default-argument-overload consumer (kotlinx-html, kotlinx-datetime, Arrow,
     http4k, etc.), producing a written verdict (full fix / narrower partial fix / disclosed non-fix) before
     any production code change.
  2. If a fix is attempted: the library's own canonical curried call shape (e.g. nested receiver-lambda calls
     like `createHTML().html { body { p { ... } } }`) resolves correctly for `html` and at least one
     duplicated tag name, compiling under `-Werror` and executing on a real JVM against the real published
     `kotlinx-html-jvm:0.12.0` jar.
  3. If scope is narrowed instead of fully fixed: the narrower fix's exact boundary (which shapes now work,
     which still don't) is precisely stated and disclosed in `docs/FEATURE_PARITY.md`, not silently rounded
     up to a full fix.
  4. A fresh run of every existing default-argument-overload consumer across the whole suite (kotlinx-html's
     own fixtures, kotlinx-datetime's `atStartOfDayIn`/`toInstant`, Arrow's and http4k's default-argument
     surfaces) shows zero regressions.
  5. The pre-existing `kotlinx-html-nested-body-toplevel-collision` tripwire fixture and the
     `kotlinx-html-block-overload-gap` FIDELITY-01 guard are either flipped green (if genuinely fixed) or
     re-confirmed still red with an updated, accurate disclosure of exactly why.
  Planning measurement (2026-10-25, recorded at the top of `106-RESEARCH.md`): verdict **narrower partial fix**.
  Flat overloads that keep a defaulted function-typed last parameter (Kotlin's trailing-lambda shape) fix the bare-block
  call for `html` too (prototype on the real jar: `<html>x</html>`, nested chain renders). The explicit-argument-plus-
  braces two-list shape is disclosed, not fixed: a curried def is `[E120] Double definition` next to the flat one, and
  replacing the flat def breaks every flat call.
**Plans**: 4 plans

Plans:
- [x] 106-01-PLAN.md — RED mapper contract for trailing-block overloads plus controls; RED whole-jar block-only host methods
- [x] 106-02-PLAN.md — RED end-to-end: trailingBlockFixture generality probe, SC2 nested bare chain, lone-null ambiguity pin
- [x] 106-03-PLAN.md — GREEN mapper fix (trailing-block overloads, declared-first collision precedence) and tripwire flips/re-pins
- [x] 106-04-PLAN.md — Fresh gate, cross-library reach, narrowed-scope disclosure docs, VALIDATION, bookkeeping

### Phase 107: kotlinx-datetime/ktor-client-core — `UtcOffset`/`HttpClient` Reachability (Research-First)

**Goal**: kotlinx-datetime's `UtcOffset` and ktor-client-core's `HttpClient` co-located-name reachability —
never measured by any prior phase — is measured for the first time against the real published jars, and
either a real, tractable gap is fixed, or the finding is disclosed as a confirmed non-defect.
**Depends on**: Nothing (independent of every kotlinx-html phase; placed last — a different library area
entirely, and this milestone's lowest-confidence scope per `REQUIREMENTS.md`'s own framing)
**Requirements**: DATETIME-01
**Success Criteria** (what must be TRUE):
  1. Research directly measures, against the real published `kotlinx-datetime-jvm` and `ktor-client-core`
     jars, whether any real call site exists or can be constructed for `UtcOffset`'s producing factory and
     for `HttpClient`, producing a written verdict before any fix is attempted.
  2. If a real, tractable gap is found: a RED-first regression fixture exercises the specific blocked call
     site, and a real Scala 3 consumer compiles under `-Werror` and executes on a real JVM against the real
     published jar with an asserted value after the fix.
  3. If no real call site is blocked: the finding is disclosed as a confirmed non-defect with the exact
     measurement recorded (e.g. no derived `$package$` class exposes a callable `UtcOffset(...)` factory at
     all), not silently dropped.
     Outcome (2026-10-26): confirmed non-defect for both, recorded in 107-GATE-EVIDENCE.md.
  4. A fresh run of `KotlinxDatetimeConsumerProofTest`/`KtorClientCoreRealLibraryConsumerProofTest` (or
     equivalent) and the broader KMP-related test suites shows zero regressions.
**Plans**: 2 plans

Plans:
- [x] 107-01-PLAN.md — GREEN-first UtcOffset arity fixture + skip-list pin + Resolved KDoc note; HttpClient engine-factory fixture + two star-projection tripwires (no production code)
- [x] 107-02-PLAN.md — fresh worktree-isolated sweep + testkit module gate with base attribution, confirmed non-defect disclosure in docs, VALIDATION + bookkeeping

## Progress

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 103. kotlinx-html — Generic-Receiver Default-Bridge Erasure Fix | 3/3 | Complete | 2026-10-24 |
| 104. kotlinx-html — HTML-Receiver Constructor Parameter Mismatch Fix | 4/4 | Complete | 2026-10-24 |
| 105. kotlinx-html — Property/Function Name-Split Resolution or Disclosure | 2/2 | Complete | - |
| 106. kotlinx-html — html/FIDELITY-01 Curried-Call-Shape Mechanism (Research-Gated) | 4/4 | Complete | 2026-10-26 |
| 107. kotlinx-datetime/ktor-client-core — UtcOffset/HttpClient Reachability (Research-First) | 2/2 | Complete | 2026-10-26 |
