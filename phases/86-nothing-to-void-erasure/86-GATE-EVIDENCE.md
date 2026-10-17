# Phase 86 — Gate Evidence

**Gate command:** `./gradlew build --continue` (single Scala leg — `kettleScalaLatestVersion`/
`kettleScalaLtsVersion` both `3.9.0` since commit `8c34f2c8`, 2026-10-02; there is no second leg to run, and
no version-override property was passed anywhere in this gate). Started 2026-10-16, log at
`/private/tmp/claude-501/phase86-gate.log`.

**Result:** `BUILD FAILED in 49m 8s` with 5 distinct failure clusters, none touching the files this phase
modified. Confirmed via `git diff --stat 57db84f8..HEAD -- '*/src/main/*'` (`57db84f8`, the commit
immediately before 86-01's first commit `5d915cfa`, is this phase's own pre-phase base), which lists exactly
the same six production files 86-01-SUMMARY.md already recorded: `kettle-mapper/src/main/kotlin/dev/kettle/
mapper/JvmErasure.kt`, `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation
.kt`, `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt`, `.../
ModuleFacadeRuntimeBacking.kt`, `.../RuntimeBackingSidecarFormat.kt` (the in-plan sidecar-round-trip
deviation fix), `.../RuntimeBackingSpec.kt`. 86-02 itself made zero production changes: its own diff touches
only test/fixture/docs/build files (`kettle-testkit/src/test/.../ArrowConsumerProofTest.kt`,
`kettle-testkit/src/arrowGlueFixture/.../ArrowGlue.kt`, `kettle-testkit/build.gradle.kts`,
`docs/FEATURE_PARITY.md`, `docs/SUPPORT.md`).

Every one of the 5 failures was reproduced **fresh, in this plan's own disposable worktree, against this
phase's own pre-phase base commit `57db84f8`** (`git worktree add --detach /private/tmp/claude-501/
kettle-86-base 57db84f8`), per this plan's own explicit instruction not to cite Phase 83/84/85's own
`*-GATE-EVIDENCE.md` reproductions (those ran on different base commits). Each reproduction command and its
output is recorded under "Failures" below; the worktree was removed afterward (`git worktree remove
/private/tmp/claude-501/kettle-86-base`, confirmed via `git worktree list` showing only the main tree).

## Premise correction this phase's gate re-confirms

ROADMAP Phase 86 SC2 was corrected mid-plan (86-01, dated 2026-10-16): the original wording ("both tables
updated in sync" to `Void`) was measured insufficient — flipping both `REFERENCE_ALIASES["scala.Nothing"]`
rows removes the skip, but scalac 3.9.0 still links the Scala call site against `scala.runtime.Nothing$`
(javap on `scala-library-3.9.0`'s `Predef.???`: `()Lscala/runtime/Nothing$;`), so the real call throws
`NoSuchMethodError`. The real fix keeps `REFERENCE_ALIASES` untouched (byte-identical in both
`JvmDescriptors.kt` and `kettle-mapper`'s `JvmErasure.kt`) and adds a separate, emitter-only
`KOTLINC_HOST_ALIASES` table (`scala.Nothing -> java.lang.Void`) used only for the HOST descriptor, bridged
to the facade's own `Nothing$`-typed descriptor with a `CHECKCAST` in the forwarder body (86-01-SUMMARY.md).
This gate's own `ErasureTableAgreementTest` (22 tests, fresh re-run below) re-confirms both
`REFERENCE_ALIASES` tables still agree row for row and that the host-only mapping is emitter-only.

## Re-confirmed success criteria

- **SC1** (a real Scala 3 consumer calls a Kotlin package-facade member whose signature includes a
  `Nothing`-typed parameter or return — Arrow's `Raise` DSL, or an equivalent fixture — and it executes
  correctly on a real JVM instead of the forwarder being skipped):
  - Fixture route: `NothingErasureAcceptanceTest` (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/
    NothingErasureAcceptanceTest.kt`) — all 3 methods PASSED in the gate log (lines 7965/7967/7969): the
    metadata-path and IR-plugin-path `Nothing`-returning top-level/extension/object members execute from
    Scala, and the `Nothing?`-parameter forwarders execute reflectively on a real JVM.
  - Real-library route: `ArrowConsumerProofTest > the real Raise getValue and raise forwarders are
    runtime-backed, not skipped, for a Nothing-typed position` and `> Arrow's real context-parameter raise
    executes from a real Scala call through the derived facade` (new in 86-02,
    `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt`) — both PASSED,
    confirmed fresh with a cleared `~/.kettle/consumer-cache`
    (`./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest" --rerun`,
    all 15 methods PASSED, `BUILD SUCCESSFUL in 35s`, 2026-10-17).
- **SC2** (the forwarder's HOST descriptor erases `Nothing` to kotlinc's real `Ljava/lang/Void;` while the
  Scala-facing FACADE descriptor keeps scalac's own `Lscala/runtime/Nothing$;`, bridged in the forwarder
  body, and the two scalac-side erasure tables are confirmed in agreement by a test that pins them):
  - `JvmDescriptorsTest` (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt`) —
    confirmed fresh (`./gradlew :kettle-tasty-emitter:test --rerun`), `TEST-dev.kettle.emitter
    .JvmDescriptorsTest.xml`: `tests="74" skipped="0" failures="0" errors="0"`.
  - `VarargOverloadDisambiguationTest` — `tests="15" skipped="0" failures="0" errors="0"`.
  - `ErasureTableAgreementTest` (new in 86-01, cross-module reflective table-agreement pin) —
    `tests="22" skipped="0" failures="0" errors="0"`.
  - `RuntimeBackingSpecTest` (the relaxed `Forwarder.init` invariant plus the `hostdesc` sidecar-token
    regression) — `tests="77" skipped="0" failures="0" errors="0"`.
  - `JvmErasureTest` (`kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmErasureTest.kt`, mirrored agreement
    cases) — confirmed fresh (`./gradlew :kettle-mapper:test --rerun`), `tests="18" skipped="0" failures="0"
    errors="0"`.
  - `ArrowConsumerProofTest`'s new descriptor-shape assertions read the derived facade's
    `RaiseKt$package$.getValue`/`RaiseContextualKt$package$.raise` directly (via `ClassFileFacts`) and
    confirm each keeps the scalac-erased `Nothing$`-typed shape a Scala call site links against — PASSED
    above.
- **SC3** (Arrow's `Raise` DSL call sites affected by this specific gap are re-measured against real
  published Arrow and no longer appear in the derivation skip list): measured verbatim in this plan's
  Task 1. Pre-fix `d.skipped` (10 entries, derived with the five 86-01 production files + the sidecar-format
  file temporarily reverted to `16564ba7~1`):
  ```
  Kettle: kettle: arrow/core/Result$package$.flatMap expected arrow/core/ResultKt.flatMap(Lkotlin/Result;Lkotlin/jvm/functions/Function1;)Lkotlin/Result;, but that host declares under 'flatMap': [flatMap(Ljava/lang/Object;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;]
  kettle: expected arrow/core/ResultKt.flatMap(Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;, but that host declares no such member (the real, bare-Object-descriptor method genuinely does not exist); skipped
  kettle: arrow/core/raise/RaiseKt$package$.result expected arrow/core/raise/RaiseKt.result(Lkotlin/jvm/functions/Function1;)Lkotlin/Result;, but that host declares under 'result': [result(Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;]
  kettle: arrow/core/raise/RaiseKt$package$.toResult expected arrow/core/raise/RaiseKt.toResult(Lkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function1;)Lkotlin/Result;, but that host declares under 'toResult': [toResult(Lkotlin/jvm/functions/Function2;Lkotlin/jvm/functions/Function2;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;, toResult(Lkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;, toResult(Lkotlin/jvm/functions/Function2;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;, toResult(Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;]
  kettle: arrow/core/raise/RaiseKt$package$.toResult expected arrow/core/raise/RaiseKt.toResult(Lkotlin/jvm/functions/Function1;)Lkotlin/Result;, but that host declares under 'toResult': [toResult(Lkotlin/jvm/functions/Function2;Lkotlin/jvm/functions/Function2;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;, toResult(Lkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;, toResult(Lkotlin/jvm/functions/Function2;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;, toResult(Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;]
  kettle: arrow/core/raise/RaiseKt$package$.getValue expected arrow/core/raise/RaiseKt.getValue(Larrow/core/raise/RaiseAccumulate$Value;Lscala/runtime/Nothing$;Lkotlin/reflect/KProperty;)Ljava/lang/Object;, but that host declares under 'getValue': [getValue(Larrow/core/raise/RaiseAccumulate$Value;Ljava/lang/Void;Lkotlin/reflect/KProperty;)Ljava/lang/Object;]
  kettle: expected arrow/core/raise/RaiseKt.toResult()Ljava/lang/Object;, but that host declares no such member (the real, bare-Object-descriptor method genuinely does not exist); skipped
  kettle: arrow/core/raise/context/RaiseContextualKt$package$.result expected arrow/core/raise/context/RaiseContextualKt.result(Lkotlin/jvm/functions/Function1;)Lkotlin/Result;, but that host declares under 'result': [result(Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;]
  kettle: arrow/core/raise/context/RaiseContextualKt$package$.raise expected arrow/core/raise/context/RaiseContextualKt.raise(Larrow/core/raise/Raise;Ljava/lang/Object;)Lscala/runtime/Nothing$;, but that host declares under 'raise': [raise(Larrow/core/raise/Raise;Ljava/lang/Object;)Ljava/lang/Void;]
  kettle: arrow/core/raise/context/RaiseContextualKt$package$.bind expected arrow/core/raise/context/RaiseContextualKt.bind(Larrow/core/raise/ResultRaise;Lkotlin/Result;)Ljava/lang/Object;, but that host declares under 'bind': [bindNel(...), bindOrAccumulate(...), bindAllOrAccumulate(...), bindNelOrAccumulate(...), bind(Larrow/core/raise/Raise;Lkotlin/jvm/functions/Function2;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;, bind(Larrow/core/raise/Raise;Larrow/core/Either;)Ljava/lang/Object;, bind(Larrow/core/raise/SingletonRaise;Larrow/core/Option;)Ljava/lang/Object;, bind(Larrow/core/raise/SingletonRaise;Ljava/lang/Object;)Ljava/lang/Object;, bind(Larrow/core/raise/ResultRaise;Ljava/lang/Object;)Ljava/lang/Object;, bindAllEither(...), bindAllOption(...), bindAllNullable(...), bindAllResult(...)]
  ```
  Post-fix `d.skipped` (8 entries, re-confirmed on the real, unmodified tree, byte-identical to the pre-fix
  list's other 8 entries, confirmed programmatically — zero new entries, zero `Nothing$`-naming entries):
  the same 8 entries above, minus the `getValue` and `raise` entries naming `Lscala/runtime/Nothing$;`.
  `ArrowConsumerProofTest > the real Raise getValue and raise forwarders are runtime-backed, not skipped,
  for a Nothing-typed position` and `> unrelated Raise DSL skips are still present and no new skip appeared`
  (both new in 86-02) pin exactly this — PASSED above.

## No-regression suites

- `Scala3TypeMappingTest` (`kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt`) —
  confirmed fresh (`./gradlew :kettle-mapper:test --rerun`), `tests="75" skipped="0" failures="0" errors="0"`.
- `RepeatedParamShapeAcceptanceTest` (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/
  RepeatedParamShapeAcceptanceTest.kt`) — `tests="4" skipped="0" failures="0" errors="0"`.
- `ModuleFacadeRuntimeBackingTest` (the `CHECKCAST` bridge's own host module) — `tests="30" skipped="0"
  failures="0" errors="0"`.
- `SuspendRuntimeBackingTest` (zero interaction with the Nothing/Void split; the suspend direct-bridge
  divergence explanation in `RuntimeBackingSpec.Forwarder.init` stays a separate branch) — `tests="12"
  skipped="0" failures="0" errors="0"`.
- The 8 pre-fix unrelated `kotlin.Result`/`bind`-ambiguity skip entries (owned by Phase 88,
  `VALCLASS-12`/`RAISE-01`) are explicitly pinned present and unchanged, not merely left alone — see SC3
  above.

## Zero-regression guards

- `git diff --stat 57db84f8..HEAD -- '*/src/main/*'` lists exactly the six files 86-01 already fixed
  (`JvmErasure.kt`, `VarargOverloadDisambiguation.kt`, `JvmDescriptors.kt`,
  `ModuleFacadeRuntimeBacking.kt`, `RuntimeBackingSidecarFormat.kt`, `RuntimeBackingSpec.kt`), confirming
  86-02 made zero production changes.
- Explicit targeted re-run of the two modules this phase's production diff touches, forced fresh with
  `--rerun` (not relying on the full gate's up-to-date cache state):
  `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --rerun` — **BUILD SUCCESSFUL in 2m 29s**, zero
  failures.
- `ArrowConsumerProofTest` (15 methods, including the 3 new in this plan) and `ArrowGlueFixtureHygieneTest`
  (4 methods) re-run fresh with a cleared `~/.kettle/consumer-cache`:
  `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest" --tests
  "*ArrowGlue*" --rerun` — all 19 PASSED, `BUILD SUCCESSFUL`.
- No version-override property was passed anywhere in this plan's gate or targeted re-runs;
  `gradle.properties` confirms `kettleScalaLtsVersion`/`kettleScalaLatestVersion` both `3.9.0`.

## Failures (all pre-existing, all reproduced fresh on this phase's own base `57db84f8`)

1. **`kettle-runtime:compileTestScala`** — `RuntimeTestSupport.scala` fails to compile against the current
   Kotlin coroutines `Continuation` SPI (`resumeWith` signature / `@targetName` mismatch). Unrelated to
   `Nothing`/`Void` erasure; the file is untouched by either 86-01 or 86-02.
   - Gate text: `error overriding value context in trait Continuation of type kotlin.coroutines.CoroutineContext; ... object creation impossible, since def resumeWith(result: Object): Unit in trait Continuation ... is not defined ... method resumeWith has a different signature than the overridden declaration. three errors found`
   - Base reproduction: `cd /private/tmp/claude-501/kettle-86-base && ./gradlew :kettle-runtime:compileTestScala --rerun` → same three errors, byte-for-byte identical text, `BUILD FAILED in 49s`.
2. **`KettleKmpGroundTruthDualTargetTest > record linuxX64 measurements`** —
   `java.lang.IllegalArgumentException: Required value was null.` Unrelated KMP native-target ground-truth
   spike.
   - Base reproduction: `./gradlew :kettle-gradle-plugin:test --tests "*KettleKmpGroundTruthDualTargetTest*" --rerun` → same `FAILED` with identical exception text, `BUILD FAILED in 2m 18s`.
3. **`DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive match`**
   — `java.lang.IncompatibleClassChangeError: class kettle.dataobj.Dot$ cannot implement sealed interface
   kettle.dataobj.Shape2`. Unrelated to `Nothing`/`Void` erasure (sealed-interface `data object` matching).
   - Base reproduction: `./gradlew :kettle-testkit:test --tests "*DataObjectFixtureTest*" --rerun` → same `IncompatibleClassChangeError`, identical text, `BUILD FAILED in 33s`.
4. **`RequestBodyFixtureTest > a Scala subclass implements only the genuinely abstract members`** —
   `scalac -Werror` compile fails on `kindLike` missing a `@targetName` annotation; the test's own assertion
   message states "Before the fix this is the required RED", naming a different, unrelated, in-flight fix.
   - Base reproduction: `./gradlew :kettle-testkit:test --tests "*RequestBodyFixtureTest*" --rerun` → same `AssertionFailedError` and compiler error text, `BUILD FAILED in 21s`.
5. **`MillPluginArrowValidationTest` / `SbtPluginArrowValidationTest`** (both: "real published Arrow ...
   compiles and executes on a real JVM") — both fail on the known `kettle-sbt-mill-validation-triage` symptom:
   the resolved `kotlin-stdlib-2.4.0.jar` is not byte-identical to the probe jar
   (`expected: <2226de463d...>` vs `was: <ccb14ff83f...>`).
   - Base reproduction: `./gradlew :kettle-gradle-plugin:test --tests "*MillPluginArrowValidationTest*" --tests "*SbtPluginArrowValidationTest*" --rerun` → both fail with the identical sha256 pair and identical assertion text, `BUILD FAILED in 7m 4s`.

All 5 failures reproduce byte-for-byte on this phase's own pre-phase base commit `57db84f8`, in a disposable
worktree created and removed for this purpose (`git worktree list` after removal shows only the main tree).
None touch `kettle-mapper`, `kettle-tasty-emitter`, or the `Nothing`/`Void`/Arrow-consumer-proof surface this
phase added or depends on. Phase 86 introduces zero regressions. Each reproduction above ran fresh on THIS
phase's own base commit `57db84f8` — not cited from Phase 83/84/85's own gate-evidence files, which ran on
different base commits.

## Reproduction method

`git worktree add --detach /private/tmp/claude-501/kettle-86-base 57db84f8` (`57db84f8` = the commit
immediately before 86-01's first commit `5d915cfa`, confirmed via `git log --oneline 5d915cfa~1 -1`). Ran
each failing test's own targeted command there with `--rerun`, in sequence (same working tree, to avoid
concurrent-Gradle-daemon build-dir contention): `:kettle-runtime:compileTestScala`, `:kettle-gradle-plugin:test
--tests "*KettleKmpGroundTruthDualTargetTest*"`, `:kettle-testkit:test --tests "*DataObjectFixtureTest*"`,
`:kettle-testkit:test --tests "*RequestBodyFixtureTest*"`, `:kettle-gradle-plugin:test --tests
"*MillPluginArrowValidationTest*" --tests "*SbtPluginArrowValidationTest*"`. All 5 reproduced the identical
failure text recorded above. `git worktree remove /private/tmp/claude-501/kettle-86-base` afterward.

## Concurrent-work note

A separate, independent process committed Phase 87's research/validation/plan docs (`b4db2659`, `62bfeec9`,
`6fbc5881`, `d7bc9017`) into this same working tree while this phase's gate ran in the background. Those
commits are docs-only (`.planning/phases/87-*`, a `.planning/ROADMAP.md` edit confined to Phase 87's own
section) — confirmed via `git diff --stat f35d96e1..HEAD` showing no `*/src/main/*` file. This gate itself
launched against this plan's own `f35d96e1` (immediately after 86-02's docs commit) and completed before
those Phase 87 commits landed, so its result is unaffected by them.

**PHASE86-GATE: PASS (disclosed: 5 pre-existing failure clusters, each freshly reproduced on this phase's own
base commit `57db84f8` in a disposable worktree; zero regressions from this phase's changes; zero production
source changes beyond 86-01's own six-file fix)**
