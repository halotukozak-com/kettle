# 155-01 pre-flight (read-only, 2026-11-13)

Nothing in the repository or on GitHub was changed by this plan.

## Source: halotukozak/kettle

| Item | Finding |
|---|---|
| Owner / visibility | User account `halotukozak`, private, default branch `master`, not archived |
| Runners (repo level) | ubuntu-1, ubuntu-2, ubuntu-3; labels `self-hosted`, `ARM64`, `Linux`; all online at 13:15 |
| Variables | `MAVEN_MIRROR_URL` (only one; read by ci.yml and scala-nightly.yml via `vars.`) |
| Secrets | none |
| Webhooks, deploy keys | none |
| Environments, rulesets, branch protection | none (protection API answers 404) |
| Actions permissions | enabled, all actions allowed, default token permission `read` |
| Open issues | 1 (see the issue list in the transfer log); open PRs: 0 (Phase 154) |
| Renovate | `renovate.json` at the repository root; app installation not listable with this token (403), check on the new owner |
| Git remotes | `origin` = `https://github.com/halotukozak/kettle.git`; worktrees share the clone's remote config, so one `set-url` covers all 6 |
| Tracked files naming the owner | none outside `.planning/` (measured 2026-11-13) |

## Target: halotukozak-com

- The authenticated user (`halotukozak`, scopes `admin:org`, `repo`, `workflow`) is an **active admin** of the organization.
- Existing org repositories: alpaca, made, sure, mcodec, mrpc, commons, regex, .github. **No `kettle`**, so no name clash.
- Plan: free; members may create repositories; `private_repos_limit` 10000; no org runners; one runner group `Default`
  (visibility all, public repositories not allowed, fine for a private repository); org Actions allow all actions for
  all repositories; no org variables.
- Org-level `MAVEN_MIRROR_URL` does not exist; it is a repository variable and must be re-checked after the transfer.

## Preconditions for the transfer

1. CI run 43420717375 (re-run of the three jobs killed by the runner outage) finishes, so no job is running on the runners.
2. The runner side is ready to re-attach `ubuntu-1..3` if GitHub drops the repository-level registrations
   (a registration token for the repository, or an organization-level token, is created with `admin:org`).
3. Local state: 12 commits and the tag `v2.12` are not pushed; push after the transfer, to the new origin.

## Transfer command (run once, on the user's go; the user gave it on 2026-11-13)

```
gh api -X POST repos/halotukozak/kettle/transfer -f new_owner=halotukozak-com
```

## After the transfer (plan 155-02 and 155-03)

- `git remote set-url origin https://github.com/halotukozak-com/kettle.git` (one clone, shared by all worktrees).
- Check runners: `gh api repos/halotukozak-com/kettle/actions/runners`; re-register if empty.
- Recreate `MAVEN_MIRROR_URL` if it did not move (the value is on the old settings page; read it before the transfer).
- Check the Renovate app has access to the repository on the new owner.
- Trivial push, then a full CI run: `test-gradle-plugin` and the `next` leg must be green.

## Rollback

Transfer back with `gh api -X POST repos/halotukozak-com/kettle/transfer -f new_owner=halotukozak`
(needs admin on the org; GitHub redirects the old URLs in the meantime). Runner registrations and repository variables
would have to be checked again after a rollback as well.
