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
than forced. **v1.2** added a third TASTY-generation path: a consumer points Kettle at an already-published,
*plain* Kotlin jar (`.class` + `kotlin-metadata-jvm`, no cooperation from the library author) and gets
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
every workaround from `examples/consumer-showcase` so its code is genuinely Kotlin-idiomatic end-to-end.

## Milestones

- ✅ **v1.0 Kotlin-to-Scala 3 TASTY Bridge** — Phases 1-10 (shipped 2026-08-28) — see
  [`.planning/milestones/v1.0-ROADMAP.md`](milestones/v1.0-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- ✅ **v1.1 Extended Kotlin Fidelity** — Phases 11-18 (SHIPPED 2026-09-04)
- ✅ **v1.2 Consumer-Side TASTY Generation** — Phases 19-24 (SHIPPED 2026-09-06)
- ✅ **v1.3 Build-Tool Delivery Beyond Gradle** — Phases 25-29 (SHIPPED 2026-09-09)
- ✅ **v1.4 Engine Hardening** — Phases 30-35 + 34.1 (SHIPPED 2026-09-12)
- 🚧 **v1.5 Engine Gap Closure** — Phases 36-41 (in progress, ROADMAP CREATED 2026-09-12)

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
- [x] Phase 16: Generic-Constructor Type Inference & F-Bounds (4/4 plans) — completed 2026-09-03 (BOUNDS-02 deferred to v2)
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
- [x] Phase 24: Arrow Plain-Jar Validation + v1.1 Fidelity Reach (7/7 plans) — completed 2026-09-06
  (CVALID-01/02 + CPARITY-06 closed here — the milestone's falsifiable acceptance bar)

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

### 🚧 v1.5 Engine Gap Closure (Phases 36-41, In Progress)

**Milestone Goal:** Fix the five real, still-open Kettle engine gaps navigated around (not fixed) in
`examples/consumer-showcase` during v1.4, plus two closely-related, already-diagnosed items from the same
generics/erasure and robustness surface — then remove every workaround from `examples/consumer-showcase`
itself so its code is genuinely Kotlin-idiomatic end-to-end, not routed around known gaps.

**Frozen-boundary expectation:** this milestone is expected to lift the frozen-engine boundary again, the same
modules v1.4 touched for similar fix work — `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
`kettle-metadata-frontend`, plus `kettle-consumer` for Phase 36's `DerivedJarAssembler` fix specifically. Phase
41 (closing acceptance) is expected to keep every Kettle engine module frozen and touch only
`examples/consumer-showcase`, matching v1.4 Phase 34's own real-library milestone-acceptance precedent.

- [x] **Phase 36: Per-Unit Derivation Robustness** - `DerivedJarAssembler`'s emit loop isolates one throwing
  unit as a located skip instead of aborting the whole jar; lands first to de-risk every phase below.
- [x] **Phase 37: Lens & F-Bound Erasure Fixes** - http4k's typed `Lens` API's `owner = null` emission bug and
  the bounded-method-type-parameter forwarder-erasure mismatch, batched (same pickler/erasure territory).
- [x] **Phase 38: Companion-Surface Backing** - `Status`'s hoisted static constants and `Response`'s
  invoke-style/`create(...)` companion factories get real, reachable classfile backing.
- [x] **Phase 39: Default-Parameter Bridge Exposure** - Kotlin's internal `$default`/`OverloadMarker`
  default-parameter convention derives a Scala-callable form instead of an uncallable internal sentinel.
- [x] **Phase 40: Generic-Array Vararg Support** - a `vararg` parameter of a generic array type
  (`kotlin.Array<T>`) is consumable from Scala using real varargs call syntax.
- [x] **Phase 41: Milestone Acceptance — Consumer-Showcase Rewrite** - `examples/consumer-showcase` uses the
  real, idiomatic API for all five original gaps, zero workarounds remaining, the milestone's closing bar.
  CLOSED 2026-09-17, SC1-3 PASS / SC4-5 PARTIAL, EXAMPLE-02 left Pending (measured, not forced).

## Phase Details

### Phase 36: Per-Unit Derivation Robustness
**Goal**: `DerivedJarAssembler.assembleFromModule`'s emit loop isolates each unit's derivation failure instead
of aborting the whole jar, so a future engine gap degrades to a graceful, located skip rather than a total
derivation failure.
**Depends on**: Nothing (first phase — lands first by explicit user decision to de-risk every phase below)
**Requirements**: ROBUST-01
**Frozen-boundary expectation**: `kettle-consumer` (`DerivedJarAssembler`)
**Success Criteria** (what must be TRUE):
  1. A unit whose derivation throws is caught per-unit and recorded as a located skip in the derivation log,
     never an aborted whole-jar failure.
  2. Every other unit in the same module still derives successfully into the completed jar despite the one
     throwing unit.
  3. A regression fixture with a deliberately throwing unit demonstrates the assembled jar contains all other
     units plus exactly one documented skip.
  4. The full `kettle-consumer` test suite (and any consuming module) passes with zero regressions.
**Plans**: 2 plans
- [x] 36-01-PLAN.md — kctfork fixture harness + RED per-unit isolation tests + the per-unit try/catch fix
  — **COMPLETE**: all 3 tasks done. Task 1 (`db00993`) wired kctfork + the fixture-jar harness. Task 2's
  original LENS-01 `LensInjector` trigger was found to no longer reach `DerivedJarAssembler`'s emission-time
  catch site (kettle-mapper's own Phase-31 `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse intercepts it
  upstream) and every OTHER currently-open v1.5 gap is likewise mapper-refused or non-crashing; re-scoped
  per 36-CONTEXT.md's own sanctioned synthetic-fault-injection fallback to a forged `@kotlin.Metadata`
  dangling type-parameter-id bound (commit `f0ee759`), reaching the identical real throw site/exception
  shape LENS-01 itself exercises. Task 3 (`5c4b0c6`) implemented the per-unit `try/catch(RuntimeException)`
  fix exactly as originally specified. Full `kettle-consumer` + `kettle-testkit` suites green, zero
  regressions. See `.planning/phases/36-per-unit-derivation-robustness/36-01-SUMMARY.md`.
- [x] 36-02-PLAN.md — full blanket gate, 36-GATE-EVIDENCE.md, ROBUST-01 tick — **COMPLETE**: full blanket
  gate green (`:kettle-consumer:check` 24/24 fresh, `:kettle-testkit:test` 223/223, 0 failures on both,
  run strictly sequentially), frozen boundary proven (only `kettle-consumer` changed), `36-GATE-EVIDENCE.md`
  written with four PASS verdicts, `ROBUST-01` ticked `[x]`/Validated. See
  `.planning/phases/36-per-unit-derivation-robustness/36-GATE-EVIDENCE.md` and
  `.planning/phases/36-per-unit-derivation-robustness/36-02-SUMMARY.md`.

### Phase 37: Lens & F-Bound Erasure Fixes
**Goal**: A method/constructor type parameter whose bound references an enclosing class type parameter no
longer throws at Kettle's emission time, and a bounded method type parameter is no longer erased to `Object`
in the module-facade forwarder's descriptor — unblocking http4k's typed `Lens` API.
**Depends on**: Phase 36
**Requirements**: LENS-01, FBOUND-01
**Frozen-boundary expectation**: `kettle-tasty-emitter` (`Scala3TreePickler`'s `defDef` →
`selfAwareConstructorLevelTypeParam` → `upperBoundTreePicked` `owner` threading; `RuntimeBackingSpec`'s
forwarder-descriptor logic), `kettle-mapper` (`JvmErasure.descriptorOf`)
**Success Criteria** (what must be TRUE):
  1. [CORRECTED 2026-09-12, Phase 36 finding] Deriving real `org.http4k.lens.{LensExtractor, LensInjector,
     BiDiLens}` no longer throws `IllegalArgumentException` at Kettle's own emission time WAS this
     criterion's original wording — Phase 36 discovered v1.4 Phase 31 already added a `kettle-mapper` refuse
     that intercepts this construct before it reaches emission, so it no longer throws today (trivially
     true, not the real gap). The corrected criterion: the enclosing-class-type-parameter-bound construct is
     ACTUALLY SUPPORTED end-to-end (real `owner` threaded into the pickler's `defDef` type-param-bound
     writing, per 37-CONTEXT.md) — not merely non-throwing — and the now-obsolete
     `ENCLOSING_CLASS_TYPE_PARAM_BOUND` mapper refuse is removed/narrowed accordingly.
  2. A Scala 3 consumer constructs and invokes http4k's typed `Lens` API (`Query.string()`, `Path.of()`,
     `Body.auto()`), compiling and executing on a real JVM.
  3. A bounded method type parameter (`fun <T : Comparable<T>> maxOf(...)`) is no longer erased to `Object` in
     the module-facade forwarder's descriptor.
  4. A consumer call to a bounded-method-type-parameter function succeeds at runtime instead of failing with a
     descriptor mismatch.
  5. Both regression fixtures and the real http4k-core re-derivation pass on both Scala 3 matrix legs.
**Plans**: 7 plans
- [x] 37-01-PLAN.md — LENS-01 engine fix: thread the real enclosing `owner` through `Scala3TreePickler.defDef`'s
  type-param-bound chain (`selfAwareConstructorLevelTypeParam`/`upperBoundTreePicked`/`andTypePicked`), with a
  RED-first real-scalac acceptance test and a golden-byte-movement audit (`UNEXPECTED: 0`) — **COMPLETE**: a
  method type parameter bounded by an enclosing class's own type parameter (http4k's
  `LensInjector<IN, OUT> { fun <R : OUT> invoke(...) }` shape) now emits real, scalac-accepted TASTY;
  `primaryConstructor`'s call site deliberately keeps `owner = null` so a class-level dangling bound still
  throws (needed by plan 37-02's re-point). Golden-byte audit: 55/441/0/0/0 post-fix vs. 54/438/0/0/0
  pre-fix, only this plan's own 3 new tests accounting for the delta. See
  `.planning/phases/37-lens-f-bound-erasure-fixes/37-01-SUMMARY.md`.
- [x] 37-02-PLAN.md — Phase 36 addendum: measurement spike + re-point `PerUnitEmissionRobustnessTest`'s
  dangling-bound trigger from the now-fixed METHOD-level path onto a CLASS-level type parameter (which
  `primaryConstructor` deliberately keeps at `owner = null`), preserving ROBUST-01's `skipped` assertions —
  **COMPLETE**: measured the predicted staleness for real (method-level trigger's `skipped` went empty
  after 37-01), spiked the CLASS-level replacement against the real pipeline (raw stack trace confirmed
  `primaryConstructor` -> `selfAwareConstructorLevelTypeParam` -> `upperBoundTreePicked` ->
  `selfAwareTypeRef` -> `typeRef`), then re-pointed the real fixture onto `LensInjector`'s own type
  parameter `IN`. All four `PerUnitEmissionRobustnessTest` cases green again (`skipped.size == 1` intact),
  whole `:kettle-consumer:test` suite green (37 tests, 0 failures/errors), zero production code touched.
  See `.planning/phases/37-lens-f-bound-erasure-fixes/37-02-SUMMARY.md`.
- [x] 37-03-PLAN.md — LENS-01 mapper half: delete the obsolete `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse and
  its dead threading, flip the four mapper refusal tests to SUPPORT assertions, and flip
  `Http4kConsumerProofTest`'s real-http4k `assertEquals` to an empty refusal set + `.tasty` presence —
  **COMPLETE**: the refuse block and its entire `enclosingClassTypeParamNames` threading mechanism (zero
  surviving readers) are fully removed from `KotlinToScala3Mapper.kt`; all 10
  `EnclosingClassTypeParamBoundRefusalTest` cases green (4 flipped to concrete `upperBound` support
  assertions, 6 negatives untouched); real, unmodified `org.http4k:http4k-core:6.58.0.0` now derives
  `org.http4k.lens.{LensExtractor, LensInjector, BiDiLens}` with an empty refusal set and all three real
  `.tasty` entries present (anti-vacuity proven). Frozen boundary honored: only `KotlinToScala3Mapper.kt`
  touched in `src/main`. See `.planning/phases/37-lens-f-bound-erasure-fixes/37-03-SUMMARY.md`.
- [x] 37-04-PLAN.md — LENS-01 rung-3: measure the reachable real-http4k Lens consumer surface rung by rung,
  then land the highest achievable rung as a permanent test on both Scala 3 matrix legs (SC2, with any
  shortfall attributed to named still-open requirement IDs) — **COMPLETE**: rungs A (bare reference), B (the
  literal `fun <R : OUT> inject(...)` LENS-01 surface), and C (SC2's literal `Query.string()`/`Path.of()` DSL
  construction) all compile `-Werror` clean, zero `enclosing class` diagnostics; rung D (real JVM execution)
  is honestly BLOCKED by two gaps neither of which is LENS-01 — an unnamed `Query$` module-facade
  supertype-backing defect (new finding, no existing requirement ID) and COMPANION-02 (`Request.create(...)`
  companion-factory bridging, Phase 38's own scope), both root-caused down to the real derived-jar bytecode.
  Permanent regression test (Rung C, anti-vacuity-guarded) green on both Scala 3 matrix legs (3.9.0 default
  and 3.3.8 LTS floor, 7/7 tests each, 0 failures/errors). Zero production code touched. See
  `.planning/phases/37-lens-f-bound-erasure-fixes/37-04-SUMMARY.md`.
- [x] 37-05-PLAN.md — FBOUND-01 engine fix: thread `typeParamBounds` through the `JvmDescriptors`/`JvmErasure`
  duplicate pair and `RuntimeBackingSpec`'s method-forwarder call site, backed by fresh `kotlinc`+`javap`
  ground truth and a second golden-byte-movement audit — **COMPLETE**: re-measured kotlinc 2.0.21 + javap
  ground truth this session (F-bound, unbounded control, ordinary-bound control, all matching
  37-RESEARCH.md verbatim); `descriptorOf`/`methodDescriptor` gain a defaulted `typeParamBounds` parameter,
  mirrored byte-for-byte in both `JvmDescriptors.kt` and `JvmErasure.kt`, with a non-recursion rule
  (`descriptorOf(bound, emptyMap())`) making self-referential-bound recursion structurally impossible.
  `RuntimeBackingSpec`'s method-forwarder call site threads the map; the three ctor-descriptor call sites
  and `JvmErasure.overloadKey` deliberately keep the empty-map default. Golden-byte audit: 55/446/0/0/0
  post-fix vs. 55/441/0/0/0 pre-fix, only this plan's own 5 new tests accounting for the delta,
  `UNEXPECTED: 0`. **Found, not fixed (flagged for 37-06):** `Scala3TypeMapping.BUILTINS` has no
  `kotlin.Comparable` -> `java.lang.Comparable` entry, so the real mapper-produced bound for
  `T : Comparable<T>` erases to `Lkotlin/Comparable;`, not the kotlinc-measured `Ljava/lang/Comparable;` --
  37-06 must resolve this before its own `FBoundAcceptanceTest` end-to-end flip can pass. See
  `.planning/phases/37-lens-f-bound-erasure-fixes/37-05-SUMMARY.md`.
- [x] 37-06-PLAN.md — FBOUND-01 mapper half: NARROW (not delete) `FBOUNDED_METHOD_TYPE_PARAMETER` to
  `remainingBounds.size > 1`, add the Wave-0 narrowing-boundary regression test, and flip
  `FBoundAcceptanceTest`'s `MaxOf` test to a real compile+execute (`maxOf[Int](3, 7) == 7`) proof —
  **COMPLETE**: landed `FBoundedMethodTypeParamNarrowingTest` (4 cases) test-first (single-bound RED
  before the fix, multi-bound-still-refused green throughout — the pin that makes this a narrowing, not a
  deletion), then narrowed the guard by adding `remainingBounds.size > 1`, with a rewritten diagnostic and
  rationale comment naming the real remaining divergence (`erasedGlb`'s lexicographic tie-break, not the
  now-false "erases to Object" claim). Resolved 37-05's flagged `Scala3TypeMapping.BUILTINS` gap
  (`kotlin.Comparable -> java.lang.Comparable`, one table row) as a plan-authorized prerequisite fix, its
  own separate commit. Flipped `FBoundAcceptanceTest`'s `MaxOf` test to a real rung-3 proof: zero `MaxOf`
  warnings, `MaxOf.tasty` emitted, no runtime-backing skip, a real Scala 3 consumer compiles
  (`maxOf[java.lang.Integer](3, 7)` — `scala.Int` is never itself `Comparable[Int]`, only boxed
  `java.lang.Integer` is, a real pre-existing Scala 3 fact confirmed by a standalone `dotc` probe,
  unrelated to Kettle) and executes on a real JVM returning `7`, on both matrix legs (3.8.4, 3.3.8), with
  the `javap`-measured real forwarder descriptor
  (`(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;`) matching kotlinc's own exactly.
  Full verification (`:kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test
  --rerun-tasks`) green: 20/237/0/0/0, 55/446/0/0/0, 77/452/0/0/0. See
  `.planning/phases/37-lens-f-bound-erasure-fixes/37-06-SUMMARY.md`.
- [x] 37-07-PLAN.md — CLOSING: full blanket gate on both Scala 3 matrix legs (strictly sequential),
  frozen-boundary proof, `37-GATE-EVIDENCE.md` with five SC verdicts, and the LENS-01 + FBOUND-01 tick —
  **COMPLETE**: full blanket gate green on both Scala 3 matrix legs (default leg, nominal "3.8.4" label,
  5 module-scoped commands + the root `check` whole-build sweep across all nine subprojects: 255
  classes/1690 tests/0 failures; LTS 3.3.8 floor, the same 5 commands: 204 classes/1396 tests/0 failures/3
  pre-existing version-gated skips), run strictly sequentially throughout. Frozen boundary proven: SIX
  `src/main` files changed — the five expected (`Scala3TreePickler.kt`, `JvmDescriptors.kt`,
  `RuntimeBackingSpec.kt`, `KotlinToScala3Mapper.kt`, `JvmErasure.kt`) plus 37-06's own plan-authorized
  `Scala3TypeMapping.kt` BUILTINS row, named explicitly rather than silently folded in.
  `37-GATE-EVIDENCE.md` renders four PASS verdicts (SC1, SC3, SC4, SC5) and one honest `PARTIAL` (SC2: the
  compile-time rung, including SC2's own named `Query.string()`/`Path.of()` construction, is fully proven
  on both matrix legs; real JVM execution is blocked by two named, non-LENS-01/FBOUND-01 gaps — an unnamed
  `Query$` module-facade supertype-backing defect, and COMPANION-02 — both carried forward to Phase 38/41
  rather than absorbed into this phase's own scope). LENS-01 and FBOUND-01 both ticked `[x]`/Validated in
  `REQUIREMENTS.md`, confirmed as the ONLY plan across the whole phase to touch that file (`git log
  --oneline <base>..HEAD -- .planning/REQUIREMENTS.md` shows exactly one commit). See
  `.planning/phases/37-lens-f-bound-erasure-fixes/37-GATE-EVIDENCE.md` and
  `.planning/phases/37-lens-f-bound-erasure-fixes/37-07-SUMMARY.md`.

### Phase 38: Companion-Surface Backing
**Goal**: Kotlin companion-surface members Kettle derives — `@JvmField`-hoisted static constants and
invoke-style companion factories — are modeled with real classfile backing reachable from Scala under their
real names, matching what actually exists in the real jar.
**Depends on**: Phase 36
**Requirements**: COMPANION-01, COMPANION-02
**Frozen-boundary expectation**: `kettle-mapper` (`KotlinToScala3Mapper`'s companion-surface derivation),
`kettle-tasty-emitter` (`CompanionClassWriter`, `ModuleFacadeRuntimeBacking`, `TastyAttributionPass`,
`RuntimeBackingSpec`)
**Success Criteria** (what must be TRUE):
  1. `Status.OK`, `Status.CREATED`, and the other `@JvmField`-hoisted static constants on real
     `org.http4k.core.Status` are reachable from Scala without a `NoSuchMethodError` at runtime.
  2. Kotlin invoke-style companion factories (`Response(status, version)`) execute at runtime instead of
     throwing `NoSuchMethodError` for their unbacked `apply(...)`.
  3. The real, correctly-backed companion factory siblings (`Response.create(...)`) are callable from Scala
     under their real name, not just the invoke-sugar form.
  4. Both fixes are confirmed against real `org.http4k.core.Status`/`Response`, real derive → real scalac
     compile → real JVM execution, both Scala 3 matrix legs.
**Plans**: 6 plans
- [x] 38-01-PLAN.md — companion fixture infrastructure: a `companionFixture` source set carrying a
  `@JvmField`-hoisted companion constant and an `@JvmName("create")`-renamed `operator fun invoke` (each with
  its own non-diverging negative control), its jar/configuration wiring into `kettle-testkit` and
  `kettle-metadata-frontend`, a Phase-38-scoped `CompanionEvidence` recorder, and the committed RED baseline
  — **COMPLETE**: `companionFixture` jar with `kettle.companion.Signal`/`Envelope`, both modules wired,
  `CompanionFixtureTest`'s ASM-based bytecode-shape pin plus the honest pre-fix RED-baseline record
  (`value create is not a member of object kettle.companion.Envelope`, 4-entry skip list). Zero production
  code touched. See `.planning/phases/38-companion-surface-backing/38-01-SUMMARY.md`.
- [x] 38-02-PLAN.md — JVM-ABI facts plumbing: wire the already-built-but-dead `JvmSignatureFacts` (Phase 20,
  zero production call sites) into `MetadataMemberExtractor`, add `KPropertyDecl.jvmGetterName`/`.jvmFieldName`
  and `KFunctionDecl.jvmMethodName`, thread them through the mapper onto `Scala3ValDef`/`Scala3DefDef`.
  No behaviour change; gated by a zero-movement golden-byte audit — **COMPLETE**: `JvmSignatureFacts` wired
  into `MetadataMemberExtractor`'s `extractProperty`/`extractFunction`; the three new fact fields threaded
  through `KotlinToScala3Mapper.mapProperty`/`mapFunction` onto the Scala3 model, inherited automatically by
  every `primary.copy(...)`-built forwarder. `MetadataModuleExtractor.kt` (the user's own live-edited file)
  needed zero changes — neither function's signature changed. Golden-byte-movement audit: only this plan's
  own new test file moved (+1 class/+4 tests in `kettle-mapper`), `kettle-tasty-emitter`/
  `kettle-compiler-plugin` byte-for-byte unmoved. Collateral Rule-1 fix: `KModuleNormalizer.kt` neutralizes
  the new fields in the IR-vs-metadata differential harness (a documented, deliberate asymmetry — the IR
  path stays at `null` defaults by design). See
  `.planning/phases/38-companion-surface-backing/38-02-SUMMARY.md`.
- [x] 38-03-PLAN.md — COMPANION-01: a new `CompanionFieldRuntimeBacking.kt` sibling in the `*RuntimeBacking`
  family emitting `GETSTATIC <outer>.<field>` for a getter-less, `@JvmField`-hoisted companion constant, its
  `RuntimeBackingSpec`/sidecar/`ModuleFacadeRuntimeBacking` wiring, and a rung-3 fixture proof on both matrix
  legs — **COMPLETE**: `CompanionFieldRuntimeBacking.verify()`/`emitBody()` emit a real, ASM-verified
  `GETSTATIC owner.field descriptor` accessor; `RuntimeBackingSpec.FieldForwarder`/`fieldForwarders` route a
  getter-less field-backed value there instead of the ordinary getter path, with no new
  `RuntimeBackingKind` (rides inside the existing `MODULE_FACADE` spec). Rung-3: `Signal.READY.code == 1`,
  `Signal.DONE.code == 2`, `Signal.PLAIN.code == 3` (negative control) execute on a real JVM, both matrix
  legs. `resolveSuperInit` (the `Query$` territory) confirmed untouched. See
  `.planning/phases/38-companion-surface-backing/38-03-SUMMARY.md`.
- [x] 38-04-PLAN.md — COMPANION-02: the mapper emits an ADDITIONAL member under the real `@JvmName` name, and
  both emitter forwarder paths (`methodForwarders`' `hostName`, `buildOperatorAlias`'s `realMethodName`)
  target the real compiled JVM name; rung-3 fixture proof on both matrix legs plus the residual-findings log
  — **COMPLETE**: `KotlinToScala3Mapper.mapFunction` gained `fn.jvmMethodName?.let { forwarders +=
  primary.copy(name = it) }`, deliberately NOT gated on `isOperator` (negative control C proves a
  non-operator divergence also gets the alternate member). `hostName`/`realMethodName` both target
  `def.jvmMethodName ?: <fallback>`. Rung-3: `Envelope("a", 1)` (invoke-sugar) and `Envelope.create("b", 2)`
  (real name) both execute; `Envelope.plainFactory("c")` (negative control) unaffected. `deferred-items.md`
  created, naming the three residual findings (1-arg `create(Status)` overload, `Query$` defect, IR-path
  asymmetry). See `.planning/phases/38-companion-surface-backing/38-04-SUMMARY.md`.
- [x] 38-05-PLAN.md — real-http4k rung-3 proof: permanent, hard-asserted `Http4kConsumerProofTest` methods for
  `Status.OK`/`Status.CREATED` and `Response(...)`/`Response.create(...)` against the real, unmodified
  `http4k-core:6.58.0.0`, real derive → real `-Werror` scalac compile → real JVM execution, both matrix legs
  — **COMPLETE**: `statusGetterSkips`/`invokeSkips` both empty against all real `Status`/`Response`/`Request`
  companion members; `Status.OK.code == 200`, `Response(Status.OK,...).status.code == 200` (invoke-sugar),
  `Response.create(Status.CREATED,...).status.code == 201` (real name) all execute on a real JVM, both
  matrix legs. Discharges COMPANION-02 as one of Phase 37's own two named SC2 Rung-D blockers (recorded in
  the LENS-01 test's own KDoc, not by editing `37-GATE-EVIDENCE.md`); the `Query$` blocker stays open. Zero
  `src/main` touched. See `.planning/phases/38-companion-surface-backing/38-05-SUMMARY.md`.
- [x] 38-06-PLAN.md — CLOSING: full blanket gate on both matrix legs, frozen-boundary proof,
  `38-GATE-EVIDENCE.md` with four SC verdicts, and the COMPANION-01 + COMPANION-02 tick in REQUIREMENTS.md
  — **COMPLETE**: full blanket gate green on both Scala 3 matrix legs (default leg resolved 3.9.0: 260
  classes/1724 tests/0 failures across 8 commands including the root `check` whole-build sweep; LTS 3.3.8
  floor: 260 classes/1724 tests/0 failures/3 pre-existing version-gated skips, matching Phase 37's own
  recorded baseline exactly), run strictly sequentially throughout. Frozen boundary proven: SEVEN `src/main`
  files, identical to the plan's own pre-stated expected shape (`KotlinToScala3Mapper.kt`,
  `RuntimeBackingSpec.kt`, `ModuleFacadeRuntimeBacking.kt` per ROADMAP's own expectation, plus
  `CompanionFieldRuntimeBacking.kt` (new sibling, 38-03), `MetadataMemberExtractor.kt`/`KotlinDecls.kt`/
  `Scala3Tree.kt` (beyond ROADMAP's own two-module expectation, 38-02) — named explicitly rather than
  silently folded in. `38-GATE-EVIDENCE.md` renders four PASS verdicts (SC1-SC4), all four carried-forward
  findings named and routed (`Query$` defect → Phase 41, 1-arg `create(Status)` overload → Phase 39, IR-path
  asymmetry → deliberate, stale evidence-dir property → unscoped future work). COMPANION-01 and COMPANION-02
  both ticked `[x]`/Validated in `REQUIREMENTS.md`, confirmed as the ONLY plan across the whole phase to
  touch that file. See `.planning/phases/38-companion-surface-backing/38-GATE-EVIDENCE.md` and
  `.planning/phases/38-companion-surface-backing/38-06-SUMMARY.md`.

### Phase 39: Default-Parameter Bridge Exposure
**Goal**: A Kotlin function using the compiler's internal `$default`/`OverloadMarker` default-parameter
overload-bridging convention derives a Scala-callable form instead of requiring an uncallable internal
sentinel parameter.
**Depends on**: Phase 36
**Requirements**: DEFAULTBRIDGE-01
**Frozen-boundary expectation**: `kettle-mapper` (`KotlinToScala3Mapper`'s default-argument derivation),
`kettle-model` (default-argument IR representation, if the bridge needs a new IR shape), `kettle-metadata-frontend`
(if `$default`/`OverloadMarker` detection needs consumer-path metadata extraction)
**Success Criteria** (what must be TRUE):
  1. A Scala caller invokes `kotlinx.datetime.TimeZoneKt.atStartOfDayIn`/`toInstant` without constructing the
     Kotlin-internal, name-mangled `OverloadMarker` sentinel.
  2. Kettle recognizes the `$default`/`OverloadMarker` bridge convention and exposes either a real default
     value or a synthesized no-marker overload.
  3. Confirmed against real `org.jetbrains.kotlinx:kotlinx-datetime-jvm`, real derive → real scalac compile →
     real JVM execution, both Scala 3 matrix legs.
  4. No regression to functions already correctly deriving default arguments via the existing v1.1
     DEFARG-01/02/03 mechanism.
**Plans**: 4 plans
- [x] 39-01-PLAN.md — emitter generalization: DefaultReceiverSource.LOAD_LEADING_PARAM, receiver-aware
  buildDefaultForwarder + emitBody slot alignment + sidecar plumbing (kettle-tasty-emitter only, unit-level
  proof, no mapper change) — **COMPLETE**: `DefaultReceiverSource` gained a fourth case, `LOAD_LEADING_PARAM`;
  correct local-slot alignment proven at the unit level against hand-built fixtures mirroring the real
  kotlinx-datetime `atStartOfDayIn$default` shape. See
  `.planning/phases/39-default-parameter-bridge-exposure/39-01-SUMMARY.md`.
- [x] 39-02-PLAN.md — mapper gate relaxation (receiverParam == null || jvmOwnerIsStatic) + a new synthetic
  defaultBridgeFixture + its own rung-3 proof, both matrix legs — **COMPLETE**: the gate relaxed to admit a
  top-level/file-facade extension function with a trailing default parameter, proven end-to-end against a new
  synthetic `defaultBridgeFixture`, zero regression to the class-member-extension-function exclusion guard.
  See `.planning/phases/39-default-parameter-bridge-exposure/39-02-SUMMARY.md`.
- [x] 39-03-PLAN.md — the milestone's own hard acceptance bar: extends the already-committed
  KotlinxDatetimeConsumerProofTest.kt with a seventh, hard-asserted method against real
  kotlinx-datetime-jvm:0.8.0, both matrix legs — **COMPLETE**: real `atStartOfDayIn`/`toInstant` proven
  callable without constructing `OverloadMarker`, real derive → real `-Werror` compile → real JVM execution,
  both Scala 3 matrix legs green. See
  `.planning/phases/39-default-parameter-bridge-exposure/39-03-SUMMARY.md`.
- [x] 39-04-PLAN.md — CLOSING: frozen-boundary proof, 39-GATE-EVIDENCE.md, DEFAULTBRIDGE-01
  tick — **COMPLETE**: four PASS verdicts (SC1-SC4) citing plans 39-01/39-02/39-03's own already-committed
  evidence; the originally-planned full blanket-gate re-sweep was explicitly deferred to a milestone-end
  v1.5 full rerun (covering Phases 39/40/41 together) per direct user instruction mid-session, logged in
  `.planning/phases/39-default-parameter-bridge-exposure/deferred-items.md`. Frozen boundary: FOUR `src/main`
  files carry DEFAULTBRIDGE-01's own semantic logic, commit-level attributed against a much wider raw diff
  caused by an unrelated, concurrent, user-authorized repo-wide cleanup wave. DEFAULTBRIDGE-01 ticked
  `[x]`/Validated in `REQUIREMENTS.md`. See
  `.planning/phases/39-default-parameter-bridge-exposure/39-GATE-EVIDENCE.md` and
  `.planning/phases/39-default-parameter-bridge-exposure/39-04-SUMMARY.md`.

### Phase 40: Generic-Array Vararg Support
**Goal**: A Kotlin `vararg` parameter of a generic array type (`kotlin.Array<T>`) is consumable from Scala
using Scala's own varargs call syntax.
**Depends on**: Phase 36
**Requirements**: VARARG-01
**Frozen-boundary expectation**: `kettle-mapper` (`Scala3TypeMapping.kt`'s `PRIMITIVE_ARRAY_ELEMENTS`/generic
array handling, per its own Open Question 1)
**Success Criteria** (what must be TRUE):
  1. A Scala consumer calls `org.http4k.routing.routes(vararg RoutingHttpHandler)` using real Scala varargs
     call syntax, not a fully-qualified non-vararg overload workaround.
  2. A Scala consumer calls `routes(vararg Pair<Method, HttpHandler>)` the same way.
  3. Confirmed against real `http4k-core`'s routing package, real derive → real scalac compile → real JVM
     execution, both Scala 3 matrix legs.
  4. No regression to non-generic-array vararg support or other routing-DSL call sites already working.
**Status (updated 2026-09-16, gap-closure wave complete):** all four success criteria now PASS. SC1/SC2 were
measured PARTIAL at first close (plans 40-01..40-07) — real `T*` syntax compiled but threw `NoSuchMethodError`
at execution due to a same-erasure overload collision — and are now PASS per the gap-closure wave (plans
40-08..40-11): `@targetName`-based JVM-name disambiguation lets both `routes(vararg RoutingHttpHandler)` and
`routes(vararg Pair<Method, HttpHandler>)` LINK and EXECUTE with real Scala `T*` syntax, both matrix legs.
See `40-GATE-EVIDENCE.md`'s "Gap closure" section.
**Frozen-boundary note (planning, 2026-09-16)**: 40-RESEARCH.md confirms the expectation above is too narrow
— `kettle-model`, both extraction frontends and `kettle-tasty-emitter` are structurally required (the
`$package` MODULE_FACADE forwarder is the real call target for a top-level Kotlin function). Sanctioned by
40-CONTEXT.md's locked "Frozen-boundary flexibility" decision; the real boundary is named in `40-GATE-EVIDENCE.md`.
**Plans**: 11 plans — 7 original plus 4 gap-closure plans (40-08..40-11), ALL COMPLETE (planned
2026-09-16 against `40-VERIFICATION.md`; see the Gap closure note below). (40-02 and 40-03 executed as originally written — 40-SPIKE-FINDINGS.md explicitly
confirms 40-02's `kotlin.Array<T> -> scala.Array[element]` mapping fix is real and independently useful
regardless of `VERDICT: C`, and 40-03's extraction plumbing is orthogonal to `VERDICT: C`'s downstream
TASTY-erasure question; 40-04..40-07 were re-planned against `VERDICT: C`/PLAN B — see 40-01's own finding
below and `40-SPIKE-FINDINGS.md`)
Plans:
- [x] 40-01-PLAN.md — SPIKE (wave 1): synthetic vararg fixture + Gradle wiring + RED baseline, then measure
      whether dotc erases a `T*` call against a TASTY-only `scala.<repeated>[T]` to a raw array or a Seq;
      writes `40-SPIKE-FINDINGS.md` with the VERDICT later plans branch on — **COMPLETE**: built the
      permanent `varargFixture` source set (`kettle.vararg.echo/echoPairs/countArray/plain/leadingVararg`)
      + Gradle wiring + `VarargEvidence`, recorded the pre-fix RED baseline (today's engine cannot even
      resolve `kotlin.Array[String]` as a TASTY type, confirmed by real dotc `-Werror` compile failure),
      then measured Open Question 1 via a throwaway, fully-reverted three-file production patch driving
      real `DerivedJarAssembler.assemble` + real `-Werror` scalac + real JVM execution across four arms.
      **VERDICT: C** — dotc erases a `scala.<repeated>[T]` parameter learned only from Kettle-written
      `.tasty` to `scala.collection.immutable.Seq`, never a raw JVM array, on every arm that reached a
      valid call site (Arms A/B), and Kettle's own forwarder classfile carrying `ACC_VARARGS` makes zero
      difference (Arm D, real `NoSuchMethodError` both times, byte-identical Seq-shaped descriptor) —
      answering Open Question 2 too. Arm C (parametrized element) is confounded by an unrelated,
      pre-existing `kotlin.Pair`-unmapped gap. The naive `<repeated>`-pickling approach this phase's plans
      were written against does NOT work; `40-SPIKE-FINDINGS.md` names PLAN B (keep TASTY-side
      `<repeated>[T]` pickling for `T*` call-site syntax, but move the array/Seq ABI bridging into
      Kettle's own already-controlled forwarder body — convert `Seq -> Array[T]` there before
      `INVOKESTATIC`-ing kotlinc's real, unmodified array-typed method) as the re-scope recommendation for
      plans 40-02..40-07. Frozen boundary proven clean across all three of this plan's own commits (`git
      diff --name-only` against every `src/main` tree empty). See
      `.planning/phases/40-generic-array-vararg-support/40-01-SUMMARY.md` and
      `.planning/phases/40-generic-array-vararg-support/40-SPIKE-FINDINGS.md`.
- [x] 40-02-PLAN.md — (wave 2) generalized `kotlin.Array<T>` representability in `Scala3TypeMapping` —
      **COMPLETE**: added a `GENERIC_ARRAY` branch to `toScala3` mapping `kotlin.Array<T>` to
      `Scala3TypeRef.array(<recursively-mapped element>)` at any position (parameter/return/field/type
      argument), plus a matching arity guard in `unrepresentableConstruct`/`unrepresentableReason` refusing
      any `kotlin.Array` reference that does not carry exactly one type argument, reusing the existing,
      previously-unused `UnsupportedConstruct.APPLIED_GENERIC_TYPE` category rather than adding a new enum
      row. `JvmDescriptors.kt`/`JvmErasure.kt` were left untouched — their existing `Array` erasure special
      case, proven since v1.0 but previously never handed a generic-element array, now correctly produces
      the `javap`-measured `[Lkotlin/Pair;` descriptor for real http4k's own
      `routes(vararg Pair<Method, HttpHandler>)` shape. The obsolete negative pinning test (`generic kotlin
      Array is deliberately NOT primitive-array-mapped`) and its now-false KDoc justification are removed,
      replaced by five positive tests (two in `kettle-tasty-emitter`'s own `JvmDescriptorsTest.kt`, since
      `kettle-mapper` has no dependency on that module). Both full module suites (`kettle-mapper`,
      `kettle-tasty-emitter`) green, zero collateral test-expectation changes needed. `VARARG-01` NOT ticked
      — this plan closes only the type-representability half of the gap; vararg call-site marking and
      forwarder-side ABI bridging are still plans 40-03 through 40-07's own responsibility. See
      `.planning/phases/40-generic-array-vararg-support/40-02-SUMMARY.md`.
- [x] 40-03-PLAN.md — (wave 2) `KValueParam.varargElementType` plumbed from both extraction frontends —
      **COMPLETE**: `KValueParam` gains `varargElementType: KTypeRef?` (null for every ordinary parameter)
      plus a derived `isVararg`, appended after `hasDefault` so every existing positional destructuring
      stays untouched. Both `MetadataTypeMapper.KmValueParameter.toKotlin()` (the real http4k derivation
      path) and `IrModuleExtractor.IrValueParameter.toKotlin()` (Kettle's own self-test path) populate it
      symmetrically. `VarargIrProbeTest` measures real IR facts against the pinned `kotlin-compiler:2.4.0`
      (not assumed from 40-RESEARCH.md's own claim): `kotlin.String`/`kotlin.Pair`/`kotlin.Int` element
      types for `echo`/`echoPairs`/`echoInts`, null for both negative controls. No `KModuleNormalizer.kt`
      tolerance needed — `DifferentialEquivalenceTest` stayed green with zero changes, confirming the field
      is genuinely symmetric. `kettle-mapper`/`kettle-tasty-emitter` remain fully untouched (empty
      `git diff`/grep). `VARARG-01` NOT ticked — plumbing only, plans 40-04..40-07 still own the mapping/
      pickling/forwarder work. See `.planning/phases/40-generic-array-vararg-support/40-03-SUMMARY.md`.
- [x] 40-04-PLAN.md — (wave 3) `scala.<repeated>[T]` pickling + mapper last-param marking + non-last refusal
      — **COMPLETE**: `Scala3TypeRef.repeated`/`SCALA_IMMUTABLE_SEQ` + `Scala3Param.isVararg` added to
      `kettle-model`; `JvmDescriptors.descriptorOf` hard-guards against `scala.<repeated>` ever reaching a
      descriptor; `Scala3TreePickler.defDef` swaps a repeated parameter's PICKLED tpt to
      `scala.<repeated>[T]` while its own `Scala3Param.type` (the real `scala.Array[T]` host-descriptor
      mapping) stays untouched, guarded by two `require`s (own-type shape, last-parameter position). A real
      scalac (`RepeatedParamShapeAcceptanceTest`, compile-only per `VERDICT: C`) TYPECHECKS direct `T*`
      calls, a version-gated spread call (`xs*`/`xs: _*` via `ScalaVersions.atLeast(_, 3, 4)`), and an
      applied-element repeated parameter under `-Werror`, with a negative control proving the assertion is
      not vacuous. `KotlinToScala3Mapper.mapFunction` marks the last vararg parameter and refuses a
      non-last vararg, a value-class-erased vararg, and a primitive-element vararg (reusing
      `UnsupportedConstruct.OTHER`, no new enum row). Frozen boundary clean (`RuntimeBackingSpec.kt`/
      `ModuleFacadeRuntimeBacking.kt` untouched — plan 40-05's own job), zero `*GroundTruthTest` expectation
      changes. `VARARG-01` NOT ticked — this plan proves only the TASTY/signature-side typecheck; the
      requirement's own real-http4k execution bar is plans 40-05/40-06's job. See
      `.planning/phases/40-generic-array-vararg-support/40-04-SUMMARY.md`.
- [x] 40-05-PLAN.md — (wave 4) forwarder Seq->Array bridge (PLAN B, re-scoped against `VERDICT: C`) +
      synthetic rung-3 GREEN proof, both matrix legs — **COMPLETE**: `RuntimeBackingSpec.Forwarder` gained
      `hostDescriptor`/`varargElementInternalName` (guarded by an `init` invariant) so the module-facade
      forwarder DECLARES the Seq-shaped descriptor dotc's own erasure calls with while invoking kotlinc's
      real, unmodified array-typed method under its own `hostDescriptor`; a new `resolveVarargDescriptorCollisions`
      reverts BOTH overloads to their array descriptors when Seq-shaping collapses two same-named vararg
      overloads onto one signature (the exact `RoutingHttpHandler`/`Pair` shape SC1/SC2 target), with a
      located diagnostic. `ModuleFacadeRuntimeBacking`'s forwarder body converts the trailing `Seq` argument
      to the real array via `size`/`ANEWARRAY`/`copyToArray` (javap-confirmed against real
      `scala-library-2.13.18.jar`), and `ACC_VARARGS` is deliberately never set anywhere (confirmed empty
      via `grep -rn "ACC_VARARGS" kettle-tasty-emitter/src/main`) — spike Arm D already measured the flag
      is not load-bearing. `CaseClassRuntimeBacking` explicitly skips any vararg forwarder (module facades
      only). The synthetic `varargFixture` now derives, compiles four real Scala 3 `T*`/spread/
      parametrized-element/negative-control probes under `-Werror`, and executes all four on a real JVM
      (3/2/2/4), on BOTH matrix legs — the permanent GREEN inversion of plan 40-01's own RED baseline.
      `VARARG-01` NOT ticked — per `40-04-SUMMARY.md`'s own explicit note, the requirement's acceptance bar
      is the real `org.http4k.routing.routes(vararg ...)` shape, plan 40-06's job. See
      `.planning/phases/40-generic-array-vararg-support/40-05-SUMMARY.md`.
- [x] 40-06-PLAN.md — (wave 5) real http4k `routes(vararg ...)` SC1/SC2/SC3 + SC4 regression, both legs —
      **COMPLETE, SC1/SC2 rendered PARTIAL (measured, not fabricated)**: Step 0 measured, via `javap` +
      real derive + a throwaway scratch spike, that real http4k's `routes(vararg RoutingHttpHandler)` and
      `routes(vararg Pair<Method, HttpHandler>)` are same-named, same-return-typed overloads that both
      Seq-shape to the IDENTICAL facade descriptor on the derived `org/http4k/routing/Http$package$` module
      facade — NOT the real, untouched `HttpKt` classfile itself, which carries zero `.tasty`. Plan 40-05's
      `resolveVarargDescriptorCollisions` fires for real, reverting both to their array descriptors. A
      previously-unmeasured consequence: plan 40-04's mapper marks both parameters `isVararg = true` from
      the Kotlin source shape alone, independent of the emitter's later collision decision, so the TASTY
      pickler still emits `scala.<repeated>[T]` for both — a real Scala 3 `T*`/spread call therefore still
      COMPILES `-Werror` (dotc trusts `.tasty`, never the real classfile) but throws `NoSuchMethodError` at
      real JVM execution, since the collision revert leaves the facade's own real bytecode array-shaped.
      Two new permanent tests hard-assert everything measured TRUE regardless of the collision (consumer
      Seq-shaped call site, zero direct `HttpKt` references, the facade's own correct `INVOKESTATIC` to the
      real host) and RECORD (never hard-assert) the execution outcome — SC1/SC2 PARTIAL with the blocker
      quoted verbatim, SC3 (both matrix legs green, confirmed via fresh `--rerun-tasks` runs) and SC4 (zero
      pre-existing assertions weakened — `git diff` shows exactly one KDoc sentence changed in the whole
      967-line file) both PASS. The routes-overload collision blocker is named and routed in the new
      `deferred-items.md` (`@targetName`-based JVM-name disambiguation of same-erasure repeated-parameter
      overloads). `VARARG-01` stays Pending — its own literal acceptance bar ("confirmed fixed against real
      `routes(vararg ...)`") is not yet met; plan 40-07 owns the final bookkeeping call. See
      `.planning/phases/40-generic-array-vararg-support/40-06-SUMMARY.md` and
      `.planning/phases/40-generic-array-vararg-support/deferred-items.md`.
- [x] 40-07-PLAN.md — (wave 6) CLOSING: gate evidence, frozen-boundary attribution, VARARG-01 bookkeeping
      call — **COMPLETE, VARARG-01 LEFT PENDING (measured, not forced)**: `40-GATE-EVIDENCE.md` renders all
      four Phase 40 success criteria — SC1/SC2 PARTIAL (real http4k `routes(vararg RoutingHttpHandler)`/
      `routes(vararg Pair<Method, HttpHandler>)` collide on an identical Seq-shaped facade descriptor; a real
      `T*` call COMPILES but throws `NoSuchMethodError` at real JVM execution, quoted verbatim from
      committed evidence), SC3/SC4 PASS. The mid-phase `VERDICT: C` re-scope is recorded as a first-class
      finding, citing all four spike-arm evidence files. Frozen boundary: 11 `src/main` files
      commit-attributed via `git show --stat` plus a fresh `grep -n` re-confirmation in `HEAD` — exactly
      matching this phase's own post-re-scope `<interfaces>`-block expectation with zero unexplained
      divergence (a first for this phase), 10 beyond ROADMAP's own single-file planning-time estimate, named
      individually; one `kettle-testkit` `ConsumerJarOracle.kt` test-infrastructure file disclosed
      separately. `deferred-items.md` gained eight more entries beyond plan 40-06's original two (fully
      type-erased generic varargs, primitive-element varargs, case-class vararg forwarding, constructor
      vararg parameters, vararg-on-default-overload combination, the `ACC_VARARGS` non-load-bearing note,
      and a recurrence check confirming the stale `*Evidence.dir` regeneration hazard did NOT recur this
      phase). `VARARG-01` is left `[ ]`/Pending in `REQUIREMENTS.md` — SC1/SC2's own measured PARTIAL
      defeats the requirement's own literal acceptance bar; a real, measured mechanism (the Seq→Array
      forwarder bridge, proven end to end for the non-colliding case) plus an honest, precisely root-caused
      blocker is recorded instead of a tick that is not true, per this plan's own explicit instruction. The
      blanket `./gradlew check` sweep remains deferred to the milestone-end v1.5 full rerun, per the same
      standing user instruction Phase 39 already recorded. **Discharged 2026-09-17 by plan 41-05**: both
      legs green, 268 classes/1800 tests/0 failures/0 errors (3.3.8 leg's 3 pre-existing skips matching
      Phase 37's own baseline exactly) — see
      `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-05-blanket-gate-scala-default.txt`
      and `.../evidence/41-05-blanket-gate-scala-3.3.8.txt`. See
      `.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md`,
      `.planning/phases/40-generic-array-vararg-support/deferred-items.md`, and
      `.planning/phases/40-generic-array-vararg-support/40-07-SUMMARY.md`.

**Gap closure (planned 2026-09-16, `/gsd:plan-phase 40 --gaps`)**: `40-VERIFICATION.md` renders SC1/SC2
PARTIAL and VARARG-01 unmet against its own literal acceptance bar — the real `routes(vararg
RoutingHttpHandler)`/`routes(vararg Pair<Method, HttpHandler>)` Seq-descriptor collision. Four more plans
(gap waves 1-4) close it via option (a) of the two directions `40-VERIFICATION.md` itself named:
`@targetName`-based JVM-name disambiguation of same-erasure repeated-parameter overloads, which keeps real
`T*` call syntax on BOTH overloads. Option (b) (mapper-time fallback to plain `Array[T]`) is deliberately
rejected — it links but loses `T*`, which SC1/SC2's own wording ("not a fully-qualified non-vararg overload
workaround") forbids.
- [x] 40-08-PLAN.md — SPIKE (gap wave 1): measure `@targetName` against real scalac and a real JVM before
      committing to it — negative control (same-erasure overloads without it must FAIL to compile), the real
      JVM names emitted for the annotated methods, a consumer compiled in a SEPARATE scalac invocation
      (TASTY-only visibility) resolving both overloads and emitting both distinct names, real JVM execution,
      and a verbatim capture of the TASTY byte shape real scalac writes for `@targetName` on a `DEFDEF`.
      Zero `src/main` changes; writes a `VERDICT:` line per matrix leg that plans 40-09/40-10 branch on —
      **COMPLETE, VERDICT POSITIVE**: real dotc accepts two same-source-named vararg overloads erasing to an
      identical `Seq` descriptor when annotated with distinct `@targetName` values, emits those literal
      strings as the real JVM method names (`pick$vararg$String`/`pick$vararg$Integer`, both
      `(Lscala/collection/immutable/Seq;)I`, read via ASM from a real classfile), a consumer compiled in a
      SEPARATE scalac invocation (stage-1 sources excluded from its own source list) resolves both by
      argument type and references both distinct real names, and real JVM execution returns 12 — a value
      only correct per-overload dispatch produces. `VERDICT: @targetName WORKS across separate compilation`
      on both Scala 3 matrix legs (3.9.0, 3.3.8). The real TASTY byte shape of `@targetName` on a `DEFDEF`
      was also captured verbatim via the real `dotty.tools.dotc.core.tasty.TastyPrinter` (reused via a newly
      lifted `DerivedTastyLoadSweep.readTasty` internal helper, not a second reflection copy):
      `ANNOTATION -> TYPEREF(targetName) -> APPLY -> SELECTin(<init>) -> STRINGconst`, with every ADDRESS
      back-reference site (`SHAREDtype`, `TYPEREFsymbol`, `TERMREFdirect`) named under a `REFERENCE SHAPE
      FOR PLAN 40-09` heading. Zero `src/main` changes confirmed throughout. `VARARG-01` deliberately NOT
      ticked — this plan gates plans 40-09/40-10, it is not the requirement's own closing plan (that is plan
      40-11's job, and only if real http4k execution then actually passes). See
      `.planning/phases/40-generic-array-vararg-support/40-08-SUMMARY.md`.
- [x] 40-09-PLAN.md — (gap wave 2) the TASTY half: a new `VarargOverloadDisambiguation` in
      `kettle-tasty-emitter` owning ONE deterministic, order-independent collision decision computed from
      real JVM descriptors (and owning the facade/host descriptor-pair computation, moved out of
      `RuntimeBackingSpec` so it exists once), plus `Scala3TreePickler` emitting a real
      `@scala.annotation.targetName("...")` `ANNOTATION` on a `DEFDEF`. Proven by a real-dotc round trip over
      Kettle-written TASTY: two same-erasure vararg overloads, `T*` on both under `-Werror`, two distinct
      call-site names. `kettle-model`/`kettle-mapper` deliberately untouched — the decision needs `JvmDescriptors`,
      which `kettle-mapper` has no dependency on. **COMPLETE**: `VarargOverloadDisambiguation`
      (`descriptorsOf`/`keyOf`/`targetNames`) lives at the `kettle-tasty-emitter` module root; the
      descriptor-pair computation was moved out of `RuntimeBackingSpec`'s own private
      `forwarderDescriptors` (both of its call sites re-pointed) so it exists exactly once.
      `Scala3TreePickler.targetNameAnnotation` writes the real `ANNOTATION -> TYPEREF(targetName) -> APPLY ->
      SELECTin(<init>) -> STRINGconst` shape plan 40-08 captured, after the flags block; `pickleObject`
      computes the shared decision once per object. A hand-built `$package` facade carrying
      `merge(String*)`/`merge(Integer*)` (both Seq-shaped-facade-descriptor colliding) compiled clean under
      real `dotc -Werror` on BOTH matrix legs, with the consumer's own compiled bytecode referencing the two
      distinct real names (`merge$vararg$String`/`merge$vararg$Integer`), never the bare, ambiguous `merge`.
      Zero ground-truth test edits; frozen boundary confirmed — only `kettle-tasty-emitter/` touched.
      `VARARG-01` deliberately NOT ticked — this plan closes only the TASTY-emission half; plan 40-10 owns
      the runtime-backing half, and only plan 40-11 (closing) makes the bookkeeping call. See
      `.planning/phases/40-generic-array-vararg-support/40-09-SUMMARY.md`.
- [x] 40-10-PLAN.md — (gap wave 3) the bytecode half: `RuntimeBackingSpec.facadeForwarders` names each
      colliding vararg forwarder from the SAME shared decision (`Forwarder.name` only — `hostName`/
      `hostDescriptor` untouched, reusing 38-04's own name-split), so both overloads keep their Seq-shaped
      descriptor and their Seq→Array bridge instead of reverting. `resolveVarargDescriptorCollisions`
      survives as the residual safety net for collisions the disambiguation declines. Proven by a new
      synthetic `varargFixture` pair (`merge(vararg String)`/`merge(vararg Pair<String, Int>)` — the http4k
      `routes` shape with no external jar): real derive → real `-Werror` `T*` compile → real JVM execution,
      both matrix legs. **COMPLETE**: `facadeForwarders`' ordinary-forwarder construction site now sources
      `Forwarder.name` from `VarargOverloadDisambiguation.targetNames(objectDef.methods)` (computed once,
      from the FULL unfiltered member list) looked up via `VarargOverloadDisambiguation.keyOf(def)`;
      `hostName` is untouched. `resolveVarargDescriptorCollisions` survives unchanged in mechanism as the
      residual safety net (its diagnostic reworded for that now-residual case). Found and fixed inline
      (Rule 1/3): the new eager, whole-object `targetNames` call needed its own `runCatching` around each
      `descriptorsOf(def)` to preserve the pre-existing never-throw contract a per-forwarder negative-control
      test already relied on. `RuntimeBackingSpecTest` gained a renamed/no-diagnostic case, a
      same-simple-name decline+revert case, an `@JvmName`-renamed vararg case, and an operator-alias immunity
      case (defaultForwarders/operatorAliases/valueForwarders/fieldForwarders never consult the rename map —
      asserted, not just commented); `ModuleFacadeRuntimeBackingTest` gained a real-ASM two-overload
      `merge(...)` host proving both disambiguated forwarders really emit and bridge correctly. The synthetic
      `varargFixture` gained the exact http4k `routes(...)` collision shape (`merge(vararg String)`/
      `merge(vararg Pair<String, Int>)`); a new permanent `VarargFixtureTest` case derives it for real,
      confirms the disambiguation succeeded (no skip/decline mentioning `merge`), confirms the derived facade
      declares BOTH `merge$vararg$String`/`merge$vararg$Pair` (Seq-shaped, no bare `merge`), and compiles +
      executes three real-`dotc` `-Werror` consumer probes on a real JVM — `3`/`10`/`3`, both matrix legs,
      evidence committed. Frozen boundary holds — only `VarargOverloadDisambiguation.kt`/
      `RuntimeBackingSpec.kt` under `src/main` changed. `VARARG-01` deliberately NOT ticked — only plan
      40-11 (closing) makes that bookkeeping call, gated on real http4k execution actually passing. See
      `.planning/phases/40-generic-array-vararg-support/40-10-SUMMARY.md`.
- [x] 40-11-PLAN.md — (gap wave 4) CLOSING: flip plan 40-06's two real-http4k SC1/SC2 tests from
      record-only execution outcome to HARD-asserted real JVM execution, both matrix legs, against
      unmodified `http4k-core:6.58.0.0`; non-regression sweep of both touched modules with commit-level
      frozen-boundary attribution; then record the measured outcome everywhere -- **COMPLETE, VARARG-01
      NOW VALIDATED (measured, not forced)**: the derived `org/http4k/routing/Http$package$` facade now
      declares exactly two Seq-shaped `routes`-prefixed members (`routes$vararg$RoutingHttpHandler`/
      `routes$vararg$Pair`, resolved from the derived jar, never hardcoded), the routes-overload collision
      diagnostic is confirmed ABSENT from `d.skipped`, and real JVM execution of both real http4k overloads
      returns the correctly Seq-to-array-bridged route-list size (`2`/`3`) with zero `NoSuchMethodError`,
      both Scala 3 matrix legs -- new evidence committed under `evidence/40-11-sc{1,2}-*-scala-*.txt`
      alongside plan 40-06's untouched pre-fix evidence. A separate, non-VARARG-01 gap was found and
      sidestepped rather than fixed: reading `.status` off a value returned through
      `RoutingHandler<R,F,Self>.invoke(Request): R`'s own generic return type throws
      `IncompatibleClassChangeError` (a `RoutingHandler` generics-substitution issue, unrelated to
      `@targetName` disambiguation) -- named in `deferred-items.md`, not chased here. The non-regression
      sweep (Task 2) found both touched modules green on both matrix legs when run independently; one
      PRE-EXISTING, unrelated flake (`TargetNameSpikeTest`, added by plan 40-08, untouched by this plan)
      surfaces only when `:kettle-tasty-emitter:test` and `:kettle-testkit:test` run in the SAME Gradle
      invocation (a `DerivedTastyLoadSweep` lazy-singleton cross-task JVM-sharing hazard) -- reproduced,
      isolated, confirmed unrelated to this plan's own changes, and logged rather than fixed (Rule 4, out of
      this plan's own task scope). Frozen boundary for the whole gap-closure wave (40-08..40-11): exactly
      THREE `src/main` files (`VarargOverloadDisambiguation.kt` new, `Scala3TreePickler.kt`,
      `RuntimeBackingSpec.kt`), commit-attributed and re-confirmed present in `HEAD` verbatim. `REQUIREMENTS.md`'s
      VARARG-01 ticked `[x]` Validated; `40-GATE-EVIDENCE.md` gained a "Gap closure" section re-rendering
      SC1/SC2 as PASS without rewriting the original honest PARTIAL rendering; `deferred-items.md`'s first
      entry marked RESOLVED with the resolving mechanism, plus two new entries for the two findings above.
      See `.planning/phases/40-generic-array-vararg-support/40-11-SUMMARY.md`,
      `.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md`, and
      `.planning/phases/40-generic-array-vararg-support/deferred-items.md`.

### Phase 40.1: Query$ Facade Supertype Fix (INSERTED)
**Goal**: A Kettle-derived module-facade for a plain Kotlin `object X : SomeGenericSuperclass(...)` (not a
companion object) propagates that object's real supertype onto the emitted facade class, so a value typed
via that object is JVM-assignable wherever its declared supertype is statically required.
**Depends on**: Phase 37 (37-04's own finding — real, measured `VerifyError`)
**Requirements**: QUERYFACADE-01 (new — no prior requirement ID covers this defect; 37-04/38-RESEARCH.md's Open Question 4 both confirm it's structurally different from COMPANION-01/02)
**Frozen-boundary expectation**: `kettle-tasty-emitter` (`ModuleFacadeRuntimeBacking.kt`'s
`resolveSuperInit`, whose silent `java.lang.Object` fallback fires when the real parent class has no
accessible no-arg/`DefaultConstructorMarker` constructor — the confirmed root cause per
`.planning/STATE.md`'s carried-forward finding #3).
**Why inserted here**: Phase 41's SC5 names `Query.string()`/`Path.of()`/`Body.auto()` as its exact Lens-API
acceptance target. `org.http4k.lens.Query`'s derived `Query$` facade is real, measured to throw
`VerifyError: Type 'org/http4k/lens/Query$' ... is not assignable to 'org/http4k/lens/BiDiLensSpec'`
(`.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-04-lens-rung3-scala-3.8.4.txt`) — Phase 41
cannot honestly achieve SC5 against a Query API that throws VerifyError under real JVM execution, and
Phase 41's own frozen boundary (examples-only, zero engine `src/main` changes) cannot fix an engine defect
itself. This phase closes that gap first.
**Success Criteria** (what must be TRUE):
  1. A Kotlin `object X : SomeGenericSuperclass(...)` (non-companion) derives a module facade whose real
     `super_class` constant pool entry matches `SomeGenericSuperclass`, not `java.lang.Object`.
  2. `org.http4k.lens.Query.string(...)` (real http4k-core) is usable from a Scala 3 consumer everywhere its
     declared `BiDiLensSpec` supertype is statically required, with no `VerifyError`, on real JVM execution,
     both Scala 3 matrix legs.
  3. No regression to COMPANION-01/COMPANION-02's own already-passing acceptance evidence (structurally
     different root cause per 38-RESEARCH.md, but same emitter file family).
**Plans**: 4 plans in 4 sequential waves (planned 2026-09-16; each wave depends on the previous one's
output, so there is no parallelism to claim). Research (`40.1-RESEARCH.md`) corrected the frozen-boundary
expectation above from one file to TWO: `ClassFileEditor.moduleClass` carries a `require(...)` guard and a
zero-or-one-argument `<init>` emission that structurally cannot call a multi-argument `super(...)`, so the
mechanism half must land there alongside `resolveSuperInit`'s decision half.
Plans:
- [x] 40.1-01-PLAN.md — (wave 1, TDD) mechanism half: `ClassFileEditor.SuperCtorArg` +
      `moduleClass(..., superInitArgs)` emitting a real N-argument `super(...)` whose every argument is read
      off the real host singleton (`GETSTATIC INSTANCE` + real getter / Kotlin `access$get*$p` bridge). The
      two-shape `require` is re-expressed as a plan-vs-descriptor agreement check, not deleted. Real-ASM,
      real-JVM proof that the facade's inherited state EQUALS the real singleton's. **COMPLETE**:
      `SuperCtorArg` (`ConstNull`/`HostGetter`/`HostStaticAccessor`) and `moduleClass`'s `superInitArgs`
      parameter land exactly as scoped; the `require` guard now compares `Type.getMethodType(...)
      .argumentTypes` against `superInitArgs.map { it.descriptor }` element for element, refusing any
      mismatched plan with `IllegalArgumentException`. `resolveSuperInit`'s existing marker branch now
      supplies its `ACONST_NULL` through the same uniform mechanism (`SuperCtorArg.ConstNull(...)`), proving
      backward compatibility with the already-shipped Arrow `Option`/`None` path without touching its
      resolution LOGIC. Real-ASM, real-JVM proof: a synthetic `Host`/`Base` fixture reproducing
      `Query`/`BiDiLensSpec`'s exact measured shape (one real 2-arg-only constructor, an inherited instance
      getter, a static `access$getN$p` bridge taking the parent type) — the emitted facade's `describe()`
      equals the real singleton's own `describe()`, both read reflectively, proving genuinely copied state.
      Two `IllegalArgumentException` refusal controls (arity, type) and the pre-existing `()V` test are
      unmodified/green. Found and fixed inline (Rule 1): Task 1's own `MarkerBase`/
      `DefaultConstructorMarker` fixture used `ClassWriter(0)` (no `COMPUTE_MAXS`), producing a real
      `ClassFormatError` on load — fixed to `ClassWriter(ClassWriter.COMPUTE_MAXS)`, matching this file's own
      other fixtures. Frozen boundary: exactly `ClassFileEditor.kt`/`ModuleFacadeRuntimeBacking.kt` under
      `src/main`, confirmed via `git diff --name-only` against the pre-plan commit. `QUERYFACADE-01`
      deliberately NOT ticked — plan 04 (CLOSING) makes that call, gated on plan 03's real http4k execution.
      See `.planning/phases/40.1-query-facade-supertype-fix/40.1-01-SUMMARY.md`.
- [x] 40.1-02-PLAN.md — (wave 2, TDD) decision half: `resolveSuperInit`'s third, getter-sourced tier
      (precedence marker > plain `()V` > getter-sourced > `java.lang.Object`), matching each super-ctor
      parameter type to exactly one accessible getter found by walking the real host's superclass chain.
      All-or-nothing: an ambiguous or unmatched parameter declines the whole tier to `java.lang.Object`
      rather than fabricating a value. Adds this repo's FIRST unit coverage of any supertype-resolution
      tier, including a marker-precedence pin for the real Arrow `None`/`Option` path. **COMPLETE**:
      `getterSourcedSuperInit` declines an abstract parent, a parent without exactly one accessible
      arguments-taking ctor, a host with no real class file or no `INSTANCE` singleton field, or any ctor
      parameter with zero or >1 matching candidate — never a partial or fabricated `super()` call. The
      candidate pool walks `rootInternalName`'s own superclass chain (root first, `java.lang.Object`
      excluded, capped at 16 hops), collecting accessible non-static `get*()` instance getters
      (`ACC_BRIDGE`/`ACC_SYNTHETIC` excluded — the real `BiDiLensSpec.getMulti()` bridge hazard) plus public
      static `access$get*$p` bridges whose single parameter type is itself in the walked chain.
      `resolveSuperInit` gained a `rootInternalName` parameter; marker/plain precedence is completely
      untouched — only the `else` arm changed. Eight new unit cases against a synthetic three-level ASM
      hierarchy (`SpecRoot`/`SpecBase`/`Meta`/`Fn`/`Q`) mirroring the real measured `Query`/`BiDiLensSpec`/
      `LensSpec` shape: the happy path (real state-copy proof, asserted against the real singleton's own
      value), marker-still-first/plain-still-second precedence pins, and five decline paths. Measured (not
      assumed) that only the happy-path test was actually RED at HEAD — both precedence tests and all five
      decline tests were already GREEN, since the pre-existing marker/plain branches are unconditional and
      independent of the third tier; recorded honestly rather than forced. Frozen boundary: exactly
      `ModuleFacadeRuntimeBacking.kt` under `src/main` (`RuntimeBackingSpec.kt` diff empty). Full
      `:kettle-tasty-emitter:test` green (506 tests). `QUERYFACADE-01` deliberately NOT ticked — plan 04
      (CLOSING) makes that call, gated on plan 03's real http4k execution. See
      `.planning/phases/40.1-query-facade-supertype-fix/40.1-02-SUMMARY.md`.
- [x] 40.1-03-PLAN.md — (wave 3) real acceptance: derived `org/http4k/lens/Query$.class` must declare
      `super_class org/http4k/lens/BiDiLensSpec` (37-04 measured `java/lang/Object`), and a real Scala 3
      consumer must execute `LensSpecKt.string(Query)` on a real JVM returning the real `"query"` location —
      a value no fabricated-argument facade could produce — both matrix legs. Plus a non-regression sweep
      naming `ArrowConsumerProofTest` and both COMPANION-01/02 acceptance tests as pins. **COMPLETE**:
      MEASURED PASS on both real observables. `ZipFile`+`ClassFileFacts` read the real derived
      `org/http4k/lens/Query$.class` out of the real, unmodified `http4k-core:6.58.0.0` jar — measured
      `super_class: org/http4k/lens/BiDiLensSpec`, inverting 37-04's own `java/lang/Object` baseline. A Scala
      3 consumer's `LensSpecKt.string(Query).required(...).meta.location` executed on a real JVM returned
      `"query"`, both matrix legs — the real kotlinc-baked location string only a genuinely-copied facade
      state can produce. Member-spelling contingency measured for real: the JVM-getter spelling
      (`lens.getMeta().getLocation()`) failed to compile; the idiomatic `lens.meta.location` resolved — both
      attempts recorded in evidence. No forwarder/final-method collision surfaced; `ModuleFacadeRuntimeBacking.kt`
      stayed untouched. Non-regression sweep: `ArrowConsumerProofTest` (the real Arrow `None`/`Option`
      marker-ctor path) green both legs; both COMPANION-01/02 real-http4k pins green by name both legs;
      `kettle-tasty-emitter` (506 tests) and `kettle-testkit` (240 tests) full suites green on a clean run,
      both legs, run separately. One pre-existing `TargetNameSpikeTest` flake measured, refined (it also
      surfaces within a standalone `:kettle-testkit:test` run, not only combined-module invocations), and
      confirmed pre-existing via a direct `git worktree` A/B measurement against the pre-plan commit — logged
      in this phase's own new `deferred-items.md`, not chased. `QUERYFACADE-01` deliberately NOT ticked —
      plan 04 (CLOSING) makes that call, gated on this plan's own measured outcome (PASS, not forced). See
      `.planning/phases/40.1-query-facade-supertype-fix/40.1-03-SUMMARY.md`.
- [x] 40.1-04-PLAN.md — (wave 4, CLOSING) gate evidence with a verdict per success criterion,
      commit-attributed frozen-boundary disclosure of the two-file expansion, the QUERYFACADE-01 bookkeeping
      call gated on plan 03's measured SC2 outcome (never forced), and ROADMAP/STATE bookkeeping.
      **COMPLETE**: `40.1-GATE-EVIDENCE.md` renders all three ROADMAP success criteria `PASS` — no `PARTIAL`
      to gate against, so QUERYFACADE-01's tick is ungated. Frozen boundary computed from `git diff
      --name-only` against the pre-phase commit (`10531879`): exactly TWO `src/main` files
      (`ClassFileEditor.kt`, `ModuleFacadeRuntimeBacking.kt`) — one beyond this entry's own one-file
      planning-time expectation, named explicitly with its reason (`ClassFileEditor.moduleClass`'s
      `require(...)` guard and zero-or-one-argument `<init>` emission structurally could not call a
      multi-argument `super(...)`, exactly as `40.1-RESEARCH.md` predicted). `QUERYFACADE-01` is now ticked
      `[x]`/Validated in `REQUIREMENTS.md`. Phase 41's own SC5 Lens-API dependency on this specific `Query$`
      supertype defect is discharged — see Phase 41's own "Phase 40.1 dependency status" note below. See
      `.planning/phases/40.1-query-facade-supertype-fix/40.1-GATE-EVIDENCE.md` and
      `.planning/phases/40.1-query-facade-supertype-fix/40.1-04-SUMMARY.md`.

**Phase 40.1 CLOSED 2026-09-16, all 4 plans, QUERYFACADE-01 Validated.**

### Phase 41: Milestone Acceptance — Consumer-Showcase Rewrite
**Goal**: `examples/consumer-showcase` uses the real, idiomatic Kotlin API for all five original gaps once
fixed, with zero workarounds remaining — the milestone's own falsifiable acceptance bar, matching v1.4 Phase
34's precedent.
**Depends on**: Phases 37, 38, 39, 40, 40.1 (every fix this milestone makes must land first — 40.1 is the
Query$ facade supertype fix SC5 needs)
**Phase 40 dependency status (updated 2026-09-16, gap-closure wave complete):** UNBLOCKED for its own named
shape. VARARG-01 is now Validated (`40-GATE-EVIDENCE.md`'s "Gap closure" section) — real
`routes(vararg RoutingHttpHandler)` and `routes(vararg Pair<Method, HttpHandler>)` both LINK and EXECUTE with
real Scala `T*` syntax, both matrix legs, so Phase 41's own SC3 (`routes(vararg ...)` with zero workarounds)
can be planned and closed honestly against real `T*` call syntax. One SEPARATE, non-VARARG-01 gap remains
open and is NOT covered by this unblock: `RoutingHandler<R,F,Self>.invoke(Request): R`'s own generic return
type throws `IncompatibleClassChangeError` reading `.status` off the result (named in
`.planning/phases/40-generic-array-vararg-support/deferred-items.md`) — if `examples/consumer-showcase`'s
own SC3 rewrite needs to dispatch a request through a constructed `RoutingHttpHandler` and read its response
status, that path is still blocked and Phase 41 must either route around it (e.g. via a real HTTP round-trip
over a started server, matching the pre-existing `EventApi`/`SunHttp` pattern already used elsewhere in
`examples/consumer-showcase`, which does not hit this generic-`invoke()` accessor at all) or scope it out
explicitly at Phase 41 planning time.
**Phase 40.1 dependency status (updated 2026-09-16, Phase 40.1 closed):** UNBLOCKED for the specific `Query$`
module-facade supertype defect this phase fixed. QUERYFACADE-01 is now Validated
(`40.1-GATE-EVIDENCE.md`'s three PASS verdicts) — the derived `org/http4k/lens/Query$` facade's real
`super_class` is `org/http4k/lens/BiDiLensSpec`, not `java.lang.Object`, and `LensSpecKt.string(Query)`
executes on a real JVM without `VerifyError`, both matrix legs. Phase 41's own SC5 names three Lens-API call
sites: `Query.string()` is now unblocked; `Path.of(...)` was already independently reachable per 37-04's own
Rung C measurement (compiles and would execute cleanly, modulo DEFAULTBRIDGE-01's own already-closed
default-parameter scope requiring all three arguments supplied explicitly); `Body.auto()` was never measured
by this phase or Phase 37 — it ships in a separate `http4k-format-{jackson,moshi,...}` artifact never
resolved onto either phase's own probe classpath, an artifact-availability question Phase 41 planning must
resolve itself, not a Kettle engine gap this phase could have fixed.
**Requirements**: EXAMPLE-02
**Frozen-boundary expectation**: `examples/consumer-showcase` only; zero Kettle engine `src/main` files
touched, matching v1.4 Phase 34's own real-library milestone-acceptance precedent.
**Success Criteria** (what must be TRUE):
  1. `examples/consumer-showcase` calls real `Status.OK` (and sibling constants) directly, zero
     `Status.fromCode(Int)` route-around remaining, compiling and executing correctly.
  2. `examples/consumer-showcase` calls real `Response.create(...)` directly, zero `MemoryResponse`-apply
     route-around remaining, compiling and executing correctly.
  3. `examples/consumer-showcase` calls real `routes(vararg ...)` directly, zero fully-qualified non-vararg
     route-around remaining, compiling and executing correctly.
  4. `examples/consumer-showcase` calls real `Clock.System.now().toLocalDateTime(zone)` directly, zero
     `$default`/`OverloadMarker` route-around remaining, compiling and executing correctly.
  5. `examples/consumer-showcase` uses the real typed `Lens` API (`Query.string()`, `Path.of()`, `Body.auto()`)
     directly, zero Lens-avoidance route-around remaining — all five verified via real derive → real scalac
     compile → real JVM execution on both Scala 3 matrix legs.
**Plans**: 5 plans in 5 waves (planned 2026-09-16)

Plans:
- [x] 41-01-PLAN.md — **COMPLETE**: Wave 0 workaround sweep (`41-WORKAROUND-SWEEP.md`, 10 sites inventoried)
      plus three real-measurement spikes writing `41-SPIKE.md` — VERDICT A RED (the literal
      `Clock.System.now().toLocalDateTime(zone)` shape blocked by a real, still-open dotc cross-facade
      collision), VERDICT B RED (`Body.auto()` excluded entirely by Kettle's own `REIFIED_TYPE_PARAMETER`
      mapper refusal; the non-inline `json(...)` alternative also blocked, a new `WsMessage$Companion`
      any-overload-completion finding), VERDICT C RED-but-mixed (Query lens extraction GREEN; `Path.of(...)`
      construction a NEW `NoSuchMethodError` finding). Every throwaway probe deleted; zero `Main.scala`
      changes. See `41-01-SUMMARY.md`.
- [x] 41-02-PLAN.md — **COMPLETE**: SC1 + SC2 + SC3 closed — real `Status.OK`/`.CREATED`/`.BAD_REQUEST`/
      `.NOT_FOUND`, real `Response.create(...)`, and a direct `routes(h1, h2, h3, h4)` `T*` vararg call
      replacing `HttpKt.routes(java.util.List.of(...))`; proven by `evidence/41-02-run-sh-sc123.txt`. See
      `41-02-SUMMARY.md`.
- [x] 41-03-PLAN.md — SC4 + SC5, each branching on `41-SPIKE.md`'s measured verdict. Both VERDICT A and
      VERDICT C were RED (VERDICT B was already RED from 41-01): `DateTimeSection.nowKx()` keeps its
      java.time bridge as a disclosed, honest partial (the ROADMAP-literal `toLocalDateTime` shape is
      unreachable — a real, still-open dotc cross-facade collision), with a new `describeClockPath()`
      fragment demonstrating the real DEFAULTBRIDGE-01 shape separately; `EventApi` gained a real,
      constructed, extracting `statusLens` (`LensSpecKt.string(Query).optional(...)`, proven via a new
      `lensProof` fragment) while `req.query("status")`/`req.path("id")` stay unchanged, since arm C also
      measured `Path.of("id", ...)`'s own CONSTRUCTION throwing `NoSuchMethodError` at real JVM execution (a
      NEW, still-open finding, disclosed in-source, reported by 41-05). `Body.auto()`/`Jackson.json()` stay
      unused, disposition documented in-source per VERDICT B. One full real `./run.sh` transcript
      (`evidence/41-03-run-sh-sc45.txt`) proves all nine `HttpSection` round-trip lines unchanged. See
      `41-03-SUMMARY.md`.
- [x] 41-04-PLAN.md — `verify.sh` extended with six new literal proof-fragment `check` lines (one per
      success criterion, SC5 covered twice) plus a four-fragment `refute` negative gate (13 `check` + 4
      `refute` total); `run.sh` made matrix-leg-selectable via `SCALA_VERSION=<version> ./run.sh` (sbt's own
      `++`). Run green on BOTH Scala 3 legs: 3.3.8 directly, 3.9.0 via a documented fallback after
      `SCALA_VERSION=3.9.0 ./verify.sh`'s own `++3.9.0` proved a silent no-op (`build.sbt` has no
      `crossScalaVersions` entry for 3.9.0, a tooling limitation, not an EXAMPLE-02 failure) — a temporary,
      reverted-in-task `build.sbt` `scalaVersion` swap produced a real 3.9.0 run instead (confirmed via
      `target/scala-3.9.0/classes` and 14 `-3.9.0.jar` derived-jar cache lines). Both transcripts committed.
      `README.md` rewritten: "What this found" gained a v1.5 section naming all five requirement IDs with
      real proof fragments for SC1-SC3 (closed and used) and SC4/SC5's measured PARTIAL outcomes stated
      plainly (SC4's literal `Clock.System.now().toLocalDateTime(zone)` shape still unreachable per
      `41-SPIKE.md` VERDICT A; SC5's `Path` lens construction still throws `NoSuchMethodError`, a NEW
      disclosed finding, and `Body.auto()` is a permanent Kotlin reified-generics boundary per VERDICT B); a
      "Still residual" section carries forward every `41-WORKAROUND-SWEEP.md` `NO --` finding plus the
      pre-existing Wildcard/Sorter/`RoutingHandler.invoke()`/Phase-33-cross-facade items. See
      `41-04-SUMMARY.md`.
- [x] 41-05-PLAN.md — **COMPLETE**: CLOSING — the v1.5 milestone-end FULL BLANKET both-legs engine gate run
      for real (268c/1800t/0f both legs, 3.3.8 leg's 3 skips matching Phase 37's own baseline exactly),
      discharging the deferral Phases 39 and 40 both recorded; `41-GATE-EVIDENCE.md` renders SC1-3 PASS,
      SC4-5 PARTIAL, each backed by verbatim transcript quotes plus a real-code absence proof; the
      commit-anchored examples-only frozen-boundary proof (exactly one `src/main` file, the example's own);
      two NEW findings named and routed forward (`Path$.of(...)` `NoSuchMethodError`,
      `json(WsMessage$Companion)` completion crash); EXAMPLE-02 left `[ ]`/Pending (3/5 PASS, not 5/5, per
      this plan's own non-negotiable gate). See `41-05-SUMMARY.md`.

**v1.5 milestone-completion readiness**: 8/9 v1.5 requirements Validated (COMPANION-01, COMPANION-02,
DEFAULTBRIDGE-01, QUERYFACADE-01, plus v1.0-v1.4's own carried-forward baseline), 1 Pending — EXAMPLE-02,
this phase's own closing requirement, at a measured 3/5 PASS. Nothing blocks calling v1.5 shippable: every
requirement's disposition is either Validated or an honestly-Pending, precisely root-caused PARTIAL, never a
forced tick, and the milestone-end blanket gate (both Scala matrix legs) is green with 0 failures/0 errors.
Two NEW, still-open engine findings from `41-GATE-EVIDENCE.md`'s own "New findings" section warrant their own
follow-up and are NOT assigned to any phase yet: (1) `org.http4k.lens.Path$.of(...)`'s own construction-time
`NoSuchMethodError` (a companion-backing-family defect, recommend folding into a future companion-backing
hardening pass alongside COMPANION-01/02), and (2) the `json(WsMessage$Companion)` any-candidate-forces-
completion crash (a new manifestation of the already-tracked `okio.ByteString` mechanism, recommend routing
together with it into a future "incompletely-derived transitive surface" hardening pass). Recommending, not
deciding — scoping either into a future milestone is the user's own call at `/gsd:new-milestone`.

## Progress

**Execution order:** Phases execute in numeric order: 1 → 2 → ... → 10 (v1.0, complete); 11 → 12 → ... → 18
(v1.1, complete); 19 → 20 → 21 → 22 → 23 → 24 (v1.2, complete); 25 → 26 → 27 → 28 → 29 (v1.3, complete);
30 → 31 → 32 → 33 → 34 → 34.1 → 35 (v1.4, complete); 36 → 37 → 38 → 39 → 40 → 41 (v1.5, IN PROGRESS —
ROADMAP CREATED 2026-09-12).

| Phase                                             | Milestone | Plans Complete | Status      | Completed  |
|---------------------------------------------------|-----------|----------------|-------------|------------|
| 1. Foundation & Test Harness                      | v1.0      | 5/5            | Complete    | 2026-08-01 |
| 2. TASTY Emitter Core                             | v1.0      | 5/5            | Complete    | 2026-08-02 |
| 3. Kotlin IR Extraction & Core Type Mapping       | v1.0      | 10/10          | Complete    | 2026-08-15 |
| 4. Data Classes & Enums                           | v1.0      | 13/13          | Complete    | 2026-08-24 |
| 5. Sealed Hierarchies                             | v1.0      | 6/6            | Complete    | 2026-08-25 |
| 6. Extension Functions & Objects                  | v1.0      | 6/6            | Complete    | 2026-08-26 |
| 7. Method-Body IR Translation                     | v1.0      | 2/2            | Complete    | 2026-08-27 |
| 8. Arrow Real-World Validation                    | v1.0      | 11/11          | Complete    | 2026-08-28 |
| 9. Configurable Scala & Kotlin Versions           | v1.0      | 4/4            | Complete    | 2026-08-28 |
| 10. Context Receivers & Mirror Support            | v1.0      | 6/6            | Complete    | 2026-08-28 |
| 11. Retroactive Formalization & Row 27 Spike      | v1.1      | 3/3            | Complete    | 2026-08-30 |
| 12. Type Aliases & Interface Delegation           | v1.1      | 3/3            | Complete    | 2026-09-02 |
| 13. Inner Classes                                 | v1.1      | 3/3            | Complete    | 2026-09-03 |
| 14. Default Argument Values (Full)                | v1.1      | 5/5            | Complete    | 2026-09-03 |
| 15. Complex Type-Parameter Bounds                 | v1.1      | 3/3            | Complete*   | 2026-09-03 |
| 16. Generic-Constructor Type Inference & F-Bounds | v1.1      | 4/4            | Complete*   | 2026-09-03 |
| 17. Value Classes & Unsigned Primitives           | v1.1      | 4/4            | Complete    | 2026-09-04 |
| 18. Milestone Validation                          | v1.1      | 4/4            | Complete    | 2026-09-04 |
| 19. Consumer-Side Feasibility Spike               | v1.2      | 4/4            | Complete    | 2026-09-04 |
| 20. Core v1.0 Surface Parity from a Plain Jar     | v1.2      | 7/7            | Complete    | 2026-09-05 |
| 21. Data / Enum / Sealed + Derived-Jar Assembly   | v1.2      | 6/6            | Complete    | 2026-09-05 |
| 22. Extensions / Context Params / Skew Policy     | v1.2      | 7/7            | Complete    | 2026-09-05 |
| 23. Gradle Artifact-Transform Delivery + Caching  | v1.2      | 5/5            | Complete    | 2026-09-06 |
| 24. Arrow Plain-Jar Validation + v1.1 Reach       | v1.2      | 7/7            | Complete    | 2026-09-06 |
| 25. Shared Consumer-Support Extraction            | v1.3      | 3/3            | Complete    | 2026-09-07 |
| 26. Foundation Spikes — sbt/Mill Scope-Lock       | v1.3      | 5/5            | Complete    | 2026-09-07 |
| 27. sbt Delivery                                  | v1.3      | 5/5            | Complete    | 2026-09-08 |
| 28. Mill Delivery                                 | v1.3      | 6/6            | Complete    | 2026-09-09 |
| 29. scala-cli — Honest Answer                     | v1.3      | 3/3            | Complete    | 2026-09-09 |
| 30. Corrupted Classfile — Root-Cause & Fix        | v1.4      | 4/4            | Complete    | 2026-09-09 |
| 31. Data Object Derivation                        | v1.4      | 6/6            | Complete    | 2026-09-09 |
| 32. RequestBody Fidelity — ByteArray & Abstract   | v1.4      | 6/6            | Complete    | 2026-09-10 |
| 33. Multi-File-Class Facade Merging               | v1.4      | 6/6            | Complete    | 2026-09-10 |
| 34. Milestone Acceptance — Real-Library Showcase  | v1.4      | 5/5            | Complete    | 2026-09-11 |
| 34.1. A1 Tag-Confusion Family Fix (INSERTED)      | v1.4      | 8/8            | Complete    | 2026-09-12 |
| 35. Scala 3.9 LTS Matrix Bump                     | v1.4      | 6/6            | Complete    | 2026-09-12 |
| 36. Per-Unit Derivation Robustness                | v1.5      | 2/2            | Complete    | 2026-09-12 |
| 37. Lens & F-Bound Erasure Fixes                  | v1.5      | 7/7            | Complete    | 2026-09-13 |
| 38. Companion-Surface Backing                     | v1.5      | 6/6            | Complete    | 2026-09-14 |
| 39. Default-Parameter Bridge Exposure             | v1.5      | 4/4            | Complete    | 2026-09-16 |
| 40. Generic-Array Vararg Support                  | v1.5      | 11/11          | Complete    | 2026-09-16 |
| 40.1. Query$ Facade Supertype Fix                 | v1.5      | 4/4            | Complete    | 2026-09-16 |
| 41. Milestone Acceptance — Consumer-Showcase Rewrite | v1.5      | 5/5            | Complete    | 2026-09-17 |

**v1.0: 10/10 phases, 68/68 plans, 100% complete.**
**v1.1: 8/8 phases, 29 plans complete — MILESTONE COMPLETE.** (*Phase 15 closed with BOUNDS-01 deferred to v2 —
emission shipped; Phase 16 closed with GENINFER-02 shipped and BOUNDS-02 deferred to v2 in full — both
class-level and method-level f-bounds refused; Phase 17 closed FULL SHIP — VALCLASS-01/02 shipped, value-class
deep-cut deferred to v2 with located diagnostics; Phase 18 ran the milestone's single both-legs gate
(3.3.8 + 3.8.4, zero 3.3.8-only regressions found) and discharged every "fast-leg-provisional" tick from
Phases 14-17 — DEFARG-01/02/03, GENINFER-02, VALCLASS-01/02 all confirmed on both matrix legs, VALID-01
ticked. v1.1 "Extended Kotlin Fidelity" SHIPPED 2026-09-04: 22/22 tickable requirements Validated, BOUNDS-01/02
deferred to v2.)
**v1.2: 6/6 phases, 36 plans complete — SHIPPED 2026-09-06 (started 2026-09-04).** "Consumer-Side TASTY
Generation" — 22/22 requirements Validated, 0 Pending. Phase 24's closing gate (`24-GATE-EVIDENCE.md`): full
downstream gate + 5-class differential-equivalence suite green both legs (1492 tests / 0 / 0), real published
`io.arrow-kt:arrow-core:2.2.3` (zero Kettle in its own build) compiles `-Werror` + executes both legs
(`-Ycheck:all` both legs, CVALID-01), a real two-kotlinc-major version-skew slice (1.9.25 vs 2.4.0) consumed
correctly both legs (`-Ycheck:all` both legs, CVALID-02), the v1.1 fidelity surface layered on additively
("refuse more, ship less" for CPARITY-06 — full detail in `24-REACH-LEDGER.md`), zero pickler-boundary
exception at Phases 23 and 24. Milestone audit PASSED 2026-09-06 (`.planning/milestones/v1.2-MILESTONE-AUDIT.md`):
zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring. Archived to
`.planning/milestones/v1.2-ROADMAP.md` / `v1.2-REQUIREMENTS.md`; git-tagged `v1.2`. Full per-phase detail in
the archived roadmap and each phase's `*-GATE-EVIDENCE.md`.
**v1.3: 5/5 phases, 22 plans complete — SHIPPED 2026-09-09 (started 2026-09-07).** "Build-Tool Delivery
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
copy-pasteable recipes (Phase 29). Milestone audit PASSED 2026-09-09
(`.planning/milestones/v1.3-MILESTONE-AUDIT.md`): zero critical gaps, zero orphaned requirements, zero broken
cross-phase wiring (5/5 integration checks, 2/2 E2E flows). Archived to `.planning/milestones/v1.3-ROADMAP.md`
/ `v1.3-REQUIREMENTS.md`; git-tagged `v1.3`. Full per-phase detail in the archived roadmap and each phase's
`*-GATE-EVIDENCE.md` / `26-SPIKE-VERDICT.md`.
**v1.4: 6/7 phases, 35 plans complete — IN PROGRESS (ROADMAP CREATED 2026-09-09).** "Engine Hardening" —
15/15 requirements mapped across Phases 30-35 + 34.1 (CORRUPT-01/02 → 30 ✅; DATAOBJ-01/02 → 31 ✅;
BYTEARRAY-01/02 + ABSTRACT-01/02 → 32 ✅; MULTIFILE-01/02 → 33 ✅; EXAMPLE-01 → 34 ✅; A1FIX-01/02 → 34.1 ✅
(inserted 2026-09-11); SCALA39-01/02 → 35), zero orphaned requirements. Phase 34.1 (A1 Tag-Confusion Family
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
Merging) closed 2026-09-10 (MULTIFILE-01/02) — the dependency-scoped gate's second and last use. Phase 34
(Milestone Acceptance — Real-Library Consumer Showcase), the milestone's closing acceptance phase depending on
all four preceding fix phases, closed 2026-09-11 (EXAMPLE-01) — `examples/consumer-showcase/` now consumes the
REAL, unmodified `http4k-core`/`kotlinx-datetime-jvm`/`okhttp-jvm` end-to-end on a real JVM, demonstrably
exercising all four fixed constructs at runtime and running green under its own committed `verify.sh` gate
(see `34-GATE-EVIDENCE.md`); this phase REVERTED to the FULL blanket both-legs engine gate (222c/1607t/0f both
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
prescribed DSL-import crash reproduction does not hold in `kettle-testkit`'s isolated derivation harness
(masked identically pre/post-fix by a separate, already-routed `kotlin.Array<T>` gap on
`routes(RoutingHttpHandler...)`'s vararg overload) — recorded, not asserted, as evidence for 34.1-06.
34.1-06 (A1FIX-02's swap) COMPLETE 2026-09-12: `EventApi.handler` rewritten on the real `org.http4k.routing`
`bind`/`PathMethod.to` DSL (four routes, lens-free `path` param), reversing `34-ROUTING-SPIKE.md`'s
`VERDICT: RED`. The real end-to-end sbt run needed several stale sbt/Kettle derivation caches cleared
(`target/`, `~/.kettle/consumer-cache`) before the classParentApply fix was actually reached — confirmed via a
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

**v1.5: 7/7 phases, 39/39 known plans complete — Phase 41 CLOSED 2026-09-17, EXAMPLE-02 left Pending
(measured, not forced; see below) — v1.5's own milestone-close/audit is the next step.**
(Staleness fix, 2026-09-16: this line previously read "5/6 phases, 30 plans complete", stale since before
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
and `.../evidence/41-05-blanket-gate-scala-3.3.8.txt`. Frozen boundary: FOUR `src/main` files carry DEFAULTBRIDGE-01's own semantic logic
(`KotlinToScala3Mapper.kt`/`RuntimeBackingSpec.kt`/`DefaultForwarderRuntimeBacking.kt`, the plan's own
three-file expectation, plus `OperatorAliasRuntimeBacking.kt`, an exhaustiveness-only auto-fix beyond it),
commit-level attributed against a much wider raw `git diff` caused by an unrelated, concurrent,
user-authorized repo-wide cleanup wave (ktlint reformatting, a new `kettle-util` module, comment stripping)
landing during this phase's own execution window — already disclosed by 39-02/39-03-SUMMARY.md at the time.
Two carried-forward findings named and routed to Phase 41/future (the class/object-member
extension-function-with-default shape; the `invoke$default`/`jvmMethodName` bonus fix). **Validated: 6/8
requirements (ROBUST-01, LENS-01, FBOUND-01, COMPANION-01, COMPANION-02, DEFAULTBRIDGE-01); Pending:
EXAMPLE-02 (Phase 41) — VARARG-01 now Validated too, see below.** Phase 40 (Generic-Array Vararg Support) CLOSED 2026-09-16 via
its own 40-07 closing plan: plan 40-01 (foundational spike + permanent `varargFixture` infrastructure)
measured 40-RESEARCH.md's Open Question 1 by real compile + real JVM execution and returned `VERDICT: C` —
the naive `scala.<repeated>[T]`-pickling approach this phase's own plans 40-04 through 40-07 were originally
written against does NOT produce a working call site (dotc erases it to `scala.collection.immutable.Seq`,
not a raw array, and the callee classfile's own `ACC_VARARGS` bit makes no difference). Plan 40-02
(generalized `kotlin.Array<T>` representability in `Scala3TypeMapping`) proceeded as originally written,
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
`.planning/phases/40-generic-array-vararg-support/deferred-items.md`. SC3 (both matrix legs green) and SC4
(zero pre-existing assertion weakened) both PASS. Plan 40-07 (closing) rendered all four success criteria in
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
`@scala.annotation.targetName` annotation); 40-10 built the runtime-backing half
(`RuntimeBackingSpec.facadeForwarders` naming a colliding forwarder from that same shared decision instead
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
question, unrelated to `@targetName` disambiguation), and a pre-existing `TargetNameSpikeTest` flake
(added by plan 40-08, untouched by 40-11) that surfaces only when `:kettle-tasty-emitter:test` and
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
</content>
