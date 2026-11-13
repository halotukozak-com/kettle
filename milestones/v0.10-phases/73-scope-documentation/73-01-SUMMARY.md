---
phase: 73-scope-documentation
plan: 01
subsystem: docs
tags: [kotlin-multiplatform, expect-actual, scope-documentation, requirements, kmp]

# Dependency graph
requires:
  - phase: 70-ground-truth-spike-real-gradle-kmp-build
    provides: "KMP-01 measured proof (JVM actual target only, dual-target .tasty parity, metadata-version-skew tolerance)"
  - phase: 71-engine-fixes-default-value-typealias-alias
    provides: "KMP-04 (no-change finding) + KMP-05 (jar-local typealias alias-name preservation) measured outcomes"
  - phase: 72-regression-fixtures-real-library-sweep
    provides: "KMP-02/KMP-03/KMP-06 real-library sweep results, dotted-source-file-facade fix (72-02), honest limits list"
provides:
  - "PROJECT.md Out of Scope KMP bullet rewritten to measured JVM-actual-only scope statement"
  - "PROJECT.md Current Milestone measured-outcome paragraph correcting the KMP-04 premise"
  - "docs/FEATURE_PARITY.md Kotlin Multiplatform subsection: 11 test-cited rows + 5 honest limits"
  - "KMP-07 ticked Validated; REQUIREMENTS.md Coverage now 7/7"
  - "v0.10 phase sequence (70-73) recorded complete in ROADMAP.md/STATE.md, milestone completion explicitly deferred"
affects: [milestone-audit, milestone-completion, future-kmp-work-kmp-08-kmp-09]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Scope-documentation-as-verification-checkpoint: docs-only phase gated by git-computed proof (SCOPE-OUTSIDE-DOCS, SCOPE-CODE-FILES, EXPECT-AWARE-MAIN-FILES) rather than a code-test gate"

key-files:
  created:
    - .planning/phases/73-scope-documentation/evidence/73-01-scope.txt
  modified:
    - .planning/PROJECT.md
    - .planning/FEATURE-PARITY.md
    - docs/FEATURE_PARITY.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Named the real production changes (KMP-05 jar-local alias preservation, 72-02 dotted-facade fix) as general fixes multiplatform layouts surfaced, not multiplatform-specific code -- deliberately narrower than ROADMAP SC1's literal 'beyond the two Phase 71 fixes' wording, because Phase 71 made exactly one production change (KMP-05) and KMP-04 needed none"
  - "docs/ARCHITECTURE.md deliberately left untouched -- it tracks mechanisms, not per-construct support, and already carries zero stale JVM-only/multiplatform claims"
  - "STATE.md's stopped_at and last_activity fields were fully replaced with short one-liners (not appended as a new 'Previously:' layer like the status field), per this plan's own explicit Task 3 instructions -- this diverges from the accumulated-history convention those two fields had followed since v0.2, but matches what the plan asked for verbatim"

requirements-completed: [KMP-07]

duration: 20min
completed: 2026-10-08
---

# Phase 73: Scope Documentation Summary

**PROJECT.md and docs/FEATURE_PARITY.md rewritten from a stale "JVM-only, multiplatform out of scope" claim to the measured v0.10 reality: JVM-`actual`-target-only, zero `expect`/`actual`-aware code path, KT-59644 cleared, 11 test-cited constructs plus 5 honest limits -- closing v0.10's phase sequence at 7/7 requirements Validated.**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-10-08T02:10:00+02:00 (approx.)
- **Completed:** 2026-10-08T02:30:59+02:00
- **Tasks:** 3
- **Files modified:** 6 (plus 1 evidence file created)

## Accomplishments
- Replaced `PROJECT.md`'s stale "project is explicitly JVM-only" Out of Scope bullet with the measured
  JVM-`actual`-target-only statement: no `expect`/`actual`-aware code path, JS/Native/`.klib` ignored
  (KMP-08/09 tracked as future), KT-59644 investigated and cleared citing `COMPANION-SPIKE.md`.
- Added a "Measured outcome (Phases 70-72)" paragraph to `PROJECT.md`'s Current Milestone section,
  correcting the pre-milestone research framing now that KMP-04 measured as a no-change finding.
- Added a dedicated, 11-row, fully test-cited "Kotlin Multiplatform (`expect`/`actual`, JVM `actual` target
  only)" subsection to `docs/FEATURE_PARITY.md`, with an honest 5-item limits list, and removed six stale
  rows/entries across the Out-of-scope, Deferred (v2), Audit notes, Citations-pending and Deferred-explicit
  tables that still called `expect`/`actual` a permanent boundary or called the project JVM-only.
- Produced a git-computed, docs-only scope proof (`evidence/73-01-scope.txt`): `SCOPE-OUTSIDE-DOCS: 0`,
  `SCOPE-CODE-FILES: 0`, `SCOPE-FOREIGN-COMMITS: 0`, `EXPECT-AWARE-MAIN-FILES: 0` — zero production files
  anywhere in the repo read `isExpect`/`isActual`, backing the "no expect/actual-aware code path" claim.
- Ticked KMP-07 Validated in `REQUIREMENTS.md` (Coverage now 7/7, Pending 0/7); recorded in
  `ROADMAP.md`/`STATE.md` that v0.10's phase sequence (70-73) is complete while explicitly deferring
  milestone completion to `/gsd:audit-milestone` + `/gsd:complete-milestone`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Rewrite PROJECT.md's KMP scope text and the internal tracker's stale row** - `c4e49147` (docs)
2. **Task 2: Add the expect/actual per-construct entry to docs/FEATURE_PARITY.md and remove stale rows** - `d4ef01a7` (docs)
3. **Task 3: CLOSING — git-computed docs-only boundary, then tick KMP-07 and close v0.10's phase sequence** - `b7192eff` (docs)

_No TDD tasks in this plan — pure documentation, no code._

## Files Created/Modified
- `.planning/PROJECT.md` - Out of Scope KMP bullet rewritten; Current Milestone measured-outcome paragraph added; "two real engine fixes" corrected to "two flagged engine gaps"; footer updated
- `.planning/FEATURE-PARITY.md` - Internal tracker's stale "Project is explicitly JVM-only" Out of Scope row replaced
- `docs/FEATURE_PARITY.md` - New Kotlin Multiplatform subsection (11 rows + 5 limits); 6 stale rows/bullets removed or corrected across 5 different tables
- `.planning/phases/73-scope-documentation/evidence/73-01-scope.txt` - Git-computed docs-only scope proof (created)
- `.planning/REQUIREMENTS.md` - KMP-07 ticked `[x]`/Validated with full rationale; Traceability row updated; Coverage block now 7/7 Validated, 0/7 Pending; footer rewritten
- `.planning/ROADMAP.md` - Phase 73 checklist and plan line ticked `[x]` CLOSED; Progress narrative rewritten to point at milestone-audit next steps
- `.planning/STATE.md` - `milestone_name`/`status`/`stopped_at`/`last_updated`/`last_activity` and "Current Position" updated to record phase-sequence completion, explicitly not milestone completion

## Decisions Made
- **SC1 wording deviation (documented per plan's own instruction).** ROADMAP SC1 says Kettle carries no
  `expect`/`actual`-aware code path "beyond the two Phase 71 fixes." Measured reality is narrower: Phase 71
  made exactly ONE production change (KMP-05); KMP-04 needed none (`71-GATE-EVIDENCE.md` "New findings" #1),
  and neither KMP-05's rule nor 72-02's dotted-facade fix reads `isExpect`/`isActual`
  (`git grep -E "isExpect|isActual" -- '*/src/main/*'` returns nothing, confirmed again in this plan's
  `evidence/73-01-scope.txt`: `EXPECT-AWARE-MAIN-FILES: 0`). The shipped text therefore says "no
  `expect`/`actual`-aware code path" outright and names the real changes as general fixes multiplatform
  layouts surfaced, not multiplatform-specific code — writing "two Phase 71 fixes" would have over-claimed.
- **`docs/ARCHITECTURE.md` deliberately NOT edited.** It tracks mechanisms, not per-construct support, and
  `grep -ci "multiplatform\|JVM-only" docs/ARCHITECTURE.md` returns 0 — no stale claim exists there to fix.
- **STATE.md `stopped_at`/`last_activity` fully replaced, not appended.** Per this plan's own explicit Task
  3 instructions, these two fields were set to short one-liners rather than having a new "Previously:" layer
  prepended (unlike the `status` field, which does keep its accumulated "Previously:" chain). This drops
  ~800 lines of accumulated per-plan history from those two specific fields; that history remains fully
  recoverable from `git log`/`ROADMAP.md`'s own Progress narrative, which were not touched this way.

## Deviations from Plan

None beyond the one explicitly pre-authorized in the plan's own `<objective>` section (the SC1 wording
narrowing, documented above under Decisions Made, not re-listed here as a Rule 1-4 auto-fix since the plan
itself called it out in advance as a deliberate deviation to record).

One pre-existing documentation staleness was *observed but deliberately left unfixed*, per the plan's own
Task 2 instructions, since it is out of this phase's scope:
- `docs/FEATURE_PARITY.md`'s "Deferred (explicit, with reasons)" table still calls `suspend`/coroutines
  support "deferred" in its row text, even though `suspend fun` (v0.8) and `kotlinx-coroutines-core`
  (v0.9) both ship and are covered by the "Engine fidelity and interop fixes" table above. This phase's
  Task 2 instruction was narrowly scoped to removing the `, Kotlin Multiplatform \`expect\`/\`actual\`` text
  from that row's first cell only; the row's own stale coroutines framing is a pre-existing staleness this
  phase did not introduce and was told not to fix.

Also noted in Task 2's `<action>`: one pre-existing row elsewhere in `docs/FEATURE_PARITY.md` cites a test
file (`A1ClassLevelFBoundShapeAcceptanceTest.kt`) that may not exist in git — not cited by the new Kotlin
Multiplatform subsection and explicitly out of this phase's scope to fix.

---

**Total deviations:** 0 unplanned auto-fixes (Rules 1-4). 1 pre-authorized wording narrowing (SC1, disclosed
in the plan itself). 1 pre-existing staleness observed and deliberately left (stale coroutines bullet in
the Deferred-explicit table).
**Impact on plan:** Zero scope creep — plan executed exactly as written, including its own pre-disclosed
deviation.

## Issues Encountered

One platform-specific tooling quirk, not a plan or project issue: this machine's `wc -l` (BSD/macOS)
right-pads its numeric output with spaces even when reading from a pipe, so literal verify commands of the
shape `... | wc -l | grep -qx 0` fail even when the underlying count is genuinely 0. Each such check was
re-run with `tr -d ' '` inserted before the exact-match `grep -qx`, confirming the real condition (0 files
outside `.planning/`/`docs/`, 0 code files, 0 `isExpect`/`isActual` production-file matches) held in every
case. No plan wording was changed; this is purely a note for future executions on this same machine.

## User Setup Required

None - no external service configuration required. Pure documentation phase.

## Next Phase Readiness

v0.10's phase sequence (Phases 70-73) is now fully complete: all 7 v0.10 requirements (KMP-01 through KMP-07)
are Validated. This is phase-sequence completion, NOT milestone completion — per this project's own
established convention (see `kettle-gsd-plan-bookkeeping` skill and prior milestone closes), the milestone
itself is closed separately via `/gsd:audit-milestone` followed by `/gsd:complete-milestone`, neither of
which this plan invoked. KMP-08 (`.klib` ingestion) and KMP-09 (Android `.aar` target) remain explicitly
tracked as v2 candidates in both `REQUIREMENTS.md` and `docs/FEATURE_PARITY.md`, not part of this
milestone's committed scope.

---
*Phase: 73-scope-documentation*
*Completed: 2026-10-08*

## Self-Check: PASSED

- FOUND: .planning/phases/73-scope-documentation/evidence/73-01-scope.txt
- FOUND: .planning/PROJECT.md (modified, contains "Kettle has no `expect`/`actual`-aware code path")
- FOUND: docs/FEATURE_PARITY.md (modified, contains "### Kotlin Multiplatform (`expect`/`actual`, JVM `actual` target only)")
- FOUND: commit c4e49147 (docs(73-01): rewrite PROJECT.md KMP scope...)
- FOUND: commit d4ef01a7 (docs(73-01): add expect/actual JVM-actual-only entry...)
- FOUND: commit b7192eff (docs(73-01): close phase 73...)
- FOUND: .planning/REQUIREMENTS.md contains `[x] **KMP-07**` and `Validated: 7/7 (KMP-01..KMP-07)`
- FOUND: .planning/ROADMAP.md contains `[x] Phase 73: Scope Documentation`
- FOUND: .planning/STATE.md contains `PHASE 73 CLOSED` and `THIS IS NOT MILESTONE COMPLETION`
