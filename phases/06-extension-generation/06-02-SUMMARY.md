---
phase: 06-extension-generation
plan: 02
subsystem: testing
tags: [scala3, kotlin-interop, inline-class, reflection, extension-methods, munit, runtime-test]

requires:
  - phase: 06-01
    provides: CodeGenerator -impl dispatch, WrapperGenerator conflicting-class detection, CompileTestHarness two-pass validation

provides:
  - Runtime integration test proving Duration extension method dispatch works end-to-end
  - WrapperGenerator.generateConflictingRelays() — generates test-safe relay files in kotlin.interop
  - Relay files use embedded reflection without source-level kotlin.time reference
  - kotlin.interop.all extended to export relay objects for conflicting inline classes
  - Relay safety filter (isSafeTypeForRelay) excludes methods with conflicting types, unbound generics

affects: [07-coverage-validation, phase-7]

tech-stack:
  added: []
  patterns:
    - "Conflicting-class relay pattern: generate extension methods on underlying type (Long) in safe package (kotlin.interop) with embedded Class.forName() reflection — no source-level kotlin.time reference"
    - "Relay safety filter: exclude impl methods whose param/return types reference conflicting classes, kotlin root-package types not in safe set, or unbound type params"
    - "kotlin.interop.all extended with relay exports to make Duration extensions available without kotlin.time import"

key-files:
  created:
    - example/src/test/scala/KotlinDurationTest.scala
  modified:
    - plugin/src/main/scala/kotlininterop/WrapperGenerator.scala
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/main/scala/kotlininterop/CompileTestHarness.scala
    - plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala

key-decisions:
  - "Relay in kotlin.interop, not kotlin.time: any source-level reference to kotlin.time in test code triggers Scala compiler to scan kotlin/time/ on classpath, finding the broken Kotlin stdlib Duration.class and causing a fatal error. Relay in kotlin.interop avoids this entirely."
  - "Long as extension receiver, not kotlin.time.Duration: since Duration = Long (type alias), extension methods on Long are equivalent at runtime. Test code uses Long literals directly, requiring no import of kotlin.time."
  - "Embedded reflection in relay: relay methods use Class.forName(string literal) without source-level package reference. Only compiled .class files reference kotlin.time at bytecode level; the Scala compiler never scans it during test compilation."
  - "Relay safety filter: methods with DurationUnit param type (kotlin/time/DurationUnit) excluded from relay because loading the relay .class would require the test compiler to resolve DurationUnit, triggering kotlin/time/ scan."
  - "Parens required on relay extension methods: zero-param relay methods must be declared def foo(): T not def foo: T. Calling a no-paren extension with () in Scala 3 triggers confusing errors about apply in scope."
  - "Kotlin Duration raw encoding: rawValue = nanoseconds * 2 (not nanoseconds). 1 hour = 7_200_000_000_000L, 1 second = 2_000_000_000L. Discovered by running reflection dispatch and observing toIsoString() output."
  - "Test deviates from plan: plan specified import kotlin.time._ktInterop.* and opaque Duration type. Actual implementation uses import kotlin.interop.all.* and Long literals because kotlin.time import in test code is impossible."

requirements-completed: [GEN-03]

duration: ~120min
completed: 2026-04-11
---

# Phase 06 Plan 02: Runtime Duration Integration Test Summary

**Duration extension relay in kotlin.interop generates test-safe Long extensions via embedded reflection, proving end-to-end -impl dispatch works at runtime without any kotlin.time source reference**

## Performance

- **Duration:** ~120 min
- **Started:** 2026-04-10T (continued from prior session)
- **Completed:** 2026-04-11T11:24:48Z
- **Tasks:** 1 (with significant deviation investigation)
- **Files modified:** 7

## Accomplishments

- Runtime integration test `KotlinDurationTest.scala` proves toIsoString(), isNegative(), isFinite() dispatch correctly at runtime (5 assertions, all pass)
- Discovered and solved the "kotlin.time test compilation" problem: any source reference to kotlin.time in test files causes fatal classfile loading error; solution is the relay pattern
- `WrapperGenerator.generateConflictingRelays()` generates per-class relay files in `package kotlin.interop` with embedded Class.forName reflection and no package reference
- `kotlin.interop.all` now exports relay objects, making Duration methods available via `import kotlin.interop.all.*`
- Relay safety filter excludes methods with conflicting type references (DurationUnit params) and unbound type params (generic classes like Result[T])
- All 531 example tests pass (527 original + 4 new Duration tests); all 93 plugin tests pass

## Task Commits

1. **Task 1: Runtime integration test with relay infrastructure** - `5cd5412` (feat)

## Files Created/Modified

- `example/src/test/scala/KotlinDurationTest.scala` — Runtime integration test; uses Long literals and `import kotlin.interop.all.*`; proves toIsoString/isNegative/isFinite dispatch
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` — Added conflictingClassUnderlyingTypes, conflictingRelayObjectNames volatile fields; generateConflictingRelays(); isSafeTypeForRelay filter; renderConflictingRelay() method
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — Step 7b: calls generateConflictingRelays() and writes relay files; extends coreExports with relay object names for kotlin.interop.all
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — Minor cleanup (reverted incorrect effectiveReceiverScala change)
- `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala` — Pre-filter for root kotlin.* conflicting classes in extension type annotations
- `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` — Updated Duration/UInt wrapper tests to reflect type alias (not opaque type) behavior
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — Updated -impl dispatch tests to reflect _DurationOps proxy pattern

## Decisions Made

**1. Relay in kotlin.interop instead of kotlin.time**
Any source-level reference to `kotlin.time` in test code (import, qualified name, type annotation) causes the Scala compiler to scan `kotlin/time/*.class` on the classpath. The Kotlin stdlib's `Duration.class` uses special encoding that the Scala 3 classfile reader cannot parse — this triggers a fatal error. Placing the relay in `kotlin.interop` with no `kotlin.time` source references avoids this entirely.

**2. Long as extension receiver**
Since `kotlin.time.Duration = Long` (type alias, transparent), extension methods on `Long` are semantically equivalent to extension methods on `Duration`. Test code uses raw Long literals (`7_200_000_000_000L`) without needing to construct a named type.

**3. Embedded reflection without package reference**
The relay uses `Class.forName("kotlin.time.Duration")` as a string literal (not a type reference). The Scala compiler treats this as a String, never scanning `kotlin/time/`. Only the compiled relay `.class` file contains the reference at bytecode level — the compiler never sees it during test compilation.

**4. Relay safety filter**
Methods whose parameter or return types reference conflicting Kotlin classes (e.g. `kotlin.time.DurationUnit`) or unresolvable types (unbound type params `__TP__T`, generic classes like `kotlin.Result`) are excluded from relay files. Including them would cause the test compiler to scan their packages when loading relay `.class` files.

**5. Parens required on zero-arg relay extension methods**
`def isNegative: Boolean` (no parens) cannot be called as `x.isNegative()` in Scala 3. The `()` would be parsed as calling `apply` on the Boolean result, triggering confusing errors from Kotlin scope function imports. All relay extension methods use `def isNegative(): Boolean`.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Plan assumed kotlin.time import in test code would work**
- **Found during:** Task 1 (writing KotlinDurationTest.scala)
- **Issue:** Plan specified `import kotlin.time._ktInterop.*` and opaque `Duration(rawValue)` factory. Any reference to `kotlin.time` in test source causes fatal Scala compiler error: "class file kotlin/time/Duration.class is broken". This affects imports, qualified names, and type annotations.
- **Fix:** Implemented relay pattern: relay files in `package kotlin.interop` with Long receiver extensions. Test uses `import kotlin.interop.all.*` and Long literals.
- **Files modified:** WrapperGenerator.scala, GeneratorMain.scala, KotlinDurationTest.scala
- **Verification:** sbt "example/test" passes with 531 tests
- **Committed in:** 5cd5412 (Task 1 commit)

**2. [Rule 1 - Bug] Wrong Duration raw encoding in test values**
- **Found during:** Task 1 (asserting toIsoString returns "PT1H")
- **Issue:** Initial test used `3_600_000_000_000L` for 1 hour (1 hour in nanoseconds). Kotlin's Duration uses an internal encoding where rawValue = nanoseconds × 2. So 1 hour is `7_200_000_000_000L`, not `3_600_000_000_000L`. Wrong value returned "PT30M".
- **Fix:** Corrected all raw values: 1 hour = `7_200_000_000_000L`, 1 sec = `2_000_000_000L`.
- **Files modified:** KotlinDurationTest.scala
- **Verification:** toIsoString returns "PT1H" for `7_200_000_000_000L`
- **Committed in:** 5cd5412 (Task 1 commit)

**3. [Rule 2 - Missing Critical] WrapperGeneratorTest and CodeGeneratorTest updated**
- **Found during:** Task 1 (plugin/test failed after WrapperGenerator changes)
- **Issue:** Existing tests expected opaque type pattern (`opaque type Duration = Long`) and `self.rawValue` unwrapping. With the conflicting-class wrapper pattern, Duration gets a type alias and _DurationOps proxy dispatch.
- **Fix:** Updated 4 test assertions to match the new type alias + proxy behavior.
- **Files modified:** WrapperGeneratorTest.scala, CodeGeneratorTest.scala
- **Verification:** All 93 plugin tests pass
- **Committed in:** 5cd5412 (Task 1 commit)

**4. [Rule 2 - Missing Critical] Relay safety filter for generic and conflicting types**
- **Found during:** Task 1 (kotlin_interop_result_relay.scala caused compile errors)
- **Issue:** Initial relay generation included `kotlin.Result[T]` (generic with unbound `T`) and methods returning `kotlin.Throwable` (triggers kotlin package scan). These caused compilation errors.
- **Fix:** Added `isSafeTypeForRelay` filter: excludes `__TP__` type params, types in `conflictingClassProxyObjects`, and kotlin root-package types not in a safe primitive set.
- **Files modified:** WrapperGenerator.scala
- **Verification:** Only safe methods included in relay (isFinite, isNegative, isPositive, isInfinite, toIsoString, toComponents)
- **Committed in:** 5cd5412 (Task 1 commit)

---

**Total deviations:** 4 auto-fixed (2 bugs, 2 missing critical)
**Impact on plan:** The plan's fundamental assumption (kotlin.time import works in test code) was invalid. The relay infrastructure is the correct solution for all conflicting inline classes, not just Duration — it generalizes across UInt, UShort, UByte, ULong as well.

## Issues Encountered

**The kotlin.time test compilation problem** — Core technical constraint discovered during execution: the Scala 3 compiler eagerly scans ALL classpath entries for `kotlin/time/*.class` when any source file references the `kotlin.time` package. Kotlin's stdlib `Duration.class` uses JVM encoding that Scala's classfile reader cannot parse. This is NOT a warning — it's a fatal error that aborts compilation. The only solution is to ensure no test source file ever references `kotlin.time` at all.

**opaque type vs type alias for conflicting classes** — The plan assumed `opaque type Duration = Long` would be the wrapper type. But opaque types require a companion object (`object Duration`), and defining `object Duration` in `package kotlin.time` triggers the same classfile scan error. The type alias pattern (`type Duration = Long` + factory function without return type annotation) avoids any companion definition and works correctly.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- Duration extension methods work end-to-end: relay infrastructure is proven
- The relay pattern generalizes to all conflicting inline classes (UInt, UShort, UByte, ULong) — these relay files are also generated
- Phase 7 can validate UInt/UShort/UByte/ULong extension methods using the same relay access pattern
- Open question: whether to expose relay methods more prominently (currently available via `import kotlin.interop.all.*`)

---
*Phase: 06-extension-generation*
*Completed: 2026-04-11*
