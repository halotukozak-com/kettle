---
phase: 127-remaining-requirenotnull-invariant-fixes
plan: 05
subsystem: cross-module (kettle-mapper, kettle-tasty-emitter, kettle-consumer, kettle-testkit, kettle-compiler-plugin, kettle-coroutines-runtime, kettle-gradle-plugin)
tags: [gate, before-after-proof, bookkeeping, phase-closure]

requires:
  - phase: 127-remaining-requirenotnull-invariant-fixes
    provides: "127-01..04's own 4 landed refactor commits (INVARIANT-02..05)"
provides:
  - "127-GATE-EVIDENCE.md: two-detached-worktree before/after proof across the 7-module downstream closure"
  - "deferred-items.md: EmittedDependency.kt's own bare !!, the ~30 delegate test call sites, 127-04's probe closing Open Question 1"
  - "Phase 127 fully closed in REQUIREMENTS.md/ROADMAP.md/STATE.md"
affects: [128-build-hygiene-semantic-helper-comment-cleanup]

tech-stack:
  added: []
  patterns:
    - "zsh bare $var:literal parameter expansion triggers history-style :t/:r/:e/:h modifiers even outside history expansion -- use ${var} braces, or run an explicit bash script, when iterating module names in a loop under this environment's Bash tool"

key-files:
  created:
    - .planning/phases/127-remaining-requirenotnull-invariant-fixes/127-GATE-EVIDENCE.md
    - .planning/phases/127-remaining-requirenotnull-invariant-fixes/deferred-items.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Re-derived the 7-module downstream closure fresh from project(\":...\") declarations at gate time rather than trusting the plan's cited set; it matched exactly (kettle-mapper, kettle-tasty-emitter, kettle-consumer, kettle-testkit, kettle-compiler-plugin, kettle-coroutines-runtime, kettle-gradle-plugin)."
  - "Worked around a zsh shell hazard (unquoted $m:test triggers zsh's :t history-modifier parsing, and unquoted for-loop iteration over a multi-word string does not word-split under zsh) by writing explicit bash scripts and invoking them via `bash <script>`, rather than relying on the Bash tool's zsh-interpreted inline loops. The first attempt silently read stale per-module log/.cases files left over from Phase 126's own earlier gate run in the same persistent scratchpad, which looked plausible (BUILD lines, byte counts) until build/test-results directories were found entirely missing on disk -- disclosed in 127-GATE-EVIDENCE.md as a tooling hazard, not a Phase 127 code finding."

patterns-established: []

requirements-completed: [INVARIANT-02, INVARIANT-03, INVARIANT-04, INVARIANT-05]

duration: ~3h (including re-run after the shell-hazard discovery)
completed: 2026-11-06
---

# Phase 127 Plan 05: Closing two-worktree before/after gate and bookkeeping Summary

**Two-detached-worktree before/after proof across the full 7-module downstream closure of `kettle-mapper`/`kettle-tasty-emitter` found zero behavior change from all 4 of Plans 01-04's refactors, closing INVARIANT-02..05 in REQUIREMENTS.md, ROADMAP.md and STATE.md.**

## Performance

- **Duration:** ~3h (includes diagnosing and working around a zsh shell hazard that silently produced a false-looking first gate run)
- **Completed:** 2026-11-06
- **Tasks:** 2
- **Files modified:** 4 bookkeeping files + 2 new evidence files

## Accomplishments

- Re-derived the gate's 7-module downstream closure fresh from `project(":...")` declarations across every `build.gradle.kts`, confirming it matches the roadmap's originally-cited set exactly: `kettle-mapper`, `kettle-tasty-emitter` (touched) plus `kettle-consumer`, `kettle-testkit`, `kettle-compiler-plugin`, `kettle-coroutines-runtime`, `kettle-gradle-plugin` (the full transitive closure); `kettle-consumer-support` confirmed NOT in the closure (zero `project(":...")` declarations).
- Confirmed the single-Scala-leg precondition (`kettleScalaLtsVersion`/`kettleScalaLatestVersion` both `3.9.0`).
- Computed `PHASE_BASE` (`0bf9e992`) and `PHASE_HEAD` (`896d16c3`) per the gate definitions, with both sanity checks passing; confirmed exactly 4 `refactor(127-0N)` commits in range, one per plan, with every other commit a `docs(127-0N)` commit; per-plan attribution matched each plan's declared files exactly.
- Scope guard confirmed exactly the 7 expected files touched, all `M`; comment-hygiene guard (GSD/phase-ID citation grep over the phase diff) = 0.
- **Diagnosed and fixed a real tooling hazard mid-gate**: the Bash tool's underlying shell is zsh, which applies history-style `:t`/`:r`/`:e`/`:h` modifiers to a bare `$var:literal` expansion (not just inside history expansion), and does not word-split an unquoted multi-word variable in a `for` loop by default. The first gate attempt's inline loop (`:$m:test`, `for m in $MODS`) silently mis-ran, and the per-module log/`.cases` files it appeared to produce were actually stale leftovers from Phase 126's own earlier gate run in this session's persistent scratchpad (confirmed by their embedded `wt-126-base`/`wt-126-head` paths and by `build/test-results` being entirely absent on disk for 6 of 7 modules). Deleted all stale scratchpad files, rewrote the loop as explicit `bash` scripts invoked via `bash <script>` (immune to the zsh behavior, confirmed with a dry-run echo test first), and re-ran the full two-tree gate for real.
- Ran the real two-detached-worktree before/after gate, BASE tree then HEAD tree sequentially (never in parallel, since `~/.kettle/consumer-cache` is shared machine-wide), clearing the cache before each tree: all 7 modules byte-identical per-testcase (`445/445`, `740/740`, `44/44`, `371/371`, `666/666`, `15/15`, `71/71`), including `kettle-gradle-plugin`'s 22 pre-existing `FAILED` testcases reproducing identically on both sides (the same `DerivedJarCache.Companion` mismatch Phase 126's own gate root-caused).
- Ran all 5 criterion greps (C1-C5) against committed content on both `PHASE_BASE` and `PHASE_HEAD`; every value matched the plan's expected head/base pair exactly, including C3's measured `:110` (not the stale `:109`) line number for `VarargOverloadDisambiguation.kt`'s `!!` at `PHASE_BASE`.
- Measured warning counts for `kettle-mapper` (6/6) and `kettle-tasty-emitter` (70/70) on both trees — head not higher than base on either.
- Cleaned up both worktrees; confirmed `git worktree list` shows only the main tree and `git status --short` is unchanged at 2 (only the pre-existing `.metals/`/`.openidea/` IDE scratch dirs) — zero foreign-dirty footprint introduced.
- Wrote `deferred-items.md`: (a) `EmittedDependency.kt:42`'s own bare `!!` on the identical moduleClassPath-implies-objectDef shape INVARIANT-02 fixed in production, left untouched since INVARIANT-02 cites only the production site; (b) the ~30 existing test call sites of the two old `unrepresentableReason`/`unrepresentableConstruct` delegate names, a deliberate scope decision recorded so they are not mistaken for abandoned cleanup; (c) 127-04's dedicated probe closing Phase 127 research's Open Question 1 with measured evidence (zero construct/reason nullness disagreement across 9 shapes), recorded as a closed question.
- Closed INVARIANT-02..05 `[x]` Complete in `REQUIREMENTS.md`, corrected the stale `VarargOverloadDisambiguation.kt:109` citation to `:110 (at PHASE_BASE)`, and set all 4 traceability rows to `Complete`.
- Closed Phase 127 in `ROADMAP.md`: ticked the top checklist line and the Progress row (`5/5 | Complete | 2026-11-06`), added dated correction notes to criteria 1, 3, 4, and 5, and backfilled full completion detail onto all 5 `Plans:` list lines (the 4 wave-1 plans had each skipped their own optional self-update, as their SUMMARYs explicitly deferred to this closing plan).
- Rewrote the `STATE.md` frontmatter `status:` block: a new Phase 127 closure entry on top, the prior Phase 126 closure entry moved under its own `Previously:` paragraph (matching this file's own existing convention of stacking rather than dropping), `NEXT STEP: /gsd:plan-phase 128`.

## Task Commits

Each task was committed atomically, with an explicit pathspec (never `git add -A`):

1. **Task 1: Two-worktree before/after gate, scope guard, criterion greps, warning counts** — `74f42561` (docs): `127-GATE-EVIDENCE.md` only.
2. **Task 2: Deferred items, citation corrections, close INVARIANT-02..05 in REQUIREMENTS/ROADMAP/STATE** — `53f07f64` (docs): `deferred-items.md`, `REQUIREMENTS.md`, `ROADMAP.md`, `STATE.md`.

**Plan metadata:** this SUMMARY.md, committed separately with pathspec.

## Files Created/Modified

- `.planning/phases/127-remaining-requirenotnull-invariant-fixes/127-GATE-EVIDENCE.md` (new) — full gate record: closure derivation, PHASE_BASE/PHASE_HEAD, commit-range attribution, scope guard, comment-hygiene count, per-module table, C1-C5, warning table, cleanup, the zsh shell-hazard disclosure.
- `.planning/phases/127-remaining-requirenotnull-invariant-fixes/deferred-items.md` (new) — 3 same-pattern/closed-question items, not fixed.
- `.planning/REQUIREMENTS.md` — INVARIANT-02..05 ticked `[x]` Complete; INVARIANT-04's stale `:109` citation corrected to `:110 (at PHASE_BASE)`; 4 traceability rows set to `Complete`.
- `.planning/ROADMAP.md` — Phase 127 ticked complete (top checklist + Progress row `5/5 | Complete | 2026-11-06`); criteria 1/3/4/5 each carry a dated correction note; all 5 `Plans:` list lines backfilled with full completion detail.
- `.planning/STATE.md` — new Phase 127 closure entry in `status:` frontmatter; prior Phase 126 entry moved under `Previously:`.

## Decisions Made

- Re-derived the gate module set from source rather than trusting the plan's cited list (per `kettle-subagent-handback-verification`'s re-verification standard) — it matched exactly, so no correction was needed to the closure itself.
- When the first gate attempt's results looked internally plausible (BUILD lines, non-zero byte counts) but turned out to be stale leftovers from a different phase's gate run in the same persistent scratchpad, treated that as a blocking discrepancy requiring full re-verification rather than a cosmetic oddity — confirmed via `find`/`ls` that `build/test-results` was genuinely absent on disk before accepting the real cause (a zsh parameter-expansion/word-splitting hazard, not a code defect), then re-ran the entire two-tree gate for real rather than patching only the affected module.
- Followed this STATE.md's own existing convention of stacking a new `Previously:` paragraph on top of the chain (rather than the general skill guidance to drop the oldest entry), per the plan's explicit instruction to match "as the file already does for older entries."

## Deviations from Plan

**[Rule 3 - Blocking issue] Fixed a zsh shell hazard that broke the gate's own test-run loop.**
- **Found during:** Task 1, step 7 (BASE tree test run).
- **Issue:** The Bash tool executes commands via zsh. A bare `$m:test` expansion (no braces) triggers zsh's history-style `:t` modifier (stripping to a basename-equivalent no-op here, but eating the literal `t` that followed the colon), mangling `:kettle-mapper:test` into `:kettle-mapperest`. Separately, zsh does not word-split an unquoted multi-word variable by default (unlike bash), so `for m in $MODS` with `MODS="kettle-mapper kettle-tasty-emitter ..."` iterated exactly once with the entire string as a single value. The combined effect made the first attempt's `for`-loop invocation silently no-op/fail per module while `touch base.done`/`head.done` still ran unconditionally, and the `.cases` extraction read stale `base-<module>.log`/`.cases` files already present in this session's persistent scratchpad from an earlier (Phase 126) gate run — which looked plausible (real `BUILD SUCCESSFUL`/`BUILD FAILED` lines, correct-looking test/failure counts) until cross-checked against the actual `build/test-results` directories, which were entirely absent on disk for 6 of the 7 modules.
- **Fix:** Deleted all stale `base-*`/`head-*` log/`.cases`/`.xml` files from the scratchpad. Rewrote the per-tree loop as an explicit `#!/bin/bash` script (`run-base.sh`/`run-head.sh`, using `${m}` braces), invoked via `bash <script>` rather than inline in the zsh-interpreted Bash tool, confirmed immune to both hazards with a dry-run `echo` test first. Re-ran the entire two-tree gate (BASE then HEAD, cache cleared before each) for real.
- **Files modified:** none in the repo (the hazard and its fix were entirely in the scratchpad/tooling, not the codebase); disclosed in `127-GATE-EVIDENCE.md`'s own "Shell hazard found and worked around" section.
- **Commit:** N/A (no repo change; evidence recorded in the committed `127-GATE-EVIDENCE.md`).

No other deviations — Task 2's bookkeeping edits matched the plan's own prescribed structure exactly.

## Issues Encountered

The zsh shell hazard above was the only real issue, fully resolved before any gate verdict was recorded. No Gradle daemon contention, no `EOFException`/`NoSuchFileException`, no stale configuration-cache reuse observed once the loop itself was fixed — both tree runs completed cleanly on the first real attempt with `--no-build-cache --no-configuration-cache`.

## Verification Evidence

See `127-GATE-EVIDENCE.md` for the full record. Headline figures:
- 7/7 gate modules byte-identical per-testcase, `PHASE_BASE` `0bf9e992` vs `PHASE_HEAD` `896d16c3`.
- 4 `refactor(127-0N)` commits in range, one per plan; scope guard = exactly the 7 declared files; comment-hygiene guard = 0.
- C1-C5 all match expected head/base values; C3 confirms the `:110 (at PHASE_BASE)` correction.
- Warnings: `kettle-mapper` 6/6, `kettle-tasty-emitter` 70/70 (head not higher than base on either).
- `git worktree list` after cleanup: only the main tree. `git status --short`: 2 (unchanged, only pre-existing IDE scratch dirs).

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

Phase 127 is fully closed: INVARIANT-02..05 all `[x]` Complete in `REQUIREMENTS.md`; `ROADMAP.md`'s Phase 127 section and Progress row both reflect `5/5 | Complete`; `STATE.md`'s `NEXT STEP` points to `/gsd:plan-phase 128` (Build Hygiene, Semantic Helper & Comment Cleanup). No blockers carried forward — the 3 `deferred-items.md` entries are explicit scope decisions / closed questions, not open defects.

---
*Phase: 127-remaining-requirenotnull-invariant-fixes*
*Completed: 2026-11-06*

## Self-Check: PASSED

- FOUND: `.planning/phases/127-remaining-requirenotnull-invariant-fixes/127-GATE-EVIDENCE.md`
- FOUND: `.planning/phases/127-remaining-requirenotnull-invariant-fixes/deferred-items.md`
- FOUND: commit `74f42561` (docs(127-05): record before/after gate evidence)
- FOUND: commit `53f07f64` (docs(127-05): close INVARIANT-02..05 and record deferred items)
- FOUND: commit `f03bc949` (refactor(127-01), cited in gate evidence)
- FOUND: commit `d962b53c` (refactor(127-02), cited in gate evidence)
- FOUND: commit `72b03cd8` (refactor(127-03), cited in gate evidence)
- FOUND: commit `7d1f5e81` (refactor(127-04), cited in gate evidence)
- No FAILED markers above.
