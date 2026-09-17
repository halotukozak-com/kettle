---
phase: 42-core-docs-refresh-architecture-usage-modules
plan: 01
subsystem: docs
tags: [documentation, modules, gradle, mill, sbt]

# Dependency graph
requires: []
provides:
  - "docs/MODULES.md refreshed through v1.5: 12-module inventory, kettle-util + kettle-mill-plugin sections added, all frozen-boundary language and phase-number citations removed"
affects: [42-02, 42-03, 42-04, 43]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Module doc section shape: Responsibility, Dependency rule, and (for non-Gradle modules) a 'Not in settings.gradle.kts' paragraph, mirrored across kettle-sbt-plugin and kettle-mill-plugin"

key-files:
  created: []
  modified:
    - docs/MODULES.md

key-decisions:
  - "DOCS-03 left unticked in REQUIREMENTS.md per this plan's own instruction; plan 42-04 (CLOSING) makes that bookkeeping call after all three Phase 42 docs land"
  - "Task 1's own <verify> block asserts zero 'Phase N' citations file-wide, but two such citations lived only in the closing 'Not yet added' block, which is explicitly Task 2's edit scope per the plan's own action text -- ran Task 1's verify script after both tasks' edits landed (it passes), and confirmed via git diff that Task 1's commit contains only Task 1-scoped edits"

patterns-established: []

requirements-completed: []

# Metrics
duration: 8min
completed: 2026-09-17
---

# Phase 42 Plan 01: docs/MODULES.md Refresh Summary

**Rewrote docs/MODULES.md's module inventory from 10 to the real 12 modules (adding kettle-util and kettle-mill-plugin) and deleted every stale v1.3 frozen-boundary claim and Phase-N citation.**

## Performance

- **Duration:** 8 min
- **Started:** 2026-09-17T15:36:00+02:00 (approx.)
- **Completed:** 2026-09-17T15:38:32+02:00
- **Tasks:** 2
- **Files modified:** 1

## Accomplishments
- Header block now names all 12 real module directories and the correct Gradle-built (10) vs. natively-built (2: `kettle-sbt-plugin`, `kettle-mill-plugin`) split, verified against `settings.gradle.kts` and a real `ls -d kettle-*/`.
- Deleted the entire "Frozen-boundary status (current milestone: v1.3)" section plus every per-module `**Frozen** (...)` tag and the two longer frozen-boundary paragraphs (`kettle-compiler-plugin`, `kettle-testkit`) and the `kettle-sbt-plugin` "Frozen boundary: not applicable" paragraph -- zero frozen-boundary language remains anywhere in the file.
- Stripped every `Phase N` citation and every `.planning/...` path reference from the sections this plan touched.
- Added a `kettle-util` section (first module section in the file) with a one-sentence responsibility and dependency rule only, grounded in the real `Nullable.kt`/`Reason.kt` source and `build.gradle.kts`.
- Added a `kettle-mill-plugin` section mirroring `kettle-sbt-plugin`'s depth, grounded in the real `build.mill`, `KettleModule.scala`, and `KettleClasspathOverride.scala` -- names the real published artifact id `kettle-mill-plugin_mill1_3`, the out-of-process `ConsumerMain` fork mechanism, and the local-only `build/kettle-test-repo` distribution gap.
- Replaced the closing "Not yet added" block: the now-false `kettle-mill-plugin` bullet is gone (it shipped in Phase 28); only the still-deferred scala-cli plugin/wrapper entry remains.

## Task Commits

Each task was committed atomically:

1. **Task 1: Correct the MODULES.md header block and delete all frozen-boundary language** - `7fced2af` (docs)
2. **Task 2: Add the kettle-util and kettle-mill-plugin sections and correct the closing "Not yet added" list** - `3cce08e9` (docs)

_Note: both commits use the `docs(42-01):` prefix per the plan's own commit-range convention for plan 42-04's discovery; the second commit's subject matches the plan's `<output>` instruction verbatim._

## Files Created/Modified
- `docs/MODULES.md` - Refreshed module inventory (10 -> 12 modules), corrected Gradle/native build split, zero frozen-boundary language, zero Phase-N citations, zero `.planning/` paths

## Decisions Made
- Left `DOCS-03` unticked in `.planning/REQUIREMENTS.md`, per this plan's explicit instruction reserving that bookkeeping call for plan 42-04 (CLOSING), after all three Phase 42 docs (`MODULES.md`, `ARCHITECTURE.md`, `USAGE.md`) land.
- Did not run `gsd-tools` state-mutating subcommands against `STATE.md`/`ROADMAP.md` for this repo -- per this project's own established, memory-recorded convention (the same command class has corrupted this repo's `STATE.md` frontmatter history block on three prior occasions). Updated both files by hand instead.

## Deviations from Plan

### Auto-fixed Issues

None -- no bugs, missing functionality, or blocking issues encountered. Content matched the plan's exact specified text in both tasks; all real-source grounding (`kettle-util`'s `Nullable.kt`/`Reason.kt`, `kettle-mill-plugin`'s `build.mill`/`KettleModule.scala`/`KettleClasspathOverride.scala`) was verified before writing and matched the plan's action text verbatim.

### Plan-verify sequencing note (not a deviation from the file's final content)

Task 1's own `<verify>` script asserts `grep -c 'Phase [0-9]' docs/MODULES.md` returns `0`, but two `Phase N` citations (in the "Not yet added" block's `kettle-mill-plugin`/scala-cli bullets) lived outside Task 1's stated edit scope -- removing them is explicitly Task 2's job (replacing that whole block). Ran Task 1's verify command for real after Task 2's edits also landed, confirming it passes in the file's final state; `git show 7fced2af --stat` confirms Task 1's own commit touched only the header block, the per-section `**Frozen**` tags, and the phase-citation edits its own `<action>` names -- no scope creep into Task 2's territory.

---

**Total deviations:** 0 auto-fixed
**Impact on plan:** None. Plan executed exactly as written; the note above documents a plan-authoring artifact (Task 1's verify script covering ground Task 2 alone edits) rather than any deviation in the actual file changes.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `docs/MODULES.md` is fully refreshed and ready to be cross-referenced by `docs/ARCHITECTURE.md` (plan 42-02) and `docs/USAGE.md` (plan 42-03), both of which this plan's header block already links to.
- Plan 42-04 (CLOSING) can proceed once 42-02 and 42-03 also land; it owns the DOCS-01/02/03 bookkeeping call across all three docs.
- No blockers.

---
*Phase: 42-core-docs-refresh-architecture-usage-modules*
*Completed: 2026-09-17*

## Self-Check: PASSED

- FOUND: `docs/MODULES.md`
- FOUND: `.planning/phases/42-core-docs-refresh-architecture-usage-modules/42-01-SUMMARY.md`
- FOUND commit: `7fced2af`
- FOUND commit: `3cce08e9`
