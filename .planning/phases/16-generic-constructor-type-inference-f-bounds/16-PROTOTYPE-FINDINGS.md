# Phase 16 — 16-01 Prototype Findings

**Measured:** 2026-09-03 against the pinned kotlinc 2.4.0 + scala3-compiler_3 (3.8.4 fast leg for the
prototype re-confirmation + full gate + showcases; Row27GroundTruthTest / FBoundGroundTruthTest /
GenericConstructorInferenceAcceptanceTest current-baseline confirmed on BOTH legs, 3.8.4 then 3.3.8), via
`FBoundGroundTruthTest` (new, committed) + a throwaway `Scala3TreePickler.primaryConstructor` -> `Picked`
prototype (applied, measured, DISCARDED — never committed).

**This note carries NO requirement ID.** GENINFER-02 and BOUNDS-02 are ticked only by 16-04. This plan
changed ZERO production code — the prototype below was applied to `src/main`, measured, then fully reverted
in the same task (`git checkout --`); nothing under `*/src/main/*` is modified on disk after this plan.

verdict still holds: yes

class-level f-bound sufficiency: no

golden movement: 0

---

## Re-confirmed against the 11-ROW-27-VERDICT.md verdict

### Baseline (no prototype applied), both legs

| Check | 3.8.4 | 3.3.8 |
|---|---|---|
| `Row27GroundTruthTest` (3 tests: FRESH TYPEPARAM not SHAREDtype, two-param Pair, verdict-document dump) | green | green |
| `GenericConstructorInferenceAcceptanceTest` — explicit-type-argument control | green | (not separately re-run; covered by the both-legs GCIAT run below) |
| `GenericConstructorInferenceAcceptanceTest` — the 2 PINNED "KNOWN GAP" cases (`assertFalse(compiled.success)`) | PASS (still red-as-expected) | PASS (still red-as-expected) |
| `FBoundGroundTruthTest` (Task 1, this plan) — class-level f-bound emit throw pin + native shape dump | green (3/3) | green (3/3) |

**Exact current-baseline scalac error text** (captured via a temporary forced-fail print, reverted
immediately after via `git checkout --`), identical shape for both `new Box(new Circle(1.0))` and
`Box(new Circle(1.0))`:

```
-- [E007] Type Mismatch Error: .../InferredWithNew.scala:6:33
6 |    val b: Box[Circle] = new Box(new Circle(1.0))
  |                                 ^^^^^^^^^^^^^^^
  |                                 Found:    kettle.sample.Circle
  |                                 Required: Nothing & kettle.sample.Box#T
  |
  | longer explanation available when compiling with `-explain`
1 error found
```

(`Box(new Circle(1.0))` — the Creator-Application form — produces the byte-identical `Found: Circle,
Required: Nothing & Box#T` shape, only the source line/column differ.) This confirms `GenericConstructorInferenceAcceptanceTest`'s own
`contains("Box#T") || contains("Nothing")` assertion is still measuring the real, current gap.

### Prototype applied — headline re-confirmation, FAST LEG (3.8.4)

The verdict's exact 6-row `primaryConstructor` -> `Picked` change (11-ROW-27-VERDICT.md § Prototype;
16-RESEARCH §2's 7 steps) was re-applied verbatim to
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` ONLY — `scopeId`/
`ctorTypeParamLabels`, `selfAwareConstructorLevelTypeParam` for the type-param clause, `selfAwareTpt` for
value-param types, `lengthFramedPicked(DEFDEF, ...)` return, and `pickleClass`'s ctor fold dropping
`plain(...)`. No `classLevelTypeParam`, `constructorLevelTypeParam`, or `Scala3TypeMapping.kt` change.

| Step | Result |
|---|---|
| (a) `GenericConstructorInferenceAcceptanceTest`, 2 PINNED cases temporarily flipped `assertTrue` + `-Werror` + `invokeObjectMethod` | **all 3 tests green** — `new Box(new Circle(1.0))` and `Box(new Circle(1.0))` both infer `T = Circle`, execute, `b.value.radius == 1.0`; the explicit-type-argument control unaffected |
| (b) `Scala3TreePicklerTest` + all `*GroundTruthTest` (144 tests, fast leg) | **143/144 green.** The ONE failure is `FBoundGroundTruthTest`'s own throw-pin test — EXPECTED (documented in that test's own KDoc): "Expected java.lang.IllegalArgumentException to be thrown, but nothing was thrown" — the prototype makes the class-level f-bound EMIT succeed (no throw), which is the intended GENINFER-02/BOUNDS-02-class-throw-fix side effect. `GOLDEN_BOX_ASTS` and every other named golden array: byte-identical, confirmed by the passing `Scala3TreePicklerTest` golden tests themselves. **0 golden-byte movement.** |
| (c) `TastyQueryReadBackTest` | green (6/6) |
| (d) `MirrorAcceptanceTest` + full Arrow suite (`ArrowEitherAcceptanceTest`, `ArrowExtensionFunctionAcceptanceTest`, `ArrowIorAcceptanceTest`, `ArrowModuleCompileSmokeTest`, `ArrowOptionAcceptanceTest`, `ArrowSourceFixtureTest`) | green (42/42); `ArrowModuleCompileSmokeTest > arrow coverage does not regress` PASSED — the coverage ratchet did not move |
| (e) both showcases rebuilt, 3.8.4 consumer leg | both clean — real output recorded below |

### Both showcases, real output (3.8.4 consumer leg, prototype applied)

`examples/feature-showcase` (publish steps rerun, then `scala-cli run scala-consumer/Main.scala --scala
3.8.4`): full run completed end-to-end through "=== JVM Interop Pain Points row 7: context parameters ===" to
`Done.`, including `p1.copy(x = 10, y = p1.y) = Point(x=10, y=4)`, `Registry.describe(a circle) = registry:
circle, Registry.count() = 1`, Mirror-adjacent shape descriptions, and every Core Shapes / Extended Fidelity
line — no exception, no Kettle warning. `kettleAttachTastyMain` reported `backed=34 skipped=0 patched=27
created=0 unchanged=6`.

`examples/arrow-showcase` (same procedure): completed end-to-end from `=== Kettle's own features ===` through
`=== Real vendored Arrow, with native Scala 3 fidelity ===` to `Done.`, including the `Mirror.Product`/
`Mirror.Sum` derivation section and real vendored-Arrow `Either`/`Option`/`Ior` output
(`parsePositive(42) = Right(42)`, `Left(no scores provided)`, `Both(both scores provided, summing, 7)`, etc.).
`kettleAttachTastyMain` reported `backed=58 skipped=28 patched=23 created=0 unchanged=25` — the 28 skips are
the pre-existing, already-ratcheted `Raise`/suspend-function DSL gaps (FUTURE-02, out of v1.1 scope), NOT a
new regression: `ArrowModuleCompileSmokeTest`'s coverage-ratchet assertion (step (d) above) passed unmoved.

---

## Open Question 1 resolved: class-level f-bound sufficiency: no

16-RESEARCH Open Question 1 asked whether the by-name `Sorter#T` class-level bound (left untouched by the
GENINFER-02/BOUNDS-02 prototype, which touches ONLY `primaryConstructor`) suffices for a real Scala consumer
once the constructor clause alone is made self-aware. **It does not — but NOT for the reason 16-RESEARCH
anticipated.**

With the prototype applied, hand-building `class kettle.ref.Sorter[T <: Comparable[T]](val value: T)`
(Task 1's Fixture 1 shape; class-level `TYPEPARAM` clause left untouched, by-name) and compiling a real
`-Werror` consumer:

```scala
package kettle.ref
final class Num(val n: Int) extends Comparable[Num]:
  def compareTo(o: Num): Int = n - o.n
object SorterProbe:
  def run: Int = new Sorter[Num](new Num(9)).pick(new Num(4))
```

scalac rejects it while UNPICKLING `Sorter.tasty` itself (before even reaching the consumer body):

```
-- Error: .../SorterProbe.scala:7:21
7 |  def run: Int = new Sorter[Num](new Num(9)).pick(new Num(4))
  |                     ^
  |Could not read definition type T in .../kettle/ref/Sorter.tasty. Caused by the following exception:
  |scala.MatchError: 162 (of class java.lang.Integer)
  |
  |Run with -Ydebug-unpickling to see full stack trace.
1 error found
```

**Root cause, isolated:** tag `162` is `TastyFormat.APPLIEDtpt` — Kettle's `Scala3TypeMapping`-independent
pickler constant `APPLIED_TYPE_TAG` (`Scala3TreePickler.kt:1290`, `162 // TastyFormat.APPLIEDtpt()`) is used
UNCONDITIONALLY by `appliedType()`/`typeRef()` for every applied-type reference, tree position or not. But
`FBoundGroundTruthTest`'s own native-shape measurement (Task 1, this plan) shows real scalac writes the
class-level `TYPEBOUNDS` (163) hi-position applied bound as `APPLIEDtype` (**161**, the semantic-position
tag), not `APPLIEDtpt` (162, the tree-position tag) — exactly mirroring Phase 15's own finding that class-
level `TYPEBOUNDS` uses semantic tags (`ANDtype` 165) while method/ctor `TYPEBOUNDStpt` uses tree-position
tags (`APPLIEDtpt(scala.&)`). `classLevelTypeParam`'s bound writer (`upperBoundTree(param, owner = cls)` ->
`typeRef(Comparable[T], cls)` -> `appliedType`) has ALWAYS written the wrong (tree-position) tag for an
APPLIED class-level upper bound — this is independent of self-reference / symbol identity entirely.

**This is NOT the "genuine cross-scope symbol sharing" architectural concern 16-RESEARCH's Open Question 1
worried about escalating to.** It is a narrower, pre-existing tag-choice bug in `classLevelTypeParam`/
`appliedType`'s handling of an APPLIED class-level upper bound, previously UNREACHABLE because
`class Sorter<T : Comparable<T>>` always crashed earlier, in `primaryConstructor`'s
`requireNotNull(owner)` throw (Task 1), before a real scalac consumer ever got a chance to unpickle the
class-level bound. It also generalizes the STATE.md 12-03 open item ("`Scala3TreePickler` emits an applied
class-path mixin parent inside-out, causing `scala.MatchError: 162`") — that item is one INSTANCE of this
same `APPLIEDtpt`-in-a-semantic-slot defect, not mixin-parent-specific. **No non-self-referential class-level
applied-bound acceptance test exists anywhere in the current suite** (`IntersectionBoundShapeAcceptanceTest`'s
class-level case uses two plain, non-applied traits `A`/`B`), so this defect has never been exercised or
caught before.

**Escalation for 16-02/16-03:** BOUNDS-02's class-level f-bound (`class Sorter<T : Comparable<T>>`) does NOT
ship "for free" alongside the merged GENINFER-02 change. A second, narrower fix is needed:
`classLevelTypeParam`'s bound-writing path must emit the semantic `APPLIEDtype` (161) tag — not
`APPLIEDtpt`/`APPLIED_TYPE_TAG` (162) — for an applied class-level upper bound, mirroring how Phase 15's
`andType`/`upperBoundTree` already special-cases class-level `TYPEBOUNDS` to use semantic tags. This is a
Rule-1-shaped bug fix (wrong tag for a slot), not an architectural departure from Invariant 1 — no address
bookkeeping or symbol identity is involved, only tag SELECTION. It is, however, a genuine SCOPE EXPANSION
beyond the 11-02 verdict's measured prototype (which never touched `classLevelTypeParam`), so it needs an
explicit decision before 16-02/16-03 proceed: either (a) 16-02/16-03 add a semantic-vs-tree-position-aware
class-level applied-bound writer (likely small — an `appliedType`/`typeRef` variant parameterized by tag, or
a class-level-specific applied-bound helper alongside the existing class-level-specific `andType`/
`upperBoundTree` split), or (b) BOUNDS-02's class-level f-bound is refused with a located diagnostic pending
that fix, deferred like BOUNDS-01's erasure gap. 16-RESEARCH's own text authorizes exactly this kind of
"flag to the user" outcome for a Question-1 "no".

---

## `Row27GroundTruthTest` both legs

3 tests, both legs, `--rerun`, sequential (never concurrent): green on 3.8.4 and on 3.3.8. Confirms the
verdict's "measured ground truth" a month later, unchanged: `class Box[T](val x: T)`'s primary-constructor
`DEFDEF` carries a FRESH `TYPEPARAM` (133), not a `SHAREDtype` (61); its `x` `PARAM` subtree contains a
`TYPEREFdirect` (63); a two-parameter `class Pair[A, B](val a: A, val b: B)` carries exactly two fresh
`TYPEPARAM`s and zero `SHAREDtype`s in clause position, each of `a`/`b` referencing its own parameter via
`TYPEREFdirect`.

---

## Consequences for 16-02 / 16-03 / 16-04

- **16-02** re-implements the exact 6-row `primaryConstructor` -> `Picked` change from
  `11-ROW-27-VERDICT.md` § Prototype + `16-RESEARCH.md` §2 (NOT a resurrected branch — this session's
  prototype was fully discarded, see below). It permanently flips the 2 `GenericConstructorInferenceAcceptanceTest`
  PINNED tests, rewrites that test class's stale pre-spike-hypothesis KDoc, adds the drafted second-
  Invariant-1-exception KDoc paragraph to `Scala3TreePickler`'s class KDoc, and adds a `Pair[A,B]` acceptance
  case + one new `GOLDEN_GENERIC_CTOR_ASTS`-style golden array (a generic class WITH ctor value params — the
  shape no existing golden covers). This alone fixes GENINFER-02 AND resolves the `primaryConstructor`
  `requireNotNull(owner)` throw for a class-level f-bound (confirmed: `FBoundGroundTruthTest`'s throw-pin
  test is EXPECTED to invert under 16-02, see below).
- **16-03 (BOUNDS-02) does NOT get the class-level f-bound "for free."** `class-level f-bound sufficiency:
  no` — a second, narrower fix in `classLevelTypeParam`'s applied-bound tag choice (`APPLIEDtype` 161, not
  `APPLIEDtpt`/`APPLIED_TYPE_TAG` 162) is required before `FBoundAcceptanceTest`'s class-level case can ship.
  This is a scope expansion beyond the 11-02 verdict's measured prototype — flag it explicitly at 16-02/16-03
  handoff for a user decision (fix now vs. refuse-with-diagnostic and defer, mirroring BOUNDS-01's
  precedent). The METHOD-level f-bound (16-RESEARCH §7, Open Question 2) is UNAFFECTED by this finding — it
  never touches `classLevelTypeParam`, only `selfAwareConstructorLevelTypeParam` (already used by `defDef`),
  so it remains expected-green and un-escalated.
- **16-04** ticks GENINFER-02 and (if 16-03 ships the class-level fix) BOUNDS-02 "Validated (fast leg)";
  otherwise BOUNDS-02's class-level clause is scoped/refused per whatever 16-02/16-03 decide, and 16-04
  documents that scoping precisely (mirroring how 15-03 documented BOUNDS-01's erasure-divergence descope).
  16-04 must ALSO flag this phase's both-legs confirmation (GENINFER-02 is the milestone's one
  Invariant-1-adjacent pickler-symbol change) as the **#1 Phase-18 priority**, per 16-RESEARCH's own
  Validation Architecture note.
- `FBoundGroundTruthTest`'s throw-pin test (`emitting a class-level f-bound throws IllegalArgumentException
  ...`) is CONFIRMED, empirically, to invert under the prototype — "Expected java.lang.IllegalArgumentException
  to be thrown, but nothing was thrown" — exactly as that test's own KDoc predicts. It is NOT part of 16-04's
  regression guard in its current (pre-16-02) form.

---

## Prototype discarded

- `git checkout -- kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` and
  `git checkout -- kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/GenericConstructorInferenceAcceptanceTest.kt`
  (the temporary flip) were both run; the throwaway `TEMP16ProtoSorterProbeTest.kt` measurement file (never
  committed) was deleted.
- `git status --porcelain` is clean of every `*/src/main/*` path; `git stash list` is EMPTY; `git branch
  --list 'spike/*' 'proto/*'` prints NOTHING — no branch was created or left behind.
- `./gradlew build --continue -PscalaTestVersion=3.8.4` is green AFTER the revert (BUILD SUCCESSFUL, all
  modules up to date / passing) — confirming the revert is complete and the tree is exactly as it was before
  this plan's prototype step.
- ZERO requirement IDs ticked; `.planning/REQUIREMENTS.md` and `.planning/FEATURE-PARITY.md` untouched by
  this plan.
