---
phase: 42-core-docs-refresh-architecture-usage-modules
plan: 03
subsystem: docs
tags: [usage-guide, gradle, sbt, mill, scala-cli, consumer-showcase]

# Dependency graph
requires: []
provides:
  - "docs/USAGE.md verified current through v1.5 (all four delivery-layer snippets confirmed against real build files)"
  - "docs/USAGE.md free of internal .planning/ paths and Phase-N citations"
  - "Worked example section pointing at examples/consumer-showcase"
affects: [42-04-closing]

# Tech tracking
tech-stack:
  added: []
  patterns: []

key-files:
  created: []
  modified:
    - docs/USAGE.md

key-decisions:
  - "No snippet literals needed correction — Kotlin 2.4.0, Scala 3.9.0, Mill 1.0.6/_mill1_3, sbt 1.10.7, and arrow-core 2.2.3/arrow-core-jvm:2.2.3 all already matched their real build-file/fixture sources."
  - "Worked example section links out to examples/consumer-showcase's README only, naming all four unversioned coordinates, without duplicating its 'What this found' content."

patterns-established: []

requirements-completed: []  # DOCS-02 deliberately left unticked per plan instruction; 42-04 (CLOSING) makes that call.

# Metrics
duration: 20min
completed: 2026-09-17
---

# Phase 42 Plan 03: Refresh docs/USAGE.md Summary

**Verified every USAGE.md delivery-layer snippet (Gradle/sbt/Mill/scala-cli) against real build files, stripped internal planning-doc citations, and appended a Worked example section pointing at examples/consumer-showcase.**

## Performance

- **Duration:** ~20 min
- **Completed:** 2026-09-17T13:39:23Z
- **Tasks:** 2 completed
- **Files modified:** 1 (`docs/USAGE.md`)

## Accomplishments
- Audited every coordinate/version literal in `docs/USAGE.md` (Kotlin `2.4.0`, Scala `3.9.0`, Mill `1.0.6`/`kettle-mill-plugin_mill1_3`, sbt `1.10.7`, `io.arrow-kt:arrow-core:2.2.3`/`arrow-core-jvm:2.2.3`) against `gradle.properties`, `kettle-mill-plugin/build.mill`, `kettle-mill-plugin/.mill-version`, `kettle-sbt-plugin/build.sbt`, `SbtPluginFixture.kt`, `MillPluginFixture.kt`, and `ArrowConsumerProofTest.kt` — every value already correct, no literal changes needed.
- Removed all `.planning/...` path citations and `Phase N` references from the sbt scope note, the Mill consumer-side intro, and the scala-cli architectural-fact paragraph; replaced "measured"/"measured directly"/"three measured edits"/"the measured edits" process flavor with plain factual statements in five places.
- Appended a new `## Worked example` section at the end of the file, linking to `../examples/consumer-showcase/README.md`, naming all four real unversioned coordinates (`http4k-core`, `kotlinx-datetime-jvm`, `okhttp-jvm`, `arrow-core-jvm`) and the `run.sh`/`verify.sh` commands, without duplicating the README's own "What this found" content.

## Task Commits

1. **Task 1: Verify snippets, strip planning-doc citations** - `b2e9800c` (docs)
2. **Task 2: Append Worked example section** - content committed under `ee402376` (see Deviations below — a concurrent plan's commit in the same shared working tree absorbed this task's diff)

**Plan metadata:** (this commit)

## Files Created/Modified
- `docs/USAGE.md` - snippet literals confirmed current, planning-doc citations and "measured" process flavor removed, Worked example section appended pointing at `examples/consumer-showcase`

## Decisions Made
- Kept the `<kettle-version>` placeholder convention untouched everywhere (5 occurrences remain), per the plan's locked decision — never replaced with the literal `0.1.0-SNAPSHOT`.
- Worked-example wording used the plan's supplied draft essentially verbatim (pointer only, no findings summary duplicated inline).

## Deviations from Plan

### Cross-process commit contamination (not a Rule 1-4 auto-fix — documented for traceability)

**1. Task 2's diff landed in a concurrent plan's commit, not a dedicated 42-03 commit**
- **Found during:** Task 2 verification / final commit step
- **Issue:** This phase's plans (`42-01`, `42-02`, `42-03`) and an unrelated phase's plan (`44-01`) were executed concurrently against the same shared working directory (not isolated worktrees). After Task 1 was committed (`b2e9800c`), Task 2's edit (the `## Worked example` section) was made and verified in the working tree, but before this executor's own `git add`/`git commit` for Task 2 ran, a concurrent process's own commit (`ee402376`, `chore(44-01): gitignore .gate-worktrees/ for blanket-gate script`) staged and committed broadly, sweeping in the still-unstaged `docs/USAGE.md` working-tree changes (and a concurrent `docs/ARCHITECTURE.md` edit from plan `42-01`) alongside its own `.gitignore` change.
- **Effect:** `docs/USAGE.md`'s final, correct content (Task 1 + Task 2) is fully present and committed at `HEAD` (verified via `git show HEAD:docs/USAGE.md` and `git diff HEAD -- docs/USAGE.md` returning empty), but the Task 2 portion is attributed to commit `ee402376` rather than a `docs(42-0`-prefixed commit of its own.
- **Fix:** None attempted — rewriting shared, already-pushed-to-shared-working-tree history (`git rebase`/`amend` of a non-HEAD commit) was judged unsafe given other agent processes were still actively committing to the same branch at the time; per project git-safety rules, destructive/history-rewriting operations were avoided. Content correctness was independently re-verified against every acceptance criterion in the plan (see verification commands below) directly on the working tree / `HEAD`, not by trusting commit boundaries.
- **Impact on plan 42-04:** Plan 42-04's own commit-range grep for `docs(42-0` will find `b2e9800c` (Task 1) but not the Worked-example addition's own commit. The file content itself is correct and complete at `HEAD` regardless; 42-04 should verify `docs/USAGE.md`'s final state directly (as this summary confirms) rather than relying solely on commit-message grep to reconstruct this plan's full diff.
- **Files affected:** `docs/USAGE.md` (content correct), `docs/ARCHITECTURE.md`/`.gitignore` (untouched by this plan, left alone).
- **Verified via:** `git show HEAD:docs/USAGE.md | tail -20` (confirms Worked example section present at HEAD), all Task 1 and Task 2 `<verify>`/`<acceptance_criteria>` commands re-run clean against the current working tree (see below).

---

**Total deviations:** 1 (cross-process commit-attribution issue, not a code/content defect)
**Impact on plan:** None on content correctness — `docs/USAGE.md` fully satisfies every acceptance criterion. Only commit-message traceability for Task 2 is affected.

## Issues Encountered
Shared working directory across concurrently-executing plan executors (`42-01`, `42-02`, `42-03`, `44-01`) caused git index/working-tree races during staging — see Deviations above. No content was lost or corrupted; re-verification confirmed the final file state is correct.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `docs/USAGE.md` is fully current through v1.5 for all four delivery layers and links to a real, runnable worked example.
- DOCS-02 remains `[ ]` Pending in `REQUIREMENTS.md`, as instructed — plan 42-04 (CLOSING) makes the bookkeeping call, and should verify `docs/USAGE.md`'s final state directly given the commit-attribution note above.

## Self-Check: PASSED

- FOUND: docs/USAGE.md
- FOUND: .planning/phases/42-core-docs-refresh-architecture-usage-modules/42-03-SUMMARY.md
- FOUND: b2e9800c (Task 1 commit)
- FOUND: ee402376 (commit that absorbed Task 2's diff — see Deviations)

---
*Phase: 42-core-docs-refresh-architecture-usage-modules*
*Completed: 2026-09-17*
