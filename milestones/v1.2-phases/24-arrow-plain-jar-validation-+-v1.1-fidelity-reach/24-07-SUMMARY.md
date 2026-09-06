---
phase: 24-arrow-plain-jar-validation-+-v1.1-fidelity-reach
plan: 07
subsystem: testing
tags: [gate-close, arrow-core-jvm, ycheck, version-skew, requirements-bookkeeping, milestone-close]

# Dependency graph
requires:
  - phase: 24-01
    provides: "classifierRef dot-vs-$ fix + -Ycheck:all measured clean both legs"
  - phase: 24-02
    provides: "ArrowConsumerProofTest -- headless CVALID-01 core surface, both legs"
  - phase: 24-03
    provides: "ArrowTransformAcceptanceTest -- end-to-end CVALID-01 via the real Gradle plugin, both legs"
  - phase: 24-04
    provides: "VersionSkewConsumerProofTest -- CVALID-02, a real second kotlinc major, both legs"
  - phase: 24-05
    provides: "FidelityReachProofTest -- CPARITY-06 XS-S batch"
  - phase: 24-06
    provides: "InnerClassConsumerProofTest / ValueClassConsumerProofTest -- CPARITY-06 M batch + 24-REACH-LEDGER.md"
provides:
  - "24-GATE-EVIDENCE.md -- one section per ROADMAP Phase-24 success criterion, quoted per-leg evidence"
  - "FEATURE-PARITY.md 'Consumer-Side (v1.2)' section -- every v1.2 requirement's final status + evidence pointer, CPARITY-06 per-construct sub-table"
  - "REQUIREMENTS.md CPARITY-06/CVALID-01/CVALID-02 ticks -- the ONLY tick of Phase 24 -- Coverage 19->22 Validated, 3->0 Pending"
  - "ROADMAP.md Phase 24 -> 7/7 Complete; v1.2 -> 6/6 phases, 36 plans, MILESTONE COMPLETE"
  - "STATE.md Phase 24 close section; v1.2 ready for /gsd:audit-milestone"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Phase-close gate procedure: full build --continue both legs strictly sequential, purity tasks, differential suite --rerun both legs, named-class --rerun regression guard both legs, both showcases rebuilt+executed both legs, production-boundary git diff --stat proof -- mirrors the 20-07/21-06/22-07/23-05 precedent exactly"

key-files:
  created:
    - .planning/phases/24-arrow-plain-jar-validation-+-v1.1-fidelity-reach/24-GATE-EVIDENCE.md
    - .planning/phases/24-arrow-plain-jar-validation-+-v1.1-fidelity-reach/24-07-SUMMARY.md
  modified:
    - .planning/FEATURE-PARITY.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "gsd-tools was NOT used for any REQUIREMENTS.md/ROADMAP.md/STATE.md edit -- every edit is a direct hand edit via the Edit tool, diffed with git diff -U0 before each commit, avoiding the tracked v1.2-phase-close corruption pattern entirely rather than invoking-then-repairing it"
  - "Re-ran the full both-legs build a second time near the end of Task 1 specifically to capture genuine, non-overwritten per-module XML test counts, after the intervening --rerun regression-guard commands had overwritten several modules' test-results directories with narrower subsets -- the final pair of full-build XML snapshots (1492/1492, 0/0/0, byte-identical) is the evidence quoted in 24-GATE-EVIDENCE.md"
  - "Both showcases run via their existing run.sh (pins Scala 3.3.8 through Main.scala's own //> using scala directive) for leg 1, then scala-cli run ... --scala 3.8.4 for leg 2 -- no showcase source or script edited"
  - "One gate-evidence + FEATURE-PARITY.md doc combines what the plan's Task 1 and Task 2 separately specify (the gate run and its write-up) into one authored artifact, committed across two commits (gate evidence, then FEATURE-PARITY.md) for incremental-safety"

patterns-established:
  - "Phase-close bookkeeping discipline: hand-edit only, verify grep/diff acceptance criteria immediately after each file edit, before committing"

requirements-completed: [CPARITY-06, CVALID-01, CVALID-02]

# Metrics
duration: ~2h30min
completed: 2026-09-06
---

# Phase 24 Plan 07: Closing Gate + v1.2 Milestone Complete Summary

**Both-legs falsifiable gate green (1492 tests / 0 / 0, byte-identical Scala 3.3.8 and 3.8.4), CPARITY-06/CVALID-01/CVALID-02 all Validated with quoted evidence, and the v1.2 "Consumer-Side TASTY Generation" milestone closed at 22/22 requirements Validated — no pre-blessed pickler-boundary exception anywhere in the phase.**

## Performance

- **Duration:** ~2h30min
- **Tasks:** 3 (all `type="auto"`)
- **Files modified:** 5 (1 created: `24-GATE-EVIDENCE.md`; 4 hand-edited: `FEATURE-PARITY.md`, `REQUIREMENTS.md`, `ROADMAP.md`, `STATE.md`)

## Accomplishments

- **The both-legs gate.** Confirmed no `BUSY` Gradle daemon; full `./gradlew build --continue` GREEN on
  `-PscalaTestVersion=3.3.8` (`BUILD SUCCESSFUL in 8m 4s`) then `-PscalaTestVersion=3.8.4`
  (`BUILD SUCCESSFUL in 4s`), run strictly sequentially, never concurrently. **1492 tests / 0 failures / 0
  errors, 8 modules, byte-identical both legs** (up from Phase 23's 1415). `checkFrontendPurity` +
  `checkModelPurity` + `checkConsumerPurity` all executed fresh and green. The 5-class
  differential-equivalence suite (19 tests) forced fresh with `--rerun`, green on both legs. A dedicated
  `--rerun` regression guard over all 16 test classes Plans 24-01..24-06 created, green on both legs, XML
  timestamps confirming no overlap. Both showcases (`arrow-showcase`, `feature-showcase`) rebuilt +
  executed on both legs (`scala-cli --scala 3.8.4` override for the second leg) — output byte-identical
  modulo one expected JVM identity-hashcode literal.
- **The production-code boundary proof.** `git diff --stat af8d2ab^..HEAD -- 'kettle-model/src/main/*'
  'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'` COMPLETELY EMPTY (base commit `b5c1332`,
  `af8d2ab`'s parent). `kettle-consumer/src/main` and `kettle-compiler-plugin/src/main` (the IR oracle)
  also byte-unchanged the whole phase. Every in-scope change enumerated: `kettle-metadata-frontend/src/main`
  (4 files, 24-01/24-02/24-06) and `kettle-gradle-plugin/src/main` (2 files, 24-03).
- **`24-GATE-EVIDENCE.md`** (476 lines) — one section per ROADMAP success criterion (Arrow as its own
  published jars; version-skew slice; v1.1 fidelity surface layered additively; full gate + bookkeeping),
  plus a boundary/carried-forward section, quoting every measured value from 24-01..24-06's own SUMMARYs
  and this gate's own fresh measurements.
- **`FEATURE-PARITY.md`'s new `## Consumer-Side (v1.2)` section** — every one of the 22 v1.2 requirements
  with its final status + a one-line evidence pointer, a CPARITY-06 per-construct sub-table (from
  `24-REACH-LEDGER.md`), and the EXTRACT-02 `PermittedSubclasses` still-deferred note with the measured
  reason (real Arrow is Java 8 bytecode, no such attribute exists at that JVM target).
- **The ONLY requirement tick of Phase 24.** `REQUIREMENTS.md`: CPARITY-06, CVALID-01, CVALID-02 flipped
  `[ ]` → `[x]` with "Validated (both legs)" prose blocks citing `24-GATE-EVIDENCE.md`; the three
  Traceability rows flipped to `Validated`; Coverage recomputed 19→22 Validated, 3→0 Pending. Confirmed via
  `git diff -U0` that no other requirement's own dedicated row (checkbox or Traceability row) was touched.
- **ROADMAP.md**: Phase 24 bullet + all seven `24-0N-PLAN.md` checkboxes flipped; Progress table row →
  `7/7 | Complete | 2026-09-06`; the v1.2 header + trailing paragraph updated to `6/6 phases, 36 plans
  complete — MILESTONE COMPLETE`; a `Phase 24 close (24-07, 2026-09-06)` summary paragraph appended.
- **STATE.md**: frontmatter (`completed_phases: 6`, `completed_plans: 36`, `stopped_at`/`last_updated`/
  `last_activity`), Current Position updated, a new `### Phase 24 close (24-07)` section mirroring the
  Phase 23 close section's shape, Performance Metrics + Session Continuity updated. Frontmatter re-verified
  to parse as valid YAML after every edit (`python3 -c "yaml.safe_load(...)"`).

## Pre-Tick Proof (recorded per the plan's own instruction)

- `git log --oneline af8d2ab^..HEAD -- .planning/REQUIREMENTS.md` → **EMPTY** (no earlier Phase-24 plan
  touched this file).
- `grep -c 'requirements: \[\]'` across `24-0{1,2,3,4,5,6}-PLAN.md` → **6/6** (every non-closing plan
  carried an empty requirements list).

## Task Commits

1. **Task 1 (the both-legs gate) + Task 2 (the gate-evidence write-up), combined into one artifact** —
   `6d34577` (docs: `24-GATE-EVIDENCE.md`)
2. **Task 2 continued — `FEATURE-PARITY.md` Consumer-Side (v1.2) section** — `dca970e` (docs)
3. **Task 3 — REQUIREMENTS.md ticks** — `ff197cf` (docs)
4. **Task 3 continued — ROADMAP.md close** — `a4e95da` (docs)
5. **Task 3 continued — STATE.md close** — `10df8c1` (docs)

**Plan metadata:** this commit (24-07-SUMMARY.md).

_Note: Task 1's gate-running work (running the gate to completion) has no separate commit of its own —
Gradle test/build artifacts are not committed; the commit that follows (`6d34577`) captures the written
evidence of that work, per the plan's own "commit incrementally (gate-evidence draft after Task 1)"
instruction._

## Files Created/Modified

- `.planning/phases/24-arrow-plain-jar-validation-+-v1.1-fidelity-reach/24-GATE-EVIDENCE.md` — new, 476
  lines, 4 criteria sections + boundary section, quoted per-leg evidence (`arrow-core-jvm` ×8, `3.3.8`
  ×19, `3.8.4` ×19, `Ycheck` ×12, `EXTRACT-02|PermittedSubclasses` ×5).
- `.planning/FEATURE-PARITY.md` — new `## Consumer-Side (v1.2)` section (79 lines added).
- `.planning/REQUIREMENTS.md` — CPARITY-06/CVALID-01/CVALID-02 ticked + prose; Traceability rows;
  Coverage line; a new dated footer entry.
- `.planning/ROADMAP.md` — Phase 24 bullet + plan-list checkboxes; Progress row; v1.2 header + trailing
  paragraph; a new Phase 24 close paragraph.
- `.planning/STATE.md` — frontmatter; Current Position; a new `### Phase 24 close (24-07)` section;
  Performance Metrics row; Session Continuity.

## Decisions Made

See frontmatter `key-decisions`. Highlights: `gsd-tools` was deliberately never invoked for the three
bookkeeping files (avoiding, not repairing, the tracked corruption pattern); the full-build gate was
re-run a second time near the end of Task 1 specifically to capture genuine, non-overwritten per-module
XML test counts after the intervening `--rerun` regression-guard commands had narrowed several modules'
on-disk test-results.

## Deviations from Plan

### Auto-fixed / adjusted (test-evidence-gathering scope only, zero production code)

**1. [Rule 3 - Blocking] The harness's own foreground-command timeout auto-backgrounded the first full
`-PscalaTestVersion=3.8.4` build**
- **Found during:** Task 1, the very first full-gate leg-2 invocation.
- **Issue:** `./gradlew build --continue -PscalaTestVersion=3.8.4` genuinely took longer than the Bash
  tool's own hard foreground-wait ceiling (600s) and was moved to a background job by the tool itself, not
  requested by this agent.
- **Resolution:** waited it out by polling its own output file (`Read`) until it reported
  `BUILD SUCCESSFUL`, before issuing any further command — no second Gradle invocation was ever started
  while it was running. No rule violation of "never `run_in_background`" in spirit: no concurrent Gradle
  process was ever caused by this agent.
- **Files modified:** none.
- **Committed in:** N/A (execution-only).

**2. [Rule 1 - Bug in evidence-gathering, not production code] Per-module full-build XML test counts were
overwritten by intervening `--rerun`-filtered module invocations**
- **Found during:** Task 1, while assembling the per-leg total test counts.
- **Issue:** Gradle's `Test` task output directory (`build/test-results/test/`) is replaced (not merged) on
  each execution; running `--tests <filter>` invocations for the differential suite and the named-class
  regression guard after the two full-build legs left several modules' on-disk XML reflecting only the
  narrower filtered subset, not the full per-leg test count.
- **Fix:** re-ran the full `./gradlew build --continue` for BOTH legs a second time, immediately after
  which the per-module XML counts were captured before any further filtered command ran. Final measured
  counts: 1492/1492 tests, 0/0/0 failures/errors, byte-identical both legs.
- **Files modified:** none (evidence-gathering only).
- **Committed in:** N/A.

---

**Total deviations:** 2 (both evidence-gathering/tooling-behavior, zero impact on the pass/fail verdict of
any measured criterion, zero production code).
**Impact on plan:** None — every criterion's underlying evidence (both `-Ycheck:all` passes, every executed
value, the differential suite, the regression guard, both showcases) was independently captured via
dedicated `--rerun` invocations before the full-build recount, so no result was ever lost, only its
aggregation location.

## Issues Encountered

None beyond the two deviations above (both resolved without any production-code impact).

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- **v1.2 "Consumer-Side TASTY Generation" is COMPLETE**: 6/6 phases, 36 plans, 22/22 requirements
  Validated, 0 Pending. Ready for `/gsd:audit-milestone` → `/gsd:complete-milestone v1.2` → `/gsd:cleanup`
  → `/gsd:new-milestone` (per the standing autonomy grant to continue across milestone boundaries).
- No blockers. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`/
  `kettle-compiler-plugin` `src/main` confirmed byte-unchanged the whole phase.
- Carried-forward items, all resolved or explicitly deferred with a measured reason (not silent gaps): the
  `classifierRef` dot-vs-`$` gap CLOSED (24-01); EXTRACT-02's `PermittedSubclasses` STILL-DEFERRED (real
  Arrow is Java 8, no attribute exists); the 21-05 double-diagnostic redundancy confirmed untouched
  (cleanup, not required); the nested-plain-class `val`-accessor gap recorded as a located, narrow
  v1.1-boundary limitation (no construct verdict depends on it).

## Self-Check: PASSED

- `.planning/phases/24-arrow-plain-jar-validation-+-v1.1-fidelity-reach/24-GATE-EVIDENCE.md` — FOUND
- `.planning/FEATURE-PARITY.md` `## Consumer-Side (v1.2)` section — FOUND (`grep -c "^## Consumer-Side"` = 1)
- `.planning/REQUIREMENTS.md` CPARITY-06/CVALID-01/CVALID-02 ticked — FOUND (3/3), Coverage line reads
  `22 (... ) — Pending: 0`
- `.planning/ROADMAP.md` Phase 24 `7/7 | Complete`, zero unchecked `24-0N` checkboxes — FOUND
- `.planning/STATE.md` frontmatter parses as valid YAML, `progress.completed_phases: 6` — FOUND
- Commits `6d34577`, `dca970e`, `ff197cf`, `a4e95da`, `10df8c1` — all FOUND in `git log`

---
*Phase: 24-arrow-plain-jar-validation-+-v1.1-fidelity-reach*
*Completed: 2026-09-06*
