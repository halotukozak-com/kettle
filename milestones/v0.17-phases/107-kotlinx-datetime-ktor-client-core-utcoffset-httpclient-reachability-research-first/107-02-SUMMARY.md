---
phase: 107-kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability-research-first
plan: 02
subsystem: testing

# Dependency graph
requires:
  - phase: 107-01
    provides: GREEN-first permanent regression coverage for both of DATETIME-01's measured verdicts (UtcOffset fully reachable; HttpClient's generic overload reachable, two overloads tripwired at the pre-existing star-projection boundary)
provides:
  - "A fresh, worktree-isolated, attributed PHASE107-GATE verdict (PASS) with a byte-for-byte base reproduction of the one module-gate failure"
  - "docs/FEATURE_PARITY.md and docs/SUPPORT.md corrected from 'unexercised' to the measured, confirmed-non-defect wording for both UtcOffset and HttpClient"
  - "107-VALIDATION.md finalized; DATETIME-01 and Phase 107 ticked Complete in REQUIREMENTS.md/ROADMAP.md/STATE.md"
affects: ["v0.17 milestone audit"]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Disposable detached worktrees (not the dirty main tree) for every Gradle run, per kettle-gradle-build-hygiene"
    - "Byte-for-byte base reproduction (same testcase name + SHA-256 of the failure message) rather than citing an earlier phase's reproduction on a different base, per kettle-gsd-phase-workflow's requirement-ticks rule"
    - "Surgical git-index staging to edit a docs file whose working-tree copy carries the owner's own uncommitted whole-file reformat, without staging that reformat"

key-files:
  created:
    - .planning/phases/107-kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability-research-first/107-GATE-EVIDENCE.md
  modified:
    - docs/FEATURE_PARITY.md
    - docs/SUPPORT.md
    - .planning/phases/107-kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability-research-first/107-VALIDATION.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Did not cite Phase 106's own gate-evidence reproduction of KoinCoreRealLibraryConsumerProofTest, because it ran on Phase 106's own base (c95cd2e2), not Phase 107's (a0f06d13) -- per kettle-gsd-phase-workflow's rule that a reproduction taken on another base does not count. Re-ran it fresh on a0f06d13 instead, and hashed the failure message to prove byte-for-byte identity rather than eyeballing a 55KB message string."
  - "Recreated a second disposable detached worktree at HEAD (p107-head2) to get a directly comparable fresh XML for the hash comparison, after the original p107-head worktree (used for the sweep and module gate) had already been removed per the plan's own step-by-step worktree lifecycle."

requirements-completed: [DATETIME-01]

# Metrics
duration: ~70min
completed: 2026-10-26
---

# Phase 107 Plan 02: Fresh Gate, Non-Defect Disclosure, and Bookkeeping Summary

**Fresh worktree-isolated :kettle-testkit:test gate (369 tests, 1 pre-existing failure byte-for-byte reproduced on base) closes Phase 107 with PHASE107-GATE: PASS, disclosing both UtcOffset and HttpClient as confirmed non-defects in docs and ticking DATETIME-01 Complete -- the fifth and last of v0.17's five phases.**

## Performance

- **Duration:** ~70 min
- **Started:** ~2026-10-26T20:30 UTC (approx, first file reads)
- **Completed:** 2026-10-26T20:56 UTC (local 21:56+01:00)
- **Tasks:** 2
- **Files modified/created:** 7 (1 new gate-evidence file, 6 modified: 2 docs, 4 `.planning/` bookkeeping files)

## Accomplishments
- Confirmed, via `git log`/`git diff --stat a0f06d13..HEAD -- '*/src/main/*'`, that zero production code changed across all of Phase 107 (107-01 and this closing plan)
- Ran a fresh, cache-cleared, worktree-isolated targeted sweep (6 classes matched by `*KotlinxDatetimeConsumerProofTest*`, `*KtorClientCoreRealLibraryConsumerProofTest*`, `*ConsumerFixtureFactoryTest*`, `*ExpectActual*`, `*AtomicfuRealLibraryConsumerProofTest*`, `*SerializationCoreRealLibraryConsumerProofTest*`): 113 tests total, 0 failures; all four new Phase 107 fixture folders confirmed as passing testcases inside `ConsumerFixtureFactoryTest`'s own fresh XML
- Ran a fresh, cache-cleared, worktree-isolated full `:kettle-testkit:test --rerun --continue` module gate: 369 tests, 1 failure (`KoinCoreRealLibraryConsumerProofTest`), 0 errors, 1 standing skip
- Independently reproduced the one failure on Phase 107's own pre-phase base (`a0f06d13`), not by citing Phase 106's own gate evidence (which reproduced it on Phase 106's own, different base) -- confirmed byte-for-byte identical via the testcase name and a SHA-256 hash of the 54974-character failure message, matching on both `a0f06d13` and HEAD
- Wrote `107-GATE-EVIDENCE.md` with the full step-1 empty-diff proof, both run tables, the attribution, and both "Confirmed non-defect" sections (UtcOffset measured `Z|+01:00|+01:30|+01:30`; HttpClient's engine-factory overload proven, its two other overloads pinned at the invariant star-projection boundary) -- `PHASE107-GATE: PASS`
- Corrected `docs/FEATURE_PARITY.md`'s cross-file toplevel-FUNCTION-merge bullet and `docs/SUPPORT.md`'s matching row from "unexercised" to the measured, confirmed-non-defect wording, via the surgical git-index staging procedure, leaving the owner's own uncommitted whole-file `FEATURE_PARITY.md` table reformat untouched and still uncommitted
- Finalized `107-VALIDATION.md` (`status: complete`, `nyquist_compliant: true`, all four per-task rows green, Scope Decisions section added, Sign-Off approved)
- Hand-ticked `REQUIREMENTS.md` (DATETIME-01 Complete, traceability row, Validated 5/5), `ROADMAP.md` (Phase 107 checkbox, both plan checkboxes, Success Criterion 3 outcome line, Progress row 2/2 Complete), and `STATE.md` (frontmatter `status`, `Current Position`, pointing the next step at `/gsd:audit-milestone` for v0.17)

## Task Commits

1. **Task 1: Fresh regression sweep, module gate, attribution, and gate evidence** - `76e2f8b9` (docs)
2. **Task 2: Disclosure docs, VALIDATION finalization, hand-edited bookkeeping** - `6ec4f1ec` (docs)

**Plan base:** `df0bb524` (master HEAD before this plan's first commit, the tip of 107-01).

## Files Created/Modified

- `.planning/phases/107-kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability-research-first/107-GATE-EVIDENCE.md` - new; full gate evidence, `PHASE107-GATE: PASS`
- `docs/FEATURE_PARITY.md` - cross-file toplevel-FUNCTION-merge bullet corrected from "unexercised" to the measured confirmed-non-defect wording for both UtcOffset and HttpClient (via the git-index surgical-staging procedure; the owner's own uncommitted whole-file reformat stayed untouched/unstaged)
- `docs/SUPPORT.md` - matching compatibility-table row corrected the same way (not dirty, edited and `git add`ed directly)
- `.planning/phases/107-kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability-research-first/107-VALIDATION.md` - finalized to `status: complete`/`nyquist_compliant: true`, all rows green, Scope Decisions added, Sign-Off approved
- `.planning/REQUIREMENTS.md` - DATETIME-01 ticked `[x]` with the measured-closure sentence appended; traceability row `Complete`; Validated count 5/5; footer date updated
- `.planning/ROADMAP.md` - Phase 107 checkbox ticked with the measured outcome; both `107-0N-PLAN.md` checkboxes ticked; Success Criterion 3 given a dated outcome line; Progress row `2/2 | Complete | 2026-10-26`
- `.planning/STATE.md` - frontmatter `status` and `Current Position` rewritten for Phase 107's close (prior Phase 106 entry preserved as a `Previously —`/`Previously:` history block); next step pointed at `/gsd:audit-milestone` for v0.17

## Decisions Made

- **Re-ran the Koin failure's base reproduction fresh on Phase 107's own base (`a0f06d13`) rather than citing Phase 106's `106-GATE-EVIDENCE.md`'s own reproduction of the same testcase.** Phase 106's reproduction ran on Phase 106's own pre-phase base (`c95cd2e2`), a different commit from Phase 107's base. Per this project's own `kettle-gsd-phase-workflow` skill ("Citing an earlier phase's reproduction is allowed only when that reproduction ran on this phase's own pre-phase commit ... A reproduction taken on another base does not count"), citing it would not have satisfied the attribution requirement, so a fresh worktree reproduction was run instead.
- **Verified byte-for-byte identity via SHA-256 of the failure message rather than a visual diff.** The failure message is 54974 characters (a full dump of koin-core's `mapperUnsupported` list), too large to usefully eyeball or fit in a single tool-context read. Extracting the `<failure message="...">` attribute from both runs' JUnit XML and hashing it gave an unambiguous, reproducible identity check.
- **Recreated a second disposable worktree (`p107-head2`) at the same HEAD commit for the comparison**, since the original `p107-head` worktree (used for the sweep and the module gate) had already been removed per the plan's own step order before the need for a fresh, directly-comparable HEAD-side failure-message XML became clear. Both worktrees were removed again immediately after the comparison.

## Deviations from Plan

None - plan executed exactly as written for both tasks. The one procedural addition above (a second HEAD-side worktree for the hash comparison) is within the plan's own Task 1 step 3 instruction to run "the same command filtered to each failing class" for attribution and does not change scope, files touched, or verdict.

## Issues Encountered

**An unrelated, separate-session commit landed on `master` immediately after this plan's own closing commit.** After this plan's final commit (`6ec4f1ec`, 21:56:32+01:00), a commit `09f2516d` (`test(consumerFixtures): tag disclosed known-gap fixtures with knownGap metadata`, 21:57:04+01:00) landed from the owner's own live, separate session, adding `knownGap=true`/`knownGapReason=` properties to five consumer fixtures' `setup.properties` files, including two of this phase's own tripwire fixtures (`ktor-client-core-httpclient-block-only-overload-gap`, `ktor-client-core-httpclient-engine-block-star-projection-gap`). This is purely additive metadata (it does not touch either fixture's `expect=` assertion) and is consistent with the "Working-tree note" convention this and prior phases' gate evidence already documents (the main tree carries the owner's own continuously-growing uncommitted/committed work from a separate session throughout). Re-confirmed after this commit landed: `git diff --stat a0f06d13..HEAD -- '*/src/main/*'` is still empty, and `git log --oneline a0f06d13..HEAD -- '*/src/main/*' | grep -c 107` is still `0` -- this phase's own gate verdict and empty-production-diff claim are unaffected. Not fixed or reverted (out of scope; not this phase's own commit).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 107 is CLOSED. This was the fifth and last of v0.17's five phases; all 5/5 v0.17 requirements (HTMLDSL-03, HTMLDSL-04, HTMLDSL-05, HTMLDSL-06, DATETIME-01) are now Complete.
- **NEXT STEP:** `/gsd:audit-milestone` for v0.17 kotlinx-html/kotlinx-datetime Residual Gap Fixes, per this project's own `kettle-gsd-phase-workflow` skill ("Produce the milestone audit before archival") and the user's own standing full-autonomy instruction to continue across phase/milestone boundaries without pausing.
- One flagged item for the orchestrator, not edited by this plan (out of scope for a closing-plan edit): `.claude/skills/kettle-gradle-build-hygiene/SKILL.md`'s "Standing baseline (dated 2026-10-17, gate runs of Phases 83-87)" paragraph lists five standing-failure clusters for a full `./gradlew build --continue` gate; it does not mention `KoinCoreRealLibraryConsumerProofTest`, which has now been an independently-reproduced standing failure across Phases 106 and 107's own `:kettle-testkit:test` gates. The skill's own baseline paragraph may be worth a dated update to add this sixth cluster during a future skill-maintenance pass.

## Self-Check: PASSED

All 7 created/modified files confirmed present on disk via `[ -f ... ]` checks; both task commits (`76e2f8b9`, `6ec4f1ec`) confirmed present in `git log --oneline --all` and resolvable via `git cat-file -e`. `git worktree list` confirmed clean (only the main tree and the owner's own pre-existing `agent-aecb8e3ae47d30fce` worktree remain; no `p107-head`/`p107-base`/`p107-head2` left behind).

---
*Phase: 107-kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability-research-first*
*Completed: 2026-10-26*
