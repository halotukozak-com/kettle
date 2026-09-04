# Roadmap: Kettle

## Overview

Kettle builds a Kotlin compiler plugin that emits Scala 3 TASTY, letting a Scala 3 project depend on a Kotlin library
with native fidelity. Because no public TASTY writer exists, the journey started by proving a verification harness and a
standalone emitter could each be trusted in isolation, then built a Kotlin IR pipeline through progressively harder
mappings (core types, data classes, sealed hierarchies, extension functions, method bodies), closed with a real-world
stress test against Arrow, made the Scala/Kotlin version matrix configurable, and finished with context parameters and
`Mirror` support. **v1.1** deepens per-construct fidelity: it formalizes the post-v1.0 gap-closure work as tracked
requirements, finishes default argument values, adds new constructs (`typealias`, interface delegation, `inner class`,
complex type bounds), ships value-class / unsigned pass-through, and either resolves or formally descopes the one
architectural gap blocking generic-constructor type inference.

## Milestones

- ✅ **v1.0 Kotlin-to-Scala 3 TASTY Bridge** — Phases 1-10 (shipped 2026-08-28) — see
  [`.planning/milestones/v1.0-ROADMAP.md`](milestones/v1.0-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- ✅ **v1.1 Extended Kotlin Fidelity** — Phases 11-18 (SHIPPED 2026-09-04)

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

### ✅ v1.1 Extended Kotlin Fidelity — Phases 11-18 (SHIPPED 2026-09-04)

**Milestone Goal:** Deepen Kotlin→Scala 3 TASTY fidelity — formalize the 2026-08-29 post-v1.0 gap-closure work as
tracked requirements, finish default argument values, add new constructs (`typealias`, interface delegation,
`inner class`, complex type bounds), ship value-class / unsigned-primitive pass-through, and resolve (or formally
descope) the generic-constructor type-inference gap (FEATURE-PARITY row 27).

**Cross-cutting rules for every v1.1 phase:**

- Rung-3 evidence for every requirement tick — real kotlinc → real Kettle plugin → real scalac → **real JVM execution**
  (`ScalaOracle.invokeObjectMethod` asserting a concrete value, never `.compile().success`), on **both** matrix legs
  (Scala 3.3.8 and 3.8.4) **independently**, plus `out.attribution.runtimeBacking.skipped.isEmpty()`.
- `examples/feature-showcase` and `examples/arrow-showcase` **rebuilt** (not just typechecked) on both legs at every
  phase close.
- Pickler/nested-class tripwires green after any pickler-symbol change: `MirrorAcceptanceTest` (generic + nested
  sealed), nested-sealed tests, `TastyQueryReadBackTest`, `NestedClassShapeAcceptanceTest`, all `*GroundTruthTest`.
- **Sequential** plan execution within every phase (concurrent-Gradle-build hazard).
- Only a phase's **designated closing plan** ticks its requirement IDs; measurement / spike / ground-truth plans carry
  **no** requirement ID.

- [x] **Phase 11: Retroactive Formalization & Row 27 Spike** — Formalize the post-v1.0 gap-closure work as tracked v1.1
  requirements with hardened acceptance tests; produce a written go/no-go on generic-constructor inference (completed
  2026-08-30)
- [x] **Phase 12: Type Aliases & Interface Delegation** — `typealias` → Scala 3 `type` alias; `class X : Y by z` exposes
  the full delegated surface (completed 2026-09-02)
- [x] **Phase 13: Inner Classes** — Single-level `inner class` constructible with a wired outer reference, or safe
  refusal closing today's silent trap (completed 2026-09-03)
- [x] **Phase 14: Default Argument Values (Full)** — `copy()` partial args, non-trailing defaults, constructor /
  secondary-constructor defaults (completed 2026-09-03)
- [x] **Phase 15: Complex Type-Parameter Bounds** — `ANDtype` intersection-bound *emission* shipped; **BOUNDS-01 itself
  deferred to v2** (rung-3 runtime blocked by a Kotlin↔Scala `erasedGlb` erasure divergence for all-interface bounds —
  user decision 2026-09-03) (completed 2026-09-03)
- [x] **Phase 16: Generic-Constructor Type Inference & F-Bounds** — `Box(x)` / `new Box(x)` infer `T`
  (GENINFER-02 shipped, fast-leg evidence); **BOUNDS-02 deferred to v2 in FULL** (both class-level and
  method-level f-bounds refused with a located diagnostic — user decision 2026-09-03) (completed 2026-09-03)
- [x] **Phase 17: Value Classes & Unsigned Primitives** — `@JvmInline value class` and `UInt`/`ULong`/`UByte`/`UShort`
  pass-through, table-stakes only; **FULL SHIP (fast leg)** — VALCLASS-01/02 "Validated (fast leg)", the deep-cut
  deferred to v2 with located diagnostics; both-legs (3.3.8) confirmation batched into Phase 18 (completed 2026-09-04)
- [x] **Phase 18: Milestone Validation** — `examples/feature-showcase` demonstrates every new v1.1 construct, both legs,
  in CI; both-legs gate green with zero 3.3.8-only regressions; VALID-01 ticked, v1.1 SHIPPED (completed 2026-09-04)

### Phase 11: Retroactive Formalization & Row 27 Spike

**Goal**: The 2026-08-29 post-v1.0 gap-closure work becomes tracked v1.1 scope with hardened rung-3 acceptance tests on
both legs, and a written go/no-go verdict on generic-constructor inference (row 27) exists with the measurement evidence
needed to scope Phase 16. Zero pickler-production-code risk — bookkeeping, test hardening, and a measurement-only spike.
**Depends on**: Phase 10 (v1.0 complete)
**Requirements**: FIDELITY-01a, FIDELITY-02, FIDELITY-03, FIDELITY-04, FIDELITY-05, FIDELITY-06, FIDELITY-14, FUTURE-07,
FUTURE-10, FUTURE-11, GENINFER-01 **Success Criteria** (what must be TRUE):

1. A Scala consumer exercises each formalized construct — a named-argument call against emitted parameter names, an
   `operator fun` symbolic alias (`a + b`), a nullable `Int?` return that comes back as `java.lang.Integer`, a delegated
   `val` and `var` read then reassigned, a `companion object { operator fun invoke }` factory call, a `fun interface`
   SAM lambda, a callable reference passed as a function value, a `T.() -> R` literal invoked with the receiver as
   leading arg, and a mutable class-body `var` reassigned — and every one compiles `-Werror` and `invokeObjectMethod`
   returns the asserted concrete value on both 3.3.8 and 3.8.4.
2. Every formalized acceptance test asserts `out.attribution.runtimeBacking.skipped.isEmpty()` and
   `out.kettleWarnings.isEmpty()` (not `.compile().success`), and `internal` members are confirmed genuinely absent from
   emitted TASTY (a Scala consumer cannot resolve them).
3. A written GENINFER-01 go/no-go decision exists, backed by ground-truth cross-scope `SHAREDtype` byte dumps for
   `class Box[T]` and `class Pair[A, B]` on both 3.3.8 and 3.8.4, a throwaway-branch prototype validated by
   `TastyQueryReadBackTest` + a real `new Box(Circle(1.0))` inference test + the full acceptance suite on both legs, and
   a measured regression list.
4. `examples/feature-showcase` and `examples/arrow-showcase` rebuild green on both legs; the full downstream test gate
   is green on both legs; only the closing plan has ticked the phase's requirement IDs (the spike plan carries none).
   **Plans**: 3 plans (sequential — waves 1/2/3, per the concurrent-Gradle-build hazard)
   Plans:

- [x] 11-01-PLAN.md — Test hardening: `runtimeBacking.skipped` assertion across all 10 acceptance tests, plus the
  FIDELITY-02/03/04 coverage gaps (no requirement IDs)
- [x] 11-02-PLAN.md — Row 27 spike: ground-truth dumps both legs, throwaway-branch prototype, both-legs regression run,
  go/no-go verdict doc — GO (measurement only, no requirement IDs)
- [ ] 11-03-PLAN.md — Closing: full gate both legs + both showcases, then tick all 11 requirement IDs and update
  `FEATURE-PARITY.md`

### Phase 12: Type Aliases & Interface Delegation

**Goal**: A Kotlin `typealias` is a usable Scala 3 `type` alias (monomorphic and alias-to-function-type), and a Kotlin
class using interface delegation (`by`) exposes the full delegated interface surface to a Scala consumer with every
member executing correctly. Both are additive / low-code and barely touch the risky pickler surface. **Depends on**:
Phase 11 **Requirements**: TYPEALIAS-01, TYPEALIAS-02, DELEG-01 **Success Criteria** (what must be TRUE):

1. A Scala consumer names a monomorphic Kotlin `typealias` in a signature it calls, pattern-matches a Kettle-emitted
   case class through the alias, and `derives` a typeclass through the alias — all compile `-Werror` and execute to the
   asserted value on both legs.
2. A Scala consumer uses a Kotlin `typealias` to a function type as an ordinary function value, and `invokeObjectMethod`
   returns the asserted result on both legs.
3. A Scala consumer calls every member of the delegated interface on a `class Store : Repo by backing` instance —
   methods and properties (`val`/`var`) — each forwards to the backing instance and returns the asserted value on both
   legs, and `Store` is usable where a `Repo` is expected.
4. Alias cycles and aliases to unrepresentable targets are refused with a located diagnostic naming the alias and the
   underlying reason; `NestedClassShapeAcceptanceTest`, the Arrow tests, and both showcases stay green on both legs.
   **Plans**: 3 plans (sequential — waves 1/2/3, per the concurrent-Gradle-build hazard)
   Plans:

- [x] 12-01-PLAN.md — Ground truth & delegation probe: real-scalac package-level `TYPEDEF` + function-type-alias shapes
  both legs, `Mirror`/`match` transparency proven by execution, javap/ASM + extractor probe of `DELEGATED_MEMBER`
  forwarders, `12-DELEGATION-PROBE.md` zero-code verdict (measurement only, no requirement IDs) —
  `delegation zero-code: yes`, 12-02 is typealias-only
- [x] 12-02-PLAN.md — `typealias` implementation: extractor `IrTypeAlias` arm, `KTypeAliasDecl` +
  `KFileDecl.topLevelTypeAliases`, mapper `mapTypeAlias` + `$package` wiring + refusals; no pickler change (no
  requirement IDs) — generic/bad-target aliases refused with a located diagnostic, alias cycles rejected by kotlinc,
  real scalac resolves it both legs
- [ ] 12-03-PLAN.md — Closing: rung-3 `TypeAliasAcceptanceTest` + `InterfaceDelegationAcceptanceTest` both legs, full
  gate both legs + both showcases, then tick TYPEALIAS-01/TYPEALIAS-02/DELEG-01 and update `FEATURE-PARITY.md`

### Phase 13: Inner Classes

**Goal**: A single-level Kotlin `inner class` is constructible from Scala with a correctly-wired outer-instance
reference (outer as leading constructor parameter, "Option B") and executes correctly — OR, if measurement shows Option
B is not cheap, the construct is safely refused with a located diagnostic (closing today's silent
`NoSuchMethodError` runtime trap), full support deferred to v2. Both outcomes are milestone-acceptable. **Depends on**:
Phase 12 **Requirements**: INNER-01 **Success Criteria** (what must be TRUE):

1. A ground-truth measurement records the `$outer` field name and constructor descriptor of a Kotlin `inner class` and
   the real-scalac `class Outer { class Inner }` pickled shape, and a written Option-B-vs-safe-refusal decision exists.
2. If Option B ships: a Scala consumer constructs the inner class with the outer instance as leading constructor
   argument and calls a method that reads both outer and inner state, and `invokeObjectMethod` returns the asserted
   value (not a `NullPointerException`) on both legs.
3. If safe refusal ships: a Scala consumer cannot resolve the inner class, a located `INNER_CLASS`-category diagnostic
   fires, sibling declarations are unaffected, and no silent runtime trap remains.
4. `NestedClassShapeAcceptanceTest` (`NESTED_CLASS_TYPEDEF_TAGS` triple), `ArrowEitherAcceptanceTest`,
   `ArrowIorAcceptanceTest`, and `NestedSubtypeAcceptanceTest` are unchanged on both legs; both showcases rebuild green.
   **Plans**: 3 plans (sequential — waves 1/2/3, per the concurrent-Gradle-build hazard)
   Plans:

- [ ] 13-01-PLAN.md — Ground truth: javap the Kotlin `inner class` `$outer` field + ctor descriptor, dump real scalac's
  own native inner class (comparison only), write the machine-readable Option-B-vs-safe-refusal verdict (measurement
  only, no requirement IDs)
- [ ] 13-02-PLAN.md — Implementation or refusal per 13-01's verdict: `KClassDecl.isInner`, extractor outer-param folding
  into `primaryConstructorParams`, mapper-side `INNER_CLASS` refusals for the deferred sub-cases (no requirement IDs)
- [ ] 13-03-PLAN.md — Closing: rung-3 `InnerClassAcceptanceTest` both legs, the mandatory 4-test regression guard, full
  gate both legs + both showcases both consumer legs, then tick INNER-01 and update `FEATURE-PARITY.md`

### Phase 14: Default Argument Values (Full)

**Goal**: Kotlin default argument values work from a Scala consumer for `copy()` partial application, non-trailing
function defaults (single-param drop + trailing run), and constructor / secondary-constructor defaults — completing
FIDELITY-01. Self-contained in mapper + `CaseClassSynthesis` + runtime backing; does not touch
`Scala3TreePickler` or `Scala3TypeMapping`, so it lands before any TYPEPARAM-pickler churn. **Depends on**: Phase 13
**Requirements**: DEFARG-01, DEFARG-02, DEFARG-03 **Success Criteria** (what must be TRUE):

1. A Scala consumer calls a Kettle-emitted data class's `copy()` with a partial argument list (`p.copy(x = 10)`);
   omitted fields keep their current value; `invokeObjectMethod` asserts the result on both legs.
2. A Scala consumer calls a Kotlin function with a non-trailing default (`f(a, b = 1, c)`) omitting the defaulted
   parameter (positionally and named); the field holds the real Kotlin default (not `0`/`null`); full-arity calls still
   work; an erased-signature collision is skipped-with-warning, never aborted.
3. A Scala consumer calls a Kotlin constructor / secondary constructor omitting the defaulted parameters (`new Foo(1)`);
   the omitted fields hold the Kotlin defaults; asserted on both legs.
4. The emitted `DEFDEF` / constructor parameter lists contain no `DefaultConstructorMarker` and no `int mask` (verified
   by grepping the pickled tree); `out.attribution.runtimeBacking.skipped.isEmpty()`; both showcases rebuild green on
   both legs. The ground-truth plan carries no requirement ID. **Plans**: 5 plans (sequential — waves 1/2/3/4/5, per the
   concurrent-Gradle-build hazard)
   Plans:

- [ ] 14-01-PLAN.md — Ground truth: kotlinc's real constructor-default JVM ABI (marker+mask, proven by reflective
  execution), real scalac's auxiliary-constructor TASTY shape vs. an ordinary method's, the native
  `copy$default$N` reference dump, and today's two consumer gaps pinned; writes the three machine-readable verdict lines
  (`ctor default abi:`, `aux ctor route:`, `secondary ctor scope:`) that 14-02/03/04 branch on (measurement only, no
  requirement IDs)
- [ ] 14-02-PLAN.md — DEFARG-02 implementation: mask-driven dummy interleaving in
  `DefaultForwarderRuntimeBacking.emitBody` (the trailing path stays byte-identical), the non-trailing single-drop
  mapper trigger, a `JvmErasure` deliberate duplicate in `kettle-mapper`, and the mandatory erased-signature collision
  guard refusing with a located `DEFAULT_ARGUMENT` diagnostic (no requirement IDs)
- [ ] 14-03-PLAN.md — DEFARG-01 implementation: `Scala3CopyOverload` + `CaseClassSynthesis.copyOverloads` +
  `GETFIELD`-sourced `CaseClassRuntimeBacking` bytecode; deliberately NOT Scala's `HASDEFAULT`/`DEFAULTGETTER`
  mechanism, so `Scala3TreePickler.kt` stays byte-identical (no requirement IDs)
- [ ] 14-04-PLAN.md — DEFARG-03 implementation per 14-01's verdict: reduced-arity `<init>` overloads delegating into
  kotlinc's own marker+mask constructor via `CtorDefaultForwarderRuntimeBacking`; secondary constructors either
  implemented or given a located, scoped refusal (no requirement IDs)
- [ ] 14-05-PLAN.md — Closing: mandatory regression guard (`DefaultArgumentGroundTruthTest` unedited, pickler goldens,
  `TastyQueryReadBackTest`, Arrow, `MirrorAcceptanceTest`), criterion-4 TASTY read-back, full gate both legs + both
  showcases both consumer legs, then tick DEFARG-01/02/03 and update `FEATURE-PARITY.md`

### Phase 15: Complex Type-Parameter Bounds

**Goal**: A Kotlin type parameter with multiple upper bounds (`where T : A, T : B`) is emitted as a Scala 3 intersection
bound (`T <: A & B`), replacing the current `MULTIPLE_UPPER_BOUNDS` refusal. Additive `ANDtype`
pickler branch at the three type-param call sites; the single-bound path stays byte-identical. This is the low-risk
warm-up before the symbol-sharing pickler work in Phase 16. **Depends on**: Phase 14 **Requirements**: BOUNDS-01
**Success Criteria** (what must be TRUE):

1. A ground-truth dump confirms scalac 3.3.8 and 3.8.4 both accept `ANDtype` directly in `TYPEBOUNDStpt` hi-position
   (native `def f[T <: A & B]` dumped first).
2. A Scala consumer instantiates a Kotlin class whose type parameter has `where T : A, T : B` with a type argument
   satisfying both bounds, calls a method on it, and `invokeObjectMethod` returns the asserted value on both legs; a
   type argument satisfying only one bound is rejected at compile time.
3. The single-bound path stays byte-identical (existing golden-byte guards, `TastyQueryReadBackTest`,
   `MirrorAcceptanceTest` green on both legs); a bound referencing an unrepresentable type inherits the refusal with a
   located diagnostic.
4. Both showcases rebuild green on both legs; the full downstream test gate is green on both legs independently.
   **Plans**: 3 plans (sequential — waves 1/2/3, per the concurrent-Gradle-build hazard; fast-leg-only per STATE.md §
   "v1.1 Phases 14-17 — fast-leg-only execution", both legs batched into Phase 18)
   Plans:

- [ ] 15-01-PLAN.md — Ground truth: dump real scalac's `ANDtype` `TYPEBOUNDStpt`/`TYPEBOUNDS` hi-position tag tree
  (method + class, 2 and 3 bounds) on BOTH legs, prove acceptance + execution, write the `andtype hi-position:` /
  `andtype nesting:` verdict (measurement only, no requirement IDs)
- [ ] 15-02-PLAN.md — Implementation: additive `Scala3TypeParam.additionalUpperBounds`; replace the mapper's
  `MULTIPLE_UPPER_BOUNDS` refusal + relax `typeParamIsMappable`; new `ANDtype` writer + shared `upperBoundTree` helper
  at all three pickler sites (single-bound path byte-identical); flip the four stale refusal test sites; rung-3
  `MultipleUpperBoundsAcceptanceTest` (no requirement IDs)
- [ ] 15-03-PLAN.md — Closing: golden-byte guard + fast-leg full gate + fast-leg showcase rebuilds, then tick BOUNDS-01
  "Validated (fast leg)" and add the FEATURE-PARITY row + dated footer (provisional pending Phase 18)

### Phase 16: Generic-Constructor Type Inference & F-Bounds

**Goal**: Contingent on the Phase 11 "go" verdict, a Scala consumer can construct a Kettle-emitted single-type-parameter
generic class with the type argument inferred (`Box(Circle(1.0))` and
`new Box(Circle(1.0))` both resolve `T = Circle`); class-level f-bounded type parameters are emitted correctly. On a
"no-go" verdict, `new Box[Circle](...)` is documented as the permanent form and GENINFER-02 is closed won't-fix
(descoped, not a failure) — the milestone is not blocked. This is the one Invariant-1-breaking change; it is a
dedicated, single-feature phase so any regression is unambiguously attributable. **Depends on**: Phase 15, Phase 11
(GENINFER-01 verdict)
**Requirements**: GENINFER-02, BOUNDS-02 **Success Criteria** (what must be TRUE):

1. On "go": a Scala consumer writes `Box(Circle(1.0))` and `new Box(Circle(1.0))` and both resolve `T = Circle`, compile
   `-Werror`, and `invokeObjectMethod` returns the asserted value on both legs; `new Box[Circle](...)` still works.
2. On "go": `TastyQueryReadBackTest` reports identical trees for unchanged generic classes; `MirrorAcceptanceTest`
   (generic + nested sealed), the nested-sealed tests, and the full Arrow acceptance suite are green on both legs
   independently.
3. A Scala consumer uses a class-level f-bounded type parameter (`class Sorter<T : Comparable<T>>`) — compiles and
   executes to the asserted value on both legs; method-level f-bounded self-reference ships only if the shared-symbol
   mechanism resolved it, otherwise stays refused with a located diagnostic.
4. On "no-go": `GenericConstructorInferenceAcceptanceTest`'s PINNED assertions stay as-is, `FEATURE-PARITY.md` row 27 is
   marked won't-fix, and REQUIREMENTS.md records GENINFER-02 as descoped; class-level f-bounds (BOUNDS-02) still ship.
5. Both showcases rebuild green on both legs. Ground-truth / prototype plans carry no requirement ID.

**Plans**: 4 plans (all complete — Phase 16 CLOSED 2026-09-03)

- [ ] 16-01-PLAN.md — ground truth + throwaway prototype: pinned the class-level f-bound throw, dumped native scalac
  f-bound shape, re-confirmed the 11-02 GO verdict, resolved Open Question 1 (no requirement ID)
- [ ] 16-02-PLAN.md — GENINFER-02 + BOUNDS-02 class-level: pickled `primaryConstructor` exactly like a generic method
  (`Picked`, own `patchScopeCounter` scope, `selfAwareConstructorLevelTypeParam`/`selfAwareCtorParamTpt`); flipped the
  inference tests; added `GOLDEN_GENERIC_CTOR_ASTS` (no requirement ID)
- [ ] 16-03-PLAN.md — BOUNDS-02 method-level: `FBoundAcceptanceTest` (class-level rung-3 + negative control +
  multi-bound-with-f-bound-component); measured method-level hits Phase 15's Problem B → REFUSED, both levels now
  refused with a located diagnostic (no requirement ID)
- [ ] 16-04-PLAN.md — closing: fast-leg full gate (1141 tests, 0 failures) + both showcases + the complete mandatory
  regression guard (240 tests, 0 failures, byte-unmoved); ticked GENINFER-02 `[x]` "Validated (fast leg)"; BOUNDS-02
  `[~]` "deferred to v2" (both levels refused, mirroring BOUNDS-01); FEATURE-PARITY row 27 → Complete + new deferred
  f-bounds row + dated footer; both-legs (3.3.8) confirmation of GENINFER-02 flagged as the #1 Phase-18 item

### Phase 17: Value Classes & Unsigned Primitives

**Goal**: A Kotlin function taking or returning a single-field `@JvmInline value class` (over a primitive or
`String`), or an unsigned primitive (`UInt`/`ULong`/`UByte`/`UShort`), is callable from Scala and executes correctly —
via erase-to-underlying plus forwarding to the real mangled method name read from the compiled
`.class`. Table-stakes pass-through only; the deep-cut stays refused. Largest surface, touches both shared files, so it
is last of the feature phases and positioned so a "refuse more sub-cases" outcome is still a milestone success.
**Depends on**: Phase 16 **Requirements**: VALCLASS-01, VALCLASS-02 **Success Criteria** (what must be TRUE):

1. `ValueClassGroundTruthTest` records the full `constructor-impl` / `box-impl` / `unbox-impl` method set and the
   box-vs-erase position matrix for a 1-field value class and for `kotlin.UInt`, and the opaque-vs-`AnyVal` target shape
   is measured on both legs (a native `opaque type` dumped first).
2. A Scala consumer passes a value into a Kotlin function taking a value-class parameter and receives the value-class
   return of another Kotlin function, and `invokeObjectMethod` asserts the concrete round-trip value on both legs.
3. A Scala consumer calls a Kotlin function taking and returning `UInt`/`ULong`/`UByte`/`UShort` and
   `invokeObjectMethod` asserts the concrete value on both legs.
4. Value class at a generic / nullable / `Any` position, non-primitive underlying type, nested value class, and
   `kotlin.Result` stay refused with a located diagnostic; `out.attribution.runtimeBacking.skipped.isEmpty()` for the
   shipped sub-cases; both showcases rebuild green and the full downstream gate is green on both legs. The ground-truth
   plan carries no requirement ID. **Plans**: 4 plans (sequential — waves 1/2/3/4, per the concurrent-Gradle-build
   hazard; fast-leg-only per STATE.md § "v1.1 Phases 14-17 — fast-leg-only execution", both legs batched into Phase 18)
   Plans:

- [x] 17-01-PLAN.md — Ground truth: kotlinc value-class ABI + box-vs-erase matrix + UInt/interface-impl IR probes
  (`ValueClassIrProbeTest`, 10 tests both legs), native `opaque type` reference dump (`ValueClassGroundTruthTest`, 4
  tests both legs), today's refusal pinned, `17-VALUE-CLASS-VERDICT.md` written. **Verdict: `target shape:
  erase-everywhere` / `valclass-01 route: ship` / `valclass-02 route: rides-01` / `valclass scope: functions` /
  `iface-impl guard: targeted`.** Measurement only, ZERO production code, no requirement IDs. Commits
  `11b8c79`/`90f4fc3`/`0ed98e4`; fast-leg full gate green (8m 2s).
- [x] 17-02-PLAN.md — VALCLASS-01 table-stakes SHIPS (fast leg): `KTypeRef.valueClassUnderlying` (works for
  `kotlin.UInt`), `Scala3TypeMapping.tableStakesValueClassUnderlying` erase at the `mapFunction` return + value-param
  sites (position-scoped; refusal chains byte-unchanged), `ModuleFacadeRuntimeBacking` `.class`-scan of kotlinc's
  `-<hash>` mangle (0/>1 → located skip). `Scala3TreePickler.kt` byte-identical (no pickler need found).
  `raw(stretch(3.0))==6.0`, `label(greet("bob"))=="hi bob"` from a `-Werror` consumer; `kettle.sample.Meters`
  unresolvable. Unsigned primitives already ride it. Commits `7823901`/`f758b16`/`d55c176`/`d9aa080`; full fast-leg
  gate green (8m 51s). No requirement IDs.
- [x] 17-03-PLAN.md — VALCLASS-02 SHIPS (fast leg): `UInt`/`ULong`/`UByte`/`UShort` ride VALCLASS-01's erase+mangle
  mechanism unchanged (`valclass-02 route: rides-01`, `SANCTIONED_UNSIGNED_PRIMITIVES` carve-out); iface-impl guard
  (`targeted`) + explicit `kotlin.Result` diagnostic; nullable / non-primitive-underlying / interface-impl /
  `kotlin.Result` all refused with a located `FUTURE-05` diagnostic; Arrow `@JvmInline` baseline confirmed at 106.
  Commits `8c3473d`/`525d1ba`/`cd75d84`; full fast-leg gate green. No requirement IDs.
- [x] 17-04-PLAN.md — Closing: **FULL SHIP.** Fast-leg full gate green (1194 tests) + every Phase-17 test class and the
  complete mandatory regression guard re-run `--rerun` green + byte-unmoved (26 classes / 209 tests; Phase 15 `ANDtype`
  + Phase 16 generic-constructor inference re-confirmed) + both showcases rebuilt clean on 3.8.4. VALCLASS-01 and
  VALCLASS-02 ticked `[x]` "Validated (fast leg)"; FEATURE-PARITY.md value-class/unsigned rows moved Deferred →
  Complete in place (73% → 80%), dated 2026-09-04 footer. `Scala3TreePickler.kt` byte-identical across the whole
  phase. Zero production code changed. Both-legs (3.3.8) confirmation batched into Phase 18.

### Phase 18: Milestone Validation

**Goal**: `examples/feature-showcase` demonstrates every new v1.1 construct end-to-end, real kotlinc → real Kettle
plugin → real scalac → real JVM execution, on both matrix legs in CI — the milestone's falsifiable acceptance bar.
**Depends on**: Phase 17 **Requirements**: VALID-01 **Success Criteria** (what must be TRUE):

1. `examples/feature-showcase` is extended with real Scala consumer code exercising DEFARG-01..03, VALCLASS-01/02,
   TYPEALIAS-01/02, DELEG-01, INNER-01 (or its documented refusal), BOUNDS-01, and GENINFER-02 if shipped.
2. The showcase builds and runs real kotlinc → real Kettle plugin → real scalac → real JVM, asserting concrete returned
   values, on both 3.3.8 and 3.8.4 in CI.
3. `examples/arrow-showcase` rebuilds green on both legs and the full downstream test gate (867+ tests, 5 modules) is
   green on both legs independently.
4. `FEATURE-PARITY.md` and REQUIREMENTS.md traceability reflect the final v1.1 status (shipped / descoped) of every
   requirement. **Plans**: 4 plans (sequential — waves 1/2/3/4, per the concurrent-Gradle-build hazard)
   Plans:

- [x] 18-01-PLAN.md — Showcase extension: real Kotlin fixtures + assertion-bearing `Main.scala` demos for
  DEFARG-01/02/03, VALCLASS-01/02, TYPEALIAS-01/02, DELEG-01, INNER-01, GENINFER-02; removes the stale
  GENINFER-02 workaround comment (no requirement IDs)
- [x] 18-02-PLAN.md — CI wiring: `scala-cli` setup step + matrixed `feature-showcase`/`arrow-showcase` run
  steps in `.github/workflows/ci.yml`, both matrix legs (no requirement IDs)
- [x] 18-03-PLAN.md — The milestone's single both-legs gate: full `./gradlew build --continue` + the complete
  mandatory regression guard + both showcases rebuilt, on 3.3.8 then 3.8.4 sequentially; `18-03-GATE-EVIDENCE.md`
  (no requirement IDs)
- [x] 18-04-PLAN.md — Closing: reconcile REQUIREMENTS.md/FEATURE-PARITY.md to final both-legs-confirmed
  status, then tick VALID-01 and update STATE.md/ROADMAP.md to record v1.1 as shipped

## Progress

**Execution order:** Phases execute in numeric order: 11 → 12 → 13 → 14 → 15 → 16 → 17 → 18.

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

**v1.0: 10/10 phases, 68/68 plans, 100% complete.**
**v1.1: 8/8 phases, 29 plans complete — MILESTONE COMPLETE.** (*Phase 15 closed with BOUNDS-01 deferred to v2 —
emission shipped; Phase 16 closed with GENINFER-02 shipped and BOUNDS-02 deferred to v2 in full — both
class-level and method-level f-bounds refused; Phase 17 closed FULL SHIP — VALCLASS-01/02 shipped, value-class
deep-cut deferred to v2 with located diagnostics; Phase 18 ran the milestone's single both-legs gate
(3.3.8 + 3.8.4, zero 3.3.8-only regressions found) and discharged every "fast-leg-provisional" tick from
Phases 14-17 — DEFARG-01/02/03, GENINFER-02, VALCLASS-01/02 all confirmed on both matrix legs, VALID-01
ticked. v1.1 "Extended Kotlin Fidelity" SHIPPED 2026-09-04: 22/22 tickable requirements Validated, BOUNDS-01/02
deferred to v2.)
