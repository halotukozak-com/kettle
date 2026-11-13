---
phase: 72-regression-fixtures-real-library-sweep
plan: 02
subsystem: kmp-facade-derivation
tags: [kotlin, scala3, tasty, kmp, kotlinx-coroutines, facade-derivation]

# Dependency graph
requires:
  - phase: 71-engine-fixes
    provides: the expect/actual engine fixes (KMP-04/KMP-05) this phase's real-library sweep validates against
provides:
  - KFileDecl.facadeBaseName sanitises dots to underscores, so a KMP `X.common.kt`/`X.jvm.kt` source file
    derives a legal `X_common$package`/`X_jvm$package` Scala facade instead of being silently skipped
  - a permanent producer-path acceptance test (DottedSourceFileFacadeAcceptanceTest) proving a dotted file's
    typealias/function/val are usable from a real Scala 3 -Werror consumer on a real JVM
  - before/after measurement evidence on the real kotlinx-coroutines-core-jvm:1.8.0 jar
affects: [72-04-real-library-sweep, 72-05, atomicfu-derivation, ktor-client-derivation, serialization-core-derivation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Measure-first safeguard before a one-line production fix: re-confirm the gap is present on HEAD via a real derivation report before touching code"
    - "RED-first producer-path acceptance test alongside a RED-first pure-function unit test for the same fix"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DottedSourceFileFacadeAcceptanceTest.kt
    - .planning/phases/72-regression-fixtures-real-library-sweep/evidence/72-02-dotted-source-file-facade.txt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt

key-decisions:
  - "Only '.' is sanitised to '_' in facadeBaseName — not kotlinc's full non-alphanumeric sanitiser — because dotted names previously crashed (moving them is pure gain) while other characters (e.g. '-') currently pass through unskipped and changing them could move existing goldens"
  - "KMP-06 left untouched in REQUIREMENTS.md by this plan — it spans the whole real-library sweep (72-04/72-05), not just this one fix; this plan only closes the dotted-facade gap those later plans depend on"

patterns-established:
  - "Dotted KMP source-file facade naming: X.common.kt / X.jvm.kt -> X_common / X_jvm facadeBaseName, matching kotlinc's own X_commonKt convention"

requirements-completed: []

# Metrics
duration: ~33min
completed: 2026-10-07
---

# Phase 72 Plan 02: Dotted Source-File Facade Names Summary

**One-line getter fix (`KFileDecl.facadeBaseName`: dots -> underscores) that stops Kettle from silently dropping KMP `X.common.kt`/`X.jvm.kt` facade units — proven on the real kotlinx-coroutines-core-jvm:1.8.0 jar, which goes from 4 `common$package` skip lines to 0.**

## Performance

- **Duration:** ~33 min
- **Started:** 2026-10-07T21:20:00Z (approx.)
- **Completed:** 2026-10-07T21:53:00Z
- **Tasks:** 2 completed
- **Files modified:** 4 (1 production, 1 unit test, 1 new acceptance test, 1 evidence file)

## Accomplishments
- Measured the gap on HEAD first, per the plan's own measure-first safeguard: the real `kotlinx-coroutines-core-jvm:1.8.0` derivation report showed 4 `common$package` skip lines (`CompletionHandler.common$package`, `internal.Synchronized.common$package`, each logged twice) before any code change — confirming the gap was genuinely present, not already fixed.
- Wrote RED-first tests at both levels: a pure-function unit test on `KFileDecl.facadeBaseName` (5 cases: 4 dotted, 1 unchanged) and a producer-path acceptance test (`DottedSourceFileFacadeAcceptanceTest`) compiling a real on-disk `Handlers.common.kt` file through the full kotlinc -> Kettle -> scalac -> JVM pipeline. Both failed against unmodified production code, the acceptance test failing with the exact same `IllegalArgumentException: internal name must be slash-separated` the real coroutines jar hits, just surfaced as a hard compile failure on the producer path rather than a caught-and-skipped one.
- Applied the one-line fix: `facadeBaseName` now calls `.replace('.', '_')` after stripping the extension, with a one-sentence KDoc addition. Zero test edits needed for GREEN.
- Re-derived the real coroutines jar after the fix: `common$package` skip count 0 (was 4), `backed` count 102 (was 100, +2), `skipped` total 46 (was 50, -4 — exactly the dotted-unit skip lines, zero new skips elsewhere). Both `CompletionHandler_common$package.tasty` and `Synchronized_common$package.tasty` now present in the derived jar.
- Ran the full regression sweep named in the plan (kettle-model/mapper/metadata-frontend, tasty-emitter's `TastyAttributionPassTest`/`TypeAlias*`, compiler-plugin's `TypeAlias*`/`TopLevelAndObjectAcceptanceTest`/`ArrowSourceFixtureTest`/`MultiFileSealedHierarchyAcceptanceTest`, testkit's three consumer-proof classes, and `kettle-coroutines-runtime:test`) — all green, including the pre-existing `TastyAttributionPassTest`'s own dotted-skip defensive test, confirmed unchanged and still passing.

## Task Commits

Each task was committed atomically:

1. **Task 1: Measure on HEAD, then write RED unit + acceptance tests** - `4e2e08f6` (test)
2. **Task 2: GREEN — sanitise dots in facadeBaseName; prove on the real coroutines jar; regression sweep** - `8a24b43f` (fix)

**Plan metadata:** (this commit) `docs(72-02): complete plan`

## Files Created/Modified
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - `facadeBaseName` getter sanitises dots to underscores
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt` - new RED-first unit test, pre-existing test untouched
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DottedSourceFileFacadeAcceptanceTest.kt` - new producer-path acceptance test (two tests: facade naming, real Scala 3 consumer execution)
- `.planning/phases/72-regression-fixtures-real-library-sweep/evidence/72-02-dotted-source-file-facade.txt` - Before/RED/After/regression-sweep/machine-readable evidence

## Decisions Made
- Only `.` -> `_`, not kotlinc's full sanitiser — scoped to exactly the characters that previously crashed, to guarantee zero golden movement for every non-dotted file name (verified: the pre-existing `facadeBaseName capitalises the file name without extension` test passed unmodified both before and after).
- Left `kettle-tasty-emitter`'s `TastyAttributionPassTest`'s dotted-skip test untouched, per the plan's explicit instruction — it tests the attribution pass's own defensive robustness on a hand-written dotted `.tasty` file, a separate, still-valid property from this producer-side fix.
- `REQUIREMENTS.md` not touched — `KMP-06`'s acceptance bar is the full real-library sweep (72-04/72-05), not this one fix; ticking it here would be premature per this project's own `kettle-gsd-plan-bookkeeping`/`kettle-honest-requirement-reframing` discipline.

## Deviations from Plan

None - plan executed exactly as written. The producer-path acceptance test's RED failure mode (a hard Kotlin compilation failure via `IrGenerationExtensionException`, rather than a caught-and-skipped warning) differs from the real-jar derivation path's caught-and-skipped behavior, but this is simply what measurement revealed — not a deviation from the plan's own action steps, which anticipated exactly this ("the acceptance test fails because the unit is skipped/compile fails").

## Issues Encountered
- Two transient Gradle infra failures while running the testkit regression-sweep command (`NoSuchFileException` on a test-results binary file, then a `ClassNotFoundException: dev.kettle.testkit.TastyInspector`), both caused by this wave's two concurrently-running sibling plans (72-01/72-03) writing to the same shared `build/` output directories at the same time. Neither failure mentioned a dotted file, alias, or `$package`; both vanished on an immediate re-run with no code change. Logged in the evidence file as cross-agent build-directory contention, not a regression — consistent with this project's own `gsd-parallel-wave-git-index-race` skill's warning about shared working-tree state in parallel waves (which extends beyond git's index to the Gradle `build/` directories here).
- One unrelated file (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ActualTypeAliasAcceptanceTest.kt`) appeared modified in the shared working tree partway through execution — this is a concurrent sibling plan's own in-progress work, not mine; it was explicitly excluded from both of this plan's commits (verified via `git diff --cached --stat` immediately before each commit).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- The dotted-facade gap that would have silently dropped public API surface from `atomicfu-jvm:0.33.0` (`atomicArrayOfNulls`, `update`, `updateAndGet`), `ktor-client-core-jvm:3.6.0` (`PlatformStaticConfig_jvmKt`, `DispatcherSwitching_jvmKt`), and `kotlinx-serialization-core-jvm:1.11.0` (`Platform_commonKt`) is now closed — 72-04/72-05's real-library sweep can proceed without first needing to re-discover and re-fix this same root cause.
- No blockers. Plan 72-02 complete; remaining Phase 72 plans (72-04/72-05/72-06) are unaffected by this plan's scope and can run as planned.

---
*Phase: 72-regression-fixtures-real-library-sweep*
*Completed: 2026-10-07*

## Self-Check: PASSED

All created/modified files confirmed present on disk; both task commits (`4e2e08f6`, `8a24b43f`) confirmed in `git log`.
