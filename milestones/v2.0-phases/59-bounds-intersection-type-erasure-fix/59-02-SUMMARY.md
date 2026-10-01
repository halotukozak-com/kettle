---
phase: 59-bounds-intersection-type-erasure-fix
plan: 02
subsystem: erasure
tags: [kotlin, scala3, jvm-descriptor, bounds, kotlinc, ground-truth]

requires:
  - phase: 57-ergonomics-ground-truth-spikes-verdicts
    provides: 57-02-kotlinc-javap-bounds-erasure.txt (real kotlinc+javap ground truth for multi-bound method type parameters)
provides:
  - JvmErasureTest.kt, the first direct regression test file for kettle-mapper's JvmErasure erasure table
  - Extended JvmDescriptorsTest.kt covering the same ground truth, plus the live VarargOverloadDisambiguation pipeline
  - Both erasure tables' KDoc stating the class-first bound rule identically
  - evidence/59-02-erasure-sync.txt, a per-shape sync table between kotlinc, JvmErasure and JvmDescriptors
affects: [60-bounds-intersection-type-erasure-fix-closing]

tech-stack:
  added: []
  patterns: [table-level-plus-pipeline parameterized test pairing a hand-built erasure call with the same shape through the real KotlinToScala3Mapper pipeline]

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmErasureTest.kt
    - .planning/phases/59-bounds-intersection-type-erasure-fix/evidence/59-02-erasure-sync.txt
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt

key-decisions:
  - "No functional source change in JvmErasure.kt or JvmDescriptors.kt -- both already correctly consume the caller-supplied upperBound (already class-first sorted by an earlier commit); only KDoc wording changed"
  - "Scala3TypeRef's own constructor forbids a package-less top-level type ref, so every multi-bound test shape (table-level and pipeline) is pinned under a real package (\"bounds\") instead of the 57-02 fixture's literal default package; the bare kotlinc ground-truth strings are quoted verbatim in a comment instead"

requirements-completed: [BOUNDS-01]

duration: 55min
completed: 2026-09-28
---

# Phase 59 Plan 02: Erasure-Table Ground-Truth Sync Summary

Pinned both `JvmErasure.kt` (kettle-mapper) and `JvmDescriptors.kt` (kettle-tasty-emitter) against Phase 57's
real kotlinc+javap multi-bound ground truth with new regression tests, and made a synchronized, comment-only
KDoc correction to both files stating the class-first bound rule identically -- no bytecode change.

## Performance

- **Duration:** 55 min
- **Started:** 2026-09-28T15:57:00Z (approx)
- **Completed:** 2026-09-28T16:52:00Z (approx)
- **Tasks:** 2/2 completed
- **Files modified:** 5 (2 created, 3 modified)

## Accomplishments

- Created `JvmErasureTest.kt`, kettle-mapper's first direct test file for `JvmErasure`: a 7-row table-level
  parameterized test, a 4-shape real-mapper-pipeline parameterized test, a falsifiability control (proves the
  class-first sort is load-bearing, not accidental), and a guard-unchanged test (the F-bound-plus-interface
  shape stays refused)
- Extended `JvmDescriptorsTest.kt` with the same table plus the SAME 4 shapes through the live production
  path (`VarargOverloadDisambiguation.descriptorsOf`), confirming `facade == host` for every shape (none are
  vararg)
- Both erasure tables' `descriptorOf` KDoc now say, word-for-word: "A BOUNDED type parameter erases to the
  raw erasure of the bound the caller supplies: the mapper's `upperBound`, which puts a class bound first and
  otherwise keeps declaration order, matching kotlinc."
- Dropped the stale `08-07:`/`08-06:` phase-number comment prefixes in `JvmDescriptors.kt`
- Wrote `evidence/59-02-erasure-sync.txt`, a per-shape table matching all 7 57-02 ground-truth shapes against
  both erasure tables and the pipeline, both Scala legs (3.9.0 default, 3.3.8 LTS) green

## Task Commits

1. **Task 1: Pin both erasure tables to the 57-02 ground truth, table-level and through the mapper** -
   `05fd130c` (test)
2. **Task 2: Synchronized KDoc correction in both erasure tables, plus sync evidence** - `17d84ece` (docs)

_No TDD tasks in this plan (`tdd="false"` on both); each task is a single commit._

## Files Created/Modified

- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmErasureTest.kt` - new: table-level + pipeline pins for
  all 7 kotlinc ground-truth shapes, a falsifiability control, a guard-unchanged refusal test
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt` - extended with the same
  table and a live `VarargOverloadDisambiguation.descriptorsOf` pipeline test
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` - KDoc-only: states the class-first bound
  rule
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` - KDoc-only: same
  rule, plus removal of two stale phase-number comment prefixes
- `.planning/phases/59-bounds-intersection-type-erasure-fix/evidence/59-02-erasure-sync.txt` - new: per-shape
  sync table, both legs

## Decisions Made

- **No functional source change needed.** Confirmed by re-reading both files: each already erases a bound to
  whatever `Scala3TypeParam.upperBound`/the caller's `typeParamBounds` map supplies, and `upperBound` is
  already class-first sorted (an earlier commit fixed that). Only KDoc wording needed correction.
- **Test package choice: `"bounds"`, not the default package.** The 57-02 fixture's real Kotlin source has no
  package statement, so kotlinc's real descriptors are bare (`LA;`, not `Lsomepkg/A;`). Two independent
  things block reproducing that literally in these tests: (1) `KFileDecl.map()`'s own `UNNAMED_PACKAGE` guard
  refuses a blank-package file outright (anticipated by the plan), and (2) `Scala3TypeRef`'s own data-class
  invariant (`packageName.isEmpty() == (isTypeParamRef || owner != null)`) makes it impossible to even
  *construct* a package-less top-level `Scala3TypeRef` for the table-level test, which calls `JvmErasure`/
  `JvmDescriptors` directly and does not go through the file-level guard at all -- this second point was not
  explicitly anticipated by the plan for the table-level test, only for the pipeline test. Both test files
  therefore pin every multi-bound shape under package `"bounds"` (e.g. `(Lbounds/A;)Lbounds/A;` instead of
  `(LA;)LA;`), and both files carry a comment quoting the bare kotlinc ground-truth strings verbatim so the
  literal, real descriptors stay visibly pinned in the test source even though the computed test values use
  the substitute package. The `evidence/59-02-erasure-sync.txt` MATCH column records "same bound wins the
  erasure slot", not byte-identical text.

## New findings

- `Scala3TypeRef` cannot represent a package-less top-level type at all (constructor-level invariant, not
  just the mapper's file-level `UNNAMED_PACKAGE` refuse) -- worth knowing for any future test that wants to
  mirror a default-package Kotlin fixture literally. No action needed for BOUNDS-01/BOUNDS-02: every real
  Kotlin/Scala interop target is expected to declare a package (per `JvmErasure`'s own existing KDoc), so this
  is not a gap in scope for this plan.
- No other divergence found between kotlinc's real erasure and either table's output for any of the 7 ground-
  truth shapes -- `ERASURE-SYNC-ALL-MATCH: yes` for all rows.

## Deviations from Plan

### Auto-fixed Issues

None -- no bug, missing functionality, or blocker was found in `JvmErasure.kt`/`JvmDescriptors.kt`; the plan
correctly predicted zero functional source change.

**Total deviations:** 0 auto-fixed. One documented test-construction adaptation (package choice, see
"Decisions Made" above), explicitly anticipated in kind (though not in full scope) by the plan itself, not a
Rule 1-4 deviation against source code.

**Impact:** None on production behavior. Both erasure tables are now regression-tested against real kotlinc
ground truth for the first time (`JvmErasure` had no prior direct test file at all), with zero bytecode
change.

## Next Phase Readiness

Plan 59-02 is complete. This is NOT the phase's closing plan -- `.planning/REQUIREMENTS.md`,
`.planning/ROADMAP.md` and `.planning/STATE.md` were deliberately left untouched; all phase-level bookkeeping
(including marking BOUNDS-01 complete) is done by hand in plan 59-05.

## Self-Check: PASSED

All 6 claimed files verified present on disk; both task commits (`05fd130c`, `17d84ece`) verified in
`git log`.
