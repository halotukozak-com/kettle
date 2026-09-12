---
phase: 35-scala-3-9-lts-matrix-bump
plan: 04
subsystem: docs
tags: [scala3, docs, version-matrix]

requires:
  - phase: 35-scala-3-9-lts-matrix-bump
    provides: "35-02's real tastyQuery bump and both-legs kettle-tasty-emitter sweep, cited as evidence"
provides:
  - "docs/version-configuration.md and docs/tasty-version-target.md now name 3.9.0 as the current
    'latest' leg, with the tastyCore 'coincidence of timing' claim explicitly retired (diverged, not
    silently stale) and the 'next LTS' wording reconciled against 3.9.0's real 2026-09-03 release date"
  - "README.md/docs/USAGE.md/docs/FEATURE_PARITY.md's pinned-versions tables and consumer snippets
    all name 3.9.0, with tasty-core's independent 3.8.4 row and the tasty-query 1.9.0 bump both
    reflected"
  - "repo-wide confirmation: zero surviving bare 3.8.4 literal in any doc outside a
    tasty-core/tastyCore production-pin line"
affects: [35-05, 35-06-closing-gate]

tech-stack:
  added: []
  patterns:
    - "A doc claiming two version knobs are pinned together 'by coincidence' must be corrected the
      moment they diverge, not left to silently go stale -- state explicitly that the coincidence
      ENDED and why (this phase deliberately bumped one, deliberately left the other)."

key-files:
  created: []
  modified:
    - docs/version-configuration.md
    - docs/tasty-version-target.md
    - README.md
    - docs/USAGE.md
    - docs/FEATURE_PARITY.md

key-decisions:
  - "README.md's pinned-versions table also corrects its tasty-query row (1.8.0 -> 1.9.0) to match
    35-02's real dependency bump -- a stale value this table would otherwise still show even though
    it wasn't this plan's own named target, since leaving it stale would contradict the table's own
    purpose (a single source of truth for every pinned version)."

requirements-completed: []

duration: unknown (interrupted by a session rate limit after both tasks' commits landed; bookkeeping
  completed in a direct continuation)
completed: 2026-09-12
---

# Phase 35 Plan 04: Docs Currency Sweep Summary

**Every doc naming the Scala 3 "latest" matrix leg now says 3.9.0, not 3.8.4 -- the tastyCore
"coincidence of timing" claim is explicitly retired, the "next LTS" wording is reconciled against
3.9.0's real release date, and a repo-wide sweep confirms zero surviving bare 3.8.4 literal outside
a tasty-core/tastyCore production-pin line.**

## Performance

- **Started/Completed:** 2026-09-12
- **Tasks:** 2 planned, both completed (both commits had already landed before a session rate limit
  interrupted the original executor mid-bookkeeping; this SUMMARY/STATE/ROADMAP update is a direct
  continuation, with every acceptance criterion independently re-verified via real grep before being
  treated as complete)
- **Files modified:** 5 (all docs, zero build commands run -- this plan is build-free by design, the
  reason it was safe to run in parallel with 35-03 under the sequential-only-builds constraint)

## Accomplishments
- `docs/version-configuration.md`: knobs table, `printResolvedVersions` sample, and the Kotlin-bump
  procedure now name `3.9.0`; the "coincidence of timing" claim retired (`kettleScalaTestVersion=3.9.0`
  present, `PscalaTestVersion=3.8.4` absent, "coincidence of timing" phrase gone, literal `2026-09-03`
  present reconciling the next-LTS wording).
- `docs/tasty-version-target.md`: "Why 28.3-0" now clarifies the LTS floor is the older of two LTS
  lines; "Measured, not assumed" cites 3.9.0 scalac; the tasty-core_3:3.8.4 trap paragraph and 28.8-0
  figure left byte-unchanged (still correct, since tastyCore was not bumped) -- exactly one surviving
  `3.8.4` mention, on the tasty-core trap line.
- `README.md`: "Scala 3 — latest" row `3.8.4 -> 3.9.0`; tasty-core row left byte-unchanged at `3.8.4`;
  tasty-query row corrected `1.8.0 -> 1.9.0` to match 35-02's real dependency bump.
- `docs/USAGE.md`: all three consumer-facing snippets (Gradle, sbt, Mill) now show `scalaVersion
  3.9.0`.
- `docs/FEATURE_PARITY.md`: "(3.3.8 LTS floor, 3.8.4 latest)" -> "(3.3.8 LTS floor, 3.9.0 latest)".
- Repo-wide sweep confirms zero surviving bare `3.8.4` literal in any doc outside the
  tasty-core/tastyCore production-pin lines.

## Task Commits

Each task was committed atomically:

1. **Task 1: version-configuration.md + tasty-version-target.md** - `79aef25` (docs)
2. **Task 2: README.md + USAGE.md + FEATURE_PARITY.md** - `18e6eaa` (docs)

_No separate plan-metadata-only commit was needed beyond this SUMMARY/STATE/ROADMAP update._

## Files Created/Modified
- `docs/version-configuration.md` - knobs table + sample + procedure -> 3.9.0; coincidence-of-timing claim retired
- `docs/tasty-version-target.md` - "Why 28.3-0"/"Measured, not assumed" sections updated; trap paragraph unchanged
- `README.md` - latest row -> 3.9.0, tasty-query row -> 1.9.0, tasty-core row unchanged
- `docs/USAGE.md` - Gradle/sbt/Mill snippets -> 3.9.0
- `docs/FEATURE_PARITY.md` - "(3.3.8 LTS floor, 3.9.0 latest)"

## Decisions Made
See frontmatter `key-decisions` for the tasty-query row correction rationale.

## Deviations from Plan

### Process Note (not a plan or code defect)

**Execution interrupted mid-bookkeeping by a session rate limit**
- **Found during:** after both Task 1 and Task 2 commits had already landed successfully.
- **Issue:** the session hit Claude's own API rate limit before SUMMARY.md/STATE.md/ROADMAP.md could
  be written.
- **Fix:** every acceptance criterion from both tasks (grep-verifiable, listed in the plan) was
  independently re-checked directly against the real files before this SUMMARY was written -- none
  were assumed complete from the interrupted agent's own partial transcript.
- **Committed in:** `79aef25` (Task 1), `18e6eaa` (Task 2) -- both already present before the
  interruption; only this closing docs commit was pending.

---

**Total deviations:** 1 process note (rate-limit continuation, not a plan or code defect).
**Impact on plan:** None -- both tasks' acceptance criteria are real and independently confirmed.

## Issues Encountered
None beyond the rate-limit interruption noted above, fully resolved by direct continuation.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Every doc this plan owns is current with the 3.9.0 matrix leg; SC4's own success criterion is met.
- SCALA39-01/SCALA39-02 remain unticked in `.planning/REQUIREMENTS.md`, as required -- only 35-06 may
  tick them.
- Ready for 35-05 (Arrow rung-3 proof) now that both Wave 3 plans (35-03, 35-04) are complete.

---
*Phase: 35-scala-3-9-lts-matrix-bump*
*Completed: 2026-09-12*

## Self-Check: PASSED

Both claimed commits (`79aef25`, `18e6eaa`) confirmed present in `git log --oneline --all`, with
`git show --name-only` confirming each touched exactly its plan-declared files. Every acceptance
criterion from both tasks re-verified directly against the current file contents (not assumed) before
this summary was written.
