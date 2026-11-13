# Phase 87 — Gate Evidence

**Gate command:** `./gradlew build --continue` (single Scala leg — `kettleScalaLatestVersion`/
`kettleScalaLtsVersion` both `3.9.0`; there is no second leg to run, and no Scala-version override property
was passed anywhere in this gate or its targeted re-runs). Started 2026-10-17, log at
`/private/tmp/claude-501/phase87-gate.log`.

**Result:** `BUILD FAILED in 59m 39s` with 5 distinct failure clusters, none touching the files this phase
modified. This phase's own pre-phase base commit is `100ab3c133faf04db64060db56aeae0ddea46e8f` (the commit
immediately before 87-01's first commit `2a85e82a`, matching 87-01-SUMMARY.md's own recorded phase-base).
`git diff --stat 100ab3c133faf04db64060db56aeae0ddea46e8f..HEAD -- '*/src/main/*'` lists exactly one
production file: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (142 lines
changed — 87-01's own generalization). 87-02 and this closing plan made zero production changes: their own
diffs touch only test/doc files (`DefaultArgumentAcceptanceTest.kt`, `ConstructorDefaultAcceptanceTest.kt`,
`docs/FEATURE_PARITY.md`, `docs/SUPPORT.md`, and this phase's own `.planning/` artifacts).

Every one of the 5 failures was reproduced **fresh, in this plan's own disposable worktree, against this
phase's own pre-phase base commit `100ab3c133faf04db64060db56aeae0ddea46e8f`**
(`git worktree add --detach /private/tmp/claude-501/kettle-87-base 100ab3c133faf04db64060db56aeae0ddea46e8f`),
per this plan's own explicit instruction not to cite Phase 83/84/85/86's own `*-GATE-EVIDENCE.md`
reproductions (those ran on different base commits). Each reproduction command and its output is recorded
under "Failures" below; the worktree was removed afterward (`git worktree remove
/private/tmp/claude-501/kettle-87-base`, confirmed via `git worktree list` showing only the main tree).

## Re-confirmed success criteria

- **SC1** (a real Scala 3 consumer omits an arbitrary, non-trailing, multi-parameter subset — not just the
  existing trailing-run / single-non-trailing-drop cases — via Scala named-argument syntax, and the call
  executes correctly on a real JVM through a real forwarder):
  - Function/instance-method path — `DefaultArgumentAcceptanceTest` (`kettle-compiler-plugin/src/test/
    kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt`), all PASSED in the gate log:
    `a non-trailing and a trailing default can be omitted in the same call`,
    `two non-adjacent non-trailing defaults can be omitted together by name`,
    `two non-adjacent non-trailing defaults can be omitted together positionally`,
    `three non-trailing defaults can be omitted together, and any two of them`,
    `an instance method omits two non-adjacent defaults by name on a real instance`. Fresh JUnit XML
    (`TEST-dev.kettle.plugin.DefaultArgumentAcceptanceTest.xml`): `tests="21" skipped="0" failures="0"
    errors="0"`.
  - Constructor path — `ConstructorDefaultAcceptanceTest` (`kettle-compiler-plugin/src/test/kotlin/dev/
    kettle/plugin/ConstructorDefaultAcceptanceTest.kt`), all PASSED:
    `two non-adjacent non-trailing defaulted constructor parameters can be omitted together`,
    `a non-trailing and a trailing defaulted constructor parameter can be omitted together`
    (plus the pre-existing `a NON-trailing defaulted constructor parameter can be omitted, positionally and
    by name` and `a Scala consumer constructs a Kotlin class omitting its trailing defaulted constructor
    parameter` regression cases). Fresh JUnit XML (`TEST-dev.kettle.plugin.ConstructorDefaultAcceptanceTest
    .xml`): `tests="9" skipped="0" failures="0" errors="0"`.
  - Both suites were RED-confirmed in 87-02 on the mapper reverted to `ecee5f7f~1` (scalac's real `[E134]
    ... None of the overloaded alternatives ... match arguments` compile error) and restored GREEN before
    this gate ran — see `87-02-SUMMARY.md`'s own RED Evidence section; this gate re-confirms the restored
    GREEN state at HEAD.
- **SC2** (zero regression to the already-shipped trailing-run, single-non-trailing-drop, and `copy()`
  partial-application default-argument mechanisms):
  - `CopyPartialApplicationAcceptanceTest` — fresh JUnit XML: `tests="7" skipped="0" failures="0"
    errors="0"`.
  - `AbstractMemberDefaultArgumentAcceptanceTest` — `tests="4" skipped="0" failures="0" errors="0"`.
  - `ExpectActualDefaultAcceptanceTest` — `tests="4" skipped="0" failures="0" errors="0"`.
  - `kettle-mapper`'s `DefaultArgumentMappingTest`/`ConstructorDefaultMappingTest` — confirmed via a
    forced-fresh, targeted re-run (`./gradlew :kettle-mapper:test --rerun`, `BUILD SUCCESSFUL in 5s`, not
    relying on the full gate's `UP-TO-DATE` cache state for this module — the full gate log itself shows
    `:kettle-mapper:test UP-TO-DATE` since nothing under `kettle-mapper` changed since 87-01's own last test
    run). Fresh JUnit XML: `DefaultArgumentMappingTest` `tests="16" skipped="0" failures="0" errors="0"`;
    `ConstructorDefaultMappingTest` `tests="8" skipped="0" failures="0" errors="0"`.
  - `kettle-tasty-emitter`'s `DefaultForwarderRuntimeBackingTest` (`tests="8"`),
    `CtorDefaultForwarderRuntimeBackingTest` (`tests="4"`), `CaseClassRuntimeBackingTest` (`tests="16"`),
    `RuntimeBackingSpecTest` (`tests="77"`) — all `skipped="0" failures="0" errors="0"` in the gate's own
    fresh JUnit XML (this module's test task was not `UP-TO-DATE`; it executed in the gate — confirmed via
    `git diff --stat 100ab3c1..HEAD -- kettle-tasty-emitter/src/main/` being empty, so this is a pure
    zero-regression re-confirmation of an unchanged module, not new-feature evidence).
  - `git diff 100ab3c133faf04db64060db56aeae0ddea46e8f..HEAD -- kettle-mapper/src/main/kotlin/dev/kettle/
    mapper/CaseClassSynthesis.kt kettle-tasty-emitter/src/main/` is empty — `copy()`'s own mechanism and the
    entire bytecode-emission/runtime-backing layer are byte-identical to the phase base.
- **SC3** (Arrow's `MemoizedDeepRecursiveFunction` fix from v0.13 Phase 82 stays green under the same
  mechanism after this phase's changes): `ArrowConsumerProofTest > the real MemoizedDeepRecursiveFunction
  default-argument overload is runtime-backed, not skipped` and `> MemoizedDeepRecursiveFunction called
  without its defaulted cache executes on a real JVM` both PASSED in the gate log. Fresh JUnit XML
  (`TEST-dev.kettle.testkit.consumer.ArrowConsumerProofTest.xml`): `tests="15" skipped="0" failures="0"
  errors="0"`. `MemoizedDeepRecursiveFunction` carries exactly one default parameter, so this is a pure
  regression check of the unchanged single-index enumeration path, as 87-02-SUMMARY.md itself states, not
  new-feature evidence.

## Real-library diagnostic delta

Measured by 87-02 (not re-measured independently by this gate, since it is this phase's own prior plan's
own result, not another phase's): `ArrowConsumerProofTest` + `Http4kConsumerProofTest` +
`FidelityReachProofTest` ran once on HEAD and once in a disposable detached worktree at the phase base
(`100ab3c133faf04db64060db56aeae0ddea46e8f`) — both `BUILD SUCCESSFUL`, identical test counts (15 / 14 /
15, zero failures each), zero `"default argument; tracked as"` lines on either run, and the unconditionally
-printed Arrow full-derivation skip list / `FidelityReachProofTest` diagnostic pair byte-identical between
base and HEAD (see `87-02-SUMMARY.md`'s "Real-Library Diagnostic Delta" section for the full table and skip
list text). This gate's own full run independently confirms zero `"default argument; tracked as"` lines
(`grep -c "default argument; tracked as" /private/tmp/claude-501/phase87-gate.log` == 0) and zero `FAILED`
lines for `Http4kConsumerProofTest`/`FidelityReachProofTest`.

## Zero-regression guards

- `git diff --stat 100ab3c133faf04db64060db56aeae0ddea46e8f..HEAD -- '*/src/main/*'` lists exactly the one
  file 87-01 changed (`KotlinToScala3Mapper.kt`), confirming 87-02 and this closing plan made zero
  production changes.
- Explicit targeted re-run of the module this phase's production diff touches, forced fresh with
  `--rerun` (not relying on the full gate's up-to-date cache state): `./gradlew :kettle-mapper:test
  --rerun` — **BUILD SUCCESSFUL in 5s**, zero failures.
- `git diff 100ab3c133faf04db64060db56aeae0ddea46e8f..HEAD -- kettle-mapper/src/main/kotlin/dev/kettle/
  mapper/CaseClassSynthesis.kt kettle-tasty-emitter/src/main/` is empty — `copy()`'s own mechanism
  (`CaseClassSynthesis.kt`/`CaseClassRuntimeBacking.kt`) and the entire `kettle-tasty-emitter` production
  tree are untouched.
- No version-override property was passed anywhere in this plan's gate or targeted re-runs;
  `gradle.properties` confirms `kettleScalaLtsVersion`/`kettleScalaLatestVersion` both `3.9.0`
  (`grep -n "kettleScala" gradle.properties`).

## Failures (all pre-existing, all reproduced fresh on this phase's own base `100ab3c133faf04db64060db56aeae0ddea46e8f`)

1. **`kettle-runtime:compileTestScala`** — `RuntimeTestSupport.scala` fails to compile against the current
   Kotlin coroutines `Continuation` SPI (`resumeWith` signature / `@targetName` mismatch). Unrelated to
   default-argument enumeration; the file is untouched by 87-01, 87-02, or this closing plan.
   - Gate text: `error overriding value context in trait Continuation of type kotlin.coroutines
     .CoroutineContext; ... object creation impossible, since def resumeWith(result: Object): Unit in trait
     Continuation ... is not defined ... method resumeWith has a different signature than the overridden
     declaration. three errors found`
   - Base reproduction: `cd /private/tmp/claude-501/kettle-87-base && ./gradlew
     :kettle-runtime:compileTestScala --rerun` → same three errors, byte-for-byte identical text, `BUILD
     FAILED in 27s`.
2. **`KettleKmpGroundTruthDualTargetTest > record linuxX64 measurements`** —
   `java.lang.IllegalArgumentException: Required value was null.` Unrelated KMP native-target ground-truth
   spike.
   - Base reproduction: `./gradlew :kettle-gradle-plugin:test --tests "*KettleKmpGroundTruthDualTargetTest*"
     --rerun` → same `FAILED` with identical exception text, `BUILD FAILED in 2m 12s`.
3. **`DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive match`**
   — `java.lang.IncompatibleClassChangeError: class kettle.dataobj.Dot$ cannot implement sealed interface
   kettle.dataobj.Shape2`. Unrelated to default-argument enumeration (sealed-interface `data object`
   matching).
   - Base reproduction: `./gradlew :kettle-testkit:test --tests "*DataObjectFixtureTest*" --rerun` → same
     `IncompatibleClassChangeError`, identical text, `BUILD FAILED` (ran together with item 4 below, `33s`).
4. **`RequestBodyFixtureTest > a Scala subclass implements only the genuinely abstract members`** —
   `scalac -Werror` compile fails on `kindLike` missing a `@targetName` annotation; the test's own assertion
   message states "Before the fix this is the required RED", naming a different, unrelated, in-flight fix.
   - Base reproduction: `./gradlew :kettle-testkit:test --tests "*RequestBodyFixtureTest*" --rerun` → same
     `AssertionFailedError` and compiler error text, identical, same `BUILD FAILED` run as item 3.
5. **`MillPluginArrowValidationTest` / `SbtPluginArrowValidationTest`** (both: "real published Arrow ...
   compiles and executes on a real JVM") — both fail on the known `kettle-sbt-mill-validation-triage`
   symptom: the resolved `kotlin-stdlib-2.4.0.jar` is not byte-identical to the probe jar
   (`expected: <2226de463d...>` vs `was: <ccb14ff83f...>`).
   - Base reproduction: `./gradlew :kettle-gradle-plugin:test --tests "*MillPluginArrowValidationTest*"
     --tests "*SbtPluginArrowValidationTest*" --rerun` → both fail with the identical sha256 pair and
     identical assertion text, `BUILD FAILED in 7m 8s`.

All 5 failures reproduce byte-for-byte on this phase's own pre-phase base commit
`100ab3c133faf04db64060db56aeae0ddea46e8f`, in a disposable worktree created and removed for this purpose
(`git worktree list` after removal shows only the main tree). None touch `kettle-mapper`,
`kettle-tasty-emitter`, or the default-argument-overload-enumeration surface this phase added or depends on.
Phase 87 introduces zero regressions. Each reproduction above ran fresh on THIS phase's own base commit
`100ab3c133faf04db64060db56aeae0ddea46e8f` — not cited from Phase 83/84/85/86's own gate-evidence files,
which ran on different base commits.

## Reproduction method

`git worktree add --detach /private/tmp/claude-501/kettle-87-base 100ab3c133faf04db64060db56aeae0ddea46e8f`
(`100ab3c133faf04db64060db56aeae0ddea46e8f` = the commit immediately before 87-01's first commit `2a85e82a`,
confirmed via `git log --oneline 100ab3c1 -1`). Ran each failing test's own targeted command there with
`--rerun`, in sequence (same working tree, to avoid concurrent-Gradle-daemon build-dir contention):
`:kettle-runtime:compileTestScala`, `:kettle-gradle-plugin:test --tests "*KettleKmpGroundTruthDualTargetTest
*"`, `:kettle-testkit:test --tests "*DataObjectFixtureTest*" --tests "*RequestBodyFixtureTest*"`,
`:kettle-gradle-plugin:test --tests "*MillPluginArrowValidationTest*" --tests
"*SbtPluginArrowValidationTest*"`. All 5 reproduced the identical failure text recorded above. `git worktree
remove /private/tmp/claude-501/kettle-87-base` afterward; `git worktree list` showed only the main tree.

**PHASE87-GATE: PASS (disclosed: 5 pre-existing failure clusters, each freshly reproduced on this phase's
own base commit `100ab3c133faf04db64060db56aeae0ddea46e8f` in a disposable worktree; zero regressions from
this phase's changes; zero production source changes beyond 87-01's own single-file fix
(`KotlinToScala3Mapper.kt`); `copy()`'s own mechanism and the entire `kettle-tasty-emitter`/`kettle-model`
production tree untouched)**
