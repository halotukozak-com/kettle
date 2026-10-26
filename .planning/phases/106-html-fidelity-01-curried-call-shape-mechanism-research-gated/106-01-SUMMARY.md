---
phase: 106-html-fidelity-01-curried-call-shape-mechanism-research-gated
plan: 01
subsystem: testing
tags: [kotlin-mapper, scala3, kotlinx-html, default-arguments, overload-resolution, tdd]

requires: []
provides:
  - "RED mapper-unit contract for the trailing-block default-overload shape (DefaultArgumentMappingTest, 4 new failing tests)"
  - "Controls pinning the fix's blast radius: run length 1, non-function last parameter, same-erasure suppression, constructors unchanged"
  - "Measured verdict on cross-declaration overload-collision precedence: a genuine pre-existing duplicate-signature hazard, not yet guarded"
  - "RED whole-jar contract for kotlinx-html's block-only body/div/p/html host methods (KotlinxHtmlRealLibraryConsumerProofTest)"
affects: [106-03, 106-04]

tech-stack:
  added: []
  patterns:
    - "RED-first unit pinning at the mapper level using hand-built KModule/KFunctionDecl fixtures, no TASTY/scalac involved"
    - "Whole-jar RED pinning via the real DerivedJarAssembler + ClassFileFacts.hasMethod, no production code touched"

key-files:
  created: []
  modified:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/DefaultArgumentMappingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ConstructorDefaultMappingTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt

key-decisions:
  - "Test 8's declared-overload-vs-synthesized-overload precedence case measured RED on the unmodified tree: resolveDefaultOverloadCollisions keeps a synthesized def and a later declared def side by side when they share an erasure, which 106-03 must fix."
  - "Test 8's second (trailing-block-shape) case measured as a passing control on the unmodified tree, for a different reason than the eventual fix's own silent-drop rule: today's single-drop-from-the-end suffix sibling (dropping the trailing block itself, not the parameter before it) never collides with the real declared run2(block)."

requirements-completed: [HTMLDSL-04]

duration: ~35min
completed: 2026-10-26
---

# Phase 106 Plan 01: RED-first trailing-block overload contract Summary

**Pins the mapper-level and whole-jar halves of the trailing-block default-overload fix RED-first, with zero production-code changes, and measures a genuine pre-existing overload-precedence hazard along the way.**

## Performance

- **Duration:** ~35 min
- **Completed:** 2026-10-26
- **Tasks:** 2/2 completed
- **Files modified:** 3

## Base SHA

`c95cd2e2bad9b419f6df77e837567dc2fc0047bb` (recorded before this plan's first commit, via `git rev-parse HEAD`). 106-03 and 106-04 should use this as their pre-fix reference point.

## Accomplishments

- Added Tests 1-4 to `DefaultArgumentMappingTest.kt`, pinning the trailing-block default-overload contract (a defaulted, Kotlin-function-typed last parameter after a defaulted run of length >= 2 gets one flat overload per positional-prefix length that keeps the block). All four fail on the unmodified tree, for the right reason (the actual list is missing exactly the new block-keeping overload).
- Added Tests 5-7 as controls that already pass unmodified: run length 1, a non-function last parameter, and same-erasure trailing-block suppression with no new diagnostic.
- Added Test 8, measuring the cross-declaration precedence question the objective flagged as open. Its first case (a synthesized suffix-drop overload sharing an erasure with a later-declared real overload) is a genuine pre-existing hazard: both defs survive side by side today, with zero refusal diagnostic, which 106-03 must fix. Its second case (the trailing-block shape) passes today as a control, though for an incidental reason — today's suffix-drop mechanism drops the *trailing* parameter itself (the block), not the parameter before it, so no [block]-only candidate exists yet to collide with the real declared `run2(block)`.
- Added Test 9 to `ConstructorDefaultMappingTest.kt`, pinning that constructors keep today's overload set with no block-only `<init>` overload (the fix is function-path only).
- Added five whole-jar `hostFacts.hasMethod(...)` assertions to `KotlinxHtmlRealLibraryConsumerProofTest.kt` for kotlinx-html's real `body`/`div`/`p`/`html` block-only host methods; the test fails on the first new assertion (`body`'s generic `TagConsumer`-receiver block-only overload), and the pre-existing `assertEquals(2, htmlDefaultCollisions.size)` FIDELITY-01 scope guard is byte-identical.

## Task Commits

1. **Task 1: RED mapper tests for trailing-block overloads, plus controls** - `2630d0dc` (test)
2. **Task 2: RED whole-jar assertions for the block-only kotlinx-html host methods** - `334370b3` (test)

_Both tasks are single-commit; no RED/GREEN/REFACTOR split was needed since no production code changes in this plan._

## Files Created/Modified

- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/DefaultArgumentMappingTest.kt` - Added `UNIT_REF`/`FUNCTION0_REF`/`FUNCTION1_REF` constants and 8 new tests (4 RED, 3 controls, 1 precedence measurement).
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ConstructorDefaultMappingTest.kt` - Added a local `FUNCTION1_REF`/`STRING_REF`/`UNIT_REF` and 1 new control test pinning constructors are unaffected.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt` - Added 5 block-only host-method assertions and replaced one comment line above the untouched FIDELITY-01 scope guard.

## Decisions Made

- Test 8's measured verdict (see below) is recorded as-is, neither weakened nor strengthened, per the plan's explicit instruction, since both outcomes are legitimate and 106-03 is the plan that acts on it.

## RED Failure Quotes

### Task 1 — `DefaultArgumentMappingTest` (24 tests, 5 failures; `ConstructorDefaultMappingTest`: 9 tests, 0 failures)

```
a defaulted block after a defaulted leading parameter gets an overload keeping only the block():
org.opentest4j.AssertionFailedError: expected: <[[classes, block], [classes], [], [block]]> but was: <[[classes, block], [classes], []]>

a longer defaulted run keeps the block after every positional prefix():
org.opentest4j.AssertionFailedError: expected: <[[prefix, count, block], [prefix, count], [prefix], [], [prefix, block], [block]]> but was: <[[prefix, count, block], [prefix, count], [prefix], []]>

a required leading parameter stays in every trailing-block overload():
org.opentest4j.AssertionFailedError: expected: <[[x, classes, block], [x, classes], [x], [x, block]]> but was: <[[x, classes, block], [x, classes], [x]]>

a top-level extension with a defaulted block gets the block-only overload with its receiver kept():
java.util.NoSuchElementException: Collection contains no element matching the predicate.

a declared overload wins over a synthesized one with the same erasure regardless of declaration order():
org.opentest4j.AssertionFailedError: exactly one run def must erase to (String): [
  Scala3DefDef(name=run, ..., params=[label], defaultForward=Scala3DefaultForward(droppedParams=[count], mask=2), ...),
  Scala3DefDef(name=run, ..., params=[other], defaultForward=null, ...)
] ==> expected: <1> but was: <2>
```

### Task 2 — `KotlinxHtmlRealLibraryConsumerProofTest` (2 tests, 1 failure, in the second method)

```
the derived jar names package objects like kotlinc and emits each duplicated tag name from one package object(Path) FAILED:
org.opentest4j.AssertionFailedError: expected the omitted-classes body overload that keeps only the block,
declared: [<clinit>()V, <init>()V, a(...), ..., body(Lkotlinx/html/HTML;)V, body(Lkotlinx/html/HTML;Ljava/lang/String;)V,
body(Lkotlinx/html/HTML;Ljava/lang/String;Lkotlin/jvm/functions/Function1;)V, body(Lkotlinx/html/TagConsumer;)Ljava/lang/Object;,
body(Lkotlinx/html/TagConsumer;Ljava/lang/String;)Ljava/lang/Object;,
body(Lkotlinx/html/TagConsumer;Ljava/lang/String;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;, ...]
==> expected: <true> but was: <false>
```

The real jar's `body` host method set has every omitted-`classes` overload EXCEPT the block-only one
(`body(Lkotlinx/html/TagConsumer;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;`), confirming the RED failure
is for the right reason: that specific signature genuinely does not exist yet. The first test method in the class
passed; the pre-existing `assertEquals(2, htmlDefaultCollisions.size)` guard is unchanged and still present verbatim.

## Test 8 Measured Verdict (both cases)

**Case 1 (plain suffix-drop vs. a later declared overload, both erasing to `(String)`): FAILS — a genuine pre-existing
duplicate-signature hazard.** `run(label: String, count: Int = default)` declared before `run(other: String)`
produces TWO surviving `run` defs erasing to `(Ljava/lang/String;)` — the synthesized `run(label)` single-drop
sibling (mask 2, `defaultForward` non-null) AND the real declared `run(other)` (`defaultForward == null`) — with
ZERO `DEFAULT_ARGUMENT` refusal diagnostic. This is exactly the mechanism the plan's objective predicted:
`resolveDefaultOverloadCollisions` is first-seen-wins and always keeps a `defaultForward == null` def regardless of
what already claimed that erasure key. 106-03 must fix this so the declared overload wins and the synthesized one
is refused instead.

**Case 2 (trailing-block shape, same precedence question): PASSES — a control today, for an incidental reason.**
`run2(label: String = default, block: Function0 = default)` declared before the real `run2(block: Function0)` was
measured in isolation (a throwaway scratch test, run then discarded, not part of the committed diff) to produce
exactly these `run2` defs today: `[label, block]` (primary), `[label]` (today's single suffix-drop, mask 2 —
drops `block` itself, NOT the trailing-block mechanism's eventual `[block]`-keeping candidate), `[]` (mask 3), and
the real declared `[block]` (`defaultForward == null`). Only the declared `[block]` erases to `(Function0)`, so the
test passes — but only because today's mechanism drops the trailing parameter wholesale rather than keeping it;
once 106-03 adds the real trailing-block mechanism, a NEW `[block]`-only synthesized candidate will exist and
collide with this same declared overload, and the precedence fix must make the declared one win there too. This
test continues to guard exactly that, post-fix.

## Deviations from Plan

None - plan executed exactly as written. The one judgment call (isolating Test 8's second case via a temporary,
uncommitted scratch test method to measure it independently, since JUnit aborts a test method at its first failed
assertion) was a verification-only step; the scratch method was removed before the final commit and never
appears in the committed diff.

## Self-Check

- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/DefaultArgumentMappingTest.kt` exists and contains 8 new tests, FUNCTION1_REF count 6 (>= 4 required).
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ConstructorDefaultMappingTest.kt` exists and contains 1 new test.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt` exists with 5 new assertions; fixed-string greps for the two descriptors return 4 and 1 respectively; `assertEquals(2, htmlDefaultCollisions.size)` grep returns 1.
- Commit `2630d0dc` exists in `git log`.
- Commit `334370b3` exists in `git log`.
- `git diff --stat c95cd2e2bad9b419f6df77e837567dc2fc0047bb..HEAD -- '*/src/main/*'` is empty (confirmed before writing this summary).

## Self-Check: PASSED
