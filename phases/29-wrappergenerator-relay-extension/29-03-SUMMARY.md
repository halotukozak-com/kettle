---
phase: 29-wrappergenerator-relay-extension
plan: 03
subsystem: runtime-tests
tags: [kotlin-interop, UArray, arrow-core, munit, reflection, runtime-test, inline-class]

requires:
  - phase: 29-wrappergenerator-relay-extension
    plan: 01
    provides: generateOpaqueOperatorRelays emitting 4 UArray opaque-receiver relay files
  - phase: 29-wrappergenerator-relay-extension
    plan: 02
    provides: renderWrapper extended to emit apply/update for NEL/Cache get-impl/set-impl

provides:
  - UArrayOperatorTest: 19 munit tests covering all 8 UArray operator JVM statics via reflection
  - ArrowOperatorTest: 15 munit tests covering all 5 Arrow -impl JVM statics via reflection
  - Cross-cutting regression guards: OPUARR-cross + OPARROW-cross assert all 13 statics resolve
  - Memoization contract documentation: cache set-impl is write-once (memoize-once, not replace)

affects:
  - Plan 04 (SkipReductionTest SKIP-08f threshold flip — runtime contract layer now verified)

tech-stack:
  added:
    - "arrow-core-jvm 2.1.2 % Test added to runtime module (Rule 3 auto-fix — required for ArrowOperatorTest)"
  patterns:
    - "Reflection-based static dispatch test: Class.forName + getDeclaredMethods.find + setAccessible(true) + invoke"
    - "InvocationTargetException unwrap in invokeStatic helper — propagates actual exception for intercept[T]"
    - "Plain java.util.ArrayList as NEL underlying type for get-impl testing (opaque erases to List)"
    - "AtomicReference<Map<K,V>> as AtomicMemoizationCache underlying; ConcurrentHashMap as ConcurrentMapMemoizationCache underlying"

key-files:
  created:
    - runtime/src/test/scala/kotlin/collections/unsigned/UArrayOperatorTest.scala
    - runtime/src/test/scala/arrow/core/ArrowOperatorTest.scala
  modified:
    - build.sbt

key-decisions:
  - "Rule 3 auto-fix: added arrow-core-jvm % Test to runtime module — without it ArrowOperatorTest would throw ClassNotFoundException at runtime"
  - "Rule 1 auto-fix: corrected cache set-impl semantics — javap inspection revealed both AtomicMemoizationCache and ConcurrentMapMemoizationCache use memoize-once (putIfAbsent / CAS write-once) not 'returns previous value' as RESEARCH.md stated. Tests assert actual contract."

patterns-established:
  - "MemoizationCache contract: set-impl returns the CURRENT value (after memoize-once store), not the previous value. write-once: second call with different value returns existing value unchanged."
  - "NEL reflection pattern: buildNelList(items*) = plain java.util.ArrayList — matches JVM erasure of NonEmptyList opaque type"

requirements-completed:
  - OPUARR-01
  - OPUARR-02
  - OPUARR-03
  - OPUARR-04
  - OPUARR-05
  - OPARROW-01
  - OPARROW-02
  - OPARROW-03

duration: 6min
completed: 2026-04-28
---

# Phase 29 Plan 03: Runtime Operator Tests Summary

**34 new munit tests in 2 files exercise all 13 Arrow+UArray operator JVM statics via reflection, providing the runtime behavior contract that Plans 01-02's generated extensions must satisfy**

## Performance

- **Duration:** ~6 min
- **Started:** 2026-04-28T16:04:11Z
- **Completed:** 2026-04-28T16:10:00Z
- **Tasks:** 2 (Task 1: UArrayOperatorTest 19 tests; Task 2: ArrowOperatorTest 15 tests)
- **Files modified:** 3 (2 new test files + build.sbt)

## Accomplishments

- Created `UArrayOperatorTest.scala` with 19 munit tests covering all 4 UArray types: apply roundtrip, update roundtrip, ArrayIndexOutOfBoundsException propagation, unsigned bit-pattern preservation (UByte 0xFF, UShort 0xFFFF, ULong -1L), and a cross-cutting static-existence guard for all 8 mangled JVM names
- Created `ArrowOperatorTest.scala` with 15 munit tests covering NEL (4 tests), AtomicMemoizationCache (3 tests), ConcurrentMapMemoizationCache (3 tests), 2 cross-cutting guards, 3 edge cases
- Added `arrow-core-jvm % Test` to runtime module (Rule 3 auto-fix)
- Corrected RESEARCH.md memoization cache contract via javap inspection (Rule 1 auto-fix)
- Full runtime suite: 141 tests, all green

## Test Counts

| File | Tests | Coverage |
|------|-------|---------|
| UArrayOperatorTest.scala | 19 | All 8 UArray statics; roundtrip + bounds + bit-pattern |
| ArrowOperatorTest.scala | 15 | All 5 Arrow -impl statics; NEL + both caches |
| **Total new** | **34** | ≥ 24 required |

## Task Commits

1. **Task 1: UArrayOperatorTest + build.sbt fix** - `8896010` (test)
2. **Task 2: ArrowOperatorTest** - `c0eb2a6` (test)

## Files Created/Modified

- `runtime/src/test/scala/kotlin/collections/unsigned/UArrayOperatorTest.scala` — 170 lines, 19 tests
- `runtime/src/test/scala/arrow/core/ArrowOperatorTest.scala` — 202 lines, 15 tests
- `build.sbt` — added `"io.arrow-kt" % "arrow-core-jvm" % "2.1.2" % Test` to runtime module

## Cross-Cutting Regression Guards

Both files include cross-cutting static-existence tests:

- `OPUARR-cross`: asserts all 8 UArray mangled JVM names (`get-w2LRezQ`, `set-VurrAj0`, `get-pVg5ArA`, `set-VXSXFK8`, `get-s-VKNKU`, `set-k8EXiF4`, `get-Mh2AYeg`, `set-01HTLdE`) resolve via `Class.forName` + `getDeclaredMethods` — guards against future kotlin-stdlib ABI rename
- `OPARROW-cross`: asserts all 5 Arrow `-impl` names resolve — guards against arrow-core ABI break
- `OPARROW-cross-immutable`: negative assertion that `arrow.core.NonEmptyList` has NO `set-impl` — regression guard against Plan 02 accidentally emitting `update` for an immutable collection

## Deviations from Plan

### Rule 3 Auto-fix: arrow-core-jvm missing from runtime test classpath

- **Found during:** Task 2 setup
- **Issue:** `runtime` module only had `kotlin-stdlib` + `munit` in test deps; `arrow.core.*` classes unavailable at test runtime
- **Fix:** Added `"io.arrow-kt" % "arrow-core-jvm" % "2.1.2" % Test` to `runtime` project settings in `build.sbt`
- **Files modified:** `build.sbt`
- **Commits:** `8896010` (included with Task 1)

### Rule 1 Auto-fix: Incorrect cache set-impl contract in RESEARCH.md

- **Found during:** Task 2 test run (4 failures in first attempt)
- **Issue:** RESEARCH.md stated "`set-impl` returns previous V" but actual behavior is memoize-once (write-once). Javap inspection confirmed:
  - `AtomicMemoizationCache.set-impl`: CAS loop stores value only if key absent, returns current value (the just-stored value on first insert, the existing value on repeat)
  - `ConcurrentMapMemoizationCache.set-impl`: calls `putIfAbsent` then returns new value if absent, existing value if present
- **Fix:** Rewrote tests to assert memoize-once contract; added detailed contract documentation in file header
- **Files modified:** `runtime/src/test/scala/arrow/core/ArrowOperatorTest.scala`
- **Commits:** `c0eb2a6`

**Impact on Plan 02 generated code:** The generated `update(key: K, value: V): V` extension (which calls `set-impl`) has the memoize-once return behavior. Scala callers using `cache(k) = v` assignment syntax discard the return value naturally. Callers capturing the return get the "winning" value (either their new value if key was absent, or the existing value if key was already cached).

## Hand-off Note for Plan 04

The runtime test layer is now green (34 new tests + 107 pre-existing = 141 total runtime tests). Plan 04 can flip the SkipReductionTest `SKIP-08f` threshold from `<= 13` to `== 0` knowing that:
1. Plan 01 emits all 4 UArray opaque-receiver relay files (8 statics)
2. Plan 02 emits all 5 Arrow apply/update extensions (5 statics)
3. Plan 03 (this plan) verifies behavior end-to-end via reflection — runtime contract holds

Total new runtime tests added by Phase 29-03: **34** (informs GATE-05 in Phase 34).

---
*Phase: 29-wrappergenerator-relay-extension*
*Completed: 2026-04-28*
