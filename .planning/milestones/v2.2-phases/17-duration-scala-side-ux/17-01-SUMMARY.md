---
phase: 17-duration-scala-side-ux
plan: 01
subsystem: runtime
tags: [kotlin-time, duration, extension-methods, scala3, munit, reflection, value-class]

# Dependency graph
requires:
  - phase: 16-operator-symbol-verification
    provides: "stable example/compile baseline (3 ULR-02 errors, no new ones)"
provides:
  - "runtime/src/main/scala/kotlin/time/DurationSyntax.scala: 21 extension methods (Long/Int/Double × 7 units) returning kotlin.time.Duration"
  - "runtime/src/test/scala/kotlin/time/DurationSyntaxTest.scala: 40-test munit suite"
  - "munit 1.0.3 % Test added to runtime sbt module"
affects: [18-nel-fix, 19-ulr-fix, 20-state-refactor]

# Tech tracking
tech-stack:
  added: ["org.scalameta:munit:1.0.3 % Test (runtime module)"]
  patterns:
    - "Duration box-impl via reflection: DurationSyntax uses a private boxDuration helper that calls Duration.box-impl via reflection — same pattern as generated _DurationRelay code in example module"
    - "Duration unbox-impl via reflection: DurationSyntaxTest uses raw(d) helper via reflection to get underlying Long for static -impl calls"
    - "Kotlin inline value class bridging in runtime module: both box and unbox require reflection because Scala 3 classfile reader does not surface box-impl/unbox-impl as accessible members"

key-files:
  created:
    - runtime/src/main/scala/kotlin/time/DurationSyntax.scala
    - runtime/src/test/scala/kotlin/time/DurationSyntaxTest.scala
  modified:
    - build.sbt

key-decisions:
  - "Duration.box-impl via reflection: DurationKt.toDuration returns Long (JVM erasure). asInstanceOf[Duration] fails at runtime; box-impl static method exists but is not surfaced by Scala 3 classfile reader as a companion member. Solution: call box-impl via reflection (consistent with generated relay code pattern)"
  - "Static -impl methods via reflection in tests: Duration.toLong-impl, getInWhole*-impl etc. take primitive long; Duration instances cannot be passed directly. unbox-impl() instance method also not surfaced by Scala 3. Solution: reflection for both unbox and static -impl calls in tests"
  - "Zero generator changes (DUR-04): all 21 extensions live in runtime module only; plugin/ untouched"
  - "Braceless Scala 3 style preserved: no {} braces in DurationSyntax.scala outside scaladoc {{{ block"

patterns-established:
  - "Kotlin @JvmInline value class bridging in runtime (no type alias): use reflection for box-impl and unbox-impl calls; store Method references as private vals to avoid repeated lookups"
  - "Runtime module test infrastructure: munit 1.0.3 + testFrameworks += new TestFramework(munit.Framework) added to build.sbt runtime block"

requirements-completed: [DUR-01, DUR-02, DUR-03, DUR-04, DUR-05]

# Metrics
duration: 12min
completed: 2026-04-19
---

# Phase 17 Plan 01: Duration Scala-side UX Summary

**21 Scala 3 extension methods on Long/Int/Double enabling `500.milliseconds`, `5L.seconds`, `2.0.hours` literal syntax returning real `kotlin.time.Duration` instances, with 40-test munit suite — zero generator changes**

## Performance

- **Duration:** 12 min
- **Started:** 2026-04-19T16:20:06Z
- **Completed:** 2026-04-19T16:32:20Z
- **Tasks:** 3 (2 implementation + 1 verification)
- **Files modified:** 3

## Accomplishments

- Added `DurationSyntax.scala` with 21 extension methods (3 receivers × 7 DurationUnit values), delegating to `DurationKt.toDuration` with `box-impl`-via-reflection boxing
- Added `DurationSyntaxTest.scala` with 40 munit tests covering: 21 return-type positives, 7 round-trips, 4 DUR-05 usage examples, 5 cross-unit equality checks, 3 edge cases (zero, negative, Long.MaxValue boundary)
- `sbt "runtime/test"` green: 40/40 passed, 0 failures
- `sbt "example/compile"` baseline preserved: same 3 pre-existing ULR-02 errors, no new errors
- Plugin sources untouched (git diff empty), DurationSyntax absent from generated src_managed output

## Grep Counts (Phase Verification)

| Check | Expected | Actual |
|-------|----------|--------|
| `def (nanoseconds|...|days): kotlin.time.Duration` | 21 | 21 |
| `extension (self: (Long\|Int\|Double))` | 3 | 3 |
| `DurationKt.toDuration(self, DurationUnit.` | 21 | 21 |
| `test(` in DurationSyntaxTest.scala | >= 25 | 40 |

## Task Commits

1. **Task 1: Implement 21 duration syntax extensions** - `2850c56` (feat)
2. **Task 2: Write DurationSyntax test suite + munit setup + fix boxing** - `27877a3` (feat)
3. **Task 3: Regression check** - no commit (pure verification)

## Files Created/Modified

- `runtime/src/main/scala/kotlin/time/DurationSyntax.scala` — `object DurationSyntax` with 21 extensions; private `boxDuration` helper via reflection; braceless Scala 3 style
- `runtime/src/test/scala/kotlin/time/DurationSyntaxTest.scala` — `class DurationSyntaxTest extends munit.FunSuite` with 40 tests; `raw(d)` helper via reflection for unboxing
- `build.sbt` — `runtime` module: added `munit 1.0.3 % Test` and `testFrameworks += new TestFramework("munit.Framework")`

## Decisions Made

- **box-impl via reflection**: `DurationKt.toDuration` returns Scala `Long` (JVM erasure of inline class). `Long.asInstanceOf[kotlin.time.Duration]` compiles but throws `ClassCastException` at runtime (boxed `java.lang.Long` != `kotlin.time.Duration` JVM class). `Duration.`box-impl`` static method exists in bytecode but Scala 3 classfile reader does not surface it as a companion member. Resolution: call `box-impl` via reflection in a private `boxDuration` helper — identical to the generated `_DurationRelay` pattern in the example module.

- **unbox-impl and static -impl methods via reflection in tests**: Static helpers (`toLong-impl`, `getInWholeMilliseconds-impl`, etc.) expect a primitive `long` argument. A boxed `Duration` instance cannot be passed directly. `Duration.unbox-impl()` instance method returns the underlying `long` but is also not surfaced by Scala 3 classfile reader. Resolution: reflection for both.

- **No type alias shortcut**: The generated `kotlin_time_Duration_wrapper.scala` defines `type Duration = Long` in the example module — this is why the generated `toDuration` delegation compiles without boxing there. The runtime module intentionally avoids this type alias to preserve the real `kotlin.time.Duration` type in its API surface.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Duration boxing: `asInstanceOf` approach fails at runtime**
- **Found during:** Task 1 (first compile + test run attempt)
- **Issue:** Plan specified `DurationKt.toDuration(self, DurationUnit.X).asInstanceOf[kotlin.time.Duration]`. This compiles (Scala 3 allows the cast) but throws `java.lang.ClassCastException` at runtime because `java.lang.Long` cannot be cast to `kotlin.time.Duration` — the JVM class exists and enforces the cast.
- **Fix:** Use `Duration.box-impl(rawLong)` via reflection in a private `boxDuration` helper. Mirrors the `_DurationRelay`/`_DurationOps` pattern in generated code.
- **Files modified:** `runtime/src/main/scala/kotlin/time/DurationSyntax.scala`
- **Verification:** `sbt "runtime/test"` 40/40 green
- **Committed in:** `27877a3` (Task 2 commit, DurationSyntax.scala included)

**2. [Rule 1 - Bug] Test helper `raw(d)`: `unbox-impl()` not accessible from Scala 3**
- **Found during:** Task 2 (test compilation)
- **Issue:** Plan template used `d.`unbox-impl`()` in the `raw()` helper. Scala 3 classfile reader does not expose `unbox-impl` as a member of `kotlin.time.Duration`.
- **Fix:** Implement `raw(d)` via reflection: find and cache the `unbox-impl` method, then call via `invoke`. Similarly, all static `-impl` calls in tests use reflection.
- **Files modified:** `runtime/src/test/scala/kotlin/time/DurationSyntaxTest.scala`
- **Verification:** All 40 tests pass
- **Committed in:** `27877a3`

---

**Total deviations:** 2 auto-fixed (both Rule 1 — runtime/compile correctness for Kotlin @JvmInline value class bridging)
**Impact on plan:** Both fixes are necessary and correct. The reflection approach is consistent with how the generator handles this in the example module. No scope creep; all 5 DUR requirements satisfied.

## Edge Case Characterizations (stdlib behavior discovery)

- **`Long.MaxValue.nanoseconds`**: Does NOT throw. Returns a finite Duration. As of kotlin-stdlib 2.1.20, `Long.MaxValue` nanoseconds (~292 years) is within Duration's finite range (Kotlin uses millis-based internal representation with a separate ±INFINITE sentinel at specific magic values). The test asserts `isFinite-impl` returns `true` — confirmed passing.

- **Zero Duration**: `0.milliseconds`, `0L.milliseconds`, `0.0.milliseconds` all compare equal. `isPositive-impl` = false, `isNegative-impl` = false (zero is neither positive nor negative in Kotlin Duration semantics).

- **Negative Duration**: `-500.milliseconds` produces a valid negative Duration. `isNegative-impl` = true. `toLong-impl(d, MILLISECONDS)` returns `-500L`.

## sbt Test Results

```
kotlin.time.DurationSyntaxTest:
  40 tests, 0 failures, 0 errors
  Passed: Total 40, Failed 0, Errors 0, Passed 40
```

## DUR Requirements Status

| Req | Description | Status |
|-----|-------------|--------|
| DUR-01 | 7 Long extensions (ns, µs, ms, s, min, hr, day) | SATISFIED |
| DUR-02 | 7 Int extensions | SATISFIED |
| DUR-03 | 7 Double extensions | SATISFIED |
| DUR-04 | Extensions in runtime module, no generator changes | SATISFIED |
| DUR-05 | 500.milliseconds, 2.hours, 10L.nanoseconds, 2.5.seconds all work | SATISFIED |

## Next Phase Readiness

Phase 18 (NEL/NonEmptySet wrapper fix) can proceed independently — DurationSyntax is runtime-only with no dependencies on the plugin module. The `runtime` module now has munit configured for future test additions.

## Issues Encountered

None beyond the two auto-fixed deviations documented above.

---
*Phase: 17-duration-scala-side-ux*
*Completed: 2026-04-19*
