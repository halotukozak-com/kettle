---
phase: 03-kotlin-ir-extraction-core-type-mapping
verified: 2026-08-15T21:17:33Z
status: passed
score: 5/5 success criteria verified
re_verification:
  previous_status: gaps_found
  previous_score: 0/5
  gaps_closed:
    - "Running a Gradle build on a Kotlin module with the plugin applied produces a .tasty file alongside the normal .class output"
    - "A Kotlin class/interface with inheritance appears in emitted TASTY with correct supertype linkage, consumable from Scala 3"
    - "A Kotlin generic class with in/out variance appears with matching -/+ variance in emitted TASTY"
    - "A top-level Kotlin function/property is callable from Scala 3 without an exposed wrapper class"
    - "A Kotlin object/companion object appears as a Scala object with correct companion linkage"
  gaps_remaining: []
  regressions: []
---

# Phase 3: Kotlin IR Extraction & Core Type Mapping Verification Report

**Phase Goal:** The full pipeline — Kotlin compiler plugin, IR extraction, mapper, emitter, Gradle wiring — works end-to-end for the cleanest, most mechanical Kotlin constructs.
**Verified:** 2026-08-15T21:17:33Z
**Status:** passed
**Re-verification:** Yes — after gap closure (plans 03-05 through 03-10, all `gap_closure: true`)

## Goal Achievement

The prior verification (2026-08-04) found the pipeline's two ends independently proven but never
joined: `kettle-mapper` and `kettle-gradle-plugin` were empty `.gitkeep` stubs, `Scala3TreePickler`
explicitly `require`d no object/companion input, and `KettleIrGenerationExtension` discarded the
extracted module through a no-op default callback. Six gap-closure plans (03-05..03-10) were written
and executed against that exact gap list. This verification re-derives each of the five ROADMAP success
criteria from scratch against the current codebase — reading every plan's `must_haves`, checking the
artifacts exist substantively and are wired together, and **running the actual test suites** rather than
trusting SUMMARY self-reports.

`./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test -PscalaTestVersion=3.3.8` → `BUILD SUCCESSFUL`, 0 failures across all four modules (`kettle-gradle-plugin:test` reported `UP-TO-DATE`; its JUnit XML timestamp of 2026-08-15T21:08 confirms a genuine recent green run, cross-checked directly below).

### Observable Truths (ROADMAP Success Criteria)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | Gradle build with plugin applied produces `.tasty` alongside `.class` | ✓ VERIFIED | `KettleGradlePluginFunctionalTest` (5 tests, 0 failures, JUnit XML `tests="5" failures="0" errors="0"` dated 2026-08-15T21:08Z) runs a real `GradleRunner` build of a generated project applying `id("dev.kettle")`: `.tasty` lands beside `.class` (including a Kettle-authored `Solo$.class`), starts with TASTY magic `0x5CA1AB1F`, the sibling `.class` is attributed, a rebuild is byte-for-byte idempotent, and the assembled jar carries the `.tasty` entries |
| 2 | Kotlin class/interface with inheritance appears in emitted TASTY, consumable from Scala 3 | ✓ VERIFIED | `InheritanceAndVarianceAcceptanceTest` (9 tests, 0 failures) compiles real Kotlin source through the real `KettlePluginRegistrar`, attributes it, and a real `scalac` (`-Werror`, both 3.3.8/3.8.4 legs) accepts a Scala 3 consumer using the supertype link in the correct direction |
| 3 | Generic class with `in`/`out` variance appears with matching `-`/`+` | ✓ VERIFIED | Same `InheritanceAndVarianceAcceptanceTest` file covers the covariant/contravariant/invariant compile-and-reject matrix from real Kotlin source through real scalac; `KotlinToScala3Mapper.kt:335-337` maps `KVariance.IN→CONTRAVARIANT`, `OUT→COVARIANT`, `INVARIANT→INVARIANT` exhaustively |
| 4 | Top-level Kotlin function/property callable from Scala 3 without wrapper | ✓ VERIFIED | `TopLevelAndObjectAcceptanceTest` (5 tests, 0 failures) proves a real Kotlin top-level fn/property is callable through a plain package import with no wrapper class named in the consumer, and that a name the `$package` facade never declared is rejected (proving the TASTY is really read) |
| 5 | Kotlin object/companion appears as Scala object with companion linkage | ✓ VERIFIED | Same `TopLevelAndObjectAcceptanceTest` proves a Kotlin object is a Scala 3 object and a companion is reachable as its class's companion, from real Kotlin source; `Scala3TreePickler.pickleObject` (line 160) and `ObjectShapeAcceptanceTest` (4 tests, 0 failures) independently prove the pickling shape; the old `require(unit.objectDef == null)` guard is gone |

**Score:** 5/5 truths verified — all closed by the gap-closure wave, all re-confirmed against a live test run in this verification (not SUMMARY claims).

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-tasty-emitter/.../pickle/Scala3TreePickler.kt` | Object/companion/`$package` pickling added to class half (03-05) | ✓ VERIFIED | 365 lines (≥300); `pickleObject` present; `require(unit.objectDef == null)` guard removed; `objectClass` name-table usage present |
| `kettle-tasty-emitter/.../classfile/KettleClassFileWriter.kt` | From-scratch JVM class file for Scala-only names (03-05) | ✓ VERIFIED | 88 lines (≥50), `class KettleClassFileWriter` present, used by `Scala3TastyEmitter` |
| `kettle-tasty-emitter/.../ObjectShapeAcceptanceTest.kt` | TYPE-04/05 real-scalac evidence over hand-built units (03-05) | ✓ VERIFIED | 145 lines (≥110), 4 tests, 0 failures |
| `kettle-mapper/.../Scala3TypeMapping.kt` | Kotlin→Scala 3 type mapping + builtin table (03-06) | ✓ VERIFIED | 73 lines (≥70), exports `Scala3TypeMapping`, 11 tests 0 failures |
| `kettle-mapper/.../KotlinToScala3Mapper.kt` | `KModule → MappedModule` (03-06) | ✓ VERIFIED | 345 lines (≥170), exports `KotlinToScala3Mapper`/`MappedModule`/`MappedUnit`, `fun map(module: KModule)` present |
| `kettle-mapper/.../KotlinToScala3MapperTest.kt` | Mapping assertions across all shapes + skip rules (03-06) | ✓ VERIFIED | 376 lines (≥180), 25 tests, 0 failures |
| `kettle-tasty-emitter/.../Scala3TastyEmitter.kt` | Production emission: `Scala3SourceUnit → .tasty` + `.class` on disk (03-07) | ✓ VERIFIED | 97 lines (≥80), exports `Scala3TastyEmitter`/`EmittedSourceUnit` |
| `kettle-tasty-emitter/.../classfile/TastyAttributionPass.kt` | Post-compile pass patching sibling `.class` files (03-07) | ✓ VERIFIED | 98 lines (≥70), exports `TastyAttributionPass` |
| `kettle-compiler-plugin/.../KettleTastyPipeline.kt` | `KModule → mapper → emitter → disk` (03-07) | ⚠️ MINOR — under target line count | 64 lines vs. plan's `min_lines: 80`; content is complete and non-stub: runs `KotlinToScala3Mapper().map()`, reports diagnostics as compiler `WARNING`s via `MessageCollector`, calls `Scala3TastyEmitter().writeTo(...)`, resolves output dir from the explicit option first then `JVMConfigurationKeys.OUTPUT_DIRECTORY`. The line-count shortfall reflects an efficient implementation, not a missing feature — every `must_haves.key_links` pattern for this file is present and every `must_haves.truths` claim is independently proven by `KettleTastyPipelineTest` (11 tests, 0 failures) and the downstream acceptance tests |
| `kettle-compiler-plugin/.../KettleTastyPipelineTest.kt` | kctfork evidence for all 5 Phase 3 shapes (03-07) | ✓ VERIFIED | 201 lines (≥120), 11 tests, 0 failures |
| `kettle-compiler-plugin/.../support/KettleEmittedClasspath.kt` | Kotlin source → real kotlinc+plugin → attributed classpath dir (03-08) | ✓ VERIFIED | 60 lines (≥45), exports `KettleEmittedClasspath` |
| `kettle-compiler-plugin/.../InheritanceAndVarianceAcceptanceTest.kt` | TYPE-02/03 real-scalac evidence from real Kotlin source (03-08) | ✓ VERIFIED | 196 lines (≥130), 9 tests, 0 failures |
| `kettle-compiler-plugin/.../TopLevelAndObjectAcceptanceTest.kt` | TYPE-04/05 real-scalac evidence from real Kotlin source (03-08) | ✓ VERIFIED | 189 lines (≥120), 5 tests, 0 failures |
| `kettle-gradle-plugin/.../KettleGradlePlugin.kt` | Real `KotlinCompilerPluginSupportPlugin` (03-09) | ✓ VERIFIED | 148 lines (≥90), exports `KettleGradlePlugin`, `class KettleGradlePlugin : KotlinCompilerPluginSupportPlugin` |
| `kettle-gradle-plugin/build.gradle.kts` | `gradlePlugin` descriptor + publish wiring (03-09) | ✓ VERIFIED | 88 lines (≥60), contains `gradlePlugin` |
| `build.gradle.kts` | `maven-publish` into `build/kettle-test-repo` (03-09) | ✓ VERIFIED | 67 lines (≥30), contains `kettleTestRepo` |
| `kettle-model/.../KettlePluginCoordinates.kt` | `GRADLE_PLUGIN_ID`, `OUTPUT_DIR_OPTION`, `EMITTER_ARTIFACT_ID` constants (03-09) | ✓ VERIFIED | 39 lines, contains `GRADLE_PLUGIN_ID` |
| `kettle-gradle-plugin/.../support/KettleSampleProject.kt` | Self-contained sample project fixture (03-10) | ✓ VERIFIED | 114 lines (≥60), exports `KettleSampleProject` |
| `kettle-gradle-plugin/.../KettleGradlePluginFunctionalTest.kt` | GradleRunner evidence for ROADMAP Success Criterion 1 (03-10) | ✓ VERIFIED | 152 lines (≥110), 5 tests, 0 failures, JUnit XML dated 2026-08-15T21:08Z |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `Scala3TreePickler.kt` | `Scala3ObjectDef` | `pickleObject(obj)` | ✓ WIRED | Confirmed in source, line 160 |
| `Scala3TreePickler.kt` | `NameTableWriter.objectClass` | OBJECTCLASS name-table entry | ✓ WIRED | Confirmed, lines 173/221 |
| `KotlinToScala3Mapper.kt` | `KModule` | `fun map(module: KModule)` | ✓ WIRED | Confirmed, line 62 |
| `KotlinToScala3Mapper.kt` | `KVariance` | exhaustive `when` IN/OUT/INVARIANT → CONTRAVARIANT/COVARIANT/INVARIANT | ✓ WIRED | Confirmed, lines 335-337 |
| `KettleIrGenerationExtension.kt` | `KettleTastyPipeline` | `generate()` runs pipeline unconditionally | ✓ WIRED | Confirmed, line 31: `lastReport = KettleTastyPipeline(configuration).run(module)` runs after `onModuleExtracted` (now purely a test-observation seam, no longer the only consumer) |
| `KettleTastyPipeline.kt` | `KotlinToScala3Mapper` | `KotlinToScala3Mapper().map(module)` | ✓ WIRED | Confirmed, line 37 |
| `KettleTastyPipeline.kt` | `Scala3TastyEmitter` | `emitter.writeTo(unit, outDir, ...)` | ✓ WIRED | Confirmed, lines 39-46 |
| `KettleTastyPipeline.kt` | `JVMConfigurationKeys.OUTPUT_DIRECTORY` | fallback after explicit `outputDir` option | ✓ WIRED | Confirmed, line 57 |
| `KettleGradlePlugin.kt` | `KotlinCompilerPluginSupportPlugin` | `class KettleGradlePlugin : KotlinCompilerPluginSupportPlugin` | ✓ WIRED | Confirmed, line 31 |
| `KettleGradlePlugin.kt` | `dev.kettle:kettle-compiler-plugin` | `getPluginArtifact()` → `SubpluginArtifact(...)` | ✓ WIRED | Confirmed, line 45 |
| `KettleGradlePlugin.kt` | Kotlin compile task `destinationDirectory` | `(task as KotlinCompileTool).destinationDirectory` | ✓ WIRED | Confirmed, line 58 (03-10 corrected the original 03-09 design to use the fallback-only path, documented in-line as a deliberate deviation) |
| `KettleGradlePlugin.kt` | `TastyAttributionMain` | JavaExec task on a detached configuration | ✓ WIRED | Confirmed, `TASTY_ATTRIBUTION_MAIN_CLASS` constant present |
| `build.gradle.kts` | `build/kettle-test-repo` | `publishing.repositories.maven("kettleTestRepo")` | ✓ WIRED | Confirmed, lines 25/61-62 |
| `KettleGradlePluginFunctionalTest.kt` | `GradleRunner` | real `./gradlew`-equivalent `GradleRunner.create().withArguments("build")` | ✓ WIRED | Confirmed, line 133; test passes against a genuinely resolved `id("dev.kettle")` from `kettleTestRepo` (03-10 replaced `withPluginClasspath()` injection, which failed with `NoClassDefFoundError`, with the fully-published route — documented deviation, not a shortcut around the goal) |
| `KettleGradlePluginFunctionalTest.kt` | `com/example/Widget.tasty` | same-directory assertion | ✓ WIRED | Confirmed, line 44; passing |
| `KettleGradlePluginFunctionalTest.kt` | `:kettleAttachTastyMain` | `BuildResult.task(...)` outcome assertion | ✓ WIRED | Confirmed, line 37/103; passing |

Every key link the prior verification found broken — mapper↔pickler, pipeline↔emission, Gradle plugin↔compiler plugin — is now present, wired, and covered by a passing test that exercises the real path (kctfork-driven kotlinc for the compiler-plugin layer, a genuine `GradleRunner` build for the Gradle layer), not a hand-built fixture standing in for it.

### Requirements Coverage

| Requirement | Source Plan(s) | Description | Status | Evidence |
|---|---|---|---|---|
| TYPE-01 | 03-04, 03-07, 03-09, 03-10 | Plugin hooks `IrGenerationExtension` and emits `.tasty` alongside `.class` in a Gradle build | ✓ SATISFIED | `KettleGradlePluginFunctionalTest` (5/5 green) is a real `GradleRunner` build with `id("dev.kettle")` applied, producing `.tasty` beside `.class`, attributed, idempotent, and present in the assembled jar |
| TYPE-02 | 03-01..04, 03-06, 03-07, 03-08 | Generated TASTY represents classes/interfaces/inheritance | ✓ SATISFIED | `InheritanceAndVarianceAcceptanceTest` (9/9 green) proves this from real Kotlin source through real scalac |
| TYPE-03 | 03-01..04, 03-06, 03-07, 03-08 | Generated TASTY represents generics with correct variance | ✓ SATISFIED | Same test file's covariant/contravariant/invariant matrix; `KotlinToScala3Mapper` variance mapping confirmed in source |
| TYPE-04 | 03-02, 03-04, 03-05, 03-06, 03-07, 03-08 | Generated TASTY represents top-level functions/properties without wrapper | ✓ SATISFIED | `TopLevelAndObjectAcceptanceTest` (5/5 green) proves no-wrapper-class callability plus a rejection test proving the TASTY is genuinely read |
| TYPE-05 | 03-02, 03-04, 03-05, 03-06, 03-07, 03-08 | Generated TASTY represents objects/companions as Scala objects with companion linkage | ✓ SATISFIED | Same test file proves object + companion linkage from real Kotlin source; `Scala3TreePickler.pickleObject` and `ObjectShapeAcceptanceTest` independently confirm the pickling shape |

REQUIREMENTS.md marks all five `[x]`/Complete (lines 25-29) and the traceability table (lines 104-108) maps all five to "Phase 3 / Complete." This verification confirms that marking is earned: every requirement has at least one real-Kotlin-source, real-scalac (or real-Gradle) acceptance test passing, not just a unit test over a hand-built fixture. No orphaned requirements — every TYPE-01..05 ID declared in a plan's `requirements` frontmatter across 03-01 through 03-10 traces back to REQUIREMENTS.md, and REQUIREMENTS.md maps no additional Phase 3 IDs that were left unclaimed by any plan.

### Anti-Patterns Found

None. Scanned every file added or modified by the gap-closure plans (03-05 through 03-10: `Scala3TreePickler.kt`, `KettleClassFileWriter.kt`, `Scala3TastyEmitter.kt`, `TastyAttributionPass.kt`, `KotlinToScala3Mapper.kt`, `Scala3TypeMapping.kt`, `KettleTastyPipeline.kt`, `KettleIrGenerationExtension.kt`, `KettleGradlePlugin.kt`, `KettlePluginCoordinates.kt`) for `TODO`/`FIXME`/`XXX`/`HACK`/"not implemented"/"placeholder"/"coming soon" — zero hits. `KettleIrGenerationExtension.onModuleExtracted` remains a `(KModule) -> Unit = {}` default, but it is now genuinely a secondary test-observation seam — `generate()` unconditionally also calls `KettleTastyPipeline(configuration).run(module)` on the same line, so the no-op default no longer discards the module; this was the exact anti-pattern flagged as a 🛑 blocker in the prior verification and it is resolved.

`deferred-items.md` documents two pre-existing, out-of-scope items (a flaky multi-module parallel-test-execution race unrelated to any 03-05..10 code, and an untracked-directory/formatting-diff note) — neither affects Phase 3 goal achievement and both are correctly scoped as "not fixed because not caused by this phase's work."

### Human Verification Required

None. Every success criterion is proven by an automated test that exercises the real path: `KettleGradlePluginFunctionalTest` runs a genuine Gradle build via `GradleRunner`, and the acceptance tests compile real Kotlin source through the real compiler plugin and check the result with a real `scalac` under `-Werror` on both Scala 3 matrix legs (3.3.8 LTS / 3.8.4 latest). Nothing here depends on visual inspection, timing-sensitive behavior, or an external service that can't be exercised in CI.

### Gaps Summary

No gaps remain against the five ROADMAP success criteria or TYPE-01..05. The gap-closure wave (03-05 pickler object/companion/`$package` support, 03-06 the `KModule → Scala3SourceUnit` mapper, 03-07 wiring the pipeline into the compiler-plugin hook, 03-08 real-Kotlin-source acceptance tests for inheritance/variance/top-level/object, 03-09 a real Gradle plugin, 03-10 a genuine `GradleRunner` functional-test proof) closed every item the prior verification flagged, and this verification independently re-derived and re-ran the evidence rather than trusting the SUMMARYs.

One minor, non-blocking observation: `KettleTastyPipeline.kt` is 64 lines against its plan's own `min_lines: 80` heuristic. This is flagged for visibility but is not treated as a gap — the file is not a stub (it fully implements resolve-output-dir → map → emit → report, matches every `must_haves.key_links` pattern its plan specified, and every truth it's responsible for is independently proven by 11 passing `KettleTastyPipelineTest` cases and two downstream acceptance-test suites totaling 14 more passing tests). If a future phase touches this file, worth double-checking nothing was trimmed by mistake, but there is no evidence of that here — the surrounding code is dense and comment-light where it is dense.

---

_Verified: 2026-08-15T21:17:33Z_
_Verifier: Claude (gsd-verifier)_
