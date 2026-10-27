---
phase: 87-default-argument-arbitrary-subset-omission
plan: 02
subsystem: compiler-plugin-tests, testkit-regression
tags: [default-arguments, end-to-end-proof, regression-sweep, arrow, http4k]

# Dependency graph
requires: ["87-01"]
provides:
  - "Real kotlinc -> Kettle -> scalac (-Werror) -> JVM execution proof that an arbitrary non-empty subset
    of a function's, instance method's, and primary constructor's non-trailing defaults -- optionally
    combined with a trailing-suffix drop -- is omittable by name or position"
  - "RED evidence (scalac 'None of the overloaded alternatives' compile error) on the mapper reverted to
    its pre-87-01 state, for both the function/method and constructor paths"
  - "SC2 zero-regression confirmation across every pre-existing default-argument, constructor-default,
    copy()-partial-application, abstract-member-default, and expect/actual-default test"
  - "SC3 confirmation that Arrow's MemoizedDeepRecursiveFunction stays runtime-backed and executes
    correctly under the generalized mapper"
  - "Base-vs-HEAD diagnostic-delta measurement for ArrowConsumerProofTest/Http4kConsumerProofTest/
    FidelityReachProofTest: zero new DEFAULT_ARGUMENT diagnostics, zero new runtime-backing skips,
    byte-identical skip lists"
affects: ["87-03-default-argument-arbitrary-subset-omission"]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Separate per-fixture-shape test constant (MULTI_DROP_FIXTURE_SOURCE / MULTI_CTOR_FIXTURE_SOURCE)
      beside the existing fixtures, each with mixed JVM types on every kept/dropped parameter, following
      the project's own MIXED_FIXTURE_SOURCE precedent"
    - "Reverted-mapper RED confirmation via git checkout <fix-commit>~1 -- <file>, cache clear, targeted
      test run, then git checkout HEAD -- <file> and an empty-diff confirmation, reused identically for
      both the function/method and constructor acceptance suites"

key-files:
  created: []
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultAcceptanceTest.kt

key-decisions:
  - "Used g = 3.toShort instead of a bare g = 3 Short literal in the triple() multi-drop test calls: a bare
    Int literal argument for a Short-typed parameter does not resolve during Scala 3 OVERLOADED-method
    resolution (only the chosen-overload assignment context gets literal narrowing), measured as a real
    'None of the overloaded alternatives... match arguments' compile error even though every candidate's
    shape was otherwise correct. Noted here per the plan's own instruction for this measured case."
  - "ConstructorDefaultAcceptanceTest's class KDoc was left untouched (plan said 'unless needed'): the
    stale leg-naming sentence already present at the phase base is unchanged, and its own
    -PscalaTestVersion=3.8.4 mention count (1) is unchanged by this plan, confirmed via the acceptance
    criteria's own grep count check against the phase base."

patterns-established: []

requirements-completed: []

# Metrics
duration: 42min
completed: 2026-10-17
---

# Phase 87 Plan 02: End-to-End Multi-Omission Proof and Regression Sweep Summary

**Real kotlinc -> Kettle -> scalac (`-Werror`) -> JVM execution proves 87-01's generalized mapper for a
function, an instance method, and a primary constructor, each RED-confirmed on the reverted mapper; SC2's
full regression suite and SC3's Arrow `MemoizedDeepRecursiveFunction` check stay green; base-vs-HEAD
diagnostic delta on Arrow/http4k/fidelity derivations is zero.**

## Performance

- **Duration:** 42 min
- **Started:** 2026-10-17T01:05:00Z (approx, continuing immediately after 87-01)
- **Completed:** 2026-10-17T01:47:00Z (approx)
- **Tasks:** 3
- **Files modified:** 2 test files (production code untouched)

## Phase-base commit

`100ab3c133faf04db64060db56aeae0ddea46e8f` (same phase base as 87-01 -- HEAD immediately before 87-01's
Task 1 commit).

## Accomplishments

- **Function/method path (DefaultArgumentAcceptanceTest):** added `MULTI_DROP_FIXTURE_SOURCE`
  (`multi`/`multiTail`/`triple` functions, `Formatter` instance method) and six new test methods proving,
  on a real JVM: two non-adjacent non-trailing defaults omitted together by name and positionally; a
  non-trailing plus a trailing default omitted together (with an already-shipped trailing-only sibling
  regression-checked in the same test); three non-trailing defaults omitted together and any two of them;
  two non-adjacent defaults omitted on a real instance method; and the new fixture's full-arity call.
- **Constructor path (ConstructorDefaultAcceptanceTest):** gave `fixture`/`run` an optional trailing
  `fixtureSource` parameter (default-preserving, mirroring the function-path harness) and added
  `MULTI_CTOR_FIXTURE_SOURCE` (`Multi`, `Tail` classes) with two new test methods proving: two non-adjacent
  non-trailing defaulted constructor parameters omitted together by name and positionally, and a
  non-trailing plus trailing defaulted constructor parameter omitted together (with a full-arity
  regression).
- **RED confirmed, both suites:** reverted `KotlinToScala3Mapper.kt` to `ecee5f7f~1` (the commit
  immediately before 87-01's first `feat` commit, i.e. the 87-01 RED-pin state), cleared the consumer
  cache, and re-ran. Every new multi-omission test method failed with scalac's real `[E134] ... None of the
  overloaded alternatives ... match arguments` compile error; every pre-existing single-drop/full-arity
  case stayed green. Restored the mapper with `git checkout HEAD --`, confirmed `git diff`/`git diff
  --cached` on `*/src/main/*` were both empty, cleared the cache, and re-ran GREEN -- both suites fully
  passing again.
- **SC2 zero-regression sweep:** `:kettle-compiler-plugin:test` targeted at
  `DefaultArgument*`/`ConstructorDefault*`/`CopyPartialApplicationAcceptanceTest`/`AbstractMemberDefault*`/
  `ExpectActualDefault*` (which also pulled in the ground-truth and collision suites via the wildcard) --
  `BUILD SUCCESSFUL`, zero failures. `:kettle-tasty-emitter:test` targeted at
  `*DefaultForwarder*`/`*CtorDefault*`/`CaseClassRuntimeBackingTest`/`RuntimeBackingSpecTest`/
  `ModuleFacadeRuntimeBackingTest` -- `BUILD SUCCESSFUL`.
- **SC3 Arrow regression:** `ArrowConsumerProofTest` -- `BUILD SUCCESSFUL`, 15/15 tests passing (JUnit
  XML). `MemoizedDeepRecursiveFunction` skips: `[]` (empty) both before and after this plan's changes; the
  real Scala consumer call still executes and doubles 21 to 42 on a real JVM. This is a pure regression
  check of the unchanged single-default-index path (`MemoizedDeepRecursiveFunction` has exactly one default
  parameter), not new-feature evidence.
- **Real-library diagnostic re-measurement:** ran `ArrowConsumerProofTest` +
  `Http4kConsumerProofTest` + `FidelityReachProofTest` (`-i`, teed) on HEAD, then identically in a disposable
  detached worktree at the phase base. Both runs: `BUILD SUCCESSFUL`, identical test counts (15 / 14 / 15,
  zero failures each). Zero `"default argument; tracked as"` lines appeared in either run (neither
  suite's own code path exercises that mapper-level refusal diagnostic). The one unconditionally-printed
  `runtimeBacking.skipped` list (from `ArrowConsumerProofTest`'s full-derivation diagnostic test) and the
  one unconditionally-printed `runtimeBacking.skipped`/`frontEndDiagnostics` pair (from
  `FidelityReachProofTest`'s whole-fixture-derive test) are **byte-identical** between base and HEAD: the
  same 8-entry Arrow skip list (all pre-existing `kotlin.Result`-direct-position entries, Phase 88's own
  scope, zero `DEFAULT_ARGUMENT`-caused entries) and the same 2-entry unrelated `DELEGATION`
  `frontEndDiagnostics` pair with an empty skip list. No new skip entry and no new `DEFAULT_ARGUMENT`
  diagnostic appeared anywhere.

## Task Commits

1. **Task 1: function/method multi-omission, RED-confirmed** - `b02b24a1` (test)
2. **Task 2: constructor multi-omission, RED-confirmed** - `23a40cc2` (test)
3. **Task 3: SC2/SC3 sweep, diagnostic re-measurement, SUMMARY** - (this commit)

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt` --
  `MULTI_DROP_FIXTURE_SOURCE` constant; six new `@Test` methods; corrected class KDoc (removed the
  now-false "exactly one non-trailing parameter" / "arbitrary-subset omission ... deferred" statements).
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultAcceptanceTest.kt` --
  `fixture`/`run` given an optional trailing `fixtureSource` parameter (default-preserving);
  `MULTI_CTOR_FIXTURE_SOURCE` constant; two new `@Test` methods.

No production source file was touched by this plan. `git diff --stat
100ab3c133faf04db64060db56aeae0ddea46e8f..HEAD -- '*/src/main/*'` still lists only
`KotlinToScala3Mapper.kt` (the 87-01 change).

## Decisions Made

1. **`g = 3.toShort` over a bare `g = 3` literal.** Measured: scalac's overload resolution for the `two`
   drop case of `triple(...)` (`triple(a = 1, b = false, c = "x", e = 2L, g = 3)`) failed with "None of the
   overloaded alternatives... match arguments" even though a named-parameter-exact candidate
   `(a: Int, b: Boolean, c: String, e: Long, g: Short)` existed -- Scala 3's numeric-literal narrowing
   (Int literal -> Short) does not apply while still disambiguating among several overloaded candidates
   with different arities. Switched both `triple(...)` calls (three-drop and two-drop) to `g =
   3.toShort` for consistency; both then compiled and executed correctly. This was explicitly anticipated
   and permitted by the plan's own `<behavior>` text for Task 1.
2. **Harness change scoped to the minimum.** `ConstructorDefaultAcceptanceTest.fixture`/`run` gained only
   an optional trailing `fixtureSource: String = FIXTURE_SOURCE` parameter, identical in shape to
   `DefaultArgumentAcceptanceTest`'s own existing `run(..., fixtureSource)`. Every existing call site is
   byte-identical (confirmed via `git diff`, the only removed lines are the two old unparameterized
   signatures being replaced by the new parameterized ones).
3. **Did not edit `ConstructorDefaultAcceptanceTest`'s class KDoc.** The plan allowed this ("unless
   needed"); no new fact needed correcting there, so it was left untouched. Its pre-existing
   `-PscalaTestVersion=3.8.4` mention count (1) is unchanged from the phase base, satisfying the acceptance
   criterion's "not greater than at the phase base" check without this plan needing to touch it.

## Deviations from Plan

None beyond the two measured items explicitly named and pre-authorized by the plan's own `<behavior>`/
`<action>` text (the `.toShort` literal fix, and the `two`-case ambiguity being a resolvable scalac literal
quirk rather than a mapper defect). No architectural change, no production-code edit, no scope-guard
violation.

### Auto-fixed Issues

None under Rules 1-3 -- the only "fix" applied (the `.toShort` literal) was a test-fixture-authoring
correction explicitly pre-authorized by the plan text, not a bug in Kettle's own code.

## Issues Encountered

None. Both acceptance suites reached GREEN on the very first run after the `.toShort` correction (one
iteration needed, scoped entirely to the new test file's own Scala consumer source strings). The RED
confirmation procedure (revert mapper -> clear cache -> run -> restore -> clear cache -> run) worked
identically for both suites with no surprises.

## RED Evidence

**Function/method path** (`ecee5f7f~1`, cache cleared):

```
DefaultArgumentAcceptanceTest > two non-adjacent non-trailing defaults can be omitted together by name(Path) FAILED
DefaultArgumentAcceptanceTest > two non-adjacent non-trailing defaults can be omitted together positionally(Path) FAILED
DefaultArgumentAcceptanceTest > a non-trailing and a trailing default can be omitted in the same call(Path) FAILED
DefaultArgumentAcceptanceTest > three non-trailing defaults can be omitted together, and any two of them(Path) FAILED
DefaultArgumentAcceptanceTest > an instance method omits two non-adjacent defaults by name on a real instance(Path) FAILED
```

Representative failure text (`MultiDropNamed`, `multi(a = 1, c = "x", e = 9L)`):

```
org.opentest4j.AssertionFailedError: consumer compilation against Kettle TASTY failed:
-- [E134] Type Error: .../MultiDropNamed.scala:4:34
4 |  def run: String = kettle.sample.multi(a = 1, c = "x", e = 9L)
  |                    ^^^^^^^^^^^^^^^^^^^
  |None of the overloaded alternatives of method multi in package kettle.sample with types
  | (a: Int, b: Boolean, c: String, e: Long): String
  | (a2: Int, c2: String, d: Double, e2: Long): String
  | (a3: Int, b2: Boolean, c3: String, d2: Double, e3: Long): String
  |match arguments ((1 : Int), ("x" : String), (9L : Long))
```

The existing full-arity and single-drop cases all stayed `PASSED` on the same reverted-mapper run.

**Constructor path** (identical `ecee5f7f~1` revert, cache cleared):

```
ConstructorDefaultAcceptanceTest > two non-adjacent non-trailing defaulted constructor parameters can be omitted together(Path) FAILED
ConstructorDefaultAcceptanceTest > a non-trailing and a trailing defaulted constructor parameter can be omitted together(Path) FAILED
```

Representative failure text (`CtorMultiDropNamed`, `new Multi(a = 1, c = "x", e = 9L)`):

```
org.opentest4j.AssertionFailedError: consumer compilation against Kettle TASTY failed:
-- [E134] Type Error: .../CtorMultiDropNamed.scala:4:24
4 |  def run: String = new kettle.sample.Multi(a = 1, c = "x", e = 9L).render()
  |                        ^^^^^^^^^^^^^^^^^^^
  |None of the overloaded alternatives of constructor Multi in class Multi with types
  | (a: Int, b: Boolean, c: String, e: Long): kettle.sample.Multi
  | (a2: Int, c2: String, d: Double, e2: Long): kettle.sample.Multi
  | (a3: Int, b2: Boolean, c3: String, d2: Double, e3: Long): kettle.sample.Multi
  |match arguments ((1 : Int), ("x" : String), (9L : Long))
```

The existing full-arity and single-non-trailing-drop cases (`Middle(1, 3)` / `Middle(a = 1, c = 3)`) all
stayed `PASSED` on the same reverted-mapper run.

Both reverts were restored with `git checkout HEAD -- kettle-mapper/.../KotlinToScala3Mapper.kt`; `git diff
-- '*/src/main/*'` and `git diff --cached -- '*/src/main/*'` were both confirmed empty before the final
GREEN re-run each time.

## SC2 Regression Sweep (verbatim command outcomes)

```
rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-compiler-plugin:test \
  --tests "dev.kettle.plugin.DefaultArgument*" --tests "dev.kettle.plugin.ConstructorDefault*" \
  --tests "dev.kettle.plugin.CopyPartialApplicationAcceptanceTest" \
  --tests "dev.kettle.plugin.AbstractMemberDefault*" --tests "dev.kettle.plugin.ExpectActualDefault*" \
  --rerun --continue
=> BUILD SUCCESSFUL in 2m 39s, 0 FAILED
```

```
./gradlew :kettle-tasty-emitter:test --tests "*DefaultForwarder*" --tests "*CtorDefault*" \
  --tests "dev.kettle.emitter.CaseClassRuntimeBackingTest" --tests "dev.kettle.emitter.RuntimeBackingSpecTest" \
  --tests "dev.kettle.emitter.ModuleFacadeRuntimeBackingTest" --rerun --continue
=> BUILD SUCCESSFUL in 7s
```

Every pre-existing default-argument, constructor-default, `copy()` partial-application,
abstract-member-default, and expect/actual-default test (including the `clash`/`Clash` collision tripwires
updated by 87-01 itself) passed, together with every new 87-02 test method above.

## SC3: Arrow MemoizedDeepRecursiveFunction (pure regression check)

```
rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test \
  --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest" --rerun -i
=> BUILD SUCCESSFUL in 44s; JUnit XML: tests="15" skipped="0" failures="0" errors="0"
```

`[ArrowConsumerProofTest] MemoizedDeepRecursiveFunction skips on Scala 3.9.0: []` -- both
`MemoizedDeepRecursiveFunction` methods (`... is runtime-backed, not skipped` and `... executes on a real
JVM`, which doubles 21 to 42 through a real forwarder) passed. `MemoizedDeepRecursiveFunction` carries
exactly one default parameter (`cache`), so this exercises the unchanged single-index enumeration path --
stated here as a regression confirmation, not as evidence of the new multi-drop feature.

## Real-Library Diagnostic Delta (base vs. HEAD)

Ran `ArrowConsumerProofTest` + `Http4kConsumerProofTest` + `FidelityReachProofTest` (`-i`, teed to a log)
twice: once on HEAD, once in a disposable detached worktree
(`git worktree add --detach /private/tmp/claude-501/kettle-87-base 100ab3c133faf04db64060db56aeae0ddea46e8f`)
at the phase base. Both: `BUILD SUCCESSFUL`.

| Suite | Base (tests/failures) | HEAD (tests/failures) |
|---|---|---|
| ArrowConsumerProofTest | 15 / 0 | 15 / 0 |
| Http4kConsumerProofTest | 14 / 0 | 14 / 0 |
| FidelityReachProofTest | 15 / 0 | 15 / 0 |

`grep -h "default argument; tracked as" <log> | sort -u` on both logs: **empty on both** -- neither suite's
own exercised code paths hit the mapper's located `DEFAULT_ARGUMENT`-tracked refusal diagnostic.

The one unconditionally-printed Arrow full-derivation skip list (`ArrowConsumerProofTest`'s diagnostic
test) is **byte-identical** between base and HEAD -- the same 8 pre-existing entries, all naming
`kotlin.Result`-direct-position call sites (`Result$package$.flatMap`, `RaiseKt$package$.result`/
`toResult` x2, `RaiseContextualKt$package$.result`/`bind`, each already attributed to the Phase 88 scope,
zero `DEFAULT_ARGUMENT`-caused entries). The one unconditionally-printed `FidelityReachProofTest`
whole-fixture-derive pair (`frontEndDiagnostics`/`runtimeBacking.skipped`) is likewise byte-identical: the
same 2 unrelated `DELEGATION`-reason `MetadataDiagnostic`s (`get`, `of` -- `ReachSurface.kt`, unrelated to
default arguments) and an empty skip list, on both base and HEAD.

`Http4kConsumerProofTest` does not unconditionally print its full `d.skipped` list to stdout (its own
targeted filters for `Query`/`Path`/`routes`-mentioning skip entries are asserted empty on both runs, and
the suite passed identically on both base and HEAD) -- noted here as the evidence channel used for that
suite, per the plan's own instruction to state the channel when a suite does not print full diagnostics
unconditionally.

**Conclusion: zero new `DEFAULT_ARGUMENT` diagnostics, zero new runtime-backing skips, across all three
real-library suites.** This is a pure generalization of the mapper's existing enumeration policy, not a
behavior change for any already-shipped shape.

`git worktree list` after cleanup: only the main checkout remains.

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- SC1 (real end-to-end multi-parameter omission for a function, instance method, and primary constructor),
  SC2 (zero regression), and SC3 (Arrow `MemoizedDeepRecursiveFunction`) are all proven. **What still does
  NOT hold after this plan:** `docs/FEATURE_PARITY.md` and `docs/SUPPORT.md` still describe the old
  single-non-trailing-drop restriction, and `DEFARG-06` is still `Pending`. Both are owned by **87-03**,
  the closing plan.
- `DEFARG-06` is left **Pending** in `REQUIREMENTS.md`, confirmed unchanged below (per this plan's own
  standing instruction -- interim plan, not the closing plan).

## Self-Check

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt`: FOUND
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultAcceptanceTest.kt`: FOUND
- Commit `b02b24a1`: FOUND
- Commit `23a40cc2`: FOUND
- `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgumentAcceptanceTest" --rerun`: BUILD SUCCESSFUL
- `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.ConstructorDefaultAcceptanceTest" --rerun`: BUILD SUCCESSFUL
- `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest" --rerun`: BUILD SUCCESSFUL, 15/15
- `git diff --stat 100ab3c1..HEAD -- '*/src/main/*'`: exactly `KotlinToScala3Mapper.kt`
- `grep -n "| DEFARG-06 | Phase 87 | Pending |" .planning/REQUIREMENTS.md`: 1 line (unchanged)
- `git worktree list`: only the main checkout

## Self-Check: PASSED

---
*Phase: 87-default-argument-arbitrary-subset-omission*
*Completed: 2026-10-17*
