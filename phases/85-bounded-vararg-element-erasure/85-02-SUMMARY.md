---
phase: 85-bounded-vararg-element-erasure
plan: 02
subsystem: derivation
tags: [vararg, erasure, arrow, consumer-proof, docs, gate]

# Dependency graph
requires:
  - phase: 85-01
    provides: "JvmDescriptors.descriptorOf's and JvmErasure.descriptorOf's scala.Array[T] branches forward typeParamBounds into the element-type recursion"
provides:
  - "Re-measured, verbatim, the real arrow-core-jvm:2.2.3 jar's derivation skip list before/after 85-01's fix: the pre-fix Comparison.sort bounded-vararg skip entry is absent post-fix, and no other sort-naming skip exists on either list"
  - "A real -Werror Scala 3 consumer T-star call (arrow.core.sort(\"d\",\"c\",\"a\",\"b\")) through the derived real-Arrow facade, executing on a real JVM"
  - "docs/FEATURE_PARITY.md and docs/SUPPORT.md corrected to the measured boundary -- the bounded-vararg Known-gap bullet removed, the supported row and working list extended"
  - "Phase 85's single-leg closing gate run and evidenced, every one of 5 failures freshly reproduced on this phase's own pre-phase base commit in a disposable worktree"
  - "VARARG-02 ticked Complete; Phase 85 marked Complete (2/2 plans) in ROADMAP.md"
affects: [86-nothing-to-void-erasure]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Re-measurement-as-proof for a 'no longer in the skip list' success criterion: there is no skip-list data structure to edit, so SC3 is proven by diffing DerivedJarAssembler's own dynamic d.skipped output before and after the fix, not by removing a config entry"

key-files:
  created:
    - .planning/phases/85-bounded-vararg-element-erasure/85-GATE-EVIDENCE.md
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt
    - docs/FEATURE_PARITY.md
    - docs/SUPPORT.md
    - .planning/phases/85-bounded-vararg-element-erasure/85-VALIDATION.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "The marker used to pin the pre-fix skip absent (COMPARISON_SORT_VARARG_SKIP_MARKER) is the measured literal descriptor fragment ComparisonKt.sort(Ljava/lang/Comparable;[Ljava/lang/Object;), chosen because it appears in exactly the one pre-fix entry and in neither the rest of the pre-fix list nor anywhere in the post-fix list"
  - "No disclosed-residual Known-gaps bullet was added to docs/FEATURE_PARITY.md for any OTHER sort skip, because none was measured: the post-fix d.skipped list (10 entries) contains zero sort- or Comparison-naming entries"
  - "Per this plan's own explicit override, Phase 83/84's *-GATE-EVIDENCE.md reproductions were NOT cited as proof for any of this gate's 5 failures (those ran on different base commits) -- all 5 were reproduced fresh in a disposable worktree against this phase's own pre-phase base commit 06361648"
  - "Stale ARROWFACADE-01/'RED today' KDoc citations on two now-green MemoizedDeepRecursiveFunction tests were rewritten as plain why-statements (comment-only, assertions untouched), since the acceptance criteria required the ARROWFACADE-01 string to no longer appear anywhere in this file's KDoc"

patterns-established: []

requirements-completed: [VARARG-02]

# Metrics
duration: 1h32min
completed: 2026-10-16
---

# Phase 85 Plan 02: Bounded Vararg Element Erasure -- Closing Summary

**Re-measured the real, unmodified `arrow-core-jvm:2.2.3` jar before/after 85-01's fix and proved the `Comparison.sort` bounded-vararg skip entry is gone, added a real Scala 3 `T*` consumer call executing it on a real JVM, corrected `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` to the measured boundary, ran and evidenced the single-leg closing gate (every failure freshly reproduced on this phase's own pre-phase base), and ticked `VARARG-02` Complete.**

## Performance

- **Duration:** 1h 32min (dominated by the ~1h single-leg closing gate plus the 5-command worktree reproduction chain)
- **Started:** 2026-10-16T16:15:00Z
- **Completed:** 2026-10-16T17:47:00Z
- **Tasks:** 3
- **Files modified:** 7 (1 created, 6 modified)

## Accomplishments
- **Re-measured the real skip list, verbatim, before and after 85-01's fix.** Temporarily restored the two production files to their pre-fix state (`0a5d058d~1`), cleared the consumer cache, and captured the real `arrow-core-jvm:2.2.3` derivation's `d.skipped` output: 11 entries, one naming `arrow/core/Comparison$package$.sort expected arrow/core/ComparisonKt.sort(Ljava/lang/Comparable;[Ljava/lang/Object;)Ljava/util/List;` -- the vararg element erased to `Object`. Restored the fix, confirmed `git diff -- '*/src/main/*'` empty, cleared the cache again, and re-measured: 10 entries, all `kotlin.Result`/`Raise`-DSL-related, zero `sort`/`Comparison` mentions.
- **Pinned the absence with two new `ArrowConsumerProofTest` methods**: one asserts `d.skipped` contains neither the measured marker nor the general Object-erased-vararg-element shape; the other drives a real `-Werror` Scala 3 consumer calling `arrow.core.sort("d", "c", "a", "b")` through the derived real-Arrow facade with genuine `T*` syntax, executing on a real JVM and returning `[a, b, c, d]`. All 12 `ArrowConsumerProofTest` methods (10 pre-existing + 2 new) PASSED with a cleared `~/.kettle/consumer-cache`.
- **Corrected stale KDoc narrative.** Removed the top-level KDoc's "a bounded vararg element erased to `Object` in `Comparison.kt`'s `sort`" clause (kept the `kotlin.Result`/`Nothing` Raise-DSL mention) and dropped the "both matrix legs" wording (the project collapsed to a single Scala leg on 2026-10-02). Rewrote the two `MemoizedDeepRecursiveFunction` test KDocs to drop the `ARROWFACADE-01`/"RED today" citations, since those tests are now green and the citations had gone stale.
- **Corrected the measured boundary in docs.** `docs/FEATURE_PARITY.md`'s "Bounded vararg element type erased to `Object`" Known-gap bullet is removed; the "Bounded method type parameters in module-facade forwarders" supported row gained one sentence naming the vararg-element case with its test citations. `docs/SUPPORT.md`'s Arrow-skips bullet moved `Comparison.sort` (including its bounded-vararg overload) into the working list, keeping the `Raise`-DSL `kotlin.Result`/`Nothing` gaps open.
- **Ran and evidenced the single-leg closing gate** (`./gradlew build --continue`, `BUILD FAILED in 1h 1m 15s`, 5 failure clusters). Per this plan's own explicit instruction, did NOT cite Phase 83/84's `*-GATE-EVIDENCE.md` reproductions (different base commits) -- reproduced every one of the 5 failures fresh, in a disposable worktree (`git worktree add --detach ... 06361648`), against this phase's own pre-phase base commit. All 5 reproduced byte-for-byte identical failure text. `git diff --stat 06361648..HEAD -- '*/src/main/*'` still lists exactly the two files 85-01 fixed -- zero production changes in this plan. Forced-fresh `:kettle-mapper:test :kettle-tasty-emitter:test --rerun`: BUILD SUCCESSFUL, zero failures. `PHASE85-GATE: PASS (disclosed)`.
- **Bookkeeping hand-edited directly**: `REQUIREMENTS.md` (`VARARG-02` ticked Complete, traceability row, coverage footer 4/8), `ROADMAP.md` (Phase 85 + both plans ticked, progress row 2/2 Complete), `85-VALIDATION.md` (`status: closed`, per-task map filled with real IDs, Scope Decision section added), `STATE.md` (new status narrative prepended, prior text preserved under `Previously:`). No `gsd-tools` write subcommand was invoked for any of these files.

## Task Commits

Each task was committed atomically:

1. **Task 1: Re-measure the real Arrow jar; pin Comparison.sort as runtime-backed and executing from a real Scala call** - `1669a1d6` (test)
2. **Task 2: Correct docs to the measured boundary** - `4e861490` (docs)
3. **Task 3: Single-leg closing gate, gate evidence, VARARG-02 tick, bookkeeping** - (this commit, immediately following)

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` - new `COMPARISON_SORT_VARARG_SKIP_MARKER` constant, two new test methods (skip-absence pin + real `T*` consumer call), stale KDoc narrative and `ARROWFACADE-01` citations removed (comment-only)
- `docs/FEATURE_PARITY.md` - removed the bounded-vararg Known-gap bullet; extended the bounded-method-type-parameter supported row with the vararg-element case and its test citations
- `docs/SUPPORT.md` - moved `Comparison.sort` into the Arrow working list, out of the skipped-members bullet
- `.planning/phases/85-bounded-vararg-element-erasure/85-GATE-EVIDENCE.md` - new; full gate command/result, SC1-SC4 re-confirmation with test citations, zero-regression guards, all 5 failures with their fresh base-worktree reproductions, `PHASE85-GATE: PASS (disclosed)`
- `.planning/phases/85-bounded-vararg-element-erasure/85-VALIDATION.md` - `status: closed`, `wave_0_complete: true`, per-task map filled with real plan/task IDs and green statuses, Wave 0 checkboxes ticked, new Scope Decision section, sign-off checked
- `.planning/REQUIREMENTS.md` - `VARARG-02` ticked `[x]` Complete, traceability row, coverage footer `4/8`, Last-updated line
- `.planning/ROADMAP.md` - Phase 85 checklist item ticked, both plan checkboxes ticked, progress row `2/2 Complete`
- `.planning/STATE.md` - new Phase 85 close narrative prepended to `status:`, prior Phase-85-plan-01 and Phase-84 narratives preserved under nested `Previously:` blocks (unchanged)

## Decisions Made
See `key-decisions` in the frontmatter above.

## Deviations from Plan

None under Rules 1-4. The plan's own prescribed measurement, test additions, docs corrections, and gate protocol were followed exactly as specified; every measured value (the pre-fix skip entry text, the post-fix absence, the gate's 5 failure clusters, the zero-regression diff) matched the plan's own predictions.

## Issues Encountered

None. The scratch pre-fix/post-fix file restorations in Task 1 were confirmed empty via `git diff -- '*/src/main/*'` and `git diff --cached -- '*/src/main/*'` before each cache-cleared re-run, exactly as the plan specified. All acceptance-criteria greps passed on the first attempt.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Phase 85 (Bounded Vararg Element Erasure) is fully closed: both plans complete, `VARARG-02` Complete in `REQUIREMENTS.md`, Phase 85 marked Complete (2/2 plans) in `ROADMAP.md`.
- `docs/FEATURE_PARITY.md`'s remaining Known-gaps bullets (`kotlin.Result` direct-position, `Nothing` erased to `scala.runtime.Nothing$`) stay open, owned by Phase 86 (`ERASURE-02`) and Phase 88 (`RAISE-01`/`VALCLASS-12`) respectively -- confirmed untouched by this plan.
- NEXT STEP per `STATE.md`: Phase 86 (Nothing-to-Void Erasure, `ERASURE-02`) -- research not yet run.

---
*Phase: 85-bounded-vararg-element-erasure*
*Completed: 2026-10-16*

## Self-Check: PASSED
Verified this session: commits `1669a1d6`/`4e861490` resolve in `git log --oneline --all`; all 8 cited
key files exist on disk; the gate's `BUILD FAILED in 1h 1m 15s` and its 5 failure clusters were read directly
from `/private/tmp/claude-501/phase85-gate.log`; all 5 reproductions were run fresh in this session against
base `06361648` in a now-removed disposable worktree (`git worktree list` confirms only the main tree
remains).
