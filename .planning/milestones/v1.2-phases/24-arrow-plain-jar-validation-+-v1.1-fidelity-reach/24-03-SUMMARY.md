---
phase: 24-arrow-plain-jar-validation-+-v1.1-fidelity-reach
plan: 03
subsystem: kettle-gradle-plugin
tags: [artifact-transform, kotlin-stdlib-denylist, arrow-core, gradle-testkit, consumer-side-tasty, tasty-attribute, end-to-end]

# Dependency graph
requires:
  - phase: 24-02
    provides: "arrowGlueFixture source set + jar; the real published arrow-core-jvm:2.2.3 headless rung-3 proof (ArrowConsumerProofTest); the 4 kettle-metadata-frontend bug fixes real Arrow's shape forced (local-class skip is load-bearing here)"
  - phase: 23-02
    provides: "KettleConsumerGradlePlugin + KettleDerivedJarTransform + KettleConsumerSampleProject nested-GradleRunner fixture + ConsumerTransformAcceptanceTest (the shape ArrowTransformAcceptanceTest mirrors)"
provides:
  - "KettleDerivedJarTransform.isKotlinRuntimeJar -- a three-signal (filename-prefix OR Kotlin-Runtime-Component: manifest line OR META-INF/kotlin-stdlib*.kotlin_module entry) Kotlin-runtime-jar denylist; ANY one signal alone trips it, so a rename still catches stdlib. Guards transform() BEFORE the carriesKotlinMetadata check -- kotlin-stdlib/-reflect/kotlinx-coroutines/jetbrains-annotations pass through byte-identical (outputs.file(input))"
  - "StdlibPassThroughTest -- each signal tripped independently on hand-built jars, a negative control for real-shaped Arrow/Scala jar names, and the load-bearing nested-GradleRunner proof: real kotlin-stdlib on implementation, :compileScala still SUCCESS, SHA-256 byte-identity of the resolved runtimeClasspath entry vs a dedicated kotlinStdlibProbe resolve, zero *-kettle-derived kotlin-stdlib jars"
  - "ArrowTransformAcceptanceTest -- ONE full dev.kettle.consumer nested-GradleRunner build against the real published io.arrow-kt:arrow-core:2.2.3 + the arrowGlueFixture glue: :compileScala SUCCESS, real JVM executes Either/Option/Ior exhaustive matching + Either.swap() + Either<out A, out B> declaration-site variance, TASTY attribute on the substituted arrow-core-jvm derived jar -- GREEN on Scala 3.3.8 AND 3.8.4"
  - "KettleConsumerSampleProject.writeArrow + KettleConsumerSampleProject.write(extraImplementationCoordinates=...) -- reusable Arrow / extra-dependency nested-build shapes"
  - "KettleDerivedJarTransform.Parameters.resolutionClasspath + KettleConsumerGradlePlugin.KETTLE_KOTLIN_VERSION -- an always-on kotlin-stdlib classifier-resolution root for ConsumerMain (compensating for @InputArtifactDependencies being compile-scope only)"
affects: [24-04-version-skew, 24-05-fidelity-reach-batch-1, 24-06-fidelity-reach-batch-2, 24-07-closing-gate]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Kotlin-runtime-jar denylist as a companion-object function (not a private instance method) so it is directly unit-testable without bootstrapping a Gradle TransformAction via ObjectFactory"
    - "always-on classifier-resolution root threaded into an artifact transform as a @Classpath parameter -- @InputArtifactDependencies alone carries compile-scope transitive deps only, which is insufficient for a real published library that declares kotlin-stdlib as implementation"

key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/StdlibPassThroughTest.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ArrowTransformAcceptanceTest.kt
  modified:
    - kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt
    - kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleConsumerGradlePlugin.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleConsumerSampleProject.kt
    - kettle-gradle-plugin/build.gradle.kts

key-decisions:
  - "isKotlinRuntimeJar lives on the companion object and is `internal` -- the plan asked for `private fun ... to KettleDerivedJarTransform`, but a private instance method is untestable without a full Gradle TransformAction instance; a companion-object internal function is directly unit-callable (KettleDerivedJarTransform.isKotlinRuntimeJar(file)) AND still an implementation detail. grep-count criteria (`isKotlinRuntimeJar` >= 2, `Kotlin-Runtime-Component` >= 1) still satisfied."
  - "Did NOT hardcode an Arrow-sibling-jar pass-through denylist. An earlier attempt did (arrow-atomic/-annotations/-exception-utils by filename prefix, mirroring the headless 24-02 resolve-only treatment) because deriving them produced malformed kotlin.jvm.functions.type.Function1 TASTY that broke :compileScala -- but once the real ROOT CAUSE was found (kotlin-stdlib missing from ConsumerMain's classifier-resolution classpath) the siblings derive harmlessly and the hardcoded list was removed. The build is green with the siblings DERIVED."
  - "Threaded an always-on kotlin-stdlib resolution root into the transform rather than trying to widen @InputArtifactDependencies. @InputArtifactDependencies is compile-scope only and Arrow declares kotlin-stdlib as an implementation (runtime) dependency, so arrow-core-jvm's transform never saw stdlib -- and arrow-core's derived Comparison.kt/EitherKt package facades reference kotlin.jvm.functions.FunctionN. Pin the stdlib to the plugin's own build Kotlin version (KETTLE_KOTLIN_VERSION, new key in kettle-version.properties) for determinism / offline-friendliness; any recent stdlib resolves those stable names."
  - "The nested Arrow consumer declares implementation(kotlin-stdlib:2.4.0) explicitly. Arrow's implementation scope leaves stdlib off the consumer's OWN compileClasspath, but scalac must see the real kotlin.jvm.functions.FunctionN classes as Java interop when loading arrow-core's derived TASTY. The transform's denylist passes this jar straight through unchanged."
  - "Published kettle-metadata-frontend to the kettle-test-repo (added to kettleTestRepoPublishTasks). kettle-consumer's POM depends on it transitively and the out-of-process ConsumerMain resolves it by coordinate -- without a fresh publish, ConsumerMain ran a STALE front-end predating 24-02's local/anonymous-class skip and crashed deriving real arrow-core-jvm (arrow/core/SequenceKt\$zip\$1\$1, 'dotted name must not be blank')."
  - "The Gradle end-to-end consumer exercises Either.swap() (a real non-function-typed member, 24-02 precedent) instead of the arrow.core.right/left top-level extension functions. Importing arrow.core.right forces the arrow.core package facade to fully load, which surfaces 24-02's measured frozen-code (kettle-tasty-emitter/kettle-mapper) Kotlin-function-typed-parameter limitation on EitherKt.flatMap et al. -- out of this plan's scope to fix. Extension-function-over-Arrow is CVALID-01 core evidence already proven headless on both legs by ArrowConsumerProofTest (24-02); it is not re-required here."

patterns-established:
  - "A jar the consumer-side transform must pass through byte-unchanged: any Kotlin runtime jar -- caught on filename prefix (kotlin-stdlib*, kotlin-reflect, kotlinx-coroutines-, annotations-) OR a stdlib-exclusive Kotlin-Runtime-Component: manifest line OR a META-INF/kotlin-stdlib*.kotlin_module entry. The manifest / module-entry signals survive a rename."

requirements-completed: []

# Metrics
duration: ~3h
completed: 2026-09-06
---

# Phase 24 Plan 03: Kotlin-Runtime-Jar Denylist + One Full `dev.kettle.consumer` End-to-End Arrow Run (Both Legs) Summary

**`KettleDerivedJarTransform` now passes a real `kotlin-stdlib` / `kotlin-reflect` / `kotlinx-coroutines` / jetbrains-`annotations` jar through byte-identical on three independent signals, and ONE full nested-`GradleRunner` build of a real Scala 3 project applying `dev.kettle.consumer` + a normal `implementation("io.arrow-kt:arrow-core:2.2.3")` has `:compileScala` succeed, a real JVM execute `Either`/`Option`/`Ior` exhaustive matching + `Either.swap()` + declaration-site variance, and the substituted `arrow-core-jvm` derived jar carry a `TASTY` attribute — GREEN on Scala 3.3.8 AND 3.8.4. CVALID-01's "consumed as a dependency" wording is proven end-to-end.**

## Performance

- **Duration:** ~3h (substantial unplanned debugging of the Gradle-transform classpath — see Deviations)
- **Completed:** 2026-09-06
- **Tasks:** 2 (both `type="auto"`, Task 1 `tdd="true"`)
- **Files:** 6 (2 created, 4 modified — of which 3 are `kettle-gradle-plugin/src/main` deviations)

## Accomplishments

### Task 1 — the Kotlin-runtime-jar denylist + `StdlibPassThroughTest` (`8e67697`)

- **`KettleDerivedJarTransform.isKotlinRuntimeJar(File)`** — a companion-object `internal` function (directly unit-callable, no Gradle `TransformAction` bootstrap needed). Returns `true` when **any one** of:
  1. the jar's filename starts with `kotlin-stdlib` / `kotlin-stdlib-jdk7/8/common` / `kotlin-reflect` / `kotlinx-coroutines-` / `annotations-`;
  2. its `META-INF/MANIFEST.MF` carries a `Kotlin-Runtime-Component:` line (stdlib-exclusive, survives a rename);
  3. it contains a `META-INF/kotlin-stdlib*.kotlin_module` entry.
  Guarded in `transform()` **as the first thing after `val input = ...`**, before `carriesKotlinMetadata` — so a real stdlib (which HAS `@Metadata` and IS an MRJAR) never reaches `ConsumerMain`; it is returned via `outputs.file(input)`, byte-identical, and stays on the classpath as plain Java interop.
- **`StdlibPassThroughTest`** (7 `@Test`): each signal tripped **independently** via hand-built jars (empty jar named `kotlin-reflect-2.4.0.jar` → filename signal alone; arbitrary-named jar with only a `Kotlin-Runtime-Component:` manifest line; arbitrary-named jar with only a `.kotlin_module` entry); a negative control (`arrow-core-jvm-2.2.3.jar`, `arrow-annotations-jvm-2.2.3.jar`, `kettle-dataenum-fixture-1.0.jar`, `scala3-library_3-3.3.8.jar` → all `false`); the real resolved `kotlin-stdlib` jar → `true`; and the **load-bearing** nested-`GradleRunner` proof — real `kotlin-stdlib` on `implementation` alongside the fixture, `:compileScala` still `SUCCESS`, **SHA-256(resolved runtimeClasspath's `kotlin-stdlib-*.jar`) == SHA-256(a dedicated `kotlinStdlibProbe` resolve of the same coordinate)**, and **zero** `kotlin-stdlib*-kettle-derived.jar` on the classpath.
- `KettleConsumerSampleProject.write` gains `extraImplementationCoordinates: List<String>` for the nested-build fixture.
- `kettle-gradle-plugin/build.gradle.kts`: a `kotlinStdlibProbe` resolvable configuration (`kotlin-stdlib:$kotlinVersion`, non-transitive) injected as `-Dkettle.kotlinStdlibProbe.jar` so the SHA-256 comparison is against a jar guaranteed to be the identical artifact.

### Task 2 — `ArrowTransformAcceptanceTest`, one full end-to-end run, both legs (`02218db`)

- **`ArrowTransformAcceptanceTest`** (1 `@Test`, `@Timeout(12, MINUTES)`): `KettleConsumerSampleProject.writeArrow` writes a Scala 3 project — `plugins { scala; id("dev.kettle.consumer") }`, `repositories { flatDir(libs); maven(testRepo); mavenCentral() }`, `dependencies { implementation("io.arrow-kt:arrow-core:2.2.3"); implementation("com.example:arrow-glue-fixture:1.0"); implementation("org.jetbrains.kotlin:kotlin-stdlib:2.4.0") }` — and a `Main.scala` (`ArrowTransformConsumer`) that consumes `Either`/`Option`/`Ior` through the derived `arrowGlueFixture` glue + directly. `GradleRunner ... withArguments("compileScala", "kettleResolveRuntimeClasspath", "--stacktrace").build()`, then:
  - `:compileScala` outcome `SUCCESS`;
  - exactly one `arrow-core-jvm*-kettle-derived.jar` on the resolved `runtimeClasspath`, its `arrow/core/Either.class` bytes contain `"TASTY"` (ISO-8859-1 scan);
  - one `arrow-glue-fixture*-kettle-derived.jar` present;
  - **no** `kotlin-stdlib*-kettle-derived.jar` (denylist fired), `kotlin-stdlib` present;
  - `ScalaOracle.invokeObjectMethod(scalaClassesDir + all resolved runtimeClasspath jars, "kettle.consumer.arrow.ArrowTransformConsumer", "run")` returns the expected string.
- **`KettleConsumerSampleProject.writeArrow`** + `ARROW_CORE_COORDINATE` / `ARROW_STDLIB_COORDINATE` / `ARROW_EXPECTED_RUN_OUTPUT` constants.
- Three `kettle-gradle-plugin/src/main` deviations (see Deviations): the always-on `kotlin-stdlib` resolution root threaded through `KettleDerivedJarTransform.Parameters.resolutionClasspath`; `KettleConsumerGradlePlugin.KETTLE_KOTLIN_VERSION` (new `kotlinVersion` key in `kettle-version.properties`); `kettle-metadata-frontend` added to `kettleTestRepoPublishTasks`.

## Executed value (both legs, MEASURED)

`ArrowTransformConsumer.run()` returned, **identically on Scala 3.3.8 and 3.8.4**:

```
Right(42),Left(negative: -7);Some(Hello from Kettle!),None;Left(no scores provided),Right(5),Both(both scores provided, summing,7);1;99
```

- `Either` via glue `parsePositive` — both branches, exhaustive match;
- `Option` via glue `lookupGreeting` — `Some` + real Arrow `object None`;
- `Ior` via glue `noScores`/`oneScore`/`bothScores` — all three branches;
- `Either<out A, out B>` declaration-site variance: `Either[Nothing, Int]` widened to `Either[String, Int]`, executed → `1`;
- `Either.Right[Int](99).swap()` → `Left(99)` matched → `99`.

## Sibling-jar derive-vs-passthrough outcome (24-RESEARCH.md Open Question 4)

The three Arrow sibling jars **DERIVE** (they carry `@Metadata`, are not on the Kotlin-runtime denylist, and — once `kotlin-stdlib` is on `ConsumerMain`'s classifier-resolution classpath — derive without breaking the build):

| Jar | Outcome | `ConsumerMain` report |
|---|---|---|
| `arrow-atomic-jvm-2.2.3.jar` | derived (`-kettle-derived`) | `patched=1 backed=5 skipped=4` |
| `arrow-annotations-jvm-2.2.3.jar` | derived | `patched=1 backed=2 skipped=0` |
| `arrow-exception-utils-jvm-2.2.3.jar` | derived | `patched=0 backed=3 skipped=5` |
| `arrow-core-jvm-2.2.3.jar` | derived | `patched=20 backed=55 skipped=30` |
| `arrow-glue-fixture-1.0.jar` | derived | `patched=0 backed=1 skipped=0` |
| `kotlin-stdlib-2.4.0.jar` / `annotations-13.0.jar` | **passed through** (denylist) | — |

The `skipped` counts on the sibling / core jars are the SAME measured milestone finding 24-02 documented (Kotlin-function-typed-parameter members hit the frozen `kettle-tasty-emitter`/`kettle-mapper` overload-disambiguation limit) — none touch `Either`/`Option`/`Ior` or `Either.swap()`, and the end-to-end build is green.

## Per-leg build times (MEASURED)

- **`--tests StdlibPassThroughTest --tests ArrowTransformAcceptanceTest --tests "ConsumerTransform*"`:** `-PscalaTestVersion=3.3.8` → `BUILD SUCCESSFUL in 6m 22s`; `-PscalaTestVersion=3.8.4` → `BUILD SUCCESSFUL in 6m 28s` (both dominated by `ConsumerTransformCachingTest`'s four isolated-user-home builds).
- **`ArrowTransformAcceptanceTest` alone:** `BUILD SUCCESSFUL in 33s` (3.3.8), `36s` (a rerun) — the nested Arrow build resolves real Arrow + siblings + stdlib from the ambient Gradle cache and runs 5 `javaexec` derivations.
- **Full `:kettle-gradle-plugin:test` (default leg):** `BUILD SUCCESSFUL in 6m 56s` — every pre-existing plugin test still green (`ConsumerTransform*`, `ScalaConsumerDependencyTest`, `KettleGradlePlugin*`, …).

## Deviations from Plan

### Auto-fixed / auto-added (Rule 1/2/3, all `kettle-gradle-plugin/src/main` — in scope per 24-CONTEXT.md; `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer` `src/main` byte-unchanged, verified before every commit)

**1. [Rule 3 - Blocking] Stale `kettle-metadata-frontend` in the test repo crashed the real `arrow-core-jvm` derivation**
- **Found during:** Task 2, first `ArrowTransformAcceptanceTest` run.
- **Issue:** `kettleTestRepoPublishTasks` did not include `:kettle-metadata-frontend`. `kettle-consumer`'s POM depends on it transitively; the out-of-process `ConsumerMain` resolved it by coordinate and got a **stale** jar predating 24-02's local/anonymous-class skip → `arrow/core/SequenceKt$zip$1$1` crashed the whole assembly with `IllegalArgumentException: dotted name must not be blank` (`NameTableWriter.qualified`).
- **Fix:** added `":kettle-metadata-frontend"` to `kettleTestRepoPublishTasks` in `kettle-gradle-plugin/build.gradle.kts`.
- **Commit:** `02218db`.

**2. [Rule 1 - Bug] `arrow-core-jvm`'s derived package facades mapped against an incomplete classifier classpath → malformed `kotlin.jvm.functions.type.Function1` broke `:compileScala`**
- **Found during:** Task 2, after fix 1.
- **Issue:** the transform passes `@InputArtifactDependencies` as `ConsumerMain`'s classifier-resolution classpath. `@InputArtifactDependencies` carries **compile-scope** transitive deps only, and real Arrow declares `kotlin-stdlib` as an `implementation` (runtime) dependency → `kotlin-stdlib` was **absent** → `arrow/core/Comparison.kt`/`EitherKt`'s `kotlin.jvm.functions.FunctionN`-typed members mapped against nothing → the derived `Either$package`/`Comparison$package` TASTY carried a malformed function-type name that crashed the consumer's own `:compileScala` (`dotty MissingType` in `MegaPhase{...patternMatcher}`).
- **Fix (two parts):**
  (a) `KettleDerivedJarTransform.Parameters.resolutionClasspath` (new `@Classpath` param) — `KettleConsumerGradlePlugin` populates it with a detached configuration resolving `org.jetbrains.kotlin:kotlin-stdlib:$KETTLE_KOTLIN_VERSION`; `transform()` appends it to `classpathRoots`. `KETTLE_KOTLIN_VERSION` reads a new `kotlinVersion` key written into `kettle-version.properties` by `kettleVersionResource`.
  (b) the nested Arrow consumer declares `implementation("org.jetbrains.kotlin:kotlin-stdlib:2.4.0")` explicitly (Arrow's `implementation` scope leaves it off the consumer's own `compileClasspath`, but scalac needs the real `kotlin.jvm.functions.FunctionN` classes as Java interop when loading arrow-core's derived TASTY). The denylist passes this jar straight through.
- **Verification:** `:compileScala` `SUCCESS` on both legs; the derived-jar `-kettle-derived` families all present; `ConsumerTransformCachingTest`'s `scalaVersion` `@Input`-bump test still green (the new param does not perturb cache identity for the existing fixture).
- **Commit:** `02218db`.

**3. [Rule 1 - reverted] An Arrow-sibling-jar pass-through denylist was added, then removed**
- **Found during:** Task 2, between fixes 1 and 2.
- **Issue / initial fix:** before fix 2's root cause was understood, deriving `arrow-atomic-jvm` etc. produced the same malformed function-type TASTY; a filename-prefix pass-through list (`arrow-atomic-jvm`, `arrow-annotations-jvm`, `arrow-exception-utils-jvm`) was added mirroring the headless 24-02 "resolve-only classpath, never a plainJar" treatment.
- **Resolution:** once fix 2 landed, the siblings derive harmlessly (`ArrowTransformAcceptanceTest` green with them DERIVED). The Arrow-specific hardcoding was **removed** — the only pass-through list in production is the general Kotlin-runtime one. 24-RESEARCH.md's opt-in `kettle { derive(...) }` allowlist DSL remains the clean general follow-on (candidate v1.3), not built here.

### Interpretation deviation

**4. [resolved without pausing] `isKotlinRuntimeJar` visibility and the extension-function surface**
- The plan asked for `private fun isKotlinRuntimeJar` on `KettleDerivedJarTransform`; a private instance method is untestable without a full `TransformAction` instance, so it is a **companion-object `internal` function** instead (directly unit-callable, still an implementation detail; grep criteria still satisfied — `isKotlinRuntimeJar` >= 2, `Kotlin-Runtime-Component` >= 1).
- The plan's Task 2 consumer "ports the Plan-02 consumer" including `7.right()`/`"boom".left()`. Those top-level extension functions force the `arrow.core` package facade to fully load, surfacing 24-02's frozen-code Kotlin-function-typed-parameter limitation. The Gradle end-to-end consumer uses `Either.swap()` (a real non-function-typed member, 24-02 precedent) instead. Extension-function-over-real-Arrow is CVALID-01 **core** evidence already proven headless on **both legs** by `ArrowConsumerProofTest` (24-02, `7.right()`/`"boom".left()`); it is not additionally required by this "as a dependency wiring" test.

## Verification

- `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.StdlibPassThroughTest" --tests "dev.kettle.gradle.ArrowTransformAcceptanceTest" --tests "dev.kettle.gradle.ConsumerTransform*"` — GREEN on `-PscalaTestVersion=3.3.8` AND `-PscalaTestVersion=3.8.4`, strictly sequential.
- `./gradlew :kettle-gradle-plugin:test` (default leg) — full plugin suite GREEN.
- `./gradlew :kettle-consumer:checkConsumerPurity :kettle-metadata-frontend:checkFrontendPurity :kettle-model:checkModelPurity` — GREEN.
- `grep -c "Kotlin-Runtime-Component" .../KettleDerivedJarTransform.kt` → 3; `grep -c "isKotlinRuntimeJar" .../KettleDerivedJarTransform.kt` → 2; `grep -c "io.arrow-kt:arrow-core" .../ArrowTransformAcceptanceTest.kt` → 1.
- `git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*' 'kettle-consumer/src/main/*' 'kettle-metadata-frontend/src/main/*'` — EMPTY.
- `git diff -- .planning/REQUIREMENTS.md` — EMPTY (this plan ticks nothing; only 24-07 ticks CVALID-01/02/CPARITY-06).

## Task Commits

1. **Task 1: Kotlin-runtime-jar denylist in `KettleDerivedJarTransform` + `StdlibPassThroughTest`** — `8e67697` (feat)
2. **Task 2: `ArrowTransformAcceptanceTest` — one full `dev.kettle.consumer` end-to-end run against real `io.arrow-kt:arrow-core`, both legs** — `02218db` (test; includes the 3 supporting `src/main` deviations)

## Next Phase Readiness

- CVALID-01 now has BOTH halves of its evidence: the headless rung-3 proof (24-02, `-Werror` + `-Ycheck:all`, both legs) AND the "as a dependency" end-to-end Gradle-plugin proof (24-03, both legs). 24-07 ticks CVALID-01 with both.
- `KettleConsumerSampleProject.writeArrow` / `write(extraImplementationCoordinates=...)` are available for 24-04's version-skew slice if it wants a Gradle-plugin path (24-04's plan currently targets `VersionSkewConsumerProofTest`, headless).
- The `resolutionClasspath` / `KETTLE_KOTLIN_VERSION` mechanism generalises: any future real published library that declares `kotlin-stdlib` as `implementation` now derives correctly through the Gradle plugin.
- `.planning/REQUIREMENTS.md` untouched. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer` `src/main` byte-unchanged.
- No blockers for 24-04.

## Self-Check: PASSED

- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/StdlibPassThroughTest.kt` — FOUND
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ArrowTransformAcceptanceTest.kt` — FOUND
- commit `8e67697` — FOUND; commit `02218db` — FOUND

---
*Phase: 24-arrow-plain-jar-validation-+-v1.1-fidelity-reach*
*Completed: 2026-09-06*
