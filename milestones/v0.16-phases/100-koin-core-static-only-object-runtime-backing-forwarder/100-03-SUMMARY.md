---
phase: 100-koin-core-static-only-object-runtime-backing-forwarder
plan: 03
subsystem: mapper
tags: [kotlin-to-scala3-mapping, value-class-bridge, static-dispatch, koin]

# Dependency graph
requires:
  - phase: 100-02
    provides: "the extractor-side widening that makes hasDispatchableTwin=false truthfully report a plain/companion object's own static-only member (not only a value-class member), via jvmOwnerIsStatic = !it.hasDispatchableTwin in mapObjectDef"
provides:
  - "KFunctionDecl.map's early VALUE_CLASS_MEMBER_BRIDGE refusal gate now correctly scoped to ownerIsValueClass, matching its two already-correct siblings"
  - "A plain/companion object's own static-only function with a default-valued parameter (e.g. KoinJavaComponent.get/.getOrNull/.inject/.injectOrNull) is no longer wrongly refused as a value-class-member-bridge gap"
affects: [100-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "ownerIsValueClass && !hasDispatchableTwin -- the uniform gating shape all three VALUE_CLASS_MEMBER_BRIDGE-adjacent refusal/marking sites in KFunctionDecl.map now share"

key-files:
  created: []
  modified:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmStaticObjectMemberMappingTest.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt

key-decisions:
  - "Added the ownerIsValueClass guard with the exact comment text specified in the plan's <interfaces> block, matching the two sibling checks at ~1873/~2075 verbatim in shape"
  - "New RED-first test mirrors the existing KPropertyDecl-side test fixture shape (KClassDecl(OBJECT) / KFileDecl / mapModule), reading objectDef!!.methods instead of .values, to close the exact coverage gap (function side, not property side) that let this bug go unnoticed"

patterns-established:
  - "Function-level static-only-object mapper tests now exist alongside the pre-existing property-level ones in JvmStaticObjectMemberMappingTest, closing the test-shape gap that let an ungated sibling check regress silently"

requirements-completed: []

# Metrics
duration: 3min
completed: 2026-10-23
---

# Phase 100 Plan 03: Scope the value-class-member-bridge refusal gate to ownerIsValueClass Summary

**One-line `ownerIsValueClass &&` guard added to `KFunctionDecl.map`'s early `VALUE_CLASS_MEMBER_BRIDGE` refusal, matching its two already-correct siblings, so a plain/companion object's own static-only default-valued-parameter member (e.g. `KoinJavaComponent.get`) falls through to the existing runtime-backing-forwarder mechanism instead of being wrongly refused as a value-class-member-bridge gap.**

## Performance

- **Duration:** ~3 min (07:12:01 pre-plan HEAD to 07:15:00 fix commit)
- **Tasks:** 3 (RED test, GREEN fix, module-wide regression sweep)
- **Files modified:** 2

## Accomplishments
- Added a RED-first mapper-level test proving the bug: a plain object's static-only function with a default-valued parameter was wrongly refused with a factually-wrong "is a static-only @JvmInline value class member" diagnostic.
- Landed the one-line fix: `KFunctionDecl.map`'s early `VALUE_CLASS_MEMBER_BRIDGE` gate now reads `if (ownerIsValueClass && !hasDispatchableTwin)`, matching its two already-correct siblings.
- Confirmed the whole `kettle-mapper` module (405 tests, 0 failures, 0 errors) stays green, and that `ValueClassMappingTest`'s shape-1 residual-refusal control (and its full 47-test suite) is unregressed.
- Confirmed zero diff anywhere under `kettle-tasty-emitter/src/main` or `kettle-metadata-frontend/src/main`, and that the entire plan's production-code footprint is exactly this one line in `KotlinToScala3Mapper.kt`.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED -- add the failing mapper-level test proving the bug** - `1709b9da` (test)
2. **Task 2: GREEN -- scope the refusal gate to ownerIsValueClass** - `1c8e2c04` (fix)
3. **Task 3: Module-wide regression sweep and zero-diff guard** - verification-only, no code change, no commit (nothing to stage; sweep results captured below)

**Plan metadata:** (this commit, docs: complete plan)

_Note: Task 3 is a pure verification task per the plan -- it produces no file diff, so there is no separate commit for it._

## Files Created/Modified
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmStaticObjectMemberMappingTest.kt` - added the new RED-first function-side test and updated the class KDoc to mention function-side coverage alongside the pre-existing property-side coverage
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - added the `ownerIsValueClass &&` guard (and matching comment) to the early `VALUE_CLASS_MEMBER_BRIDGE` refusal in `KFunctionDecl.map`

## Exact diff region touched (`KotlinToScala3Mapper.kt`)

```diff
@@ -1588,8 +1588,12 @@ class KotlinToScala3Mapper {
             }

             // A value class's own static-only member ships behind a patched instance bridge; only the
-            // shapes that bridge does not cover stay refused.
-            if (!hasDispatchableTwin) {
+            // shapes that bridge does not cover stay refused. Gated on ownerIsValueClass (matching this
+            // check's two siblings below) because hasDispatchableTwin=false also means "a plain/companion
+            // object's own static-only member" since the extractor-side fix widened that fact -- that
+            // shape is bridged entirely differently (jvmOwnerIsStatic, no value-class erasure involved) and
+            // must never hit this value-class-specific refusal.
+            if (ownerIsValueClass && !hasDispatchableTwin) {
                 valueClassMemberBridgeGap("is a static-only @JvmInline value class member")?.let { reason ->
                     refuseAndAbort(UnsupportedConstruct.VALUE_CLASS_MEMBER_BRIDGE, "function", fullName, reason)
                 }
```

## RED-to-GREEN transition for the new test

**RED (Task 1, before the fix, commit `1709b9da`)** -- `./gradlew :kettle-mapper:test --tests "*JvmStaticObjectMemberMappingTest*" --rerun`:
```
JvmStaticObjectMemberMappingTest > a plain object's static-only function with a default-valued
parameter maps to static-dispatch methods, not a value-class-member refusal() FAILED

org.opentest4j.AssertionFailedError: unexpected diagnostics: [function kettle.jvmstatic.Registry.get:
is a static-only @JvmInline value class member with a default-valued parameter; kotlinc's
<name>-<suffix>$default overload is not bridged [@JvmInline value class member with no
instance-dispatchable form; tracked as VALCLASS-07]] ==> expected: <true> but was: <false>

4 tests completed, 1 failed
```
The other 3 pre-existing tests in the file stayed GREEN throughout, as required.

**GREEN (Task 2, after the fix, commit `1c8e2c04`)** -- same test command:
```
BUILD SUCCESSFUL
```
All 4 tests in `JvmStaticObjectMemberMappingTest` passed (0 failures, 0 errors).

## `ValueClassMappingTest` shape-1 control -- confirmed green throughout

`./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*" --rerun` after the fix:
```
testsuite name="dev.kettle.mapper.ValueClassMappingTest" tests="47" skipped="0" failures="0" errors="0"
```
including `shape-1 residual value-class member shapes stay refused, per-member, with a shape-specific
reason -- a sibling bridgeable member still ships marked` (the `scaled` function, `ownerIsValueClass =
true`, `hasDispatchableTwin = false`) -- unregressed, identical refusal behavior before and after the fix.

## Task 3: module-wide regression sweep and zero-diff guard

`./gradlew :kettle-mapper:test --rerun`:
```
BUILD SUCCESSFUL in 5s
```
Aggregated across every `TEST-*.xml` in `kettle-mapper/build/test-results/test/`: **405 tests, 0
failures, 0 errors.**

Zero-diff guard, `kettle-tasty-emitter/src/main` and `kettle-metadata-frontend/src/main` against
pre-plan HEAD (`c0f5bef9`):
```
$ git diff --stat c0f5bef9..HEAD -- 'kettle-tasty-emitter/src/main/*' 'kettle-metadata-frontend/src/main/*'
(no output)
```

Whole-repo `src/main` diff-stat against pre-plan HEAD, confirming the fix's footprint is exactly one
file:
```
$ git diff --stat c0f5bef9..HEAD -- '*/src/main/*'
 .../src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt | 8 ++++++--
 1 file changed, 6 insertions(+), 2 deletions(-)
```

Exact-shape grep confirming no accidental duplication of the new guard:
```
$ grep -cF "if (ownerIsValueClass && !hasDispatchableTwin) {" kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
1
```

## Decisions Made
- Followed the plan's `<interfaces>` block verbatim for both the new test shape and the exact production-code diff -- no deviation needed.
- Task 3 required no commit of its own since it is pure verification with zero file diff; this is noted explicitly rather than fabricating a commit.

## Deviations from Plan

None - plan executed exactly as written. No Rule 1/2/3 auto-fixes were needed; no architectural questions arose; no auth gates were encountered.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- DI-01's fix is now fully closed at the mapper level: both the property-side (100-02) and function-side (this plan) halves of the gap are fixed, and `KoinJavaComponent.get`/`.getOrNull`/`.inject`/`.injectOrNull` now reach the existing default-overload-synthesis + runtime-backing-forwarder mechanism instead of being wrongly refused.
- Flipping `KoinCoreRealLibraryConsumerProofTest.kt`'s assertion to reflect this fix is explicitly 100-04's job, not touched here (per this plan's scope guard).

---
*Phase: 100-koin-core-static-only-object-runtime-backing-forwarder*
*Completed: 2026-10-23*

## Self-Check: PASSED
- FOUND: kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmStaticObjectMemberMappingTest.kt
- FOUND: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
- FOUND: .planning/phases/100-koin-core-static-only-object-runtime-backing-forwarder/100-03-SUMMARY.md
- FOUND: commit 1709b9da
- FOUND: commit 1c8e2c04
