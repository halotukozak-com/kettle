---
phase: 119-front-end-extractor-pickler-decomposition
plan: 06
subsystem: testing
tags: [kotlin, tasty-pickler, kotlin-ir, kotlin-metadata, phase-close, zero-behavior-change]

# Dependency graph
requires:
  - phase: 119-front-end-extractor-pickler-decomposition
    provides: "119-01..05's pickler unification, IR extractClass decomposition, and metadata extractClass decomposition, each with its own targeted gate"
provides:
  - "Fresh two-detached-worktree before/after proof across all 6 dependent modules (kettle-tasty-emitter, kettle-compiler-plugin, kettle-metadata-frontend, kettle-consumer, kettle-testkit, kettle-mapper), byte-identical per-testcase outcomes apart from the 3 expected new PASS pins"
  - "SC1-SC3 content proof on committed PHASE_HEAD; SC5 ASM-directory scope guard; production/test file-set scope guard"
  - "A fresh measurement resolving Open Question 3: DataObjectFixtureTest's real status today (PASS on both sides; the standing-baseline entry naming it is stale)"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Phase-close two-detached-worktree before/after gate, run as two sequential-per-module background jobs (one per tree), extracting per-testcase status via cases.py and diffing sorted case lists"

key-files:
  created: []
  modified:
    - .planning/phases/119-front-end-extractor-pickler-decomposition/119-06-SUMMARY.md
    - .planning/phases/119-front-end-extractor-pickler-decomposition/119-VALIDATION.md
    - .planning/REQUIREMENTS.md

key-decisions:
  - "DataObjectFixtureTest (Open Question 3) measured PASS on both PHASE_BASE and PHASE_HEAD for both of its testcases. The kettle-gradle-build-hygiene skill's 2026-10-17 standing-baseline entry names a test that does not even exist under this class by that wording -- it is stale, and is handed off to the orchestrator to raise with the user, not edited here."
  - "ROADMAP SC3's 'mirroring the same shape' is premise-corrected: the metadata side's extractClass decomposes into 2 named helpers, not 3, because its JVM-internal-name step (classFile.internalName) is a direct field read, not a computation to extract. This was already recorded in 119-05-SUMMARY.md; this plan carries it forward verbatim as the orchestrator hand-off text for ROADMAP.md."

patterns-established: []

requirements-completed: [REFACTOR-04, REFACTOR-05, REFACTOR-06]

# Metrics
duration: ~35min
completed: 2026-11-05
---

# Phase 119 Plan 06: Phase Close -- Before/After Gate, Scope Guards, SC1-SC3 Proof, Requirement Ticks Summary

**Fresh two-detached-worktree before/after gate across all 6 dependent modules confirms byte-identical per-testcase outcomes apart from exactly the 3 expected new PASS pins; all scope guards and SC1-SC3 content greps pass on committed PHASE_HEAD; DataObjectFixtureTest (Open Question 3) measured PASS on both sides, exposing a stale standing-baseline entry; REFACTOR-04/05/06 ticked Complete.**

## Performance

- **Duration:** ~35 min (dominated by the ~15-minute parallel two-tree Gradle gate)
- **Completed:** 2026-11-05
- **Tasks:** 2
- **Files modified:** 3 (this SUMMARY, 119-VALIDATION.md, REQUIREMENTS.md)

## PHASE_BASE / PHASE_HEAD

- `PHASE_BASE = 347256b516924753179225c57cc5d77e48473dcb` (`docs(119): create phase plan`, confirmed zero `*/src/*` diff against its own parent)
- `PHASE_HEAD = e1e84e5653838af66df30da6aacb87097c4fac1e` (current HEAD at plan start, after all of 119-01..119-05 committed)

## Accomplishments

### Task 1: Fresh before/after full-suite run of all 6 modules, plus the DataObjectFixtureTest measurement

- Confirmed `grep -rln "DerivedJarCache\|defaultCacheRoot" kettle-testkit/src kettle-consumer/src kettle-compiler-plugin/src` prints nothing, so the two trees ran as two parallel background jobs with no consumer-cache clearing needed.
- Created two detached worktrees (`wt-base` at PHASE_BASE, `wt-head` at PHASE_HEAD) and ran `:MODULE:test --rerun --continue --console=plain` for all 6 modules, sequentially per tree, each tree as one background job.
- Both trees' 12 logs all contain a `^BUILD` line, and every module's base/head verdict agrees:

| Module | Base BUILD | Head BUILD | Base tests/F/E/S | Head tests/F/E/S | Case-list diff |
|---|---|---|---|---|---|
| kettle-tasty-emitter | SUCCESSFUL (1m 51s) | SUCCESSFUL (2m 29s) | 729/0/0/0 | 731/0/0/0 | +2 PASS (119-01 pins) |
| kettle-compiler-plugin | SUCCESSFUL (13m 4s) | SUCCESSFUL (13m 20s) | 666/0/0/0 | 666/0/0/0 | none |
| kettle-metadata-frontend | SUCCESSFUL (14s) | SUCCESSFUL (16s) | 151/0/0/0 | 152/0/0/0 | +1 PASS (119-04 pin) |
| kettle-consumer | SUCCESSFUL (21s) | SUCCESSFUL (22s) | 44/0/0/0 | 44/0/0/0 | none |
| kettle-testkit | FAILED (6m 10s) | FAILED (5m 55s) | 371/1/0/1 | 371/1/0/1 | none |
| kettle-mapper | SUCCESSFUL (7s) | SUCCESSFUL (6s) | 440/0/0/0 | 440/0/0/0 | none |

  All 6 cross-check totals exactly match Phase 118's own re-measured baseline cited in this plan's objective (kettle-mapper 440, kettle-compiler-plugin 666, kettle-tasty-emitter 729, kettle-consumer 44, kettle-testkit 371/1/0/1, kettle-metadata-frontend 151).

- The exact case-list diffs (sorted `cases.py` output, `diff base head`):
  ```
  == kettle-tasty-emitter
  437a438
  > dev.kettle.emitter.Scala3TreePicklerTest#a standalone nested object pickles VALDEF and TYPEDEF into the enclosing module-class TEMPLATE() PASS
  463a465
  > dev.kettle.emitter.Scala3TreePicklerTest#paired nested members precede standalone nested objects in the module-class TEMPLATE() PASS
  == kettle-compiler-plugin
  (empty)
  == kettle-metadata-frontend
  58a59
  > dev.kettle.metadata.MetadataClassExtractionTest#secondary constructors extract their params and the class source location() PASS
  == kettle-consumer
  (empty)
  == kettle-testkit
  (empty)
  == kettle-mapper
  (empty)
  ```
  Exactly the 3 expected `>` lines from the plan's objective, each ending `PASS`, and nothing else on any of the 6 modules. No `<` line anywhere, no `>` line ending `FAIL`/`SKIP`.

- **Pre-existing failure/skip, identical on both sides:** `kettle-testkit`'s
  `MultiFileFacadeFixtureTest > the two parts extract into exactly ONE merged KFileDecl() FAILED` is the
  sole failure in both the base and head logs (`grep -n FAILED` on each log shows only this one testcase
  plus the task-level `> Task :kettle-testkit:test FAILED` and `BUILD FAILED` lines), matching the 1
  failure counted in both trees' totals and already disclosed by Phases 114-118's own gates. The paired
  `ContextReuseCanaryTest` SKIP (counted in the `skipped=1` total on both sides) is the same already-disclosed pre-existing pair.

- **DataObjectFixtureTest (Open Question 3) measurement.** Both lines from
  `grep -F 'DataObjectFixtureTest#' base-kettle-testkit.cases head-kettle-testkit.cases`:
  ```
  base: dev.kettle.testkit.consumer.DataObjectFixtureTest#a data object nested in a sealed class body participates in an exhaustive match(Path) PASS
  base: dev.kettle.testkit.consumer.DataObjectFixtureTest#the dataObjectFixture jar really carries data object bytecode(Path) PASS
  head: dev.kettle.testkit.consumer.DataObjectFixtureTest#a data object nested in a sealed class body participates in an exhaustive match(Path) PASS
  head: dev.kettle.testkit.consumer.DataObjectFixtureTest#the dataObjectFixture jar really carries data object bytecode(Path) PASS
  ```
  **Classification: PASS on both sides.** Per the objective's 3 possible outcomes, this is the
  "standing baseline is stale" outcome. A further check deepens the staleness: the
  `kettle-gradle-build-hygiene` skill's 2026-10-17 standing-baseline entry names a test
  `DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive match`,
  but no testcase with that exact wording exists under `DataObjectFixtureTest` at all today — only the 2
  testcases shown above exist in that class. The nearest-named test is actually
  `ConsumerFixtureFactoryTest#data-object-sealed-sibling-exhaustive-match -- a data object case of a
  sealed interface participates in an exhaustive match -- Shape2: Dot vs. Line`, a different class
  entirely, which also PASSES identically on both sides (`grep -F 'sealed interface'` on both case
  lists). This is handed off to the orchestrator below; the skill file is not edited by this plan.

- **Freshness check:** `find "$SCRATCH/wt-head" -path '*build/test-results/test/*.xml' ! -newermt
  "$(git log -1 --format=%cI $PHASE_HEAD)" | wc -l` printed `0` -- every head-tree result XML postdates the
  PHASE_HEAD commit, confirming `--rerun` actually re-executed every test.
- Both worktrees removed with `git worktree remove --force`; `git worktree list` afterward shows only the
  main tree.

### Task 2: Scope guards, SC1-SC3 content proof, VALIDATION finalization, requirement ticks

- **SC5 ASM guard:** `git diff --name-only PHASE_BASE..PHASE_HEAD -- kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm` printed nothing. The ASM migration landed in `f06e4903` before this phase (per REQUIREMENTS.md's `ASM-MIGRATION-FOLLOWUP`); this guard enforces a scope boundary, it no longer protects uncommitted peer work.
- **Production-scope guard:** `git diff --name-status PHASE_BASE..PHASE_HEAD -- '*/src/main/*'` printed exactly:
  ```
  M	kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
  M	kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
  M	kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
  ```
- **Test-scope guard:** `git diff --name-status PHASE_BASE..PHASE_HEAD -- '*/src/test/*'` printed exactly:
  ```
  M	kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt
  M	kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
  ```
- **Whole-phase file set:** `git diff --name-only PHASE_BASE..PHASE_HEAD` listed exactly the 5 files above
  plus the 5 plan-SUMMARY docs under `.planning/phases/119-front-end-extractor-pickler-decomposition/`
  (119-01 through 119-05). No STATE.md/ROADMAP.md commits appear in this range (the orchestrator has not
  yet hand-edited them for this phase), and no other extras exist.
- **SC1-SC3 content greps on PHASE_HEAD content** (all exactly as the plan required):
  - P = `Scala3TreePickler.kt`: `nestedObjectMembers` declaration count `1`; `nestedObjectMembers(` total
    occurrences `2`; `plain(moduleValue(` occurrences `2`; `addAll(standaloneNested)` occurrences `0`.
  - I = `IrModuleExtractor.kt`: the 3 named helper declarations count `3`; total decl+call occurrences
    (same 3 names) `6`.
  - M = `MetadataClassExtractor.kt`: the 2 named helper declarations count `2`; total decl+call
    occurrences (same 2 names) `4`; `context(location: KSourceLocation, scope: TypeParameterScope)`
    header count `3` (the 2 new helpers plus the pre-existing `toKSealedSubclass` one); `val
    classInternalName = classFile.internalName` count `1`.
  - **Enclosing-function line counts (measured `fun` line to matching closing brace, via `git show` on
    both refs):**
    - `moduleClass` (P): **82 lines at base** (lines 798-879) -> **48 lines at head** (lines 798-845).
    - IR `extractClass` (I): **189 lines at base** (lines 184-372) -> **136 lines at head** (lines 184-319).
    - metadata `extractClass` (M): **329 lines at base** (lines 100-428) -> **315 lines at head** (lines 101-415).
    All three base counts match the ROADMAP's/REQUIREMENTS.md's own cited starting sizes exactly (82,
    189, 329).
- **119-VALIDATION.md finalized:** `status: complete`, `wave_0_complete: true`; all six `| 119-0N-* |` rows'
  Status cell set to `✅ green`; confirmed the 119-05 row already named the 2 metadata helpers, their
  context header, and the direct `classFile.internalName` read (no correction needed -- the row text
  matched what 119-05 actually shipped); appended a `## Scope Decision Outcome` section recording all 9
  items the plan required (Open Question 1 choice, owner-source deviation and its reason, the
  pickling-order hazard, Open Question 2 choice, `isOuterGeneric` placement, the metadata context-header
  correction, no `jvmInternalNameOf` wrapper, the hand-built `KmClass` fixture route, and the measured
  DataObjectFixtureTest status). Left the Sign-Off block as approved. The Wave 0 Requirements section's 2
  items are written as a numbered prose list, not checkboxes, so no tick was made there (nothing to tick).
- **REQUIREMENTS.md:** set REFACTOR-04, REFACTOR-05, REFACTOR-06 to `- [x]` and their traceability rows to
  `| REFACTOR-0N | Phase 119 | Complete |`. `git diff -- .planning/REQUIREMENTS.md` touches exactly those
  6 lines (3 checkbox flips + 3 traceability-row flips); no footer count line needed updating (the
  "Coverage" totals were already counting these 3 as mapped, just Pending -> Complete); no unrelated
  requirement (`HELPER-0*`/`COMMENT-0*`) was flipped (`grep -c` confirms `0`).

## Task Commits

Each task was committed atomically:

1. **Task 1: Fresh before/after full-suite run of all 6 modules in isolated worktrees, plus the DataObjectFixtureTest measurement** - no commit (evidence-only task; no repo files changed, all output under the session scratchpad, summarized above)
2. **Task 2: Scope guards, SC1-SC3 content proof, VALIDATION finalization, requirement ticks, SUMMARY with orchestrator hand-off** - `(this SUMMARY's own commit, made immediately after this file is written)`

**Plan metadata:** this SUMMARY's own commit also carries the 119-VALIDATION.md and REQUIREMENTS.md edits, per this plan's own `<action>` instruction to commit all three files together.

## Files Created/Modified

- `.planning/phases/119-front-end-extractor-pickler-decomposition/119-06-SUMMARY.md` -- this file
- `.planning/phases/119-front-end-extractor-pickler-decomposition/119-VALIDATION.md` -- `status: complete`, `wave_0_complete: true`, all 6 rows `✅ green`, new `## Scope Decision Outcome` section
- `.planning/REQUIREMENTS.md` -- REFACTOR-04/05/06 ticked `[x]` Complete, 3 traceability rows updated

## Decisions Made

- DataObjectFixtureTest's real status today is PASS on both sides (Open Question 3, outcome 2). The
  standing-baseline entry in `kettle-gradle-build-hygiene` is stale and is handed to the orchestrator to
  raise with the user, per the plan's own instruction not to edit the skill file from this plan.
- No correction was needed to the 119-05 VALIDATION row; it already named the real shape 119-05 shipped.

## Deviations from Plan

None - plan executed exactly as written. Both trees' gates were clean on the first run; no regression
was found, so no reproduce-and-fix cycle (plan step `Task 1, action 4`) was needed.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Verification Evidence

- All 12 logs (`base`/`head` x 6 modules) contain a `^BUILD` line; every module's base/head verdict agrees
  (5 pairs `SUCCESSFUL`/`SUCCESSFUL`, 1 pair `FAILED`/`FAILED` for kettle-testkit, matching its one
  already-disclosed pre-existing failure).
- Per-module case-list diff is exactly the 3 expected `>` PASS lines (2 kettle-tasty-emitter, 1
  kettle-metadata-frontend); the other 4 modules show an empty diff.
- Per-module XML totals recorded for both trees (see table above); head == base + 2 (tasty-emitter), + 1
  (metadata-frontend), + 0 for the other 4; failures/errors/skipped identical on both sides for all 6.
- Every `DataObjectFixtureTest#` line from both case lists recorded verbatim above; base and head statuses
  equal; classification stated (stale standing-baseline entry).
- Freshness check printed `0`.
- SC5 ASM guard: `git diff --name-only` for the classfile/asm directories printed nothing.
- Production-scope guard printed exactly the 3 target files; test-scope guard printed exactly the 2 pin
  files; whole-phase file set is exactly those 5 plus the 5 `.planning/phases/119-.../119-0[1-5]-SUMMARY.md` docs.
- SC1-SC3 greps all matched the plan's stated counts exactly: `1`, `2`, `2`, `0` (P); `3`, `6` (I); `2`,
  `4`, `3`, `1` (M).
- `grep -cE '^status: complete' 119-VALIDATION.md` -> `1`; `grep -cE '^\| 119-0[1-6]-\* .*✅ green'
  119-VALIDATION.md` -> `6`; `grep -cF '## Scope Decision Outcome' 119-VALIDATION.md` -> `1`.
- `git diff -- .planning/REQUIREMENTS.md` touches exactly 6 lines; `grep -cE '^- \[x\] \*\*REFACTOR-0[456]\*\*'
  REQUIREMENTS.md` -> `3`; `grep -cE '^\| REFACTOR-0[456] \| Phase 119 \| Complete \|' REQUIREMENTS.md` ->
  `3`; `grep -cE '^- \[x\] \*\*(HELPER|COMMENT)-0[0-9]\*\*' REQUIREMENTS.md` -> `0` (no unrelated
  requirement flipped).
- `git worktree list` after cleanup shows only the main tree, `e1e84e56 [master]` -- no `wt-base`/`wt-head`
  entry remains.
- This plan's own commit touches only `.planning/phases/119-front-end-extractor-pickler-decomposition/119-06-SUMMARY.md`,
  `.planning/phases/119-front-end-extractor-pickler-decomposition/119-VALIDATION.md`, and
  `.planning/REQUIREMENTS.md` -- `.planning/STATE.md` and `.planning/ROADMAP.md` are untouched by this
  plan's commit, confirmed by `git show --stat HEAD -- .planning/STATE.md .planning/ROADMAP.md` printing
  nothing (checked immediately before the commit, on the staged diff).

## Orchestrator Hand-off

STATE.md and ROADMAP.md were deliberately left untouched by this plan, per its own protocol (matching
117-04's and 118-03's precedent). The orchestrator hand-edits both files, with the independent verifier's
confirmation, using the exact text below.

**1. ROADMAP.md Phase 119 SC3 premise correction.** Append this sentence directly under success criterion
3 (the line reading "`extractClass` in `MetadataClassExtractor.kt` is decomposed mirroring the same
shape."):

```
(Premise correction 2026-11-05: the metadata front end reads its JVM internal name directly off classFile.internalName -- no computation exists to extract, so it mirrors the IR side's two constructor helpers by name, and keeps that read inline rather than adding a one-line wrapper. Both metadata helpers carry context(location: KSourceLocation, scope: TypeParameterScope), which the IR twins do not need.)
```

**2. ROADMAP.md Phase 119 Plans list and Progress table.** Set every `- [ ] 119-0N-PLAN.md` line under
Phase 119's "Plans:" block to `- [x]` (all 6), and update the Progress table row to:

```
| 119. Front-End Extractor & Pickler Decomposition | 6/6 | Complete | 2026-11-05 |
```

**3. DataObjectFixtureTest standing-baseline staleness.** The `kettle-gradle-build-hygiene` skill's
2026-10-17 standing-baseline entry names a `DataObjectFixtureTest` testcase
(`a data object case of a sealed interface participates in an exhaustive match`) that does not exist
under that class today, and both of `DataObjectFixtureTest`'s real testcases PASS identically on both
`PHASE_BASE` and `PHASE_HEAD`. Raise this staleness with the user; do not edit the skill file as part of
this phase's close.

**4. STATE.md.** Record Phase 119 (REFACTOR-04, REFACTOR-05, REFACTOR-06) as FULLY CLOSED, citing
PHASE_BASE `347256b5` vs PHASE_HEAD `e1e84e56`, the 6-module byte-identical gate (apart from the 3 new
pins), the measured enclosing-function sizes (82->48, 189->136, 329->315), the premise correction to SC3,
and the stale DataObjectFixtureTest standing-baseline finding -- following the same narrative style as the
117-04/118-03 entries already in STATE.md.

## Next Phase Readiness

- Phase 119 is fully closed: all 5 execution plans plus this closing plan are committed, REFACTOR-04/05/06
  are ticked Complete, and the before/after gate is clean across all 6 dependent modules.
- Per ROADMAP.md, Phase 120 (Semantic Helpers, HELPER-01/02/03) depends on Phase 115 (REFACTOR-01) and
  Phase 119 (REFACTOR-04) -- both now closed, so Phase 120 is ready to plan.
- STATE.md and ROADMAP.md are deliberately left untouched by this plan; the orchestrator applies the exact
  hand-off text above before proceeding.

---
*Phase: 119-front-end-extractor-pickler-decomposition*
*Completed: 2026-11-05*

## Self-Check: PASSED
- FOUND: .planning/phases/119-front-end-extractor-pickler-decomposition/119-06-SUMMARY.md
- FOUND: .planning/phases/119-front-end-extractor-pickler-decomposition/119-VALIDATION.md
- FOUND commit: ddb34178
