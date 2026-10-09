---
phase: 77-ci-gate-matrix-finalization-compatibility-docs
plan: 02
subsystem: docs
tags: [kotlin, scala3, kctfork, compatibility, version-configuration, maven-central, ci]

# Dependency graph
requires:
  - phase: 76-compiler-plugin-multi-version-support
    provides: "testKt19/testKt20/testAllKotlinLines tasks, the kt19.txt/kt20.txt exclusion ledgers, and 76-GATE-EVIDENCE.md's measured per-line test counts, all read as this plan's data source"
provides:
  - "docs/COMPATIBILITY.md: the user-facing Kotlin x Scala 3 compatibility table (KDOC-01)"
  - "corrected docs/version-configuration.md (current kettleScalaLtsVersion value, CI-placement text, a new CI layout and Maven Central 429 mitigation section)"
  - "corrected README.md (links COMPATIBILITY.md, current Kotlin/Scala/kctfork toolchain values, two new gradle.properties rows)"
  - "Phase 75 deferred item 2 marked Resolved"
affects: ["77-04 (closing plan, bookkeeping only)", "any future contributor reading version-configuration.md or README.md"]

# Tech tracking
tech-stack:
  added: []
  patterns: ["user-facing compatibility doc separated from contributor-facing version-configuration doc; version values sourced from gradle.properties/libs.versions.toml at authoring time, never hand-typed independently"]

key-files:
  created: ["docs/COMPATIBILITY.md"]
  modified: ["docs/version-configuration.md", "README.md", ".planning/phases/75-version-matrix-core-consumer-path-skew-extension/deferred-items.md"]

key-decisions:
  - "Compatibility table framed each older Kotlin line as a deliberately-pinned 'representative line' and never used the phrase 'currently maintained' about 1.9.x/2.0.x, per the forbidden-framing constraint"
  - "Also corrected the two stale example commands in README's 'Running the build' bash block (-PscalaTestVersion=3.3.8 -> 3.9.0, -PkotlinVersion=2.4.0 -> 2.4.20) even though the plan's action list didn't name them explicitly, since they are in the same file/table this task was already correcting and leaving them would contradict the just-fixed toolchain table"
  - "Left the README TASTY-version-target paragraph's '3.3.8' references and the Arrow 'Run it yourself' example's -PscalaTestVersion=3.3.8 untouched -- the former is a historical TASTY-stamp fact tied to docs/tasty-version-target.md, the latter is just a still-valid override example, neither claims to be 'the current LTS floor'"

requirements-completed: [KDOC-01, KGATE-01]

# Metrics
duration: 12min
completed: 2026-10-09
---

# Phase 77 Plan 02: Compatibility Docs and Version-Doc Corrections Summary

**Published docs/COMPATIBILITY.md's Kotlin x Scala 3 compatibility table and corrected stale version claims in docs/version-configuration.md and README.md, including a new CI-layout/Maven-Central-429 section.**

## Performance

- **Duration:** ~12 min
- **Started:** 2026-10-09T06:30Z (approx)
- **Completed:** 2026-10-09T06:38Z
- **Tasks:** 2
- **Files modified:** 4 (1 created, 3 modified)

## Accomplishments
- Created `docs/COMPATIBILITY.md`: one table covering all three tested Kotlin lines (1.9.25, 2.0.21, 2.4.20) against Scala 3.9.0, split by consumer-side and author-side columns, plus sections defining "representative line," listing what's not covered, describing how CI runs the matrix, and pointing to the source of truth.
- Corrected `docs/version-configuration.md`: the `kettleScalaLtsVersion` knob-table cell (was `3.3.8`, now `3.9.0`), the "Kotlin test matrix" section's stale "CI placement is Phase 77's own scope" sentence, the "Why 3.LTS/3.NEXT" paragraph's claim that the LTS floor "deliberately stays at 3.3.8," and the "Bumping the Kotlin version" gate command — plus a brand-new "CI layout and Maven Central rate limits" section documenting both distinct 429 exposures (nested-subprocess vs. ordinary resolution) and their mitigations.
- Corrected `README.md`: added a `docs/COMPATIBILITY.md` link to "Start here," updated the toolchain table (Kotlin `2.4.0` -> `2.4.20`, Scala LTS floor `3.3.8` -> `3.9.0`, kctfork `0.13.0` -> `0.14.0` with the per-line pairing note), added two `gradle.properties` property-table rows for the older Kotlin-line keys, and fixed two stale inline command examples.
- Marked Phase 75 deferred item 2 ("`kettleScalaLtsVersion` property-table row still says 3.3.8") Resolved.

## Task Commits

1. **Task 1: Write docs/COMPATIBILITY.md** - `f3a2ece2` (docs)
2. **Task 2: Correct version-configuration.md and README.md; document CI layout and 429 mitigation** - `a6ad2604` (docs)

**Plan metadata:** (this summary's own commit, made separately per protocol)

## Files Created/Modified
- `docs/COMPATIBILITY.md` - new user-facing Kotlin/Scala 3 compatibility table and supporting sections
- `docs/version-configuration.md` - corrected LTS-floor cell, CI-placement text, "Why 3.LTS" narrative, bump-procedure command; added "CI layout and Maven Central rate limits" section
- `README.md` - added COMPATIBILITY.md link, corrected toolchain table and two run-command examples, added two property-table rows
- `.planning/phases/75-version-matrix-core-consumer-path-skew-extension/deferred-items.md` - item 2 marked Resolved

## Decisions Made
- Used the `<interfaces>` block's pre-derived per-line test counts (514/528/601 run; 74/60 excluded, broken into 57 CONSTRUCT-ABSENT + 17/3 K1-BEHAVIOURAL) rather than a naive re-grep of the exclusion ledgers' entry-lines: the ledger files group several real JUnit test methods under one entry line (e.g. a whole parameterized test class on one line), so counting ledger lines would undercount actual excluded tests. Cross-checked the ledger files directly (unchanged since 76-05/76-GATE-EVIDENCE.md) and the five gradle.properties/libs.versions.toml version values (all current), confirming the `<interfaces>` block's numbers are still accurate.
- Also fixed two stale inline example commands in README's "Running the build" block (see key-decisions above) as an in-scope correctness fix within a file this task was already editing.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Corrected two stale inline command examples in README.md's "Running the build" block**
- **Found during:** Task 2
- **Issue:** `./gradlew build -PscalaTestVersion=3.3.8 # LTS floor leg, same as CI` and `./gradlew build -PkotlinVersion=2.4.0` were left stale after the toolchain table correction (actual LTS floor is now `3.9.0`, actual Kotlin version is `2.4.20`) — the comment "same as CI" would have been actively false.
- **Fix:** Updated both example invocations to the current values.
- **Files modified:** `README.md`
- **Verification:** `grep -n '3\.3\.8\|2\.4\.0\b' README.md` now only matches the unrelated historical TASTY-stamp paragraph and the still-valid Arrow test-override example, neither of which claims to represent the current CI default.
- **Committed in:** `a6ad2604` (part of Task 2 commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 - bug/stale-doc fix)
**Impact on plan:** Minor, in-scope correctness fix within a file already being edited for the same reason (stale version claims). No scope creep.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `docs/COMPATIBILITY.md` exists and is linked from README; `docs/version-configuration.md` no longer makes stale version/CI-placement claims; Phase 75 deferred item 2 is closed.
- `.github/workflows/ci.yml` itself is NOT touched by this plan (owned by the parallel 77-01 plan) — the CI layout described here is aspirational/descriptive of 77-01's design, not verified against a live workflow run by this plan.
- STATE.md/ROADMAP.md/REQUIREMENTS.md intentionally left untouched per this plan's explicit scope boundary; 77-04 (closing plan) owns all bookkeeping, including marking KDOC-01/KGATE-01 complete in REQUIREMENTS.md.

---
*Phase: 77-ci-gate-matrix-finalization-compatibility-docs*
*Completed: 2026-10-09*

## Self-Check: PASSED

- FOUND: docs/COMPATIBILITY.md
- FOUND: docs/version-configuration.md
- FOUND: .planning/phases/77-ci-gate-matrix-finalization-compatibility-docs/77-02-SUMMARY.md
- FOUND: commit f3a2ece2 (Task 1)
- FOUND: commit a6ad2604 (Task 2)
