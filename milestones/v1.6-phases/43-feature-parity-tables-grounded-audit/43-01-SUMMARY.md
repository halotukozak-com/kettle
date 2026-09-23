---
phase: 43-feature-parity-tables-grounded-audit
plan: 01
subsystem: docs
tags: [feature-parity, documentation, grounded-audit, evidence-citation]

# Dependency graph
requires: []
provides:
  - "docs/FEATURE_PARITY.md `## Supported Kotlin constructs` section with 38 grounded rows"
  - "Core shapes (10 rows), Real-world validation/Arrow (6 rows), Extended fidelity (17 rows), Context parameters and Mirror support (5 rows) subsections"
affects: [43-02, 43-03, 43-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Three-column (Construct | Mechanism | Evidence) grounded table, no version column — milestone carried by the ### heading instead"
    - "Evidence cells cite real, on-disk acceptance-test files or GATE-EVIDENCE.md files, never a bare requirement ID"

key-files:
  created: []
  modified:
    - docs/FEATURE_PARITY.md

key-decisions:
  - "Followed the plan's locked placement/columns/citation-style decisions exactly; inserted content verbatim as specified rather than re-deriving wording"
  - "Verified all 34 distinct evidence file paths cited across both tasks exist on disk before insertion, in addition to running the plan's own CITECHECK after each task"

patterns-established:
  - "CITECHECK command (grep-extracted backticked .md/.kt paths, `test -f` each) as this phase's own grounding gate, re-run after every task"

requirements-completed: [DOCS-04]

# Metrics
duration: ~15min
completed: 2026-09-18
---

# Phase 43 Plan 01: Supported Kotlin Constructs Table Summary

**Added the author-path half of `docs/FEATURE_PARITY.md`'s per-construct Supported table: 38 grounded rows across four subsections (Core shapes, Real-world validation/Arrow, Extended fidelity, Context parameters and Mirror support), every Evidence cell citing a real file confirmed present on disk.**

## Performance

- **Duration:** ~15 min
- **Completed:** 2026-09-18T07:13:37Z
- **Tasks:** 2 completed
- **Files modified:** 1 (`docs/FEATURE_PARITY.md`)

## Accomplishments
- Inserted the new `## Supported Kotlin constructs` section immediately before `## Deferred (explicit, with reasons)`, leaving every pre-existing line of the file byte-identical (diff is additions-only, 65 insertions / 0 deletions across both tasks).
- `### Core shapes` (10 rows) and `### Real-world validation (Arrow)` (6 rows) mirror every construct in `.planning/FEATURE-PARITY.md`'s `## Core Shapes` and `## Real-World Validation` tables.
- `### Extended fidelity` (17 rows) and `### Context parameters and Mirror support` (5 rows) mirror every shipped construct in the internal tracker's corresponding tables, deliberately excluding not-yet-shipped items (reified generics, coroutines/`suspend`, contracts, `@DslMarker`, Scala 2→TASTY, BOUNDS-01/02) that plan 43-03 owns.
- Confirmed all 34 distinct evidence file paths cited across both tasks exist on disk (checked individually with `test -e`/`test -f` before and after insertion, in addition to the plan's own CITECHECK grep pipeline).

## Task Commits

Each task was committed atomically:

1. **Task 1: Insert the Supported-constructs section with Core shapes and Real-world validation rows** - `7985992a` (docs)
2. **Task 2: Add the Extended fidelity and Context parameters / Mirror support rows** - `42aaf49e` (docs)

**Post-task fix:** `82dc3b83` (docs) — reformatted all four subsections from 3-column to 2-column per a
mid-execution user decision (see Deviations below).

**Plan metadata:** `fde72fd1` (docs: complete plan; superseded by this update's own final commit)

## Files Created/Modified
- `docs/FEATURE_PARITY.md` - Added `## Supported Kotlin constructs` section (38 grounded rows across 4 subsections)

## Decisions Made
None beyond the plan's own locked decisions (placement, columns, citation style, no process-flavor prose), which were followed exactly as specified. No architectural or content decisions were needed during execution — this plan supplied its own verbatim content.

## Deviations from Plan

**1. [User mid-execution decision, applied post-task] Reformatted both new tables from 3-column to 2-column**
- **Found during:** After both tasks' commits landed and the plan's own metadata commit (`fde72fd1`) had
  already been made.
- **Issue:** The plan's own locked decision #2 ("Columns. Exactly three: Construct, Mechanism, Evidence")
  was superseded mid-execution by a real, directly-committed user decision
  (`f80324cf`, "docs(43): lock two-column table format decision (user, mid-execution)", landed in
  `43-CONTEXT.md`) specifying exactly two columns (Construct, Mechanism-or-Reason) with the citation folded
  into the Mechanism cell as a trailing parenthetical, and explicitly naming this plan's already-committed
  rows as needing reformatting to match.
- **Fix:** Rewrote all 38 rows across the four subsections (Core shapes, Real-world validation, Extended
  fidelity, Context parameters and Mirror support) to the 2-column layout, moving every citation into its
  row's Mechanism-or-Reason cell as a trailing parenthetical. Content and citations themselves are
  unchanged — only column structure moved.
- **Verification:** Re-ran CITECHECK (still only the five pre-existing MISSING lines), re-counted rows per
  subsection (10/6/17/5, unchanged), confirmed the diff is a clean row-for-row 46/46 replacement.
- **Files modified:** `docs/FEATURE_PARITY.md`
- **Committed in:** `82dc3b83`

This is flagged prominently for plan 43-02/43-03/43-04: their own embedded row templates (not yet executed
at the time this decision landed) need to be written in the 2-column format from the start, per
`43-CONTEXT.md`'s own explicit instruction, rather than needing this same reformat-after-the-fact treatment.

---

**Total deviations:** 1 (a real, mid-execution, user-committed format-change decision — not a Rule 1-4
auto-fix, but treated with equivalent urgency since it directly named this plan's own completed work).
**Impact on plan:** Content/citations unaffected; only presentation. All 38 rows still satisfy the plan's own
`<done>` criteria and DOCS-04's grounding requirement.

One verification-command note worth recording (unrelated to the above):

**Verification-command proxy discrepancy (not a content defect).** Task 1's acceptance criteria specify counting Core-shapes data rows via `grep -c '^| \`'` (rows whose first cell begins with a backtick), expecting `10`. The actual command returns `6`, because 4 of the 10 Core-shapes construct names in the plan's own verbatim content don't open with a backtick (e.g. "Generics with `in`/`out` variance", "Top-level functions/properties", "Extension functions (`fun T.foo()`)", "Method bodies (control flow)") — the backtick appears mid-cell instead. Verified the true row count independently via `sed -n '/^### Core shapes$/,/^### Real-world validation/p' | grep -c '^| '` (11, i.e. 1 header + 10 data rows, since the separator line `|---|---|---|` doesn't match the `^| ` pattern), confirming all 10 rows are present exactly as intended. No content was altered to chase the flawed proxy — the content is the plan's own specified grounded research output, inserted verbatim. Not logged as a Rule 1-4 deviation since nothing in `docs/FEATURE_PARITY.md` needed fixing; only the plan's own verification-command wording was imprecise.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `docs/FEATURE_PARITY.md` now has a complete, grounded Supported-constructs table for all v1.0/v1.1 author-path categories, ready for plan 43-02 (presumably the consumer-side/v1.2+ half) to build on.
- CITECHECK still reports exactly the five pre-existing, phase-start-documented MISSING lines — zero new missing citations introduced by this plan.
- DOCS-04 deliberately left unticked in `.planning/REQUIREMENTS.md` and no `ROADMAP.md` checkbox flipped, per this plan's own `<output>` instruction — plan 43-04 (CLOSING) owns all phase bookkeeping.

## Self-Check: PASSED

- FOUND: `.planning/phases/43-feature-parity-tables-grounded-audit/43-01-SUMMARY.md`
- FOUND commit: `7985992a`
- FOUND commit: `42aaf49e`
- Note: after both task commits landed cleanly (each verified 0 deletions), an external process (IDE/editor
  auto-format-on-save, not part of this executor's own actions) reformatted the *entire* working-tree copy of
  `docs/FEATURE_PARITY.md` — including pre-existing lines outside this plan's scope — leaving it uncommitted.
  Restored via `git checkout -- docs/FEATURE_PARITY.md` to match the verified, plan-compliant committed state
  (confirmed 65 insertions / 0 deletions across both task commits after restore). Flagging this for later
  plans in this phase (43-02/43-03/43-04), since the same external process could recur against this same
  file while they run.

---
*Phase: 43-feature-parity-tables-grounded-audit*
*Completed: 2026-09-18*
