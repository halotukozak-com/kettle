---
phase: 41-milestone-acceptance-consumer-showcase-rewrite
plan: 05
subsystem: testing
tags: [gate-evidence, blanket-gate, milestone-closing, requirements-bookkeeping, frozen-boundary]

# Dependency graph
requires:
  - phase: 41-04-milestone-acceptance-consumer-showcase-rewrite
    provides: "both matrix-leg verify.sh transcripts (evidence/41-04-verify-scala-3.3.8.txt, evidence/41-04-verify-scala-3.9.0.txt) this plan's SC1-SC5 gate-evidence quotes cite verbatim"
provides:
  - "41-GATE-EVIDENCE.md: five ## SCn sections (SC1/SC2/SC3 PASS, SC4/SC5 PARTIAL), each with Before/After/Measured/Absence-proof subsections quoting committed evidence verbatim, plus Frozen boundary / Blanket gate / New findings / Bookkeeping call sections"
  - "evidence/41-05-blanket-gate-scala-default.txt and evidence/41-05-blanket-gate-scala-3.3.8.txt: the v1.5 milestone-end full blanket both-legs engine gate, twice deferred (Phase 39, Phase 40), finally run for real -- 268 classes/1800 tests/0 failures/0 errors both legs"
  - "evidence/41-05-frozen-boundary.txt: commit-attributed proof (git diff --name-only against the phase's pre-first-commit anchor) that exactly one src/main file changed across all five plans -- examples/consumer-showcase's own Main.scala, zero Kettle engine src/main files"
  - "REQUIREMENTS.md's EXAMPLE-02 given its final, measured disposition: left [ ]/Pending, 3/5 criteria PASS not 5/5"
  - "ROADMAP.md's Phase 41 section closed out (5/5 plans, both blanket-gate deferral notes amended to record discharge, a new v1.5 milestone-completion readiness paragraph naming two NEW engine findings for future routing)"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Milestone-end blanket gate: 8 module commands + root check, per Scala matrix leg, strictly sequential with --rerun-tasks, reused verbatim from 38-06-PLAN.md's own shape"
    - "Resuming a long-running, interruption-prone plan by re-verifying the last-confirmed step (via fresh JUnit-XML re-parse / git status) rather than restarting from scratch"

key-files:
  created:
    - .planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-GATE-EVIDENCE.md
    - .planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-05-blanket-gate-scala-default.txt
    - .planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-05-blanket-gate-scala-3.3.8.txt
    - .planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-05-frozen-boundary.txt
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "EXAMPLE-02 left [ ]/Pending, not ticked: 41-GATE-EVIDENCE.md renders exactly 3 of 5 ROADMAP success criteria PASS (SC1, SC2, SC3); SC4 and SC5 both render PARTIAL against real, precisely root-caused blockers. Per this plan's own non-negotiable instruction and plan 40-07's own precedent (VARARG-01), a criterion short of all-five-PASS never rounds up to a tick."
  - "SC4 PARTIAL: the ROADMAP-literal Clock.System.now().toLocalDateTime(zone) shape stays unreachable -- a real, still-open dotc cross-facade collision between LocalDateTimeKt$package and TimeZoneKt$package, confirmed present by 41-01's own Wave-0 spike, not a new finding. A substituted describeClockPath() fragment separately demonstrates the real, already-Validated DEFAULTBRIDGE-01 mechanism instead."
  - "SC5 PARTIAL: real Query.string() lens is constructed and independently proven (lensProof), but Path.of(...)'s own CONSTRUCTION throws a NEW NoSuchMethodError at real JVM execution (never before measured at execution time), and Body.auto()/Jackson.json() stay permanently blocked by Kotlin's reified-generics boundary plus a second, independent json(WsMessage$Companion) any-overload-completion crash."
  - "Two NEW engine findings named explicitly in 41-GATE-EVIDENCE.md's own 'New findings' section rather than absorbed into SC5's narrative: Path$.of(...)'s NoSuchMethodError (a companion-backing-family defect, recommend folding into a future companion-backing hardening pass), and the json(WsMessage$Companion) completion crash (a new manifestation of the already-tracked okio.ByteString mechanism, recommend routing together into a future incompletely-derived-surface hardening pass). Neither assigned to a phase -- naming and recommending is this plan's remit, deciding is the user's."
  - "The recurring stale kettle.*Evidence.dir regeneration hazard (first logged Phase 37-03) recurred again during this plan's own resumed gradle runs, regenerating 11+ historical evidence files under OTHER closed phases' own evidence/ directories with today's post-fix output. Caught before committing each time and reverted via git checkout --, confirmed via git status --porcelain clean except this plan's own new files. Not fixed by this plan (out of its own frozen boundary) -- surfaced separately to the user as a candidate for a future test-suite-speed phase."

patterns-established: []

requirements-completed: []

# Metrics
duration: "wall-clock ~3h40min (09:23-13:01), spanning multiple session interruptions/resumes during the long-running blanket gate; active work considerably less"
completed: 2026-09-17
---

# Phase 41 Plan 05: CLOSING -- Milestone-End Blanket Gate + Gate Evidence + EXAMPLE-02 Bookkeeping Summary

**The twice-deferred v1.5 milestone-end full blanket both-legs engine gate finally ran for real and green (268c/1800t/0f both legs), `41-GATE-EVIDENCE.md` renders 3/5 ROADMAP success criteria PASS and 2/5 honestly PARTIAL against real, precisely root-caused blockers, EXAMPLE-02 stays Pending per that measurement, and two NEW engine findings are named and routed forward rather than silently absorbed -- Phase 41 is CLOSED and v1.5 (Engine Gap Closure) is now fully executed, all 7 phases, 39/39 plans.**

## Performance

- **Duration:** wall-clock ~3h40min (09:23-13:01), spanning multiple session interruptions/resumes
- **Started:** 2026-09-17T09:23:00+02:00 (immediately after plan 41-04)
- **Completed:** 2026-09-17T13:01:00+02:00
- **Tasks:** 3
- **Files modified:** 4 created (gate evidence + 3 evidence transcripts), 3 modified (REQUIREMENTS.md, ROADMAP.md, STATE.md)

## Accomplishments

- Ran the v1.5 milestone-end full blanket both-legs engine gate for real, discharging the deferral Phase 39 and Phase 40 both recorded: 16 sequential `./gradlew` invocations (8 module commands + root `check`, per Scala matrix leg) all `BUILD SUCCESSFUL`, 268 classes / 1800 tests / 0 failures / 0 errors on both legs, the 3.3.8 leg's 3 pre-existing version-gated skips matching Phase 37's own recorded baseline by test class and method name exactly.
- Proved the phase's own frozen boundary by commit attribution: across all five of this phase's plans, exactly one `src/main` file changed (`examples/consumer-showcase/src/main/scala/Main.scala`) -- zero Kettle engine `src/main` files, confirmed via `git diff --name-only` against the commit immediately preceding this phase's first commit.
- Wrote `41-GATE-EVIDENCE.md`: five `## SCn` sections, each quoting a Before/After/Measured/Absence-proof set of committed evidence verbatim -- SC1/SC2/SC3 render `## Verdict: PASS`, SC4/SC5 render `## Verdict: PARTIAL` -- plus `## Frozen boundary`, `## Blanket gate`, `## New findings` (both NEW findings named explicitly), and `## Bookkeeping call` sections.
- Made the measured EXAMPLE-02 bookkeeping call: left `[ ]`/Pending in `REQUIREMENTS.md` (3/5 PASS, not 5/5), with a dated paragraph naming exactly which criteria passed and precisely root-causing the two that did not -- per plan 40-07's own established precedent for an honest non-tick.
- Closed out `ROADMAP.md`'s Phase 41 section: all five `41-0n-PLAN.md` checkboxes ticked with measured-outcome clauses, the Progress table row flipped to `5/5 | Complete`, both prior blanket-gate deferral notes (Phase 39's, Phase 40's) amended in place to record the discharge without rewriting the original deferral text, and a new `**v1.5 milestone-completion readiness**` paragraph naming both NEW engine findings with a recommendation for future routing (not a decision -- that's the user's own call).

## Task Commits

1. **Task 1: Run the deferred v1.5 milestone-end full blanket both-legs engine gate, and prove the frozen boundary by commit attribution** - `3e521b09` (feat)
2. **Task 2: Write 41-GATE-EVIDENCE.md** - `788f3aac` (docs)
3. **Task 3: Make the measured EXAMPLE-02 bookkeeping call and update ROADMAP/STATE with v1.5's milestone-completion readiness** - `a4a9db8f` (docs)

_Note: this plan's execution spanned multiple session interruptions during the long-running (16-invocation) blanket gate. Each resume re-verified the last-confirmed step (via fresh JUnit-XML re-parsing or `git status`/`git diff` inspection) before continuing, rather than trusting or blindly re-running a possibly-half-finished prior invocation._

## Files Created/Modified

- `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-GATE-EVIDENCE.md` - the phase's own SC-by-SC verdict document
- `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-05-blanket-gate-scala-default.txt` - default (3.9.0-resolved) leg's full 8-command transcript
- `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-05-blanket-gate-scala-3.3.8.txt` - 3.3.8 leg's full 8-command transcript
- `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-05-frozen-boundary.txt` - commit-attributed `git diff --name-only` proof
- `.planning/REQUIREMENTS.md` - EXAMPLE-02's final, measured bookkeeping call
- `.planning/ROADMAP.md` - Phase 41 closed out, both deferral notes amended, milestone-completion readiness paragraph added
- `.planning/STATE.md` - frontmatter/progress block/Current focus/Current Position/Performance Metrics all updated for Phase 41 CLOSED and v1.5 fully executed

## Decisions Made

See `key-decisions` in frontmatter above -- all five decisions are measurement-driven, not judgment calls: EXAMPLE-02's non-tick, SC4's and SC5's PARTIAL classifications, the two NEW findings' explicit naming, and the stale-evidence-dir hazard's recurrence being caught and reverted rather than silently committed.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking, environment/tooling] The recurring stale `kettle.*Evidence.dir` regeneration hazard (first logged Phase 37-03) recurred during this plan's own resumed gradle runs**
- **Found during:** Task 1, on each resume after a session interruption mid-gate
- **Issue:** Re-running `:kettle-testkit:test`/`check` regenerated 11+ historical evidence `.txt` files under OTHER, already-CLOSED phases' own `evidence/` directories (38, 39, 40, 40.1) with today's post-fix GREEN output, overwriting their committed pre-fix RED-baseline documentation.
- **Fix:** Caught via `git status --porcelain` before committing each time; reverted all affected files via `git checkout --` before proceeding. Confirmed clean (only this plan's own new files present) before every commit in this plan.
- **Files modified:** none committed -- the regenerated files were reverted, never staged.
- **Verification:** `git status --porcelain` clean except this plan's own new evidence files, confirmed before each of this plan's three commits.
- **Committed in:** not committed (reverted); surfaced to the user separately as a candidate for a future test-suite-speed phase (out of this plan's own frozen boundary to fix).

**2. [Interruption resilience] Plan execution was interrupted mid-flight (harness process exit) during Task 1's long-running blanket gate, twice**
- **Found during:** Task 1, mid `./gradlew check --rerun-tasks` (root sweep, command 8 of 8) on both occasions
- **Issue:** A background Gradle invocation was still running when the executing session's process exited; on resume, trusting a half-finished invocation's output would have been unsound.
- **Fix:** On each resume, re-verified which of the 16 invocations had genuinely completed (via fresh JUnit-XML re-parsing rather than trusting console output alone) before continuing, and restarted only the genuinely-incomplete command rather than the whole gate.
- **Verification:** Final `evidence/41-05-blanket-gate-scala-default.txt` and `evidence/41-05-blanket-gate-scala-3.3.8.txt` both show all 8 commands `BUILD SUCCESSFUL` with consistent, cross-checked class/test/failure counts.
- **Committed in:** `3e521b09`

---

**Total deviations:** 2 (1 recurring environment hazard caught and reverted, 1 interruption-resilience procedure) -- neither changed this plan's scope; both are documented exactly where they occurred.

## Issues Encountered

None beyond the two deviations above. The `TargetNameSpikeTest`/`DerivedTastyLoadSweep` pre-existing flake (`.planning/phases/40.1-query-facade-supertype-fix/deferred-items.md`) reproduced on both legs during command 7 (and, on the 3.3.8 leg, additionally inside command 8's aggregate graph) -- each occurrence re-run once per this plan's own mandated protocol, and every re-run came back clean, confirming it remains non-deterministic rather than a hard regression, on both legs.

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- Phase 41 is CLOSED, all 5/5 plans. v1.5 (Engine Gap Closure) is now fully executed: all 7 phases CLOSED, 39/39 known plans complete.
- `41-GATE-EVIDENCE.md`, `41-05-blanket-gate-scala-default.txt`, `41-05-blanket-gate-scala-3.3.8.txt`, and `41-05-frozen-boundary.txt` are all committed and available for the milestone audit to cite directly.
- Two NEW, still-open engine findings need their own future routing (named in `41-GATE-EVIDENCE.md`'s "New findings" section and `ROADMAP.md`'s "v1.5 milestone-completion readiness" paragraph): `Path$.of(...)`'s own `NoSuchMethodError`, and the `json(WsMessage$Companion)` any-overload-completion crash. Neither is assigned to a phase -- this is a recommendation for the user's own `/gsd:new-milestone` scoping discussion, not a decision made here.
- **NEXT STEP: `/gsd:audit-milestone` for v1.5, then `/gsd:complete-milestone v1.5`, then `/gsd:cleanup`.**

## Self-Check: PASSED

All four created evidence/gate-evidence files confirmed present on disk. All three task commits (`3e521b09`, `788f3aac`, `a4a9db8f`) confirmed present in `git log`. Task 3's own automated `<verify>` command re-run and confirmed passing: `EXAMPLE-02` checkbox `[ ]`/Pending and Traceability row `Pending` (matching the 3/5 PASS count), all five `41-0n-PLAN.md` checkboxes ticked in `ROADMAP.md`, both blanket-gate evidence files cited in `ROADMAP.md`, the `milestone-completion readiness` paragraph present, `STATE.md`'s `completed_phases: 7` confirmed.

---
*Phase: 41-milestone-acceptance-consumer-showcase-rewrite*
*Completed: 2026-09-17*
