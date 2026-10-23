---
phase: 100-koin-core-static-only-object-runtime-backing-forwarder
plan: 02
subsystem: metadata-extraction
tags: [kotlin-metadata, jvm-static, extraction, mapper, asm, regression-fix]

# Dependency graph
requires:
  - phase: 100-01
    provides: "staticOnlyObjectFixture + StaticOnlyObjectExtractionTest.kt with 2 measured RED assertions and 1 companion stability control"
provides:
  - "MetadataClassExtractor's function-side hasDispatchableTwin gate widened to fire for KDeclKind.OBJECT, not just kmClass.isValue"
  - "KotlinToScala3Mapper's mapObjectDef reading the real per-declaration hasDispatchableTwin fact (jvmOwnerIsStatic = !it.hasDispatchableTwin) instead of hardcoding false"
  - "measured handoff: fixing the extraction/mapping gate exposes a NEW, distinct compile-time gap in KoinJavaComponent's real consumer proof, now RED by exact name and message, for 100-03"
affects: [100-03, 100-04]

# Tech tracking
tech-stack:
  added: []
  patterns: ["reuse the existing hasRealDispatchableTwin ASM helper unchanged across both the value-class and object/companion shapes, gated only by kind"]

key-files:
  modified:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt

key-decisions:
  - "Did not touch KoinCoreRealLibraryConsumerProofTest.kt even after confirming its 2 gap-pinning assertions flipped RED -- per this plan's explicit scope guard, that flip (and the newly-exposed compile-time gap underneath it) is 100-03's job"

patterns-established: []

requirements-completed: []

# Metrics
duration: ~7min
completed: 2026-10-23
---

# Phase 100 Plan 02: Static-Only-Object Runtime-Backing Fix (GREEN) Summary

**Widened `MetadataClassExtractor`'s function-side `hasDispatchableTwin` gate from `kmClass.isValue`-only to also fire for `KDeclKind.OBJECT`, and made `KotlinToScala3Mapper`'s `mapObjectDef` read that fact (`jvmOwnerIsStatic = !it.hasDispatchableTwin`) instead of hardcoding `false` -- flipping 100-01's 2 RED tests GREEN with a zero-diff downstream `kettle-tasty-emitter`, while exposing a new, previously-unmeasured compile-time gap in the real `koin-core` consumer proof that is now the explicit handoff to 100-03.**

## Performance

- **Duration:** ~7 min
- **Started:** 2026-10-23T04:47:00Z (approx, immediately following 100-01's completion commit `c20e7461`)
- **Completed:** 2026-10-23T04:54:00Z (approx)
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments

- Widened `MetadataClassExtractor.kt`'s function-side `hasDispatchableTwin` condition from `if (kmClass.isValue)` to `if (kmClass.isValue || kind == KDeclKind.OBJECT)`, reusing the already-general `hasRealDispatchableTwin` ASM helper unchanged.
- Changed `KotlinToScala3Mapper.kt`'s `mapObjectDef` `methods` block from `jvmOwnerIsStatic = false` (hardcoded) to `jvmOwnerIsStatic = !it.hasDispatchableTwin` (real per-declaration fact), mirroring the sibling `values` block's existing `jvmOwnerIsStatic = it.jvmGetterIsStatic` pattern.
- Confirmed, by fresh JUnit XML, that 100-01's 2 RED tests in `StaticOnlyObjectExtractionTest` are now GREEN and its companion stability control stayed GREEN (`tests="3" skipped="0" failures="0" errors="0"`).
- Confirmed the whole `kettle-metadata-frontend` module (23 test classes) and the whole `kettle-mapper` module are unregressed, with zero non-zero failure/error counts anywhere.
- Confirmed zero diff anywhere under `kettle-tasty-emitter/src/main`, and confirmed its own `*RuntimeBackingSpec*` test classes stay green (29 tests, all PASSED) with zero emitter-side change.
- Measured the exact handoff to 100-03: running `KoinCoreRealLibraryConsumerProofTest` fresh now shows 2 of its 5 tests RED (previously the 2 "gap-pinning" tests this plan's own scope guard named), and the new failure shape is NOT the originally-documented `NoSuchMethodError` -- it is a compile-time `[E008] Not Found Error: value get is not a member of object org.koin.java.KoinJavaComponent`, a genuinely new, distinct gap this plan did not fix and does not attempt to fix.

## Task Commits

Each task was committed atomically:

1. **Task 1: Implement the fix -- widen the extractor gate, read the fact in the mapper** - `6d6986a5` (fix)
2. **Task 2: Module-wide regression sweep and zero-diff guard on kettle-tasty-emitter** - verification-only, no file changes, no separate commit (confirmed no untracked/modified files resulted from the sweep)

**Plan metadata:** (this commit, created after this SUMMARY)

## Files Created/Modified

- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` - widened the function-side `hasDispatchableTwin` gate's condition and comment (lines ~316-328)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - changed `mapObjectDef`'s `methods` block to read the real `hasDispatchableTwin` fact instead of a hardcoded `false`, and updated its comment (lines ~1327-1336)

## Exact diff region touched

**`MetadataClassExtractor.kt`:**
```diff
                     }.map { decl ->
-                        // Only a value class's own member can compile static-only -- every other function
-                        // keeps the default `true` unconditionally, matching IrModuleExtractor.
-                        if (kmClass.isValue) {
+                        // A value class's own member, or a plain/companion object's own member, can compile
+                        // static-only -- every other function (a top-level/extension function, an ordinary
+                        // class member) keeps the default `true` unconditionally, matching IrModuleExtractor.
+                        // A companion's own @JvmStatic member always keeps a real instance twin on the
+                        // companion's own class file (measured: an @JvmStatic override is rejected by
+                        // kotlinc entirely, and an ordinary @JvmStatic companion member still compiles a
+                        // real, non-static instance method on Companion's own class) -- hasRealDispatchableTwin
+                        // returns true for it by construction, mirroring hasStaticOnlyGetter's identical
+                        // reasoning for the sibling property case below.
+                        if (kmClass.isValue || kind == KDeclKind.OBJECT) {
                             decl.copy(hasDispatchableTwin = classFile.hasRealDispatchableTwin(decl.name))
                         } else {
                             decl
                         }
                     },
```

**`KotlinToScala3Mapper.kt`:**
```diff
-            // A plain Kotlin object's own methods are JVM INSTANCE methods on the object's own class, reached
-            // through its INSTANCE field (measured fact) -- ModuleFacadeRuntimeBacking's forwarder must
-            // therefore GETSTATIC INSTANCE; INVOKEVIRTUAL, never INVOKESTATIC. A `@JvmStatic val` property
-            // getter is the one exception (bare static getter, no instance twin), so its value threads
-            // through the real `jvmGetterIsStatic` fact instead of the unconditional `false` below.
+            // A plain Kotlin object's own methods are usually JVM INSTANCE methods on the object's own
+            // class, reached through its INSTANCE field -- ModuleFacadeRuntimeBacking's forwarder must then
+            // GETSTATIC INSTANCE; INVOKEVIRTUAL, never INVOKESTATIC. A `@JvmStatic` member (function or
+            // property getter) is the real exception: it compiles with zero instance-dispatchable twin, so
+            // its forwarder must INVOKESTATIC with no receiver at all. Both cases thread through the real,
+            // per-declaration fact (`hasDispatchableTwin`/`jvmGetterIsStatic`) instead of a hardcoded value.
            val methods = decl.functions
                .asSequence()
                .filter { it.visibility == KVisibility.PUBLIC }
-                .flatMap { it.map(decl.fullName, jvmOwnerIsStatic = false) }
+                .flatMap { it.map(decl.fullName, jvmOwnerIsStatic = !it.hasDispatchableTwin) }
                .toList()
                .let { resolveOperatorAliasCollisions(it, decl.fullName) }
                .let { resolveDefaultOverloadCollisions(it, decl.fullName) }
            val values = decl.properties
                .asSequence()
                .filter { it.visibility == KVisibility.PUBLIC }
                .mapNotNull { it.map(decl.fullName, jvmOwnerIsStatic = it.jvmGetterIsStatic) }
                .toList()
```

(`values` block below `methods` was NOT touched, per the plan's scope guard.)

## RED-to-GREEN table (100-01's StaticOnlyObjectExtractionTest)

| Test | Pre-fix (100-01, measured) | Post-fix (this plan, measured) |
| --- | --- | --- |
| `StaticOnlyObject's greet and answer both extract with hasDispatchableTwin false -- generality()` | FAILED (both `hasDispatchableTwin` measured `true`, expected `false`) | PASSED |
| `MixedStaticAndInstanceObject's staticOnly is false while ordinary stays true on the SAME object -- per-member granularity()` | FAILED (`staticOnly.hasDispatchableTwin` measured `true`, expected `false`; `ordinary` already correctly `true`) | PASSED |
| `a companion's own JvmStatic fun member stays hasDispatchableTwin true -- stability control()` | PASSED (already correct pre-fix) | PASSED (unregressed) |

Measured via `./gradlew :kettle-metadata-frontend:test --tests "*StaticOnlyObjectExtractionTest*" --rerun`, confirmed against the fresh JUnit XML:
`<testsuite name="dev.kettle.metadata.StaticOnlyObjectExtractionTest" tests="3" skipped="0" failures="0" errors="0" ...>`.

## Module-wide regression sweep (Task 2)

- `./gradlew :kettle-metadata-frontend:test --rerun` -> `BUILD SUCCESSFUL in 7s`. Checked every one of the 23 `TEST-*.xml` files in `kettle-metadata-frontend/build/test-results/test/`: every one reports `failures="0" errors="0"`.
- `./gradlew :kettle-mapper:test --rerun` -> `BUILD SUCCESSFUL in 14s`. Checked every `TEST-*.xml` in `kettle-mapper/build/test-results/test/`: zero non-`failures="0" errors="0"` lines found.
- `./gradlew :kettle-tasty-emitter:test --tests "*ModuleFacadeRuntimeBacking*" --tests "*RuntimeBackingSpec*" --rerun` -> `BUILD SUCCESSFUL in 7s`. 29 tests matched (`DirectBoxBridgeRuntimeBackingSpecTest`, `OperatorAliasRuntimeBackingSpecTest`, `ValueClassRuntimeBackingSpecTest`, `VarargOverloadDisambiguationTest`), every one PASSED.

## Zero-diff guard confirmation

```
$ git diff --stat c20e7461..HEAD -- 'kettle-tasty-emitter/src/main/*'
(empty -- zero diff)

$ git diff --stat c20e7461..HEAD -- '*/src/main/*'
 .../main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt   | 13 +++++++------
 .../kotlin/dev/kettle/metadata/MetadataClassExtractor.kt    | 13 ++++++++++---
 2 files changed, 17 insertions(+), 9 deletions(-)
```

Exactly the two named files changed under `*/src/main/*`, and `kettle-tasty-emitter/src/main` has a genuine zero diff -- confirming the fix's mechanism stayed exactly where the plan scoped it, and the downstream emitter needed no change.

## Handoff to 100-03: KoinCoreRealLibraryConsumerProofTest.kt measured RED state

Per this plan's explicit scope guard, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KoinCoreRealLibraryConsumerProofTest.kt` was **not edited**. It WAS run fresh (`./gradlew :kettle-testkit:test --tests "*KoinCoreRealLibraryConsumerProofTest*" --rerun`) to measure, not fix, the consequence of this plan's change, since the plan itself predicted its 2 gap-pinning assertions might flip RED.

**Measured result: 5 tests completed, 2 failed** (previously, per 100-01/100-RESEARCH.md, these 2 were expected to be the file's dedicated "gap-pinning" assertions):

1. **`the real jar derives, its non-reified startup surface is unskipped, and all seven reified registrations and retrievals are refused by exact name`** -- now FAILED at the assertion `assertTrue(koinJavaComponentSkips > 0, ...)` (line 163). Measured `d.skipped` no longer contains ANY entry mentioning `KoinJavaComponent` (the only entries present now are three unrelated `KoinScopeComponentKt.createScope$default` skips) -- i.e. `koinJavaComponentSkips == 0`. This is the expected direction: the fix means `KoinJavaComponent`'s members are no longer flagged in the skip channel.

2. **`UNEXPECTED GAP -- KoinJavaComponent's object members are compiled static-only, so a real retrieval call throws NoSuchMethodError`** -- now FAILED, but **not** in the way the test's own name/body anticipates. The test's first assertion (`assertTrue(result.success, "expected -Werror compile to succeed...")`, line 191) now fails outright, because the Scala consumer probe **fails to compile**:
   ```
   -- [E008] Not Found Error: .../KoinJavaComponentGapProbe.scala:5:38
   5 |  def run: String = KoinJavaComponent.get(classOf[Greeter]).toString
     |                    ^^^^^^^^^^^^^^^^^^^^^
     |       value get is not a member of object org.koin.java.KoinJavaComponent
   1 error found
   ```
   This is a **genuinely new, distinct gap** from the one the test originally pinned (a runtime `NoSuchMethodError` after a successful compile). After this plan's fix, `KoinJavaComponent.get` is no longer even flagged as skipped (per finding 1 above) AND is no longer visible as a derived Scala member at all -- the test's remaining body (which asserts an `InvocationTargetException` wrapping a `NoSuchMethodError` naming `KoinJavaComponent$.get`) never executes, because the compile step itself fails first.

**This is the exact handoff artifact for 100-03:** the fix in this plan correctly stops `KoinJavaComponent` from being wrongly treated as instance-dispatchable (closing DI-01's generality gap, confirmed by the 3 GREEN `StaticOnlyObjectExtractionTest` assertions and the unregressed module sweeps), but it surfaces that the real `koin-core` consumer path has a SEPARATE, previously-unmeasured problem: once `jvmOwnerIsStatic` correctly flips to `true` for `KoinJavaComponent`'s members, something upstream of `kettle-tasty-emitter` (confirmed zero-diff) -- most likely in how the Scala3 TASTY signature itself is emitted for a static-only object member, not in the runtime-backing forwarder -- no longer exposes `get` as a callable Scala member at all. 100-03 must re-measure this exact failure (the `[E008] Not Found Error` text above) against the current HEAD before deciding whether to fix the new gap, split it into its own follow-up, or revise `KoinCoreRealLibraryConsumerProofTest.kt`'s own two assertions to match the new, closer-to-correct (but not yet complete) state.

## Decisions Made

- Did not touch `KoinCoreRealLibraryConsumerProofTest.kt`'s assertions even after confirming they flip RED, and did not attempt to fix the newly-exposed compile-time gap underneath them -- both are explicitly out of this plan's scope per its own scope guard ("kettle-testkit/** -- KoinCoreRealLibraryConsumerProofTest.kt's flip is 100-03's job, not this plan's"). Measured and documented instead, as the plan's own framing anticipated ("this plan may cause its 2 gap-pinning assertions to go RED; if so, document the exact handoff, don't fix it here").
- Task 2 produced no file changes (verification-only), so no separate commit was made for it; its evidence is captured in full above instead.

## Deviations from Plan

None - plan executed exactly as written. Both file edits matched the plan's `<interfaces>` block byte-for-byte; the measured outcomes (RED-to-GREEN flip, unregressed modules, zero-diff `kettle-tasty-emitter/src/main`) matched the plan's `must_haves.truths` exactly. The one piece of new information -- the exact shape of `KoinCoreRealLibraryConsumerProofTest.kt`'s post-fix failure being a compile-time `[E008] Not Found Error` rather than the originally-pinned runtime `NoSuchMethodError` -- is not a deviation from this plan's own scope (the plan explicitly anticipated the RED flip and asked only for documentation, not a fix), but is flagged here with full fidelity as the real measured handoff for 100-03.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- 100-03 can proceed directly from the measured handoff section above: `KoinCoreRealLibraryConsumerProofTest.kt`'s 2 assertions are RED with the exact error text captured, ready to be re-measured and either fixed, split into a new gap, or re-pinned.
- No further `*/src/main/*` change is needed from this plan; `kettle-metadata-frontend`, `kettle-mapper`, and `kettle-tasty-emitter` are all confirmed unregressed at this commit.

---
*Phase: 100-koin-core-static-only-object-runtime-backing-forwarder*
*Completed: 2026-10-23*

## Self-Check: PASSED

- FOUND commit: `6d6986a5`
- FOUND: `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt`
- FOUND: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- FOUND: `.planning/phases/100-koin-core-static-only-object-runtime-backing-forwarder/100-02-SUMMARY.md`
