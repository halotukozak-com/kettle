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
residuals. **v2.9** extends the tested Kotlin version matrix from 2 to 7 real lines. **v2.10** is a pure code-quality
refactor pass — no new Kotlin construct support, no new tested version, no new engine behavior — seeded by a
fresh Pass-1 cleanup audit finding oversized functions/files, duplication, missing semantic helpers, and
comment slop across `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`,
`kettle-metadata-frontend`, and `kettle-testkit`, with every phase's success criteria requiring a real
before/after test re-run proving byte-identical pass/fail/skip counts per touched module. **v2.11** continues
that refactor line with multiple parallel agents: deduplicating `AnnotationNode`/`METADATA_DESC`/
`URLClassLoader`/package-join/facade-name sites across `kettle-model`, `kettle-mapper`,
`kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`, and 5 Gradle build scripts; remodeling
`Scala3TypeRef` into a sealed hierarchy to structurally eliminate 5 `!!` pickler sites; reducing
callback-hell nesting in 5 named functions across `kettle-testkit`/`kettle-consumer-support`/
`kettle-consumer`/`kettle-mapper`; closing 4 further `requireNotNull`/`!!` modeling gaps; and trimming one
missing `@CacheableTask`, one semantic-helper gap, and comment volume/length at 15 worst-offender sites —
explicitly excluding the concurrent peer session's uncommitted `classfile`/`asm` ASM-library migration
throughout.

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
- ✅ **v2.10 Production-Readiness / Idiomatic-Kotlin Refactor Audit** — Phases 114-122 (SHIPPED 2026-11-05) —
  see [`.planning/milestones/v2.10-ROADMAP.md`](milestones/v2.10-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- 🔵 **v2.11 Idiomatic-Kotlin & Readability Refactor II** — Phases 123-130 (IN PROGRESS, roadmap created
  2026-11-05; 8/8 phases complete, Phase 130 closed 2026-11-06, whole-milestone gate zero regressions, 22/22
  requirements Complete; awaiting /gsd:audit-milestone and archival)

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

<details>
<summary>✅ v2.10 Production-Readiness / Idiomatic-Kotlin Refactor Audit (Phases 114-122) — SHIPPED 2026-11-05</summary>

- [x] Phase 114: Early Low-Risk Deduplication (4/4 plans) — completed 2026-11-04, DEDUP-01/DEDUP-02/DEDUP-05 Validated
- [x] Phase 115: FunctionMapping.kt Decomposition (5/5 plans) — completed 2026-11-05, REFACTOR-01 Complete
- [x] Phase 116: ClassDefMapping.kt Decomposition + Companion Dedup (6/6 plans) — completed 2026-11-05, REFACTOR-02/REFACTOR-03/DEDUP-03/DEDUP-04 Complete
- [x] Phase 117: ModuleMapping.kt Decomposition (4/4 plans) — completed 2026-11-05, REFACTOR-07 Complete
- [x] Phase 118: ClassDefMapping.kt File Split (3/3 plans) — completed 2026-11-05, REFACTOR-08 Complete
- [x] Phase 119: Front-End Extractor & Pickler Decomposition (6/6 plans) — completed 2026-11-05, REFACTOR-04/REFACTOR-05/REFACTOR-06 Complete
- [x] Phase 120: Semantic Helpers (4/4 plans) — completed 2026-11-05, HELPER-01/HELPER-02/HELPER-03 Complete
- [x] Phase 121: Comment Cleanup (5/5 plans) — completed 2026-11-05, COMMENT-01/COMMENT-02/COMMENT-03 Complete
- [x] Phase 122: Milestone Closure (2/2 plans) — completed 2026-11-05, whole-milestone gate zero regressions, 19/19 requirements Complete

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.10-ROADMAP.md`](milestones/v2.10-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.10-MILESTONE-AUDIT.md`](milestones/v2.10-MILESTONE-AUDIT.md) (status: passed, 19/19
requirements satisfied, 9/9 phases independently verified, zero critical cross-phase gaps). A pure
code-quality refactor pass across `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`,
`kettle-metadata-frontend`, and `kettle-testkit`: decomposed the largest functions/files, eliminated 5
duplication findings, added 3 semantic-helper requirements (closing one latent `JvmErasure.kt` gap as a
disclosed side effect), and stripped refactor-history/version-citation comment volume — every phase proven
behavior-preserving by a real before/after test re-run, not just a successful compile. Disclosed and
excluded a concurrent peer session's `f06e4903` ASM-wrapper migration as a foreign, non-phase commit
throughout.

</details>

- [x] **Phase 123: Test-Fixture & Production Duplication Cleanup** - Consolidate `AnnotationNode.value`/
  `METADATA_DESC`/`URLClassLoader` duplication into one shared helper, one shared constant, and the
  existing unused `InMemoryClassLoader` respectively.
- [x] **Phase 124: Model & Mapper Core Duplication Cleanup** - Consolidate the `jvmOwnerIsStatic` field
  declaration, `ModuleMapping.kt`'s facade-name re-derivation, and the package/simple-name join logic into
  single shared definitions.
- [x] **Phase 125: Scala3TypeRef Sealed-Hierarchy Remodel** - Remodel `Scala3TypeRef` into a sealed
  hierarchy, structurally eliminating 5 `!!` pickler sites.
- [x] **Phase 126: Callback-Hell Reduction** - Decompose 5 deeply-nested anonymous-object/lambda call
  chains into named helper functions, one level of nesting each.
- [x] **Phase 127: Remaining requireNotNull/!!/require() Invariant Fixes** - Close the 4 remaining
  independent modeling-gap `!!`/`requireNotNull` sites via named reasons, captured values, or a merged
  helper.
- [x] **Phase 128: Build Hygiene, Semantic Helper & Comment Cleanup** - Consolidate 2 Gradle build-script
  duplications, add a missing `@CacheableTask`, extract the one remaining raw-check-with-comment
  anti-pattern, and trim comment volume/length at 15 cited sites.
- [x] **Phase 129: RuntimeBackingPass.kt Decomposition** - Decompose `run()`'s 12 sealed-subtype branches
  into named functions, no 10-level nesting.
- [x] **Phase 130: Milestone Closure — Scope Guard & Validation** - Whole-repo scope guard, full-module
  before/after re-run, and requirements/roadmap/state bookkeeping.

## Phase Details

### Phase 123: Test-Fixture & Production Duplication Cleanup
**Goal**: Eliminate the `AnnotationNode.value`/`value` extraction duplication (9 sites/8 files),
the `METADATA_DESC` constant duplication (11 files), and the dormant `InMemoryClassLoader` test-loader
duplication (23 `URLClassLoader(` construction sites/14 files) — consolidating each into one shared
helper/constant/loader, with zero behavior change.
**Depends on**: Nothing (first phase)
**Requirements**: DEDUP-01, DEDUP-02, DEDUP-04
**Success Criteria** (what must be TRUE):
  1. A single shared helper function for `AnnotationNode.value`/`value` extraction exists (one
     production definition reused by `MetadataReader.kt`, plus all 7 cited test call sites rewired to call
     it) — grep for the old independently-reimplemented extraction logic returns zero matches outside that
     helper's own definition.
  2. `METADATA_DESC` exists as one shared constant, referenced (not redefined) by all 11 previously-
     duplicating files.
  3. All 23 cited `URLClassLoader(` construction sites across the 14 cited files are routed through the
     existing `InMemoryClassLoader.kt` helper; grep for raw `URLClassLoader(` construction in those files
     outside `InMemoryClassLoader.kt`'s own definition returns zero matches.
     *Premise correction (2026-11-05 research):* the real count is 21 sites / 15 files. 14 sites / 11 files
     plus `InMemoryClassLoader.kt` itself route through a new `urlClassLoaderOf` factory in `kettle-util`
     (`InMemoryClassLoader.kt` sits in kettle-tasty-emitter's test source set, unreachable from
     kettle-testkit:main and kettle-compiler-plugin:test). 6 sites / 3 files
     (`ModuleFacadeRuntimeBackingTest.kt`, `RuntimeBackingPassTest.kt`, `ClassFileEditorTest.kt`) are inside the
     concurrent ASM-migration edit zone and are deferred (recorded in the phase's `deferred-items.md`); the
     grep-to-zero excludes them and `emitter/{classfile,asm}/` by path.
  4. A real before/after test re-run for `kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`,
     `kettle-compiler-plugin`, and `kettle-tasty-emitter` produces identical pass/fail/skip counts to the
     pre-change baseline.
**Plans**: 4 plans
Plans:
- [x] 123-01-PLAN.md — DEDUP-01/02: widen MetadataReader's value/METADATA_DESC, delete 7 test copies + 3 inline literals (helper renamed `value`, not `annotationValue` — see 123-01-SUMMARY.md)
- [x] 123-02-PLAN.md — DEDUP-04: urlClassLoaderOf in kettle-util (test-first), kettle-testkit main dep, ScalaOracle/InMemoryClassLoader/3 testkit sites — see 123-02-SUMMARY.md
- [x] 123-03-PLAN.md — DEDUP-04: 9 kettle-compiler-plugin sites, hazard-excluded grep-to-zero — found/fixed a real Path-is-Iterable flattening bug along the way, see 123-03-SUMMARY.md
- [x] 123-04-PLAN.md — 5-module two-worktree before/after gate, deferred-items.md, close DEDUP-01/02/04 — see 123-04-SUMMARY.md

**CLOSED 2026-11-05** — all 4/4 plans complete. Success Criterion 4 evidenced by `123-GATE-EVIDENCE.md`
(5/5 modules byte-identical per-testcase before/after); Criterion 3 closed per its own stated premise
correction (14 actionable sites + helper via `urlClassLoaderOf`, 6 hazard sites deferred to
`deferred-items.md`, not dropped). DEDUP-01, DEDUP-02, DEDUP-04 all `[x]` Complete in `REQUIREMENTS.md`.

### Phase 124: Model & Mapper Core Duplication Cleanup
**Goal**: Consolidate the `jvmOwnerIsStatic` field declaration, `ModuleMapping.kt`'s 6 sites that
re-derive a facade's qualified name instead of reusing `facade.fullName`, and the package/simple-name
join-logic reimplemented 5-6 times across `kettle-model` and `kettle-tasty-emitter` — each into a single
shared definition, with zero behavior change. Sequenced before Phase 125's `Scala3TypeRef` remodel so that
invasive change lands on an already-deduplicated `Scala3Tree.kt` rather than reconciling two concurrent
edits to the same lines.
**Depends on**: Nothing (independent of Phase 123)
**Requirements**: DEDUP-03, DEDUP-07, DEDUP-08
**Success Criteria** (what must be TRUE):
  1. `jvmOwnerIsStatic` is declared exactly once in `Scala3Tree.kt` (not at both `:340` and `:469`), with
     `FunctionMapping.kt`'s `:496` use site unaffected.
     *Corrected 2026-11-05:* Kotlin requires each data-class constructor property in its own constructor,
     so the contract (type + KDoc) is declared once on the sealed interface `Scala3JvmBackedMember` and
     `Scala3DefDef`/`Scala3ValDef` carry KDoc-less override vals; a shared holder type was rejected because
     it would rewrite ~50 construction sites and `RuntimeBackingSpecBuilders.kt` in the live
     `emitter/classfile/` edit zone.
  2. All 6 cited sites in `ModuleMapping.kt` (`:104,132,186,335,358,382`) that previously re-derived
     `"$pkg.${facade.simpleName}.$x"` now call `facade.fullName` directly; grep for that re-derivation
     pattern in `ModuleMapping.kt` returns zero matches.
  3. The package/simple-name join logic (`if (packageName == null) simpleName else
     NES("$packageName.$simpleName")`) exists as one shared helper, called from all 5-6 previously-
     independent sites across `Scala3Tree.kt`, `KotlinDecls.kt`, and `MinimalClassDef.kt`.
  4. A real before/after test re-run for `kettle-model`, `kettle-mapper`, and `kettle-tasty-emitter`
     produces identical pass/fail/skip counts to the pre-change baseline.
**Plans**: 3 plans
- [x] 124-01-PLAN.md — qualifiedName helper in kettle-util + 6 package/simple-name join sites (DEDUP-08)
- [x] 124-02-PLAN.md — ModuleMapping facade.fullName reuse with exact-name pins + Scala3JvmBackedMember (DEDUP-07, DEDUP-03)
- [x] 124-03-PLAN.md — two-worktree before/after gate, scope guard, closure — see 124-GATE-EVIDENCE.md

**CLOSED 2026-11-05** — all 3/3 plans complete. Success Criterion 4 evidenced by `124-GATE-EVIDENCE.md`
(kettle-model/kettle-tasty-emitter byte-identical per-testcase; kettle-util +4/kettle-mapper +5 allowed
additions, all PASS); Criteria 1-3 re-confirmed by their own greps re-run on PHASE_HEAD content, with
Criterion 1's premise correction stated above (`all=3`, not 1). All 5 downstream consumers (including
`kettle-compiler-plugin`) compile clean on PHASE_HEAD. DEDUP-03, DEDUP-07, DEDUP-08 all `[x]` Complete in
`REQUIREMENTS.md`. Out-of-scope join/qualified-name sites recorded in `deferred-items.md`.

### Phase 125: Scala3TypeRef Sealed-Hierarchy Remodel
**Goal**: `Scala3TypeRef` is remodeled from one flat data class with nullable fields and 4 `require()`s in
its own `init {}` into a sealed hierarchy of its 3-4 mutually exclusive variants (top-level package-rooted,
type-parameter, owner-qualified nested, alias), structurally eliminating all 5 `ref.packageName!!`/
`owner.packageName!!` sites in `Scala3TreePickler.kt` — with zero behavior change. The highest-risk,
most-invasive item in this milestone; deliberately isolated as its own phase.
**Depends on**: Phase 124 (lands on the already-deduplicated `Scala3Tree.kt` field declaration and
join-logic helper rather than reconciling two concurrent edits to the same declaration)
**Requirements**: INVARIANT-01
**Success Criteria** (what must be TRUE):
  1. `Scala3TypeRef` is a sealed hierarchy with one subtype per variant, replacing the single flat data
     class and its nullable fields.
  2. All 4 `require()` calls in the old `init {}` block are gone, each invariant now structurally
     guaranteed by the correct variant's own constructor shape.
     *(Corrected 2026-11-05: the 4 requires didn't vanish — they left the type entirely. `Scala3TypeRef`'s
     sealed base/subtypes have no `init {}` at all; each R1-R4 message now runs exactly once, verbatim,
     inside the companion flat-shape factory `operator fun invoke`, which stays the validating entry point
     for callers whose inputs are genuinely flat/nullable (kettle-mapper's `pkg: NonEmptyString?`, the
     off-limits `RuntimeBackingSpecBuilders.kt`, and the test suites). Deleting that factory is deferred —
     see `deferred-items.md`.)*
  3. All 5 cited `!!` sites in `Scala3TreePickler.kt` (`:1311,1316,1325,1403,1643`) are gone, replaced by
     exhaustive matching / smart-cast access to the now-guaranteed-non-null field on the correct variant.
     *(Corrected 2026-11-05: the stale line numbers above drifted since planning; measured fresh at
     `PHASE_BASE` they were `:1294,1299,1308,1386,1631`. The `:1631` site unwrapped `Scala3ClassDef.packageName`,
     not a `Scala3TypeRef` field — the original research mis-attributed it. It closed via a new
     `Scala3ClassDef.selfRef()` extension reusing the shared `qualifier()` helper, not by touching
     `Scala3TypeRef` itself. All 5 confirmed gone on `PHASE_HEAD`.)*
  4. A real before/after test re-run for `kettle-model` and every downstream-dependent module
     (`kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-metadata-frontend`,
     `kettle-consumer`) produces identical pass/fail/skip counts to the pre-change baseline.
     *(Corrected 2026-11-05: `kettle-compiler-plugin`, `kettle-metadata-frontend` and `kettle-consumer` have
     zero `Scala3TypeRef` references (measured), so per Phase 124's own precedent for transitive consumers
     they were gated compile-only, not with a full test re-run; `kettle-testkit` and `kettle-gradle-plugin`
     were added to the compile-only set since both depend on kettle-model/mapper/tasty-emitter. The 3 real
     gate modules — kettle-model, kettle-mapper, kettle-tasty-emitter — got the full before/after test
     re-run: byte-identical per-testcase except 6 disclosed new pure-addition tests on kettle-model. See
     `125-GATE-EVIDENCE.md`.)*
  5. `git diff` shows zero touches under `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/
     {classfile,asm}/`.
     *(Corrected 2026-11-05: the raw `PHASE_BASE..PHASE_HEAD` git-range diff is NOT empty here (27 files) —
     but every one of those 27 attributes to exactly 3 commits (`9f3fe0e7`, `1cb31f2c`, `31744998`) that are
     foreign to this phase's own scope, landed because the user explicitly lifted the milestone-wide
     `classfile/asm` exclusion mid-phase to authorize unrelated emitter work in parallel (see `59377cff`).
     None of Phase 125's own 9 commits touches either path (confirmed individually, zero hits). The
     criterion holds in its intended sense — this phase's own work never needed to touch classfile/asm —
     just not as a literal raw-range diff once other authorized work shares the range. See
     `125-GATE-EVIDENCE.md`'s "Criterion 5 — CORRECTED" section.)*
**Plans**: 4 plans

Plans:
- [x] 125-01-PLAN.md — GREEN-first pins: R2-R4 messages, ref-shape accessors, JvmErasure, pickler bytes per dispatch path. COMPLETE 2026-11-05 (2 tasks): pinned R2-R4's exact measured messages (only R1 had a test before) plus every ref shape's accessors/equals/hashCode in `Scala3TreeTest.kt` (64→77 tests), `JvmErasure.internalNameOf`/`.descriptor()` per shape in `JvmErasureTest.kt` (4→16 tests), and 9 of 10 named `Scala3TreePickler` dispatch paths at the byte level (AST + name-table SHA-256) in a new `Scala3TypeRefPicklingPinTest.kt`. All GREEN on the first run (true GREEN-first, not RED-then-fix). Dropped shape 10 (CRTP self-bound inside a nested class) as a disclosed gap — see 125-01-SUMMARY.md. PHASE_BASE `5c724015` and GATE_BASE `86918e86` recorded in `125-GATE-EVIDENCE.md`. Zero production-code touches confirmed (`git diff --stat PHASE_BASE..HEAD -- '*/src/main/*'` empty); INVARIANT-01 deliberately left `[ ]` — plan 04 closes it after the full phase gate.
- [x] 125-02-PLAN.md — sealed Scala3TypeRef (TopLevel/TypeParam/Nested/Alias) + validating flat-shape factory + JvmErasure exhaustive match, one atomic commit. COMPLETE 2026-11-05 (2 tasks, 1 commit `e1d5b967`): `Scala3TypeRef` is now sealed with 4 data-class variants and zero stored nullable fields/`init{}`; a companion `operator fun invoke` re-validates the old flat shape (R1-R4 verbatim) and dispatches to the matching variant, keeping all ~300+ existing construction sites compiling unchanged; `JvmErasure.internalNameOf`/`.descriptorOf` migrated to exhaustive `when (ref)` dispatch (removed one now-dead `packageName == null` arm); all 7 real `.copy(typeArguments = ...)` sites switched to `withTypeArguments(...)`. All of Plan 01's pins green with zero edits (`Scala3TreeTest` 83, `JvmErasureTest` 16, `Scala3TypeRefPicklingPinTest` 9/9 byte-hashes unchanged); criterion-5 grep over the commit range = 0. INVARIANT-01 deliberately left `[ ]` — plan 04 closes it. See 125-02-SUMMARY.md.
- [x] 125-03-PLAN.md — Scala3TreePickler.kt's 5 `packageName!!` replaced by exhaustive variant matching, byte-identical. COMPLETE 2026-11-05 (2 tasks, 1 commit `2fd7150d`): `typeRef()`/`ownerModuleTypeRef()`/`classSymbolRef()` now dispatch over the sealed variants exhaustively, each a smart-cast non-null read; a shared `qualifier()` helper and a new `Scala3ClassDef.selfRef()` extension (the latter resolves `classSymbolRef`'s `!!`, which unwrapped `Scala3ClassDef.packageName`, not `Scala3TypeRef` itself — the research's attribution of that site was wrong). 2 factory sites migrated to subtype constructors (`targetNameAnnotation`, the owner-smart-cast nested-companion site); `nestedObjectMembers`'s `standaloneOwner` site stays on the flat factory since `Scala3ObjectDef.packageName` is nullable. Byte-identical: `Scala3TypeRefPicklingPinTest` 9/9 and `Scala3TreePicklerTest` 67/67 unchanged, full `kettle-tasty-emitter` suite 740/740 (0 failures), independently re-verified. `namesOwnerClass` and the other listed functions untouched (confirmed via diff). INVARIANT-01 deliberately left `[ ]` — plan 04 closes it. See 125-03-SUMMARY.md.
- [x] 125-04-PLAN.md — two-worktree before/after gate, criterion corrections, deferred items, close INVARIANT-01. COMPLETE 2026-11-05 (2 tasks, 2 commits `640d65f2`/pending): two-detached-worktree before/after proof (`GATE_BASE` `86918e86` vs `PHASE_HEAD` `c8ef67f1`) across kettle-model/kettle-mapper/kettle-tasty-emitter — byte-identical per-testcase except the 6 disclosed kettle-model additions; 5 downstream modules compile clean; warnings not increased. 8 commits foreign to this phase's own scope (landed because the milestone-wide `classfile/asm` exclusion was lifted mid-phase) individually attributed and excluded from the scope guard and criterion 5, which is corrected rather than failed. C1/C2/C3 all PASS on `PHASE_HEAD` content. See `125-GATE-EVIDENCE.md`, `125-04-SUMMARY.md`, `deferred-items.md`.

### Phase 126: Callback-Hell Reduction
**Goal**: Each of the 5 cited nested-lambda/anonymous-object call chains is decomposed into named helper
functions so no single scope holds more than one anonymous-object override or multi-level scope-function
nesting, with zero behavior change.
**Depends on**: Nothing (independent of Phases 123-125; note `CALLBACK-05` touches `ModuleMapping.kt`,
already restructured by Phase 124's `DEDUP-07` — running after that phase avoids compounding in-flight
edits to the same file, though phase-sequential execution already guarantees this)
**Requirements**: CALLBACK-01, CALLBACK-02, CALLBACK-03, CALLBACK-04, CALLBACK-05
**Success Criteria** (what must be TRUE):
  1. `ClassFileFacts.kt`'s `referencesFrom` (previously a 6-7-level nested ASM double-visitor) no longer
     holds more than one anonymous-object override in any single scope; each visitor override is extracted
     into a named helper function.
     *(Corrected 2026-11-06: the method-visitor overrides were extracted onto a named private class
     `MemberRefMethodVisitor`, each override a named member function, not into free helper functions. This
     is the in-repo precedent (`InlineBodyTransplantRuntimeBacking.kt`'s `CapturingMethodVisitor`), because
     an ASM `MethodVisitor` callback can only be supplied by overriding. The `.class`-file walk shared with
     `readAll` became one `classFilesUnder` helper.)*
  2. `ClassFileFacts.kt`'s `readAll` no longer nests `buildMap{}`/`use{}`/`forEach{}` three levels deep.
  3. `KotlinJarClassifier.kt`'s `isKotlinRuntimeJar` no longer nests `use{}`/`use{}`/`any{}` three levels
     deep, and its two `||`-joined `any{}` calls are each extracted so the boolean branch is independently
     readable.
  4. `DerivedJarAssembler.kt`'s `assembleFromModule` COPY-FIRST explode block no longer nests
     `ZipFile.use{}`/`getInputStream.use{}` around a `for`/`if`/`else`; extracted into a named helper.
  5. `ModuleMapping.kt`'s `migrateMethods` no longer nests `for`/`if`/`buildList{}`/`for`/`if`-`else`/
     `context{}`; extracted into a named helper that flattens the control flow.
     *(Corrected 2026-11-06: the cited span moved to lines 169-202 at PHASE_BASE, a 1-line drift from Phase
     124's DEDUP-07. The helper is a local `fun keptMovingMethods` -- no visibility modifier -- because
     `FacadeRef` is a data class local to the enclosing function.)*
  6. A real before/after test re-run for `kettle-testkit`, `kettle-consumer-support`, `kettle-consumer`,
     `kettle-mapper`, and every downstream-dependent module produces identical pass/fail/skip counts to the
     pre-change baseline.
     *(Corrected 2026-11-06: the measured 8-module gate set is `kettle-mapper`, `kettle-testkit`,
     `kettle-consumer-support`, `kettle-consumer` (the 4 touched modules) plus their downstream consumers
     `kettle-tasty-emitter`, `kettle-coroutines-runtime`, `kettle-gradle-plugin`, `kettle-compiler-plugin`
     (measured from `project(":...")` declarations). All 8 got a real `test --rerun`, not a compile-only
     check, run in two detached worktrees one after the other -- never in parallel -- because
     `~/.kettle/consumer-cache` is shared machine-wide across both trees. See `126-GATE-EVIDENCE.md`.)*
**Plans**: 5 plans

Plans:
- [x] 126-01-PLAN.md — ClassFileFacts.kt: `classFilesUnder` helper flattens `readAll` (CALLBACK-02); `referencesFrom`'s anonymous MethodVisitor becomes named `MemberRefMethodVisitor` (CALLBACK-01). COMPLETE 2026-11-05 (2 tasks, 1 commit `c2c50694`): `readAll` is now a single expression over a shared `classFilesUnder(rootDir)` helper (no `buildMap{}`/`use{}`/`forEach{}` stack); `referencesFrom`'s anonymous `ClassVisitor` holds exactly one override (`visitMethod`), returning a new named `private class MemberRefMethodVisitor` instead of a second anonymous `object : MethodVisitor`. `classFilesUnder` is reused by both functions, removing a duplicated `.class`-filter predicate. `ClassFileFactsTest` (7 tests: 3 on `referencesFrom`, 1 on `readAll`, 3 on `read`) identical before/after; verbatim-move proof over the moved override bodies showed `hits=1`; no new compiler warnings. `REQUIREMENTS.md` deliberately left untouched (CALLBACK-01/02 stay Pending) — plan 05 closes them after the full phase gate. See `126-01-SUMMARY.md`.
- [x] 126-02-PLAN.md — KotlinJarClassifier.kt: `isKotlinRuntimeJar`'s zip signals split into `hasRuntimeComponentManifestMarker`/`hasKotlinModuleEntry` (CALLBACK-03). COMPLETE 2026-11-05 (1 task, 1 commit `8c5db724`): `isKotlinRuntimeJar`'s body is now `KOTLIN_RUNTIME_JAR_NAME_PREFIXES.any { ... } || ZipFile(jar).use { zip -> hasRuntimeComponentManifestMarker(zip) || hasKotlinModuleEntry(zip) }`, both check bodies moved verbatim into the two new named predicates with short-circuit order preserved. `KotlinJarClassifierTest` (12 tests) and `KettleDoctorReportTest` (9 tests) identical before/after; verbatim-move proof `hits=1` for both predicate bodies; only 1 `.any {` remains inside the function's own body. `REQUIREMENTS.md` deliberately left untouched (CALLBACK-03 stays Pending) — plan 05 closes it after the full phase gate. See `126-02-SUMMARY.md`.
- [x] 126-03-PLAN.md — kettle-consumer DerivedJarAssembler.kt: COPY-FIRST explode block extracted into `explodeIntoWorkDir` (CALLBACK-04). COMPLETE 2026-11-06 (1 task, 1 commit `86ac1378`): `assembleFromModule` no longer contains `ZipFile(`, `getInputStream`, or the signed/unsigned `if`/`else` -- it calls the single named helper `explodeIntoWorkDir(plainJar, work)`, placed beside its sibling `writeJarDeterministically`. `DerivedJarAssemblerTest` (9 tests) identical before/after; verbatim-move proof over both the comment and the block showed `hits=1` each; no new compiler warnings (0 `DerivedJarAssembler`-specific `w:` lines before and after). `REQUIREMENTS.md` deliberately left untouched (CALLBACK-04 stays Pending) -- plan 05 closes it after the full phase gate. See `126-03-SUMMARY.md`.
- [x] 126-04-PLAN.md — ModuleMapping.kt: sibling local `fun keptMovingMethods` flattens `migrateMethods` (CALLBACK-05). COMPLETE 2026-11-05 (1 task, 1 commit `b68526bc`): the per-origin "keep non-colliding methods, refuse the rest" `buildList`/`for`/`if`-`else`/`context{}` block extracted into a new sibling local `fun keptMovingMethods(ref, originFacade, moving, seen)`, declared beside `migrateMethods` inside `resolveNameCollision`'s `breakable{}` body — no visibility modifier, no `context(...)` header needed (compiled first try, matching the Phase 117 precedent). `migrateMethods` is now 2 levels deep (`for`/`if`). `kettle-mapper` suite (445 tests) and `CrossFileToplevelMergeTest` (18 tests) identical before/after; verbatim-move proof `hits=1`; 0 new compiler warnings. `REQUIREMENTS.md` deliberately left untouched (CALLBACK-05 stays Pending) — plan 05 closes it after the full phase gate. See `126-04-SUMMARY.md`.
- [x] 126-05-PLAN.md — two-worktree before/after gate over 8 modules, criterion corrections, deferred items, close CALLBACK-01..05. COMPLETE 2026-11-06 (2 tasks, 2 commits `070ebde9`/`3c082704`): two-detached-worktree before/after proof (`PHASE_BASE` `ba4d9610` vs `PHASE_HEAD` `860756ac`) across all 8 gate modules -- byte-identical per-testcase on all 8 (`kettle-gradle-plugin`'s 22 `FAILED` testcases reproduce identically on both sides, root-caused to a pre-existing `DerivedJarCache.Companion` Scala/Kotlin mismatch unrelated to this phase); warnings not increased on any of the 4 touched modules (all equal, 6/52/5/4). C1-C6 all PASS on `PHASE_HEAD` content. Scope guard = exactly the 4 expected files; comment-hygiene guard = 0. See `126-GATE-EVIDENCE.md`, `126-05-SUMMARY.md`, `deferred-items.md`.

### Phase 127: Remaining requireNotNull/!!/require() Invariant Fixes
**Goal**: The 4 smaller, independent `requireNotNull`/`!!` sites are each resolved by a named reason, a
single captured non-null value, or a merged helper function — closing real modeling gaps rather than
asserting past them, with zero behavior change.
**Depends on**: Nothing (independent of Phase 125's `INVARIANT-01` — these 4 root causes are unrelated to
the `Scala3TypeRef` remodel, per the audit)
**Requirements**: INVARIANT-02, INVARIANT-03, INVARIANT-04, INVARIANT-05
**Success Criteria** (what must be TRUE):
  1. `Scala3TastyEmitter.kt:99`'s bare `requireNotNull(unit.objectDef)` now carries either a named reason
     message or is restructured through a small helper documenting the module-class-path-implies-objectDef
     invariant once.
     *(Corrected 2026-11-06: fixed with a named reason message, the research's Option A — a single-line
     `requireNotNull(unit.objectDef) { "..." }` in `Scala3TastyEmitter.kt` stating the
     moduleClassPath-implies-objectDef invariant. The research's Option B alternative, a `moduleClassFile`
     bundling accessor on `Scala3SourceUnit` in `kettle-model`, was not taken because it would have widened
     the phase's scope into a second module for no behavior-change benefit.)*
  2. `NestedClassRouting.kt:187`'s `innerRefusalReason(this, bad)!!` recompute-after-filter is replaced by
     a single captured value (e.g. via `.mapNotNull`), with zero duplicate computation and zero bare `!!`.
  3. `VarargOverloadDisambiguation.kt:109`'s `d.varargElementInternalName!!` is replaced by a captured
     non-null value at the point of knowledge, removing the recompute-after-filter shape.
     *(Corrected 2026-11-06: the `!!` measured at `PHASE_BASE` was at line **110**, not 109 — a 1-line
     citation drift from the original research. 127-GATE-EVIDENCE.md's C3 grep confirms `:110` on
     unmodified `PHASE_BASE` content.)*
  4. `unrepresentableReason`/`unrepresentableConstruct` are merged into one function returning a single
     nullable `UnrepresentableInfo(construct, reason)`-shaped value, with the bare `!!` at
     `FunctionMapping.kt:226` and `KotlinToScala3Mapper.kt:163` both gone.
     *(Corrected 2026-11-06: Path A was taken — `UnrepresentableInfo.construct` is non-null by construction
     (every leaf branch of the merged `unrepresentableInfo` builds a non-null `construct` alongside its
     `reason`), so no assertion replaced the two old `!!` sites; they simply disappeared along with the
     second parallel function. `KotlinToScala3Mapper.kt`'s `refuseAndAbortIfUnrepresentable` had a dead
     `fallbackConstruct` parameter and ModuleMapping.kt's one call-site argument for it; both were removed
     after a dedicated probe on unmodified code (detached worktree, non-throwing instrumentation markers, a
     9-shape pin test) found zero construct/reason nullness mismatch across all 9 shapes plus the full
     `kettle-mapper` suite — closing Phase 127 research's Open Question 1 with measurement, not assumption
     (see 127-04-SUMMARY.md). The two old function names (`unrepresentableReason`/`unrepresentableConstruct`)
     remain as one-line delegates over the new `unrepresentableInfo`, so none of the ~30 existing test call
     sites needed to change.)*
  5. A real before/after test re-run for `kettle-tasty-emitter`, `kettle-mapper`, and every
     downstream-dependent module produces identical pass/fail/skip counts to the pre-change baseline.
     *(Corrected 2026-11-06: the measured gate set, re-derived fresh from `project(":...")` declarations at
     gate time, is the 7 modules `kettle-mapper`, `kettle-tasty-emitter` (touched) plus their full downstream
     closure `kettle-consumer`, `kettle-testkit`, `kettle-compiler-plugin`, `kettle-coroutines-runtime`,
     `kettle-gradle-plugin` — matching the roadmap's original expectation exactly. All 7 got a real
     `test --rerun`, run in two detached worktrees one after the other (never in parallel), because
     `~/.kettle/consumer-cache` is shared machine-wide across both trees, per Phase 126's own precedent. See
     `127-GATE-EVIDENCE.md`.)*
**Plans**: 5 plans

Plans:
- [x] 127-01-PLAN.md — Scala3TastyEmitter.kt: named reason on the module-class `requireNotNull(unit.objectDef)` (INVARIANT-02). COMPLETE 2026-11-06 (1 task, 1 commit `f03bc949`): line 99's bare `requireNotNull(unit.objectDef)` now carries a named reason stating the moduleClassPath-implies-objectDef invariant; zero other line changed. Baseline/after JUnit XML on `Scala3TastyEmitterTest` identical (7/7, 0 failures) both sides. Left `EmittedDependency.kt:42`'s identical-shape bare `!!` untouched (out of INVARIANT-02's cited scope; recorded in `deferred-items.md`). See 127-01-SUMMARY.md.
- [x] 127-02-PLAN.md — NestedClassRouting.kt: `.mapNotNull` captures `(decl, reason)` once, removing `innerRefusalReason(this, bad)!!` (INVARIANT-03). COMPLETE 2026-11-06 (1 task, 1 commit `d962b53c`): `emittableNestedDecls()`'s refusal block now computes `innerRefusalReason` exactly once per inner decl via `.mapNotNull`, carrying the captured `(decl, reason)` pair through the refusal loop; the file's sole `!!` is gone. `InnerClassMappingTest` (7 tests) identical before/after. See 127-02-SUMMARY.md.
- [x] 127-03-PLAN.md — VarargOverloadDisambiguation.kt: `.mapNotNull` captures the non-null vararg element name, removing `d.varargElementInternalName!!` (INVARIANT-04). COMPLETE 2026-11-06 (1 task, 1 commit `72b03cd8`): `targetNames`'s `varargs` list captures the vararg element name once via `mapNotNull { [def, d] -> d.varargElementInternalName?.let { def to it } }`, removing the file's sole `!!`. Measured the `!!` at `PHASE_BASE` line 110 (not the stale `:109` citation — corrected above). `VarargOverloadDisambiguationTest` (15 tests) identical before/after. See 127-03-SUMMARY.md.
- [x] 127-04-PLAN.md — Scala3TypeMapping.kt: probe the construct/reason nullness premise, merge into one `unrepresentableInfo` with thin delegates, remove the `!!` in FunctionMapping.kt/KotlinToScala3Mapper.kt (INVARIANT-05). COMPLETE 2026-11-06 (2 tasks, 1 landed commit `7d1f5e81` + a probe-only worktree task with no commit): probed the old construct/reason nullness-mismatch premise on unmodified code (detached worktree, non-throwing instrumentation, 9-shape pin test) and found zero disagreement, deciding Path A (non-null-by-construction `UnrepresentableInfo`) over the research's more defensive Path B. Merged `unrepresentableConstruct`/`unrepresentableReason` into one `DeepRecursiveFunction` returning `UnrepresentableInfo(construct, reason)?`; both old bare `!!` sites (`FunctionMapping.kt`, `KotlinToScala3Mapper.kt`) gone; dead `fallbackConstruct` parameter/argument/comment removed. 4 files, zero test-call-site changes needed (old names kept as delegates). Targeted 6-class + full `kettle-mapper` suite (445 tests) identical before/after; warnings unchanged (6 both sides). See 127-04-SUMMARY.md.
- [x] 127-05-PLAN.md — two-worktree before/after gate over the 7-module closure, citation corrections, deferred items, close INVARIANT-02..05. COMPLETE 2026-11-06 (2 tasks, 3 commits `74f42561`/pending/pending): re-derived the 7-module downstream closure fresh from `project(":...")` declarations (matched the roadmap's original set exactly); two-detached-worktree before/after proof (`PHASE_BASE` `0bf9e992` vs `PHASE_HEAD` `896d16c3`) across all 7 — byte-identical per-testcase on every module (`kettle-gradle-plugin`'s 22 `FAILED` testcases reproduce identically on both sides, the same pre-existing `DerivedJarCache.Companion` mismatch Phase 126 found); warnings not increased on either touched module (6/6 and 70/70, both equal); scope guard = exactly the phase's own 7 files across 4 refactor commits; comment-hygiene guard = 0. `deferred-items.md` written (new): (a) `EmittedDependency.kt:42`'s own bare `!!`, same shape as INVARIANT-02 but out of its cited scope; (b) the ~30 existing test call sites of the two old delegate function names, a deliberate scope decision not a leftover; (c) 127-04's probe closing Open Question 1. See `127-GATE-EVIDENCE.md`, `deferred-items.md`, `127-05-SUMMARY.md`.

**CLOSED 2026-11-06** — all 5/5 plans complete. Success Criterion 5 evidenced by `127-GATE-EVIDENCE.md` (7/7
modules byte-identical per-testcase before/after); Criteria 1/3/4 closed per their own stated corrections
above. INVARIANT-02, INVARIANT-03, INVARIANT-04, INVARIANT-05 all `[x]` Complete in `REQUIREMENTS.md`.
Out-of-scope same-pattern sites recorded in `deferred-items.md`, not dropped.

### Phase 128: Build Hygiene, Semantic Helper & Comment Cleanup
**Goal**: Consolidate the two duplicated Gradle build-script blocks, add the missing `@CacheableTask`
annotation, extract the one remaining "semantic helper over raw check" anti-pattern into a named extension
property, and reduce comment count and length at the 15 cited worst-offender sites — with zero behavior
change outside the comment-only edits.
**Depends on**: Nothing (independent of all prior phases; `HELPER-01` touches `FunctionMapping.kt`, already
restructured by Phases 124 and 127 — running last among those avoids compounding in-flight edits, though
phase-sequential execution already guarantees this)
**Requirements**: DEDUP-05, DEDUP-06, BUILD-01, HELPER-01, COMMENT-01
**Success Criteria** (what must be TRUE):
  1. The JUnit5-class-level-parallelism Gradle probe block exists exactly once (one shared `buildSrc`
     convention/function), consumed by `kettle-mapper/build.gradle.kts`,
     `kettle-metadata-frontend/build.gradle.kts`, and `kettle-model/build.gradle.kts` instead of 3 verbatim
     copies.
     *(Corrected 2026-11-06: the block is 10 lines (`tasks.test {` to `}`), measured at
     `kettle-mapper:27-36`, `kettle-metadata-frontend:34-43`, `kettle-model:25-34` at `PHASE_BASE`; the
     shared form is a plain `Project` extension function in `KettleGradleHelpers.kt`, the repo's only
     `buildSrc` idiom for this kind of cross-module duplication.)*
  2. The toolchain-launcher line exists exactly once, consumed the same way by
     `kettle-runtime/build.gradle.kts` and `kettle-coroutines-runtime/build.gradle.kts`.
     *(Corrected 2026-11-06: the helper is `jdk21Launcher(): Provider<JavaLauncher>`. Its research-stage Open
     Question 1 — whether `extensions.getByType<JavaToolchainService>()` compiles in `buildSrc` against the
     pinned Gradle 9.8.2 — closed by measurement: it compiled on the first attempt, no fallback to the
     Java-class-literal form needed.)*
  3. `buildSrc/src/main/kotlin/DeriveKettleJar.kt`'s custom task class is annotated `@CacheableTask`.
     *(Corrected 2026-11-06: cacheability proven by a manual `--build-cache` FROM-CACHE run on both the
     `PHASE_BASE` and `PHASE_HEAD` worktrees, not an automated test — `buildSrc` has no test harness in this
     repo, an accepted Wave-0 gap. See `128-GATE-EVIDENCE.md`.)*
  4. `FunctionMapping.kt:615`'s `val isUnaryAlias = aliasName.startsWith("unary_")` is replaced by a named
     extension property (e.g. `isUnaryOperatorAliasName`) matching the project's established `is*`-
     extension-property house style, with its preceding explanatory comment removed as redundant.
     *(Corrected 2026-11-06: the site was `:610`, not `:615`, at `PHASE_BASE` — the original citation had
     drifted stale. The preceding 14-line comment was compressed to 3 lines rather than removed outright,
     because it held two facts nothing else in the code states: scalac rejects bare prefix syntax on a
     paramful `unary_` method [proof: `OperatorOverloadAcceptanceTest`], and an extension-receiver alias
     keeps its own parameter clause.)*
  5. Comment count and length are measurably reduced at all 15 cited worst-offender sites (e.g.
     `MillClasspathOverrideProbeTest.kt:64,147,153,170`, `Http4kConsumerProofTest.kt:72,204-205,309`) — a
     grep for GSD phase/plan/requirement-ID citation strings and refactor-history phrasing in the touched
     files returns zero matches.
     *(Corrected 2026-11-06: the grep-to-zero holds at the 15 cited sites plus the 4 disclosed same-file
     widenings (full POST-FIX/PRE-FIX sweep in `MultiFileClassGroundTruthTest.kt`, full stage relabel in
     `ShadowMavenRepoProbeTest.kt`, extra Lens-KDoc content in `Http4kConsumerProofTest.kt`, the "today"
     sentence in `KotlinxDatetimeConsumerProofTest.kt`). A literal whole-file zero is not achievable without
     renaming evidence-file basenames and `[TAG-NN]` log tags, which are code identifiers pointing at
     committed archived evidence, not comment prose — see `deferred-items.md`. The broader residual census
     across all 7 files falls from 77 hits to 51, and `ConsumerJarProofTest.kt` keeps 3 pre-existing
     "former 3.3.8" measurement-report strings outside the 15 cited sites, a disclosed residual, not a gap.)*
  6. A real before/after test re-run for `buildSrc`, `kettle-mapper`, `kettle-gradle-plugin`, and
     `kettle-testkit` produces identical pass/fail/skip counts to the pre-change baseline (comment/
     build-script-only changes aside from criterion 4's one-site extraction).
     *(Corrected 2026-11-06: the measured gate set, re-derived fresh from `project(":...")` declarations at
     gate time, is the 10 modules `kettle-model`, `kettle-metadata-frontend`, `kettle-mapper`,
     `kettle-tasty-emitter`, `kettle-consumer`, `kettle-runtime`, `kettle-testkit`, `kettle-compiler-plugin`,
     `kettle-coroutines-runtime`, `kettle-gradle-plugin` plus `buildSrc` — not the 4 originally cited.
     `buildSrc` has no test source set and is proven instead by criterion 3's FROM-CACHE run and its own
     compiler-warning count. All 10 real modules got a real `test --rerun`, in two detached worktrees run one
     after the other (never in parallel), because `~/.kettle/consumer-cache` is shared machine-wide. See
     `128-GATE-EVIDENCE.md`.)*
**Plans**: 4 plans

Plans:
- [x] 128-01-PLAN.md — buildSrc: `enableJUnit5ClassLevelParallelism()` + `jdk21Launcher()` helpers in KettleGradleHelpers.kt, 5 build scripts rewired, `DeriveKettleJar` marked `@CacheableTask` with a FROM-CACHE proof; authored in a detached worktree (DEDUP-05, DEDUP-06, BUILD-01). COMPLETE 2026-11-06 (3 tasks, 2 commits `7e525a43`/`50b86392`): `enableJUnit5ClassLevelParallelism()` and `jdk21Launcher()` defined once in `KettleGradleHelpers.kt`, consumed by all 5 affected build scripts; `DeriveKettleJar` is `@CacheableTask`, proven FROM-CACHE-restorable for both `deriveStdlibJar` and `deriveCoroutinesJar` after their own `:clean`. An init-script probe measured every affected module's resolved test/launcher configuration byte-identical before and after. Open Question 1 (research) closed by measurement: `extensions.getByType<JavaToolchainService>()` compiled on the first attempt, no fallback needed. See `128-01-SUMMARY.md`.
- [x] 128-02-PLAN.md — FunctionMapping.kt: `isUnaryAlias` raw check becomes `NonEmptyString.isUnaryOperatorAliasName`, 14-line comment compressed to 3 (HELPER-01). COMPLETE 2026-11-06 (1 task, 1 commit `15929fa1`): `FunctionMapping.kt` declares `private val NonEmptyString.isUnaryOperatorAliasName: Boolean get() = startsWith("unary_")`; the old local `val isUnaryAlias` (measured at line 610 at `PLAN_BASE`, not the stale `:615` citation) is gone, and its 14-line comment is compressed to the 3 lines that keep only the scalac-rejection fact and the extension-receiver exception. kettle-mapper's full suite (445 cases) is byte-identical before/after. See `128-02-SUMMARY.md`.
- [x] 128-03-PLAN.md — 15 COMMENT-01 sites across 7 test files, plus disclosed same-file widenings; site 7 field rename and the shadow-probe cold/warm relabel in their own commit (COMMENT-01)
- [x] 128-04-PLAN.md — two-worktree before/after gate over the corrected 10-module-plus-buildSrc closure, FROM-CACHE proof on both trees, citation corrections, deferred items, close all 5 requirements. COMPLETE 2026-11-06 (2 tasks, 2 commits `3f62030d`/pending): re-derived the 10-module-plus-buildSrc downstream closure fresh from `project(":...")` declarations (matched the plan's own corrected set exactly, not the ROADMAP's original 4-module citation); two-detached-worktree before/after proof (`PHASE_BASE` `e3552b03` vs `PHASE_HEAD` `fd6deed2`) across all 10 — byte-identical per-testcase on every module, including `kettle-gradle-plugin`'s 22 pre-existing `DerivedJarCache.Companion` failures and `kettle-runtime`'s 4 pre-existing `DoubleResumeWithTest` failures, both reproducing identically on `PHASE_BASE` itself; derived-jar entry names and CRCs byte-identical on both trees; BUILD-01's FROM-CACHE proof holds on HEAD and is absent on BASE; warnings not increased (`kettle-mapper` 0/0, buildSrc 0/0). Scope guard = exactly the phase's own 15 files across 6 refactor commits; comment-hygiene guard = 0. See `128-GATE-EVIDENCE.md`, `deferred-items.md`, `128-04-SUMMARY.md`.

**CLOSED 2026-11-06** — all 4/4 plans complete. Success Criteria 1-6 each carry a dated correction above,
evidenced by `128-GATE-EVIDENCE.md` (10/10 modules byte-identical per-testcase before/after, BUILD-01's
FROM-CACHE proof on HEAD and its absence on BASE, derived-jar names/CRCs byte-identical). DEDUP-05, DEDUP-06,
BUILD-01, HELPER-01 and COMMENT-01 all `[x]` Complete in `REQUIREMENTS.md`. Out-of-scope citation residuals,
a GSD tooling script bug, and a gate-evidence sequencing hazard recorded in `deferred-items.md`, not fixed.

### Phase 129: RuntimeBackingPass.kt Decomposition
**Goal**: `RuntimeBackingPass.kt`'s single 385-line, 10-nesting-level `run()` function is decomposed into
11 named private functions, one per sealed-subtype branch, with zero behavior change.
*(Corrected 2026-11-06: measured at PHASE_BASE `7ec4b8fd`, `RuntimeBackingSpec` has 12 direct implementors
and `run()`'s `when (spec)` has 12 arms, not 11; the 385-line / 10-level figures still held at research time
(2026-11-06). Delivered as 12 `private fun apply<Variant>` members.)*
**Depends on**: Nothing (independent of all prior phases). Unblocked 2026-11-05: the directory's
concurrent-session ASM-wrapper migration that deferred this requirement to v2 is finished and committed
(`9f3fe0e7`, `e3b6322f`, `c97b1f8d`, `40e4207a`); re-measure `RuntimeBackingPass.kt`'s current line/branch
counts fresh at kickoff rather than trusting this 385-line/11-branch figure, since the migration may have
shifted it.
**Requirements**: DECOMP-01
**Success Criteria** (what must be TRUE):
  1. `run()`'s body no longer contains inline branch logic for any of its sealed-subtype cases — each
     branch's logic lives in its own named, private function that `run()` simply calls.
  2. No single function in the file exceeds a reasonable nesting depth (no 10-level nesting survives).
     *(Corrected 2026-11-06: measured as max leading indent 48 -> 28 spaces; deepest function now
     applyModuleFacade.)*
  3. A real before/after test re-run for `kettle-tasty-emitter` and any downstream-dependent module
     produces identical pass/fail/skip counts to the pre-change baseline.
     *(Corrected 2026-11-06: the dependent closure is 7 modules, adding kettle-runtime via
     `kettleConsumerTool()`, not the research's 6; plus byte-identical derived stdlib/coroutines jars. Six
     GREEN-first run() pins were added before extraction for the branches no test reached through run().)*
**Plans**: 3 plans

Plans:
- [x] 129-01-PLAN.md — GREEN-first run() pins for the 6 branches no test reaches through run() (DefaultForward, CtorDefaultForward, OperatorAliasRoot, DirectBoxBridgeRoot, ValueClass, ValueClassErasureBridge) + full-module baseline. COMPLETE 2026-11-06 (2 tasks, 3 commits `204a5a0d`/`bd2319df`/`32ef115a`): added one `pass integration -- RuntimeBackingPass dispatches a <KIND> sidecar to <Xxx>RuntimeBacking` pin per previously-unreached branch, each computing its own independent expectation by calling the branch's own `XxxRuntimeBacking.apply(...)` directly, then asserting `RuntimeBackingPass.run(tempDir)`'s `Report` and on-disk bytes match it. All 6 GREEN on the first run. Captured and committed `129-emitter-baseline.cases` (746 lines, 0 FAIL/SKIP) for Plan 02's before/after gate. Zero `src/main` touches. See `129-01-SUMMARY.md`.
- [x] 129-02-PLAN.md — Extract all 12 `when (spec)` arms into `private fun apply<Variant>` members (3 batches of 4), verbatim-move proofs, full-module parity. COMPLETE 2026-11-06 (3 tasks, 3 commits `cc2879d3`/`40920740`/`a58697b3`): `run()` reduced from a 358-line, 10-level-deep (48-space-indent) dispatcher to an 84-line, 12-arm, dispatch-only `when`, each arm a 3-line `is RuntimeBackingSpec.<V> -> { apply<V>(spec, ...) }` call; 12 named `private fun apply<Variant>` functions declared after `run()` in branch order, each following the plan's own per-branch parameter table (not a uniform signature) rather than carrying unused parameters. `arm_body_check.py --all` showed 12/12 `ARM-BODY-IDENTICAL` plus `RUN-DISPATCH-ONLY arms=12 run_lines=84 max_indent=28`; 12/12 independent `verify_verbatim_move.py` checks `hits=1`. Full `kettle-tasty-emitter:test --rerun` (746/746) byte-identical to the 129-01 baseline; ktlint clean (0 `standard:` lines). See `129-02-SUMMARY.md`.
- [x] 129-03-PLAN.md — Two-worktree before/after gate over the 7-module closure + derived-jar parity; close DECOMP-01. COMPLETE 2026-11-06 (2 tasks, 1 commit `c037869c` + this closing bookkeeping commit): re-derived the 7-module downstream closure fresh from `project(":...")`/`kettleConsumerTool()` declarations (matched the roadmap's original set exactly: `kettle-tasty-emitter kettle-consumer kettle-runtime kettle-testkit kettle-compiler-plugin kettle-coroutines-runtime kettle-gradle-plugin`); independently re-ran `arm_body_check.py PHASE_BASE --all` and all 12 `verify_verbatim_move.py` checks inside a fresh PHASE_HEAD worktree (12/12 `ARM-BODY-IDENTICAL`, `RUN-DISPATCH-ONLY arms=12 max_indent=28`, 12/12 `hits=1`) rather than trusting 129-02's own SUMMARY claims; two-detached-worktree before/after proof (`PHASE_BASE` `7ec4b8fd` vs `PHASE_HEAD` `d451bb4c`) across all 7 — byte-identical per-testcase on every module (746/746, 44/44, 35/35, 371/371, 666/666, 15/15, 71/71), including `kettle-runtime`'s 4 pre-existing `DoubleResumeWithTest` failures and `kettle-gradle-plugin`'s 22 pre-existing `DerivedJarCache.Companion` failures, both reproducing identically on both trees (the same clusters Phases 126-128 found); derived stdlib/coroutines jars byte-identical in entry names and CRC32s across both trees. Scope guard = exactly the phase's own 1 file (`RuntimeBackingPass.kt`) across the 3 `refactor(129-02)` commits; comment-hygiene guard = 0 on both the extraction diff and the Plan 01 pins. See `129-GATE-EVIDENCE.md`, `129-03-SUMMARY.md`.

**CLOSED 2026-11-06** — all 3/3 plans complete. All 3 success criteria carry a dated correction above (12,
not 11, branches; the 7-module closure, not 6). Evidenced by `129-GATE-EVIDENCE.md` (7/7 modules
byte-identical per-testcase before/after, both derived jars byte-identical in names and CRC32s, criteria 1
and 2 independently re-proven on PHASE_HEAD content). DECOMP-01 `[x]` Complete in `REQUIREMENTS.md`. No
out-of-scope deferred items beyond the research's own explicitly-scoped-out Backed/Skipped-merge idea (see
`129-RESEARCH.md`'s Scope Decision table), which was never adopted mid-phase.

### Phase 130: Milestone Closure — Scope Guard & Validation
**Goal**: Confirm the entire v2.11 milestone's diff is a pure, behavior-preserving refactor across every
phase, and close out all bookkeeping.
**Depends on**: Phases 123, 124, 125, 126, 127, 128, 129 (all prior phases)
**Requirements**: None new — this phase validates all 22 v1 requirements together, it owns no requirement
ID of its own.
**Success Criteria** (what must be TRUE):
  1. A whole-repo scope guard confirms zero behavior-affecting `src/main` changes beyond the phases'
     declared refactors (including Phase 129's own declared scope inside `kettle-tasty-emitter/src/main/
     kotlin/dev/kettle/emitter/classfile/`) across the entire milestone's commit range.
  2. A fresh, full-module test re-run across every module touched by any v2.11 phase produces identical
     pass/fail/skip counts to the milestone's own pre-change baseline, with any documented exception
     explicitly named, not hidden.
  3. `GATE-EVIDENCE.md` and `VALIDATION.md` exist, recording the before/after counts per module with quoted
     evidence.
  4. `REQUIREMENTS.md` shows all 22 v1 requirements ticked `[x]` complete with their phase mapping, and
     `ROADMAP.md`/`STATE.md` reflect the milestone's final, closed state.
**Plans**: 2 plans

Plans:
- [x] 130-01-PLAN.md — Whole-milestone per-commit scope guard (every commit in `388d2b84..MILESTONE_HEAD` classified by name; 6 MIXED src/main files attributed per commit, not by filename subtraction) + two-detached-worktree, 12-module sequential before/after gate + buildSrc FROM-CACHE re-proof; writes `130-GATE-EVIDENCE.md` naming every foreign episode (incl. the previously undisclosed `9dc1235b`) in its own row. COMPLETE 2026-11-06 (3 tasks, 1 commit `92ad4cab`): all 128 commits in `388d2b84..9dc1235b` classified with 0 UNCLASSIFIED (43 PHASE-CODE, 74 DOCS-PHASE, 1 DOCS-UNTAGGED, 1 FALLOUT125, 9 FOREIGN across 7 named episodes); all 57 `src/main` files attributed per-commit (16 PHASE-only, 6 MIXED, 35 FOREIGN-only — *(Corrected 2026-11-06: 6 MIXED files, not "about 11" as an earlier filename-set-subtraction draft estimated)*); fresh two-worktree 12-module before/after gate (`388d2b84` vs `9dc1235b`) byte-identical apart from 59 disclosed head-only PASS additions; BUILD-01 FROM-CACHE re-proven on MILESTONE_HEAD. See `130-GATE-EVIDENCE.md`, `130-01-SUMMARY.md`.
- [x] 130-02-PLAN.md — Finalize `130-VALIDATION.md`, re-confirm 22/22 requirements read-only, hand-edit ROADMAP.md/STATE.md to the milestone's engineering-complete state (audit/archival left to `/gsd:audit-milestone` next). COMPLETE 2026-11-06 (3 tasks, 3 commits `b8413aff` + this closing bookkeeping commit + its summary commit): `130-VALIDATION.md` finalized to `status: complete`, all 3 task rows green, cites `130-GATE-EVIDENCE.md`'s verdict; all 22 requirements re-confirmed `[x]` Complete with correct phase mapping, read-only (REQUIREMENTS.md untouched); ROADMAP.md and STATE.md hand-edited to the milestone's engineering-complete state. See `130-VALIDATION.md`, `130-02-SUMMARY.md`.

**CLOSED 2026-11-06** — all 2/2 plans complete. The whole-milestone gate (`388d2b84` vs MILESTONE_HEAD
`9dc1235b`, 12 modules + buildSrc) found every module byte-for-byte identical in per-testcase outcome apart
from the 59 disclosed head-only PASS additions and the named pre-existing failures (`kettle-runtime` 4
`DoubleResumeWithTest`, `kettle-gradle-plugin` 22 `DerivedJarCache.Companion`-rooted, `kettle-testkit` 1
SKIP), all reproducing identically on both trees. The per-commit scope guard found 0 unclassified commits
and attributed all 6 MIXED `src/main` files individually, never dropping one for also carrying a foreign
commit. Every foreign episode is named by SHA: `9f3fe0e7`/`e3b6322f` (ASM-wrapper package move), `c97b1f8d`
(multi-dollar-string/collection-literal codemod), `40e4207a` (idiom touch-ups), `45d3e251` (`contains -> in`/
named data classes), `3325ca26` (NonEmptyString sidecar-format consistency), and `9dc1235b` (centralize
scattered `NES()` literals, first disclosed here); `1cb31f2c` and `31744998` are named as disclosed
behavior-changing foreign bug fixes, excluded from every phase's own SC1 claim. All 22/22 requirements are
re-confirmed Complete with correct phase mapping. See `130-GATE-EVIDENCE.md` and `130-VALIDATION.md` for the
full figures.

## Progress

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 123. Test-Fixture & Production Duplication Cleanup | 4/4 | Complete | 2026-11-05 |
| 124. Model & Mapper Core Duplication Cleanup | 3/3 | Complete | 2026-11-05 |
| 125. Scala3TypeRef Sealed-Hierarchy Remodel | 4/4 | Complete | 2026-11-05 |
| 126. Callback-Hell Reduction | 5/5 | Complete | 2026-11-06 |
| 127. Remaining requireNotNull/!!/require() Invariant Fixes | 5/5 | Complete | 2026-11-06 |
| 128. Build Hygiene, Semantic Helper & Comment Cleanup | 4/4 | Complete | 2026-11-06 |
| 129. RuntimeBackingPass.kt Decomposition | 3/3 | Complete | 2026-11-06 |
| 130. Milestone Closure — Scope Guard & Validation | 2/2 | Complete | 2026-11-06 |
