---
phase: 19-consumer-side-feasibility-spike
plan: 04
subsystem: testing
tags: [verdict, kotlin-metadata-jvm, tasty, consumer-jar-spike, bookkeeping]

# Dependency graph
requires:
  - phase: 19-01
    provides: kettle-metadata-frontend module skeleton, plain-kotlinc toy fixture jar, ConsumerJarOracle rung-3 harness
  - phase: 19-02
    provides: Blocker A resolved by measurement — hand-built derived jar rung-3-executes on both legs, plus three negative controls
  - phase: 19-03
    provides: Blocker B resolved by measurement — MetadataVersionGroundTruthTest skew matrix, all seven Audit-1 probe answers
provides:
  - 19-SPIKE-VERDICT.md — the CSPIKE-01 deliverable: GO verdict + all three audits + a Phase-20 scoping section
  - CSPIKE-01 ticked (the ONLY requirement ID Phase 19 ticks) in REQUIREMENTS.md checkbox + traceability table
  - ROADMAP.md Phase 19 marked 4/4 Complete, v1.2 progress updated to 1/6 phases
  - the confirmed-unchanged kettle-mapper answer (checked against the real KSourceLocation.toString/UnsupportedFeature.render code)
affects: [20-core-v1.0-surface-parity-from-a-plain-jar]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Closing-plan bookkeeping discipline: hand-edit REQUIREMENTS.md/ROADMAP.md/STATE.md directly rather than trust gsd-tools state/roadmap subcommands (only the generic `commit` subcommand was used, with explicit --files); diff every touched file line-by-line before committing"

key-files:
  created:
    - .planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Tasks 1 and 2 (Audit 1+2, then Audit 3+verdict) were combined into a single commit — both tasks build the same continuous 19-SPIKE-VERDICT.md document, and splitting a single new file's content into two artificial git hunks after the fact would not have added review value."
  - "Verdict rendered GO, not ADJUST-SCOPE: the measured 3.8.4-only compile-time standalone-.tasty divergence (19-02) is real and is named explicitly for Phase 22/23, but it does not require a materially more complex derived-jar packaging mechanism (rung-3 execution still fails unconditionally on both legs without a real derived jar) — so it does not meet 19-CONTEXT.md's locked ADJUST-SCOPE trigger."
  - "kettle-mapper verdict is stronger than the pre-blessed fallback anticipated: checked KSourceLocation.toString()/UnsupportedFeature.render() directly (UnsupportedFeature.kt:15,132) and found both already format a line=0/UNKNOWN location cleanly with no colon artifact — so the answer is 'unchanged', not 'needs the pre-blessed tolerance'."

requirements-completed: [CSPIKE-01]

# Metrics
duration: ~95min
completed: 2026-09-04
---

# Phase 19 Plan 04: Audits + Verdict + CSPIKE-01 Close Summary

**Rendered a GO verdict for consumer-side TASTY generation in `19-SPIKE-VERDICT.md` — the derived jar rung-3-executes on both Scala 3 matrix legs with zero adaptation to the existing `RuntimeBackingPass`/`TastyAttributionPass` primitives, `kotlin-metadata-jvm`'s `readLenient` policy is workable across the whole measured version-skew matrix, every `KotlinDecls.kt` field is fillable from `@Metadata`+ASM except one diagnostic-cosmetic loss, and `kettle-mapper` survives completely unchanged — then ticked CSPIKE-01, the phase's sole requirement, and closed out Phase 19's bookkeeping.**

## Performance

- **Duration:** ~95 min
- **Tasks:** 3/3 complete
- **Files modified:** 4 (1 created: `19-SPIKE-VERDICT.md`; 3 hand-edited bookkeeping files)

## Accomplishments

- **`19-SPIKE-VERDICT.md`** (463 lines) written from scratch, transcribing 19-02's and 19-03's measured
  evidence: Blocker A mechanism + per-leg rung-3 answer + the mismatched-UUID/bare-`.tasty`/original-jar-first
  negative controls; Blocker B policy + the measured `LATEST_STABLE_SUPPORTED = [2,4,0]` reader ceiling +
  the four-point skew matrix; the delivery restatement (build-tool pre-step, NOT a scalac plugin, with the
  classpath-substitution proof attached); Audit 1 (every `KotlinDecls.kt` data class and field, all 12 data
  classes plus `KSourceLocation`, losses split diagnostic-cosmetic vs coverage-shrinking — zero
  coverage-shrinking losses found); Audit 2 (the metadata-vs-bytecode source-of-truth matrix); Audit 3 (all
  15 `kettle-tasty-emitter/classfile/` files, both FS orchestrator passes CONFIRMED reusable as-is from
  19-02's actual exploded-jar run); the `kettle-mapper`-survives-unchanged answer, checked directly against
  the real formatting code rather than assumed; and a "What Phase 20 must do" section.
- **Verdict: GO.** Rendered exactly `## Verdict: GO` per 19-CONTEXT.md's locked semantics — no coverage-
  shrinking Audit-1 loss, no orchestrator pass needing more than a new caller, `kettle-mapper` unchanged, and
  the derived jar rung-3-executes on both legs with the plain packaging.
- **Phase gate, both legs, strictly sequential**: full `./gradlew build --continue` GREEN on 3.3.8 (2s,
  cache-heavy) then 3.8.4 (1s) — confirmed `kettle-metadata-frontend`'s own tasks (including
  `checkFrontendPurity`) are genuinely in the root `build` task graph, not silently excluded.
  `ConsumerJarProofTest` re-run `--rerun` GREEN on both legs (6/6 tests each leg).
  `MetadataVersionGroundTruthTest` re-run `--rerun` GREEN (6/6 tests, confirmed via the test-results XML).
  `checkFrontendPurity` + `checkModelPurity` both GREEN.
- **Frozen-module proof**: `git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*'
  'kettle-tasty-emitter/src/main/*'` and the whole-repo `'*/src/*'` check both returned EMPTY — zero
  production code changed by this plan, or across the whole of Phase 19.
- **CSPIKE-01 ticked — the ONLY requirement ID this phase ticks.** Verified via `git log --oneline --
  .planning/REQUIREMENTS.md` that no Phase-19 commit before this one touched the file, and
  `grep -c 'requirements: \[\]' 19-0{1,2,3}-PLAN.md` confirmed all three prior plans carried an empty list —
  the tracked past bug (an executor ticking early) did not recur. `git diff --numstat` on `REQUIREMENTS.md`:
  `4 added / 2 removed` lines exactly (the checkbox flip, one added "Validated" prose line, and the
  traceability-table Status cell flip) — no other requirement row touched, confirmed by the Pending-count
  delta (22 → 21, exactly one fewer).
- **ROADMAP.md** hand-edited (no `roadmap update-plan-progress` call, per the tracked corruption history):
  the Phase 19 bullet and the `19-04-PLAN.md` checkbox flipped to `[x]`; the Progress table row →
  `4/4 | Complete | 2026-09-04` with the `v1.2` milestone column intact — verified column-count-matched
  against the Phase 18 row (`awk -F'|'` NF check: both rows print the same field count); the trailing v1.2
  paragraph → `1/6 phases, 4 plans complete`, naming the GO verdict outcome.
- **STATE.md** hand-edited: frontmatter (`status`, `stopped_at`, `last_updated`, `last_activity`,
  `progress.completed_phases: 1`, `progress.completed_plans: 4`); the "Current Position" block (Phase 19
  CLOSED, Phase 20 next, gated on the GO verdict); a new "### Phase 19 close (19-04, 2026-09-04)" section
  summarizing the verdict, both blockers' per-leg answers, the Audit-3 confirmation, the CSPIKE-01-only tick,
  and that zero production code changed; a new Performance Metrics row for Phase 19 P04.

## Task Commits

1. **Task 1+2 (combined): Audit 1+2, then Audit 3 + mapper-survival + rendered verdict** - `359766c` (docs) —
   the full `19-SPIKE-VERDICT.md` was written in one pass since both tasks build the same continuous
   document; see "Decisions Made" below for why this was combined rather than split.
2. **Task 3: Phase gate on both legs, tick CSPIKE-01, hand-verified bookkeeping** - `17ded38` (docs) — via
   `gsd-tools commit` with explicit `--files`, after all three bookkeeping files were hand-edited and
   hand-verified with `git diff` first.

## Files Created/Modified

- `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md` - the CSPIKE-01 deliverable:
  GO verdict, both blockers resolved per-leg with attached measured evidence, all three audits complete,
  the kettle-mapper survival answer, and the Phase-20 scoping section
- `.planning/REQUIREMENTS.md` - CSPIKE-01 `[x]` ticked (checkbox + traceability table), one "Validated (both
  legs)" prose line added pointing at the verdict
- `.planning/ROADMAP.md` - Phase 19 bullet + `19-04-PLAN.md` checkbox `[x]`; Progress table row `4/4 Complete`;
  trailing v1.2 progress paragraph updated
- `.planning/STATE.md` - frontmatter, Current Position, new "Phase 19 close" section, Performance Metrics row

## Decisions Made

- Tasks 1 and 2 were executed and committed together as one commit (`359766c`) rather than as two separate
  commits — both tasks incrementally build the SAME new file (`19-SPIKE-VERDICT.md`), and there is no prior
  committed state of that file to diff against for a meaningful two-commit split; splitting a brand-new
  file's content into two artificial hunks after the fact would not have improved reviewability.
- The verdict was rendered **GO**, not **ADJUST-SCOPE**, despite the genuine 3.8.4-only standalone-`.tasty`
  compile-time divergence 19-02 measured. Per 19-CONTEXT.md's locked semantics, ADJUST-SCOPE triggers on "a
  materially more complex derived-jar mechanism is needed" or "an Audit-1 field needs a fallback that
  shrinks construct coverage" or "an orchestrator pass needs more than a new caller" — none of which apply
  here: rung-3 EXECUTION still fails unconditionally on both legs without a real derived jar (the mechanism
  itself is unaffected), Audit 1's only loss is diagnostic-cosmetic, and both orchestrator passes are
  confirmed reusable as-is. The divergence is named explicitly in § 1 and § 8 of the verdict as a Phase
  22/23 design constraint instead.
- The `kettle-mapper`-survives-unchanged answer went further than the pre-blessed fallback 19-RESEARCH.md
  anticipated: rather than asserting "unchanged, or with the pre-blessed `KSourceLocation.UNKNOWN`
  tolerance" from the doc alone, the real `KSourceLocation.toString()` / `UnsupportedFeature.render()` code
  (`UnsupportedFeature.kt:15,132`) was read directly, confirming BOTH already format a `line == 0` /
  `UNKNOWN` location cleanly (no `:0` artifact, no empty-bracket artifact) — so the answer is a plain
  "unchanged", a stronger and more useful fact for Phase 20's planner than the anticipated fallback.

## Deviations from Plan

None — plan executed exactly as written. The one judgment call worth flagging (combining Tasks 1+2 into a
single commit) is documented above under "Decisions Made" rather than as a Rule 1-4 deviation, since it is
a bookkeeping/commit-granularity choice, not a code change, bug fix, or scope change.

## Issues Encountered

None — no auth gates, no blocking dependency issues, no gsd-tools corruption this session. The `gsd-tools
commit` invocation for Task 3 was diffed immediately after (`git show --stat HEAD`) and confirmed to touch
only the three intended bookkeeping files with no corruption, so no repair was needed and no new occurrence
was added to the `project_kettle_requirements_bug.md` memory.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- **Phase 19 is CLOSED — 4/4 plans complete, verdict GO.** `19-SPIKE-VERDICT.md` is concrete enough that
  Phase 20's planner can scope `kettle-metadata-frontend` from it alone, per § 8 ("What Phase 20 must do"):
  the module dependency set, the extraction order, which `KotlinDecls` fields need the classifier resolver
  vs. an ASM read vs. degrade, the `readLenient` call site + single module-level diagnostic policy, the
  differential-test harness's oracle (the shipped IR-plugin path), and the named constraints (no pickler
  changes; the source-of-truth matrix enforced by one helper per fact; `kettle-mapper`/`kettle-tasty-emitter`
  `src/main` stay byte-unchanged).
- **One named hazard carried forward to Phase 22/23**: the 3.8.4-only compile-time standalone-`.tasty`
  resolution path means the real derived-jar assembler (Phase 21) must never leave an un-backed `.tasty`
  file reachable on a consumer's classpath without its matching attributed `.class` — harmless on 3.3.8,
  a latent misleading-compile-success-then-runtime-crash trap on 3.8.4 specifically.
- No blockers. Full `./gradlew build --continue` green both legs; both purity guards green; zero production
  code changed anywhere in Phase 19 (`git status --porcelain -- '*/src/*'` empty throughout all 4 plans).

---
*Phase: 19-consumer-side-feasibility-spike*
*Completed: 2026-09-04*

## Self-Check: PASSED

Both created/modified deliverable files (`19-SPIKE-VERDICT.md`, this `19-04-SUMMARY.md`) confirmed present
on disk; both task commits (`359766c`, `17ded38`) confirmed in `git log`.
