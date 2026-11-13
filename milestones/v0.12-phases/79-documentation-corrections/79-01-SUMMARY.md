---
phase: 79-documentation-corrections
plan: 01
subsystem: docs
tags: [kotlin-reflect, docs, feature-parity, phase-closure, git-surgical-edit]

# Dependency graph
requires:
  - phase: 78-02
    provides: measured kotlin-reflect boundary (KReflectRichSurfaceAcceptanceTest/KReflectTypeAcceptanceTest), KREFLECT-01/02/03 Complete
provides:
  - "docs/USAGE.md: new '## Kotlin reflection (kotlin-reflect) from Scala' section documenting the per-operation boundary and the org.jetbrains.kotlin:kotlin-reflect dependency"
  - "docs/FEATURE_PARITY.md: 'Reflective callable and property references' row corrected to the per-operation boundary, committed as a one-row change that left the project owner's unrelated uncommitted formatting edit uncommitted and byte-identical"
  - "Phase 79 closure: KREFLECT-04/05 ticked Complete, REQUIREMENTS.md/ROADMAP.md/STATE.md hand-edited, v0.12's phase sequence complete (5/5 requirements)"
affects: [milestone-v0.12-audit]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "git update-index --cacheinfo to stage a HEAD-based blob carrying only the intended one-row correction, isolating it from an unrelated, file-wide uncommitted owner edit (per the git-surgical-edit-owner-uncommitted skill)"

key-files:
  created:
    - .planning/phases/79-documentation-corrections/79-01-SUMMARY.md
  modified:
    - docs/USAGE.md
    - docs/FEATURE_PARITY.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "docs/USAGE.md had no pending owner edit (git diff --quiet succeeded), so Task 1 used a plain edit + git add + commit, no blob isolation needed"
  - "docs/FEATURE_PARITY.md's owner edit was confirmed still present at execution time (numstat 175/173, identical to planning-time) -- Task 2 built a HEAD-based blob with only the target row corrected via git hash-object + git update-index --cacheinfo, then applied the identical correction to the live working-tree file, so the owner's edit stayed uncommitted and every other line stayed byte-identical"
  - "qualifiedName and .java are cited in docs/USAGE.md as working with no extra jar on the strength of the research's real-JVM table (.planning/research/kotlin-reflect-feasibility.md lines 143-155), since Phase 78's Scala acceptance tests exercised simpleName/isInstance/property .get()/.name/function-reference .invoke(...) but not qualifiedName/.java directly -- this distinction is disclosed here, not asserted as equally tested in the doc prose itself"
  - "examples/feature-showcase/README.md row 29 still says 'separate, heavier' for the same reflective-references construct -- deliberately left untouched (out of scope per the plan); flagged as a follow-up candidate below"

requirements-completed: [KREFLECT-04, KREFLECT-05]

# Metrics
duration: ~45min
completed: 2026-10-10
---

# Phase 79 Plan 01: Documentation Corrections Summary

**Added a `docs/USAGE.md` section documenting the measured `kotlin-reflect` per-operation boundary and corrected `docs/FEATURE_PARITY.md`'s reflective-references row to match, via a one-row commit that left the project owner's unrelated, file-wide uncommitted formatting edit intact and byte-identical; closed Phase 79 and the v0.12 phase sequence (5/5 requirements Complete).**

## Performance

- **Duration:** ~45 min
- **Completed:** 2026-10-10
- **Tasks:** 3/3
- **Files modified:** 5 (2 docs, 3 planning docs hand-edited) + 1 new SUMMARY

## Accomplishments

- `docs/USAGE.md` gained a new `## Kotlin reflection (\`kotlin-reflect\`) from Scala` section (inserted before `## Worked example`), stating:
  - Works with **no extra dependency** (only `kotlin-stdlib`): `KClass.simpleName`/`.qualifiedName`/`.java`/`.isInstance(...)`, property references' `.get(...)`/`.name`, and a function reference's direct `.invoke(...)` call-through.
  - **Needs `kotlin-reflect` on the runtime classpath**: `KClass.members`, `KCallable.parameters`/`.returnType`, `.call(...)`/`.callBy(...)` — these compile without the jar (the API types live in `kotlin-stdlib`) but throw `kotlin.jvm.KotlinReflectionNotSupportedError` at runtime without it.
  - A real Scala snippet copied from `KReflectRichSurfaceAcceptanceTest.kt`'s `CONSUMER` constant, with the measured outputs (`light` = `Box|true`; `rich` = `doubled,equals,hashCode,toString,triple,value|1|kotlin.Int|15|15` with the jar, `KotlinReflectionNotSupportedError` without it).
  - The `KFunctionN` -> arity-less `KFunction[R]` cast-to-`FunctionN` workaround, copied from `KReflectTypeAcceptanceTest.kt`'s `FUNCTION_CONSUMER`.
- `docs/FEATURE_PARITY.md`'s "Reflective callable and property references" row no longer says "a separate and heavier mechanism"; it now states the per-operation boundary and cites `KReflectRichSurfaceAcceptanceTest.kt` as evidence, committed as a standalone `1 1` one-row diff against HEAD.
- The project owner's pre-existing, unrelated uncommitted edit to `docs/FEATURE_PARITY.md` (a file-wide table re-padding/paragraph-reflow, `git diff --numstat` = `175 173`) survived completely intact and uncommitted — confirmed by six independent post-checks (below).
- `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` hand-edited to close Phase 79: KREFLECT-04/05 ticked Complete, Phase 79 marked complete in ROADMAP.md, STATE.md's `status`/`stopped_at`/`last_updated`/`last_activity` updated with the old status nested as a new `Previously:` paragraph, file grew (not shrank).

## Task Commits

1. **Task 1: Add the kotlin-reflect section to docs/USAGE.md** - `65be8f6c` (docs) — pure insertion, 66 lines added, 0 deleted; `docs/FEATURE_PARITY.md` untouched by this commit.
2. **Task 2: Correct the FEATURE_PARITY.md reflective-references row, preserving the owner's uncommitted edit** - `ac536d5e` (docs) — `git show --numstat HEAD` = `1 1 docs/FEATURE_PARITY.md`, i.e. exactly the one-row change, built from a `git hash-object -w` blob staged via `git update-index --cacheinfo` (not `git add`).
3. **Task 3: Scope gate and Phase 79 closing bookkeeping** - (this commit, created immediately after this SUMMARY) — `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`, this SUMMARY.

_Note: no `gsd-tools` state/roadmap/phase/milestone mutating subcommand was invoked anywhere in this plan — every `.planning/` file was hand-edited with the Edit/Write tools and verified with `wc -l`/`git diff --numstat` before committing, per this project's own `kettle-gsd-tools-state-corruption-hazard` skill._

## Task 2 — Surgical Edit Evidence (git-surgical-edit-owner-uncommitted)

Pre-task snapshot (re-measured at execution time, not trusted from planning):
- `git diff --numstat -- docs/FEATURE_PARITY.md` (before): `175	173	docs/FEATURE_PARITY.md` — identical to the planning-time value.
- Target row at line 260, second column width 355 characters, containing `"A separate and heavier mechanism resting on the kotlin-reflect runtime library..."`.

Post-commit verification (all six checks printed their expected token):
- `NUMSTAT-SAME` — `git diff --numstat -- docs/FEATURE_PARITY.md` after the commit is still exactly `175	173	docs/FEATURE_PARITY.md`.
- `OTHER-LINES-IDENTICAL` — every live line other than the target row is byte-identical to the pre-task snapshot.
- `OWNER-HUNKS-IDENTICAL` — the owner's diff hunks (excluding the target row) are unchanged before vs. after.
- `ROW-WHITESPACE-ONLY` — the committed (HEAD) row and the live row differ only in whitespace.
- `git status --short docs/FEATURE_PARITY.md` after the commit: ` M docs/FEATURE_PARITY.md` (owner's edit still uncommitted).
- `git show --name-only --format= HEAD`: exactly `docs/FEATURE_PARITY.md`.
- Live row's second-column width after the fix: 355 characters (unchanged from before).

## Step 1 — Scope Gate (Task 3)

- `git diff --stat dd357877..HEAD -- . ':(exclude)docs' ':(exclude).planning'` — empty (zero code/build/test changes across the whole phase).
- `git diff --name-only dd357877..HEAD -- docs` — exactly `docs/FEATURE_PARITY.md` and `docs/USAGE.md`.

## Files Created/Modified

- `docs/USAGE.md` - new "Kotlin reflection (kotlin-reflect) from Scala" section before "## Worked example"
- `docs/FEATURE_PARITY.md` - "Reflective callable and property references" row corrected to the per-operation boundary; owner's unrelated pending edit left uncommitted
- `.planning/REQUIREMENTS.md` - KREFLECT-04/05 ticked Complete, Traceability rows updated, footer rewritten
- `.planning/ROADMAP.md` - Phase 79 marked complete, plan 79-01 ticked, v0.12 milestone line updated to "phase sequence complete, milestone audit pending", Progress paragraph rewritten
- `.planning/STATE.md` - `status`/`stopped_at`/`last_updated`/`last_activity` updated; old status nested as a new `Previously:` line; file grew from 4285 to 4286+ lines (verified via `wc -l`, numstat `5 4`)
- `.planning/phases/79-documentation-corrections/79-01-SUMMARY.md` - this file

## Deviations from Plan

None - plan executed exactly as written. Both the pre-check for `docs/USAGE.md` (expected clean, confirmed clean — no owner edit, so the simpler plain-edit path applied) and the branch-(b) path for `docs/FEATURE_PARITY.md` (owner's edit still present) matched the plan's anticipated cases exactly.

## Follow-up Candidates (not built, noted for later)

- `examples/feature-showcase/README.md` row 29 still carries the same stale "separate, heavier" framing for the reflective-references construct. Out of scope for KREFLECT-04/05 (which only name `docs/USAGE.md` and `docs/FEATURE_PARITY.md`); worth a small follow-up correction whenever that example's README is next touched.
- The KFunctionN-parameter-type-unrepresentable edge case carried forward from Phase 78 (a `KFunctionN` whose own parameter type is itself unrepresentable is still refused, even though only the return type `R` survives the collapse) remains undocumented; not user-visible yet, so left as-is per Phase 78's own deferral note.

## Next Steps

v0.12 Kotlin Reflect Support's phase sequence is now complete (Phases 78-79, 5/5 requirements KREFLECT-01..05 Complete). Next: `/gsd:audit-milestone` (v0.12), then `/gsd:complete-milestone v0.12` if the audit passes. No milestone completion or archiving was attempted by this plan.

## Self-Check: PASSED

All created/modified files confirmed present on disk (`docs/USAGE.md`, `docs/FEATURE_PARITY.md`,
`.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`, this SUMMARY). All three task
commits confirmed in `git log` (`65be8f6c`, `ac536d5e`, `56fd3990`). Nothing missing.
