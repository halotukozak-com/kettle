---
phase: 03-kotlin-ir-extraction-core-type-mapping
plan: 10
subsystem: kettle-gradle-plugin (functional test) + real-Gradle-build bug fixes
tags: [gradle, testkit, tasty, gradle-plugin, kotlin-compiler-plugin, requirements-closure]
dependency-graph:
  requires:
    - 03-09 (KettleGradlePlugin as a real KotlinCompilerPluginSupportPlugin, build-local kettleTestRepo)
    - 03-07 (KettleTastyPipeline wired into IrGenerationExtension; TastyAttributionPass/TastyAttributionMain)
  provides:
    - "GradleRunner functional-test evidence that a real ./gradlew build applying id(\"dev.kettle\") produces .tasty beside .class"
    - "TYPE-01 closure in REQUIREMENTS.md — the last open Phase 3 requirement"
  affects:
    - kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt (two real-Gradle-build bugs fixed)
    - build.gradle.kts (kettle-gradle-plugin now publishes its own pluginMaven + marker into kettleTestRepo)
tech-stack:
  added:
    - org.gradle.testkit.runner.GradleRunner (already a testImplementation dependency from 03-09; first real use)
  patterns:
    - "Real-consumer plugin resolution over withPluginClasspath() injection when the plugin under test itself needs another Gradle-plugin's runtime classes visible (KotlinCompilerPluginSupportPlugin)"
    - "Attribution-task naming built from KotlinTarget.disambiguationClassifier.orEmpty() + compilation.name, never the raw KotlinCompilation.disambiguatedName, which string-concatenates a null classifier into the literal \"null\""
key-files:
  created:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleSampleProject.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleGradlePluginFunctionalTest.kt
  modified:
    - build.gradle.kts (kettle-gradle-plugin added to publishableModules; skip the hand-authored "maven" publication for it since java-gradle-plugin generates its own "pluginMaven" + marker)
    - kettle-gradle-plugin/build.gradle.kts (kettle-gradle-plugin's own publish task added to tasks.test's dependsOn)
    - kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt (dropped the OUTPUT_DIR_OPTION self-reference; task name built null-safely)
    - .planning/REQUIREMENTS.md (TYPE-01 marked complete; traceability row updated)
decisions:
  - "withPluginClasspath() TestKit injection does not work for a Gradle plugin that itself implements KotlinCompilerPluginSupportPlugin: kotlin-gradle-plugin-api is deliberately compileOnly (03-09), so the injected dev.kettle classloader has no visibility of that interface's classes, and Gradle's own plugin loader throws NoClassDefFoundError before any test logic runs. Switched to the fully published route the plan's own fallback anticipated: kettle-gradle-plugin publishes itself (its java-gradle-plugin-generated pluginMaven + dev.kettle marker publication) into build-local kettleTestRepo, and the fixture writes id(\"dev.kettle\") version \"<kettle.version>\" instead of an unversioned id."
  - "applyToCompilation must never derive a SubpluginOption from that same KotlinCompilation's own compile task output property (here destinationDirectory): Gradle explicitly rejects using a task's own output as one of that same task's own inputs (pluginOptions) at execution-prep time (\"Querying the mapped value ... before task ':compileKotlin' has completed is not supported\"). Removed the OUTPUT_DIR_OPTION entirely; KettleTastyPipeline.resolveOutputDir() already falls back to JVMConfigurationKeys.OUTPUT_DIRECTORY (set by kotlinc itself from the same -d argument), so no compiler-plugin-side change was needed."
  - "KotlinCompilation.disambiguatedName is unsafe for building Gradle task names: its upstream implementation is a raw StringBuilder.append(target.disambiguationClassifier) followed by the compilation name, and Java's null-to-String coercion turns a null classifier (the plain kotlin(\"jvm\") plugin's single implicit target) into the literal \"nullMain\". The attribution task name is now built from disambiguationClassifier.orEmpty() + name.replaceFirstChar{...} directly, giving kettleAttachTastyMain as originally intended by 03-09's design and this plan's own literal task-path assertions."
metrics:
  duration: 25min
  completed: 2026-08-15
---

# Phase 3 Plan 10: Real Gradle Build Proves TYPE-01 Summary

A `GradleRunner` functional test running a genuine `./gradlew build` against a generated Kotlin project that applies
`id("dev.kettle")` — the only test in the repository that exercises real Gradle wiring rather than kctfork or unit-level
stubs — proving `.tasty` lands beside `.class`, carries the TASTY magic bytes, and that kotlinc's own `.class` file is
attributed, closing TYPE-01 and all five Phase 3 requirements.

## What Was Built

- **`KettleSampleProject`** (`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/`): writes a self-contained
  Kotlin/Gradle project (`settings.gradle.kts`, `build.gradle.kts`, three Kotlin sources —
  `Widget`, an interface/impl pair `Greeter`/`Circle`, and object `Solo`) that resolves both `id("dev.kettle")`
  and the compiler plugin from the build-local `kettle-test-repo`.
- **`KettleGradlePluginFunctionalTest`** (5 tests): a real build produces `.tasty` beside every `.class`
  (including Kettle-authored `Solo$.class`); the `.tasty` starts with TASTY magic `0x5CA1AB1F` and the sibling
  `.class` carries the `TASTY` attribute string; no declaration in the sample is reported unrepresentable; a second
  build is byte-for-byte idempotent for both files while `kettleAttachTastyMain` deliberately re-runs every time; the
  assembled `kettle-sample.jar` carries the `.tasty` entries alongside the `.class` entries.
- **REQUIREMENTS.md**: TYPE-01 marked `[x]`/Complete — all five Phase 3 requirements (TYPE-01..05) are now complete.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking, anticipated by the plan itself] `withPluginClasspath()` injection fails with
`NoClassDefFoundError` on `KotlinCompilerPluginSupportPlugin`**

- **Found during:** Task 1, first real run of the functional test
- **Issue:** TestKit's `withPluginClasspath()` injects `kettle-gradle-plugin`'s own runtime classpath into an isolated
  classloader. Since `kotlin-gradle-plugin-api` is deliberately `compileOnly` (03-09, to keep two copies of
  `KotlinCompilerPluginSupportPlugin` off the injected classpath and preserve `plugins.withType()`
  lookup), the injected classloader has no `KotlinCompilerPluginSupportPlugin` class at all — Gradle's own plugin loader
  throws `NoClassDefFoundError` before applying the plugin.
- **Fix:** Followed the plan's own documented fallback: added `"kettle-gradle-plugin"` to
  `publishableModules` in the root `build.gradle.kts`; `java-gradle-plugin` + `maven-publish` generate the
  `pluginMaven` publication and `dev.kettle` marker automatically (special-cased to skip the hand-authored
  `"maven"` publication for this one module, since two publications at one coordinate is a hard error); added
  `:kettle-gradle-plugin:publishAllPublicationsToKettleTestRepoRepository` to `tasks.test`'s
  `dependsOn`; dropped `withPluginClasspath()`; the fixture now writes
  `id("dev.kettle") version "<kettle.version>"`.
- **Files modified:** `build.gradle.kts`, `kettle-gradle-plugin/build.gradle.kts`,
  `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleSampleProject.kt`,
  `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleGradlePluginFunctionalTest.kt`
- **Commit:** d9dedcf

**2. [Rule 1 - Bug] Duplicate publication warning from the `plugins.withId` timing**

- **Found during:** Task 1, after fixing #1, next real run
- **Issue:** `plugins.hasPlugin("java-gradle-plugin")` was used to skip the hand-authored `"maven"`
  publication for `kettle-gradle-plugin`, but `plugins.withId("org.jetbrains.kotlin.jvm") { ... }` fires synchronously
  as soon as the Kotlin plugin line in `plugins { }` is processed — before the next line (`` `java-gradle-plugin` ``)
  applies — so the check always saw it as absent, and both `"maven"` and the auto-generated `"pluginMaven"` publications
  were created at the identical coordinate (Gradle warned they
  "will overwrite each other").
- **Fix:** Replaced the plugin-presence check with a static module-name check (`kettle-gradle-plugin` is known ahead of
  time to be the one plugin-marker module).
- **Files modified:** `build.gradle.kts`
- **Commit:** d9dedcf

**3. [Rule 1 - Bug] `applyToCompilation` wired compileKotlin's own output as its own input**

- **Found during:** Task 1, after fixing #2, next real run
- **Issue:** `applyToCompilation` returned `destinationDir.map { ... SubpluginOption(...) }`, where
  `destinationDir` was `kotlinCompilation.compileTaskProvider.flatMap { it.destinationDirectory }` — an OUTPUT property
  of the very `compileKotlin` task this Provider becomes an INPUT (`pluginOptions`) of. Gradle explicitly rejects this
  same-task input/output cycle at task-execution-prep time:
  `"Querying the mapped value of map(flatmap(provider(task 'compileKotlin', ...))) before task
  ':compileKotlin' has completed is not supported"`. No unit test (03-09's `ProjectBuilder`-based
  `KettleGradlePluginTest`) exercised a real `KotlinCompilation` instance, so this was invisible until a real build ran.
- **Fix:** Removed the `OUTPUT_DIR_OPTION` SubpluginOption entirely; `applyToCompilation` now returns an empty option
  list. `KettleTastyPipeline.resolveOutputDir()` already falls back to
  `JVMConfigurationKeys.OUTPUT_DIRECTORY` (set by kotlinc itself from the same `-d` argument, read from *inside*
  kotlinc's own process — after `compileKotlin`'s inputs are already resolved, so no self-reference problem there), so
  the fallback alone is sufficient; no `kettle-compiler-plugin` change was needed.
- **Files modified:** `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt`
- **Commit:** d9dedcf

**4. [Rule 1 - Bug] Attribution task named `kettleAttachTastyNullMain` instead of `kettleAttachTastyMain`**

- **Found during:** Task 1, after fixing #3, next real run
- **Issue:** `kotlinCompilation.disambiguatedName`'s upstream implementation (KGP 2.4.0) is a raw
  `StringBuilder().append(target.disambiguationClassifier).append(name.titlecased())`. The plain
  `kotlin("jvm")` plugin's single implicit target has a `null` `disambiguationClassifier`, and Java's
  `StringBuilder.append(String)` coerces `null` to the literal text `"null"`, producing `"nullMain"` — a task named
  `:kettleAttachTastyNullMain` rather than the `:kettleAttachTastyMain` this plan's own tests (and 03-09's design)
  assert on literally.
- **Fix:** Built the task name manually from `kotlinCompilation.target.disambiguationClassifier.orEmpty()` +
  `kotlinCompilation.name.replaceFirstChar { it.uppercase() }`, matching upstream's non-null-classifier behavior exactly
  while avoiding the null-coercion artifact.
- **Files modified:** `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt`
- **Commit:** d9dedcf

**5. [Rule 1 - Bug] Test's own "no unrepresentable declaration" check matched a benign log line**

- **Found during:** Task 1, after fixing #4, next real run
- **Issue:** `TastyAttributionMain` logs a normal success line on every run:
  `"Kettle: attributed <dir> — patched=N created=N unchanged=N"`. The test's original
  `!result.output.contains("Kettle:")` assertion (meant to catch `KettleTastyPipeline.warn()`'s
  `"Kettle: <message>"` unrepresentable-declaration warnings) also matched this benign line, since both happen to share
  the `"Kettle:"` prefix.
- **Fix:** Narrowed the check to filter build-output lines containing `"Kettle:"` but excluding
  `"Kettle: attributed"`.
- **Files modified:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleGradlePluginFunctionalTest.kt`
- **Commit:** d9dedcf

None of these five required an architectural decision (Rule 4) — all were bugs or blockers directly exercised by this
plan's own new real-Gradle-build test, fixed inline per Rules 1/3, and none touch
`kettle-compiler-plugin/src/main` or `kettle-tasty-emitter/src/main` (confirmed empty diff on both).

## Issues Encountered

None beyond the five auto-fixed items above — no checkpoints, no authentication gates, no deferred items.

## Verification

- `./gradlew :kettle-gradle-plugin:test` — 10/10 tests green (5 unit from 03-09, 5 functional from this plan)
- `./gradlew build --continue -PscalaTestVersion=3.3.8` — `BUILD SUCCESSFUL`
- `./gradlew build --continue -PscalaTestVersion=3.8.4` — `BUILD SUCCESSFUL`
- `grep -c '\- \[x\] \*\*TYPE-0' .planning/REQUIREMENTS.md` → 5; zero `[ ]` TYPE rows; zero `Pending` TYPE traceability
  rows
- `ls kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/` lists `KettleGradlePlugin.kt` — the first gap
  `03-VERIFICATION.md` found ("kettle-gradle-plugin has no implementation at all") is now false

## Timing Notes

First TestKit run in this session took roughly the duration of a normal `./gradlew :kettle-gradle-plugin:test`
invocation (well under a minute) because the Kotlin Gradle Plugin and stdlib were already present in the ambient Gradle
user home from earlier Phase 3 work — the "first run downloads KGP, can take minutes" warning in the plan did not
materialize on this machine. CI (a clean Gradle user home) should still budget several minutes for the first
`KettleGradlePluginFunctionalTest` run.

## Next Steps

Phase 3 is complete: TYPE-01..05 are all `[x]` in REQUIREMENTS.md. Per this plan's own `<output>` directive,
`/gsd:verify-work` should be re-run against `03-VERIFICATION.md`'s five truths before Phase 3 is formally closed.

## Self-Check: PASSED

All created/modified files confirmed present on disk; both task commits (d9dedcf, f52ad2f) confirmed present in
`git log`.
