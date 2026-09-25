---
phase: 53-suspend-class-interface-members
plan: 02
subsystem: compiler-plugin (real-JVM acceptance)
tags: [suspend, coroutines, runtime-backing, virtual-dispatch, interface-default, real-jvm]

# Dependency graph
requires:
  - phase: 53-suspend-class-interface-members
    plan: 01
    provides: "the FIXTURE_SOURCE fixture, the verify-only SUSPEND_FORWARD spec/pass branch, and measured ground-truth descriptors for every class/interface suspend member shape"
provides:
  - "Real-JVM execution proof for all four SUSPEND-04 success-criteria shapes (SC1-SC4), both the did-not-suspend and did-suspend-and-resumed CPS outcomes, using the existing 53-01 fixture unmodified"
  - "compileConsumer/run companion helpers on SuspendClassMemberRuntimeRoundTripTest (mirroring SuspendExtensionRuntimeRoundTripTest's own idiom), enabling per-test single-consumer round trips instead of one giant shared consumer"
  - "One real, located finding: a Unit-returning suspend interface member resumes with kotlin.Unit.INSTANCE, not Scala's (), because FutureContinuation.callSuspend is fully generic and never unboxes Kotlin's Unit singleton"
affects: [53-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Non-suspend 'control' tests (plainGreet, describe) alongside each suspend SC, to separate a pre-existing interface-default/override limit from a suspend-specific one -- both controls passed, so no such pre-existing limit exists for this fixture's shapes"

key-files:
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt

key-decisions:
  - "Kept the plan's exact `\"true:()\"` expectation for the Unit-returning DAO test rather than weakening it to the measured `\"true:kotlin.Unit\"` -- per this plan's own no-weakening policy, the failure is a genuine finding for 53-03's gate, not a test bug"
  - "Renamed one test name from 'Store[String]' to 'Store of String' -- Kotlin backtick-quoted test names reject square brackets (`Name contains illegal characters: []`), a naming-only deviation, not a behavioral one"

requirements-completed: []  # deliberately empty -- 53-03 (closing plan) does SUSPEND-04 bookkeeping by hand, not this plan

duration: ~20min
completed: 2026-09-24
---

# Phase 53 Plan 02: SC1-SC4 real-JVM round-trip proofs Summary

**Proved all four SUSPEND-04 success criteria (concrete class member, abstract/generic interface member, interface default method, open/override virtual dispatch) by real execution on a real JVM, both CPS outcomes, plus confirmed the verify-only SUSPEND_FORWARD pass genuinely ran over every fixture member -- one real, located finding (Unit-returning suspend resumes with `kotlin.Unit`, not Scala's `()`) kept failing per the plan's no-weakening policy.**

## Performance

- **Duration:** ~20 min
- **Tasks:** 2
- **Files modified:** 1 (test-only)

## Accomplishments

- Added `compileConsumer`/`run` companion helpers to `SuspendClassMemberRuntimeRoundTripTest` (the exact idiom `SuspendExtensionRuntimeRoundTripTest` already established) -- these did not exist on the file as 53-01 left it, since 53-01's own ground-truth test only needed `fixture`/`compiledClasses`/`callSites`/`resolves`
- SC1: 4 tests -- arity-0, constructor-state-reading, reference-returning, and suspending concrete class members, both CPS paths, all real-JVM PASS
- SC2: 5 tests -- abstract interface member through the interface type (with a param, Unit-returning, generic `Store<T>`), plus a suspending abstract interface member (`SlowUserDao`, resumed on `kettle-resumer`); 4/5 PASS, 1 real finding (below)
- SC3: 5 tests -- default method called directly and through the interface type on an unoverridden implementer, dispatched to an override (`LoudGreeting`) through the interface type, a suspending default method, and a non-suspend control (`plainGreet`) -- all 5 real-JVM PASS
- SC4: 4 tests -- an open suspend fun called through a base-typed `Repo` reference dispatches to `CachedRepo`'s override (`cached:` prefix), `super.load` still reaches the base body (`|base:k` suffix), the base implementation still runs on a real `Repo`, the override dispatch holds on the did-suspend-and-resumed path too, and a non-suspend control (`describe`) -- all 4 real-JVM PASS. **This is the first proof anywhere in the repo that an overridden method, suspend or not, is dispatched to the subclass at runtime.**
- A dedicated test asserts `RuntimeBackingPass.Report.verified` (via `out.attribution.runtimeBacking.verified`) contains all 22 class/interface suspend member keys in the fixture, and that `DefaultGreeting` never appears (it declares no suspend member of its own) -- proving the verify-only pass genuinely ran, not silently no-opped

## Task Commits

1. **Task 1: SC1 + SC2, real JVM, plus verified-list proof** - `4af278d5` (test)
2. **Task 2: SC3 + SC4, real JVM** - `858c50fb` (test)

_No plan-metadata commit for REQUIREMENTS.md -- this plan deliberately skips SUSPEND-04 bookkeeping per its own `important_context`; 53-03 (closing plan) does that by hand. Only this plan's own progress row and STATE.md position are updated (final commit below)._

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt` - added `compileConsumer`/`run` companion helpers, 18 new `@Test`s (SC1 x4, SC2 x5, SC3 x5, SC4 x4) plus the `runtimeBacking.verified` proof test

## SC results

| Test | Expected | Actual | Status |
| --- | --- | --- | --- |
| SC1 did-not-suspend -- arity-0 primitive-returning class member returns 42 | `true:42` | `true:42` | PASS |
| SC1 did-not-suspend -- class member reading constructor state with a param | `true:42` | `true:42` | PASS |
| SC1 did-not-suspend -- reference-returning class member | `true:n=40` | `true:n=40` | PASS |
| SC1 did-suspend-and-resumed -- class member suspends and resumes on another thread | `false:80` | `false:80` | PASS |
| SC2 did-not-suspend -- abstract interface member through the interface type | `true:3` | `true:3` | PASS |
| SC2 did-not-suspend -- abstract interface member with a param | `true:user7` | `true:user7` | PASS |
| SC2 did-not-suspend -- Unit-returning abstract interface member | `true:()` | `true:kotlin.Unit` | **FAIL** |
| SC2 did-not-suspend -- generic interface member through Store of String | `true:item5` | `true:item5` | PASS |
| SC2 did-suspend-and-resumed -- abstract interface member whose implementation suspends | `false:slow7@kettle-resumer` | `false:slow7@kettle-resumer` | PASS |
| SC3 did-not-suspend -- default method called directly on an implementing class that does not override it | `true:hello, bob` | `true:hello, bob` | PASS |
| SC3 did-not-suspend -- default method called through the interface type | `true:hello, bob` | `true:hello, bob` | PASS |
| SC3 did-not-suspend -- overridden default method dispatches to the override through the interface type | `true:HELLO, BOB` | `true:HELLO, BOB` | PASS |
| SC3 did-suspend-and-resumed -- default method that suspends | `false:later, bob@kettle-resumer` | `false:later, bob@kettle-resumer` | PASS |
| SC3 control -- non-suspend default method on the same interface | `plain, bob` | `plain, bob` | PASS |
| SC4 did-not-suspend -- open suspend fun through the base type runs the subclass override | `true:cached:k\|base:k` | `true:cached:k\|base:k` | PASS |
| SC4 did-not-suspend -- the base implementation still runs on a real base instance | `true:base:k` | `true:base:k` | PASS |
| SC4 did-suspend-and-resumed -- a suspending override dispatched through the base type | `false:cached-later:k@kettle-resumer` | `false:cached-later:k@kettle-resumer` | PASS |
| SC4 control -- non-suspend open override dispatch through the base type | `cached` | `cached` | PASS |
| runtime backing verified every class and interface suspend member in the fixture | verified list contains all 22 keys, no `DefaultGreeting` entry | matched | PASS |
| ground truth -- kotlinc's real descriptors and Kettle-TASTY call sites agree (53-01's own test, re-run) | all assertions hold | matched | PASS |

**17/18 SC-labeled tests PASS. 1 real, located failure (below), never weakened, never `@Disabled`.**

## SC failures

**1. SC2 -- Unit-returning abstract interface member resumes with `kotlin.Unit`, not Scala's `()`**

- **Test:** `` `SC2 did-not-suspend -- Unit-returning abstract interface member` ``
- **Call:** `(new InMemoryUserDao(): UserDao).deleteAll()` via `FutureContinuation.callSuspend`
- **Expected (per plan):** `"true:()"`
- **Measured:** `"true:kotlin.Unit"`
- **Root cause (real, quoted assertion failure):**
  ```
  org.opentest4j.AssertionFailedError: expected: <true:()> but was: <true:kotlin.Unit>
  ```
  `kettle-runtime`'s `FutureContinuation.callSuspend[T]` (`kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala`) is fully generic over `T` and never unboxes or converts the resumed value. For a Kotlin `suspend fun deleteAll(): Unit`, the real CPS-transformed bytecode resumes the continuation with `kotlin.Unit.INSTANCE` (a real Kotlin singleton object, not Scala's `BoxedUnit`/`()`), because Unit is not JVM `void` in Kotlin's suspend ABI. Since Scala's static `Unit` type at the call site never forces a runtime discard/coercion inside a generic `Future[T]` boxed through `Any`, `Await.result` returns the raw `kotlin.Unit.INSTANCE`, and string interpolation calls its real `toString()` (`"kotlin.Unit"`), not Scala's `()`.
  This is **not** a suspend-specific bug in this phase's own SUSPEND_FORWARD verify-only pass (the descriptor and dispatch are both correct -- `runtimeBacking.verified` contains `UserDao.deleteAll`/`InMemoryUserDao.deleteAll`, and the call itself completes successfully with no exception). It is a `kettle-runtime` adapter-layer gap: `FutureContinuation` has no Unit-specific unboxing branch. Left unfixed in this plan (no `src/main` change permitted); a finding for 53-03's closing gate to record and, if in scope, route to a follow-up.

No other SC failures. All 17 other SC-labeled tests, plus the verified-list proof and the re-run ground-truth test, PASS on a real JVM.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `compileConsumer`/`run` companion helpers did not exist on the file as 53-01 left it**
- **Found during:** Task 1, before writing any new `@Test`
- **Issue:** This plan's own `<interfaces>` section describes `compileConsumer`/`run` as already present "from 53-01," but 53-01's own ground-truth test only needed `fixture`/`compiledClasses`/`callSites`/`resolves` -- the helpers were never added
- **Fix:** Added `compileConsumer`/`run` verbatim, mirroring `SuspendExtensionRuntimeRoundTripTest`'s own companion (same signature, same `ScalaOracle.invokeObjectMethod` call shape)
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt`
- **Verification:** All 18 new tests compiled and ran using these helpers
- **Committed in:** `4af278d5`

**2. [Rule 1 - Bug] Kotlin backtick-quoted test name containing `[String]` failed to compile**
- **Found during:** Task 1, first `compileTestKotlin` run
- **Issue:** `` `SC2 did-not-suspend -- generic interface member through Store[String]` `` failed with `Name contains illegal characters: []` -- Kotlin's backtick-quoted identifiers reject square brackets
- **Fix:** Renamed to `` `SC2 did-not-suspend -- generic interface member through Store of String` `` -- naming only, no assertion or fixture change
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt`
- **Verification:** `compileTestKotlin` succeeded; test ran and passed
- **Committed in:** `4af278d5`

---

**Total deviations:** 2 auto-fixed (Rule 3 blocking-issue fix for the missing companion helpers, Rule 1 bug fix for an illegal test name), both fixed before their own task's commit.
**Impact on plan:** No scope creep -- both fixes are test-infrastructure/naming only. Zero `src/main` changes anywhere in this plan (`git diff --stat -- '*/src/main/*'` is empty).

## Issues Encountered

One real, located SC failure (Unit-returning suspend member resumes with `kotlin.Unit` not `()`) -- see `## SC failures` above. Recorded, not fixed, per this plan's explicit instruction never to touch `src/main`.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- All four SUSPEND-04 success-criteria shapes are now proven by real execution: SC1 (concrete class member), SC2 (abstract/generic interface member, with one real Unit-boxing finding), SC3 (interface default method, unoverridden and overridden), SC4 (open/override virtual dispatch through the base type, the first such proof in the repo)
- `RuntimeBackingPass.Report.verified` confirmed to list every one of the fixture's 22 class/interface suspend member keys, proving the verify-only pass genuinely ran
- One real, located, non-blocking finding for 53-03's gate to record: `FutureContinuation`'s generic `callSuspend` never unboxes Kotlin's `Unit` singleton, so a Unit-returning suspend member resumes with `kotlin.Unit`, not Scala's `()`
- No blockers. 53-03 (closing) can proceed with this SUMMARY plus 53-01-SUMMARY.md as its own gate evidence

---
*Phase: 53-suspend-class-interface-members*
*Completed: 2026-09-24*

## Self-Check: PASSED

Both claimed files found on disk (`SuspendClassMemberRuntimeRoundTripTest.kt`, `53-02-SUMMARY.md`); both claimed commit hashes (`4af278d5`, `858c50fb`) found in `git log`.
