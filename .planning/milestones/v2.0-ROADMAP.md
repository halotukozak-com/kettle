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
- 🚧 **v2.0 Deferred-to-v2 Closure** — Phases 56-69 (roadmap created 2026-09-27; Phase 56 CLOSED 2026-09-28 —
  2/2 plans, RUNTIME-01 + ERASURE-01 Validated; Phase 57 CLOSED 2026-09-28 — 4/4 plans, METALS-01/
  DELIVER-02/SCALACLI-02 Validated; Phase 58 is next)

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

### 🚧 v2.0 Deferred-to-v2 Closure (In Progress)

**Milestone Goal:** Work through the entire "Deferred to v2" backlog accumulated across v1.1-v1.7 one item
at a time, closing each with the same "measured, not assumed" discipline as every prior milestone: a real
ground-truth spike before any fix touching erasure/pickler/runtime-object-graph territory, real scalac/JVM
proof after. Includes `COROUTINES-01` (full `kotlinx-coroutines` primitive support) despite it being
materially larger than every other item, per explicit user decision 2026-09-27.

- [x] Phase 56: Tech-Debt Paydown (kettle-runtime + JvmErasure) (SC1-SC3 PASS — RUNTIME-01, ERASURE-01 Validated)
- [x] Phase 57: Ergonomics Ground-Truth Spikes & Verdicts (METALS-01 sbt GO/Mill NO-GO, DELIVER-02 GO, SCALACLI-02 NO-GO, bounds ground truth recorded)
- [x] Phase 58: Contained Mapper & Consumer-Path Fixes (SC1-SC4 PASS — DEFARG-04, EXTRACT-07, FIDELITY-15, DOCTOR-01 Validated)
- [x] Phase 59: Bounds & Intersection-Type Erasure Fix (SC1/SC3/SC4 PASS, SC2 PARTIAL — BOUNDS-01 Validated)
- [x] Phase 60: F-Bounded Class-Level Type Parameter Pickler Fix (SC1-SC4 PASS — BOUNDS-02 class-level half)
- [x] Phase 61: Inner-Class-of-Generic-Outer & Value-Class-in-Generic-Position (SC1-SC3 all PASS —
  INNER-02 Validated, VALCLASS-06 Validated, A10 FIXED as new requirement VALCLASS-08)
- [x] Phase 62: Value-Class Deep-Cut (SC1 PASS, SC2 PASS, SC3 DEFERRED to Phase 62.2, SC4 PASS)
- [x] Phase 62.1: Value-Class Operator/Member Bridging (SC1 PASS, SC2 PASS, SC3 PASS, SC4 PASS)
- [x] Phase 62.2: kotlin.Result Suspend Continuation (SC1 PASS, SC2 PASS, SC3 PASS, SC4 PASS)
- [x] Phase 63: Unsigned Arithmetic Semantics (SC1-SC3 PASS — UNSIGNED-01 Validated, shape-2a
  direct-position residual disclosed)
- [x] Phase 64: Coroutines Ground-Truth Spike (GO verdict recorded 2026-09-29 — out of numeric order, Phase 62/63 still open, see Progress section)
- [ ] Phase 65: kettle-coroutines-runtime Module & Real Type Bindings
- [ ] Phase 66: launch/async Reverse Bridge
- [ ] Phase 67: Flow/FlowCollector Support
- [x] Phase 68: Structured Concurrency & Cancellation (SC1-SC3 PASS — COROUTINES-05 Validated, both-legs
  blanket gate itself a clean PASS, zero production code change anywhere)
- [x] Phase 69: Coroutines Milestone Acceptance (SC1-SC3 PASS under the narrow verdict rule — COROUTINES-06
  Validated; blanket gate's own overall exit FAIL/CANCELLED, attributable entirely to the environmental
  Maven Central 429 condition, not a Phase 69 defect; this is the PHASE-level close only — Phase 65/66/67
  remain separately ENGINEERING COMPLETE/gate-PENDING, and the v2.0 milestone as a whole is not thereby
  complete)

#### Phase 56: Tech-Debt Paydown (kettle-runtime + JvmErasure)

**Goal**: Close both v1.7-carryover tech-debt items — `kettle-runtime`'s `Future.fromSuspend` Unit-boxing
gap and `JvmErasure.overloadKey`'s missing `trailingUsingParam` — before any `COROUTINES-02..06` work
builds directly on top of this exact surface. **Depends on**: Nothing (first phase of the milestone)
**Requirements**: RUNTIME-01, ERASURE-01 **Success Criteria** (what must be TRUE):

1. A real JVM execution of a Unit-returning suspend fun's did-not-suspend fast path resumes holding
   Scala's real `()` singleton, not `kotlin.Unit.INSTANCE` — asserted by reference/identity check, not a
   type check alone.
2. `JvmErasure.overloadKey` includes `trailingUsingParam` in its key computation, and a new regression
   test proves a suspend fn and a same-own-params non-suspend twin never produce an identical key.
3. The full v1.7 suspend-fixture regression suite (Phases 51-55) stays green with zero golden-byte
   movement on every non-Unit-returning path. **Plans**: 2 plans

Plans:

- [x] 56-01-PLAN.md — RUNTIME-01 `FutureContinuation.complete` Unit normalization + ERASURE-01 `overloadKey` trailing
  Continuation, both test-first — COMPLETE 2026-09-28
- [x] 56-02-PLAN.md — CLOSING: both-legs seven-module gate, 56-GATE-EVIDENCE.md, hand-edited bookkeeping — COMPLETE
  2026-09-28

#### Phase 57: Ergonomics Ground-Truth Spikes & Verdicts

**Goal**: Resolve four "measure first" backlog items with written, falsifiable verdicts before any
BOUNDS/erasure implementation work starts, and before spending engineering time on Metals/Zinc/scala-cli
items that may already be closed or need no code at all. **Depends on**: Nothing (parallel-safe with Phase 56; sequenced
after it by phase number only)
**Requirements**: METALS-01, DELIVER-02, SCALACLI-02 **Success Criteria** (what must be TRUE):

1. A real BSP-export probe (sbt `bloopInstall`/`--client`, Mill `mill.bsp`) records, per delivery layer,
   whether `KettleClasspathOverride`'s substitution is visible on that tool's own BSP-export path — a
   written GO/NO-GO verdict per layer, implemented only where GO.
2. A real multi-file sbt consumer project measures Zinc's own incremental-compilation recompile set
   after a one-class dependency-version bump, with the observable being Zinc's own recompiled-file/
   analysis output, not build success alone.
3. A fresh, dated check of scala-cli's current release records whether a post-resolution extension
   point now exists; absent one, SCALACLI-02 stays explicitly out of scope with the check's date
   recorded.
4. A real kotlinc-compiled, `javap`-dumped erasure descriptor for a genuine two-interface-bound
   method-level and class-level type parameter is recorded as ground truth (feeding Phases 59-60), with
   zero BOUNDS-shaped mapper/emitter code written in this phase. **Plans**: 4 plans

Plans:

- [x] 57-01-PLAN.md — METALS-01 BSP-export probes: sbt native BSP, sbt Bloop, Mill BSP (JSON-RPC), per-layer verdict
  draft (wave 1) — COMPLETE 2026-09-28
- [x] 57-02-PLAN.md — Two-interface-bound kotlinc/javap erasure ground truth (method + class level) + SCALACLI-02 dated
  re-check (wave 1) — COMPLETE 2026-09-28
- [x] 57-03-PLAN.md — DELIVER-02 Zinc recompile-set probe: two-version fixture, Kettle leg vs no-Kettle control (wave 2) — COMPLETE 2026-09-28
- [x] 57-04-PLAN.md — CLOSING: 57-VERDICT.md, both-legs blanket gate, 57-GATE-EVIDENCE.md, hand-edited bookkeeping (wave
  3) — COMPLETE 2026-09-28

#### Phase 58: Contained Mapper & Consumer-Path Fixes

**Goal**: Close four independent, low-file-contention residuals by extending already-proven mechanisms
(DEFAULTBRIDGE-01's bridge pattern, the existing forwarder-emission pattern, `KotlinJarClassifier`/
`DerivedJarCache`) rather than building anything new. **Depends on**: Nothing (parallel-safe with Phases 56-57;
sequenced after them by phase number only)
**Requirements**: DEFARG-04, EXTRACT-07, FIDELITY-15, DOCTOR-01 **Success Criteria** (what must be TRUE):

1. An interface/abstract member with a default parameter value is callable from Scala with the default
   filled in correctly, verified via `javap` against at least two real Kotlin/JVM target compilations
   and real JVM execution.
2. A consumer-path-derived sealed hierarchy compiled at a JVM target that emits `PermittedSubclasses`
   has its exhaustiveness checked against the real bytecode attribute, with an explicit, tested
   precedence rule against `@Metadata`'s own sealed-subclass list.
3. A nested (non-`data`) class's `val` property is accessed from Scala via the real kotlinc-compiled
   `getX()` name, not Kettle's own diverging name — real JVM execution, not typecheck-only.
4. `kettle doctor`/`--dry-run` runs on Gradle, sbt, and Mill and prints an identical-shaped
   substitution-decision report (would-substitute / would-skip / cache-hit / cache-miss, and why) for
   the same real dependency set. **Plans**: 7 plans

Plans:

- [x] 58-01-PLAN.md — DEFARG-04 ground-truth spike: abstract-member `$default` placement, javap at JVM 1.8 + 21 (wave 1) — COMPLETE 2026-09-28
- [x] 58-02-PLAN.md — DEFARG-04 fix: mapper gate relaxation + interface-aware default forwarder, real-JVM proof (wave 2) — COMPLETE 2026-09-28
- [x] 58-03-PLAN.md — EXTRACT-07: KClassDecl.permittedSubclasses, precedence rule, real-bytecode consumer-path proofs
  (wave 1) — COMPLETE 2026-09-28
- [x] 58-04-PLAN.md — FIDELITY-15: PLAIN_ACCESSORS backing for nested plain classes, both front-end paths (wave 1) — COMPLETE 2026-09-28
- [x] 58-05-PLAN.md — DOCTOR-01 part 1: shared KettleDoctorReport + Gradle `kettleDoctor` (wave 1) — COMPLETE 2026-09-28
- [x] 58-06-PLAN.md — DOCTOR-01 part 2: sbt + Mill `kettleDoctor`, sbt Scala 2.12 fix, cross-tool identical-shape proof
  (wave 2) — COMPLETE 2026-09-28
- [x] 58-07-PLAN.md — CLOSING: both-legs blanket gate, 58-GATE-EVIDENCE.md, hand-edited bookkeeping (wave 3) — COMPLETE 2026-09-28

#### Phase 59: Bounds & Intersection-Type Erasure Fix

**Goal**: Fix the shared `JvmErasure`/`JvmDescriptors` "first bound only" erasure divergence for
multi-interface-bound and F-bounded method type parameters, matching real kotlinc-compiled forwarder
targets — not dotc's own `erasedGlb` — closing BOUNDS-01 in full and BOUNDS-02's method-level half. **Depends on**:
Phase 57 (needs the real kotlinc multi-bound erasure ground truth)
**Ground truth**: `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-02-kotlinc-javap-bounds-erasure.txt` (summarised in `57-VERDICT.md` §4)
**Requirements**: BOUNDS-01 **Success Criteria** (what must be TRUE):

1. A purpose-built all-interface intersection-bound value (`where T : A, T : B`) dispatches correctly
   through the type parameter on a real JVM execution, not just a typecheck.
2. kotlin-stdlib's real `.sorted()`/`maxOf`/`minOf` (F-bounded method type parameter) is callable from
   Scala and returns the correct result on a real JVM.
3. Both `JvmErasure.kt` (`kettle-mapper`) and `JvmDescriptors.kt` (`kettle-tasty-emitter`) are updated
   together in the same change, verified in sync against Phase 57's own `javap` ground truth.
4. Zero golden-byte movement on every existing non-multi-bound generic fixture. 
**Plans**: 5 plans
Plans:
- [x] 59-01-PLAN.md — Metadata front end populates KTypeRef.isInterface (class-first bound sort on the consumer path; repairs the IR-vs-metadata differential tests `8ff33b52` left red), test-first — COMPLETE 2026-09-28
- [x] 59-02-PLAN.md — SC3: new JvmErasureTest + extended JvmDescriptorsTest pinned to 57-02's javap descriptors (table-level and through the mapper), synchronized comment-only edit to both erasure tables — COMPLETE 2026-09-28
- [x] 59-03-PLAN.md — SC1: real-JVM intersection-bound dispatch (Kotlin-built value, aligned-order and mixed-bound direct calls) plus the pinned, disclosed erasedGlb open case — COMPLETE 2026-09-28
- [x] 59-04-PLAN.md — SC2: real stdlib sorted/maxOf/minOf executed through Kettle-derived F-bounded methods; direct Scala reach of the stdlib's own symbols measured and pinned — COMPLETE 2026-09-28
- [x] 59-05-PLAN.md — CLOSING: both-legs blanket gate, 59-GATE-EVIDENCE.md (SC1-SC4 verdicts, structurally-open section), hand-edited bookkeeping — COMPLETE 2026-09-28

#### Phase 60: F-Bounded Class-Level Type Parameter Pickler Fix

**Goal**: Fix the dotc `[E046]` cyclic-reference blocker for class-level F-bounded type parameters
(`class Sorter<T : Comparable<T>>`) by adding a `TYPEREFsymbol`+prefix writer to `Scala3TreePickler`,
closing BOUNDS-02 in full — the single highest-risk pickler item in the milestone. **Depends on**: Phase 59 (keeps the
class-level and method-level erasure/pickler fixes from touching the
same files simultaneously)
**Requirements**: BOUNDS-02 **Success Criteria** (what must be TRUE):

1. A real CRTP-builder-shaped class-level F-bound (`class Builder<T : Builder<T>>`) compiles, derives,
   and executes on a real JVM without dotc's `[E046]` error.
2. A real dotc-compiled TASTY dump of an equivalent hand-written Scala F-bounded class is studied and
   matched in `TYPEREFsymbol` shape before the writer is coded — a ground-truth spike, not a spec-only
   design.
3. Zero golden-byte movement on every existing non-self-referential `TYPEBOUNDS` fixture.
4. A LENS-01-shaped regression fixture (a constructor-level type-parameter bound referencing an
   enclosing class type parameter) is re-verified in the same closing gate, not just the roadmap's one
   named CRTP example. **Plans**: 4 plans
Plans:
- [x] 60-01-PLAN.md — Ground truth first: re-measure the Sorter RED baseline and emitter-suite baseline, measure native CRTP `Builder[T <: Builder[T]]` TASTY + every TYPEREFsymbol address target, both legs (wave 1) — COMPLETE 2026-09-29
- [x] 60-02-PLAN.md — TDD: TYPEREFsymbol writer for a class-level self-referencing bound on the existing Picked/Patch machinery, native tag/address match, zero golden movement (wave 2) — COMPLETE 2026-09-29
- [x] 60-03-PLAN.md — Narrow CLASS_LEVEL_APPLIED_FBOUND to writer-supported shapes; rung-3 CRTP Builder/Sorter execute via the compiler plugin (SC1); real http4k EnumParam check (wave 3) — COMPLETE 2026-09-29
- [x] 60-04-PLAN.md — CLOSING: SC4 regression re-verification of the already-fixed enclosing-bound shape, both-legs blanket gate, 60-GATE-EVIDENCE.md, hand-edited bookkeeping (wave 4) — COMPLETE 2026-09-29

#### Phase 61: Inner-Class-of-Generic-Outer & Value-Class-in-Generic-Position

**Goal** (corrected 2026-09-29 at closing time — the original framing below described a port that does not
match what real kotlinc ground truth required, mirroring Phase 60's own precedent of correcting a stale
ROADMAP framing in its closing evidence rather than silently working around it): build
`promoteOuterTypeParams`, a mapper-only rewrite that leading-promotes a generic outer class's own type
parameters onto its inner class's declared `typeParameters` (with a real rename pass for the kotlinc-legal
name-collision case 61-02's own ground truth found, not a defensive refuse), making `Outer<T>.Inner`
constructible end-to-end; separately, detect and box a primitive type argument at a generic-interface
override's RETURN position on both front-ends (the A10 defect), reusing the existing
`NULLABLE_PRIMITIVE_BOXES` table rather than porting any INNER-01/A1FIX-01 mechanism across a
shared-mapper boundary — no such port occurred, both fixes are original mapper-only work sized and
measured fresh by this phase's own Wave-0 ground-truth plans.
*(Original framing, retained for continuity: "Port the already-proven IR-plugin-path mechanisms
(INNER-01's outer-folding, A1FIX-01's semantic-flag tag selection) across the shared-mapper boundary so
the consumer path reaches parity, verified with real kotlinc-compiled fixtures against both generation
paths.")* **Depends on**: Phase 60 (shares `Scala3TreePickler.classLevelTypeParam`)
**Requirements**: INNER-02, VALCLASS-06 **Success Criteria** (what must be TRUE):

1. An inner class of a generic outer class (`Outer<T>.Inner`) is constructible from Scala on the
   consumer path, and a member returning the outer's type parameter `T` is used without an unchecked
   cast producing a `ClassCastException` on a real JVM.
2. A value class in a generic position (`List<UserId>`) and a `class X : Interface<Concrete>` shape
   both work correctly on whichever generation path is exercised, matching the already-shipped
   IR-plugin-path mechanism — verified freshly against real scalac post-A1FIX, not assumed
   already-subsumed.
3. Both fixes are proven against both `examples/consumer-showcase` and the compiler-plugin-path example
   suite, since the refusal is shared-mapper code reached identically by both generation paths. **Plans**: 7 plans
Plans:
- [x] 61-01-PLAN.md — VALCLASS-06 cheap re-verification: new IR-plugin-path `class X : Interface<Concrete>` fixture, both-legs re-verify of existing compile-time proofs (wave 1) — COMPLETE 2026-09-29
- [x] 61-02-PLAN.md — INNER-02 Wave 0: real-kotlinc collision probe and bare-outer-type-param-return ground truth (wave 1) — COMPLETE 2026-09-29
- [x] 61-03-PLAN.md — A10 Wave 0: real javap parameter-position/nullable-interaction ground truth, cross-jar detection-scope feasibility (wave 1) — COMPLETE 2026-09-29
- [x] 61-04-PLAN.md — INNER-02 implementation: promote the outer's type parameters into the inner class's own typeParameters, real JVM proof on both front-ends (wave 2) — COMPLETE 2026-09-29
- [x] 61-05-PLAN.md — A10 core fix: override detection on both front-ends, boxing trigger in Scala3TypeMapping.kt, AppliedIntRepo hard-asserted on a real JVM (wave 3) — COMPLETE 2026-09-29
- [x] 61-06-PLAN.md — A10 extended coverage: parameter-position, nullable-interaction, multi-level-hierarchy fixtures, full regression (wave 4) — COMPLETE 2026-09-29
- [x] 61-07-PLAN.md — CLOSING: both-legs blanket gate, 61-GATE-EVIDENCE.md, ROADMAP Goal correction, hand-edited bookkeeping (wave 5) — COMPLETE 2026-09-29

#### Phase 62: Value-Class Deep-Cut

**Goal** (corrected 2026-09-29 at closing time — the original framing below described extending an
existing mechanism that research found does not exist for these shapes, mirroring Phase 60/61's own
precedent of correcting stale ROADMAP framing at closing time rather than silently working around it):
build a genuine, ABI-aware value-class derivation capability across both front-end paths — extraction
(`IrModuleExtractor`/`MetadataClassExtractor` stop excluding `@JvmInline value class` declarations),
mapper derivation (`KotlinToScala3Mapper.mapClassDef` derives a real, forced-abstract `Scala3ClassDef`
through the same machinery an ordinary class uses), and construction (a synthesized companion `apply`
forwarding to the real `box-impl` allocator, gated on constructor visibility) — closing generic/nullable/
`Any`-position representability and interface dispatch (free, via the already-shipped `classParentApply`),
plus the cheap nested-at-direct-position erase extension. Static-only-member bridging and `kotlin.Result`
are deliberately out of this phase's own delivered scope, per an explicit sizing decision (see below), not
silently folded in or dropped.
*(Original framing, retained for continuity: "Extend the VALCLASS-01/02 erase-to-underlying +
mangled-name-forwarder mechanism to interface-implementing, generic/nullable/`Any`-position, nested, and
`kotlin.Result` value classes, each proven against a real trigger.")* **Depends on**: Phase 61 (same
`KotlinToScala3Mapper.kt` region as the recently-touched refusals, sequenced for clean golden-byte
attribution)
**Requirements**: VALCLASS-03, VALCLASS-04, VALCLASS-05 **Success Criteria** (what must be TRUE):

1. `kotlin.time.Duration`'s `Comparable<Duration>` interface implementation dispatches correctly (`d1 < d2`) on a real
   JVM.
2. A value class in generic/nullable/`Any` position, with a non-primitive underlying type, or nested
   inside another value class, derives and executes correctly on a real JVM instead of being refused.
3. `kotlin.Result<T>` works as a value-class parameter/return position, with a dedicated
   `suspend fun f(): Result<T>` fixture proving it does not collide with v1.7's `Continuation`/
   `T | COROUTINE_SUSPENDED` union-return convention. — **DEFERRED to newly-inserted Phase 62.2** per this
   phase's own explicit sizing decision (`62-GATE-EVIDENCE.md`); not silently dropped, not falsely claimed
   PASS.
4. Zero golden-byte movement on the existing VALCLASS-01/02 table-stakes fixtures. **Plans**: 7 plans

Plans:

- [x] 62-01-PLAN.md — Wave-0 ground truth: member-dispatch signal (overriddenSymbols vs. real-bytecode scan), Any-members-free check, constructor-visibility signal (wave 1) — COMPLETE 2026-09-29
- [x] 62-02-PLAN.md — Cheap win: nested value class at a direct position, erased to its root underlying, real JVM proof (wave 1) — COMPLETE 2026-09-29
- [x] 62-03-PLAN.md — Extraction: lift the isValue exclusion on both front-end paths, extract an ABI-aware KClassDecl (wave 2) — COMPLETE 2026-09-29
- [x] 62-04-PLAN.md — Mapper derivation: narrow the blanket value-class refuse, derive a real Scala3ClassDef, per-member bridging residual disclosed (wave 3) — COMPLETE 2026-09-29
- [x] 62-05-PLAN.md — Construction: companion apply factory forwarding to box-impl, gated on constructor visibility (wave 4) — COMPLETE 2026-09-29
- [x] 62-06-PLAN.md — Acceptance proof: Duration dispatch, List<UserId>, nullable/Any position, construction, both Scala legs (wave 5) — COMPLETE 2026-09-29
- [x] 62-07-PLAN.md — CLOSING: both-legs blanket gate, 62-GATE-EVIDENCE.md with explicit sizing-decision disclosure, insert Phase 62.1/62.2, hand-edited bookkeeping (wave 6) — COMPLETE 2026-09-29

**Planning-time sizing decision** (full reasoning in `62-RESEARCH.md`/`62-07-PLAN.md`, re-verified and
carried forward in `62-GATE-EVIDENCE.md`): this phase's own six independently-real sub-capabilities are
larger than one phase can responsibly absorb at this project's established rigor. Plans 62-01..62-06
deliver representability (real class derivation across both front-end paths, generic/nullable/
`Any`-position boxing, interface dispatch, companion-factory construction) plus the cheap
nested-at-direct-position win — closing SC1, SC2, and SC4. Static-only-member bridging (Duration's own
arithmetic operators, e.g. `plus`) and `kotlin.Result`/SC3 are deliberately deferred, each to its own
newly-inserted follow-on phase (62.1, 62.2), not silently left as a partial fix — see `62-GATE-EVIDENCE.md`
for the full disclosure.

#### Phase 62.1: Value-Class Operator/Member Bridging

**Goal**: A value-class member with no instance-dispatchable twin (Duration's own arithmetic operators,
e.g. `plus`, `times`) is callable from Scala via a new, patched bridge method, matching
`OPERATOR_ALIAS`/`DEFAULT_FORWARD`'s own existing bridge-patching shape — closing the `VALUE_CLASS_MEMBER_
BRIDGE` residual Phase 62 disclosed rather than silently declaring `Duration` "done" while it can compare
but not add. **Depends on**: Phase 62 (same `KotlinToScala3Mapper.kt`/`RuntimeBackingSpec.kt` region;
needs Phase 62's own real class-derivation capability to exist first)
**Requirements**: VALCLASS-07 **Success Criteria** (what must be TRUE):

1. `kotlin.time.Duration`'s own arithmetic operators (`plus`, `times`, or an equivalent hand-built
   fixture's own static-only member) are callable from Scala and execute correctly on a real JVM, not
   merely typechecked.
2. The new bridge-method mechanism composes cleanly with the existing companion-construction path
   (Phase 62's own `RuntimeBackingKind.VALUE_CLASS`) when both patch the same real root class.
3. Zero golden-byte movement on every existing value-class fixture Phase 62 shipped.
4. (Scope widened 2026-09-30 by user decision, see `62.1-CONTEXT.md`) A value-class member with a real but
   name-mangled instance form (`kotlin.time.Duration.compareTo` -> only `compareTo-LRDsOJo(J)I` exists), called
   from Scala with a raw underlying argument, executes correctly on a real JVM instead of throwing
   `NoSuchMethodError`. **Plans**: 4 plans

- [x] 62.1-01-PLAN.md — Mapper: relax the VALUE_CLASS_MEMBER_BRIDGE refuse to a valueClassMemberBridge marker gated `ownerIsValueClass && (!hasDispatchableTwin || realHostNameMangled)`, narrow residual refusals, operator-alias guard — COMPLETE 2026-09-30
- [x] 62.1-02-PLAN.md — Emitter: new root-direct VALUE_CLASS_MEMBER_BRIDGE runtime backing (non-static mangled twin first -> INVOKEVIRTUAL; else GETFIELD underlying + INVOKESTATIC scanned static twin), sidecar tokens, pass branch — COMPLETE 2026-09-30
- [x] 62.1-03-PLAN.md — Real-JVM proof: stdlib Duration arithmetic via a derived slice (SC1), raw-argument Duration.compareTo RED/GREEN (SC4), companion apply + member bridges on one value class (SC2), boxed-compareTo regression (SC3) — COMPLETE 2026-09-30
- [x] 62.1-04-PLAN.md — CLOSING: both-legs blanket gate, 62.1-GATE-EVIDENCE.md (SC1-SC4), hand-edited bookkeeping — COMPLETE 2026-09-30

#### Phase 62.2: kotlin.Result Suspend Continuation

**Goal**: `kotlin.Result<T>` is supported as a value-class parameter/return position, including a
dedicated `kettle-runtime` `Continuation` variant disambiguating a `Result<T>`-returning suspend
function's legitimate `Result.failure(...)` outcome from a genuine coroutine crash — the real,
`javap`-root-caused CPS-delivery collision `62-RESEARCH.md` found between `Result`'s own success/failure
encoding and v1.7's already-shipped `Continuation[T]`/`T | COROUTINE_SUSPENDED` union-return convention.
**Depends on**: Phase 62 (needs `Result` itself derivable as a real class through Phase 62's own
derivation capability)
**Requirements**: VALCLASS-05 **Success Criteria** (what must be TRUE):

1. A `suspend fun f(): Result<T>` fixture returning `Result.success(...)` executes correctly through the
   real derived facade on a real JVM.
2. The SAME fixture returning `Result.failure(...)` surfaces as a normal, successfully-resumed value (a
   failed `Result`, not a failed `Future`) — the real collision this phase's own research root-caused,
   not merely worked around.
3. A genuine coroutine crash (an uncaught exception, not a `Result.failure(...)`) still surfaces as a
   failed `Future`, a regression guard against the fix above being over-broad.
4. Zero golden-byte movement on every existing `kettle-runtime`/suspend-facade fixture (v1.7's own
   `Continuation`/`Future.fromSuspend` mechanism).

**Plans**: 4 plans (62.2-01..62.2-04)
- [x] 62.2-01-PLAN.md — Relax the three refuse gates so kotlin.Result<T> is representable and derives — COMPLETE 2026-09-29
- [x] 62.2-02-PLAN.md — New direct-position box/unbox bridge (ordinary function) + real JVM round trip — COMPLETE 2026-09-29
- [x] 62.2-03-PLAN.md — Suspend forwarder bridge reuse + kettle-runtime regression coverage — COMPLETE 2026-09-29
- [x] 62.2-04-PLAN.md — CLOSING: both-legs blanket gate, GATE-EVIDENCE.md, hand-edited bookkeeping — COMPLETE 2026-10-01

#### Phase 63: Unsigned Arithmetic Semantics

**Goal**: Correct `UInt`/`ULong`/`UByte`/`UShort` `+`/`-`/comparison semantics end-to-end, including
sign-bit-boundary cases, by verifying the mangled-name forwarder routes to Kotlin's own real compiled
operator method rather than a naive signed substitute. **Depends on**: Phase 62 (same file region, sequenced for clean
attribution; not a hard prerequisite)
**Requirements**: UNSIGNED-01 **Success Criteria** (what must be TRUE):

1. A boundary-value comparison (an operand ≥ `Int.MAX_VALUE`/`Long.MAX_VALUE` read as unsigned) returns
   the correct unsigned result on a real JVM, not the naive-signed-backwards result.
2. Unsigned division/remainder at the same sign-bit boundary produces the correct result, forwarding to
   Kotlin's real compiled unsigned-division method.
3. `+`/`-` continue to work correctly (already representation-invariant; regression-only check). **Plans**: 2 plans

- [x] 63-01-PLAN.md — Port shape 1/2/2b evidence fixtures into a permanent UnsignedArithmeticAcceptanceTest
  — COMPLETE 2026-09-29
- [x] 63-02-PLAN.md — CLOSING: both-legs blanket gate, 63-GATE-EVIDENCE.md, hand-edited bookkeeping —
  COMPLETE 2026-09-30

#### Phase 64: Coroutines Ground-Truth Spike

**Goal**: Measure, via real `javap`/decompilation, the exact compiled ABI shape of a
suspend-function-TYPE parameter (`block: suspend CoroutineScope.() -> T`) and confirm
`kotlinx-coroutines-core-jvm` resolves consistently across Gradle/sbt/Mill — the single most load-bearing
unverified claim in the whole coroutines sub-sequence — plus a minimal real Job-cancellation round-trip
proof, before any construct-specific code is written. **Depends on**: Phase 63 (sequenced last per research: reduces the
risk of rediscovering the same erasure
divergence Phases 59-61 already closed)
**Requirements**: None — ground-truth spike only, feeds Phases 65-66 (see REQUIREMENTS.md's own
"Ground-Truth Spikes" section, `COROUTINES-01`)
**Success Criteria** (what must be TRUE):

1. A real `javap` dump of a compiled `launch { ... }`/`async { ... }` call site records the exact
   erased descriptor of the suspend-lambda parameter, recorded as ground truth (whatever the
   measurement shows, not assumed in advance).
2. `kotlinx-coroutines-core-jvm` is confirmed to resolve to the same real jar via Gradle Module
   Metadata across Gradle, sbt, and Mill's independent classpath mechanisms.
3. A minimal derived `Job` facade's `.cancel()` called from Scala causes a real running Kotlin
   coroutine's `delay()` to throw `CancellationException` and stop, executed on a real JVM — the
   mandatory foundation proof before any construct-specific work.
4. A written GO/NO-GO verdict for the "thin facade over the real Job tree" architecture is recorded. **Plans**: 1 plan

Plans:

- [x] 64-01-PLAN.md — CLOSING: re-verify committed evidence internal consistency,
  64-GATE-EVIDENCE.md with GO verdict carried forward, hand-edited bookkeeping — COMPLETE
  2026-09-29

#### Phase 65: kettle-coroutines-runtime Module & Real Type Bindings

**Goal**: Stand up the new `kettle-coroutines-runtime` sibling module exposing real
`kotlinx-coroutines-core` types to Scala, with `kettle-runtime` itself staying byte-unchanged. **Depends on**: Phase 64
**Requirements**: COROUTINES-02 **Success Criteria** (what must be TRUE):

1. `kettle-coroutines-runtime` exists as its own Gradle subproject, depending on `kettle-runtime` plus
   a real `kotlinx-coroutines-core-jvm` artifact, and `kettle-runtime`'s own `checkRuntimePurity` task
   still passes unmodified (byte-unchanged `kettle-runtime/build.gradle.kts`).
2. Scala code references real `Job`, `CoroutineScope`, `Deferred<T>`, `Dispatchers` types derived via
   the existing, unmodified consumer pipeline, resolved and typechecked by real scalac.
3. No `kotlinx-coroutines` artifact appears on any of `kettle-runtime`'s four purity-guarded
   classpaths after this phase closes. **Plans**: 4 plans

Plans:

- [x] 65-01-PLAN.md — `@JvmStatic` object-val fix (user decision): `KPropertyDecl.jvmGetterIsStatic` on both
  front-ends -> `mapObjectDef` `jvmOwnerIsStatic`, test-first, real scalac + JVM on both front-ends (wave 1) —
  COMPLETE 2026-09-30
- [x] 65-02-PLAN.md — `kettle-coroutines-runtime` standup: catalog pin 1.8.0, slice derivation via unmodified
  `ConsumerMain`, Job/CoroutineScope/Deferred real-JVM Scala test, purity evidence (wave 1) — COMPLETE
  2026-09-30
- [x] 65-03-PLAN.md — `Dispatchers.Default/IO/Main/Unconfined` real-JVM proof + INVOKESTATIC forwarder evidence (wave 2) — COMPLETE 2026-09-30
- [ ] 65-04-PLAN.md — CLOSING: frozen boundary, blanket gate (429-aware), 65-GATE-EVIDENCE.md, hand-edited
  bookkeeping (wave 3) — ENGINEERING COMPLETE 2026-09-30, SC1-SC3 PASS on targeted both-legs offline runs
  (`65-GATE-EVIDENCE.md`) — gate PENDING (Maven Central 429), same environmental block as
  Phases 62.1/62.2/63's own closing gates today; not ticked complete until the blanket gate itself runs
  clean

#### Phase 66: launch/async Reverse Bridge

**Goal**: Build the new, stdlib-only reverse-direction CPS bridge so Scala code can construct a value
implementing the compiled shape of a suspend-function-type parameter, letting Scala call `launch`/`async`
with a real Scala-constructed block. **Depends on**: Phase 65 **Requirements**: COROUTINES-03 **Success Criteria** (what
must be TRUE):

1. Scala code calls `CoroutineScope.launch { ... }` / `.async { ... }`, passing a Scala-constructed
   value for the `suspend CoroutineScope.() -> T` parameter, executed correctly on a real JVM — not
   just typechecked.
2. The bridge is built using only `kotlin.jvm.functions.FunctionN`/`kotlin.coroutines.Continuation`/
   `IntrinsicsKt` (stdlib), with zero relaxation of `checkRuntimePurity`.
3. A real `Deferred<T>.await()` value returned by `async` is consumable from Scala and returns the
   correct result on a real JVM. **Plans**: 3 plans

Plans:

- [x] 66-01-PLAN.md — stdlib-only `ReverseSuspendBlock` (Function2 erased invoke) + `CoroutineScope.launch/async`
  Scala wrappers over the plain 4-arg `BuildersKt` overloads, test-first, real JVM both legs (wave 1) —
  COMPLETE 2026-09-30, both legs green 16/16, zero `kotlinx` in the bridge (source + javap)
- [x] 66-02-PLAN.md — `suspendThen` continuation chaining for multi-step blocks (the measured ClassCastException
  shape as a permanent regression, N=3 by nesting, failure after suspension), test-first (wave 2) —
  COMPLETE 2026-09-30, both legs green 22/22, zero `kotlinx` in SuspendChain.scala (source + javap)
- [ ] 66-03-PLAN.md — CLOSING: frozen boundary, stdlib-only structural SC2 proof, blanket gate (429-aware),
  66-GATE-EVIDENCE.md (DEFAULTBRIDGE-01 gap disclosed), hand-edited bookkeeping (wave 3) —
  ENGINEERING COMPLETE 2026-09-30, SC1-SC3 PASS on targeted both-legs offline runs (`66-GATE-EVIDENCE.md`) —
  gate PENDING (Maven Central 429)

#### Phase 67: Flow/FlowCollector Support

**Goal**: Expose real Kotlin `Flow<T>` as a Scala-callable facade using the suspend-ABI mechanism already
proven in v1.7 (never a Reactive-Streams-shaped reinvention), with at least one real non-`reified` `Flow`
operator proven callable. **Depends on**: Phase 66 **Requirements**: COROUTINES-04 **Success Criteria** (what must be
TRUE):

1. Scala code implements `FlowCollector<T>` and collects a real Kotlin `Flow<T>` end-to-end on a real
   JVM.
2. At least one non-`reified`-generic `Flow` operator (e.g. `onEach`/`filter`) is exercised end-to-end,
   verified distinct from a `reified`-generic operator confirmed uncallable from outside Kotlin source.
3. No new Reactive-Streams-shaped vocabulary (`Subscription`/`request(n)`) is introduced anywhere in
   the facade. **Plans**: 3 plans

Plans:

- [x] 67-01-PLAN.md — ScalaFlowCollector (direct FlowCollector<T> interface implementation) + Flow.collectFlow
  consumption extension, test-first; closes Open Question 1 (suspending emit via suspendThen) —
  COMPLETE 2026-09-30, both legs green 26/26, zero `deriveCoroutinesSlice`/`build.gradle.kts` diff.
  Renamed `collect` -> `collectFlow` in-task: `Flow.collect` is a real interface member, so an
  identically-named Scala extension is permanently unreachable by dot syntax (new finding, see
  `67-01-SUMMARY.md`)
- [x] 67-02-PLAN.md — FlowOperatorBlock (new value-threading Function2 bridge) + onEach wrapper, test-first;
  filterIsInstance reified negative control both ways (compile-time via kettle-testkit's ScalaOracle, runtime
  via reflection) — COMPLETE 2026-09-30, both legs green 29/29, zero Reactive-Streams vocabulary. Four
  real findings fixed in-task: onEach's Function2 arg needs an explicit wildcard-matching cast; ScalaOracle
  (a Kotlin object) needs `.INSTANCE` access from Scala; ScalaCompileResult needs getter access
  (`.getSuccess`/`.getOutput`); the oracle's extra classpath must come from the MAIN, not TEST, source set
  to avoid a scala3-library version collision (see `67-02-SUMMARY.md`)
- [ ] 67-03-PLAN.md — CLOSING: frozen boundary, SC3 structural proof, both-legs blanket gate,
  67-GATE-EVIDENCE.md, hand-edited bookkeeping — ENGINEERING COMPLETE 2026-09-30, SC1-SC3 PASS on
  targeted both-legs offline runs (`67-GATE-EVIDENCE.md`) — gate PENDING (Maven Central 429)

#### Phase 68: Structured Concurrency & Cancellation

**Goal**: Prove real, JVM-executed parent-cancels-child structured-concurrency and cancellation
propagation, including correct `CancellationException` handling distinct from ordinary failure and correct
dispatcher-hop thread affinity. **Depends on**: Phase 67 **Requirements**: COROUTINES-05 **Success Criteria** (what must
be TRUE):

1. Cancelling a parent `Job` from Scala causes a real running child coroutine to observe
   `CancellationException` and stop, verified via real JVM execution, not a typecheck.
2. `CancellationException` is not swallowed by any generic Scala-side error-handling path (`recover`/`transform`) in the
   bridge — verified by a dedicated cancellation-path fixture distinct
   from the success/failure fixtures.
3. A dispatcher-hop fixture (`withContext(Dispatchers.Default) { ... }` called from Scala) asserts
   which thread resumes the continuation, not only the result value. **Plans**: 2 plans

Plans:

- [x] 68-01-PLAN.md — COMPLETE 2026-10-01 — Authored the permanent, real-JVM `CancellationTest.scala` (all
  six of research's own measurements: exception-class hierarchy, SC1 timing, forward-bridge + reverse-bridge
  SC2 proofs, the disclosed non-bug `NonFatal` demonstration, SC3 thread-affinity) — zero production code
  changes
- [x] 68-02-PLAN.md — COMPLETE 2026-10-01 — CLOSING: frozen boundary, both-legs blanket gate under the narrow
  (62.1/62.2/63-style) verdict rule, `68-GATE-EVIDENCE.md` (gate itself a clean PASS both legs, no retry
  needed), hand-edited bookkeeping

#### Phase 69: Coroutines Milestone Acceptance

**Goal**: A real, honestly-labeled milestone-acceptance proof for the entire coroutines sub-sequence — a
real, unmodified, coroutines-using Kotlin library if one is found suitable, else a disclosed purpose-built
fixture (matching v1.7's own SUSPEND-08 precedent) — compiled, derived, and executed on a real JVM, both
Scala 3 matrix legs. Closes the whole v2.0 milestone. **Depends on**: Phase 68 **Requirements**: COROUTINES-06 **Success
Criteria** (what must be TRUE):

1. A real (or honestly-disclosed purpose-built) coroutines-using Kotlin library/fixture compiles,
   derives, and executes correctly on both Scala 3 matrix legs.
2. The acceptance proof exercises `launch`/`async`, `Flow`, and cancellation together in one coherent
   scenario, not three isolated micro-tests.
3. Milestone-closing bookkeeping (`REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`) is updated only by this
   phase's own designated closing plan, hand-edited — per this project's own confirmed-repeatedly
   convention, no `gsd-tools` state/roadmap/requirements-mutating subcommand is used. **Plans**: 2 plans

Plans:

- [x] 69-01-PLAN.md — COMPLETE 2026-10-01 — author + run the permanent CoroutinesMilestoneAcceptanceTest.scala
  (SC1+SC2 composed launch+Flow+cancellation scenario, both legs, zero production code change)
- [x] 69-02-PLAN.md — COMPLETE 2026-10-01 — CLOSING: frozen boundary, both-legs blanket gate under the narrow
  (62.1/62.2/63/68-style) verdict rule, `69-GATE-EVIDENCE.md` (gate's own overall exit FAIL/CANCELLED,
  attributable entirely to the environmental Maven Central 429 condition; all nine SC-critical classes green
  both legs), hand-edited bookkeeping — COROUTINES-06 Validated, Phase 65/66/67's own still-open status named
  explicitly, phase-vs-milestone boundary stated explicitly

## Progress

**Execution order:** Phases execute in numeric order: 1 → 2 → ... → 10 (v1.0, complete); 11 → 12 → ... → 18 (v1.1,
complete); 19 → 20 → 21 → 22 → 23 → 24 (v1.2, complete); 25 → 26 → 27 → 28 → 29 (v1.3, complete);
30 → 31 → 32 → 33 → 34 → 34.1 → 35 (v1.4, complete); 36 → 37 → 38 → 39 → 40 → 40.1 → 41 (v1.5, complete,
SHIPPED 2026-09-17); 42 → 43 (v1.6 Documentation track) and 44 → 45 → 46 → 47 → 48 (v1.6 Test Suite Speed
track, parallel to the Documentation track, not sequential after it — 47 and 48 were the dedicated
gap-closure phases for the two requirements Phase 45 left Pending) (v1.6, complete, SHIPPED 2026-09-23);
49 → 50 → 51 → 52 → 53 → 54 → 55 (v1.7, complete, SHIPPED 2026-09-25 — 7/7 phases, 21/21 plans, 8/8
requirements Validated, milestone audit `tech_debt`, no critical blockers). 56 → 57 → 58 → 59 → 60 → 61 → 62 →
63 → 64 → 65 → 66 → 67 → 68 → 69, with 62.1 and 62.2 inserted between 62 and 63 (v2.0, roadmap created 2026-09-27 — 56-58 are parallel-safe with each other,
sequenced by number only; 59-69 are a strict dependency chain per the shared-file-hotspot/golden-byte-
attribution and pre-construction-spike discipline explained below. Phase 56 CLOSED 2026-09-28 — 2/2 plans,
RUNTIME-01 + ERASURE-01 Validated; Phase 57 CLOSED 2026-09-28 — 4/4 plans, METALS-01 (sbt native BSP GO, sbt
Bloop GO, Mill BSP NO-GO), DELIVER-02 (GO) and SCALACLI-02 (NO-GO, stays out of scope) all Validated; Phase
58 CLOSED 2026-09-28 — 7/7 plans, DEFARG-04/EXTRACT-07/FIDELITY-15/DOCTOR-01 all Validated; Phase 59 CLOSED
2026-09-28 — 5/5 plans, BOUNDS-01 Validated (BOUNDS-02's method-level half stays Pending); Phase 60 CLOSED
2026-09-29 — 4/4 plans, BOUNDS-02's class-level half closed; Phase 61 CLOSED 2026-09-29 — 7/7 plans,
INNER-02 Validated, VALCLASS-06 Validated, and a new requirement VALCLASS-08 minted and immediately
Validated for the A10 generic-bridge override-boxing fix; Phase 62 CLOSED 2026-09-29 — 7/7 plans,
VALCLASS-03 Validated, VALCLASS-04 Validated, VALCLASS-05 re-scoped to newly-inserted Phase 62.2 (SC3
DEFERRED by explicit sizing decision, not silently dropped), a new requirement VALCLASS-07 minted for
static-only-member bridging owned by newly-inserted Phase 62.1. Phase 64 CLOSED 2026-09-29 out of numeric
order (1/1 plan, GO verdict recorded for the thin-facade-over-the-real-Job-tree architecture via
`64-GATE-EVIDENCE.md`) — Phase 64's own file scope is disjoint from Phase 62/63's per `64-CONTEXT.md`.
Phase 63 CLOSED 2026-09-30 — 2/2 plans, UNSIGNED-01 Validated via `63-GATE-EVIDENCE.md` (SC1-SC3 all PASS
from targeted both-legs test evidence; overall gate exit FAIL attributable entirely to the same
environmental Maven Central 429 condition affecting Phases 62.1/62.2/65/66/67; shape-2a direct-position
residual disclosed as permanent/by-design, shape-2b nullable-position dispatch disclosed as an
already-working bonus finding). Phase 62.1 CLOSED 2026-09-30 — 4/4 plans, VALCLASS-07 Validated via
`62.1-GATE-EVIDENCE.md` (SC1-SC4 all PASS from targeted both-legs real-JVM test evidence: real stdlib
Duration arithmetic via a new patched instance bridge, shape 1; the widened shape 2 — a real but
name-mangled instance form, e.g. `Duration.compareTo` — proven via a RED/GREEN real-JVM pair; the new
bridge composes cleanly with Phase 62's own companion-`apply` construction; zero golden-byte movement;
overall gate exit FAIL attributable entirely to the identical environmental Maven Central 429 condition
Phase 63's own gate independently classified minutes earlier). Phase 62.2 CLOSED 2026-10-01 — 4/4 plans,
VALCLASS-05 Validated via `62.2-GATE-EVIDENCE.md` (SC1-SC4 all PASS from targeted both-legs real-JVM test
evidence: real kotlinc → Kettle → scalac → JVM round trip for both an ordinary function and a suspend
function's own facade forwarder, both CPS paths — `Result.success(...)` boxes correctly, `Result.failure(...)`
surfaces as a normal resumed value rather than a failed Future, a genuine coroutine crash still fails the
Future; zero golden-byte movement; this phase's own research found the async `resumeWith` path was already
correct, so zero new `kettle-runtime` `Continuation` subtype or `FutureContinuation.scala`/`Continuation.scala`
change was needed anywhere — a SMALLER `kettle-runtime` surface but a LARGER `kettle-mapper`/
`kettle-tasty-emitter` surface than `62.2-CONTEXT.md` originally assumed; overall gate exit FAIL attributable
entirely to the identical environmental Maven Central 429 condition Phase 63's own gate and Phase 62.1's own
gate independently classified earlier in this same session). Phase 62.1/62.2/63 are now ALL closed; Phase 65
ENGINEERING COMPLETE
2026-09-30 (3/4 plans, blanket gate PENDING, environmental Maven Central 429); Phase 66 ENGINEERING COMPLETE
2026-09-30 (2/3 plans, blanket gate PENDING, same environmental condition); Phase 67 ENGINEERING COMPLETE
2026-09-30 (2/3 plans — 67-01 SC1 FlowCollector implementation + suspending-emit proof COMPLETE; 67-02 SC2
onEach + filterIsInstance reified negative control (both mechanisms) COMPLETE; 67-03's own Task 1/Task 2
done, SC1-SC3 PASS on targeted both-legs offline runs via `67-GATE-EVIDENCE.md`, blanket gate PENDING, same
environmental Maven Central 429 condition). Phase 68 CLOSED 2026-10-01 — 2/2 plans, COROUTINES-05 Validated
via `68-GATE-EVIDENCE.md` (SC1-SC3 all PASS from targeted both-legs real-JVM test evidence; the both-legs
blanket gate itself ran to a clean OVERALL PASS on the first attempt — no retry needed, unlike every other
v2.0 closing plan this session; zero production code changed anywhere — the existing Phases 65-66
`launch`/`async`/`suspendThen`/`Future.fromSuspend` bridge already correctly threaded real cancellation
end-to-end; two structurally-open residuals disclosed, not independently measured: Scala-authored
`FlowCollector.emit` cancellation mid-suspension, and pre-first-suspension-point cancellation handling).
Phase 65/66/67's own closing gates remain separately open (COROUTINES-02/03/04 still Pending), blocked only
on the same environmental Maven Central 429 condition, not Phase 68's concern — Phase 68 depended only on
Phase 67's own engineering, not its bookkeeping tick. Phase 69 CLOSED 2026-10-01 — 2/2 plans, COROUTINES-06
Validated via `69-GATE-EVIDENCE.md` (SC1-SC3 all PASS under this phase's own narrow verdict rule: a
purpose-built, honestly-labeled acceptance fixture composing `launch`/async, a Scala-constructed `Flow` (via
`FlowKt.flow` + the existing, unmodified Phase 67 `FlowOperatorBlock`), and real cancellation in ONE coherent
scenario executes correctly on both Scala legs, real JVM — this also closes Phase 68's own disclosed
Scala-authored `FlowCollector.emit` cancellation-mid-suspension residual; zero production code changed
anywhere; the blanket gate's own overall exit was FAIL/CANCELLED, attributable entirely to the identical
Maven Central 429 condition confined to `:kettle-gradle-plugin:test`'s nested sub-builds, zero relation to
any Phase 69 commit — all nine SC-critical `kettle-coroutines-runtime` test classes confirmed green, zero
failures/skips, both legs). Phase 69 is the last phase in the v2.0 ROADMAP's own numbered sequence, but its
close is a PHASE-level close only: Phase 65/66/67 (`COROUTINES-02/03/04`) remain separately ENGINEERING
COMPLETE / gate-PENDING on the same environmental condition, named explicitly here rather than silently
assumed resolved, and the v2.0 milestone as a whole is NOT thereby complete — the milestone-level
audit/complete/cleanup lifecycle is a separate, later step owned by the orchestrator, not any phase-closing
plan.

| Phase                                                              | Milestone | Plans Complete | Status      | Completed  |
|--------------------------------------------------------------------|-----------|----------------|-------------|------------|
| 1. Foundation & Test Harness                                       | v1.0      | 5/5            | Complete    | 2026-08-01 |
| 2. TASTY Emitter Core                                              | v1.0      | 5/5            | Complete    | 2026-08-02 |
| 3. Kotlin IR Extraction & Core Type Mapping                        | v1.0      | 10/10          | Complete    | 2026-08-15 |
| 4. Data Classes & Enums                                            | v1.0      | 13/13          | Complete    | 2026-08-24 |
| 5. Sealed Hierarchies                                              | v1.0      | 6/6            | Complete    | 2026-08-25 |
| 6. Extension Functions & Objects                                   | v1.0      | 6/6            | Complete    | 2026-08-26 |
| 7. Method-Body IR Translation                                      | v1.0      | 2/2            | Complete    | 2026-08-27 |
| 8. Arrow Real-World Validation                                     | v1.0      | 11/11          | Complete    | 2026-08-28 |
| 9. Configurable Scala & Kotlin Versions                            | v1.0      | 4/4            | Complete    | 2026-08-28 |
| 10. Context Receivers & Mirror Support                             | v1.0      | 6/6            | Complete    | 2026-08-28 |
| 11. Retroactive Formalization & Row 27 Spike                       | v1.1      | 3/3            | Complete    | 2026-08-30 |
| 12. Type Aliases & Interface Delegation                            | v1.1      | 3/3            | Complete    | 2026-09-02 |
| 13. Inner Classes                                                  | v1.1      | 3/3            | Complete    | 2026-09-03 |
| 14. Default Argument Values (Full)                                 | v1.1      | 5/5            | Complete    | 2026-09-03 |
| 15. Complex Type-Parameter Bounds                                  | v1.1      | 3/3            | Complete*   | 2026-09-03 |
| 16. Generic-Constructor Type Inference & F-Bounds                  | v1.1      | 4/4            | Complete*   | 2026-09-03 |
| 17. Value Classes & Unsigned Primitives                            | v1.1      | 4/4            | Complete    | 2026-09-04 |
| 18. Milestone Validation                                           | v1.1      | 4/4            | Complete    | 2026-09-04 |
| 19. Consumer-Side Feasibility Spike                                | v1.2      | 4/4            | Complete    | 2026-09-04 |
| 20. Core v1.0 Surface Parity from a Plain Jar                      | v1.2      | 7/7            | Complete    | 2026-09-05 |
| 21. Data / Enum / Sealed + Derived-Jar Assembly                    | v1.2      | 6/6            | Complete    | 2026-09-05 |
| 22. Extensions / Context Params / Skew Policy                      | v1.2      | 7/7            | Complete    | 2026-09-05 |
| 23. Gradle Artifact-Transform Delivery + Caching                   | v1.2      | 5/5            | Complete    | 2026-09-06 |
| 24. Arrow Plain-Jar Validation + v1.1 Reach                        | v1.2      | 7/7            | Complete    | 2026-09-06 |
| 25. Shared Consumer-Support Extraction                             | v1.3      | 3/3            | Complete    | 2026-09-07 |
| 26. Foundation Spikes — sbt/Mill Scope-Lock                        | v1.3      | 5/5            | Complete    | 2026-09-07 |
| 27. sbt Delivery                                                   | v1.3      | 5/5            | Complete    | 2026-09-08 |
| 28. Mill Delivery                                                  | v1.3      | 6/6            | Complete    | 2026-09-09 |
| 29. scala-cli — Honest Answer                                      | v1.3      | 3/3            | Complete    | 2026-09-09 |
| 30. Corrupted Classfile — Root-Cause & Fix                         | v1.4      | 4/4            | Complete    | 2026-09-09 |
| 31. Data Object Derivation                                         | v1.4      | 6/6            | Complete    | 2026-09-09 |
| 32. RequestBody Fidelity — ByteArray & Abstract                    | v1.4      | 6/6            | Complete    | 2026-09-10 |
| 33. Multi-File-Class Facade Merging                                | v1.4      | 6/6            | Complete    | 2026-09-10 |
| 34. Milestone Acceptance — Real-Library Showcase                   | v1.4      | 5/5            | Complete    | 2026-09-11 |
| 34.1. A1 Tag-Confusion Family Fix (INSERTED)                       | v1.4      | 8/8            | Complete    | 2026-09-12 |
| 35. Scala 3.9 LTS Matrix Bump                                      | v1.4      | 6/6            | Complete    | 2026-09-12 |
| 36. Per-Unit Derivation Robustness                                 | v1.5      | 2/2            | Complete    | 2026-09-12 |
| 37. Lens & F-Bound Erasure Fixes                                   | v1.5      | 7/7            | Complete    | 2026-09-13 |
| 38. Companion-Surface Backing                                      | v1.5      | 6/6            | Complete    | 2026-09-14 |
| 39. Default-Parameter Bridge Exposure                              | v1.5      | 4/4            | Complete    | 2026-09-16 |
| 40. Generic-Array Vararg Support                                   | v1.5      | 11/11          | Complete    | 2026-09-16 |
| 40.1. Query$ Facade Supertype Fix                                  | v1.5      | 4/4            | Complete    | 2026-09-16 |
| 41. Milestone Acceptance — Consumer-Showcase Rewrite               | v1.5      | 5/5            | Complete    | 2026-09-17 |
| 42. Core Docs Refresh (ARCHITECTURE/USAGE/MODULES)                 | v1.6      | 4/4            | Complete    | 2026-09-17 |
| 43. Feature Parity Tables (Grounded Audit)                         | v1.6      | 4/4            | Complete    | 2026-09-18 |
| 44. Blanket Gate Consolidation & Worktree Parallelism              | v1.6      | 3/3            | Complete    | 2026-09-17 |
| 45. Test Execution Speedups                                        | v1.6      | 4/4            | Complete    | 2026-09-22 |
| 46. dotc Context-Reuse Canary Spike                                | v1.6      | 3/3            | Complete    | 2026-09-22 |
| 47. JUnit5 Parallel Wall-Clock Gap Closure (SPEED-04)              | v1.6      | 3/3            | Complete    | 2026-09-22 |
| 48. Configuration-Cache Full-Gate Fix (SPEED-05)                   | v1.6      | 4/4            | Complete    | 2026-09-23 |
| 49. Ground-Truth Spike & Suspend Detection                         | v1.7      | 3/3            | Complete    | 2026-09-23 |
| 50. kettle-runtime — Type Bindings & Future Adapter                | v1.7      | 4/4            | Complete    | 2026-09-24 |
| 51. Suspend ABI Construction — Base Mapping                        | v1.7      | 4/4            | Complete    | 2026-09-24 |
| 52. Suspend Extension Functions                                    | v1.7      | 2/2            | Complete    | 2026-09-24 |
| 53. Suspend Class/Interface Members                                | v1.7      | 3/3            | Complete    | 2026-09-24 |
| 54. Overloaded Suspend/Non-Suspend Pairs                           | v1.7      | 3/3            | Complete    | 2026-09-24 |
| 55. Milestone Acceptance — Real End-to-End Proof                   | v1.7      | 2/2            | Complete    | 2026-09-25 |
| 56. Tech-Debt Paydown (kettle-runtime + JvmErasure)                | v2.0      | 2/2            | Complete    | 2026-09-28 |
| 57. Ergonomics Ground-Truth Spikes & Verdicts                      | v2.0      | 4/4            | Complete    | 2026-09-28 |
| 58. Contained Mapper & Consumer-Path Fixes                         | v2.0      | 7/7            | Complete    | 2026-09-28 |
| 59. Bounds & Intersection-Type Erasure Fix                         | v2.0      | 5/5            | Complete    | 2026-09-28 |
| 60. F-Bounded Class-Level Type Parameter Pickler Fix               | v2.0      | 4/4            | Complete    | 2026-09-29 |
| 61. Inner-Class-of-Generic-Outer & Value-Class-in-Generic-Position | v2.0      | 7/7            | Complete    | 2026-09-29 |
| 62. Value-Class Deep-Cut                                           | v2.0      | 7/7            | Complete    | 2026-09-29 |
| 62.1. Value-Class Operator/Member Bridging                         | v2.0      | 4/4            | Complete    | 2026-09-30 |
| 62.2. kotlin.Result Suspend Continuation                           | v2.0      | 4/4            | Complete    | 2026-10-01 |
| 63. Unsigned Arithmetic Semantics                                  | v2.0      | 2/2            | Complete    | 2026-09-30 |
| 64. Coroutines Ground-Truth Spike                                  | v2.0      | 1/1            | Complete    | 2026-09-29 |
| 65. kettle-coroutines-runtime Module & Real Type Bindings          | v2.0      | 3/4            | In Progress | -          |
| 66. launch/async Reverse Bridge                                    | v2.0      | 2/3            | In Progress | -          |
| 67. Flow/FlowCollector Support                                     | v2.0      | 2/3            | In Progress | -          |
| 68. Structured Concurrency & Cancellation                          | v2.0      | 2/2            | Complete    | 2026-10-01 |
| 69. Coroutines Milestone Acceptance                                | v2.0      | 2/2            | Complete    | 2026-10-01 |

**v1.0: 10/10 phases, 68/68 plans, 100% complete.**
**v1.1: 8/8 phases, 29 plans complete — MILESTONE COMPLETE.** (*Phase 15 closed with BOUNDS-01 deferred to v2 —
emission shipped; Phase 16 closed with GENINFER-02 shipped and BOUNDS-02 deferred to v2 in full — both
class-level and method-level f-bounds refused; Phase 17 closed FULL SHIP — VALCLASS-01/02 shipped, value-class
deep-cut deferred to v2 with located diagnostics; Phase 18 ran the milestone's single both-legs gate (3.3.8 + 3.8.4,
zero 3.3.8-only regressions found) and discharged every "fast-leg-provisional" tick from
Phases 14-17 — DEFARG-01/02/03, GENINFER-02, VALCLASS-01/02 all confirmed on both matrix legs, VALID-01
ticked. v1.1 "Extended Kotlin Fidelity" SHIPPED 2026-09-04: 22/22 tickable requirements Validated, BOUNDS-01/02
deferred to v2.)
**v1.2: 6/6 phases, 36 plans complete — SHIPPED 2026-09-06 (started 2026-09-04).** "Consumer-Side TASTY
Generation" — 22/22 requirements Validated, 0 Pending. Phase 24's closing gate (`24-GATE-EVIDENCE.md`): full
downstream gate + 5-class differential-equivalence suite green both legs (1492 tests / 0 / 0), real published
`io.arrow-kt:arrow-core:2.2.3` (zero Kettle in its own build) compiles `-Werror` + executes both legs (`-Ycheck:all`
both legs, CVALID-01), a real two-kotlinc-major version-skew slice (1.9.25 vs 2.4.0) consumed
correctly both legs (`-Ycheck:all` both legs, CVALID-02), the v1.1 fidelity surface layered on additively ("refuse more,
ship less" for CPARITY-06 — full detail in `24-REACH-LEDGER.md`), zero pickler-boundary
exception at Phases 23 and 24. Milestone audit PASSED 2026-09-06 (`.planning/milestones/v1.2-MILESTONE-AUDIT.md`):
zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring. Archived to
`.planning/milestones/v1.2-ROADMAP.md` / `v1.2-REQUIREMENTS.md`; git-tagged `v1.2`. Full per-phase detail in
the archived roadmap and each phase's `*-GATE-EVIDENCE.md`. **v1.3: 5/5 phases, 22 plans complete — SHIPPED 2026-09-09 (
started 2026-09-07).** "Build-Tool Delivery
Beyond Gradle" — 13/13 requirements Validated, 0 Pending, mapped across Phases 25-29 (SHARE-01/02/03 → 25;
TSPIKE-01/02 → 26; SBT-01/02/03/04 → 27; MILL-01/02/03 → 28; SCALACLI-01 → 29), zero orphaned requirements.
Extended v1.2's Gradle-only "one config line, no manual step" delivery experience to sbt (`kettle-sbt-plugin`)
and Mill (`kettle-mill-plugin`) via a new shared `kettle-consumer-support` module hoisting jar-classification
and cache-key logic out of `kettle-gradle-plugin` with zero regression (Phase 25); locked scope via real
measured scratch-project spikes (Phase 26: `LOCKED: v1.3 Phase 27 targets sbt 1.x`, NO-GO on a shared
GAV-identical shadow-Maven-repo substitution mechanism); delivered both build tools with real,
both-scope/both-target classpath substitution, real content-hash caching, hostile-neighbour isolation and
out-of-process-fork proofs, and real published `io.arrow-kt:arrow-core` compiling and executing on a real
JVM (Phases 27-28); and gave scala-cli an honest, proven answer instead of silence or a false promise — both
`scala-cli export --sbt` and `export --mill` redirects measured working end-to-end against the real Phase
27/28 plugins on real forked JVMs, with `docs/USAGE.md` stating the architectural reason and both
copy-pasteable recipes (Phase 29). Milestone audit PASSED 2026-09-09 (`.planning/milestones/v1.3-MILESTONE-AUDIT.md`):
zero critical gaps, zero orphaned requirements, zero broken
cross-phase wiring (5/5 integration checks, 2/2 E2E flows). Archived to `.planning/milestones/v1.3-ROADMAP.md`
/ `v1.3-REQUIREMENTS.md`; git-tagged `v1.3`. Full per-phase detail in the archived roadmap and each phase's
`*-GATE-EVIDENCE.md` / `26-SPIKE-VERDICT.md`. **v1.4: 6/7 phases, 35 plans complete — IN PROGRESS (ROADMAP CREATED
2026-09-09).** "Engine Hardening" —
15/15 requirements mapped across Phases 30-35 + 34.1 (CORRUPT-01/02 → 30 ✅; DATAOBJ-01/02 → 31 ✅;
BYTEARRAY-01/02 + ABSTRACT-01/02 → 32 ✅; MULTIFILE-01/02 → 33 ✅; EXAMPLE-01 → 34 ✅; A1FIX-01/02 → 34.1 ✅ (inserted
2026-09-11); SCALA39-01/02 → 35), zero orphaned requirements. Phase 34.1 (A1 Tag-Confusion Family
Fix) inserted 2026-09-11 by user decision — an isolated-worktree diagnosis root-caused and prototyped a fix
for the recurring `scala.MatchError: 162` family tracked since Phase 30 as a v1.5 candidate; the user chose
to pull it into v1.4 now rather than defer. Closed 2026-09-12 (A1FIX-01/02) — see its own closing paragraph
below. Phase 35 (Scala 3.9 LTS matrix bump) added 2026-09-09 by user
decision — a cross-cutting infra bump given its own dedicated closing phase rather than folded into an
engine-fix phase. First milestone since
v1.2 Phase 22 to lift the `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`
frozen-engine boundary; every other module's `src/main` (`kettle-consumer`, `kettle-gradle-plugin`,
`kettle-consumer-support`, `kettle-sbt-plugin`, `kettle-mill-plugin`) remains frozen since v1.4 is exclusively
engine-correctness work. Phase 30 (the most severe, genuinely-corrupted-bytecode finding) scheduled first per
the milestone's own root-cause-first recommendation and closed 2026-09-09 (CORRUPT-01/02). Phase 31 (Data
Object Derivation) closed 2026-09-09 (DATAOBJ-01/02). Phase 32 (RequestBody Fidelity) closed 2026-09-10
(BYTEARRAY-01/02, ABSTRACT-01/02) — the dependency-scoped gate's first use. Phase 33 (Multi-File-Class Facade
Merging) closed 2026-09-10 (MULTIFILE-01/02) — the dependency-scoped gate's second and last use. Phase 34 (Milestone
Acceptance — Real-Library Consumer Showcase), the milestone's closing acceptance phase depending on
all four preceding fix phases, closed 2026-09-11 (EXAMPLE-01) — `examples/consumer-showcase/` now consumes the
REAL, unmodified `http4k-core`/`kotlinx-datetime-jvm`/`okhttp-jvm` end-to-end on a real JVM, demonstrably
exercising all four fixed constructs at runtime and running green under its own committed `verify.sh` gate (see
`34-GATE-EVIDENCE.md`); this phase REVERTED to the FULL blanket both-legs engine gate (222c/1607t/0f both
legs, matching Phase 33's own default-leg baseline exactly), the gate's last scheduled use before Phase 35's
own full-matrix re-gate; zero `src/main` changes in any Kettle module across the whole phase, zero new (sixth)
v1.4 engine gap found. Phase 34.1 (A1 Tag-Confusion Family Fix) inserted 2026-09-11 between Phase 34 and
Phase 35 — see its own section above for scope (A1FIX-01, A1FIX-02). Planned 2026-09-11 (7 sequential
plans). 34.1-01 (Wave-0 scaffolding) COMPLETE 2026-09-12: the permanent `a1Fixture` synthetic fixture
(`kettle.a1.Marker`/`Concrete`) plus a new real-library `RoutingHttpHandler` probe on
`Http4kConsumerProofTest` are both measured RED against the current, unfixed pickler with the literal
`scala.MatchError: 162` captured to committed evidence, and the pre-fix `:kettle-tasty-emitter:test`
baseline (53c/437t/0f) is recorded for 34.1-02's golden-byte audit — zero `src/main` changes, A1FIX-01/02
still unticked. 34.1-02 (THE FIX) COMPLETE 2026-09-12: the `semantic: Boolean` flag threaded through
`Scala3TreePickler`'s `typeRef`/`appliedType` family (+ `SEMANTIC_APPLIED_TYPE_TAG = 161`), flipped `true`
at exactly three call sites (`identTpt`, `classLevelTypeParam`'s `TYPEBOUNDS`, `selfAwareCtorParamTpt`'s
applied branch) — the single `src/main` edit this whole phase authorizes, confirmed via
`git status --porcelain`. `:kettle-tasty-emitter:test` 53c/437t/0f (pre-Task-3) / 54c/438t/0f (post-Task-3,
exactly `+1`/`+1` for this plan's own `A1ClassLevelFBoundShapeAcceptanceTest` pin), `UNEXPECTED: 0` both
times. `A1FixtureProofTest` 4/4 GREEN and the `RoutingHttpHandler` probe GREEN, `scala.MatchError: 162`
measurably ABSENT in every regenerated transcript. `Http4kConsumerProofTest`'s pre-existing, byte-unchanged
Wildcard-execution block newly fails post-fix (an `AssertionFailedError` on a stale-default `toString`, not
the `IncompatibleClassChangeError` originally predicted — same underlying, already-routed, out-of-scope
defect), captured verbatim and handed to 34.1-04, not fixed here. `Sorter`'s cyclic-reference gap pinned
with real evidence (`[E046] Cyclic Error` now replaces the old `MatchError: 162`), routed to v1.5 by name.
A1FIX-01/02 still unticked (only 34.1-08 may tick them). 34.1-03 (post-fix downstream repair I) COMPLETE
2026-09-12: the full `:kettle-testkit:test --rerun-tasks` sweep against 34.1-02's HEAD (814a0dd), read from
real JUnit XML (45c/222t/4f/0e, `+1c/+5t` vs Phase 34's own closing baseline, exactly matching 34.1-01's two
additive tests), yielded `evidence/34.1-03-testkit-sweep-scala-3.8.4.txt` — a 4-entry `FAILURE INVENTORY`
(`UNEXPECTED COUNT: 0`) classifying `Http4kConsumerProofTest`'s Wildcard block and
`RequestBodyConsumerProofTest`'s two MediaType-blocker methods `PREDICTED-PIN-FLIP`/handed untouched to
34.1-04, and `ValueClassConsumerProofTest`'s `AppliedIntRepo` method `THIS-PLAN`. `AppliedIntRepo` flipped
REFUSED→FIXED with real JVM execution RECORDED not hard-asserted — measured
`java.lang.NoSuchMethodError: 'int kettle.reach.AppliedIntRepo.of()'`, a new, named generic-bridge boxing
defect exactly matching 34.1-RESEARCH.md's own reference-diagnosis prediction, routed to 34.1-06.
`FidelityReachProofTest`'s generic-supertype delegation bar (`IntRepo by GRepo of Int`) resolved as Case A
after fixing a masked, unrelated `Integer`/`Int` typo in its own embedded probe (the original
`scala.MatchError: 162` crash had always hidden it) — flipped the same way, real JVM execution recorded
cleanly (returns `7`). Final confirmation sweep: exactly 3 `:kettle-testkit:test` failures remain
(`Http4kConsumerProofTest` x1, `RequestBodyConsumerProofTest` x2), precisely the set 34.1-04 owns. Zero
`src/main` changes; `reachFixture`'s `AppliedIntRepo` comment corrected (comment-only, byte-identical
declaration); A1FIX-01/02 still unticked. 34.1-04 (post-fix downstream repair II + SC2's rung-3
re-verification) COMPLETE 2026-09-12: `RequestBodyConsumerProofTest` method 5 (renamed) implements both
genuinely-abstract members of the real `okhttp3.RequestBody` (Rule 1 auto-fix — the original probe only
overrode `writeTo`, masked pre-fix by the MediaType/162 crash) and hard-asserts the real subclass now
COMPILES — ABSTRACT-02's real-library RED/GREEN bar, blocked since Phase 32, green for the first time; method
6 re-pinned by REASON (a genuine "needs to be abstract" diagnostic, `MatchError: 162` confirmed ABSENT).
`Http4kConsumerProofTest`'s Wildcard block: the compile half is now hard-asserted (`assertTrue`/`assertFalse`
on `wildcardResult.success`/`hasMatchError162`), the prior hard `assertEquals("Wildcard", ...)` replaced with
a `runCatching`-wrapped recorded execution — the real measured symptom is an `AssertionFailedError` on a
stale-default `toString`, NOT the `IncompatibleClassChangeError` `34.1-RESEARCH.md`'s Pitfall 2 originally
predicted (both named in the rewritten commentary). `OkHttpConsumerProofTest`'s Handshake marker hard-asserted
ABSENT (was record-not-assert), compile/execution promoted from conditional to unconditional (34.1-03's sweep
measured both succeeding). `evidence/34.1-04-rung3-real-libraries-scala-3.8.4.txt` — five `## Verdict`
sections (Handshake/MediaType/RoutingHttpHandler PASS, Wildcard PARTIAL, Sorter NOT FIXED/out-of-scope), each
quoting real committed evidence verbatim, plus a RESIDUALS ROUTED FORWARD list (Wildcard's JVM
`IncompatibleClassChangeError`-vs-`AssertionFailedError` finding, Sorter's cyclic-reference gap, the Lens
`owner=null` bug, `FBOUNDED_METHOD_TYPE_PARAMETER`, Phase 33's two cross-facade findings, Phase 34's
`Status`/`Response` companion-backing findings, `okio.ByteString`, and `AppliedIntRepo`'s generic-bridge
`NoSuchMethodError`) for 34.1-06 to transcribe. Full `:kettle-testkit:test --rerun-tasks`: BUILD SUCCESSFUL,
45c/222t/0f — FULLY GREEN for the first time since 34.1-02 landed, `+1c/+5t` vs Phase 34's own closing
baseline, exactly matching 34.1-01's additive tests. Zero `src/main` changes; A1FIX-01/02 still unticked (only
34.1-08 may tick them). A genuinely 4th A1-family call site (`classParentApply`, a class's own superclass
constructor-call applied type) was discovered via real measurement during the original 34.1-05 DSL-swap
plan's first execution attempt — merely `import org.http4k.routing.{bind, routes}` still crashed with
`scala.MatchError: 162`, since 34.1-02's fix never touched this 4th call site. The coordinator escalated to
the user, who chose to extend the fix (rather than defer A1FIX-02 or narrow its scope); a new plan 34.1-05
was inserted for the follow-up fix, and the original DSL-swap plan was renumbered 34.1-05 → 34.1-06 (with
34.1-06/07 shifting to 34.1-07/08). Phase 34.1 grew from 7 to 8 plans. 34.1-05 (the `classParentApply`
follow-up fix) COMPLETE 2026-09-12: the 4th and final A1FIX-01 call site flipped `semantic = true`, byte-
verified against the real, unmodified `RoutingHttpHandler.tasty` (a controlled hex-diff confirms exactly the
two bytes `constructorApply`'s own doubled `typeTree` write produces flip `0xA2`→`0xA1`, nothing else);
`:kettle-tasty-emitter:test` 54c/438t/0f, `UNEXPECTED: 0`; real, exhaustive measurement found the plan's own
prescribed DSL-import crash reproduction does not hold in `kettle-testkit`'s isolated derivation harness (masked
identically pre/post-fix by a separate, already-routed `kotlin.Array<T>` gap on
`routes(RoutingHttpHandler...)`'s vararg overload) — recorded, not asserted, as evidence for 34.1-06.
34.1-06 (A1FIX-02's swap) COMPLETE 2026-09-12: `EventApi.handler` rewritten on the real `org.http4k.routing`
`bind`/`PathMethod.to` DSL (four routes, lens-free `path` param), reversing `34-ROUTING-SPIKE.md`'s
`VERDICT: RED`. The real end-to-end sbt run needed several stale sbt/Kettle derivation caches cleared (`target/`,
`~/.kettle/consumer-cache`) before the classParentApply fix was actually reached — confirmed via a
direct byte check of the freshly-derived `RoutingHttpHandler.tasty` (tag 161, not 162) once caches were fresh.
Hit exactly the separate, already-known, already-routed-to-v1.5 `kotlin.Array<T>` gap 34.1-05 flagged, on
`routes(vararg ...)`'s two vararg overloads — routed around at the call-site level (`HttpKt`'s third,
non-vararg `routes(java.util.List<RoutingHttpHandler>)` overload, called fully qualified) rather than fixed,
per this plan's own allowed route-around provision; `router.invoke(req)`, not `router(req)` (Kotlin `invoke`,
not Scala `apply`). `verify.sh` extended with a seventh, DSL-exclusive fragment. Real `./run.sh` BUILD
SUCCESSFUL and real `./verify.sh` exit 0, both captured; zero Kettle `src/main` changes; A1FIX-01/02 still
unticked (only 34.1-08 may tick them). 34.1-07 (documentation) COMPLETE 2026-09-12: README's "What this
found" moves the A1 family to Fixed (v1.4) with the Lens/Wildcard-JVM/Sorter qualifications named precisely;
`post-v1.4-candidates.md` Thread 2 restructured around the now-fixed tag family with the Lens `owner = null`
bug split into new Thread 2b; `unsupported-construct-triage.md` § A1 split (FBOUNDED_METHOD_TYPE_PARAMETER
and the Lens bug each get their own new bucket, A7/A6; three new still-open entries A8/A9/A10 for
Wildcard-JVM, Sorter, and AppliedIntRepo's NoSuchMethodError). Zero code changes anywhere; A1FIX-01/02 still
unticked (only 34.1-08 may tick them). 34.1-08 (closing plan) COMPLETE 2026-09-12: full blanket both-legs
engine gate -- default leg 224c/1614t/0f (`+2c/+7t` vs Phase 34's own closing baseline, fully attributed by
name to `A1ClassLevelFBoundShapeAcceptanceTest` and `A1FixtureProofTest`/`Http4kConsumerProofTest`'s two new
methods, `UNATTRIBUTED DELTAS: 0`); LTS leg 224c/1614t/0f/3-skip (identical totals to the default leg,
differing only by the pre-existing `ExtensionAmbiguityAcceptanceTest` skips); Gradle-plugin transform
regression subset 10c/30t/0f, exact match to every prior phase. Frozen boundary re-derived against git-log
anchor `6bc4a13` (parent of Phase 34.1's own first commit) over the FULL 34.1-01-through-34.1-08 range:
exactly ONE `src/main` file changed repository-wide across the whole phase (`Scala3TreePickler.kt`, edited
twice by 34.1-02 and 34.1-05, net effect still one file); one unrelated, already-merged, pre-planning CI
guard fix (`.github/workflows/ci.yml`, commit `8c84a76`, dated before this phase's own planning commit)
fully diagnosed as NOT a scope violation by any 34.1 plan. Wrote `34.1-GATE-EVIDENCE.md` -- five
`## Verdict: PASS` sections (SC1-SC5) each quoting real committed evidence verbatim, a Frozen boundary
section, and a Residuals routed forward list confirming zero new (sixth) v1.4 engine gap found this phase.
Hand-edited `REQUIREMENTS.md` (A1FIX-01/A1FIX-02 ticked Validated with measured notes, Traceability rows
updated, Coverage 13/15 Validated / 2/15 Pending, a new dated closing paragraph), `ROADMAP.md` (this file --
Phase 34.1 `[x]` complete with a real 34.1-08 outcome, Progress row 8/8 Complete, top-of-file/v1.4-summary
status lines brought current through Phase 34.1), and `STATE.md` -- all hand-edited, re-read to confirm
frontmatter parses; no `gsd-tools` state-mutating subcommand invoked anywhere. A1FIX-01/A1FIX-02 are the ONLY
requirement IDs this phase ticks. **Validated: 13/15 requirements; Pending: SCALA39-01/02 (Phase 35).**
Phase 35 (Scala 3.9 LTS Matrix Bump) subsequently CLOSED 2026-09-12 via its own 35-06 closing plan: a full
blanket both-legs re-gate on the new 3.9.0/3.3.8 matrix (default leg 224c/1614t/0f, exact match to Phase
34.1's own closing baseline; LTS leg 224c/1614t/0f/3-skip, identical), ZERO Kettle engine `src/main` files
changed repository-wide across the whole phase (all 10 modules byte-unchanged, stricter than Phase 34.1's own
"exactly one" result), a real Arrow rung-3 proof on real scalac 3.9.0, and zero residuals found that
reproduce only on Scala 3.9.0 (`35-GATE-EVIDENCE.md`). **v1.4 "Engine Hardening" SHIPPED 2026-09-12: 15/15
requirements Validated, 0 Pending.** Milestone audit PASSED (`.planning/v1.4-MILESTONE-AUDIT.md`): 15/15
requirements Validated across 3 independent sources, 7/7 phases independently goal-backward verified, zero
critical gaps, zero orphaned requirements, zero broken E2E flows. Archived to
`.planning/milestones/v1.4-ROADMAP.md` / `v1.4-REQUIREMENTS.md`.

**v1.5 "Engine Gap Closure" SHIPPED 2026-09-17: 7/7 phases, 39/39 plans complete, 8/9 requirements
Validated, EXAMPLE-02 left honestly Pending (measured 3/5 ROADMAP criteria, not forced).** Milestone audit
(`.planning/milestones/v1.5-MILESTONE-AUDIT.md`) status `tech_debt` — no critical blockers, all 7 phases
independently verified (including a retroactive `VERIFICATION.md` backfill for Phase 38), zero broken
cross-phase flows, zero undisclosed regressions. Two new, unassigned engine findings from Phase 41's own
Wave-0 spike (`Path$.of(...)`'s `NoSuchMethodError`, the `json(WsMessage$Companion)` completion crash)
surfaced for the next milestone's scoping rather than silently absorbed. Archived to
`.planning/milestones/v1.5-ROADMAP.md` / `v1.5-REQUIREMENTS.md` / `v1.5-MILESTONE-AUDIT.md`. (Staleness fix, 2026-09-16:
this line previously read "5/6 phases, 30 plans complete", stale since before
Phase 40's gap-closure wave and Phase 40.1's insertion both landed — corrected here per this closing plan's
own Rule-1 staleness-check instruction, matching plan 37-07's own precedent for fixing a contradicting
summary line rather than treating it as scope creep.) Phase 36 (Per-Unit Derivation Robustness) CLOSED
2026-09-12: ROBUST-01 Validated, full blanket gate green (`:kettle-consumer:check` 24/24 fresh,
`:kettle-testkit:test` 223/223, 0 failures), frozen boundary honored (only `kettle-consumer`
`DerivedJarAssembler.kt` changed) — see `36-GATE-EVIDENCE.md`. Phase 37 (Lens & F-Bound Erasure Fixes)
CLOSED 2026-09-13 via its own 37-07 closing plan: LENS-01 + FBOUND-01 Validated, full blanket gate green
on both Scala 3 matrix legs (default: 255c/1690t/0f; LTS 3.3.8: 204c/1396t/0f/3 pre-existing skips, both
across the same 5-command module-scoped gate, default leg also swept via the root `check` whole-build
task), frozen boundary honored (six `src/main` files — the five expected plus 37-06's own
plan-authorized `Scala3TypeMapping.kt` BUILTINS row, named explicitly) — see `37-GATE-EVIDENCE.md`. One
success criterion (SC2, real-JVM execution of the Lens API) closed honestly `PARTIAL`: the compile-time
rung is fully proven on both matrix legs, but real execution is blocked by two named, non-LENS-01/
FBOUND-01 gaps (an unnamed `Query$` module-facade supertype-backing defect, and COMPANION-02) carried
forward to Phase 38/41 rather than absorbed into Phase 37's own scope. Phase 38 (Companion-Surface
Backing) CLOSED 2026-09-14 via its own 38-06 closing plan: COMPANION-01 + COMPANION-02 Validated, full
blanket gate green on both Scala 3 matrix legs (default leg resolved 3.9.0: 260c/1724t/0f across 8
commands including the root `check` sweep; LTS 3.3.8: 260c/1724t/0f/3 pre-existing skips, the identical
`ExtensionAmbiguityAcceptanceTest` set Phase 37 already recorded), frozen boundary honored (seven
`src/main` files, identical to the plan's own pre-stated expected shape — three beyond ROADMAP's own
narrower two-module expectation, named explicitly) — see `38-GATE-EVIDENCE.md`. All four ROADMAP Phase 38
success criteria PASS outright (no PARTIAL this time); one of Phase 37's own two named SC2 Rung-D blockers
(COMPANION-02) is now discharged, the other (`Query$`) remains open, routed to Phase 41 —
`37-GATE-EVIDENCE.md` itself left untouched, the discharge recorded in Phase 38's own gate document and in
plan 38-05's test KDoc instead. Phase 39 (Default-Parameter Bridge Exposure) CLOSED 2026-09-16 via its own
39-04 closing plan: DEFAULTBRIDGE-01 Validated, four PASS verdicts (SC1-SC4) citing plans 39-01/39-02/39-03's
own already-committed task-level evidence — real `kotlinx-datetime-jvm:0.8.0` `atStartOfDayIn`/`toInstant`
callable without constructing `OverloadMarker`, both Scala 3 matrix legs, zero regression to the v1.1
DEFARG-01/02/03 mechanism — see `39-GATE-EVIDENCE.md`. Unlike every prior v1.5 closing plan, Phase 39's own
full blanket-gate re-sweep was explicitly DEFERRED to a milestone-end v1.5 full rerun (covering Phases
39/40/41 together) per direct user instruction mid-session, logged in `deferred-items.md`'s own third entry
— DEFAULTBRIDGE-01's own acceptance bar stands on already-committed, independently-green task-level evidence
instead. **Discharged 2026-09-17 by plan 41-05**: both legs green, 268 classes/1800 tests/0 failures/0
errors (3.3.8 leg's 3 pre-existing skips matching Phase 37's own baseline exactly) — see
`.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-05-blanket-gate-scala-default.txt`
and `.../evidence/41-05-blanket-gate-scala-3.3.8.txt`. Frozen boundary: FOUR `src/main` files carry DEFAULTBRIDGE-01's
own semantic logic (`KotlinToScala3Mapper.kt`/`RuntimeBackingSpec.kt`/`DefaultForwarderRuntimeBacking.kt`, the plan's
own
three-file expectation, plus `OperatorAliasRuntimeBacking.kt`, an exhaustiveness-only auto-fix beyond it),
commit-level attributed against a much wider raw `git diff` caused by an unrelated, concurrent,
user-authorized repo-wide cleanup wave (ktlint reformatting, a new `kettle-util` module, comment stripping)
landing during this phase's own execution window — already disclosed by 39-02/39-03-SUMMARY.md at the time.
Two carried-forward findings named and routed to Phase 41/future (the class/object-member
extension-function-with-default shape; the `invoke$default`/`jvmMethodName` bonus fix). **Validated: 6/8
requirements (ROBUST-01, LENS-01, FBOUND-01, COMPANION-01, COMPANION-02, DEFAULTBRIDGE-01); Pending:
EXAMPLE-02 (Phase 41) — VARARG-01 now Validated too, see below.** Phase 40 (Generic-Array Vararg Support) CLOSED
2026-09-16 via
its own 40-07 closing plan: plan 40-01 (foundational spike + permanent `varargFixture` infrastructure)
measured 40-RESEARCH.md's Open Question 1 by real compile + real JVM execution and returned `VERDICT: C` —
the naive `scala.<repeated>[T]`-pickling approach this phase's own plans 40-04 through 40-07 were originally
written against does NOT produce a working call site (dotc erases it to `scala.collection.immutable.Seq`,
not a raw array, and the callee classfile's own `ACC_VARARGS` bit makes no difference). Plan 40-02 (generalized
`kotlin.Array<T>` representability in `Scala3TypeMapping`) proceeded as originally written,
unaffected by `VERDICT: C` — 40-SPIKE-FINDINGS.md explicitly confirms this mapping fix is real and
independently useful regardless of the vararg-pickling approach's own re-scope. Plan 40-03
(`KValueParam.varargElementType` extraction plumbing, orthogonal to `VERDICT: C`'s downstream TASTY-erasure
question) landed both frontends' symmetric fact-plumbing with zero `kettle-mapper`/`kettle-tasty-emitter`
change. Plan 40-04 (`scala.<repeated>[T]` pickling + mapper last-parameter marking, re-planned against
`VERDICT: C`/PLAN B — see 810f7dbf) landed the TASTY-side half of PLAN B: the pickled type and the real host
descriptor type now deliberately diverge for a repeated parameter, proven to TYPECHECK Scala 3's `T*` call
syntax through a real scalac (compile-only, per `VERDICT: C` — execution is plan 40-05's own proof bar).
Plan 40-05 (forwarder Seq->Array bridge + synthetic rung-3 GREEN proof, re-planned against `VERDICT: C`/PLAN
B) landed the runtime half: the module-facade forwarder DECLARES the Seq-shaped descriptor dotc actually
calls with and converts it to the real array inside its own body before invoking kotlinc's unchanged method,
proven end to end (derive, real `-Werror` `T*` compile, real JVM execution returning 3/2/2/4) on both Scala 3
matrix legs; an overload-collision fallback reverts both forwarders to their array descriptors when
Seq-shaping would collapse two same-named vararg overloads (the exact `RoutingHttpHandler`/`Pair` shape
SC1/SC2 target) onto one descriptor. Plan 40-06 (real http4k `routes(vararg ...)` proof) measured that
collision fires for real: SC1/SC2 rendered PARTIAL — real `T*`/spread syntax COMPILES against real,
unmodified `http4k-core:6.58.0.0` (dotc trusts the `.tasty` `<repeated>[T]` signature) but real JVM execution
throws `NoSuchMethodError`, because the TASTY pickler (40-04) is not coordinated with the emitter's later
collision decision (40-05) — a genuine, previously-unmeasured, VARARG-01-owned residual, named and routed in
`.planning/phases/40-generic-array-vararg-support/deferred-items.md`. SC3 (both matrix legs green) and SC4 (zero
pre-existing assertion weakened) both PASS. Plan 40-07 (closing) rendered all four success criteria in
`40-GATE-EVIDENCE.md`, commit-attributed the frozen boundary to 11 `src/main` files (exactly matching this
phase's own post-re-scope expectation, zero unexplained divergence), and made the closing bookkeeping call:
**`VARARG-01` is LEFT `[ ]`/Pending** in `REQUIREMENTS.md`, not ticked — SC1/SC2's own measured PARTIAL
defeats the requirement's own literal acceptance bar ("confirmed fixed against real `routes(vararg ...)`"),
so a real, measured mechanism (the Seq→Array forwarder bridge, proven working end-to-end for the
non-colliding case) plus an honest, precisely root-caused blocker is recorded instead of a false tick — the
first v1.5 closing plan to leave its own requirement open by design given a measured PARTIAL. The
`routes`-overload collision blocker's follow-up (`@targetName`-based JVM-name disambiguation of same-erasure
repeated-parameter overloads) is named and routed to a future phase, with a direct, disclosed consequence
for Phase 41: Phase 41's own SC3 needs real `routes(vararg ...)` working with zero workarounds, which cannot
close until this follow-up lands (or Phase 41's own scope is explicitly renegotiated). See
`.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md` and
`.planning/phases/40-generic-array-vararg-support/40-07-SUMMARY.md`.

**Gap-closure wave (plans 40-08..40-11) CLOSED 2026-09-16, VARARG-01 now Validated.** The follow-up named
above was built and proven in four plans: 40-08 (SPIKE) measured `@targetName`-based JVM-name
disambiguation works across separate compilation, real scalac, real JVM, both matrix legs; 40-09 built the
TASTY-emission half (`VarargOverloadDisambiguation` + `Scala3TreePickler`'s real
`@scala.annotation.targetName` annotation); 40-10 built the runtime-backing half (`RuntimeBackingSpec.facadeForwarders`
naming a colliding forwarder from that same shared decision instead
of reverting it), proven end to end on a permanent synthetic fixture; 40-11 (closing) re-ran plan 40-06's
own real-http4k SC1/SC2 tests, flipped from record-only to hard-asserted execution: the derived
`org/http4k/routing/Http$package$` facade now declares `routes$vararg$RoutingHttpHandler`/
`routes$vararg$Pair` (both Seq-shaped, collision diagnostic absent), and real JVM execution of both real
http4k overloads returns the correctly Seq-to-array-bridged route-list size (`2`/`3`), zero
`NoSuchMethodError`, both Scala 3 matrix legs. **`VARARG-01` is now ticked `[x]`/Validated** in
`REQUIREMENTS.md` — `40-GATE-EVIDENCE.md` gained a "Gap closure" section re-rendering SC1/SC2 as PASS
without rewriting the original honest PARTIAL rendering. Frozen boundary for the whole gap-closure wave:
exactly THREE `src/main` files (`VarargOverloadDisambiguation.kt` new, `Scala3TreePickler.kt`,
`RuntimeBackingSpec.kt`), commit-attributed and re-confirmed present in `HEAD` verbatim. Two new findings
were surfaced and deliberately NOT fixed (out of this wave's own scope, both named in `deferred-items.md`):
a separate, non-VARARG-01 `IncompatibleClassChangeError` reading `.status` off a value returned through
`RoutingHandler<R,F,Self>.invoke(Request): R`'s own generic return type (a `RoutingHandler` generics
question, unrelated to `@targetName` disambiguation), and a pre-existing `TargetNameSpikeTest` flake (added by plan
40-08, untouched by 40-11) that surfaces only when `:kettle-tasty-emitter:test` and
`:kettle-testkit:test` run in the SAME Gradle invocation — a `DerivedTastyLoadSweep` lazy-singleton
cross-task JVM-sharing hazard, confirmed unrelated to the vararg mechanism (passes 100% of the time in
isolation or when either module runs alone). Phase 41's own SC3 dependency is now UNBLOCKED for the
`routes(vararg ...)` shape specifically — see Phase 41's own "Phase 40 dependency status" note above. See
`.planning/phases/40-generic-array-vararg-support/40-11-SUMMARY.md`.

**Phase 40.1 (Query$ Facade Supertype Fix, INSERTED) CLOSED 2026-09-16, all 4 plans, same continuous session
as Phase 40's own close.** Plan 40.1-01 (mechanism half, TDD) added `ClassFileEditor.SuperCtorArg` and
`moduleClass`'s `superInitArgs` parameter — real N-argument `super(...)` emission, every argument read off
the real host singleton via `GETSTATIC INSTANCE` plus a real getter or `access$get*$p` bridge, proven against
a synthetic fixture reproducing `Query`/`BiDiLensSpec`'s exact shape. Plan 40.1-02 (decision half, TDD) added
`resolveSuperInit`'s third, getter-sourced tier (precedence marker > plain `()V` > getter-sourced >
`java.lang.Object`), all-or-nothing per constructor — an ambiguous or unmatched parameter declines the whole
tier rather than fabricating a value. Plan 40.1-03 (real acceptance) measured the derived
`org/http4k/lens/Query$.class` against the real, unmodified `http4k-core:6.58.0.0` jar: `super_class` is now
`org/http4k/lens/BiDiLensSpec` (37-04's own pre-fix baseline was `java/lang/Object`), and a real Scala 3
consumer's `LensSpecKt.string(Query).required(...).meta.location` executes on a real JVM returning the real,
kotlinc-baked `"query"` string — both matrix legs — with zero regression to the real Arrow `None`/`Option`
marker-ctor path or the COMPANION-01/02 real-http4k pins. Plan 40.1-04 (closing) rendered all three ROADMAP
success criteria `PASS` (no `PARTIAL` to gate against) in `40.1-GATE-EVIDENCE.md`, commit-attributed the
frozen boundary to exactly TWO `src/main` files (`ClassFileEditor.kt`, `ModuleFacadeRuntimeBacking.kt` — one
beyond this phase's own one-file planning-time expectation, matching `40.1-RESEARCH.md`'s own prediction),
and ticked **`QUERYFACADE-01` Validated** in `REQUIREMENTS.md`. Phase 41's own SC5 dependency on this
specific `Query$` defect is now discharged — see Phase 41's own "Phase 40.1 dependency status" note above.
See `.planning/phases/40.1-query-facade-supertype-fix/40.1-GATE-EVIDENCE.md` and
`.planning/phases/40.1-query-facade-supertype-fix/40.1-04-SUMMARY.md`.

"Engine Gap Closure" — 9/9 requirements
mapped across Phases 36-41 (ROBUST-01 → 36; LENS-01 + FBOUND-01 → 37; COMPANION-01 + COMPANION-02 → 38;
DEFAULTBRIDGE-01 → 39; VARARG-01 → 40; QUERYFACADE-01 → 40.1 (inserted after Phase 40 planning, per 37-04's
own finding that Phase 41's own frozen boundary could not fix an engine defect itself); EXAMPLE-02 → 41),
zero orphaned requirements. Sequencing follows the user's own pre-discussed grouping: Phase 36 (small,
robustness-only) lands first to de-risk every phase below by turning a throwing unit into a graceful skip
instead of an aborted whole-jar derivation; Phase 37 batches the two generics/erasure findings sharing
`Scala3TreePickler`/`JvmErasure`-adjacent territory (per `unsupported-construct-triage.md` buckets A6/A7);
Phase 38 batches the two companion-surface backing gaps suspected to share one root cause (bucket A5);
Phases 39 and 40 are each their own independent root-cause investigation (kotlinx-datetime-adjacent Thread
6b; http4k-routing-adjacent Open Question 1); Phase 40.1 is a single urgent root-cause investigation inserted
ahead of Phase 41 specifically because Phase 41's own frozen boundary (examples-only) could not fix the
engine defect it depends on; Phase 41 is the milestone's closing acceptance phase, depending on all five fix
phases (37, 38, 39, 40, 40.1), matching v1.4 Phase 34's own real-library milestone-acceptance precedent. No
requirement mapped to more than one phase; A8 (`Wildcard` stale `toString`), A9 (`Sorter` cyclic-reference),
A10 (`AppliedIntRepo` `NoSuchMethodError`), `METALS-01`, `kettle-runtime`, and comment de-slop remain
explicitly deferred, tracked in PROJECT.md and `.planning/research/post-v1.4-candidates.md` /
`unsupported-construct-triage.md`.

**v1.6 "Docs & Test Speed" roadmap drafted 2026-09-17: 5 phases (42-46), extended 2026-09-22 to 7 phases (42-48) by the
milestone audit, 11/11 requirements mapped** (DOCS-01/02/03 → 42; DOCS-04/05 → 43;
SPEED-01/02 → 44; SPEED-03 → 45; SPEED-06 → 46; SPEED-04 → 47; SPEED-05 → 48), zero orphaned requirements.
Two independent, parallel tracks per this milestone's own design: Documentation (Phases 42-43, sequential —
Phase 43's grounded audit builds on Phase 42's refreshed module inventory) and Test Suite Speed (Phases 44-48 — 44/45
sequential within the track to avoid concurrent `build.gradle.kts` edits, 46 fully
parallel since it touches only one canary-gated `kettle-testkit` test class, and 47/48 added as dedicated
gap-closure phases for the two requirements Phase 45 left Pending). SPEED-06 kept as its own dedicated
phase, deliberately separated from SPEED-01/02/04/05's much lower-risk, mechanical changes, per the v1.5
test-speed research's own recommendation that any `dotc` `Context`-reuse spike be canary-gated and scoped to
a single test class, never a repo-wide default. **Status as of 2026-09-22: SIX phases are CLOSED (42, 43,
44, 45, 46, 47 — 21/21 plans complete) and one remains open (48, 4 plans planned).** The Documentation
track (42-43) closed with DOCS-01..05 all Validated. Phase 46 closed 2026-09-22 having done exactly what a
spike is for: the `ContextBase`-reuse mechanism was built, measured at 5.06x/5.79x faster per compile on the
two Scala legs, and then REFUSED — both canaries went RED under reuse on both legs with dotc's own
`[E007] Found: (Int, String) / Required: Int` on record, so `46-VERDICT.md` records `## Verdict: NO-GO`,
nothing was adopted, `ScalaOracle.kt` is byte-unchanged and the mechanism is explicitly NOT applied
repo-wide (see `46-GATE-EVIDENCE.md`'s `## Bookkeeping call`). A well-evidenced NO-GO was named in advance
as an acceptable, complete outcome for that phase, and that is what it produced.

Phase 47 (JUnit5 Parallel Wall-Clock Gap Closure) closed 2026-09-22 and moved SPEED-04 from Pending to
Validated — 10/11 requirements Validated, 1/11 Pending. It closed its gap by measurement alone, changing no
repo file at all (`SCOPE-NON-PLANNING-FILES-CHANGED: 0`): Phase 45's blocking `PARALLEL-SPEEDUP-RATIO: 0.95`
is now measured to be an artifact of the JVM's architecture COMBINED WITH Gradle's own project-level
parallelism, not the JVM architecture alone. The same byte-identical configuration measures
`CONTROL-ISOLATED-SPEEDUP-RATIO: 0.939` on the auto-detected x86_64-under-Rosetta JDK and
`NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143` on a native aarch64 JDK 21 with `--no-parallel`
(`ARCH-RATIO-FLIPS: yes`, N=9 per leg, zero sample overlap, both validity guards held) — but under this
repo's own default `org.gradle.parallel=true`, the JDK swap alone only reaches
`P45-COMPARABLE-SPEEDUP-RATIO: 0.964`, still a slowdown. With
`REPEAT-GREEN-RUNS: 5` / `REPEAT-NEW-FLAKES: 0` at Phase 45's own flake bar. The tick is published with its
limits attached rather than as a blanket claim: the absolute saving is 0.198 s,
`CEILING-FIXED-COST-FRACTION: 0.658` caps any scheduling lever at `CEILING-AMDAHL-MAX-RATIO: 1.356`, and
under this repo's default `org.gradle.parallel=true` the win is absorbed by Gradle's own project-level
scheduler (`P45-COMPARABLE-SPEEDUP-RATIO: 0.964`, `GRADLE-OVERLAP-START-SPREAD-MS: 52`). Measured on one
development host; not measured on CI. See `47-GATE-EVIDENCE.md` (SC1 PASS / SC2 PASS / SC3 N/A / SC4 PASS).

Phase 48 (Configuration-Cache Full-Gate Fix) closed 2026-09-23 and moved SPEED-05 from Pending to
Validated — 11/11 requirements Validated, 0/11 Pending. It found the deeper `:kettle-gradle-plugin:test`
configuration-cache incompatibility's real root cause — `kettleConsumerTool` resolving
`dev.kettle:kettle-consumer` by Maven coordinate from an execution-time-only published repo at
configuration-cache STORE time — and fixed it by deleting `kettleConsumerTool` entirely and moving the same
resolution to test-execution time via a GradleRunner-backed resolver, rather than wrapping the unserializable
`Configuration` (three such wrapping shapes had already measured failing in Phase 45). `GATE-CC-OPTIN-MODE:
flag-only` → `persistent`, surviving a real fresh-checkout no-flag `./gradlew check`; the exact both-legs
`scripts/blanket-gate.sh --configuration-cache` invocation Phase 45 failed now reaches `GATE-OVERALL: PASS`;
a byte-identical replay inside the gate's kept worktrees genuinely reused the entry on both legs. See
`48-GATE-EVIDENCE.md` (SC1 PASS / SC2 PASS / SC3 PASS / SC4 PASS).

With both gap-closure phases (47, 48) closed, the milestone audit was re-run 2026-09-23 and returned
`passed` — 11/11 requirements Validated across three independent sources, 7/7 phases independently verified,
6/6 checked cross-phase mechanisms wired correctly, zero critical gaps. The v1.6 milestone completion
lifecycle (audit → complete → cleanup) ran the same day; see
[`.planning/milestones/v1.6-ROADMAP.md`](milestones/v1.6-ROADMAP.md) and
[`.planning/milestones/v1.6-MILESTONE-AUDIT.md`](milestones/v1.6-MILESTONE-AUDIT.md) for the archived detail
this file's own `## Phases` section above now links to.

**v1.7 "Suspend Function Support" roadmap drafted 2026-09-23: 7 phases (49-55), 8/8 requirements mapped**
(SUSPEND-01 → 49; SUSPEND-06/07 → 50; SUSPEND-02 → 51; SUSPEND-03 → 52; SUSPEND-04 → 53; SUSPEND-05 → 54;
SUSPEND-08 → 55), zero orphaned requirements. Sequencing follows this project's own established
pre-construction-spike discipline (CSPIKE-01, TSPIKE-01/02, GENINFER-01, v1.6 Phase 46): Phase 49 is a
dedicated ground-truth spike settling the real compiled ABI shape, the real `COROUTINE_SUSPENDED` accessor,
and the suspend-function-TYPE scope boundary — before any mapper/pickler code exists — bundled with the
trivial, low-risk `isSuspend` detection wiring (SUSPEND-01) rather than given its own phase, per research's
own explicit note that detection is safe to fold into an adjacent phase. Phase 50 (`kettle-runtime` module —
SUSPEND-06/07 bundled, matching this project's own precedent of bundling tightly-coupled sibling
requirements in one phase, e.g. v1.5 Phase 38's COMPANION-01/02) is fully independent of the mapper/pickler
chain and only needs Phase 49's sentinel-accessor finding, so it runs immediately after the spike. Phase 51
is the milestone's highest-risk, highest-value construction phase — bundling the new union-return-type TASTY
emission, the new trailing-`using`-clause TASTY emission, the new `RuntimeBackingPass` `SUSPEND_FORWARD`
forwarder kind, and the compounding-feature ground-truth measurements (suspend+context-param,
suspend+default-arg, suspend+value-class-param) all under SUSPEND-02, since none of those sub-mechanisms has
its own requirement ID and all serve the same "matches the real compiled JVM ABI" success bar — expected to
grow plan-count as real measurement surfaces findings, matching this project's own precedent (v1.4 Phase
34.1 grew 7→8 plans, v1.5 Phase 40 ran 11 plans) rather than being artificially pre-split. Phases 52-54 are
each their own independent, already-scoped requirement (suspend extension functions, suspend class/interface
members, overloaded suspend/non-suspend pairs) building on Phase 51's locked base mechanism — measuring
composition against an unstable base would conflate two different failure sources, per this project's own
"measured, not assumed" discipline. Phase 55 is the milestone's closing acceptance phase, depending on all
six prior phases, matching v1.4 Phase 34 / v1.5 Phase 41's own real-library-acceptance precedent — its own
target-fixture decision (a purpose-built, honestly-labeled Kotlin fixture, not one of the four existing
`examples/consumer-showcase` libraries, none of which exercise `suspend fun`) was already made by explicit
user decision during requirements definition (2026-09-23), so Phase 55's own planning can proceed directly to
fixture construction rather than re-litigating the target-library question research flagged as open. No
requirement mapped to more than one phase. `COROUTINES-01`, `FLOW-01`, `SUSPENDLAMBDA-01`,
`SUSPENDOVERRIDE-01`, `SUSPENDFUTURE-01`, `SUSPENDCTX-01` remain explicitly deferred to v2, tracked in
`REQUIREMENTS.md`'s own v2 Requirements section.

**v2.0 "Deferred-to-v2 Closure" roadmap drafted 2026-09-27: 14 phases (56-69), 22/22 requirements mapped**
(RUNTIME-01/ERASURE-01 → 56; METALS-01/DELIVER-02/SCALACLI-02 → 57; DEFARG-04/EXTRACT-07/FIDELITY-15/
DOCTOR-01 → 58; BOUNDS-01 → 59; BOUNDS-02 → 60; INNER-02/VALCLASS-06 → 61; VALCLASS-03/04/05 → 62;
UNSIGNED-01 → 63; COROUTINES-02 → 65; COROUTINES-03 → 66; COROUTINES-04 → 67; COROUTINES-05 → 68;
COROUTINES-06 → 69; Phase 64 is a ground-truth spike feeding Phases 65-66, no requirement of its own — see
REQUIREMENTS.md's own "Ground-Truth Spikes" section), zero orphaned requirements. Sequencing follows this
session's own four-researcher pass (STACK/FEATURES/ARCHITECTURE/PITFALLS.md, all read directly, plus this
project's own PROJECT.md/REQUIREMENTS.md/MILESTONES.md/config.json): Phase 56 pays down the two v1.7
tech-debt items first, since COROUTINES-02..06 build directly on the exact `kettle-runtime`/
`JvmErasure.overloadKey` surface those items touch. Phase 57 batches every remaining "measure first, code
second" item (the shared multi-bound/F-bound erasure `javap` ground truth feeding Phases 59-60, plus
METALS-01's BSP-export probe, DELIVER-02's Zinc-granularity measurement, and SCALACLI-02's fresh re-check)
since none of the four requires any BOUNDS/erasure code to exist yet. Phase 58 closes four independent,
low-file-contention residuals (DEFARG-04, EXTRACT-07, FIDELITY-15, DOCTOR-01), each extending an
already-proven mechanism. Phase 58 CLOSED 2026-09-28 — 7/7 plans, all four SC PASS (DEFARG-04, EXTRACT-07,
FIDELITY-15, DOCTOR-01 all Validated via `58-GATE-EVIDENCE.md`); Phase 59 is next. Phases 59-61 sequence the shared `kettle-mapper`/`JvmErasure`/
`Scala3TreePickler` cluster architecture research found reached identically by BOUNDS-01/02, INNER-02, and
VALCLASS-06 — three separate phases, not one, to keep golden-byte-movement attribution unambiguous per the
architecture research's own file-hotspot warning (Phase 59: BOUNDS-01 + BOUNDS-02's shared method-level
erasure fix; Phase 60: BOUNDS-02's class-level `[E046]`/`TYPEREFsymbol` pickler fix, sequenced after 59 so
the two don't collide on `Scala3TreePickler.classLevelTypeParam` simultaneously; Phase 61: the two
IR-plugin-path-parity ports that share Phase 60's own pickler surface and the A1FIX-01 tag family). Phase
62 closes the value-class deep-cut (`kotlin.time.Duration`'s `Comparable` implementation, generic/
nullable/`Any`-position, nested, and `kotlin.Result` — the last with its own dedicated suspend-ABI
interaction fixture per pitfalls research); Phase 63 closes unsigned-arithmetic semantics separately, same
file region but safely parallelizable per feature research. Phases 64-69 are `COROUTINES-01`'s own
six-step sub-sequence, deliberately LAST — a mandatory ground-truth spike (suspend-lambda-parameter ABI
shape + a real Job-cancellation round-trip, the single most load-bearing unverified claim in this whole
milestone) before any construct-specific work, then the new `kettle-coroutines-runtime` sibling module (COROUTINES-02,
`kettle-runtime`'s own `checkRuntimePurity` guard untouched), the reverse-direction
`launch`/`async` bridge (COROUTINES-03), `Flow`/`FlowCollector` support (COROUTINES-04), structured
concurrency and cancellation (COROUTINES-05), and a real milestone-acceptance proof (COROUTINES-06,
closing the whole v2.0 milestone) — sequenced after every generics/erasure item above closes specifically
so COROUTINES-02..06's own new generics/erasure surface doesn't rediscover a divergence Phases 59-61
already fixed. No requirement mapped to more than one phase. Per this project's own confirmed-repeatedly
convention, no `gsd-tools` roadmap/state/requirements-mutating subcommand was used to create this roadmap —
every edit is direct Write/Edit. Phase 64 itself closed 2026-09-29 ahead of Phases 62/63 in wall-clock time
(parallel-safe per its own disjoint file scope) — this does not change the stated sequential order above;
Phase 65 still waits on Phase 62/63 closing per this project's own strict-dependency-chain discipline, not
on Phase 64 alone.
