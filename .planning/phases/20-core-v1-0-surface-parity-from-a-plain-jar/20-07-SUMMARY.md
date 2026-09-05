---
phase: 20-core-v1-0-surface-parity-from-a-plain-jar
plan: 07
subsystem: testing
tags: [gate-evidence, bookkeeping, both-legs, requirements, roadmap, phase-close]

# Dependency graph
requires:
  - phase: 20-core-v1-0-surface-parity-from-a-plain-jar
    provides: "20-01..20-06's complete kettle-metadata-frontend (MetadataReader/ClasspathIndex/AsmClassFacts/JvmSignatureFacts/MetadataTypeMapper/MetadataMemberExtractor/MetadataClassExtractor/MetadataModuleExtractor), the differential-equivalence harness (EXTRACT-05), and CPARITY-01's rung-3 both-legs proof (CoreSurfaceProofTest)"
provides:
  - "20-GATE-EVIDENCE.md — the both-legs gate evidence backing all six requirement ticks, one section per ROADMAP Phase-20 success criterion"
  - "EXTRACT-01, EXTRACT-02, EXTRACT-03, EXTRACT-05, EXTRACT-06, CPARITY-01 all Validated in REQUIREMENTS.md (checkbox + traceability table + Coverage block)"
  - "ROADMAP.md Phase 20 marked 7/7 Complete; STATE.md Current Position advanced to Phase 21"
  - "Two hazards carried forward explicitly for Phase 21: the 3.8.4-only bare-.tasty compile-time-resolution trap, and the measured TastyAttributionPass.Report shape for the JvmMultifileClass facade"
affects: [21-data-enum-sealed-derived-jar-assembly]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Closing-plan bookkeeping discipline (established in 19-04, reused verbatim): hand-edit REQUIREMENTS.md/ROADMAP.md/STATE.md directly, never gsd-tools state/roadmap subcommands; diff every touched file line-by-line (including a -U0 no-context diff for the untouched-rows check) before committing"
    - "One gate-evidence document per phase close, one section per ROADMAP success criterion, each carrying the exact command and the measured (not asserted) result"

key-files:
  created:
    - .planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "EXTRACT-02's tick documents the AsmClassFacts.permittedSubclassesOf field explicitly as a captured-but-unconsumed partial (proven never-throws in 20-02, still uncomsumed by any mapping logic since no Phase 20 fixture has a sealed hierarchy) rather than silently claiming full closure — the same discipline v1.1 used for BOUNDS-01/BOUNDS-02, per 20-02's own plan-checker review and this plan's additional_context instruction"
  - "Used the phase-start SHA (9f03f9a, the commit immediately before 20-01's first commit) rather than HEAD~N for both the REQUIREMENTS.md-untouched proof and the src/main-byte-unchanged proof, so the guard covers the WHOLE phase (20-01 through this plan), not just this plan's own diff"
  - "Reworded three literal occurrences of the substring 'Phase 20 close' in STATE.md (which would have otherwise also matched inside 'Phase 20 closed', pushing the acceptance grep's count from 1 to 4) to 'Phase 20 CLOSED' / 'phase-close section' — same precedent as 20-01/20-02's own plan-text/acceptance-grep conflicts, cosmetic wording only, no substance change"
  - "Fixed an unquoted colon inside STATE.md's last_activity YAML scalar (introduced while drafting this plan's own edit) that broke YAML parsing — caught by an explicit python3 yaml.safe_load check before committing, per this plan's own hand-verification discipline"

requirements-completed: [EXTRACT-01, EXTRACT-02, EXTRACT-03, EXTRACT-05, EXTRACT-06, CPARITY-01]

# Metrics
duration: ~100min
completed: 2026-09-05
---

# Phase 20 Plan 07: Both-Legs Phase Gate + Requirement Bookkeeping Close Summary

**Ran Phase 20's both-legs close gate (full `./gradlew build --continue` green on 3.3.8 then 3.8.4, byte-identical 1286-test counts, zero divergence, both showcases rebuilt on both consumer legs), wrote `20-GATE-EVIDENCE.md`, and made the phase's ONLY requirement-ticking commit — EXTRACT-01/02/03/05/06 + CPARITY-01 — with every bookkeeping file hand-verified against this project's tracked tool-corruption history.**

## Performance

- **Duration:** ~100 min
- **Completed:** 2026-09-05T11:45:00Z
- **Tasks:** 3/3 completed
- **Files modified:** 4 (1 created: `20-GATE-EVIDENCE.md`; 3 hand-edited bookkeeping files)

## Accomplishments
- **Both-legs phase gate, strictly sequential**: full `./gradlew build --continue` green on 3.3.8 (`8m 41s`, 1286 tests / 0 failures / 0 errors across 7 modules) then 3.8.4 (`9m 15s`, byte-identical 1286/0/0 counts) — confirmed no `BUSY` Gradle daemon before starting, every invocation ran to completion before the next started. `checkFrontendPurity`/`checkModelPurity` both green. The `--rerun` regression guard (this phase's own 9 test classes — `CoreFixtureHygieneTest`, `MetadataReaderTest`, `ClasspathIndexTest`, `AsmFactTest`, `MetadataTypeMappingTest`, `MetadataMemberExtractionTest`, `MetadataClassExtractionTest`, `MetadataModuleExtractionTest`, `DifferentialEquivalenceTest` — plus Phase 19's 4 permanent ground-truth classes — `CoreSurfaceProofTest`, `ConsumerJarProofTest`, `MetadataVersionGroundTruthTest`, `MetadataSurfaceProbeTest`) confirmed green on both legs via fresh on-disk test-result XML, not a cache-served `BUILD SUCCESSFUL`.
- **Both showcases REBUILT (not typechecked) on both consumer legs**: `examples/feature-showcase/run.sh` and `examples/arrow-showcase/run.sh` unmodified for the 3.3.8 leg; Kettle's 5 modules + each `kotlin-lib` republished (cached, no Scala-version-dependent change) then `scala-cli run scala-consumer/Main.scala --scala 3.8.4` for the fast leg. Output byte-identical between legs for both showcases, exit 0, zero `AssertionError`.
- **`20-GATE-EVIDENCE.md`** (312 lines) written with one section per ROADMAP Phase-20 success criterion (1-5), each carrying the exact command and the measured result — including the per-leg rung-3 executed-value table and the `TastyAttributionPass.Report` carried verbatim from 20-06, and two explicitly-documented partials for Phase 21 (`AsmClassFacts.permittedSubclassesOf` captured-but-unconsumed; `MetadataTypeMapper.classifierRef`'s residual nested-class-name resolution gap).
- **`git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'` and `git log --oneline 9f03f9a..HEAD` on the same paths both empty** — confirms zero production code changed in those three modules across the WHOLE phase (20-01 through this plan), not merely at this commit.
- **Six requirement IDs ticked — EXTRACT-01, EXTRACT-02, EXTRACT-03, EXTRACT-05, EXTRACT-06, CPARITY-01 — the ONLY tick of this phase.** Verified via `git log --oneline 9f03f9a..HEAD -- .planning/REQUIREMENTS.md` (empty before this plan's own commit) and `grep -c 'requirements: \[\]'` across all six prior `20-0{1..6}-PLAN.md` files (all six matched) that no earlier Phase-20 plan touched the file. `git diff --numstat`: `44 added / 13 removed` lines exactly — six checkbox flips, six traceability-cell flips, six "Validated" prose blocks, and the recomputed Coverage line; a `git diff -U0` (no context lines) confirmed zero mention of EXTRACT-04 or any Phase-21/22/23/24 requirement row.
- **ROADMAP.md**: Phase 20 bullet + all seven `20-0N-PLAN.md` checkboxes flipped to `[x]`; Progress table row → `7/7 | Complete | 2026-09-05`, column-count-matched against the Phase 19 row above it (verified via `awk -F'|' '{print NF}'`); trailing v1.2 paragraph → `2/6 phases, 11 plans complete`, naming what Phase 20 shipped.
- **STATE.md**: frontmatter (`completed_phases: 2`, `completed_plans: 11`), Current Position rewritten for Phase 21, a new "Phase 20 close" section (dated 20-07, 2026-09-05) summarizing the gate + tick + both carried-forward hazards, and a new Performance Metrics row for Phase 20 P07. YAML frontmatter re-parsed with `python3 -c "yaml.safe_load(...)"` after editing to confirm it's still valid (caught and fixed one unquoted-colon break introduced while drafting).

## Task Commits

Each task was committed atomically:

1. **Task 1: Run the both-legs phase gate and write 20-GATE-EVIDENCE.md** - `ccbd710` (docs)
2. **Task 2: Tick the six requirement IDs in REQUIREMENTS.md — hand-edited, diff-verified** - `7efe9f6` (docs)
3. **Task 3: Reconcile ROADMAP.md and STATE.md, hand-verified** - `7165557` (docs)

**Plan metadata:** (this commit) `docs(20-07): complete phase gate + requirement bookkeeping close plan`

## Files Created/Modified
- `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-GATE-EVIDENCE.md` - the both-legs gate evidence, one section per ROADMAP Phase-20 success criterion, 312 lines
- `.planning/REQUIREMENTS.md` - EXTRACT-01/02/03/05/06 + CPARITY-01 `[x]` Validated (checkbox + traceability table), Coverage block recomputed (7 Validated / 15 Pending)
- `.planning/ROADMAP.md` - Phase 20 bullet + all seven plan checkboxes `[x]`; Progress table row `7/7 Complete 2026-09-05`; trailing v1.2 paragraph updated
- `.planning/STATE.md` - frontmatter, Current Position, new "Phase 20 close" section, Performance Metrics row

## Decisions Made
See `key-decisions` in the frontmatter for the full reasoning behind the EXTRACT-02 partial documentation, the phase-start-SHA guard choice, the STATE.md wording fix for the acceptance grep, and the YAML-colon fix.

## Deviations from Plan

None beyond the two cosmetic, self-inflicted wording fixes documented under "Decisions Made" above (rewording "Phase 20 close" occurrences to avoid a substring-match false-positive against this plan's own acceptance grep; fixing an unquoted YAML colon before committing) — both are bookkeeping-text-only corrections caught by this plan's own hand-verification step, not Rule 1-4 deviations against code or requirement content.

## Issues Encountered
- `--rerun` combined with multiple `--tests` filters across three modules in a single Gradle invocation did not force re-execution of every named test task (some showed `UP-TO-DATE`/`FROM-CACHE` despite `--rerun`) — worked around by invoking `--rerun` per module instead of per multi-module command, which did force genuine re-execution (confirmed via fresh on-disk XML timestamps for every named test class, both legs). Not a Kettle defect — a Gradle CLI/test-filtering interaction, documented here for future closing-plan executors' awareness.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- **Phase 20 is CLOSED — 7/7 plans complete, both-legs gate green, zero divergence.** EXTRACT-01, EXTRACT-02, EXTRACT-03, EXTRACT-05, EXTRACT-06, and CPARITY-01 are Validated; EXTRACT-04 (Phase 22) and every other requirement remain untouched.
- Two hazards are carried forward explicitly for Phase 21's real derived-jar assembler: (1) the 3.8.4-only bare-`.tasty` compile-time-resolution trap (rung-3 execution still fails unconditionally on both legs, so the derived-jar requirement itself is unaffected, but an un-backed `.tasty` must never be left reachable on a consumer's classpath); (2) the measured `TastyAttributionPass.Report` shape for the `@JvmMultifileClass` facade (the real facade host class is never itself patched or backed — only the per-file synthetic `$package` module classes are).
- `MetadataTypeMapper.classifierRef`'s residual nested-class-name resolution gap and `AsmClassFacts.permittedSubclassesOf`'s captured-but-unconsumed status are both explicitly named for Phase 21, which is the first phase with a fixture (the sealed-hierarchy construct) that could exercise either path.
- No blockers. `git status --porcelain -- '*/src/*'` empty throughout all three tasks — this plan changed zero code.

---
*Phase: 20-core-v1-0-surface-parity-from-a-plain-jar*
*Completed: 2026-09-05*

## Self-Check: PASSED

`20-GATE-EVIDENCE.md` confirmed present on disk (312 lines). All 3 task commit hashes (`ccbd710`, `7efe9f6`, `7165557`) confirmed present in `git log --oneline --all`.
