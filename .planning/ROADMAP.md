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
- 🚧 **v2.5 Fidelity Gap Closure** — Phases 83-88 (roadmap created 2026-10-13; not yet
  started) — see the "v2.5 Fidelity Gap Closure" section at the end of this file's `## Phases`
  section for full phase details (not yet archived to its own `milestones/v2.5-ROADMAP.md`)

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

<details open>
<summary>🚧 v2.5 Fidelity Gap Closure (Phases 83-88) — ROADMAP CREATED 2026-10-13, NOT YET STARTED</summary>

**Goal:** Close deferred fidelity gaps recorded in `docs/FEATURE_PARITY.md`'s "Deferred (candidates for
future work)" table, across erasure/value-class gaps, default-argument gaps, and Arrow's `Raise` DSL. Full
scope: `.planning/REQUIREMENTS.md` (8 v1 requirements). Phase numbering continues from v2.4's Phase 82.

**Scope correction (2026-10-13, before any phase started):** This milestone originally scoped 16
requirements across 12 phases, drawn from the `project_kettle_v2_5_fidelity_gap_candidates` project memory.
Direct verification against the real codebase (production source, KDoc, and passing tests — not just
`docs/FEATURE_PARITY.md`'s own wording) found that memory, and the Deferred table it was built from, were
substantially stale: 6 of the 16 requirements were duplicates of work already shipped in v2.0 (Phases
58-62.2), 3 more needed narrowing to a real residual, 1 (`BOUNDS-02`) turned out blocked on an unreleased
upstream `scalac` fix rather than being a Kettle defect at all, and 1 (`FIDELITY-16`) turned out not to be
an engine gap at all (a documented Scala 3 language-syntax absence). `docs/FEATURE_PARITY.md` and
`REQUIREMENTS.md` were both corrected in the same pass — see `REQUIREMENTS.md`'s own Scope Note for the
full item-by-item accounting. This milestone now has 8 requirements across 6 phases (83-88), not 16/12.

**Grouping rationale** (confirmed against the real codebase, not assumed from requirement wording alone):
`VALCLASS-09` and `VALCLASS-11` share the exact same refusal mechanism (`Scala3TypeMapping.kt`'s
`unrepresentableConstruct`/`nestedValueClassChainHasInterfaceLevel`) and the same class-level own-type-
parameter guard in `KotlinToScala3Mapper.mapClassDef` — grouped as one phase (83). `VALCLASS-13` touches a
structurally different position (class-member/property/ctor-param, not a direct function parameter/return)
and is explicitly unmeasured rather than confirmed broken — kept its own phase (84) so its research can pin
the real residual without widening Phase 83's scope. `VARARG-02` and `ERASURE-02` were both found during
v2.4 Phase 82's Arrow sweep but read as different root causes (`VarargOverloadDisambiguation.kt`'s
bound-threading vs. `JvmDescriptors.kt`'s `REFERENCE_ALIASES` table) — kept as separate phases (85, 86).
`DEFARG-06` extends the existing default-argument-forwarding mechanism Phase 82 just touched — its own
phase (87). `RAISE-01` and `VALCLASS-12` are paired (88): both block the same real-world Arrow `Raise`-DSL
call sites, and `VALCLASS-12`'s own re-diagnosis may turn out to share `RAISE-01`'s `CONTEXT_RECEIVER_OR_
RAISE` root cause rather than being a second, independent fix — the phase's own research will confirm or
split this.

### Summary

- [x] **Phase 83: Value-Class Position Reach** - a value class in an `Any`-typed direct position, a fully
  constructible nullable value-class position, and a nested chain with an interface-implementing
  intermediate level are all consumable instead of refused
- [x] **Phase 84: Value-Class Member/Property/Ctor-Param Reach** - a value class used as a class-member,
  property, or constructor-parameter type is measured end-to-end and made consumable if genuinely refused
- [x] **Phase 85: Bounded Vararg Element Erasure** - a bounded type parameter used as a vararg element
  erases to its real bound instead of `Object`, unblocking Arrow's `Comparison.sort` family
- [x] **Phase 86: Nothing-to-Void Erasure** - `Nothing` erases to `java.lang.Void` wherever Kettle derives
  a `Nothing`-typed parameter or return, unblocking parts of Arrow's `Raise` DSL
- [x] **Phase 87: Default-Argument Arbitrary-Subset Omission** - an arbitrary, non-trailing, multi-
  parameter subset of defaults is omittable from a real Scala 3 caller
- [x] **Phase 88: Raise DSL & kotlin.Result Direct-Position Reach** - Arrow's `Raise` DSL is usable
  end-to-end against real published Arrow, and its `kotlin.Result`-direct-position call sites are
  re-diagnosed off the derivation skip list

### Phase Details

### Phase 83: Value-Class Position Reach

**Goal**: A `@JvmInline value class` reference in an `Any`-typed direct function position, a fully
constructible (not just resolvable) nullable value-class position, and a nested value-class chain with an
interface-implementing intermediate level are all consumable from a real Scala 3 caller instead of refused
with a located diagnostic.
**Depends on**: Nothing (first phase of the milestone)
**Requirements**: VALCLASS-09, VALCLASS-11
**Success Criteria** (what must be TRUE):
  1. A real Scala 3 consumer passes and receives a value class through an `Any`-typed direct function
     parameter/return, executing correctly on a real JVM.
  2. A real Scala 3 consumer CONSTRUCTS (not just resolves the type of) a nullable value-class position,
     executing correctly on a real JVM.
  3. A nested value-class chain with an interface-implementing intermediate level constructs and dispatches
     correctly from Scala on a real JVM.
  4. The `VALUE_CLASS` refusals covering these shapes are narrowed at their real, measured sites, each
     backed by its own regression fixture: SC1 at the function-level `kotlin.Any`/type-parameter-return
     guard in `KotlinToScala3Mapper.kt` (only the `kotlin.Any` half; a bare type-parameter return stays
     refused as a named residual); SC2 needs no engine change (it already worked — stale docs/KDoc
     corrected); SC3 at `Scala3TypeMapping.kt`'s `tableStakesValueClassUnderlying` plus the construction
     root-type sites (`KotlinToScala3Mapper.mapValueClassCompanion`, `RuntimeBackingSpec.valueClassConstructionSpec`),
     and — if a real-JVM measurement confirms the boxed positions work — `unrepresentableConstruct`/
     `unrepresentableReason`'s `nestedValueClassChainHasInterfaceLevel`. Zero regression to the
     already-shipped generic/non-primitive-underlying/standalone-nested/standalone-interface/`kotlin.Result`
     shapes (v2.0 Phase 62/62.2). *(Corrected 2026-10-13 from 83-RESEARCH.md: the original wording placed
     every refusal in `unrepresentableConstruct`; the SC1 refusal actually lives in `KotlinToScala3Mapper.kt`.)*
**Plans**: 3 plans

Plans:
- [x] 83-01-PLAN.md — SC1 `Any`-return guard narrowing (RED→GREEN) + SC2 nullable-construction regression test and stale-claim corrections (VALCLASS-09)
- [x] 83-02-PLAN.md — SC3 nested-chain root-type construction fix, 3 sites (RED→GREEN), incl. the un-scoped plain-nested construction case (VALCLASS-11)
- [x] 83-03-PLAN.md — boxed-position nested+interface narrowing (measured, with fallback), docs + disclosure, full two-leg phase gate (VALCLASS-11)

### Phase 84: Value-Class Member/Property/Ctor-Param Reach

**Goal**: A value class used as the type of a class member function parameter, a property, or a
constructor parameter is measured end-to-end against a real Scala 3 caller, and made consumable if the
measurement confirms a genuine refusal (today unmeasured, not confirmed broken).
**Depends on**: Nothing (independent of Phase 83; a structurally different position)
**Requirements**: VALCLASS-13
**Success Criteria** (what must be TRUE):
  1. A real Scala 3 consumer reads a property and calls a constructor typed with a value class, and
     separately calls a non-suspend class-member function taking a value-class parameter, each measured
     against a real JVM execution (not just that kotlinc compiles the host).
  2. Each measured shape that fails is backed by a located diagnostic and a regression fixture; each shape
     that the measurement finds already working is confirmed with its own regression test and removed from
     `docs/FEATURE_PARITY.md`'s Deferred table rather than left stale.
  3. `docs/FEATURE_PARITY.md` is updated with the measured, not assumed, boundary.
**Plans**: 4 plans

Plans:
- [x] 84-01-PLAN.md — opt-in value-class erasure for class/enum property and primary-ctor-param TASTY types; property read/write real-JVM proof; adjacent-shape sweep (VALCLASS-13)
- [x] 84-02-PLAN.md — new VALUE_CLASS_ERASURE_BRIDGE root-direct forwarder for an ordinary class member's kotlinc-mangled host; PlainAccessor mangled getter/setter fallback (VALCLASS-13)
- [x] 84-03-PLAN.md — widen kotlinc's private value-class-erased primary constructor (plain `new`, data-class `apply`/`copy`); delegated-property proof (VALCLASS-13)
- [x] 84-04-PLAN.md — docs to the measured boundary, single-leg closing gate, VALCLASS-13 tick (VALCLASS-13)

### Phase 85: Bounded Vararg Element Erasure

**Goal**: A bounded type parameter used as a `vararg` element type (e.g. Arrow's `Comparison.kt` `sort`
family) erases to its real bound instead of `Object`, so the derived facade forwarder resolves instead of
being skipped.
**Depends on**: Nothing (independent of Phases 83-84)
**Requirements**: VARARG-02
**Success Criteria** (what must be TRUE):
  1. A real Scala 3 consumer calls a Kotlin function with a bounded-type-parameter vararg element (Arrow's
     `Comparison.sort` family, or an equivalent fixture) using real `T*` call syntax, and it executes
     correctly on a real JVM.
  2. The forwarder's computed host descriptor matches kotlinc's real compiled descriptor
     (`[Ljava/lang/Comparable;`, not `[Ljava/lang/Object;`), confirmed via `javap` against real bytecode.
  3. Arrow's `Comparison.sort` family specifically is re-measured against real published Arrow and no
     longer appears in the derivation skip list.
  4. Zero regression to the already-shipped generic-array vararg mechanism (Phase 40) for unbounded element
     types.
**Plans**: 2 plans

Plans:
- [x] 85-01-PLAN.md — forward typeParamBounds into the Array-element recursion in JvmDescriptors.kt + mirrored JvmErasure.kt; RED-first unit cases; bounded-vararg varargFixture functions proven from a real Scala T* call on a real JVM (VARARG-02)
- [x] 85-02-PLAN.md — re-measure real arrow-core-jvm Comparison.sort skip + real consumer call, docs correction, single-leg closing gate, VARARG-02 tick (VARARG-02)

### Phase 86: Nothing-to-Void Erasure

**Goal**: `Nothing` erases to `java.lang.Void` wherever Kettle derives a `Nothing`-typed parameter or
return, matching kotlinc's own real erasure, instead of `scala.runtime.Nothing$`.
**Depends on**: Nothing (independent of Phases 83-85; a host-descriptor erasure fix, a different root
cause than Phase 85's vararg-bound erasure despite both surfacing in the same Arrow `Raise` DSL sweep)
**Requirements**: ERASURE-02
**Success Criteria** (what must be TRUE):
  1. A real Scala 3 consumer calls a Kotlin package-facade member whose signature includes a
     `Nothing`-typed parameter or return (Arrow's `Raise` DSL — `RaiseKt.getValue`/`RaiseContextualKt.raise`,
     or an equivalent fixture), and it executes correctly on a real JVM instead of the forwarder being
     skipped.
  2. The forwarder's HOST descriptor erases `Nothing` to kotlinc's real `Ljava/lang/Void;` while the
     Scala-facing FACADE descriptor keeps scalac's own `Lscala/runtime/Nothing$;` (bridged in the forwarder
     body), and the two scalac-side erasure tables (`kettle-mapper/JvmErasure.kt` and
     `kettle-tasty-emitter/JvmDescriptors.kt`) are confirmed in agreement by a test that pins them.
     *Premise correction (planner measurement, 2026-10-16):* the original wording ("both tables updated in
     sync" to `Void`) was measured insufficient. Flipping both `REFERENCE_ALIASES["scala.Nothing"]` rows
     removes the skip, but scalac 3.9.0 still links the Scala call site against `scala.runtime.Nothing$`
     (javap on `scala-library-3.9.0` `Predef.???`: `()Lscala/runtime/Nothing$;`), so the real call throws
     `NoSuchMethodError`. Both tables are correct for the scalac side; only the host descriptor was wrong.
  3. Arrow's `Raise` DSL call sites affected by this specific gap are re-measured against real published
     Arrow and no longer appear in the derivation skip list.
**Plans**: 2 plans

Plans:
- [x] 86-01-PLAN.md — kotlinc host-erasure mode (`Nothing` -> `Void`) in JvmDescriptors, host/facade split in descriptorsOf, CHECKCAST bridge in module-facade forwarders, scalac-side table-agreement test; RED-first unit cases; real kotlinc fixture proven from a real Scala call + reflective param-position call on a real JVM (ERASURE-02)
- [x] 86-02-PLAN.md — re-measure real arrow-core-jvm getValue/raise skips (and guard the 8 unrelated Raise-DSL skips), glue Raise helper + real Scala `raise` call, docs correction with measured residuals, single-leg closing gate, ERASURE-02 tick (ERASURE-02)

### Phase 87: Default-Argument Arbitrary-Subset Omission

**Goal**: An arbitrary, non-trailing, multi-parameter subset of a method or constructor's default-valued
parameters can be omitted via Scala named-argument syntax from a real Scala 3 caller — extending the
default-argument-forwarding mechanism Phase 82 just fixed a bug in.
**Depends on**: Nothing (independent of Phases 83-86)
**Requirements**: DEFARG-06
**Success Criteria** (what must be TRUE):
  1. A real Scala 3 consumer omits an arbitrary, non-trailing, multi-parameter subset (not just the
     existing trailing-run / single-non-trailing-drop cases) via Scala named-argument syntax, and the call
     executes correctly on a real JVM through a real forwarder (`RuntimeBackingSpec`/
     `DefaultForwarderRuntimeBacking`).
  2. Zero regression to the already-shipped trailing-run, single-non-trailing-drop, and `copy()`
     partial-application default-argument mechanisms.
  3. Arrow's `MemoizedDeepRecursiveFunction` fix from v2.4 Phase 82 stays green under the same mechanism
     after this phase's changes.
**Plans**: 3 plans

Plans:
- [x] 87-01-PLAN.md — mapper overload enumeration generalized (function + primary-constructor paths) to every non-empty subset of non-trailing defaults, optionally combined with a trailing suffix, under a 64-candidate budget with silent fallback; Result bridge-index reindex; stale "needs real default-getters" comments corrected; RED-first mapper cases (DEFARG-06)
- [x] 87-02-PLAN.md — real kotlinc -> Kettle -> scalac -> JVM proof of multi-parameter omission (function, instance method, constructor), RED on reverted mapper; SC2 regression sweep incl. copy(); Arrow MemoizedDeepRecursiveFunction (SC3); real-library DEFAULT_ARGUMENT diagnostic delta (DEFARG-06)
- [x] 87-03-PLAN.md — FEATURE_PARITY/SUPPORT docs narrowed to measured residuals (copy() still trailing + single drop), single-leg closing gate + evidence, VALIDATION Scope Decision, DEFARG-06 tick (DEFARG-06)

### Phase 88: Raise DSL & kotlin.Result Direct-Position Reach

**Goal**: Arrow's `Raise` DSL (`raise`, `ensure`, `recover`, context-parameter-based error handling) is
usable end-to-end from a real Scala 3 caller against real published Arrow, and its `kotlin.Result`-direct-
position call sites (already representable at the mapper level since v2.0 Phase 62.2) are re-diagnosed off
the derivation skip list.
**Depends on**: Nothing (independent of every other v2.5 phase). *(Corrected 2026-10-17 from 88-RESEARCH.md
plus a planner source read: the `CONTEXT_RECEIVER_OR_RAISE`/`isOutOfScope` gate is unreachable from both real
front ends, so this phase does not touch it. VALCLASS-12's real cause is distinct: the direct-position
`kotlin.Result` box bridge (`RuntimeBackingSpec.buildDirectBoxBridge`) drops a function's context parameters
and extension receiver from its descriptors, and `KotlinToScala3Mapper.kt` never marks a `kotlin.Result`
extension receiver as bridged.)*
**Requirements**: RAISE-01, VALCLASS-12
**Success Criteria** (what must be TRUE):
  1. A real Scala 3 consumer writes a `Raise`-DSL-based function (using `raise`/`ensure`) against real
     published Arrow and it executes correctly on a real JVM, producing the expected short-circuit/error
     value.
  2. A real Scala 3 consumer calls `recover` to handle a raised error and observes the correct recovered
     value on a real JVM.
  3. The `CONTEXT_RECEIVER_OR_RAISE` refusal in `KotlinToScala3Mapper.kt` no longer fires for the
     `Raise`-shaped parameter kind(s) this phase targets, confirmed by a regression fixture plus the
     real-Arrow re-measurement.
     *Premise correction (2026-10-17, 88-RESEARCH.md, measured): this refusal already never fires on any real
     derivation path (`skippedParameterKinds` is populated for no kind by either front end; zero hits in the
     real `arrow-core-jvm:2.2.3` derivation). SC3 is satisfied by a regression pin asserting zero such
     diagnostics, not by an engine change.*
  4. Arrow's `Raise`-DSL `kotlin.Result`-direct-position call sites (`RaiseKt.result`/`toResult`)
     specifically are re-measured against real published Arrow and confirmed no longer in the derivation
     skip list, with the root cause recorded (same mechanism as SC3, or a distinct one).
     *Root-cause note (2026-10-17, research + planner source read, confirmed by 88-02/88-03 measurement):
     a distinct mechanism from SC3. `result` already works through its direct box bridge; its skip entry is
     the always-failing duplicate ordinary-forwarder attempt. `toResult`/`ResultKt.flatMap` fail because the
     bridge drops the extension receiver from its descriptors; `RaiseContextualKt.bind` fails because a
     `kotlin.Result` receiver is never marked as bridged.*
**Plans**: 4 plans

Plans:
- [x] 88-01-PLAN.md — RAISE-01 validation, no engine change: real Scala `either`/`ensure`/`raise` (SC1) and `recover` (SC2) on a real JVM through the derived facade, SC3 zero-`CONTEXT_RECEIVER_OR_RAISE` regression pin, `result`/`context.result` proof, skip-marker split (RAISE-01, VALCLASS-12)
- [x] 88-02-PLAN.md — receiver-aware direct `kotlin.Result` box bridge: mapper marks a `Result` extension receiver, the bridge descriptors include context params and receiver, the always-failing duplicate ordinary-forwarder skip is suppressed; RED-first unit cases and a real kotlinc fixture proven on a real JVM (VALCLASS-12)
- [x] 88-03-PLAN.md — re-measured the real Arrow skip list after the fix (fresh, cache-cleared: 0 skips, all 8 pre-fix entries gone); real Scala `toResult` (both overloads) and `bind` (context + class-member) calls execute on a real JVM; `flatMap` runtime-backed but blocked from a real Scala call by an unrelated Scala 3 cross-file toplevel-name collision between `Either.kt`/`Result.kt`, recorded as a disclosed residual (VALCLASS-12)
- [x] 88-04-PLAN.md — docs correction (stale `Raise` DSL and `kotlin.Result` rows, Scala call-site guidance), single-leg closing gate, RAISE-01/VALCLASS-12 ticks, milestone-close note (RAISE-01, VALCLASS-12)

**Note from Phase 86:** the package-facade `Nothing`-to-`Void` erasure fix does not reach a Kotlin
class/interface member. A Scala type implementing Arrow's own `Raise<Error>` interface and overriding its
`raise(Error): Nothing` member still has no forwarder bridging the facade's `scala.runtime.Nothing$`-typed
override descriptor to kotlinc's real `java.lang.Void`-typed host method — measured, recorded in
`docs/FEATURE_PARITY.md`'s Known-gaps as a distinct, structurally different gap from the forwarder-descriptor
fix ERASURE-02 shipped. If this phase's own `Raise`-DSL usability goal needs a Scala type to implement
`Raise.raise` itself (rather than only calling the package-facade `raise`/`ensure`/`recover` helpers), this
phase's own research should re-measure and, if still broken, scope a fix for it explicitly.

### Progress

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 83. Value-Class Position Reach | 3/3 | Complete | 2026-10-16 |
| 84. Value-Class Member/Property/Ctor-Param Reach | 4/4 | Complete | 2026-10-16 |
| 85. Bounded Vararg Element Erasure | 2/2 | Complete | 2026-10-16 |
| 86. Nothing-to-Void Erasure | 2/2 | Complete | 2026-10-17 |
| 87. Default-Argument Arbitrary-Subset Omission | 3/3 | Complete | 2026-10-17 |
| 88. Raise DSL & kotlin.Result Direct-Position Reach | 4/4 | Complete | 2026-10-18 |

</details>
