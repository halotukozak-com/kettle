---
phase: 01-foundation-test-harness
verified: 2026-08-01T20:49:33Z
status: passed
score: 25/25 must-haves verified
---

# Phase 1: Foundation & Test Harness Verification Report

**Phase Goal:** A developer can trust that any TASTY Kettle emits later can be verified three ways (structural parse,
semantic diff, real-compiler round trip), and the project is scaffolded into modules with no compiler-dependency leaks.
**Verified:** 2026-08-01T20:49:33Z **Status:** passed **Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| #  | Truth (source plan)                                                                                       | Status   | Evidence                                                                                                                                                                                                                                                                                                 |
|----|-----------------------------------------------------------------------------------------------------------|----------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1  | `./gradlew projects` lists exactly six `kettle-*` subprojects (01-01)                                     | VERIFIED | `./gradlew projects --quiet \| grep -c "Project ':kettle-"` returned `6`                                                                                                                                                                                                                                 |
| 2  | `./gradlew build` is green (01-01)                                                                        | VERIFIED | `./gradlew clean build --continue` → `BUILD SUCCESSFUL` (both 3.3.8 and default 3.8.4 legs run live)                                                                                                                                                                                                     |
| 3  | `kettle-model`'s compile/runtime/test classpaths contain zero Kotlin-compiler/Scala artifacts (01-01)     | VERIFIED | `./gradlew :kettle-model:dependencies --configuration compileClasspath` shows only `kotlin-stdlib` + `annotations`; `checkModelPurity` inspects all 4 classpaths and passes                                                                                                                              |
| 4  | Zero-compiler-dependency rule enforced by a Gradle task in `check`, not manual review (01-01)             | VERIFIED | `checkModelPurity` runs as part of `:kettle-model:check`; live re-run of the deliberate-violation experiment reproduced the exact `INFRA-04 violation: ... scala-library-3.8.3.jar, scala3-library_3-3.8.3.jar, tasty-query_3-1.8.0.jar` failure, then passed again after revert with `git status` clean |
| 5  | Every dependency version comes from one version catalog file (01-01)                                      | VERIFIED | `gradle/libs.versions.toml` contains exact pins `kotlin=2.4.0`, `scala3Latest=3.8.4`, `scala3Lts=3.3.8`, `tastyQuery=1.8.0`, `junit=5.14.4`, `kctfork=0.13.0`; zero hardcoded versions found in module build files                                                                                       |
| 6  | A test can compile hand-written Scala 3 source in-process with structured pass/fail + error count (01-02) | VERIFIED | `ScalaOracleSmokeTest` (3/3) green on both legs                                                                                                                                                                                                                                                          |
| 7  | A non-typechecking source produces `success=false`, `errorCount>=1` (01-02)                               | VERIFIED | Smoke test negative case passes                                                                                                                                                                                                                                                                          |
| 8  | Oracle's Scala 3 version is exactly `-PscalaTestVersion`, provable from resolved jar name (01-02)         | VERIFIED | Test asserts `scala3-compiler_3-<version>.jar` / `scala3-library_3-<version>.jar`; passes on both legs                                                                                                                                                                                                   |
| 9  | Compiling the placeholder fixture writes a real `.tasty` file next to `.class` (01-02)                    | VERIFIED | Smoke test asserts both files exist; confirmed by re-run                                                                                                                                                                                                                                                 |
| 10 | Oracle's Scala jars isolated from test runtime classpath (01-02)                                          | VERIFIED | `scalaOracle` configuration is `isCanBeConsumed=false/isCanBeResolved=true`, separate from `testImplementation`; `grep -c 'testImplementation("org.scala-lang'` returns 0                                                                                                                                |
| 11 | A test loads an emitted `.tasty` with tasty-query and obtains a `ClassSymbol` (01-03)                     | VERIFIED | `TastyQueryReadBackTest.resolves the emitted class symbol` passes                                                                                                                                                                                                                                        |
| 12 | A test lists declared member names from the semantic model (01-03)                                        | VERIFIED | `exposes declared members...` test passes                                                                                                                                                                                                                                                                |
| 13 | TASTY-only facts (case-class flag, sealed parents) read back (01-03)                                      | VERIFIED | `isCaseClass` and sealed-parent-linkage tests pass                                                                                                                                                                                                                                                       |
| 14 | Looking up a never-emitted class fails loudly (01-03)                                                     | VERIFIED | `fails loudly for a class that was never emitted` (`assertThrows`) passes                                                                                                                                                                                                                                |
| 15 | `TastyInspector` is reusable, not hardcoded to the placeholder fixture (01-03)                            | VERIFIED | `grep -c 'kettle.fixture' TastyInspector.kt` returns 0                                                                                                                                                                                                                                                   |
| 16 | A hand-written Scala 3 consumer compiles against emitted output with a real compiler (01-04)              | VERIFIED | `RealCompilerRoundTripTest` happy-path test passes                                                                                                                                                                                                                                                       |
| 17 | Compiled consumer is executed and its actual return value asserted (01-04)                                | VERIFIED | `assertEquals(ConsumerFixtures.EXPECTED_RESULT, value)` — `kettle:43\|A7` — passes                                                                                                                                                                                                                       |
| 18 | A type-error consumer is rejected, `errorCount>=1` (01-04)                                                | VERIFIED | Type-error test passes                                                                                                                                                                                                                                                                                   |
| 19 | Non-exhaustive match rejected under `-Werror`, exhaustive compiles clean (01-04)                          | VERIFIED | Differential `-Werror` test passes                                                                                                                                                                                                                                                                       |
| 20 | Round trip runs on both LTS-floor and latest (01-04)                                                      | VERIFIED | `RealCompilerRoundTripTest` 3/3 on both 3.3.8 and 3.8.4 (live run)                                                                                                                                                                                                                                       |
| 21 | CI runs full suite twice per push/PR: 3.3.8 and 3.8.4 (01-05)                                             | VERIFIED | `.github/workflows/ci.yml` matrix `scala3-version: ["3.3.8", "3.8.4"]`, threaded via `-PscalaTestVersion`; both legs proven green locally                                                                                                                                                                |
| 22 | CI compiles against exactly one pinned Kotlin version (01-05)                                             | VERIFIED | No Kotlin matrix axis in `ci.yml`; `grep -c 'kotlin-version'` returns 0                                                                                                                                                                                                                                  |
| 23 | A developer can reproduce either CI leg locally with one documented command (01-05)                       | VERIFIED | README `## Running the build` section documents `./gradlew build -PscalaTestVersion=3.3.8` etc.                                                                                                                                                                                                          |
| 24 | Pinned versions and three verification tiers documented in repo (01-05)                                   | VERIFIED | README.md contains module table, version table, tier descriptions with real entry points (`TastyInspector`, `ScalaOracle`, `RealCompilerRoundTripTest`, `checkModelPurity`)                                                                                                                              |
| 25 | Both CI legs green on full suite at end of phase (01-05)                                                  | VERIFIED | Live re-run: `./gradlew clean build --continue -PscalaTestVersion=3.3.8` and `./gradlew clean build --continue` (3.8.4 default) both `BUILD SUCCESSFUL`, all 12 `kettle-testkit` tests passing on each leg                                                                                               |

**Score:** 25/25 truths verified

### Required Artifacts

| Artifact                                          | Expected                                                | Status                             | Details                                                                                                                                                             |
|---------------------------------------------------|---------------------------------------------------------|------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `settings.gradle.kts`                             | Six-module include list, foojay resolver                | VERIFIED                           | Contains `include(...)` with all six modules, `foojay-resolver-convention`                                                                                          |
| `gradle/libs.versions.toml`                       | Single source of pinned versions                        | VERIFIED                           | All exact-string pins present, no `kotlin-compiler-embeddable`                                                                                                      |
| `gradle/wrapper/gradle-wrapper.properties`        | Gradle 9.6.1 pin                                        | VERIFIED                           | Contains `gradle-9.6.1-bin.zip`                                                                                                                                     |
| `kettle-model/build.gradle.kts`                   | Zero-dep module + `checkModelPurity`                    | VERIFIED                           | Task present, wired into `check`, proven to fail on violation and pass clean                                                                                        |
| `kettle-compiler-plugin/build.gradle.kts`         | `compileOnly(libs.kotlin.compiler)`                     | VERIFIED                           | Present; `kotlin-compiler` absent from `runtimeClasspath`                                                                                                           |
| `kettle-gradle-plugin/build.gradle.kts`           | No project dep on compiler-plugin                       | VERIFIED                           | `grep -c 'project(":kettle-compiler-plugin")'` returns 0                                                                                                            |
| `kettle-testkit/build.gradle.kts`                 | `scalaOracle` config + version selection + system props | VERIFIED                           | `scalaOracle` configuration, `kettle.scalaOracle.classpath`/`.version` system properties present                                                                    |
| `kettle-testkit/.../ScalaOracle.kt`               | Isolated dotc Driver wrapper                            | VERIFIED (144 lines, ≥90 required) | `dotty.tools.dotc.Driver` referenced only reflectively; `ClassLoader.getPlatformClassLoader()`; `invokeObjectMethod` present; `options: List<String>` param present |
| `kettle-testkit/.../ScalaFixtures.kt`             | Placeholder Scala 3 fixture                             | VERIFIED                           | `sealed trait Marker`, case class + companion `Default` present                                                                                                     |
| `kettle-testkit/.../ScalaInterop.kt`              | Kotlin↔Scala collection bridges                         | VERIFIED (10 lines)                | `toScalaList`/`toKotlinList` present                                                                                                                                |
| `kettle-testkit/.../ScalaOracleSmokeTest.kt`      | Pass/fail/version assertions                            | VERIFIED (47 lines, ≥40 required)  | 3 tests, all green both legs                                                                                                                                        |
| `kettle-testkit/.../TastyInspector.kt`            | Reusable tasty-query wrapper                            | VERIFIED (52 lines, ≥40 required)  | `ClasspathLoaders.read`, `Contexts.Context.initialize`, `topLevelClass`/`declaredNames`/`parentNames`; zero fixture coupling                                        |
| `kettle-testkit/.../TastyQueryReadBackTest.kt`    | INFRA-02 read-back assertions                           | VERIFIED (68 lines, ≥50 required)  | 6 tests, all green both legs                                                                                                                                        |
| `kettle-testkit/.../ConsumerFixtures.kt`          | Happy/non-exhaustive/type-error sources                 | VERIFIED (60 lines, ≥45 required)  | All three constants present with expected result `kettle:43\|A7`                                                                                                    |
| `kettle-testkit/.../RealCompilerRoundTripTest.kt` | INFRA-03 round trip + 2 negatives                       | VERIFIED (76 lines, ≥60 required)  | 3 tests, all green both legs                                                                                                                                        |
| `.github/workflows/ci.yml`                        | Two-leg matrix, JDK21, wrapper                          | VERIFIED                           | Matrix `["3.3.8", "3.8.4"]`, `-PscalaTestVersion` threaded through, JDK 21 temurin, no Kotlin axis                                                                  |
| `README.md`                                       | Module map, versions, tiers, repro commands             | VERIFIED                           | All required strings present (versions, entry points, commands)                                                                                                     |

### Key Link Verification

| From                              | To                                | Via                                                     | Status | Details                                                                                                              |
|-----------------------------------|-----------------------------------|---------------------------------------------------------|--------|----------------------------------------------------------------------------------------------------------------------|
| `settings.gradle.kts`             | six module directories            | `include(...)`                                          | WIRED  | `./gradlew projects` lists all six                                                                                   |
| `kettle-model/build.gradle.kts`   | `check` lifecycle                 | `tasks.named("check") { dependsOn(checkModelPurity) }`  | WIRED  | Confirmed by live experiment: guard runs as part of `check`/`checkModelPurity` invocation and fails/passes correctly |
| `kettle-testkit/build.gradle.kts` | test JVM system properties        | `jvmArgumentProviders`                                  | WIRED  | `ScalaOracle` reads `kettle.scalaOracle.classpath`/`.version` successfully in all tests                              |
| `ScalaOracle.kt`                  | `dotty.tools.dotc.Driver`         | isolated `URLClassLoader` + reflection                  | WIRED  | Compile/execute tests pass; zero `import dotty.*` in source                                                          |
| `ScalaOracle.kt`                  | `-PscalaTestVersion`              | `System.getProperty(...)`                               | WIRED  | Version-matching test passes both legs                                                                               |
| `TastyInspector.kt`               | `tastyquery.jdk.ClasspathLoaders` | `ClasspathLoaders.read(...)`                            | WIRED  | Read-back tests pass (6/6)                                                                                           |
| `TastyInspector.kt`               | tasty-query `Context`             | `Contexts.Context.initialize(...)`                      | WIRED  | Same as above                                                                                                        |
| `TastyQueryReadBackTest.kt`       | `ScalaOracle.compile` output dir  | `TastyInspector.open(listOf(outDir, scala3LibraryJar))` | WIRED  | Test compiles fixture then opens inspector on the output; passes                                                     |
| `RealCompilerRoundTripTest.kt`    | fixture output directory          | `extraClasspath`                                        | WIRED  | Consumer compiles against fixture output; passes                                                                     |
| `RealCompilerRoundTripTest.kt`    | compiled consumer object          | `invokeObjectMethod(...)`                               | WIRED  | Real runtime value `kettle:43\|A7` returned and asserted                                                             |
| `RealCompilerRoundTripTest.kt`    | exhaustivity checking             | `options = listOf("-Werror")`                           | WIRED  | Differential test passes (good compiles, bad rejected)                                                               |
| `.github/workflows/ci.yml`        | `scalaOracle` configuration       | `-PscalaTestVersion` matrix value                       | WIRED  | Both matrix legs verified to resolve the matching `scala3-compiler_3` jar                                            |
| `.github/workflows/ci.yml`        | Gradle wrapper 9.6.1              | `./gradlew build --continue`                            | WIRED  | Both legs verified `BUILD SUCCESSFUL` locally with the exact commands                                                |

### Requirements Coverage

| Requirement | Source Plan  | Description                                                                  | Status    | Evidence                                                                                                      |
|-------------|--------------|------------------------------------------------------------------------------|-----------|---------------------------------------------------------------------------------------------------------------|
| INFRA-01    | 01-05        | CI pipeline compiles against pinned Kotlin + LTS-floor/latest Scala 3        | SATISFIED | `.github/workflows/ci.yml` matrix, both legs live-verified green                                              |
| INFRA-02    | 01-03        | Verify emitted TASTY structurally via tasty-query semantic model             | SATISFIED | `TastyInspector` + `TastyQueryReadBackTest`, 6/6 tests green both legs                                        |
| INFRA-03    | 01-02, 01-04 | Verify emitted TASTY via real compile-and-execute round trip                 | SATISFIED | `ScalaOracle` (compile/execute) + `RealCompilerRoundTripTest`, all green both legs; two negative cases proven |
| INFRA-04    | 01-01        | Project scaffolded as six modules, no cross-module compiler-dependency leaks | SATISFIED | Six modules confirmed, `checkModelPurity` wired into `check`, live-proven to fail/pass correctly              |

No orphaned requirements — all four requirement IDs declared in REQUIREMENTS.md for Phase 1 are claimed by exactly one
plan each and all are satisfied.

### Anti-Patterns Found

| File                                      | Line    | Pattern                        | Severity | Impact                                                                                                                                          |
|-------------------------------------------|---------|--------------------------------|----------|-------------------------------------------------------------------------------------------------------------------------------------------------|
| `ScalaFixtures.kt`, `ConsumerFixtures.kt` | various | `PLACEHOLDER_*` constant names | ℹ️ Info   | Intentional — these are the documented placeholder/consumer fixture stand-ins for pre-Phase-2 TASTY, not incomplete implementation. No blocker. |

No TODO/FIXME/HACK markers, no empty stub implementations, no console-log-only handlers found in any phase-1 source or
build file.

### Human Verification Required

None. All must-haves for this phase are mechanically verifiable (Gradle build output, JUnit test results, grep against
source/config), and all were independently re-executed live during this verification pass (not merely trusted from
SUMMARY.md), including:

- Live re-run of `./gradlew clean build --continue -PscalaTestVersion=3.3.8` and the default 3.8.4 leg, both
  `BUILD SUCCESSFUL` with all 12 `kettle-testkit` tests passing on each leg.
- Live re-run of the `checkModelPurity` deliberate-violation experiment (inject `testImplementation(libs.tasty.query)`,
  confirm failure with the exact `INFRA-04 violation` message, revert, confirm pass and clean `git status`).

### Gaps Summary

None. All 25 derived observable truths across the phase's five plans are verified against the live codebase (not just
SUMMARY claims), all required artifacts exist and meet substantive-content thresholds, all key links are wired and
exercised by passing tests, and both Scala 3 CI-matrix legs are proven green with a fresh `clean build` run performed as
part of this verification.

---

_Verified: 2026-08-01T20:49:33Z_
_Verifier: Claude (gsd-verifier)_
