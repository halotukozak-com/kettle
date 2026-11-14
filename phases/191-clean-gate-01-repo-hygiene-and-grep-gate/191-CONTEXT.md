# Phase 191: Repository Hygiene and the Grep Gate - Context

Milestone v0.27 item (4).

## Measured at planning time
- `git worktree list`: 30 entries (29 under `.claude/worktrees`, most named `agent-*`, several on branches that already merged).
- `git branch | wc -l`: 53 local branches; `git branch -r`: 22 remote branches besides `origin/main` and `origin/HEAD` (including `origin/planning`, which must stay); 20 tags.
- Phase 999.5 (clean-up-local-worktrees) already exists as a backlog phase with the same worktree topic: this phase absorbs it and the SUMMARY says so (do not run both).
- Ignored local-only directories at the root: .bsp, .gate-worktrees, .metals, .openidea, .scala-build, out.
- `.gitignore` contains comment lines citing phases (Phase 190-02 rewrites comments only).
- A branch is deletable only if it is merged into main (`git branch --merged origin/main`) or the user names it; open PRs' branches (`gh pr list`) are never touched; an agent worktree with uncommitted changes is never removed (check `git -C <wt> status --short`).

## Rules
- The throwaway red-run branch of 191-03 (`tmp/residue-gate-red`) is a remote branch too: it is deleted only through the approved list.
- No remote deletion without the user's explicit list: the plan produces the list, the user approves, then deletion runs. Local pruning of merged branches and clean worktrees is allowed within the plan.
- The gate reuses 190-01's residue script, which lives in the repo as `scripts/check-residue.py` (allow-list `scripts/residue-allowlist.txt`) because CI cannot read `.planning`; it fails CI on `Phase \d+`, `.planning` and milestone labels outside the allowed places. It lands LAST, after 190 is green, so the gate never fires on its own introduction.
