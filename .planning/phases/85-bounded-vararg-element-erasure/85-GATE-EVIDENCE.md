# Phase 85 — Gate Evidence

**Gate command:** `./gradlew build --continue` (single Scala leg — `kettleScalaLatestVersion`/
`kettleScalaLtsVersion` both `3.9.0` since commit `8c34f2c8`, 2026-10-02; there is no second leg to run, and
no `-PscalaTestVersion` override was passed anywhere in this gate). Started 2026-10-16 18:26, log at
`/private/tmp/claude-501/phase85-gate.log`.

**Result:** `BUILD FAILED in 1h 1m 15s` with 5 distinct failure clusters, none touching the files this phase
modified (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt`,
`docs/FEATURE_PARITY.md`, `docs/SUPPORT.md` — 85-02's own diff — plus 85-01's already-landed
`JvmDescriptors.kt`/`JvmErasure.kt` production fix and its own test files). Confirmed via
`git diff --stat 06361648..HEAD -- '*/src/main/*'` (`06361648`, the commit immediately before 85-01's first
commit `9fcdc448`, is this phase's own pre-phase base), which lists exactly the same two production files
85-01-SUMMARY.md already recorded: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` and
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt`.

Every one of the 5 failures was reproduced **fresh, in this plan's own disposable worktree, against this
phase's own pre-phase base commit `06361648`** (`git worktree add --detach /private/tmp/claude-501/kettle-85-base 06361648`),
per this plan's own explicit instruction not to cite Phase 83/84's `*-GATE-EVIDENCE.md` reproductions (those
ran on different base commits). Each reproduction command and its output is recorded under "Failures" below;
the worktree was removed afterward (`git worktree remove /private/tmp/claude-501/kettle-85-base`, confirmed
via `git worktree list` showing only the main tree).

## Re-confirmed success criteria

- **SC1** (a real Scala 3 consumer calls a Kotlin function with a bounded-type-parameter vararg element using
  real `T*` call syntax, and it executes correctly on a real JVM):
  - Fixture route: `VarargFixtureTest > a bounded vararg element erases to its bound and a Scala T-star call
    executes` (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt`) — PASSED
    (gate log line 7309).
  - Real-library route: `ArrowConsumerProofTest > Arrow sort with a bounded vararg executes from a real
    Scala T-star call` (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt`,
    new in 85-02) — PASSED (gate log line 6700).
- **SC2** (the forwarder's computed host descriptor matches kotlinc's real compiled descriptor
  (`[Ljava/lang/Comparable;`, not `[Ljava/lang/Object;`), confirmed via `javap` against real bytecode):
  - `VarargFixtureTest`'s own plain-jar `javap`/ASM descriptor assertions for `sortedOf`/`maxOfAll`/
    `totalLength` (85-01) — PASSED as part of the same test method above.
  - `JvmDescriptorsTest > a bounded type parameter used as an array element erases to its bound's bracketed
    descriptor`, `> an array element bounded by a non-self-referencing type erases to that bound`, `>
    methodDescriptor threads the bounds map into a vararg array element, matching Arrow's real sort
    descriptor`, `> the live mapper plus descriptorsOf pipeline erases a Comparable-bounded vararg element to
    Comparable` (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt`) — all PASSED,
    confirmed fresh (`./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest" --rerun`,
    `TEST-dev.kettle.emitter.JvmDescriptorsTest.xml`: `tests="53" skipped="0" failures="0" errors="0"`,
    2026-10-16 19:42).
  - `VarargOverloadDisambiguationTest > descriptorsOf erases a bounded vararg element to its bound in host and
    element name, matching Arrow's sort shape` (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationTest.kt`)
    — PASSED, confirmed fresh in the same run (`TEST-dev.kettle.emitter.VarargOverloadDisambiguationTest.xml`:
    `tests="11" skipped="0" failures="0" errors="0"`).
  - `JvmErasureTest`'s mirrored bounded-array-element cases (`kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmErasureTest.kt`)
    — PASSED, confirmed fresh (`./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest" --rerun`,
    `TEST-dev.kettle.mapper.JvmErasureTest.xml`: `tests="17" skipped="0" failures="0" errors="0"`, 2026-10-16
    19:42).
- **SC3** (Arrow's `Comparison.sort` family specifically is re-measured against real published Arrow and no
  longer appears in the derivation skip list): `ArrowConsumerProofTest > the real Comparison sort
  bounded-vararg overload is runtime-backed, not skipped` (new in 85-02) — PASSED (gate log line 6714).
  Measured verbatim in Task 1 of this plan: the pre-fix `d.skipped` (11 entries, derived with the two
  production files temporarily reverted to `0a5d058d~1`) carried one entry naming
  `arrow/core/Comparison$package$.sort expected arrow/core/ComparisonKt.sort(Ljava/lang/Comparable;[Ljava/lang/Object;)Ljava/util/List;`;
  the post-fix `d.skipped` (10 entries, all `kotlin.Result`/`Raise`-DSL-related, re-confirmed on the real,
  unmodified tree) carries no `sort`- or `Comparison`-naming entry at all. No other `sort` skip was found on
  either list — the Known-gaps bullet removal in `docs/FEATURE_PARITY.md` needed no "disclosed residual"
  addendum.
- **SC4** (zero regression to the already-shipped generic-array vararg mechanism (Phase 40) for unbounded
  element types): `RepeatedParamShapeAcceptanceTest` (4 tests, `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RepeatedParamShapeAcceptanceTest.kt`)
  and `VarargFixtureTest`'s two pre-existing methods (`a Scala T-star call against the vararg fixture compiles
  and executes`, `two colliding merge vararg overloads both link and execute with real T-star syntax`) — all
  PASSED (gate log lines 7305/7307, and the fresh `RepeatedParamShapeAcceptanceTest` run above:
  `TEST-dev.kettle.emitter.RepeatedParamShapeAcceptanceTest.xml`: `tests="4" skipped="0" failures="0"
  errors="0"`). `VarargMappingTest` (5 tests, `kettle-mapper/src/test/kotlin/dev/kettle/mapper/VarargMappingTest.kt`)
  and `FBoundedMethodTypeParamNarrowingTest` (4 tests, `kettle-mapper/src/test/kotlin/dev/kettle/mapper/FBoundedMethodTypeParamNarrowingTest.kt`)
  — both confirmed fresh (`./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.FBoundedMethodTypeParamNarrowingTest" --tests "dev.kettle.mapper.VarargMappingTest" --rerun`,
  BUILD SUCCESSFUL; `TEST-dev.kettle.mapper.FBoundedMethodTypeParamNarrowingTest.xml`: `tests="4" skipped="0"
  failures="0" errors="0"`, `TEST-dev.kettle.mapper.VarargMappingTest.xml`: `tests="5" skipped="0"
  failures="0" errors="0"`, both 2026-10-16 19:41).

## Zero-regression guards

- `git diff --stat 06361648..HEAD -- '*/src/main/*'` lists exactly the two files 85-01 already fixed
  (`JvmErasure.kt`, `JvmDescriptors.kt`), confirming 85-02 made zero production changes.
- Explicit targeted re-run of the two modules this phase's production diff touches, forced fresh with
  `--rerun` (not relying on the full gate's up-to-date cache state):
  `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --rerun` — **BUILD SUCCESSFUL in 2m 55s**, zero
  failures.
- `ArrowConsumerProofTest` (12 methods, including the 2 new in this plan) re-run fresh with a cleared
  `~/.kettle/consumer-cache`: `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest" --rerun`
  — all 12 PASSED, `BUILD SUCCESSFUL in 35s`.

## Failures (all pre-existing, all reproduced fresh on this phase's own base `06361648`)

1. **`kettle-runtime:compileTestScala`** — `RuntimeTestSupport.scala` fails to compile against the current
   Kotlin coroutines `Continuation` SPI (`resumeWith` signature / `@targetName` mismatch). Unrelated to
   vararg erasure; the file is untouched by either 85-01 or 85-02.
   - Gate text: `error overriding value context in trait Continuation of type kotlin.coroutines.CoroutineContext; ... object creation impossible, since def resumeWith(result: Object): Unit in trait Continuation ... is not defined ... method resumeWith has a different signature than the overridden declaration. three errors found`
   - Base reproduction: `cd /private/tmp/claude-501/kettle-85-base && ./gradlew :kettle-runtime:compileTestScala --rerun` → same three errors, byte-for-byte identical text, `BUILD FAILED in 27s`.
2. **`KettleKmpGroundTruthDualTargetTest > record linuxX64 measurements`** —
   `java.lang.IllegalArgumentException: Required value was null.` Unrelated KMP native-target ground-truth
   spike.
   - Base reproduction: `./gradlew :kettle-gradle-plugin:test --tests "*KettleKmpGroundTruthDualTargetTest*" --rerun` → same `FAILED` with identical exception text and stack line, `BUILD FAILED in 2m 24s`.
3. **`DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive match`**
   — `java.lang.IncompatibleClassChangeError: class kettle.dataobj.Dot$ cannot implement sealed interface
   kettle.dataobj.Shape2`. Unrelated to vararg erasure (sealed-interface `data object` matching).
   - Base reproduction: `./gradlew :kettle-testkit:test --tests "*DataObjectFixtureTest*" --rerun` → same `IncompatibleClassChangeError`, identical text and stack, `BUILD FAILED in 34s`.
4. **`RequestBodyFixtureTest > a Scala subclass implements only the genuinely abstract members`** —
   `scalac -Werror` compile fails on `kindLike` missing a `@targetName` annotation; the test's own assertion
   message states "Before the fix this is the required RED", naming a different, unrelated, in-flight fix.
   - Base reproduction: `./gradlew :kettle-testkit:test --tests "*RequestBodyFixtureTest*" --rerun` → same `AssertionFailedError` and compiler error text, `BUILD FAILED in 18s`.
5. **`MillPluginArrowValidationTest` / `SbtPluginArrowValidationTest`** (both: "real published Arrow ...
   compiles and executes on a real JVM") — both fail on the known `kettle-sbt-mill-validation-triage` symptom:
   the resolved `kotlin-stdlib-2.4.0.jar` is not byte-identical to the probe jar
   (`expected: <2226de463d...>` vs `was: <ccb14ff83f...>`).
   - Base reproduction: `./gradlew :kettle-gradle-plugin:test --tests "*MillPluginArrowValidationTest*" --tests "*SbtPluginArrowValidationTest*" --rerun` → both fail with the identical sha256 pair and identical assertion text, `BUILD FAILED in 7m 45s`.

All 5 failures reproduce byte-for-byte on this phase's own pre-phase base commit `06361648`, in a disposable
worktree created and removed for this purpose (`git worktree list` after removal shows only the main tree).
None touch `kettle-mapper`, `kettle-tasty-emitter`, or the vararg/Arrow consumer-proof surface this phase
added or depends on. Phase 85 introduces zero regressions.

## Reproduction method

`git worktree add --detach /private/tmp/claude-501/kettle-85-base 06361648` (06361648 = the commit
immediately before 85-01's first commit `9fcdc448`, confirmed via `git log --oneline 9fcdc448~1 -1`). Ran
each failing test's own targeted command there with `--rerun`, in sequence (same working tree, to avoid
concurrent-Gradle-daemon build-dir contention): `:kettle-runtime:compileTestScala`, `:kettle-gradle-plugin:test
--tests "*KettleKmpGroundTruthDualTargetTest*"`, `:kettle-testkit:test --tests "*DataObjectFixtureTest*"`,
`:kettle-testkit:test --tests "*RequestBodyFixtureTest*"`, `:kettle-gradle-plugin:test --tests
"*MillPluginArrowValidationTest*" --tests "*SbtPluginArrowValidationTest*"`. All 5 reproduced the identical
failure text recorded above. `git worktree remove /private/tmp/claude-501/kettle-85-base` afterward.

**PHASE85-GATE: PASS (disclosed: 5 pre-existing failure clusters, each freshly reproduced on this phase's own
base commit `06361648` in a disposable worktree; zero regressions from this phase's changes; zero production
source changes beyond 85-01's own two-file fix)**
