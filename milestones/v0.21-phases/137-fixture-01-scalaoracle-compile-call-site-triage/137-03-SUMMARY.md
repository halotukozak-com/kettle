---
phase: 137-fixture-01-scalaoracle-compile-call-site-triage
plan: 03
subsystem: testing
tags: [gsd-bookkeeping, triage, scalaoracle, fixture-migration]

requires:
  - phase: 137-02
    provides: exhaustive 127-file/292-site 137-TRIAGE.md with checker GREEN
provides:
  - FIXTURE-01 ticked Complete in REQUIREMENTS.md with real measured totals
  - Dated premise corrections (Cluster 1/2/3/4, Phase 138 two-mode scope, FIXTURE-02b/03 exception list)
    applied to REQUIREMENTS.md and ROADMAP.md
  - STATE.md Current Position replaced to point Phase 138 re-planning at the real counts
affects: [138-fixture-02a-build-prove-new-fixture-infra, 139-fixture-02b-bulk-migration-wave, 140-fixture-02b-closing-final-re-grep]

tech-stack:
  added: []
  patterns: []

key-files:
  created: []
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "FIXTURE-01 ticked Complete only after an independent, fresh re-run of 137-check.sh (not trusting 137-02-SUMMARY.md) printed TRIAGE COMPLETE, an independent arithmetic recount from the raw 137-TRIAGE.md table matched the generated S-rows exactly, and the zero-source-edit scope guard passed."
  - "Phase 138's ROADMAP scope text is corrected in place (dated note under SC2) rather than rewritten, preserving the original rounded estimate alongside the real measured number for audit trail."

requirements-completed: [FIXTURE-01]

duration: ~25min
completed: 2026-11-07
---

# Phase 137 Plan 03: Closing Gate & Bookkeeping Summary

**FIXTURE-01 ticked Complete after an independent re-verification of the 127-file/292-site triage; ROADMAP/REQUIREMENTS premises corrected with the real Cluster 1 count (79f/156s, not ~164/81) and STATE.md repointed at re-planning Phase 138 from those numbers.**

## Performance

- **Duration:** ~25 min
- **Completed:** 2026-11-07T22:40:51Z
- **Tasks:** 2 (Task 1: closing gate / scope guard, read-only; Task 2: bookkeeping edits)
- **Files modified:** 3 (`.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`)

## Accomplishments

- Independently re-ran `137-check.sh` fresh (not trusting 137-02-SUMMARY.md): `TRIAGE COMPLETE`
  (T-rows=127 sites=292 bad=0, S/V/M/H-rows all matching, `live_drift_vs_snapshot=no`).
- Independent arithmetic recount straight from `137-TRIAGE.md`'s raw table (bypassing the checker) matched
  the generated S-rows exactly: C1=79f/156s, C2=12f/27s, C3=24f/91s, C4=8f/11s, C5=3f/4s, C6=1f/3s.
- Live re-grep (`ScalaOracle.compile(` across `*.kt`, excluding `/build/`) returned 292 occurrences / 127
  files — zero drift against the frozen snapshot.
- Scope guard confirmed this phase's 8 commits (`87fcec5b`/`50ecfdbe`/`385b5913`/`98bc750b`/`33b45617`/
  `e788e3a4`/`22768246` plus this plan's own closing commit `c52bfffd`) touch only
  `.planning/phases/137-.../` and the 3 declared bookkeeping files — zero `.kt`/`*/src/*` edits by this
  phase.
- FIXTURE-01 ticked Complete in `REQUIREMENTS.md`; dated premise corrections (2026-11-07) applied to the
  Cluster 1/2/3/4 bullets, the FIXTURE-02b/FIXTURE-03 exception-list note, and the traceability row.
- `ROADMAP.md`'s Phase 137 section updated to 3/3 plans complete with per-plan results and a `Status` line;
  Phase 138's SC2 carries the dated two-mode correction (`new-plugin-derive` +
  `new-plugin-derive(derived-jar-mode)`); Phase 139/140 each carry the same dated exception-list correction;
  Progress row set to `3/3 | Complete | 2026-11-07`.
- `STATE.md`'s `## Current Position` replaced (not stacked) with a new Phase 137 closure paragraph; the
  prior top paragraph (Phase 141) shifted down one slot, and the paragraph that was directly above
  `Previously:` (Phase 136) shifted below it, per the file's own rotation convention.

## Task Commits

This plan's own tasks:

1. **Task 1: Closing gate re-check and scope guard** — no commit (read-only verification task; all checks
   passed, see Gate Outputs below).
2. **Task 2: Bookkeeping edits** — `c52bfffd` (docs(137-03): close Phase 137, FIXTURE-01 complete
   (C1=79/156)) — exactly the 3 declared files (`git show --name-only --format=` confirmed).

**Plan metadata:** this SUMMARY itself is committed separately with an explicit pathspec (see below).

Phase 137's prior plans' commits (for the full phase record): `87fcec5b`/`50ecfdbe`/`385b5913` (137-01),
`98bc750b`/`33b45617`/`e788e3a4`/`22768246` (137-02). All 8 commits (including `c52bfffd`) end with the
required `Co-Authored-By: Claude Sonnet 5 <noreply@anthropic.com>` trailer — independently verified with
`git log -1 --format=%B <sha>` on each.

## Gate Outputs (Task 1, verbatim)

```
$ bash 137-check.sh
T-rows=127 sites=292 bad=0 (expect 127 292 0)
path:count set == snapshot
duplicate paths=0
S-rows files=127 sites=292 site-level=292 mismatches=0 (expect 127 292 292 0)
V-rows files=127 sites=292 (expect 127 292)
M-rows=4 split-mismatches=0 (expect any 0)
H-rows == hand-read queue
live_drift_vs_snapshot=no
TRIAGE COMPLETE
```

Independent recount from the raw `137-TRIAGE.md` table (bypassing the checker script):
`C1 79 156 / C2 12 27 / C3 24 91 / C4 8 11 / C5 3 4 / C6 1 3` — matches the `S-C<n>` rows exactly.

Live re-grep: `ScalaOracle.compile(` occurrences = 292, files = 127 — identical to the frozen snapshot
(`N_FILES=127`, `N_SITES=292` in `137-SNAPSHOT.txt`). No drift to disclose.

### Scope guard

- **4a** (this phase's own commits touch only `$PD/`): `git log --format=%H $BASE..HEAD --grep='(137-0' |
  xargs -n1 git show --name-only --format= | grep -v '^$' | grep -v "^$PD/"` printed nothing — PASS.
- **4b** (`git diff --stat $BASE..HEAD -- '*/src/*' '*.kt'`): NOT empty — 3 files changed
  (`kettle-mapper/.../SealedHierarchySynthesis.kt`, `kettle-model/.../KotlinDecls.kt`,
  `kettle-model/.../KTypeRefTest.kt`). Every contributing commit was checked and is foreign:
  `70f945c6`/`f4ca64ab`/`e0501261`/`2bac46b2`, all subject-prefixed `(135-01)`/`(135-03)` — the concurrent
  Phase 135 (KTypeRef Sealed-Hierarchy Remodel) session, not this phase. Disclosed, not re-triaged, per the
  plan's own instruction.
- **4c** (newly dirty entries since the snapshot, excluding `$PD/`):
  `comm -13 137-SNAPSHOT-dirty.txt <(git status --short | ...)` printed nothing — every currently-dirty
  foreign file (the ~38+ unrelated idiomatic-cleanup/Phase-135-sibling files noted in the dispatch) was
  already dirty at snapshot time; zero newly-dirty entries to disclose.
- `git status --short -- $PD/` printed nothing before this plan's own edits (clean).
- **4d** (`find $PD -name __pycache__`): empty — PASS.

Both automated verify commands for Task 1 and Task 2 (as written in `137-03-PLAN.md`) were run and passed.

## Files Created/Modified

- `.planning/REQUIREMENTS.md` — FIXTURE-01 ticked `[x]` Complete with the real 127f/292s totals and
  per-cluster breakdown; Cluster 1/3/4 bullets got dated `measured`/`Corrected 2026-11-07` sentences;
  Cluster 2 bullet replaced with the dated hand-resolved-residue redefinition; FIXTURE-02b and FIXTURE-03
  entries each got an indented dated correction line naming the real exception-list scope (Cluster 3 + every
  b-verdict file, 35 files/117 sites + Cluster 5/6); traceability row set to `Complete`.
- `.planning/ROADMAP.md` — Phase 137 summary-list line ticked; Phase 137 section got a dated SC1 correction
  paragraph, `3/3 plans complete`, 3 ticked plan lines with one-line results, and a `Status` line; Phase
  138's SC2 got the dated two-mode correction; Phase 139 and Phase 140 each got the same dated
  exception-list correction paragraph after their success criteria; Progress row set to
  `3/3 | Complete | 2026-11-07`.
- `.planning/STATE.md` — `## Current Position`'s top paragraph replaced with a new Phase 137 closure
  summary; the previously-top Phase 141 paragraph shifted to second position; the paragraph that sat
  directly above `Previously:` (Phase 136) shifted to directly below it — matching the file's own rotation
  convention (no paragraph stacked, no history paragraph's own text edited).

## Decisions Made

- Followed the plan's literal instruction to move "the old paragraph" in STATE.md: interpreted (and
  verified against the file's own prior rotation, e.g. the Phase 131/136 transition) as "whichever paragraph
  sits directly above `Previously:` crosses below it when a new paragraph is inserted at the top" — Phase 136
  (not Phase 141) ended up as the first paragraph after `Previously:`, with Phase 141 shifting to the second
  slot above `Previously:`. This is a mechanical rotation with zero content edits to either moved paragraph.
- Kept the Cluster 2 REQUIREMENTS.md correction's lead word lowercase (`corrected 2026-11-07...`) rather
  than capitalized, since the acceptance criterion's own grep check (`grep -n 'Cluster 2' ... | grep -c
  'corrected 2026-\|measured 2026-'`) is literal and case-sensitive.

## Deviations from Plan

None — plan executed exactly as written. No Rule 1-4 deviations triggered (this was a read-only gate task
plus hand-edited bookkeeping, with no code touched).

## Issues Encountered

None. The 4b scope-guard check (`*/src/*`/`*.kt` diff since `PHASE_BASE`) was non-empty as anticipated by
the plan itself — resolved per the plan's own instruction by naming the 4 contributing commits by SHA and
confirming each is foreign (concurrent Phase 135 session), not a defect in this phase's own work.

## User Setup Required

None.

## Next Phase Readiness

Phase 137 is fully closed (3/3 plans, FIXTURE-01 Complete). Per `kettle-gsd-phase-workflow`, a retroactive
`gsd-verifier` for Phase 137 should be dispatched next. Phase 138 (FIXTURE-02a) should be (re-)planned from
`137-TRIAGE.md`'s real measured numbers — 79 files/156 file-primary sites/154 site-level sites for Cluster
1, and the two-mode requirement (`new-plugin-derive` + `new-plugin-derive(derived-jar-mode)`) — rather than
the original ~164/81 research estimate, which ROADMAP.md and REQUIREMENTS.md now both carry as dated
corrections. Phases 135/139/140 (Threads B/C residuals) remain open and independent.

## Self-Check: PASSED

- `.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-03-SUMMARY.md` — FOUND (this
  file, written via the `Write` tool).
- Commit `c52bfffd` — FOUND in `git log --oneline --all`.
- `git show --name-only --format= c52bfffd` — confirmed exactly the 3 declared files
  (`.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`).
- All 8 of this phase's commits (`87fcec5b`, `50ecfdbe`, `385b5913`, `98bc750b`, `33b45617`, `e788e3a4`,
  `22768246`, `c52bfffd`) independently confirmed via `git log -1 --format=%B <sha>` to end with
  `Co-Authored-By: Claude Sonnet 5 <noreply@anthropic.com>`.
- `bash 137-check.sh` re-run fresh (not trusted from a prior SUMMARY) and printed `TRIAGE COMPLETE`.
- No `gsd-tools.cjs` WRITE subcommand was invoked at any point during this plan's execution — only
  read-only shell/grep/git commands and hand-edits via the `Edit`/`Write` tools were used for the
  bookkeeping updates.

---
*Phase: 137-fixture-01-scalaoracle-compile-call-site-triage*
*Completed: 2026-11-07*
