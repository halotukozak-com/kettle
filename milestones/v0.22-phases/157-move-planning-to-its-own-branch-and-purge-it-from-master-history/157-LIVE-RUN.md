# Phase 157 Live Run (2026-11-13)

Go: user typed "go 157" in chat on 2026-11-13 (relayed in the task prompt). Decisions: v* tags NOT published (local rewrite only; `backup-pre-purge-157` excluded); drop 4 local unmerged branches + wt-* after `git cherry`; mailmap and `*.class` purge as rehearsed.

## Pre-state

origin (`git ls-remote origin`, excluding refs/pull/*):

| Ref | SHA |
|---|---|
| refs/heads/master | 3543fb63fc5d9f33f3b9081de92409001edcdbab |
| refs/heads/measure-145 | 2b29b48b0dbec2750fc678eb0707528246f7965c |
| refs/heads/rename/halotukozak | e82f02da0f3fdb9d3c53131632c921c8730d3c36 |
| tags | none |

Local master before: c20bc1efbc11c256c7f9b48f938b0eebe81e2ce7 (3 unpushed 157 docs commits on top of origin master). Local v* tags (annotated, tag object SHAs) are in `refs-before.txt` and `kettle-all-preflight-c20bc1efb.bundle` in the backup dir.

Backup: `~/kettle-backups/157-20261113-1530/` re-verified (sha256 -c all OK, both bundles verify, mirror fsck clean) and extended with `kettle-all-preflight-c20bc1efb.bundle` (sha256 f7f15730ef2715693c6c49ccadd13329f6976ffcee6e7f3361c3194c56b8ca7a, all local refs incl. the 157 commits), `planning-working-tree-live.tgz`, `working-tree-uncommitted-live.patch`, `libs.versions.toml.live`. origin master unchanged since 157-01; open PRs none; last master CI run 43443130129 success.

Source for the rewrite: copy of the backup mirror, with `backup-pre-purge-157` removed, local v* tags and local master (c20bc1efb) fetched in. Dry run + verify.sh post: GREEN (master 2168 commits, planning 2965, 20 tags, 0 old emails, 0 `*.class`).

Ref dispositions (`git cherry origin/master`): wt-145-05, wt-148-04/05/06 every commit `-` (already upstream) or planning-only: dropped. cleanup-fork-reconciled, probe/data-class-strip, result-fix, wip/main-tree-dirty-2026-11-10: dropped on user decision. origin/rename/halotukozak: nothing unique, delete. origin/measure-145: commit c5ddb7c14 ("measure workflow ... measure branch only") is NOT upstream and touches 3 non-.planning files: KEEP and report.

## Rollback

Valid while `~/kettle-backups/157-*` exists. From a clone of the backup mirror (`~/kettle-backups/157-20261113-1530/kettle.git`, `cd` into a copy):

```
git push --force origin 3543fb63fc5d9f33f3b9081de92409001edcdbab:refs/heads/master
git push origin --delete planning            # only if the user wants
git push origin 2b29b48b0dbec2750fc678eb0707528246f7965c:refs/heads/measure-145        # if it was deleted
git push origin e82f02da0f3fdb9d3c53131632c921c8730d3c36:refs/heads/rename/halotukozak # re-create
git ls-remote origin   # must match the pre-state table
```
No tags were ever pushed, so none need restoring remotely. Local repo: restore from `kettle-all-preflight-c20bc1efb.bundle` (`git fetch <bundle> '+refs/*:refs/*'` in a fresh clone). All clones that already re-synced must be re-cloned.

## Result

- Pushed: `planning` (new, non-force) -> 43ac1a6e3aa4ced91d23067cc140e8eb50b14e13 (2965 commits, tip tree == old local master .planning, includes the 157-01/02 commits); master `--force-with-lease=master:3543fb63...` 3543fb63fc5d -> 2b11b0b304f1 (2168 commits). No tags pushed (origin still has none). Local v* tags re-pointed to the rewritten commits (20).
- Deleted on origin: rename/halotukozak (nothing unique). Kept: measure-145 (unique commit c5ddb7c14 touching 3 non-.planning files; still holds old history incl. .planning and old emails).
- Deleted locally: branches cleanup-fork-reconciled, probe/data-class-strip, result-fix, wip/main-tree-dirty-2026-11-10, wt-145-05, wt-148-04/05/06 (all wt-* commits already upstream or planning-only per `git cherry`), rename/halotukozak; worktrees wt-145-05, wt-148-04/05/06, wt-156-rename and the scratch wt-148-04-before; stash@{0}, refs/backup/* (46), refs/claude/* (all in the backup bundle). .planning in the main checkout is now a worktree of `planning`.
- Fresh clone of origin: no commit on master/planning touches .planning, 0 old emails, 0 `*.class`, 2168 / 2965 commits, planning tip tree == old .planning. (origin/measure-145 still carries old history.)
- Added master commit 6dd994767 (empty) to try to trigger CI: pushed.
- CI: neither the force-push (2b11b0b30) nor the empty commit (6dd994767) started a CI run (checked ~10 min; likely paths-ignore handling of force/empty pushes). No green CI on the rewritten master yet. Rollback NOT executed (no failure observed).
