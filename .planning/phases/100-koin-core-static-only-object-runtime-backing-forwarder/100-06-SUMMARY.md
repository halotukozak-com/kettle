---
phase: 100-koin-core-static-only-object-runtime-backing-forwarder
plan: 06
subsystem: kettle-metadata-frontend
tags: [extractor-fix, jvmMethodName, cross-library-regression, version-skew]

# Dependency graph
requires:
  - phase: 100-05
    provides: "The gate-evidence record naming the exact 21-test cross-library regression and its root cause hypothesis"
provides:
  - "MetadataClassExtractor.kt's functions-side hasDispatchableTwin computation checks BOTH the declared name and the real compiled jvmMethodName, resolving the cross-library regression without introducing a second one"
affects: [100-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "hasRealDispatchableTwin(decl.name) || (decl.jvmMethodName != null && hasRealDispatchableTwin(decl.jvmMethodName)) -- checking both names instead of either alone, since jvmMethodName means two structurally different things depending on the owner: a genuine author @JvmName rename (companion factory/operator functions) vs. kotlinc's own static \"-impl\" companion name for a value class's Any-override (equals/hashCode/toString)"

key-files:
  created: []
  modified:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-metadata-frontend/src/staticOnlyObjectFixture/kotlin/kettle/staticonly/StaticOnlyObjects.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/StaticOnlyObjectExtractionTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/ValueClassMetadataExtractionTest.kt

key-decisions:
  - "Followed the plan's own RED-first shape for Task 1/2 (companion @JvmName-divergence fixture + test), but the first-landed fix (checking jvmMethodName alone) introduced a SECOND, orthogonal regression that only surfaced during Task 3's full-gate sweep: a value class's own equals/hashCode/toString have jvmMethodName pointing at their own unrelated static \"-impl\" companion function, not a genuine author rename, so checking jvmMethodName alone (without also checking the bare declared name) wrongly reported hasDispatchableTwin=false for them, breaking VersionSkewConsumerProofTest's Meters fixture (its value-class member bridges had nothing left to resolve -- \"has no representable value-class member bridges\")."
  - "Corrected to check BOTH names (decl.name first, then jvmMethodName as a fallback) rather than switching between them -- this covers both shapes (companion @JvmName rename only resolves under jvmMethodName; value-class Any-override only resolves under decl.name) without needing to tell them apart structurally."
  - "Diagnosed the second regression with a throwaway diagnostic JUnit test (direct MetadataClassExtractor calls against the real skewFixtureKt19Jar/skewFixtureKt24Jar) rather than guessing -- printed hasDispatchableTwin/jvmMethodName for Meters' functions, confirmed equals/hashCode/toString's jvmMethodName is always \"equals-impl\"/\"hashCode-impl\"/\"toString-impl\" (a static method), never a genuine divergence. Deleted before committing the real fix."
  - "Added the regression test to the EXISTING ValueClassMetadataExtractionTest.kt (reusing its already-wired real kotlin.time.Duration fixture from the real pinned kotlin-stdlib) instead of building a new synthetic fixture -- Duration already has its own equals/hashCode/toString, so zero new Gradle wiring was needed."

requirements-completed: []

# Metrics
duration: ~55min (across a session-limit interruption; see Deviations)
completed: 2026-10-23
---

# Phase 100 Plan 06: Fix the jvmMethodName cross-library regression Summary

**Fixed `MetadataClassExtractor.kt`'s functions-side `hasDispatchableTwin` computation to check BOTH the
bare declared name and the real compiled `jvmMethodName` (not either alone), resolving 100-05's own
21-test cross-library regression (Arrow/http4k/CompanionFixture/JsonCompletion) while also catching and
fixing a second regression the first fix attempt introduced (VersionSkewConsumerProofTest's Meters
fixture) before it was ever committed as the final state.**

## Performance

- **Duration:** ~55 min total, across a session-limit interruption (Task 1 completed by the dispatched
  executor agent before it was terminated by a session rate limit; the orchestrator completed Tasks 1-3
  itself, including diagnosing and fixing a second regression the plan's own `<interfaces>` block did not
  anticipate -- see Deviations below)
- **Completed:** 2026-10-23
- **Tasks:** 3 completed (plus one unplanned diagnostic/correction cycle)
- **Files modified:** 4

## Accomplishments

- **Task 1 (RED):** Added `JvmNameDivergentCompanionHost` to the `staticOnlyObjectFixture` source set (a
  companion function with `@JvmName("realCompiledName")`) and a new test in
  `StaticOnlyObjectExtractionTest.kt`. Confirmed RED: `hasDispatchableTwin == false` where `true` was
  expected (the extractor's bare-name lookup found no method literally named `apiName`).
- **Task 2 (GREEN, first attempt):** Changed the lookup to `classFile.hasRealDispatchableTwin(decl.jvmMethodName ?: decl.name)`.
  This turned Task 1's test GREEN and fixed all 21 of 100-05's regressed tests (`ArrowConsumerProofTest` 22/22,
  `CompanionFixtureTest` 6/6, `Http4kConsumerProofTest` 14/14, `JsonCompletionConsumerProofTest` 4/4, all
  0 failures).
- **Task 3 (full regression sweep) -- found a SECOND regression:** Re-running `VersionSkewConsumerProofTest`
  (not named in 100-GATE-EVIDENCE.md's own 21-test list, so not covered by the Task 2 verification alone)
  revealed 5 NEW failures: `kettle/skew/Meters has no representable value-class member bridges; skipped`.
  Diagnosed via a throwaway diagnostic test calling `MetadataClassExtractor` directly against the real
  `skewFixtureKt19Jar`/`skewFixtureKt24Jar`: `Meters`' own `equals`/`hashCode`/`toString` functions have
  `jvmMethodName = "equals-impl"`/`"hashCode-impl"`/`"toString-impl"` -- kotlinc's own STATIC companion
  function for the value class's Any-overrides, not a genuine author `@JvmName` rename. Checking
  `jvmMethodName` ALONE (ignoring `decl.name`) wrongly reported `hasDispatchableTwin = false` for these,
  since `equals-impl` etc. are themselves static (fail the `hasRealDispatchableTwin` non-static check),
  even though the real INSTANCE `equals(Object)` genuinely exists under the bare declared name.
- **Correction:** Changed the lookup a second time, to check BOTH names:
  `classFile.hasRealDispatchableTwin(decl.name) || (decl.jvmMethodName != null && classFile.hasRealDispatchableTwin(decl.jvmMethodName))`.
  Added a permanent regression test to `ValueClassMetadataExtractionTest.kt` (reusing its real
  `kotlin.time.Duration` fixture already wired there) proving `equals` keeps `hasDispatchableTwin == true`
  despite `jvmMethodName == "equals-impl"`.
- **Confirmed, fresh cache-cleared run:** `ArrowConsumerProofTest` (22), `CompanionFixtureTest` (6),
  `Http4kConsumerProofTest` (14), `JsonCompletionConsumerProofTest` (4), `KoinCoreRealLibraryConsumerProofTest`
  (5), `VersionSkewConsumerProofTest` (6) -- all green, 0 failures.
- **Full fresh, cache-cleared 7-module gate: `PHASE100-GATE: PASS`.** 2490 tests total (144 + 141 + 405 +
  746 + 44 + 661 + 349), 0 failures, 0 errors, 1 skip (the standing, unrelated `ContextReuseCanaryTest`
  skip already named in prior phases' gate evidence).

## Before/After

**Before (100-05's HEAD, `ce1e75d3`):**
```kotlin
decl.copy(hasDispatchableTwin = classFile.hasRealDispatchableTwin(decl.name))
```

**First fix attempt (committed as `3d390bd2`, then corrected):**
```kotlin
decl.copy(hasDispatchableTwin = classFile.hasRealDispatchableTwin(decl.jvmMethodName ?: decl.name))
```

**Final, committed fix (`0390ef54`):**
```kotlin
val realName = decl.jvmMethodName
decl.copy(
    hasDispatchableTwin = classFile.hasRealDispatchableTwin(decl.name) ||
        (realName != null && classFile.hasRealDispatchableTwin(realName)),
)
```

## Task Commits

1. **Task 1: RED -- add the failing extraction-level test** -- `6ce345f2` (test), completed by the
   dispatched executor agent before it was terminated by a session rate limit.
2. **Task 2: GREEN -- read jvmMethodName (first attempt)** -- `3d390bd2` (fix), landed by the orchestrator
   after the executor's termination (see Deviations).
3. **Correction: check both names** -- `0390ef54` (fix + new regression test), landed by the orchestrator
   after diagnosing the second regression Task 3 surfaced.

**Plan metadata:** (this SUMMARY's own commit, immediately following)

## Deviations from Plan

**Process deviation (not a plan-content deviation): the dispatched executor agent was terminated mid-task
by a genuine session rate limit (HTTP 429)**, having completed Task 1 (RED test, confirmed failing, but
not yet committed). Per `subagent-session-limit-recovery`, the orchestrator inspected disk state before
re-dispatching or writing anything: `git status --short`/`git diff --stat` showed Task 1's fixture+test
edits staged but uncommitted, complete and correct. The orchestrator re-ran the test (confirmed RED,
matching the executor's own report), committed Task 1, then completed Tasks 2 and 3 itself.

**Content deviation (a genuine finding, not an authoring error): the plan's own `<interfaces>` block
specified a fix (`decl.jvmMethodName ?: decl.name`) that was correct for the companion-@JvmName-divergence
shape the plan targeted, but incomplete** -- it did not anticipate that `jvmMethodName` means something
different for a value class's own Any-override functions (kotlinc's internal static "-impl" companion
name, not an author rename), which the plan's own scope guard explicitly excluded from scrutiny ("the
PROPERTY-side hasDispatchableTwin/jvmGetterName computation... already correct... read for pattern only" --
this was about properties, not the functions-side Any-override shape). Task 3's own full-gate sweep (which
the plan correctly mandated, precisely so a sweep like this could catch exactly this kind of surprise)
caught it before any bookkeeping was touched. The orchestrator diagnosed the root cause with a throwaway
diagnostic test (deleted before the final commit, never part of the tracked repo) rather than guessing, and
corrected the fix to check both names -- a strictly more permissive, provably-correct-for-all-three-shapes
change, re-verified against the full 7-module gate before considering the plan complete.

## Issues Encountered

The two issues above (session-limit interruption, second regression) are documented in full in the
Deviations section. Both were resolved within this plan's own scope -- no new plan was needed.

## User Setup Required

None.

## Next Phase Readiness

- A fresh, cache-cleared full 7-module gate is green: 2490 tests, 0 failures, 0 errors, 1 standing skip.
- `git diff --stat 224618eb..0390ef54 -- '*/src/main/*'` touches exactly `MetadataClassExtractor.kt`.
- 100-07 (the closing retry) can now proceed: re-confirm the gate fresh at closing time, record the
  `IrModuleExtractor.kt:429` Scope Decision, disclose in `docs/FEATURE_PARITY.md` (preserving the
  seven-reified-refusals bullet byte-for-byte), finalize `100-VALIDATION.md`, tick `DI-01` after the
  precondition check.
- No blockers.

---
*Phase: 100-koin-core-static-only-object-runtime-backing-forwarder*
*Completed: 2026-10-23*

## Self-Check: PASSED

- FOUND: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
- FOUND: kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/ValueClassMetadataExtractionTest.kt
- FOUND commit 6ce345f2 (Task 1: RED test)
- FOUND commit 3d390bd2 (Task 2: first fix attempt)
- FOUND commit 0390ef54 (correction: check both names + new regression test)
- CONFIRMED: fresh cache-cleared full 7-module gate -- 2490 tests, 0 failures, 0 errors, 1 skip
- CONFIRMED: `git diff --stat 224618eb..0390ef54 -- '*/src/main/*'` -- exactly `MetadataClassExtractor.kt`
