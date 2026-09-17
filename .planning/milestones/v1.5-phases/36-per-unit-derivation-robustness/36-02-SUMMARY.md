---
phase: 36-per-unit-derivation-robustness
plan: 02
subsystem: derivation-pipeline
tags: [gradle, gate-evidence, requirements-bookkeeping, kotlin, kctfork]

# Dependency graph
requires:
  - phase: 36-01
    provides: "the per-unit try/catch(RuntimeException) isolation fix in DerivedJarAssembler, proven RED->GREEN against a real synthetic-metadata-fault-injection fixture"
provides:
  - "36-GATE-EVIDENCE.md: four PASS verdicts (ROADMAP Phase 36's SC1-SC4), each citing a committed evidence/36-0* file, never a paraphrase"
  - "the full blanket regression gate (:kettle-consumer:check + :kettle-testkit:test), run strictly sequentially, both green"
  - "git-measured proof the frozen boundary held: only kettle-consumer changed all of Phase 36"
  - "ROBUST-01 ticked [x]/Validated in REQUIREMENTS.md -- the only requirement Phase 36 ticks"
affects: [37]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "rung-3 gate-evidence document structure: header block -> ground-truth-before-implementation paragraph -> one ## SCn section per ROADMAP success criterion (each with its own ## Verdict: PASS/FAIL line, the criterion quoted verbatim, and fenced blocks of real output copied from evidence/ files) -> frozen-boundary section -> evidence index table -> summary (same shape 31-GATE-EVIDENCE.md established)"

key-files:
  created:
    - .planning/phases/36-per-unit-derivation-robustness/evidence/36-02-gate-kettle-consumer.txt
    - .planning/phases/36-per-unit-derivation-robustness/evidence/36-02-gate-kettle-testkit.txt
    - .planning/phases/36-per-unit-derivation-robustness/evidence/36-02-per-unit-test-results.xml
    - .planning/phases/36-per-unit-derivation-robustness/evidence/36-02-frozen-boundary.txt
    - .planning/phases/36-per-unit-derivation-robustness/36-GATE-EVIDENCE.md
    - .planning/phases/36-per-unit-derivation-robustness/deferred-items.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Ran :kettle-consumer:check with --rerun-tasks (not in the plan's literal action text) after the first plain invocation showed :kettle-consumer:test as UP-TO-DATE (cached, not a fresh execution) -- matching this project's own established 'cached-no-op hazard' discipline (31-GATE-EVIDENCE.md's 'Both-legs gate' section explicitly forces --rerun-tasks for the same reason). The committed evidence/36-02-gate-kettle-consumer.txt is the --rerun-tasks run: 24/24 tasks freshly executed."
  - "Added evidence/36-02-per-unit-test-results.xml (a real, freshly-generated JUnit XML report for PerUnitEmissionRobustnessTest) beyond the plan's literal three-file Task-1 artifact list, because :kettle-consumer:check's console-plain output does not print individual test names (kettle-consumer/build.gradle.kts has no testLogging events configured) -- so SC2/SC3's own required per-test citations (naming the exact test case that passed) had no real, quotable source without it. This keeps the rung-3 bar (real output, never paraphrase) intact rather than inventing the citation."
  - "Logged (did not fix, did not commit) an out-of-scope discovery in deferred-items.md: running :kettle-testkit:test wrote several NEW, untracked 'refreshed' Scala-3.9.0-leg evidence files into OLDER, already-closed phase directories (30, 31, 32, 33, 34.1) as a side effect of existing kettle-testkit test infrastructure -- unrelated to Phase 36's own kettle-consumer scope, so left untracked and uncommitted rather than folded into this plan's commits."

requirements-completed: [ROBUST-01]

# Metrics
duration: ~50min
completed: 2026-09-12
---

# Phase 36 Plan 02: Full Blanket Gate + ROBUST-01 Close Summary

**Ran the mandatory sequential blanket gate (`:kettle-consumer:check` 24/24 fresh, `:kettle-testkit:test` 223/223 tests, both `BUILD SUCCESSFUL`), proved the frozen boundary held (only `kettle-consumer` changed), wrote a four-verdict `36-GATE-EVIDENCE.md`, and ticked `ROBUST-01` `[x]`/Validated -- closing Phase 36.**

## Performance

- **Duration:** ~50 min
- **Tasks:** 2 of 2 completed
- **Files modified:** 4 evidence files + 2 doc files created, 3 `.planning` bookkeeping files hand-edited

## Status: COMPLETE

Phase 36 (Per-Unit Derivation Robustness) is closed. `ROBUST-01` is the only requirement this plan ticks, per
this plan's own designated role as Phase 36's closing gate.

## Accomplishments

- `./gradlew :kettle-consumer:check --rerun-tasks`: `BUILD SUCCESSFUL in 24s`, 24/24 actionable tasks freshly
  executed (no cached no-op), including `checkConsumerPurity` (confirms 36-01's new kctfork/kotlin-metadata-jvm/
  asm test-scope dependencies don't trip the purity denylist).
- `./gradlew :kettle-testkit:test`: `BUILD SUCCESSFUL in 2m 3s`, 223 `PASSED` / 0 `FAILED` -- the one
  consuming module with a real `testImplementation(project(":kettle-consumer"))` source dependency
  (36-RESEARCH.md's own measured survey), re-confirmed with zero regressions.
- Both commands run strictly sequentially, never concurrently against the checkout, per this project's hard
  convention.
- `evidence/36-02-frozen-boundary.txt`: `git status`/`git diff` against the five frozen engine modules
  (`kettle-tasty-emitter`, `kettle-mapper`, `kettle-model`, `kettle-metadata-frontend`,
  `kettle-compiler-plugin`) all empty; the committed change set since `1ec3880` (the commit immediately
  preceding 36-01's first commit) shows exactly one production file changed:
  `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` (plus its own test-scope
  `build.gradle.kts` deps and the new test class).
- `36-GATE-EVIDENCE.md`: four `## Verdict: PASS` sections (SC1-SC4), each quoting ROADMAP Phase 36's own
  wording verbatim and citing real, committed `evidence/36-0*` files -- never a SUMMARY paraphrase. Records
  the SC3 staleness handoff explicitly: the regression fixture's trigger is a synthetic stand-in for the
  still-open LENS-01 bug, and Phase 37 (which fixes LENS-01) must RE-POINT the trigger rather than delete
  the `skipped.isNotEmpty()` assertions.
- `.planning/REQUIREMENTS.md`: `ROBUST-01` ticked `[x]`, Traceability row changed to `Validated` -- the ONLY
  requirement edit this plan makes; `LENS-01` and all six other v1.5 requirements remain `[ ]`.
- `.planning/ROADMAP.md`: Phase 36's own checkbox ticked `[x]`, both `36-01-PLAN.md`/`36-02-PLAN.md` lines
  ticked with completion notes; phases 37-41's own `**Plans**: TBD` lines untouched (still 5 of them).
- `.planning/STATE.md`: Current Position advanced to Phase 37 (0 of TBD plans, ready to plan), progress bar
  to 17% (1 of 6 v1.5 phases done), Performance Metrics to 218 total plans / 2 v1.5 plans, and the LENS-01
  staleness handoff recorded under Blockers/Concerns for Phase 37 to read.

## Task Commits

1. **Task 1: Run the full blanket gate and capture verbatim evidence** - `f14be9f` (test)
2. **Task 2: Write 36-GATE-EVIDENCE.md and tick ROBUST-01** - `c86f877` (docs)

## Files Created/Modified

- `.planning/phases/36-per-unit-derivation-robustness/evidence/36-02-gate-kettle-consumer.txt` - verbatim
  `./gradlew :kettle-consumer:check --rerun-tasks --console=plain` output, `BUILD SUCCESSFUL`, 24/24 fresh
- `.planning/phases/36-per-unit-derivation-robustness/evidence/36-02-gate-kettle-testkit.txt` - verbatim
  `./gradlew :kettle-testkit:test --console=plain` output, `BUILD SUCCESSFUL`, 223 PASSED / 0 FAILED
- `.planning/phases/36-per-unit-derivation-robustness/evidence/36-02-per-unit-test-results.xml` - real JUnit
  XML for `PerUnitEmissionRobustnessTest` (4/4 PASS), added because console-plain output doesn't name
  individual tests (see key-decisions)
- `.planning/phases/36-per-unit-derivation-robustness/evidence/36-02-frozen-boundary.txt` - git-measured
  proof only `kettle-consumer` changed, plus the production diff itself
- `.planning/phases/36-per-unit-derivation-robustness/36-GATE-EVIDENCE.md` - four PASS verdicts, evidence
  index, frozen-boundary section
- `.planning/phases/36-per-unit-derivation-robustness/deferred-items.md` - out-of-scope discovery log (see
  Issues Encountered)
- `.planning/REQUIREMENTS.md` - `ROBUST-01` ticked `[x]`/Validated
- `.planning/ROADMAP.md` - Phase 36 ticked complete, both plan lines ticked
- `.planning/STATE.md` - position/progress/metrics advanced to Phase 37, LENS-01 handoff recorded

## Decisions Made

See `key-decisions` in frontmatter. Summary: (1) forced `--rerun-tasks` on the `kettle-consumer:check`
invocation after discovering the first plain run reused a cached, non-fresh `:kettle-consumer:test` result,
matching this project's own cached-no-op-hazard discipline; (2) added a real JUnit XML evidence artifact
beyond the plan's literal three-file list because the plan's own narrative instructions (citing specific
passing test names from the check evidence file) assumed console output this project's `kettle-consumer`
module doesn't actually produce; (3) logged, but did not fix or commit, an unrelated `kettle-testkit`
test-infrastructure side effect that wrote refreshed Scala-3.9.0-leg evidence into older, already-closed
phase directories.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Forced `--rerun-tasks` on `:kettle-consumer:check`**
- **Found during:** Task 1
- **Issue:** The plan's literal command (`./gradlew :kettle-consumer:check --console=plain`) produced a
  result where `:kettle-consumer:test` showed `UP-TO-DATE` -- a cached result from an earlier session, not
  genuine fresh execution this closing gate is supposed to prove.
- **Fix:** Re-ran with `--rerun-tasks`, forcing all 24 tasks to execute fresh. This is the run committed to
  `evidence/36-02-gate-kettle-consumer.txt`.
- **Files modified:** none (evidence-capture only)
- **Committed in:** `f14be9f`

**2. [Rule 3 - Blocking] Added a real JUnit XML evidence artifact not in the plan's literal file list**
- **Found during:** Task 2 (writing `36-GATE-EVIDENCE.md`)
- **Issue:** The plan instructs citing "`PerUnitEmissionRobustnessTest`'s ... test passing in
  `evidence/36-02-gate-kettle-consumer.txt`" by name, but that file's console-plain output contains no
  individual test names (no `testLogging.events` configured on `kettle-consumer`'s `test` task) -- there was
  no real, quotable source for this specific citation.
- **Fix:** Captured the real, freshly-generated JUnit XML report for `PerUnitEmissionRobustnessTest` into
  `evidence/36-02-per-unit-test-results.xml` and cited that instead.
- **Files modified:** none (new evidence file only)
- **Committed in:** `f14be9f`

### Out-of-scope discoveries (logged, not fixed)

**1. `kettle-testkit:test` writes refreshed Scala-3.9.0-leg evidence into older, closed phase directories**
- Full detail in `.planning/phases/36-per-unit-derivation-robustness/deferred-items.md`. Not fixed, not
  committed -- unrelated to Phase 36's `kettle-consumer`-only scope. Left untracked on disk.

---

**Total deviations:** 2 auto-fixed (both Rule 3, evidence-capture corrections, zero source changes), 1
out-of-scope discovery logged and deferred.
**Impact on plan:** None on scope or correctness -- both deviations strengthen the rung-3 evidence bar
rather than weakening it; the deferred item is pre-existing, unrelated test infrastructure behavior.

## Issues Encountered

`git status --porcelain` is not literally empty after this plan's final commit, strictly because of the
out-of-scope `kettle-testkit` evidence-refresh side effect documented in `deferred-items.md` (5 untracked
directories under `.planning/phases/{30,31,32,33,34.1}-*/evidence/`, all pre-dating this plan's own changes
and unrelated to `kettle-consumer`). `git status --porcelain -- kettle-consumer .planning/phases/36-per-unit-derivation-robustness .planning/REQUIREMENTS.md .planning/ROADMAP.md .planning/STATE.md`
(Phase 36's actual scope) is clean. No other issues.

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

**Ready for `/gsd:plan-phase 37`.** Phase 36 is fully closed: `ROBUST-01` is `[x]`/Validated in
`REQUIREMENTS.md`, `36-GATE-EVIDENCE.md` carries four PASS verdicts backed by verbatim, committed evidence,
and `STATE.md` points at Phase 37 (Lens & F-Bound Erasure Fixes, `LENS-01` + `FBOUND-01`). Phase 37's own
planning MUST read the LENS-01 staleness handoff recorded in `STATE.md`'s Blockers/Concerns and
`36-GATE-EVIDENCE.md`'s SC3 section: fixing `LENS-01` will very likely make
`PerUnitEmissionRobustnessTest`'s synthetic trigger stop reaching its throw site (mapper-refused instead),
which will FAIL its `skipped.isNotEmpty()` assertions LOUDLY -- Phase 37 must re-point the trigger at a new
still-open gap or a fresh synthetic fault-injection seam, never delete ROBUST-01's own regression coverage.

---
*Phase: 36-per-unit-derivation-robustness*
*Completed: 2026-09-12*

## Self-Check: PASSED

- FOUND: .planning/phases/36-per-unit-derivation-robustness/evidence/36-02-gate-kettle-consumer.txt
- FOUND: .planning/phases/36-per-unit-derivation-robustness/evidence/36-02-gate-kettle-testkit.txt
- FOUND: .planning/phases/36-per-unit-derivation-robustness/evidence/36-02-per-unit-test-results.xml
- FOUND: .planning/phases/36-per-unit-derivation-robustness/evidence/36-02-frozen-boundary.txt
- FOUND: .planning/phases/36-per-unit-derivation-robustness/36-GATE-EVIDENCE.md
- FOUND: .planning/phases/36-per-unit-derivation-robustness/deferred-items.md
- FOUND: commit f14be9f (Task 1)
- FOUND: commit c86f877 (Task 2)
