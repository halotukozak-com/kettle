---
phase: 85-bounded-vararg-element-erasure
plan: 01
subsystem: derivation
tags: [vararg, erasure, jvm-descriptors, kotlin-mapper, scala3, type-parameters]

# Dependency graph
requires: []
provides:
  - "JvmDescriptors.descriptorOf's scala.Array[T] branch forwards typeParamBounds into the element-type recursion, so a bounded vararg element (T : Comparable<T>) erases to its bound instead of Object"
  - "The identical fix mirrored into JvmErasure.kt's hand-synced duplicate Array branch"
  - "Three real kotlinc-compiled bounded-vararg fixture functions (sortedOf, maxOfAll, totalLength) proven end-to-end: real derive, real -Werror Scala 3 T* call (direct and spread), real JVM execution"
  - "Plain-jar host descriptors for all three fixture functions confirmed via ASM read + javap against real kotlinc bytecode"
affects: [85-02-arrow-remeasurement-and-close]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Array-element erasure now threads the SAME typeParamBounds map the caller supplied one hop into the element-type recursion, while the ref.isTypeParamRef branch's own bound lookup still resolves with an empty map (termination rule unchanged) -- the two recursion sites now have deliberately different depths, confirmed by regression tests on both"

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmErasureTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationTest.kt
    - kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt

key-decisions:
  - "The fix is exactly a one-line change in each of the two hand-synced duplicate tables: descriptorOf(ref.typeArguments[0]) -> descriptorOf(ref.typeArguments[0], typeParamBounds) in JvmDescriptors.kt, callRecursive(ref.typeArguments[0] to emptyMap()) -> callRecursive(ref.typeArguments[0] to typeParamBounds) in JvmErasure.kt"
  - "The ref.isTypeParamRef branch's own inner emptyMap() recursion (the termination rule for a self-referencing bound) and overloadKey's emptyMap() default were deliberately left untouched -- confirmed by grep in the acceptance criteria, not just by intent"
  - "Three fixture shapes chosen to cover the generality space: sortedOf (self-referencing bound, single vararg param), maxOfAll (Arrow sort(A, vararg A)-shaped leading bounded param + trailing bounded vararg), totalLength (non-self-referencing bound, primitive Int return, mixing JVM types per kettle-test-authoring)"
  - "RED was confirmed twice: once at unit level (Task 1, before any production fix existed) and once at the end-to-end fixture level (Task 3, by temporarily reverting the two already-committed production files back to Task 1's commit, re-deriving with a cleared consumer cache, observing the exact pre-fix skip symptom, then restoring and re-confirming GREEN) -- both reverts were confirmed empty via git diff before the GREEN re-run"
  - "Stale comment in JvmDescriptorsTest claiming kettle-mapper's BUILTINS table has no kotlin.Comparable -> java.lang.Comparable entry was corrected (comment-only; it does have that entry, confirmed by reading Scala3TypeMapping.kt directly) rather than left to propagate"

patterns-established: []

requirements-completed: []

# Metrics
duration: 48min
completed: 2026-10-16
---

# Phase 85 Plan 01: Bounded Vararg Element Erasure Summary

**Forwarded the caller's `typeParamBounds` map one hop deeper into `JvmDescriptors.descriptorOf`'s (and its hand-synced duplicate `JvmErasure.descriptorOf`'s) `scala.Array[T]` branch, so a bounded vararg element (`T : Comparable<T>`) erases to its real bound instead of unconditionally to `Object` — proven on three real kotlinc-compiled fixture functions via a real `-Werror` Scala 3 `T*` call executing on a real JVM.**

## Performance

- **Duration:** 48 min
- **Started:** 2026-10-16 (first RED commit, `9fcdc448`)
- **Completed:** 2026-10-16
- **Tasks:** 3
- **Files modified:** 7 (0 created, 7 modified)

## Accomplishments
- Root-caused and fixed the exact one-line bug in both `JvmDescriptors.kt` (the real, reachable caller) and `JvmErasure.kt` (the documented hand-synced duplicate, currently dead for this specific bug but kept in sync per that file's own standing policy).
- Unit-level RED→GREEN proven in three test classes (`JvmDescriptorsTest`, `JvmErasureTest`, `VarargOverloadDisambiguationTest`), with every pre-existing method in those classes staying green throughout, and the unbounded/self-bound control cases passing on the unmodified tree (proving the RED failures were isolated to exactly the bounded-array-element shape).
- End-to-end proof on three new `varargFixture` functions: `sortedOf` (self-referencing bound), `maxOfAll` (Arrow's real `sort(A, vararg A)` shape — leading bounded param plus trailing bounded vararg), `totalLength` (non-self-referencing bound, primitive `Int` return). All three: derive without a skip, declare a Seq-shaped facade parameter with no `ACC_VARARGS` flag, and execute correctly from a real `-Werror` Scala 3 consumer using both direct `T*` and spread (`xs*`) call syntax on a real JVM.
- Plain-jar host descriptors read via ASM (`ClassFileFacts`) and independently confirmed via `javap -p -s` match exactly: `sortedOf([Ljava/lang/Comparable;)Ljava/util/List;`, `maxOfAll(Ljava/lang/Comparable;[Ljava/lang/Comparable;)Ljava/lang/Comparable;`, `totalLength([Ljava/lang/CharSequence;)I`.
- Zero regression: Phase 37 (`FBoundedMethodTypeParamNarrowingTest`) and Phase 40 (`VarargMappingTest`, `RepeatedParamShapeAcceptanceTest`, `VarargOverloadDisambiguation*Test`, both pre-existing `VarargFixtureTest` methods) all stay green, unmodified, on the fixed tree.
- `VARARG-02` stays `[ ]` Pending in `.planning/REQUIREMENTS.md`, untouched by this plan as instructed. **What this plan does NOT establish:** no claim is made here about the real `arrow-core-jvm` jar's `Comparison.sort` family specifically — `ArrowConsumerProofTest` was not touched, and `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` still list the gap as open. Plan 85-02 owns that re-measurement, the docs correction, and the `VARARG-02` tick.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED — unit cases pinning bounded Array[T] element erasure** - `9fcdc448` (test)
2. **Task 2: GREEN — forward typeParamBounds in both Array branches; zero-regression run** - `0a5d058d` (fix)
3. **Task 3: End-to-end — bounded-vararg varargFixture functions, real Scala T* call, real JVM, ASM descriptor check** - `5661eec7` (test)

**Plan metadata:** (this commit, immediately following) (docs: complete plan)

_Note: all three tasks are TDD-flavored per `kettle-test-authoring`'s feature-work discipline — RED confirmed for the right reason before any fix, then GREEN with zero test edits._

## Files Created/Modified
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` - `descriptorOf`'s `Array` branch now forwards `typeParamBounds` into its element-type recursion; KDoc extended by one sentence
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` - identical one-line fix mirrored into the hand-synced duplicate's `Array` branch; KDoc updated to match
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt` - five new cases (bounded/unbounded/self-bound array element, `methodDescriptor` threading, live mapper+`descriptorsOf` pipeline); one stale comment corrected
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmErasureTest.kt` - four new cases mirroring the duplicate table's own Array-branch behavior
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationTest.kt` - one new test method covering an Arrow `sort(A, vararg A)`-shaped bounded def plus its unbounded control
- `kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt` - three new bounded-vararg functions: `sortedOf`, `maxOfAll`, `totalLength`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt` - one new test method: real derive, plain-jar descriptor ground truth, derivation-health check, facade-shape check, four consumer probes (direct, spread, leading-param, primitive-return), call-site-shape check

## Decisions Made
See `key-decisions` in the frontmatter above.

## Deviations from Plan

None under Rules 1-4. The plan's own prescribed one-line fix (mirrored into both tables) and its own prescribed test/fixture additions were implemented exactly as specified, with every measured value matching the plan's own predictions (no literal needed correction after the first run).

## Issues Encountered
None. Every acceptance-criteria grep and verification command in the plan passed on the first attempt after each task's implementation.

## RED Evidence

### Task 1 (unit level, before any production fix existed)

`./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest" --tests "dev.kettle.emitter.VarargOverloadDisambiguationTest" --rerun`: 5 failed, all for the right reason —

```
JvmDescriptorsTest > a bounded type parameter used as an array element erases to its bound's bracketed descriptor() FAILED
    expected: <[Ljava/lang/Comparable;> but was: <[Ljava/lang/Object;>
JvmDescriptorsTest > an array element bounded by a non-self-referencing type erases to that bound() FAILED
    expected: <[Ljava/lang/CharSequence;> but was: <[Ljava/lang/Object;>
JvmDescriptorsTest > methodDescriptor threads the bounds map into a vararg array element, matching Arrow's real sort descriptor() FAILED
    expected: <(Ljava/lang/Comparable;[Ljava/lang/Comparable;)Ljava/util/List;> but was: <(Ljava/lang/Comparable;[Ljava/lang/Object;)Ljava/util/List;>
JvmDescriptorsTest > the live mapper plus descriptorsOf pipeline erases a Comparable-bounded vararg element to Comparable() FAILED
    expected: <([Ljava/lang/Comparable;)Ljava/util/List;> but was: <([Ljava/lang/Object;)Ljava/util/List;>
VarargOverloadDisambiguationTest > descriptorsOf erases a bounded vararg element to its bound in host and element name, matching Arrow's sort shape() FAILED
    expected: <(Ljava/lang/Comparable;[Ljava/lang/Comparable;)Ljava/util/List;> but was: <(Ljava/lang/Comparable;[Ljava/lang/Object;)Ljava/util/List;>
```

`./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest" --rerun`: 2 failed, same reason —

```
JvmErasureTest > a bounded type parameter used as an array element erases to its bound's bracketed descriptor() FAILED
JvmErasureTest > an array element bounded by a non-self-referencing type erases to that bound() FAILED
```

Every pre-existing method in all three classes stayed PASSED; the unbounded and self-bound control cases in the new sets also stayed PASSED (expected — they never reach the bugged recursion with a non-empty bound).

### Task 3 (end-to-end, after temporarily reverting the already-committed production fix)

`git checkout 0a5d058d~1 -- kettle-tasty-emitter/.../JvmDescriptors.kt kettle-mapper/.../JvmErasure.kt` (restoring the exact pre-fix lines), `rm -rf ~/.kettle/consumer-cache`, then `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.VarargFixtureTest" --rerun`:

```
VarargFixtureTest > a Scala T-star call against the vararg fixture compiles and executes(Path) PASSED
VarargFixtureTest > two colliding merge vararg overloads both link and execute with real T-star syntax(Path) PASSED
VarargFixtureTest > a bounded vararg element erases to its bound and a Scala T-star call executes(Path) FAILED
    unexpected skips: [
      kettle: kettle/vararg/Echo$package$.sortedOf expected kettle/vararg/EchoKt.sortedOf([Ljava/lang/Object;)Ljava/util/List;,
        but that host declares under 'sortedOf': [sortedOf([Ljava/lang/Comparable;)Ljava/util/List;],
      kettle: kettle/vararg/Echo$package$.maxOfAll expected kettle/vararg/EchoKt.maxOfAll(Ljava/lang/Comparable;[Ljava/lang/Object;)Ljava/lang/Comparable;,
        but that host declares under 'maxOfAll': [maxOfAll(Ljava/lang/Comparable;[Ljava/lang/Comparable;)Ljava/lang/Comparable;],
      kettle: kettle/vararg/Echo$package$.totalLength expected kettle/vararg/EchoKt.totalLength([Ljava/lang/Object;)I,
        but that host declares under 'totalLength': [totalLength([Ljava/lang/CharSequence;)I]
    ]
```

This is exactly the pre-fix symptom named in the research: the forwarder's computed host descriptor (Object-erased) finds no matching real member, because the real member is Comparable/CharSequence-erased. The two pre-existing `VarargFixtureTest` methods stayed PASSED (zero regression even on the reverted tree, as expected — they don't touch bounded varargs).

After confirming, `git checkout HEAD -- <the same two files>` restored the fix; `git diff -- '*/src/main/*'` and `git diff --cached -- '*/src/main/*'` were both empty before the cache was cleared again and the GREEN re-run confirmed all three methods PASSED.

## javap Ground Truth (plain fixture jar, real kotlinc 2.4.20 output)

```
$ javap -p -s -cp kettle-testkit/build/libs/kettle-testkit-0.1.0-SNAPSHOT-vararg-fixture.jar kettle.vararg.EchoKt

  public static final <T extends java.lang.Comparable<? super T>> java.util.List<T> sortedOf(T...);
    descriptor: ([Ljava/lang/Comparable;)Ljava/util/List;

  public static final <T extends java.lang.Comparable<? super T>> T maxOfAll(T, T...);
    descriptor: (Ljava/lang/Comparable;[Ljava/lang/Comparable;)Ljava/lang/Comparable;

  public static final <T extends java.lang.CharSequence> int totalLength(T...);
    descriptor: ([Ljava/lang/CharSequence;)I
```

These match exactly the `VarargFixtureTest`'s own `plainEchoKtFacts()` ASM-read assertions (`sortedOfHost?.descriptor`, `maxOfAllHost?.descriptor`, `totalLengthHost?.descriptor`).

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- The engine-level fix is complete, mirrored, and regression-tested in both erasure tables. Plan 85-02 can proceed directly to re-measuring the real `arrow-core-jvm:2.2.3` jar's `Comparison.sort` family through `ArrowConsumerProofTest` (its own `d.skipped` output should no longer name `Comparison`/`sort`), updating `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` and `ArrowConsumerProofTest`'s own class KDoc narrative, running the single-leg closing gate, and ticking `VARARG-02` to Complete.
- Nothing about the real Arrow jar was touched or re-derived in this plan — `ArrowConsumerProofTest` is byte-identical to how this plan found it. **This plan's own SUMMARY makes no claim about Arrow's `Comparison.sort` specifically being fixed** — only that the underlying erasure-table mechanism it depends on is fixed and proven on an equivalent, independently-built fixture.
- `VARARG-02` remains `[ ]` Pending in `.planning/REQUIREMENTS.md` (both the checklist line and the traceability row), confirmed unedited by this plan.

---
*Phase: 85-bounded-vararg-element-erasure*
*Completed: 2026-10-16*

## Self-Check: PASSED
