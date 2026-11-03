---
phase: 109-kotlin-2-4-freeze
plan: 01
subsystem: testing
tags: [gradle, kotlin, kctfork, kettle-compiler-plugin, version-matrix]

# Dependency graph
requires:
  - phase: 108-stale-docs-correctness-fix
    provides: docs/gradle.properties state already reflecting the real current 2.5.0-Beta2 line, so this
      plan's new frozen 2.4.x pin cannot be mistaken for the current line
provides:
  - "kettleKotlinLine24Version=2.4.21 gradle.properties key, permanently decoupled from kettleKotlinVersion"
  - "kctfork-core-kt24 (version 0.14.0, literal, never version.ref) catalog alias"
  - "kettle-compiler-plugin/kotlin-line-exclusions/kt24.txt ledger (header-only, zero entries, real-run-verified)"
  - "mainKt24/testKt24 Gradle source sets + testKt24 Test task, selected by task name alone, independent of -PkotlinVersion"
affects: [110-kotlin-2-1-line-gradle-wiring-parametrization, 113-ci-docs-wrap-up]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Fourth hand-duplicated per-line Gradle block (mainKtNN/testKtNN/resolutionStrategy/ledger/Test task), matching the existing Kt19/Kt20 shape -- not yet refactored to a shared helper (KTMATRIX-05 is Phase 110's job)"
    - "testKt24 carries BOTH UnsafeDuringIrConstructionAPI and CompilerConfiguration.Internals opt-ins (like the default test compilation), unlike testKt19/testKt20 which carry only the former or neither"

key-files:
  created:
    - kettle-compiler-plugin/kotlin-line-exclusions/kt24.txt
    - .planning/phases/109-kotlin-2-4-freeze/deferred-items.md
  modified:
    - gradle.properties
    - gradle/libs.versions.toml
    - kettle-compiler-plugin/build.gradle.kts

key-decisions:
  - "kt24.txt ships header-only (zero exclusion entries) -- the real --rerun run reused the already-measured, already-green 2.4.20/kctfork-0.14.0 configuration and reproduced that zero-exclusion result at 2.4.21"
  - "kettle-testkit's own pre-existing Kt24-named identifiers (skewFixtureKt24Jar/kt24Jar) were left untouched -- they are bound to the MOVING kettleKotlinVersion, a stale name unrelated to this plan's new FROZEN kettleKotlinLine24Version, logged in deferred-items.md rather than renamed (out of this plan's scope guard)"

requirements-completed: [KTMATRIX-01]

# Metrics
duration: 17min
completed: 2026-11-04
---

# Phase 109: Kotlin 2.4.x Freeze Summary

**New `testKt24` Gradle task runs kettle-compiler-plugin's full shared test suite against a permanently frozen Kotlin 2.4.21 + kctfork 0.14.0 pairing, independent of the moving `kettleKotlinVersion` current-line slot, measured green with 666 tests / 0 failures / 0 errors and zero ledger exclusions.**

## Performance

- **Duration:** 17 min (includes an 11m30s real `--rerun` Gradle test run)
- **Started:** 2026-11-03T22:49:36Z
- **Completed:** 2026-11-03T23:06:22Z (test run itself finished 2026-11-04T00:05 local/CET)
- **Tasks:** 3
- **Files modified:** 5 (3 modified: `gradle.properties`, `gradle/libs.versions.toml`, `kettle-compiler-plugin/build.gradle.kts`; 2 created: `kettle-compiler-plugin/kotlin-line-exclusions/kt24.txt`, `.planning/phases/109-kotlin-2-4-freeze/deferred-items.md`)

## Accomplishments
- Added the permanently frozen `kettleKotlinLine24Version=2.4.21` gradle.properties key and the literal (never `version.ref`) `kctfork-core-kt24` catalog alias at `0.14.0`, both fully decoupled from the moving `kettleKotlinVersion`/`kctfork` knobs.
- Wired a fourth hand-duplicated per-line Gradle block (`mainKt24`/`testKt24` source sets, a `mainKt24`/`testKt24`-scoped `resolutionStrategy.eachDependency` pin, the `kctforkFixtureKt24` detached probe, and the registered `testKt24` `Test` task), in the same hand-copied style as the existing Kt19/Kt20 blocks — confirmed by a configuration-cache-clean `--dry-run`, a `dependencies` resolution showing every `kotlin-compiler`/`kotlin-compiler-embeddable` coordinate landing on `2.4.21` (never `2.5.0-Beta2`) with `dev.zacsweers.kctfork:core:0.14.0`, the same resolution holding unchanged under `-PkotlinVersion=2.4.20` (proving task-name-only selection), and a clean `compileTestKt24Kotlin` compile (both opt-ins present, no opt-in compile errors).
- Ran the real `./gradlew :kettle-compiler-plugin:testKt24 --rerun` suite fresh: `BUILD SUCCESSFUL in 11m 30s`, JUnit XML across 111 test-result files summing to `tests=666, failures=0, errors=0, skipped=0`. `kt24.txt` stays header-only — the already-measured, already-green 2.4.20/kctfork-0.14.0 configuration's zero-exclusion result reproduced at the slightly newer 2.4.21 patch.
- Recorded two out-of-scope findings in `deferred-items.md`: `kettle-testkit`'s own pre-existing `Kt24`-named identifiers are bound to the moving current line (not this plan's new frozen line), and the CI/docs/`testAllKotlinLines` wrap-up (KTMATRIX-06/07/09) remains Phase 113's job.

## Task Commits

Each task was committed atomically:

1. **Task 1: Add the frozen 2.4.x pins and the header-only kt24.txt ledger** - `5745f596` (build)
2. **Task 2: Wire mainKt24/testKt24 source sets, the 2.4.x resolution pin, the fixture probe and the testKt24 task** - `7b2dc7cf` (build)
3. **Task 3: Run testKt24 for real, populate kt24.txt from observed failures only, record deferred items** - `1fd1f529` (docs — kt24.txt gained zero entries, so only `deferred-items.md` was committed, per the plan's own conditional-commit instruction)

**Plan metadata:** (this SUMMARY.md + STATE.md/ROADMAP.md/REQUIREMENTS.md bookkeeping commit follows, hand-edited per this project's `kettle-gsd-phase-workflow` tooling-hazard rule)

## Files Created/Modified
- `gradle.properties` - adds `kettleKotlinLine24Version=2.4.21` with a short comment, between the 2.0 line key and `kettleKotlinVersion`
- `gradle/libs.versions.toml` - adds `kctfork-core-kt24 = { module = "dev.zacsweers.kctfork:core", version = "0.14.0" }`, a literal version (not `version.ref`)
- `kettle-compiler-plugin/kotlin-line-exclusions/kt24.txt` - new ledger, 4-line shared header only, zero entries
- `kettle-compiler-plugin/build.gradle.kts` - fourth per-line block: `kettleKotlinLine24Version` property read, `kctforkFixtureKt24` probe, `mainKt24`/`testKt24` source sets + opt-ins + `associateWith`, the `mainKt24`/`testKt24` resolution-strategy pin, ledger read, dependency declarations, and the registered `testKt24` `Test` task; `testAllKotlinLines` left byte-identical (still `dependsOn("test", "testKt19", "testKt20")`, Phase 113's job to extend)
- `.planning/phases/109-kotlin-2-4-freeze/deferred-items.md` - new, records the `kettle-testkit` `Kt24`-naming staleness and the Phase-113-owned wrap-up items

## Decisions Made
- `kt24.txt` ships header-only: the real `--rerun` run reproduced the pre-existing zero-exclusion result (the 2.4.20/kctfork-0.14.0 configuration that already passed the full suite before this phase existed), now re-measured and re-confirmed at `2.4.21`. No speculative or copied-from-kt19/kt20 entries were added.
- `kettle-testkit`'s own pre-existing `Kt24`-named identifiers (`skewFixtureKt24Jar`, `kt24Jar`, the `"Kt24"` label passed to `registerRealKotlincSkewBuild`) were deliberately left untouched. They resolve `kettlePinnedKotlinVersion = findTypedProperty<String>("kettleKotlinVersion")` — the MOVING current line (today `2.5.0-Beta2`) — and are unrelated to, and now potentially confusable with, this plan's new permanently FROZEN `kettleKotlinLine24Version`. Logged in `deferred-items.md` rather than renamed, per the plan's own scope guard forbidding any `kettle-testkit/build.gradle.kts` edit.

## Deviations from Plan

None - plan executed exactly as written. All three tasks completed with zero auto-fixes, zero ledger entries, zero architectural questions, and zero blocking findings.

## Issues Encountered

None. The Gradle acceptance-criteria grep for "no opt-in compile error" (`grep -ni 'opt-in\|OptIn' $SCRATCH/kt24-compile.log | grep -i '^.*e:'`) returned false-positive matches — every "match" was a `Kettle: MetadataDiagnostic(...)` runtime-log line whose `Kettle:` prefix itself contains the substring `e:`, not a real `e: error:` compiler diagnostic. Re-checked with a precise `grep -n "^e: \|error:" ... | grep -i "opt-in"` (zero matches) and confirmed the build's own `BUILD SUCCESSFUL` verdict; no real opt-in wiring bug existed.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- KTMATRIX-01 fully delivered: `testKt24` is a registered, configuration-cache-clean Test task, selected by task name alone, independent of `kettleKotlinVersion`/`-PkotlinVersion`, green with zero exclusions.
- Default `test`, `testKt19`, `testKt20`, and `testAllKotlinLines` wiring confirmed byte-identical (scope-guard diff is empty).
- Phase 110 (Kotlin 2.1.x line + Gradle-wiring parametrization refactor) can proceed: this plan's fourth hand-duplicated block is the concrete fourth copy Phase 110's planner can use to design the shared parametrized mechanism against.
- Two items left for later phases, both logged in `deferred-items.md`: the `kettle-testkit` `Kt24`-naming staleness (unscoped, no owning phase yet) and the Phase 113 CI/docs/`testAllKotlinLines` wrap-up (KTMATRIX-06/07/09, already scoped in ROADMAP.md).

## Self-Check: PASSED

All 6 key files confirmed present on disk (`gradle.properties`, `gradle/libs.versions.toml`,
`kettle-compiler-plugin/kotlin-line-exclusions/kt24.txt`, `kettle-compiler-plugin/build.gradle.kts`,
`.planning/phases/109-kotlin-2-4-freeze/deferred-items.md`, this SUMMARY.md). All 3 cited task commits
(`5745f596`, `7b2dc7cf`, `1fd1f529`) resolve in `git log`. JUnit XML counts (`tests=666, failures=0,
errors=0, skipped=0`) re-confirmed directly from the fresh run's result files, not from console output
alone.

---
*Phase: 109-kotlin-2-4-freeze*
*Completed: 2026-11-04*
