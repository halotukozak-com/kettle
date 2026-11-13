---
phase: 112-kotlin-2-3-line
plan: 04
subsystem: build
tags: [kotlin-compiler-plugin, gradle, kctfork, kotlin-2.3, context-parameters, holdsin-contract, phase-close]

# Dependency graph
requires:
  - phase: 112-kotlin-2-3-line
    provides: "plan 03's contextParametersNeedFlag = true threading on line 23 and its measured holdsIn-contract DECISION: NOT NEEDED, plus a fresh six-line no-regression proof"
provides:
  - "kt23.txt, the 2.3.x line's own empirically populated exclusion ledger (1 CONSTRUCT-ABSENT entry, identical target/category to kt22.txt's own entry)"
  - "A green testKt23 (tests=665 failures=0 errors=0 skipped=0) on real Kotlin 2.3.21 forced over kctfork 0.12.1's bundled 2.3.0"
  - "112-GATE-EVIDENCE.md (PHASE112-GATE: PASS) and a finalized 112-VALIDATION.md closing the phase"
  - "KTMATRIX-04 Validated in REQUIREMENTS.md; Phase 112 closed in ROADMAP.md/STATE.md"
affects: [113-ci-docs-wrap-up]

# Tech tracking
tech-stack:
  added: []
  patterns: ["A measured per-line flag decision can turn out NOT NEEDED under full test execution too, not just the isolated kotlinc smoke fixture: this plan's own full-suite flag-on run independently confirmed plan 03's holdsIn-contract smoke measurement, with every vendored-Arrow testcase passing unflagged"]

key-files:
  created:
    - .planning/phases/112-kotlin-2-3-line/evidence/testKt23-flag-on-first-run.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/testKt23-final.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/testKt23-counts.txt
    - .planning/phases/112-kotlin-2-3-line/112-GATE-EVIDENCE.md
  modified:
    - kettle-compiler-plugin/kotlin-line-exclusions/kt23.txt
    - .planning/phases/112-kotlin-2-3-line/112-VALIDATION.md
    - .planning/phases/112-kotlin-2-3-line/deferred-items.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "kt23.txt's single genuine exclusion is the same deliberately flag-free ContextParameterIrProbeTest probe kt22.txt also carries (CONSTRUCT-ABSENT, 2.2.x->2.3.x substituted) -- confirmed byte-identical on target+category via a direct diff, not assumed from kt22's own count."
  - "Zero K1-BEHAVIOURAL and zero Arrow-holdsIn ledger entries were needed on kt23.txt: every AbstractMemberDefaultGroundTruthTest/SuspendClassMemberRuntimeRoundTripTest ground-truth case and every vendored-Arrow testcase PASSED unflagged on 2.3.21 in this plan's own full-suite run, independently confirming plan 03's isolated-fixture holdsIn smoke measurement under real test execution. Never add a ledger entry for a case that passed -- this plan followed that rule literally rather than copying kt22.txt's own 11 non-probe entries."
  - "kt22.txt's own 8 OTHER (Arrow holdsIn) entries were deliberately left as is, not retrofitted to match kt23's cleaner outcome -- out of KTMATRIX-04's literal scope, recorded as a Scope Decision rather than silently diverging."

patterns-established:
  - "A phase-closing plan's own full-suite flag-on run is itself a second, independent confirmation of an earlier plan's isolated kotlinc-smoke flag decision -- cite both when the two measurements agree, rather than treating the smoke fixture alone as sufficient."

requirements-completed: [KTMATRIX-04]

# Metrics
duration: 36min
completed: 2026-11-04
---

# Phase 112 Plan 04: Flag-On Ledger + Phase Close Summary

**Populated kt23.txt from a real flag-on testKt23 run (666/1, only the deliberately flag-free context-parameter probe), reproduced that outcome green (665/0), then closed Phase 112 with a PHASE112-GATE: PASS gate record and KTMATRIX-04 Validated.**

## Performance

- **Duration:** 36 min
- **Started:** 2026-11-04T10:07:14Z
- **Completed:** 2026-11-04T10:42:46Z
- **Tasks:** 2
- **Files modified:** 1 ledger file, 3 new evidence files, 3 phase-close docs, 3 bookkeeping files

## Accomplishments

- A fresh `./gradlew :kettle-compiler-plugin:testKt23 --rerun` with both inherited flags/decisions in
  effect (`contextParametersNeedFlag = true`, `-Xallow-holdsin-contract` NOT NEEDED so no mechanism to
  enable) measured `TOTAL tests=666 failures=1 errors=0 skipped=0` -- the single failure was
  `ContextParameterIrProbeTest`'s own deliberately flag-free probe, the exact same construct kt22.txt
  ledgers under `CONSTRUCT-ABSENT`. Freshness confirmed (0 stale `TEST-*.xml` files against the launch
  marker).
- Every one of kt22.txt's other 11 entries (3 `K1-BEHAVIOURAL` ground-truth cases, 8 `OTHER` vendored-Arrow
  `holdsIn` cases covering 33 testcases) measured **PASSED** on this line's own flag-on run -- a genuinely
  measured, line-specific outcome: 2.3.21's default-bridge placement and suspend member-descriptor shape
  happen to agree with the "current"-line ground truth those tests are pinned to, and the real `kotlinc`
  2.3.21 already accepts the vendored Arrow `holdsIn` contract unflagged (independently confirming plan
  03's isolated smoke measurement under real test execution, not just the isolated fixture).
- `kt23.txt` gained exactly one entry -- byte-identical target and category to kt22.txt's own
  `CONSTRUCT-ABSENT` entry, substituting only `2.2.x`->`2.3.x` in the reason text (confirmed via
  `diff <(cut -d'|' -f1,2 ...)` EMPTY). Re-ran `testKt23 --rerun`: `BUILD SUCCESSFUL in 13m 46s`,
  `tests=665 failures=0 errors=0 skipped=0` (`666 - 1 excluded = 665`).
- Task 2's whole-phase scope guard (base `7108ab81`, the commit before plan 01's first task): `docs`,
  `.github`, `build.gradle.kts`, `buildSrc`, `README.md`, and `kt19.txt`/`kt20.txt`/`kt21.txt`/`kt22.txt`/
  `kt24.txt` all diff EMPTY; the `testAllKotlinLines` block shows zero added/removed lines;
  `git diff --stat -- 'kettle-*/src/main'` is EMPTY; `git diff -M` on the compat-seam directories shows only
  two `//` range-comment pairs; `git diff -M --name-status` confirms the `compatPre22`->`compatPluginIdDirect`
  move is exactly one `R100` plus a comment-only `M` on `ir/IrCompat.kt`; `IrParameterKind` appears in no
  compat seam; `git diff --stat $REG..HEAD -- . ':(exclude).planning'` (REG = plan 03's own regression
  commit `0cb1da4a`) lists only `kt23.txt`, confirming the regression-evidence base stayed valid and the
  six-line gate did not need repeating.
- `112-GATE-EVIDENCE.md` written: `PHASE112-GATE: PASS (disclosed: one unthreaded-by-design kt22 Arrow
  holdsIn difference, inherited pre-existing kt19/kt20 failure pair)`, with SC1 (testKt23 really runs
  against the 3-patch-overridden 2.3.21) and SC2 (kt23.txt's measured ledger, same context-parameter
  treatment as kt22.txt, the Arrow difference explained not unexplained) each carrying quoted evidence, a
  Compat-seam split section mirroring plans 01-02's own empty diffs, and a mandatory six-row No-regression
  table.
- `112-VALIDATION.md` finalized: `status: complete`, `wave_0_complete: true`, every Per-Task Verification
  Map row flipped to `✅ green` (correcting one row's text to the real measured outcome --
  `holdsInContractNeedFlag` was never built as a mechanism, since the decision came back NOT NEEDED), every
  Wave 0 item ticked, new `## Measured Results` and `## Scope Decision` sections added.
- `deferred-items.md` extended with a "Handed to the CI/docs wrap-up phase (Phase 113)" section (inheriting
  Phase 111's own list plus this phase's own three compat-seam-paragraph corrections) and a "Candidate
  follow-up" section naming `holdsInContractNeedFlag` on line 22 as unmeasured.
- `KTMATRIX-04` ticked `[x]` Validated in `REQUIREMENTS.md` (traceability row flipped, coverage counts
  `5/9 -> 6/9`); `ROADMAP.md` hand-edited (Phase 112 checkbox, all four `112-0N` Plans-list entries,
  Progress row `0/TBD -> 4/4 Complete`); `STATE.md` hand-edited throughout (status, stopped_at,
  last_updated, last_activity, the `progress:` frontmatter block, and the Current Position section).

## Task Commits

Each task was committed atomically:

1. **Task 1: Flag-on testKt23 run, populate kt23.txt from its failures, re-run to green** - `9f7ad62f` (test)
2. **Task 2: Scope guard, 112-GATE-EVIDENCE.md, finalize 112-VALIDATION.md, deferred-items, and hand-edited bookkeeping** - `f5ce6bb9` (docs, phase-close evidence) + `12b6c0de` (docs, bookkeeping)

_Note: Task 2's acceptance criteria named a single commit; it is split across two here because the plan's
own step 5 ("Commit the three phase files") and step 6 ("Bookkeeping by hand... commit by explicit path")
are each their own explicit-pathspec commit, matching this project's own established precedent (e.g. plan
111-03's split between its gate-evidence commit and no separate bookkeeping commit was itself one commit --
here the plan's own wording asked for two)._

## Files Created/Modified

- `kettle-compiler-plugin/kotlin-line-exclusions/kt23.txt` - gained its single `CONSTRUCT-ABSENT` entry
- `.planning/phases/112-kotlin-2-3-line/evidence/testKt23-flag-on-first-run.txt` - the flag-on first-run per-testcase extraction (666/1)
- `.planning/phases/112-kotlin-2-3-line/evidence/testKt23-final.txt` - the final green extraction (665/0)
- `.planning/phases/112-kotlin-2-3-line/evidence/testKt23-counts.txt` - per-category counts, flag-off vs flag-on comparison, vs-kt22 comparison
- `.planning/phases/112-kotlin-2-3-line/112-GATE-EVIDENCE.md` - the phase gate record (new)
- `.planning/phases/112-kotlin-2-3-line/112-VALIDATION.md` - finalized (status: complete)
- `.planning/phases/112-kotlin-2-3-line/deferred-items.md` - Phase 113 hand-off + candidate follow-up sections added
- `.planning/REQUIREMENTS.md` - KTMATRIX-04 ticked, traceability + coverage counts updated
- `.planning/ROADMAP.md` - Phase 112 checkbox, Plans-list entries, Progress row updated
- `.planning/STATE.md` - status/stopped_at/progress/last_activity/Current Position updated

## Decisions Made

See `key-decisions` in the frontmatter. In summary: kt23.txt's ledger stayed at exactly one entry because
every other construct category that kt22.txt had to exclude measured PASSED on 2.3.21 in this plan's own
real run -- the plan's own instruction ("never add an entry for a case that passed") was followed
literally rather than defaulting to kt22.txt's own 12-entry shape. kt22.txt itself was left untouched, with
the resulting kt22-vs-kt23 Arrow divergence recorded as a deliberate Scope Decision in three places
(`112-GATE-EVIDENCE.md`, `112-VALIDATION.md`, `deferred-items.md`), not silently left unexplained.

## Deviations from Plan

None - plan executed exactly as written. The single flag-on run came back with far fewer failures than
kt22.txt's own 12-entry shape might have suggested by analogy (1, not 12), but this is the plan's own
predicted outcome stated in its objective ("expect close to 0 after threading, since all 32 prior failures
were CONTEXT-PARAMETERS family"), not a deviation.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 112 is fully closed: `testKt23` is green (`665/0`) on real Kotlin 2.3.21 forced over kctfork
  0.12.1's bundled 2.3.0, `kt23.txt` is its own empirically populated ledger, and both ROADMAP success
  criteria (SC1, SC2) are recorded PASS in `112-GATE-EVIDENCE.md`.
- `KTMATRIX-04` is Validated; v0.18's traceability now shows 6/9 requirements Validated
  (KTMATRIX-01/02/03/04/05/08), with KTMATRIX-06/07/09 remaining, all three owned by Phase 113.
- `deferred-items.md`'s "Handed to the CI/docs wrap-up phase (Phase 113)" section names every item Phase
  113 needs: `testAllKotlinLines` wiring in all six lines, the CI grep-assertion gates enumerating
  2.1.21/2.2.21/2.3.21/2.4.21, `docs/COMPATIBILITY.md` rows for all four, `printResolvedVersions`'s
  `kettleKotlinMatrix` label, and three stale `docs/version-configuration.md` compat-seam-paragraph
  corrections (current line, 2.3.x line, 1.9.x-2.2.x lines) created by this phase's own two directory
  splits.
- A candidate follow-up (not Phase 113's scope, not assigned to any phase yet): re-measure
  `-Xallow-holdsin-contract` against a real 2.2.21 `kotlinc` specifically, to see whether line 22's own 8
  `OTHER` Arrow entries can also be retrofitted down to zero.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt` remains
  uncommitted in the working tree (the user's own unrelated edit, present since before this plan started)
  and was never staged, stashed, or touched by any commit in this plan. During this plan's own execution,
  more unrelated uncommitted edits appeared in the same `kettle-tasty-emitter` module (`JvmDescriptors.kt`,
  `CaseClassRuntimeBacking.kt`, both `String`->`Name` type-driven migration edits, part of this project's
  own standing type-driven-migration-queue effort, apparently a concurrent session editing the same tree) --
  all likewise never staged, stashed, or touched by any commit in this plan.

## Self-Check: PASSED

- `git log --oneline` confirms all three cited commits (`9f7ad62f`, `f5ce6bb9`, `12b6c0de`) exist on `master`.
- `.planning/phases/112-kotlin-2-3-line/evidence/testKt23-flag-on-first-run.txt`, `testKt23-final.txt`,
  `testKt23-counts.txt`, and `112-GATE-EVIDENCE.md` all exist on disk.
- `head -1 evidence/testKt23-flag-on-first-run.txt` reads `TOTAL tests=666 failures=1 errors=0 skipped=0`,
  matching this SUMMARY's own 666/1 citation.
- `head -1 evidence/testKt23-final.txt` reads `TOTAL tests=665 failures=0 errors=0 skipped=0`, matching
  this SUMMARY's own 665/0 citation and `112-GATE-EVIDENCE.md`'s own SC1 quote.
- `grep -c 'ContextParameter' kettle-compiler-plugin/kotlin-line-exclusions/kt22.txt kettle-compiler-plugin/kotlin-line-exclusions/kt23.txt` returns `1` for each file.
- `grep -F -- '- [x] **KTMATRIX-04**'` and `grep -F '| KTMATRIX-04 | Phase 112 | Validated |'` both match in
  `.planning/REQUIREMENTS.md`.
- `grep -m1 'PHASE112-GATE:'` matches in `112-GATE-EVIDENCE.md`; `grep -E '^status:'` in
  `112-VALIDATION.md` reads `status: complete`.
- `git status --short` shows several unrelated, untouched uncommitted edits in `kettle-tasty-emitter`
  (`RuntimeBackingSpecBuilders.kt`, pre-existing since before this plan; `JvmDescriptors.kt` and
  `CaseClassRuntimeBacking.kt`, which appeared mid-plan from this project's own standing type-driven-
  migration effort); none of them appear in any commit made by this plan, and this SUMMARY.md was staged
  and committed by its own explicit path only.

---
*Phase: 112-kotlin-2-3-line*
*Completed: 2026-11-04*
