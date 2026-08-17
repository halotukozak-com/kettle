---
phase: 03-kotlin-ir-extraction-core-type-mapping
plan: 09
subsystem: infra
tags: [gradle-plugin, kotlin-gradle-plugin-api, maven-publish, java-gradle-plugin, kotlinc-compiler-plugin]

# Dependency graph
requires:
  - phase: 03-kotlin-ir-extraction-core-type-mapping (03-07)
    provides: KettleTastyPipeline, KettleConfigurationKeys, TastyAttributionMain/TastyAttributionPass, OUTPUT_DIR_OPTION on KettleCommandLineProcessor
provides:
  - KettleGradlePlugin — a real KotlinCompilerPluginSupportPlugin registered under id "dev.kettle"
  - build-local Maven repo (build/kettle-test-repo) publishing kettle-model, kettle-mapper, kettle-tasty-emitter, kettle-compiler-plugin
  - GRADLE_PLUGIN_ID / EMITTER_ARTIFACT_ID / OUTPUT_DIR_OPTION constants added to KettlePluginCoordinates
affects: [03-10 (GradleRunner functional test that closes TYPE-01)]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "KotlinCompilerPluginSupportPlugin SPI implementation with per-compilation wiring (apply() registers nothing; applyToCompilation() does all the work)"
    - "compileAllTaskName.dependsOn(attributionTask) instead of finalizedBy, to guarantee ordering before jar"
    - "WriteProperties-generated version resource read via ClassLoader.getResourceAsStream at runtime, so a Gradle plugin's own coordinate version is never a restated literal"
    - "build-local maven-publish repository (kettleTestRepo) for modules a same-build consumer Gradle project resolves by Maven coordinate"

key-files:
  created:
    - kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleGradlePluginTest.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/KettlePluginCoordinatesTest.kt
  modified:
    - build.gradle.kts
    - kettle-gradle-plugin/build.gradle.kts
    - kettle-model/src/main/kotlin/dev/kettle/model/KettlePluginCoordinates.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleCommandLineProcessor.kt

key-decisions:
  - "03-07 had already placed OUTPUT_DIR_OPTION as a companion-object const in KettleCommandLineProcessor.kt (not in KettlePluginCoordinates); Task 1 changed only its initializer to KettlePluginCoordinates.OUTPUT_DIR_OPTION, keeping the constant's name and visibility unchanged so nothing else in the compiler-plugin module needed to change"
  - "the (task as KotlinCompileTool) cast in applyToCompilation compiled as written against kotlin-gradle-plugin-api 2.4.0 — no drift from the plan's javap-verified interfaces"
  - "root build.gradle.kts's extensions.configure(PublishingExtension::class.java) { publishing -> ... } form (as literally given in the plan) does not compile under the Kotlin DSL here — overload resolution is ambiguous and Action<T> SAM-converts to a T.() -> Unit receiver lambda, not one with a named parameter; fixed by using the org.gradle.kotlin.dsl.configure<T> { } and publications.create<MavenPublication>(name) { } extension functions instead, with receiver-implicit bodies (no explicit publishing/publication/repository parameter names)"
  - "KettleGradlePluginTest as written in the plan calls KettleGradlePlugin().compilerPluginId / .pluginArtifact using Kotlin property syntax; getCompilerPluginId()/getPluginArtifact() are genuine Kotlin fun overrides of KotlinCompilerPluginSupportPlugin (confirmed by the fact that override fun ... compiles against the interface), not properties, so Kotlin does not synthesize property-call syntax for them — fixed the test to call .getCompilerPluginId()/.getPluginArtifact() explicitly"
  - "generated task names confirmed by real Gradle run: publishAllPublicationsToKettleTestRepoRepository (per publishable module) and kettleAttachTasty<Compilation> (e.g. kettleAttachTastyMain for the main JVM compilation) — 03-10 can rely on both verbatim"
  - "maven-publish with a plain maven { } repository on -SNAPSHOT versions produces Maven unique-timestamped snapshot artifacts (kettle-compiler-plugin-0.1.0-<timestamp>-<build>.jar) under build/kettle-test-repo rather than a literal 0.1.0-SNAPSHOT filename; this is standard Maven repository behavior (resolved via maven-metadata.xml) and is exactly what makes the fixture's changing-module cache-bypass in 03-10 necessary and correct"

patterns-established:
  - "Gradle-plugin version constants must never be Gradle-build-script literals: generate them into a resource via WriteProperties and read them back through a companion-object lazy property, so the plugin's own coordinate can never drift from project.version"

requirements-completed: []  # TYPE-01 deliberately left Pending — this plan contributes to it but does not close it (03-10 does, with a real GradleRunner build)

# Metrics
duration: 10min
completed: 2026-08-15
---

# Phase 3 Plan 09: KettleGradlePlugin (kettle-gradle-plugin) Summary

**A real `KotlinCompilerPluginSupportPlugin` under id `dev.kettle` that registers Kettle's compiler plugin by Maven
coordinate on every JVM Kotlin compilation, passes the compilation's own destination directory as `outputDir`, and
chains a post-compile `TastyAttributionMain` JavaExec task ahead of `classes`/`jar` — plus a build-local `maven-publish`
repository so a real consumer Gradle build can resolve `dev.kettle:kettle-compiler-plugin` and its three runtime modules
by coordinate.**

## Performance

- **Duration:** 10 min
- **Started:** 2026-08-15T20:41:26Z
- **Completed:** 2026-08-15T20:50:41Z
- **Tasks:** 2
- **Files modified:** 8 (4 created, 4 modified; 1 stub `.gitkeep` removed)

## Accomplishments

- `kettle-gradle-plugin` is no longer an empty stub — `KettleGradlePlugin` implements the full
  `KotlinCompilerPluginSupportPlugin` SPI contract (id, plugin artifact, applicability, per-compilation options,
  attribution task wiring)
- `KettlePluginCoordinates` in `kettle-model` is now the single source of truth for the Gradle plugin id, the emitter
  artifact id, and the `outputDir` option name, matching the pre-existing compiler-plugin/artifact-id constants
- `build/kettle-test-repo` now exists as a real Maven repository publishing `kettle-model`, `kettle-mapper`,
  `kettle-tasty-emitter` and `kettle-compiler-plugin` — verified to contain jars, poms and `.module` files, with the
  `kettle-compiler-plugin` pom listing `kettle-tasty-emitter` as a runtime dependency and zero `kotlin-compiler` entries
  (INFRA-04 intact)
- Full `./gradlew build --continue` is green on both matrix legs (`scala3Latest` default and `-PscalaTestVersion=3.3.8`)

## Task Commits

Each task was committed atomically:

1. **Task 1: Shared constants and a build-local Maven repo a consumer build can resolve** - `291dfac` (feat)
2. **Task 2: The KettleGradlePlugin — compiler-plugin registration, outputDir option, attribution task** - `88bf6e8`
   (feat)

**Plan metadata:** pending (this summary commit)

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/KettlePluginCoordinates.kt` - added `GRADLE_PLUGIN_ID`,
  `EMITTER_ARTIFACT_ID`, `OUTPUT_DIR_OPTION` constants
- `kettle-model/src/test/kotlin/dev/kettle/model/KettlePluginCoordinatesTest.kt` - pins all six constants and the
  `PLUGIN_ID`/`GRADLE_PLUGIN_ID` namespace relationship
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleCommandLineProcessor.kt` - `OUTPUT_DIR_OPTION` now
  derives from `KettlePluginCoordinates.OUTPUT_DIR_OPTION` instead of restating the literal
- `build.gradle.kts` - publishes `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin` into
  `build/kettle-test-repo` via a `kettleTestRepo` maven-publish repository, applied only to modules that apply the
  Kotlin JVM plugin
- `kettle-gradle-plugin/build.gradle.kts` - `java-gradle-plugin` + `gradlePlugin { }` block registering id `dev.kettle`;
  `WriteProperties`-generated `kettle-version.properties` resource; `compileOnly` on `kotlin-gradle-plugin-api`;
  `tasks.test` depends on the four publish tasks and exposes `kettle.version`/`kettle.testRepo`/`kettle.kotlinVersion`
  system properties
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt` (new) - the
  `KotlinCompilerPluginSupportPlugin` implementation
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleGradlePluginTest.kt` (new) - 5 unit tests covering
  id/artifact/version-resource/descriptor and no-Kotlin-plugin safety

## Decisions Made

- 03-07 placed `OUTPUT_DIR_OPTION` in `KettleCommandLineProcessor`'s companion object, not in
  `KettlePluginCoordinates` — Task 1 re-pointed only its initializer, per the plan's documented first case.
- `(task as KotlinCompileTool).destinationDirectory` compiled exactly as the plan's javap-verified interface predicted;
  no re-probe against the jar was needed.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] root `build.gradle.kts`'s `PublishingExtension` configuration block as literally written in the plan
does not compile**

- **Found during:** Task 1 verification
  (`./gradlew :kettle-compiler-plugin:publishAllPublicationsToKettleTestRepoRepository`)
- **Issue:** `extensions.configure(PublishingExtension::class.java) { publishing -> ... }` and the nested
  `publications.create("maven", MavenPublication::class.java) { publication -> ... }` /
  `repositories.maven { repository -> ... }` calls hit Kotlin DSL overload-resolution ambiguity: `Action<T>`
  SAM-converts to a `T.() -> Unit` receiver lambda, which is incompatible with an explicit named lambda parameter.
- **Fix:** Switched to the `org.gradle.kotlin.dsl.configure<PublishingExtension> { }` and
  `publications.create<MavenPublication>("maven") { }` extension functions, with implicit-receiver lambda bodies
  (`from(...)`, `name = ...`, `setUrl(...)` instead of `publishing.` / `publication.` / `repository.` prefixes).
- **Files modified:** `build.gradle.kts`
- **Verification:**
  `./gradlew :kettle-model:test :kettle-model:checkModelPurity :kettle-compiler-plugin:publishAllPublicationsToKettleTestRepoRepository`
  and the four-module publish run both succeed; `build/kettle-test-repo` contains the expected jars/poms.
- **Committed in:** `291dfac` (Task 1 commit)

**2. [Rule 1 - Bug] `KettleGradlePluginTest` as written calls interface methods via Kotlin property syntax, which does
not compile**

- **Found during:** Task 2, RED-to-GREEN transition (`./gradlew :kettle-gradle-plugin:test`)
- **Issue:** The plan's test body calls `KettleGradlePlugin().compilerPluginId` and `.pluginArtifact`, but
  `KotlinCompilerPluginSupportPlugin.getCompilerPluginId()`/`getPluginArtifact()` are real Kotlin `fun` declarations
  (confirmed because `override fun getCompilerPluginId(): String = ...` compiles cleanly against the interface —
  overriding a `val` with a `fun` would not). Kotlin only synthesizes property-call syntax for Java-declared getters,
  not Kotlin ones, so the property-style calls fail to resolve.
- **Fix:** Changed the two call sites to explicit method calls, `.getCompilerPluginId()` and `.getPluginArtifact()`.
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleGradlePluginTest.kt`
- **Verification:** `./gradlew :kettle-gradle-plugin:test` — all 5 tests pass.
- **Committed in:** `88bf6e8` (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (2 Rule 1 — Kotlin-DSL/compiler bugs in the plan's own literal code samples)
**Impact on plan:** Both fixes are mechanical Kotlin-syntax corrections with zero behavioral or architectural change
from what the plan specified; no scope creep.

## Issues Encountered

None beyond the two auto-fixed compile issues above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `kettle-gradle-plugin` is a real, tested Gradle plugin and `build/kettle-test-repo` resolves all four `dev.kettle`
  artifacts by coordinate — 03-10 can now run a real `GradleRunner` build in a temp directory, apply `id("dev.kettle")`,
  and prove `.tasty` lands beside `.class` in a genuine Gradle build, which is what finally closes TYPE-01.
- Generated task names confirmed for 03-10 to depend on directly: `publishAllPublicationsToKettleTestRepoRepository`
  (per module) and `kettleAttachTasty<Compilation>` (e.g. `kettleAttachTastyMain`).
- TYPE-01 deliberately left `[ ]` Pending in REQUIREMENTS.md, confirmed unchanged after this plan's execution.

---
*Phase: 03-kotlin-ir-extraction-core-type-mapping*
*Completed: 2026-08-15*

## Self-Check: PASSED

All created files verified present on disk; both task commits (`291dfac`, `88bf6e8`) verified present in git history.
