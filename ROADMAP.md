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
throughout. **v2.12** runs three threads in one milestone, per explicit user direction 2026-11-06/07: a second
real-library community-build sweep extending v2.6's "measure, disclose, don't fix" bar to 8 candidates
v2.6 didn't cover (Ktor, Kotest, MockK, Okio, `jackson-module-kotlin`, SQLDelight, `arrow-fx-coroutines`,
`kotlinx-io` — re-verified, and swapped where already covered, at kickoff, since `jackson-module-kotlin`
already derived in v2.6 Phase 90); the genuinely-actionable subset of v2.11's disclosed tech-debt residuals
(`KTypeRef`'s sealed-hierarchy remodel, the last `URLClassLoader` sites, a duplicated-helper consolidation,
and a comment-citation re-sweep); and a user-initiated migration of 292 raw `ScalaOracle.compile(` call
sites across 127 files into the `ConsumerFixture`/`TastyDumpFixture` folder pattern, measured and triaged
before any batch is migrated.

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
- ✅ **v2.11 Idiomatic-Kotlin & Readability Refactor II** — Phases 123-130 (SHIPPED 2026-11-06) — see
  [`.planning/milestones/v2.11-ROADMAP.md`](milestones/v2.11-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.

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

<details>
<summary>✅ v2.11 Idiomatic-Kotlin & Readability Refactor II (Phases 123-130) — SHIPPED 2026-11-06</summary>

- [x] Phase 123: Test-Fixture & Production Duplication Cleanup (4/4 plans) — completed 2026-11-05, DEDUP-01/DEDUP-02/DEDUP-04 Complete
- [x] Phase 124: Model & Mapper Core Duplication Cleanup (3/3 plans) — completed 2026-11-05, DEDUP-03/DEDUP-07/DEDUP-08 Complete
- [x] Phase 125: Scala3TypeRef Sealed-Hierarchy Remodel (4/4 plans) — completed 2026-11-05, INVARIANT-01 Complete
- [x] Phase 126: Callback-Hell Reduction (5/5 plans) — completed 2026-11-06, CALLBACK-01/02/03/04/05 Complete
- [x] Phase 127: Remaining requireNotNull/!!/require() Invariant Fixes (5/5 plans) — completed 2026-11-06, INVARIANT-02/03/04/05 Complete
- [x] Phase 128: Build Hygiene, Semantic Helper & Comment Cleanup (4/4 plans) — completed 2026-11-06, DEDUP-05/DEDUP-06/BUILD-01/HELPER-01/COMMENT-01 Complete
- [x] Phase 129: RuntimeBackingPass.kt Decomposition (3/3 plans) — completed 2026-11-06, DECOMP-01 Complete
- [x] Phase 130: Milestone Closure — Scope Guard & Validation (2/2 plans) — completed 2026-11-06, whole-milestone gate zero regressions, 22/22 requirements Complete

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.11-ROADMAP.md`](milestones/v2.11-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.11-MILESTONE-AUDIT.md`](milestones/v2.11-MILESTONE-AUDIT.md) (status: tech_debt,
22/22 requirements satisfied, 8/8 phases independently verified via retroactive `gsd-verifier` passes, zero
critical cross-phase gaps). A continuation of v2.10's refactor line run with multiple parallel agents:
deduplicated `AnnotationNode`/`METADATA_DESC`/`URLClassLoader`/package-join/facade-name sites, remodeled
`Scala3TypeRef` into a sealed hierarchy eliminating 5 `!!` pickler sites, reduced callback-hell nesting in 5
named functions, closed 4 further `requireNotNull`/`!!` modeling gaps, and trimmed a missing
`@CacheableTask`, one semantic-helper gap, and comment volume/length at 15 worst-offender sites — closed
with its own whole-milestone per-commit scope guard and 12-module before/after gate (Phase 130), naming 9
foreign/concurrent-session commits by SHA rather than silently absorbing them, including the live session's
own mid-milestone NES-literal-centralization refactor. 6 of 8 phases carry disclosed, bounded tech debt
(mostly blocked on a concurrent peer session's own `classfile`/`asm` migration), tracked for the next
milestone's scoping.

</details>

- [ ] **Phase 131: Foundation, Candidate Lock & Harness** - Lock the final COMMUNITY2 candidate list
  (re-verifying all 8 tentative names, swapping any already-covered one), confirm Maven coordinates, reuse
  v2.6's shared acceptance template verbatim.
- [ ] **Phase 132: Sweep Wave 1 — Reflection & Suspend-Heavy Cluster** - Ktor, MockK, jackson-module-kotlin
  (or its swap), and arrow-fx-coroutines each derive and get a real smoke test, or an honest disclosure.
- [ ] **Phase 133: Sweep Wave 2 — I/O & Structural-DSL Cluster** - Kotest, Okio, SQLDelight, and kotlinx-io
  each derive and get a real smoke test, or an honest disclosure.
- [ ] **Phase 134: Closing — Disclosure, Full Collision Check & Blanket Gate** - Every Wave 1/2 finding
  lands in `docs/FEATURE_PARITY.md`, a full 8-library collision check runs, one blanket gate confirms zero
  regression.
- [ ] **Phase 135: KTypeRef Sealed-Hierarchy Remodel** - Remodel `KTypeRef` into a sealed hierarchy matching
  the pattern INVARIANT-01 validated on `Scala3TypeRef`.
- [ ] **Phase 136: v2.11 Residual Mechanical Cleanup** - Route the 6 remaining `URLClassLoader(` sites
  through `urlClassLoaderOf`, consolidate duplicated `classNodeOf`/`metadataAnnotation()` helpers, and
  re-sweep the repo for comment-citation residuals outside COMMENT-01's 15 sites.
- [ ] **Phase 137: FIXTURE-01 — ScalaOracle.compile Call-Site Triage** - Classify all 292
  `ScalaOracle.compile(` call sites across 127 files into folder-migration-suited vs. ad-hoc-probe vs.
  already-folder-based, with per-file counts.
- [ ] **Phase 138: FIXTURE-02 Migration Wave 1 (provisional)** - Migrate the first batch of
  FIXTURE-01-classified folder-suited sites into `ConsumerFixture`/`TastyDumpFixture` folders.
- [ ] **Phase 139: FIXTURE-02 Migration Wave 2 (provisional)** - Migrate the second batch of
  FIXTURE-01-classified folder-suited sites.
- [ ] **Phase 140: FIXTURE-02 Migration Wave 3 & Final Re-grep Closing (provisional)** - Migrate the final
  batch, then re-grep the whole repo confirming zero `ScalaOracle.compile(` matches outside the named
  ad-hoc-probe exception list.

**Grouping rationale:** Thread A (Phases 131-134) mirrors v2.6's own Foundation → sweep-waves → Closing
shape verbatim — Phase 131 locks the candidate list and reuses the harness before any wave starts, the 8
surviving candidates split into two 4-library waves by construct-category diversity (Phase 132: the
reflection/suspend-heavy cluster — Ktor's routing DSL, MockK's reflective proxying, `jackson-module-kotlin`'s
reflective construction, `arrow-fx-coroutines`' Arrow+coroutines combination — the highest-defect-finding
picks, proving the template works first; Phase 133: the I/O/structural-DSL cluster — Kotest's spec
hierarchy, Okio's buffer/operator surface, SQLDelight's generated-code DSL, `kotlinx-io`'s I/O primitives),
and Phase 134 closes with disclosure + a full 8-library collision check + the one blanket gate reserved for
this thread. Threads B (Phases 135-136) and C (Phases 137-140) are independent of Thread A and of each
other, and are sequenced to run as parallel waves alongside it, matching this project's established
Phase-90/91-style parallel structure.

**Known roadmap uncertainty (Thread C):** FIXTURE-01 (Phase 137) is a measurement pass whose real output —
how many of the 292 call sites are actually folder-migration-suited, and how they cluster by file/module —
is not yet known. Phases 138-140 budget three provisional migration-wave phases for FIXTURE-02 (292 sites/
127 files is over 10x DEDUP-04's 21-site/15-file precedent, itself called v2.11's largest single item), but
the real wave count and per-wave batch boundaries are deliberately NOT invented here — they are set from
FIXTURE-01's own real triage numbers once Phase 137 closes, the same way v2.11 Phase 129's roadmap corrected
"11 branches" to the real measured "12" after research landed. Expect this roadmap's Phases 138-140 to be
adjusted — via `/gsd:insert-phase` or a direct roadmap revision — once Phase 137's triage document exists;
treat the current three-wave split as a placeholder shape, not a commitment to exactly three phases or any
particular per-wave site count.

## Phase Details

### Phase 131: Foundation, Candidate Lock & Harness

**Goal**: The final COMMUNITY2 candidate list is locked — every candidate's correct Maven Central
coordinate confirmed resolvable, any already-covered candidate swapped for a genuinely new one — and v2.6's
shared per-library acceptance template/harness is confirmed reusable verbatim, before any sweep-wave phase
starts.
**Depends on**: Nothing (first phase of the milestone)
**Requirements**: COMMUNITY2-01
**Success Criteria** (what must be TRUE):
  1. The final 8-library list is written down and cross-checked against all 11 already real-library-
     validated libraries across v2.6/v2.7/v2.8 (`arrow-core`, `http4k-core`, `kotlinx-serialization-json`,
     `exposed-core`, `moshi-kotlin`, `kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`,
     `koin-core`, `kotlinx-coroutines-core`, `kotlinx-datetime`) — with zero accidental overlap. In
     particular, `jackson-module-kotlin` is re-verified against v2.6 Phase 90's own record (it already
     derived there, outcome COMMUNITY-04 PARTIAL) and, once confirmed covered, swapped for a genuinely new
     candidate rather than wasting a sweep slot re-measuring already-covered ground.
  2. Each of the 8 surviving candidates resolves to its correct `-jvm`/variant-selected Maven Central
     artifact via a real Gradle resolution spike (not a hand-guessed GAV), with its full resolved classpath
     (including transitive siblings) recorded.
  3. v2.6's shared acceptance template (floor assertions, construct-category scaling rule, 4-way failure
     taxonomy: derivation crash / skip-at-call-site / compiles-but-throws-at-runtime / transitive-dependency
     failure) is confirmed reused verbatim from `89-ACCEPTANCE-TEMPLATE.md`, not reinvented.
  4. The Maven Central 429 mitigation (combined invocation + concurrency group + per-leg stagger) is
     confirmed reused verbatim in this milestone's harness.
  5. v2.6's explicit Rule-1/Rule-3 scope override (any real engine gap found while sweeping is disclosed,
     never fixed inline) is restated and confirmed in place before Phase 132's plans are drafted.
**Plans**: TBD

### Phase 132: Sweep Wave 1 — Reflection & Suspend-Heavy Cluster

**Goal**: Ktor, MockK, `jackson-module-kotlin` (or its Phase 131 swap), and `arrow-fx-coroutines` each
derive through the real production pipeline and get a real, value-asserted JVM smoke test on both Scala 3
matrix legs, or an honest Partial/Blocked disclosure per the 4-way failure taxonomy.
**Depends on**: Phase 131 (needs the locked candidate list, template, and harness)
**Requirements**: COMMUNITY2-02, COMMUNITY2-04, COMMUNITY2-06, COMMUNITY2-08
**Scope note**: per this milestone's restated Rule-1/Rule-3 override, any real engine gap found while
deriving/smoke-testing any of this wave's four libraries is disclosed as a Known gap in
`docs/FEATURE_PARITY.md` and this phase's own closing evidence — it is NOT in scope to fix inline.
**Success Criteria** (what must be TRUE):
  1. Ktor's routing/plugin DSL (`ktor-server-core` and/or `ktor-client-core`, per Phase 131's final pick)
     derives via the real `DerivedJarAssembler` and a real, value-asserted JVM smoke test passes against the
     real published jar on both Scala 3 matrix legs, or is disclosed Partial/Blocked.
  2. MockK's reflective proxying/mocking DSL (`every { }`/`answers`) derives and passes the same real
     smoke-test bar, or is disclosed the same way.
  3. `jackson-module-kotlin` (or Phase 131's confirmed swap) derives and passes the same real smoke-test
     bar, or is disclosed the same way.
  4. `arrow-fx-coroutines`'s Arrow+coroutines combination surface derives and passes the same real
     smoke-test bar, or is disclosed the same way.
  5. A cross-library integration/collision check across this wave's four derived jars confirms zero
     package-namespace collision, or finds and discloses one.
**Plans**: TBD

### Phase 133: Sweep Wave 2 — I/O & Structural-DSL Cluster

**Goal**: Kotest, Okio, SQLDelight, and `kotlinx-io` each derive and get a real smoke test on both Scala 3
matrix legs, or an honest disclosure per the 4-way failure taxonomy.
**Depends on**: Phase 131 (needs the locked candidate list, template, and harness); independent of Phase 132
**Requirements**: COMMUNITY2-03, COMMUNITY2-05, COMMUNITY2-07, COMMUNITY2-09
**Scope note**: per this milestone's restated Rule-1/Rule-3 override, any real engine gap found while
deriving/smoke-testing any of this wave's four libraries is disclosed as a Known gap in
`docs/FEATURE_PARITY.md` and this phase's own closing evidence — it is NOT in scope to fix inline.
**Success Criteria** (what must be TRUE):
  1. Kotest's spec-class hierarchy and matcher DSL derives via the real `DerivedJarAssembler` and a real,
     value-asserted JVM smoke test passes on both Scala 3 matrix legs, or is disclosed Partial/Blocked.
  2. Okio's buffer/operator-overload surface derives and passes the same real smoke-test bar, or is
     disclosed the same way.
  3. SQLDelight's generated-code runtime surface derives and passes the same real smoke-test bar, or is
     disclosed the same way.
  4. `kotlinx-io`'s I/O primitive surface derives and passes the same real smoke-test bar, or is disclosed
     the same way.
  5. A cross-library integration/collision check across this wave's four derived jars confirms zero
     package-namespace collision, or finds and discloses one.
**Plans**: TBD

### Phase 134: Closing — Disclosure, Full Collision Check & Blanket Gate

**Goal**: Every per-library finding from both sweep waves lands in `docs/FEATURE_PARITY.md` as a Known gap,
a full cross-sweep collision check runs across all 8 derived libraries together, and the one blanket gate
reserved for this thread confirms zero regression.
**Depends on**: Phases 132, 133 (needs both waves' findings)
**Requirements**: COMMUNITY2-10
**Success Criteria** (what must be TRUE):
  1. Every skip, Partial, or Blocked outcome from COMMUNITY2-02 through COMMUNITY2-09 is disclosed in
     `docs/FEATURE_PARITY.md` as a Known gap row — none fixed inline, per the restated scope override.
  2. A dedicated cross-library integration/collision check spanning all 8 of this milestone's derived
     libraries together (not just within a single wave) confirms zero package-namespace collision, or finds
     and discloses one.
  3. One full blanket-gate run, reserved for this phase only, confirms zero regression across Thread A's
     whole diff.
  4. Zero Kettle engine fix exists anywhere in Thread A's diff for any gap found during Phases 132-133 —
     every finding is disclosure-only, confirmed by inspection of this thread's own commit range.
**Plans**: TBD

### Phase 135: KTypeRef Sealed-Hierarchy Remodel

**Goal**: `KTypeRef` (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`) is
remodeled from its current nullable-field tagged-union shape into a sealed hierarchy of mutually exclusive
variants, matching the pattern INVARIANT-01 already validated on the larger `Scala3TypeRef`, with zero
behavior change.
**Depends on**: Nothing (independent of Thread A and Thread C)
**Requirements**: INVARIANT-06
**Success Criteria** (what must be TRUE):
  1. `KTypeRef`'s real field shape and call-site count are re-measured fresh at kickoff rather than trusted
     from v2.11's description of `Scala3TypeRef`'s own (now-resolved) shape — the two types are not assumed
     identical.
  2. `KTypeRef` is a sealed hierarchy with one subtype per variant, replacing the single flat/nullable shape,
     with any `require()`/invariant-check it carries structurally guaranteed by the correct variant's own
     constructor shape instead.
  3. Every call site that pattern-matched or null-checked the old flat shape is migrated to exhaustive
     variant matching or smart-cast access; a grep for the old nullable-field access pattern outside the
     type's own definition returns zero matches.
  4. A real before/after test re-run for `kettle-model` and every downstream-dependent module produces
     identical pass/fail/skip counts to the pre-change baseline.
**Plans**: TBD

### Phase 136: v2.11 Residual Mechanical Cleanup

**Goal**: The three remaining small, independent v2.11 tech-debt residuals — the deferred `URLClassLoader`
sites, the duplicated `classNodeOf`/`metadataAnnotation()` helpers, and the comment-citation residuals
outside COMMENT-01's 15 cited sites — are each closed with zero behavior change outside the comment-only
edits.
**Depends on**: Nothing (independent of Phase 135; confirm the concurrent `classfile`/`asm` migration v2.11
Phase 123 deferred DEDUP-09 behind has actually landed before starting — per v2.11 Phase 129's own ROADMAP
note that DECOMP-01 was unblocked when it did)
**Requirements**: DEDUP-09, DEDUP-10, COMMENT-02
**Success Criteria** (what must be TRUE):
  1. The 6 remaining `URLClassLoader(` construction sites across the 3 cited test files
     (`ModuleFacadeRuntimeBackingTest.kt`, `RuntimeBackingPassTest.kt`, `ClassFileEditorTest.kt`) are routed
     through kettle-util's `urlClassLoaderOf` factory; grep for raw `URLClassLoader(` construction in those
     files outside `urlClassLoaderOf`'s own definition returns zero matches.
  2. The real count of duplicated local `classNodeOf`/`metadataAnnotation()`-shaped helpers is re-measured
     fresh (not trusted from the "observed" framing in REQUIREMENTS.md) and consolidated into one shared
     helper reused by every call site, matching the DEDUP-01/02 pattern.
  3. A fresh repo-wide sweep for comment-citation residuals (evidence-file basenames, `[TAG-NN]` log tags,
     requirement IDs inside KDoc/assertion messages, evidence-path pointers, and
     `ConsumerJarProofTest.kt`'s 3 "former 3.3.8" measurement-report strings) outside COMMENT-01's 15 cited
     sites is stripped per the project's comment-hygiene convention.
  4. A real before/after test re-run for every touched module produces identical pass/fail/skip counts to
     the pre-change baseline.
**Plans**: TBD

### Phase 137: FIXTURE-01 — ScalaOracle.compile Call-Site Triage

**Goal**: Every one of the 292 `ScalaOracle.compile(` call sites across 127 files is classified, with zero
site left unclassified, producing the real scope FIXTURE-02's migration waves will be sized from.
**Depends on**: Nothing (independent of Threads A and B)
**Requirements**: FIXTURE-01
**Success Criteria** (what must be TRUE):
  1. Every one of the 292 call sites is triaged into exactly one of: (a) string-embedded Scala source
     genuinely suited to a `ConsumerFixture`/`TastyDumpFixture` folder migration, (b) an ad-hoc probe or
     negative-compile-error assertion with no natural folder shape, kept as-is with a named reason, or (c)
     already folder-based and miscounted by the original grep.
  2. The triage is written down as a document with per-file counts for each of the three categories, zero
     sites left unclassified.
  3. The real count of category-(a) folder-migration-suited sites — the number FIXTURE-02's migration waves
     will actually move — is stated explicitly, correcting this roadmap's placeholder three-wave Phase
     138-140 split if the real number implies a different split.
**Plans**: TBD

### Phase 138: FIXTURE-02 Migration Wave 1 (provisional)

**Goal**: The first batch of FIXTURE-01-classified, folder-migration-suited `ScalaOracle.compile(` call
sites is migrated into `ConsumerFixture`/`TastyDumpFixture` folders, each original `@Test` deleted only once
its folder fixture is green.
*Provisional — this phase's exact scope (which sites, how many) is set from Phase 137's real triage
document, not invented here; see this roadmap's Known Roadmap Uncertainty note above.*
**Depends on**: Phase 137 (needs the real triage classification and per-file counts)
**Requirements**: FIXTURE-02 (partial — this is the first of a provisional 3-wave split; the requirement is
closed when the final wave, Phase 140, confirms the whole classified set has migrated)
**Success Criteria** (what must be TRUE):
  1. Phase 137's triage document is used to select this wave's batch of category-(a) sites (roughly the
     first third of the real count, sized from the real triage numbers rather than a pre-invented figure).
  2. Every site in this wave's batch is migrated into a `ConsumerFixture` or `TastyDumpFixture` folder
     (`setup.properties` + real `.scala` sources + `expected.check`).
  3. This wave's batch is committed with its own validation count (e.g. "N/N passed"), and no original
     `@Test` is deleted while its folder fixture is red or unverified.
**Plans**: TBD

### Phase 139: FIXTURE-02 Migration Wave 2 (provisional)

**Goal**: The second batch of FIXTURE-01-classified, folder-migration-suited call sites is migrated, same
bar as Phase 138.
*Provisional — see this roadmap's Known Roadmap Uncertainty note above.*
**Depends on**: Phase 138 (sequential waves, not parallel, to avoid two batches colliding on the same
source files mid-migration — matching this project's standing concurrent-build-tool/shared-edit-zone
discipline)
**Requirements**: FIXTURE-02 (partial — second of the provisional 3-wave split)
**Success Criteria** (what must be TRUE):
  1. This wave's batch (the next slice of Phase 137's real triage list after Phase 138's batch) is selected
     and migrated into `ConsumerFixture`/`TastyDumpFixture` folders.
  2. This wave's batch is committed with its own validation count (e.g. "N/N passed"), and no original
     `@Test` is deleted while its folder fixture is red or unverified.
  3. A cumulative re-grep after this wave confirms the running total of migrated sites matches Phase 137's
     expected count so far, with any drift disclosed rather than silently absorbed.
**Plans**: TBD

### Phase 140: FIXTURE-02 Migration Wave 3 & Final Re-grep Closing (provisional)

**Goal**: The final batch of FIXTURE-01-classified, folder-migration-suited call sites is migrated, closing
FIXTURE-02, and a final repo-wide re-grep confirms FIXTURE-03's zero-residual bar.
*Provisional — see this roadmap's Known Roadmap Uncertainty note above. If Phase 137's real triage implies
more than 3 total migration waves are needed, this phase's own scope is to close out whichever batch remains
last, not necessarily a literal "third" of the original count.*
**Depends on**: Phase 139 (final wave, after all prior batches have landed)
**Requirements**: FIXTURE-02 (closing — this wave's completion ticks the requirement), FIXTURE-03
**Success Criteria** (what must be TRUE):
  1. Every remaining FIXTURE-01-classified, folder-migration-suited site is migrated into a
     `ConsumerFixture`/`TastyDumpFixture` folder, each committed with its own validation count.
  2. A final repo-wide re-grep for `ScalaOracle.compile(` shows zero matches outside the FIXTURE-01(b)
     ad-hoc-probe exception list, which is itself named explicitly (file + reason).
  3. FIXTURE-02 is confirmed complete across all of Phases 138-140 together — every category-(a) site from
     Phase 137's triage document has a corresponding folder fixture, with zero silently dropped.
**Plans**: TBD

## Progress

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 131. Foundation, Candidate Lock & Harness | 0/? | Not started | - |
| 132. Sweep Wave 1 -- Reflection & Suspend-Heavy Cluster | 0/? | Not started | - |
| 133. Sweep Wave 2 -- I/O & Structural-DSL Cluster | 0/? | Not started | - |
| 134. Closing -- Disclosure, Full Collision Check & Blanket Gate | 0/? | Not started | - |
| 135. KTypeRef Sealed-Hierarchy Remodel | 0/? | Not started | - |
| 136. v2.11 Residual Mechanical Cleanup | 0/? | Not started | - |
| 137. FIXTURE-01 -- ScalaOracle.compile Call-Site Triage | 0/? | Not started | - |
| 138. FIXTURE-02 Migration Wave 1 (provisional) | 0/? | Not started | - |
| 139. FIXTURE-02 Migration Wave 2 (provisional) | 0/? | Not started | - |
| 140. FIXTURE-02 Migration Wave 3 & Final Re-grep Closing (provisional) | 0/? | Not started | - |
