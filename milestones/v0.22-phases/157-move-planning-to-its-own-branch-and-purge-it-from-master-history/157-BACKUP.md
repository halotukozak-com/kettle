# Phase 157 Backup

Taken 2026-11-13 15:30 from the main checkout at master 3543fb63f9 after `git fetch origin --prune --tags`.

Backup root: `~/kettle-backups/157-20261113-1530/` (outside the repo and outside .claude/worktrees).

git-filter-repo: `git filter-repo --version` = `a40bce548d2c` (brew formula 2.47.0).

Preconditions: PR 33 state MERGED; 155-SUMMARY.md and 156-04-SUMMARY.md exist.

## Artifacts (sha256 in `SHA256SUMS` next to them)

| Artifact | Contents | sha256 |
|---|---|---|
| kettle.git (38M) | mirror clone of origin (all remote refs incl. refs/pull/*), local tag backup-pre-purge-157 (never pushed) | n/a (dir) |
| kettle-all.bundle (35M) | `git bundle create --all` from main checkout: local-only branches, stash, refs/backup/*, refs/claude/* | 03ba9186f32bf98b0f867b4be44d84f14c608d114d65c84c9ec9ec9629b13bdd |
| kettle-mirror.bundle (37M) | bundle from the mirror | 3f12ff8e5e5e24cd6faa8d40d23421d1791634d23b0e2d90a427d25eb3f07f57 |
| planning-working-tree.tgz (18M) | tar of main checkout .planning (incl. untracked/ignored) | 3b0148925ff512744d5b95a3be1921df3b56a7d2e0ea2c635b24e2f143324b99 |
| stash0.patch | `git stash show -p stash@{0}` | 3862d6f0940f7481b0a3b72dba42c7617f359bc24f209f088c9aba325c59148c |
| stash0-untracked.patch | `git stash show --include-untracked -p stash@{0}` | 3a54a6bd2be67056f319d64c1a085bed6a10f3dc699bf2b358f591efd686d66b |
| working-tree-uncommitted.patch | `git diff` (the user's uncommitted gradle/libs.versions.toml edit; stays in the working tree) | 4bf7d280e374496edd80814580f0656447fa89183eece1ad05e65af505fb1612 |
| git-config | copy of .git/config | 25d4f7d2a9a32a567d0aff57efdac7d302f0a3014c1e4413828704a7659f166e |
| worktree-list.txt | `git worktree list` | f72c1840f6d24ba4f2b55ed56eb90344f3660165484cabdad30691c08f10546b |
| refs-before.txt | `git for-each-ref` before the plan (82 refs) | ecbb947fa4ac674bfdb2687a04974ac0dd0b426a4b2f59a809e4de62b955e036 |

## Verification

- `git bundle verify` on both bundles: OK ("records a complete history").
- `git -C kettle.git fsck --full`: clean (rc 0).
- Throwaway clone of kettle-all.bundle: HEAD = 3543fb63fc5d9f33f3b9081de92409001edcdbab, identical to source master; 89 refs listed by both ls-remote and bundle list-heads; mirror holds 36 refs.
- The untracked `.gitkeep` files under phases 151/152 and the uncommitted libs.versions.toml edit remain in the working tree.

No tag or branch was pushed to origin; no ref was rewritten or deleted (the `--prune` fetch only dropped local remote-tracking refs whose branches no longer exist on origin).

Rollback: see 157-03-PLAN.md section rollback
