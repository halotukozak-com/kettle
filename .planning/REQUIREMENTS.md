# Requirements: Kettle v2.5 — Fidelity Gap Closure

**Defined:** 2026-10-13 (corrected same day after direct code verification — see Scope Note)
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` resolves and
typechecks it directly from Kettle-generated TASTY, with no Java-interop fallback needed. This milestone
closes deferred fidelity gaps recorded in `docs/FEATURE_PARITY.md`'s "Deferred (candidates for future
work)" table, across three clusters the user confirmed during v2.4's own Phase 81 (via `AskUserQuestion`):
erasure/value-class gaps, default-argument gaps, and ergonomics/DSL reach.

## Scope Note — corrected 2026-10-13

The milestone originally scoped 16 requirements from the `project_kettle_v2_5_fidelity_gap_candidates`
project memory. Before any phase started, direct verification against the real codebase (production
source, KDoc, and passing tests — not just `docs/FEATURE_PARITY.md`'s own wording) found that memory, and
`docs/FEATURE_PARITY.md`'s "Deferred" table it was built from, were substantially STALE: several items it
listed as still-deferred had already shipped in v2.0 (Phases 58-62.2), contradicted by `PROJECT.md`'s own
"Validated" section and, for one item (`INNER-03`), by a real passing test whose own name ends in
"-- SHIPPED". `docs/FEATURE_PARITY.md` has been corrected in the same pass as this file.

**Pulled out entirely** (confirmed already shipped, duplicates of already-Validated v2.0 requirements):
- `BOUNDS-02` method-level F-bounds — NOT a Kettle defect at all; real blocker is an unreleased upstream
  `scalac` fix (scala/scala3#27176/#27178, milestoned 3.10.1). Stays Pending/Active in `PROJECT.md`.
- `VALCLASS-10`-equivalent (non-primitive underlying type) — fully shipped, v2.0 Phase 62 (`VALCLASS-03`).
- `DEFARG-05`-equivalent (abstract/interface-member defaults) — fully shipped, v2.0 Phase 58 (`DEFARG-04`).
- `EXTRACT-08`-equivalent (`PermittedSubclasses` consumption) — fully shipped, v2.0 Phase 58 (`EXTRACT-07`).
- `FIDELITY-17`-equivalent (nested plain-class accessor naming) — fully shipped, v2.0 Phase 58
  (`FIDELITY-15`).
- `INNER-03`-equivalent (inner class of generic outer, consumer path) — fully shipped, v2.0 Phase 61
  (`INNER-02`), confirmed via a real passing test (`InnerClassConsumerProofTest.kt`).
- `FIDELITY-18`-equivalent (`class X : Interface<Concrete>` as mixin parent) — fully shipped, v2.0 Phase 61
  (`VALCLASS-06`).

**Narrowed to the real residual** (the broader requirement text was partly already shipped):
- Value class generic/nullable/`Any` position → only the `Any`-typed direct position, and full
  *construction* (not just resolution) of a nullable value-class position, remain refused/incomplete.
  Generic position, non-primitive underlying, standalone nested, standalone interface-implementing, and
  `kotlin.Result` all already ship (v2.0 Phase 62/62.2).
- Nested + interface-implementing value class → only the COMBINATION (a nested chain with an
  interface-implementing intermediate level) remains refused. Each shape standalone already ships.
- `kotlin.Result` direct position → the mapper-level representability gap is already closed (v2.0 Phase
  62.2's dedicated box/unbox bridge). What remains open is why Arrow's real `Raise`-DSL `kotlin.Result`
  call sites are still in the derivation skip list — a re-diagnosis, not a representability fix.

**Not re-scoped, confirmed genuinely still open** (no conflicting Validated entry found): `VARARG-02`,
`ERASURE-02`, `DEFARG-06`, `RAISE-01`, `VALCLASS-13`.

**Dropped as not an engine gap**: function-literal-with-receiver DSL ergonomics (`FIDELITY-16`) —
`docs/FEATURE_PARITY.md` itself already correctly frames this as an absence of matching Scala 3 syntax,
not a Kettle refusal. Nothing for an engine phase to fix; left out of this milestone's requirement list
entirely (see Out of Scope).

This milestone now has **8 requirements across ~6 phases**, not 16/12.

A fourth cluster from the same `FEATURE_PARITY.md` review — delivery/tooling breadth (Metals/BSP, a
`doctor`/dry-run subcommand, a scala-cli-native wrapper, sbt 2.x, Maven Central publication, `.klib` input,
KMP Android target) — was explicitly declined by the user and is NOT part of this milestone. The Arrow
package-facade overload-matching limit (`ARROWFACADE-01`) and full `kotlin-reflect` support are both
separately tracked (the former already closed in v2.4 Phase 82; the latter its own future milestone per
project memory) and are not re-scoped here.

## v1 Requirements

### Erasure & value-class gaps

- [x] **VALCLASS-09**: A `@JvmInline value class` in an `Any`-typed direct function position is consumable
  from a real Scala 3 caller instead of refused, and a nullable value-class position is fully
  *constructible* (not just resolvable) from a real Scala 3 caller.
- [x] **VALCLASS-11**: A NESTED value-class chain with an interface-implementing intermediate level is
  consumable from a real Scala 3 caller instead of refused (the one combination shape the direct-position
  erase mechanism still refuses; each shape standalone already ships).
- [x] **VALCLASS-12**: Arrow's `Raise`-DSL `kotlin.Result`-direct-position call sites (`RaiseKt.result`/
  `toResult`, and `bind`) are re-diagnosed against the real Arrow jar: the direct box bridge now covers a
  function's context parameters and extension receiver, not only its own parameters/return, so
  `result`/`toResult` (both overloads) and `bind` (context-parameter and class-member forms) all execute
  correctly from a real Scala call and are off the derivation skip list — the mapper-level representability
  gap was already closed (v2.0 Phase 62.2); this phase fixed the receiver-dropping root cause. Known gap:
  `ResultKt.flatMap` is also off the skip list (genuinely runtime-backed) but not independently callable
  from Scala, blocked by an unrelated Scala 3 cross-file toplevel-name collision between Arrow's `Either.kt`
  and `Result.kt` — not named in this requirement's own wording.
- [x] **VALCLASS-13**: A value class in a class-member, property, or constructor-parameter position is
  measured end-to-end from a real Scala 3 caller and made consumable if genuinely refused (today
  unmeasured, not confirmed broken — needs its own phase-level research to pin the real residual, which
  may turn out narrower than `docs/FEATURE_PARITY.md`'s current wording).
- [x] **VARARG-02**: A bounded type parameter used as a `vararg` element type (e.g. Arrow's
  `Comparison.kt` `sort` family) erases to its real bound instead of `Object`, so the derived facade
  forwarder resolves instead of being skipped.
- [x] **ERASURE-02**: `Nothing` in a derived top-level/extension/object/context-parameter function's
  parameter or return forwards to kotlinc's real `java.lang.Void` host erasure, while the Scala-facing
  facade keeps scalac's own `scala.runtime.Nothing$` (bridged with a `CHECKCAST` in the forwarder body),
  closing the forwarder skip found in parts of Arrow's `Raise` DSL during v2.4 Phase 82 (a `Nothing`-typed
  class/interface member, and a `Nothing?` parameter typed as Scala `Nothing`, are recorded as measured
  Known gaps, not fixed here).

### Default-argument gaps

- [x] **DEFARG-06**: Any non-empty subset of a method's or primary constructor's non-trailing
  default-valued parameters, optionally together with a trailing suffix, can be omitted from a real Scala 3
  caller by name or position. Each shape is a synthesized overload forwarding through kotlinc's real
  `$default` bounce method or its marker+mask constructor. Recorded as Known gaps: `copy()` keeps trailing +
  single drop; non-suffix trailing-run subsets; over-budget signatures; erasure-colliding subsets.

### Ergonomics, DSL, and small fidelity reach

- [x] **RAISE-01**: Arrow's `Raise` DSL (`either`/`ensure`/`raise`/`recover`) is usable end-to-end from a
  real Scala 3 caller against real published Arrow, with zero engine change — `either`/`recover` are plain
  extension functions plus `Function1` builders, not context-parameter-based apart from the package-facade
  `raise`; a real Scala caller needs an un-annotated lambda literal (Kotlin's declaration-site variance
  forces a doubly-wildcarded `Function1` signature) and explicit type arguments for `recover`'s overload
  family. Known gaps: implementing or calling the `Raise.raise` interface member directly (the Nothing-typed
  interface-member gap), and these Scala call-site rules (consumer guidance, not an engine defect).

## Out of Scope

| Feature | Reason |
|---------|--------|
| Metals/BSP-visible derived symbols for sbt and Mill | Delivery/tooling breadth — explicitly declined by the user for this milestone |
| A `doctor`/dry-run diagnostic subcommand | Delivery/tooling breadth — explicitly declined |
| A true scala-cli-native wrapper | Delivery/tooling breadth — explicitly declined; the shadow-repo approach was already measured as a no-go (v1.3) |
| sbt 2.x support | Delivery/tooling breadth — explicitly declined; measured mutually incompatible with sbt 1.x plugin artifacts (v1.3) |
| Real Maven Central / sbt-plugin-registry publication | Delivery/tooling breadth — explicitly declined; a distribution concern, not a correctness one |
| `.klib` as an input | Delivery/tooling breadth — explicitly declined; a separate binary format needing a new front-end |
| Kotlin Multiplatform Android (`.aar`) target | Delivery/tooling breadth — explicitly declined; a distinct packaging/desugaring model |
| Arrow package-facade overload-matching limit (`ARROWFACADE-01`) | Already closed, v2.4 Phase 82 — not re-scoped here |
| Full `kotlin-reflect` support (`KFunctionN`/`KPropertyN`/`KClass` reflection beyond what v2.3 already shipped) | Separately tracked as its own future milestone per project memory |
| `BOUNDS-02` (method-level F-bounds) | NOT a Kettle defect — real blocker is an unreleased upstream `scalac` fix (scala/scala3#27176/#27178, milestoned 3.10.1); stays Pending/Active in `PROJECT.md` until that ships |
| Value class in generic position, over a non-primitive underlying type, standalone nested, standalone interface-implementing, `kotlin.Result` representability | Already shipped, v2.0 Phase 62/62.2 (`VALCLASS-03`/`04`/`05`) — confirmed via `Scala3TypeMapping.kt`'s own KDoc and `ValueClassAcceptanceTest.kt`'s own KDoc |
| Default argument values on abstract/interface members | Already shipped, v2.0 Phase 58 (`DEFARG-04`) |
| `PermittedSubclasses` attribute consumption | Already shipped, v2.0 Phase 58 (`EXTRACT-07`) |
| Nested plain-class `val` accessor naming | Already shipped, v2.0 Phase 58 (`FIDELITY-15`) |
| Inner class of a generic outer, consumer path | Already shipped, v2.0 Phase 61 (`INNER-02`) — confirmed via a real passing test |
| `class X : Interface<Concrete>` as an applied mixin parent | Already shipped, v2.0 Phase 61 (`VALCLASS-06`) |
| Function-literal-with-receiver DSL ergonomics | Not an engine gap — Scala 3 has no literal syntax equivalent to Kotlin's implicit-receiver lambda body; `docs/FEATURE_PARITY.md` already correctly documents this as a language-level absence, not a Kettle refusal |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|--------------|-------|--------|
| VALCLASS-09 | Phase 83 | Complete |
| VALCLASS-11 | Phase 83 | Complete |
| VALCLASS-13 | Phase 84 | Complete |
| VARARG-02 | Phase 85 | Complete |
| ERASURE-02 | Phase 86 | Complete |
| DEFARG-06 | Phase 87 | Complete |
| RAISE-01 | Phase 88 | Complete |
| VALCLASS-12 | Phase 88 | Complete |

**Coverage:**
- v1 requirements: 8 total
- Mapped to phases: 8/8
- Unmapped: 0 ✅ (ROADMAP.md created 2026-10-13 — Phases 83-88, 6 phases)
- Complete: 8/8 (VALCLASS-09, VALCLASS-11, VALCLASS-13, VARARG-02, ERASURE-02, DEFARG-06, RAISE-01,
  VALCLASS-12) — milestone v2.5 closes 6/6 phases, 8/8 requirements

---
*Requirements defined: 2026-10-13*
*Last updated: 2026-10-18 — Phase 88 (Raise DSL & kotlin.Result Direct-Position Reach) closed: RAISE-01 and
VALCLASS-12 both ticked Complete. v2.5 now 6/6 phases, 8/8 requirements. RAISE-01 needed zero engine change:
real Scala `either`/`ensure`/`raise`/`recover` calls execute through the derived package facade (an
un-annotated lambda literal and, for `recover`, explicit type arguments); the `CONTEXT_RECEIVER_OR_RAISE`
gate is dead code on every real derivation path, regression-pinned, not fixed. VALCLASS-12's real cause was
`RuntimeBackingSpec.buildDirectBoxBridge` dropping a function's context parameters and extension receiver
from its descriptors: `Scala3DefDef.directBridgeReceiver` plus a full context+receiver+params+trailing-
parameter bridge build fixed it, and a fresh, cache-cleared re-measurement of the real `arrow-core-jvm`
skip list found it EMPTY (all 8 pre-fix entries gone) — `result`/`toResult` (both overloads) and `bind`
(context-parameter and class-member forms) all execute on a real JVM. Known gap, disclosed not blocking:
`ResultKt.flatMap` is off the skip list too but not independently callable from Scala, blocked by a Scala
3/Dotty cross-file toplevel-name collision between Arrow's `Either.kt` and `Result.kt`, exposed by the fix
and unrelated to Kettle's own runtime backing. `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` corrected to the
measured boundary; `docs/USAGE.md` gained a Scala call-site guidance section. Single-leg closing gate:
`BUILD FAILED in 48m 23s` with the same 5 pre-existing failure clusters as Phases 83-87
(`kettle-runtime:compileTestScala`, `KettleKmpGroundTruthDualTargetTest`, `DataObjectFixtureTest`,
`RequestBodyFixtureTest`, `Mill/SbtPluginArrowValidationTest`), each freshly reproduced on this phase's own
base commit `d165dbf9a3d85baab17562f49b9e133428568ff7` in a disposable worktree (`PHASE88-GATE: PASS
(disclosed)`).*

*Previously: 2026-10-17 — Phase 87 (Default-Argument Arbitrary-Subset Omission) closed: DEFARG-06 ticked
Complete. `KotlinToScala3Mapper.kt`'s two default-argument overload-enumeration loops (function/method and
primary-constructor) generalized from "trailing suffixes + one non-trailing index" to "trailing suffixes +
every non-empty subset of the non-trailing defaults," under a shared `MAX_DEFAULT_SUBSET_CANDIDATES = 64`
budget with a silent same-shape fallback; zero `kettle-tasty-emitter`/`CaseClassSynthesis`/`copy()` changes
(both were already mask-generic). Real kotlinc -> Kettle -> scalac (`-Werror`) -> JVM execution proved a
non-adjacent, non-trailing, multi-parameter drop for a function, an instance method, and a primary
constructor; RED-confirmed on the mapper reverted to its pre-fix state. SC2 zero-regression sweep (incl.
`copy()` partial application) and SC3 (Arrow's `MemoizedDeepRecursiveFunction`, single-default path) both
green; a base-vs-HEAD real-library diagnostic delta across Arrow/http4k/fidelity suites was byte-identical
(zero new `DEFAULT_ARGUMENT` diagnostics). `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` narrowed to the
measured shipped mechanism, keeping `copy()`'s own trailing + single non-final drop scope visible as a
separate, unchanged mechanism. Single-leg closing gate: `BUILD FAILED in 59m 39s` with the same 5
pre-existing failure clusters as Phases 83-86 (`kettle-runtime:compileTestScala`,
`KettleKmpGroundTruthDualTargetTest`, `DataObjectFixtureTest`, `RequestBodyFixtureTest`,
`Mill/SbtPluginArrowValidationTest`), each freshly reproduced on this phase's own base commit
`100ab3c133faf04db64060db56aeae0ddea46e8f` in a disposable worktree (`PHASE87-GATE: PASS (disclosed)`).*

*Previously: 2026-10-17 — Phase 86 (Nothing-to-Void Erasure) closed: ERASURE-02 ticked Complete. A new
kotlincHost erasure mode and emitter-only KOTLINC_HOST_ALIASES table (scala.Nothing -> java.lang.Void) feed
the module-facade forwarder's HOST descriptor, bridged to the facade's own scalac-erased
scala.runtime.Nothing$ descriptor with a CHECKCAST; both scalac-side REFERENCE_ALIASES tables (JvmDescriptors,
JvmErasure) stay byte-identical. Re-measured against the real arrow-core-jvm:2.2.3 jar: the pre-fix 10-entry
skip list's two Nothing$-naming entries (RaiseKt.getValue, RaiseContextualKt.raise) are absent post-fix; the
other 8 (kotlin.Result direct-position, RaiseContextualKt.bind ambiguity, owned by Phase 88) are unchanged. A
real -Werror Scala 3 consumer executes Arrow's real context-parameter raise on a real JVM. A Nothing-typed
class/interface member (including Arrow's own Raise.raise) and a Nothing?-as-Null parameter typing are
recorded as measured Known gaps, not fixed here.*
*Previously: 2026-10-16 — Phase 85 (Bounded Vararg Element Erasure) closed: VARARG-02 ticked Complete.
JvmDescriptors.descriptorOf's and JvmErasure.descriptorOf's scala.Array[T] branches now forward
typeParamBounds into the element-type recursion, so a bounded vararg element erases to its bound instead of
Object; re-measured against the real arrow-core-jvm:2.2.3 jar (Comparison.sort's bounded overload no longer
in the derivation skip list) and a real Scala 3 T-star consumer call.*
