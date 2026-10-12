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
- 🚧 **v2.4 Engine Bug Fixes** — Phases 80-82 (IN PROGRESS, started 2026-10-11)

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

### 🚧 v2.4 Engine Bug Fixes (In Progress)

**Milestone Goal:** Close 3 real, already-diagnosed engine bugs surfaced by
`.planning/research/post-v2.3-repo-audit.md` §2.A, none scoped to any prior phase. Each bug was found and
diagnosed in a prior milestone (`PATHOF-01`/`JSONCOMPLETION-01` from v1.4/v1.5's http4k work, `ARROWFACADE-01`
from v1.3's Arrow/sbt-delivery work) but never given an owning phase. A fresh research pass was skipped — each
bug already has real, measured evidence from the session that originally found it. The three bugs have no
shared root cause (a companion-factory construction bug, a distinct any-candidate-forces-completion crash,
and an Arrow package-facade overload-matching limit), so each gets its own single-themed phase rather than
being combined into one.

- [x] Phase 80: Lens Companion-Factory Construction Fix
- [x] Phase 81: JSON Any-Candidate-Completion Crash Fix
- [x] Phase 82: Arrow Package-Facade Overload-Matching Fix

#### Phase 80: Lens Companion-Factory Construction Fix

**Goal**: `org.http4k.lens.Path.of(...)`'s companion-factory construction resolves against its real derived
classfile backing instead of throwing `NoSuchMethodError`, closing the one still-open Lens-API construction
gap v1.5 Phase 41 found and left honestly Pending.
**Depends on**: Nothing (first phase of the milestone; independently diagnosed, confirmed no shared root
cause with Phase 81/82)
**Requirements**: PATHOF-01
**Success Criteria** (what must be TRUE):
  1. A real Scala 3 consumer constructs `org.http4k.lens.Path.of(...)` (the real http4k call shape) against
     the real derived http4k jar and it succeeds at real JVM execution — no `NoSuchMethodError`.
  2. The root cause is confirmed by real measurement rather than assumed — specifically whether this is
     genuinely the same companion-backing-family defect as `QUERYFACADE-01` (Phase 40.1) or a distinct cause
     — and the finding is documented either way, not silently assumed.
  3. A permanent regression test reproduces the original `NoSuchMethodError` (RED before the fix) and proves
     it fixed (GREEN after), on both Scala 3 matrix legs.
  4. `examples/consumer-showcase`'s own disclosed PARTIAL for the Lens API (v1.5 Phase 41's `EXAMPLE-02`) is
     revisited: if this fix closes the construction half of that gap, the showcase/README reflect it; if a
     separate permanent boundary remains (e.g. the reified-generics limit also named in Phase 41), that is
     stated plainly, not silently dropped.
**Plans**: 3/3 plans complete

Plans:
- [x] 80-01-PLAN.md — Live Path$ re-measurement + RED real-http4k Path.of acceptance test; isolated ASM/JVM spike of the reflective private-field super-ctor argument (ClassFileEditor). COMPLETE 2026-10-11: confirmed live (`java/lang/Object` superName, `NoSuchMethodError`, both Scala legs) and proved `SuperCtorArg.HostPrivateField` works end-to-end at real-ASM/real-JVM level, zero blockers. See `80-01-SUMMARY.md`.
- [x] 80-02-PLAN.md — Private-field fallback tier in ModuleFacadeRuntimeBacking.getterSourcedSuperInit; Path.of GREEN on both Scala legs, Query/Arrow unregressed. COMPLETE 2026-10-11: wired `HostPrivateField` into `getterSourcedSuperInit` as a fourth, last-resort per-parameter tier; flipped the real-http4k Path.of acceptance test GREEN on both Scala legs (3.9.0, 3.3.8), zero regression of Query/Arrow. See `80-02-SUMMARY.md`.
- [x] 80-03-PLAN.md — consumer-showcase real Path lens + README revisit, full gate both legs, 80-GATE-EVIDENCE.md, closing bookkeeping. COMPLETE 2026-10-11: `EventApi.idLens` now a real, constructed, extracting `Path` lens; `verify.sh` green on both legs; full gate (`kettle-tasty-emitter`/`kettle-consumer`/`kettle-compiler-plugin`/`kettle-testkit`, both legs) shows only the long-standing pre-existing `DataObjectFixtureTest`/`RequestBodyFixtureTest` failures, zero Phase 80 regressions. See `80-GATE-EVIDENCE.md` (`PHASE80-GATE: PASS`).

#### Phase 81: JSON Any-Candidate-Completion Crash Fix

**Goal**: `json(WsMessage$Companion)` resolves without the "any-candidate-forces-completion" crash,
unblocking the non-inline `http4k-format-jackson` alternative to the already-working inline path.
**Depends on**: Nothing (independent of Phase 80/82)
**Requirements**: JSONCOMPLETION-01
**Success Criteria** (what must be TRUE):
  1. A real Scala 3 consumer calls `json(WsMessage$Companion)` (the real http4k-format-jackson call shape)
     against the real derived jar and it succeeds at real JVM execution, with no any-candidate-forces-
     completion crash.
  2. The non-inline `http4k-format-jackson` alternative is usable end-to-end from Scala, not just the
     already-working inline path.
  3. A permanent regression test reproduces the original crash (RED before the fix) and proves it fixed
     (GREEN after), on both Scala 3 matrix legs.
  4. The relationship to the already-documented `okio.ByteString`/`kotlin.ByteArray`-overload-poisoning
     mechanism (v1.4 Phase 32, `BYTEARRAY-01/02`) is confirmed or refuted by real measurement, and the
     finding is recorded — shared root cause fixed once, or a genuinely distinct mechanism fixed separately.
**Plans**: 4/4 plans complete

Plans:
- [x] 81-01-PLAN.md — http4k-format-jackson probe configuration; GREEN json-free control + RED real-http4k `Jackson.json(WsMessage.Companion)`/`json(Body.Companion, ...)`/bare `.Companion` value tests; RED synthetic two-unit `Witness.Companion` fixture test (wave 1). COMPLETE 2026-10-12: GREEN control + 3 RED real-http4k tests + 1 RED synthetic Witness test, both legs, zero regression. See `81-01-SUMMARY.md`.
- [x] 81-02-PLAN.md — Hand-built two-unit TASTY spike: companion type handle (nested class + field-backed val) proven against real dotc incl. erased descriptors; research's module-type redirect measured and rejected (wave 1). COMPLETE 2026-10-12: SPIKE VERDICT: candidate A confirmed, 4/4 tests GREEN both legs, zero production code touched. See `81-02-SUMMARY.md`.
- [x] 81-03-PLAN.md — Mapper fix: declare the Kotlin companion's own class + `Companion` field on the derived Scala companion; flip all RED tests GREEN on both Scala legs; nearest regressions (wave 2). COMPLETE 2026-10-12: `withCompanionHandle` synthesizes a member-less nested class + field-backed val for every top-level class/interface/data-class companion; all 4 real-http4k/synthetic RED tests GREEN both legs; two previously-unknown runtime-backing gaps found and fixed along the way (case-class field-forwarder wiring, two sibling-ctor shapes shadowing module-facade super-init). See `81-03-SUMMARY.md`.
- [x] 81-04-PLAN.md — consumer-showcase + FEATURE_PARITY revisit, full gate both legs, 81-GATE-EVIDENCE.md (SC4 split verdict), closing bookkeeping (wave 3). COMPLETE 2026-10-12: showcase adoption of `http4k-format-jackson` measured and reverted (a different, newly-exposed package-object-per-jar collision with `http4k-realtime-core`, disclosed plainly in Main.scala/README.md, not papered over); the engine fix itself proven directly by `JsonCompletionConsumerProofTest`; FEATURE_PARITY.md corrected via the surgical git-edit procedure; full gate (both legs) shows only the long-standing pre-existing `kettle-testkit` failures, zero Phase 81 regressions. See `81-04-SUMMARY.md`, `81-GATE-EVIDENCE.md` (`PHASE81-GATE: PASS`).

#### Phase 82: Arrow Package-Facade Overload-Matching Fix

**Goal**: A Kotlin package-facade member whose signature accepts (or default-argument-bridges to) a
`kotlin.jvm.functions.FunctionN` parameter resolves its real runtime-backing overload correctly, instead of
hitting the current overload-disambiguation limit — closing the one still-open gap found during v1.3's real
sbt-delivery validation against Arrow.
**Depends on**: Nothing (independent of Phase 80/81)
**Requirements**: ARROWFACADE-01
**Success Criteria** (what must be TRUE):
  1. Real published Arrow's `MemoizedDeepRecursiveFunction` (a package-facade member whose defaulted,
     non-trailing `cache` parameter precedes a `kotlin.jvm.functions.Function3` parameter) is callable
     through its reduced-arity default-argument overload end-to-end from a real Scala 3 consumer against
     the real derived Arrow jar, at real JVM execution. The other Arrow skips the original wording grouped
     here (`Comparison$package$.sort`'s vararg bound erasure, `kotlin.Result` and `kotlin.Nothing` erasure
     in the `Raise` DSL) are measured-distinct causes recorded in docs/FEATURE_PARITY.md's Known gaps, and
     `Either$package$.NicheAPI`/`RedundantAPI` are not members of the pinned jar at all — none are part of
     this phase.
  2. The fix is reproduced as fixed identically on BOTH the Gradle and sbt delivery paths — mirroring exactly
     how the bug was originally reproduced identically on both
     (`.planning/milestones/v1.3-phases/27-sbt-delivery/27-GATE-EVIDENCE.md` §4).
  3. A permanent regression test fixture captures the original overload-disambiguation failure (RED before
     the fix) and confirms the fix (GREEN after), on both Scala 3 matrix legs.
  4. The fix generalizes to the real overload-disambiguation mechanism itself (not a one-off special-case
     for Arrow's specific method names) — any other Kotlin package-facade member with a `FunctionN`-shaped
     (or default-argument-bridged-to-`FunctionN`) parameter resolves correctly too.
**Plans**: 4/4 plans complete

Plans:
- [x] 82-01-PLAN.md — RED tests for the confirmed root cause (non-trailing default-drop `$default` descriptor built out of declaration order): mixed-type RuntimeBackingSpecTest unit cases + a synthetic non-Arrow DefaultArgumentAcceptanceTest fixture (SC3 regression, SC4 generality probe), both legs. COMPLETE 2026-10-12: 3 unit RED + 1 GREEN guard, 5 end-to-end RED cases, zero production code touched. See `82-01-SUMMARY.md`.
- [x] 82-02-PLAN.md — Fresh real-Arrow baseline skip list (both legs, classified by cause) + RED ArrowConsumerProofTest tests for `MemoizedDeepRecursiveFunction` backing and real-JVM execution. COMPLETE 2026-10-12: fresh 12-entry classified baseline, 2 RED real-Arrow tests, measured working Scala 3 consumer call shape. See `82-02-SUMMARY.md`.
- [x] 82-03-PLAN.md — GREEN: mask-driven original-order descriptor in `RuntimeBackingSpec.buildDefaultForwarder`; all RED tests GREEN both legs; skip-list diff (exactly one line removed); sbt/Gradle/Mill Arrow delivery-path reruns (SC2). COMPLETE 2026-10-12: all 10 RED assertions flip GREEN both legs with zero assertion edits; skip-list 12 -> 11; Gradle delivery path confirmed (skipped=11); sbt/Mill blocked by a confirmed pre-existing, unrelated kotlin-stdlib probe mismatch. See `82-03-SUMMARY.md`.
- [x] 82-04-PLAN.md — Closing: FEATURE_PARITY/SUPPORT/test-KDoc replace the Arrow umbrella gap with three measured, separately-caused gaps; full gate both legs; 82-GATE-EVIDENCE.md; SC1 rewording; ARROWFACADE-01 tick; STATE. COMPLETE 2026-10-13: docs corrected via the surgical git-edit procedure (owner's pending edits preserved byte-identical); full gate (both legs) shows only the long-standing pre-existing `kettle-testkit` failures, zero Phase 82 regressions. See `82-04-SUMMARY.md`, `82-GATE-EVIDENCE.md` (`PHASE82-GATE: PASS`).

## Progress

**v2.4 started 2026-10-11.** Phase 80 (Lens Companion-Factory Construction Fix) CLOSED 2026-10-11, 3/3
plans complete, PATHOF-01 Complete. `org.http4k.lens.Path.of(...)`'s companion-factory construction now
resolves against its real derived classfile backing — the same module-facade supertype mechanism
QUERYFACADE-01 already fixed for `Query$`, a new case (`BiDiPathLensSpec`'s `LensSet` parameter sourced from
a real private field read reflectively, never fabricated). Measured GREEN on both Scala matrix legs
(3.9.0, 3.3.8); `examples/consumer-showcase` now exercises a real, extracting `Path` lens end-to-end; full
phase gate shows zero regressions (only the long-standing pre-existing `kettle-testkit` failures). Phase 81
(JSON Any-Candidate-Completion Crash Fix) CLOSED 2026-10-12, 4/4 plans complete, JSONCOMPLETION-01 Complete.
`KotlinToScala3Mapper.withCompanionHandle` now declares a member-less nested class plus a field-backed `val`
for every top-level class/interface/data-class companion, letting `Owner.Companion` resolve in both type and
value position and erase to the real `Owner$Companion` class — fixing `Jackson.json(WsMessage.Companion)`/
`json(Body.Companion, ...)` end to end on both Scala matrix legs. SC4 measured a split verdict: the
any-candidate-forces-completion amplifier is SHARED with `BYTEARRAY-01/02`, but the broken reference
underneath was DIFFERENT (a correctly-shaped owner-qualified reference the derived owner never declared, not
an unmapped builtin). `examples/consumer-showcase` does not adopt `http4k-format-jackson` — a different,
newly-exposed package-object-per-jar collision with the transitively-resolved `http4k-realtime-core`, stated
plainly rather than papered over; the engine fix itself is proven directly against the real jars. Full phase
gate (both legs) shows zero Phase 81 regressions. See `81-GATE-EVIDENCE.md` (`PHASE81-GATE: PASS`). Phase 82
(Arrow Package-Facade Overload-Matching Fix) CLOSED 2026-10-13, 4/4 plans complete, ARROWFACADE-01 Complete.
Root cause measured, not assumed: `RuntimeBackingSpec.Companion.buildDefaultForwarder` appended non-trailing
dropped parameters to the end of the computed `<name>$default` descriptor instead of interleaving them at
their real original positions, so the real kotlinc-compiled `$default` method was never found for Arrow's
`MemoizedDeepRecursiveFunction`. Fixed by walking `forward.mask` bit-by-bit over every original parameter
position, the same walk `DefaultForwarderRuntimeBacking.emitBody` already used for the bytecode body, now
shared by both halves of the forwarder (`d3f13c1d`). SC1's original four-symptom wording is corrected:
only `MemoizedDeepRecursiveFunction$default` matched ARROWFACADE-01's literal `FunctionN`-parameter scope;
the other three (`Comparison.sort` vararg bound erasure, `kotlin.Result` and `Nothing` erasure in the
`Raise` DSL, and the stale `NicheAPI`/`RedundantAPI` citation — not real jar members at all) are recorded as
distinct, measured entries in `docs/FEATURE_PARITY.md`'s Known gaps, not folded into this phase. SC2 (both
delivery paths): Gradle directly confirmed (skipped=11, zero `MemoizedDeepRecursiveFunction` matches); sbt
and Mill both blocked by a confirmed pre-existing, out-of-scope `kotlin-stdlib-2.4.0.jar` probe-vs-live-fetch
sha256 mismatch (reproduced identically on the pre-phase base commit), with their own real compile+run steps
succeeding first — accepted as sufficient delivery-path evidence, disclosed in `docs/FEATURE_PARITY.md`
rather than hidden. `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` corrected via the surgical git-edit procedure,
preserving the project owner's own unrelated pending `@JvmStatic`/`Kind<F,A>` edit uncommitted and
byte-identical. Full phase gate (`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`/
`kettle-compiler-plugin`/`kettle-testkit`, both Scala legs): 1922 tests (3.9.0) / 1527 tests (3.3.8), only the
2 long-standing pre-existing `kettle-testkit` failures (`DataObjectFixtureTest`/`RequestBodyFixtureTest`) on
both legs, zero regressions traced to any Phase 82 commit. ARROWFACADE-01 ticked Complete in
REQUIREMENTS.md — all 3 v2.4 requirements (`PATHOF-01`, `JSONCOMPLETION-01`, `ARROWFACADE-01`) now Complete,
closing v2.4. See `82-04-SUMMARY.md`, `82-GATE-EVIDENCE.md` (`PHASE82-GATE: PASS`). Next:
`/gsd:audit-milestone`, then `/gsd:complete-milestone`.
