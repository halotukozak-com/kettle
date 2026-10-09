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
| `kettleKotlinVersion`       | `2.4.20`       | The Kotlin Gradle Plugin applied to every module (via `pluginManagement` in `settings.gradle.kts`), `org.jetbrains.kotlin:kotlin-compiler` (the compiler-plugin SPI and the compiler kctfork drives in-process), `org.jetbrains.kotlin:kotlin-gradle-plugin-api`, and the `kettle.kotlinVersion` system property feeding `KettleSampleProject`'s GradleRunner fixture. It is also the current line of the Kotlin test matrix below. `-PkotlinVersion` changes Kettle's own build for this line only (for experiments); it does not change which Kotlin line the test matrix exercises. | `-PkotlinVersion=<X>`   |
| `kettleKotlinLine19Version` | `1.9.25`       | The oldest Kotlin test-matrix leg (final 1.9.x patch). Drives only the real `kotlin-compiler-embeddable`/`kotlin-stdlib` coordinate that compiles `kettle-testkit`'s out-of-process version-skew fixture for this line; never used to build Kettle's own modules. | n/a (edit `gradle.properties`) |
| `kettleKotlinLine20Version` | `2.0.21`       | The middle Kotlin test-matrix leg (final 2.0.x patch). Same role as `kettleKotlinLine19Version` above.                                                        | n/a (edit `gradle.properties`) |
| `kettleScalaLatestVersion`  | `3.9.0`        | The default Scala 3 version the `scalaOracle` configuration resolves in `kettle-testkit`/`kettle-tasty-emitter`/`kettle-compiler-plugin`/`kettle-gradle-plugin`                                              | `-PscalaTestVersion=<X>` |
| `kettleScalaLtsVersion`     | `3.9.0`        | The CI matrix's LTS-floor leg (generated from this value). When it equals `kettleScalaLatestVersion`, CI runs a single Scala leg. | `-PscalaTestVersion=<X>` |

These four consumption sites for `kettleKotlinVersion` are deliberately NOT independently overridable: the Kotlin
compiler-plugin and Gradle-plugin SPIs are `@ExperimentalCompilerApi` and are not source/binary stable across
Kotlin releases, so allowing them to diverge could compile against one API shape while kctfork loads a different
compiler at runtime.

## Deliberately NOT a knob

`tastyCore` in `gradle/libs.versions.toml` is Kettle's own production compile dependency — the version of
`org.scala-lang:tasty-core_3` that `kettle-tasty-emitter`'s buffer/tag/hash pickler primitives are written
against. It is pinned independently in the version catalog, not in `gradle.properties`, so a test-matrix change
can never silently change what Kettle itself compiles against. It used to equal `kettleScalaLatestVersion` at
`3.8.4` — until Phase 35 moved `kettleScalaLatestVersion` to `3.9.0` while deliberately leaving `tastyCore`
pinned at `3.8.4`, exactly the divergence this independent pin was designed to permit. `tastyCore` was not
bumped even though `org.scala-lang:tasty-core_3:3.9.0` genuinely exists on Maven Central, because Kettle emits
TASTY 28.3-0 and consumes only tag/buffer/hash primitives whose values and meanings TASTY's own compatibility
contract holds stable across minor versions — nothing Kettle writes needs a tag introduced after 28.3. The two
values sharing a value was never a construction, only a historical accident that has now ended: this is a
written, deliberate no-bump decision
(`.planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-01-tasty-core-decision.txt`), re-derivable any time
`kettleScalaLatestVersion` moves again.

## Checking what a build resolved

`./gradlew -q printResolvedVersions` prints five `key=value` lines showing exactly what a given invocation
resolved:

```
kettleKotlinVersion=2.4.20
kettleKotlinGradlePluginStdlib=2.4.20
kettleScalaTestVersion=3.9.0
kettleScalaLtsVersion=3.9.0
kettleKotlinMatrix=1.9.25,2.0.21,2.4.20
```

`kettleKotlinMatrix` is the CONFIGURED three-line Kotlin test matrix (`kettleKotlinLine19Version`,
`kettleKotlinLine20Version`, `kettleKotlinVersion`, in that order) -- it always reflects `gradle.properties`,
never a `-PkotlinVersion` override, because that flag only ever changes `kettleKotlinVersion`'s own
single build-time pin, not which lines the test matrix itself runs.

`kettleKotlinGradlePluginStdlib` is the only observable proof that `settings.gradle.kts`'s `pluginManagement`
plugin-version override actually took effect: a Gradle plugin's own applied version is not visible in any
dependency report, but the `kotlin-stdlib` version that plugin puts on `:kettle-model`'s `compileClasspath` is —
so this line resolves that classpath (via a task owned by `:kettle-model` itself, to stay project-lock-safe under
this repo's `org.gradle.parallel=true`) and reports what it actually found.

## The Kotlin test matrix: what runs where

1. Kettle's own modules are built once per CI job, always with `kettleKotlinVersion` — never with
   `kettleKotlinLine19Version`/`kettleKotlinLine20Version`.
2. `kettle-testkit` compiles one fixture source tree (`src/skewFixture/common` + `src/skewFixture/kotlin`)
   with each line's real `kotlinc` out-of-process, via `JavaExec` + `K2JVMCompiler` (tasks
   `skewFixtureKt19Jar`, `skewFixtureKt20Jar`, `skewFixtureKt24Jar`). `SkewFixtureHygieneTest` and
   `VersionSkewConsumerProofTest` check each resulting jar and drive it through the real consumer path and a
   real Scala 3 compile/run. The fixture covers seven construct categories: data class, enum, generics,
   sealed hierarchy, suspend fn, value class, and KMP `expect`/`actual`.
3. Every Scala-leg CI job runs `./gradlew build`, which includes `:kettle-testkit:test` — so every Kotlin
   line is already crossed with every Scala leg, with no separate Kotlin axis in the CI job matrix.
4. `kettle-compiler-plugin`'s own compiler-plugin (IR) path now runs per Kotlin line too, via distinct Gradle
   TASK NAMES — never a `-P` flag:
   - `:kettle-compiler-plugin:test` runs the shared `src/test/kotlin` suite against the current line
     (`kettleKotlinVersion`) with kctfork `0.14.0`.
   - `:kettle-compiler-plugin:testKt19`/`testKt20` run the IDENTICAL shared suite in-process against the
     `kettleKotlinLine19Version`/`kettleKotlinLine20Version` compiler, through the frozen, matrix-indexed
     kctfork pins `0.4.1`/`0.6.0` (catalog aliases `kctfork-core-kt19`/`kctfork-core-kt20` in
     `gradle/libs.versions.toml`), with an explicit version-matched `kotlin-stdlib`/`kotlin-reflect`
     classpath override (`inheritClassPath=false` plus all five kctfork stdlib-family properties) instead
     of inheriting the host's own current-line stdlib.
   - `:kettle-compiler-plugin:testAllKotlinLines` runs all three (`test` + `testKt19` + `testKt20`) in one
     invocation; it is a convenience aggregate, not wired into `check`.
   - Each of these tasks honours `-PscalaTestVersion` exactly like `test` does — the Kotlin-line and
     Scala-leg dimensions compose independently.
   - The plugin's own `src/main` code compiles once per line, as `compileKotlin`/`compileMainKt19Kotlin`/
     `compileMainKt20Kotlin`, from the shared `src/main/kotlin` plus a one-file-per-symbol-family compat
     seam: `src/compatKt24` (current line), or `src/compatPre22` + `src/compatKt19` (1.9.x), or
     `src/compatPre22` + `src/compatKt20` (2.0.x).
   - Tests that do not run on an older line are named, with a reason, in
     `kettle-compiler-plugin/kotlin-line-exclusions/kt19.txt`/`kt20.txt`. Current counts: `testKt19` runs
     514/514 (2 whole files API-ABSENT, never compiled on this line; 74 further tests runtime-excluded — 57
     CONSTRUCT-ABSENT, 17 K1-BEHAVIOURAL); `testKt20` runs 528/528 (the same 2 API-ABSENT files; 60 further
     tests runtime-excluded — 57 CONSTRUCT-ABSENT, 3 K1-BEHAVIOURAL). Zero FIXTURE-CLASSPATH, zero CEILING,
     zero OTHER on either line.
   - `testKt19`/`testKt20` are not part of `check`, so a local `./gradlew build` stays fast. CI runs them
     explicitly in every Scala-leg job (see "CI layout and Maven Central rate limits" below); locally, use
     `testAllKotlinLines`.
5. Adding or bumping an older line used to be a one-line `gradle.properties` edit, nothing else — the CI
   guard (VERSCFG-03) still rejects a copy of the value appearing anywhere else in the repo. For the
   compiler-plugin path specifically, it is no longer ONLY that edit: also check whether the kctfork pairing
   in `gradle/libs.versions.toml` (`kctfork-core-kt19`/`kctfork-core-kt20`) still matches the new version per
   the `kettle-kctfork-version-pairing` skill, and re-run `testKt19`/`testKt20` to confirm the shared suite
   still compiles and passes against the new coordinate.

## CI layout and Maven Central rate limits

- The `matrix` job reads the two Scala keys from `gradle.properties` and emits one leg per distinct value.
- Each `build` job runs the command from step 4 of "Bumping the Kotlin version" above — Kettle's own
  modules build once per leg; only the Kotlin-line test tasks multiply.
- Maven Central rate-limits heavy consumers with HTTP 429. Two different exposures exist here:
  1. `kettle-gradle-plugin:test` runs nested Gradle TestKit/sbt/Mill/scala-cli builds as subprocesses; those
     subprocesses resolve their own dependencies, ignoring the outer build's cache and `--offline`, so a 429
     there is a known, separate, pre-existing flake — re-run later. This CI layout does not address it.
  2. `testKt19`/`testKt20` resolve older `kotlin-compiler`, kctfork and stdlib artifacts through normal
     Gradle configurations, which `gradle/actions/setup-gradle` caches. That cache is keyed per job, so on a
     cache-cold run every leg would otherwise fetch the same artifacts at once. Mitigation: a
     `Stagger Scala legs` step delays leg N by `N x 45s` (leg 0 never waits), a workflow `concurrency` group
     keeps one run in flight per branch/PR (superseded PR runs are cancelled), and each leg resolves all of
     its tasks in a single Gradle invocation.
- GitHub Actions concurrency: at most one job per Scala leg runs at a time per run (two today), far under
  the lowest plan's limit of 20 concurrent jobs.

See [`COMPATIBILITY.md`](COMPATIBILITY.md) for the user-facing table of which Kotlin/Scala combinations this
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
release. The LTS-floor leg (`kettleScalaLtsVersion`) has since moved to that same release too, so both keys
today name one version and CI runs a single Scala leg; the two keys stay separate on purpose, so the floor
and the latest version can diverge again with a one-line edit to either one. (The TASTY stamp Kettle emits,
28.3-0, is a separate decision tracked in `docs/tasty-version-target.md` — it does not move just because
this floor value does.)

Conclusion: tracking a release track forward (e.g. always building against "whatever the current LTS is") is a
deliberate, one-line `gradle.properties` version bump in this project, not an automatic version-string
substitution — there is no dependency coordinate to write that would resolve itself as the LTS line advances.
Phase 35's own `kettleScalaLatestVersion` bump is a real example of exactly that one-line move, tracking the
new LTS line forward.

## Bumping the Scala 3 LTS floor

1. Edit `kettleScalaLtsVersion` in `gradle.properties` to the new floor version.
2. Nothing else needs editing: CI's Scala matrix is generated from this value, and this project's anti-hardcode
   guard (VERSCFG-03) fails the build if a Kotlin/Scala test-matrix version literal appears anywhere outside
   `gradle.properties`.
3. Run `./gradlew build --continue -PscalaTestVersion=<new floor>` to confirm the whole build is green against
   the new floor.
4. **EXT-02 consequence:** any floor `>= 3.4.0` automatically un-skips
   `ExtensionAmbiguityAcceptanceTest`'s three SIP-54 multi-source-extension assertions. The skip is computed at
   runtime from the version `ScalaOracle` actually resolved, via `dev.kettle.testkit.ScalaVersions.atLeast`, not
   from a hardcoded `3.3.8` condition — so this needs zero test-code changes.
5. If the new floor changes which Scala version stamps the minimum TASTY version Kettle targets, follow
   `docs/tasty-version-target.md`'s own procedure too — the two are related but independent decisions.

## Bumping the Kotlin version

1. Edit `kettleKotlinVersion` in `gradle.properties` (the current/latest matrix leg -- `kettleKotlinLine19Version`
   and `kettleKotlinLine20Version` are the two older, fixed matrix legs and are not meant to move with a routine
   bump).
2. In the SAME commit, bump `kctfork` in `gradle/libs.versions.toml` to the release whose POM pins
   `kotlin-compiler-embeddable` to exactly the new `kettleKotlinVersion` value (verify with a direct POM fetch,
   e.g. `repo1.maven.org/maven2/dev/zacsweers/kctfork/core/<v>/core-<v>.pom` -- do not trust a changelog
   summary). Bumping `kettleKotlinVersion` alone would leave the compiler-plugin SPI compiling against one
   Kotlin compiler while kctfork drives a different one in-process at runtime on the default (no `-P`) build.
3. Run `./gradlew -q printResolvedVersions` and confirm `kettleKotlinVersion`, `kettleKotlinGradlePluginStdlib`,
   and `kettleKotlinMatrix` all report the new value in the right position.
4. Run, once per distinct Scala 3 version in `gradle.properties`, the same command CI runs:
   `./gradlew build :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --continue -PscalaTestVersion=<version>`.

To add or bump one of the two OLDER matrix lines instead (`kettleKotlinLine19Version`/
`kettleKotlinLine20Version`), see point 5 of "The Kotlin test matrix: what runs where" above — it is a
one-line `gradle.properties` edit for the skew-fixture side, plus a kctfork-pairing check and a
`testKt19`/`testKt20` re-run for the compiler-plugin side.

- A `kettleKotlinVersion` (current-line) bump can only ever break `src/compatKt24`, the one-file-per-symbol
  seam behind `kettle-compiler-plugin`'s shared `src/main/kotlin` — the older-line kctfork aliases
  (`kctfork-core-kt19`/`kctfork-core-kt20`) and their `src/compatKt19`/`src/compatKt20`/`src/compatPre22`
  files stay frozen and are unaffected by a current-line bump.

**Known ceiling:** kctfork (`dev.zacsweers.kctfork:core`, pinned `0.14.0`) can, per its own README, only support
one `kotlin-compiler-embeddable` version at a time. The practically selectable Kotlin range is therefore bounded
by whatever Kotlin version kctfork `0.14.0` itself was built against and supports — overriding far past that
range does not fail with a clean diagnostic; symptoms are classpath conflicts, `NoSuchMethodError`, or other
internal-API-shape failures in the kctfork-driven acceptance tests. A Kotlin version bump therefore usually needs
a matching kctfork bump in `gradle/libs.versions.toml` alongside it (step 2 above).
