---
phase: 76-compiler-plugin-multi-version-support
plan: 02
subsystem: compiler-plugin
tags: [kotlin, compiler-plugin, multi-version, ir, source-sets, kctfork, compat-seam]

# Dependency graph
requires:
  - phase: 76-compiler-plugin-multi-version-support
    provides: "76-01's Kotlin 2.4.20-fixed default-leg kettle-compiler-plugin src/main
      (CompilerConfiguration.messageCollector / JvmStandardClassIds.Annotations.JvmStatic), the exact
      current-line API shapes this plan's compatKt24 seam had to preserve byte-for-byte"
provides:
  - "A version-neutral kettle-compiler-plugin src/main/kotlin: zero references to any
    Kotlin-line-specific compiler symbol (IrParameterKind, MESSAGE_COLLECTOR_KEY, JvmStandardClassIds,
    JVM_STATIC_ANNOTATION_FQ_NAME, UnsafeDuringIrConstructionAPI, override val pluginId)"
  - "A one-file-per-symbol-family-per-line compat seam: compatKt24 (current line), compatPre22 (shared
    1.9.x/2.0.x pre-parameters-unification shape), compatKt20/compatKt19 (the one measured
    message-collector-key difference between those two lines)"
  - "Two new main-shaped source sets, mainKt19 and mainKt20, each compiling the IDENTICAL shared
    src/main/kotlin plus its own line's compat files against its own kotlin-compiler coordinate
    (kettleKotlinLine19Version=1.9.25, kettleKotlinLine20Version=2.0.21), resolution-forced scoped only to
    each source set's own configurations"
  - "Proof the default-leg full suite (601 tests) is unchanged after the seam refactor, and that all three
    main compile tasks (compileKotlin, compileMainKt19Kotlin, compileMainKt20Kotlin) are green with zero
    Kotlin/Scala version literal in kettle-compiler-plugin/build.gradle.kts"
affects: [76-03, 76-04, 76-05, 76-06, kctfork multi-version differential testing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Compat seam behind the production class, not a copy of it: IrModuleExtractor.kt (and
      KettlePluginRegistrar.kt/KettleTastyPipeline.kt) call a small set of kettle*-prefixed seam functions
      (kettleRegularParameters/kettleContextParameters/kettleExtensionReceiver/kettleDispatchReceiver/
      kettleIsNullable/kettleHasJvmStatic/kettleMessageCollector/KettleCompilerPluginRegistrarBase) whose
      bodies differ per Kotlin-major source set, instead of maintaining three copies of a 700+-line
      extractor"
    - "Gradle source-set-per-compiler-line: mainKt19/mainKt20 are ordinary JVM source sets compiling the
      SAME src/main/kotlin dir (via kotlin.sourceSets.named(name).kotlin.setSrcDirs(...)) against a
      per-source-set compileOnly kotlin-compiler coordinate, with a resolutionStrategy.eachDependency rule
      scoped by configuration-name prefix so the force never leaks onto the default
      compile/testCompile/testRuntime classpaths -- the same scoping shape as Phase 74's own
      kspike-force.init.gradle, now inline in the module's own build script instead of a throwaway init
      script"

key-files:
  created:
    - kettle-compiler-plugin/src/compatKt24/kotlin/dev/kettle/plugin/RegistrarCompat.kt
    - kettle-compiler-plugin/src/compatKt24/kotlin/dev/kettle/plugin/MessageCollectorCompat.kt
    - kettle-compiler-plugin/src/compatKt24/kotlin/dev/kettle/plugin/ir/IrCompat.kt
    - kettle-compiler-plugin/src/compatPre22/kotlin/dev/kettle/plugin/RegistrarCompat.kt
    - kettle-compiler-plugin/src/compatPre22/kotlin/dev/kettle/plugin/ir/IrCompat.kt
    - kettle-compiler-plugin/src/compatKt20/kotlin/dev/kettle/plugin/MessageCollectorCompat.kt
    - kettle-compiler-plugin/src/compatKt19/kotlin/dev/kettle/plugin/MessageCollectorCompat.kt
    - .planning/phases/76-compiler-plugin-multi-version-support/evidence/76-02-main-variants.txt
  modified:
    - kettle-compiler-plugin/build.gradle.kts
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettlePluginRegistrar.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleTastyPipeline.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt

key-decisions:
  - "Corrected a research discrepancy per the plan's own explicit instruction: 76-RESEARCH.md's table says
    UnsafeDuringIrConstructionAPI is absent on Kotlin 2.0.21, but Phase 74's own measured 74-01 patches
    (both the 1.9.25 and 2.0.21 compat patches) show the opt-in is kept on 2.0.21 and removed only on
    1.9.25. Followed the measured patches: mainKt20 gets the per-compilation opt-in, mainKt19 does not."
  - "Committed Task 1 (seam refactor) and Task 2 (new source sets) as two separate commits sharing one
    file, kettle-compiler-plugin/build.gradle.kts -- stashed Task 2's additions to a temp file, committed
    the file in its Task-1-only shape (already compiled/tested in that exact state), then restored Task
    2's additions for the second commit, so each commit's `git show --stat` matches its own task's file
    list exactly, per the plan's own explicit two-commit instruction."
  - "Found one unrelated pre-existing match for the 'override val pluginId' seam grep:
    KettleCommandLineProcessor.kt's own `CommandLineProcessor.pluginId` override, a different base
    interface never touched by 74-01's measured patches (it stayed a plain abstract override on both older
    lines). Documented as an explicit out-of-scope exception in the evidence file rather than silently
    reworking an unrelated class, mirroring the plan's own instruction for an unrelated `.parameters` match."
  - "requirements-completed left empty: this plan delivers only KPLUG-02's source-variant half (per its
    own objective/success_criteria); the kctfork-pinning and K1-behavioural-handling halves are carried by
    later Phase 76 plans, and only the closing plan (76-06) ticks REQUIREMENTS.md, per this project's own
    kettle-gsd-plan-bookkeeping convention."

patterns-established:
  - "RED-first Gradle source-set wiring: stand up the new source set's Gradle skeleton with zero compat
    files present, confirm the resulting compile failure names only the NEW seam's unresolved symbols (not
    any raw version-specific compiler API), then add the compat files and confirm GREEN -- proves the
    source set genuinely compiles the shared src/main unmodified, rather than silently reintroducing a
    version-specific shortcut."

requirements-completed: []

# Metrics
duration: 25min
completed: 2026-10-09
---

# Phase 76 Plan 02: Compat-Seam Source Variants Summary

**Moved every Kotlin-2.4.20-specific compiler-plugin symbol behind a one-file-per-symbol-family compat
seam and proved the same shared `src/main/kotlin` now compiles clean against three live compiler
lines (1.9.25/2.0.21/2.4.20 kotlin-compiler jars), with the 601-test default-leg suite unchanged.**

## Performance

- **Duration:** ~25 min
- **Started:** 2026-10-09T01:45:00+02:00 (approx)
- **Completed:** 2026-10-09T02:10:00+02:00 (approx)
- **Tasks:** 2
- **Files modified:** 4 src/main files + 1 build.gradle.kts; 7 new compat files + 1 evidence file created

## Accomplishments
- `kettle-compiler-plugin/src/main/kotlin` is now provably version-neutral: the only remaining match for
  the full seam grep is an unrelated, out-of-scope `CommandLineProcessor.pluginId` override, documented in
  the evidence file
- A one-file-per-symbol-family compat seam exists for all four line groupings the research called for:
  `compatKt24` (current line, folded into the default `main` source set), `compatPre22` (the shared
  1.9.x/2.0.x pre-parameters-unification shape -- `RegistrarCompat.kt` + `ir/IrCompat.kt`), `compatKt20`
  and `compatKt19` (the one measured message-collector-key difference between those two lines)
- Two new Gradle source sets, `mainKt19` and `mainKt20`, each compile the IDENTICAL shared
  `src/main/kotlin` plus their own compat files against `kotlin-compiler:1.9.25`/`kotlin-compiler:2.0.21`
  respectively, resolved via a configuration-name-scoped `resolutionStrategy.eachDependency` rule that
  never touches the default `compileClasspath`/`testCompileClasspath`/`testRuntimeClasspath`
- RED-first proof: `compileMainKt19Kotlin` failed on unresolved `KettleCompilerPluginRegistrarBase`/
  `kettle*`-family seam references (not any raw version-specific API) before the compat files existed;
  GREEN after adding them, with zero symbols discovered beyond 74-01's measured families
- Default-leg regression proof: the full `./gradlew :kettle-compiler-plugin:test` run after Task 1's seam
  refactor reproduced 76-01's exact baseline -- 601 tests, 0 failures, 0 errors -- and `compileKotlin`
  stayed green (UP-TO-DATE) through Task 2's build.gradle.kts additions
- Zero Kotlin/Scala version literal in `kettle-compiler-plugin/build.gradle.kts`; the exact
  `OFFENDERS=` anti-hardcode pipeline from `.github/workflows/ci.yml` runs clean locally
- Configuration cache stayed clean through both tasks' build.gradle.kts edits (reused, zero cache-problem
  diagnostics), per the kettle-gradle-configuration-cache-refactor skill

## Task Commits

1. **Task 1: Extract the compat seam on the default leg (behaviour-preserving refactor)** - `26c1d266`
   (refactor)
2. **Task 2: Add mainKt19/mainKt20 source sets (RED), then the pre-2.2 and per-line compat files
   (GREEN)** - `c98fcb01` (feat)

**Plan metadata:** (this SUMMARY.md commit, to follow)

## Files Created/Modified
- `kettle-compiler-plugin/src/compatKt24/kotlin/dev/kettle/plugin/RegistrarCompat.kt` - current-line
  `KettleCompilerPluginRegistrarBase` with `override val pluginId`
- `kettle-compiler-plugin/src/compatKt24/kotlin/dev/kettle/plugin/MessageCollectorCompat.kt` - current-line
  `CompilerConfiguration.kettleMessageCollector` via `messageCollector` under `@OptIn(MessageCollectorAccess::class)`
- `kettle-compiler-plugin/src/compatKt24/kotlin/dev/kettle/plugin/ir/IrCompat.kt` - current-line unified
  `IrFunction.parameters`-based `kettle*Parameters`/`kettleIsNullable`/`kettleHasJvmStatic`
- `kettle-compiler-plugin/src/compatPre22/kotlin/dev/kettle/plugin/RegistrarCompat.kt` - shared
  1.9.x/2.0.x `KettleCompilerPluginRegistrarBase` with a non-`override` `pluginId`
- `kettle-compiler-plugin/src/compatPre22/kotlin/dev/kettle/plugin/ir/IrCompat.kt` - shared 1.9.x/2.0.x
  pre-parameters-unification `valueParameters`/`contextReceiverParametersCount`/
  `extensionReceiverParameter`/`dispatchReceiverParameter`/`JVM_STATIC_ANNOTATION_FQ_NAME` shape
- `kettle-compiler-plugin/src/compatKt20/kotlin/dev/kettle/plugin/MessageCollectorCompat.kt` - 2.0.x
  `CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY` access
- `kettle-compiler-plugin/src/compatKt19/kotlin/dev/kettle/plugin/MessageCollectorCompat.kt` - 1.9.x
  `CLIConfigurationKeys.MESSAGE_COLLECTOR_KEY` access
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettlePluginRegistrar.kt` - extends
  `KettleCompilerPluginRegistrarBase()` instead of `CompilerPluginRegistrar()` directly; `pluginId`
  override removed
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleTastyPipeline.kt` - `warn()` now calls
  `configuration.kettleMessageCollector`, the `MessageCollectorAccess` opt-in moved into the seam
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - every
  `IrParameterKind`/`.parameters`/`hasAnnotation(JvmStandardClassIds...)`/
  `@OptIn(UnsafeDuringIrConstructionAPI::class)` call site routed through the `kettle*` seam functions
- `kettle-compiler-plugin/build.gradle.kts` - `compatKt24` added to the default `main` source set; the
  `UnsafeDuringIrConstructionAPI` opt-in moved to a per-compilation `compilerOptions.optIn` on `main`/
  `test`/`mainKt20` (absent from `mainKt19`); `mainKt19`/`mainKt20` source sets created, wired to
  `kettleKotlinLine19Version`/`kettleKotlinLine20Version` from `gradle.properties`, with a
  configuration-name-scoped `kotlin-compiler` resolution-force rule and a shared
  `kettlePluginMainDeps(configurationName)` helper for the four production-module dependencies
- `.planning/phases/76-compiler-plugin-multi-version-support/evidence/76-02-main-variants.txt` - full
  RED/GREEN transcripts, grep proofs, resolution proofs, anti-hardcode guard output, and the
  `KPLUG76-02-*` machine-readable block

## Decisions Made
- Followed Phase 74's own measured 74-01 patches over 76-RESEARCH.md's table for the
  `UnsafeDuringIrConstructionAPI` 2.0.21 presence/absence question, per the plan's own explicit
  instruction to trust the measured evidence
- Split the shared `build.gradle.kts` file's Task 1 and Task 2 changes into two separate commits by
  temporarily reverting Task 2's additions, committing the Task-1-only shape (the exact state already
  compiled and tested), then restoring Task 2's additions for its own commit
- Left `requirements-completed` empty in this SUMMARY's frontmatter and did not touch REQUIREMENTS.md/
  ROADMAP.md/STATE.md: this plan delivers only KPLUG-02's source-variant half, and per this project's own
  kettle-gsd-plan-bookkeeping convention, only the closing plan (76-06) ticks a multi-plan requirement

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Anti-hardcode guard tripped on literal version mentions in build.gradle.kts comments**
- **Found during:** Task 2, step 9 (anti-hardcode guard run)
- **Issue:** Two explanatory comments in the new mainKt19/mainKt20 wiring spelled out the literal versions
  (`1.9.25`, `2.0.21`) in prose, which the exact CI `OFFENDERS=` grep pipeline (scanning build.gradle.kts
  files as plain text, not just code) correctly flagged as hardcoded literals outside gradle.properties
- **Fix:** Reworded both comments to reference the `kettleKotlinLine19Version`/`kettleKotlinLine20Version`
  property names instead of the literal version strings
- **Files modified:** `kettle-compiler-plugin/build.gradle.kts`
- **Verification:** Re-ran the exact CI `OFFENDERS=` pipeline locally -- clean
- **Committed in:** `c98fcb01` (part of Task 2's commit)

**2. [Rule 1 - Bug] compatPre22/ir/IrCompat.kt's own explanatory comment doubled an acceptance-criteria grep count**
- **Found during:** Task 2, acceptance-criteria self-check (`grep -c "contextReceiverParametersCount" ... == 2`)
- **Issue:** The file's leading comment repeated the literal symbol name `contextReceiverParametersCount`
  once, in addition to its two real code usages (`drop`/`take`), making the grep count 3 instead of the
  plan's exact `== 2`
- **Fix:** Reworded the comment to describe the shape ("the leading N entries") without repeating the
  literal symbol name
- **Files modified:** `kettle-compiler-plugin/src/compatPre22/kotlin/dev/kettle/plugin/ir/IrCompat.kt`
- **Verification:** Re-ran the grep (now exactly 2) and re-ran `compileMainKt19Kotlin`/
  `compileMainKt20Kotlin` to confirm the comment-only edit changed nothing observable
- **Committed in:** `c98fcb01` (part of Task 2's commit)

No other deviations -- both tasks otherwise matched the plan's own prescribed file layout, seam contract,
and call-site mappings exactly, including the explicit 76-RESEARCH.md correction called out in the plan's
own objective.

## Issues Encountered
None blocking. The one real risk -- splitting one shared file's changes across two commits -- was handled
by a stash-and-restore sequence (see Decisions Made) rather than a messier interactive `git add -p`.

## User Setup Required
None - no external service configuration required. `gradle.properties`' `kettleKotlinLine19Version`/
`kettleKotlinLine20Version` keys were already set by an earlier phase (75-01).

## Next Phase Readiness
- `kettle-compiler-plugin`'s bytecode now has a genuine seam-backed compile path against all three Kotlin
  matrix lines; the remaining Phase 76 plans (kctfork pinning so a REAL 1.9.25/2.0.21 compiler loads and
  runs this plugin's compiled classes, plus any K1-behavioural handling the research called out) can build
  directly on `mainKt19`/`mainKt20`'s existing output without further source-shape changes
- No blockers. REQUIREMENTS.md/ROADMAP.md/STATE.md were deliberately left untouched per this plan's own
  explicit bookkeeping instruction -- 76-06 (the closing plan) owns that tick for KPLUG-02.

---
*Phase: 76-compiler-plugin-multi-version-support*
*Completed: 2026-10-09*

## Self-Check: PASSED

All claimed files exist on disk (the 7 new compatKt24/compatPre22/compatKt20/compatKt19 files, the
evidence file, this SUMMARY.md, and the 4 modified src/main + build.gradle.kts files), and both task
commits (`26c1d266`, `c98fcb01`) are present in git history.
