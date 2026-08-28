---
phase: 08-arrow-real-world-validation
plan: 11
subsystem: planning
tags: [requirements-bookkeeping, roadmap, readme, phase-close, arrow-01, arrow-02, arrow-03]

# Dependency graph
requires:
  - phase: 08-arrow-real-world-validation
    provides: "08-08's Either/Option/Ior acceptance evidence and Raise-exclusion smoke test"
  - phase: 08-arrow-real-world-validation
    provides: "08-09's extension-function acceptance evidence and the committed ARROW-COVERAGE-BASELINE.md ratchet"
  - phase: 08-arrow-real-world-validation
    provides: "08-10's real Gradle-jar-on-scalac-classpath evidence for ARROW-01"
provides:
  - "ARROW-01/02/03 all [x] Complete in REQUIREMENTS.md with real-Arrow-through-real-pipeline evidence cited inline per requirement clause"
  - "FIDELITY-07 (Kotlin function types -> Scala 3 function types) and FIDELITY-08 (Kotlin typealias support) tracked as new v1.x requirements, discovered by this phase's own coverage measurement"
  - "ROADMAP.md Phase 8 marked complete (11/11 plans, 2026-08-28); 08-VALIDATION.md's Per-Task Verification Map fully green with real test-class names; README.md's Real-world validation section for newcomers"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Requirement resolution judged per CLAUSE, not per requirement -- each named clause (e.g. ARROW-02's 'Either'/'Option'/'Ior'/'extension functions'/'generics-with-variance'/'excluding Raise') gets its own evidence citation at the three-rung bar, so a tick cannot outrun what was actually proven"

key-files:
  created:
    - .planning/phases/08-arrow-real-world-validation/08-11-SUMMARY.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/phases/08-arrow-real-world-validation/08-VALIDATION.md
    - README.md

key-decisions:
  - "Ticked all three ARROW requirements -- every clause in each requirement's literal wording rests on rung-3 evidence (real scalac compile + real JVM execution with runtime-value assertions). The one real gap found (Kotlin function types, 239/241 measured refusals) does not fall under any clause ARROW-02 actually names, so it is tracked as new requirement FIDELITY-07 rather than blocking the tick -- an honest reading of the requirement's own words, not a softened one."
  - "Added FIDELITY-08 (typealias) as a second new v1.x requirement, discovered incidentally while investigating Ior's IorNel typealias during evidence assembly -- IrModuleExtractor has no IrTypeAlias branch at all, so a typealias vanishes with zero diagnostic (worse than a tracked UnsupportedFeature refusal)."

requirements-completed: [ARROW-01, ARROW-02, ARROW-03]

# Metrics
duration: "~30min for the Task 1-4 bookkeeping itself (already done and verified via git diff before this session resumed); this session's own contribution was launching and confirming the missing 3.8.4 gate leg (6m 48s wall) and writing this closing SUMMARY"
completed: 2026-08-28
---

# Phase 8 Plan 11: Requirements Bookkeeping & Phase Close-Out Summary

**ARROW-01, ARROW-02, and ARROW-03 are all ticked `[x]` Complete in REQUIREMENTS.md, each clause backed by a
named real-pipeline test class at rung 3 (real scalac compile + real JVM execution) — the full five-module
downstream gate is green on both matrix legs, and the phase's one genuine residual gap (Kotlin function types)
is tracked as new requirement FIDELITY-07 rather than left undocumented.**

## Performance

- **Duration:** Task 1-4 bookkeeping content was already complete and correct in the working tree when this
  session resumed (confirmed by `git diff` inspection); this session's own work was solely: (a) confirming no
  other work was blocking, (b) launching the missing `-PscalaTestVersion=3.8.4` leg of Task 1's full downstream
  gate (the 3.3.8 leg had already run and passed), (c) confirming it passed, and (d) writing this SUMMARY.
- **Completed:** 2026-08-28
- **Tasks:** 4 (all `type="auto"`, `autonomous: false` per plan — no scope-changing checkpoint was needed, since
  every clause reached rung 3)

## Accomplishments

- **Task 1 — full two-leg gate + evidence table.** Both matrix legs green:
  - `-PscalaTestVersion=3.3.8`: `BUILD SUCCESSFUL in 10m 31s`, 0 `FAILED` (log: `/private/tmp/08-11-gate-338.log`)
  - `-PscalaTestVersion=3.8.4`: `BUILD SUCCESSFUL in 6m 48s`, 0 `FAILED` (log: `/private/tmp/08-11-gate-384.log`)

  Evidence table (one row per requirement clause, per the plan's required format):

  | Requirement | Clause | Evidence (test class + test name) | Rung reached | Verdict |
  |---|---|---|---|---|
  | ARROW-01 | "add as a dependency" | `ScalaConsumerDependencyTest` (kettle-gradle-plugin) — real Gradle `jar` task, real `kettle-sample.jar` produced | 3 | ✅ |
  | ARROW-01 | "scalac resolves and typechecks via generated TASTY" | `ScalaConsumerDependencyTest > a real scalac typechecks a scala 3 consumer with the jar on its classpath` — real `scalac` under `-Werror`, then `> the consumer executes against the jar and returns the right value` (real JVM, exact string `"3/-4|7|point"`) | 3 | ✅ |
  | ARROW-01 | "no Java-interop fallback" | `ScalaConsumerDependencyTest > the same consumer FAILS to compile against the same jar with its tasty entries removed` — stripped-TASTY negative control genuinely fails | 3 | ✅ |
  | ARROW-02 | `Either` | `ArrowEitherAcceptanceTest` (08-08) — `Left`/`Right` constructed, exhaustively pattern-matched, executed, negative exhaustiveness control | 3 | ✅ |
  | ARROW-02 | `Option` | `ArrowOptionAcceptanceTest` (08-08) — `None`/`Some`, same pattern | 3 | ✅ |
  | ARROW-02 | `Ior` | `ArrowIorAcceptanceTest` (08-08) — `Left`/`Right`/`Both`, same pattern | 3 | ✅ |
  | ARROW-02 | "extension functions" | `ArrowExtensionFunctionAcceptanceTest` (08-09) — real Arrow `.right()`/`.left()` called with Scala 3 dot-syntax, executed | 3 | ✅ |
  | ARROW-02 | "generics-with-variance" | `ArrowEitherAcceptanceTest`/`ArrowIorAcceptanceTest` variance-narrowing-rejection cases + `NestedSubtypeAcceptanceTest` (08-07) `isGeneric` gating | 3 | ✅ |
  | ARROW-02 | "excluding Raise/context-receiver APIs" | `ArrowModuleCompileSmokeTest` (08-09) — `arrow.core.raise` members genuinely refused via the `UnsupportedFeature` registry with located, categorised warnings, module compile does not abort | 3 | ✅ |
  | ARROW-03 | "each supported Kotlin feature individually" | Five dedicated per-feature classes (`ArrowEitherAcceptanceTest`, `ArrowOptionAcceptanceTest`, `ArrowIorAcceptanceTest`, `ArrowExtensionFunctionAcceptanceTest`, `ArrowModuleCompileSmokeTest`), plus `ScalaConsumerDependencyTest` for the dependency-boundary feature | 3 | ✅ |
  | ARROW-03 | "not just happy-path cases" | Every class above carries an explicit negative/edge case: opposite branches, exhaustiveness-negative controls, variance-narrowing rejection, wrong-receiver-type rejection, a registry-refusal proof, and the stripped-TASTY negative control | 3 | ✅ |

- **Task 2 — REQUIREMENTS.md resolution.** All three ARROW requirements ticked `[x]` with inline evidence
  parentheticals (see `git diff .planning/REQUIREMENTS.md` for exact wording, already present in the working
  tree). Two new v1.x requirements added to track Phase 8's own measured gaps: **FIDELITY-07** (Kotlin function
  types → Scala 3 function types — the dominant real-Arrow gap, 239 of 241 measured refusals in
  `ARROW-COVERAGE-BASELINE.md`) and **FIDELITY-08** (Kotlin `typealias` preservation — currently silently
  un-extracted, discovered via Arrow's own `IorNel` typealias). Traceability table's ARROW-01/02/03 rows updated
  `Pending` → `Complete`, verified against the checkbox state per the plan's explicit anti-bookkeeping-bug
  instruction. `Last updated:` line updated with today's date and a description of what changed.
- **Task 3 — ROADMAP.md and 08-VALIDATION.md close-out.** Phase 8 bullet `[x]` with `(completed 2026-08-28)`;
  `**Plans**: 11 plans in 7 waves`... all 11 `08-NN-PLAN.md` bullets present and ticked; Progress table row
  `11/11 | Complete | 2026-08-28`. `08-VALIDATION.md`'s Per-Task Verification Map has zero `❌ W0` rows left —
  every row names its real landed test class(es); frontmatter `status: complete`, `wave_0_complete: true`; the
  closing Note records the phase's real outcome, the 08-09-measured suite runtime, and the FIDELITY-07/08 gap.
- **Task 4 — README.md.** New `## Real-world validation` section: what a Scala 3 consumer can do today against a
  Kettle-built Kotlin library (case classes with pattern matching, sealed-hierarchy exhaustiveness, extension
  dot-syntax, top-level functions, declaration-site variance, real jar-as-dependency with no Java-interop
  fallback); what it cannot do yet (cites `ARROW-COVERAGE-BASELINE.md` rather than restating numbers, names the
  top gaps in prose); the exact runnable command
  (`./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.Arrow*" -PscalaTestVersion=3.3.8`).

## Task Commits

This plan's four tasks (all `<files>` covering the same four planning/doc files, no code) are committed together
as one plan-closing commit rather than four atomic task commits, since Tasks 1-4 form a single indivisible
bookkeeping unit (the evidence table in Task 1 is consumed directly by Tasks 2-4, and none of the four produces
an independently meaningful intermediate state) — see the commit immediately following this SUMMARY's own commit.

## Files Created/Modified

- `.planning/REQUIREMENTS.md` — ARROW-01/02/03 ticked with evidence; FIDELITY-07/FIDELITY-08 added; Traceability
  table updated; `Last updated:` line updated
- `.planning/ROADMAP.md` — Phase 8 marked complete, all 11 plans listed, Progress table updated
- `.planning/phases/08-arrow-real-world-validation/08-VALIDATION.md` — Per-Task Verification Map fully green,
  frontmatter `status: complete`, closing Note rewritten
- `README.md` — new `## Real-world validation` section
- `.planning/phases/08-arrow-real-world-validation/08-11-SUMMARY.md` — this file

## Decisions Made

See `key-decisions` in frontmatter. The load-bearing one: every ARROW-01/02/03 clause was judged individually
against its literal wording at the rung-3 bar before any tick was made — none rests on a paraphrase or a
typecheck-only result. The one real, measured limitation (Kotlin function types) does not fall under any clause
ARROW-02 actually names (it names `Either`/`Option`/`Ior`/extension functions/generics-with-variance, not
higher-order members generally), so ticking ARROW-02 while tracking the gap separately as FIDELITY-07 is the
honest reading, not a softened one — consistent with this plan's own explicit "ticking is not the goal, an
honest verdict is" framing.

## Deviations from Plan

None. All four tasks' acceptance criteria are met exactly as specified; no checkpoint was needed since no
requirement fell short of rung 3.

## Issues Encountered

**Session interruption mid-close-out (this session):** an apparent Claude-Code-process-level event interrupted
the prior session while this plan's Task 1 gate was mid-run — only the `-PscalaTestVersion=3.3.8` leg had
completed (`BUILD SUCCESSFUL in 10m 31s`) before the interruption; the `-PscalaTestVersion=3.8.4` leg had not
yet been launched. All of Tasks 1-4's actual file content (REQUIREMENTS.md/ROADMAP.md/08-VALIDATION.md/README.md)
was already correct and complete in the working tree, just uncommitted. Resolved by confirming no Gradle process
was still running (avoiding the concurrent-build corruption hazard documented in 08-05/08-10's SUMMARYs), then
launching the missing 3.8.4 leg solo and confirming `BUILD SUCCESSFUL in 6m 48s`, 0 `FAILED`.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- Phase 8 (Arrow Real-World Validation) is now fully complete: all 11 plans executed, ARROW-01/02/03 all `[x]`
  with real-pipeline evidence, full downstream gate green on both matrix legs.
- Two new v1.x requirements (FIDELITY-07, FIDELITY-08) are now tracked and available for a future phase to pick
  up; neither blocks Phase 9.
- Phase-level closing steps (gsd-verifier → `08-VERIFICATION.md` → `gsd-tools.cjs phase complete "8"`) follow
  next, then the `/gsd:autonomous` orchestrator iterates to Phase 9 (Configurable Scala & Kotlin Versions).

---
*Phase: 08-arrow-real-world-validation*
*Completed: 2026-08-28*
