---
phase: 74-ground-truth-spike-kotlin-version-compatibility
plan: 01
subsystem: testing
tags: [kotlin, kotlin-compiler, ir, kctfork, gradle, kspike, kotlin-version-matrix]

# Dependency graph
requires: []
provides:
  - "Real, measured compile outcomes for kettle-compiler-plugin/src/main against org.jetbrains.kotlin:kotlin-compiler 1.9.25 and 2.0.21 (KGP held at the repo's own 2.4.0 pin), isolating compiler-internal IR API compatibility from KGP/Gradle compatibility"
  - "A re-runnable measurement-only Gradle init script (kspike-force.init.gradle) that forces kettle-compiler-plugin's own classpaths onto a target compiler/kctfork coordinate"
  - "Every compile error from the 2.0.21 (55 errors) and 1.9.25 (73 errors) runs recorded verbatim and classified by compiler-API symbol"
  - "Two javap-verified, real compat patches (74-01-compat-2.0.21.patch: 2 files/16 lines/10 call sites; 74-01-compat-1.9.25.patch: 3 files/18 lines/12 call sites), both independently reaching a green compile"
  - "A measured single-source-viability answer: KSPIKE01-SINGLE-SOURCE-VIABLE: no -- the 1.9.25-patched source compiles clean on 2.0.21 but fails with 27 real errors on the unforced 2.4.0 baseline"
affects: [75-ground-truth-spike-kgp-lockstep-and-runtime-correctness, 76-kotlin-version-matrix-implementation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Gradle init-script dependency-force pattern (eachDependency + useVersion) scoped to one subproject's named configurations, to isolate a compiler-coordinate axis from KGP/Gradle without touching -PkotlinVersion"
    - "javap-against-real-cached-jar verification before writing any compatibility patch, never guessing accessor mappings from memory"

key-files:
  created:
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/kspike-force.init.gradle
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-01-compiler-api-compile.txt
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-01-compat-1.9.25.patch
    - .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-01-compat-2.0.21.patch
  modified: []

key-decisions:
  - "Used a dedicated detached git worktree for every ./gradlew invocation and every compat-patch edit, so the real checkout's kettle-compiler-plugin/src/main was never touched (verified via git status --porcelain after every task)"
  - "Verified every accessor mapping with javap against the real cached kotlin-compiler jars (1.9.25/2.0.21/2.4.0) before writing any patch line, rather than reasoning from memory or docs"
  - "Chose the 1.9.25 patch (the superset) as the single candidate for the single-source probe, per the plan's own fallback order"

patterns-established:
  - "KSPIKE01-* machine-readable evidence-line convention for ground-truth spike plans, re-appendable across tasks within the same plan"

requirements-completed: [KSPIKE-01]

# Metrics
duration: ~25min
completed: 2026-10-08
---

# Phase 74 Plan 01: Compiler-API Compatibility Spike (kotlin-compiler 1.9.25/2.0.21 vs. KGP 2.4.0) Summary

**Real `./gradlew` compiles prove `kettle-compiler-plugin/src/main` genuinely breaks on both `kotlin-compiler` 1.9.25 (73 errors) and 2.0.21 (55 errors) against the repo's KGP 2.4.0 pin, but each is a small, javap-verified, fully reversible accessor rewrite (10-12 call sites) -- and no single patched source serves all three lines, because the pre-unification `IrFunction` accessors are genuinely removed (not deprecated) on 2.4.0.**

## Performance

- **Duration:** ~25 min
- **Completed:** 2026-10-08
- **Tasks:** 2/2 completed
- **Files modified:** 4 created (evidence only; zero files under any module's `src/` or any build file touched in the real checkout)

## Accomplishments

- Measured, with real compiles in a dedicated detached worktree, that `kettle-compiler-plugin/src/main`'s unmodified sources compile clean against the baseline `kotlin-compiler:2.4.0` but FAIL against both `2.0.21` (55 `e:` errors) and `1.9.25` (73 `e:` errors), confirming PITFALLS.md Pitfall 1's `IrFunction.parameters`/`IrParameterKind` (KT-68003) prediction as the dominant cause, plus two more shared breaks (`isNullable`'s import path, `'pluginId' overrides nothing'`) and two 1.9.25-only breaks (`UnsafeDuringIrConstructionAPI` does not exist as a class before 2.0.21; `MESSAGE_COLLECTOR_KEY` lives on `CLIConfigurationKeys` on 1.9.25 vs. `CommonConfigurationKeys` from 2.0.21 onward).
- Every error verbatim, with file:line and symbol classification, recorded in `evidence/74-01-compiler-api-compile.txt`.
- Built and verified two real, minimal compat patches (not reasoned, but javap-against-real-jar verified and recompiled to green): 2.0.21 needs 2 files / 16 lines (10 call sites); 1.9.25 needs 3 files / 18 lines (12 call sites, a strict superset of the 2.0.21 patch).
- Measured the single-source question directly: the 1.9.25-patched source compiles clean on 2.0.21 too (warnings only), but FAILS with 27 real `e:` errors on the unforced 2.4.0 baseline, because `valueParameters`/`extensionReceiverParameter`/`contextReceiverParametersCount` are genuinely absent from 2.4.0's `IrFunction` (confirmed by `javap` on the real jar's constant pool, not a deprecated bridge), `pluginId` flips which side needs `override`, and `MESSAGE_COLLECTOR_KEY`'s deprecation escalates to `DeprecationLevel.ERROR` by 2.4.0. `KSPIKE01-SINGLE-SOURCE-VIABLE: no` — Phase 76 needs a real per-major-version source split for these three symbol families, not a single compatibility shim.

## Task Commits

Each task was committed atomically:

1. **Task 1: Write the measurement init script and compile kettle-compiler-plugin's src/main against kotlin-compiler 2.4.0 (baseline), 2.0.21, 1.9.25** - `c579ee43` (docs)
2. **Task 2: Measure the size of the source delta via throwaway compat patches, and whether one old-API source serves all three lines** - `f2668a80` (docs)

_No TDD tasks in this plan (pure measurement/evidence plan, type="auto" both tasks)._

## Files Created/Modified

- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/kspike-force.init.gradle` - Measurement-only Gradle init script forcing kettle-compiler-plugin's `compileClasspath`/`testCompileClasspath`/`testRuntimeClasspath` onto a target `kotlin-compiler`/`kctfork` coordinate pair
- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-01-compiler-api-compile.txt` - Full transcript: setup, classpath proof, all three compile runs (verbatim `e:` lines), error classification table, both compat-patch narratives (javap findings + diffstat), the single-source probe, interpretation, and the full `KSPIKE01-*` machine-readable block
- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-01-compat-2.0.21.patch` - Real `git diff` of the 2.0.21 compat rewrite (2 files, 16 insertions, 17 deletions), scoped entirely to `kettle-compiler-plugin/src/main/`
- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-01-compat-1.9.25.patch` - Real `git diff` of the 1.9.25 compat rewrite (3 files, 18 insertions, 28 deletions), scoped entirely to `kettle-compiler-plugin/src/main/`

No files under `kettle-compiler-plugin/src/`, any other module's `src/`, or any build file were modified in the REAL checkout — every edit happened in a scratch detached worktree (`${TMPDIR}/kettle-kspike-74-01`), reset with `git checkout -- .` between rounds and removed with `git worktree remove --force` at the end. Confirmed via `git status --porcelain -- kettle-compiler-plugin/` on the real checkout after every task.

## Decisions Made

- Verified every old/new accessor mapping against the real cached `kotlin-compiler-{1.9.25,2.0.21,2.4.0}.jar` with `javap` (and, for class-existence questions, `unzip -l`/constant-pool string search) before writing a single patch line — several of the plan's own suggested mappings turned out to need correction once measured for real (see Issues Encountered).
- Used a dedicated detached worktree for all `./gradlew` and patch-editing work, never touching the main checkout, per the plan's isolation design and this project's documented parallel-wave git-index/build-directory race hazards.
- For the single-source probe, used the 1.9.25 patch (the strict superset of the 2.0.21 patch) as the single candidate, per the plan's own stated fallback order.

## Deviations from Plan

**None — plan executed exactly as written.** No Rule 1-4 auto-fixes were needed; this was a pure measurement plan and every corrective action it describes (the two compat patches) was already an explicit, in-scope plan deliverable, not an unplanned deviation.

## Issues Encountered

- An earlier internal draft of this plan's own evidence narrative speculated at Task-2 content (the compat-patch mappings, diffstats, and single-source outcome) before the actual patch/compile work was performed. This was caught before committing: the speculative content was removed, Task 1 was committed on its own with only real measured data, and Task 2's patches were then built, javap-verified, and recompiled for real — producing several corrections versus the original guess (notably: `isNullable`'s real alternate import path is `org.jetbrains.kotlin.ir.types.isNullable`, not an "already not broken" non-issue; `MESSAGE_COLLECTOR_KEY`'s real 1.9.25 home is `org.jetbrains.kotlin.cli.common.CLIConfigurationKeys`, not a `CompilerConfiguration`-qualified form; and the pre-unification `IrFunction` accessors are measured to be genuinely ABSENT on 2.4.0, not merely deprecated-but-present). The final committed evidence file reflects only the real, re-verified measurements.
- Two Gradle daemon builds in this session ran concurrently with plan 74-02's own sibling work in the same repo (same wave); both plans' commits landed cleanly with explicit pathspecs and `git show --stat` confirmed no cross-contamination.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Plan 74-02 (module-graph lockstep under KGP 1.9.25/2.0.21) already completed in parallel during this session (`056364ec`, `f771685c`) — both halves of the KSPIKE-01 ground-truth measurement (compiler-API isolation here; KGP/Gradle lockstep there) are now available for plan 74-05's `74-VERDICT.md` synthesis.
- This plan's own measured single-source answer (`no`) is a direct, concrete input for Phase 76's scoping: a real per-Kotlin-major source split (or targeted `expect`/shim layer) is needed for at minimum the `parameters`/`IrParameterKind` family, the `pluginId` override modifier, and the `MESSAGE_COLLECTOR_KEY` qualifier — not a single compatibility shim.
- No blockers. `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` were deliberately left untouched by this plan (plan 74-05's own job per the plan's explicit scope note), aside from the bookkeeping this executor performs below.

---
*Phase: 74-ground-truth-spike-kotlin-version-compatibility*
*Completed: 2026-10-08*

## Self-Check: PASSED

All 4 evidence files + this SUMMARY.md confirmed present via `[ -f ... ]`; both task commits (`c579ee43`,
`f2668a80`) confirmed present via `git log --oneline --all`.
