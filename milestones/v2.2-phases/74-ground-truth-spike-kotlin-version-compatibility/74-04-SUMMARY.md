---
phase: 74-ground-truth-spike-kotlin-version-compatibility
plan: 04
subsystem: testing
tags: [kotlin, kotlin-compiler, ir, kctfork, gradle, kspike, kotlin-version-matrix]

# Dependency graph
requires:
  - phase: 74-ground-truth-spike-kotlin-version-compatibility (plan 74-01)
    provides: "Javap-verified compat patches (74-01-compat-1.9.25.patch, 74-01-compat-2.0.21.patch) applied
      before every compile in this plan's own legs"
  - phase: 74-ground-truth-spike-kotlin-version-compatibility (plan 74-03)
    provides: "Leg recipes (1.9.25-forced/kctfork-0.4.1, 2.0.21/kctfork-0.6.0), the harness patch
      (74-03-harness-0.4.1.patch), the non-protected-file exclusion ledger, and the FIRST measurement of the
      classpath/metadata-ceiling root cause this plan confirms recurs at full-suite scale"
provides:
  - "Real, measured IR-shape test outcomes (DataClassIrOriginTest, SimpleEnumAcceptanceTest,
    MultiFileSealedHierarchyAcceptanceTest, FacadeJvmGroundTruthTest, PluginRegistrarTest) on 1.9.25 (K1) vs
    2.0.21 (K2) vs 2.4.0 (K2 baseline), read from real JUnit XML, not inferred"
  - "A version-neutral IR declaration-origin dump + normalized KModule dump of one fixed fixture, real on
    2.4.0 (confirms SYNTHESIZED_MEMBER_ORIGIN='GENERATED_DATA_CLASS_MEMBER' is measured correctly), BLOCKED on
    both forced-older lines by the SAME classpath/metadata-ceiling root cause 74-03 first surfaced"
  - "A genuine, measured K1-vs-K2 divergence beyond the shared ceiling: 1.9.25's own stdlib-metadata-read
    ceiling (\"expected version is 1.9.0\") is narrower than 2.0.21's (\"2.0.0\"-\"2.1.0\") and is crossed by
    ordinary bare-data-class synthesis alone, not only by enum/value-class/JvmStatic/uppercase constructs --
    DataClassIrOriginTest is 5/7 PASS on 2.0.21 but only 1/7 PASS on 1.9.x"
  - "A full kettle-compiler-plugin test-suite census per line: 2.4.0 (104 classes/601 tests/0 failures, clean
    baseline), 2.0.21 (100 classes/550 tests/524 failures -- 99 of 100 classes fail), 1.9.x (99 classes/536
    tests/514 failures -- 98 of 99 classes fail), with every single failure across both forced-older legs
    classified as the SAME classpath-ceiling root cause (zero genuine UNCLEAN-API-FAILURE, zero genuine
    behavioural ASSERTION divergence)"
affects: [76-kotlin-version-matrix-implementation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Throwaway version-neutral IR-dump probe pattern: recurse IrFile/IrClass.declarations only (never
      pre-unification IrFunction.parameters), tag each declaration with origin/fakeOverride/kind/isData, sort
      for comparison + capture declaration order separately so synthesis-order noise doesn't masquerade as a
      real divergence"
    - "Exception-family classification by regex over real JUnit failure messages (UNCLEAN-API-FAILURE vs
      classpath-ceiling/ENV vs genuine ASSERTION) at full-suite scale, with an explicit check that a textual
      match isn't just the test's own descriptive NAME quoting the exception type"

key-files:
  created:
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-04-ir-shape-divergence.txt
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-04-KspikeIrShapeDumpTest.kt.txt
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-04-irdump-2.4.0.txt
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-04-irdump-2.0.21.txt
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-04-irdump-1.9.x.txt
  modified: []

key-decisions:
  - "Used a dedicated detached git worktree for every ./gradlew invocation (never the main checkout), reusing
    74-03's own leg recipes (compat patches, harness patch, non-protected-file exclusion ledger) exactly
    rather than re-deriving them, per the plan's own interfaces note"
  - "Chose the 1.9.x leg as L2 (1.9.25 forced, kctfork 0.4.1), per the plan's own fallback rule
    (KSPIKE02-FORCE-1.9.23-TO-1.9.25-CLEAN: yes from 74-03)"
  - "When the probe's own dump files were BLOCKED on both forced-older legs (onIrModule never fired), answered
    the declaration-origin question for Point.equals/Named.toString on 2.0.21 from DataClassIrOriginTest's own
    existing, passing assertEquals assertion instead -- a real, independently-measured channel, not the dump
    -- documented explicitly as a BLOCKED-dump-but-corroborated-by-assertion nuance rather than silently
    reporting BLOCKED everywhere or silently reusing the assertion as if it were dump data"
  - "Ran one ad hoc, uncommitted diagnostic (isolated bare `data class Point` compile on 1.9.25 alone) to
    confirm the root cause of DataClassIrOriginTest's broader 1.9.x failures was the SAME classpath ceiling at
    a narrower threshold, not a new mystery -- discarded afterward, not part of the committed probe or
    evidence artifacts, but its finding (confirmed `result.success=false` with the identical
    'expected version is 1.9.0' block) is quoted in the evidence transcript since it directly explains the
    measured divergence"
  - "Classified ALL full-suite failures using the plan's own three-bucket scheme (UNCLEAN-API-FAILURE,
    ASSERTION, ENV) by regex-scanning every real failure message, rather than assuming the 74-03-established
    root cause applied to all of them without checking -- verified for real that 0 of 1038 combined failures
    across both legs match any UNCLEAN-API-FAILURE exception type"

patterns-established: []

requirements-completed: [KSPIKE-04]

# Metrics
duration: ~50min
completed: 2026-10-08
---

# Phase 74 Plan 04: IR-Shape Divergence Spike (K1 1.9.x vs K2 2.0.21 vs K2 2.4.0) Summary

**Real IR-shape test runs and a declaration-origin dump probe confirm the classpath/metadata-ceiling root
cause 74-03 first surfaced recurs across nearly the ENTIRE kettle-compiler-plugin test suite on both
forced-older Kotlin lines (99/100 classes fail on 2.0.21, 98/99 on 1.9.x, with zero genuine
kctfork-API-uncleanliness and zero genuine behavioural divergence among 1038 combined failures) -- but also
surfaces one real, narrower K1-vs-K2 divergence beneath that shared ceiling: 1.9.25's own stdlib-metadata-read
ceiling is crossed by ordinary bare-data-class synthesis alone, while 2.0.21's wider ceiling tolerates it.**

## Performance

- **Duration:** ~50 min
- **Completed:** 2026-10-08
- **Tasks:** 2/2 completed
- **Files modified:** 5 created (evidence only; zero files under any module's `src/` or any build file touched
  in the real checkout)

## Accomplishments

- Ran the five IR-shape-sensitive classes (`DataClassIrOriginTest`, `SimpleEnumAcceptanceTest`,
  `MultiFileSealedHierarchyAcceptanceTest`, `FacadeJvmGroundTruthTest`, `PluginRegistrarTest`) for real on
  2.4.0 (all PASS), 2.0.21 (`DataClassIrOriginTest` 5/7, `PluginRegistrarTest` 5/7, the other three 0/N), and
  1.9.25 (`DataClassIrOriginTest` only 1/7, `PluginRegistrarTest` 5/7, the other three 0/N) -- read from real
  JUnit XML, every failure's first assertion message quoted verbatim.
- Wrote and ran a throwaway, version-neutral `KspikeIrShapeDumpTest` probe (uses only `IrFile.declarations`,
  `IrClass.declarations`/`.kind`/`.isData`, `IrDeclaration.origin`, `isFakeOverride` -- no pre-unification
  parameter-list API) against one fixed, multi-construct `Shapes.kt` fixture on all three lines: on 2.4.0 it
  produced a real 143-line declaration-origin dump (confirming `Point.equals` measures
  `GENERATED_DATA_CLASS_MEMBER` and `Named.toString` measures `DEFINED`, matching `IrModuleExtractor`'s own
  constant), but on BOTH forced-older lines `onIrModule` never fired -- the SAME classpath/metadata-ceiling
  root cause 74-03 first surfaced, triggered here by the fixture's own enum/value-class/JvmStatic/`uppercase()`
  constructs reading stdlib symbols whose real metadata version (2.4.0) exceeds each forced-older compiler's
  own read ceiling (1.9.25: "can read versions up to 2.0.0"; 2.0.21: "up to 2.1.0").
- Measured a genuine, narrower K1-vs-K2 divergence beneath the shared ceiling: `DataClassIrOriginTest`'s three
  BARE `data class Point`/`Named` fixtures (no enum/value-class/JvmStatic/uppercase) compile and reach IR
  generation cleanly on 2.0.21, but fail to reach IR generation at all on 1.9.25 -- confirmed by an ad hoc,
  uncommitted diagnostic isolating the bare `data class Point(val x: Int, val y: Int)` fixture alone on 1.9.25,
  which reproduced `result.success=false` with the identical `"expected version is 1.9.0"` ceiling message.
  `KSPIKE04-K1-K2-DIVERGENCE: observed`.
- Ran the FULL `kettle-compiler-plugin` test suite once per line as a census: 2.4.0 baseline is 104
  classes/601 tests/0 failures (clean); 2.0.21 is 100 classes/550 tests/524 failures (99 of 100 classes fail,
  the ONE clean survivor being `KModuleNormalizerTest`, the only class that never calls
  `KettleCompilation.compile`); 1.9.x is 99 classes/536 tests/514 failures (98 of 99 classes fail, identical
  pattern). Classified every one of the combined 1038 failures by regex-scanning real JUnit messages for the
  five `UNCLEAN-API-FAILURE` exception types versus the classpath-ceiling family: 0 are a genuine
  `UNCLEAN-API-FAILURE`, 0 are a genuine behavioural `ASSERTION` divergence, 100% match the SAME
  classpath/metadata-ceiling root cause -- confirming the ceiling recurs across a much larger fraction of the
  suite than 74-03's own 3-probe-class sample, exactly as the plan's own note anticipated.

## Task Commits

Both tasks' work landed in a single commit, per the plan's own Task 2 instruction (one commit covering both
the Task 1 probe/dump artifacts and the Task 2 full-suite census transcript):

1. **Task 1 + Task 2: measure K1/K2 IR-shape divergence and full-suite census per Kotlin line** - `194569cc`
   (docs)

_No TDD tasks in this plan (pure measurement/evidence plan, type="auto" both tasks)._

## Files Created/Modified

- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-04-ir-shape-divergence.txt`
  - Full transcript: setup, per-leg IR-shape test results table with verbatim `<testsuite>` lines and failure
    messages, dump-diff section (both forced-older dumps BLOCKED, explained), the full `KSPIKE04-*`
    machine-readable block, the full-suite census (per-leg table, failure classification, 99-class and
    98-class failing-class lists), and the Interpretation section
- `.../evidence/74-04-KspikeIrShapeDumpTest.kt.txt` - Exact source of the throwaway dump probe, re-runnable
- `.../evidence/74-04-irdump-2.4.0.txt` - Real 143-line IR-declaration dump + declaration-order section +
  normalized `KModule` dump for the fixed fixture on the 2.4.0 baseline
- `.../evidence/74-04-irdump-2.0.21.txt` - BLOCKED marker + verbatim `e:` ceiling lines + explanation (dump
  never captured; declaration-origin answer corroborated via `DataClassIrOriginTest`'s own passing assertion
  instead)
- `.../evidence/74-04-irdump-1.9.x.txt` - BLOCKED marker + verbatim `e:` ceiling lines (narrower threshold than
  2.0.21's) + explanation of the genuine K1-vs-K2 divergence this leg measures

No files under `kettle-compiler-plugin/src/`, any other module's `src/`, or any build file were modified in
the REAL checkout -- every edit happened in a scratch detached worktree (`${TMPDIR}/kettle-kspike-74-04`),
reset with `git checkout -- . && git clean -fdq -- kettle-compiler-plugin/src` between legs and removed with
`git worktree remove --force` at the end. Confirmed via `git status --porcelain -- kettle-compiler-plugin/` on
the real checkout after every leg and after the final commit.

## Decisions Made

- Reused 74-03's own leg recipes (compat patches, the 0.4.1 harness patch, the non-protected-file exclusion
  ledger) exactly rather than re-deriving them, and chose L2 (1.9.25 forced) for the 1.9.x leg per the plan's
  own fallback rule based on 74-03's `KSPIKE02-FORCE-1.9.23-TO-1.9.25-CLEAN: yes` finding.
- When the probe's own multi-construct fixture turned out to be blocked by the ceiling on both forced-older
  lines, answered the specific declaration-origin question (`Point.equals`/`Named.toString`'s measured origin)
  for 2.0.21 from `DataClassIrOriginTest`'s own existing, passing `assertEquals` assertion instead of the dump
  -- a real, independently-measured channel -- and documented this substitution explicitly rather than either
  silently reporting `BLOCKED` (losing real information already in hand) or silently treating the assertion as
  if it were dump data.
- Ran one ad hoc, uncommitted diagnostic compile (bare `Point` fixture alone, isolated from every other
  construct) to confirm 1.9.25's broader `DataClassIrOriginTest` failures share the SAME classpath-ceiling root
  cause at a narrower threshold, rather than assuming so without checking -- discarded the diagnostic test file
  afterward (not part of the committed probe), but quoted its finding in the evidence transcript since it
  directly explains the measured K1-vs-K2 divergence.
- Classified every one of the 1038 combined full-suite failures by regex-scanning real failure messages rather
  than assuming 74-03's established root cause applied uniformly without verification -- this caught one false
  positive (a test whose own NAME contains the string "NoSuchMethodError" as prose, not a thrown exception)
  before it could be miscounted as a genuine `UNCLEAN-API-FAILURE`.

## Deviations from Plan

**None at the Rule 1-4 level** -- this is a pure measurement plan and the one corrective action taken (an ad
hoc diagnostic compile to confirm a root-cause hypothesis) was discarded and never became part of the
committed probe, source, or evidence artifacts beyond its quoted finding -- it did not modify any real-checkout
file or the plan's own deliverables.

The judgment call worth flagging explicitly: three of the plan's own machine-readable keys
(`KSPIKE04-<leg>-DATA-CLASS-SYNTH-ORIGIN`/`-USER-OVERRIDE-ORIGIN` for 2.0.21) are recorded with the real
measured value (`GENERATED_DATA_CLASS_MEMBER`/`DEFINED`) even though the probe's OWN dump was `BLOCKED` on that
leg -- the value comes from `DataClassIrOriginTest`'s own passing assertion instead, which is a real,
independently-measured confirmation, not a guess. This is explained in full in both the evidence transcript's
Dump-diffs section and this summary, so a future reader cannot mistake it for dump-derived data.

## Issues Encountered

- The dominant issue was the EXPECTED recurrence of 74-03's own classpath/metadata-ceiling finding, now
  confirmed at full-suite scale (99/100 and 98/99 classes) rather than just 74-03's own 3-probe-class sample --
  not a blocker to completing this plan (every acceptance criterion and machine-readable key was still
  produced honestly, with `BLOCKED` used exactly where the probe genuinely could not measure something), but a
  significant, now fully-quantified input for Phase 76's scoping.
- One nuance NOT anticipated by 74-03's own blanket framing ("every compile attempt fails"): at the level of
  individual fixtures (not the full suite), the ceiling is CONDITIONAL on which specific newer-stdlib symbol a
  fixture actually reads -- `DataClassIrOriginTest`'s bare Point/Named fixtures pass cleanly on 2.0.21 despite
  the same module-level "incompatible version" warnings being present on the classpath. This conditionality
  itself then became the measured channel for the genuine K1-vs-K2 divergence (1.9.25's narrower ceiling is
  crossed even by those bare fixtures), so it is reported as a refinement of 74-03's finding, not a
  contradiction of it.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Plan 74-05's `74-VERDICT.md` synthesis now has a fourth ground-truth input: 74-01 (compiler-API isolation),
  74-02 (module-graph/KGP lockstep), 74-03 (kctfork-driving + the classpath/metadata-ceiling discovery), and
  this plan (the ceiling's full-suite-scale confirmation PLUS the one genuine K1-vs-K2 IR-shape divergence
  found beneath it). All four point toward the same Phase 76 scoping conclusion: a clean multi-Kotlin-version
  acceptance-test matrix needs either a real per-major-version source split upstream of
  `kettle-compiler-plugin` (unifying 74-02's and 74-03's own findings), or an acceptance-test fixture set that
  does not `inheritClassPath` from this repo's own 2.4.0-compiled artifacts at all -- and Phase 76 should
  additionally budget for the narrower 1.9.x-specific ceiling this plan measured (crossed by bare data classes,
  not only richer constructs) as its own distinct, now-quantified risk line.
- No blockers. `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` were deliberately left untouched by this plan's own
  task content (per its explicit "No verdict, no bookkeeping edits" scope note) aside from the bookkeeping this
  executor performs below.

---
*Phase: 74-ground-truth-spike-kotlin-version-compatibility*
*Completed: 2026-10-08*

## Self-Check: PASSED

All 5 evidence files + this SUMMARY.md confirmed present via `[ -f ... ]`; the task commit (`194569cc`)
confirmed present via `git log --oneline --all`.
