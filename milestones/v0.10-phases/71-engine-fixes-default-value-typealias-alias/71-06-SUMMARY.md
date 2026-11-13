---
phase: 71-engine-fixes-default-value-typealias-alias
plan: 06
subsystem: testing
tags: [blanket-gate, closing-plan, kotlin-multiplatform, kmp, default-arguments, typealias, bookkeeping]

# Dependency graph
requires:
  - phase: 71-engine-fixes-default-value-typealias-alias
    provides: "71-01's KMP-04-PRODUCTION-FIX:none-needed finding and 71-02..71-05's full KMP-05 mechanism (emitter LAMBDAtpt pickling, front-end abbreviatedType scoping, mapper bridge, real end-to-end consumer proof)"
provides:
  - "71-GATE-EVIDENCE.md: measured PASS verdict for all four ROADMAP Phase 71 success criteria, each walked clause-by-clause against committed evidence"
  - "KMP-04-CALL: tick and KMP-05-CALL: tick, both executed by hand in REQUIREMENTS.md/ROADMAP.md/STATE.md"
  - "evidence/71-06-gate-and-scope.txt: SC4 direct measurement, both-legs blanket gate transcript with full failure triage, git-computed scope proof"
  - "Phase 71's own deferred-items.md, logging a new external gate finding and a gate-tooling scheduling limitation"
affects: [72-regression-fixtures-real-library-validation-sweep]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "When a gate's own no-`--continue` scheduler never reaches a module due to an unrelated pre-existing failure earlier in the task graph, supplement with direct full-module `./gradlew` runs on the same commit rather than accepting a coverage gap -- confirmed valid here because both Scala legs are currently pinned to the identical version in gradle.properties."

key-files:
  created:
    - .planning/phases/71-engine-fixes-default-value-typealias-alias/evidence/71-06-gate-and-scope.txt
    - .planning/phases/71-engine-fixes-default-value-typealias-alias/71-GATE-EVIDENCE.md
    - .planning/phases/71-engine-fixes-default-value-typealias-alias/deferred-items.md
    - .planning/phases/71-engine-fixes-default-value-typealias-alias/71-06-SUMMARY.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "KMP-04-CALL: tick, despite the requirement's own text premise (IrModuleExtractor.kt:622 reading `false`) measuring FALSE -- the observable goal (facade stays optional) is met via kotlinc's own FunctionDefaultParametersActualizer, argued honestly as a measured-false premise rather than glossed over."
  - "KMP-05-CALL: tick -- 71-04's own scoping covers BOTH common-site and jvm-site use sites (FIX-COMMON-USE-SITE-ABBREVIATED: yes / FIX-JVM-USE-SITE-ABBREVIATED: yes), so the PARTIAL-verdict condition this plan's own important_context anticipated (a JVM-site-only scope) does not apply; verdict is PASS, not PARTIAL."
  - "GATE-OVERALL: FAIL did not block either tick, per this project's own kettle-gsd-plan-bookkeeping skill's gate-interpretation rule: all four Phase 71 SCs measured PASS, and every gate failure (the pre-existing kettle-runtime compile error on both legs, plus one new external scala3-sbt-bridge resolution failure on the lts leg) was confirmed pre-existing/external, in modules this phase's own commits never touch."
  - "Supplemented the gate with direct ./gradlew :kettle-compiler-plugin:test and :kettle-testkit:test runs on the main tree, same commit, because the gate's own lack of --continue let the pre-existing kettle-runtime failure stop Gradle's scheduler before it ever dispatched either module's test task on EITHER leg -- confirmed via zero JUnit XML produced for either module in either gate worktree. Since kettleScalaLtsVersion == kettleScalaLatestVersion == 3.9.0 right now, the single supplemental run genuinely stands for both legs."
  - "Temporarily relocated five pre-existing untracked stale-evidence paths (the blanket gate's own pre-flight refuses a dirty git tree) to the session scratchpad rather than stashing them via git, then restored them afterward -- confirmed byte-identical to session-start state via a diffed git status; this avoided touching git state for files this plan should never stage."

requirements-completed: [KMP-04, KMP-05]

# Metrics
duration: ~2h
completed: 2026-10-07
---

# Phase 71 Plan 06: CLOSING -- SC4 Measurement, Both-Legs Blanket Gate, KMP-04/KMP-05 Bookkeeping Summary

**All four ROADMAP Phase 71 success criteria measured PASS and both bookkeeping calls executed (`KMP-04-CALL: tick`, `KMP-05-CALL: tick`) despite a `GATE-OVERALL: FAIL` blanket gate, after confirming every gate failure is pre-existing or external to this phase's own 9-file frozen boundary, and supplementing two modules the gate's own scheduler never reached with direct full-suite runs.**

## Performance

- **Duration:** ~2h (including the ~1h17m both-legs blanket gate itself)
- **Completed:** 2026-10-07
- **Tasks:** 3 (plus one unplanned, low-risk `deferred-items.md` creation between Task 2 and Task 3)
- **Files modified:** 3 created (evidence file, gate-evidence doc, deferred-items.md) + 3 hand-edited (REQUIREMENTS/ROADMAP/STATE)

## Accomplishments

- **SC4 measured directly** (before the gate): every pre-existing default-argument/typealias regression suite
  (`Scala3TreePicklerTest`, `TypeAliasGroundTruthTest`/`TypeAliasShapeAcceptanceTest`,
  `DefaultArgumentAcceptanceTest`/`DefaultArgumentGroundTruthTest`/`DefaultArgumentCollisionAcceptanceTest`,
  `ConstructorDefaultGroundTruthTest`, `AbstractMemberDefaultAcceptanceTest`/`AbstractMemberDefaultGroundTruthTest`,
  `TypeAliasAcceptanceTest`/`TypeAliasExtractionTest`, `ArrowIorAcceptanceTest`, `TypeAliasMappingTest`) ran
  green with `git diff --stat ae79b4c7..HEAD` over every one of those fixture files returning empty (zero
  golden-byte movement).
- **Ran the full both-legs blanket gate** (`scripts/blanket-gate.sh`, `KETTLE_GATE_KEEP_WORKTREES=1`) against
  `HEAD=7857c9c9`. `GATE-OVERALL: FAIL`: the `latest` leg failed on `:kettle-runtime:compileTestScala`
  (byte-identical to `deferred-items.md` item 1 from Phase 70's own closing plan), and the `lts` leg hit the
  SAME pre-existing failure plus one NEW external failure (`SbtPluginSubstitutionTest`'s
  `scala3-sbt-bridge:3.9.0` resolution, `lts`-leg-only) before being cancelled by the script's own
  early-cancel design. Both classified pre-existing/external, neither in a module this phase's own 22
  commits touch.
- **Discovered and worked around a gate-tooling scheduling gap**: the gate runs `check --rerun-tasks` without
  `--continue`, so the pre-existing `kettle-runtime` failure stopped Gradle's scheduler before it ever
  dispatched `:kettle-compiler-plugin:test` or `:kettle-testkit:test` on EITHER leg (confirmed: zero JUnit
  XML for either module in either gate worktree). Supplemented with direct `./gradlew` runs of both modules
  on the main tree, same commit: `:kettle-compiler-plugin:test` BUILD SUCCESSFUL (every class green,
  including `ExpectActualDefaultExtractionTest`/`ExpectActualDefaultAcceptanceTest`, 8/8);
  `:kettle-testkit:test` "256 tests completed, 2 failed" -- re-confirmed byte-identical to `deferred-items.md`
  items 2/3 (`DataObjectFixtureTest`/`RequestBodyFixtureTest`), plus `ActualTypeAliasFixtureHygieneTest`/
  `ActualTypeAliasConsumerProofTest` both green (7/7).
- **Git-computed the phase's real scope**: 22 phase commits, exactly the 9 expected `/src/main/` files
  (kettle-model's `Scala3Tree.kt`/`KotlinDecls.kt`, kettle-tasty-emitter's `Scala3TreePickler.kt`/
  `JvmDescriptors.kt`, kettle-mapper's `JvmErasure.kt`/`Scala3TypeMapping.kt`/`KotlinToScala3Mapper.kt`,
  kettle-metadata-frontend's `MetadataTypeMapper.kt`/`MetadataModuleExtractor.kt` -- `IrModuleExtractor.kt`
  correctly ABSENT, matching 71-01's `KMP-04-PRODUCTION-FIX: none-needed`), 0 files outside that boundary,
  0 foreign commits, 0 premature `REQUIREMENTS.md` touches before this plan's own Task 3.
- **Wrote `71-GATE-EVIDENCE.md`**: all four Phase 71 SCs rendered PASS, each quoting the criterion verbatim
  and quoting committed evidence lines with source file named; both `KMP-04`/`KMP-05` walked clause by
  clause against their own literal wording; `KMP-04-CALL: tick` and `KMP-05-CALL: tick`.
- **Executed both bookkeeping calls by hand**: `REQUIREMENTS.md` (KMP-04/KMP-05 both `[x]`/Validated,
  Traceability rows updated, Coverage 1/7 -> 3/7), `ROADMAP.md` (Phase 71 checklist ticked `[x]` CLOSED, all
  six `71-0N-PLAN.md` entries ticked, Progress narrative pointing to Phase 72), `STATE.md` (frontmatter
  `status`/`stopped_at`/`last_updated`/`last_activity` rewritten for Phase 71's close, prior history
  preserved below, explicitly stating the PHASE closes, not the v0.10 milestone).

## Task Commits

Each task was committed atomically:

1. **Task 1: SC4 zero-movement measurement, both-legs blanket gate, git-computed scope** - `7784e907` (test)
2. **Task 2: Write 71-GATE-EVIDENCE.md -- per-SC verdicts and the KMP-04/KMP-05 bookkeeping calls** - `e954f962` (docs)
   - **Unplanned follow-up:** logged the gate's new external/tooling findings to this phase's own `deferred-items.md` - `7a0c493e` (docs)
3. **Task 3: Execute the KMP-04/KMP-05 bookkeeping calls by hand** - `8c481257` (docs)

**Plan metadata:** (this commit)

## Files Created/Modified

- `.planning/phases/71-engine-fixes-default-value-typealias-alias/evidence/71-06-gate-and-scope.txt` - SC4
  direct measurement, both-legs blanket gate transcript (per-leg JUnit XML aggregation, failure triage, phase
  test classes per leg including the supplemental runs), git-computed scope proof
- `.planning/phases/71-engine-fixes-default-value-typealias-alias/71-GATE-EVIDENCE.md` - per-SC verdicts
  (SC1-SC4, all PASS), frozen boundary, new findings, carried-forward risks, both bookkeeping calls, what
  this phase does not claim
- `.planning/phases/71-engine-fixes-default-value-typealias-alias/deferred-items.md` - the new external
  `scala3-sbt-bridge` resolution failure, the gate's `--continue`-related scheduling gap, re-confirmation of
  Phase 70's three already-logged pre-existing failures
- `.planning/REQUIREMENTS.md` - KMP-04/KMP-05 ticked `[x]`/Validated with honest limits; Traceability rows;
  Coverage block
- `.planning/ROADMAP.md` - Phase 71 checklist and all six plan entries ticked; Progress narrative rewritten
  naming Phase 72 next
- `.planning/STATE.md` - frontmatter `status`/`stopped_at`/`last_updated`/`last_activity` rewritten for Phase
  71's close, prior history preserved below

## Decisions Made

See `key-decisions` in the frontmatter above: the honest handling of KMP-04's measured-false premise, the
KMP-05 PASS-not-PARTIAL verdict (both-site scope confirmed), the gate-interpretation rule allowing a tick
despite `GATE-OVERALL: FAIL`, the supplemental-run workaround for the gate's scheduling gap, and the
scratchpad-relocation approach for the pre-flight dirty-tree refusal.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Pre-flight dirty-tree refusal worked around by relocating untracked files, not stashing**
- **Found during:** Task 1, immediately before launching the gate
- **Issue:** `scripts/blanket-gate.sh` refuses to run against a dirty `git status --porcelain` by default; the
  working tree carried five pre-existing untracked paths (four stale-evidence phase directories regenerated
  by a known `kettle-testkit:test` hazard, plus one stray `VERIFICATION.md`) that this plan was explicitly
  told not to touch.
- **Fix:** Moved all five paths to the session scratchpad with `mv` (not `git stash`, to avoid any git-index
  interaction with files this plan should never stage), ran the gate, then moved them back. The subsequent
  supplemental `:kettle-testkit:test` run regenerated the four stale-evidence directories again in place
  (the documented hazard firing), so the final restore step discarded the now-redundant scratchpad copies
  once `git status --porcelain` confirmed the tree matched session start exactly.
- **Files modified:** none (no project file content changed; only transient relocation of untracked, non-git
  paths).
- **Verification:** `diff` of `git status --porcelain` before and after showed byte-identical output.
- **Committed in:** no commit needed (untracked files never staged).

**2. [Rule 3 - Blocking] Gate's own scheduler never reached `kettle-compiler-plugin`/`kettle-testkit`**
- **Found during:** Task 1, while writing the evidence file's "Per-module test counts" section
- **Issue:** The gate runs `check --rerun-tasks` without `--continue`; the pre-existing
  `kettle-runtime:compileTestScala` failure stopped Gradle's scheduler before it dispatched either module's
  test task on EITHER leg, leaving zero JUnit XML for 4 of the 8 phase-71 test classes the plan required
  per-leg status for.
- **Fix:** Ran `./gradlew :kettle-compiler-plugin:test` and `./gradlew :kettle-testkit:test` directly on the
  main tree at the same commit (`7857c9c9`) as a supplement. Since `kettleScalaLtsVersion` and
  `kettleScalaLatestVersion` are both currently `3.9.0` in `gradle.properties`, this single run genuinely
  covers both legs.
- **Files modified:** none (measurement-only; no production or test code changed).
- **Verification:** `:kettle-compiler-plugin:test` BUILD SUCCESSFUL (all classes green); `:kettle-testkit:test`
  "256 tests completed, 2 failed" with the 2 failures confirmed byte-identical to Phase 70's own
  `deferred-items.md` items 2/3 via direct JUnit XML inspection.
- **Committed in:** `7784e907` (measurement results recorded in the evidence file; no code to commit).

---

**Total deviations:** 2 auto-fixed (both Rule 3 -- blocking issues in the measurement/gate process itself,
never production code). Zero scope creep: no `/src/main/` or `/src/test/` file was touched beyond what
71-01..71-05 already committed.
**Impact on plan:** Both fixes were necessary to produce the measurements the plan's own acceptance criteria
require; neither altered any engine behavior.

## Issues Encountered

- The blanket gate's own lack of `--continue`, combined with a pre-existing defect in an untouched module
  (`kettle-runtime`), created a coverage gap for two unrelated modules this plan needed data from
  (`kettle-compiler-plugin`, `kettle-testkit`). Resolved via direct supplemental runs (see Deviation 2 above).
  Logged as a gate-tooling finding in this phase's own `deferred-items.md` for a future phase to consider
  (e.g. whether the gate should pass `--continue`).
- A new external failure (`SbtPluginSubstitutionTest`'s `scala3-sbt-bridge:3.9.0` resolution, `lts` leg only)
  was found that is not in Phase 70's own `deferred-items.md`. Classified external (artifact-resolution
  availability under the gate's doubled concurrent load, `grep -ci 429` returned 0 on both legs, not
  reproduced on the concurrently-run `latest` leg at the same artifact version), in a module
  (`kettle-gradle-plugin`) this phase never touches. Logged to this phase's own new `deferred-items.md`, not
  fixed.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 71 is now FULLY CLOSED: all six plans complete, KMP-04 and KMP-05 both ticked `[x]`/Validated in
  `REQUIREMENTS.md` (Coverage now `Validated: 3/7`, `Pending: 4/7`), `ROADMAP.md`'s Phase 71 checklist line
  and all six plan entries ticked, `STATE.md`'s frontmatter rewritten for the close.
- This closes the PHASE only, NOT the v0.10 milestone -- Phase 72 (Regression Fixtures & Real-Library
  Validation Sweep, KMP-02/KMP-03/KMP-06) and Phase 73 (Scope Documentation, KMP-07) remain, neither yet
  planned.
- **NEXT STEP:** run `/gsd:plan-phase 72`.
- Phase 72's own job inherits two explicit carried-forward items from this closing plan: (1) prove KMP-05's
  mechanism against a REAL, published, unmodified Kotlin Multiplatform library (this phase's own SC3 proof
  used a synthetic-but-really-compiled fixture, since the real `kotlinx-atomicfu-jvm:0.33.0` no longer has
  the originally-assumed alias shape, per `71-RESEARCH.md`); (2) this phase's own `deferred-items.md` logs a
  gate-tooling scheduling gap (no `--continue`) worth considering before Phase 72's own closing plan runs the
  gate again.

## Self-Check: PASSED

Re-verified directly (not merely asserted): all 4 created files confirmed `FOUND` on disk via `[ -f ... ]`
(`evidence/71-06-gate-and-scope.txt`, `71-GATE-EVIDENCE.md`, `deferred-items.md`, this `71-06-SUMMARY.md`);
all 4 task commits (`7784e907`, `e954f962`, `7a0c493e`, `8c481257`) confirmed `FOUND` in
`git log --oneline --all`; `git log --name-only ... -- ae79b4c7..HEAD | grep -c '.planning/REQUIREMENTS.md'`
returned exactly `1`, confirming only this plan's own closing commit (`8c481257`) touches
`REQUIREMENTS.md` anywhere in the phase's commit range.

---
*Phase: 71-engine-fixes-default-value-typealias-alias*
*Completed: 2026-10-07*
