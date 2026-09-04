---
phase: 04-data-classes-enums
plan: 02
subsystem: kettle-model
tags: [kotlin, scala3, intermediate-model, data-classes, enums, tasty-shape]

# Dependency graph
requires:
  - phase: 03-kotlin-ir-extraction-core-type-mapping
    provides: KotlinDecls.kt / Scala3Tree.kt as the fixed Phase 3 seam this plan extends additively
provides:
  - "KDeclKind.ENUM_CLASS, KClassDecl.isData/primaryConstructorParams/enumEntries, KEnumEntry — Kotlin-side data-class and enum-class shape"
  - "Scala3ClassDef.isCase/isEnum/isSealed/isAbstract/ctorParams/caseAccessors/annotations — Scala 3 case-class and enum-root shape"
  - "Scala3ObjectDef.enumCases/typeAliases, Scala3EnumCase, Scala3TypeAlias — Scala 3 enum-companion shape"
  - "Scala3TypeRef.owner/isNested/isApplied plus MIRROR_PRODUCT/MIRROR_SUM/CHILD_ANNOTATION/REFLECT_ENUM/PRODUCT/SERIALIZABLE/array() constants"
  - "Scala3Annotation — the @Child-on-enum-root shape with a by-name term-argument reference"
affects: [04-03, 04-04, 04-05, 04-06, 05-sealed-hierarchies]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Decision A: every Kotlin enum entry maps to a Scala 3 'simple case' (companion val), never a nested case class — runtime-representation correctness, not just a style choice"
    - "Decision B: case-class/enum-ness are flags on the existing Scala3ClassDef/Scala3ObjectDef, not sibling types — keeps kettle-mapper/kettle-tasty-emitter/Phase 5 additive"

key-files:
  created: []
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt

key-decisions:
  - "Decision A (locked for whole Phase 4): simple-case enum shape, not class-case — a nested case-class TASTY shape would make `case Color.Red =>` compile to an always-false isInstanceOf test against Kotlin's real one-JVM-class enum bytecode"
  - "Decision B (locked for whole Phase 4): case/enum-ness are flags on Scala3ClassDef/Scala3ObjectDef, not new sibling types, so kettle-mapper/kettle-tasty-emitter/Phase 5 stay additive"
  - "KotlinToScala3Mapper now has an explicit KDeclKind.ENUM_CLASS branch that reports a diagnostic and maps nothing — required by Kotlin's exhaustive-when semantics the instant ENUM_CLASS existed, not a scope expansion; real enum mapping is 04-05"

patterns-established:
  - "Any addition to KDeclKind (a plain enum, not sealed) that is matched exhaustively elsewhere forces a downstream branch; add it as a diagnostic-only no-op branch rather than treating it as an architectural change"

requirements-completed: []  # DATA-01/DATA-02 deliberately NOT closed — this plan is model-shape only, no mapping/emission wired

# Metrics
duration: 45min
completed: 2026-08-16
---

# Phase 4 Plan 02: Extend Kotlin and Scala 3 Intermediate Models for Data Classes and Enums Summary

**Additive Phase 4 extension of `KotlinDecls.kt`/`Scala3Tree.kt`: Kotlin data classes and enum classes, and Scala 3 case
classes/enum roots/enum companions, are now representable as plain validated data — zero compiler, zero TASTY
dependency, every Phase 3 field and test untouched.**

## Performance

- **Duration:** ~45 min this session (continuation of a plan interrupted mid-Task-2 by a session usage limit; Task 1 was
  completed and committed in a prior session at `b4c27cb`)
- **Completed:** 2026-08-16
- **Tasks:** 2/2 complete
- **Files modified:** 5 (2 model files, 2 model test files, 1 forced downstream fix in kettle-mapper)

## Accomplishments

- `KotlinDecls.kt`: `KDeclKind.ENUM_CLASS`, `KEnumEntry(name, hasBodyOverride)`, and `KClassDecl.isData`/
  `primaryConstructorParams`/`enumEntries` (plus `caseFieldNames`/`enumEntriesWithOrdinal` derived properties and four
  new invariants) — completed in the prior session, verified intact and correct against the plan this session.
- `Scala3Tree.kt`: `Scala3TypeRef.owner`/`isNested`/`isApplied` and ten new companion constants (`INT`, `BOOLEAN`,
  `STRING`, `PRODUCT`, `SERIALIZABLE`, `REFLECT_ENUM`, `MIRROR`, `MIRROR_PRODUCT`, `MIRROR_SUM`, `CHILD_ANNOTATION`,
  `array()`) were already in place from the interrupted session; this session added the remainder:
  `Scala3ClassDef.isCase`/`isEnum`/`isSealed`/`isAbstract`/`ctorParams`/`caseAccessors`/`annotations`/`arity` with five
  invariants, `Scala3ObjectDef.enumCases`/`typeAliases` (plus new `Scala3TypeAlias`) with two invariants, and ten new
  tests plus one Phase 4 regression test in `Scala3TreeTest.kt`.
- Confirmed `kettle-model` is still dependency-pure (`:kettle-model:checkModelPurity` green) and every pre-existing
  Phase 3 test in both files is unedited and green.
- `kettle-mapper` and `kettle-model` both build and test green against the extended model with the one forced, in-scope
  fix (see Deviations).

## Task Commits

Task 1 was committed in the prior (interrupted) session, before this execution began:

1. **Task 1: Extend the Kotlin-side intermediate model for data classes and enum classes** - `b4c27cb` (feat) — prior
   session
2. **Task 2: Extend the Scala 3 target model for case classes, enums and nested/applied type references** - `f16068c`
   (feat) — this session, includes the forced `KotlinToScala3Mapper` fix (see Deviations)

**Plan metadata:** (this commit)

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — `ENUM_CLASS`, `KEnumEntry`, `KClassDecl`
  data-class/enum fields and invariants (Task 1, prior session)
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt` — data-class/enum-class construction
  and invariant tests (Task 1, prior session)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` — `Scala3ClassDef`/`Scala3ObjectDef` case-class
  and enum shape, `Scala3TypeAlias` (this session)
- `kettle-model/src/test/kotlin/dev/kettle/model/scala3/Scala3TreeTest.kt` — ten Task 2 behavior tests plus one
  regression test (this session)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — one added `KDeclKind.ENUM_CLASS`
  diagnostic-only branch, forced by Kotlin's exhaustive-`when` semantics once `ENUM_CLASS` existed (this session,
  deviation)

## Decisions Made

- **Decision A** (restated per plan's own `<output>` directive, since 04-05/04-06 build directly against it): every
  Kotlin enum entry maps to the Scala 3 "simple case" shape — a `val` in the companion — never a nested case class.
  Kotlin compiles `enum class Color { RED, GREEN, BLUE }` into exactly one JVM class with static fields; there is no
  runtime `Color$Red` class. If TASTY declared `Color.Red` as a nested case class, a Scala consumer's
  `case Color.Red =>` would compile to `isInstanceOf[Color.Red]`, which is always false against Kotlin's real bytecode —
  a silent runtime-correctness bug, not a compile error. The simple-case shape instead compiles `case Color.Red =>` to a
  stable-identifier equality test against `Color$.MODULE$.Red()`, which 04-09 backs with a real forwarder to Kotlin's
  `Color.RED`. Entries with constructor arguments fit via the enum class's own properties; entries with an anonymous
  body override lose their extra members, which 04-05 must report as a diagnostic rather than silently drop.
- **Decision B**: case-class-ness and enum-ness are flags on the existing `Scala3ClassDef`/`Scala3ObjectDef`, not new
  sibling types. A new `Scala3CaseClassDef` type would force `Scala3SourceUnit`, `KotlinToScala3Mapper`, and
  `Scala3TreePickler` to fan out on type at every call site, and Phase 5 (sealed hierarchies, where most subtypes are
  data classes) would need the same fan-out again.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `KotlinToScala3Mapper`'s `when(decl.kind)` was no longer exhaustive once `KDeclKind.ENUM_CLASS`
existed**

- **Found during:** Task 2 verification (running the downstream gate
  `:kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test`)
- **Issue:** Kotlin enforces exhaustive `when` over a plain (non-sealed) enum only when every case is covered
  explicitly; `KotlinToScala3Mapper.mapTopLevelClass`'s `when (decl.kind)` covered `OBJECT` and `CLASS, INTERFACE` but
  not the newly-added `ENUM_CLASS`, so `:kettle-mapper:compileKotlin` failed with
  `'when' expression must be exhaustive`. This is a direct, unavoidable consequence of Task 1's `KDeclKind.ENUM_CLASS`
  addition — the plan's own Task 1 action explicitly requires adding it — not evidence that the model change itself was
  non-additive.
- **Fix:** Added a `KDeclKind.ENUM_CLASS` branch that records a diagnostic and maps nothing, matching this file's
  existing pattern for every other not-yet-supported shape and matching 04-02's own explicit scope ("Closes neither — no
  TASTY is emitted, nothing is mapped, nothing is wired").
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- **Verification:** `:kettle-mapper:test` and `:kettle-model:test :kettle-model:checkModelPurity` both green after the
  fix.
- **Committed in:** `f16068c` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (1 blocking)
**Impact on plan:** Necessary to keep `kettle-mapper` compiling once `ENUM_CLASS` existed; adds zero real mapping logic,
so it does not pre-empt 04-05's work.

## Issues Encountered

**Pre-existing, out-of-scope build breaks found during the downstream verification gate**
(`:kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test`), neither caused by this plan and neither
fixed, per the scope-boundary rule (only fix issues directly caused by the current task's own changes). Logged to
`.planning/phases/04-data-classes-enums/deferred-items.md`:

1. `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` fails to compile
   (`Unresolved reference 'ir'` from `kotlin.ir.util.isNullable` instead of `this.isNullable()`) — confirmed via
   `git diff` to be a pre-existing, already-uncommitted broken edit in the working tree, unrelated to any 04-01/04-02
   commit.
2. `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassGroundTruthTest.kt` — all 8 test failures in the
   whole `:kettle-tasty-emitter:test` run (110 tests total) are confined to this one file, which is 04-01's own
   in-progress ground-truth measurement test (per the interrupted session's WIP commit, "not yet run/adjusted against
   real scalac output"). Belongs to 04-01, not 04-02.

Because of (1), the full three-module downstream gate
(`:kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test`) cannot currently pass as a single
command. Verified instead module-by-module: `:kettle-model:test :kettle-model:checkModelPurity` green,
`:kettle-mapper:test` green, `:kettle-tasty-emitter:test` green except for the pre-existing, unrelated
`CaseClassGroundTruthTest` failures; `:kettle-compiler-plugin` could not be verified at all due to the pre-existing
compile break in (1), which this plan does not touch and did not cause.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `KotlinDecls.kt` and `Scala3Tree.kt` now carry the full data-class and enum-class contract 04-03 (extraction), 04-04
  (case-class pickling), 04-05 (mapping) and 04-06 (enum pickling) build against in parallel.
- **Blocker for the rest of Phase 4/wave 2:** `kettle-compiler-plugin` does not currently compile (see Issues
  Encountered #1). Any plan depending on `:kettle-compiler-plugin:test` passing (directly or via the full-repo
  verification command) will need that fixed first — recommend a small out-of-band fix pass before or alongside 04-03.
- 04-01 (parallel wave-1 plan) is also still incomplete: `CaseClassGroundTruthTest.kt` has 8 failing tests and
  `EnumGroundTruthTest.kt` was never started, per the interrupted session's own WIP commit message.
- DATA-01/DATA-02 correctly remain `Pending` in REQUIREMENTS.md — this plan closes neither.

---
*Phase: 04-data-classes-enums*
*Completed: 2026-08-16*

## Self-Check: PASSED

All claimed files and commit hashes verified present.
