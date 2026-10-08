---
phase: 75-version-matrix-core-consumer-path-skew-extension
plan: 01
subsystem: infra
tags: [gradle, kotlin, kctfork, version-matrix, build-config]

requires: []
provides:
  - "gradle.properties carries kettleKotlinLine19Version/kettleKotlinLine20Version/kettleKotlinVersion as the three-key Kotlin test-matrix source of truth"
  - "kettleKotlinVersion bumped 2.4.0 -> 2.4.20 (verified current stable patch with an exact kctfork match), kctfork bumped 0.13.0 -> 0.14.0 in lockstep in gradle/libs.versions.toml"
  - "printResolvedVersions prints a fifth kettleKotlinMatrix=<l19>,<l20>,<current> line"
  - "A confirmed, classified BUMP-REGRESSION in kettle-compiler-plugin/src/main (KettleTastyPipeline.kt, IrModuleExtractor.kt) blocking the default leg's kctfork-driven test suite, deliberately left unfixed per this plan's own scope boundary"
affects: [76-kctfork-compiler-plugin-matrix-support, kettle-compiler-plugin]

tech-stack:
  added: []
  patterns: ["gradle.properties named-key + -P override matrix pattern, extended from the Scala dimension to Kotlin (kettleKotlinLine19Version/kettleKotlinLine20Version alongside kettleKotlinVersion)"]

key-files:
  created:
    - .planning/phases/75-version-matrix-core-consumer-path-skew-extension/evidence/75-01-kotlin-bump.txt
    - .planning/phases/75-version-matrix-core-consumer-path-skew-extension/deferred-items.md
  modified:
    - gradle.properties
    - gradle/libs.versions.toml
    - build.gradle.kts
    - docs/version-configuration.md

key-decisions:
  - "Chose Kotlin 2.4.20 over the newer stable 2.4.21 because no kctfork release (latest: 0.14.0) pins kotlin-compiler-embeddable to 2.4.21 exactly; 2.4.20 has an exact kctfork 0.14.0 match, per this plan's own explicit fallback rule"
  - "Left the newly-discovered kettle-compiler-plugin/src/main compile break (OPT_IN_USAGE_ERROR + K1-API-deprecated-to-error) unfixed, documented as a blocker, per this plan's own explicit instruction not to widen scope into kettle-compiler-plugin/src/main"

patterns-established:
  - "Kotlin test-matrix keys mirror the Scala dimension's own named-key + -P override shape exactly (no new mechanism)"

requirements-completed: [KOTVER-01, KOTVER-02]

duration: 20min
completed: 2026-10-08
---

# Phase 75 Plan 01: Kotlin Matrix Keys + Lockstep Bump Summary

**Added the three-key Kotlin test-matrix (`kettleKotlinLine19Version`/`kettleKotlinLine20Version`/`kettleKotlinVersion`), bumped the current line to the verified-latest-with-exact-kctfork-match 2.4.20 (kctfork 0.13.0 -> 0.14.0 in lockstep), and discovered + documented (not fixed) a genuine compiler-plugin-src/main regression the bump introduces.**

## Performance

- **Duration:** ~20 min (Task 1) + ~11 min default-leg build + documentation (Task 2)
- **Started:** 2026-10-08T19:00:00+02:00 (approx, plan read)
- **Completed:** 2026-10-08T19:16:22+02:00
- **Tasks:** 2/2 completed
- **Files modified:** 6 (4 in Task 1, 3 in Task 2, 1 file shared across both: the evidence file)

## Accomplishments

- `gradle.properties` now carries `kettleKotlinLine19Version=1.9.25` and `kettleKotlinLine20Version=2.0.21`
  immediately above the existing `kettleKotlinVersion`, which stays the single current/latest-line knob every
  existing `-PkotlinVersion` call site already reads -- zero call-site churn.
- Re-verified against live Maven Central metadata at execution time (not trusting the research document's
  date): Kotlin 2.4.21 is now the newest stable 2.4.x patch, but no kctfork release pins it exactly, so
  `kettleKotlinVersion` was bumped to 2.4.20 (kctfork 0.14.0's own exact match, confirmed via a direct POM
  fetch) instead -- the fallback this plan's own task text explicitly anticipated.
  `kctfork` bumped `0.13.0` -> `0.14.0` in `gradle/libs.versions.toml` in the SAME commit, preserving the
  two-knob lockstep invariant on the default build.
- `printResolvedVersions` extended with a fifth line, `kettleKotlinMatrix=1.9.25,2.0.21,2.4.20`, read from the
  CONFIGURED gradle.properties values (not whichever `-PkotlinVersion` leg a given invocation happens to run).
- Ran the real default-leg (no `-P` flags) `./gradlew build --continue` and classified every failure: 2 of 3
  failing tasks are confirmed, byte-identical known-pre-existing conditions (`:kettle-runtime:compileTestScala`,
  `DataObjectFixtureTest`, `RequestBodyFixtureTest` inside `:kettle-testkit:test`); the third
  (`:kettle-compiler-plugin:compileKotlin`) is a genuinely NEW bump-introduced break, confirmed via a real
  pre-bump detached-worktree `--rerun-tasks` recompile (clean on the parent commit, broken on this plan's own
  commit).
- `docs/version-configuration.md` updated: new property-table rows for the two matrix-leg keys, the
  `printResolvedVersions` sample block updated to five lines with real current values, and the "Bumping the
  Kotlin version" procedure extended with the mandatory same-commit kctfork lockstep step.

## Task Commits

1. **Task 1: Re-verify the current Kotlin/kctfork pairing, then add the matrix keys and bump both knobs** -
   `81113e3e` (build)
2. **Task 2: Default-leg regression check for the bump, and document the Kotlin keys** - `fdc25e48` (docs)

**Plan metadata:** (this commit, to follow)

## Files Created/Modified

- `gradle.properties` - added the two matrix-leg keys, bumped `kettleKotlinVersion` 2.4.0 -> 2.4.20, updated
  the KNOWN CEILING comment's kctfork version reference
- `gradle/libs.versions.toml` - `kctfork` 0.13.0 -> 0.14.0
- `build.gradle.kts` - `printResolvedVersions` reads the two new matrix-leg properties plus the current
  CONFIGURED (not `-P`-overridden) Kotlin version, prints the fifth `kettleKotlinMatrix=` line
- `docs/version-configuration.md` - property table, sample output block, and Kotlin-bump procedure all
  updated for the three-key matrix and the kctfork lockstep rule
- `.planning/phases/75-version-matrix-core-consumer-path-skew-extension/evidence/75-01-kotlin-bump.txt` -
  full re-verification transcript (Task 1) plus the default-leg regression-check transcript and failure
  classification (Task 2)
- `.planning/phases/75-version-matrix-core-consumer-path-skew-extension/deferred-items.md` - new, logs the
  compiler-plugin blocker and an unrelated pre-existing Scala-LTS doc/config drift found in passing

## Decisions Made

- **2.4.20, not 2.4.21:** Kotlin 2.4.21 is now the newest stable 2.4.x patch (confirmed via a live
  `maven-metadata.xml` fetch, newer than the 75-RESEARCH.md document's own 2.4.20 expectation from the same
  calendar day). No kctfork release (latest: 0.14.0, confirmed via its own `maven-metadata.xml`) pins
  `kotlin-compiler-embeddable` to 2.4.21 -- the 0.14.0 POM pins 2.4.20 exactly, byte-verified, not
  changelog-summarized. Per this plan's own explicit fallback instruction, fell back to 2.4.20.
- **Did not fix the new `kettle-compiler-plugin/src/main` break:** `KettleTastyPipeline.kt`'s direct
  `MESSAGE_COLLECTOR_KEY` access and `IrModuleExtractor.kt`'s `IrProperty.hasAnnotation(...)` K1-API usage
  both newly fail to compile under Kotlin 2.4.20 (confirmed as NEW via a pre-bump worktree re-run, not
  pre-existing). This plan's own task text explicitly instructs stopping and reporting as a blocker rather
  than widening scope into compiler-plugin `src/main` -- followed literally rather than force-fixing to
  satisfy the task's own "zero new failures" acceptance line.

## Deviations from Plan

### Auto-fixed Issues

None required fixing in this plan (Rules 1-3 scope) -- the one real issue found (the compiler-plugin
break) is explicitly a Rule-4-adjacent case the plan itself pre-resolved as "stop and document," not
auto-fix.

### Blocker Found, Deliberately Left Unfixed (per plan's own explicit instruction)

**1. `kettle-compiler-plugin/src/main` fails to compile on the bumped Kotlin 2.4.20**
- **Found during:** Task 2's default-leg regression check
- **Symptom:** `:kettle-compiler-plugin:compileKotlin FAILED` with two real compile errors:
  - `KettleTastyPipeline.kt:74:63` -- `OPT_IN_USAGE_ERROR`: "Direct access to the message collector is
    discouraged. Consider using `CompilerConfiguration.report`." (on `configuration[CommonConfigurationKeys.
    MESSAGE_COLLECTOR_KEY]` inside the private `warn()` helper)
  - `IrModuleExtractor.kt:538:23` and `:538:79` -- "This declaration is part of K1 API, which is planned to
    be deprecated and reworked." (on `IrProperty.hasAnnotation(...)`, both call sites on the same line)
- **Confirmed NEW (not pre-existing):** a detached worktree on the parent commit (`37c175f8`, before this
  plan's own Task 1 bump) ran `./gradlew :kettle-compiler-plugin:compileKotlin --rerun-tasks` (forced, not
  cache-reused) and got `BUILD SUCCESSFUL in 44s`. The break is genuinely introduced by this plan's own
  Kotlin 2.4.0 -> 2.4.20 / kctfork 0.13.0 -> 0.14.0 bump.
- **Why not fixed here:** this plan's own Task 2 action text states verbatim: "if it needs a change to
  `kettle-compiler-plugin/src/main` or more than 5 files, STOP and report it as a blocker in the SUMMARY
  instead of widening scope." Both failure sites are in `kettle-compiler-plugin/src/main`, so this plan stops
  here rather than editing that module's production source.
- **Consequence:** `:kettle-compiler-plugin:test`'s entire kctfork-driven suite never ran this default-leg
  build (blocked by the compile failure upstream) -- the 267 tests that did complete are all from
  `:kettle-testkit:test` only.
- **Documented in:** `evidence/75-01-kotlin-bump.txt` ("Task 2" section) and
  `deferred-items.md` (item 1).
- **Who owns the fix:** flagged for a later Phase 75 plan, or Phase 76/KPLUG-01 (which already owns the
  kctfork/compiler-plugin multi-version seam) -- not decided by this plan; this plan's job was re-verification
  + the two-knob bump + honest default-leg measurement, not compiler-plugin API migration.

---

**Total deviations:** 0 auto-fixed; 1 blocker found, classified, and deliberately left unfixed per the plan's
own explicit scope boundary.
**Impact on plan:** `KBUMP-DEFAULT-LEG-NEW-FAILURES=1`, not the literal `0` the task's acceptance line asks
for -- this is a known, accepted gap: the plan's own action text pre-authorizes exactly this outcome for
`src/main` fixes, and forcing a cosmetic "0" by patching compiler-plugin internals would have been a bigger
scope violation than honestly reporting 1.

## Issues Encountered

The real default-leg build completed in 6m16s, well under the plan's own "~40-60 min" estimate -- Gradle's
build cache and configuration cache (both already on repo-wide) meant most modules' main-sourceSet compiles
were cache hits from recent prior builds; only the modules actually affected by the bump (and their
downstream consumers) genuinely recompiled. No issue, just faster than the plan's own worst-case estimate.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- KOTVER-01 and KOTVER-02 are both satisfied: the three-key matrix exists, `-PkotlinVersion` still overrides
  a single invocation, and the current line is bumped with kctfork in lockstep.
- **Blocker for later plans in this phase (75-02 onward) and for Phase 76/KPLUG-01:** the default
  (no-`-P`) leg's `kettle-compiler-plugin` module -- and therefore its entire kctfork-driven acceptance-test
  suite -- does not currently compile. Any plan that needs that suite green must first resolve the
  `KettleTastyPipeline.kt` / `IrModuleExtractor.kt` API-migration blocker documented above.
- Per this plan's own `<important_note>` and the project's own `kettle-gsd-plan-bookkeeping` convention,
  `REQUIREMENTS.md` is NOT ticked by this plan (75-09 is the closing plan and owns that bookkeeping).

---
*Phase: 75-version-matrix-core-consumer-path-skew-extension*
*Completed: 2026-10-08*

## Self-Check: PASSED

All 6 claimed files confirmed present on disk; both claimed commit hashes (`81113e3e`, `fdc25e48`) confirmed
present in `git log --oneline --all`.
