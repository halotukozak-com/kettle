---
phase: 135-ktyperef-sealed-hierarchy-remodel
plan: 04
subsystem: build-gate
tags: [gradle, before-after-gate, ktyperef, ci, closing-plan]

requires: ["135-02", "135-03"]
provides:
  - "A head run of all 10 GATE_MODULES at PHASE_HEAD, diffed per testcase against Plan 02's committed GATE_BASE baseline"
  - "Derived kotlin-stdlib/kotlinx-coroutines-core-jvm jar name+CRC32 parity confirmation (both identical)"
  - "Head w: counts for kettle-model/kettle-mapper, confirmed not higher than base"
  - "Criterion 2/3 greps on committed PHASE_HEAD content, including the git-grep \\s compatibility caveat"
  - "Phase 135 closed: INVARIANT-06 Complete in REQUIREMENTS.md, ROADMAP.md phase block ticked with dated corrections, STATE.md Current Position/status rewritten"
affects: []

tech-stack:
  added: []
  patterns: []

key-files:
  created:
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/head/head-kettle-model.cases (and 9 sibling .cases files)
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/head/head-std.{names,crc}
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/head/head-co.{names,crc}
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/head/head-warnings.tsv
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/deferred-items.md
  modified:
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/135-GATE-EVIDENCE.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "The plan's own literal `\\s*` grep pattern does not match under `git grep -E` in this environment (silent 0-hit, not an error); re-ran criterion 2/3 greps via `git show PHASE_HEAD:<file> | grep -E` with explicit spaces instead, cross-checked against a direct read of the files that should have matched. Recorded as a grep-wrapper caveat, not a code defect, per the kettle-gsd-phase-workflow precedent."
  - "C3b (19 .copy() sites byte-identical) proven by a stronger method than the plan's per-site text match: since the scope guard already shows the entire PHASE_BASE..PHASE_HEAD range touches only 3 */src/* files, every one of the 10 files holding the 19 sites is file-level byte-identical (0 diff lines each) between the two SHAs — this subsumes per-line text matching."
  - "Warnings were re-measured fresh in the head worktree rather than cited from 135-03's own earlier measurement of the same numbers, per the skill's citation-staleness caution; both came back identical (kettle-model 50, kettle-mapper 6)."
  - "STATE.md's frontmatter status: and ## Current Position were each given a new top entry (Phase 135), with all prior entries (Phase 141, Phase 137, the Previously: chain) left completely unchanged underneath — matching the minimal-insertion pattern Phase 137's own closing commit (c52bfffd) used, not a full rewrite of the multi-thousand-line historical ledger."

requirements-completed: ["INVARIANT-06"]

duration: ~35min (across a session-reset gap; background gate ran unattended for most of its wall-clock time)
completed: 2026-11-08
---

# Phase 135 Plan 04: KTypeRef Sealed-Hierarchy Remodel — Closing Gate Summary

**PHASE_HEAD `3095dee6` before/after gate across all 10 GATE_MODULES (both real KTypeRef producers included) is byte-identical per testcase apart from the 3 allowed new Shape tests; derived jars and warning counts match exactly; INVARIANT-06 ticked Complete.**

## Performance

- **Duration:** ~35 min of active work (spanning a 5-hour session-reset gap while the background gate ran)
- **Tasks:** 2/2 completed
- **Files modified:** 20 (15 new `head/` artifacts + `135-GATE-EVIDENCE.md` in Task 1; `deferred-items.md` + `REQUIREMENTS.md` + `ROADMAP.md` + `STATE.md` in Task 2)

## Accomplishments

- Ran a real `./gradlew :$m:test --rerun --continue --no-build-cache --console=plain` per module, one invocation per module in `GATE_MODULES` order, as a single background job in a detached worktree at `PHASE_HEAD` (`3095dee6`), with `~/.kettle/consumer-cache` cleared first per `CACHE_SERIAL: yes`.
- Confirmed ancestry (`PHASE_BASE` → `GATE_BASE` → `PHASE_HEAD`) and classified all 21 commits in range individually via `git show --stat`: 10 Phase-135-owned, 11 foreign (all Phase 137/131 docs-only, zero `*/src/*` footprint).
- Scope guard: the entire 21-commit range touches exactly 3 `*/src/*` files (`KotlinDecls.kt`, `KTypeRefTest.kt`, `SealedHierarchySynthesis.kt`); comment-hygiene grep = 0.
- Per-module `.cases` diff against Plan 02's `baseline/`: **9 of 10 modules byte-identical**; `kettle-model` differs by exactly the 3 allowed `KTypeRefTest` Shape tests, all PASS. Both real producers (`kettle-compiler-plugin`, `kettle-metadata-frontend`) explicitly confirmed identical.
- Derived `kotlin-stdlib-derived.jar` (1584 entries) and `kotlinx-coroutines-core-jvm-derived.jar` (1088 entries): entry names AND CRC32s identical base vs head — no nondeterminism finding needed.
- `w:` warning counts re-measured fresh in the head worktree: `kettle-model` 50 (base 50), `kettle-mapper` 6 (base 6) — not higher.
- Criterion 2 (exact `KTypeRef`/`Shape` structure) and criterion 3 (old null-check migrated, `.copy()` sites untouched) greps run against committed `PHASE_HEAD` content; found and worked around a `git grep -E`/`\s` compatibility gap in this environment (documented, not a code defect).
- Wrote `deferred-items.md` (items a-e: flat-bridge callers, 2 foreign-dirty test-side null-checks, `isTypeParameterRef` boolean reads kept on the computed property by design, no new structural siblings observed, Phase 125's own deferred item (b) marked RESOLVED).
- Closed Phase 135 in ROADMAP.md (phase checkbox, 4 plan lines, Progress row, 3 dated correction notes under criteria 2-4), ticked INVARIANT-06 Complete in REQUIREMENTS.md (bullet + traceability row), and rewrote STATE.md's `status:` frontmatter and `## Current Position` with a new top entry, leaving every prior entry (including the `Previously:` chain) unchanged underneath.

## Task Commits

1. **Task 1: Head run, per-testcase diff, derived jars, criterion greps, scope guard** — `0c7749c7` (docs)
2. **Task 2: Deferred items, ROADMAP/REQUIREMENTS corrections, close INVARIANT-06, STATE** — `980a2db7` (docs)

## Files Created/Modified

- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/135-GATE-EVIDENCE.md` — `PHASE_HEAD` SHA, commit attribution, scope guard, head-run table, per-testcase verdict, derived-jar/warning comparison, criteria 2-4 verdicts, gate verdict PASS.
- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/head/*` — 10 `.cases` files + jar name/CRC listings + warnings TSV, all captured at `PHASE_HEAD`.
- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/deferred-items.md` — items (a)-(e).
- `.planning/REQUIREMENTS.md` — INVARIANT-06 ticked `[x]` Complete, traceability row updated.
- `.planning/ROADMAP.md` — Phase 135 checkbox ticked, 4-plan list, Progress row `4/4 | Complete | 2026-11-08`, dated corrections under criteria 2-4.
- `.planning/STATE.md` — `status:` frontmatter and `## Current Position` each given a new Phase 135 top entry.

## Decisions Made

See key-decisions above. No architectural decisions were needed — this plan is pure measurement and bookkeeping, following Plan 03's already-landed remodel.

## Deviations from Plan

### Auto-fixed issues

**1. [Rule 3 - blocking tooling gap] `git grep -E`'s `\s` does not match in this environment**
- **Found during:** Task 1, criterion 2/3 greps (C3a/C3c)
- **Issue:** The plan's literal grep patterns use `\s*` inside `git grep -E ...`. Confirmed via a direct comparison that `git grep -E 'packageName\s*==\s*null' <SHA>` returns 0 hits on a file independently confirmed (via `git show <SHA>:<file> | grep -E` with explicit spaces, and via a direct `Read`) to contain that exact text — a silent `git grep`/`\s` compatibility gap, not a code defect.
- **Fix:** Re-ran every affected grep via `git show PHASE_HEAD:<file> | grep -nE <pattern-with-explicit-spaces-instead-of-\s>`, cross-checked results against the known-correct hit set from Plan 01's own census. Recorded the caveat and the corrected methodology in `135-GATE-EVIDENCE.md`'s Criteria section, per the `kettle-gsd-phase-workflow` grep-miswrapper precedent.
- **Files modified:** `135-GATE-EVIDENCE.md` only — no source change.
- **Commit:** `0c7749c7`

### Foreign-dirty disclosure

39 tracked foreign-dirty entries present throughout this plan's run (the same ~39-40-entry set Plans 01-03 recorded, belonging to other concurrently-running sessions — idiomatic-cleanup sweep, an in-progress `kettle-util/IO.kt` rename staged `AM`). None were staged, inspected-as-ours, reverted, or committed by this plan; both of this plan's commits used explicit pathspecs that left `kettle-util/.../IO.kt` staged exactly as found (confirmed via `git diff --cached --name-status` matching the pre-recorded `foreign-staged-04.txt` after each commit).

### Session-reset gap

This plan's Task 1 background gate was launched, then the session hit a 5-hour reset. On resumption, `git rev-parse HEAD` was unchanged (`3095dee6`, confirmed no other session had landed anything on master in the gap) and the detached worktree `wt-135-head` was still present with the gate's `head.done` marker already written — all 10 modules had finished running unattended. Resumed by extracting the remaining `.cases` files, running the jar/warning comparisons, and completing Task 1's write-up with no re-run needed.

## Self-Check: PASSED

- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/135-GATE-EVIDENCE.md` — FOUND, contains `PHASE_HEAD:`, `## Commit attribution`, `## Scope guard`, `## Head run`, `## Per-testcase verdict`, `## Derived jars`, `## Warnings`, `## Criteria`, `## Gate verdict: PASS`
- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/head/` — FOUND, 15 files (10 `.cases` + 4 jar-listing files + 1 warnings TSV; plus `135-GATE-EVIDENCE.md` itself makes the 16-file commit stat of `0c7749c7`)
- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/deferred-items.md` — FOUND, contains items `(a)` through `(e)`
- Commit `0c7749c7` (docs(135-04): record before/after gate evidence) — FOUND in `git log --oneline`
- Commit `980a2db7` (docs(135-04): close INVARIANT-06 and record deferred items) — FOUND in `git log --oneline`
- `grep -c "\[x\] \*\*INVARIANT-06\*\*" .planning/REQUIREMENTS.md` = 1; `grep -c "| INVARIANT-06 | 135 | Complete |"` = 1
- `grep -n "\[x\] \*\*Phase 135:" .planning/ROADMAP.md` and 4 `135-0N-PLAN.md` lines with `[x]` — all present
- `git show --stat HEAD` (980a2db7) lists exactly the 4 own paths (`REQUIREMENTS.md`, `ROADMAP.md`, `STATE.md`, `deferred-items.md`) — no `kettle-util/` or other foreign path
- `git diff --cached --name-status` after both commits equals the pre-recorded `foreign-staged-04.txt` (`A kettle-util/src/main/kotlin/dev/kettle/util/IO.kt`) exactly — confirmed after `980a2db7`
- `git worktree list` — shows only the main tree; `wt-135-head` was removed with `git worktree remove --force` and confirmed gone
- All automated verify-block checks from both tasks re-run and passed: scope-guard file list, per-module diff-line counts (0 for 9 modules, 3 for `kettle-model`), `diff base-std.names head-std.names | wc -l` = 0, `sealed interface Shape` grep = 1, `packageName == null` grep on `SealedHierarchySynthesis.kt` = 0

## Next Phase Readiness

Phase 135 is fully closed (4/4 plans, INVARIANT-06 Complete). A retroactive `gsd-verifier` for Phase 135 should be spawned next by the orchestrator. Phase 131's own `gsd-verifier` remains separately due. Otherwise the open next work is `/gsd:plan-phase 132`/`133` (Thread A, COMMUNITY2 sweep waves) or re-planning Phase 138 (Thread C, FIXTURE-02a) from Phase 137's real measured counts — all independent of Phase 135.

---
*Phase: 135-ktyperef-sealed-hierarchy-remodel*
*Completed: 2026-11-08*
