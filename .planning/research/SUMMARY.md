# Project Research Summary

**Project:** Kettle — v1.1 "Extended Kotlin Fidelity"
**Domain:** Kotlin compiler plugin emitting Scala 3 TASTY — per-feature fidelity extension of a shipped v1.0
**Researched:** 2026-08-29
**Confidence:** HIGH (with four deliberately-deferred measurement gaps, each owned by a spike/ground-truth task)

## Executive Summary

Kettle v1.1 is not a greenfield effort — it is a bounded fidelity extension of a shipped, Arrow-validated
v1.0 pipeline (Kotlin IR -> neutral model -> Scala3-tree mapper -> hand-built TASTY pickler -> ASM
runtime-backing pass -> both-legs real-scalac acceptance). The milestone scope is **locked**: seven feature
areas plus one zero-risk retroactive-formalization task. Research therefore feeds requirements + roadmap
structure, not a go/no-go. All three solution researchers (STACK, ARCHITECTURE, PITFALLS) independently
converged on the same shape of answer: **no new dependencies, five existing modules, work clusters cleanly by
which shared file it touches, and the risk is concentrated in `Scala3TreePickler.kt` (5 of 7 features) and in
"it typechecked so it works" runtime traps (3 of 7 features synthesize real bytecode).**

The recommended approach is to sequence by *shared-file contention* and *risk*, front-loading a
measurement-only spike for the one architectural change (row 27 generic-constructor inference — genuine
cross-scope address bookkeeping that breaks the pickler's "Invariant 1"), doing the zero-code bookkeeping and
the cheap additive constructs early to stand up `REQUIREMENTS.md`, clustering the measurement-then-implement
constructs in the middle, and keeping the two features most likely to *ship partial* — the row 27 fix and full
value-class support — positioned so that a "refuse more sub-cases" outcome is still a milestone success. Every
feature has an explicit "still refuse these sub-cases" list so the roadmap scopes minimum-viable and does not
over-commit.

The dominant risk is regression, not implementation difficulty. The pickler is golden-byte-guarded and the
same TASTY node can be version-fragile across Scala 3.3.8 (LTS floor) and 3.8.4 (latest). Four features
(row 27, value classes, non-trailing/constructor defaults, inner class) need a `*GroundTruthTest` / spike
measuring *both* the Kotlin JVM ABI and the Scala target shape on *both* matrix legs before any production
change. Mitigation is the project's existing discipline: measured-not-assumed, rung-3 execution evidence on
both legs for every requirement tick, both showcases rebuilt (not just typechecked), and closing-plan-only
requirement-ID bookkeeping (a tracked past bug).

## Key Findings

### Recommended Stack

No stack change. Kettle v1.1 adds **zero** new production or test dependencies. Kotlin stays pinned at 2.4.0
(K2/FIR-only); the TASTY format target stays at **28.3-0** (the version 3.3.8 stamps) — every tag v1.1 needs
(`SHAREDtype` 61, `ANDtype` 165, `HASDEFAULT` 31, `OPAQUE` 35, `TYPEDEF` 131, `LAMBDAtpt`, `SELECTtpt`,
`DEFAULTGETTER` name-tag 11) is already present in `tasty-core_3` 3.3.5. Do **not** bump to
`TastyFormat.MajorVersion()`/`MinorVersion()` (that would raise the floor to 28.8). Two features need genuinely
new pickler machinery (value classes: new `RuntimeBackingKind` + name-demangling + opaque-vs-AnyVal shape;
inner class: `SELECTtpt` or an Option-B fallback). The rest extend existing machinery.

**Core technologies (unchanged, load-bearing for v1.1):**
- `org.jetbrains.kotlin:kotlin-compiler` 2.4.0 (`compileOnly`) + `IrGenerationExtension` — post-Fir2Ir,
  pre-JVM-lowering IR access. Note: `InlineClassAbi.mangledNameFor` needs a `JvmBackendContext` that does not
  exist at this stage -> value-class mangled names must be read back from real `.class` bytecode in
  `RuntimeBackingPass` (which already does ASM read-back).
- `org.scala-lang:tasty-core_3` 3.8.4 — `TastyBuffer`/`TastyFormat`/`putNat` primitives only; constants are
  value-stable across 28.x.
- `ch.epfl.scala:tasty-query_3` 1.8.0 — unit-level read-back oracle (`TastyQueryReadBackTest`).
- Embedded `scala3-compiler_3` at 3.3.8 **and** 3.8.4 — the both-legs real-scalac acceptance matrix.

### Expected Features

Seven v1.1 areas plus one formalization task. Detail in FEATURES.md.

**Must have (v1.1 committed scope, all rung-3 both legs):**
- **Interface delegation** (`class X : Y by z`) — likely **zero production code** (`DELEGATED_MEMBER`
  forwarders already pass `isEligibleMember()`); needs a javap probe + acceptance test.
- **`inner class` with outer reference** — closes a live silent runtime trap (currently mapped as static
  nested -> missing `$outer` -> `NoSuchMethodError`). Minimum-viable is **safe refusal** (one `isInner` bool +
  one `refuse()`); target is **Option B** (outer as leading ctor param, reuses all existing machinery).
- **FIDELITY-01 `copy()` partial args** — the idiomatic case-class op; default value is always `this.field`
  (no expression reconstruction). Highest value-to-cost ratio in FIDELITY-01.
- **FIDELITY-01 non-trailing default** (single-param drop + trailing run) with an erased-signature collision
  guard (`MEMBER_NAME_COLLISION`-skip, never abort).
- **Multiple upper bounds** (`where T : A, T : B`) -> `T <: A & B` — delete the `MULTIPLE_UPPER_BOUNDS`
  refusal, add one `ANDtype` pickler branch.
- **`typealias` monomorphic + alias-to-function-type** -> additive top-level `type` (small extractor change,
  reuses existing `Scala3TypeAlias` / `typeAlias()`).
- **Row 27 — generic-constructor type inference** (`Box(x)` / `new Box(x)` infer `T`) — its own phase,
  sequenced after a mandatory spike; highest risk in the milestone.
- **Value class / unsigned pass-through** (FUTURE-05/06) — erase-to-underlying + forward to the real mangled
  method name read from the `.class`; covers one VC param, VC return, `UInt`/`ULong`/... params & returns.
- **Retroactive formalization** of the 2026-08-29 post-v1.0 work (FIDELITY-02..06, FUTURE-07/10/11, mutable
  `var`, FIDELITY-01 named args + trailing defaults) as tracked v1.1 requirements — zero code, acceptance-test
  hardening only.

**Should have (add if the phase has slack):**
- FIDELITY-01 constructor default args (`new Foo(1)`) — new aux-constructor pickling.
- f-bounded class type params (`class Sorter<T : Comparable<T>>`) — shares machinery with row 27.
- `typealias` generic (`type Name[T] = ...`) — needs type-lambda TASTY (`LAMBDAtpt`).
- Value-class deep-cut — VC implementing an interface, VC in generic position, nested VC.

**Defer (v2+):**
- Full path-dependent `inner class` (`val i = new o.Inner(...)`) — needs the `SELECTtpt` shape 08-07 deferred.
- Abstract / interface members with default args — HIGH cost, low marginal value; synthesised trait default
  methods.
- Arbitrary-subset default-arg omission with true Scala default-getters — needs an expression translator
  Phase 7 deliberately avoided.
- Value-class semantic fidelity (unsigned arithmetic semantics, `equals-impl0`, box identity).

### Architecture Approach

The v1.0 five-layer pipeline is unchanged. A new construct touches some subset of: **Extraction**
(`IrModuleExtractor.kt`), **Model** (`KotlinDecls.kt` / `Scala3Tree.kt`, `checkModelPurity`-guarded),
**Mapping** (`KotlinToScala3Mapper.kt` / `Scala3TypeMapping.kt` / `CaseClassSynthesis.kt`,
`refuse`-and-continue), **Pickler** (`Scala3TreePickler.kt`, golden-byte-guarded, "Invariant 1: no address
bookkeeping"), **Runtime backing** (`RuntimeBackingSpec.kt` + `RuntimeBackingPass.kt` + one ASM emitter per
`RuntimeBackingKind`).

**Shared-file contention (the roadmap's primary sequencing constraint):**
1. `Scala3TreePickler.kt` — touched by complex bounds (`ANDtype`), row 27 (architectural symbol-sharing),
   value class (`AnyVal`/`opaque` shape), `typealias` (generic alias), `inner class` (`SELECTtpt`). **5 of 7.**
   Highest risk. Never run two pickler-touching phases in parallel; regenerate golden bytes once per phase.
2. `Scala3TypeMapping.kt` — value class (major), inner class, typealias (edge cases). Keep value-class and
   inner-class in separate phases.
3. `RuntimeBackingSpec.kt` / `RuntimeBackingPass.kt` — FIDELITY-01 (extend `buildDefaultForwarder`, maybe a
   new ctor kind), value class (new `RuntimeBackingKind`). Add a kind and its sidecar parse branch together.
4. `KotlinToScala3Mapper.kt` — nearly every feature, but mostly independent additive branches.

**Two hard constraints (from PROJECT.md):** pickler Invariant 1 (only 08-06's DEFDEF-local `TYPEREFdirect`
exception exists — row 27 would add a second, wider one); and the concurrent-Gradle-build hazard ->
**fully sequential plan execution within every phase**.

### Critical Pitfalls

1. **"It typechecked, so it works."** Every past emergency (`MODULE$` `NoSuchFieldError`, FIDELITY-09/10/11,
   the 2026-08-29 reified + value-class traps) passed a typecheck-only test and threw at runtime.
   Non-negotiable: `ScalaOracle.invokeObjectMethod(...)` runs the emitted symbol and asserts a concrete return
   value, on **both** matrix legs, for every requirement tick. Also assert
   `out.attribution.runtimeBacking.skipped.isEmpty()`, not just `kettleWarnings`.
2. **Row 27 violates Invariant 1 and can silently regress every generic class Kettle emits.** Wrong address
   arithmetic corrupts `TastyReader.base`-relative offsets for the *whole* `ASTs` section. Prevention: a
   standalone measurement/spike phase (ground-truth `SHAREDtype` byte shape on 3.3.8 *and* 3.8.4 — inference
   behaviour genuinely differs across the lines — throwaway-branch prototype, full acceptance suite both legs,
   written go/no-go). Only on "go" does the fix get its own dedicated, single-feature phase.
3. **Value-class encoding that typechecks and throws `InvocationTargetException`.** Undocumented `-<hash>`
   mangling, `constructor-impl`/`box-impl`/`unbox-impl` statics, and position-dependent box-vs-erase.
   Prevention: `ValueClassGroundTruthTest` (javap-dump every method name/descriptor, record which positions
   box), implement only proven sub-cases, keep refusing the rest, read the mangled name from the `.class`
   (never reproduce the hash).
4. **`$default` bitmask ABI + `DefaultConstructorMarker` leak.** Non-trailing masks are arbitrary bit sets,
   not `(1<<n)-1`; a constructor's `$default` marker is `DefaultConstructorMarker`, **not** `Object`.
   Prevention: extend `DefaultArgumentGroundTruthTest` to cover non-trailing, `<init>$default`,
   `copy$default`, interface `$default`; grep the pickled tree to assert **no** `mask`/`Marker` param is
   Scala-visible; `invokeObjectMethod` omitting a *middle* arg and assert the field holds the real Kotlin
   default (not `0`/`null`).
5. **`inner class` — `$outer` NPE, or regression of the `Either.Left` companion-member nesting.** The `inner`
   path must branch *before* the existing `Scala3ObjectDef.nestedClasses` routing and must not change the
   non-`inner` `NESTED_CLASS_TYPEDEF_TAGS` triple. Prevention: measurement (javap `$outer` field + ctor shape;
   compare to real scalac's own `class Outer { class Inner }` dump), plus a mandatory regression-guard task
   (`NestedClassShapeAcceptanceTest`, `ArrowEitherAcceptanceTest`, `ArrowIorAcceptanceTest` unchanged both
   legs).
6. **`typealias` identity-through-alias breaking `Mirror`/pattern-match**, plus cycles and aliases to
   unrepresentable targets. Prevention: ground-truth the transparent `TYPEDEF` shape both legs; hard-refuse
   cycles; route the target through the existing `unrepresentableReason` and propagate the reason; acceptance
   test `derives` + pattern-matches *through* the alias.
7. **Complex bounds — method-level f-bounded self-reference is the same symbol-sharing gap as row 27.** Keep
   method-level f-bounds refused until row 27 resolves; intersection ordering (`A & B`) matters to scalac
   resolution.

## Implications for Roadmap

Reconciling the three independently-proposed orderings (ARCHITECTURE Phases A-E, PITFALLS 1-8, STACK
risk-tiers) into **one recommended sequence**:

### Phase 1: Retroactive formalization + Row 27 spike
**Rationale:** the formalization is pure bookkeeping — it stands up `REQUIREMENTS.md` and hardens the
2026-08-29 acceptance tests, zero code risk, good warm-up. The row 27 spike is **measurement-only** (no
production pickler change) so it co-locates safely; its go/no-go verdict must exist before Phases 5-6 can be
scoped. Sequential execution within the phase.
**Delivers:** FIDELITY-02..06 / FUTURE-07/10/11 / mutable-`var` / named-args / trailing-defaults formalized as
tracked v1.1 requirements with rung-3 acceptance tests; a written row 27 go/no-go with ground-truth
`SHAREDtype` byte dumps (`class Box[T]`, `class Pair[A,B]`) on 3.3.8 **and** 3.8.4, a throwaway-branch
prototype validated by `TastyQueryReadBackTest` + a real `new Box(Circle(1.0))` inference test + the full
acceptance suite both legs, and a measured regression list.
**Addresses:** all formalization requirements; de-risks row 27.
**Avoids:** Pitfall 2 (spike-first discipline), the bookkeeping bug (formalization establishes the file).
**Spike/measurement task — must NOT carry any requirement ID in `requirements-completed`.**

### Phase 2: Cheap additive constructs — `typealias` + interface delegation
**Rationale:** both are low/zero production code, independent, and barely touch the risky pickler surface.
STACK "do first to build confidence"; ARCHITECTURE Phase A; PITFALLS 3-4.
**Delivers:** `typealias` monomorphic + alias-to-function-type as an additive top-level `type`; interface
delegation confirmed end-to-end (or a small mapper tweak if generic-supertype delegation misbehaves).
**Addresses:** `typealias`, interface delegation (FEATURES table stakes).
**Avoids:** Pitfall 4 (javap measurement of `DELEGATED_MEMBER` flags/origin first), Pitfall 6 (transparency
ground-truth, cycle refusal, reason propagation).
**Still refuse:** alias cycles; alias to an unrepresentable target; alias with declaration-site variance if
scalac rejects it; alias to a nested/`inner` reference. Delegation: diamond delegation with conflicting
forwarders; delegate whose type is unrepresentable; `by` to a generic interface with variance conflicts.

### Phase 3: `inner class`
**Rationale:** closes a live silent runtime trap. Measurement-then-implement with a clear regression guard.
Placed mid (PITFALLS 4) rather than last (ARCHITECTURE E) because **Option B** (outer as leading ctor param)
reuses all existing machinery — moderate, not high, effort. If the measurement forces Option A / `SELECTtpt`,
downgrade the deliverable to **safe refusal** (one `isInner` bool + one `refuse()`) and move full support to
v2 — both are milestone-acceptable.
**Delivers:** single-level `inner class` with a correctly-wired outer reference (Option B), or safe refusal.
**Addresses:** `inner class` (FEATURES).
**Avoids:** Pitfall 5 — `$outer` ctor-shape measurement; mandatory regression-guard task on
`NestedClassShapeAcceptanceTest` + Arrow `Either`/`Ior` unchanged both legs; the `inner` branch lands *before*
the companion-member routing.
**Still refuse:** multi-level nested `inner`; `inner` in a companion/`object`; `inner` of a generic outer
until re-measured; anything that would route through the `Either.Left` companion-member path.

### Phase 4: Default argument values, full (FIDELITY-01)
**Rationale:** self-contained in mapper + `CaseClassSynthesis` + runtime backing — **does not touch
`Scala3TreePickler` or `Scala3TypeMapping`**. Early visible win, done before any TYPEPARAM churn so the
`CaseClassSynthesis` edits happen against a stable pickler. ARCHITECTURE Phase B; PITFALLS 5; STACK medium.
**Delivers:** `copy()` partial args; non-trailing default (single-param drop + trailing run) with collision
guard; constructor default args (`new Foo(1)`) if slack.
**Addresses:** FIDELITY-01 remaining cases.
**Avoids:** Pitfall 4 — extend `DefaultArgumentGroundTruthTest` to `<init>$default` / `copy$default` /
non-trailing masks / interface `$default`; per-`mask` interleaved dummies (not a suffix count); grep the
pickled tree for `DefaultConstructorMarker` / `int mask` (both must be absent from Scala-visible signatures).
**Ground-truth task — must NOT carry the FIDELITY-01 requirement ID.**
**Still refuse:** abstract-member defaults with no `$default` host; interface `DefaultImpls`-hosted defaults
if the measurement shows an unstable host; defaults whose *type* (not expression) is unrepresentable;
`@JvmOverloads`-generated Java overloads (ignore, don't double-emit).

### Phase 5+6: Type-parameter & pickler-symbol fidelity — complex bounds, then row 27 fix
**Rationale:** ARCHITECTURE co-locates these (both rewrite the pickler's TYPEPARAM/TYPEBOUNDS/symbol
machinery -> concentrate the golden-byte regeneration and full-Arrow regression gate once). PITFALLS separates
them and sequences bounds strictly *after* the row 27 fix. **Reconciliation:** treat them as one phase with
two ordered waves — complex bounds first (additive, low-risk `ANDtype` warm-up + measurement), row 27 fix
second — **but keep row 27 splittable into its own dedicated phase if the Phase 1 spike or the wave-1 work
shows it is larger than estimated.** Gate on the spike verdict: if "no-go", ship intersection bounds +
class-level f-bounds only, document `new Box[T](x)` as the permanent form, close row 27 as won't-fix.
**Delivers:** `where T : A, T : B` -> `T <: A & B`; (if "go") `Box(x)` / `new Box(x)` type-arg inference for a
single-type-param generic class; class-level f-bounds.
**Addresses:** complex bounds, row 27 (FEATURES).
**Avoids:** Pitfall 1 (single golden-byte + full-Arrow regression gate; `TastyQueryReadBackTest` on
*unchanged* generics; `MirrorAcceptanceTest` generic + nested-sealed green; both legs unpickle independently),
Pitfall 7 (method-level f-bounds in/out decided by the spike outcome).
**Ground-truth tasks (ANDtype shape; row 27 cross-scope patch) — must NOT carry the requirement IDs.**
**Still refuse:** multi-type-param partial inference if the spike shows it needs per-param sharing;
GADT-shaped constructors; inference into a sealed generic root until re-measured; method-level f-bounded
self-reference until row 27 lands; lower-bound clauses (`T >: X`) if unmeasured. **Open question the phase
must resolve:** does a Kettle-emitted generic *data* class already infer through its companion `apply`, or
does `apply` share the same fresh-symbol defect?

### Phase 7: `@JvmInline value class` + unsigned primitives (FUTURE-05/06)
**Rationale:** the single largest item, touches all six modules and both shared files; wants a stable pickler
(post Phases 5-6). Last so a partial ship is acceptable and so the second `Scala3TypeMapping` rewrite is
isolated from the type-param work. All three researchers agree it is last (or near-last).
**Delivers, in two waves:** (a) representability / typecheck-only — remove the refusal, `Scala3TypeMapping`
erase-to-underlying rule, `opaque type` *or* `class ... extends AnyVal` shape; (b) runtime — new
`RuntimeBackingKind` (`VALUE_CLASS_FORWARD`), mangled-name resolution from the `.class`, box/unbox at the
boundary. FUTURE-06 (unsigned) closes for free via a stdlib table row.
**Addresses:** FUTURE-05/06 table-stakes pass-through.
**Avoids:** Pitfall 3 — `ValueClassGroundTruthTest` as task 1 (the full `-impl` / `-<hash>` method set for a
1-field VC and for `kotlin.UInt.plus`; record box vs erase positions); `invokeObjectMethod` round trip both
legs; the opaque-vs-AnyVal decision measured on both legs (`TastyDump` a native `opaque type` first).
**Ground-truth task — must NOT carry the FUTURE-05/06 requirement ID.**
**Still refuse:** VC at a generic / nullable / `Any` position; non-primitive underlying type; nested VC;
`kotlin.Result`; any VC whose `-<hash>` mangling the measurement can't reproduce deterministically (read it
from the `.class` instead).

### Phase Ordering Rationale

- **Bookkeeping + the one architectural spike first** (Phase 1) — unblocks requirement tracking and the
  scoping of Phases 5-6, with zero pickler contention.
- **Cheap additive constructs before pickler-heavy work** (Phases 2-3) — build confidence, close the
  `inner class` runtime trap early, no golden-byte churn.
- **FIDELITY-01 before any TYPEPARAM work** (Phase 4) — it is the only substantial feature that avoids both
  shared hot files; `CaseClassSynthesis` edits want a stable pickler underneath.
- **All TYPEPARAM/symbol pickler work in one phase** (Phases 5-6) — regenerate golden bytes and re-validate
  Arrow once, not repeatedly; contains the one Invariant-1-breaking change; row 27 splittable if it grows.
- **Value classes last** (Phase 7) — biggest surface, wants a settled pickler, positioned so "refuse more
  sub-cases" is still a milestone success.

### Where the researchers disagreed (and the resolution)

1. **Complex bounds placement.** ARCHITECTURE co-locates with row 27 (one regression gate); PITFALLS
   sequences bounds strictly *after* the row 27 fix and keeps method-level f-bounds refused until then.
   **Resolved:** one phase, two ordered waves (bounds warm-up -> row 27), row 27 splittable; method-level
   f-bounds gated on the Phase 1 spike.
2. **Row 27 spike.** PITFALLS mandates a standalone measurement phase with a written go/no-go; ARCHITECTURE
   folds measurement into the fix phase. **Resolved:** adopt PITFALLS — explicit spike in Phase 1 gating the
   fix.
3. **`inner class` scope.** FEATURES' MVP is *safe refusal* (one bool + one `refuse()`); STACK/ARCHITECTURE
   target *Option B* (outer as leading ctor param, reuses existing machinery); *Option A* (`SELECTtpt`,
   path-dependent) is deferred by all three. **Resolved:** target Option B, fall back to safe refusal if the
   measurement shows Option B's runtime backing is costly or `SELECTtpt` is unavoidable.
4. **`inner class` ordering.** PITFALLS mid (#4), ARCHITECTURE last (Phase E). **Resolved:** mid (Phase 3),
   contingent on Option B; if it degrades to Option A, move full support to v2 and ship safe refusal now.
5. **Phase count.** ARCHITECTURE 5, PITFALLS 8, this synthesis 7. The difference is whether the row 27 spike
   and the complex-bounds/row-27 fix are separate phases — kept flexible above.

### Research Flags

Phases needing a measurement/spike task **before** implementation (each is a `*GroundTruthTest` or throwaway
prototype; each must NOT carry the feature's requirement ID):
- **Phase 1 — row 27:** both-legs `SHAREDtype` cross-scope address shape + cross-version inference behaviour;
  throwaway prototype + full acceptance suite + written go/no-go.
- **Phase 3 — inner class:** javap the `$outer` field name + constructor descriptor; real-scalac dump of
  `class Outer { class Inner }`; decide Option B vs `SELECTtpt`.
- **Phase 4 — non-trailing / constructor / `copy()` defaults:** exact `<init>$default` / `copy$default` /
  interface `$default` descriptors, static-ness, host class, `DefaultConstructorMarker` vs `Object`, mask bit
  meaning (disassemble the mask kotlinc itself passes when omitting each specific parameter).
- **Phase 7 — value classes:** full `-impl` / `-<hash>` method set + box/unbox position matrix + the
  opaque-vs-AnyVal target shape (`TastyDump` a native `opaque type` on both legs first).
- **Phase 2 — interface delegation:** lighter — javap the synthesized forwarders'
  name/descriptor/`ACC_SYNTHETIC`/`ACC_BRIDGE` flags and IR `origin` before deciding filter policy.
- **Phase 5 — complex bounds:** confirm scalac 3.3.8 + 3.8.4 accept `ANDtype` directly in `TYPEBOUNDStpt`
  hi-position (`TastyDump` a native `def f[T <: A & B]` first).

Phases with well-documented / already-measured patterns (lighter research):
- **Phase 1 formalization** — the 2026-08-29 work is shipped; only acceptance-test hardening + requirement
  wording.
- **Phase 2 `typealias` monomorphic** — reuses the existing `Scala3TypeAlias` / `typeAlias()` path; small
  extractor change (still needs the transparency ground-truth for the `Mirror`-through-alias question).

### Cross-cutting regression guards every phase must honor

- **Rung-3 execution evidence on both matrix legs** (`-PscalaTestVersion=3.3.8` **and** `3.8.4`,
  independently — never "3.8.4 green, assume 3.3.8"). `invokeObjectMethod` asserting a concrete return value,
  not `.compile(...).success`. Assert `out.attribution.runtimeBacking.skipped.isEmpty()` too.
- **Both showcases rebuilt, not just typechecked:** `examples/feature-showcase` and `examples/arrow-showcase`
  (real Gradle jar + `scala-cli` consumer) on both legs at every phase close.
- **`MirrorAcceptanceTest` (generic + nested sealed), nested-sealed tests, `TastyQueryReadBackTest`, all
  `*GroundTruthTest`, `NestedClassShapeAcceptanceTest` + `NESTED_CLASS_TYPEDEF_TAGS`** green — the tripwires
  for any pickler-symbol or nested-class change.
- **Sequential plan execution within every phase** — the concurrent-Gradle-build hazard; no background
  `./gradlew` while another build runs.
- **Closing-plan-only requirement-ID ticks** — a tracked past bug (`gsd-executor` marked multi-plan
  requirements complete too early). Measurement/spike/ground-truth plans must **not** carry the feature's
  requirement ID in `requirements-completed`; only the designated closing plan does. Diff `REQUIREMENTS.md`
  after each plan finalizes against the plans that actually implement each requirement's full literal text.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | Tooling baseline, TASTY tag numbers, and Kotlin-IR accessor names all verified against the resolved `kotlin-compiler-2.4.0.jar`, `tasty-core_3` 3.3.5/3.3.8/3.8.0/3.8.4 bytecode + `TastyFormat.scala`, and Kettle's own shipped source. MEDIUM only for the recommended Scala-3 target shapes of value classes (opaque vs AnyVal) and inner classes (Option A vs B) — flagged for a spike. No new dependency. |
| Features | HIGH | Every "table stakes" item is measured in-repo (default-arg `$default` ABI, value-class refusal + mangling sample, row-27 root cause, delegation IR shape, type-param bound mapper). MEDIUM for JVM-ABI edges not yet measured against pinned kotlinc 2.4.0 (`<init>$default` marker type, VC mangling-hash reproduction, inner-class `this$0` ctor shape) — each is the first task of its phase. |
| Architecture | HIGH | Read directly against the shipped v1.0 source; every claim cites the concrete file/function. Shared-file contention map and the two hard constraints come straight from PROJECT.md Key Decisions. |
| Pitfalls | HIGH | Pipeline mechanics read directly from `Scala3TreePickler`, `KotlinToScala3Mapper`, `Scala3TypeMapping`, `DefaultForwarderRuntimeBacking`, the acceptance harness, and the 2026-08-29 `FEATURE-PARITY.md` footer. MEDIUM for the exact JVM/TASTY byte shapes each feature must match — deliberately deferred to per-phase measurement, per the project's founding discipline. |

**Overall confidence:** HIGH — the milestone scope is locked, the pipeline is well-understood, and the four
genuine unknowns are each isolated behind a named spike/ground-truth task with a "still refuse" fallback.

### Gaps to Address

- **Row 27 `SHAREDtype` cross-scope byte shape + cross-version (3.3.8 vs 3.8.4) inference behaviour** —
  resolve in the Phase 1 spike; a "no-go" is an acceptable outcome (document `new Box[T](x)` as permanent).
- **Value-class mangling-hash reproduction + box/unbox position matrix + opaque-vs-AnyVal target** — Phase 7
  ground-truth task; implement only proven sub-cases.
- **`<init>$default` / `copy$default` exact descriptors + `DefaultConstructorMarker` slot** — Phase 4
  ground-truth task; grep the pickled tree to prove no marker/mask leaks into Scala-visible signatures.
- **`inner class` `$outer` ctor shape + Option A/B decision** — Phase 3 measurement; downgrade to safe
  refusal if Option B is not cheap.
- **Generic data class `apply`-inference** — does the companion `apply` share row 27's fresh-symbol defect?
  Untested; the Phase 5-6 work must resolve it.
- **Abstract / interface-member default host (`DefaultImpls`) stability** — measure in Phase 4; likely defer
  or refuse with a located diagnostic.
- **Interface-delegation `DELEGATED_MEMBER` flags/`origin` in Kotlin 2.4.0** — javap probe in Phase 2 before
  setting the extractor filter policy.

## Sources

### Primary (HIGH confidence)
- Kettle v1.0 shipped source, read directly (2026-08-29): `Scala3TreePickler.kt` (Invariant 1, the 08-06
  `Picked`/`Patch`/`resolvePatches` address-patch mechanism, `typeAlias()`, `constructorLevelTypeParam`),
  `Scala3Tree.kt` / `KotlinDecls.kt` (`Scala3DefaultForward`, `Scala3TypeAlias`, `KValueParam.hasDefault`,
  `KTypeRef.isValueClass`, `KTypeParam.upperBounds`), `KotlinToScala3Mapper.kt` + `Scala3TypeMapping.kt` +
  `CaseClassSynthesis.kt` (multi-bound refusal, trailing-default logic, value-class refusal, `copy`
  synthesis), `IrModuleExtractor.kt` (`IrParameterKind`, `toKValueParam`, `isEligibleMember`, `IrTypeAlias`
  drop site, `irClass.isValue` early return), `RuntimeBackingSpec.kt` / `DefaultForwarderRuntimeBacking.kt`.
- `DefaultArgumentGroundTruthTest.kt` — measured kotlinc 2.4.0 `$default` ABI (always `ACC_STATIC`,
  receiver-as-leading-param, `1 shl i` mask over value params, dummy-ignored, arbitrary non-trailing masks).
- `GenericConstructorInferenceAcceptanceTest.kt` — row-27 PINNED failure, `SHAREDtype` vs fresh-`TYPEPARAM`
  root cause, `new Box[Circle](...)` workaround.
- `ValueClassAcceptanceTest.kt` — VC ABI (`constructor-impl`, private synthetic `<init>`,
  `takesWrapper-jj2u0mU` mangling), refusal + genuine-absence pattern.
- `dotty.tools.tasty.TastyFormat` — `javap` of `tasty-core_3` 3.3.5 / 3.3.8 / 3.8.0 + `TastyFormat.scala`
  grammar comments: `TYPEDEF` (131), `TYPEPARAM` (133), `TYPEBOUNDStpt` (164), `SHAREDtype` (61)
  `path_ASTRef`, `ANDtype` (165), `HASDEFAULT` (31), `OPAQUE` (35), `LAMBDAtpt`, `SELECTtpt`,
  `NameTags.DEFAULTGETTER` (11).
- Resolved `kotlin-compiler-2.4.0.jar` (`javap`): `IrClass.isInner()` / `isValue()` /
  `getValueClassRepresentation()`, `InlineClassRepresentation` accessors, `IrTypeAlias` accessors,
  `InlineClassAbi.mangledNameFor(JvmBackendContext, ...)` (unavailable pre-lowering), `InlineClassAbiKt`
  helpers.
- `.planning/PROJECT.md` (v1.1 committed scope, Constraints, Key Decisions — body-less DEFDEF, Invariant 1,
  concurrent-build hazard, closing-plan bookkeeping), `.planning/FEATURE-PARITY.md` (row 27 + 2026-08-29
  footer entries), `.planning/milestones/v1.0-ROADMAP.md` (phase-grouping precedent),
  `.planning/v1.0-MILESTONE-AUDIT.md` (parameterized-enum typecheck-only debt, flaky parallel-test race).
- `kettle-testkit/.../ScalaOracle.kt` — tier-3 harness (`compile` vs `invokeObjectMethod`, matrix-leg
  property).
- Project memory: `feedback_tdd_approach.md`, `project_kettle_requirements_bug.md`.

### Secondary (MEDIUM confidence)
- Context7 `/jetbrains/kotlin` IR test-data dumps — `TYPEALIAS` shape with `TYPE_PARAMETER` children;
  `inner class` IR shape with captured outer type params (`Inner<Q, Outer(P)>`) — illustrative, not API ref.
- Kotlin/KEEP `inline-classes.md`, kotlinlang.org inline-classes / whatsnew22 / compatibility-guide-22 —
  `<name>-<hash>` mangling (versioned, changed 1.4.30), `constructor-impl`/`box-impl`/`unbox-impl`,
  interface functions -> real JVM default methods (`-jvm-default=all`).
- `08-06-SUMMARY.md` / `Scala3Tree.kt` Phase-8 KDoc — `SELECTtpt` "never written, only partially measured".

### Tertiary (LOW confidence — needs validation in-phase)
- Exact `<init>$default` / `copy$default` / interface `$default` descriptors and marker types — inferred from
  the trailing-run ABI, unverified against 2.4.0.
- Whether `ANDtype` is accepted directly in `TYPEBOUNDStpt` hi-position vs needing a `REFINEDtpt` wrapper.
- Whether a class `TYPEPARAM` is a legal `SHAREDtype` target from a primary-constructor `DEFDEF` type clause
  on both Scala legs.

---
*Research completed: 2026-08-29*
*Ready for roadmap: yes*
