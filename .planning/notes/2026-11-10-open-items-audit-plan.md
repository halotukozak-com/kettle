# Plan: audit of all unclosed phases, fixes and actions (written 2026-11-10)

Goal: one verified picture of everything that is still open, half-closed or silently skipped in v2.12,
and a decision list for the user. The audit is READ-ONLY: auditors write reports, tick nothing, edit no
requirement, roadmap or state file; the orchestrator reconciles. No local test runs (CI only).

Facts at planning time (gsd-sdk stats / validate.health / git):
- ROADMAP unticked phases: 136, 140, 142, 143, 144, 145, 146, 147. 136 and 141 are "Executed": all plans have
  a SUMMARY but no VERIFICATION.md (141 is ticked in ROADMAP, 136 is not).
- Missing VALIDATION.md: 141, 142, 143, 145, 147 (W009 for 141 and 143).
- REQUIREMENTS `[ ]` items: COMMUNITY2-04/05/07/08, DEDUP-09/10 (PARTIAL), DEDUP-11, TESTUTIL-02/03,
  SCALA-NIGHTLY-01, TESTFMT-01, CI-PAR-01, FIXTURE-02b, FIXTURE-03.
- Local clutter: 6 stashes, 9 local branches besides master (worktree-agent-*, cleanup-fork-reconciled,
  result-fix, wip/main-tree-dirty-2026-11-10), 3 old scratchpad worktrees.
- Stale kt19/kt20/kt21 ledger entries for the deleted ContextParameterAcceptanceTest (140-10 reports them).
- IDE lint swept only 5 modules' src/main; 3 files unmeasured (timeouts).

## Track A: phase closure (auditor 1, gsd-verifier style, read-only)
1. 136: run the verifier checklist (goal, DEDUP-09/10 PARTIAL scope, assertThrows util) against ROADMAP criteria; produce
   136-VERIFICATION.md-style report (written to .planning/audit/A-136.md, not into the phase dir).
2. 141: same for COMMENT-02 (ticked but unverified); confirm comment-citation count claims with grep only.
3. 140 / 142 / 143 / 145 / 147: status table: plans vs summaries vs ticks vs gates; list what blocks each; for 143 name the
   blocked plans (05, 10-24) and the exact blocker.
4. For each phase: is a VALIDATION.md required (RESEARCH has a Validation Architecture) and is it present.
Output: .planning/audit/A-phases.md with one row per phase: state, evidence, missing artifact, recommended action.

## Track B: requirements ledger (auditor 2)
1. For every `[ ]` requirement: open for a real reason (which phase closes it) / bookkeeping gap / orphaned.
2. Cross-check REQUIREMENTS checkboxes against the traceability table, coverage counts (25 total) and ROADMAP phase
   requirement lines; list every mismatch.
3. COMMUNITY2-04 (bookkeeping, user ticks), COMMUNITY2-05/07/08 (measured PARTIAL, stay unticked by user decision).
4. DEDUP-09/10 PARTIAL: which exact sites remain, which phase owns them (142 plans or none).
Output: .planning/audit/B-requirements.md.

## Track C: skipped and disabled work in code and tests (auditor 3)
1. grep counts and list: @Disabled / assumeTrue skips with reasons, skipKotlinLines entries, kotlin-line-exclusions ledgers
   (stale entries), EXPECTED-FAIL / TODO / FIXME / "deferred" markers in src and test sources.
2. BACKLOG.md sections A-G reconciled against ROADMAP/REQUIREMENTS/phase CLOSE-NOTES: mark done / still open / duplicated.
3. IDE lint continuation (single-file retries for unmeasured files): remaining modules gradle-plugin, consumer,
   compiler-plugin, testkit, runtime, src/test of all modules; collect only: unused symbols/imports, can-be-private,
   Duplicated code fragment, unresolved KDoc links; ignore false ERRORs from Scala-dependent modules.
Output: .planning/audit/C-skipped-and-lint.md (ranked list, each item with file:line and suggested owner phase).

## Track D: repo hygiene (orchestrator, with user consent for deletions)
1. Stashes: for each of the 6, show diffstat and base; classify keep / drop / convert-to-branch. Nothing dropped without consent.
2. Local branches and worktrees: merged into master? ahead-only commits? propose delete list.
3. wip/main-tree-dirty-2026-11-10: split into semantic pieces (ScalaVersion rename, AssertThrows, ClassFacts) vs IDE formatting.
4. gsd-sdk validate.health re-run; W009 fix list.
Output: .planning/audit/D-hygiene.md (commands NOT executed, only proposed).

## Track E: CI and tooling follow-ups
branch protection naming after the 147-01 split; real ktlint wiring (no Gradle task exists today); Node 20 deprecation
warnings in actions; 147-02/03; gate evidence 147-01 (after the first complete split run).

## Execution
- Wave 1 (parallel, 3 Sonnet read-only agents): Track A, B, C. No Gradle, no pushes, commit only their own report files under
  `.planning/audit/` with explicit pathspec.
- Wave 2 (orchestrator): Track D and E from facts, consolidate into `.planning/audit/SUMMARY.md` with a decision table:
  item / evidence / recommendation / needs user (Y/N).
- Gate: SUMMARY.md has zero rows without a recommendation; user reviews the Y rows; only then ticks, deletions and phase
  closures are performed (each as its own commit).
- Time: wave 1 about 20-40 min; it does not conflict with running Phase 140 plans (separate files).

## Non-goals
No requirement is ticked by the audit; no stash or branch is deleted by it; no code change except where the user
approves a listed fix afterwards.
