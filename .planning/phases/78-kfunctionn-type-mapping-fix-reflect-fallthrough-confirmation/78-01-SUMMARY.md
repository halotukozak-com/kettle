---
phase: 78-kfunctionn-type-mapping-fix-reflect-fallthrough-confirmation
plan: 01
subsystem: mapper
tags: [scala3, kotlin-reflect, kfunction, tasty, metadata-frontend]

# Dependency graph
requires:
  - phase: 77
    provides: both-path acceptance-test harness precedent (JvmStaticObjectMemberAcceptanceTest) and kotlin.FunctionN collapse precedent (isKotlinFunctionType)
provides:
  - "Scala3TypeMapping.isKotlinReflectFunctionType(): collapses kotlin.reflect.KFunctionN to the arity-less kotlin.reflect.KFunction<R>"
  - "MetadataTypeMapper.isKnownUnbackedBuiltin(): recognizes kotlin.reflect.KFunctionN as a no-.class-file builtin on the metadata path"
  - "KReflectTypeAcceptanceTest: permanent both-path (IR-plugin + metadata) acceptance proof for KFunctionN and the KPropertyN/KMutablePropertyN/KClass/KCallable fallthrough"
affects: [78-02, docs/USAGE.md, docs/FEATURE_PARITY.md]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Arity-collapsing when-branch: a regex recognizing kotlin.reflect.KFunctionN (mirrors kotlin.FunctionN's isKotlinFunctionType), keeping only the LAST mapped type argument"
    - "No-.class-file builtin recognized by name at the metadata front end BEFORE classpath resolution is attempted, exactly like kotlin.FunctionN -- the same bug shape now exists in two independent layers (IR mapper, metadata front end) whenever a function-shaped reflect type has no real classpath-backed class"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectTypeAcceptanceTest.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/ClassifierRefNormalizationTest.kt

key-decisions:
  - "Found a second, independent occurrence of the KFunctionN-has-no-.class-file bug in kettle-metadata-frontend's own classifier resolution (MetadataTypeMapper.isKnownUnbackedBuiltin) -- fixed it in-scope rather than deferring, since the plan's own metadata-path acceptance test required it to pass"
  - "KFunctionN's parameter-type-unrepresentable edge case (research Open Question 1) stays explicitly deferred -- unrepresentableReason is unchanged, so a KFunctionN whose own parameter type is unrepresentable is still refused even though only the return type R survives the collapse"
  - "No reflection-boundary substitution was needed: every property/mutable-property/class/callable runtime call in the fixture (get/set on KProperty0/KMutableProperty0/KProperty1/KMutableProperty1, KClass.getSimpleName/.isInstance, KCallable.getName) executed successfully on BOTH paths without kotlin-reflect.jar on the classpath -- the KotlinReflectionNotSupportedError boundary (deferred to 78-02's KClass.members/.call/.callBy surface) was not hit by this plan's fixture"

requirements-completed: []  # Plan 78-02 (closing plan) owns REQUIREMENTS.md bookkeeping for KREFLECT-01/02

# Metrics
duration: ~35min (this resumed segment; does not include the prior interrupted segment that produced the Task 1 commit)
completed: 2026-10-09
---

# Phase 78 Plan 01: KFunctionN Type Mapping Fix + Reflect Fallthrough Confirmation Summary

**Collapsed `kotlin.reflect.KFunctionN` to the arity-less, real `kotlin.reflect.KFunction<R>` in both the IR-plugin mapper and the metadata front end's classifier resolution, with a permanent both-path acceptance test proving KFunctionN plus the already-working KProperty/KMutableProperty/KClass/KCallable fallthrough.**

## Performance

- **Duration:** ~35 min for this resumed segment (Task 1's acceptance-test-file work was completed and committed in a prior, interrupted session)
- **Completed:** 2026-10-09
- **Tasks:** 2/2
- **Files modified:** 4 (2 production, 2 test)

## Accomplishments
- `kotlin.reflect.KFunction0/1/2`-typed members of a Kettle-derived class now resolve, compile under `-Werror`, and execute from a real Scala 3 consumer on BOTH the IR-plugin path and the consumer-metadata-frontend path
- Discovered and fixed a second, independent occurrence of the same "no real `.class` file for any arity" bug shape, in `kettle-metadata-frontend`'s own classifier resolution -- the metadata path's front end was reporting a spurious "unresolved classifier on the classpath" diagnostic for `kotlin/reflect/KFunctionN` before the mapper fix ever got a chance to run
- Permanent `KReflectTypeAcceptanceTest` (4 tests) proves both the KFunctionN fix and the already-working `KProperty0/1/2`, `KMutableProperty0/1/2`, `KClass`, `KCallable` fallthrough, on both generation paths, with zero Kettle warnings and zero runtime-backing skips
- All 4 acceptance tests green on the `default`, `testKt19`, and `testKt20` Kotlin legs -- no ledger exclusions needed

## Task Commits

Each task was committed atomically (Task 2 followed full RED/GREEN TDD, with one extra RED/GREEN pair for the discovered metadata-frontend deviation):

1. **Task 1: Write the both-path acceptance test file** - `db161ec1` (test) -- completed in a prior interrupted session, verified intact on resume
2. **Task 2a: RED -- failing mapper unit tests for KFunctionN collapse** - `29fb3a8e` (test)
3. **Task 2b: RED -- failing metadata-frontend test for the discovered classifier-resolution bug** - `7c781f94` (test) -- deviation, see below
4. **Task 2c: GREEN -- mapper + metadata-frontend fix** - `954b781e` (feat)

_Note: this task carries 2 RED commits + 1 GREEN commit because a genuine second bug was discovered mid-task; both production fixes landed together in the single GREEN commit since they are the same conceptual fix applied at two independent layers._

## Files Created/Modified
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectTypeAcceptanceTest.kt` - permanent both-path acceptance proof (4 tests: KFunctionN x2 paths, KProperty/KClass/KCallable fallthrough x2 paths)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - `isKotlinReflectFunctionType()` + one `when`-branch collapsing `kotlin.reflect.KFunctionN` to `kotlin.reflect.KFunction<R>`
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` - 5 unit tests (4 positive + 1 combined negative-control) for the collapse
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` - `KOTLIN_REFLECT_FUNCTION_TYPE_CLASSIFIER` regex added to `isKnownUnbackedBuiltin()` and the interface-kind fallback, mirroring the existing `kotlin/FunctionN` treatment
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/ClassifierRefNormalizationTest.kt` - 1 unit test proving `kotlin/reflect/KFunction1` produces zero diagnostics and resolves as an interface by name alone

## Decisions Made
- Fixed the discovered metadata-frontend classifier-resolution bug in-scope (Rule 1 -- bug, directly blocking this plan's own metadata-path acceptance test) rather than deferring it; it is the same conceptual fix as the plan's mapper change, just applied at the front-end layer that runs before the mapper on that path
- Left the KFunctionN-parameter-type-unrepresentable edge case (research Open Question 1) explicitly deferred, as directed by the plan -- `unrepresentableReason` is unchanged
- Did not need any reflection-boundary substitution in the fixture -- every property/callable runtime operation worked without `kotlin-reflect.jar` present

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Metadata front end reported a spurious "unresolved classifier" diagnostic for `kotlin.reflect.KFunctionN`, independent of the mapper fix**
- **Found during:** Task 2, first GREEN verification run of `KReflectTypeAcceptanceTest` on the metadata path
- **Issue:** After the `Scala3TypeMapping` fix alone, the IR-plugin-path acceptance tests passed, but the metadata-path KFunctionN test still failed: `MetadataDiagnostic(subject=kotlin/reflect/KFunction0, reason=unresolved classifier on the classpath, ...)` (and same for KFunction1/KFunction2). `MetadataTypeMapper.classifierRef` calls `index.resolve(...)` for any classifier not in its own `isKnownUnbackedBuiltin()` allowlist; `kotlin/Function0..22` was already allowlisted (no `.class` file exists for any arity) but `kotlin/reflect/KFunction0..22` was not, so the metadata front end tried (and failed) to resolve it from the real classpath BEFORE the mapper fix ever got a chance to run on that reference.
- **Fix:** Added `KOTLIN_REFLECT_FUNCTION_TYPE_CLASSIFIER = Regex("^kotlin/reflect/KFunction[0-9]+$")` to `MetadataTypeMapper.kt`, included it in `isKnownUnbackedBuiltin()` (skips the resolve attempt and the diagnostic) and in the `isInterface` fallback for an unresolved classifier (so `KClass.isInterface` is still correctly `true`), mirroring the existing `KOTLIN_FUNCTION_TYPE_CLASSIFIER` treatment exactly.
- **Files modified:** `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt`, `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/ClassifierRefNormalizationTest.kt`
- **Verification:** Added a RED-first unit test (`kotlin reflect KFunctionN classifiers never diagnose...`) confirmed failing before the fix, passing after; full `KReflectTypeAcceptanceTest` suite (4/4) green on default, testKt19, testKt20 legs after the fix
- **Committed in:** `7c781f94` (RED), `954b781e` (GREEN, together with the planned mapper fix)

---

**Total deviations:** 1 auto-fixed (Rule 1 - bug)
**Impact on plan:** Necessary to satisfy the plan's own metadata-path acceptance-test requirement; same conceptual fix as the planned mapper change, applied at a second layer the research didn't anticipate. No scope creep beyond what the plan's own success criteria required.

## Issues Encountered

**Exact RED failure text for the KFunctionN acceptance tests before the mapper fix** (Task 1, prior session): Scala compile failure under `dotty.tools.dotc.core.MissingType`-style resolution failure referencing `KFunction1`/`KFunction0`/`KFunction2` at completion time -- matches the predicted bug shape from research, confirming the premise before any fix was applied. (Captured by the prior interrupted agent; this agent independently re-confirmed the analogous mapper-unit-test RED state: `4 tests completed, 1 failed... FAILED` -- actually 4 failed exactly as predicted, negative controls passed, confirmed via `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.Scala3TypeMappingTest"`.)

**Fallthrough tests (KProperty/KMutableProperty/KClass/KCallable) passed first time** on both paths -- no real discrepancy there, confirming the already-working fallthrough exactly as the research predicted.

**The metadata-path KFunctionN discrepancy** (fixed as documented above) was the one genuine surprise this plan's execution surfaced beyond the research's prediction.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- KREFLECT-01 and KREFLECT-02 requirements are functionally proven (both-path acceptance test green on all 3 Kotlin legs) but intentionally left unchecked in `REQUIREMENTS.md` -- plan 78-02 owns ticking them off along with Phase 78's closing bookkeeping (ROADMAP.md, STATE.md)
- Plan 78-02 can proceed directly to its own scope (the rich `kotlin-reflect.jar`-present/-absent boundary test, KREFLECT-03) -- no blockers left by this plan
- The deferred KFunctionN-parameter-type-unrepresentable edge case remains open and undocumented in `docs/` -- worth a note in Phase 79's documentation work (KREFLECT-04/05) if it is ever user-visible

---
*Phase: 78-kfunctionn-type-mapping-fix-reflect-fallthrough-confirmation*
*Completed: 2026-10-09*

## Self-Check: PASSED

- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KReflectTypeAcceptanceTest.kt
- FOUND: .planning/phases/78-kfunctionn-type-mapping-fix-reflect-fallthrough-confirmation/78-01-SUMMARY.md
- FOUND commits: db161ec1, 29fb3a8e, 7c781f94, 954b781e
