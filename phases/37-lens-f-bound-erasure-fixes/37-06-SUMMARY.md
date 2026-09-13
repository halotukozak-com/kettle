---
phase: 37-lens-f-bound-erasure-fixes
plan: 06
subsystem: mapper
tags: [f-bound, generics, erasure, kotlin-comparable, scala3-type-mapping, acceptance-test, javap]

# Dependency graph
requires:
  - phase: 37-lens-f-bound-erasure-fixes
    provides: "Plan 37-05's typeParamBounds-aware JvmDescriptors/JvmErasure duplicate pair and
      RuntimeBackingSpec's method-forwarder call site -- the engine-side half of FBOUND-01 this plan's
      mapper-side narrowing depends on to have any real effect."
provides:
  - "KotlinToScala3Mapper.mapTypeParam's FBOUNDED_METHOD_TYPE_PARAMETER refuse narrowed from
    'ownerIsMethod && self-referencing' to 'ownerIsMethod && remainingBounds.size > 1 && self-referencing'
    -- a SINGLE-bound self-referencing method type parameter (fun <T : Comparable<T>> maxOf) is now
    representable; the MULTI-bound case stays refused (erasedGlb divergence, v2)."
  - "A dedicated FBoundedMethodTypeParamNarrowingTest (4 cases) pinning the exact narrowing boundary,
    landed test-first (RED on the single-bound case before Task 2's fix) so a future full deletion of the
    guard cannot happen without breaking this test's own multi-bound-still-refused pin."
  - "Scala3TypeMapping.BUILTINS gained a kotlin.Comparable -> java.lang.Comparable entry, closing a
    real, independently-discovered (37-05) mapper gap that would otherwise have kept MaxOf.maxOf's
    forwarder descriptor mismatched (Lkotlin/Comparable; vs kotlinc's real Ljava/lang/Comparable;) even
    after 37-05's own erasure fix."
  - "FBoundAcceptanceTest's MaxOf test flipped from 'refused and uncompilable' to a real rung-3 proof:
    zero MaxOf warnings, MaxOf.tasty emitted, no runtime-backing skip, a real Scala 3 consumer compiles
    (maxOf[java.lang.Integer](3, 7)) and executes on a real JVM returning 7 -- confirmed on both Scala 3
    matrix legs (3.8.4, 3.3.8), with the javap-measured real forwarder descriptor recorded as evidence."
affects: [37-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Narrow, never delete: a refuse guard's condition gains an ADDITIONAL clause
      (remainingBounds.size > 1) rather than being restructured or removed, with a dedicated regression
      test landed test-first (RED before the fix) to make the still-required negative case structurally
      hard to accidentally widen away."
    - "kotlin-compiler-only source-level type -> real JVM type BUILTINS row: the same shape as
      FIDELITY-07/the kotlin.collections.* rows -- kotlin.Comparable has no physical class file and
      erases to java.lang.Comparable at the JVM level, so it needs its own BUILTINS entry rather than
      falling through toScala3's generic tail (which would preserve the fictitious 'kotlin' package)."
    - "Scala 3 boxing-at-call-site idiom for a Comparable-bounded Java/Kotlin generic method: instantiate
      the type parameter with the BOXED type (java.lang.Integer), not the unboxed primitive (Int) --
      scala.Int is never itself a subtype of java.lang.Comparable[Int], confirmed with a standalone,
      Kettle-uninvolved dotc probe (even Collections.max(List(1,2,3).asJava) fails identically)."

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/FBoundedMethodTypeParamNarrowingTest.kt
    - .planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-06-maxof-rung3-scala-3.8.4.txt
    - .planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-06-maxof-rung3-scala-3.3.8.txt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FBoundAcceptanceTest.kt

key-decisions:
  - "Resolved 37-05's flagged Scala3TypeMapping.BUILTINS gap (kotlin.Comparable -> java.lang.Comparable
    missing) as part of THIS plan, per the orchestrator's explicit pre-authorization: it is a direct,
    narrowly-scoped (one table entry) prerequisite for this plan's own MaxOf acceptance test to reflect
    reality, not a speculative widening. Committed as its own separate commit (bd60b5f), distinct from
    the guard-narrowing commit, so the two changes stay independently reviewable/revertable."
  - "The acceptance test's real Scala consumer calls maxOf[java.lang.Integer](3, 7), not the plan's
    illustrative maxOf[Int](3, 7): a real, pre-existing Scala 3 type-system fact (scala.Int is not itself
    Comparable[Int]; only boxed java.lang.Integer is) makes the literal maxOf[Int] form fail to typecheck
    against ANY real T <: java.lang.Comparable[T] bound, independent of Kettle entirely -- confirmed with
    a standalone dotc probe before touching the real test. Documented in both evidence files and the
    test's own KDoc so this is never mistaken for an unresolved Kettle gap."
  - "Ran both matrix legs via explicit -PscalaTestVersion overrides (3.8.4, 3.3.8) rather than the bare
    default invocation: kettleScalaLatestVersion was bumped to 3.9.0 in Phase 35 (predating this plan),
    so the bare default no longer resolves to '3.8.4' even though that is this project's own established
    evidence-filename label (set by 37-04/37-05). The override keeps the filename literally true instead
    of silently mismatched; documented explicitly in the 3.8.4 evidence file."

requirements-completed: []

# Metrics
duration: ~75min
completed: 2026-09-13
---

# Phase 37 Plan 06: FBOUND-01 mapper-half narrowing + rung-3 MaxOf proof Summary

**Narrowed `FBOUNDED_METHOD_TYPE_PARAMETER` to the multi-bound case only, closed a real `Scala3TypeMapping.BUILTINS` gap (`kotlin.Comparable` had no `java.lang.Comparable` target), and proved `fun <T : Comparable<T>> maxOf` compiles and executes to `7` from real Scala 3 on both matrix legs, with the real emitted forwarder descriptor confirmed by `javap`.**

## Performance

- **Duration:** ~75 min
- **Started:** 2026-09-13
- **Completed:** 2026-09-13
- **Tasks:** 3/3 plan tasks completed, plus one plan-authorized prerequisite fix
- **Files modified:** 2 source files (`KotlinToScala3Mapper.kt`, `Scala3TypeMapping.kt`), 3 test files
  (1 new, 2 modified), 2 evidence files created

## Accomplishments

- Landed a dedicated `FBoundedMethodTypeParamNarrowingTest` (4 cases) test-first: the single-bound case
  RED before Task 2's fix, the multi-bound-still-refused case GREEN both before and after (the pin that
  makes Task 2 a genuine narrowing, not a deletion), plus two pre-existing-behavior anti-regression pins
  (an ordinary bound, Arrow's sibling-bound `Atomic.update` shape).
- Narrowed `KotlinToScala3Mapper.mapTypeParam`'s `FBOUNDED_METHOD_TYPE_PARAMETER` guard by adding
  `remainingBounds.size > 1` to its condition — a single-bound self-referencing method type parameter is
  no longer refused; a multi-bound one still is, with a rewritten diagnostic message and rationale comment
  naming the real remaining divergence (`erasedGlb`'s lexicographic tie-break vs Kotlin's first-bound
  erasure), not the now-false "erases to Object" claim.
- Resolved 37-05's flagged `Scala3TypeMapping.BUILTINS` gap: added `kotlin.Comparable ->
  java.lang.Comparable`, the same class of fix as the existing `kotlin.CharSequence`/`kotlin.collections.*`
  rows (a Kotlin-compiler-only source-level view with no physical class file, erasing to the real JVM type).
  Without this, the real mapper-produced bound for `T : Comparable<T>` would still erase to
  `Lkotlin/Comparable;`, not kotlinc's real `Ljava/lang/Comparable;`, leaving the forwarder mismatched even
  after 37-05's own fix.
- Flipped `FBoundAcceptanceTest`'s `MaxOf` test from "refused and uncompilable" to a real rung-3
  compile-and-execute proof: zero `MaxOf`-naming Kettle warnings, `MaxOf.tasty` emitted, no
  `runtimeBacking.skipped` entry naming `MaxOf.maxOf`, a real Scala 3 consumer compiles, and the compiled
  consumer executes on a real JVM returning the concrete value `7` — confirmed on both the 3.8.4 and 3.3.8
  matrix legs, with the `javap`-measured real forwarder descriptor
  (`(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;`) recorded in both evidence files.
- Discovered and worked around a genuine, Kettle-unrelated Scala 3 type-system fact along the way: `scala.Int`
  is never itself a subtype of `java.lang.Comparable[Int]` (only boxed `java.lang.Integer` is), confirmed
  with a standalone `dotc` probe before touching the real acceptance test — the consumer therefore calls
  `maxOf[java.lang.Integer](3, 7)`, not the plan's illustrative `maxOf[Int](3, 7)`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Wave 0 — dedicated RED/GREEN narrowing-boundary regression test** - `b786bfc` (test)
2. **Task 2: narrow the guard to `remainingBounds.size > 1`** - `8f76052` (feat)
3. **Prerequisite fix (plan-authorized): `Scala3TypeMapping.BUILTINS` `kotlin.Comparable` entry** - `bd60b5f`
   (fix)
4. **Task 3: flip `FBoundAcceptanceTest`'s `MaxOf` test to a rung-3 compile+execute proof, both matrix legs**
   - `e775015` (test)

## Files Created/Modified

- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/FBoundedMethodTypeParamNarrowingTest.kt` - new, 4
  cases pinning the narrowing boundary (single-bound supported, multi-bound still refused, ordinary bound
  unaffected, Arrow's sibling-bound shape unaffected).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `mapTypeParam`'s
  `FBOUNDED_METHOD_TYPE_PARAMETER` guard gains `remainingBounds.size > 1`; rewritten rationale comment and
  refusal message.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - `BUILTINS` gains
  `"kotlin.Comparable" to Scala3TypeRef("java.lang", "Comparable")`.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` - the builtin-table-drift pin
  updated to include the new row.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FBoundAcceptanceTest.kt` - the `MaxOf` test
  renamed and rewritten to a real compile+execute proof; class-level and method-level KDoc paragraphs
  updated to state the Phase 37 fix; `Sorter`/`Ranked`/`PlainMultiBound`/`FIXTURE_SOURCE` untouched.
- `.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-06-maxof-rung3-scala-3.8.4.txt` /
  `-3.3.8.txt` - full per-leg evidence: command, git HEAD sha, JUnit-XML counts, the flipped test's five
  ordered assertions, the "why `java.lang.Integer`, not `Int`" account with the standalone dotc probe, and
  the `javap`-measured real forwarder descriptor.

## Decisions Made

See `key-decisions` in frontmatter: (1) resolving the `Scala3TypeMapping.BUILTINS` gap in this plan as a
plan-authorized prerequisite fix, kept as its own separate commit; (2) using `maxOf[java.lang.Integer]`
instead of the plan's illustrative `maxOf[Int]`, backed by a standalone, Kettle-uninvolved `dotc` probe;
(3) running both matrix legs via explicit `-PscalaTestVersion` overrides to keep the `3.8.4`
evidence-filename label literally true after Phase 35's default-version bump.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking, plan-pre-authorized] `Scala3TypeMapping.BUILTINS` missing `kotlin.Comparable` entry**
- **Found during:** Plan 37-05 (flagged explicitly for this plan); confirmed still present at the start of
  Task 3.
- **Issue:** No `kotlin.Comparable -> java.lang.Comparable` row existed, so the real mapper-produced bound
  for `T : Comparable<T>` was `Scala3TypeRef("kotlin", "Comparable", ...)`, which erases to
  `Lkotlin/Comparable;`, not kotlinc's real `Ljava/lang/Comparable;` — this would have kept
  `RuntimeBackingSpec` skipping the `MaxOf.maxOf` forwarder even after 37-05's own erasure fix and this
  plan's own guard narrowing.
- **Fix:** Added the single `BUILTINS` row (`"kotlin.Comparable" to Scala3TypeRef("java.lang",
  "Comparable")`), the same shape as the pre-existing `kotlin.CharSequence`/`kotlin.collections.*` rows;
  updated `Scala3TypeMappingTest`'s builtin-table-drift pin to match.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`,
  `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt`
- **Verification:** `:kettle-mapper:test` and `:kettle-tasty-emitter:test` both green after the change;
  the subsequent `FBoundAcceptanceTest` rung-3 test's assertions (a)-(c) (zero warnings, `.tasty` present,
  no runtime-backing skip) passed immediately once this fix landed.
- **Committed in:** `bd60b5f` (its own commit, separate from the guard-narrowing commit)

**2. [Rule 3 - Blocking] The plan's illustrative `maxOf[Int](3, 7)` consumer call does not typecheck in real Scala 3**
- **Found during:** Task 3, after the `BUILTINS` fix and guard narrowing both landed — the test still
  failed at the "consumer compiles" assertion with `Type argument Int does not conform to upper bound
  Comparable[Int]`.
- **Issue:** This is a genuine, pre-existing Scala 3 type-system fact unrelated to Kettle: `scala.Int` (an
  `AnyVal`) is never itself a subtype of `java.lang.Comparable[Int]` — only its boxed form
  `java.lang.Integer` implements `Comparable[Integer]`. Confirmed with a standalone, Kettle-uninvolved
  `ScalaOracle.compile` probe against a hand-written `def maxOf[T <: java.lang.Comparable[T]]` fixture:
  both `maxOf(3, 7)` (inferred) and `maxOf[Int](3, 7)` (explicit) fail; even Scala's own classic
  `java.util.Collections.max(List(1,2,3).asJava)` idiom fails identically for the same reason.
  `maxOf[java.lang.Integer](3, 7)` compiles and executes correctly (confirmed by the same probe before
  touching the real test).
- **Fix:** Changed the consumer source in `FBoundAcceptanceTest` to
  `kettle.sample.MaxOf.maxOf[java.lang.Integer](3, 7)`; documented the "why" in the test's own KDoc and in
  both evidence files, including the standalone probe's measured error messages, so this is never mistaken
  for an unresolved Kettle gap in a future session.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FBoundAcceptanceTest.kt`
- **Verification:** the rewritten test's assertions (d) and (e) both pass — the consumer compiles and
  `Run3.run` executes to the concrete value `7` — on both matrix legs.
- **Committed in:** `e775015` (part of the Task 3 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 3 — blocking issues, the first explicitly pre-authorized by
the orchestrator's own plan-execution instructions).
**Impact on plan:** Both fixes were necessary prerequisites for the plan's own literal acceptance criteria
to reflect reality; neither widens scope beyond what FBOUND-01's mapper-half narrowing and its rung-3 proof
required. No architectural changes, no speculative gap-hunting.

## Issues Encountered

Beyond the two deviations above (see "Deviations from Plan"), no other issues. The narrowing itself (Task
1/2) proceeded exactly as the plan specified: case 1 RED before the fix, cases 2-4 green throughout, the
`remainingBounds.size > 1` addition made all 4 green with the whole `:kettle-mapper:test` module staying
green.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- FBOUND-01 is now fully proven end-to-end: the engine-side erasure fix (37-05) + the mapper-side guard
  narrowing + the `Scala3TypeMapping.BUILTINS` gap closure (this plan) together make
  `fun <T : Comparable<T>> maxOf` derive, emit a forwarder whose descriptor matches kotlinc's real
  bound-erased method (`javap`-confirmed), and execute correctly from a real Scala 3 consumer on both
  matrix legs. FBOUND-01 is NOT ticked in `REQUIREMENTS.md` by this plan — only plan 37-07 (the phase's
  closing plan) does that, per this project's own multi-plan-requirements bookkeeping discipline.
- The multi-bound self-referencing case (`where T : Comparable<T>, T : Serializable`) remains refused,
  provably (pinned by `FBoundedMethodTypeParamNarrowingTest`'s own dedicated case) — the phase's stated
  boundary held; the `erasedGlb` divergence stays a named, still-open v2 item.
- Confirmed unchanged and unaffected: `Sorter`/`Ranked`/`PlainMultiBound` (class-level
  `CLASS_LEVEL_APPLIED_FBOUND`, a different guard) and Arrow's sibling-bound `Atomic.update <V, U : V, R>`
  shape (both `FBoundedMethodTypeParamNarrowingTest`'s own sibling-bound case and the pre-existing
  `EnclosingClassTypeParamBoundRefusalTest`/`ArrowExtensionFunctionAcceptanceTest`/
  `ArrowModuleCompileSmokeTest` suites all stayed green throughout).
- Plan 37-07 (the phase's closing plan) is next: full blanket gate on both Scala 3 matrix legs, frozen-
  boundary proof, `37-GATE-EVIDENCE.md` with five SC verdicts, and the LENS-01 + FBOUND-01 tick in
  `REQUIREMENTS.md`.

---
*Phase: 37-lens-f-bound-erasure-fixes*
*Completed: 2026-09-13*

## Self-Check: PASSED

All 8 claimed files found on disk (1 new test file, 2 modified mapper source files, 1 modified mapper test
file, 1 modified acceptance test file, 2 evidence files, this summary); all 4 task/fix commit hashes
(b786bfc, 8f76052, bd60b5f, e775015) found in git log.
