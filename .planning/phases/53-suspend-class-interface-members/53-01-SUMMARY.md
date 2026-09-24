---
phase: 53-suspend-class-interface-members
plan: 01
subsystem: tasty-emitter
tags: [suspend, coroutines, runtime-backing, asm, kotlinc, scalac, tasty]

# Dependency graph
requires:
  - phase: 51-suspend-abi-construction-base-mapping
    provides: "trailing using Continuation[T] clause, isSuspend/trailingUsingParam on Scala3DefDef, suspend-aware VarargOverloadDisambiguation.descriptorsOf, RuntimeBackingKind.SUSPEND_FORWARD reserved as a named no-op placeholder"
  - phase: 52-suspend-extension-functions
    provides: "receiver-as-leading-parameter composed with the trailing Continuation clause, proven end-to-end"
provides:
  - "Wave 0 ground truth: real kotlinc descriptors/access-flags for every class/interface-body suspend member shape (concrete class member, abstract interface member, generic interface member, interface default member, open/override pair), and confirmation every Scala call site scalac derives from Kettle's TASTY resolves on kotlinc's real class hierarchy"
  - "Corrected fact vs 53-RESEARCH.md: a Kotlin interface default suspend member compiles BOTH a real default method on the interface's own .class (no ACC_ABSTRACT) AND a companion Greeting$DefaultImpls class"
  - "RuntimeBackingSpec.allFor emits one SUSPEND_FORWARD spec per class/interface root declaring at least one suspend member (abstract and concrete alike)"
  - "RuntimeBackingPass's SUSPEND_FORWARD branch verifies each entry against the real root class bytes, populates the new Report.verified list, writes no bytes"
affects: [53-02, 53-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Verify-only runtime-backing spec (SUSPEND_FORWARD as spec.kind): unlike DEFAULT_FORWARD/OPERATOR_ALIAS, this branch never calls Files.write -- it only confirms a descriptor and records the outcome in Report.verified or Report.skipped"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ClassMemberSuspendRuntimeBackingTest.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt

key-decisions:
  - "Confirmed (not assumed): scalac derives call-site descriptors from Kettle's TASTY that resolve on kotlinc's real class hierarchy for every one of the five fixture shapes -- the 'pure verification, zero new bytecode' premise holds"
  - "Corrected RESEARCH.md: Greeting$DefaultImpls IS emitted alongside the real interface default method; harmless for Kettle since Scala call sites always target Greeting.greet directly, never DefaultImpls"
  - "classMemberSuspendForwarder never filters on isAbstract, so an interface's abstract suspend member gets the same real-descriptor verification a concrete one does"

requirements-completed: []  # deliberately empty -- 53-03 (closing plan) does SUSPEND-04 bookkeeping by hand, not this plan

duration: ~55min
completed: 2026-09-24
---

# Phase 53 Plan 01: Wave 0 ground truth + verify-only SUSPEND_FORWARD direct-root spec Summary

**Measured kotlinc's real suspend-member ABI across all four success-criteria shapes and confirmed every Scala call site Kettle's TASTY produces resolves on it; then closed the reserved `RuntimeBackingKind.SUSPEND_FORWARD` hook with a verify-only spec + pass branch, test-first.**

## Performance

- **Duration:** ~55 min
- **Tasks:** 2
- **Files modified:** 4 (2 created, 2 modified)

## Accomplishments

- A real fixture (`Counter`, `UserDao`/`InMemoryUserDao`/`SlowUserDao`, `Store`/`StringStore`, `Greeting`/`DefaultGreeting`/`LoudGreeting`, `Repo`/`CachedRepo`) compiled through the real kotlinc → Kettle plugin → real scalac → ASM readback pipeline, covering concrete class member, abstract interface member, generic interface member, interface default member, and an open/override pair
- Every one of kotlinc's real member descriptors/access-flags was measured directly via ASM and printed/asserted, never assumed
- Every Scala call site scalac derived from Kettle's emitted TASTY was measured and shown to resolve on kotlinc's real class hierarchy (`dao.count()` → `INVOKEINTERFACE UserDao`, `r.load("k")` → `INVOKEVIRTUAL Repo`)
- `RuntimeBackingKind.SUSPEND_FORWARD`'s reserved, previously-unreachable placeholder branch now does real verify-only work: `RuntimeBackingSpec.allFor` emits a spec per class/interface root with suspend members, and `RuntimeBackingPass` checks each against the real root class bytes, populating the new `Report.verified`
- Zero new "kettle: suspend forwarder ..." skips anywhere in the existing `:kettle-compiler-plugin:test` suite (486 tests, including every Arrow source fixture) after the verification went live

## Task Commits

1. **Task 1: Wave 0 ground truth** - `e04f79b9` (test)
2. **Task 2: Verify-only SUSPEND_FORWARD direct-root spec + pass branch (TDD)** - `3dba49e5` (test, RED) + `89af48c3` (feat, GREEN)

_No plan-metadata commit yet — this plan deliberately skips REQUIREMENTS.md/full ROADMAP bookkeeping per its own `important_context`; only this plan's own progress row and this SUMMARY/STATE position are committed (final commit below)._

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt` - the Wave 0 ground-truth fixture, ASM `ClassShape`/`callSites`/`resolves` helpers, one measurement test
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ClassMemberSuspendRuntimeBackingTest.kt` - 8 tests pinning the spec builder and pass branch against hand-built ASM classes
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - `suspendMemberSpec`/`classMemberSuspendForwarder` in `allFor`; rewrote the `SUSPEND_FORWARD`/`suspendForwarders` KDoc
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` - `Report.verified`, real `SUSPEND_FORWARD` branch body (was a no-op skip placeholder)

## Ground truth measurement

Real, printed ASM output (`SuspendClassMemberRuntimeRoundTripTest`, one `@Test`, all green):

```
kettleWarnings: []
runtimeBacking.skipped: []
class kettle/sample/Counter superName=java/lang/Object interfaces=[]
  answer (Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[FINAL]
  plus (ILkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[FINAL]
  label (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[FINAL]
  answerLater (Lkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[FINAL]
class kettle/sample/UserDao superName=java/lang/Object interfaces=[]
  count (Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[ABSTRACT]
  findName (ILkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[ABSTRACT]
  deleteAll (Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[ABSTRACT]
class kettle/sample/InMemoryUserDao superName=java/lang/Object interfaces=[kettle/sample/UserDao]
  count (Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
  findName (ILkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
  deleteAll (Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
class kettle/sample/SlowUserDao superName=java/lang/Object interfaces=[kettle/sample/UserDao]
  count (Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
  findName (ILkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
  deleteAll (Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
class kettle/sample/Store superName=java/lang/Object interfaces=[]
  get (ILkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[ABSTRACT]
class kettle/sample/StringStore superName=java/lang/Object interfaces=[kettle/sample/Store]
  get (ILkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
class kettle/sample/Greeting superName=java/lang/Object interfaces=[]
  greet (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
  greetLater (Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
  plainGreet (Ljava/lang/String;)Ljava/lang/String; flags=[]
class kettle/sample/DefaultGreeting superName=java/lang/Object interfaces=[kettle/sample/Greeting]
  greet (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[BRIDGE]
  greetLater (Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[BRIDGE]
  plainGreet (Ljava/lang/String;)Ljava/lang/String; flags=[BRIDGE]
class kettle/sample/LoudGreeting superName=java/lang/Object interfaces=[kettle/sample/Greeting]
  greet (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
  greetLater (Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[BRIDGE]
  plainGreet (Ljava/lang/String;)Ljava/lang/String; flags=[BRIDGE]
class kettle/sample/Repo superName=java/lang/Object interfaces=[]
  load (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
  loadLater (Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
  describe ()Ljava/lang/String; flags=[]
class kettle/sample/CachedRepo superName=kettle/sample/Repo interfaces=[]
  load (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
  loadLater (Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object; flags=[]
  describe ()Ljava/lang/String; flags=[]
DefaultImpls classes: [kettle/sample/Greeting$DefaultImpls]
consumer compile success: true

call sites: [INVOKESPECIAL kettle/sample/Gate.<init> ()V, INVOKESPECIAL kettle/sample/Counter.<init> (I)V,
INVOKESPECIAL kettle/sample/InMemoryUserDao.<init> ()V, INVOKESPECIAL kettle/sample/StringStore.<init> ()V,
INVOKESPECIAL kettle/sample/DefaultGreeting.<init> ()V, INVOKESPECIAL kettle/sample/CachedRepo.<init> ()V,
INVOKEVIRTUAL kettle/sample/Counter.answer (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;,
INVOKEVIRTUAL kettle/sample/Counter.plus (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;,
INVOKEVIRTUAL kettle/sample/Counter.label (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;,
INVOKEVIRTUAL kettle/sample/Counter.answerLater (Lkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;,
INVOKEINTERFACE kettle/sample/UserDao.count (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;,
INVOKEINTERFACE kettle/sample/UserDao.findName (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;,
INVOKEINTERFACE kettle/sample/UserDao.deleteAll (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;,
INVOKEINTERFACE kettle/sample/Store.get (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;,
INVOKEINTERFACE kettle/sample/Greeting.greet (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;,
INVOKEINTERFACE kettle/sample/Greeting.greetLater (Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;,
INVOKESPECIAL kettle/sample/DefaultGreeting.<init> ()V,
INVOKEVIRTUAL kettle/sample/DefaultGreeting.greet (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;,
INVOKEVIRTUAL kettle/sample/Repo.load (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;,
INVOKEVIRTUAL kettle/sample/Repo.loadLater (Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;]
```

**Read on the measured facts:**
- `Greeting.greet`/`greetLater` real descriptor: `(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;` / `(Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`, **`ACC_ABSTRACT` NOT set** (`flags=[]`) on `Greeting.class` itself — a real JVM default method, exactly the shape `SUSPEND-04`'s runtime-backing forwarder mechanism (`ALOAD_THIS`-style direct-root patching, unmodified here) needs.
- **`Greeting$DefaultImpls` IS present** (`DefaultImpls classes: [kettle/sample/Greeting$DefaultImpls]`) — this **corrects 53-RESEARCH.md's "resolved" claim** ("no companion `$DefaultImpls` class emitted"). The planning-time hypothesis (pinned kotlinc's `-jvm-default` default is `enable`, which produces both a real default method AND `DefaultImpls`, per current kotlinlang.org docs) is the one that measured true. This does NOT threaten SC1/SC2/SC4's runtime-backing design: every Scala call site in this fixture (`g.greet("bob")`, `new DefaultGreeting().greet("bob")`) resolved as `INVOKEINTERFACE Greeting.greet` directly — never `DefaultImpls` — and `DefaultGreeting`'s own compiled `greet`/`greetLater`/`plainGreet` are real, synthetic `BRIDGE` methods (kotlinc's own generated forwarders into the default implementation), not something Kettle needs to reproduce.
- `UserDao.count`/`findName`/`deleteAll` and `Store.get`: real `ACC_ABSTRACT` set on the interface, matching SC2's abstract-member shape exactly.
- `Repo.load`: real descriptor `(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`, no `ACC_FINAL` (open, overridable) — `CachedRepo.load` overrides it with the identical descriptor.
- **Every** Scala call site whose member name matched a fixture suspend member resolved (via `resolves`, walking `superName`/`interfaces`) on kotlinc's real class hierarchy. Zero unresolved. `dao.count()` compiled to `INVOKEINTERFACE kettle/sample/UserDao.count`; `r.load("k")` compiled to `INVOKEVIRTUAL kettle/sample/Repo.load` — confirming the exact interface-vs-virtual dispatch shapes SC2/SC4 rely on.
- **Conclusion: the "pure verification, zero new bytecode" premise from RESEARCH.md is CONFIRMED**, not refuted — every Kettle-TASTY-derived Scala descriptor exists, byte-identical, on kotlinc's own compiled class hierarchy for all five fixture shapes.

## Ground-truth divergence

One correction to RESEARCH.md, already described above under "Ground truth measurement": `Greeting$DefaultImpls` IS emitted by the pinned kotlinc toolchain (RESEARCH.md's "Resolved" section claimed it was not). This is a **measured correction, not a blocker** — every Scala call site still resolves directly against the real default method on `Greeting.class`, never against `DefaultImpls`, so SUSPEND_FORWARD's verify-only design against the root class needs no change. No other divergence: every access-flag hypothesis (abstract on interfaces, no-abstract on the default method, non-final on `Repo.load`, non-static everywhere) and every call-site resolution/dispatch-opcode hypothesis measured exactly as expected.

## New verification skips in existing fixtures

None. `:kettle-tasty-emitter:test` (full module) and `:kettle-compiler-plugin:test` (full module, including every Arrow source fixture under `kettle-compiler-plugin/src/test/resources/arrow`) both ran fully green after the `SUSPEND_FORWARD` verification went live — 0 failures, 0 new `"kettle: suspend forwarder ..."` skips anywhere. Re-running Task 1's own ground-truth test with the verification live still shows `out.attribution.runtimeBacking.skipped` empty.

## RED → GREEN record (Task 2, TDD)

**RED** (before any `src/main` change, commit `3dba49e5`): `./gradlew :kettle-tasty-emitter:compileTestKotlin` for the new `ClassMemberSuspendRuntimeBackingTest` failed to compile:
```
e: ClassMemberSuspendRuntimeBackingTest.kt:159:20 Unresolved reference 'verified'.
e: ClassMemberSuspendRuntimeBackingTest.kt:194:27 Unresolved reference 'verified'.
e: ClassMemberSuspendRuntimeBackingTest.kt:272:20 Unresolved reference 'verified'.
```
Confirms `RuntimeBackingPass.Report.verified` did not exist yet — the whole class failed the RED run as a unit (all 8 tests blocked on the same compile error), which the three lines above pin: `the pass verifies a matching real root class...`, `an abstract interface member is verified from its declaration alone`, `a descriptor mismatch is a located skip...`.

**GREEN** (commit `89af48c3`): `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.classfile.ClassMemberSuspendRuntimeBackingTest"` — all 8 tests PASSED. Full `:kettle-tasty-emitter:test` and `:kettle-compiler-plugin:test` also green (see above).

## Decisions Made

- Confirmed the "pure verification, zero new bytecode" premise for SUSPEND-04's runtime backing — direct measurement, not assumed
- Corrected 53-RESEARCH.md's `Greeting$DefaultImpls`-absent claim to `DefaultImpls`-present, with evidence that the correction does not change SUSPEND_FORWARD's design
- `classMemberSuspendForwarder` (new `RuntimeBackingSpec` helper) never filters on `isAbstract`, matching Test 7/2's requirement that an abstract interface suspend member is verified from its declaration alone, exactly like a concrete one

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Task 1's own `repoLoadSite`/`daoCountSite` lookup used a substring match that could double-match**
- **Found during:** Task 1, first test run
- **Issue:** `sites.singleOrNull { it.contains("kettle/sample/Repo.load") }` also matched `Repo.loadLater` (a real substring), so `singleOrNull` returned `null` and failed the assertion — a bug in the test's own lookup, not a real finding about kotlinc/scalac
- **Fix:** Tightened the substring check to `" kettle/sample/Repo.load "` (space-delimited), which cannot match `loadLater`
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt`
- **Verification:** Re-ran the test; it passed with the real, correct `INVOKEVIRTUAL kettle/sample/Repo.load` call site now the single match
- **Committed in:** `e04f79b9` (Task 1 commit; fixed before that commit was made, so the commit already carries the fix)

**2. [Rule 1 - Bug] Task 2's own test fixture `Scala3ClassDef` for `Counter` omitted `classParent`**
- **Found during:** Task 2, GREEN run
- **Issue:** `Scala3ClassDef`'s own init invariant requires exactly one `classParent` for a non-trait class (`isTrait=false, classParent=null` throws `IllegalArgumentException`) — 5 of the 8 new tests hit this on the very first `allFor` call, unrelated to the SUSPEND_FORWARD logic under test
- **Fix:** Added `classParent = Scala3TypeRef.OBJECT` to every `Counter` fixture `Scala3ClassDef` in the new test file
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ClassMemberSuspendRuntimeBackingTest.kt`
- **Verification:** All 8 tests passed after the fix
- **Committed in:** `3dba49e5` (Task 2 test commit; fixed before that commit was made)

---

**Total deviations:** 2 auto-fixed (both Rule 1, both test-fixture bugs found and fixed before their own task's commit — never a `src/main` behavior change)
**Impact on plan:** Both fixes are to the tests' own fixtures/lookups, not to production logic. No scope creep.

## Issues Encountered

None beyond the two auto-fixed test bugs above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `RuntimeBackingKind.SUSPEND_FORWARD` is fully closed: a class/interface's own suspend member (abstract or concrete) gets a verify-only spec, checked against the real root class, observable via `Report.verified`, never a write
- Ground truth for every one of SUSPEND-04's four success-criteria shapes is measured and recorded here for 53-03's own closing gate evidence to cite
- `Greeting$DefaultImpls` correction is now on record — 53-03's gate evidence should cite this SUMMARY rather than 53-RESEARCH.md's own (now-superseded) "Resolved" section on that point
- No blockers. 53-02 (if it exists, per the phase's own wave plan) or 53-03 (closing) can proceed

---
*Phase: 53-suspend-class-interface-members*
*Completed: 2026-09-24*

## Self-Check: PASSED

All 5 claimed files found on disk; all 3 claimed commit hashes (`e04f79b9`, `3dba49e5`, `89af48c3`) found in `git log`.
