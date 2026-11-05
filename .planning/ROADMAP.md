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
published jars. **v1.3** extends delivery beyond Gradle. **v1.4** turns inward, fixing five real Kettle engine gaps.
**v1.5** closes five further engine gaps. **v1.6** is docs/test-speed only. **v1.7** adds Kotlin `suspend fun` support.
**v2.0** closes the entire deferred-to-v2 backlog, including full `kotlinx-coroutines` primitives. **v2.1** extends to
Kotlin Multiplatform's JVM `actual` target. **v2.2** builds a genuine 3-line Kotlin version test matrix. **v2.3** closes
a `kotlin-reflect` gap. **v2.4** fixes three real runtime-backing bugs. **v2.5** closes 8 deferred fidelity gaps against
real Arrow. **v2.6** sweeps 10 real published Kotlin/JVM libraries, disclosing 12 real engine gaps without fixing them
in-milestone. **v2.7** closes 10 of those 12 gaps. **v2.8** closes the remaining 5 kotlinx-html/kotlinx-datetime
residuals. **v2.9** extends the tested Kotlin version matrix from 2 to 7 real lines. **v2.10** is this milestone: a
pure code-quality refactor pass — no new Kotlin construct support, no new tested version, no new engine behavior —
seeded by a fresh Pass-1 cleanup audit (`.planning/research/v2.10-cleanup-audit.md`) finding oversized functions/files,
duplication, missing semantic helpers, and comment slop across `kettle-mapper`, `kettle-tasty-emitter`,
`kettle-compiler-plugin`, `kettle-metadata-frontend`, and `kettle-testkit`. Every phase's success criteria require a
real before/after test re-run proving byte-identical pass/fail/skip counts per touched module, never just a
successful compile.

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
- ✅ **v2.9 Kotlin Version Matrix Extension** — Phases 108-113 (SHIPPED 2026-11-04) — see
  [`.planning/milestones/v2.9-ROADMAP.md`](milestones/v2.9-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- 🔵 **v2.10 Production-Readiness / Idiomatic-Kotlin Refactor Audit** — Phases 114-122 (IN PROGRESS, 9/9
  phases complete — Phase 114 closed 2026-11-04, 4/4 plans, DEDUP-01/DEDUP-02/DEDUP-05 Validated; Phase 115
  closed 2026-11-05, 5/5 plans, REFACTOR-01 Complete; Phase 116 closed 2026-11-05, 6/6 plans,
  REFACTOR-02/REFACTOR-03/DEDUP-03/DEDUP-04 Complete; Phase 117 closed 2026-11-05, 4/4 plans,
  REFACTOR-07 Complete; Phase 118 closed 2026-11-05, 3/3 plans, REFACTOR-08 Complete; Phase 119 closed
  2026-11-05, 6/6 plans, REFACTOR-04/REFACTOR-05/REFACTOR-06 Complete; Phase 120 closed 2026-11-05, 4/4
  plans, HELPER-01/HELPER-02/HELPER-03 Complete; Phase 121 closed 2026-11-05, 5/5 plans,
  COMMENT-01/COMMENT-02/COMMENT-03 Complete; Phase 122 closed 2026-11-05, whole-milestone gate zero
  regressions, 19/19 requirements Complete)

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

<details>
<summary>✅ v2.9 Kotlin Version Matrix Extension (Phases 108-113) — SHIPPED 2026-11-04</summary>

- [x] Phase 108: Stale-Docs Correctness Fix (1/1 plans) — completed 2026-11-03, KTMATRIX-08 Validated
- [x] Phase 109: Kotlin 2.4.x Freeze (1/1 plans) — completed 2026-11-04, KTMATRIX-01 Validated
- [x] Phase 110: Kotlin 2.1.x Line + Gradle-Wiring Parametrization (4/4 plans) — completed 2026-11-04, KTMATRIX-02/05 Validated
- [x] Phase 111: Kotlin 2.2.x Line + Opt-In-Flag Decision (3/3 plans) — completed 2026-11-04, KTMATRIX-03 Validated
- [x] Phase 112: Kotlin 2.3.x Line (4/4 plans) — completed 2026-11-04, KTMATRIX-04 Validated
- [x] Phase 113: CI + Docs Wrap-Up (3/3 plans) — completed 2026-11-04, KTMATRIX-06/07/09 Validated

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.9-ROADMAP.md`](milestones/v2.9-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.9-MILESTONE-AUDIT.md`](milestones/v2.9-MILESTONE-AUDIT.md) (status: passed, 9/9
requirements satisfied, 6/6 phases independently verified, zero critical cross-phase gaps, 6/6
Nyquist-compliant — a fully independent cross-phase integration re-verification confirmed all 7 Kotlin
lines wired end-to-end with zero drift between code and docs). Extended the tested Kotlin version matrix
from 2 to 7 real lines (1.9.25/2.0.21/2.1.21/2.2.21/2.3.21/2.4.21/current 2.5.0-Beta2), collapsed three
hand-duplicated Gradle blocks into one shared `registerKotlinLineTestTask` helper, made the
`-Xcontext-parameters` opt-in-flag decision once (2.2.x) and reused it verbatim (2.3.x), and closed with
CI gates and `docs/COMPATIBILITY.md` uniformly covering every line, including an honestly disclosed
current-line kctfork/Kotlin skew (KTMATRIX-09, tracked for a future milestone as KTMATRIX-11).

</details>

- [x] **Phase 114: Early Low-Risk Deduplication** - Unify `outerParamName`/`splitClassName` across front
  ends and replace ~30 duplicated `kettle-testkit` test-harness functions with one shared helper.
- [x] **Phase 115: FunctionMapping.kt Decomposition** - Split `KFunctionDecl.toScala3` into 8 named
  cohesive helper functions, zero behavior change.
- [x] **Phase 116: ClassDefMapping.kt Decomposition + Companion Dedup** - Split `mapClassDef` and the
  CLASS/INTERFACE `when`-branch into named helpers; extract the duplicated Mirror-surface-synthesis and
  collision-merge blocks into shared helpers.
- [x] **Phase 117: ModuleMapping.kt Decomposition** - Split `resolveNameCollision`'s five independent
  passes into named local helper functions.
- [x] **Phase 118: ClassDefMapping.kt File Split** - Split the 1126-line file into three files (384/391/386
  lines each), using the seams Phase 116 already created.
- [x] **Phase 119: Front-End Extractor & Pickler Decomposition** - Unify `Scala3ObjectDef.moduleClass`'s
  two parallel nested-object blocks; decompose `extractClass` in both the IR and metadata front ends.
- [x] **Phase 120: Semantic Helpers** - Replace raw structural/bit-mask checks with named extension
  predicates (`isScalaArray`, ASM access-flag predicates), closing one latent `JvmErasure.kt` gap.
- [x] **Phase 121: Comment Cleanup** - Strip refactor-history/version-citation comments and trim repetitive
  KDoc volume; comment-only diffs, zero code/assertion-line changes.
- [x] **Phase 122: Milestone Closure** - Whole-repo scope guard, full-module test re-run proving
  byte-identical counts, `GATE-EVIDENCE.md`/`VALIDATION.md`, and requirements/roadmap/state bookkeeping.

## Phase Details

### Phase 114: Early Low-Risk Deduplication
**Goal**: Eliminate the three smallest, most isolated duplication findings from the v2.10 cleanup audit —
`outerParamName`/`OUTER_BASE_NAME` duplicated across `kettle-compiler-plugin` and `kettle-metadata-frontend`,
`splitClassName` duplicated within `kettle-metadata-frontend`, and the `deriveRecording` test-harness
pattern independently redefined across 6 `kettle-testkit` test files (of ~30 total `derive(tmp)`/
`deriveRecording` call sites; research found the other ~24 are plain one-line `derive(tmp)` calls with no
shared logic to extract, so DEDUP-05 is scoped to the 6 genuinely duplicated `deriveRecording` sites) — with
zero behavior change anywhere.
**Depends on**: Nothing (first phase)
**Requirements**: DEDUP-01, DEDUP-02, DEDUP-05
**Success Criteria** (what must be TRUE):
  1. `outerParamName`/`OUTER_BASE_NAME` exists exactly once, in `kettle-util`, used by both
     `kettle-compiler-plugin`'s `IrModuleExtractor.kt` and `kettle-metadata-frontend`'s
     `MetadataClassExtractor.kt` — zero duplicate definitions remain.
  2. `splitClassName` exists exactly once in `kettle-metadata-frontend`, called from both
     `MetadataClassExtractor.kt` and `MetadataTypeMapperImpl.kt`.
  3. A single shared `kettle-testkit` helper (`deriveWithEvidence`) replaces the 6 independently-defined
     `deriveRecording` test-harness functions; every affected test file's own assertions are byte-identical
     to before. The other ~24 plain `derive(tmp)` one-liners are left as-is (no shared logic to extract).
  4. A real before/after test re-run for every touched module (`kettle-util`, `kettle-compiler-plugin`,
     `kettle-metadata-frontend`, `kettle-testkit`, and every module whose tests call the consolidated
     harness) produces identical pass/fail/skip counts to the pre-change baseline.
  5. `git diff` shows zero touches under `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/
     {classfile,asm}/`.
**Plans**: 4 plans

Plans:
- [x] 114-01-PLAN.md — DEDUP-01: shared OUTER_BASE_NAME + freshName in kettle-util (test-first), both extractors rewired (wave 1)
- [x] 114-02-PLAN.md — DEDUP-02: one splitClassName in new ClassNames.kt; extractor keeps its bare-name post-step (wave 2, after 01: shared file)
- [x] 114-03-PLAN.md — DEDUP-05: deriveWithEvidence test-scope helper replacing the 6 deriveRecording wrappers (wave 1)
- [x] 114-04-PLAN.md — closing gate: full 6-module base-vs-head per-test diff, evidence diff, scope guards, bookkeeping (wave 3)

**Phase 114 CLOSED 2026-11-04 — all 4/4 plans complete, DEDUP-01/DEDUP-02/DEDUP-05 Validated.** The
before/after gate (`114-04-SUMMARY.md`) ran the full test suite of all 6 modules (`kettle-util`,
`kettle-metadata-frontend`, `kettle-compiler-plugin`, `kettle-testkit`, `kettle-consumer`,
`kettle-tasty-emitter`) in two isolated detached worktrees (`PHASE_BASE` `c3a3a3e6` vs `PHASE_HEAD`
`635e2128`): byte-identical per-testcase PASS/FAIL/SKIP status on every module, with only the 11 new,
passing tests this phase added (5 `FreshNamesTest`, 6 `SplitClassNameTest`). Zero touches under
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/{classfile,asm}/`; the whole phase's file-set
diff is a subset of the plans' own declared `files_modified` lists. One evidence-directory content
diff (a TASTY header UUID in an untouched test's recorded output) confirmed as pre-existing Scala 3
compiler nondeterminism, not a regression. All 5 success criteria hold.

### Phase 115: FunctionMapping.kt Decomposition
**Goal**: `KFunctionDecl.toScala3` (~510 lines, the largest function in scope) is split into named,
cohesive helper functions by concern, with zero behavior change.
**Depends on**: Nothing (independent of Phase 114)
**Requirements**: REFACTOR-01
**Success Criteria** (what must be TRUE):
  1. `KFunctionDecl.toScala3` is decomposed into the 8 named helpers identified by the audit:
     `refuseUnsupportedShapes`, `erasePrimarySignature`, `computeDirectResultBridges`,
     `refuseCompoundingShapes`, `buildPrimaryDefDef`, `synthesizeDefaultOverloads`,
     `synthesizeOperatorAlias`, `synthesizeJvmNameAlias`.
  2. A real before/after test re-run for `kettle-mapper` and every downstream-dependent module
     (`kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-metadata-frontend`, `kettle-consumer`,
     `kettle-testkit`) produces byte-identical pass/fail/skip counts to the pre-change baseline.
  3. `git diff` shows production-logic changes confined to `FunctionMapping.kt` (plus any file-local test
     file, if one exists) — no other `src/main` file changes.
**Plans**: 5 plans

Plans:
- [x] 115-01-PLAN.md — GREEN-first pins for the two hazards; extract refuseUnsupportedShapes + computeDirectResultBridges
- [x] 115-02-PLAN.md — rename broad flag to valueClassInSignature; extract erasePrimarySignature + refuseCompoundingShapes
- [x] 115-03-PLAN.md — extract buildPrimaryDefDef + synthesizeDefaultOverloads (short-circuit return stays in toScala3)
- [x] 115-04-PLAN.md — extract synthesizeOperatorAlias + synthesizeJvmNameAlias; final orchestration review
- [x] 115-05-PLAN.md — fresh two-worktree before/after gate (6 modules), scope guards, REFACTOR-01 bookkeeping

### Phase 116: ClassDefMapping.kt Decomposition + Companion Dedup
**Goal**: `KClassDecl.mapClassDef` and `mapTopLevelClass`'s `CLASS, INTERFACE` branch are split into named
helpers, and the two duplicated companion-synthesis blocks (Mirror-surface synthesis, collision-merge) are
each extracted into one shared helper — with zero behavior change. This phase must land before Phase 118,
which splits the resulting file along the seams it creates.
**Depends on**: Nothing (independent of Phases 114/115/117, but is itself a dependency of Phase 118)
**Requirements**: REFACTOR-02, REFACTOR-03, DEDUP-03, DEDUP-04
**Success Criteria** (what must be TRUE):
  1. `KClassDecl.mapClassDef` is decomposed into the 6 named helpers identified by the audit:
     `validateValueClassShape`, `mapParentsAndInterfaces`, `mapCtorParams`,
     `synthesizeCtorDefaultOverloads`, `diagnoseSecondaryConstructors`, `computeSealedAnnotations`.
  2. `KClassDecl.mapTopLevelClass`'s `CLASS, INTERFACE` branch is decomposed into its 3 named helpers:
     `emittableNestedDecls`, `sealedChildObjects`, `buildCompanionObjectDef`.
  3. The ~14-line Mirror-surface-synthesis block duplicated between `mapDataClassCompanion` and
     `nestedCaseCompanion` exists as one shared helper function, called from both sites.
  4. The collision-merge-into-existing-companion pattern duplicated between `mapDataClassCompanion` and
     `mapValueClassCompanion` exists as one shared helper function, called from both sites.
  5. A real before/after test re-run for `kettle-mapper` and every downstream-dependent module produces
     byte-identical pass/fail/skip counts to the pre-change baseline.
**Plans**: 6 plans

Plans:
- [x] 116-01-PLAN.md — GREEN-first pins for the DEDUP-03/04 call-site shape differences; baseline + coverage map
- [x] 116-02-PLAN.md — extract validateValueClassShape, mapParentsAndInterfaces, mapCtorParams from mapClassDef
- [x] 116-03-PLAN.md — extract synthesizeCtorDefaultOverloads, diagnoseSecondaryConstructors, computeSealedAnnotations
- [x] 116-04-PLAN.md — extract emittableNestedDecls, sealedChildObjects, buildCompanionObjectDef from the CLASS/INTERFACE branch
- [x] 116-05-PLAN.md — shared caseClassCompanionSurface (DEDUP-03) and mergeSynthesizedIntoCompanion (DEDUP-04) helpers
- [x] 116-06-PLAN.md — fresh two-worktree before/after gate (6 modules), scope guards, requirements bookkeeping

**Phase 116 CLOSED 2026-11-05 — all 6/6 plans complete, REFACTOR-02/REFACTOR-03/DEDUP-03/DEDUP-04 all
Complete.** The before/after gate (`116-06-SUMMARY.md`) ran the full test suite of all 6 modules
(`kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`,
`kettle-metadata-frontend` as control) in two isolated detached worktrees (`PHASE_BASE` `0a62df7a` vs
`PHASE_HEAD` `f194934a`): byte-identical per-testcase PASS/FAIL/SKIP status on every module, with only the
5 new, passing `kettle-mapper` tests this phase's 116-01 tripwire plan added (433 -> 438).
`kettle-testkit`'s one pre-existing
`MultiFileFacadeFixtureTest` RED marker (plus its paired `ContextReuseCanaryTest` SKIP) reproduced
identically on both sides, already disclosed by Phase 114's and 115's own gates. Zero touches under
`kettle-tasty-emitter`; the production-scope diff resolved to exactly `ClassDefMapping.kt`; all 9 named
`mapClassDef`/`mapTopLevelClass` helpers and both shared companion helpers (`caseClassCompanionSurface`,
`mergeSynthesizedIntoCompanion`, each with exactly 2 call sites) confirmed present exactly once. All 5
success criteria hold.

### Phase 117: ModuleMapping.kt Decomposition
**Goal**: `resolveNameCollision`'s five independent passes are split into named helper functions, with zero
behavior change.
**Depends on**: Nothing (independent of every other phase)
**Requirements**: REFACTOR-07
**Success Criteria** (what must be TRUE):
  1. `resolveNameCollision` is decomposed into 5 named private helpers: value-vs-value collision refusal,
     property/method erasure-clash filtering, ownership-backfill pass, method migration pass, value
     migration pass.
     Premise correction (2026-11-05, planning): `FacadeRef` is a local class inside
     `mergeCrossFileToplevelCollisions`, and Kotlin forbids visibility modifiers on local declarations, so the
     five helpers are local `fun`s inside `resolveNameCollision`'s `breakable` body (invisible outside it), not
     top-level `private fun`s. SC1 is checked against that local form.
  2. A real before/after test re-run for `kettle-mapper` and every downstream-dependent module produces
     byte-identical pass/fail/skip counts to the pre-change baseline.
  3. `git diff` shows production-logic changes confined to `ModuleMapping.kt`.
**Plans**: 4 plans

Plans:
- [x] 117-01-PLAN.md — GREEN-first pins for the untested value-vs-value collision pass; baseline recorded
- [x] 117-02-PLAN.md — extract refuseValueValueCollisions, filterErasureClashes as local funs
- [x] 117-03-PLAN.md — extract backfillOwnership, migrateMethods, migrateValue as local funs
- [x] 117-04-PLAN.md — fresh two-worktree before/after gate (6 modules), scope guards, requirements bookkeeping

**Phase 117 CLOSED 2026-11-05 — all 4/4 plans complete, REFACTOR-07 Complete.** The before/after gate
(`117-04-SUMMARY.md`) ran the full test suite of all 6 modules (`kettle-mapper`, `kettle-compiler-plugin`,
`kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend` as control) in two
isolated detached worktrees (`PHASE_BASE` `c7b5fcd5` vs `PHASE_HEAD` `4057e409`): byte-identical
per-testcase PASS/FAIL/SKIP status on every module, with only the 2 new, passing `kettle-mapper` tests
this phase's 117-01 tripwire plan added (438 -> 440). `kettle-testkit`'s one pre-existing
`MultiFileFacadeFixtureTest` RED marker (plus its paired `ContextReuseCanaryTest` SKIP) reproduced
identically on both sides, already disclosed by Phases 114-116's own gates. Zero touches under
`kettle-tasty-emitter`; the production-scope diff resolved to exactly `ModuleMapping.kt`; all 5 named
local helpers (`refuseValueValueCollisions`, `filterErasureClashes`, `backfillOwnership`,
`migrateMethods`, `migrateValue`) confirmed present exactly once each, with no visibility modifier
(Kotlin forbids one on a local declaration — this phase's premise correction from planning, since
`resolveNameCollision` is itself local to `mergeCrossFileToplevelCollisions` and references its locally
scoped `FacadeRef`). All 3 success criteria hold.

### Phase 118: ClassDefMapping.kt File Split
**Goal**: The 1027-line `ClassDefMapping.kt` (the largest main-source file outside `pickle/`) is split into
three files under ~350 lines each, using the seams Phase 116 already created.
**Depends on**: Phase 116 (REFACTOR-02, REFACTOR-03, DEDUP-03, DEDUP-04 must land first — this split is
built on their resulting function/helper boundaries)
**Requirements**: REFACTOR-08
**Success Criteria** (what must be TRUE):
  1. `ClassDefMapping.kt` (plain/data/value class mapping), `CompanionSynthesis.kt` (companion/Mirror
     synthesis), and `NestedClassRouting.kt` (nested-class routing) each exist as separate files, each
     under ~350 lines.
     Premise correction (2026-11-05, planning): after Phase 116 the file is 1126 lines (40 imports), not 1027.
     The cohesion-preserving, zero-widening partition measures 384 / 391 / 386 lines (ClassDefMapping /
     CompanionSynthesis / NestedClassRouting, headers included) in a planning dry run. "~350" is treated as a
     soft target: no fourth file and no further helper extraction (see 118-VALIDATION.md). The split also
     updates one test baseline, `MirrorFormalValidationTest`'s list of `src/main` files that mention `Mirror`.
  2. Every function moved retains its exact signature and logic from Phase 116's state — this phase is a
     pure file relocation, not a further behavior change.
  3. A real before/after test re-run for `kettle-mapper` and every downstream-dependent module produces
     byte-identical pass/fail/skip counts to the pre-change (post-Phase-116) baseline.
**Plans**: 3 plans

Plans:
- [x] 118-01-PLAN.md — move companion/Mirror synthesis (incl. mapEnumClass) verbatim into CompanionSynthesis.kt; Mirror test baseline +1
- [x] 118-02-PLAN.md — move nested-class routing (incl. mapObjectDef) verbatim into NestedClassRouting.kt; final ClassDefMapping.kt imports
- [x] 118-03-PLAN.md — fresh two-worktree before/after gate (6 modules, empty diff expected), conservation proof, real line counts, REFACTOR-08 tick

**Phase 118 CLOSED 2026-11-05 — all 3/3 plans complete, REFACTOR-08 Complete.** The before/after gate
(`118-03-SUMMARY.md`) ran the full test suite of all 6 modules (`kettle-mapper`, `kettle-compiler-plugin`,
`kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend` as control) in two
isolated detached worktrees (`PHASE_BASE` `1a1a548d` vs `PHASE_HEAD` `ff055054`): byte-identical
per-testcase PASS/FAIL/SKIP status on every module, with no new tests expected or added this phase (pure
file relocation). `kettle-testkit`'s one pre-existing `MultiFileFacadeFixtureTest` RED marker (plus its
paired `ContextReuseCanaryTest` SKIP) reproduced identically on both sides, already disclosed by Phases
114-117's own gates. Zero touches under `kettle-tasty-emitter`; the production-scope diff resolved to
exactly the 3 target files (`ClassDefMapping.kt`, `CompanionSynthesis.kt`, `NestedClassRouting.kt`) plus
the `MirrorFormalValidationTest.kt` baseline update. Real measured line counts are 384 / 391 / 386
(ClassDefMapping / CompanionSynthesis / NestedClassRouting) against the "~350" soft target recorded as
SC1's premise correction — no fourth file and no further decomposition was needed or done. Zero
`private`/`internal` visibility widening across all three files. All 3 success criteria hold.

### Phase 119: Front-End Extractor & Pickler Decomposition
**Goal**: `Scala3ObjectDef.moduleClass`'s two near-parallel paired-vs-standalone nested-object blocks are
unified into one private helper, and `extractClass` in both the IR front end and the metadata front end are
each split into named, mirroring helper functions — with zero behavior change.
**Depends on**: Nothing (independent of the `kettle-mapper` cluster in Phases 114-118, and independent of
itself — REFACTOR-04/05/06 touch three unrelated files)
**Requirements**: REFACTOR-04, REFACTOR-05, REFACTOR-06
**Success Criteria** (what must be TRUE):
  1. `Scala3ObjectDef.moduleClass`'s paired-vs-standalone nested-object handling (`Scala3TreePickler.kt`)
     is unified into one private helper (e.g. `nestedObjectMembers`), called once instead of two separately
     inline blocks.
  2. `extractClass` in `IrModuleExtractor.kt` is decomposed into its 3 named helpers: ctor-param +
     outer-param-folding extraction, secondary-constructor extraction, JVM-internal-name computation.
  3. `extractClass` in `MetadataClassExtractor.kt` is decomposed mirroring the same shape.
     Premise correction (2026-11-05, 119-06): the metadata front end reads its JVM internal name directly
     off `classFile.internalName` -- no computation exists to extract, so it mirrors the IR side's two
     constructor helpers by name (`extractPrimaryConstructorParams`, `extractSecondaryConstructors`) and
     keeps that read inline rather than adding a one-line wrapper (which would be pure indirection against
     this project's idiom rules). Both metadata helpers carry `context(location: KSourceLocation, scope:
     TypeParameterScope)`, which the IR twins do not need, because both call `KmValueParameter.toKotlin()`.
  4. A real before/after test re-run for `kettle-tasty-emitter`, `kettle-compiler-plugin`,
     `kettle-metadata-frontend`, and every downstream-dependent module produces byte-identical pass/fail/
     skip counts to the pre-change baseline.
  5. `git diff` shows zero touches under `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/
     {classfile,asm}/`.
**Plans**: 6 plans

Plans:
- [x] 119-01-PLAN.md — GREEN-first pickler pins: standalone nested object + paired-then-standalone order, golden AST bytes
- [x] 119-02-PLAN.md — unify moduleClass's paired/standalone nested-object blocks into nestedObjectMembers
- [x] 119-03-PLAN.md — split IrModuleExtractor.extractClass into extractPrimaryConstructorParams / extractSecondaryConstructors / jvmInternalNameOf
- [x] 119-04-PLAN.md — GREEN-first metadata secondary-constructor pin (hand-built KmClass)
- [x] 119-05-PLAN.md — split MetadataClassExtractor.extractClass constructor extraction into 2 context-headed helpers
- [x] 119-06-PLAN.md — fresh two-worktree before/after gate (6 modules), DataObjectFixtureTest fresh status, scope guards, REFACTOR-04/05/06 ticks

**Phase 119 CLOSED 2026-11-05 — all 6/6 plans complete, REFACTOR-04/REFACTOR-05/REFACTOR-06 all Complete.**
The before/after gate (`119-06-SUMMARY.md`) ran the full test suite of all 6 modules (`kettle-tasty-emitter`,
`kettle-compiler-plugin`, `kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`,
`kettle-mapper` as control) in two isolated detached worktrees (`PHASE_BASE` `347256b5` vs `PHASE_HEAD`
`e1e84e56`): byte-identical per-testcase PASS/FAIL/SKIP status on every module, with only the 3 new, passing
tests this phase's 119-01/119-04 tripwire plans added (729 -> 731 in `kettle-tasty-emitter`, 151 -> 152 in
`kettle-metadata-frontend`). `kettle-testkit`'s one pre-existing `MultiFileFacadeFixtureTest` RED marker
(plus its paired `ContextReuseCanaryTest` SKIP) reproduced identically on both sides, already disclosed by
Phases 114-118's own gates. `DataObjectFixtureTest` (Open Question 3) was re-measured fresh on this phase's
own `PHASE_BASE`: both its testcases PASS identically on base and head -- the `kettle-gradle-build-hygiene`
skill's 2026-10-17 standing-baseline entry for this class names a testcase wording that no longer exists
under it, a stale citation left for the user's own attention, not edited as part of this phase's close.
Zero touches under `kettle-tasty-emitter/.../emitter/{classfile,asm}/`; the production-scope diff resolved
to exactly the 3 target files (`Scala3TreePickler.kt`, `IrModuleExtractor.kt`, `MetadataClassExtractor.kt`)
plus the 2 new pin files. Measured enclosing-function sizes: `moduleClass` 82 -> 48 lines, IR `extractClass`
189 -> 136 lines, metadata `extractClass` 329 -> 315 lines. All 5 success criteria hold (SC3 with its
premise correction above).

### Phase 120: Semantic Helpers
**Goal**: Raw structural type-shape checks and ASM access-flag bit-tests are replaced with named semantic
extension predicates, with zero behavior change outside one explicitly-disclosed, narrow gap closure.
**Depends on**: Phase 115 (REFACTOR-01) and Phase 119 (REFACTOR-04) — `HELPER-01` touches
`FunctionMapping.kt` and `Scala3TreePickler.kt`, which those phases also touch; sequencing after avoids
line-range conflicts.
**Requirements**: HELPER-01, HELPER-02, HELPER-03
**Success Criteria** (what must be TRUE):
  1. A `Scala3TypeRef.isScalaArray` extension replaces all 3 independently-derived raw
     `packageName`/`simpleName` checks for "is this `scala.Array[_]`" in `Scala3TreePickler.kt`,
     `FunctionMapping.kt`, and `JvmErasure.kt`.
  2. `JvmErasure.kt:103`'s previously-missing `packageName == Name("scala")` check is now present (closed
     as a disclosed side effect of criterion 1, not a silent behavior change) — any test whose assertions
     depend on the old, looser check is identified by name and re-measured, not silently absorbed.
     Premise correction (2026-11-05, planning): a repo-wide grep found no existing test that builds an
     `Array`-named type outside package `scala`, so no existing test depends on the looser check. The gap is
     pinned instead by one new RED-first test, `JvmErasureTest#a type named Array outside package scala erases to
     its own class descriptor`, measured failing (`[I`) on unmodified code before the fix and passing after it.
     The 3 sites differ: `Scala3TreePickler.kt` already checked the package (verbatim-equivalent switch);
     `FunctionMapping.kt` did not, but runs only for vararg parameters, whose mapped type is always built by
     `Scala3TypeRef.array` in package `scala` (no reachable change); only `JvmErasure.kt` changes behavior.
  3. Named ASM access-flag extension predicates (`MethodNode.isStatic`, `ClassNode.isInterfaceFlag`,
     `ClassNode.isAnnotationClass`) replace all 6 raw `(x.access and Opcodes.ACC_Y) ==/!= 0` bit-tests in
     `kettle-metadata-frontend`.
     Premise correction (2026-11-05, planning): the 6 sites need 4 predicates, not 3 -- `AsmClassFacts.nestingOf`
     tests `ACC_STATIC` on an ASM `InnerClassNode`, not a `MethodNode`/`ClassNode`, so `InnerClassNode.isStatic`
     is added. With SC4's `MethodNode.isInstanceVisible`, the phase declares 5 `internal` predicates in one new
     file (`AsmAccessFlags.kt`) and rewires 7 sites. `kettle-tasty-emitter`'s `AsmCode.kt` is not reused (no
     dependency edge, and it sits in this milestone's excluded `emitter/asm/` directory).
  4. A named compound access-flag predicate (e.g. `MethodNode.isInstanceVisible`) replaces
     `InheritedPropertyNames.kt:137`'s raw `(access and (ACC_STATIC or ACC_PRIVATE)) == 0` bit-mask.
  5. A real before/after test re-run for every touched module produces byte-identical pass/fail/skip
     counts to the pre-change baseline, except the one documented, named exception in criterion 2.
     Gate set: 7 modules -- `kettle-model` (first v2.10 phase to change its src/main), `kettle-mapper`,
     `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`,
     `kettle-metadata-frontend`. `kettle-gradle-plugin` is excluded: zero references to `JvmErasure`,
     `Scala3TypeRef` or `isScalaArray` in its sources.
**Plans**: 4 plans

Plans:
- [x] 120-01-PLAN.md — RED-first JvmErasureTest pin: a non-scala type named Array erases to its own class descriptor (fails with [I on unmodified code)
- [x] 120-02-PLAN.md — add Scala3TypeRef.isScalaArray, apply at JvmErasure (flips 120-01 GREEN), Scala3TreePickler and FunctionMapping (behavior-neutral)
- [x] 120-03-PLAN.md — AsmAccessFlags.kt: 4 HELPER-02 predicates (incl. InnerClassNode.isStatic) + isInstanceVisible; rewire all 7 kettle-metadata-frontend bit-tests
- [x] 120-04-PLAN.md — fresh two-worktree before/after gate (7 modules, one named pure-addition exception), scope guards, HELPER-01/02/03 ticks

**Phase 120 CLOSED 2026-11-05 — all 4/4 plans complete, HELPER-01/HELPER-02/HELPER-03 all Complete.** The
before/after gate (`120-04-SUMMARY.md`) ran the full test suite of all 7 modules (`kettle-model` — new to
this milestone's gate, `kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`,
`kettle-testkit`, `kettle-metadata-frontend`) in two isolated detached worktrees (`PHASE_BASE` `f29822ab` vs
`PHASE_HEAD` `51fbd447`): byte-identical per-testcase PASS/FAIL/SKIP status on every module except exactly
one line — a pure addition in `kettle-model` (137 -> 138 tests), `JvmErasureTest#a type named Array outside
package scala erases to its own class descriptor` PASS, absent at PHASE_BASE and present/passing at
PHASE_HEAD, not an existing test flipping status. This is the one named exception SC5 allows: the gap it
pins was proven absent on unmodified code by 120-01's own RED run (`expected: <Lcom/example/Array;> but was:
<[I>`). `kettle-testkit`'s one pre-existing `MultiFileFacadeFixtureTest` RED marker (plus its paired
`ContextReuseCanaryTest` SKIP) reproduced identically on both sides, already disclosed by Phases 114-119's
own gates. Zero touches under `kettle-tasty-emitter/.../emitter/{classfile,asm}/`; `kettle-gradle-plugin`'s
exclusion re-confirmed (zero references to `JvmErasure`/`Scala3TypeRef`/`isScalaArray`). The production-scope
diff resolved to exactly the 10 declared files (`Scala3Tree.kt`, `JvmErasure.kt`, `Scala3TreePickler.kt`,
`FunctionMapping.kt`, `AsmAccessFlags.kt` new, `MetadataClassExtractor.kt`, `AsmClassFacts.kt`,
`ClasspathIndex.kt`, `MetadataTypeMapperImpl.kt`, `InheritedPropertyNames.kt`) plus the 1 test file
(`JvmErasureTest.kt`). All 5 success criteria hold (SC1-SC3 with their premise corrections above).

### Phase 121: Comment Cleanup
**Goal**: Refactor-history-narrative and version/milestone-citation comments are rewritten to state only
the current, present-tense rule; repetitive per-field/per-call-site KDoc volume is trimmed — comment-only
changes, zero code or assertion-line changes.
**Depends on**: Phases 115, 116, 117, 118, 119 (touches `FunctionMapping.kt`, `ClassDefMapping.kt`,
`Scala3TreePickler.kt`, and others those phases also restructure; sequencing after they land avoids merge
noise on files mid-refactor)
**Requirements**: COMMENT-01, COMMENT-02, COMMENT-03
**Success Criteria** (what must be TRUE):
  1. All 10 named refactor-history/version-citation comments from the audit (`FunctionMapping.kt`,
     `ClassDefMapping.kt`, `KotlinJarClassifier.kt`, `UnsupportedFeature.kt`, `Scala3TypeMapping.kt`,
     `KotlinDecls.kt`) are rewritten to state only the current rule — no "used to", "before this fix",
     "was removed once", or bare version-label strings remain.
     Premise correction (2026-11-05, planning): the file list was stale. The sealed-object superClass comment
     moved to `NestedClassRouting.kt` with Phase 118's split. `Scala3TreePickler.kt` (the audit's own item 6,
     now 7 sites) was missing. `UnsupportedFeature.kt`'s `"v1.5 candidate"`/`"BOUNDS-02 residual (v2)"` are
     `trackedAs` data printed by `UnsupportedFeature.render()`, not comments, so they are excluded (editing them
     would break SC4). The same kind of wording found elsewhere in already-touched files is fixed too.
  2. `Scala3Tree.kt`'s per-field KDoc on `Scala3DefDef`/`Scala3ObjectDef` states each field's own meaning
     once, with a single pointer to `Scala3TreePickler`'s own KDoc for the mechanism "why" — no
     verbatim-repeated boilerplate across sibling fields.
     Premise correction (2026-11-05, planning): the pickler reads only the TASTY-shape fields. The 9
     runtime-backing fields (`jvmOwnerInternalName`, `synthesis`, `directBridge*`, ...) are read only by
     `RuntimeBackingSpecBuilders`, so each field points at its real mechanism owner.
  3. `Scala3TreePickler.kt`'s repeated per-call-site `*GroundTruthTest`/`*AcceptanceTest` citation trailers
     are consolidated to state the proof pointer once (class KDoc or a short glossary comment), not
     repeated at every call site.
     Premise correction (2026-11-05, planning): each site cites a different test or constant for a different
     claim, so the generic preamble moves to one class-KDoc glossary and each site keeps one bare
     `(proof: X)` pointer. Five citations name test classes deleted in `e1423f07` and are re-pointed at
     their `tastyDumpFixtures/` replacements.
  4. `git diff` for every file touched in this phase shows comment-only changes — zero touches to
     assertion or code lines.
  5. A real before/after test re-run for every touched module produces byte-identical pass/fail/skip
     counts (trivially expected since no executable code changed, but verified rather than assumed).
     Gate set: 9 modules, adding `kettle-consumer-support` and `kettle-gradle-plugin` (its dependent) to
     Phase 120's 7. Zero named exceptions.
**Plans**: 5 plans

Plans:
- [x] 121-01-PLAN.md — kettle-mapper + KotlinDecls.kt: audit items 1-5, 9, 10 (item 4 at its NestedClassRouting.kt home) plus same-file history wording
- [x] 121-02-PLAN.md — KotlinJarClassifier.kt (item 7); UnsupportedFeature.kt trackedAs data excluded by name, with evidence
- [x] 121-03-PLAN.md — Scala3TreePickler.kt: 15 refactor-history sites (research's 7 + 8 planning-time additions)
- [x] 121-04-PLAN.md — Scala3Tree.kt field KDoc trimmed (per-field mechanism owners); pickler proof glossary + bare pointers, 5 dangling citations re-pointed
- [x] 121-05-PLAN.md — fresh two-worktree before/after gate (9 modules, zero exceptions), comment-only proof, scope guards, COMMENT-01/02/03 ticks

**Phase 121 CLOSED 2026-11-05 -- all 5/5 plans complete, COMMENT-01/COMMENT-02/COMMENT-03 all Complete.** Plan
121-05 (closing gate) ran a fresh two-detached-worktree before/after gate across all 9 ROADMAP-SC5 modules --
the widest gate module set in this milestone (`kettle-model`, `kettle-mapper`, `kettle-compiler-plugin`,
`kettle-tasty-emitter`, `kettle-consumer`, `kettle-consumer-support` -- new to this milestone's gate,
`kettle-testkit`, `kettle-metadata-frontend`, `kettle-gradle-plugin` -- new, transitively touched) --
PHASE_BASE `2de94901` vs PHASE_HEAD `d45cb335`: byte-identical per-testcase JUnit outcomes on EVERY module,
with ZERO exceptions anywhere -- the first closing gate in this milestone with a perfectly empty case-list
diff, matching this phase's own stated premise (zero behavior change anywhere; comment/KDoc rewrites only).
kettle-testkit's one pre-existing `MultiFileFacadeFixtureTest` FAIL (plus its paired `ContextReuseCanaryTest`
SKIP) and kettle-gradle-plugin's 22 sbt/mill/scala-cli external-tool failures (new to this milestone's gate,
no earlier figure to compare against) both reproduced identically on both sides, named and excluded from the
regression count. The whole-phase comment-only proof held on both an independent grep-filter and a separate
python check (0 non-comment/non-blank added-or-removed lines across the 8 touched files, 386 total changed
lines). All scope guards clean: zero touches under kettle-tasty-emitter/.../emitter/{classfile,asm}/; the
production-scope diff resolved to exactly the 8 declared files; the test-scope diff was empty.
`UnsupportedFeature.kt`'s 3 `trackedAs` data strings (not comments, excluded by design since 121-02) confirmed
present with a zero diff across the whole phase. The SC1-SC3 residue-phrase grep over the 8 touched files
measured 48 matches at PHASE_BASE and 0 at PHASE_HEAD, confirming real cleanup happened. Ticked COMMENT-01,
COMMENT-02, COMMENT-03 all [x] Complete in REQUIREMENTS.md. See `121-05-SUMMARY.md` and `121-VALIDATION.md`
for per-module figures and the full Scope Decision Outcome. **Next step:** Phase 122 (Milestone Closure) is
next -- whole-repo scope guard, full-module test re-run proving byte-identical counts,
`GATE-EVIDENCE.md`/`VALIDATION.md`, and requirements/roadmap/state bookkeeping, closing v2.10.

### Phase 122: Milestone Closure — Scope Guard & Validation
**Goal**: Confirm the entire v2.10 milestone's diff is a pure, behavior-preserving refactor across every
phase, and close out all bookkeeping.
**Depends on**: Phases 114, 115, 116, 117, 118, 119, 120, 121 (all prior phases)
**Requirements**: None new — this phase validates all 19 v1 requirements together, it owns no requirement
ID of its own.
**Success Criteria** (what must be TRUE):
  1. A whole-repo scope guard confirms zero behavior-affecting `src/main` changes beyond the phases'
     declared refactors, and confirms zero touches anywhere under `kettle-tasty-emitter/src/main/kotlin/
     dev/kettle/emitter/{classfile,asm}/` across the entire milestone's commit range.
     Premise correction (2026-11-05, planning): a concurrent peer session's already-committed ASM-wrapper
     migration (`f06e4903`, landed between Phase 115's own work and its closing-gate commits) sits inside
     `MILESTONE_BASE..MILESTONE_HEAD` and is the only commit in range touching `emitter/{classfile,asm}/`
     (confirmed: `git log MILESTONE_BASE..MILESTONE_HEAD -- <path>` returns exactly one commit, `f06e4903`,
     not a Phase 114-121 commit). This criterion is read as "zero touches by any v2.10 phase commit," not a
     literal zero-diff against the raw range -- `f06e4903` is a disclosed, pre-verified, net-zero-test-impact
     foreign artifact, not a scope violation, already named in `REQUIREMENTS.md`'s Out-of-Scope table
     (`ASM-MIGRATION-FOLLOWUP`) and every phase gate since 115. The closing plan names and quotes this
     commit explicitly in `122-GATE-EVIDENCE.md` rather than silently relying on earlier phases' disclosures.
  2. A fresh, full-module test re-run across every module touched by any v2.10 phase produces
     byte-identical pass/fail/skip counts to the milestone's own pre-change baseline, with the one
     documented Phase 120 (`HELPER-01`) exception explicitly named, not hidden.
     Premise correction (2026-11-05, planning): the whole-milestone gate set is 10 modules, not the 9
     modules the most recent per-phase gate (121) used -- `kettle-util` had a real `src/main` addition
     (`FreshNames.kt`, Phase 114) but was dropped from every later phase's own incremental gate once its
     own change was independently verified safe; a whole-milestone gate re-adds it, since this criterion
     asks for "every module touched by any v2.10 phase," not just the modules the most recent phase still
     gated. The 10 modules: `kettle-util`, `kettle-model`, `kettle-mapper`, `kettle-compiler-plugin`,
     `kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend`,
     `kettle-consumer-support`, `kettle-gradle-plugin`.
  3. `GATE-EVIDENCE.md` and `VALIDATION.md` exist, recording the before/after counts per module with
     quoted evidence.
  4. `REQUIREMENTS.md` shows all 19 v1 requirements ticked `[x]` complete with their phase mapping, and
     `ROADMAP.md`/`STATE.md` reflect the milestone's final, closed state.
**Plans**: 2 plans

Plans:
- [x] 122-01-PLAN.md -- MILESTONE_BASE/MILESTONE_HEAD fresh two-worktree, sequential (cache-safe), 10-module before/after gate; scope guards (src/main 20-file union after subtracting f06e4903, emitter/{classfile,asm} disclosure); 122-GATE-EVIDENCE.md (wave 1)
- [x] 122-02-PLAN.md -- 122-VALIDATION.md finalization; REQUIREMENTS.md 19/19 re-confirmation (no new ticks); closing SUMMARY with Orchestrator hand-off carrying the exact ROADMAP/STATE bookkeeping text (wave 2, after 01)

**Phase 122 CLOSED 2026-11-05 -- all 2/2 plans complete, v2.10's final numbered phase.** Plan 122-01 ran a
fresh two-detached-worktree before/after gate across all 10 whole-milestone modules (`kettle-util`,
`kettle-model`, `kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`,
`kettle-testkit`, `kettle-metadata-frontend`, `kettle-consumer-support`, `kettle-gradle-plugin`) --
MILESTONE_BASE `e0f497b9` vs MILESTONE_HEAD `ad1c57e0` (136 commits): every module's base/head BUILD verdict
agreed, and per-testcase JUnit outcomes were byte-identical except the 26 disclosed net-new passing
additions (1 named Phase-120 HELPER-01 behavior-change exception plus 25 ordinary coverage additions) --
zero unexpected exceptions anywhere. The `src/main` scope guard resolved to exactly 57 raw diff entries minus
the 37-file foreign footprint of `f06e4903` (a concurrent peer session's already-committed ASM-wrapper
migration, not a v2.10 phase commit, named and quoted explicitly since this is the first evidence file whose
own range cannot exclude it by a later `PHASE_HEAD` boundary), leaving exactly the 20-file canonical union of
every phase's own declared `files_modified` -- zero discrepancy. Plan 122-02 finalized `122-VALIDATION.md` to
`status: complete` against that real gate verdict, re-confirmed (not re-ticked) all 19 v1 requirements still
`[x]` Complete with correct phase mapping, and wrote the closing SUMMARY carrying this hand-off text. See
`122-GATE-EVIDENCE.md` and `122-VALIDATION.md` for full per-module figures. **v2.10's entire 9-phase sequence
(114-122) is now closed engineering-side; `/gsd:audit-milestone` and hand-archival have not yet run.**

## Progress

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 114. Early Low-Risk Deduplication | 4/4 | Complete | 2026-11-04 |
| 115. FunctionMapping.kt Decomposition | 5/5 | Complete | 2026-11-05 |
| 116. ClassDefMapping.kt Decomposition + Companion Dedup | 6/6 | Complete | 2026-11-05 |
| 117. ModuleMapping.kt Decomposition | 4/4 | Complete | 2026-11-05 |
| 118. ClassDefMapping.kt File Split | 3/3 | Complete | 2026-11-05 |
| 119. Front-End Extractor & Pickler Decomposition | 6/6 | Complete | 2026-11-05 |
| 120. Semantic Helpers | 4/4 | Complete | 2026-11-05 |
| 121. Comment Cleanup | 5/5 | Complete | 2026-11-05 |
| 122. Milestone Closure | 2/2 | Complete | 2026-11-05 |
