# README facts: where each block of the old README lives

Paths are the layout after the docs split (`docs/guide/`, `docs/contributing/`). The old README is the one on
`origin/docs/split-user-guide-and-internals` (190 lines). Status was established by grep on that branch plus the
docs commit of this work. "added" = was missing and is now in the page.

| Block | Destination page | Grep key | Status |
|-------|------------------|----------|--------|
| 1. Intro, two delivery paths, pipeline sentence | `docs/guide/overview.md` | `Consumer-side` | present |
| 2. "Start here" link list | `docs/README.md` | `guide/supported.md` | present |
| 3. Modules table (10 rows) | `docs/contributing/modules.md` | `kettle-metadata-frontend` | present |
| 3b. Modules only in modules.md (`kettle-util`, `kettle-runtime`, `kettle-coroutines-runtime`, `kettle-mill-plugin`) | `docs/contributing/modules.md` | `kettle-coroutines-runtime` | present |
| 4. Toolchain and pinned versions table | `docs/contributing/version-configuration.md` | `Toolchain and pinned versions` | added |
| 4b. `tasty-core` independent pin note | `docs/contributing/version-configuration.md` | `Deliberately NOT a knob` | present |
| 5. Property table with overrides | `docs/contributing/version-configuration.md` | `kettleScalaNightlyRepo` | present |
| 5b. "no version ranges" rule | `docs/contributing/version-configuration.md` | `Version ranges are not permitted` | added |
| 5c. `printResolvedVersions` | `docs/contributing/version-configuration.md` | `printResolvedVersions` | present |
| 6. Verification tiers, `ScalaOracle` isolated `URLClassLoader` | `docs/contributing/modules.md` | `RealCompilerRoundTripTest` | added |
| 7. `./gradlew` command list, `JAVA_HOME` note, sbt plugin not in `settings.gradle.kts` | `docs/contributing/version-configuration.md` | `## Running the build` | added |
| 8. CI paragraph | `docs/contributing/ci.md` | `ci.yml` | present |
| 9. TASTY version target 28.3-0 | `docs/contributing/tasty-version-target.md` | `28.3-0` | present |
| 10. Arrow 2.2.3 author-side and consumer-side, ARROW-PIN, ARROW-COVERAGE-BASELINE | `docs/COMPATIBILITY.md` | `ARROW-COVERAGE-BASELINE` | added |
| 10b. "What a Scala 3 consumer can do today" | `docs/COMPATIBILITY.md` | `What a Scala 3 consumer can do today` | added |
| 10c. Run-it commands | `docs/COMPATIBILITY.md` | `Run it yourself` | added |
| 11. Status paragraph (pointer to the feature table) | `docs/guide/feature-parity.md` | `Deferred` | present |

Note on 11: the status paragraph is only a pointer; the README rewrite should link `docs/guide/feature-parity.md` directly.

## Version literals in the old README

| Literal | Backed by | Verdict |
|---------|-----------|---------|
| Gradle `9.6.1` | nothing | STALE: wrapper is `9.9.1` (`gradle/wrapper/gradle-wrapper.properties`). `9.6.1` still appears only in `examples/feature-showcase/kotlin-lib`'s own wrapper and in measurement notes (`docs/guide/feature-parity.md`), not as the repo's Gradle. The new docs table says 9.9.1. |
| JDK `21` | `jvmToolchain(21)` in module build scripts, `KettleGradleHelpers.kt` | ok |
| Kotlin `2.5.0-Beta2` | `gradle.properties` `kettleKotlinVersion`, `docs/COMPATIBILITY.md` | ok |
| Scala `3.3.9` | `gradle.properties` `kettleScalaPushLegs`, `docs/COMPATIBILITY.md` | ok |
| Scala `3.9.0` | `gradle.properties` (`kettleScalaLtsVersion`, `kettleScalaLatestVersion`), `docs/COMPATIBILITY.md` | ok |
| TASTY `3.3.8` ("stamped by Scala 3.3.8") | `docs/contributing/tasty-version-target.md`, `docs/COMPATIBILITY.md` | ok |
| tasty-query `1.10.0` | `gradle/libs.versions.toml` `tastyQuery` | ok |
| tasty-core `3.8.4` | `gradle/libs.versions.toml` `tastyCore` | ok |
| JUnit Jupiter `5.14.4` | `gradle/libs.versions.toml` `junit` | ok |
| kctfork `0.14.0`, `0.4.1`, `0.6.0`, `0.7.1`, `0.9.0`, `0.12.1` | `gradle/libs.versions.toml`, `docs/COMPATIBILITY.md` | ok |
| sbt `1.10.7` | `kettle-sbt-plugin/project/build.properties` | ok |
| TASTY `28.3-0` | `docs/contributing/tasty-version-target.md`, `docs/COMPATIBILITY.md` | ok |
| Arrow `2.2.3` | `kettle-compiler-plugin/src/test/resources/arrow/ARROW-PIN.md` (`Arrow tag: 2.2.3`) | ok |
| `-PkotlinVersion=2.4.20` (override example) | n/a, an example override value | ok (illustrative; `2.4.21` is the repo's 2.4 line) |
| `-PscalaTestVersion=3.9.0` | `gradle.properties` | ok |

Only one STALE literal: Gradle 9.6.1 (current 9.9.1). Version literals live in `docs/COMPATIBILITY.md`,
`gradle.properties` and `gradle/libs.versions.toml`; the rewritten README should avoid repeating them.
