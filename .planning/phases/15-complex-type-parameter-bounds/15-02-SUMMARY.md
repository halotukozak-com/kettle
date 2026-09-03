---
phase: 15-complex-type-parameter-bounds
plan: 02
subsystem: tasty-emitter
tags: [type-bounds, intersection, andtype, pickler, jvm-erasure]

requires:
  - phase: 15-01
    provides: 15-ANDTYPE-VERDICT.md (andtype hi-position / nesting), IntersectionBoundGroundTruthTest, BoundsProbe.run == 14
provides:
  - Scala3TypeParam.additionalUpperBounds (additive, empty ⇒ byte-identical single-bound path)
  - KotlinToScala3Mapper.mapTypeParam builds a Scala 3 intersection instead of refuse(MULTIPLE_UPPER_BOUNDS);
    typeParamIsMappable size-cap relaxed
  - one shared left-nested andType/andTypePicked writer (TASTY tag 165, bare TYPEREF operands) behind
    upperBoundTree/upperBoundTreePicked, wired into all three type-param pickler sites
  - IntersectionBoundShapeAcceptanceTest (real scalac unpickles the emitted ANDtype, method + class level)
  - the four stale MULTIPLE_UPPER_BOUNDS refusal test sites flipped (not deleted)
affects: [phase-15 closing, phase-16 BOUNDS-02, v2 BOUNDS-01 residual]

tech-stack:
  added: []
  patterns:
    - "One shared bound-tree writer keyed on additionalUpperBounds.isEmpty() — the empty branch returns the
      exact pre-change byte sequence, so single-bound byte-identity is structural, not test-asserted"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/IntersectionBoundShapeAcceptanceTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/KotlinToScala3MapperTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericSignatureAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KettleTastyPipelineTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsupportedFeatureSkipAcceptanceTest.kt

key-decisions:
  - "One shared andType writer, bare TYPEREF operands — a readback experiment found bare ANDtype is accepted
    by scalac in the TYPEBOUNDStpt slot too, not just the native TYPEBOUNDS slot, so the slot-dependent
    APPLIEDtpt(scala.&) fallback the 15-ANDTYPE-VERDICT Table A hedged on is NOT needed"
  - "Left-associative fold for 3+ bounds (ANDtype(ANDtype(A,B),C)), no inter-operand SHAREDtype — per verdict"
  - "MULTIPLE_UPPER_BOUNDS UnsupportedConstruct category left in place per UnsupportedFeature.kt's own
    retained-but-unused convention"

patterns-established: []

requirements-completed: []

duration: ~4h (one rate-limit interruption; STOPPED before the rung-3 acceptance test on an erasure-divergence
  finding reported to the orchestrator — see below)
completed: 2026-09-03
---

# Phase 15 Plan 02: Intersection-Bound Emission Summary

**A Kotlin multi-upper-bound type parameter now emits a real Scala 3 `ANDtype` intersection instead of the
`MULTIPLE_UPPER_BOUNDS` refusal; real scalac unpickles and typechecks it under `-Werror`, and the
single-bound path is byte-identical. The rung-3 *runtime* proof was blocked by a Kotlin↔Scala JVM erasure
divergence, reported to the orchestrator, which deferred BOUNDS-01 to v2.**

## What shipped (committed)

| Commit | Content |
|--------|---------|
| `3c0ab0d` | `Scala3TypeParam.additionalUpperBounds` additive field; `mapTypeParam` builds the intersection instead of `refuse(MULTIPLE_UPPER_BOUNDS)`; `typeParamIsMappable` size cap dropped; mapper unit test flipped + a one-bad-bound-still-refused test added |
| `a88c035` | `andType`/`andTypePicked` writers (tag 165, left-nested, bare `TYPEREF` operands) behind one shared `upperBoundTree`/`upperBoundTreePicked` helper, wired into all three type-param sites changing only the hi-bound expression; explicit `additionalUpperBounds.isEmpty()` fork; `IntersectionBoundShapeAcceptanceTest` (5 tests) |
| `7882e48` | The three stale compiler-plugin negative tests flipped (not deleted) to a reified-type-parameter negative; `GenericSignatureAcceptanceTest` gains a positive "multi-bound is emitted + typechecks from Scala" test |

## Verification

- `:kettle-model:test :kettle-mapper:test` green (fast leg); full `:kettle-compiler-plugin:test` green (fast leg, 9m 29s).
- **All golden-byte / read-back guards green AND byte-unmoved on disk**: `Scala3TreePicklerTest`, every
  `*GroundTruthTest`, `TastyQueryReadBackTest`, `MirrorAcceptanceTest`, `NestedClassShapeAcceptanceTest`,
  `ArrowShapeGroundTruthTest` — `git status` on those test dirs prints nothing.
- `IntersectionBoundShapeAcceptanceTest` proves real scalac 3.8.4 unpickles the emitted `ANDtype` for a
  method-level and a class-level type parameter under `-Werror`, with one-bound-only negative controls.
- Scope guards: `git stash list` empty; `UnsupportedFeature.kt` untouched; `.planning/REQUIREMENTS.md` /
  `FEATURE-PARITY.md` / `ROADMAP.md` untouched by this plan; zero requirement IDs ticked; only three
  production files changed.
- Orchestrator re-ran the full fast-leg gate at the merge point after the descope decision: BUILD SUCCESSFUL,
  0 failures.

## Why the rung-3 acceptance test was blocked (→ BOUNDS-01 deferred to v2)

The TASTY shape is correct. The rung-3 execution bar exposed two independent JVM-erasure problems the
"one model field, one when-branch, one pickler writer" breakdown did not anticipate; each verified with
`javap` on the real Kettle-emitted bytecode and against scalac's own `TypeErasure` source.

- **Problem A — `erasedGlb` divergence for all-interface bounds.** Kotlin erases `<T> where T : Named, T : Aged`
  to the FIRST bound (`Pick.<init>` descriptor `(LNamed;LNamed;)V`). Scala's `TypeErasure.erasedGlb`
  (`compiler/src/dotty/tools/dotc/core/TypeErasure.scala`) is commutative with a lexicographic full-name
  tie-break → erases `Named & Aged` to `Aged` (`"Aged" < "Named"`). Consequence: a Scala consumer's
  `new Pick[Person](p, p)` typechecks but throws `NoSuchMethodError: Pick.<init>(Aged, Aged)` at runtime.
  Emitted `ANDtype` operand order does NOT fix it (`erasedGlb` is commutative). This reproduces 15-01's own
  `BoundsProbe.run == 14` scenario (two traits), so the must-have "class `where T : A, T : B` instantiated …
  executes to the value 15-01 pinned" can't be met through the Kettle `new` path with two interfaces.
- **Problem B — Kettle erases a bounded method type parameter to `Object` in its own forwarders.**
  `JvmErasure.descriptorOf` unconditionally erases `Scala3TypeRef.typeParam` to `Ljava/lang/Object;` (the
  bound lives on `Scala3TypeParam`, invisible at the ref). For
  `object MaxOf { fun <T> maxOf(x: T, y: T): T where T : Comparable<T>, T : Serializable }`, kotlinc's real
  method is `maxOf(LComparable;LComparable;)LComparable;` but `RuntimeBackingSpec` tries to build the
  `MaxOf$` facade forwarder for `maxOf(LObject;LObject;)LObject;` → `runtimeBacking.skipped` → `MaxOf$.maxOf`
  gets no body → a Scala call fails at runtime. Fixing it touches `JvmErasure` + `RuntimeBackingSpec` + the
  module-facade forwarder descriptor machinery — outside Task 2/3's surface — and even fixed, Problem A still
  bites `Comparable<T> & Serializable` (`java.io.Serializable` < `java.lang.Comparable`, opposite of Kotlin's
  first-bound `Comparable`).
- **Problem C (minor, flagged only, likely pre-existing):** an `abstract class` used as a bound produced a
  corrupt `.tasty` (`ArrayIndexOutOfBoundsException` at unpickle). `open class` as a bound is fine. Not
  investigated — appears unrelated to `ANDtype`.

### What DOES work end-to-end through the Kettle path (measured, executes to `14`)

1. Multi-bound with a class bound present — `class Pick<T>(...) where T : Animal, T : Aged` (`open class
   Animal` + `interface Aged`): `new kettle.sample.Pick[Dog](new Dog(7), new Dog(7)).total()` compiles under
   `-Werror`, executes to `14`, dual-channel clean.
2. All-interface multi-bound consumed by parameter / Kotlin factory — `Pick<T> where T : Named, T : Aged`
   built in Kotlin, handed to Scala, `.total()` executes to `14`.
3. One-bound-only negative control — `Pick[OnlyNamed]` rejected by scalac naming the unsatisfied bound.
4. Bad-bound refusal — a value-class-typed bound → exactly one located `kettle.sample.Bad` diagnostic; sibling
   `Fine.tasty` still emits.
5. Typecheck-level positive — `GenericSignatureAcceptanceTest`'s new test: `fun <A> combine(a: A): String
   where A : Named, A : Aged` resolves and typechecks from a Scala consumer under `-Werror`.

Backup of the drafted `MultipleUpperBoundsAcceptanceTest.kt` (all variants, incl. the erasure probes):
`/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5e1e1e71-3bda-4263-9505-ab89ef865f6b/scratchpad/MultipleUpperBoundsAcceptanceTest.kt.bak`

## Orchestrator decision

User chose "descope BOUNDS-01 to v2, keep the emission code" (2026-09-03). The emission (`3c0ab0d`, `a88c035`,
`7882e48`) stays in the tree. BOUNDS-01 is NOT ticked; it is recorded deferred-to-v2 in `REQUIREMENTS.md`
with the Problem A / Problem B residuals in the v2+ list. Phase 15 closes via 15-03 (orchestrator bookkeeping,
no requirement tick).

---
*Phase: 15-complex-type-parameter-bounds*
*Completed: 2026-09-03*
