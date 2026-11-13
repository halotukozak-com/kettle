---
phase: 09-configurable-scala-kotlin-versions
plan: 04
subsystem: testing
tags: [scala3, kotlin, versioning, sip-54, junit5, gradle-properties, documentation]

# Dependency graph
requires:
  - phase: 09-configurable-scala-kotlin-versions (09-01/09-02/09-03)
    provides: gradle.properties as the single source of truth for kettleScalaLtsVersion/kettleScalaLatestVersion/
      kettleKotlinVersion, the CI matrix generated from those properties, printResolvedVersions, and the
      anti-hardcode guard
provides:
  - "dev.kettle.testkit.ScalaVersions: shared, unit-tested numeric Scala 3 major.minor version comparison"
  - "ExtensionAmbiguityAcceptanceTest's SIP-54 skip now delegates to ScalaVersions instead of a private,
     untested, ad-hoc comparison"
  - "docs/version-configuration.md: the version-knob reference, the 3.LTS/3.NEXT negative finding, and both
     bump procedures"
  - "VERSCFG-01/02/03/04 closed [x] Complete in REQUIREMENTS.md; Phase 9 marked complete (4/4 plans) in
     ROADMAP.md"
affects: [10-context-receivers-mirror-support]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Numeric-not-lexicographic version comparison via a shared, unit-tested ScalaVersions.atLeast helper,
       reused across kettle-testkit consumers instead of ad-hoc per-file string parsing"
    - "A version-conditional JUnit5 assumeTrue skip gate paired with an unconditional companion test asserting
       the gate's own decision logic on both matrix legs, so a regression that re-hardcodes the floor fails
       immediately rather than by an unnoticed SKIPPED count"

key-files:
  created:
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaVersions.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/ScalaVersionsTest.kt
    - docs/version-configuration.md
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAmbiguityAcceptanceTest.kt
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md

key-decisions:
  - "ScalaVersions.parse throws IllegalArgumentException on a malformed version string rather than degrading
     to 0.0, so a broken oracle configuration fails loudly instead of silently skipping tests for the wrong
     reason"
  - "3.LTS/3.NEXT are documented as a permanent negative finding, not implemented as resolvable version
     coordinates -- verified against three independent sources with no positive evidence anywhere in the
     Scala/Coursier/Gradle toolchain"
  - "VERSCFG-01..04 ticked only after the full six-module downstream gate plus two full `./gradlew build`
     invocations passed green on both -PscalaTestVersion=3.3.8 and =3.8.4 matrix legs, per this plan's own
     gating requirement and this project's established phase-closing discipline"

patterns-established:
  - "A version-driven skip gate should be proven by both the version-conditional assertions it gates AND a
     separate unconditional test asserting the gate's own decision function against known version literals,
     so the gate itself is under regression protection independent of which matrix leg happens to run it"

requirements-completed: [VERSCFG-01, VERSCFG-02, VERSCFG-03, VERSCFG-04]

# Metrics
duration: 18min
completed: 2026-08-28
---

# Phase 9 Plan 04: EXT-02 SIP-54 Floor Revisit, Version-Configuration Docs, Requirements Closure Summary

**Promoted EXT-02's SIP-54 skip from a private, untested, hardcoded-literal comparison into a shared,
unit-tested `ScalaVersions.atLeast` helper proven to flip exactly at 3.4.0 (including the 3.10.0 two-digit-minor
trap), wrote `docs/version-configuration.md` recording every version knob and the sourced `3.LTS`/`3.NEXT`
negative finding, and closed VERSCFG-01..04 plus Phase 9 after the full downstream gate passed green on both
matrix legs.**

## Performance

- **Duration:** 18 min
- **Started:** 2026-08-28T15:41:38Z (first task commit)
- **Completed:** 2026-08-28T15:59:14Z
- **Tasks:** 3 completed
- **Files modified:** 6 (3 created, 3 modified)

## Accomplishments

- `ScalaVersions.atLeast`/`ScalaVersions.parse` (`kettle-testkit`): a pure, numeric major.minor comparison
  proven by 10 test cases covering the exact SIP-54 boundary (3.3.8 false, 3.4.0 true), a patch bump that must
  not cross the floor (3.3.9), the two-digit-minor lexicographic trap (3.10.0), the next-LTS line (3.9.0), a
  major-version bump (4.0.0), a release-candidate suffix (3.7.0-RC1), and `parse()`'s loud-failure contract on
  a malformed string.
- `ExtensionAmbiguityAcceptanceTest.currentScalaHasSip54()` now delegates to `ScalaVersions.atLeast` instead of
  its own private lexicographic-unsafe parse; a new unconditional test
  (`the SIP-54 gate is decided by the resolved Scala version, not a hardcoded floor`) runs on both matrix legs
  and asserts the gate's own decision function against known version literals, independent of which leg
  happens to execute it. Verified: 2 passed / 3 skipped on `-PscalaTestVersion=3.3.8`, 5 passed / 0 skipped on
  `-PscalaTestVersion=3.8.4`.
- `docs/version-configuration.md`: the version-knob reference table, why `tastyCore` is deliberately not a
  knob, `printResolvedVersions` usage, the sourced `3.LTS`/`3.NEXT` negative finding (scala-lang.org,
  `scala3`'s `RELEASES.md`, scala-cli's using-directive docs), and both the LTS-floor and Kotlin-version bump
  procedures including the kctfork 0.13.0 ceiling.
- VERSCFG-01/02/03/04 marked `[x]` Complete in REQUIREMENTS.md with cited evidence, and Phase 9 marked complete
  (4/4 plans) in ROADMAP.md — only after the full six-module downstream gate plus two `./gradlew build
  --continue` invocations and `checkModelPurity` all passed green on both `-PscalaTestVersion=3.3.8` and
  `=3.8.4`.

## Task Commits

Each task was committed atomically (TDD Task 1 has two commits: RED then GREEN):

1. **Task 1a (RED): Failing ScalaVersionsTest** - `1a170e6` (test)
2. **Task 1b (GREEN): Implement ScalaVersions** - `252ab8c` (feat)
3. **Task 2: Delegate EXT-02's SIP-54 gate to ScalaVersions, rewrite rationale** - `398b9f8` (refactor)
4. **Task 3: docs/version-configuration.md, close VERSCFG-01..04, Phase 9 complete** - `e310dd1` (docs)

_Note: this final commit also carries the SUMMARY/STATE/ROADMAP metadata update per this project's established
commit_docs convention; no separate plan-metadata commit is issued beyond it._

## Files Created/Modified

- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaVersions.kt` - shared numeric `parse`/`atLeast` Scala
  3 version comparison
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ScalaVersionsTest.kt` - 10 tests proving the numeric,
  loudly-failing comparison
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAmbiguityAcceptanceTest.kt` - delegates
  its SIP-54 gate to `ScalaVersions`, adds an unconditional version-driven-gate proof test, rewrites the class
  KDoc's Phase 9 outcome paragraph
- `docs/version-configuration.md` - the version-knob reference, negative finding, and bump procedures
- `.planning/REQUIREMENTS.md` - VERSCFG-01..04 marked `[x]` Complete with cited evidence; Traceability table
  updated; footer dated entry appended
- `.planning/ROADMAP.md` - Phase 9 marked complete in the top-level phase list and Progress table (4/4),
  09-03/09-04 plan checkboxes ticked, Execution Order line extended to `→ 9`

## Decisions Made

- `ScalaVersions.parse` throws `IllegalArgumentException` naming the offending string on a malformed version,
  rather than silently degrading to `0.0` — a malformed oracle configuration must fail loudly, never skip a
  test set for the wrong reason.
- The `3.LTS`/`3.NEXT` symbolic-channel idea was evaluated and rejected on measurement (verified against three
  independent sources with no positive evidence anywhere in the Scala/Coursier/Gradle toolchain) rather than
  left as an aspiration; recorded as a permanent documented negative finding in
  `docs/version-configuration.md`.
- VERSCFG-01..04 were ticked only after the plan's own required full downstream gate
  (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-compiler-plugin`/`kettle-gradle-plugin`/
  `kettle-testkit` tests, two full `./gradlew build --continue` invocations, and `checkModelPurity`) passed
  green on both matrix legs — this is the only plan in Phase 9 permitted to tick these requirement IDs, per
  this project's established multi-plan requirements-bookkeeping discipline.

## Deviations from Plan

None - plan executed exactly as written. Task 1 followed the TDD RED/GREEN cycle specified by `tdd="true"`
(failing `ScalaVersionsTest` committed first, confirmed to fail compilation since `ScalaVersions` did not yet
exist, then `ScalaVersions` implemented and all 10 cases confirmed passing). Tasks 2 and 3 matched the plan's
`<action>` blocks verbatim, including the exact companion-object/KDoc replacements and the
`docs/version-configuration.md` section structure. README.md's existing link to `docs/version-configuration.md`
(added by 09-03) already pointed at a now-real file, so no README.md edit was needed despite it appearing in
the plan's `files_modified` list.

## Issues Encountered

None. All verification commands (per-task `<verify>` blocks, both matrix legs of the whole-module tests, two
full `./gradlew build --continue` invocations, `checkModelPurity`, and `printResolvedVersions`) passed on the
first attempt.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

Phase 9 (Configurable Scala & Kotlin Versions) is now fully complete (09-01..09-04, 4/4 plans); VERSCFG-01..04
are all `[x]` Complete in REQUIREMENTS.md. Phase 10 (Context Receivers & Mirror Support), which explicitly
depends on Phase 9 in ROADMAP.md, is unblocked to begin planning. No blockers or concerns carried forward from
this plan.

---
*Phase: 09-configurable-scala-kotlin-versions*
*Completed: 2026-08-28*

## Self-Check: PASSED

All created files exist on disk and all four task commit hashes (`1a170e6`, `252ab8c`, `398b9f8`, `e310dd1`)
are present in git history.
