---
phase: 52-suspend-extension-functions
plan: 01
subsystem: mapper, compiler-plugin (test-only proof)
tags: [suspend, extension-functions, SUSPEND-03, real-jvm, descriptor-equality]
requires: [SUSPEND-02]
provides: [SUSPEND-03-real-composition-proof]
affects: []
tech-stack:
  added: []
  patterns:
    - "real kotlinc -> Kettle plugin -> real scalac -> real JVM round-trip test harness (SuspendAbiConstructionAcceptanceTest idiom), reused verbatim for a new fixture"
    - "ASM ClassReader descriptor-equality assertion against both kotlinc's own host class and Kettle's derived facade module class"
    - "consumer-opened Gate/CountDownLatch to deterministically force the did-suspend-and-resumed CPS outcome"
key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt
  modified:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt
decisions:
  - "No src/main change anywhere in this plan -- confirmed exactly what 52-RESEARCH.md predicted: receiverParam and trailingUsingParam are independent sibling arguments into the same Scala3DefDef, with zero code path branching on both together."
metrics:
  duration: "~35 minutes"
  completed: 2026-09-24
---

# Phase 52 Plan 01: Suspend Extension Function Composition Proof Summary

Proved SUSPEND-03 (suspend + extension-receiver composition) by real, measured evidence at both the
mapper-unit level and the full real-pipeline level -- zero `src/main` changes were needed anywhere.

## What was built

**Task 1 (mapper-unit level):** Two new tests in `SuspendMappingTest.kt` (8 -> 10 tests) feed
`KFunctionDecl.map` a real `isSuspend = true` + `extensionReceiver` input for the first time. Both pass on
the first run, confirming `receiverParam` and `trailingUsingParam` compose on the same `Scala3DefDef` with
zero diagnostics, alone and alongside a leading context parameter and the function's own value parameters
(three clauses on one def: `contextParams`, `receiverParam`, `params`, `trailingUsingParam`).

**Task 2 (real pipeline, SC1 + SC2 did-not-suspend):** New
`SuspendExtensionRuntimeRoundTripTest.kt` compiles a 5-function Kotlin fixture
(`SuspendExtension.kt`) through real kotlinc 2.4.0 with the Kettle plugin attached, then:
- **SC1** (descriptor equality): reads every compiled `.class` back with ASM and asserts the Kettle facade
  module class (`kettle/sample/SuspendExtension$package$`) carries the *exact same* method descriptors as
  kotlinc's own host class (`kettle/sample/SuspendExtensionKt`) for all 5 suspend extension functions --
  receiver leading, `Continuation` trailing, e.g.
  `doubledSuspend (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;`.
- **SC2 did-not-suspend** (3 shapes): a real Scala 3 consumer under `-Werror` calls each function via dot
  syntax through `FutureContinuation.callSuspend`, and the `Future` is already complete when `callSuspend`
  returns. Covers arity-0 (`21.doubledSuspend()` -> `42`), receiver + own params
  (`"bob".greetSuspend("hello")` -> `"hello, bob"`), and the three-way composition of a leading `context`
  parameter + receiver + trailing continuation on one function (`"bob".shoutSuspend()` -> `"BOB!"`, with a
  `given Logger` supplied by the consumer).

**Task 3 (real pipeline, SC2 did-suspend-and-resumed):** Two more tests added to the same class (4 -> 6
tests), using a consumer-opened `Gate` (backed by a real `CountDownLatch`, defined in the shared Kotlin
fixture) to deterministically force the genuine-suspension path: the consumer opens the gate only *after*
reading `f.isCompleted`, so the resumer thread cannot possibly finish first.
- Primitive return: `21.doubledLater(gate)` -> `"false:42"` (Future incomplete on return, resumes with `42`).
- Reference return + own params: `"hi".echoLater(gate, "!")` -> `"false:hi!@kettle-resumer"` (thread-name
  suffix proves the value was produced on the background resumer thread, not the caller's).

## Real measured evidence

All 5 suspend extension function descriptors, measured identically on both kotlinc's host class and
Kettle's derived facade:
```
doubledSuspend (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;
greetSuspend (Ljava/lang/String;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;
shoutSuspend (Lkettle/sample/Logger;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;
doubledLater (ILkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;
echoLater (Ljava/lang/String;Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;
```

Test counts: `SuspendMappingTest` 8 -> 10 (2 new). `SuspendExtensionRuntimeRoundTripTest` 0 -> 6 (new class).
Both suites re-run green with `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"
:kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendExtensionRuntimeRoundTripTest"`.

`git diff --stat -- '*/src/main/*'` across all three of this plan's commits is empty -- confirmed test-only,
exactly the outcome `52-RESEARCH.md` predicted (receiver-leading and Continuation-trailing mechanisms are
orthogonal by construction, no code path branches on both).

## Deviations from Plan

None -- plan executed exactly as written. No `## Surprising src/main gap` was needed: every test passed on
its first run with no `src/main` change. The context+receiver+continuation three-way composition
(`shoutSuspend`), which the plan flagged as the highest-risk shape and provided a fallback investigation
procedure for, passed cleanly with no pre-existing context+extension limit encountered. The `Gate` class
(real Kotlin class with a `CountDownLatch`, constructed via `new Gate()` from Scala) worked as designed; the
plan's documented fallback (a Kotlin `object ResumeGate`) was not needed.

## Self-Check: PASSED

Files:
- FOUND: kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt
- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt

Commits:
- FOUND: 9b5b9c92 (test(52-01): prove KFunctionDecl.map composes receiverParam with trailing Continuation)
- FOUND: f17d9abc (test(52-01): prove SC1 descriptor equality and SC2 did-not-suspend path on a real JVM)
- FOUND: 37bb8143 (test(52-01): prove SC2 did-suspend-and-resumed path on a real JVM)

## Next Step

This is NOT the phase's closing plan. Per this plan's own `<output>` instruction,
`REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` are untouched and no `gsd-tools` state/roadmap/requirements-mutating
subcommand was invoked. SUSPEND-03 bookkeeping (ticking the requirement, closing the phase) belongs to
52-02, the phase's closing plan.
