---
phase: 191-clean-gate-01-repo-hygiene-and-grep-gate
plan: 01
subsystem: repo-hygiene
tags: [inventory, worktrees, branches, tags, gitignore]
requirements-completed: [CLEAN-03]
key-files:
  created: [.planning/phases/191-clean-gate-01-repo-hygiene-and-grep-gate/191-INVENTORY.md]
completed: 2026-11-17
---

# Phase 191 Plan 01: Hygiene Inventory Summary

Read-only inventory of 51 worktrees, 235 local branches, 9 remote branches besides main/HEAD, 20 tags and every `.gitignore` pattern, each with a proposed action. Nothing was deleted or pruned.

This plan absorbs backlog Phase 999.5 (clean-up-local-worktrees); do not run both.

## Findings
- Counts differ strongly from the planning-time numbers (30 worktrees, 53 local branches): now 51 worktrees, 235 local branches.
- `git ls-files -ci --exclude-standard` is empty: no tracked-but-ignored files.
- `*/build/` is a redundant duplicate of `build/`; `.gate-worktrees/` is untracked and not ignored (the context note says ignored).
- Many worktrees are locked or dirty; see inventory for per-row action.

## Deviations from Plan
None. Merge detection also uses merged PR head names so squash-merged branches are recognised; branches whose local tip has extra commits are kept for user decision.

## Self-Check: PASSED
