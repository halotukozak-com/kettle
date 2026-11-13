---
phase: 15-complex-type-parameter-bounds
plan: 01
subsystem: testing
tags: [tasty, intersection-type, andtype, type-bounds, ground-truth, scala3]

requires:
  - phase: 14-default-argument-values-full
    provides: the ground-truth-first / closing-plan-only-tick discipline and the InnerClassGroundTruthTest / TypeAliasGroundTruthTest dump idiom
provides:
  - "IntersectionBoundGroundTruthTest — real-scalac intersection-bound TASTY shape (method + class, 2 and 3 bounds), acceptance-by-consumer, native execution value 14, all on both matrix legs"
  - "15-ANDTYPE-VERDICT.md — the two machine-readable verdict lines 15-02 branches on, plus the measured tables"
  - "the finding that the intersection-bound encoding is SLOT-DEPENDENT: TYPEBOUNDStpt (method/ctor) uses APPLIEDtpt(scala.&), TYPEBOUNDS (class) uses ANDtype"
affects: [15-02, 15-03, complex-type-parameter-bounds, generic-constructor-type-inference-f-bounds]

tech-stack:
  added: []
  patterns:
    - "Ground-truth measurement classes assert the shape actually seen (constants updated post-run), never the hypothesis"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/IntersectionBoundGroundTruthTest.kt
    - .planning/phases/15-complex-type-parameter-bounds/15-ANDTYPE-VERDICT.md
  modified: []

key-decisions:
  - "andtype hi-position: other — the method/ctor TYPEBOUNDStpt slot does not use ANDtype natively; it uses APPLIEDtpt(scala.&) with IDENTtpt-wrapped operands. Only the class-level TYPEBOUNDS slot uses a direct ANDtype (bare operands)."
  - "andtype nesting: left-associative — confirmed in both encodings for 2 and 3 bounds, with no inter-operand SHAREDtype back-reference"
  - "15-02 should first run a throwaway readback experiment (hand-built ANDtype in TYPEBOUNDStpt) — if scalac accepts it, one shared andType writer suffices; if not, a slot-dependent pair (ANDtype for class, APPLIEDtpt(scala.&) for method/ctor)"

patterns-established:
  - "Slot-dependent TASTY encoding: TYPEBOUNDS holds semantic types (ANDtype), TYPEBOUNDStpt holds written type trees (the syntactic &[...] application)"

requirements-completed: []

duration: 35 min
completed: 2026-09-03
---

# Phase 15 Plan 01: Intersection-Bound Ground Truth Summary

**Real scalac pickles `T <: A & B` two different ways depending on the slot — `ANDtype(A,B)` in the
class-level `TYPEBOUNDS` (163), but `&[A,B]` as an `APPLIEDtpt(scala.&)` in the method/ctor
`TYPEBOUNDStpt` (164) — overturning 15-RESEARCH's central assumption; both accepted and executed to `14`
on both matrix legs.**

## Performance

- **Duration:** ~35 min
- **Started:** 2026-09-03
- **Completed:** 2026-09-03
- **Tasks:** 2
- **Files created:** 2 (0 production)

## Accomplishments

- `IntersectionBoundGroundTruthTest` (8 tests, green on `3.8.4` AND `3.3.8`) records the exact TASTY shape
  real scalac emits for an intersection upper bound: method-level, class-level, 2 bounds, 3 bounds, an
  f-bound-component (`Comparable[T] & java.io.Serializable`), consumer-module acceptance + negative control,
  and native execution.
- `15-ANDTYPE-VERDICT.md` with the two grep-able verdict lines and filled-in decision tables.
- Discovered and pinned the **slot-dependent encoding** — the single most consequential input for 15-02.

## Task Commits

1. **Task 1: dump real scalac intersection-bound TASTY shape (both legs)** — `feb99de` (test)
2. **Task 2: write the two-line ANDtype verdict + fast-leg plan gate** — `32ec1c6` (docs)

**Plan metadata:** (this commit) (docs: complete plan)

## Files Created/Modified

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/IntersectionBoundGroundTruthTest.kt` — 8
  MEASUREMENT-ONLY tests + frozen tag constants, no requirement ID
- `.planning/phases/15-complex-type-parameter-bounds/15-ANDTYPE-VERDICT.md` — the verdict 15-02/15-03
  branch on

## Measured facts

### Verdict lines

- `andtype hi-position: other` — forced by **Table A row 1 = no**: on `Bounds.pick[T <: A & B]` the
  `TYPEBOUNDStpt` (164) hi is `APPLIEDtpt` (162) of tycon `scala.&`, NOT `ANDtype` (165). Only
  `Holder[T <: A & B]`'s class-level `TYPEBOUNDS` (163) hi is a direct `ANDtype`.
- `andtype nesting: left-associative` — both Table B rows `yes`: method `&[ &[A,B], C ]`, class
  `ANDtype( ANDtype(A,B), C )`; no inter-operand `SHAREDtype`.

### Frozen tag constants (verbatim)

- `NATIVE_METHOD_INTERSECTION_TYPEPARAM_TAGS` = `[TYPEPARAM, TYPEBOUNDStpt, TYPEREF, SHAREDtype,
  APPLIEDtpt, IDENTtpt, TYPEREF, TERMREFpkg, IDENTtpt, TYPEREF, SHAREDtype, IDENTtpt, TYPEREF,
  SHAREDtype]` — hi = `APPLIEDtpt(scala.&, IDENTtpt A, IDENTtpt B)`.
- `NATIVE_CLASS_INTERSECTION_TYPEPARAM_TAGS` = `[TYPEPARAM, TYPEBOUNDS, TYPEREF, TERMREFpkg, ANDtype,
  TYPEREF, TERMREFpkg, TYPEREF, SHAREDtype, PRIVATE, LOCAL]` — hi = `ANDtype(TYPEREF A, TYPEREF B)`,
  bare operands, trailing `PRIVATE LOCAL` markers.
- `NATIVE_THREE_BOUND_HI_TAGS` (method, from the hi node) = `[APPLIEDtpt, IDENTtpt, TYPEREF, TERMREFpkg,
  APPLIEDtpt, IDENTtpt, SHAREDtype, IDENTtpt, TYPEREF, SHAREDtype, IDENTtpt, TYPEREF, SHAREDtype, IDENTtpt,
  TYPEREF, SHAREDtype]` — `&[ &[A,B], C ]`.
- `NATIVE_CLASS_THREE_BOUND_HI_TAGS` = `[ANDtype, ANDtype, TYPEREF, TERMREFpkg, TYPEREF, SHAREDtype,
  TYPEREF, SHAREDtype]` — `ANDtype( ANDtype(A,B), C )`.
- `NATIVE_ANDTYPE_OPERANDS_IDENTTPT_WRAPPED` = **`false`** (class-level `ANDtype` operands are bare
  `TYPEREF`).
- `NATIVE_TPT_INTERSECTION_OPERANDS_IDENTTPT_WRAPPED` = **`true`** (method-level `APPLIEDtpt(&)` operands
  are `IDENTtpt`-wrapped).

### f-bound component

- Native dotted names: `Comparable` → **`java.lang.Comparable`** (Scala auto-imports `java.lang._`);
  `java.io.Serializable` → **`java.io.Serializable`** (written qualified → a `SELECTtpt` chain).
- `T` inside `Comparable[T]` is `IDENTtpt "T" -> TYPEREFdirect (63)` — identical to what
  `selfAwareConstructorLevelTypeParam` already emits; no new self-reference machinery needed.

### Acceptance and execution (both legs)

- Consumer module `kettle.consumer.Use` compiled `-Werror` against the dumped TASTY on 3.8.4 AND 3.3.8,
  resolving `Bounds.pick` and `Holder`; negative control (`OnlyA`, satisfies only `A`) failed to compile.
- `kettle.ref.BoundsProbe.run` executed to exactly **`14`** on both legs — **the value 15-02's
  `MultipleUpperBoundsAcceptanceTest` must reproduce through the Kettle path.**

## Decisions Made

See key-decisions frontmatter. The load-bearing one: the encoding is slot-dependent, so 15-02's writer is
either one shared `andType` (`ANDtype`, bare) IF a readback experiment shows scalac accepts `ANDtype` in
`TYPEBOUNDStpt`, or a slot-dependent pair (`ANDtype`/bare for `classLevelTypeParam`; `APPLIEDtpt(scala.&)`/
`IDENTtpt`-wrapped for the two `TYPEBOUNDStpt` sites) matching the measured native shapes.

## Deviations from Plan

**1. [Measurement finding — not a code deviation] The plan (and 15-RESEARCH / 15-CONTEXT) assumed
`ANDtype` in the `TYPEBOUNDStpt` hi-position.**
- **Found during:** Task 1 (first run of `IntersectionBoundGroundTruthTest`)
- **Issue:** real scalac emits `APPLIEDtpt(scala.&, ...)` in the method/ctor `TYPEBOUNDStpt` slot, never
  `ANDtype`. `ANDtype` appears only in the class-level `TYPEBOUNDS` slot.
- **Resolution:** asserted the real shape (per the plan's own "ASSERT WHAT YOU MEASURE" instruction),
  documented loudly in the test KDoc and the verdict, adjusted the verdict verdict-line to `other` per
  Table A's stated rule, and added `Holder3` (class 3-bound) + `NATIVE_TPT_INTERSECTION_OPERANDS_IDENTTPT_WRAPPED`
  + `NATIVE_CLASS_THREE_BOUND_HI_TAGS` to fully record both encodings. Test names for tasks 1/4/6 were
  worded to reflect the real shape.
- **Files:** the two files in `files_modified` only.
- **Commits:** `feb99de`, `32ec1c6`

**2. [Fixture detail] Traits written with braces (`trait A { def a: Int }`) instead of the plan's inline
colon form (`trait A: def a: Int`)** — the inline form is a parse hazard in Scala 3; braces produce an
identical `TYPEREF` bound. No shape impact.

**Total deviations:** 1 measurement finding (reshapes 15-02's approach, fully documented in the verdict),
1 cosmetic fixture change. Zero production code changed. Zero requirement IDs ticked.

## Issues Encountered

None — both legs green on the second run of Task 1 (first run was the expected discovery run that
surfaced the actual shapes).

## Residual questions handed to 15-02

- **OQ3:** whether a single-bound class-level f-bound (`class Sorter<T : Comparable<T>>`) throws uncaught
  at pickling vs is refused — NOT probed here (native-Scala measurement only). 15-RESEARCH reads it as an
  uncaught throw via `typeRef`'s `requireNotNull(owner)`. Phase 16 / BOUNDS-02 owns the fix; 15-02
  confirms the failure mode in its SUMMARY and does not fix it. BOUNDS-01 fixtures avoid the shape.
- **OQ4:** `kotlin.Comparable<T>` / `java.io.Serializable` as bounds — expected to map cleanly
  (`Comparable` in `BUILTINS`, `Serializable` a plain ref); 15-02's f-bound-component acceptance fixture
  confirms.

## Next Phase Readiness

15-02 (Wave 2) is ready: model field name (`Scala3TypeParam.additionalUpperBounds`), the two mapper
sites (`mapTypeParam` terminal `else`, `typeParamIsMappable` size cap), the three pickler sites with the
slot-dependent shapes, the readback experiment to run first, the four tests to flip, and the acceptance
value `14` are all spelled out in `15-ANDTYPE-VERDICT.md` § "Consequences for 15-02 / 15-03".

## Self-Check: PASSED

- `IntersectionBoundGroundTruthTest.kt` — FOUND
- `15-ANDTYPE-VERDICT.md` — FOUND
- `15-01-SUMMARY.md` — FOUND
- commit `feb99de` (Task 1) — FOUND
- commit `32ec1c6` (Task 2) — FOUND

---
*Phase: 15-complex-type-parameter-bounds*
*Completed: 2026-09-03*
