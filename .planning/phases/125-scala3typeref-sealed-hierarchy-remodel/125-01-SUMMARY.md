---
phase: 125-scala3typeref-sealed-hierarchy-remodel
plan: 01
subsystem: kettle-model, kettle-tasty-emitter (tests only)
tags: [regression-pins, measurement-first, GREEN-first]
requires: []
provides:
  - PHASE_BASE (5c724015e34803d3716f2a046c7d0901558e9ea8) and GATE_BASE
    (86918e86c6ab30cd8ff7362e439aa6afffdffd88) recorded in 125-GATE-EVIDENCE.md
  - R2-R4 of Scala3TypeRef's init{} requires pinned with exact measured message text
  - every Scala3TypeRef shape's accessors/toString/equals/hashCode pinned
  - JvmErasure.internalNameOf/.descriptor() pinned for every shape
  - 9 of 10 named Scala3TreePickler dispatch paths pinned at the byte level
affects:
  - plan 125-02 (the sealed-hierarchy rewrite) must keep every pin in this plan green
  - plan 125-04 (closing gate) diffs PHASE_BASE vs its own HEAD and GATE_BASE is its
    "pins landed" reference point
tech-stack:
  added: []
  patterns:
    - "GREEN-first regression pins: measure the real value via a throwaway run, then hard-code it"
    - "byte-level pin = sha256(AST bytes) + '/' + sha256(name-table bytes), so a name-intern-order
       change turns a pin red even when the AST bytes alone would not"
key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TypeRefPicklingPinTest.kt
    - .planning/phases/125-scala3typeref-sealed-hierarchy-remodel/125-GATE-EVIDENCE.md
  modified:
    - kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/scala3/JvmErasureTest.kt
decisions:
  - "Dropped shape 10 (CRTP self-bound inside a NESTED class, the classSymbolRef owner branch) --
     see 'Deviations' below for why, and that it is a disclosed gap, not a silent omission."
metrics:
  duration: "~50 minutes"
  completed: 2026-11-05
---

# Phase 125 Plan 01: Pin Scala3TypeRef's current behavior Summary

GREEN-first regression pins over `Scala3TypeRef`'s 4 `init{}` invariants, every ref shape's accessors, `JvmErasure`'s erasure of each shape, and a new byte-level golden-hash test over 9 of `Scala3TreePickler`'s 10 named `Scala3TypeRef` dispatch paths — all measured and pinned on the current, unmodified production code, zero `src/main` changes, ahead of plan 02's sealed-hierarchy rewrite.

## What was built

**Task 1** (commit `322f53fd`) appended to `Scala3TreeTest.kt` (64 → 77 `@Test` methods) and `JvmErasureTest.kt` (4 → 16 `@Test` methods):

New `Scala3TreeTest.kt` tests:
- `a package-less top-level ref is rejected` (R2)
- `a type-param ref carrying a package is rejected` (R2)
- `an owner-qualified ref carrying a package is rejected` (R2)
- `an alias that is also a type-param ref is rejected` (R3)
- `an alias that is also owner-qualified is rejected` (R3)
- `an aliasModule without an aliasExpansion is rejected` (R4)
- `top-level applied ref shape`
- `type-param ref shape`
- `two-level nested ref shape`
- `alias ref shape with a module`
- `alias ref shape across packages has no module`
- `isScalaArray is true only for scala Array itself`
- `equal values of each ref shape compare equal with equal hashCode`

New `JvmErasureTest.kt` tests:
- `internalNameOf for a top-level ref is the slash-joined package and simple name`
- `internalNameOf for a two-level nested ref dollar-joins through the owner chain`
- `internalNameOf for an alias ref is its expansion's internal name`
- `internalNameOf for a type-param ref is the bare name`
- `descriptor for a top-level reference type is its class descriptor`
- `descriptor for a top-level primitive type is its one-letter code`
- `descriptor for a two-level nested ref is its dollar-joined class descriptor`
- `descriptor for an alias ref is its expansion's descriptor`
- `descriptor for an unbounded type-param ref falls back to Object`
- `descriptor for a bounded type-param ref is the bound's descriptor`
- `descriptor for an applied non-array ref drops its type arguments`
- `descriptor for scala Array keeps its element type as an array descriptor`

All R2/R3/R4 message literals and all shape-accessor literals were computed by hand-tracing the live
`Scala3Tree.kt`/`JvmErasure.kt` source read fresh at execution start (not copied from the research doc),
then confirmed by a first `./gradlew :kettle-model:test --rerun` run that passed with **zero** failures on
the first try — a genuine GREEN-first result, not a RED-then-fix cycle. Before/after test counts:
`Scala3TreeTest` 64→77 (+13), `JvmErasureTest` 4→16 (+12); both confirmed via the JUnit XML
(`tests="77" ... failures="0" errors="0"` and `tests="16" ... failures="0" errors="0"`).

**Task 2** (commit `86918e86`) created `Scala3TypeRefPicklingPinTest.kt` with 9 `@Test` methods, each
hashing `Scala3TreePickler(...).pickle(unit)`'s AST bytes AND `NameTableWriter.toByteArray()`'s name-table
bytes (SHA-256, slash-joined) so a later change to name-intern ORDER (a real risk from plan 03's branch
reordering) turns a pin red even when the raw AST bytes alone would not:

- `top-level ref pins the package-rooted typeRef branch`
- `two-level nested ref pins the owner-chain ownerModuleTypeRef recursion`
- `same-package alias ref pins the TERMREF-module alias branch`
- `cross-package alias ref pins the bare TERMREFpkg alias branch`
- `a top-level class's own type-param reference pins the package-rooted enclosingRef branch`
- `a nested class's own type-param reference pins the owner-qualified enclosingRef branch`
- `applied refs pin the appliedType branch, both raw-head and array shapes`
- `a method's own type-param used applied and as return type pins selfAwareApplied-selfReference`
- `a top-level CRTP class-level bound pins boundReferencesSelf-classSymbolRef`

Each test was first written with `assertEquals("PLACEHOLDER", pin(unit))`, run once
(`./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.Scala3TypeRefPicklingPinTest' --rerun`),
and every one of the 9 constructions succeeded (no exception from any `Scala3TypeRef`/`Scala3ClassDef`
invariant) — only the placeholder assertion failed, exactly as expected for a measure-then-pin test. The 9
real hash pairs were read from the JUnit XML's `<failure message="expected: <PLACEHOLDER> but was: <...>">`
text and hard-coded; a second run confirmed `BUILD SUCCESSFUL`, 9/9 passing.

`125-GATE-EVIDENCE.md` (new file) carries `PHASE_BASE: 5c724015e34803d3716f2a046c7d0901558e9ea8` (recorded
before any edit) and `GATE_BASE: 86918e86c6ab30cd8ff7362e439aa6afffdffd88` (the commit holding this plan's
last pin), plus the full pre-change census (the 5 `packageName!!` sites in `Scala3TreePickler.kt`, the
345-occurrence/48-file `Scala3TypeRef(` construction-site count, the 7 real `.copy(typeArguments = ...)`
sites, and the 51-entry foreign-dirty footprint, all re-measured fresh rather than trusted from
`125-RESEARCH.md`).

## Deviations from Plan

### Auto-fixed Issues

None — plan executed exactly as written for Task 1. Both GREEN-first measurement passes succeeded on the
first try with no production-code involvement at any point.

### Disclosed gap: shape 10 not built

The plan's Task 2 named 10 candidate dispatch-path shapes and explicitly allowed dropping one "when a shape
cannot be built at all with the current model." Shape 10 (a CRTP self-bound class-level type parameter
**inside a nested class**, exercising `classSymbolRef`'s owner-qualified branch) was investigated but not
attempted in code: `namesOwnerClass(ref: Scala3TypeRef, owner: Scala3ClassDef)` compares `ref.packageName`
against `owner.packageName`. For a genuinely self-referencing nested-class bound, the natural self-reference
`Scala3TypeRef` shape has `packageName = null` (nested refs are owner-qualified, not package-qualified — see
`Scala3TypeRef`'s own R2), while the nested `Scala3ClassDef.owner`'s own `packageName` field is deliberately
**kept non-null** for JVM naming (the type's own documented "deliberate asymmetry" with `Scala3TypeRef`'s
invariant). Those two therefore never compare equal through the existing `namesOwnerClass` check as written,
which means either (a) no real Kotlin source shape reaches this exact combination today, or (b) the real
mechanism for a nested self-bound ref is not the plain `Scala3TypeRef(packageName=null, owner=...)` shape
this plan tried. Confirming which would need either a deeper read of `boundReferencesSelf`'s only call site
or a real Kotlin CRTP-inside-nested-class fixture derived through the full mapper, both out of this
PURE-TEST-ADDITIONS plan's scope (and risk a construction that resolves to a different, less-targeted branch
than intended, undermining the "measured not guessed" standard the other 9 pins hold to). The other 9 named
shapes were all built and pinned successfully: 9/10 is disclosed, not silently dropped, per the plan's own
explicit allowance, and the acceptance bar ("tests >= 8") is met.

### Authentication gates

None encountered.

## Self-Check: PASSED

- `kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt` — FOUND
- `kettle-model/src/test/kotlin/dev/kettle/model/scala3/JvmErasureTest.kt` — FOUND
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TypeRefPicklingPinTest.kt` — FOUND
- `.planning/phases/125-scala3typeref-sealed-hierarchy-remodel/125-GATE-EVIDENCE.md` — FOUND
- Commit `322f53fd` (test: pin Scala3TypeRef invariants, shapes and JvmErasure) — FOUND in `git log`
- Commit `86918e86` (test: pin pickler bytes per Scala3TypeRef dispatch path) — FOUND in `git log`
- Commit `337334b7` (docs: record gate base) — FOUND in `git log`
- `git diff --stat 5c724015e34803d3716f2a046c7d0901558e9ea8..HEAD -- '*/src/main/*'` — empty (zero production changes)
- `git diff 5c724015e34803d3716f2a046c7d0901558e9ea8..HEAD -- .planning/REQUIREMENTS.md` — empty (INVARIANT-01 untouched, stays `[ ]`)
- Foreign-dirty footprint (`git status --short | wc -l`): 51 before this plan's own edits were staged, 49
  after both commits landed (exactly this plan's own 2 now-committed files subtracted) — every foreign file
  named in the hazard disclosure, plus the separately-staged `Sort.kt`, remains present and untouched.
