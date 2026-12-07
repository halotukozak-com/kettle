# Versions

## Where each version lives

- `gradle.properties` holds every Kotlin and Scala 3 version the project builds and tests against. It is the only file
  readable from both settings scope (`providers.gradleProperty`, needed by the `pluginManagement` block that selects
  the Kotlin Gradle Plugin) and project scope (`findProperty`), and a plain property can be overridden with `-P`. A
  version catalog can do neither.
- `gradle/libs.versions.toml` holds library versions, including `tastyCore`, which is Kettle's own production
  dependency and is pinned independently of the test matrix.

Do not copy version numbers into prose or build scripts; refer to the property name. The `lint` job in
[`ci.yml`](../../.github/workflows/ci.yml) fails when a Kotlin or Scala test-matrix version literal appears outside
`gradle.properties`.

| Property | Role | Override |
|----------|------|----------|
| `kettleKotlinVersion` | The Kotlin Gradle Plugin that builds every module, the `kotlin-compiler` the compiler plugin and kctfork use, and the current line of the test matrix. | `-PkotlinVersion=<X>` (this build only; the test matrix is unchanged) |
| `kettleKotlinLine19Version` to `kettleKotlinLine24Version` | Frozen older Kotlin lines. Used only by the `testKt19` to `testKt24` tasks and that line's skew fixture; never to build Kettle. | edit `gradle.properties` |
| `kettleScalaLatestVersion` | Scala 3 version the `scalaOracle` configuration resolves by default. | `-PscalaTestVersion=<X>` |
| `kettleScalaLtsVersion` | The LTS leg. Must be one of the push legs. | `-PscalaTestVersion=<X>` |
| `kettleScalaPushLegs` | Comma-separated Scala versions every push builds. The first is the Scala 3.3 floor leg. A `next` token resolves at run time to the newest Maven Central release above the LTS. | edit `gradle.properties` |
| `kettleScalaNonBlockingLegs` | Legs allowed to fail without failing the run; the floor and LTS legs may not be listed. | edit `gradle.properties` |
| `kettleScalaNightlyRepo` | Adds the Scala nightly repository; only `scala-nightly.yml` passes it. | `-PkettleScalaNightlyRepo=true` |

`./gradlew -q printResolvedVersions` prints what an invocation resolved: `kettleKotlinVersion`,
`kettleKotlinGradlePluginStdlib` (proof that the plugin-version override took effect), `kettleScalaTestVersion`,
`kettleScalaLtsVersion` and `kettleKotlinMatrix` (the configured lines, never affected by `-PkotlinVersion`).

## The Kotlin test matrix

- Kettle's own modules always build with `kettleKotlinVersion`.
- `kettle-compiler-plugin` runs the same `src/test/kotlin` suite once per Kotlin line, selected by task name, never by a
  `-P` flag: `test` runs the current line, `testKt19` to `testKt24` run each frozen line. One
  `registerKotlinLineTestTask(...)` helper in `kettle-compiler-plugin/build.gradle.kts` defines all of them. Lines 2.0 to
  2.4 run the one published jar; only 1.9 builds its own `mainKt19`, because the shared code does not load there.
- `kettle-testkit` compiles one fixture tree with each line's real `kotlinc` (`skewFixtureKt19Jar` to
  `skewFixtureKt25Jar`, the last being the current line), then compiles and runs Scala 3 against each jar.
- Every Scala leg runs `./gradlew build`, which includes `:kettle-testkit:test`, so each fixture line is crossed with
  each Scala leg without a separate Kotlin axis in the CI matrix.
- kctfork supports one `kotlin-compiler-embeddable` version per release. Bumping `kettleKotlinVersion` therefore
  normally needs a matching `kctfork` bump in `gradle/libs.versions.toml`; when the current Kotlin line is newer than
  any kctfork release, the gap is disclosed in [`COMPATIBILITY.md`](../COMPATIBILITY.md).
- A test that does not run on a frozen line is listed with a category and a reason in
  `kettle-compiler-plugin/kotlin-line-exclusions/kt19.txt` to `kt24.txt`:

| Category | Meaning |
|---|---|
| `CONSTRUCT-ABSENT` | not applicable: the construct does not exist on the line, or only behind a flag the line does not enable |
| `API-ABSENT` | not applicable: the compiler API the test probes does not exist on the line, so its file is not compiled |
| `K1-BEHAVIOURAL` | not supported: a front-end behaviour difference Kettle does not reconcile |
| `OTHER` | not supported: an environment gap, such as a compiler flag the harness does not pass |
| `CEILING` | not supported: a measured upper limit of the line or tooling |
| `FIXTURE-CLASSPATH` | neither: a test-harness classpath matter |

## One plugin jar for several Kotlin lines

The shared code is compiled once, against the current line, and reaches the compiler's version-dependent API only through
the `KettleCompat` interface (`src/main/.../plugin/compat`). Each implementation is compiled against the compiler of the
line it serves, and `KettleCompats` picks the one with the highest `minVersion` the running compiler reaches.

| Implementation | Source | `minVersion` | Serves |
|---|---|---|---|
| `K20Compat` | `src/compatK20` | 2.0.0 | 2.0 to 2.3 |
| `K24Compat` | `src/compatK24` | 2.4.0 | 2.4 |
| `CurrentCompat` | `src/main/.../compat` | 2.5.0 | 2.5 and newer |

The factories are listed in `META-INF/services/halotukozak.kettle.plugin.compat.KettleCompat$Factory`. A Kotlin line that
breaks the shared code at run time (`NoSuchMethodError` from inside the plugin) needs a new band or a new method on
`KettleCompat`. After bumping `kettleKotlinVersion`, run `testKt20` to `testKt24` too. Line 1.9 keeps the seam
directories `compatPre22`, `compatKt19`, `compatIrTypeLegacy` and `compatPluginIdDirect`.

## The Scala legs

`kettleScalaPushLegs` is the only list of legs; [`scala_legs.py`](../../.github/scripts/scala_legs.py) validates it and
generates the CI matrix. Run one leg locally with `./gradlew build -PscalaTestVersion=<version>`.

- Floor patch: edit the first token of `kettleScalaPushLegs` to the newest 3.3.x patch.
- LTS: edit `kettleScalaLtsVersion`, `kettleScalaLatestVersion` and the matching token of `kettleScalaPushLegs`.
- Tests that differ between Scala versions are leg-aware (`ScalaVersions.atLeast` and per-line golden files); there is
  no Scala-line exclusion ledger.

## Why Kettle emits TASTy 28.3-0

Every `.tasty` file Kettle writes has `majorVersion = 28`, `minorVersion = 3`, `experimentalVersion = 0` and a tooling
string naming Kettle. The constants are in
`kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/pickle/TastyVersionTarget.kt`.

28.3-0 is the version the Scala 3.3 line stamps. TASTy minor versions are backward compatible: a compiler reads any
file whose minor version is at most its own. Emitting the floor therefore lets the widest range of downstream `scalac`
versions consume Kettle output. CI checks this on the first `kettleScalaPushLegs` leg (the newest 3.3.x patch) and on
the other legs, each running `TastyHeaderVersionTest` and the feature showcase against its own compiler.

**Why `tastyCore` is not bumped.** `kettle-tasty-emitter` depends on `org.scala-lang:tasty-core_3` (`tastyCore` in the
version catalog) for buffer, tag and hash primitives. That artifact's own `TastyFormat.MajorVersion()` and
`MinorVersion()` report its build version, not Kettle's target; writing them into the header would raise the floor and
break consumers on older Scala 3 with a "TASTy signature has changed" error far from the cause. So `TastyVersionTarget`
hardcodes the triple, and `TastyHeaderVersionTest` asserts it differs from tasty-core's. Reusing tasty-core's tag
constants is safe because TASTy's compatibility contract keeps tag values and meanings stable across minor versions,
and nothing Kettle writes needs a tag introduced after 28.3. A newer `tasty-core` therefore buys nothing, and the pin
stays independent of `kettleScalaLatestVersion`.

**Raising the floor** is a deliberate, breaking decision, needed only when a required TASTy feature does not exist at
28.3:

1. Update `MAJOR`, `MINOR`, `EXPERIMENTAL` and `TOOLING` in `TastyVersionTarget.kt`.
2. Update the expected values in `TastyHeaderVersionTest.kt`.
3. Move the first token of `kettleScalaPushLegs` to a Scala version that stamps the new triple.
4. Confirm every tag the pickler writes existed at the new minor version; `TastyFormat.scala` in `scala/scala3`
   documents when each tag was introduced.
5. Update this section.
