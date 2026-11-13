# Phase 157 Inventory (2026-11-13)

Open PRs: none (`gh pr list --state open` = []).
Remote branches on GitHub now: master, measure-145, rename/halotukozak. The 23 renovate/master-* branches and ci/self-hosted-runner-hardening no longer exist on origin (pruned by fetch); nothing to delete there.

## Remote refs and tags

| Ref | State | Proposed disposition |
|---|---|---|
| origin/master | merged (3543fb63f) | REWRITTEN (force-pushed from rewritten clone) |
| tags v0.1 ... v0.21 (20: v0.1-v0.8, v0.9-v0.18, v0.20, v0.21) | on old history | REWRITTEN (re-pointed to rewritten commits, force-pushed) |
| origin/measure-145 | pre-rewrite history | DELETE on remote after rewrite |
| origin/rename/halotukozak | merged (PR 33) | DELETE on remote after rewrite |
| refs/pull/* | kept by GitHub | cannot be changed; see residual risk |

## Local branches (merged = ancestor of origin/master)

| Branch | Status | Ahead | Non-.planning files differing from merge-base | Worktree | Proposed disposition |
|---|---|---|---|---|---|
| master | merged | 0 | - | main checkout | REWRITTEN (replaced by fresh-clone result) |
| rename/halotukozak | merged | 0 | - | .claude/worktrees/wt-156-rename | DELETE with worktree after purge |
| wt-145-05 | UNMERGED | 9 | 88 | .claude/worktrees/wt-145-05 | DROP (backup bundle only) unless user wants it; likely squash-merged work, confirm |
| wt-148-04 | UNMERGED | 4 | 80 | .claude/worktrees/wt-148-04 | DROP (backup only), confirm |
| wt-148-05 | UNMERGED | 2 | 25 | .claude/worktrees/wt-148-05 | DROP (backup only), confirm |
| wt-148-06 | UNMERGED | 6 | 84 | .claude/worktrees/wt-148-06 | DROP (backup only), confirm |
| cleanup-fork-reconciled | UNMERGED | 16 | 77 | none | user choice: DROP or rebase (cherry-pick of non-.planning diff) |
| probe/data-class-strip | UNMERGED | 1 | 35 | none | user choice: DROP (probe, CI experiment) or rebase |
| result-fix | UNMERGED | 2 | 3 | none | user choice: REBASE recommended (small, 3 files) or DROP |
| wip/main-tree-dirty-2026-11-10 | UNMERGED | 3 | 73 | none | user choice: DROP (also covered by stash0 patches) or rebase |

Note: "UNMERGED" for wt-* branches may reflect squash/rebase merges rather than lost work; the executor of 157-03 should confirm with `git cherry` before dropping. Everything is preserved in kettle-all.bundle regardless.

## Worktrees

| Path | Branch | Disposition |
|---|---|---|
| /Users/bartlomiejkozak/IdeaProjects/kettle | master | main checkout, re-pointed after rewrite |
| .claude/worktrees/wt-145-05, wt-148-04, wt-148-05, wt-148-06, wt-156-rename | as above | `git worktree remove` after purge (stale) |
| scratchpad .../wt-148-04-before (detached 4d796abc8) | detached | stale, outside repo: `git worktree remove`/prune |

## Stash and local-only ref classes

| Item | Disposition |
|---|---|
| stash@{0} "main-tree-dirty-2026-11-10" | exported to backup (stash0.patch, stash0-untracked.patch); dropped from the fresh clone |
| refs/backup/worktrees/* (46) | stay only in the backup bundle; not carried into fresh clone |
| refs/claude/* (1) | stay only in the backup bundle |

## Residual risk (accepted unless user objects)

GitHub keeps refs/pull/* and unreachable objects after a force-push; old history stays fetchable by commit SHA until GitHub support runs a gc. The purge is complete in master's history, not in GitHub's object store. Open a support ticket only if the user asks.
