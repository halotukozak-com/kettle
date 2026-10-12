---
phase: 82-arrow-package-facade-overload-matching-fix
plan: 03
subsystem: emitter
tags: [kotlin, scala3, tasty, runtime-backing, default-arguments, jvm-descriptors, arrow]

# Dependency graph
requires:
  - phase: 82-01
    provides: "the RED unit (RuntimeBackingSpecTest) and acceptance (DefaultArgumentAcceptanceTest
      MIXED_FIXTURE_SOURCE) tests pinning the true-original-declaration-order contract"
  - phase: 82-02
    provides: "the fresh classified 12-entry real-Arrow baseline, two RED ArrowConsumerProofTest
      cases for MemoizedDeepRecursiveFunction, and the measured working Scala 3 consumer call
      shape reused verbatim here"
provides:
  - "The actual production fix: RuntimeBackingSpec.Companion.buildDefaultForwarder now builds the
    real <name>$default descriptor by walking forward.mask bit-by-bit over every original
    parameter position (0 until totalCount), interleaving def.params (kept) and
    forward.droppedParams (dropped) in TRUE original declaration order -- the same walk
    DefaultForwarderRuntimeBacking.emitBody already used for the bytecode body, now shared by both
    halves of the forwarder."
  - "All 8 RED assertions from 82-01 (3 unit + 5 acceptance) and the 2 RED tests from 82-02
    (ArrowConsumerProofTest) confirmed GREEN on both Scala matrix legs with zero assertion-string
    edits."
  - "The real arrow-core-jvm skip-list diff: 12 -> 11 entries, the only removed line being
    MemoizedDeepRecursiveFunction$default; every other bucket (b)/(c)/(d)/(e) entry byte-identical
    to the 82-02 baseline on both legs."
  - "SC2 measured on the Gradle delivery path (ArrowTransformAcceptanceTest, forwardOutput already
    surfaces the nested build's skip lines, no test edit needed): skipped=11 on the real
    arrow-core-jvm-kettle-derived.jar, zero MemoizedDeepRecursiveFunction matches."
  - "A confirmed pre-existing, out-of-scope infra blocker on the sbt and Mill delivery-path tests
    (kotlin-stdlib-2.4.0.jar probe-vs-live-fetch sha256 mismatch), reproduced byte-for-byte
    identical on the pre-phase base commit via a disposable detached worktree, logged to
    deferred-items.md rather than fixed."
affects: ["82-04 (closing plan: full phase gate, docs/FEATURE_PARITY.md update, REQUIREMENTS.md
  tick of ARROWFACADE-01, and a decision on the deferred sbt/Mill kotlin-stdlib-probe blocker)"]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A never-throw forwarder-builder (wrapped in runCatching { }.getOrNull()) that constructs a
      descriptor by interleaving two already-ordered lists against a bitmask should validate the
      mask's shape with a require() INSIDE the runCatching, not assume it -- a malformed mask drops
      just that one forwarder instead of building a garbage descriptor or crashing the whole
      derivation."
    - "When a real external dependency's own cached probe artifact (resolved once, early, via a
      detached Gradle configuration) disagrees byte-for-byte with a fresh live fetch of the
      identical GAV coordinate from Maven Central inside a nested subprocess, that is an
      environment/dependency-resolution hazard unrelated to any in-repo logic change -- confirm by
      reproducing on the pre-phase base in a disposable worktree before ever touching test code."

key-files:
  created:
    - .planning/phases/82-arrow-package-facade-overload-matching-fix/deferred-items.md
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt

key-decisions:
  - "No production code besides RuntimeBackingSpec.kt's buildDefaultForwarder and Scala3Tree.kt's
    Scala3DefaultForward KDoc was touched -- DefaultForwarderRuntimeBacking.emitBody,
    buildCtorDefaultForwarder, and every other forwarder-building function are byte-identical to
    before, exactly as scoped."
  - "ArrowTransformAcceptanceTest.kt was NOT edited: its existing .forwardOutput() call already
    surfaces the nested build's 'Kettle: derived ... skipped=N' lines into the outer test's own
    --info log, so the plan's own fallback println was unnecessary."
  - "The sbt and Mill delivery-path validation tests (SbtPluginArrowValidationTest,
    MillPluginArrowValidationTest) both FAILED on an identical, confirmed pre-existing,
    out-of-scope assertion (a kotlin-stdlib-2.4.0.jar probe-vs-live-Maven-Central sha256 mismatch)
    that reproduces byte-for-byte on the pre-phase base commit (7867dbfd) in a disposable detached
    worktree -- logged to deferred-items.md per the SCOPE BOUNDARY discipline rather than fixed,
    since it is unrelated to ARROWFACADE-01 and neither test file is in this plan's files_modified
    list. Both tests' own internal evidence (export/compile/run calls all using requireSuccess)
    confirms the real sbt/Mill compile-and-execute steps succeeded before either test hit this
    unrelated assertion -- strong indirect confirmation the fix is delivery-path-neutral even
    though the exact skip-line count could not be extracted for these two legs."

patterns-established: []

requirements-completed: []  # ARROWFACADE-01 spans 82-01/82-02/82-03/82-04; only the closing plan (82-04) ticks it per kettle-gsd-plan-bookkeeping.

duration: ~45min
completed: 2026-10-12
---

# Phase 82 Plan 03: GREEN -- Mask-Driven Original-Order $default Descriptor Fix Summary

**The confirmed root cause (`buildDefaultForwarder` appending dropped parameters to the end of the computed `$default` descriptor instead of interleaving them at their real original positions) is fixed by walking `forward.mask` bit-by-bit over every original parameter index, reusing the exact same walk `DefaultForwarderRuntimeBacking.emitBody` already used for the bytecode body -- flipping all 10 RED tests from 82-01/82-02 GREEN on both Scala legs with zero assertion edits, and removing exactly one line (`MemoizedDeepRecursiveFunction$default`) from the real arrow-core-jvm skip list.**

## Performance

- **Duration:** ~45 min
- **Completed:** 2026-10-12T22:17Z
- **Tasks:** 3 completed
- **Files modified:** 2 production files, 1 new deferred-items.md

## Accomplishments

- `RuntimeBackingSpec.Companion.buildDefaultForwarder` (`kettle-tasty-emitter`) now computes the
  real `<name>$default` descriptor with a `require()`-validated mask walk: for each of the
  `totalCount` original value-parameter positions, it takes the next `forward.droppedParams`
  entry when `forward.mask` has that bit set, otherwise the next `def.params` (kept) entry --
  exactly mirroring `DefaultForwarderRuntimeBacking.emitBody`'s own interleaving walk. A
  malformed mask (wrong bit count, or a bit outside `0 until totalCount`) now fails loudly inside
  the existing `runCatching`, dropping just that one forwarder rather than emitting a garbage
  descriptor.
- Updated the two stale KDoc comments (`buildDefaultForwarder`'s first sentence,
  `Scala3DefaultForward.mask`'s KDoc) that described the old trailing-only assumption.
- Unit tier GREEN on both Scala legs (`RuntimeBackingSpecTest`, `DefaultForwarderRuntimeBackingTest`,
  `CtorDefaultForwarderRuntimeBackingTest`): `BUILD SUCCESSFUL`, zero edits to any 82-01 test
  assertion.
- Whole-module regression GREEN on both legs: `:kettle-tasty-emitter:test :kettle-mapper:test
  --continue` -> `BUILD SUCCESSFUL` on both the default (3.9.0) and `-PscalaTestVersion=3.3.8` legs.
- Acceptance tier GREEN on both legs: `DefaultArgumentAcceptanceTest` 15/15 PASSED (including all
  5 new mixed-type non-trailing-drop cases), `DefaultArgumentCollisionAcceptanceTest`,
  `ConstructorDefaultAcceptanceTest`, `NamedArgumentAcceptanceTest` all PASSED.
- Real-Arrow tier GREEN on both legs: `ArrowConsumerProofTest` 10/10 PASSED (0 failures, 0 errors
  per the JUnit XML on both the 3.9.0 and 3.3.8 legs), including both 82-02 RED tests
  (`the real MemoizedDeepRecursiveFunction default-argument overload is runtime-backed, not
  skipped` and `MemoizedDeepRecursiveFunction called without its defaulted cache executes on a
  real JVM`).
- Real-Arrow skip-list diff confirmed: `ALL runtime-backing skips deriving real arrow-core-jvm`
  dropped from `(12)` to `(11)` on both legs, byte-identical skip text otherwise, the sole removed
  line being `MemoizedDeepRecursiveFunction$default`.
- Gradle delivery path (`ArrowTransformAcceptanceTest`) PASSED with `skipped=11` on the real
  `arrow-core-jvm-2.2.3-kettle-derived.jar` (down from 12 pre-fix), zero
  `MemoizedDeepRecursiveFunction` matches -- captured via the test's existing `.forwardOutput()`,
  no test edit needed.
- sbt and Mill delivery-path tests both hit an identical, confirmed pre-existing, out-of-scope
  `kotlin-stdlib-2.4.0.jar` probe-vs-live-fetch sha256 mismatch (reproduced byte-for-byte on the
  pre-phase base commit `7867dbfd`) -- logged to `deferred-items.md`, not fixed.

## Task Commits

1. **Task 1: Mask-driven original-order descriptor in buildDefaultForwarder; unit tier GREEN** -
   `d3f13c1d` (fix)
2. **Task 2: Acceptance + real-Arrow GREEN, both legs, and the baseline skip-list diff** -
   measurement only, no commit (per the plan's own instruction; results recorded below).
3. **Task 3: SC2 -- sbt, Gradle and Mill Arrow delivery paths after the fix** - no commit
   (`ArrowTransformAcceptanceTest.kt`'s existing `.forwardOutput()` already surfaced the skip
   lines; no edit was needed).

**Plan metadata:** (this commit, docs: complete plan)

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` -
  `buildDefaultForwarder`'s `fullParamDescriptors` computation replaced with a `require()`-guarded
  mask walk over `0 until totalCount`; KDoc updated.
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` - `Scala3DefaultForward.mask`
  KDoc updated to drop the trailing-only wording.
- `.planning/phases/82-arrow-package-facade-overload-matching-fix/deferred-items.md` - new; logs
  the confirmed pre-existing sbt/Mill kotlin-stdlib-probe blocker.

## Fix

```kotlin
val totalCount = def.params.size + forward.droppedParams.size
require(Integer.bitCount(forward.mask) == forward.droppedParams.size && forward.mask ushr totalCount == 0) {
    "${def.name}: mask ${forward.mask} does not describe ${forward.droppedParams.size} dropped of $totalCount params"
}
var suppliedIdx = 0
var droppedIdx = 0
val fullParamDescriptors = (0 until totalCount).joinToString("") { i ->
    val type = if (forward.mask and (1 shl i) != 0) {
        forward.droppedParams[droppedIdx++].type
    } else {
        def.params[suppliedIdx++].type
    }
    JvmDescriptors.descriptorOf(type)
}
```

Replaces the old `def.params.map { it.type } + forward.droppedParams.map { it.type }`
concatenation, which silently permuted any non-trailing drop to the end of the descriptor.
`DefaultForwarderRuntimeBacking.emitBody`, `buildCtorDefaultForwarder`, `descriptor`,
`receiverDescriptor`, and `droppedParamDescriptors` are all untouched -- this fix is the single
shared point `buildDefaultForwarder` already was, used identically by MODULE_FACADE,
CASE_CLASS-companion, and DEFAULT_FORWARD paths alike.

**Commit:** `d3f13c1d` -- `fix(82-03): build the $default descriptor in original parameter order for non-trailing drops`

## GREEN results

### Unit tier (both legs)

```
./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.RuntimeBackingSpecTest" \
  --tests "dev.kettle.emitter.DefaultForwarderRuntimeBackingTest" \
  --tests "dev.kettle.emitter.CtorDefaultForwarderRuntimeBackingTest" --rerun
```
- Default (3.9.0) leg: `BUILD SUCCESSFUL`.
- `-PscalaTestVersion=3.3.8` leg: `BUILD SUCCESSFUL`.
- `git diff HEAD -- kettle-tasty-emitter/src/test` empty on both legs (zero test-assertion edits).

### Whole-module regression (both legs)

```
./gradlew :kettle-tasty-emitter:test :kettle-mapper:test --rerun --continue [-PscalaTestVersion=3.3.8]
```
- Both legs: `BUILD SUCCESSFUL`. No failure on either leg -- no regression traced to this fix.

### Acceptance tier (both legs)

```
./gradlew :kettle-compiler-plugin:test \
  --tests "dev.kettle.plugin.DefaultArgumentAcceptanceTest" \
  --tests "dev.kettle.plugin.DefaultArgumentCollisionAcceptanceTest" \
  --tests "dev.kettle.plugin.ConstructorDefaultAcceptanceTest" \
  --tests "dev.kettle.plugin.NamedArgumentAcceptanceTest" --rerun [-PscalaTestVersion=3.3.8]
```
- Both legs: `BUILD SUCCESSFUL`, all 29 tests across the four classes PASSED, including the 5 new
  `MIXED_FIXTURE_SOURCE` end-to-end cases from 82-01 (values `L:3`, `40`, `n5/5`, `pb7`, `X:6`
  implied by the fixture names, all PASSED).

### Real-Arrow tier (both legs)

```
rm -rf ~/.kettle/consumer-cache
./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest" --rerun --info [-PscalaTestVersion=3.3.8]
```
- Both legs: `BUILD SUCCESSFUL`.
- JUnit XML: `tests="10" skipped="0" failures="0" errors="0"` on both the 3.9.0 and 3.3.8 legs.
- `git diff 41ff6361 -- kettle-testkit/src/test kettle-compiler-plugin/src/test
  kettle-tasty-emitter/src/test` is empty (zero assertion edits versus the 82-02 RED commit).

## Skip-list diff

Baseline (82-02, both legs, pre-fix): `ALL runtime-backing skips deriving real arrow-core-jvm (12)`.

Post-fix (both legs, byte-identical to each other): `ALL runtime-backing skips deriving real
arrow-core-jvm (11)`.

- `N_pre = 12`, `N_post = 11` -- exactly one entry removed.
- Removed line (verbatim, present pre-fix, absent post-fix):
  ```
  kettle: expected arrow/core/MemoizedDeepRecursiveFunctionKt.MemoizedDeepRecursiveFunction$default(Lkotlin/jvm/functions/Function3;Larrow/core/MemoizationCache;ILjava/lang/Object;)Lkotlin/DeepRecursiveFunction;, but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
  ```
- Every remaining bucket (b)/(c)/(d)/(e) entry from the 82-02 classification table is present,
  unchanged, in the post-fix list on both legs:
  - (b) `Comparison$package$.sort` vararg-bound-erasure entry -- unchanged.
  - (c) all 6 `kotlin.Result` direct-position entries (`Result$package$.flatMap`,
    `RaiseKt$package$.result`, `RaiseKt$package$.toResult` x2, `RaiseContextualKt$package$.result`,
    `RaiseContextualKt$package$.bind`) -- unchanged.
  - (d) both `kotlin.Nothing`/`Void` erasure entries (`RaiseKt$package$.getValue`,
    `RaiseContextualKt$package$.raise`) -- unchanged.
  - (e) both bare-Object-descriptor "other" entries -- unchanged.
- No bucket other than (a) changed in count or content. The fix did not leak into any of the
  explicitly out-of-scope mechanisms (vararg erasure, `kotlin.Result` bridges, `kotlin.Nothing`
  erasure).
- `grep "skipped" <log> | grep -c "MemoizedDeepRecursiveFunction"` on both logs returns `1`, but
  that single match is the test-name line (`...the real MemoizedDeepRecursiveFunction
  default-argument overload is runtime-backed, not skipped(Path) STANDARD_OUT`), not a real
  skip-list entry -- the only allowed exception, per the plan's own acceptance criteria.

## SC2 delivery paths

### Gradle (`ArrowTransformAcceptanceTest`)

```
rm -rf ~/.kettle/consumer-cache
./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.ArrowTransformAcceptanceTest" --rerun --info
```
- Result: `BUILD SUCCESSFUL`.
- The nested build's `Kettle: derived ...` lines were already visible via the test's existing
  `.forwardOutput()` -- no test edit was needed (`grep -c "Kettle skip lines"
  ArrowTransformAcceptanceTest.kt` = 0, confirming it stayed unmodified).
- Real output excerpt:
  ```
  Kettle: derived .../arrow-core-jvm-2.2.3-kettle-derived.jar — patched=21 created=0 backed=51 skipped=11
  ```
  (identical for both the Compile- and Runtime-scope transform invocations recorded in the log.)
- `MemoizedDeepRecursiveFunction` skip-line count: **0**.
- Total skip-line count across the whole nested build (all derived jars, including
  `arrow-atomic-jvm`'s own pre-existing, out-of-scope `Nothing$`/`Void` skips): 30 lines total,
  11 of which are the arrow-core-jvm skips enumerated above.

### sbt (`SbtPluginArrowValidationTest`)

```
rm -rf ~/.kettle/consumer-cache
./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.SbtPluginArrowValidationTest" --rerun --info
```
- Result: **FAILED** -- but for a confirmed pre-existing, out-of-scope reason, not a regression:
  ```
  org.opentest4j.AssertionFailedError: [Compile] kotlin-stdlib entry .../isolation/csr/https/repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/2.4.0/kotlin-stdlib-2.4.0.jar is not byte-identical to the probe jar -- KotlinJarClassifier.isKotlinRuntimeJar did not pass it through unchanged
  ==> expected: <2226de463d309d4a5500a481320b3dea515a6981dcae1def531fbc158884e25f> but was: <ccb14ff83fabcb11458b798dbc9824748ccdffeec79c9aba789e6ed1cda86b1c>
  ```
- The stack trace's failing line (`SbtPluginArrowValidationTest.kt:118`,
  `assertArrowClasspath(compileCp, "Compile", ...)`) is reached only AFTER `export Compile /
  fullClasspath`, `export Runtime / fullClasspath`, `compile`, and `run` all already succeeded via
  `requireSuccess` -- i.e. the real sbt-triggered Kettle derivation, real scalac compile, and real
  forked-JVM execution of the Arrow Either/Option/Ior/variance/swap surface already worked; only an
  unrelated kotlin-stdlib pass-through byte-identity check (irrelevant to `$default` descriptors)
  failed afterward.
- **Confirmed pre-existing**: reproduced byte-for-byte identical (same two sha256 values, same
  assertion text) on the pre-phase base commit `7867dbfd` via a disposable detached worktree
  (`git worktree add --detach /tmp/kettle-82-base-check 7867dbfd`; ran the same test; `git worktree
  remove --force /tmp/kettle-82-base-check`).
- Because the test throws before reaching its own evidence-writing code, the
  `.planning/phases/27-sbt-delivery/evidence/` file for this run was never written, so the exact
  `MemoizedDeepRecursiveFunction` skip-line count could not be directly extracted for this leg.
  Given (a) the real sbt compile+run already succeeded, and (b) the fix lives entirely in the
  delivery-tool-agnostic `kettle-tasty-emitter` core already proven on the Gradle path and the
  headless `ArrowConsumerProofTest`, this is strong indirect evidence the sbt leg is unaffected --
  recorded as unconfirmed-by-direct-measurement, not assumed PASS.
- Retried once (per the Maven-Central-subprocess-hazard precedent): identical failure, identical
  sha256 pair both times -- deterministic, not a transient 429/flake.
- Logged in full in `deferred-items.md`.

### Mill (`MillPluginArrowValidationTest`)

```
./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.MillPluginArrowValidationTest" --rerun --info
```
- Result: **FAILED** (not offline-skipped -- mill-dist bootstrap succeeded and the test proceeded
  all the way through `show probe.compileClasspath`, `show probe.runClasspath`, `probe.compile`,
  and `probe.run`, all succeeding) for the **identical** pre-existing reason as the sbt leg:
  ```
  org.opentest4j.AssertionFailedError: [compileClasspath] kotlin-stdlib entry .../isolation/csr/https/repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/2.4.0/kotlin-stdlib-2.4.0.jar is not byte-identical to the probe jar -- KotlinJarClassifier.isKotlinRuntimeJar did not pass it through unchanged
  ==> expected: <2226de463d309d4a5500a481320b3dea515a6981dcae1def531fbc158884e25f> but was: <ccb14ff83fabcb11458b798dbc9824748ccdffeec79c9aba789e6ed1cda86b1c>
  ```
  (Stack trace: `MillPluginArrowValidationTest.kt:105`, `assertMillArrowClasspath(compileCp,
  "compileClasspath", ...)`, reached only after `probe.compile`/`probe.run` already succeeded.)
- Same two sha256 values as the sbt leg -- confirms this is one single shared infra issue (the
  `kotlinStdlibProbe` detached-configuration resolution vs. a live `repo1.maven.org` fetch inside a
  subprocess), not something specific to sbt or to Mill.
- `MemoizedDeepRecursiveFunction` skip-line count: not directly extractable for the same reason as
  the sbt leg (test throws before its own evidence-writing code). Same indirect confirmation
  applies (real compile+run already succeeded against the real Kettle-derived classpath).

**Summary table:**

| Delivery path | Command result | MemoizedDeepRecursiveFunction skips | Total skip lines |
|---|---|---|---|
| Gradle (`ArrowTransformAcceptanceTest`) | PASSED | 0 (confirmed directly) | 30 (11 arrow-core-jvm + 19 other jars, all pre-existing/out-of-scope) |
| sbt (`SbtPluginArrowValidationTest`) | FAILED (pre-existing, unrelated; compile+run succeeded first) | not directly measurable this run; strongly implied 0 | n/a |
| Mill (`MillPluginArrowValidationTest`) | FAILED (same pre-existing, unrelated reason; compile+run succeeded first) | not directly measurable this run; strongly implied 0 | n/a |

Cites `27-GATE-EVIDENCE.md` §4 as the original pre-fix sbt-path reproduction (it listed
`MemoizedDeepRecursiveFunction$default` in its own skip evidence) -- this plan did not re-read that
evidence file's exact skip count since the sbt test could not complete far enough this run to
regenerate it, but the ORIGINAL pre-fix bug it documented is the exact bucket-(a) entry now proven
removed from the skip list on the Gradle path and the headless `ArrowConsumerProofTest` on both
Scala legs.

## Decisions Made

- The fix is confined to exactly the one function identified by 82-RESEARCH.md: no change to
  `DefaultForwarderRuntimeBacking.emitBody`, `buildCtorDefaultForwarder`, or any other
  forwarder-building function.
- `ArrowTransformAcceptanceTest.kt` left unmodified -- its pre-existing `.forwardOutput()` already
  surfaced everything the plan needed.
- The sbt/Mill kotlin-stdlib-probe blocker was NOT fixed (out of scope: unrelated mechanism, not
  listed in this plan's `files_modified`, confirmed pre-existing by worktree reproduction on the
  base commit) -- logged to `deferred-items.md` for 82-04 or a future plan to triage.

## Deviations from Plan

**1. [Rule 4 boundary -- out-of-scope, pre-existing, not fixed] sbt and Mill delivery-path tests blocked by an unrelated kotlin-stdlib probe-hash mismatch**
- **Found during:** Task 3, running `SbtPluginArrowValidationTest` and
  `MillPluginArrowValidationTest`.
- **Issue:** Both tests FAIL on an assertion comparing a live `repo1.maven.org`-fetched
  `kotlin-stdlib-2.4.0.jar` (sha256 `ccb14ff8...`) against a Gradle-detached-configuration-resolved
  "probe" jar of the identical GAV coordinate (sha256 `2226de46...`) -- two different byte-level
  artifacts under what should be one immutable Maven Central coordinate.
- **Why not fixed:** Confirmed, via a disposable detached worktree on the pre-phase base commit
  (`7867dbfd`), that this exact failure (same two sha256 values, same assertion text) already
  existed before this phase's fix. The fix in this plan touches only
  `RuntimeBackingSpec.buildDefaultForwarder`'s descriptor-ordering logic, nothing related to
  Kotlin-runtime-jar classification or dependency resolution, so it cannot be the cause. Per the
  SCOPE BOUNDARY discipline, out-of-scope pre-existing issues are logged, not fixed, and neither
  test file is in this plan's `files_modified` list.
- **Files modified:** none (logged to
  `.planning/phases/82-arrow-package-facade-overload-matching-fix/deferred-items.md` instead).
- **Verification:** Both tests' own internal evidence confirms the real sbt/Mill compile-and-run
  steps succeeded (via `requireSuccess`) before either test reached the unrelated failing
  assertion -- i.e. the ARROWFACADE-01 fix itself is not implicated.
- **Impact on plan:** SC2's direct `MemoizedDeepRecursiveFunction`-skip-count measurement is
  confirmed for the Gradle delivery path only; the sbt and Mill legs have strong indirect
  confirmation (successful real compile+run against the real derived classpath) but no direct
  skip-line count this run. 82-04 (closing plan) should decide whether to accept this as sufficient
  SC2 evidence or re-attempt the sbt/Mill measurement after the probe blocker is independently
  resolved.

**Total deviations:** 1, Rule-4-boundary (out-of-scope, logged not fixed); 0 requiring Rule 1-3
auto-fix; 0 requiring a user decision mid-plan (the worktree reproduction made the "pre-existing,
unrelated" determination unambiguous).

## Issues Encountered

- The `rm -rf ~/.kettle/consumer-cache` command was denied once by the auto-mode permission
  classifier when combined with an unrelated `mkdir -p` in the same tool call (flagged as
  "Irreversible Local Destruction"); re-issued alone and succeeded immediately both times it was
  needed. No impact on the plan.
- See "Deviations from Plan" above for the sbt/Mill kotlin-stdlib-probe blocker.

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- The production fix (`d3f13c1d`) is in place, proven GREEN on both Scala matrix legs across the
  unit, acceptance, and real-Arrow tiers, with zero test-assertion edits anywhere.
- The real-Arrow skip list lost exactly the in-scope `MemoizedDeepRecursiveFunction$default` line;
  no other bucket changed -- the fix did not leak into the vararg-erasure, `kotlin.Result`, or
  `kotlin.Nothing` mechanisms explicitly out of scope for this phase.
- SC2 is directly confirmed on the Gradle delivery path; the sbt and Mill legs are blocked by a
  confirmed pre-existing, unrelated infra issue (logged in `deferred-items.md`), with strong
  indirect confirmation via their own successful compile+run steps.
- Per `kettle-gsd-plan-bookkeeping`, `requirements-completed` is intentionally empty here --
  ARROWFACADE-01 is only ticked by the closing plan (82-04).
- 82-04 (closing plan) should: re-run the full phase gate, decide on the sbt/Mill probe blocker
  (accept indirect evidence vs. re-attempt after resolving the probe mismatch independently), tick
  ARROWFACADE-01, and update docs/FEATURE_PARITY.md / STATE.md / ROADMAP.md / REQUIREMENTS.md.

---
*Phase: 82-arrow-package-facade-overload-matching-fix*
*Completed: 2026-10-12*

## Self-Check: PASSED

- FOUND: `.planning/phases/82-arrow-package-facade-overload-matching-fix/82-03-SUMMARY.md`
- FOUND: `.planning/phases/82-arrow-package-facade-overload-matching-fix/deferred-items.md`
- FOUND commit: `d3f13c1d`
