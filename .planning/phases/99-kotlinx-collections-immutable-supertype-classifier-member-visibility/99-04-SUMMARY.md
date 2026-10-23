---
phase: 99-kotlinx-collections-immutable-supertype-classifier-member-visibility
plan: 04
subsystem: testing
tags: [kotlin-metadata, kotlinx-collections-immutable, supertype-resolution, gradle-build-hygiene, docs]

# Dependency graph
requires:
  - phase: 99-03
    provides: "KotlinxCollectionsImmutableRealLibraryConsumerProofTest's 2 pinned-gap tests flipped to real value assertions (5/5 green)"
provides:
  - "Fresh, cache-cleared full-suite gate across all 7 named modules (99-GATE-EVIDENCE.md, PHASE99-GATE: PASS)"
  - "Explicit, disclosed cross-library behavior-change check for the general (not library-specific) fix"
  - "docs/FEATURE_PARITY.md's kotlinx-collections-immutable member-visibility Known-gap bullet closed into a fix row; the delegation/assignability residual rewritten (not deleted) to reflect the now-closed assignability axis, while kotlin.CharSequence/kotlin.Function1 stay open"
  - "99-VALIDATION.md finalized (status: complete, nyquist_compliant: true)"
  - "COLL-01 ticked [x] in REQUIREMENTS.md, traceability Complete"
  - "ROADMAP.md Phase 99 checkbox/plan checkboxes/Progress row hand-edited to Complete"
  - "STATE.md frontmatter status hand-edited: new PHASE 99 COMPLETE entry prepended, prior content demoted to a nested Previously: block"
affects: [100]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Closing-plan gate-evidence shape extended with an explicit 'Cross-library behavior-change check' section for a general (non-library-specific) fix, diffing suite-level pass/fail counts against the nearest prior phase's own gate evidence rather than assuming no leakage"

key-files:
  created:
    - .planning/phases/99-kotlinx-collections-immutable-supertype-classifier-member-visibility/99-GATE-EVIDENCE.md
  modified:
    - docs/FEATURE_PARITY.md
    - .planning/phases/99-kotlinx-collections-immutable-supertype-classifier-member-visibility/99-VALIDATION.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Ran the cross-library behavior-change check via two complementary methods: (1) a suite-level pass/fail/error/skip count diff against 98-GATE-EVIDENCE.md's own preserved baseline (2482 -> 2485 tests, the +3 delta fully accounted for by 99-01's own new unit tests, 0 failures/0 errors/1 skip unchanged in both), and (2) a full-text diagnostic sweep of every TEST-*.xml system-out for any remaining kotlin.collections.* 'unresolved supertype classifier' occurrence anywhere in the 7-module suite -- found zero for any admitted name in any OTHER library, confirming the fix leaked nowhere undisclosed"
  - "Found and disclosed one real, already-anticipated general side effect: admitting a kotlin.collections.* supertype candidate into superInterfaces is simultaneously a member-visibility fact AND a real Scala 3 extends clause, so the fix also closes the assignability axis (is the derived type itself assignable to java.util.* from Scala) for any OTHER real-library type reaching one of the seven named classifiers via interface delegation (kotlinx-serialization-json's JsonObject/JsonArray, Arrow's NonEmptyList/NonEmptySet) -- this was already named in docs/FEATURE_PARITY.md's own pre-existing residual sentence (written by Phase 96) as 'not yet fixed'; this plan rewrites that sentence to state the now-measured consequence directly, rather than silently absorbing it into the commit with no comment"
  - "Preserved kotlin.CharSequence/kotlin.Function1 as a separate, still-open residual on both axes (member-visibility and assignability), per the plan's own scope guard -- neither is in COLL-01's seven-name classifier list"
  - "Hand-edited STATE.md's deeply-nested status: frontmatter field by mirroring the file's own 23-level-deep established convention exactly: prepended the new PHASE 99 COMPLETE paragraph, demoted the prior PHASE 98 COMPLETE content into an unclosed 'Previously: \\\"...' block (no per-level closing quote, matching every one of the 23 existing nested levels), and added exactly one more escaped quote to the single grand-closing cascade at the very end of the field rather than attempting to close each level individually"

requirements-completed: [COLL-01]

# Metrics
duration: ~55min
completed: 2026-10-23
---

# Phase 99 Plan 04: Closing — fresh gate, cross-library disclosure, COLL-01 tick Summary

**Fresh cache-cleared 7-module gate (2485 tests, 0 failures, 0 errors) confirms COLL-01's SC1-SC4 all hold; the general fix's cross-library risk was explicitly checked (zero undisclosed leakage, one already-anticipated delegation/assignability side effect disclosed in FEATURE_PARITY.md); COLL-01 ticked only because PHASE99-GATE: PASS.**

## Performance

- **Duration:** ~55 min
- **Completed:** 2026-10-23
- **Tasks:** 2 completed
- **Files modified:** 6 (1 created, 5 modified)

## Accomplishments
- Ran a fresh, cache-cleared (`rm -rf ~/.kettle/consumer-cache`, confirmed absent both before and after) full-suite gate across all 7 named modules (`kettle-model`/`kettle-metadata-frontend`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-consumer`/`kettle-compiler-plugin`/`kettle-testkit`), one module per `--rerun` invocation, sequential, never concurrent.
- Confirmed all 7 modules `BUILD SUCCESSFUL`, 2485 tests total, 0 failures, 0 errors, 1 standing pre-existing skip (`ContextReuseCanaryTest`).
- Re-confirmed, from THIS fresh run's own JUnit XML (not cited from earlier runs): `CollectionSupertypeClassifierExtractionTest` 3/3 green, `KotlinxCollectionsImmutableRealLibraryConsumerProofTest` 5/5 green, zero `assertFalse` remaining.
- Explicitly checked and disclosed the cross-library behavior-change risk 99-RESEARCH.md itself flagged: suite-level count diff against 98-GATE-EVIDENCE.md's baseline (2482 -> 2485, the delta fully attributable to this phase's own 3 new unit tests), plus a full diagnostic-text sweep across every module's JUnit XML system-out finding zero remaining `kotlin/collections/{Collection,List,Map,Set,MutableList,MutableMap,MutableSet}` "unresolved supertype classifier" occurrence for ANY other library.
- Found and disclosed (not silently absorbed) one real general side effect: the fix also closes the delegation-based assignability axis to `java.util.*` for the seven named classifiers, already named as an open residual in `docs/FEATURE_PARITY.md` (kotlinx-serialization-json's `JsonObject`/`JsonArray`, Arrow's `NonEmptyList`/`NonEmptySet`) — confirmed both tests stay green with byte-identical outcomes to the 98 baseline (a capability gain, not a regression), rewrote the residual sentence to state the now-measured consequence.
- Found (and recorded as a non-gating, out-of-scope, unaffected-by-construction residual) that `kotlin/collections/MutableMap.MutableEntry` — a distinct nested classifier name genuinely NOT a member of `KOTLIN_BUILTIN_INTERFACES` — stays an "unresolved supertype classifier" for kotlinx-collections-immutable's own other internal classes, unchanged before and after this fix, same category as the `CharSequence`/`Function1` residual.
- Rewrote `docs/FEATURE_PARITY.md`'s kotlinx-collections-immutable Known-gap bullet: deleted the member-visibility half entirely (moved into the "Engine fidelity and interop fixes" table as a new row), rewrote the delegation/assignability half to state both axes are now closed for the seven named classifiers, while preserving the `kotlin.CharSequence`/`kotlin.Function1` residual verbatim in substance (still open, both axes, standalone).
- Finalized `99-VALIDATION.md` (status: complete, nyquist_compliant: true, wave_0_complete: true, all Per-Task Verification Map rows flipped to green with real plan IDs, Sign-Off checklist ticked, Approval line updated).
- Ran the precondition check (`grep -cF "[ ] **COLL-01**" .planning/REQUIREMENTS.md` returned exactly `1`, confirming still unticked) before ticking COLL-01 to `[x]` with its delivered-mechanism clause and traceability row set to Complete.
- Hand-edited `ROADMAP.md`'s Phase 99 checkbox, all 4 plan checkboxes, and the Progress table row to `4/4 | Complete | 2026-10-23`.
- Hand-edited `STATE.md`'s frontmatter `status:` field, mirroring its own established 23-level-deep nesting convention exactly (new content prepended, prior content demoted into an unclosed `Previously: \"...` block, one additional escaped quote added to the single grand-closing cascade at the very end of the field).

## Task Commits

Each task was committed atomically:

1. **Task 1: Fresh cache-cleared full-suite gate, with failure attribution AND cross-library behavior-change check (SC1-SC4)** - `0836e179` (docs)
2. **Task 2: Disclose, finalize VALIDATION, hand-tick REQUIREMENTS/ROADMAP/STATE** - `f61152c9` (docs)

**Plan metadata:** (this SUMMARY's own commit, immediately following)

## Files Created/Modified
- `.planning/phases/99-kotlinx-collections-immutable-supertype-classifier-member-visibility/99-GATE-EVIDENCE.md` - New: cache-clearing confirmation, SC1-SC4 re-confirmation quoted from this fresh run's own XML, the explicit cross-library behavior-change check (suite-level diff + diagnostic-text sweep + the disclosed delegation/assignability side effect + the `MutableMap.MutableEntry` out-of-scope residual), per-module run table (all 7 modules, `BUILD SUCCESSFUL`, zero failures/errors), empty failure-attribution section (zero failures occurred, no worktree reproduction needed), final `PHASE99-GATE: PASS` verdict.
- `docs/FEATURE_PARITY.md` - Deleted the kotlinx-collections-immutable Known-gap bullet's member-visibility half (the measured-failure-text paragraph through its `KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt` citation); rewrote the delegation/assignability half as its own standalone bullet stating both axes now close for the seven named classifiers via delegation, while `kotlin.CharSequence`/`kotlin.Function1` stay open on both, unchanged; added a new row to the "Engine fidelity and interop fixes" table (after the moshi-kotlin/Phase-98 row) describing the supertype-candidate-admission mechanism.
- `.planning/phases/99-kotlinx-collections-immutable-supertype-classifier-member-visibility/99-VALIDATION.md` - `status: draft` -> `complete`, `wave_0_complete: false` -> `true`; Per-Task Verification Map rows filled with real plan IDs (99-01/99-03/99-04) and flipped to `✅ green`; Wave 0 Requirements and Sign-Off checkboxes ticked; Approval line updated with the actual close reason.
- `.planning/REQUIREMENTS.md` - `- [ ] **COLL-01**` -> `- [x] **COLL-01**` with a delivered-mechanism clause appended; traceability row `| COLL-01 | Phase 99 | Pending |` -> `| Complete |`.
- `.planning/ROADMAP.md` - `- [ ] **Phase 99:` -> `- [x] **Phase 99:` with completion date; all 4 `99-0N-PLAN.md` checkboxes ticked; Progress table row `0/4 | Not started | -` -> `4/4 | Complete | 2026-10-23`.
- `.planning/STATE.md` - Frontmatter `status:` field: new "PHASE 99 COMPLETE 2026-10-23" paragraph prepended (what shipped, COLL-01's mechanism, the cross-library check's finding, the gate verdict, NEXT STEP: `/gsd:plan-phase 100`); prior "PHASE 98 COMPLETE" content demoted into an unclosed `Previously: \"...` nested block, matching the file's own established convention exactly; one additional escaped quote (`\"`) added to the single grand-closing quote cascade at the very end of the field (24 `\"` + 1 final bare `"`, up from 23 + 1).

## Decisions Made

1. **Cross-library behavior-change check methodology**: rather than attempting to exhaustively re-derive every other real library and diff per-test values by hand (impractical within this plan's own scope), used two complementary, verifiable methods — a suite-level test-count/failure/error/skip diff against the nearest prior phase's own preserved gate evidence (98-GATE-EVIDENCE.md), and a full diagnostic-text sweep of every module's fresh JUnit XML system-out for the exact "unresolved supertype classifier" diagnostic text this fix would stop emitting for an admitted name. Both methods agree: zero undisclosed change anywhere beyond this phase's own 2 touched `src/main` files.
2. **Disclosed, not silently absorbed, the delegation/assignability side effect**: `docs/FEATURE_PARITY.md`'s own pre-existing residual sentence (written by Phase 96) already named this exact side effect as "not yet fixed" for the seven classifiers; since it is now fixed as a measured consequence of the supertype-candidate admission (not a second mechanism), the sentence was rewritten to state this directly rather than left stale or quietly dropped.
3. **STATE.md hand-edit followed the file's own established nesting precedent exactly** rather than inventing a new convention: every one of the file's 23 existing nested "Previously:" levels is left unclosed (no per-level closing quote), with all closing deferred to a single cascade at the very end of the field. Mirrored this precisely: added the new level unclosed, and added exactly one more `\"` to the final cascade.

## Deviations from Plan

None — plan executed exactly as written. Both tasks' acceptance criteria were met:
- Task 1: `99-GATE-EVIDENCE.md` contains all six headed sections (including "Cross-library behavior-change check") and one line matching `^PHASE99-GATE: `; all 7 module logs contain a `^BUILD` line; `CollectionSupertypeClassifierExtractionTest` 3/3 and `KotlinxCollectionsImmutableRealLibraryConsumerProofTest` 5/5 confirmed green in this fresh run's own XML; zero failures anywhere so the failure-attribution section is empty and `git worktree list` stayed clean (no worktree was ever needed); `git diff --stat HEAD~1` listed only `99-GATE-EVIDENCE.md`.
- Task 2: gate read `PHASE99-GATE: PASS` before any tick; the precondition check (`grep -cF "[ ] **COLL-01**"`) returned exactly `1` before editing; all five acceptance-criteria greps (re-run with `-E`/`-F` explicitly, not `-r` on piped stdin, after one `grep -r`-on-stdin false-positive was caught and corrected) pass at `HEAD`; `git diff --stat HEAD~1` lists exactly the five intended files.

One minor documentation nuance (not a deviation from the plan's own content instructions, since the plan itself dictates the fixes-table citation text): the plan's own acceptance-criteria phrasing for "the old bullet's member-visibility half is gone" used the substring `PersistentList.Builder.add\`` as its distinguishing grep — but the SAME plan also instructs the new fixes-table row to cite `PersistentList.Builder.add`/`.size`, so that substring legitimately still appears in the file (in the new row), by design. Verified the actual deletion using two substrings unique to the deleted paragraph instead (`"invisible to a Scala consumer"` and `"value add is not a member"`), both confirmed absent at HEAD.

## Issues Encountered

One self-caught, self-corrected verification mistake: an initial acceptance-check grep (`grep -rnE "Phase 99|COLL-01" docs/FEATURE_PARITY.md`, piped from `git show HEAD:...`) returned matches from unrelated files (`REQUIREMENTS.md`, `ROADMAP.md`) because `-r` on piped stdin input caused the system's `ugrep -G` wrapper to fall back to a recursive directory search of the cwd instead of reading stdin — exactly the documented `grep`/`ugrep` gotcha this project's own standing rules warn about. Re-ran without `-r` (correct for stdin input) and confirmed the actual result: zero `Phase 99`/`COLL-01` matches in `docs/FEATURE_PARITY.md` at HEAD, as intended.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 99 (COLL-01) is fully closed: fix landed (99-02), real-library proof flipped (99-03), fresh gate green with explicit cross-library disclosure (99-04, this plan).
- `docs/FEATURE_PARITY.md` accurately reflects both the closed member-visibility mechanism and the now-closed delegation-based assignability axis, while keeping `kotlin.CharSequence`/`kotlin.Function1` open, unchanged, for a future phase to pick up if ever prioritized.
- `.planning/STATE.md`'s NEXT STEP points to `/gsd:plan-phase 100` (koin-core — Static-Only Object Runtime-Backing Forwarder, DI-01), per `ROADMAP.md`'s existing phase order.
- No blockers.

---
*Phase: 99-kotlinx-collections-immutable-supertype-classifier-member-visibility*
*Completed: 2026-10-23*

## Self-Check: PASSED

- FOUND: .planning/phases/99-kotlinx-collections-immutable-supertype-classifier-member-visibility/99-GATE-EVIDENCE.md (contains `PHASE99-GATE: PASS`)
- FOUND: docs/FEATURE_PARITY.md modified (member-visibility bullet replaced, delegation residual rewritten, fixes-table row added)
- FOUND: .planning/phases/99-kotlinx-collections-immutable-supertype-classifier-member-visibility/99-VALIDATION.md (`status: complete`, `nyquist_compliant: true`)
- FOUND: .planning/REQUIREMENTS.md (`[x] **COLL-01**`, traceability `Complete`)
- FOUND: .planning/ROADMAP.md (`[x] **Phase 99:`, `4/4 | Complete | 2026-10-23`)
- FOUND: .planning/STATE.md (`PHASE 99 COMPLETE` in first 40 lines)
- FOUND commit 0836e179 (Task 1: gate evidence)
- FOUND commit f61152c9 (Task 2: bookkeeping)
- CONFIRMED: `git diff --stat c95124ac..HEAD -- '*/src/main/*'` lists exactly `MetadataClassExtractor.kt` and `MetadataTypeMapper.kt`
- CONFIRMED: `git status --short` shows only the 5 known pre-existing untracked phase directories
