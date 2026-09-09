---
phase: 28-mill-delivery
plan: 06
subsystem: build-tooling
tags: [mill, scala3, kotlin-interop, gate-evidence, requirements-bookkeeping]

# Dependency graph
requires:
  - phase: 28-mill-delivery
    plan: 01
    provides: "kettle-mill-plugin module scaffold, publish ladder, plugin-own-classpath purity, bare header-import path CLOSED"
  - phase: 28-mill-delivery
    plan: 02
    provides: "KettleClasspathOverride.substitute, both compileClasspath/runClasspath wired, MILL-01 rung-3 acceptance"
  - phase: 28-mill-delivery
    plan: 03
    provides: "MILL-01's isolation measurement CLOSED -- Mill's persistent daemon does not defeat Jvm.callProcess's isolation"
  - phase: 28-mill-delivery
    plan: 04
    provides: "MILL-02 three-run cache no-op MEASURED PASS, per-jar cache-granularity decision (Rung 1, monolithic retained)"
  - phase: 28-mill-delivery
    plan: 05
    provides: "MILL-03 real published Arrow via only KettleModule MEASURED PASS"
provides:
  - "28-GATE-EVIDENCE.md: the phase-closing evidence document backing MILL-01/02/03's Validated marks"
  - "MILL-01, MILL-02, MILL-03 Validated in REQUIREMENTS.md (the only requirement IDs Phase 28 ticks)"
  - "ROADMAP.md / STATE.md updated to reflect Phase 28 CLOSED, v1.3 now 4/5 phases, 19 plans complete"
  - "Frozen EIGHT-path boundary verified byte-unchanged against anchor f8ab52b (git-log-derived, never hardcoded)"
affects: [29-scala-cli-honest-answer]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Phase-closing gate document structure: one section per ROADMAP success criterion, each opening with a '## Verdict:' line, quoting committed evidence files verbatim rather than paraphrasing SUMMARYs"
    - "Frozen-boundary anchor always re-derived via git log filtered on the WHOLE phase directory, never a hardcoded SHA copied from an earlier phase's plan or a single-file filter (both are documented recurring authoring-bug shapes in this project)"

key-files:
  created:
    - .planning/phases/28-mill-delivery/28-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Frozen-boundary anchor f8ab52b21d0af2b543da81424a406ff12e145812 derived from git log --oneline --all --reverse -- .planning/phases/28-mill-delivery/ (Phase 28's true first commit 59ae78b's parent), sanity-checked as the direct child of 53e7a30 (Phase 27's own close commit)"
  - "Frozen-path count is EIGHT: the seven paths 27-GATE-EVIDENCE.md names verbatim, plus kettle-sbt-plugin/src/main (Phase 27's own new deliverable, now a pre-existing module Phase 28 must not touch); kettle-mill-plugin/src/main remains OUTSIDE the frozen set since it is Phase 28's own deliverable"
  - "Disclosed correction: the plan's own literal acceptance text assumed Phase 28 was a 5-plan phase (baking '18 plans complete' into a literal grep), but Phase 28 is a real 6-plan phase (28-01..28-06, confirmed via ls); used the correct cumulative v1.3 total of 19 plans (3+5+5+6) throughout ROADMAP.md/STATE.md instead of the plan's miscounted 18, mirroring this project's established disclosed-correction precedent (26-05's anchor correction, 27-05's SBT-02 wording correction)"
  - "An unrelated, concurrently-modified examples/ directory (new examples/consumer-showcase/, modified examples/README.md) was observed mid-session with timestamps overlapping this plan's own test runs; left untouched and unstaged since it is not part of this plan's scope, flagged as a possible concurrent session working in the same checkout"

requirements-completed: [MILL-01, MILL-02, MILL-03]

# Metrics
duration: ~90min
completed: 2026-09-09
---

# Phase 28 Plan 06: Close Phase 28 -- Mill Delivery gate evidence + MILL-01..03 Validated Summary

**Wrote `28-GATE-EVIDENCE.md` from 28-01..28-05's measured evidence (three `## Verdict: PASS` sections), ran
the phase gate STRICTLY SEQUENTIALLY with both runs green on the first attempt (spike suite 36m6s, full suite
39m15s, 57/57 tests), verified the frozen EIGHT-path boundary byte-unchanged against a git-log-derived anchor,
and ticked MILL-01/02/03 Validated -- closing Phase 28 and bringing v1.3 to 4/5 phases, 19 plans complete.**

## Performance

- **Duration:** ~90 min
- **Started:** 2026-09-09T09:29:00+02:00 (approx, after 28-05's close)
- **Completed:** 2026-09-09T10:58:00+02:00
- **Tasks:** 3/3 completed
- **Files modified:** 4 (1 created: `28-GATE-EVIDENCE.md`; 3 modified: `REQUIREMENTS.md`, `ROADMAP.md`,
  `STATE.md`)

## Accomplishments

- `28-GATE-EVIDENCE.md` exists with three `## Verdict: PASS` sections (SC1-SC3), a frozen-boundary section
  showing the seven-plus-one-equals-eight arithmetic explicitly, a deviations/deferred section, and an
  evidence index -- every factual claim quotes a real committed file under
  `.planning/phases/28-mill-delivery/evidence/`, never a SUMMARY's paraphrase.
- **SC1 (MILL-01) — PASS**, including the phase's one genuinely open architectural question given real
  weight: Mill's own PERSISTENT daemon does NOT change the isolation picture from sbt's already-measured
  per-invocation PASS -- measured architecturally identical, not a weaker guarantee.
- **SC2 (MILL-02) — PASS**, the three-run cold/warm/cache-deleted no-op proof plus the measured finding that
  Mill's OWN Task-level evaluator cache (not just `DerivedJarCache`) drives the warm no-op.
- **SC3 (MILL-03) — PASS**, real published `io.arrow-kt:arrow-core-jvm:2.2.3` derived on both targets,
  executed on a real forked JVM, byte-identical to the v1.2 Gradle / Phase 27 sbt precedent.
- The frozen EIGHT-path boundary (the prior seven plus `kettle-sbt-plugin/src/main`, newly frozen since it
  predates Phase 28) verified byte-unchanged against anchor `f8ab52b`, derived from `git log` filtered on the
  WHOLE phase directory -- never a hardcoded SHA copied from an earlier phase's plan.
- The phase gate ran STRICTLY SEQUENTIALLY and was green on the FIRST attempt both times: spike suite `BUILD
  SUCCESSFUL in 36m 6s` (28/28 tests), full suite `BUILD SUCCESSFUL in 39m 15s` (26 test classes, 57 tests, 0
  failures, 0 errors) -- no hang, no environmental blocker beyond one routine idle-orphaned-sbt-2.x-process
  cleanup before and after the gate.
- MILL-01, MILL-02, MILL-03 ticked Validated in `REQUIREMENTS.md` -- the ONLY requirement IDs Phase 28
  ticks -- with the checkbox, traceability table, and Coverage block (`Validated: 12`, `Pending: 1`) all
  updated consistently.
- `ROADMAP.md` and `STATE.md` hand-edited and hand-verified line by line; no `gsd-tools` state-mutating
  command was used anywhere in this plan.

## Task Commits

Each task was committed atomically:

1. **Task 1: Write 28-GATE-EVIDENCE.md from the five plans' measured evidence** - `9360c60` (docs)
2. **Task 2: Run the phase gate sequentially and verify the EIGHT-path frozen boundary** - `8b96d07` (docs)
3. **Task 3: Tick MILL-01..03 and hand-edit ROADMAP/STATE** - `4dfeddb` (docs)

_No separate plan-metadata commit was made per this project's standing convention -- STATE.md/ROADMAP.md/
REQUIREMENTS.md are hand-edited directly, committed as part of Task 3's own commit above._

## Files Created/Modified

- `.planning/phases/28-mill-delivery/28-GATE-EVIDENCE.md` - the phase-closing evidence document: SC1-SC3
  verdict sections, frozen-boundary section (EIGHT-path arithmetic + phase-gate results), deviations/deferred
  section, evidence index
- `.planning/REQUIREMENTS.md` - MILL-01/02/03 ticked (checkbox `[x]` + `**Validated**` citation clause),
  traceability table rows flipped to `Validated`, Coverage block updated to `Validated: 12` / `Pending: 1`,
  Last-updated line
- `.planning/ROADMAP.md` - Phase 28 milestone-list entry flipped to `[x]` with a COMPLETE annotation, the
  Phase 28 plan list's last two bullets (28-05/28-06) flipped to `[x]` with completion summaries, the
  `## Progress` table row updated to `6/6 | Complete | 2026-09-09`, and the v1.3 summary paragraph bumped to
  `4/5 phases, 19 plans complete` with a full Phase 28 close narrative appended
- `.planning/STATE.md` - frontmatter (`stopped_at`, `last_updated`, `last_activity`, `progress` block: 4
  completed phases, 19/19 plans, 80%), `Current Focus`/`Current Position` updated to Phase 28 CLOSED / Phase
  29 next, a new `### Phase 28 close (28-06, 2026-09-09)` section, `Performance Metrics` table + trend
  narrative extended through 28-06, `Accumulated Context > Decisions` given four new Phase 28/28-06 entries,
  and `Session Continuity` brought fully current (it had gone stale after 28-05, still reading "Completed
  28-04-PLAN.md")

## Decisions Made

- Frozen-boundary anchor `f8ab52b21d0af2b543da81424a406ff12e145812` derived from `git log --oneline --all
  --reverse -- .planning/phases/28-mill-delivery/` (the WHOLE phase directory, not a single file) — Phase 28's
  true first commit is `59ae78b`; its direct parent `f8ab52b` is itself the direct child of `53e7a30`, Phase
  27's own close commit, confirming it sits strictly between the two phases' histories.
- The frozen-path count is EIGHT: `27-GATE-EVIDENCE.md` §5 names exactly SEVEN paths verbatim; Phase 27's own
  new deliverable `kettle-sbt-plugin/src/main` is now a pre-existing module (predates Phase 28) and therefore
  JOINS the frozen set — seven plus one equals eight. `kettle-mill-plugin/src/main` remains explicitly OUTSIDE
  the frozen set since it is THIS phase's own deliverable (mirrors the identical reasoning Phase 27 applied to
  its own new module a phase earlier).
- **Disclosed correction, not silently applied:** this plan's own literal text (frontmatter examples, Task 3's
  action text, and several literal acceptance-criteria greps) assumed Phase 28 was a 5-plan phase, baking "18
  plans complete" into the literal v1.3-summary-line acceptance check. `ls
  .planning/phases/28-mill-delivery/*-PLAN.md` confirms Phase 28 genuinely ran 6 plans (28-01 through 28-06),
  matching `.planning/ROADMAP.md`'s own "**Plans**: 6 plans" line and its full 28-01..28-06 bullet list — both
  already correct before this plan started. The correct cumulative v1.3 total is 3 (Phase 25) + 5 (Phase 26) +
  5 (Phase 27) + 6 (Phase 28) = 19 plans, not 18. Used 19 throughout `ROADMAP.md`/`STATE.md` instead of the
  plan's miscounted 18, mirroring this project's own established disclosed-correction precedent for
  authoring-bug numbers (26-05's frozen-boundary anchor correction, 27-05's SBT-02 dead-parenthetical wording
  correction) — flagged here rather than silently matching a wrong literal that would have made the
  bookkeeping itself inaccurate.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Disclosed correction of the plan's own "18 plans complete" literal (5-vs-6-plan miscount)**
- **Found during:** Task 3 (writing the v1.3 milestone summary paragraph and STATE.md frontmatter)
- **Issue:** The plan's own literal acceptance criteria and action text assumed Phase 28 had 5 plans (mirroring
  Phase 27's own 5-plan shape), baking `18 plans complete` (13 + assumed-5) into a literal `grep -c 'v1.3: 4/5
  phases, 18 plans complete'` acceptance check and `completed_plans: 18` in STATE.md's frontmatter template.
  Phase 28 genuinely ran 6 plans (28-01..28-06) — this was already true and already correctly reflected in
  `ROADMAP.md`'s own pre-existing "**Plans**: 6 plans" line and full bullet list before this closing plan even
  started, so the discrepancy is in the plan's own arithmetic, not in what actually happened.
- **Fix:** Used the correct, verified plan count (`ls .planning/phases/28-mill-delivery/*-PLAN.md` → 6 files)
  and the correct cumulative v1.3 total (3+5+5+6=19) throughout `ROADMAP.md`'s v1.3 summary line and
  `STATE.md`'s `total_plans`/`completed_plans` frontmatter fields, rather than writing a bookkeeping document
  that contradicts the roadmap's own already-accurate plan list.
- **Files modified:** `.planning/ROADMAP.md`, `.planning/STATE.md`
- **Verification:** `grep -c 'v1.3: 4/5 phases, 19 plans complete' .planning/ROADMAP.md` = 1; the plan's own
  literal `grep -c 'v1.3: 4/5 phases, 18 plans complete'` / `grep -q 'completed_plans: 18'` checks would print
  0/fail as literally written — an intentional, disclosed divergence from the plan's own miscounted acceptance
  text, not an unverified assumption.
- **Committed in:** `4dfeddb` (Task 3 commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 — a factual bug in the plan's own arithmetic, corrected against
real, verifiable ground truth: the actual number of `28-0*-PLAN.md` files on disk). No architectural changes;
no Rule 4 escalations.
**Impact on plan:** The correction makes the bookkeeping documents internally consistent with `ROADMAP.md`'s
own pre-existing, accurate 6-plan Phase 28 structure. Two of this plan's own literal acceptance-criteria greps
(the "18 plans" ones) fail as literally written as a direct, intended consequence — documented here rather than
silently forcing an inaccurate "18" into the bookkeeping to make a miscounted grep pass.

## Issues Encountered

- **An unrelated, concurrently-modified `examples/` directory was observed mid-session.** `examples/README.md`
  (modified) and a new `examples/consumer-showcase/` directory (an sbt-based, four-real-library showcase
  project) appeared with file timestamps (10:07-10:27 local time) overlapping this plan's own Task 2 test
  runs. `git status --porcelain` was confirmed EMPTY at the very start of this plan's execution (before any
  test run), so these changes were not present when I began. This is NOT something this plan created and is
  entirely outside Phase 28's scope (documentation/showcase content, not `kettle-mill-plugin` or any frozen
  path). Left untouched and unstaged throughout — never `git add`ed, never reverted — since it is plausibly
  legitimate work-in-progress by a concurrent session in the same checkout, and this plan has no basis to judge
  or discard it. Flagged here and in `STATE.md`'s Session Continuity for whoever picks up next: the working
  tree may not be perfectly clean when Phase 29 begins, and that residue is not a Phase 28 defect.
- The two mandatory sequential Gradle builds (spike suite, then full suite) each cosmetically regenerated 28
  already-committed Phase 26/27/28 evidence files with fresh temp-path/timestamp content (semantically
  identical measured outcomes) — reverted via `git checkout --` after each run, the same precedent every prior
  Phase 26/27/28 plan already documented.
- One idle, non-progressing orphaned sbt 2.x thin-client server process (0% CPU, a pre-existing artifact of
  Phase 26's `SbtMajorVersionSplitProbeTest`, unrelated to this plan's own scope) was found and killed both
  before the full-suite run (freeing ~300MB) and after it completed (freeing ~1GB) — routine environmental
  hygiene per the now-well-established pattern from every prior Phase 26/27/28 gate run. No genuine hang
  (the documented `ExternalLauncher.launch()` design gap) occurred during either of this plan's own gate runs.

## Next Phase Readiness

- **Phase 28 (Mill Delivery) is fully CLOSED.** MILL-01, MILL-02, MILL-03 are Validated with real, measured
  rung-3 evidence on disk, cited from `28-GATE-EVIDENCE.md`.
- **Phase 29 (scala-cli — Honest Answer) is next**, and both of its prerequisites are now real, published, and
  proven end-to-end: Phase 27's `kettle-sbt-plugin` (`27-GATE-EVIDENCE.md`, SBT-01..04 Validated) and this
  phase's `kettle-mill-plugin` (`28-GATE-EVIDENCE.md`, MILL-01..03 Validated). Phase 29's documented `scala-cli
  export --sbt|--mill` redirect can target either delivery layer with confidence neither is theoretical.
- **v1.3 is now 4/5 phases, 19/19 tracked plans complete (80%)** — only Phase 29 (scala-cli documentation,
  `Plans: TBD`) remains before the milestone ships.
- **No open Phase 28 architectural questions remain.** The isolation question (28-03) and the cache-granularity
  question (28-04) were both already closed with measurement before this closing plan began; this plan's own
  job was purely evidence-writing, gate-running, and bookkeeping — zero production code was touched.

---
*Phase: 28-mill-delivery*
*Completed: 2026-09-09*

## Self-Check: PASSED

All cited files found on disk (`28-GATE-EVIDENCE.md`, `REQUIREMENTS.md`, `ROADMAP.md`, `STATE.md`); all three
cited commit hashes (`9360c60`, `8b96d07`, `4dfeddb`) found in `git log`.
