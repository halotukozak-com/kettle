# Version configuration

`gradle.properties` is the single source of truth for every Kotlin and Scala 3 version this project builds and
tests against. It is the only file readable from BOTH settings scope (`providers.gradleProperty`, which
`settings.gradle.kts`'s `pluginManagement` block needs to select the Kotlin Gradle Plugin version) and project
scope (`findProperty`, which every module's `build.gradle.kts` uses). A Gradle version catalog
(`gradle/libs.versions.toml`) is explicitly unreachable from settings files ("plugins declared in a version
catalog cannot be used within settings files or settings plugins"), and its aliases cannot be overridden with
`-P` at invocation time the way a plain Gradle property can. `gradle.properties` is therefore the only file that
satisfies both constraints at once.

## The knobs

| Property                   | Default today | Drives                                                                                                                                                                                                          | Override flag           |
|-----------------------------|----------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------|
| `kettleKotlinVersion`       | `2.5.0-Beta2`  | The Kotlin Gradle Plugin applied to every module (via `pluginManagement` in `settings.gradle.kts`), `org.jetbrains.kotlin:kotlin-compiler` (the compiler-plugin SPI and the compiler kctfork drives in-process), `org.jetbrains.kotlin:kotlin-gradle-plugin-api`, and the `kettle.kotlinVersion` system property feeding `KettleSampleProject`'s GradleRunner fixture. It is also the current line of the Kotlin test matrix below. `-PkotlinVersion` changes Kettle's own build for this line only (for experiments); it does not change which Kotlin line the test matrix exercises. | `-PkotlinVersion=<X>`   |
| `kettleKotlinLine19Version` | `1.9.25`       | A frozen test-matrix line (final 1.9.x patch): drives the compiler-plugin suite's `testKt19` compiler and the real-kotlinc skew fixture; never used to build Kettle's own modules. | n/a (edit `gradle.properties`) |
| `kettleKotlinLine20Version` | `2.0.21`       | Same role as `kettleKotlinLine19Version` above, for `testKt20` and this line's skew fixture.                   | n/a (edit `gradle.properties`) |
| `kettleKotlinLine21Version` | `2.1.21`       | Same role as `kettleKotlinLine19Version` above, for `testKt21` and this line's skew fixture.                   | n/a (edit `gradle.properties`) |
| `kettleKotlinLine22Version` | `2.2.21`       | Same role as `kettleKotlinLine19Version` above, for `testKt22` and this line's skew fixture.          | n/a (edit `gradle.properties`) |
| `kettleKotlinLine23Version` | `2.3.21`       | Same role as `kettleKotlinLine19Version` above, for `testKt23` and this line's skew fixture.          | n/a (edit `gradle.properties`) |
| `kettleKotlinLine24Version` | `2.4.21`       | Same role as `kettleKotlinLine19Version` above, for `testKt24` and this line's skew fixture.          | n/a (edit `gradle.properties`) |
| `kettleScalaLatestVersion`  | `3.9.0`        | The default Scala 3 version the `scalaOracle` configuration resolves in `kettle-testkit`/`kettle-tasty-emitter`/`kettle-compiler-plugin`/`kettle-gradle-plugin`                                              | `-PscalaTestVersion=<X>` |
| `kettleScalaLtsVersion`     | `3.9.0`        | The CI LTS leg: the one leg on which lint, build and the six Kotlin-line jobs run. Must be one of `kettleScalaPushLegs`. | `-PscalaTestVersion=<X>` |
| `kettleScalaPushLegs`       | `3.3.9,3.9.0,next` | The Scala versions every push builds. The first token must be a 3.3.x patch (the TASTy floor leg); `next` is replaced at run time by the newest Maven Central release above the LTS. | n/a (edit `gradle.properties`) |
| `kettleScalaNonBlockingLegs` |               | Legs allowed to fail without failing the run; the floor and LTS legs may not be listed. An empty value (the current setting) makes `next` blocking. | n/a (edit `gradle.properties`) |
| `kettleScalaNightlyRepo`    | unset          | Adds the Scala nightly repository to resolution. Only the manually triggered nightly workflow passes it; push CI never does. | `-PkettleScalaNightlyRepo=true` |

These four consumption sites for `kettleKotlinVersion` are deliberately NOT independently overridable: the Kotlin
compiler-plugin and Gradle-plugin SPIs are `@ExperimentalCompilerApi` and are not source/binary stable across
Kotlin releases, so allowing them to diverge could compile against one API shape while kctfork loads a different
compiler at runtime.

## Deliberately NOT a knob

`tastyCore` in `gradle/libs.versions.toml` is Kettle's own production compile dependency — the version of
`org.scala-lang:tasty-core_3` that `kettle-tasty-emitter`'s buffer/tag/hash pickler primitives are written
against. It is pinned independently in the version catalog, not in `gradle.properties`, so a test-matrix change
can never silently change what Kettle itself compiles against. It used to equal `kettleScalaLatestVersion` at
`3.8.4` — until `kettleScalaLatestVersion` moved to `3.9.0` while `tastyCore` deliberately stayed pinned at
`3.8.4`, exactly the divergence this independent pin was designed to permit. `tastyCore` was not bumped even
though `org.scala-lang:tasty-core_3:3.9.0` genuinely exists on Maven Central, because Kettle emits TASTy
28.3-0 and consumes only tag/buffer/hash primitives whose values and meanings TASTy's own compatibility
contract holds stable across minor versions — nothing Kettle writes needs a tag introduced after 28.3. The
two values sharing a value was never a construction, only a historical accident that has now ended: this is a
deliberate, re-derivable no-bump decision, not an oversight, and it holds any time `kettleScalaLatestVersion`
moves again.

## Toolchain and pinned versions

| Component                      | Version                                                                   | Where it is pinned |
|--------------------------------|---------------------------------------------------------------------------|--------------------|
| Gradle                         | 9.9.1 (wrapper)                                                           | `gradle/wrapper/gradle-wrapper.properties` |
| JDK (toolchain)                | 21                                                                        | `jvmToolchain(21)` in the module build scripts |
| Kotlin                         | 2.5.0-Beta2 (build; tested Kotlin lines: see `docs/COMPATIBILITY.md`)     | `kettleKotlinVersion` in `gradle.properties` |
| Scala 3, floor leg             | 3.3.9 (TASTy 28.3-0 acceptance)                                           | `kettleScalaPushLegs` |
| Scala 3, LTS leg               | 3.9.0                                                                     | `kettleScalaLtsVersion` |
| Scala 3, next leg              | newest release above the LTS, blocking (resolved when CI runs)        | `kettleScalaPushLegs`, `kettleScalaNonBlockingLegs` |
| tasty-query                    | 1.10.0                                                                    | `tastyQuery` in `gradle/libs.versions.toml` |
| tasty-core                     | 3.8.4                                                                     | `tastyCore` in `gradle/libs.versions.toml` |
| JUnit Jupiter                  | 5.14.4                                                                    | `junit` in `gradle/libs.versions.toml` |
| kctfork                        | 0.14.0 (0.4.1 / 0.6.0 / 0.7.1 / 0.9.0 / 0.12.1 / 0.14.0 for the 1.9 / 2.0 / 2.1 / 2.2 / 2.3 / 2.4 test lines) | `kctfork` and the per-line `kctfork-core-ktNN` entries in `gradle/libs.versions.toml` |
| sbt (`kettle-sbt-plugin` target) | 1.10.7 (sbt 1.x line) and 2.0.4 (sbt 2.x line, selected with `-Dsbt.version=2.0.4`) | `kettle-sbt-plugin/project/build.properties` |

`tasty-core` is Kettle's own production compile dependency and stays at `3.8.4` although the Scala 3 LTS leg is
`3.9.0`. The two are independent pins, not a typo (see "Deliberately NOT a knob" above).

Kotlin and Scala 3 versions live in `gradle.properties` as Gradle properties; everything else lives in
`gradle/libs.versions.toml`. Version ranges are not permitted in either file: a range would let JUnit resolve to a
6.x release, and neither kctfork nor the Kotlin test framework are verified against JUnit 6 yet.

## Running the build

```bash
./gradlew build                                   # default leg (kettleScalaLatestVersion)
./gradlew build -PscalaTestVersion=3.9.0          # LTS leg, same as CI
./gradlew build -PkotlinVersion=2.4.20            # override the Kotlin version for one invocation
./gradlew -q printResolvedVersions                # which Kotlin/Scala versions did this build resolve?
./gradlew :kettle-testkit:test                    # harness only
./gradlew :kettle-model:checkModelPurity          # fails the build if kettle-model gains a compiler/Scala dependency
```

The Gradle daemon needs a supported JDK to run on. If your `JAVA_HOME` points at an unsupported JDK, set it
explicitly before invoking the wrapper, for example `export JAVA_HOME=$(/usr/libexec/java_home -v 21)` on macOS.
Compilation and tests themselves always run on the JDK 21 toolchain regardless of which JDK launches Gradle.

`kettle-sbt-plugin` is intentionally not part of this Gradle build (it is not in the `include(...)` list of
`settings.gradle.kts`): it is built and published only through the real `sbt` launcher, because sbt plugins publish
under sbt's own Ivy cross-version convention, which has no Gradle-buildable equivalent. See
[`modules.md`](modules.md).

## Checking what a build resolved

`./gradlew -q printResolvedVersions` prints five `key=value` lines showing exactly what a given invocation
resolved:

```
kettleKotlinVersion=2.5.0-Beta2
kettleKotlinGradlePluginStdlib=2.5.0-Beta2
kettleScalaTestVersion=3.9.0
kettleScalaLtsVersion=3.9.0
kettleKotlinMatrix=1.9.25,2.0.21,2.1.21,2.2.21,2.3.21,2.4.21,2.5.0-Beta2
```

`kettleKotlinMatrix` is the CONFIGURED seven-line Kotlin test matrix (`kettleKotlinLine19Version` ..
`kettleKotlinLine24Version`, then `kettleKotlinVersion`, in that order) -- it always reflects
`gradle.properties`, never a `-PkotlinVersion` override, because that flag only ever changes
`kettleKotlinVersion`'s own single build-time pin, not which lines the test matrix itself runs.

`kettleKotlinGradlePluginStdlib` is the only observable proof that `settings.gradle.kts`'s `pluginManagement`
plugin-version override actually took effect: a Gradle plugin's own applied version is not visible in any
dependency report, but the `kotlin-stdlib` version that plugin puts on `:kettle-model`'s `compileClasspath` is —
so this line resolves that classpath (via a task owned by `:kettle-model` itself, to stay project-lock-safe under
this repo's `org.gradle.parallel=true`) and reports what it actually found.

## The Kotlin test matrix: what runs where

1. Kettle's own modules are built once per CI job, always with `kettleKotlinVersion` — never with any of the
   `kettleKotlinLine19Version`..`kettleKotlinLine24Version` keys.
2. `kettle-testkit` compiles one fixture source tree (`src/skewFixture/common` + `src/skewFixture/kotlin`)
   with each line's real `kotlinc` out-of-process, via `JavaExec` + `K2JVMCompiler`: tasks
   `skewFixtureKt19Jar` through `skewFixtureKt24Jar` compile it with the 1.9 through 2.4 lines, and
   `skewFixtureKt25Jar` compiles it with the pinned current line (`kettleKotlinVersion`).
   `SkewFixtureHygieneTest` and `VersionSkewConsumerProofTest` check each resulting jar and drive it through
   the real consumer path and a real Scala 3 compile/run. The fixture covers seven construct categories: data
   class, enum, generics, sealed hierarchy, suspend fn, value class, and KMP `expect`/`actual`.
3. Every Scala-leg CI job runs `./gradlew build`, which includes `:kettle-testkit:test` — so every Kotlin
   line covered by a skew fixture is already crossed with every Scala leg, with no separate Kotlin axis in
   the CI job matrix.
4. `kettle-compiler-plugin`'s own compiler-plugin (IR) path runs per Kotlin line too, via distinct Gradle
   TASK NAMES — never a `-P` flag. `:kettle-compiler-plugin:test` runs the shared `src/test/kotlin` suite
   against the current line (`kettleKotlinVersion`) with kctfork `0.14.0`; `testKt19` through `testKt24` run
   the IDENTICAL shared suite in-process against each frozen older line. All seven tasks (`test` plus the
   six `testKtNN` tasks) are produced by one `registerKotlinLineTestTask(...)` Gradle helper, called once per
   older line with that line's opt-ins and flags.

   Lines 2.0 to 2.4 run the one plugin jar: the shared `src/main` classes plus every compat band (see below), exactly as
   the published jar ships them. Only line 1.9 keeps a `main` source set of its own (`mainKt19`), built from the shared
   source without `compat/` plus the seam directories listed below, because the shared code does not load on 1.9.

   | Kotlin line | Task | kctfork pin | Served by | Per-line flags |
   |---|---|---|---|---|
   | `1.9.25` | `testKt19` | `0.4.1` | `mainKt19` with `compatPre22`, `compatKt19`, `compatPluginIdDirect`, `compatIrTypeLegacy` | none |
   | `2.0.21` | `testKt20` | `0.6.0` | compat band `K20` | none |
   | `2.1.21` | `testKt21` | `0.7.1` | compat band `K20` | `embeddableCompilerOnlyAtTestRuntime` |
   | `2.2.21` | `testKt22` | `0.9.0` | compat band `K20` | `embeddableCompilerOnlyAtTestRuntime`, `contextParametersNeedFlag` |
   | `2.3.21` | `testKt23` | `0.12.1` (bundles 2.3.0, forced to the exact `2.3.21` patch) | compat band `K23` | `contextParametersNeedFlag` |
   | `2.4.21` | `testKt24` | `0.14.0` (forced to the exact `2.4.21` patch) | compat band `K24` | none |
   | `2.5.0-Beta2` (current) | `test` | `0.14.0` | the shared code (`CurrentCompat`) | none |

   The kctfork pin column reads each line's `gradle/libs.versions.toml` catalog alias, named
   `kctfork-core-kt19` through `kctfork-core-kt24` (the default `test` task uses the plain `kctfork-core`
   alias, also pinned `0.14.0`).

   `contextParametersNeedFlag` threads `-Xcontext-parameters` into that line's kctfork compiles (context
   parameters are Preview on 2.2.x/2.3.x, Stable from 2.4.0) so the context-parameter fixture tests run
   instead of being ledger-excluded. `embeddableCompilerOnlyAtTestRuntime` excludes the plain
   `kotlin-compiler` jar from that line's test runtime classpath, leaving kctfork's embeddable compiler alone
   there, avoiding an `AbstractMethodError` from two same-named-but-differently-shaded `ComponentRegistrar`
   classes colliding. Each `registerKotlinLineTestTask` call also forces, via
   `resolutionStrategy.eachDependency` scoped to that line's own `mainKtNN`/`testKtNN` configurations, every
   `kotlin-compiler`/`kotlin-annotation-processing` dependency onto the line's exact patch — including
   kctfork's own bundled `kotlin-compiler-embeddable`, so (for example) kctfork `0.12.1`'s bundled `2.3.0` is
   forced up to `2.3.21` at test time.

   How one jar serves several lines: the shared code is compiled once, against the current line, and reaches the
   compiler's version-dependent API only through the `KettleCompat` interface (`src/main/.../plugin/compat`). Each
   implementation is compiled against the compiler of the line it serves, and `KettleCompats` picks the one with the
   highest `minVersion` that the running compiler's version (read from `META-INF/compiler.version`) reaches:

   | Implementation | Source | Compiled against | `minVersion` | Serves |
   |---|---|---|---|---|
   | `K20Compat` | `src/compatK20` | `kettleKotlinLine20Version` | 2.0.0 | 2.0 to 2.2 |
   | `K23Compat` | `src/compatK23` | `kettleKotlinLine23Version` | 2.3.0 | 2.3 |
   | `K24Compat` | `src/compatK24` | `kettleKotlinLine24Version` | 2.4.0 | 2.4 |
   | `CurrentCompat` | `src/main/.../compat` | `kettleKotlinVersion` | 2.5.0 | 2.5 and newer |

   The bands are source sets of `kettle-compiler-plugin` whose classes the `jar` task adds to the jar; the factories are
   listed in `META-INF/services/halotukozak.kettle.plugin.compat.KettleCompat$Factory`. The plugin refuses to start on a
   compiler older than the oldest factory, naming it. A new Kotlin line that breaks the shared code at run time (a
   `NoSuchMethodError` or `NoSuchFieldError` from inside the plugin) gets a new band, or a new method on `KettleCompat`;
   `KettleCompatsTest` pins which band serves which line. `CurrentCompat` starts at 2.5 because from 2.5 an annotation list
   holds `IrAnnotation`, a class older compilers do not have: code compiled against 2.5 that reads annotations fails to load
   on 2.4, so 2.4 has a band of its own that is compiled against it.

   Line 1.9 keeps the older seam directories, each a handful of lines: `compatPre22` (`ir/IrCompat.kt`, the
   pre-parameters-unification IR accessors and the two `IrDeclarationOrigin` checks), `compatKt19`
   (`MessageCollectorCompat.kt`, the 1.9 message-collector key, plus the IR-extension registration and the configuration key),
   `compatIrTypeLegacy` (`isNullable`, generic `IrConst`) and `compatPluginIdDirect` (`KettleCompilerPluginRegistrarBase.kt`,
   a non-override `pluginId`).

   `:kettle-compiler-plugin:testAllKotlinLines` runs `test` plus all six `testKtNN` tasks in one invocation;
   it is a convenience aggregate, not wired into `check`. Each of these tasks honours `-PscalaTestVersion`
   exactly like `test` does — the Kotlin-line and Scala-leg dimensions compose independently.

   Tests that do not run on an older line are named, with a reason, in
   `kettle-compiler-plugin/kotlin-line-exclusions/kt19.txt` through `kt24.txt`. Each entry's category reads as "not applicable" (`API-ABSENT`, `CONSTRUCT-ABSENT`: the construct does not exist on that line) or "not supported" (`K1-BEHAVIOURAL`, `CEILING`, `OTHER`: a real limitation or environment gap); `FIXTURE-CLASSPATH` is a harness matter. `API-ABSENT` entries drop the
   whole source file from that line's compiled test source set (the construct the file probes does not exist
   on that line's compiler); every other category is a runtime test filter instead. For the exact run/excluded
   counts and their breakdown per line, see [`COMPATIBILITY.md`](../COMPATIBILITY.md) — one place to keep those
   numbers current.

   `testKt19` through `testKt24` are not part of `check`, so a local `./gradlew build` stays fast. CI runs
   them explicitly in every Scala-leg job (see "CI layout and Maven Central rate limits" below); locally, use
   `testAllKotlinLines`.
5. Adding or bumping an older line is no longer a single `gradle.properties` edit (a CI guard still rejects a
   copy of the value appearing anywhere else in the repo, but that is now only one of several steps): add a
   `gradle.properties` key, add a `kctfork-core-ktNN` catalog alias in `gradle/libs.versions.toml` pointing
   at a kctfork release that actually supports that compiler, add one
   `registerKotlinLineTestTask(line = "NN", ...)` call with the right compat-seam directories (checked
   against that compiler jar), populate a header-only `kotlin-line-exclusions/ktNN.txt` ledger from a real
   first run, and add the new line's task to `testAllKotlinLines`, CI's "Build and test" step, both CI grep
   gates and the `COMPATIBILITY.md` table.

## CI layout and Maven Central rate limits

- The `matrix` job validates the leg keys in `gradle.properties` with `.github/scripts/scala_legs.py` (a malformed
  list fails the whole run), resolves `next` and emits the legs.
- `lint` and `build` run once, on the LTS leg. The six `plugin on Kotlin <x.y>` jobs (job id `test-kt`), `test-plugin`, `test-rest`,
  `test-gradle-plugin` and `showcase` run once per leg, each with
  `-PscalaTestVersion=<version>`.
- Legs listed in `kettleScalaNonBlockingLegs` run with `continue-on-error`: their jobs may fail without failing
  the run; the list is empty today, so every leg blocks.
- Maven Central rate-limits heavy consumers with HTTP 429. Two different exposures exist here:
  1. `kettle-gradle-plugin:test` runs nested Gradle TestKit/sbt/Mill/scala-cli builds as subprocesses; those
     subprocesses resolve their own dependencies, ignoring the outer build's cache and `--offline`, so a 429
     there is a known, separate, pre-existing flake — re-run later. This CI layout does not address it.
  2. `testKt19` through `testKt24` resolve older `kotlin-compiler`, kctfork and stdlib artifacts through
     normal Gradle configurations, which `gradle/actions/setup-gradle` caches. That cache is keyed per job,
     so on a cache-cold run every leg would otherwise fetch the same artifacts at once. Mitigation: a
     `Stagger Scala legs` step delays leg N by `N x 45s` (leg 0 never waits), a workflow `concurrency` group
     keeps one run in flight per branch/PR (superseded PR runs are cancelled), and each leg resolves all of
     its tasks in a single Gradle invocation.
- The stagger step now spaces three legs. `-PkettleScalaNightlyRepo=true` is only for the manual nightly workflow. See "Manual Scala nightly run" in [`ci.md`](ci.md); nothing in the support tables may rest on a nightly result.
- GitHub Actions concurrency: the per-leg jobs of three legs run beside the single-leg jobs; check that the total
  stays under the lowest plan's limit of 20 concurrent jobs.

See [`COMPATIBILITY.md`](../COMPATIBILITY.md) for the user-facing table of which Kotlin/Scala combinations this
layout actually tests.

## Why 3.LTS / 3.NEXT are not usable

`3.LTS` and `3.NEXT` are documentation-only names for two Scala 3 release TRACKS, never literal, resolvable
Maven/Coursier/Gradle version coordinates anywhere in the Scala toolchain. This was verified against three
sources: the official [scala-lang.org download page](https://www.scala-lang.org/download/), the `scala/scala3`
repository's own [`project/RELEASES.md`](https://github.com/scala/scala3/blob/main/project/RELEASES.md), and
[scala-cli's `using scala` directive docs](https://scala-cli.virtuslab.org/docs/guides/introduction/using-directives/)
— the ecosystem tool most likely to support such an alias if one existed anywhere. scala-cli DOES support
symbolic `2.nightly`/`3.nightly` version strings in its `using scala` directive, but that is scala-cli's own
pre-resolution layer sitting on top of Coursier, not a Coursier- or Gradle-native capability, and it does not
extend to `LTS`/`NEXT` at all. Scala 3.9.0 shipped on 2026-09-03 and is now the CURRENT Scala 3 LTS line,
succeeding 3.3 — Kettle's own "latest" matrix leg (`kettleScalaLatestVersion`) is therefore itself an LTS
release. The LTS leg (`kettleScalaLtsVersion`) names the same release today; the two keys stay separate on
purpose, so they can diverge with a one-line edit to either one. CI itself resolves a concrete version for the
`next` leg when the run starts. (The TASTy stamp Kettle emits, 28.3-0, is a separate decision tracked in
`tasty-version-target.md` — it does not move just because the LTS value does.)

Conclusion: tracking a release track forward (e.g. always building against "whatever the current LTS is") is a
deliberate, one-line `gradle.properties` version bump in this project, not an automatic version-string
substitution — there is no dependency coordinate to write that would resolve itself as the LTS line advances.
Bumping `kettleScalaLatestVersion` to track a new Scala 3 LTS line forward is a real example of exactly that
one-line move.

## Bumping the Scala 3.3 floor patch

Edit the first token of `kettleScalaPushLegs` in `gradle.properties` to the newest 3.3.x patch on Maven Central.
No other edit is needed. Run `./gradlew build --continue -PscalaTestVersion=<new patch>` to confirm.

## Bumping the Scala 3 LTS

1. Edit `kettleScalaLtsVersion`, `kettleScalaLatestVersion` and the matching token of `kettleScalaPushLegs` in
   `gradle.properties`. CI's matrix is generated from them, and this project's anti-hardcode guard fails the
   build if a Kotlin/Scala test-matrix version literal appears anywhere outside `gradle.properties`.
2. Run `./gradlew build --continue -PscalaTestVersion=<new LTS>` to confirm the whole build is green.
3. **Consequence worth knowing:** any Scala version `>= 3.4.0` runs `ExtensionAmbiguityAcceptanceTest`'s three
   SIP-54 multi-source-extension assertions; the skip is computed at runtime from the version `ScalaOracle`
   actually resolved, via `halotukozak.kettle.testkit.ScalaVersions.atLeast`, not from a hardcoded version. Today the three
   assertions are skipped on the 3.3 floor leg and run on the 3.9.0 leg.
4. If the change alters which Scala version stamps the minimum TASTy version Kettle targets, follow
   `tasty-version-target.md`'s own procedure too.

There is no Scala-line exclusion ledger: tests that differ between Scala lines are leg-aware (`ScalaVersions` and
per-line golden files), unlike the Kotlin lines' `kotlin-line-exclusions/` ledgers.

## Bumping the Kotlin version

1. Edit `kettleKotlinVersion` in `gradle.properties` (the current/latest matrix leg -- the six
   `kettleKotlinLine19Version`..`kettleKotlinLine24Version` keys are the frozen older matrix legs and are not
   meant to move with a routine bump).
2. In the SAME commit, bump `kctfork` in `gradle/libs.versions.toml` to the release whose POM pins
   `kotlin-compiler-embeddable` to exactly the new `kettleKotlinVersion` value (verify with a direct POM fetch,
   e.g. `repo1.maven.org/maven2/dev/zacsweers/kctfork/core/<v>/core-<v>.pom` -- do not trust a changelog
   summary). Bumping `kettleKotlinVersion` alone would leave the compiler-plugin SPI compiling against one
   Kotlin compiler while kctfork drives a different one in-process at runtime on the default (no `-P`) build.
   The current pin is itself an open exception to this step: no kctfork release targets `2.5.x` yet, so this
   step cannot be completed for the current pin (see "Known ceiling" below).
3. Run `./gradlew -q printResolvedVersions` and confirm `kettleKotlinVersion`, `kettleKotlinGradlePluginStdlib`,
   and `kettleKotlinMatrix` all report the new value in the right position.
4. Run, once per distinct Scala 3 version in `gradle.properties`, the same command CI runs:
   `./gradlew build :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 :kettle-compiler-plugin:testKt21 :kettle-compiler-plugin:testKt22 :kettle-compiler-plugin:testKt23 :kettle-compiler-plugin:testKt24 --continue -PscalaTestVersion=<version>`.

To add or bump one of the six OLDER matrix lines instead, see point 5 of "The Kotlin test matrix: what runs
where" above.

- A `kettleKotlinVersion` (current-line) bump can only ever break `CurrentCompat` (`src/main/.../compat`), the one file that
  calls the compiler's version-dependent API from the shared code's own compilation, and anything in the shared code that
  the bump makes uncompilable. After a bump, run `testKt20` through `testKt24` too: the older bands run the same shared
  classes, so a call the bump changes shows up there as a `NoSuchMethodError` or `NoSuchFieldError`. The older bands and the
  1.9 seams, and their kctfork aliases, stay frozen.

**Known ceiling:** kctfork (`dev.zacsweers.kctfork:core`) can, per its own README, only support one
`kotlin-compiler-embeddable` version at a time. The practically selectable Kotlin range is therefore bounded
by whatever Kotlin version the pinned kctfork release itself was built against and supports — overriding far
past that range does not fail with a clean diagnostic; symptoms are classpath conflicts,
`NoSuchMethodError`, or other internal-API-shape failures in the kctfork-driven acceptance tests. A Kotlin
version bump therefore usually needs a matching kctfork bump in `gradle/libs.versions.toml` alongside it
(step 2 above). Today this ceiling is already exceeded on the current line on purpose: the pinned
`kettleKotlinVersion` is `2.5.0-Beta2`, but the pinned `kctfork` `0.14.0` bundles, unforced,
`kotlin-compiler-embeddable:2.4.20` — one minor behind — because no kctfork release targets `2.5.x` yet. See
[`COMPATIBILITY.md`](../COMPATIBILITY.md#known-gap-the-current-lines-in-process-compiler) for the measured
classpath and the disclosure of this gap.
