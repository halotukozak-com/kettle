---
phase: 103-generic-receiver-default-bridge-erasure-fix
plan: 01
subsystem: emitter
tags: [runtime-backing, default-forwarder, generics, erasure, kotlin-interop]

requires: []
provides:
  - "buildDefaultForwarder threads a per-call typeParamBounds map through all five of its JvmDescriptors call sites"
  - "RED-first unit regression fixtures (bounded receiver, bounded dropped-parameter/return, unbounded control) pinning the correct erasure"
affects: [103-02, 103-03]

tech-stack:
  added: []
  patterns:
    - "Mirrors VarargOverloadDisambiguation.descriptorsOf's typeParamBounds idiom inside a sibling descriptor builder"

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt

key-decisions:
  - "Fixed the 5th JvmDescriptors call site (droppedParamDescriptors, feeding pushDummy) that the research undercounted at 4 -- a direct read of buildDefaultForwarder found it."
  - "Did not pass kotlincHost at any of the five call sites -- unmeasured for this symptom, deferred per the plan's scope guard."
  - "Left buildCtorDefaultForwarder, buildOperatorAlias, both buildValueClassMemberBridge overloads, and buildDirectBoxBridge untouched even though they share the same typeParamBounds omission -- recorded below as a duplicate-copy probe finding, not fixed, per the plan's explicit scope guard."

requirements-completed: []

duration: ~20min
completed: 2026-10-24
---

# Phase 103 Plan 01: Generic-receiver $default erasure fix (unit half) Summary

**`RuntimeBackingSpec.Companion.buildDefaultForwarder` now erases a bounded method type parameter (receiver, dropped parameter, or return) to its upper bound instead of `Ljava/lang/Object;`, proven RED-first against the real kotlinx-html tag-builder shape, fixed by threading one `typeParamBounds` map through all five of its JVM-descriptor computations.**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-10-24T10:50Z (approx, after plan read)
- **Completed:** 2026-10-24T11:01Z
- **Tasks:** 2 completed
- **Files modified:** 2

## Accomplishments

- Added three RED-first unit tests to `RuntimeBackingSpecTest.kt`: a bounded generic receiver (the kotlinx-html `body` tag-builder shape, two overloads), a bounded type parameter reached through a dropped non-trailing parameter and the return type, and an unbounded-receiver negative control that stays green across the fix.
- Measured RED on unmodified production code: both bounded tests failed with the wrong value named exactly as the plan predicted (`Ljava/lang/Object;` where `Lkettle/sample/TagConsumer;` or `Lkettle/sample/Point;` belongs); the unbounded control and all 111 other pre-existing tests in the class passed.
- Fixed `buildDefaultForwarder` by adding `val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }` and passing it at all five `JvmDescriptors` call sites (the primary `methodDescriptor`, the `LOAD_LEADING_PARAM` receiver `descriptorOf`, the per-slot `fullParamDescriptors` walk, the return-type `descriptorOf`, and `droppedParamDescriptors`).
- All three new tests pass with zero test-file edits after the fix; the full `:kettle-tasty-emitter:test` module (751 tests) is green with 0 failures, 0 errors, 0 skipped.

## Task Commits

1. **Task 1: RED-first unit tests for bounded type-parameter erasure in $default forwarders** - `70856a5d` (test)
2. **Task 2: Thread typeParamBounds through every descriptor call in buildDefaultForwarder (GREEN)** - `4ed4395a` (fix)

Both commits were made in an ephemeral worktree on branch `gsd/p103-01` (base SHA `d71ac0f18f80f04fc9bf8b6d68de273f5744b1e5`), then fast-forward-merged onto `master` (`git merge --ff-only gsd/p103-01`). The worktree and branch were removed afterward; both commit hashes are unchanged on `master`.

**Base SHA (pre-phase base for the closing plan's end-to-end RED check):** `d71ac0f18f80f04fc9bf8b6d68de273f5744b1e5`
**FIX_SHA (for 103-03's `FIX_SHA~1` revert):** `4ed4395a`

## RED Evidence (Task 1, measured on unmodified production code)

From `kettle-tasty-emitter/build/test-results/test/TEST-dev.kettle.emitter.RuntimeBackingSpecTest.xml`:

```
<testcase name="a $default forwarder erases a bounded generic receiver to its bound, not Object()">
  <failure message="org.opentest4j.AssertionFailedError: expected: <(Lkettle/sample/TagConsumer;Ljava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;> but was: <(Ljava/lang/Object;Ljava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;>" .../>

<testcase name="a $default forwarder erases a bounded type parameter on a dropped parameter and the return to its bound()">
  <failure message="org.opentest4j.AssertionFailedError: expected: <(Lkettle/sample/Point;Ljava/lang/String;ILjava/lang/Object;)Lkettle/sample/Point;> but was: <(Ljava/lang/Object;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/Object;>" .../>
```

Console: `114 tests completed, 2 failed` (the two bounded tests above). The unbounded control (`a $default forwarder keeps an unbounded generic receiver erased to Object`) and every other pre-existing test in the class passed. `BUILD FAILED in 24s`.

## GREEN Evidence (Task 2, after the fix, zero test-file edits)

`./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --rerun --console=plain`: `BUILD SUCCESSFUL in 14s`, all 114 tests passed. `git diff HEAD~1 HEAD -- kettle-tasty-emitter/src/test` (fix commit) is empty.

## Full-module gate (Task 2, after the fix)

`./gradlew :kettle-tasty-emitter:test --rerun --continue --console=plain`, completed 2026-10-24T11:00:45Z: `BUILD SUCCESSFUL in 2m`. XML-summed across every `TEST-*.xml` under `kettle-tasty-emitter/build/test-results/test/`: **751 tests, 0 failures, 0 errors, 0 skipped**.

## Files Created/Modified

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` - three new RED-first tests (bounded receiver, bounded dropped-param/return, unbounded control) plus the `tagConsumer` fixture and the `Scala3TypeParam` import.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - `buildDefaultForwarder` now computes and threads `typeParamBounds` through all five of its `JvmDescriptors` calls.

## Decisions Made

- The research named four unbound `JvmDescriptors` call sites; a direct read of `buildDefaultForwarder` found a fifth (`droppedParamDescriptors`, feeding `DefaultForwarderRuntimeBacking.pushDummy`). Fixed all five per the plan's correction, not the research's count.
- Did not pass `kotlincHost = true` at any call site: no `Nothing`-typed parameter appears in any kotlinx-html tag builder, so that divergence stays unmeasured and out of scope here.

## Deviations from Plan

None - plan executed exactly as written, including the mandated worktree isolation (the owner's uncommitted `TastyDump.kt` edit, which breaks `:kettle-tasty-emitter:compileTestKotlin` on the unmodified main tree, was never touched, staged, or reverted).

## Duplicate-copy probe (Task 2, step 5 — record only, not fixed)

`grep -n "JvmDescriptors\.\(descriptorOf\|methodDescriptor\)" kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` shows several other descriptor builders in the same file compute a host-matching descriptor for a `Scala3DefDef` that can carry `typeParams`, without passing any bounds map — the same omission `buildDefaultForwarder` had before this fix:

- `buildOperatorAlias` (its `descriptor` at the call around line 1748) — an operator-alias `def` can carry `typeParams`.
- `buildValueClassMemberBridge(def: Scala3DefDef, ...)` (around line 1791) — the method overload; its sibling property-getter overload (`value: Scala3ValDef`, around line 1821) has no `typeParams` field on `Scala3ValDef` at all, so it is not an instance of this omission.
- `buildDirectBoxBridge` (around lines 1859-1866) — already self-documented in its own KDoc as a deliberate, pre-existing residual ("Omits `typeParamBounds` exactly like the pre-existing return/param computation did -- a bounded method type parameter at a bridged position is a recorded, pre-existing residual, not fixed here").
- `buildCtorDefaultForwarder` (around lines 1917-1924) — the constructor-default forwarder builder the plan explicitly named off-limits; it has the identical shape to the pre-fix `buildDefaultForwarder` (same five-call-site pattern, same `droppedParamDescriptors` omission) and would need the same fix if a bounded class-level type parameter ever reaches a constructor default.

None of these were touched, per the plan's scope guard ("Do NOT touch the constructor-default forwarder builder or any other descriptor builder... record it in the SUMMARY only").

`classMemberSuspendForwarder` was also checked and is NOT an instance of this omission: it builds its descriptor through `VarargOverloadDisambiguation.descriptorsOf(def)`, which already threads its own `typeParamBounds` idiom internally.

## Issues Encountered

None.

## Next Phase Readiness

The unit-level root cause is fixed and proven RED-to-GREEN with a regression fixture mixing JVM types per kept/dropped parameter. `BASE_SHA` (`d71ac0f1...`) and `FIX_SHA` (`4ed4395a`) are recorded above for 103-03's end-to-end RED check (`git checkout FIX_SHA~1 -- <files>`, re-derive kotlinx-html, confirm the real `body$default` bridge is still skipped pre-fix, then restore and confirm it is emitted post-fix). The duplicate-copy probe findings above are candidate residuals for a future phase, not blockers for 103-02/103-03.

## Self-Check: PASSED

- Commit `70856a5d` resolves via `git cat-file -e` on master.
- Commit `4ed4395a` resolves via `git cat-file -e` on master.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` exists on master.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` exists on master.
- RED/GREEN/full-module counts above were read from the worktree's own JUnit XML and Gradle log, not hand-typed.
