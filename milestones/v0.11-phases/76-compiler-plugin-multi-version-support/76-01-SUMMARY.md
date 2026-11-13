---
phase: 76-compiler-plugin-multi-version-support
plan: 01
subsystem: compiler-plugin
tags: [kotlin, compiler-plugin, kotlin-2.4.20, kctfork, ir, message-collector]

# Dependency graph
requires:
  - phase: 75-version-matrix-core-consumer-path-skew-extension
    provides: "Kotlin 2.4.0 -> 2.4.20 + kctfork 0.13.0 -> 0.14.0 bump (75-01), plus the deferred-items.md
      item 1 blocker report identifying the two bump regressions this plan fixes"
provides:
  - "kettle-compiler-plugin src/main compiling clean against Kotlin 2.4.20 (no OPT_IN_USAGE_ERROR, no
    K1Deprecation error)"
  - "Full default-leg (Kotlin 2.4.20, kctfork 0.14.0) kettle-compiler-plugin test suite green: 601 tests,
    0 failures, matching Phase 74's 2.4.0 baseline exactly"
  - "Proof that the five Phase-74-excluded test files (ContextParameterIrProbeTest,
    ExtensionReceiverIrProbeTest, KettleTastyPipelineTest, VarargIrProbeTest, ValueClassIrProbeTest) exist
    in this repo and pass on the default leg"
affects: [76-02, 76-03, 76-04, 76-05, 76-06, kctfork multi-version differential testing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "CompilerConfiguration.messageCollector (gated by @OptIn(MessageCollectorAccess::class)) replaces
      direct CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY access, matching the Kotlin compiler's own
      internal reportInfo/reportOutput pattern"
    - "IrAnnotationContainer.hasAnnotation(ClassId) via JvmStandardClassIds.Annotations.JvmStatic replaces
      the K1Deprecation-gated FqName-based hasAnnotation(JVM_STATIC_ANNOTATION_FQ_NAME) overload"

key-files:
  created:
    - .planning/phases/76-compiler-plugin-multi-version-support/evidence/76-01-default-leg.txt
  modified:
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleTastyPipeline.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KettleTastyPipelineTest.kt

key-decisions:
  - "Used the exact API shapes verified against decompiled kotlin-compiler-2.4.20 sources (per
    76-RESEARCH.md and the kettle-compiler-plugin-kotlin-api-migration skill), not guessed signatures"
  - "Single same-family test-source fix (KettleTastyPipelineTest's own direct MESSAGE_COLLECTOR_KEY usage)
    needed the identical MessageCollectorAccess opt-in as the src/main fix -- no other test files required
    changes"
  - "Committed Task 1's src/main + test fixes together with Task 2's evidence census in one commit, per
    the plan's own explicit Task 2 action step 6 commit instruction, rather than two separate per-task
    commits"

patterns-established:
  - "RED-first evidence capture for compiler-API-bump fixes: capture the exact `e:` compiler diagnostic
    lines before touching source, append GREEN build output and a machine-readable PASS/FAIL census after"

requirements-completed: []

# Metrics
duration: 20min
completed: 2026-10-09
---

# Phase 76 Plan 01: Default-Leg Kotlin 2.4.20 Compiler-Plugin Fix Summary

**Fixed the two Kotlin 2.4.0->2.4.20 compiler-plugin API breaks (gated message-collector access,
K1-deprecated JvmStatic annotation lookup) and proved the full 601-test default-leg suite green,
closing Phase 75's deferred-items.md item 1 blocker.**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-10-09T01:10:27+02:00 (approx, prior commit timestamp)
- **Completed:** 2026-10-09T01:29:59+02:00
- **Tasks:** 2
- **Files modified:** 3 source files + 1 evidence file created

## Accomplishments
- `KettleTastyPipeline.warn()` now goes through `CompilerConfiguration.messageCollector` under
  `@OptIn(MessageCollectorAccess::class)`, replacing the Kotlin-2.4.20-gated `MESSAGE_COLLECTOR_KEY`
  direct-access path (`OPT_IN_USAGE_ERROR` on 2.4.20, silent before)
- `IrModuleExtractor.isJvmStatic()` now calls `hasAnnotation(JvmStandardClassIds.Annotations.JvmStatic)`
  (a `ClassId` overload), replacing the now-K1Deprecation-gated `FqName`-based
  `JVM_STATIC_ANNOTATION_FQ_NAME` path
- `KettleTastyPipelineTest`'s own direct test-only `MESSAGE_COLLECTOR_KEY` usage got the matching opt-in,
  the only test-source fix the bump forced
- Full `./gradlew :kettle-compiler-plugin:test` run: 601 tests, 0 failures, 0 errors -- an exact match to
  Phase 74's measured 2.4.0 baseline, now reproduced on 2.4.20
- Confirmed the five test files Phase 74 only deleted in its own scratch worktrees
  (`ContextParameterIrProbeTest` 6 tests, `ExtensionReceiverIrProbeTest` 7, `KettleTastyPipelineTest` 11,
  `VarargIrProbeTest` 6, `ValueClassIrProbeTest` 14) are present in this repository and all pass

## Task Commits

Both tasks' file changes were committed together in one commit, per this plan's own explicit Task 2
action step 6 instruction (the evidence file's census section is only complete once Task 2's full-suite
run finishes, so a Task-1-only commit would have shipped an incomplete evidence artifact):

1. **Task 1 (src/main + test fix) + Task 2 (full-suite census)** - `4b2ce2c7` (fix)

**Plan metadata:** (this SUMMARY.md commit, to follow)

## Files Created/Modified
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleTastyPipeline.kt` - `warn()` rewritten
  to use `CompilerConfiguration.messageCollector` under `@OptIn(MessageCollectorAccess::class)`
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - `isJvmStatic()`
  rewritten to use `JvmStandardClassIds.Annotations.JvmStatic` via the `ClassId` `hasAnnotation` overload
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KettleTastyPipelineTest.kt` - file-level
  `@file:OptIn` gained `MessageCollectorAccess::class` alongside the existing
  `CompilerConfiguration.Internals::class`
- `.planning/phases/76-compiler-plugin-multi-version-support/evidence/76-01-default-leg.txt` - RED/GREEN
  compile transcript, full-suite census, and the `KPLUG76-01-*` machine-readable block

## Decisions Made
- Followed the exact verified API shapes from `76-RESEARCH.md` and the
  `kettle-compiler-plugin-kotlin-api-migration` skill (decompiled-jar-verified, not guessed)
- Kept the single-commit structure the plan itself specified for Task 1+2's combined file set, rather than
  force-splitting into two atomic commits, since the plan's own acceptance criteria for Task 2
  (`git show --stat HEAD` lists only the fix+evidence files) assumes this shape

## Deviations from Plan

None - plan executed exactly as written. Both src/main fixes matched the plan's prescribed exact code
shapes; the one same-family test-source break (KettleTastyPipelineTest line 93) was exactly the one the
plan anticipated and prescribed the fix for; the full suite was green on the first run with no additional
fixes needed.

## Issues Encountered
None - RED was confirmed first (two `e:` compiler errors at the exact predicted locations), both fixes
applied cleanly, and the 601-test suite passed on the first full run with zero failures.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- The default (Kotlin 2.4.20) leg of `kettle-compiler-plugin` is now a clean, measurable baseline (601
  tests, 0 failures) for the rest of Phase 76's multi-version work (kctfork pinning, per-major source
  variants, K1-behavioural handling across the 1.9.x/2.0.x/2.4.x lines)
- No blockers. Per this plan's own explicit bookkeeping instruction, REQUIREMENTS.md/ROADMAP.md/STATE.md
  were deliberately left untouched -- 76-06 (the closing plan) owns that tick for KPLUG-02/KPLUG-03.

---
*Phase: 76-compiler-plugin-multi-version-support*
*Completed: 2026-10-09*

## Self-Check: PASSED

All claimed files exist on disk (KettleTastyPipeline.kt, IrModuleExtractor.kt, evidence/76-01-default-leg.txt,
this SUMMARY.md) and commit `4b2ce2c7` is present in git history.
