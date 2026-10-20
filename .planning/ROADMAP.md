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
- 🚧 **v2.6 Community Build** — Phases 89-93 (phases 89-93 complete, pending independent verification and
  milestone archival)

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

**🚧 v2.6 Community Build (Phases 89-93) — IN PROGRESS**

Sweep 10 real, published, Maven-Central-popularity-selected Kotlin/JVM libraries — 8 genuinely new
(`kotlinx-serialization-json`, `jackson-module-kotlin`, `moshi-kotlin`, `exposed-core`,
`kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`, `koin-core`) plus 2 deliberate
re-confirmations under a harsher bar (`kotlinx-coroutines-core`, `kotlinx-datetime`) — through Kettle's real
production `DerivedJarAssembler`, each proven with a real `scalac` compile and a real, value-asserted JVM
smoke test on both Scala 3 matrix legs, or honestly disclosed Partial/Blocked per a 4-way failure taxonomy.
Findings are measured, not fixed: this milestone mirrors v2.4's Arrow sweep → v2.5 fix-milestone sequencing.

**Scope override — confirmed with the user 2026-10-18, stated here because it governs every sweep-wave
phase below:** this project's standing executor conventions (Rule 1, "a bug found mid-plan is in scope, fix
it"; Rule 3, "a blocking issue gets an auto-fix") are explicitly OVERRIDDEN for this milestone. Any real
Kettle engine gap found while deriving, compiling, or smoke-testing a swept library in Phases 90, 91, or 92
is NOT in scope to fix under Rule 1 or Rule 3 — it gets disclosed as a Known gap in `docs/FEATURE_PARITY.md`
and recorded in the owning phase's own closing evidence, exactly as the 4-way failure taxonomy requires, and
left for a dedicated future fix milestone. This is a deliberate, user-confirmed scope decision (matching
v2.4 → v2.5's precedent), not an oversight, and a plan-checker/executor encountering a real gap in Phases
90-92 must not silently fall back to the standing auto-fix convention.

**Grouping rationale:** Phase 89 is foundation-first and non-negotiable — without a locked candidate list,
a confirmed `-jvm`/variant-correct Maven coordinate per library, and one shared acceptance template, each
wave's plan would independently re-derive "how many assertions does this library need," producing an
inconsistent bar across 10 libraries (the research's own strongest, most convergent finding). The 8
genuinely-new libraries split into two 4-library waves by construct-category diversity, not alphabetically:
Wave 1 (Phase 90) is the JSON/reflective-construction/DSL cluster (`kotlinx-serialization-json`,
`jackson-module-kotlin`, `moshi-kotlin`, `exposed-core`) — the highest-defect-finding-potential picks,
proving the template works before committing to the rest. Wave 2 (Phase 91) is the remaining DSL/
reified-generics cluster (`kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`, `koin-core`),
deliberately keeping `koin-core`'s expected PARTIAL against Kettle's permanent `REIFIED_TYPE_PARAMETER`
boundary in its own wave so neither wave carries both worst-case wall-clock risk and worst-case rediagnosis
risk simultaneously. The 2 deliberate re-confirmations (`kotlinx-coroutines-core`, `kotlinx-datetime`) get
their own Wave 3 (Phase 92) rather than folding into Wave 1/2, because re-confirming already-proven ground
under a harsher bar is a different kind of risk (regression, not discovery) than the Tier-1 discovery waves,
and keeping it single-themed avoids conflating the two. This bounds the milestone to 5 phase closes total
(1 foundation + 3 sweep waves + 1 closing) — within the research's 4-6-phase bound and far below the 10+
phase closes a one-phase-per-library structure would cost, directly avoiding this project's single largest
recurring fixed cost (the full blanket gate).

- [x] **Phase 89: Foundation, Candidate Lock & Harness** - Lock the final 10-library list, confirm each
  resolves to its correct `-jvm`/variant-selected Maven artifact, and lock the shared acceptance
  template/failure taxonomy before any sweep wave starts.
- [x] **Phase 90: Sweep Wave 1 — JSON & Reflective-Construction Diversity** - `kotlinx-serialization-json`,
  `jackson-module-kotlin`, `moshi-kotlin`, `exposed-core` each derive, compile, and smoke-test (or are
  honestly disclosed) on both Scala 3 matrix legs.
- [x] **Phase 91: Sweep Wave 2 — Collections, Logging, HTML DSL & the Reified-Generics Boundary** -
  `kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`, `koin-core` each derive, compile, and
  smoke-test (or are honestly disclosed), with `koin-core`'s expected Partial precisely named.
- [x] **Phase 92: Sweep Wave 3 — Coroutines & Datetime Re-confirmation** - `kotlinx-coroutines-core` and
  `kotlinx-datetime` are re-measured under the harsher v2.6 bar against their current releases.
- [x] **Phase 93: Closing — Disclosure, Full Collision Check & Blanket Gate** - Every per-library finding is
  disclosed in `docs/FEATURE_PARITY.md`, a full 10-library cross-collision check runs, and the one reserved
  full blanket gate confirms zero regression.

### Phase 89: Foundation, Candidate Lock & Harness

**Goal**: The final 10-library candidate list is locked and every candidate's correct Maven Central
coordinate is confirmed resolvable, and one shared per-library acceptance template/harness mechanism exists,
before any sweep-wave phase starts.
**Depends on**: Nothing (first phase of the milestone)
**Requirements**: COMMUNITY-01, COMMUNITY-02
**Success Criteria** (what must be TRUE):
  1. The final 10-library list (8 genuinely new + 2 deliberate re-confirmations) is written down and
     cross-checked against the 7 libraries Kettle has already real-library-validated, with zero accidental
     overlap and zero wasted sweep slot.
  2. Each of the 10 candidates resolves to its correct `-jvm`/variant-selected Maven Central artifact via a
     real Gradle resolution spike (not a bare, hand-guessed GAV), with its full resolved Kotlin-metadata
     classpath (including transitive siblings) recorded.
  3. One shared acceptance template is written down and locked — the floor (real Gradle resolution, full
     derivation via the real production `DerivedJarAssembler`, >= 2 representative objects with >= 1
     through a companion/module-facade entry point, >= 2 value-asserted calls per object, both Scala 3
     matrix legs), the construct-category scaling rule, and the 4-way failure taxonomy (derivation crash /
     skip-at-call-site / compiles-but-throws-at-runtime / transitive-dependency failure) — and will govern
     every later sweep-wave phase without re-derivation.
  4. The Maven Central 429 mitigation (Phase 77's combined invocation + concurrency group + per-leg stagger)
     is confirmed reused verbatim in this milestone's harness, not reinvented.
  5. The explicit written override disabling this project's standing Rule-1/Rule-3 executor auto-fix
     convention for any gap found in swept-library code (stated above in this milestone's overview) is
     confirmed in place before Phase 90's plans are drafted.
**Plans**: 2 plans

Plans:
- [x] 89-01-PLAN.md — add the 9 missing candidate probes to kettle-testkit, run the 10-probe Gradle resolution spike, record the measured classpath manifest (89-RESOLUTION-EVIDENCE.md)
- [x] 89-02-PLAN.md — lock 89-ACCEPTANCE-TEMPLATE.md (coordinates, headline-jar-only scope decision, floor/scaling/taxonomy, Koin/Exposed decisions), cite the 429 mitigation and Rule-1/Rule-3 override, tick COMMUNITY-01/02

### Phase 90: Sweep Wave 1 — JSON & Reflective-Construction Diversity

**Goal**: `kotlinx-serialization-json`, `jackson-module-kotlin`, `moshi-kotlin`, and `exposed-core` each
derive through the real production pipeline and get a real, value-asserted JVM smoke test on both Scala 3
matrix legs, or an honest Partial/Blocked disclosure per the 4-way failure taxonomy.
**Depends on**: Phase 89 (needs the locked candidate list, template, and harness)
**Requirements**: COMMUNITY-03, COMMUNITY-04, COMMUNITY-05, COMMUNITY-06
**Scope note**: per this milestone's explicit, user-confirmed scope override (stated in the milestone
overview above), any real engine gap found while deriving/smoke-testing any of this wave's four libraries is
disclosed as a Known gap in `docs/FEATURE_PARITY.md` and this phase's own closing evidence — it is NOT
Rule-1/Rule-3 bug-in-scope, and must not be fixed inline.
**Success Criteria** (what must be TRUE):
  1. `kotlinx-serialization-json`'s sealed-class polymorphic JSON serialization derives via the real
     `DerivedJarAssembler` and a real, value-asserted JVM smoke test passes against the real published jar
     on both Scala 3 matrix legs, or is disclosed Partial/Blocked per the 4-way taxonomy.
  2. `jackson-module-kotlin`'s reflection-driven, default-argument-aware data class construction derives and
     passes the same real smoke-test bar, or is disclosed the same way.
  3. `moshi-kotlin`'s independent reflective JSON construction strategy derives and passes the same real
     smoke-test bar, or is disclosed the same way.
  4. `exposed-core`'s delegated-property DSL, receiver-lambda DSL, and operator overloading derive and pass
     the same real smoke-test bar with zero live-database dependency needed, or is disclosed the same way.
  5. A cross-library integration/collision check across this wave's four derived jars confirms zero
     package-namespace collision, or finds and discloses one.
**Plans**: 6 plans

Plans:
- [x] 90-01-PLAN.md — add the plain-kotlinc reflectiveTargetFixture (sealed Shape hierarchy, Widget/Gadget data classes with defaults), wire it into kettle-testkit, measure kotlin-reflect metadata compatibility
- [x] 90-02-PLAN.md — exposed-core: derive + value-asserted Scala DSL smoke test (Table/columns, eq, + operator, QueryBuilder receiver lambda); delegated-property DSL recorded as a scope note
- [x] 90-03-PLAN.md — kotlinx-serialization-json: derive + sealed polymorphic JSON via hand-written Scala KSerializers (no compiler plugin)
- [x] 90-04-PLAN.md — jackson-module-kotlin: derive + default-aware reflective construction via jacksonObjectMapper()/KotlinModule.Builder; reified readValue<T> family disclosed
- [x] 90-05-PLAN.md — moshi-kotlin: derive + KotlinJsonAdapterFactory (com.squareup.moshi.kotlin.reflect) reflective construction
- [x] 90-06-PLAN.md — cross-library collision check, kettle-testkit gate with attribution, 90-GATE-EVIDENCE.md, FEATURE_PARITY Known gaps, tick COMMUNITY-03..06

### Phase 91: Sweep Wave 2 — Collections, Logging, HTML DSL & the Reified-Generics Boundary

**Goal**: `kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`, and `koin-core` each derive and
get a real smoke test on both Scala 3 matrix legs, or an honest disclosure — with `koin-core` specifically
expected to land Partial/refused against Kettle's permanent `REIFIED_TYPE_PARAMETER` boundary, disclosed
precisely rather than forced to a false Pass.
**Depends on**: Phase 89 (needs the locked candidate list, template, and harness); independent of Phase 90
**Requirements**: COMMUNITY-07, COMMUNITY-08, COMMUNITY-09, COMMUNITY-10
**Scope note**: per this milestone's explicit, user-confirmed scope override (stated in the milestone
overview above), any real engine gap found while deriving/smoke-testing any of this wave's four libraries —
including `koin-core`'s expected reified-generics refusals — is disclosed as a Known gap in
`docs/FEATURE_PARITY.md` and this phase's own closing evidence; it is NOT Rule-1/Rule-3 bug-in-scope, and
must not be fixed inline.
**Success Criteria** (what must be TRUE):
  1. `kotlinx-collections-immutable`'s persistent-collection builder DSLs derive and pass the real
     smoke-test bar on both Scala 3 matrix legs, or are disclosed Partial/Blocked.
  2. `kotlin-logging`'s reified-inline-function boundary probe derives and passes the real smoke-test bar,
     or is disclosed, with any reified-generics refusal named precisely.
  3. `kotlinx-html`'s receiver-lambda DSL derives and passes the real smoke-test bar, or is disclosed.
  4. `koin-core` is measured end-to-end and its outcome — expected Partial/refused, not a clean Pass — is
     disclosed precisely, with the exact refused call sites named against Kettle's permanent
     `REIFIED_TYPE_PARAMETER` boundary.
  5. A cross-library integration/collision check across this wave's four derived jars confirms zero
     package-namespace collision, or finds and discloses one.
**Plans**: 5 plans

Plans:
- [x] 91-01-PLAN.md — kotlinx-collections-immutable: derive + value-asserted Scala smoke test (persistentListOf vararg, .builder()/.build(), .mutate{}, persistentMapOf/put)
- [x] 91-02-PLAN.md — kotlin-logging: derive + re-confirm the real jar's zero-reified surface + value-asserted Scala smoke test (KotlinLogging.logger(String)/logger{} lambda-class-name resolution)
- [x] 91-03-PLAN.md — kotlinx-html: derive + value-asserted Scala smoke test (createHTML().html { body { p { ... } } } receiver-lambda chain, classes:String?/createHTML default-argument forwarders)
- [x] 91-04-PLAN.md — koin-core: add the plain-kotlinc koinModuleFixture glue fixture (real single<T>{} DSL registration) + derive + value-asserted Scala smoke test of the non-reified startup/retrieval surface + pin all seven reified refusals by exact name
- [x] 91-05-PLAN.md — cross-library collision check, kettle-testkit gate with attribution, 91-GATE-EVIDENCE.md, FEATURE_PARITY Known gaps (including koin-core's seven refusals), tick COMMUNITY-07..10

### Phase 92: Sweep Wave 3 — Coroutines & Datetime Re-confirmation

**Goal**: `kotlinx-coroutines-core` and `kotlinx-datetime` — both already real-library-validated in prior
milestones — are re-measured against their current releases under v2.6's harsher, value-asserted smoke-test
bar, confirming existing coverage still holds or disclosing precisely what has drifted.
**Depends on**: Phase 89 (needs the locked candidate list, template, and harness); independent of Phases
90-91
**Requirements**: COMMUNITY-11, COMMUNITY-12
**Scope note**: per this milestone's explicit, user-confirmed scope override (stated in the milestone
overview above), any real engine gap or regression found while re-measuring either library is disclosed as
a Known gap in `docs/FEATURE_PARITY.md` and this phase's own closing evidence; it is NOT Rule-1/Rule-3
bug-in-scope, and must not be fixed inline.
**Success Criteria** (what must be TRUE):
  1. `kotlinx-coroutines-core` gets a real, value-asserted JVM call through `kettle-coroutines-runtime`
     (not just a derivation-succeeds check), confirming the existing coroutines bridge still makes it
     meaningfully consumable on both Scala 3 matrix legs, or discloses precisely what regressed.
  2. `kotlinx-datetime` is re-measured against its current, API-drifted release (`Instant`/`Clock` moved
     toward `kotlin.time` since Kettle's v1.4/v1.5 measurement), confirming the already-shipped coverage
     still holds or disclosing precisely what has drifted.
  3. A cross-library integration/collision check across this wave's two derived jars confirms zero
     package-namespace collision, or finds and discloses one.
**Plans**: 3 plans

Plans:
- [x] 92-01-PLAN.md — kotlinx-coroutines-core: reconcile the kotlinxCoroutinesCore version-catalog pin to 1.11.0 and re-confirm kettle-coroutines-runtime's existing 5-file real-value-asserted suite with zero regression
- [x] 92-02-PLAN.md — kotlinx-datetime: extend KotlinxDatetimeConsumerProofTest.kt with a real, value-asserted kotlin.time.Instant/Clock construction round trip, resolving the mangled-method reachability open question
- [x] 92-03-PLAN.md — cross-library collision check, dual kettle-testkit/kettle-coroutines-runtime gate with attribution, 92-GATE-EVIDENCE.md, FEATURE_PARITY Known gaps, tick COMMUNITY-11..12

### Phase 93: Closing — Disclosure, Full Collision Check & Blanket Gate

**Goal**: Every per-library finding from the three sweep waves lands in `docs/FEATURE_PARITY.md` as a Known
gap, a full cross-sweep collision check runs across all 10 derived libraries together, and the one blanket
gate reserved for this milestone confirms zero regression.
**Depends on**: Phases 90, 91, 92 (needs every wave's findings)
**Requirements**: COMMUNITY-13
**Success Criteria** (what must be TRUE):
  1. Every skip, Partial, or Blocked outcome from COMMUNITY-03 through COMMUNITY-12 is disclosed in
     `docs/FEATURE_PARITY.md` as a Known gap row — none fixed inline, per this milestone's explicit scope
     override.
  2. A dedicated cross-library integration/collision check spanning ALL 10 of this milestone's derived
     libraries together (not just within a single wave) confirms zero package-namespace collision, or finds
     and discloses one — mirroring the already-confirmed, repeatable Arrow/http4k collision failure mode.
  3. One full blanket-gate run, reserved for this phase only (not run per-wave), confirms zero regression
     across the whole milestone's diff.
  4. Zero Kettle engine fix exists anywhere in this milestone's diff for any gap found during Phases
     90-92 — every finding is disclosure-only, confirmed by inspection of the milestone's own commit range.
**Plans**: 2 plans

Plans:
- [x] 93-01-PLAN.md — disclosure re-confirmation (FEATURE_PARITY.md completeness cross-check against Phases 90-92's own evidence) + AllLibrariesCollisionTest.kt (all 9 non-aborting derivable libraries on one shared classpath)
- [x] 93-02-PLAN.md — full blanket gate (./gradlew build --continue), corrected two-step zero-engine-fix verification across the whole milestone range, tick COMMUNITY-13, close the phase

## Progress

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 89. Foundation, Candidate Lock & Harness | 2/2 | Complete | 2026-10-18 |
| 90. Sweep Wave 1 — JSON & Reflective-Construction Diversity | 6/6 | Complete | 2026-10-19 |
| 91. Sweep Wave 2 — Collections, Logging, HTML DSL & Reified-Generics Boundary | 5/5 | Complete | 2026-10-20 |
| 92. Sweep Wave 3 — Coroutines & Datetime Re-confirmation | 3/3 | Complete | 2026-10-20 |
| 93. Closing — Disclosure, Full Collision Check & Blanket Gate | 2/2 | Complete | 2026-10-20 |
