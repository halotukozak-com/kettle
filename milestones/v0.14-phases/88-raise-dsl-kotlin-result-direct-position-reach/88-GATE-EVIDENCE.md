# Phase 88 — Gate Evidence

**Gate command:** `./gradlew build --continue` (single Scala leg — `kettleScalaLatestVersion`/
`kettleScalaLtsVersion` both `3.9.0`; there is no second leg to run, and no Scala-version override property
was passed anywhere in this gate or its targeted re-runs). Started 2026-10-18, log at
`/private/tmp/claude-501/phase88-gate.log`.

**Result:** `BUILD FAILED in 48m 23s` with 5 distinct failure clusters, none touching the files this phase
modified. This phase's own pre-phase base commit is `d165dbf9a3d85baab17562f49b9e133428568ff7` (the commit
that added 88-01/88-02/88-03/88-04's PLAN files, matching 88-01-SUMMARY.md's own recorded phase-base).
`git diff --stat d165dbf9a3d85baab17562f49b9e133428568ff7..HEAD -- '*/src/main/*'` lists exactly 88-02's own
four production files: `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`,
`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`,
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`,
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DirectBoxBridgeRuntimeBacking.kt` (84
insertions, 22 deletions). 88-01, 88-03, and this closing plan made zero production changes: their own
diffs touch only test/doc files (`ArrowConsumerProofTest.kt`, `ResultValueClassRuntimeRoundTripTest.kt`,
`docs/FEATURE_PARITY.md`, `docs/SUPPORT.md`, `docs/USAGE.md`, and this phase's own `.planning/` artifacts).
`git diff d165dbf9a3d85baab17562f49b9e133428568ff7..HEAD -- kettle-model/src/main/kotlin/dev/kettle/model/intermediate/ kettle-metadata-frontend/src/main kettle-compiler-plugin/src/main`
is empty, confirming the dead `CONTEXT_RECEIVER_OR_RAISE` gate and both real front ends were never touched.

Every one of the 5 failures was reproduced **fresh, in this plan's own disposable worktree, against this
phase's own pre-phase base commit `d165dbf9a3d85baab17562f49b9e133428568ff7`**
(`git worktree add --detach /private/tmp/claude-501/kettle-88-base d165dbf9a3d85baab17562f49b9e133428568ff7`),
per this plan's own explicit instruction not to cite Phase 83-87's own `*-GATE-EVIDENCE.md` reproductions
(those ran on different base commits). Each reproduction command and its output is recorded under
"Failures" below; the worktree was removed afterward (`git worktree remove
/private/tmp/claude-501/kettle-88-base`, confirmed via `git worktree list` showing only the main tree).

## Re-confirmed success criteria

- **SC1** (a real Scala 3 consumer writes a `Raise`-DSL-based function using `raise`/`ensure` against real
  published Arrow and it executes correctly on a real JVM, producing the expected short-circuit/error
  value): `ArrowConsumerProofTest > Arrow's Raise DSL either with ensure and raise short-circuits from a
  real Scala call` PASSED in the full gate log, asserting
  `"Either.Right(5)|Either.Left(negative: -5)|Either.Left(unlucky: 13)"` and that every `either`/`ensure`/
  `raise` reference the compiled consumer makes resolves to an owner ending in `$package$` (never the bare
  `RaiseKt`/`RaiseContextualKt` host class). Fresh forced re-run (cache cleared,
  `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests
  "dev.kettle.testkit.consumer.ArrowConsumerProofTest" --rerun`) confirms the same test PASSED, JUnit XML
  `tests="22" skipped="0" failures="0" errors="0"`.
- **SC2** (a real Scala 3 consumer calls `recover` to handle a raised error and observes the correct
  recovered value on a real JVM): `ArrowConsumerProofTest > Arrow's Raise DSL recover returns the recovered
  value from a real Scala call` PASSED, asserting `"4|7"` (the raised error's own `e.length` recovers to 4;
  the untouched branch returns 7) via `arrow.core.raise.recover[String, Int](...)` with explicit type
  arguments, same `$package$`-owner assertion. Confirmed in the same fresh forced re-run above.
- **SC3** (the `CONTEXT_RECEIVER_OR_RAISE` refusal no longer fires for the `Raise`-shaped parameter kinds
  this phase targets, confirmed by a regression fixture plus the real-Arrow re-measurement; premise
  correction: this refusal already never fires on any real derivation path, so SC3 is satisfied by a
  regression pin, not an engine change): `ArrowConsumerProofTest > the real arrow-core-jvm jar derives with
  zero front-end diagnostics or runtime-backing skips touching its required surface` PASSED, asserting ZERO
  `mapperUnsupported` entries and ZERO front-end diagnostics naming `CONTEXT_RECEIVER_OR_RAISE` against the
  real `arrow-core-jvm:2.2.3` derivation. 88-02's own zero-warnings IR fixture regression-pins the same
  already-unreachable refusal from the mapper side: `ResultValueClassRuntimeRoundTripTest > Result receivers
  derive with zero skips and zero warnings` PASSED — a real kotlinc fixture covering every Result-receiver
  shape (`flatMapR`/`describe`/`asResult`/`tagged`/`Peeker.peek`) derives with zero Kettle diagnostics of any
  kind, confirming the dead gate is unreachable for this phase's own fixtures too, not only the real Arrow
  jar.
- **SC4** (Arrow's `Raise`-DSL `kotlin.Result`-direct-position call sites specifically are re-measured
  against real published Arrow and confirmed no longer in the derivation skip list, root cause recorded):
  `ArrowConsumerProofTest > the real arrow-core-jvm derivation has no runtime-backing skips` PASSED, with
  88-03's fresh, cache-cleared measurement printing `ALL runtime-backing skips deriving real arrow-core-jvm
  (0): []` — all 8 pre-fix entries (`RaiseKt.result`, `RaiseContextualKt.result`, `ResultKt.flatMap` x2,
  `RaiseKt.toResult` x3, `RaiseContextualKt.bind`) gone, zero new entries. Real Scala calls on a real JVM,
  all PASSED in the full gate log: `Arrow's EagerEffect toResult overloads execute from a real Scala call`
  (`Success(5)|Success(3)`, structurally confirmed distinct descriptors for the 0-arg and 2-arg overloads,
  excluding the predicted silent miswire); `Arrow's context bind on a Result executes from a real Scala
  call` (`RaiseContextualKt.bind`, `Success(21)`); `ResultRaise member bind executes on the patched real
  class` (the class-member path, `Success(22)`). Root cause (distinct from SC3): the direct box bridge
  (`RuntimeBackingSpec.buildDirectBoxBridge`) dropped a function's context parameters and extension receiver
  from its descriptors, and the mapper never marked a `kotlin.Result` extension receiver as bridged — fixed
  in 88-02 by `Scala3DefDef.directBridgeReceiver` plus a full context+receiver+params+trailing-parameter
  descriptor build, re-measured in 88-03. `flatMap` is also off the skip list (genuinely runtime-backed, not
  skipped — `ArrowConsumerProofTest > Arrow's Result flatMap bridge is runtime-backed with the correct
  descriptor` PASSED) but is **not independently callable from Scala**: Arrow's `Either.kt` and `Result.kt`
  each declare their own top-level `flatMap` in Kotlin package `arrow.core`, so Kettle's two derived
  `$package` facades collide in Scala (`Toplevel definition flatMap is defined in ... and also in ...`), a
  Scala 3/Dotty cross-file package-merge limitation exposed by the fix, not a Kettle runtime-backing defect.
  `flatMap` is not named in VALCLASS-12's own wording (`RaiseKt.result`/`toResult`), so this residual does
  not block the FULL tick below (see 88-03-SUMMARY.md's "VALCLASS-12 Tick Recommendation for 88-04" and the
  measured skip-list table for the full per-marker classification).

Fresh forced re-runs independently confirming the above outside the full gate's own cache state:
`rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-compiler-plugin:test --tests
"dev.kettle.plugin.ResultValueClassRuntimeRoundTripTest" :kettle-testkit:test --tests
"dev.kettle.testkit.consumer.ArrowConsumerProofTest" --rerun` — `BUILD SUCCESSFUL in 43s`, JUnit XML
`ResultValueClassRuntimeRoundTripTest` `tests="6" skipped="0" failures="0" errors="0"`,
`ArrowConsumerProofTest` `tests="22" skipped="0" failures="0" errors="0"`.

## Zero-regression guards

- `git diff --stat d165dbf9a3d85baab17562f49b9e133428568ff7..HEAD -- '*/src/main/*'` lists exactly 88-02's
  own four production files, confirming 88-01, 88-03 and this closing plan made zero production changes.
- Explicit targeted re-run of the three modules this phase's production diff touches, forced fresh with
  `--rerun` (not relying on the full gate's up-to-date cache state): `./gradlew :kettle-model:test
  :kettle-mapper:test :kettle-tasty-emitter:test --rerun` — **BUILD SUCCESSFUL in 1m 44s**, zero failures.
- `git diff d165dbf9a3d85baab17562f49b9e133428568ff7..HEAD -- kettle-model/src/main/kotlin/dev/kettle/model/intermediate/ kettle-metadata-frontend/src/main kettle-compiler-plugin/src/main`
  is empty — the dead `CONTEXT_RECEIVER_OR_RAISE` gate and both real front ends (IR plugin, metadata
  front-end) are untouched.
- No version-override property was passed anywhere in this plan's gate or targeted re-runs;
  `gradle.properties` confirms `kettleScalaLtsVersion`/`kettleScalaLatestVersion` both `3.9.0`
  (`grep -n "kettleScala" gradle.properties`).

## Failures (all pre-existing, all reproduced fresh on this phase's own base `d165dbf9a3d85baab17562f49b9e133428568ff7`)

1. **`kettle-runtime:compileTestScala`** — `RuntimeTestSupport.scala` fails to compile against the current
   Kotlin coroutines `Continuation` SPI (`resumeWith` signature / `@targetName` mismatch). Unrelated to the
   Raise DSL or `kotlin.Result` direct-position bridge; the file is untouched by 88-01 through 88-04.
   - Gate text: `error overriding value context in trait Continuation of type kotlin.coroutines
     .CoroutineContext; ... object creation impossible, since def resumeWith(result: Object): Unit in trait
     Continuation ... is not defined ... method resumeWith has a different signature than the overridden
     declaration. three errors found`
   - Base reproduction: `cd /private/tmp/claude-501/kettle-88-base && ./gradlew
     :kettle-runtime:compileTestScala --rerun` → same three errors, byte-for-byte identical text, `BUILD
     FAILED in 28s`.
2. **`KettleKmpGroundTruthDualTargetTest > record linuxX64 measurements`** —
   `java.lang.IllegalArgumentException: Required value was null.` Unrelated KMP native-target ground-truth
   spike.
   - Base reproduction: `./gradlew :kettle-gradle-plugin:test --tests "*KettleKmpGroundTruthDualTargetTest*"
     --rerun` → same `FAILED` with identical exception text, `BUILD FAILED in 1m 42s`.
3. **`DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive match`**
   — `java.lang.IncompatibleClassChangeError: class kettle.dataobj.Dot$ cannot implement sealed interface
   kettle.dataobj.Shape2`. Unrelated to the Raise DSL or `kotlin.Result` direct-position bridge (sealed-
   interface `data object` matching).
   - Base reproduction: `./gradlew :kettle-testkit:test --tests "*DataObjectFixtureTest*" --tests
     "*RequestBodyFixtureTest*" --rerun` → same `IncompatibleClassChangeError`, identical text, `BUILD
     FAILED in 28s` (ran together with item 4 below).
4. **`RequestBodyFixtureTest > a Scala subclass implements only the genuinely abstract members`** —
   `scalac -Werror` compile fails on `kindLike` missing a `@targetName` annotation; the test's own assertion
   message states "Before the fix this is the required RED", naming a different, unrelated, in-flight fix.
   - Base reproduction: same run as item 3 above → same `AssertionFailedError` and compiler error text,
     identical, same `BUILD FAILED in 28s`.
5. **`MillPluginArrowValidationTest` / `SbtPluginArrowValidationTest`** (both: "real published Arrow ...
   compiles and executes on a real JVM") — both fail on the known `kettle-sbt-mill-validation-triage`
   symptom: the resolved `kotlin-stdlib-2.4.0.jar` is not byte-identical to the probe jar
   (`expected: <2226de463d...>` vs `was: <ccb14ff83f...>`).
   - Base reproduction: `./gradlew :kettle-gradle-plugin:test --tests "*MillPluginArrowValidationTest*"
     --tests "*SbtPluginArrowValidationTest*" --rerun` → both fail with the identical sha256 pair and
     identical assertion text, `BUILD FAILED in 5m 40s`.

All 5 failures reproduce byte-for-byte on this phase's own pre-phase base commit
`d165dbf9a3d85baab17562f49b9e133428568ff7`, in a disposable worktree created and removed for this purpose
(`git worktree list` after removal shows only the main tree). None touch `kettle-model`, `kettle-mapper`,
`kettle-tasty-emitter`, or the Raise DSL / `kotlin.Result` direct-position surface this phase added or
depends on. Phase 88 introduces zero regressions. Each reproduction above ran fresh on THIS phase's own base
commit `d165dbf9a3d85baab17562f49b9e133428568ff7` — not cited from Phase 83-87's own gate-evidence files,
which ran on different base commits.

## Reproduction method

`git worktree add --detach /private/tmp/claude-501/kettle-88-base d165dbf9a3d85baab17562f49b9e133428568ff7`
(`d165dbf9a3d85baab17562f49b9e133428568ff7` = the commit that added 88-01's PLAN files, confirmed via
`git log --format=%H -1 -- .planning/phases/88-raise-dsl-kotlin-result-direct-position-reach/88-01-PLAN.md`,
matching 88-01-SUMMARY.md's own recorded phase-base). Ran each failing test's own targeted command there
with `--rerun`, in sequence (same working tree, to avoid concurrent-Gradle-daemon build-dir contention):
`:kettle-runtime:compileTestScala`, `:kettle-gradle-plugin:test --tests "*KettleKmpGroundTruthDualTargetTest
*"`, `:kettle-testkit:test --tests "*DataObjectFixtureTest*" --tests "*RequestBodyFixtureTest*"`,
`:kettle-gradle-plugin:test --tests "*MillPluginArrowValidationTest*" --tests
"*SbtPluginArrowValidationTest*"`. All 5 reproduced the identical failure text recorded above. `git worktree
remove /private/tmp/claude-501/kettle-88-base` afterward; `git worktree list` showed only the main tree.

## Milestone-close note

Phase 88 is the last v0.14 phase. With this verdict, v0.14 has 6/6 phases closed and 8/8 requirements Complete
(RAISE-01 and VALCLASS-12 both tick FULL in `.planning/REQUIREMENTS.md` — see that file's Traceability table
and coverage footer for the final tally). VALCLASS-12 ticks FULL because every shape the requirement's own
wording names (`RaiseKt.result`/`toResult`, plus `bind`) is off the real Arrow skip list and executes
correctly from a real Scala call; `flatMap`'s cross-file-collision residual is disclosed as a Known gap in
`docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` and in `88-VALIDATION.md`'s Scope Decision, not fixed here, and
is not named in VALCLASS-12's own wording. Archival (tagging, moving ROADMAP/REQUIREMENTS to
`.planning/milestones/`, PROJECT.md updates) is a separate orchestrator step, performed only after an
independent verifier confirms this phase.

**PHASE88-GATE: PASS (disclosed: 5 pre-existing failure clusters, each freshly reproduced on this phase's
own base commit `d165dbf9a3d85baab17562f49b9e133428568ff7` in a disposable worktree; zero regressions from
this phase's changes; zero production source changes beyond 88-02's own four-file fix
(`Scala3Tree.kt`/`KotlinToScala3Mapper.kt`/`RuntimeBackingSpec.kt`/`DirectBoxBridgeRuntimeBacking.kt`); the
dead `CONTEXT_RECEIVER_OR_RAISE` gate and both real front ends untouched; one disclosed, out-of-requirement
residual — `ResultKt.flatMap`'s Scala 3 cross-file toplevel-name collision — recorded as a Known gap, not a
blocker)**
