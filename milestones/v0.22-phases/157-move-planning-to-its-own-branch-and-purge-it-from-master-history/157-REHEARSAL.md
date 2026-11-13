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

## Addendum run (2026-11-13): identity unification + `*.class` purge

Decision: in the same rewrite, map `bartlomiejkozak@proton.me`, `b.kozak@avsystem.com`, `kozak.bart.miej@gmail.com` to `Bartłomiej Kozak <halotukozak@gmail.com>` (157-tools/mailmap, `git filter-repo --mailmap`, applied to master and planning rewrites) and drop every `*.class` path from master history (`--path .planning --path-glob '*.class' --invert-paths`; the planning branch gets only the mailmap). GitHub, renovate[bot] identities untouched.

Fresh scratch: `<scratchpad>/157-rehearsal2/` (src.git mirror, orig clone, run/ with local bare origin.git). Main repo refs, origin and GitHub untouched; `gradle/libs.versions.toml` still uncommitted.

| Metric | Before (orig) | After master | After planning |
|---|---|---|---|
| Commits (--all) | 4707 | 2171 (pushed master 2168) | 2962 |
| .git after gc --aggressive | 34M (39M pre-gc) | 11M | 24M |
| Unique `*.class` paths in history | 68 | 0 | 0 |
| Author/committer emails | proton 4776, avsystem 1080, kozak.bart.miej 1 (of 9472 slots) | only halotukozak@gmail.com, noreply@github.com, renovate[bot] | same |
| v* tags | 20 | 20 | 0 |

Class purge dropped no commits (counts equal the previous rehearsal: 2168 / 2962) and size stayed 11M. After the rewrite, identities in master: 2166 commits Kozak/Kozak, 4 Kozak/GitHub, 1 renovate/GitHub. Pushed to local bare origin: master 2168, planning 2962, 21 tags, 0 old emails, 0 `*.class` paths.

RED/GREEN: `verify.sh pre` on the unrewritten clone failed 4 assertions (.planning, `*.class`, old emails, old tagger emails); `verify.sh post` is GREEN (rc 0) after the rewrite, including the new master-count (1900..2400) and 20-tag checks.

Tooling fixes found: (1) `rewrite.sh --push --remote X` requires X to already be an initialized bare repo (only the default remote is auto-created); (2) verify.sh "only the planning ref" check ignored `refs/remotes/*` after a push created `origin/planning`; (3) the source mirror contained a tag `backup-pre-purge-157` which was rewritten and pushed as the 21st tag: 157-03 should delete it from the rewrite source or exclude it from `--tags` push.
