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
- 🚧 **v2.1 Kotlin Multiplatform `expect`/`actual` (JVM-actual-only)** — Phases 70-73 (IN PROGRESS, started
  2026-10-05)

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

### 🚧 v2.1 Kotlin Multiplatform `expect`/`actual` (JVM-actual-only) (In Progress)

**Milestone Goal:** Reverse the standing "JVM-only" Out-of-Scope decision for Kotlin Multiplatform constructs,
scoped specifically to the JVM `actual` target: Kettle looks only at the already-resolved JVM output of a
multiplatform Kotlin library (ignoring JS/Native entirely) and does not become multiplatform-aware beyond
correctly handling that one jvm-target module/source-set. Research (`.planning/research/SUMMARY.md`), via
real measured `kotlinc` compiles + IR dumps (not reasoned from docs, across three independent passes),
found this is overwhelmingly a validation milestone, not a new-engine milestone: `expect`/`actual` resolves
away before either Kettle front-end ever observes it. Two genuine, measured engine gaps were found anyway
(default-value fidelity, typealias-alias-name preservation), and get fixed, not skipped.

- [x] Phase 70: Ground-Truth Spike — Real Gradle KMP Build (4/4 plans) — completed 2026-10-07, KMP-01
  Validated (all four success criteria measured PASS; both-legs blanket gate judged not a Phase 70 regression
  — three failures independently confirmed pre-existing in modules this phase never touches)
- [x] Phase 71: Engine Fixes — Default-Value Fidelity & Typealias Alias-Name Preservation — CLOSED
  2026-10-07, all four SCs measured PASS, KMP-04/KMP-05 both ticked Validated
- [x] Phase 72: Regression Fixtures & Real-Library Validation Sweep — CLOSED 2026-10-08, all four
  success criteria measured PASS, KMP-02/KMP-03/KMP-06 all ticked Validated
- [x] Phase 73: Scope Documentation — CLOSED 2026-10-08, KMP-07 Validated (docs-only, zero code files)

#### Phase 70: Ground-Truth Spike — Real Gradle KMP Build

**Goal**: Confirm, via a real `./gradlew` build of a real `kotlin("multiplatform") { jvm() }` module driven
through Kettle's real, unmodified `kettle-compiler-plugin`, that the direct-CLI-probe findings generalize
(zero `expect` IR nodes reach `IrModuleExtractor`, every `actual` declaration is structurally ordinary) —
mirroring this project's own established spike-first precedent (CSPIKE-01, TSPIKE-01/02, COROUTINES-01,
SUSPEND-01) — and that `kettle-gradle-plugin`'s existing `isApplicable` JVM-only gate behaves correctly
against a module declaring `jvm()` alongside a non-JVM target, the one shape no prior probe exercised.
**Depends on**: Nothing (first phase of the milestone)
**Requirements**: KMP-01
**Success Criteria** (what must be TRUE):
  1. A real, minimal `kotlin("multiplatform") { jvm() }` module (`commonMain` + `jvmMain`, covering
     `expect`/`actual` class/fun/val/object/interface/annotation class/typealias) builds via a real
     `./gradlew` invocation with Kettle's real, unmodified `kettle-compiler-plugin` applied, and the
     derived TASTY for every `actual` declaration is confirmed structurally ordinary — zero `isExpect`
     nodes ever reach `IrModuleExtractor` — recorded in a written, evidence-backed spike verdict.
  2. The same module, with a second, non-JVM target added alongside `jvm()` (e.g. `linuxX64()`) sharing the
     same `commonMain`, is built the same real way; the verdict records whether this routes through the
     same single-fragment actualization path Kettle's hook already sees, or differently — either outcome
     is a located, measured finding, not an assumption.
  3. The real build confirms `kettle-gradle-plugin`'s `isApplicable` gate correctly applies Kettle's plugin
     to the module's `jvm()` compilation and correctly skips the non-JVM target's compilation — no misfire
     in either direction, checked directly against the real Gradle task graph.
  4. A metadata-version-skew pre-flight check — current published KMP-library `@Metadata` versions against
     Kettle's existing `readMetadataLenient` tolerance — is run and its result recorded in the same verdict
     document, re-confirming EXTRACT-04's mechanism on current releases rather than the stale two-version
     gap it was last measured against.
**Plans**: 4 plans across 3 waves
- [x] 70-01-PLAN.md — real Gradle `kotlin("multiplatform") { jvm() }` fixture + SC1 differential test vs plain-JVM control (wave 1) — COMPLETE 2026-10-06: real task names (:compileKotlinJvm, :kettleAttachTastyjvmMain) matched prediction exactly, expect-only file produces zero JVM output, every actual declaration derives byte-identically (5/5 tasty) and structurally identically (7/7 declarations) to a plain kotlin("jvm") twin; see `70-01-SUMMARY.md` and `evidence/70-01-kmp-jvm-ground-truth.txt`
- [x] 70-02-PLAN.md — SC4 metadata-version-skew pre-flight over current atomicfu-jvm / kotlinx-serialization-core-jvm / ktor-client-core-jvm (wave 1) — COMPLETE 2026-10-06: 774 @Metadata classes measured across all three jars, 0 lenient-null reads, 0 above the pinned [2, 4, 0] reader ceiling; see `70-02-SUMMARY.md` and `evidence/70-02-metadata-skew-preflight.txt`
- [x] 70-03-PLAN.md — SC2/SC3 dual-target (jvm+js always, jvm+linuxX64 toolchain-gated) task-graph measurement + 70-VERDICT.md (wave 2) — COMPLETE 2026-10-06: adding a non-JVM target leaves the JVM fragment-actualization path and derived tasty byte/structurally unchanged (both js and linuxX64); isApplicable confirmed correct in both directions (only :compileKotlinJvm ever carries kettle-compiler-plugin, zero .tasty outside the jvm dir); commonMain really compiles 3x (js) / 2x-logged (linuxX64); linuxX64 was really measured (not just toolchain-gated) on this host under default auto mode. All four Phase 70 success criteria now PASS; see `70-03-SUMMARY.md`, `evidence/70-03-kmp-dual-target-gate.txt`, and `70-VERDICT.md`
- [x] 70-04-PLAN.md — CLOSING: blanket gate, 70-GATE-EVIDENCE.md, KMP-01 bookkeeping (wave 3) — COMPLETE 2026-10-07: both-legs blanket gate run (`GATE-OVERALL: FAIL`, judged not a Phase 70 regression — three failures independently reproduced byte-identically against the last v2.0 commit, in modules this phase never touches; logged to `deferred-items.md`), Phase 70's own three test classes 26/26 green both legs, attribution-filtered scope confirmed (0 `/src/main/` files, 2 build files, 0 foreign commits), all four success criteria re-confirmed PASS and KMP-01 ticked Validated; see `70-04-SUMMARY.md`, `evidence/70-04-gate-and-scope.txt`, and `70-GATE-EVIDENCE.md`

#### Phase 71: Engine Fixes — Default-Value Fidelity & Typealias Alias-Name Preservation

**Goal**: Fix the two real, already-located engine gaps — an `actual fun`'s expect-side-only default
parameter value silently narrowing the derived Scala API's callable surface, and an `actual typealias` to a
generic platform class losing its own alias name — against the Phase 70-confirmed extraction baseline.
**Depends on**: Phase 70 (fixes land against a confirmed-correct extraction baseline)
**Requirements**: KMP-04, KMP-05
**Success Criteria** (what must be TRUE):
  1. An `actual fun`/`actual val` whose default parameter value is declared only on the `expect` side
     (never repeated on `actual`, per Kotlin's own language rule) derives a Scala facade where that
     parameter is still optional, not silently narrowed to required — proven by a real fixture, real
     scalac compile, and real JVM execution calling the facade both with and without the argument supplied.
  2. `IrModuleExtractor.kt:622`'s `hasDefault` check correctly threads through the actual-to-expect IR
     correspondence for this case, reusing the existing default-argument-bridge mechanism
     (DEFARG-01..04/DEFAULTBRIDGE-01) rather than introducing a new one.
  3. An `actual typealias` to a generic platform class (e.g. `actual typealias AtomicRef<T> =
     java.util.concurrent.atomic.AtomicReference<T>`) derives a Scala-facing type named after the alias
     (`AtomicRef`), not the expanded platform class name, via new `KmType.abbreviatedType`-reading logic in
     `kettle-metadata-frontend`, proven by a real fixture resolved and executed by real scalac.
  4. Both fixes are proven via dedicated regression tests (not typecheck-only), with zero golden-byte
     movement on the existing, ordinary (non-multiplatform) default-argument and typealias regression
     fixtures.
**Plans**: 6 plans
- [x] 71-01-PLAN.md — KMP-04: differential expect/actual-vs-plain hasDefault regression (9 shapes) + real scalac/JVM round trip; production fix only if a real gap is measured (Wave 1)
- [x] 71-02-PLAN.md — KMP-05 groundwork: real multiplatform-compiled `actual typealias AtomicRef<T>` fixture jar + metadata hygiene; real-scalac ground truth for generic alias (LAMBDAtpt) and alias use-site references (Wave 1)
- [x] 71-03-PLAN.md — KMP-05 emitter: generic alias declaration + alias-reference pickling, erasure through expansion, zero golden-byte movement (Wave 2)
- [x] 71-04-PLAN.md — KMP-05 front-end: scoped `abbreviatedType` preference (platform-class expansion AND jar-local alias) in kettle-metadata-frontend (Wave 2)
- [x] 71-05-PLAN.md — KMP-05 mapper bridge + end-to-end consumer proof (DerivedJarAssembler -> scalac -Werror -> JVM -> TASTY read-back) (Wave 3)
- [x] 71-06-PLAN.md — CLOSING: SC4 measurement, both-legs blanket gate, 71-GATE-EVIDENCE.md, KMP-04/KMP-05 bookkeeping (Wave 4) — COMPLETE 2026-10-07: SC4 measured directly (every pre-existing default-argument/typealias regression suite green, zero fixture-byte diff since the phase base commit); both-legs blanket gate run (`GATE-OVERALL: FAIL`, judged not a Phase 71 regression — the same three Phase-70-logged pre-existing failures plus one new external `scala3-sbt-bridge:3.9.0` resolution failure on the lts leg only, in modules this phase never touches; every one of this phase's own test classes confirmed green via the gate's own JUnit XML plus direct supplemental runs for the two modules the gate's no-`--continue` scheduler never reached); git-computed scope confirmed exactly the 9 expected `/src/main/` files, 0 foreign commits; all four Phase 71 success criteria PASS, KMP-04 and KMP-05 both ticked Validated (KMP-04's own premise measured false — kotlinc's IR actualizer already backfills the default, zero code change; KMP-05 proven end to end against a real multiplatform-compiled, alias-shape-synthetic fixture, both common-site and jvm-site use sites); see `71-06-SUMMARY.md`, `evidence/71-06-gate-and-scope.txt`, `71-GATE-EVIDENCE.md`, and `deferred-items.md`

#### Phase 72: Regression Fixtures & Real-Library Validation Sweep

**Goal**: Convert "should already work" (per Phases 70-71's confirmation) into "measured to work" for every
`actual` declaration kind, and prove the mechanism generalizes across real, unmodified, already-published
Kotlin Multiplatform libraries — closing the "proven once" → "proven general" gap for MULTIFILE-01/02 along
the way.
**Depends on**: Phase 71 (real-library sweep run after known gaps are fixed, so any new finding isn't
confounded with the already-known default-value/typealias defects)
**Requirements**: KMP-02, KMP-03, KMP-06
**Success Criteria** (what must be TRUE):
  1. One regression fixture per `actual` declaration kind — `class`, `fun`, `val`, `object`, `interface`,
     `annotation class` — each derives correctly through `kettle-compiler-plugin`, proven via real scalac
     compile and real JVM execution.
  2. `actual typealias` derives correctly through BOTH `kettle-metadata-frontend` (consumer path) and
     `kettle-compiler-plugin` (compiler-plugin path), each with its own dedicated regression fixture,
     confirming both reuse the existing TYPEALIAS-01/02 mechanism verbatim.
  3. Real, published, unmodified `kotlinx-atomicfu`, `kotlinx-serialization-core`, and `ktor-client-core`
     jars are each consumed end-to-end via the consumer path with zero expect/actual-specific defect,
     proven on a real JVM.
  4. The already-consumed `kotlinx-datetime-jvm` and `kotlinx-coroutines-core-jvm` (v1.4/v2.0 precedent) are
     re-checked specifically for expect/actual shapes, confirming no latent gap was masked by their
     original, non-expect/actual-focused validation.
**Plans**: 6 plans across 3 waves
- [x] 72-01-PLAN.md — SC1: one real-scalac + real-JVM regression test per `actual` kind (class/fun/val/object/interface/annotation class) through kettle-compiler-plugin, plus plain-JVM tasty parity (Wave 1) — COMPLETE 2026-10-07: 7/7 tests green, zero gap, zero production code change; `KMP-02-KINDS-PROVEN: 6/6`
- [x] 72-02-PLAN.md — measured latent gap: KMP `X.common.kt` dotted source-file names derive an illegal `X.common$package` facade and whole units are skipped (real coroutines/atomicfu/ktor/serialization jars); RED-first `facadeBaseName` dot→underscore fix (Wave 1) — COMPLETE 2026-10-07: gap measured present on HEAD (4 `common$package` skip lines on the real `kotlinx-coroutines-core-jvm:1.8.0` derivation), RED-first unit + producer-path acceptance tests, one-line fix (`.replace('.', '_')`), re-derivation shows 0 skip lines (was 4), full regression sweep green; see `72-02-SUMMARY.md`
- [x] 72-03-PLAN.md — SC2: monomorphic `actual typealias` fixture on BOTH front-ends (compiler-plugin + DerivedJarAssembler consumer path), plus all kettle-testkit Gradle wiring incl. atomicfu/serialization-core/ktor probes (Wave 1) — COMPLETE 2026-10-07: dedicated monomorphic fixture (`Lock = ReentrantLock` JDK-platform-class expansion, `Clock = FixedClock` Kotlin-class expansion), distinct from Phase 71's generic `AtomicRef<T>` fixture; compiler-plugin leg's tasty-set parity check proves byte-for-byte identical `.tasty` output vs. a plain-typealias control; consumer leg derives the real multiplatform-compiled `actualMonoAliasFixture` jar through the real `DerivedJarAssembler`, real Scala 3 `-Werror` consumer executes on a real JVM (`KMP-03-PLUGIN-E2E`/`KMP-03-CONSUMER-E2E: t=42|42|true|false`), TASTY read-back confirms the jar-local platform alias keeps its name while the Kotlin-class alias correctly falls outside that scope; `atomicfuProbe`/`kotlinxSerializationCoreProbe`/`ktorClientCoreProbe` Gradle configurations wired and resolvable for 72-04/72-05; see `72-03-SUMMARY.md`, `evidence/72-03-actual-typealias-both-paths.txt`
- [x] 72-04-PLAN.md — SC3: real atomicfu-jvm:0.33.0, kotlinx-serialization-core-jvm:1.11.0, ktor-client-core-jvm:3.6.0 consumed end to end on a real JVM; skips classified; MULTIFILE-01/02 measured (Wave 2) — COMPLETE 2026-10-08: all three real, unmodified jars derived through the real `DerivedJarAssembler`, real Scala 3 `-Werror` consumers executing on a real JVM (`KMP-06-ATOMICFU-E2E: 5|true|11|b|true|8|3|false`, `KMP-06-SERIALIZATION-E2E: kotlin.String|kotlin.Int|kettle.Id|STRING|kotlin.collections.ArrayList`, `KMP-06-KTOR-E2E: SOCKS|true|t|c|true`); zero expect/actual-specific defect across 31 skipped + 135 mapperUnsupported entries (all classified pre-existing general limits); kotlinx-serialization-core's real two-part multifile `SerializersKt` facade merged and both halves invoked — second real-library MULTIFILE-01/02 data point beyond `kotlinx-datetime`; one general (non-actual) gap found and routed forward: Kettle's front-end refuses every extension property with a receiver type, so ktor's own `ProxyConfig.type` (`actual val` extension property) cannot be derived in any form, confirmed non-actual-specific via ~15 unrelated non-actual occurrences in the same run; see `72-04-SUMMARY.md`, `evidence/72-04-real-library-sweep.txt`
- [x] 72-05-PLAN.md — SC4: kotlinx-datetime-jvm / kotlinx-coroutines-core-jvm re-checked by `actual` shape; masked dotted-facade gap named and proven closed (Wave 2) — COMPLETE 2026-10-08: full real jvm-source actual-declaration inventory for datetime (154 lines, git clone of the real v0.8.0 tag); new `KotlinxDatetimeExpectActualShapesTest`/`ExpectActualShapesTest` (coroutines) name each already-working call by the specific `actual` kind it routes through, real derived jar, real `-Werror` scalac, real JVM; every skip/mapperUnsupported entry in both libraries' derivation reports (32 + 46) classified `expect/actual-specific: no`; coroutines re-derivation confirms 72-02's dotted-facade fix holds (`common$package` skip count 0) and is now proven on the real consumer (`CompletionHandler`), not just the report; one honest, named, non-blocking finding (a class's public, non-defaulted `actual constructor` can be silently unreachable under Kettle's pre-existing one-constructor-per-class design — general, not expect/actual-specific); see `72-05-SUMMARY.md`, `evidence/72-05-datetime-coroutines-recheck.txt`
- [x] 72-06-PLAN.md — CLOSING: both-legs blanket gate + supplemental runs, git-computed scope, 72-GATE-EVIDENCE.md, KMP-02/KMP-03/KMP-06 bookkeeping (Wave 3) — COMPLETE 2026-10-08: both-legs blanket gate run (`GATE-OVERALL: FAIL`, judged not a Phase 72 regression — the same `kettle-runtime`/`kettle-testkit` pre-existing failures already logged by Phase 70/71 re-confirmed byte-identical; one previously-open `SbtPluginSubstitutionTest` item did not recur; all 10 of this phase's own test classes confirmed green via the gate's own JUnit XML plus direct supplemental runs for the two modules the gate's no-`--continue` scheduler never reached); git-computed scope confirmed exactly the 1 expected `/src/main/` file, 1 build file, 0 foreign commits, 0 premature `REQUIREMENTS.md` touches; all four ROADMAP Phase 72 success criteria rendered PASS in `72-GATE-EVIDENCE.md` and all three bookkeeping calls executed (`KMP-02-CALL: tick`, `KMP-03-CALL: tick`, `KMP-06-CALL: tick`); see `72-06-SUMMARY.md`, `evidence/72-06-gate-and-scope.txt`, `72-GATE-EVIDENCE.md`, and `deferred-items.md`

#### Phase 73: Scope Documentation

**Goal**: Replace the standing "JVM-only, no Kotlin Multiplatform" Out-of-Scope line with an accurate
JVM-actual-only scope statement, reflecting exactly what Phases 70-72 measured and fixed — no under-claiming,
no over-claiming.
**Depends on**: Phase 70, Phase 71, Phase 72 (documents the real, measured outcome, not a planned one)
**Requirements**: KMP-07
**Success Criteria** (what must be TRUE):
  1. `PROJECT.md`'s "Out of Scope: Kotlin Multiplatform constructs (`expect`/`actual`) — project is
     explicitly JVM-only" line is replaced with an accurate statement: Kettle reads the already-resolved
     JVM `actual` target only, ignores JS/Native/klib entirely, and carries no `expect`/`actual`-aware code
     path of its own beyond the two Phase 71 fixes.
  2. The `expect class` + companion-object collision risk (KT-59644) is documented as investigated and
     cleared, not a residual risk — scoped to the Native klib metadata frontend, fixed upstream in Kotlin
     1.9.20, long before Kettle's pinned 2.4.0 — citing `.planning/research/COMPANION-SPIKE.md`'s real,
     measured bytecode-diff finding.
  3. The project's own feature-parity/architecture documentation (`docs/FEATURE_PARITY.md` or
     `docs/ARCHITECTURE.md`, whichever already tracks per-construct support) gains an accurate entry for
     `expect`/`actual` reflecting this milestone's real, measured scope — not implied, not left absent.
**Plans**: 1 plan in 1 wave (docs-only; also the closing plan)
- [x] 73-01-PLAN.md — rewrite PROJECT.md's Out of Scope KMP bullet to the measured JVM-actual-only scope (+ measured-outcome paragraph, internal tracker row), add a test-cited Kotlin Multiplatform subsection to docs/FEATURE_PARITY.md with KT-59644 cleared and stale rows removed, git-computed docs-only boundary, tick KMP-07 (Wave 1, CLOSING) — COMPLETE 2026-10-08: see 73-01-SUMMARY.md, evidence/73-01-scope.txt

## Progress

**v2.1 started 2026-10-05.** Phase 70 (Ground-Truth Spike — Real Gradle KMP Build) CLOSED 2026-10-07, all 4/4
plans complete, KMP-01 Validated. Plan 70-01 (SC1 real-Gradle-KMP fixture vs plain-JVM control) COMPLETE
2026-10-06 — see `70-01-SUMMARY.md`. Plan 70-02 (SC4 metadata-version-skew pre-flight) COMPLETE 2026-10-06 —
see `70-02-SUMMARY.md`. Plan 70-03 (SC2/SC3 dual-target task-graph + `70-VERDICT.md`) COMPLETE 2026-10-06 — see
`70-03-SUMMARY.md`. Plan 70-04 (CLOSING) COMPLETE 2026-10-07 — both-legs blanket gate run and judged not a
Phase 70 regression (three pre-existing failures in untouched modules, confirmed by direct reproduction
against the last v2.0 commit; logged to `deferred-items.md`), attribution-filtered scope confirmed clean (0
`/src/main/` files), all four success criteria re-confirmed PASS, KMP-01 ticked `[x]`/Validated — see
`70-04-SUMMARY.md`, `evidence/70-04-gate-and-scope.txt`, `70-GATE-EVIDENCE.md`. Phase 71 (Engine Fixes —
Default-Value Fidelity & Typealias Alias-Name Preservation) planned (6 plans, 4 waves) 2026-10-07. Plan 71-01
(KMP-04: differential expect/actual-vs-plain hasDefault regression, 9 shapes, + real scalac/JVM round trip)
COMPLETE 2026-10-07 — both measurement tasks ran GREEN against the completely unmodified codebase on the
first attempt, confirming 71-RESEARCH.md's headline finding (`KMP-04-PRODUCTION-FIX: none-needed`); zero
bytes changed under any `src/main` — see `71-01-SUMMARY.md`. KMP-04 itself stays Pending in REQUIREMENTS.md
until the closing plan (71-06) ticks it, per this phase's own bookkeeping discipline. Plan 71-02 (KMP-05
groundwork: real multiplatform-compiled `actual typealias AtomicRef<V>` fixture jar + metadata hygiene,
real-scalac ground truth for a generic alias declaration and its use-site references), run concurrently in
the same Wave 1, also COMPLETE 2026-10-07 — both new test classes
(`ActualTypeAliasFixtureHygieneTest`/`GenericTypeAliasGroundTruthTest`) ran green; measured
`FIX-COMMON-USE-SITE-ABBREVIATED: yes`/`FIX-JVM-USE-SITE-ABBREVIATED: yes` (no blocking finding for 71-04)
and the real scalac `LAMBDAtpt`-bodied generic-alias-declaration shape plus its same-package
(`GT-ALIAS-REF-PREFIX: package-module`) and cross-package (`GT-ALIAS-REF-PREFIX-CROSS-PACKAGE: package`)
use-site reference shapes — see `71-02-SUMMARY.md`. Zero bytes changed under any `src/main`. KMP-05 itself
stays Pending in REQUIREMENTS.md until the closing plan (71-06) ticks it. Plan 71-04 (KMP-05 front-end:
scoped `abbreviatedType` preference in `kettle-metadata-frontend`), run concurrently with 71-03 in the same
Wave 2, COMPLETE 2026-10-07 — `KTypeAbbreviation`/`KTypeRef.abbreviation`/`KTypeAliasDecl.expandsToPlatformClass`
added to `kettle-model` (additive, IR path untouched); `MetadataTypeMapper` gained a scoped
`localAliases`-gated `abbreviationOf` so a use site's `KTypeRef` stays fully expanded and additionally
carries the alias name ONLY when the expansion is `ResolvedClassifier.JavaOrMetadataless` AND the alias is
declared, public and emittable in the jar being extracted (`MetadataModuleExtractor`'s new `localAliasesOf`
pre-pass); measured against the real 71-02 fixture jar (`AbbreviatedTypeAliasTest`, 8/8 green):
`jvmRef`/`newRef`/`readRef`/`newLock` all carry their own alias's abbreviation while staying expanded to
`AtomicReference`/`ReentrantLock`, and both negative controls (`Label` -> `kotlin.String`, the stdlib
`ArrayList` alias declared outside this jar) stay `abbreviation == null`. `kettle-metadata-frontend:check`
(118 tests), `kettle-model:test`, `kettle-compiler-plugin:test` (`TypeAlias*`/`IrModuleExtractorTest`/
`DifferentialEquivalenceTest`) all green, zero regression, zero `KModuleNormalizer` edit needed. Zero bytes
changed under `kettle-compiler-plugin/src/main`, `kettle-mapper/src/main`, or `kettle-tasty-emitter/src/main`
— see `71-04-SUMMARY.md`. KMP-05 itself stays Pending in REQUIREMENTS.md until the closing plan (71-06) ticks
it. Plan 71-03 (KMP-05 emitter: generic alias declaration + alias-reference pickling, erasure through
expansion), run concurrently with 71-04 in the same Wave 2, also COMPLETE 2026-10-07 —
`Scala3TypeAlias.typeParams`/`Scala3TypeRef.aliasExpansion`/`aliasModule` added to `kettle-model` (additive,
defaulted); `Scala3TreePickler.typeAlias()` writes a real `TYPEDEF LAMBDAtpt(TYPEPARAM..., body)` for a
generic alias (reusing `defDef()`'s own `patchScopeCounter`/`TYPEREFdirect` address-patch machinery for the
alias's own type parameter) and `typeRef()` gained a branch for a name-based alias reference (same-package
via a `TERMREF` to the declaring `<Base>$package` module, cross-package via a bare `TERMREFpkg`);
`JvmDescriptors`/`JvmErasure` (both deliberate-duplicate erasure tables) route an alias-named ref through its
expansion first. `GenericTypeAliasShapeAcceptanceTest` (6/6 green): a Kettle-emitted generic alias, a
same-package and a cross-package name-based reference to it, and a monomorphic alias-named reference all
resolve from a real scalac `-Werror` consumer; the alias ref's own descriptor/method-descriptor erase to
`AtomicReference`, never `AtomicRef`; a real tasty-query read-back confirms the alias name is still visible
on the declared type, not silently expanded away. Full `:kettle-tasty-emitter:test`/`:kettle-model:test`/
`:kettle-mapper:test` green, zero regression; every pre-existing golden-byte test
(`Scala3TreePicklerTest`/`GenericTypeAliasGroundTruthTest`/`TypeAliasGroundTruthTest`/
`TypeAliasShapeAcceptanceTest`) untouched and green — see `71-03-SUMMARY.md`. KMP-05 itself stays Pending in
REQUIREMENTS.md until the closing plan (71-06) ticks it. Plan 71-05 (KMP-05 mapper bridge + end-to-end
consumer proof), the sole Wave 3 plan, COMPLETE 2026-10-07 — `Scala3TypeMapping.KTypeRef.toScala3()` gained
a branch mapping a `KTypeRef.abbreviation` to an alias-named `Scala3TypeRef` carrying the expansion as
`aliasExpansion`/`aliasModule` (checked before the existing body, which is unaffected when `abbreviation`
is null); `unrepresentableReason`/`unrepresentableConstruct` both gained a trailing check over an
abbreviation's own type arguments (a Rule 1/2 null-safety fix: without the `unrepresentableConstruct` half,
a construct-lookup caller with no `fallbackConstruct` would NPE on an unrepresentable alias argument);
`KotlinToScala3Mapper.KTypeAliasDecl.map`'s generic-refusal guard became `typeParameterNames.isNotEmpty()
&& !expandsToPlatformClass` (diagnostic text unchanged), now passing `typeParams` through.
`PlatformTypeAliasMappingTest` (5/5 green, written RED-first — 3/5 genuinely failed against the unmodified
mapper). Then proven end to end against the REAL `actualTypeAliasFixture` jar (71-02) through the REAL
`DerivedJarAssembler`: `ActualTypeAliasConsumerProofTest` (3/3 green) confirms zero alias-name mention in
`skipped`/`mapperUnsupported`, a real Scala 3 `-Werror` consumer compiling against ONLY the derived jar and
executing on a real JVM (`KMP-05-E2E: b|c|false|user-7|2`), and a real tasty-query read-back showing
`jvmRef`/`newRef`/`newLock`'s declared types all still name the alias (`AtomicRef`/`Lock`) while the two
negative controls (`labelOf` -> `Label`, `names` -> stdlib `ArrayList`) do not. Full
`:kettle-testkit:test --tests 'dev.kettle.testkit.consumer.*'` (169 tests): 2 failures, both the exact two
pre-existing, out-of-scope failures this phase's own plan names (`DataObjectFixtureTest`,
`RequestBodyFixtureTest`), neither mentioning an alias name or `$package` resolution — see
`71-05-SUMMARY.md`. KMP-05 itself stays Pending in REQUIREMENTS.md until the closing plan (71-06) ticks it.
Plan 71-06 (CLOSING), the sole Wave 4 plan, COMPLETE 2026-10-07 — SC4 measured directly (every pre-existing
default-argument/typealias regression suite green, zero fixture-byte diff since the phase base commit
`ae79b4c7`); both-legs blanket gate run (`GATE-OVERALL: FAIL`, judged not a Phase 71 regression — the same
three Phase-70-logged pre-existing failures re-confirmed byte-identical on both legs, plus one new external
`scala3-sbt-bridge:3.9.0` artifact-resolution failure on the `lts` leg only, in `kettle-gradle-plugin`, a
module this phase never touches; every one of this phase's own test classes confirmed green — four via the
gate's own JUnit XML, four more via direct supplemental `./gradlew` runs for `kettle-compiler-plugin`/
`kettle-testkit`, the two modules the gate's own no-`--continue` scheduler never reached once the pre-existing
`kettle-runtime` failure landed); git-computed scope confirmed exactly the 9 expected `/src/main/` files
(zero outside the frozen boundary), 0 foreign commits, 0 premature `REQUIREMENTS.md` touches. All four
ROADMAP Phase 71 success criteria rendered PASS in `71-GATE-EVIDENCE.md`; both bookkeeping calls executed —
`KMP-04-CALL: tick` (the requirement's own premise, `IrModuleExtractor.kt:622` reading `false`, measured
FALSE; the observable goal is met via kotlinc's own `FunctionDefaultParametersActualizer`, zero Kettle code
change) and `KMP-05-CALL: tick` (proven end to end against a real multiplatform-compiled, alias-shape-
synthetic fixture, both common-site and jvm-site use sites, real `-Werror` scalac compile, real JVM execution
— `KMP-05-E2E: b|c|false|user-7|2`). New external/tooling findings logged to this phase's own
`deferred-items.md` — see `71-06-SUMMARY.md`, `evidence/71-06-gate-and-scope.txt`, `71-GATE-EVIDENCE.md`.
**PHASE 71 IS NOW CLOSED.** Phase 72 (Regression Fixtures & Real-Library Validation Sweep) planned (6
plans, 3 waves) 2026-10-07. Plans 72-01 (SC1: one real-scalac + real-JVM regression test per `actual`
kind) and 72-02 (measured latent gap: KMP `X.common.kt` dotted source-file names derive an illegal
`X.common$package` facade; RED-first `facadeBaseName` dot-to-underscore fix), run concurrently in
Wave 1 alongside 72-03 (SC2: monomorphic `actual typealias` fixture on both front-ends, plus all
`kettle-testkit` Gradle wiring for the real-library probes), all COMPLETE 2026-10-07. Plans 72-04
(SC3: real `atomicfu-jvm`/`kotlinx-serialization-core-jvm`/`ktor-client-core-jvm` consumed end to end)
and 72-05 (SC4: `kotlinx-datetime-jvm`/`kotlinx-coroutines-core-jvm` re-checked by `actual` shape),
run concurrently in Wave 2, both COMPLETE 2026-10-08 — zero expect/actual-specific defect found
across all five real libraries; one masked gap (72-02's own dotted-facade fix) proven closed on the
real coroutines consumer; one general, non-`actual`-specific representability gap found and routed
forward (`ktor-client-core`'s `ProxyConfig.type` extension property with a receiver type). Plan 72-06
(CLOSING), the sole Wave 3 plan, COMPLETE 2026-10-08 — both-legs blanket gate run (`GATE-OVERALL:
FAIL`, judged not a Phase 72 regression — the same `kettle-runtime`/`kettle-testkit` pre-existing
failures already logged by Phase 70/71's own `deferred-items.md` re-confirmed byte-identical on both
legs; one previously-open `SbtPluginSubstitutionTest` item did not recur this run; all 10 of this
phase's own test classes confirmed green, 7 via direct supplemental `./gradlew` runs for the two
modules the gate's own no-`--continue` scheduler never reached, 3 via the gate's own JUnit XML);
git-computed scope confirmed exactly the 1 expected `/src/main/` file (72-02's `facadeBaseName` fix),
1 build file, 0 foreign commits, 0 premature `REQUIREMENTS.md` touches. All four ROADMAP Phase 72
success criteria rendered PASS in `72-GATE-EVIDENCE.md`; all three bookkeeping calls executed —
`KMP-02-CALL: tick` (all six `actual` declaration kinds proven, one regression fixture per kind),
`KMP-03-CALL: tick` (a monomorphic `actual typealias` proven on both front-ends, `.tasty`-set parity
vs. a plain typealias control proving mechanism reuse), and `KMP-06-CALL: tick` (three real,
previously-unconsumed libraries proven end to end with zero expect/actual-specific defect, plus a
re-check of two already-consumed libraries that found and closed one masked gap). New findings
logged to this phase's own `deferred-items.md` — see `72-06-SUMMARY.md`,
`evidence/72-06-gate-and-scope.txt`, `72-GATE-EVIDENCE.md`.
**PHASE 73 IS NOW CLOSED — v2.1's phase sequence (70-73) is complete, 7/7 requirements Validated.** This is
phase-complete, not milestone-complete: the milestone has not been audited or archived. NEXT STEP: run
/gsd:audit-milestone, then /gsd:complete-milestone.

Known gaps carried forward from v2.0 (see `MILESTONES.md`'s own "Known Gaps" section for full detail):
- `COROUTINES-02`/`COROUTINES-03`/`COROUTINES-04` (Phases 65/66/67) — re-run
  `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` once Maven Central's rate limit clears; tick each
  requirement only if its own gate genuinely passes clean.
- `BOUNDS-02` method-level half — needs an explicit user scope decision (fix kotlin-stdlib reach vs. accept
  the residual permanently).
