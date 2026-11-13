---
phase: 54-overloaded-suspend-non-suspend-pairs
plan: 02
subsystem: kettle-compiler-plugin, kettle-testkit
tags: [suspend, overload, tasty, runtime, measurement]
requires:
  - "54-01: mapper-unit and pickler-level proof that suspend/non-suspend pairs survive as two Scala3DefDefs"
provides:
  - "real-pipeline (kotlinc -> Kettle compiler plugin -> real scalac -> real JVM) proof that every legal
    suspend/non-suspend name pair keeps both members independently callable, both CPS outcomes"
  - "SC1: direct TASTY signed-name inspection of the real derived facade, not dispatch-only inference"
  - "SC2: real JVM execution of both members of every pair -- top-level, erasure-colliding, class member,
    interface member -- covering did-not-suspend and genuinely-suspended-and-resumed paths"
  - "the Continuation-param edge case measured Outcome A on the real pipeline (previously only measured at
    mapper/pickler level in 54-01)"
affects: []
tech-stack:
  added: []
  patterns:
    - "TastyInspector.signedNamesOf(cls, name) -- additive query for every term member's erased signed name"
    - "facadeModuleFqn(out) -- locates the real $package.tasty facade file to open via TastyInspector.moduleClass"
    - "owner-agnostic call-site assertion (String.endsWith on name+descriptor) since real call sites target
      Kettle's own facade module for top-level pairs but kotlinc's own class directly for class members"
key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendOverloadRuntimeRoundTripTest.kt
  modified:
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/TastyInspector.kt
decisions:
  - "No src/main change anywhere in this plan -- the flagged edge case (a non-suspend edge(c: Continuation<Int>)
    next to a zero-arg suspend edge()) measured Outcome A on the real pipeline: no Kettle warning, no
    runtime-backing skip, two distinct real signed names, and real JVM execution returns the expected
    'plain-edge|true:7'. This confirms, on the real pipeline, what 54-01 already found clean at the
    mapper/pickler level."
  - "The plan's own literal edge consumer snippet (`edge(null)`) NPEs on kotlinc's own
    Intrinsics.checkNotNullParameter for the plain member's non-null Continuation<Int> parameter -- an
    ordinary Kotlin-interop fact unrelated to SUSPEND-05 (any function with a non-null reference parameter
    NPEs the same way when called with a literal null from Scala). Fixed by passing a real (unused)
    Continuation instance instead; the consumer still calls both members in one compilation unit and the
    pin ('plain-edge|true:7') is unchanged from what the plan specified."
metrics:
  duration: "~55m"
  completed: 2026-09-24
---

# Phase 54 Plan 02: Real-Pipeline Suspend/Non-Suspend Pair Round Trip Summary

Proved SUSPEND-05 on the real pipeline (kotlinc -> Kettle compiler plugin -> real scalac -> real JVM): every
legal same-named suspend/non-suspend pair 54-01 measured at the mapper/pickler level (`load`/`tally` +
class/interface members, plus the Continuation-param `edge` edge case) keeps both members independently
callable through TASTY signed-name inspection (SC1) and real JVM execution of both CPS outcomes (SC2) --
zero `src/main` changes needed anywhere in this plan.

## Real-pipeline ground truth

`kotlinc rejects a suspend and non-suspend pair with identical own params`: real diagnostic, quoted verbatim
(`e: ... Conflicting overloads: suspend fun same(id: Int): String` / `e: ... Conflicting overloads: fun
same(id: Int): String`). Confirms 54-01's structural assumption that only DIFFERING own-param pairs are
legal Kotlin.

`ground truth -- kotlinc host descriptors for every pair`, real ASM measurement of the compiled facade
(`kettle/sample/SuspendOverloadsKt`) and `kettle/sample/Svc`:

```
facade methods: [load (I)Ljava/lang/String;, load (ILjava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;,
  tally (Ljava/util/List;)I, tally (Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;,
  fetch (I)Ljava/lang/String;, fetch (ILkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;]
Svc methods: [<init> (I)V, getBase ()I, get ()I, get (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;,
  describe ()Ljava/lang/String;, describe (Lkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;, base ()I]
```

Exactly the descriptors 54-01 predicted at the pickler level, now confirmed as kotlinc's own real bytecode.
`out.kettleWarnings` and `out.attribution.runtimeBacking.skipped` both empty.

## SC1 signed names

Added `TastyInspector.signedNamesOf(cls, name)` (purely additive; `git diff` over `TastyInspector.kt` shows
only added lines). Real signed names from the derived facade, `Svc`, and `Api`, via `TastyInspector.open`
over the real emitted classpath:

```
signedNamesOf(facade, "load")  = [load[with sig (scala.Int,java.lang.String,kotlin.coroutines.Continuation):java.lang.Object @load],
                                   load[with sig (scala.Int):java.lang.String @load]]
signedNamesOf(facade, "tally") = [tally[with sig (java.util.List):scala.Int @tally],
                                   tally[with sig (java.util.List,kotlin.coroutines.Continuation):java.lang.Object @tally]]
signedNamesOf(facade, "fetch") = [fetch[with sig (scala.Int,kettle.sample.Gate,kotlin.coroutines.Continuation):java.lang.Object @fetch],
                                   fetch[with sig (scala.Int):java.lang.String @fetch]]
signedNamesOf(Svc, "get")      = [get[with sig ():scala.Int @get],
                                   get[with sig (scala.Int,kotlin.coroutines.Continuation):java.lang.Object @get]]
signedNamesOf(Svc, "describe") = [describe[with sig ():java.lang.String @describe],
                                   describe[with sig (kettle.sample.Gate,kotlin.coroutines.Continuation):java.lang.Object @describe]]
signedNamesOf(Api, "ping")     = [ping[with sig ():java.lang.String @ping],
                                   ping[with sig (scala.Int,kotlin.coroutines.Continuation):java.lang.Object @ping]]
```

Every pair: exactly 2 signed names, 2 distinct, and exactly one carries `kotlin.coroutines.Continuation` as a
parameter with `java.lang.Object` as its result component -- proven by direct TASTY inspection, not dispatch.
The real facade's fully-qualified base name (found from the real emitted `.tasty` file, not assumed) is
`kettle.sample.SuspendOverloads$package` -- `$package` is the facade object's own literal name (Scala 3's
own top-level-declarations-holder convention), not a tastyquery module-suffix artifact; `TastyInspector
.moduleClass` appends the object suffix itself, so the fqn passed keeps the literal `$package` substring.

## Front-end differential

`both front-ends report the same suspend pair for every name`: both the IR oracle (`result.extractedModules
.single()`) and the metadata front-end (`MetadataModuleExtractor.extractFrom(...)`) report exactly 2
`KFunctionDecl`s with `isSuspend` values `{true, false}` for every one of load/tally/fetch (top-level),
Svc.get/Svc.describe, and Api.ping -- and `.map()`-ing each module independently produces the identical
two-Scala3DefDef/one-suspend split. No divergence between front-ends for this construct (unlike SUSPEND-01's
suspend-function-TYPE finding, which this plan does not touch).

## Edge-case measurement

**Outcome A** -- the real pipeline confirms what 54-01 measured cleanly at the mapper/pickler level, this
time on kotlinc's own real compiled bytecode:

- `out.kettleWarnings` naming `edge`: `[]`
- `out.attribution.runtimeBacking.skipped` naming `edge`: `[]`
- `out.attribution.runtimeBacking.verified` naming `edge`: `[]` (the plain `edge` member has no suspend
  backing to verify; the suspend `edge()` alone would appear here if it needed a backing check -- it does
  not, since it has no compounding construct)
- kotlinc's real two `edge` descriptors: `edge (Lkotlin/coroutines/Continuation;)Ljava/lang/String;` and
  `edge (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;` -- sharing the identical parameter list,
  differing only in return type, exactly as 54-01 predicted
- `signedNamesOf(facade, "edge")` = `[edge[with sig (kotlin.coroutines.Continuation):java.lang.Object @edge],
  edge[with sig (kotlin.coroutines.Continuation):java.lang.String @edge]]` -- 2 distinct signed names
- real JVM execution: the `-Werror` consumer compiles and `EdgePair.run` returns `"plain-edge|true:7"`,
  proving both members independently callable in one compilation unit

**Deviation from the plan's literal consumer snippet:** the plan's own `edge(null)` NPEs on kotlinc's
`Intrinsics.checkNotNullParameter` for the plain member's non-null `Continuation<Int>` parameter -- an
ordinary Kotlin-interop fact (any function taking a non-null reference parameter NPEs the same way when
called with a literal `null` from Scala) unrelated to SUSPEND-05. Fixed (Rule 3 -- blocking issue) by passing
a real, unused `Continuation[Int]` instance (`DiscardContinuation`, mirroring kettle-runtime's own test-only
`DiscardingContinuation` pattern) instead of `null`. The pinned result string is unchanged from the plan's
own spec.

## SC2 results

All real JVM executions, `-Werror` consumers, both members called in one compilation unit:

| Test | Result |
| --- | --- |
| `SC2 -- top-level load pair, plain and suspend each return their own result` | `sync:7\|true:async:7x` |
| `SC2 -- erasure-colliding tally pair dispatches by element type` | `3\|true:6` |
| `SC2 -- top-level fetch pair, suspend member genuinely suspends and resumes` | `sync-fetch:5\|false:async-fetch:5@kettle-resumer` |
| `SC2 -- class member get pair` | `40\|true:42` |
| `SC2 -- class member describe pair, suspend member genuinely suspends and resumes` | `plain:40\|false:suspended:40@kettle-resumer` |
| `SC2 -- interface pair dispatched through the interface type` | `pong\|true:pong3` |
| `SC2 -- consumer call sites target two distinct real host methods` | see below |

Every genuinely-suspending case (`fetch`, `describe`) measured `false` at the moment `Future.isCompleted` was
read (proving the thread had not resumed yet), then the correct resumed value after `gate.open()` -- the same
did-suspend-and-resumed discipline 52-01/53-02 established.

Real call sites, measured by ASM over the compiled consumer bytecode (owner-agnostic assertion, since the
plan flagged this as unknown ahead of time):

```
Load call sites:   [INVOKEVIRTUAL kettle/sample/SuspendOverloads$package$.load (I)Ljava/lang/String;,
                     INVOKEVIRTUAL kettle/sample/SuspendOverloads$package$.load (ILjava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;]
SvcGet call sites: [INVOKESPECIAL kettle/sample/Svc.<init> (I)V,
                     INVOKEVIRTUAL kettle/sample/Svc.get ()I,
                     INVOKEVIRTUAL kettle/sample/Svc.get (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;]
```

Top-level pair calls target Kettle's own `SuspendOverloads$package$` facade module class (not kotlinc's own
`SuspendOverloadsKt`); class-member pair calls target kotlinc's own `Svc` class directly, with no
intermediate facade needed. Both real host owners were recorded, not assumed.

## Deviations from Plan

### Auto-fixed issues

**1. [Rule 3 - blocking issue] The plan's literal `edge(null)` consumer NPEs on kotlinc's own null-check
intrinsic**
- **Found during:** Task 1, edge-case measurement
- **Issue:** calling the plain `edge(c: Continuation<Int>): String` member with a literal Scala `null`
  triggers kotlinc's compiler-generated `Intrinsics.checkNotNullParameter`, an ordinary Kotlin-interop fact
  unrelated to SUSPEND-05 (would happen for any non-null-typed parameter, suspend-adjacent or not)
- **Fix:** the consumer passes a real, unused `Continuation[Int]` instance (`DiscardContinuation`) instead of
  `null`; the pinned result (`"plain-edge|true:7"`) is unchanged from the plan's own spec
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendOverloadRuntimeRoundTripTest.kt`
- **Commit:** f419e80f

No other deviations -- every other test matched the plan's predicted shape on the first or second
measurement pass (the facade-fqn lookup needed one correction, described below, before it worked, but that
correction was purely mechanical, not a src/main change or a finding).

### Non-finding correction (test-harness only, not a src/main deviation)

`TastyInspector.moduleClass(fqn)`'s expected `fqn` for a top-level file facade is the BASE name including the
literal `$package` suffix (`kettle.sample.SuspendOverloads$package`), not the file base name alone
(`kettle.sample.SuspendOverloads`) -- `$package` is the facade object's own name (Scala 3's
top-level-declarations-holder convention), and `findTopLevelModuleClass` appends the module-suffix `$` itself
on top of that. Measured directly from tastyquery's own `Contexts.scala` source and the real emitted
`$package.tasty` file name, not assumed.

## Self-Check: PASSED

- FOUND: kettle-testkit/src/main/kotlin/dev/kettle/testkit/TastyInspector.kt (modified, additive
  `signedNamesOf`, commit f419e80f)
- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendOverloadRuntimeRoundTripTest.kt
  (created, 12 tests, commits f419e80f + 491ff897)
- FOUND commit f419e80f in git log
- FOUND commit 491ff897 in git log
- `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendOverloadRuntimeRoundTripTest"`:
  12/12 PASSED
- `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendOverloadRuntimeRoundTripTest"
  --tests "dev.kettle.plugin.SuspendClassMemberRuntimeRoundTripTest" --tests
  "dev.kettle.plugin.SuspendExtensionRuntimeRoundTripTest"`: 40 tests completed, 1 failed -- the one failure
  is Phase 53's own already-disclosed `SC2 did-not-suspend -- Unit-returning abstract interface member`
  finding (`expected: <true:()> but was: <true:kotlin.Unit>`), unrelated to this plan and pre-existing before
  this plan's own commits
- `git diff --stat HEAD -- '*/src/main/*'`: only `kettle-testkit/src/main/kotlin/dev/kettle/testkit/TastyInspector.kt`, additive-only
