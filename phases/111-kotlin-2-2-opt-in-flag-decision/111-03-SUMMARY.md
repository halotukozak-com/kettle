---
phase: 111-kotlin-2-2-opt-in-flag-decision
plan: 03
subsystem: testing
tags: [kotlin, gradle, kctfork, compiler-plugin, version-matrix, opt-in, context-parameters, gate]

requires:
  - phase: 111-kotlin-2-2-opt-in-flag-decision
    provides: "testKt22 (111-01) and the -Xcontext-parameters flag threaded + kt22.txt empirically populated
      (111-02), both already committed -- this plan's own closing gate re-measures them on the final tree"
provides:
  - "kt21.txt's disproved 'stable with no flag only from Kotlin 2.2' claim corrected to the verified
    Preview-2.2.0/Stable-2.4.0 timeline (prose only)"
  - "The mandatory no-regression proof: testKt19/20/21/24/default all reproduce their established baselines
    byte-for-byte on the final tree, testKt22 reproduces its final green result -- the flag mechanism is a
    strict no-op off line 22"
  - "111-GATE-EVIDENCE.md (PHASE111-GATE: PASS) and a finalized 111-VALIDATION.md -- the phase's permanent
    closing record for all three ROADMAP success criteria"
  - "deferred-items.md hand-off sections for Phase 112 (contextParametersNeedFlag = true on line 23, same
    decision block on kt23.txt, the unthreaded -Xallow-holdsin-contract gate) and Phase 113 (CI/docs wrap-up)"
affects: [112-kotlin-2-3-line, 113-ci-docs-wrap-up]

tech-stack:
  added: []
  patterns:
    - "Phase-closing gate pattern: one fresh --rerun per flag-off line plus the flag-on line, each diffed
      against its own named baseline file, run strictly one Gradle task at a time"

key-files:
  created:
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/gate-testKt19.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/gate-testKt20.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/gate-testKt21.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/gate-testKt22.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/gate-testKt24.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/gate-test-default.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/111-GATE-EVIDENCE.md
  modified:
    - kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/111-VALIDATION.md
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/deferred-items.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "No new decision made in this plan -- it closes out plan 02's own -Xcontext-parameters decision with
    proof, and corrects a pre-existing factual error (kt21.txt's stabilization-version claim) rather than
    deciding anything new"

requirements-completed: [KTMATRIX-03]

duration: ~70min
completed: 2026-11-04
---

# Phase 111 Plan 03: Kotlin 2.2.x Phase Close -- Gate, Correction, Validation Summary

**Corrected kt21.txt's disproved context-parameter stabilization claim (Preview 2.2.0, not Stable), then
proved the whole phase additive with a fresh same-tree six-run gate (testKt19/20/21/24/default reproduce
baselines byte-for-byte, testKt22 reproduces 629/0 green), closing KTMATRIX-03.**

## Performance

- **Duration:** ~70 min
- **Completed:** 2026-11-04
- **Tasks:** 3
- **Files modified:** 7 (1 production ledger, 6 evidence/bookkeeping files) plus REQUIREMENTS.md/
  ROADMAP.md/STATE.md hand-edits

## Accomplishments

- Corrected `kt21.txt`'s two context-parameter `CONSTRUCT-ABSENT` entries from the disproved "stable with
  no flag only from Kotlin 2.2" to the verified "Preview from Kotlin 2.2.0 (still behind that flag), Stable
  with no flag only from Kotlin 2.4.0" -- prose only, exclusion targets/categories byte-identical
  (`cut -d'|' -f1,2` diff empty, 38 lines on both)
- Ran a fresh, same-tree `--rerun` gate of all six tasks strictly one at a time (testKt19, testKt20,
  testKt21, testKt22, testKt24, default `test`), each freshness-checked (0 stale XML files) and diffed
  against its own named baseline: five flag-off tasks reproduced byte-for-byte (579/2, 593/2, 598/0, 666/0,
  666/0), confirming the flag mechanism is a strict no-op off line 22; testKt22 (flag on) reproduced plan
  02's own final green result (629/0)
- Confirmed the tree fingerprint never moved across the entire gate and a `--dry-run` configuration-cache
  check across all six tasks stayed clean (zero cache-problem lines)
- Ran the whole-phase scope-guard diff (docs/.github/build.gradle.kts/buildSrc/README.md/kt19.txt/kt20.txt/
  kt24.txt, the `testAllKotlinLines` block, `src/main`, `IrParameterKind` in any compat seam, `src/test`) --
  every check held
- Wrote `111-GATE-EVIDENCE.md` (`PHASE111-GATE: PASS`) with one section per ROADMAP success criterion
  (SC1-SC3) plus the mandatory No-regression table, and finalized `111-VALIDATION.md` (status complete,
  every Per-Task Verification Map row green, Measured Results + Scope Decision sections added)
- Appended hand-off sections to `deferred-items.md` for Phase 112 (the opt-in-flag decision carries forward
  unchanged: `contextParametersNeedFlag = true` on line 23, the same decision block on `kt23.txt`, plus the
  still-unthreaded `-Xallow-holdsin-contract` gate) and Phase 113 (CI/docs wrap-up)
- Ticked `KTMATRIX-03` `[x]` Validated in `REQUIREMENTS.md` (traceability + coverage counts `4/9 -> 5/9`),
  hand-edited `ROADMAP.md` (Phase 111 checkbox, all three `111-0N` Plans-list entries, Progress table row
  `0/TBD -> 3/3 Complete`), and hand-edited `STATE.md` throughout (status, `progress:` frontmatter block,
  `Current Position`)

## Task Commits

Each task was committed atomically:

1. **Task 1: Correct kt21.txt's disproved "stable from Kotlin 2.2" reason text** - `b02024f0` (docs)
2. **Task 2: Fresh six-run gate on the final tree** - `00048e0b` (test)
3. **Task 3: Scope-guard diff, GATE-EVIDENCE, finalize VALIDATION, deferred-items hand-off** - `3d4a6132` (docs)

**Plan metadata (bookkeeping: REQUIREMENTS.md/ROADMAP.md/STATE.md hand-edits):** committed as part of this
closing report; see Self-Check below for the exact staged paths.

No TDD tasks in this plan (correction/measurement/documentation only).

## Files Created/Modified

- `kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt` - two reason-text sentences corrected to the
  verified Preview/Stable timeline; exclusion list otherwise untouched
- `.planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/gate-testKt19.txt`,
  `gate-testKt20.txt`, `gate-testKt21.txt`, `gate-testKt22.txt`, `gate-testKt24.txt`,
  `gate-test-default.txt` - fresh JUnit-XML-derived per-testcase results from this plan's own gate run
- `.planning/phases/111-kotlin-2-2-opt-in-flag-decision/111-GATE-EVIDENCE.md` - the phase's permanent gate
  record, `PHASE111-GATE: PASS`
- `.planning/phases/111-kotlin-2-2-opt-in-flag-decision/111-VALIDATION.md` - finalized to `status: complete`
- `.planning/phases/111-kotlin-2-2-opt-in-flag-decision/deferred-items.md` - two new hand-off sections
  appended (Phase 112, Phase 113)
- `.planning/REQUIREMENTS.md` - `KTMATRIX-03` ticked Validated, traceability table row flipped, coverage
  counts updated
- `.planning/ROADMAP.md` - Phase 111 checkbox ticked, all three Plans-list entries filled in, Progress
  table row updated
- `.planning/STATE.md` - `status` frontmatter field, `progress:` block, and `## Current Position` section
  all hand-edited to record this plan's close

## Decisions Made

None - this plan closes out plan 02's own `-Xcontext-parameters` decision with proof and corrects a
pre-existing factual error; it makes no new decision itself.

## Deviations from Plan

None - plan executed exactly as written. All six gate runs matched their expected baselines on the first
`--rerun`, with no flaky case and no re-run needed.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 111 is fully closed: 3/3 plans complete, `KTMATRIX-03` Validated, `111-GATE-EVIDENCE.md` and a
  finalized `111-VALIDATION.md` on record.
- `deferred-items.md` hands Phase 112 two concrete, explicit instructions: thread
  `contextParametersNeedFlag = true` on the 2.3.x line's call site (not re-litigate the Preview-flag
  decision) and carry the same decision block into `kt23.txt`'s header; separately, Phase 112 must make its
  own decision on `-Xallow-holdsin-contract` for the vendored Arrow fixture, since that gate is very likely
  to recur identically on 2.3.x.
- Phase 113 (CI/docs wrap-up) inherits an updated hand-off list: `testAllKotlinLines`, the CI grep gates,
  `docs/COMPATIBILITY.md`, and `printResolvedVersions` all still need the 2.1.x/2.2.x/2.4.x lines folded in.
- The pre-existing uncommitted edit to
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt` was
  never staged, stashed, or reverted throughout this plan.

---
*Phase: 111-kotlin-2-2-opt-in-flag-decision*
*Completed: 2026-11-04*

## Self-Check: PASSED

All three cited commits (`b02024f0`, `00048e0b`, `3d4a6132`) resolve via `git cat-file -e`. All ten cited
key files exist on disk at HEAD. `grep -c 'Stable with no flag only from Kotlin 2.4.0' kt21.txt` = 2,
confirming the correction landed. `head -1` on all six `evidence/gate-*.txt` files matches the TOTAL lines
quoted in this summary and in `111-GATE-EVIDENCE.md`.
