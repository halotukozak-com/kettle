---
phase: 75-version-matrix-core-consumer-path-skew-extension
plan: 04
subsystem: infra
tags: [ci, gradle, kotlin, version-matrix, documentation, requirements-bookkeeping]

requires:
  - phase: 75-02
    provides: "Third real-kotlinc skew line (2.0.x) and the registerRealKotlincSkewBuild shared helper"
  - phase: 75-03
    provides: "All seven KOTVER-06 construct categories proven per line; pinned line moved onto the shared helper"
provides:
  - "VERSCFG-03 anti-hardcode guard extended to all five Kotlin/Scala version keys, proven clean and proven to fail on planted line-19/line-20 literals"
  - "docs/version-configuration.md and gradle.properties corrected to the input-side model, with a new 'The Kotlin test matrix: what runs where' section"
  - "Labeled Phase 76/KPLUG-01 hand-off in deferred-items.md for the compiler-plugin per-Kotlin-line kctfork wiring, with an explicit warning against reusing -PkotlinVersion as the selector"
  - "75-GATE-EVIDENCE.md: per-success-criterion PASS evidence, gate commands/output, and the honest scope-gate caveat about the already-settled 75-03 mapper fix"
  - "Phase 75 closed: REQUIREMENTS.md/ROADMAP.md/STATE.md hand-edited (KOTVER-01/02/04/06 + KSKEW-01 Validated, KOTVER-03/05 honestly Partial)"
affects: [76]

tech-stack:
  added: []
  patterns: ["CI anti-hardcode guard extended via additive -e grep patterns + a fail-fast non-empty check, no new tooling"]

key-files:
  created:
    - .planning/phases/75-version-matrix-core-consumer-path-skew-extension/75-GATE-EVIDENCE.md
  modified:
    - .github/workflows/ci.yml
    - gradle.properties
    - docs/version-configuration.md
    - .planning/phases/75-version-matrix-core-consumer-path-skew-extension/deferred-items.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "KOTVER-05 left unticked (Partial), not Validated: its requirement text explicitly names BOTH the consumer-path skew tests AND the compiler-plugin differential tests as in-scope; only the skew half is delivered in Phase 75, so it gets the same Partial treatment as KOTVER-03 rather than a full tick"
  - "Scope-gate pathspec followed literally as the plan specified it ('kettle-*/src/main'), even though this exact glob form does not match kettle-mapper/src/main (a known git pathspec quirk) -- the true, already-settled 75-03 mapper fix is instead disclosed explicitly in 75-GATE-EVIDENCE.md's scope-gate section, so the gate evidence stays honest about the phase's real diff shape rather than silently relying on the literal command's blind spot"

patterns-established: []

requirements-completed: [KOTVER-01, KOTVER-02, KOTVER-04, KOTVER-06, KSKEW-01]  # KOTVER-03/05 explicitly left Partial, not complete

duration: ~40min
completed: 2026-10-09
---

# Phase 75 Plan 04: CI Guard Extension, Docs Correction, and Phase Close Summary

**Extended the anti-hardcode CI guard to all five Kotlin/Scala version keys, rewrote every doc/comment still describing the superseded `-PkotlinVersion`-per-line model, wrote a labeled Phase 76 hand-off for the compiler-plugin's kctfork wiring, ran the phase gate by hand, and closed Phase 75 with an honestly split KOTVER-03/05 requirement status.**

## Performance

- **Duration:** ~40 min
- **Completed:** 2026-10-09
- **Tasks:** 2/2 completed
- **Files modified:** 8 (4 in Task 1, 4 in Task 2 — one of the four, `75-GATE-EVIDENCE.md`, newly created)

## Accomplishments

- `.github/workflows/ci.yml`'s VERSCFG-03 guard step now reads `kettleKotlinLine19Version`/
  `kettleKotlinLine20Version` alongside the original three keys, with a fail-fast loop rejecting any empty
  value before the `grep -rnF` runs (an empty `-e ""` pattern would otherwise match every line). Verified
  `GUARD-CLEAN` locally and proven to correctly fail — listing the offending file — when either the
  `kettleKotlinLine19Version` (`1.9.25`) or `kettleKotlinLine20Version` (`2.0.21`) value was planted as a
  literal in a throwaway probe file; the probe was removed and `git status --short` confirmed zero residue.
- `gradle.properties`'s comment above the two older-line keys, and `docs/version-configuration.md`'s knobs
  table / sample-block sentence / "Bumping the Kotlin version" section, no longer describe selecting a
  matrix line with `-PkotlinVersion` — that flag only ever changes `kettleKotlinVersion`'s own build-time
  pin. A new `## The Kotlin test matrix: what runs where` section in `docs/version-configuration.md` states,
  factually and without phase/requirement IDs, what each Kotlin line actually drives, what the Scala-leg CI
  jobs already cross for free, and what is explicitly NOT yet run per line (the compiler-plugin's own
  kctfork-driven tests).
- `deferred-items.md` gained item 3: a labeled hand-off naming exactly what Phase 76/KPLUG-01 must build (one
  Gradle invocation per Kotlin line, a NEW test-only selector property, explicitly not `-PkotlinVersion`),
  why Phase 75 could not build it (kctfork's one-compiler-per-invocation ceiling, plus the
  still-red-on-the-default-leg `kettle-compiler-plugin:compileKotlin` blocker from Plan 75-01), and a note
  that two `.claude/skills/` entries still describe the superseded model and need correcting later.
- Ran the phase gate by hand (not `blanket-gate.sh`, no `-PkotlinVersion`): `:kettle-testkit:test` on both
  the default and LTS Scala legs, each showing 271 tests with exactly the same two known pre-existing
  failures (`DataObjectFixtureTest`, `RequestBodyFixtureTest`) and nothing else; `printResolvedVersions`
  confirmed `kettleKotlinMatrix=1.9.25,2.0.21,2.4.20`; the scope-gate diff over `kettle-*/src/main`/
  `kettle-compiler-plugin`/`settings.gradle.kts` for the phase's commit range came back empty, and the CI
  matrix-axis check confirmed no new `strategy: matrix:` block was added. Recorded all of this, per
  ROADMAP's own SC1-SC5, in a new `75-GATE-EVIDENCE.md`, including an honest caveat: the literal scope-gate
  pathspec the plan specifies does not catch `kettle-mapper/src/main`'s own one-line change from Plan 75-03 (a
  known git-pathspec quirk with that exact glob shape) — that change is instead disclosed explicitly as the
  phase's one real production-module touch, already a settled, verified, Rule-1 bug fix from the dependency
  wave, not a new scope violation introduced by this closing plan.
- Closed Phase 75 in `REQUIREMENTS.md` (KOTVER-01/02/04/06 and KSKEW-01 ticked `[x]` Validated with
  delivered-by clauses; KOTVER-03/05 left `[ ]` with an explicit PARTIAL clause splitting the
  consumer-path-skew half (delivered) from the compiler-plugin kctfork half (carried to Phase 76);
  Traceability table and Coverage block updated to Validated 10/18, Partial 2/18, Pending 6/18; footer dated
  2026-10-09), `ROADMAP.md` (Phase 75 ticked `[x]` CLOSED in the v0.11 checklist, all four plan lines ticked
  with delivered-by notes, Phase 76's section gained an "Inherits from Phase 75" line naming KOTVER-03(b)/
  KOTVER-05(b) and warning against `-PkotlinVersion` as the selector, Progress narrative rewritten), and
  `STATE.md` (a new status entry prepended, the prior value chained as `Previously: "..."` exactly matching
  the file's own existing nesting convention, line count grew from 4203 to 4218).

## Task Commits

1. **Task 1: Guard extension, model-correct docs/comments, and the compiler-plugin hand-off** - `3d356a1b` (ci)
2. **Task 2: Phase gate and hand-edited phase bookkeeping (closing)** - `0b9fe7d7` (docs)

## Files Created/Modified

- `.github/workflows/ci.yml` - guard step extended to `kettleKotlinLine19Version`/`kettleKotlinLine20Version` with a fail-fast non-empty check and two new `-e` grep patterns; comment extended by one sentence
- `gradle.properties` - comment above the two older-line keys rewritten to the input-side model, dropping the `-PkotlinVersion`-per-line phrasing
- `docs/version-configuration.md` - knobs table rows corrected, sample-block sentence corrected, new "The Kotlin test matrix: what runs where" section added, "Bumping the Kotlin version" gained a one-line pointer to the older-line edit path
- `.planning/phases/75-version-matrix-core-consumer-path-skew-extension/deferred-items.md` - item 3 added: the labeled Phase 76/KPLUG-01 hand-off
- `.planning/phases/75-version-matrix-core-consumer-path-skew-extension/75-GATE-EVIDENCE.md` - new file: per-SC PASS evidence, gate commands/output, honest scope-gate caveat, `PHASE75-GATE: PASS`
- `.planning/REQUIREMENTS.md` - KOTVER-01/02/04/06 and KSKEW-01 ticked Validated; KOTVER-03/05 left Partial; Traceability/Coverage/footer updated
- `.planning/ROADMAP.md` - Phase 75 ticked closed, plan lines annotated, Phase 76 "Inherits from Phase 75" note added, Progress narrative rewritten
- `.planning/STATE.md` - new status entry prepended, old value chained as `Previously:`

## Decisions Made

- **KOTVER-05 left Partial, not Validated:** its own requirement text names both the consumer-path skew tests and the compiler-plugin differential tests as in scope. Only the skew half is delivered in Phase 75, so it received the same honest Partial treatment as KOTVER-03 — ticking it fully would have overstated what this phase actually proved.
- **Scope-gate pathspec followed literally, deviation disclosed separately:** the plan's own scope-gate command (`'kettle-*/src/main'`) does not match `kettle-mapper/src/main` due to how that glob shape resolves against git's pathspec matcher — confirmed empirically (a direct `kettle-mapper/src/main` pathspec DOES match the file; the plan's own glob form does not). Rather than silently relying on this blind spot or rewriting the plan's own specified command, the real diff (Plan 75-03's already-settled, already-verified one-line mapper fix) is disclosed explicitly in `75-GATE-EVIDENCE.md`'s scope-gate section, so the gate stays honest about the phase's true commit-range shape.

## Deviations from Plan

None requiring a fix — the one notable finding (the scope-gate pathspec's blind spot) was handled by disclosure in the gate evidence rather than by altering any code or plan-specified command, since the underlying change it would have flagged (the 75-03 mapper fix) was explicitly pre-authorized as already-settled, already-merged work per this plan's own `<important_context>`.

## Issues Encountered

None. Both tasks' automated verification and acceptance-criteria greps passed on the first attempt.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 75 is fully closed: 4/4 plans complete, 5/18 v0.11 requirements newly Validated this phase (10/18
  cumulative with Phase 74's KSPIKE-01..05), 2/18 honestly Partial (KOTVER-03/05).
- Phase 76 (Compiler-Plugin Multi-Version Support) has a concrete, labeled starting point:
  `deferred-items.md` item 3 names the exact expected shape (one Gradle invocation per Kotlin line, a new
  test-only selector property, explicitly not `-PkotlinVersion`) and the two blockers it must clear first
  (the classpath/stdlib-metadata ceiling from Phase 74's own `74-VERDICT.md`, and the still-unfixed
  `kettle-compiler-plugin:compileKotlin` bump-regression from Plan 75-01).
- `.claude/skills/kettle-kotlin-version-matrix-cartesian` and `kettle-measurement-spike-scope-invisibility`
  still describe the superseded "rebuild everything per line" model and were noted (not fixed) as needing
  correction or retirement — flagged for whoever next touches those skills, likely during Phase 76 planning.
- No new blockers introduced by this plan. `docs/FEATURE_PARITY.md`'s unrelated, pre-existing, uncommitted
  user edit was confirmed untouched and unstaged throughout both commits.

---
*Phase: 75-version-matrix-core-consumer-path-skew-extension*
*Completed: 2026-10-09*

## Self-Check: PASSED

All 9 claimed created/modified files (Task 1's 4, Task 2's 4, plus this SUMMARY.md) confirmed present on
disk; both claimed commit hashes (`3d356a1b`, `0b9fe7d7`) confirmed present in `git log --oneline --all`;
both commits confirmed via `git show --stat` to list exactly their 4 intended paths; `docs/FEATURE_PARITY.md`
confirmed untouched and unstaged throughout both commits.
