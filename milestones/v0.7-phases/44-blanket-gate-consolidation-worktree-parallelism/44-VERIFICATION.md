---
phase: 44-blanket-gate-consolidation-worktree-parallelism
verified: 2026-09-17T20:15:00Z
status: passed
score: 15/15 must-haves verified (13 VERIFIED outright; 2 VERIFIED-with-disclosed-caveat, see SC4 note)
---

# Phase 44: Blanket Gate Consolidation & Worktree Parallelism — Verification Report

**Phase Goal:** The milestone-end blanket gate runs faster without losing coverage — one `check` command
per Scala leg, both legs running concurrently in separate git worktrees instead of 8 module commands +
root `check`, run strictly sequentially.

**Verified:** 2026-09-17T20:15:00Z
**Status:** passed
**Re-verification:** No — initial verification

## Method

This is an independent, goal-backward check. I did not trust `44-GATE-EVIDENCE.md` or the SUMMARY files at
face value — I re-derived the same measurements myself from the actual repo state (re-ran the same `git
diff`/`git log` commands cited as evidence, read the raw evidence `.txt` files directly, inspected
`scripts/blanket-gate.sh`'s actual control flow, and checked live `git worktree list` / `git status`
output) and compared what I found against what the plans/SUMMARYs/GATE-EVIDENCE claimed.

## Goal Achievement

### Observable Truths (from PLAN frontmatter `must_haves`, all 3 plans)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | (44-01) Committed task-list diff proves root `check` covers every task the 8-command gate covered, zero-missing count | ✓ VERIFIED | `evidence/44-01-check-coverage-diff.txt` tail: `TASKS-IN-8-COMMAND-UNION-MISSING-FROM-ROOT-CHECK: 0`, `## Verdict: PASS` |
| 2 | (44-01) Task graph proven identical on both Scala legs | ✓ VERIFIED | Same file: `LEG-TASK-GRAPH-DIFF-LINES: 0`, 268 lines each leg |
| 3 | (44-01) `.gate-worktrees/` gitignored | ✓ VERIFIED | `.gitignore:59` — `.gate-worktrees/` |
| 4 | (44-02) Committed, executable `scripts/blanket-gate.sh` runs one `check --rerun-tasks` per leg, concurrently, in two ephemeral worktrees | ✓ VERIFIED | File exists, `-rwxr-xr-x`, 389 lines; `git worktree add --detach` at line 163; two `run_leg ... &` background launches at lines ~247-250 |
| 5 | (44-02) Script reads Scala versions from `gradle.properties`, not hardcoded | ✓ VERIFIED | Lines 107-108: `grep -E '^kettleScalaLtsVersion='` / `'^kettleScalaLatestVersion='` |
| 6 | (44-02) Each leg gets its own `GRADLE_USER_HOME` | ✓ VERIFIED | `GRADLE_USER_HOME="$guh"` used per-leg throughout (setup, run, cancel, `--stop`) |
| 7 | (44-02) Failed leg's worktree kept; cancelled leg's worktree removed; fully green removes both | ✓ VERIFIED | Read teardown logic directly (lines ~318-335): `if VERDICT_*="FAIL" then KEPT else git worktree remove --force`; `cancel_leg()` always leads to removal since a cancelled leg's status is never "FAIL" |
| 8 | (44-02) Script prints per-leg PASS/FAIL/CANCELLED summary with timestamps, exits non-zero on any non-pass | ✓ VERIFIED | `verdict=$VERDICT_LTS`, `OVERALL: $OVERALL` lines present; matches real transcripts |
| 9 | (44-02) Real smoke run proves both all-green and fail/cancel paths | ✓ VERIFIED | `44-02-smoke-green.txt` contains `OVERALL: PASS`; `44-02-smoke-failure-cancel.txt` contains `verdict=CANCELLED` |
| 10 | (44-03) Real, concurrent, both-legs gate run end-to-end with committed transcript | ✓ VERIFIED | `evidence/44-03-blanket-gate-run.txt`, 307 lines, 3 real attempts documented with full Gradle output references |
| 11 | (44-03) Legs' start/end intervals provably overlap | ✓ VERIFIED | Independently re-read: attempt 1 `leg=lts start=15:49:54Z end=16:53:22Z` / `leg=latest start=15:49:54Z end=16:53:35Z` — identical start, overlapping full duration; reproduced in attempts 2 and 3 |
| 12 | (44-03) Main checkout's `.planning` evidence byte-unchanged; worktree copies regenerated | ✓ VERIFIED | `44-03-isolation-proof.txt`: `MAIN-CHECKOUT-DIRTY-FILES: 0` (4/4 checks); independently confirmed current `git status` is clean (repo-status snapshot: clean) |
| 13 | (44-03) Neither leg's evidence-dir/cache paths collided | ✓ VERIFIED | `44-03-isolation-proof.txt` cross-leg diff section: same logical file, leg-suffixed names, genuinely different content (different Scala version + worktree-embedded path); `SHARED-CACHE-UNCHANGED: yes` |
| 14 | (44-03) Real measured before/after wall-clock comparison recorded | ✓ VERIFIED-WITH-CAVEAT | Recorded (`BEFORE-BOTH-LEGS-SEQUENTIAL-SECONDS: 7393`, `AFTER-BOTH-LEGS-CONCURRENT-SECONDS: 3821`) — but honestly disclosed as an approximation, not a clean green-vs-green pair (see SC4 note below) |
| 15 | (44-03) SPEED-01/SPEED-02 ticked only after all four SCs have a *measured verdict* | ✓ VERIFIED | All four SCs do have a measured verdict (SC1/2/3 PASS, SC4 PARTIAL) — truth's literal wording requires a verdict exist, not that it be PASS; satisfied |

**Score:** 15/15 truths verified (13 clean, 2 verified with an honestly-disclosed caveat that does not
falsify the truth as literally worded)

### SC4 independent honesty check (explicitly requested)

I read `evidence/44-03-blanket-gate-run.txt` directly rather than trusting `44-GATE-EVIDENCE.md`'s prose.
Confirmed independently:
- All three real attempts recorded `OVERALL: FAIL` (grep: 3 occurrences, zero `OVERALL: PASS`).
- Attempt 1: `leg=lts verdict=FAIL` / `leg=latest verdict=CANCELLED`, root cause a `GradleRunner`
  `@TempDir` teardown race in `ConsumerTransformCachingTest`, confirmed non-regression via a described
  standalone diagnostic re-run (`BUILD SUCCESSFUL in 5m 4s`, all 4 methods passed in isolation).
- Attempts 2 and 3: both legs hit real `HTTP 429 Too Many Requests` from `repo.maven.apache.org` /
  `plugins.gradle.org` (grep-counted: 46-118 occurrences per leg per attempt, both legs independently).
- The `AFTER-BOTH-LEGS-CONCURRENT-SECONDS: 3821` figure is explicitly sourced from attempt 1's `124
  actionable tasks: 124 executed` LTS summary — i.e., the full task graph ran to completion even though the
  leg ultimately failed (a real number, not a partial/truncated run masquerading as complete).
- The document's own verdict is `## Verdict: PARTIAL`, and the stated reasoning ("no attempt achieved a
  clean, both-legs-green completion in three real tries... a PASS verdict would overstate what was actually
  measured") matches what the raw transcript actually shows.

**Conclusion: the SC4 PARTIAL verdict is honestly earned, not dressed up as a pass.** Nothing in the raw
evidence contradicts the PARTIAL characterization; if anything the evidence is more conservative than
necessary (a strict reading of the ROADMAP's own SC4 wording — "quoted before and after... showing a real
reduction" — arguably would have permitted a PASS, since a real reduction *was* quoted; the team chose the
stricter, self-imposed bar of "no clean green run = not PASS" and disclosed it plainly rather than taking
the easier win).

### SPEED-01/SPEED-02 tick-correctness check (explicitly requested)

Read `.planning/REQUIREMENTS.md` lines 31-40 directly (not paraphrased from the SUMMARY):

- **SPEED-01** literal wording: "The milestone-end blanket gate runs as a single `check` command per Scala
  leg instead of 8 module commands + root `check`, identical coverage" — no wall-clock/completion clause.
  Gated by the plan's own bookkeeping call on SC1 alone. SC1 is genuinely PASS (independently re-verified
  above). **Tick is licensed.**
- **SPEED-02** literal wording: "Both Scala matrix legs of the blanket gate run concurrently in separate
  git worktrees instead of strictly sequentially, with per-leg evidence-dir/derived-jar paths isolated to
  avoid collision" — again no wall-clock/completion clause. Gated on SC2 + SC3, both genuinely PASS
  (independently re-verified above). **Tick is licensed.**
- Cross-referenced the project's own known recurring bug (multi-plan requirements ticked before actually
  done, per MEMORY.md `project_kettle_requirements_bug`): here SPEED-01/02 are terminal-phase (44-03) ticks
  made in the CLOSING plan after all three of the phase's plans completed and all four SCs had been
  measured — not a mid-phase premature tick. `REQUIREMENTS.md`'s own Traceability table (`SPEED-01 | Phase
  44 | Validated`, `SPEED-02 | Phase 44 | Validated`) and Coverage block (`5/11`, incrementing by exactly
  2) are internally consistent with this being the terminal tick, not an early one.

**Conclusion: the tick is genuinely licensed by the requirements' own literal wording, not a premature or
overreaching tick.** This is a defensible, checked reading (confirmed by the SUMMARY's own explicit
statement that this was "a deliberate, checked reading, not an assumption") rather than a case of the
known requirements-bookkeeping bug pattern recurring.

### Frozen-boundary check (explicitly requested, re-run independently)

Ran the exact commands cited in `44-GATE-EVIDENCE.md`'s `## Frozen boundary` section myself, fresh:

```
$ git log --oneline -1 9a54de5e^
c8642584 docs(state): record phase 42 context session

$ git diff --name-only 9a54de5e^..HEAD -- '*.gradle.kts' 'gradle.properties' 'kettle-*/src'
(empty)

$ git diff --name-only 9a54de5e^..HEAD | grep -v '^\.planning/' | grep -v '^docs/'
.gitignore
scripts/blanket-gate.sh
```

**Identical output to what's quoted in `44-GATE-EVIDENCE.md`.** Confirmed independently: zero
`build.gradle.kts`/`gradle.properties`/`kettle-*/src` changes anywhere in the phase's commit range; the
only non-`.planning`/non-`docs` files touched are `.gitignore` (one new ignore line) and the new
`scripts/blanket-gate.sh`. Current working tree is also clean (`git status` snapshot at session start:
clean). **The frozen-boundary claim is true**, which is what keeps Phase 45 (which does edit
`build.gradle.kts`/`gradle.properties`) conflict-free.

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `.gitignore` | `.gate-worktrees/` entry | ✓ VERIFIED | Line 59 |
| `evidence/44-01-check-coverage-diff.txt` | SC1 diff, zero-missing count | ✓ VERIFIED | Contains required string verbatim |
| `scripts/blanket-gate.sh` | Executable orchestrator, ≥150 lines, `kettleScalaLtsVersion` | ✓ VERIFIED | 389 lines, `rwxr-xr-x`, contains pattern |
| `evidence/44-02-smoke-green.txt` | All-green transcript | ✓ VERIFIED | Contains `OVERALL: PASS` |
| `evidence/44-02-smoke-failure-cancel.txt` | Fail/cancel transcript | ✓ VERIFIED | Contains `verdict=CANCELLED` |
| `evidence/44-03-blanket-gate-run.txt` | Full 3-attempt real run transcript | ✓ VERIFIED | 307 lines, contains `wall-clock-both-legs=` |
| `evidence/44-03-isolation-proof.txt` | SC3 zero-collision measurement | ✓ VERIFIED | Contains `MAIN-CHECKOUT-DIRTY-FILES: 0` |
| `44-GATE-EVIDENCE.md` | Per-SC verdicts | ✓ VERIFIED | Contains `## SC4`, all four SC sections present, verdicts match raw evidence |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `.gitignore` | `scripts/blanket-gate.sh` | `.gate-worktrees/` path | ✓ WIRED | Script creates worktrees under `.gate-worktrees/{lts,latest}`, gitignored, confirmed empty `git status --porcelain` after real runs |
| `44-01-check-coverage-diff.txt` | `44-GATE-EVIDENCE.md` | SC1 verdict quote | ✓ WIRED | GATE-EVIDENCE.md's SC1 section quotes the exact counts verbatim |
| `scripts/blanket-gate.sh` | `gradle.properties` | grep extraction | ✓ WIRED | Confirmed lines 107-108 |
| `scripts/blanket-gate.sh` | `.gate-worktrees/{lts,latest}` | `git worktree add --detach` | ✓ WIRED | Confirmed line 163; live `git worktree list` shows no leftover Phase-44-created worktrees (properly torn down) |
| `scripts/blanket-gate.sh` | per-leg Gradle daemons | `GRADLE_USER_HOME` + `--stop` | ✓ WIRED | Confirmed in `cancel_leg()` and `run_leg()` |
| `44-03-blanket-gate-run.txt` | `41-05-blanket-gate-scala-default.txt` | before/after wall-clock table | ✓ WIRED | BEFORE figures (7393s/5522s) sourced from 41-05 per the plan's own instruction; independently spot-checked format consistency |
| `44-GATE-EVIDENCE.md` | `.planning/REQUIREMENTS.md` | SPEED-01/02 bookkeeping call | ✓ WIRED | REQUIREMENTS.md lines 31-40 cite `44-GATE-EVIDENCE.md, SC1` and `SC2/SC3` exactly as the bookkeeping call states |

### Requirements Coverage

| Requirement | Source Plan(s) | Description | Status | Evidence |
|-------------|-----------------|--------------|--------|----------|
| SPEED-01 | 44-01, 44-02, 44-03 | Single `check`/leg replaces 8 module commands + root `check`, identical coverage | ✓ SATISFIED | SC1 PASS (0 missing tasks), mechanism confirmed running exactly one `check --rerun-tasks` per leg in all 3 real attempts |
| SPEED-02 | 44-02, 44-03 | Both legs run concurrently in separate worktrees, per-leg paths isolated | ✓ SATISFIED | SC2 PASS (overlapping timestamps, 3/3 attempts), SC3 PASS (zero collision, zero main-checkout mutation, 4/4 checks) |

No orphaned requirements: `REQUIREMENTS.md`'s Traceability table maps exactly SPEED-01 and SPEED-02 to
Phase 44, and both appear in at least one plan's `requirements:` frontmatter field (44-01: `[SPEED-01]`,
44-02/44-03: `[SPEED-01, SPEED-02]`).

### Anti-Patterns Found

None found as blockers. `scripts/blanket-gate.sh` was scanned for TODO/FIXME/placeholder/empty-return
patterns; the single "placeholder" string match is inside an explanatory comment describing why the script
*deliberately does not* hardcode a version (i.e., the opposite of a stub), not an actual stub.

### Human Verification Required

None strictly required for phase-goal achievement — all four success criteria have real, re-derivable
measured evidence (SC1-3 PASS confirmed independently; SC4 PARTIAL confirmed honestly-earned
independently). One item worth human awareness, not a verification gap:

1. **External rate-limiting risk for future gate runs**

   **Test:** Re-run `scripts/blanket-gate.sh` for real at full scale in the future.
   **Expected:** Either a clean `OVERALL: PASS`, or a repeat of the same named `429` contention against
   `repo.maven.apache.org`/`plugins.gradle.org` from `kettle-gradle-plugin`'s concurrent sbt/mill/scala-cli
   fixture-probe tests.
   **Why human:** This is an external, non-deterministic network dependency outside Kettle's own control;
   automated verification here can only confirm the finding was real and reproducible in the recorded
   evidence (which it was, independently re-checked), not predict future occurrence. Already flagged in
   both `44-GATE-EVIDENCE.md` and the 44-03 SUMMARY as a named risk inherited by Phase 45 — no new action
   needed from this verification beyond confirming it was disclosed honestly, which it was.

### Gaps Summary

No gaps block the phase goal. All three plans' must-haves are genuinely present, substantive, and wired;
SC1-3 are genuinely PASS on independent re-derivation of the same measurements; SC4's PARTIAL verdict is
honestly earned (all three real attempts genuinely failed to reach a clean green completion, for
non-regression reasons that were diagnostically confirmed, not merely asserted); the SPEED-01/SPEED-02
ticks are genuinely licensed by the requirements' own literal wording, which does not itself have a
wall-clock/completion clause; and the frozen-boundary claim (zero `build.gradle.kts`/`gradle.properties`/
`src` changes) is independently confirmed true via a fresh `git diff`, which is exactly what Phase 45 needs
to proceed conflict-free.

The one open thread — external Maven/Gradle-Plugin-Portal rate-limiting under concurrent legs — is
correctly scoped as future work (candidate Phase 45) rather than something this phase's own goal required
it to fix; the phase's goal was the mechanism (single `check`/leg, concurrent worktrees, isolated paths),
not a guaranteed-green run, and the mechanism itself is real, committed, executable, and proven to work
structurally (concurrency, isolation, coverage) under real failure conditions.

---

_Verified: 2026-09-17T20:15:00Z_
_Verifier: Claude (gsd-verifier)_
