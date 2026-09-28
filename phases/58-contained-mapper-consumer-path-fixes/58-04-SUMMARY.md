---
phase: 58-contained-mapper-consumer-path-fixes
plan: 04
subsystem: kettle-tasty-emitter (runtime backing)
tags: [kotlin, scala3, tasty, runtime-backing, nested-class, plain-accessors, fidelity]

# Dependency graph
requires:
  - phase: 58-contained-mapper-consumer-path-fixes (research)
    provides: exact root-cause diagnosis (RuntimeBackingSpec.nestedSpecsFor's `it.isCase` filter) and the
      PLAIN_ACCESSORS extension fix shape
provides:
  - a nested plain (non-`data`) Kotlin class's constructor `val`/`var` and computed `val` (no backing
    field) are readable/writable from Scala 3 on a real JVM, on both the compiler-plugin and consumer
    (metadata front-end) paths
affects: [any future nested-class runtime-backing work in kettle-tasty-emitter]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "shared plainAccessorsSpec helper reused by the top-level ownSpec branch and nestedSpecsFor, avoiding
      duplicated PLAIN_ACCESSORS construction"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedPlainClassPropertyAcceptanceTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/NestedPlainAccessorConsumerProofTest.kt
    - .planning/phases/58-contained-mapper-consumer-path-fixes/evidence/58-04-red.txt
    - .planning/phases/58-contained-mapper-consumer-path-fixes/evidence/58-04-nested-accessor-javap.txt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt

key-decisions:
  - "Generalized nestedSpecsFor's filter instead of building a new @JvmName/companion-forwarder mechanism —
    matches 58-RESEARCH.md's corrected diagnosis, not 58-CONTEXT.md's superseded guess"
  - "Reused the real, already-committed kettle.nested.* nestedClassifierFixture jar (Tree.Leaf/Tree.Branch/
    Node.Impl/Wrapper are all nested PLAIN, non-data classes) for the consumer-path proof instead of
    authoring a new fixture — it already exercised exactly the unbacked shape"

patterns-established:
  - "A single small private helper (plainAccessorsSpec) shared between a top-level and a nested code path,
    instead of duplicating spec construction — kept per user's own code-style preference"

requirements-completed: [FIDELITY-15]  # informational only -- this plan does not tick REQUIREMENTS.md; 58-07 (CLOSING) owns that bookkeeping

# Metrics
duration: 35min
completed: 2026-09-28
---

# Phase 58 Plan 04: Nested Plain-Class Property Runtime Backing Summary

**Extended the existing, case-ness-agnostic `RuntimeBackingKind.PLAIN_ACCESSORS`/`PlainAccessorRuntimeBacking` mechanism to nested (non-`data`) Kotlin classes, fixing a real `NoSuchMethodError` on both the compiler-plugin and consumer front-end paths.**

## Performance

- **Duration:** ~35 min
- **Tasks:** 3/3 completed
- **Files modified:** 6 (2 new test classes, 2 evidence files, 1 emitter source file, 1 emitter test file)

## Accomplishments

- Root-caused and fixed `RuntimeBackingSpec.nestedSpecsFor`'s `objectDef.nestedClasses.filter { it.isCase }`,
  which gave a nested PLAIN (non-`data`) class zero runtime backing at all — not even the field-read fast
  path a nested case class's constructor properties already got.
- Real-JVM proof on BOTH front-end paths: a purpose-built `Outer.Inner` fixture (compiler-plugin path) and
  the real, already-committed `kettle.nested.*` `nestedClassifierFixture` jar (`Tree.Leaf`/`Tree.Branch`/
  `Node.Impl`/`Wrapper` — consumer/metadata-frontend path).
- javap-confirmed the patched `Outer$Inner.class`: a constructor `val`/`var` with a real backing field
  resolves via `GETFIELD`/`PUTFIELD`; a computed `val` with no backing field (`doubled`) resolves through
  kotlinc's own real compiled `getDoubled()` via `INVOKEVIRTUAL` — exactly `PlainAccessorRuntimeBacking`'s
  pre-existing field-first/getter-fallback logic, unmodified.
- Zero regressions: `kettle-tasty-emitter:test` (all 78 tests), the compiler-plugin's nested/property/
  Arrow/mutable/delegated-property suites, and `kettle-testkit`'s `ArrowConsumerProofTest`/
  `DataEnumSealedProofTest`/new `NestedPlainAccessorConsumerProofTest` all pass, on both Scala legs.

## Task Commits

1. **Task 1: RED — real-JVM nested plain-class property tests on both front-end paths** - `65c92dfc` (test)
   - (housekeeping fix for a concurrent-execution git-index race) - `f0c88de3` (chore)
2. **Task 2: GREEN — PLAIN_ACCESSORS runtime backing for nested plain classes** - `081e0b7c` (feat)
3. **Task 3: javap evidence of the patched nested accessor and both-leg confirmation** - `b0f0d013` (docs)

_Note: this plan is not TDD-typed in the generic sense, but Task 1 (RED) and Task 2 (GREEN) followed the
same red/green discipline: both new acceptance test classes were committed failing first, with the exact
`NoSuchMethodError` lines captured in `evidence/58-04-red.txt`, before the emitter fix landed._

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedPlainClassPropertyAcceptanceTest.kt` - real
  kotlinc→Kettle plugin→scalac→JVM proof over a purpose-built `Outer.Inner` fixture, plus an ASM-based
  bytecode assertion (method presence + the `doubled()` → `INVOKEVIRTUAL getDoubled()` shape) that also
  copies the patched class to `build/ground-truth/nested-plain-accessor/` for Task 3's javap
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/NestedPlainAccessorConsumerProofTest.kt` -
  consumer-path real-JVM proof over the real `nestedClassifierFixture` jar
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - extracted
  `plainAccessorsSpec`, reused by the top-level `ownSpec` branch and the rewritten `nestedSpecsFor` (walks
  ALL `nestedClasses`, not just case ones); `PlainAccessorRuntimeBacking.kt` and `RuntimeBackingPass.kt`
  untouched
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` - four new unit tests
  (a nested plain class gets a PLAIN_ACCESSORS spec; one with no properties gets none; a nested trait with
  values still gets none; the pre-existing nested case-class spec is unchanged)

## Decisions Made

- Followed 58-RESEARCH.md's corrected diagnosis over 58-CONTEXT.md's superseded `@JvmName`/companion-
  forwarder framing — the closest, most-correct sibling mechanism was `PLAIN_ACCESSORS`, not a new
  forwarder pattern (would have duplicated `PlainAccessorRuntimeBacking`'s field-vs-getter fallback logic).
- Used ASM's core `ClassReader`/`ClassVisitor`/`MethodVisitor` API (already a `testImplementation` dependency
  of `kettle-compiler-plugin`) instead of `org.objectweb.asm.tree.ClassNode`, to read a single method's
  declared presence and its `visitMethodInsn` calls without adding a new `asm-tree` test dependency to that
  module — functionally identical to the plan's own illustrative "ASM ClassNode" wording, no build-file
  change needed.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - blocking/environment] A concurrently-executing plan's `git add` landed in the shared index**
- **Found during:** Task 1's commit step
- **Issue:** This repo has no per-plan git worktree isolation for THIS plan's own git operations (only some
  parallel plans use `.claude/worktrees/*`); a concurrently-running, different plan (DEFARG-04's Wave-0
  spike) staged its own new file (`AbstractMemberDefaultGroundTruthTest.kt`) between this plan's own
  `git status` check and `git commit` call, so it landed inside this plan's Task 1 commit.
- **Fix:** `git rm --cached` restored the file to untracked (kept on disk, byte-identical) in a follow-up
  commit, so the other plan's own commit still attributes it correctly.
- **Files modified:** none of this plan's own files were touched; the fix only reverted the accidental
  staging.
- **Commit:** `f0c88de3`

## New findings

None beyond what 58-RESEARCH.md already predicted. One measurement worth recording precisely: the real
`nestedClassifierFixture` jar's `Tree.Leaf`/`Tree.Branch` are declared as plain (non-`data`) Kotlin classes
inside a `sealed class Tree` — before this fix they were *also* silently unbacked (not just `Node.Impl`),
since `isCase` in this codebase means exactly Kotlin's `data` keyword
(`KotlinToScala3Mapper.kt`: `isCase = isData`), not "any sealed-hierarchy child." The consumer-path test
above exercises `Tree`'s exhaustive match via type-pattern matching (`case x: Tree.Leaf => ...`), not
extractor/`unapply` matching, which is the correct, unmodified shape for a non-case sealed child either way.

## Self-Check: PASSED

All 7 created/modified files confirmed present on disk; all 4 commit hashes (`65c92dfc`, `f0c88de3`,
`081e0b7c`, `b0f0d013`) confirmed in `git log`.
