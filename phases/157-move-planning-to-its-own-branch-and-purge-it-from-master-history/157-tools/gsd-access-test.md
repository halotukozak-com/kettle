# GSD access test on the rehearsal clone (run/work-master)

| Check | A: worktree at .planning | B: clone + symlink | Agent worktree + symlink (to A) |
|---|---|---|---|
| git status clean in master checkout | yes | yes | yes |
| `git check-ignore -v .planning` | .gitignore:48 `.planning` | same | same |
| gsd-sdk query state.load | state_exists/roadmap_exists/config_exists true | true | n/a |
| gsd-sdk query init.plan-phase 157 | phase_found true, phase_dir .planning/phases/157-... | true | true |
| gsd-dashboard server.py <repo> --port N, GET /api/state | JSON with milestone "Repository Move & Rename" and phases | same | not tested |
| gsd-tools.cjs state load | state_exists true | true | not tested |
| gsd-sdk query commit "docs: probe" --files .planning/STATE.md | FAILS: committed:false, "paths are ignored by .gitignore" (exit 1); from cwd=.planning: `pathspec 'STATE.md' did not match` / ignored | FAILS: "pathspec .planning/STATE.md is beyond a symbolic link" (128) | FAILS: beyond a symbolic link |
| `git -C .planning add/commit` | works (commit lands on planning) | works (commit in the clone) | works via the main .planning |
| remove/prune the worktree | `git worktree remove .planning` leaves branch `planning` intact; re-add works (16 entries) | `rm .planning` leaves the clone intact | worktree removal ok |

Also: gsd-sdk resolves `.planning` by walking up from cwd, so calls from inside `.planning` still find state. `gsd-sdk --project-dir` rejects `--files` after it (option order), so there is no tested way to point commit at the nested repo.
Not tested: whether a `.planning/` (trailing slash) ignore pattern misses the symlink (git documents that it does; the design uses `.planning` regardless).
