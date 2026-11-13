---
phase: 03-kotlin-ir-extraction-core-type-mapping
plan: 07
subsystem: compiler-plugin
tags: [kotlin-ir, tasty, compiler-plugin, kettle-tasty-emitter, gap-closure]

# Dependency graph
requires:
  - phase: 03-kotlin-ir-extraction-core-type-mapping
    provides: "IrModuleExtractor producing KModule (03-04); KotlinToScala3Mapper producing MappedModule (03-06); Scala3TreePickler + KettleClassFileWriter + CompanionClassWriter (03-01/03-03/03-05)"
provides:
  - "Scala3TastyEmitter: production Scala3SourceUnit -> on-disk .tasty + the class files kotlinc never produces"
  - "TastyAttributionPass + TastyAttributionMain: post-compile pass making every .tasty visible to scalac, plus an out-of-process entry point for 03-09's Gradle task"
  - "KettleTastyPipeline: KModule -> mapper -> emitter -> disk, wired unconditionally into KettleIrGenerationExtension.generate()"
  - "outputDir compiler-plugin option (KettleConfigurationKeys.OUTPUT_DIR), resolved before JVMConfigurationKeys.OUTPUT_DIRECTORY"
affects: [03-08, 03-09, 03-10]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Emission is split across the bytecode-generation boundary: Scala3TastyEmitter (in-plugin, before bytecode) authors names kotlinc will never produce; TastyAttributionPass (after compilation) patches or creates the sibling .class for names kotlinc DOES produce"
    - "The pipeline never throws — configuration/mapping problems become MessageCollector WARNING diagnostics prefixed 'Kettle:' and the affected unit is skipped, never the whole build"
    - "Test seams stay additive: KettlePluginRegistrar gained a second constructor parameter (configure: (CompilerConfiguration) -> Unit) alongside onModuleExtracted so kctfork tests can pin plugin configuration without bypassing registration"

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionPass.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionMain.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TastyEmitterTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyAttributionPassTest.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleConfigurationKeys.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleTastyPipeline.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KettleTastyPipelineTest.kt
  modified:
    - kettle-compiler-plugin/build.gradle.kts
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleCommandLineProcessor.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleIrGenerationExtension.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettlePluginRegistrar.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/PluginRegistrarTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt

key-decisions:
  - "Measured (03-05, reconfirmed here): module class files (Solo$/Pair$/Tops$package$) never carry the TASTY/Scala attributes on either matrix leg — only the root class file does. Scala3TastyEmitter mirrors this exactly."
  - "javap-verified all four previously-unconfirmed Kotlin compiler APIs match 03-RESEARCH.md's expectation exactly: CompilerConfigurationKey.create<T>(String), CLIConfigurationKeys/CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY, MessageCollector.report(severity, message, location?), CliOption(name, valueDesc, desc, required, allowMultiple) — one substitution required, see below"
  - "MESSAGE_COLLECTOR_KEY must be read from CommonConfigurationKeys, not CLIConfigurationKeys — CLIConfigurationKeys.MESSAGE_COLLECTOR_KEY is deprecated in kotlin-compiler 2.4.0 and the project's -Werror-equivalent strictness turns the deprecation into a compile error"
  - "KotlinToScala3Mapper now reports a diagnostic and skips declarations in Kotlin's default (unnamed) package rather than mapping them: Phase 3 has no measured TASTY shape for the empty package, and NameTableWriter.qualified rejects a blank dotted name outright. Without this guard, real compilation of trivial default-package Kotlin (e.g. 03-04's own 'class Foo' fixtures) crashed IrGenerationExtension.generate itself and failed the whole Kotlin build once the pipeline started running unconditionally"
  - "KettleCommandLineProcessor.pluginOptions is no longer empty (it now declares exactly one outputDir option), so 03-04's PluginRegistrarTest 'command line processor takes no options' test — which asserted the old empty-list behaviour — was updated to assert the new single-option shape; nothing else in that file changed"
  - "CompilerConfiguration() is annotated @RequiresOptIn (CompilerConfiguration.Internals) in kotlin-compiler 2.4.0; KettleTastyPipelineTest opts in at the file level to construct bare configurations for its non-kotlinc-driven unit tests (option resolution, no-output-dir warning path)"

requirements-completed: []

# Metrics
duration: 15min
completed: 2026-08-15
---

# Phase 3 Plan 07: Wire the Compiler Plugin Pipeline Summary

**Production `Scala3TastyEmitter` + `TastyAttributionPass` plus `KettleTastyPipeline` wired unconditionally into
`KettleIrGenerationExtension`, so a real Kotlin compilation with the Kettle plugin attached now writes `.tasty` beside
`.class` for every Phase 3 shape instead of silently discarding the extracted module.**

## Performance

- **Duration:** 15 min
- **Tasks:** 2 completed
- **Files modified:** 15 (8 created, 7 modified) across `kettle-tasty-emitter`, `kettle-compiler-plugin`,
  `kettle-mapper`

## Accomplishments

- `Scala3TastyEmitter.writeTo` turns a `Scala3SourceUnit` into on-disk `.tasty` plus the class files kotlinc never
  produces (module classes, the `$package` facade root), proven byte-identical to the manual pickle/assemble sequence
  for both a class and an object unit
- `TastyAttributionPass.run` idempotently patches or creates the sibling `.class` for every `.tasty` under a directory
  tree, recursing into package subdirectories, ignoring non-`.tasty` files, and leaving already-attributed files
  byte-for-byte unchanged on a second pass; proven to compose with `Scala3TastyEmitter`'s output against a real scalac
  under `-Werror`
- `TastyAttributionMain` gives 03-09's Gradle plugin an out-of-process entry point so `tasty-core`/`scala3-library`
  never touch Gradle's own buildscript classpath
- `KettleTastyPipeline` closes both "NOT WIRED" links 03-VERIFICATION.md identified:
  `KModule -> KotlinToScala3Mapper -> Scala3TastyEmitter -> disk`, resolving its output directory from the new
  `outputDir` plugin option first and `JVMConfigurationKeys.OUTPUT_DIRECTORY` second, reporting every mapper diagnostic
  and any missing-output-directory condition as a `Kettle:`-prefixed compiler `WARNING`, and never throwing
- `KettleIrGenerationExtension.generate` now runs the pipeline unconditionally after extraction; `onModuleExtracted`
  survives as a pure observation seam
- A real kotlinc compilation (driven through kctfork) now produces `.tasty` next to `.class` for all five Phase 3
  shapes: a plain class, an interface/class hierarchy, a variance-annotated generic, a standalone object (with its
  Kettle-authored `Solo$.class`), a companion pair (exactly one `.tasty`, never `Pair$.tasty`), and a file of top-level
  declarations (the `Tops$package` facade attributed and authored by Kettle, while kotlinc's own `TopsKt.class` is left
  untouched)
- `./gradlew :kettle-compiler-plugin:dependencies --configuration runtimeClasspath | grep -c kotlin-compiler` returns
  0 — INFRA-04 holds even after adding `kettle-mapper`/`kettle-tasty-emitter` as `implementation` dependencies

## Task Commits

1. **Task 1: Production emission and the post-compile attribution pass** - `dc830c0` (feat)
2. **Task 2: Wire the compiler plugin so a real Kotlin compilation writes .tasty** - `b66b079` (feat)

**Plan metadata:** (this commit, following SUMMARY/STATE/ROADMAP updates)

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt` - `emit`/`writeTo`, the production
  sibling of 03-05's `EmittedDependency` test helper
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionPass.kt` - `uuidOf` (TASTY header
  parse) + `run` (directory-wide patch/create/skip)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionMain.kt` - out-of-process entry
  point for 03-09
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TastyEmitterTest.kt` - 7 tests: magic header,
  byte-identity vs. manual sequence (class + object), file-set assertions for all three `createRootClassFile` states,
  directory creation
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyAttributionPassTest.kt` - 7 tests: header round trip,
  patch, create, idempotent no-op, recursion/filtering, nonexistent-directory, real-scalac composition
- `kettle-compiler-plugin/build.gradle.kts` - added `implementation(project(":kettle-mapper"))` and
  `implementation(project(":kettle-tasty-emitter"))`; `compileOnly(libs.kotlin.compiler)` untouched
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleConfigurationKeys.kt` (new) -
  `OUTPUT_DIR: CompilerConfigurationKey<String>`
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleCommandLineProcessor.kt` - the real `outputDir`
  `CliOption`, `processOption` storing it, `OUTPUT_DIR_OPTION` public constant
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleTastyPipeline.kt` (new) - `run(module): Report`,
  `resolveOutputDir()`, warning-only diagnostics
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleIrGenerationExtension.kt` - runs `KettleTastyPipeline`
  unconditionally; adds `lastReport`
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettlePluginRegistrar.kt` - additive
  `configure: (CompilerConfiguration) -> Unit` constructor parameter
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt` - `outputDir` parameter on
  `compile`, `outputDirectoryPath` on the result
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/PluginRegistrarTest.kt` - one test updated (see Deviations)
  for the new non-empty `pluginOptions`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KettleTastyPipelineTest.kt` (new) - 11 tests:
  option/processOption/resolution unit tests plus 7 real-kotlinc shape tests plus the diagnostics-visible test
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - default-package guard (see Deviations)

## Decisions Made

See `key-decisions` in frontmatter. All four javap probes the plan required matched 03-RESEARCH.md's prediction exactly,
except that `MESSAGE_COLLECTOR_KEY` had to be read via `CommonConfigurationKeys` rather than `CLIConfigurationKeys` (see
Deviations).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `CLIConfigurationKeys.MESSAGE_COLLECTOR_KEY` is deprecated in kotlin-compiler 2.4.0**

- **Found during:** Task 2, first compile of `KettleTastyPipeline.kt`
- **Issue:** The plan's draft imports `org.jetbrains.kotlin.cli.common.CLIConfigurationKeys` and reads
  `MESSAGE_COLLECTOR_KEY` from it. That property is deprecated in this compiler version, and the deprecation is elevated
  to a compile error under this project's strictness.
- **Fix:** Read `MESSAGE_COLLECTOR_KEY` from `org.jetbrains.kotlin.config.CommonConfigurationKeys` instead
  (javap-confirmed to carry the same key). Same substitution applied in `KettleTastyPipelineTest.kt`.
- **Files modified:** `KettleTastyPipeline.kt`, `KettleTastyPipelineTest.kt`
- **Commit:** `b66b079`

**2. [Rule 1 - Bug] Default (unnamed) Kotlin package crashed the pickler and took down the whole Kotlin build**

- **Found during:** Task 2, running the full `:kettle-compiler-plugin:test` suite after wiring the pipeline
- **Issue:** 03-04's pre-existing `PluginRegistrarTest`/fixtures compile trivial sources with no `package` declaration
  (e.g. `"Foo.kt" to "class Foo"`). Once `KettleTastyPipeline` runs unconditionally, `KotlinToScala3Mapper` happily
  produced a `Scala3ClassDef` with `packageName = ""`, which `Scala3TreePickler` then tried to pickle as a
  `TERMREFpkg` — but `NameTableWriter.qualified` rejects a blank dotted name with `IllegalArgumentException`. That
  exception propagated out of `IrGenerationExtension.generate` uncaught, failing the entire kotlinc invocation — exactly
  the "plugin breaks the user's build" failure mode Task 2's own acceptance criteria forbid, and worse than the "skip
  and warn" behavior the plan designed for missing output directories.
- **Fix:** `KotlinToScala3Mapper.mapFile` now checks `file.packageName.isBlank()` first and, if so, reports a diagnostic
  ("declarations in the default (unnamed) package have no measured TASTY representation in Phase 3") and returns without
  mapping anything from that file — the same diagnostic-and-skip shape already used for every other unrepresentable
  construct in this mapper. Kept in `kettle-mapper` rather than adding exception handling inside `KettleTastyPipeline`/
  `Scala3TreePickler`, since Phase 3 genuinely has no measured TASTY shape for the empty package (all 03-01 fixtures use
  named packages) and the mapper is where every other "cannot represent this" decision already lives.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- **Commit:** `b66b079`

**3. [Rule 1 - Bug] `written += path` on `MutableList<Path>` failed to compile**

- **Found during:** Task 1, first compile of `Scala3TastyEmitter.kt`/`TastyAttributionPass.kt`
- **Issue:** The known `java.nio.file.Path implements Iterable<Path>` footgun (already recorded in STATE.md from Phase
  1): `mutableListOf<Path>() += somePath` resolves ambiguously toward `Iterable<T>.plus(elements: Iterable<T>)` rather
  than `MutableCollection.plusAssign`, producing a `'val' cannot be reassigned` compile error rather than a silent wrong
  result this time.
- **Fix:** Replaced every `written += path` / `created += x` / `patched += x` / `untouched += x` with explicit
  `.add(...)` calls.
- **Files modified:** `Scala3TastyEmitter.kt`, `TastyAttributionPass.kt`
- **Commit:** `dc830c0`

**4. [Rule 3 - Blocking] `CompilerConfiguration()` requires opt-in for direct construction**

- **Found during:** Task 2, first compile of `KettleTastyPipelineTest.kt`
- **Issue:** `CompilerConfiguration()`'s primary constructor is annotated with the `@RequiresOptIn`-style
  `CompilerConfiguration.Internals` marker in kotlin-compiler 2.4.0. Production code never constructs one directly (it's
  always handed one), but the pipeline's own configuration-resolution unit tests need to build bare
  `CompilerConfiguration` instances by hand.
- **Fix:** Added `@file:OptIn(CompilerConfiguration.Internals::class)` to `KettleTastyPipelineTest.kt`.
- **Files modified:** `KettleTastyPipelineTest.kt`
- **Commit:** `b66b079`

**5. [Rule 3 - Blocking] Acceptance-criteria grep for `MinimalClassDef`/`ClassPickler` conflicted with the plan's own
draft KDoc**

- **Found during:** Task 1, verifying acceptance criteria after tests passed
- **Issue:** The plan's own draft `Scala3TastyEmitter.kt` KDoc explains why Phase 2's `TastyEmitter` isn't reused by
  naming `MinimalClassDef` in prose, but the plan's acceptance criteria requires
  `grep -c 'MinimalClassDef\|ClassPickler' ... returns 0`.
- **Fix:** Reworded the KDoc to describe the same limitation without using either literal string ("its class-shaped
  input model has no field for...").
- **Files modified:** `Scala3TastyEmitter.kt`
- **Commit:** `dc830c0`

### Design choice not literally in the plan draft

The plan's draft `compileAndList` test helper only sets `outputDir` (not `workingDir`) when calling
`KettleCompilation.compile`. kctfork derives its own `.class` output directory (`classesDir`) from `workingDir`
(`workingDir.resolve("classes")`), independently of any Kettle plugin option — so setting only `outputDir` would have
written `.tasty` into one directory while kotlinc wrote `.class` into a completely different, kctfork-default temp
directory, making the "the .tasty must sit beside it" assertions fail. `KettleTastyPipelineTest`'s helper sets
`workingDir = tmp.toFile()` in addition to `outputDir = tmp.resolve("classes").toFile()`, so
`KettleConfigurationKeys.OUTPUT_DIR` and kctfork's own `classesDir` resolve to the identical path and both `.tasty` and
`.class` genuinely land side by side — proving the real invariant rather than an artifact of two coincidentally-separate
directories.

## Issues Encountered

None beyond the five deviations above, all resolved within this plan's scope with no architectural changes.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

Both "NOT WIRED" key links from 03-VERIFICATION.md are now wired and proven against a real kotlinc for all five Phase 3
shapes. `03-08` (real-scalac acceptance closing TYPE-02..05) and `03-09` (Gradle plugin, closing TYPE-01 together with
`03-10`) can now drive this pipeline directly — `Scala3TastyEmitter`, `TastyAttributionPass`/`TastyAttributionMain`, and
the `outputDir` plugin option are all production code, not test fixtures. Per this plan's own objective, all five of
TYPE-01..TYPE-05 remain `[ ]` Pending in REQUIREMENTS.md (verified after this plan: still five `[ ]` rows). No blockers
for `03-08`/`03-09`.

---
*Phase: 03-kotlin-ir-extraction-core-type-mapping*
*Completed: 2026-08-15*

## Self-Check: PASSED

All 8 created source files and this SUMMARY.md verified present on disk; both task commits (`dc830c0`, `b66b079`)
verified present in git history.
