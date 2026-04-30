---
phase: 29-wrappergenerator-relay-extension
plan: 02
subsystem: generator
tags: [kotlin-interop, wrapperGenerator, arrow-core, inline-class, opaque-type, apply, update, get-impl, set-impl]

requires:
  - phase: 29-wrappergenerator-relay-extension
    plan: 01
    provides: Stable WrapperGenerator with generateOpaqueOperatorRelays for UArray relay; renderWrapper baseline intact

provides:
  - renderWrapper extended to emit apply/update extensions for get-impl/set-impl operator-impl methods
  - NEL wrapper emits apply(index: Int): E = `get-impl`(self, index)
  - AtomicMemoizationCache wrapper emits apply(key: K): V and update(key: K, value: V): V
  - ConcurrentMapMemoizationCache wrapper emits apply(key: K): V and update(key: K, value: V): V
  - 8 unit tests in ArrowOperatorImplExtensionTest covering all behaviours (TDD RED+GREEN)
  - 7 pipeline integration tests in ArrowOperatorWrapperPipelineTest asserting OPARROW-01..03 on real 4-jar output

affects:
  - Plan 03 (runtime tests can now call nel(0), cache(k), cache(k) = v in example module)
  - Plan 04 (SkipReductionTest SKIP-08f: all 5 Arrow OperatorName cases now handled; threshold flip to == 0 ready)

tech-stack:
  added: []
  patterns:
    - "operatorImplExtensions: filter implFns for get-impl/set-impl, map to def apply/update with companion proxy call"
    - "Extension type params inherited from surrounding extension $tpDecl clause — no per-method type param needed"
    - "Cache set-impl returns V (not Unit): extension update return type matches JVM contract"
    - "Companion proxy as implementation, extension apply/update as surface API — both coexist in same wrapper"

key-files:
  created: []
  modified:
    - plugin/src/main/scala/kotlininterop/WrapperGenerator.scala
    - plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala

key-decisions:
  - "Extension apply/update delegate to existing companion proxy methods (not new reflection sites) — no new setAccessible() call needed in the extension"
  - "Cache update returns V (not Unit) to match JVM set-impl static return type — Scala callers using cache(k) = v naturally discard the value"
  - "Test T8 assertion uses 4-space indent prefix to distinguish companion factory inline def apply[K,V] from extension def apply(key: K)"

patterns-established:
  - "Phase 29 Arrow pattern: filter implFns by exact name ('get-impl'/'set-impl'), emit extension call to companion proxy with self as first arg"
  - "operatorImplExtensions inserted after def toString in extension block, before proxyBlock — preserves existing companion structure"

requirements-completed:
  - OPARROW-01
  - OPARROW-02
  - OPARROW-03

duration: 4min
completed: 2026-04-28
---

# Phase 29 Plan 02: Arrow Operator-Impl Extensions in renderWrapper Summary

**`renderWrapper` extended to emit `apply`/`update` Scala extensions in the opaque-type extension block for Arrow NEL/Cache classes, delegating to existing companion `get-impl`/`set-impl` proxies with correct V return type on cache `update`**

## Performance

- **Duration:** ~4 min
- **Started:** 2026-04-28T15:56:43Z
- **Completed:** 2026-04-28T16:01:30Z
- **Tasks:** 2 (Task 1: TDD renderWrapper extension + 8 unit tests; Task 2: 7 pipeline integration tests)
- **Files modified:** 2

## Accomplishments

- Extended `renderWrapper` (~20 LOC added) in `WrapperGenerator.scala` to detect `get-impl`/`set-impl` in `implFns` and emit `apply`/`update` extensions in the opaque-type extension block, delegating to the existing companion proxy methods
- NEL gets `def apply(index: Int): E = \`get-impl\`(self, index)` only (no `update` — NEL is immutable)
- Both cache classes get `def apply(key: K): V = \`get-impl\`(self, key)` and `def update(key: K, value: V): V = \`set-impl\`(self, key, value)` with correct V return type
- 8 unit tests (TDD RED → GREEN) and 7 pipeline integration tests all pass; 0 regressions

## New Emission Examples

**NEL (`arrow_core_NonEmptyList_wrapper.scala`):**
```scala
extension [E](self: NonEmptyList[E])
  def all: java.util.List[E] = self
  def toString: String = self.toString
  def apply(index: Int): E = `get-impl`(self, index)
```

**AtomicMemoizationCache (`arrow_core_AtomicMemoizationCache_wrapper.scala`):**
```scala
extension [K, V](self: AtomicMemoizationCache[K, V])
  def ref: java.util.concurrent.atomic.AtomicReference[...] = self
  def toString: String = self.toString
  def apply(key: K): V = `get-impl`(self, key)
  def update(key: K, value: V): V = `set-impl`(self, key, value)
```

**ConcurrentMapMemoizationCache** — identical apply/update pattern with `ConcurrentMap` underlying.

## Task Commits

1. **Task 1: renderWrapper extension + 8 unit tests (TDD RED+GREEN)** - `becf765` (feat)
2. **Task 2: ArrowOperatorWrapperPipelineTest 7 integration tests** - `9adc0fa` (test)

## Files Created/Modified

- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` — `operatorImplExtensions` val + `operatorBlock` in `renderWrapper` body (~20 LOC added inside `renderWrapper` only)
- `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` — `ArrowOperatorImplExtensionTest` (8 unit tests) + `ArrowOperatorWrapperPipelineTest` (7 integration tests) appended

## Decisions Made

- Extension `apply`/`update` call the existing companion proxy (e.g. `\`get-impl\`(self, index)`) rather than opening a new reflection site. The proxy is already emitted by `renderWrapper` into the companion object; the extension is purely a surface API delegating to it.
- Cache `update` returns `V` to match the JVM `set-impl` static return type (javap-confirmed). Scala callers using `cache(k) = v` syntax naturally discard the returned value.
- Test T8 was tightened to check `!content.contains("    def apply[K")` (4-space indent) instead of `!content.contains("def apply[K")` to avoid false-positive match against the companion factory `inline def apply[K, V]`.

## Deviations from Plan

None — plan executed exactly as written. All 8 unit-test acceptance criteria and 7 pipeline acceptance criteria verified before committing.

## Issues Encountered

One test logic issue discovered during T8 RED: the assertion `!content.contains("def apply[K")` falsely matched the companion factory `inline def apply[K, V]`. Fixed by narrowing the check to `"    def apply[K"` (4-space indent prefix distinguishing the extension method from the factory). This is an improvement to the test, not a deviation from the implementation.

## Confirmation: Result<T> Wrapper Unchanged

`ArrowOperatorWrapperPipelineTest.OPARROW-control` explicitly asserts that `kotlin_Result_wrapper.scala` does NOT contain `apply`/`update` extensions delegating to `get-impl`/`set-impl`. Result has `getOrNull-impl` and `isSuccess-impl` but NOT `get-impl` or `set-impl` — the filter correctly skips them. Existing `WrapperGeneratorTest` (37 tests) all pass unchanged.

## Next Phase Readiness

**For Plan 03 (runtime tests):**
The Arrow wrapper files now emit `apply`/`update` extensions. Runtime tests can import the generated wrappers and call `nel(0)` (apply), `cache(k)` (apply), `cache(k) = v` (update). The `update` return type is `V` so callers can also capture the previous value if desired.

**For Plan 04 (SkipReductionTest gate):**
Plans 01 and 02 together resolve all 13 OperatorName avoidable skips (8 UArray + 5 Arrow). Plan 04 can now atomically flip SKIP-08f from `<= 13` to `== 0` and drop `PostPhaseAvoidableThreshold` from 41 to 28 (41 - 13 = 28).

---
*Phase: 29-wrappergenerator-relay-extension*
*Completed: 2026-04-28*
