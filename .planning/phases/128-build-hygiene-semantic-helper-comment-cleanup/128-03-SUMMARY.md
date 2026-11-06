---
phase: 128-build-hygiene-semantic-helper-comment-cleanup
plan: 03
subsystem: testing
tags: [kotlin, junit5, comment-hygiene, kettle-gradle-plugin, kettle-testkit]

requires:
  - phase: 128-build-hygiene-semantic-helper-comment-cleanup
    provides: "128-01 buildSrc/build-script dedup, 128-02 FunctionMapping.kt helper extraction (neither touches this plan's 7 files)"
provides:
  - "All 15 COMMENT-01 worst-offender sites, plus 4 disclosed same-file widenings, trimmed to present-tense comments/strings with no GSD citation or refactor-history narration"
  - "Http4kConsumerProofTest's previouslyEnclosingBoundRefused field renamed to enclosingBoundLensTypes"
  - "ShadowMavenRepoProbeTest's phase1/phase2 labels and locals renamed to cold run/warm run"
affects: [128-04-gate]

tech-stack:
  added: []
  patterns:
    - "skeleton_diff.py comment/string-blanking identity check, with a backtick-identifier fix for possessive-apostrophe test names"

key-files:
  created: []
  modified:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillClasspathOverrideProbeTest.kt
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ShadowMavenRepoProbeTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt

key-decisions:
  - "Fixed a latent bug in the plan's own skeleton_diff.py: backtick-quoted Kotlin test names containing a possessive apostrophe (e.g. `` `...'s multifile facade-and-part shape...` ``) were misparsed as single-quote char-literal starts, swallowing large spans of real code as a bogus blanked string. Added a backtick-pass-through branch before the quote branch; re-verified SKELETON-IDENTICAL on all 7 files afterward. This is a tool fix, not a change to any of the 7 declared files."
  - "Left ConsumerJarProofTest.kt's three other 'former 3.3.8' measurement-report strings (lines ~259/287/316, pre-existing at those line numbers) untouched: the task's own action text names only sites 13/14, and the decisions' 4 named widenings (a)-(d) do not cover this file. Those three are legitimate measured-divergence assertion messages, not GSD citations or change-history narration. The plan's own verify grep (`cjp=0` expected) does not distinguish these from sites 13/14, so it reports `cjp=3`, not 0 -- a drift in the plan's own verify oracle, not a defect in this execution. Recorded for 128-04's deferred-items.md."
  - "Commit subjects use refactor(128-03): ...; REQUIREMENTS.md and STATE.md left untouched per the plan -- 128-04 does all closure bookkeeping."

requirements-completed: []

duration: 55min
completed: 2026-11-06
---

# Phase 128 Plan 03: COMMENT-01 Worst-Offender Comment Cleanup Summary

**Stripped GSD-phase citations and refactor-history narration from the 15 COMMENT-01 worst-offender sites across 7 test files in two modules, plus 4 disclosed same-file widenings, in 3 atomic commits (two comment/string-only, one carrying the 4 identifier renames) — zero behavior change, confirmed by a code-skeleton identity check and a 7-class targeted test re-run (31 tests, 0 failures).**

## Performance

- **Duration:** ~55 min
- **Tasks:** 3
- **Files modified:** 7 (test files) + 1 (ROADMAP.md, optional tick)

## Accomplishments

- Task 1 (commit `591399fa`): trimmed Mill Phase-28/26-RESEARCH citations (sites 1-4), rewrote MultiFileClassGroundTruthTest's PRE-FIX/POST-FIX labels across the whole file (sites 10-11 plus every other POST-FIX/PRE-FIX occurrence — widening (a)), and restated CoreSurfaceProofTest's merged-facade KDoc (site 12) in present tense.
- Task 2 (commit `98cda308`): restated ConsumerJarProofTest's single-leg-matrix and bare-tasty KDocs (sites 13-14), KotlinxDatetimeConsumerProofTest's two "Resolved" paragraphs plus the "today" sentence (site 15, widening (d)), and Http4kConsumerProofTest's (b)-refusal comment (site 8) plus the full Lens-rung KDoc (site 9, widening (c): opening paragraph, Rung D bullet, closing paragraph).
- Task 3 (commit `76ddde42`): renamed Http4kConsumerProofTest's `previouslyEnclosingBoundRefused` field to `enclosingBoundLensTypes` (site 7) with its KDoc and both use sites restated; relabeled ShadowMavenRepoProbeTest's "phase 1"/"phase 2" to "cold run"/"warm run" across the whole file (sites 5-6, widening (b): 10 labels/literals plus the 3 locals `phase1Result`/`phase2Result`/`csrEntriesAfterPhase1` -> `coldRunResult`/`warmRunResult`/`csrEntriesAfterColdRun`).
- All 5 citation/history greps named in the plan's acceptance criteria return the expected counts (see per-task detail below), except the known `cjp=3` drift documented above.
- Code-skeleton identity confirmed for all 7 files (5 comment/string-only, 2 modulo the 4 named renames).
- Targeted re-run of all 7 classes: 31 tests total, 0 failures, 0 errors, 0 skipped.

## Task Commits

1. **Task 1: Sites 1-4, 10-12 plus MultiFile's full POST-FIX/PRE-FIX sweep** - `591399fa` (refactor)
2. **Task 2: Sites 8-9, 13-15 plus the Lens-rung KDoc and the "today" sentence** - `98cda308` (refactor)
3. **Task 3: Site 7 rename plus ShadowMavenRepoProbeTest's cold/warm relabel, then the 7-class targeted run** - `76ddde42` (refactor)

**Plan metadata:** `024702ad` (docs: tick ROADMAP line) — SUMMARY commit follows this report.

## PLAN_BASE

`85ff6158d1c514d30ce65536c9a6086d9bd1ac52` (HEAD immediately before Task 1's first edit; = tip of 128-02's own metadata commit `85ff6158`).

## Per-site before/after line numbers

Line numbers are PLAN_BASE (before) vs. the file's state after this plan's 3 commits (after); PLAN_BASE numbers were re-measured with grep before editing, since the plan's own citations drifted slightly (noted where relevant).

| Site | File | Before (PLAN_BASE) | After | Commit |
|---|---|---|---|---|
| 1 | MillClasspathOverrideProbeTest.kt | :64 | :64 | `591399fa` |
| 2 | MillClasspathOverrideProbeTest.kt | :147 | :147 | `591399fa` |
| 3 | MillClasspathOverrideProbeTest.kt | :153 | :153 | `591399fa` |
| 4 | MillClasspathOverrideProbeTest.kt | :170 | :170 | `591399fa` |
| 5 | ShadowMavenRepoProbeTest.kt | :233 ("Phase 1") | :233 ("Cold run") | `76ddde42` |
| 6 | ShadowMavenRepoProbeTest.kt | :261 ("Phase 2") | :261 ("Warm run") | `76ddde42` |
| 7 | Http4kConsumerProofTest.kt | :69-73 (field) | :69-71 (field) | `76ddde42` |
| 8 | Http4kConsumerProofTest.kt | :204-205 | :204-205 | `98cda308` |
| 9 | Http4kConsumerProofTest.kt | :287-323 (full Lens-rung KDoc) | :287-292 (compressed) | `98cda308` |
| 10 | MultiFileClassGroundTruthTest.kt | :423-425 | :421-422 | `591399fa` |
| 11 | MultiFileClassGroundTruthTest.kt | :448-452 | :443-446 | `591399fa` |
| 12 | CoreSurfaceProofTest.kt | :47-53 | :47-52 | `591399fa` |
| 13 | ConsumerJarProofTest.kt | :24-27 | :24-26 | `98cda308` |
| 14 | ConsumerJarProofTest.kt | :214-217 | :212-214 | `98cda308` |
| 15 | KotlinxDatetimeConsumerProofTest.kt | :147-153 and :164-174 | :145-150 and :161-168 | `98cda308` |

(Line drift after each commit is from the shortened text; re-measured per-task before editing, as the plan's own interfaces note required.)

## Disclosed widenings (named per the plan's decisions)

- **(a) MultiFileClassGroundTruthTest.kt** — every `POST-FIX`/`PRE-FIX` label in the file was rewritten, not only the cited sites 10/11: the class KDoc (~95-96), the method KDoc (~349-352), and the literals at ~412/415/431/436/445/459 all dropped `POST-FIX`/`PRE-FIX` language. `grep -ciE 'post-fix|pre-fix|this fix touched|once the fix landed'` on the file is now `0` (was 12 matching lines at PLAN_BASE for the plain `post-fix|pre-fix` case).
- **(b) ShadowMavenRepoProbeTest.kt** — all 10 "phase 1"/"phase 2" stage labels and literals became "cold run"/"warm run" (including the 2 extra "phases" uses in the shared-cache comment and the shared-across-both-X evidence line), plus the 3 locals `phase1Result`/`phase2Result`/`csrEntriesAfterPhase1` -> `coldRunResult`/`warmRunResult`/`csrEntriesAfterColdRun`. `grep -ci phase` on the file is now `0`.
- **(c) Http4kConsumerProofTest.kt** — the whole Lens-rung KDoc (site 9's surrounding comment, not only the one cited bullet) was rewritten in present tense: the opening paragraph (former "The pickler fix ... a mapper change removed the ... refuse that had made that fix unreachable"), the Rung D bullet, and the closing paragraph (former "would ... force a regression-prone hard failure on two other gaps") are now stated as current fact, with the mechanism-detail (pickler chain, rung A/B/C descriptions) kept.
- **(d) KotlinxDatetimeConsumerProofTest.kt** — item 2's "Not callable from Scala today: calling with 2 args fails" was rewritten to "Without that synthesis, calling with 2 args fails", so it no longer contradicts the rewritten current-state paragraph directly below it.

## Skeleton-check output

All 7 files checked with `$S/skeleton_diff.py <PLAN_BASE> WORKTREE <file>` (5 files parameterless, 2 with the named renames), using a locally patched copy of the plan-specified script (see Deviations below):

```
MillClasspathOverrideProbeTest.kt           SKELETON-IDENTICAL  (15097 -> 14982 bytes)
MultiFileClassGroundTruthTest.kt            SKELETON-IDENTICAL  (22276 -> 21622 bytes)
CoreSurfaceProofTest.kt                     SKELETON-IDENTICAL  (5284  -> 5145  bytes)
ConsumerJarProofTest.kt                     SKELETON-IDENTICAL  (17860 -> 17628 bytes)
KotlinxDatetimeConsumerProofTest.kt         SKELETON-IDENTICAL  (48192 -> 47650 bytes)
Http4kConsumerProofTest.kt                  SKELETON-IDENTICAL  (50643 -> 49077 bytes)
Http4kConsumerProofTest.kt   (renamed previouslyEnclosingBoundRefused=enclosingBoundLensTypes)         SKELETON-IDENTICAL
ShadowMavenRepoProbeTest.kt  (renamed phase1Result=coldRunResult phase2Result=warmRunResult
                               csrEntriesAfterPhase1=csrEntriesAfterColdRun)                            SKELETON-IDENTICAL
```

Citation/relabel greps (per-task acceptance criteria):
- Task 1: `mill=0 chosen=1 multi=0 core=0`; `33-04-postfix-grouping` evidence filename count = 1 (untouched).
- Task 2: `cjp=3` (see decision above re: the plan's own verify-oracle drift; sites 13/14 themselves are both clean) `kx=0 kxState=2 kxNowFixed=1 h4k=0`.
- Task 3: `h4kOld=0 h4kNew=2 shadowPhase=0 shadowCold=4`.

## Per-class XML counts (targeted re-run, `--rerun --continue`)

| Class | tests | failures | errors | skipped |
|---|---|---|---|---|
| MillClasspathOverrideProbeTest | 1 | 0 | 0 | 0 |
| ShadowMavenRepoProbeTest | 3 | 0 | 0 | 0 |
| Http4kConsumerProofTest | 8 | 0 | 0 | 0 |
| MultiFileClassGroundTruthTest | 4 | 0 | 0 | 0 |
| CoreSurfaceProofTest | 2 | 0 | 0 | 0 |
| ConsumerJarProofTest | 6 | 0 | 0 | 0 |
| KotlinxDatetimeConsumerProofTest | 7 | 0 | 0 | 0 |

No non-zero `failures`/`errors` occurred, so no PLAN_BASE worktree reproduction was needed (`git worktree list | grep -c wt-128-03` = 0 throughout).

## Pre-existing failures

None observed in this plan's targeted classes.

## Files Created/Modified

- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillClasspathOverrideProbeTest.kt` — Phase 28/26-RESEARCH citations removed from 4 evidence strings
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ShadowMavenRepoProbeTest.kt` — all "phase 1"/"phase 2" labels/locals -> "cold run"/"warm run"
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` — field rename, (b)-comment and Lens-rung KDoc restated
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt` — full-file POST-FIX/PRE-FIX sweep
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt` — merged-facade KDoc restated
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt` — single-leg-matrix and bare-tasty KDocs restated
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` — two "Resolved" paragraphs plus the "today" sentence restated
- `.planning/ROADMAP.md` — this plan's own `Plans:` checkbox ticked (optional, isolated one-line commit `024702ad`)

## Decisions Made

See `key-decisions` in frontmatter: the skeleton_diff.py backtick fix, and the ConsumerJarProofTest `cjp=3` verify-oracle drift (both explained above).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Fixed a backtick-identifier parsing bug in the plan-specified `skeleton_diff.py`**
- **Found during:** Task 1 (verifying MultiFileClassGroundTruthTest.kt's comment-only edit)
- **Issue:** The plan's own tokenizer treated any apostrophe as a single-quote char-literal delimiter, including apostrophes inside backtick-quoted Kotlin test names (`` `...'s multifile facade-and-part shape, measured`() `` and similar). This made it scan forward to the *next* stray apostrophe (often hundreds of lines later), misclassifying a large span of real comments/code as a blanked "string" — producing a false `SKELETON-DIFFERS` on a verified comment-only diff.
- **Fix:** Added a dedicated backtick-span branch (scan to the next backtick, pass the content through unblanked, since it's a real identifier) ahead of the single/double-quote branch, in the local scratchpad copy only (`$S/skeleton_diff.py`). Re-ran all 7 checks afterward; all now report `SKELETON-IDENTICAL`.
- **Files modified:** none of the plan's 7 declared files — only the scratchpad helper script, which is not a plan artifact.
- **Verification:** Confirmed via `git diff` that each file's actual changes are comment/string-literal-only (manually inspected), then re-ran the patched script for SKELETON-IDENTICAL on all 7 files/rename-pairs.
- **Committed in:** not committed (scratchpad-only change); the task commits (`591399fa`, `98cda308`, `76ddde42`) are unaffected.

---

**Total deviations:** 1 auto-fixed (1 blocking — tool bug in the plan's own verification helper, not in this plan's scope files).
**Impact on plan:** No scope creep. The fix only restored the verification tool's own correctness; none of the 7 declared files were touched beyond what the plan specified.

## Issues Encountered

- The plan's Task 2 verify grep for ConsumerJarProofTest (`cjp=0` expected) returns `cjp=3` because the file has three additional "former 3.3.8" measurement-report strings (at lines ~259/287/316, pre-existing, not among sites 13/14, not named in any of the 4 disclosed widenings). Left untouched per the task's own explicit action text; recorded above for 128-04's deferred-items.md.

## Out-of-scope residuals (verbatim from the plan's decisions, for 128-04's deferred-items.md)

> Out of scope, do NOT touch (Plan 04 records them in deferred-items.md): evidence-file basenames passed to `recordEvidence`/`MultiFileEvidence.record`/`deriveRecording`/`DefaultBridgeEvidence.record` (e.g. "26-04-mill-line-decision.txt", "33-04-postfix-grouping", "37-04-lens-rung3"); these are real filenames matching committed archived evidence. Also `[CSPIKE-01]`/`[CPARITY-01]` println tags, `MULTIFILE-01` in CoreSurfaceProofTest's assertion message (~103), `VARARG-01` (~655) and `evidence/34.1-05-...` (~672) in Http4kConsumerProofTest, and KotlinxDatetimeConsumerProofTest's code comment `now-fixed` (~527). None is one of the 15 cited sites.

Additionally recorded by this execution: ConsumerJarProofTest.kt's three "former 3.3.8" measurement-report strings at (post-edit) lines ~259/287/316, out of this plan's declared scope (see Issues Encountered above).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

All 3 of this plan's commits are in place; 7 declared files match the plan's `files_modified` list exactly; `git status --short` shows no foreign-dirty footprint beyond the pre-existing untracked `.metals/`/`.openidea/` IDE scratch dirs. REQUIREMENTS.md and STATE.md deliberately untouched — 128-04's closing gate should tick COMMENT-01 after its own full-phase verification and fold in the deferred-items noted above (the `cjp=3` drift and the ConsumerJarProofTest residuals).

---
*Phase: 128-build-hygiene-semantic-helper-comment-cleanup*
*Completed: 2026-11-06*

## Self-Check: PASSED

All 7 declared files plus this SUMMARY.md exist on disk; all 5 commits (`591399fa`, `98cda308`, `76ddde42`, `024702ad`, `e9f7157e`) are present in `git log`. No missing items.
