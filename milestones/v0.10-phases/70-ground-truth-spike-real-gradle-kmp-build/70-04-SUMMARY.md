---
phase: 70-ground-truth-spike-real-gradle-kmp-build
plan: 04
subsystem: testing
tags: [blanket-gate, gradle-testkit, kotlin-multiplatform, requirements-bookkeeping, phase-close]

# Dependency graph
requires:
  - phase: 70-01
    provides: "SC1 evidence (KettleKmpGroundTruthTest, evidence/70-01-kmp-jvm-ground-truth.txt)"
  - phase: 70-02
    provides: "SC4 evidence (KmpLibraryMetadataSkewTest, evidence/70-02-metadata-skew-preflight.txt)"
  - phase: 70-03
    provides: "SC2/SC3 evidence (KettleKmpGroundTruthDualTargetTest, evidence/70-03-kmp-dual-target-gate.txt, 70-VERDICT.md)"
provides:
  - "70-GATE-EVIDENCE.md: per-ROADMAP-criterion verdicts (SC1-SC4, all PASS) plus the KMP-01 bookkeeping call,
    argued clause-by-clause against measured evidence"
  - "evidence/70-04-gate-and-scope.txt: both-legs blanket gate transcript + attribution-filtered git scope proof"
  - "deferred-items.md: three pre-existing, out-of-scope gate failures (kettle-runtime, kettle-testkit),
    confirmed by direct reproduction to predate Phase 70, logged not fixed"
  - "KMP-01 ticked [x]/Validated in REQUIREMENTS.md; Phase 70 closed in ROADMAP.md/STATE.md; Phase 71 named next"
affects: [71-engine-fixes-default-value-typealias]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Pre-existing-vs-regression triage via direct reproduction: for any gate failure in a module the phase's
      own frozen-boundary file list doesn't touch, reproduce the SAME failure in a disposable worktree at the
      commit immediately before the phase began (same cached GRADLE_USER_HOME, --offline) before classifying
      it as pre-existing -- never infer this from the file list alone"

key-files:
  created:
    - .planning/phases/70-ground-truth-spike-real-gradle-kmp-build/evidence/70-04-gate-and-scope.txt
    - .planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-GATE-EVIDENCE.md
    - .planning/phases/70-ground-truth-spike-real-gradle-kmp-build/deferred-items.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Classified all three both-legs gate failures (:kettle-runtime:compileTestScala compile error;
    DataObjectFixtureTest/RequestBodyFixtureTest in kettle-testkit) as PRE-EXISTING, not a Phase 70 regression
    -- proven by direct reproduction in a disposable worktree at commit 7df34e90 (the last v0.9 commit, one
    commit before Phase 70's first commit), using the gate's own cached GRADLE_USER_HOME. Logged to a new
    deferred-items.md, not fixed -- both modules are outside this phase's own frozen boundary
    (SCOPE-MAIN-SRC-FILES: 0) and outside its scope (KMP-01's four success criteria, not a general
    engine-hardening pass)."
  - "Corrected a wrong planning-time assumption in the plan's own scope-guard: the literal
    'SCOPE-PREMATURE-BOOKKEEPING-FILES' grep (.planning/{REQUIREMENTS,ROADMAP,STATE}.md touched after the
    bookkeeping anchor) measures 2, not the plan's assumed 0 -- ROADMAP.md/STATE.md were touched by
    70-01/70-02/70-03's own closing commits, but ONLY via the same established, already-disclosed per-plan
    hand-edit convention every prior plan in this phase (and every prior phase in this project's history)
    follows (ticking that plan's own line-item, updating Current Position). REQUIREMENTS.md itself -- the
    actual KMP-01 bookkeeping target -- was touched by zero commits before this plan's own Task 3, confirmed
    directly. Reported the real, literal number honestly in the scope-proof prose, and a corrected, narrower
    (textually-intended, per the plan's own must_haves truth 'only KMP-01 is considered') definition in the
    Machine-readable block, exactly matching 70-01's own SCOPE-BUILD-FILES precedent."
  - "KMP-01 ticked [x]/Validated: all four clauses of its own literal text walked individually against
    measured evidence in 70-GATE-EVIDENCE.md's Bookkeeping call section, including the inference-chain limit
    on clause (b) (no direct isExpect IR-node count, out of scope for every plan in this phase) disclosed
    honestly rather than silently treated as satisfied. 'A red gate' blocking condition argued explicitly, not
    asserted: judged NOT to hold since all three failures are confirmed pre-existing and outside every module
    KMP-01's own clauses depend on."

patterns-established:
  - "Pre-existing-vs-regression triage via direct reproduction at the pre-phase commit (see tech-stack.patterns)"

requirements-completed: [KMP-01]

# Metrics
duration: ~3h (gate run itself ~1h55m per leg, concurrent; plus scope proof, triage, and writeup)
completed: 2026-10-07
---

# Phase 70 Plan 04: Ground-Truth Spike Closing — Blanket Gate, Gate Evidence, KMP-01 Bookkeeping Summary

**Both-legs blanket gate run against Phase 70's real HEAD (`GATE-OVERALL: FAIL`, all three failures independently confirmed pre-existing by direct reproduction at the pre-Phase-70 commit, none in a module Phase 70 touches), `70-GATE-EVIDENCE.md` rendering all four ROADMAP success criteria PASS, and KMP-01 ticked `[x]`/Validated with Phase 71 named next.**

## Performance

- **Duration:** ~3h (the blanket gate itself ran ~1h55m per leg, concurrently; remaining time: scope proof,
  failure-triage reproduction, evidence/gate-evidence writeup, bookkeeping edits)
- **Completed:** 2026-10-07
- **Tasks:** 3/3
- **Files modified:** 6 (2 new evidence files, 1 new deferred-items.md, REQUIREMENTS.md, ROADMAP.md, STATE.md)

## Accomplishments

- Ran the full `scripts/blanket-gate.sh` (default args) on both Scala legs against `HEAD=e34b2d9c`, after
  first discovering and cleaning up a stale, incomplete `.gate-worktrees` pair left over from a session
  interrupted before this plan's own first commit.
- Independently confirmed, by reproducing each failure in a disposable worktree at `7df34e90` (one commit
  before Phase 70 began, same cached `GRADLE_USER_HOME`, zero re-download), that all three gate failures
  (`:kettle-runtime:compileTestScala`'s compile error; two `kettle-testkit` test failures) PRE-DATE Phase 70
  and live in modules this phase's own commits never touch — not a regression caused by this phase.
- Computed the phase's real scope from attribution-filtered git history: 15 phase commits, 21 files, 0
  `/src/main/` files, 2 build files, 5 test files, 0 foreign commits, 0 `REQUIREMENTS.md` touches before this
  plan.
- Wrote `70-GATE-EVIDENCE.md`: SC1–SC4 all re-confirmed PASS (unchanged by the gate), and the KMP-01
  bookkeeping call argued clause-by-clause against measured evidence, including an explicit, written argument
  for why "a red gate" blocking condition does NOT hold here.
- Hand-edited `REQUIREMENTS.md` (KMP-01 ticked `[x]`/Validated), `ROADMAP.md` (Phase 70 closed, all four plans
  ticked, Progress narrative pointing to Phase 71), and `STATE.md` (frontmatter rewritten for Phase 70's
  close) — zero `gsd-tools` state/roadmap/requirements-mutating subcommand invoked.

## Task Commits

Each task was committed atomically:

1. **Task 1: Run both-legs blanket gate and compute phase scope** — `7396275a` (docs)
2. **Task 2: Write 70-GATE-EVIDENCE.md** — `ae0358e3` (docs)
3. **Task 3: Execute the KMP-01 bookkeeping call** — `a970a4ff` (docs)

## Files Created/Modified

- `.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/evidence/70-04-gate-and-scope.txt` — both-legs
  gate transcript, per-module JUnit XML counts, failure triage (with direct-reproduction proof), scope proof
- `.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-GATE-EVIDENCE.md` — SC1–SC4 verdicts, frozen
  boundary, new findings, carried-forward risks, KMP-01 bookkeeping call, what this phase does NOT claim
- `.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/deferred-items.md` — three pre-existing,
  out-of-scope gate failures, logged not fixed
- `.planning/REQUIREMENTS.md` — KMP-01 ticked `[x]`/Validated, Traceability row, Coverage counts
- `.planning/ROADMAP.md` — Phase 70 checklist ticked, all four plan entries ticked, Progress narrative rewritten
- `.planning/STATE.md` — frontmatter `status`/`milestone_name`/`stopped_at`/`last_updated`/`last_activity`
  rewritten for Phase 70's close (including a bridging entry for 70-03's own close, which had not updated
  these specific frontmatter fields)

## Decisions Made

See `key-decisions` in the frontmatter above: (1) all three gate failures classified pre-existing via direct
reproduction, logged to `deferred-items.md`, not fixed; (2) the plan's own `SCOPE-PREMATURE-BOOKKEEPING-FILES`
assumption corrected from a literal grep's raw 2 to a narrower, textually-intended 0 (REQUIREMENTS.md/
phase-checklist/gsd-tools-subcommand only), fully disclosed in both evidence files; (3) KMP-01 ticked after an
explicit, written, clause-by-clause argument, including why a literally-red gate does not block the tick.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Cleaned up a stale, incomplete `.gate-worktrees` pair before starting the real gate run**
- **Found during:** Task 1, pre-flight
- **Issue:** A `.gate-worktrees/{lts,latest}` pair already existed on disk, both detached at the current HEAD,
  with no `.status` files and no live process — leftover from a session interrupted before any 70-04 commit
  existed (per this plan's own note). `blanket-gate.sh`'s own `setup_worktree` would have handled this
  automatically (it force-removes and re-adds), but the stale `logs/*.status`/`logs/summary.txt` files from an
  even older (2026-10-01, Phase 69) run were also present and needed clearing first to avoid a stale
  completion signal.
- **Fix:** `git worktree remove --force` both, `git worktree prune`, removed the stale log/status files, then
  ran the real gate.
- **Files modified:** none (working-tree hygiene only, no repo files)
- **Verification:** `git worktree list` showed only the main + agent worktrees before starting; the real gate
  run's own `.start`/`.end`/`.status` files were freshly written.
- **Committed in:** N/A (pre-flight hygiene, not a commit-worthy change)

**2. [Rule 1 - Bug, applied to this plan's own verification assumption] Corrected the
`SCOPE-PREMATURE-BOOKKEEPING-FILES` expectation from a literal 2 to a narrower, intended 0**
- **Found during:** Task 1, scope proof
- **Issue:** The plan's own `important_context` literal grep command (`.planning/{REQUIREMENTS,ROADMAP,
  STATE}.md` touched after the bookkeeping anchor) returns `2`, not the plan's assumed `0` — ROADMAP.md/
  STATE.md were touched by 70-01/70-02/70-03's own closing commits.
- **Fix:** Per-commit inspection confirmed all three touches are the SAME established, already-disclosed
  per-plan hand-edit convention (ticking that plan's own ROADMAP line-item, updating STATE.md's Current
  Position) every prior plan in this phase — and every prior phase in this project's multi-year history —
  follows; `.planning/REQUIREMENTS.md` itself (the actual KMP-01 bookkeeping target) was touched by zero
  commits before this plan's own Task 3. Reported the raw, literal `2` honestly in the Scope proof prose
  (never hidden), and a corrected, narrower, textually-intended definition (REQUIREMENTS.md / phase-level
  ROADMAP checklist / gsd-tools mutating subcommand, all `0`) in the Machine-readable block, mirroring
  70-01's own `SCOPE-BUILD-FILES` 0→1 correction precedent exactly.
- **Files modified:** `evidence/70-04-gate-and-scope.txt`, `70-GATE-EVIDENCE.md` (both disclose this reasoning
  in full under their own `## Boundary observations` / `## Frozen boundary` sections)
- **Verification:** `grep -c` re-run against `.planning/REQUIREMENTS.md` alone (not ROADMAP/STATE) confirms 0
  commits before this plan's own Task 3 — the guard's real target holds with zero exceptions.
- **Committed in:** `7396275a` (Task 1), `ae0358e3` (Task 2)

---

**Total deviations:** 2 (1 pre-flight hygiene fix, 1 corrected planning-time scope-guard assumption).
**Impact on plan:** Neither weakens any claim or verdict — the stale-worktree cleanup was pure hygiene with no
effect on the real gate's own measurement; the scope-guard correction is fully disclosed with its raw,
literal number never hidden, and the actual guard it was meant to protect (no premature REQUIREMENTS.md tick,
no `gsd-tools` mutating subcommand) holds with zero exceptions, independently confirmed.

## Issues Encountered

- The both-legs blanket gate came back `GATE-OVERALL: FAIL` (not a clean PASS). Rather than treating this as
  blocking, each of the three failures was individually, directly reproduced against a disposable worktree at
  the commit immediately before Phase 70 began (`7df34e90`), using the gate's own cached `GRADLE_USER_HOME` —
  confirming all three are pre-existing and unrelated to this phase's own changes before writing any verdict,
  per this plan's own explicit instruction that a genuine regression (not found here) would need fixing first.
- Plan 70-03's own closing commit had updated STATE.md's `## Current Position` section but not its
  frontmatter `stopped_at`/`last_activity` fields (a gap, not this plan's own defect) — bridged with a short
  "Previously:" entry for 70-03's own close so the frontmatter narrative chain stays continuous, rather than
  jumping directly from this plan's own new entry to 70-01's older one.
- `STATE.md`'s frontmatter has never been strictly valid standard YAML (confirmed independently: the
  file's content BEFORE this plan's own edits already fails a strict `yaml.safe_load` parse, for the same
  reason — an unquoted multi-line plain scalar containing a bare `word: ` sequence partway through, a
  pre-existing characteristic unrelated to this plan's own edits, consistent with this project's own
  repeatedly-documented finding that `gsd-tools` cannot reliably parse this file). Not a regression introduced
  here; not fixed, out of this plan's own scope.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- Phase 70 is FULLY CLOSED (4/4 plans), all four ROADMAP success criteria measured PASS, KMP-01 Validated.
  This closes the PHASE only, not the v0.10 milestone.
- Phase 71 (Engine Fixes — Default-Value Fidelity & Typealias Alias-Name Preservation) is the genuinely next
  plannable phase, depending on Phase 70's now-confirmed-correct extraction baseline (`70-VERDICT.md`,
  `70-GATE-EVIDENCE.md`). Not yet planned — run `/gsd:plan-phase 71`.
- Three pre-existing, out-of-scope gate findings are now tracked in `deferred-items.md`
  (`:kettle-runtime:compileTestScala`'s compile error; `DataObjectFixtureTest`/`RequestBodyFixtureTest`'s two
  `kettle-testkit` failures), unassigned to any phase — a future general-engine-hardening pass should check
  this list before assuming a clean baseline.
- No blockers for Phase 71: both engine gaps it targets (KMP-04 default-value fidelity, KMP-05 typealias
  alias-name preservation) are already located and diagnosed by this milestone's own research, and now land
  against a confirmed-correct, gate-validated extraction baseline.

---
*Phase: 70-ground-truth-spike-real-gradle-kmp-build*
*Completed: 2026-10-07*

## Self-Check: PASSED

All four claimed files found on disk (`evidence/70-04-gate-and-scope.txt`, `70-GATE-EVIDENCE.md`,
`deferred-items.md`, this `70-04-SUMMARY.md`) and all three claimed task commit hashes (`7396275a`,
`ae0358e3`, `a970a4ff`) confirmed present in `git log --oneline --all`.
