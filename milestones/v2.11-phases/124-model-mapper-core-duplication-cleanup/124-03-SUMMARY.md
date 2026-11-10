---
phase: 124-model-mapper-core-duplication-cleanup
plan: 03
subsystem: model+mapper
tags: [gradle, junit5, worktree-gate, dedup, scope-guard]

requires:
  - phase: 124-01
    provides: "qualifiedName helper in kettle-util; 6 package/simple-name join sites routed through it (DEDUP-08)"
  - phase: 124-02
    provides: "ModuleMapping.kt's 6 facade.fullName reuses; Scala3JvmBackedMember sealed interface (DEDUP-07, DEDUP-03)"
provides:
  - "Two-detached-worktree before/after proof: kettle-model/kettle-tasty-emitter byte-identical, kettle-util/kettle-mapper allowed-addition-only"
  - "Scope guard: phase src diff = exactly the 8 declared files, zero foreign commits in range"
  - "5 downstream consumers (incl. kettle-compiler-plugin) compile clean on PHASE_HEAD"
  - "deferred-items.md: Scala3TypeRef.dottedName, KettleClassFileWriter.kt slash-path join, ModuleMapping.kt's 3 nullable-pkg sites"
  - "DEDUP-03, DEDUP-07, DEDUP-08 marked Complete in REQUIREMENTS.md"
affects: [125-scala3typeref-remodel, 129-milestone-closure]

tech-stack:
  added: []
  patterns: ["two-detached-worktree phase-wide before/after gate (reused from Phase 123)", "real-import-based downstream compile scope (grep imports, not Gradle project() strings)"]

key-files:
  created:
    - .planning/phases/124-model-mapper-core-duplication-cleanup/124-GATE-EVIDENCE.md
    - .planning/phases/124-model-mapper-core-duplication-cleanup/deferred-items.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Downstream compile scope re-derived from real imports (grep 'import dev.kettle.model.|import dev.kettle.mapper.') rather than trusted from planning time, confirming kettle-compiler-plugin is in scope despite declaring its dep through the kettlePluginMainDeps helper loop (no literal project(\":kettle-model\") string)"
  - "Carried 124-02's DEDUP-03 premise correction (jvmOwnerIsStatic: Boolean appears 3x, not 1x) into ROADMAP.md Success Criterion 1 verbatim, with the rejected shared-holder-type rationale"
  - "Rewrote STATE.md's status field and Current Position block for the phase closure instead of stacking another chain on top, per kettle-gsd-phase-workflow's closure guidance (dropped the Plan 01/02 intermediate paragraphs, now fully captured by 124-GATE-EVIDENCE.md and the two prior SUMMARYs)"

patterns-established:
  - "extract_cases.py: reusable per-testcase JUnit XML -> classname|name|PASS/FAIL/SKIP TSV extractor for future closing gates"

requirements-completed: [DEDUP-03, DEDUP-07, DEDUP-08]

duration: 45min
completed: 2026-11-05
---

# Phase 124 Plan 03: Closing Gate — Two-Worktree Before/After Proof Summary

**Two-detached-worktree before/after gate across 4 modules (1,318 total testcases: 9/138/440/731 on base, 13/138/445/731 on head) shows byte-identical or allowed-addition-only PASS/FAIL/SKIP outcomes on every module, plus all 5 downstream consumers compiling clean, clearing DEDUP-03/07/08 for closure.**

## Performance

- **Duration:** 45 min
- **Started:** 2026-11-05 (immediately after 124-02 landed)
- **Completed:** 2026-11-05
- **Tasks:** 2
- **Files modified:** 5 (2 created evidence/deferred files, 3 modified bookkeeping files)

## Accomplishments
- Proved zero behavior change for the whole phase: `kettle-model` (138 tests) and `kettle-tasty-emitter`
  (731 tests) byte-identical per-testcase between PHASE_BASE (`d2a0b546`) and PHASE_HEAD (`ecae8e75`);
  `kettle-util` (+4 `QualifiedNameTest`) and `kettle-mapper` (+5 exact-name pin tests) differ only by the
  disclosed pure additions from Plans 01/02, every one `PASS`, zero removed/changed outcomes.
- Scope guard resolved cleanly on the first try: the phase's own `src` diff touches exactly its 8
  declared files, zero extras, zero foreign commits in the `PHASE_BASE..PHASE_HEAD` range.
- Re-derived the downstream compile-only scope from real imports rather than trusting the plan's
  planning-time list blindly — confirmed all 5 (`kettle-compiler-plugin`, `kettle-consumer`,
  `kettle-gradle-plugin`, `kettle-metadata-frontend`, `kettle-testkit`) compile clean (main + test) on
  PHASE_HEAD, including `kettle-compiler-plugin` which declares its `kettle-model`/`kettle-mapper`
  dependency through a helper loop with no literal `project(":kettle-model")` string.
- Re-ran all three ROADMAP success-criterion greps (C1 `jvmOwnerIsStatic`, C2 `ModuleMapping.kt`
  re-derivation, C3 `qualifiedName` join helper) against PHASE_HEAD content via `git show`, not the dirty
  working tree — all three matched the expected values from the plan's own step 8 exactly, including
  DEDUP-03's corrected count of 3 (not 1).
- Recorded 3 out-of-scope join/qualified-name sites in `deferred-items.md`, plus the rejected
  shared-holder-type alternative for `jvmOwnerIsStatic` already named in `124-02-SUMMARY.md`.
- Closed DEDUP-03, DEDUP-07, DEDUP-08 in `REQUIREMENTS.md` against the passing gate, with DEDUP-03's
  premise correction stated inline exactly as `124-02-SUMMARY.md` recorded it.
- Corrected ROADMAP Phase 124 Success Criterion 1's "declared exactly once" wording with the dated
  premise-correction sentence, closed the phase (3/3 plans, Progress row, phase checklist line), and
  rewrote STATE.md's `status` frontmatter field and `## Current Position` body for the closure instead of
  stacking another "Previously:" paragraph on top of Plan 02's.

## Task Commits

Each task was committed atomically:

1. **Task 1: Two-worktree before/after gate, downstream compile, criterion greps, scope guard** - `a8d57fc5` (docs)
2. **Task 2: Record deferred items, correct ROADMAP criterion 1, close DEDUP-03/07/08** - `c3fff82b` (docs)

**Plan metadata/STATE.md:** `5f849cf1` (docs)

_Note: no code changes in this plan — all three commits are planning/evidence bookkeeping, per the plan's
own `type="auto"` docs-only task design._

## Files Created/Modified
- `.planning/phases/124-model-mapper-core-duplication-cleanup/124-GATE-EVIDENCE.md` - full gate evidence:
  SHAs, pre-flight, scope guard, cache check, per-module table (base/head BUILD + test counts), head-only
  addition disclosures, downstream compile table, C1/C2/C3 criterion greps, DEDUP-03 premise correction,
  DEDUP-07 reachability re-confirmation, foreign-dirty disclosure, verdict
- `.planning/phases/124-model-mapper-core-duplication-cleanup/deferred-items.md` - `Scala3TypeRef.dottedName`,
  `KettleClassFileWriter.kt`'s slash-path join, and `ModuleMapping.kt`'s 3 remaining nullable-`pkg` sites,
  with the reachability/precondition reasoning for each
- `.planning/REQUIREMENTS.md` - DEDUP-03/07/08 checkboxes and traceability-table rows flipped to
  `[x]`/`Complete`; DEDUP-03's entry gained the "Closed as" sentence
- `.planning/ROADMAP.md` - Phase 124 Success Criterion 1 gained the dated premise-correction sentence;
  124-03-PLAN.md line ticked `[x]` with a CLOSED summary paragraph; Phase 124 checklist line and Progress
  row (3/3, Complete, 2026-11-05)
- `.planning/STATE.md` - `status` frontmatter field and `## Current Position` body rewritten for the
  phase's closure (replacing the stacked Plan 01/02 paragraphs with one closure paragraph pointing to
  `124-GATE-EVIDENCE.md`/`deferred-items.md`/this SUMMARY)

## Decisions Made
- **Downstream scope re-derivation:** rather than trust the plan's planning-time downstream-module list,
  re-ran `grep -rl 'import dev\.kettle\.model\.\|import dev\.kettle\.mapper\.' */src/main/kotlin
  */src/test/kotlin` and confirmed it produced exactly the same 5 modules (plus the 3 gate modules
  themselves) — `kettle-compiler-plugin` included, matching the plan's explicit warning that its
  dependency is declared through a helper loop with no literal `project(":kettle-model")` string.
- **Parallel worktree execution:** the cache-sharing check (`grep -rln "DerivedJarCache|defaultCacheRoot"`
  across the 4 gate modules) returned zero hits, so both trees' module sequences ran in parallel rather
  than serialized, consistent with the skill's stated rule for the no-hit case.
- **STATE.md closure rewrite, not another stack:** per `kettle-gsd-phase-workflow`'s explicit "rewrite
  the Current Position block for the new phase instead of stacking another chain on top" guidance, the
  Plan 01 and Plan 02 paragraphs (in both the `status:` frontmatter field and the `## Current Position`
  body) were replaced by one closure paragraph rather than demoted-and-kept. This dropped the file from
  8,126 to 8,091 lines net. The much older, already-stale pre-v2.11 history further down both blocks (and
  the abandoned "Session Continuity" log, untouched since 2026-10-24) was left alone, matching recent
  plans' own precedent of not touching it.

## Deviations from Plan

None - plan executed exactly as written. Both gate pass bars (identical for `kettle-model`/
`kettle-tasty-emitter`, allowed-addition-only for `kettle-util`/`kettle-mapper`) held on the first run; no
foreign commit was found inside `PHASE_BASE..PHASE_HEAD`; no downstream compile failed, so the base-tree
fallback comparison in the plan's step 5 was never needed.

## Issues Encountered

The `Edit` tool's exact-string match failed twice against text freshly read from `STATE.md` (both the
frontmatter `status:` field and the `## Current Position` body), with no visible byte-level difference
found on inspection (`od -c` showed plain ASCII, no stray whitespace). Switched to a precise line-range
Python rewrite (reading the file, slicing the exact 0-indexed line range, writing back) for both edits,
verified by re-reading the result. No data was lost — `git diff --stat` confirmed only the intended lines
changed, and the file's line count dropped by exactly the expected net amount (-35).

Discovered mid-gate that `.planning/STATE.md`'s frontmatter is not valid YAML (a `yaml.safe_load` parse
of the frontmatter block raised `ScannerError: mapping values are not allowed here`), confirming the
project's own documented experience that `gsd-tools`' write subcommands cannot reliably parse this file.
This did not block the hand-edit (which worked at the line level, not via a YAML parser) but is recorded
here as a fact re-confirmed this session, consistent with `kettle-gsd-phase-workflow`'s standing warning.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

ROADMAP Phase 124 is now fully closed: all 3 plans complete, all 4 success criteria evidenced (criterion 1
as corrected: the contract+KDoc declared once on `Scala3JvmBackedMember`, 2 KDoc-less overrides required
by Kotlin), DEDUP-03/07/08 all `Complete` in `REQUIREMENTS.md`. Phase 125 (Scala3TypeRef Sealed-Hierarchy
Remodel) depends on this phase and is next — its own ROADMAP section already notes it "lands on the
already-deduplicated `Scala3Tree.kt` field declaration and join-logic helper rather than reconciling two
concurrent edits to the same declaration," which this phase's closure now makes true. The 3 deferred
join/qualified-name sites remain open, not silently dropped, tracked in `deferred-items.md`; none block
Phase 125. The same broader foreign-dirty footprint Plans 01/02 disclosed (a separate, actively-running
session's ASM-wrapper migration) is still present and untouched (`git status --short` count unchanged at
48 throughout this plan's execution).

---
*Phase: 124-model-mapper-core-duplication-cleanup*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: .planning/phases/124-model-mapper-core-duplication-cleanup/124-GATE-EVIDENCE.md
- FOUND: .planning/phases/124-model-mapper-core-duplication-cleanup/deferred-items.md
- FOUND: .planning/phases/124-model-mapper-core-duplication-cleanup/124-03-SUMMARY.md
- FOUND commit: a8d57fc5 (Task 1)
- FOUND commit: c3fff82b (Task 2)
- FOUND commit: 5f849cf1 (STATE.md)
