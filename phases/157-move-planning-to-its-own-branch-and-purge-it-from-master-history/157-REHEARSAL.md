# Phase 157 Rehearsal (2026-11-13)

Scratch root: `<scratchpad>/157-rehearsal/` (src.git = backup mirror + the 20 local v* tags fetched read-only from the main checkout; run/ = output; run/origin.git = local bare repo standing in for origin). Main repo, GitHub origin and all refs untouched; `rewrite.sh` was exercised with `--push` only against the local bare repo.

## Results (rewrite.sh + verify.sh, GREEN)

| Metric | Before | After master | After planning branch |
|---|---|---|---|
| Commits (rev-list --count --all) | 4707 (master 4704) | 2171 (pushed master: 2168) | 2962 |
| .git size after gc --aggressive | 34-35M (39M clone before gc) | 11M | 24M |
| Objects reachable under .planning | 21585 | 0 | n/a (whole tree) |
| Commits touching .planning on any ref | yes | 0 | all |
| v* tags | 20 | 20 (new hashes) | 0 |

Timing: each git filter-repo ~2s; whole rewrite.sh ~10s.

RED/GREEN: verify.sh against the unrewritten clone exited 1 ("FAIL no commit on any ref touches .planning"); after rewrite.sh all 10 assertions plus planning-ref-only check passed (rc 0). Trees: master == old master minus .planning (apart from the one .gitignore line); planning tip == old master .planning exactly.

## Findings that change 157-03

1. **The 20 v* tags exist ONLY locally.** `git ls-remote --tags origin` returns 0 and the mirror backup has no v* tags. 157-INVENTORY.md says they are "on origin"; that is wrong. The source for rewrite.sh must include them (rehearsal: `git fetch <main checkout> 'refs/tags/*:refs/tags/*'` into the mirror), and 157-03 must decide whether to push them (verify.sh asserts they survive the rewrite). `git push --force origin --tags` in rewrite.sh --push will publish them.
2. `git filter-repo --force` on a clone of a mirror did NOT drop `origin` in the master clone (planning clone: it did); rewrite.sh therefore does `git remote remove origin || true` before adding REMOTE.
3. With `--refs refs/heads/master` the other refs (origin/*, tags) keep old history in the planning clone (7666 commits); rewrite.sh deletes every ref except `planning` and gcs, giving 2962.
4. Planning commit count is 2962 (inside 2900-3000).
5. rewrite.sh `--push` aborts unless `--expect-url` equals `--remote` (verified); refuses WORK inside the main checkout.
6. Tracked references to `.planning` left in work-master (for 157-04): `.github/workflows/ci.yml:7` (`paths-ignore: ['.planning/**']`, now dead, harmless), `docs/CI.md:5,7` (prose about paths-ignore), `scripts/blanket-gate.sh:28` (comment), `examples/consumer-showcase/build.sbt:13` (comment), `kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md` lines 53,65,127,152,156 (prose). `git ls-files | grep -c '^\.planning'` = 0. No build logic reads `.planning`.

## Chosen layout

**Layout A: git worktree at `.planning` for the main checkout, symlink for agent worktrees.** Both layouts read fine; both have the same commit caveat, A is simpler (one repo copy, branch checked out in place, survives `git worktree prune`; B needs a second clone path outside the repo).

Setup (after 157-03 pushes `planning`):
```
git fetch origin planning:planning
git worktree add .planning planning
# agent worktree under .claude/worktrees/<name>:
ln -s ../../../.planning <wt>/.planning
```
`.gitignore` entry is `.planning` (no slash) which ignores both the worktree directory and the symlink (status clean in both).

**Commit caveat (confirmed):** `gsd-sdk query commit ... --files .planning/X` does NOT work in either layout. It runs `git add` in the master checkout: with a worktree it fails with "paths are ignored by one of your .gitignore files", with a symlink "pathspec is beyond a symbolic link". It fails loudly (committed:false, exitCode 1/128), nothing is silently committed. Running it from inside `.planning` fails too (`pathspec 'STATE.md' did not match`, or ignored). Workflow change for 157-04 to document: commit planning with `git -C .planning add <files> && git -C .planning commit -m ...` (push with `git -C .planning push origin planning`); GSD workflows/agents that call `gsd-sdk query commit` need that replacement (or a GSD change), and the SUMMARY/STATE writes themselves still work (plain file writes).
See 157-tools/gsd-access-test.md for the per-entry-point matrix.
