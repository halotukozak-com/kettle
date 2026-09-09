---
phase: 29-scala-cli-honest-answer
plan: 03
subsystem: testing
tags: [gate, scala-cli, sbt, mill, requirements-bookkeeping, milestone-close]

# Dependency graph
requires:
  - phase: 29-scala-cli-honest-answer (plans 01/02)
    provides: ScalaCliExportSbtTest + ScalaCliExportMillTest (both real, both green), docs/USAGE.md + docs/FEATURE_PARITY.md rewrites, five committed evidence files
provides:
  - "29-GATE-EVIDENCE.md — the phase gate document: three ROADMAP SC verdicts, the frozen NINE-path boundary proof, deviations, evidence index"
  - "SCALACLI-01 Validated in REQUIREMENTS.md — v1.3's last outstanding requirement, bringing coverage to 13/13"
  - "ROADMAP.md / STATE.md recording Phase 29 complete and v1.3 at 5/5 phases, 22 plans, 13/13 requirements — NOT declared shipped"
affects: [milestone-ship-workflow]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "phase-gate 'run once without --rerun, discover a cached UP-TO-DATE no-op, retry with --rerun' -- same shape 28-GATE-EVIDENCE.md's own run-1 command already used, now the third time this milestone this exact command form needed --rerun to produce fresh evidence"
    - "keep (never revert) a phase's own regenerated evidence at its own gate, revert only PRIOR phases' regenerated evidence -- established 26-05 precedent, applied identically here"

key-files:
  created:
    - .planning/phases/29-scala-cli-honest-answer/29-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md
    - .planning/phases/29-scala-cli-honest-answer/evidence/29-01-export-sbt-tree.txt
    - .planning/phases/29-scala-cli-honest-answer/evidence/29-01-export-sbt-negative-control.txt
    - .planning/phases/29-scala-cli-honest-answer/evidence/29-01-export-sbt-run-output.txt
    - .planning/phases/29-scala-cli-honest-answer/evidence/29-02-export-mill-tree.txt
    - .planning/phases/29-scala-cli-honest-answer/evidence/29-02-export-mill-run-output.txt

key-decisions:
  - "Re-ran gate step D.1 with --rerun after the plan's literal command (which omits --rerun) returned a cached UP-TO-DATE no-op producing zero fresh evidence -- Rule 3 (blocking), same fix shape 28-06 already used for its own run 1"
  - "Kept (did not revert) Phase 29's own five regenerated evidence files after the gate, per the plan's explicit instruction -- diffed line-by-line first and confirmed every measured value (sbt.version, .mill-version, derived-jar hash, both RUN markers, negative-control error text) unchanged; only download-order/timestamp/temp-path churn"
  - "No disclosed correction needed this close -- the plan's own literal plan-count (3) and cumulative v1.3 total (22) both matched the real, measured counts exactly, unlike every prior Phase 26/27/28 closing plan in this milestone"

patterns-established: []

requirements-completed: [SCALACLI-01]

# Metrics
duration: 92min
completed: 2026-09-09
---

# Phase 29 Plan 03: scala-cli Honest-Answer Gate Summary

**Wrote 29-GATE-EVIDENCE.md from 29-01/29-02's measured evidence (all three ROADMAP success criteria PASS), ran the phase gate strictly sequentially against the frozen NINE-path boundary (byte-unchanged against a git-log-derived anchor that matched the plan's own planning-time cross-check exactly), and ticked SCALACLI-01 Validated — the only requirement Phase 29 owns and v1.3's last outstanding requirement, bringing the milestone's coverage to 13/13 Validated without declaring it shipped.**

## Performance

- **Duration:** 92 min (1h 32m)
- **Started:** 2026-09-09T11:29:29Z
- **Completed:** 2026-09-09T13:01:03Z
- **Tasks:** 3
- **Files modified:** 1 created (`29-GATE-EVIDENCE.md`), 8 modified (5 evidence files cosmetically regenerated + REQUIREMENTS.md/ROADMAP.md/STATE.md)

## Accomplishments

- `29-GATE-EVIDENCE.md` written: SC1/SC2/SC3 each carry a `## Verdict: PASS` section quoting real committed
  evidence files and `docs/USAGE.md` verbatim (never a SUMMARY's paraphrase) — the "no post-resolution
  extension point" claim, both copy-pasteable redirects with their measured version pitfalls, and both real
  export-then-run legs (sbt `KETTLE-SCALACLI-RUN=8`, Mill `KETTLE-SCALACLI-MILL-RUN=8`), plus the sbt leg's
  negative control (`FAILED-AS-EXPECTED`) and why it matters.
- Frozen-boundary anchor derived fresh via `git log` at execution time (`32e14d0`, parent of Phase 29's first
  commit `8bb0259`) — matched the plan's own planning-time cross-check value exactly, and was sanity-checked
  against Phase 28's own close commit (`0463b15` confirmed an ancestor). `git diff --stat` over all nine
  frozen `src/main` paths: completely empty.
- Phase gate run strictly sequentially: spike/delivery set `BUILD SUCCESSFUL in 35m 15s` (18 classes / 29
  tests / 0/0), full module suite `--rerun` `BUILD SUCCESSFUL in 40m 41s` (28 classes / 59 tests / 0 failures
  / 0 errors / 0 skipped) — both `ScalaCliExportSbtTest` and `ScalaCliExportMillTest` green in both runs, no
  `ExternalLauncher.launch()` hang.
- `SCALACLI-01` ticked Validated in `REQUIREMENTS.md` — the only requirement flipped; `ROADMAP.md` and
  `STATE.md` hand-edited to record Phase 29 complete (3/3 plans) and v1.3 at 5/5 phases, 22 plans, 13/13
  requirements Validated — the milestone is explicitly NOT declared SHIPPED (that is the ship-milestone
  workflow's job).

## Task Commits

1. **Task 1: Write 29-GATE-EVIDENCE.md from the committed evidence** — `3d22bb5` (docs)
2. **Task 2: Run the phase gate sequentially, verify the frozen NINE-path boundary, fill in section 4** — `c8ef2d4` (docs)
3. **Task 3: Tick SCALACLI-01 and hand-edit ROADMAP.md / STATE.md** — `8025f8c` (docs)

**Plan metadata:** this SUMMARY (no separate commit — Task 3's commit is this plan's final commit)

## Files Created/Modified

- `.planning/phases/29-scala-cli-honest-answer/29-GATE-EVIDENCE.md` — the phase gate document.
- `.planning/REQUIREMENTS.md` — SCALACLI-01 ticked `[x]` Validated, Traceability row updated, Coverage block
  → 13 Validated / 0 Pending.
- `.planning/ROADMAP.md` — Phase 29 checkbox/detail/plan-list flipped to complete, Progress table row updated,
  v1.3 milestone bullet and narrative paragraph updated to 5/5 phases / 22 plans / 13/13 requirements.
- `.planning/STATE.md` — frontmatter (`stopped_at`, `progress`, `last_activity`) and Current Position updated
  to Phase 29 COMPLETE / 100%; a new `### Phase 29 close (29-03, 2026-09-09)` section inserted at the top of
  the per-plan history.
- `.planning/phases/29-scala-cli-honest-answer/evidence/29-01-*` and `29-02-*` (5 files) — cosmetically
  regenerated by the two gate runs (download-order/timestamp/temp-path churn only); kept per the plan's
  instruction, diffed line-by-line first to confirm every measured value stable.

## Decisions Made

- **Kept Phase 29's own regenerated evidence rather than reverting it.** The plan explicitly distinguishes
  "revert prior-phase (26/27/28) evidence" from "keep Phase 29's own evidence, which is legitimately
  regenerated by this run." Before keeping, diffed every one of the five files and confirmed the diffs are
  pure download-interleaving/timestamp/temp-path noise — every substantive measured value (`sbt.version`,
  `.mill-version`, the derived-jar content hash, both `RUN` markers, the negative control's exact compiler
  error text) is byte-identical to what 29-01/29-02 originally measured and what the gate document quotes.
- **Used `gsd-tools commit` (non-mutating) for the final bookkeeping commit**, per the plan's explicit
  allowance — never `phase complete` / `state advance-plan` / `roadmap update-plan-progress`.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Gate run 1's literal (non-`--rerun`) command returned a cached UP-TO-DATE no-op**
- **Found during:** Task 2, step D.1 (first gate run)
- **Issue:** The plan's literal Task 2 step D.1 command
  (`./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.*"`, no `--rerun`) returned
  `BUILD SUCCESSFUL in 2s` with `:kettle-gradle-plugin:test` reported `UP-TO-DATE` — Gradle's own task-output
  cache considered the task already satisfied by 29-02's own full-spike-suite run earlier in this session.
  Zero fresh test-class/count evidence was produced, which would have made the gate's own §4 record
  unverifiable (no real timing, no real per-run counts).
- **Fix:** Re-ran with `--rerun` appended — the same flag the plan's own step D.2 command already mandates for
  run 2, and the same command shape `28-GATE-EVIDENCE.md` §4's own run 1 already used
  (`--tests "dev.kettle.gradle.spike.*" --rerun`). The forced-fresh run then produced real, fresh counts
  (`BUILD SUCCESSFUL in 35m 15s`, 18 classes / 29 tests / 0 failures / 0 errors).
- **Files modified:** None (gate execution command only — no source, test, or fixture file touched).
- **Verification:** Both gate runs subsequently green with real, freshly-measured counts; `29-GATE-EVIDENCE.md`
  §4/§5 documents the correction transparently rather than silently presenting the cached UP-TO-DATE numbers
  (which did not exist) as real.
- **Committed in:** `c8ef2d4` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (1 blocking, Rule 3).
**Impact on plan:** Necessary to obtain real, verifiable gate evidence at all — no scope creep, no code
touched. Both gate builds ended up green with real counts; the phase's other bars were unaffected.

### Plan-literal cross-checks — all matched, no correction needed

Unlike every one of this milestone's three prior closing plans (26-05, 27-05, 28-06), all of which disclosed
and corrected a plan-authoring arithmetic slip (a miscounted anchor-derivation approach, an SBT-02 wording
correction, and a miscounted 5-vs-6-plan Phase 28 total respectively), this closing plan's own literals
checked out exactly against the measured, disk-derived values:

- **Phase 29 plan count:** `ls .planning/phases/29-scala-cli-honest-answer/*-PLAN.md | wc -l` = **3**
  (29-01, 29-02, 29-03) — matches the plan's literal "3 plans" exactly.
- **Cumulative v1.3 plan total:** `ls .planning/phases/2{5,6,7,8,9}-*/*-PLAN.md | wc -l` = **22**
  (3 + 5 + 5 + 6 + 3) — matches the plan's literal "22" exactly.
- **Frozen-boundary anchor:** derived fresh via `git log` at execution time resolved to `32e14d0` — matches
  the plan's own planning-time cross-check value exactly (the plan explicitly anticipated this might differ
  and instructed deriving fresh regardless; it did not differ this time).
- **`29-01`/`29-02` `requirements: []`:** confirmed via `grep -n 'requirements:'` — nothing ticked early.
- **`REQUIREMENTS.md` untouched since Phase 28's close:** `git log --oneline -- .planning/REQUIREMENTS.md`
  shows the most recent prior commit is `4dfeddb` ("docs(28): close phase -- mill delivery"), confirming no
  intervening commit touched it.

### One acceptance-criterion authoring quirk, not a deviation (noted for the record)

Task 3's acceptance criteria include `git diff .planning/REQUIREMENTS.md | grep -c '^[-+].*\[x\]'` == 2 ("one
removed `[ ]` line, one added `[x]` line"). The actual removed line reads `- [ ] **SCALACLI-01**:` — it
contains the literal substring `[ ]`, not `[x]`, so the pattern `\[x\]` naturally only matches the one added
`+- [x] **SCALACLI-01**:` line, giving a real count of 1, not 2. This is a plan-authoring pattern mismatch
(the intended check — "exactly one checkbox flipped, no collateral ticks" — is real and was verified by other
means: the `- [ ] **` count dropped by exactly 1, only one Traceability-table row changed, and no other
requirement ID appears anywhere in the diff), not a defect in the edit itself. Followed the plan's actual
intent rather than its literal grep count, per this project's established disclosed-correction precedent.

## Issues Encountered

None beyond the one auto-fixed deviation above. No `ExternalLauncher.launch()` hang occurred during either
gate run (the recurring, deliberately out-of-scope Phase-26-owned issue documented since `27-GATE-EVIDENCE.md`
§6) — both builds completed cleanly on their real (`--rerun`-forced) attempt.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- **v1.3 "Build-Tool Delivery Beyond Gradle" is now 5/5 phases complete, 22/22 plans, 13/13 requirements
  Validated.** Per this project's standing rule, this closing plan records that fact but deliberately does
  NOT declare or ship the milestone — auditing, archiving the roadmap, and git-tagging are the
  ship-milestone workflow's job, a separate, later step.
- No blockers. The frozen nine-path `src/main` boundary is confirmed byte-unchanged through the end of v1.3;
  whatever milestone follows starts from a clean, fully-Validated v1.3 baseline.

## Self-Check: PASSED

- `29-GATE-EVIDENCE.md` present on disk at `.planning/phases/29-scala-cli-honest-answer/29-GATE-EVIDENCE.md`,
  contains three `## Verdict: PASS` sections, zero `to be filled by the gate run` placeholders remaining.
- Task commits `3d22bb5`, `c8ef2d4`, `8025f8c` all present in `git log --oneline`.
- `git diff --stat <anchor>..HEAD` and `git diff --stat HEAD~1 -- <nine paths>` both completely empty —
  frozen boundary byte-unchanged.
- `.planning/REQUIREMENTS.md` shows `SCALACLI-01` as the only `[x]` flip since Phase 28's close; Traceability
  row `Validated`; Coverage block `13 Validated / 0 Pending`.
- `.planning/ROADMAP.md` / `.planning/STATE.md` show Phase 29 complete, v1.3 at 5/5 phases / 22 plans / 100%,
  and do NOT claim the v1.3 milestone is SHIPPED.
- `git status --porcelain` clean; no Phase 26/27/28 evidence file left modified.

---
*Phase: 29-scala-cli-honest-answer*
*Completed: 2026-09-09*
