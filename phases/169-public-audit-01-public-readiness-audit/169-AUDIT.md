# 169 audit, sections 1-4 (evidence, report only)

Audited commit: 94d4bb2b84b4e009d1778e536cccceda2fc558b2 (= origin/main). Tree: 4499 tracked files. History: `git ... --all`, 6158 commits across 225 refs (origin/main alone: 2728 commits). Date 2026-11-18. No value is recorded, only location and kind.

## 1. Secrets
Tool: gitleaks 8.30.1 (`gitleaks dir --redact -f json .` for the tree; `gitleaks git --redact --log-opts="--all" -f json .` for history). Reports went to a scratch file, never to terminal.
- Tree: 1 hit, rule generic-api-key, `.github/scripts/test_scala_legs.py:56`. FALSE POSITIVE: the literal is a Scala nightly version string (`3.9.0-RC1-bin-<date>-<sha>-NIGHTLY`). Same line, first seen in commit 397a57259, is the only history hit.
- History (--all): 1 hit, the same false positive.
Fallback pattern search (second opinion): `git grep -nIE` for private-key headers, `ghp_`/`github_pat_`/`gho_`, `AKIA`, `xox[bp]-`, `Authorization:`/`Bearer `, quoted password/secret/token/api-key assignments, `signing.|ossrh|sonatype`; sensitive file names (`.env`, `*.pem`, `*.p12`, `*.jks`, `*.keystore`, `id_rsa`, `*.pfx`) in tree and in `git log --all --name-only`.
- Tree key shapes: 0. Authorization/Bearer literals: 0. signing/ossrh/sonatype mentions: 0. Sensitive file names: 0 in tree, 0 in history.
- Quoted credential-like assignments: 2 lines, both non-secrets: `.github/scripts/test_scala_legs.py:56` (above) and `kettle-compiler-plugin/src/test/kotlin/halotukozak/kettle/plugin/fixture/PluginDeriveFixture.kt:157` (test fixture literal).
- History key shapes: 2 commits (d47f3cacc, e8ab37cfe), both only on branch `planning`, paths `phases/169-.../169-01-PLAN.md`, `phases/196-.../196-01-PLAN.md`, `196-03-PLAN.md`. Kinds: private-key-header text and `github_pat_` as a PATTERN NAME inside plan prose ("verify greps the repo for BEGIN PGP PRIVATE KEY"). FALSE POSITIVES, no key material.
- CI-expected repository variables: `CI_FAST_RUNNER` (6 uses), `CI_LONG_RUNNER` (8), `KMP_NATIVE_PROBE` (1), `MAVEN_MIRROR_URL` (16). No `secrets.*` references at all.
Blind spots: gitleaks default rules plus the regex list only; no entropy sweep of binaries, no scan of GitHub Actions logs/artifacts, issues, PR text, releases, or deleted refs not in the clone; trufflehog not installed (not used).

## 2. Personal data and local paths
- Tree `/Users/`, `/home/x`, `C:\Users`, `file:///`: 0 matches (excluding .planning, which is gitignored and untracked).
- E-mail addresses in tree: 0 real (3 Kotlin/Scala `this@x.y` false matches). IP addresses in tree: 0.
- Owner name/handle in tree: `halotukozak` appears only as the Kotlin package / Maven group / repo-org (`halotukozak.kettle`, `halotukozak-com/kettle`, NOTICE and README copyright); no personal e-mail or full name outside NOTICE/README attribution (to confirm, intended).
- History identities: origin/main 2727 commits by `Bartłomiej Kozak <halotukozak@gmail.com>` (personal gmail, becomes public in commit metadata) plus 1 `renovate[bot]` noreply. --all: 6161 + 1. For the owner to confirm, not a defect by itself.
- History `/Users/`: origin/main 0 commits. `--all`: 470 commits, ALL on the `planning` branch (plan and research files, e.g. `research/PITFALLS.md`, `phases/203-*/203-0N-PLAN.md`, `phases/26-.../evidence/26-02-fc12-tool-classpath.txt`), containing the author's local home path `/Users/bartlomiejkozak/IdeaProjects/kettle` and a local username.

## 3. Internal runner names and hosts
- `.github/workflows/ci.yml`: `runs-on: ${{ vars.CI_FAST_RUNNER || 'self-hosted' }}` at lines 44,104,230,267,686; `vars.CI_LONG_RUNNER || 'self-hosted'` at 300,373,429,485,555,619; `external-tools.yml:30` same. `scala-nightly.yml:27,74` hard-code `runs-on: self-hosted` (no variable fallback).
- Internal-flavoured comments: `ci.yml:24` ("several self-hosted runners share one machine"), `:27` (runners are scarce), `:94-96` (persistent `~/.gradle`), `:657` (scala-cli preinstalled at `/usr/local/bin/scala-cli, v1.19.0` on the self-hosted runner), `:653` arm64 runners.
- `docs/contributing/ci.md`: line 5 names the runners `ubuntu-1..4`, line 39 "four self-hosted runners share one machine", line 58 autoscaler note ("three runners on one machine, 70 to 89 percent utilisation"), lines 64-70 tool paths/ARM64 Linux/OpenJDK 21 on the runners.
- Mirror: `MAVEN_MIRROR_URL` variable (16 uses) with default `https://cache-redirector.jetbrains.com/maven-central` (public JetBrains proxy, not internal); `.github/actions/maven-mirror/{action.yml,mirror.init.gradle}`. No internal hostnames, credentials or private URLs found.
- Fork/public behaviour: `ci.yml`/`external-tools.yml` fall back to `self-hosted` when the variables are unset, so a fork or a public run with no self-hosted runner queues forever. `scala-nightly.yml` has no override. `cache-disabled: runner.environment == 'self-hosted'` assumes a persistent `~/.gradle` only on self-hosted and re-enables caching on hosted runners (works). Needs `scala-cli` preinstalled on self-hosted (scala-cli-setup exists for others).
- `docs/CI.md` and `scripts/blanket-gate.sh` do not exist in this tree (docs live at `docs/contributing/ci.md`; no `scripts/` hit for runner/host strings).
- Public reader view: variable-driven runner labels and the mirror are normal configuration; the `ubuntu-1..4` names, "shared machine"/utilisation figures, and hard-coded `self-hosted` in scala-nightly are internal detail.
- Remote URL: `https://github.com/halotukozak-com/kettle.git`. Placeholder `github.com/kettle/kettle` NOT present; `kettle-mill-plugin/build.mill:67` already uses `https://github.com/halotukozak-com/kettle`. (`kettle-sbt-plugin` has no tracked files; sbt plugin lives elsewhere.)

## 4. Planning references from tracked files
- `git grep -nIE '\.planning|GSD|Phase [0-9]+' -- . ':!.planning'`: 6 lines in 5 files, all benign tooling references: `.github/scripts/select_tests.py:37`, `.github/scripts/test_select_tests.py:111,125`, `.gitignore:41`, `buildSrc/src/main/kotlin/KettleScalafmt.kt:27`, `buildSrc/src/test/kotlin/KettleScalafmtTest.kt:35`. No GSD, no phase numbers, no requirement-id pattern `[A-Z]{3,}-[0-9]{2}`, no milestone labels in tracked files.
- `.planning` in the main tree: `.gitignore:41:.planning`; `git ls-files .planning` empty (untracked). No tracked `.claude/`, `CLAUDE.md`, `AGENTS.md`.
- `.planning` in origin/main history: 0 commits. BUT `origin/planning` exists on the remote (and local `planning`): the whole planning tree, 470+ commits with local paths, is a pushed branch. If the repository goes public as-is, that branch is public.
- Commit metadata on origin/main: 2014 of 2728 commits carry a `Co-Authored-By: Claude` trailer; 1376 subjects carry a `(NNN)`/`phase N` style identifier; 76 messages mention GSD or `.planning`.

## 7. Findings (draft rows, state open)
| id | area | where | kind | state |
|----|------|-------|------|-------|
| F-01 | planning/personal | remote branch `origin/planning` (470 commits) | whole planning tree with local home path and planning content pushed to the remote; will be public | open |
| F-02 | personal | author identity on all commits | personal gmail address in commit metadata (2727 on main) | open, owner confirm |
| F-03 | planning refs | origin/main history: 1376 subjects with phase/ID style, 76 GSD/.planning mentions | internal process wording in commit messages | open, history purge |
| F-04 | AI attribution | 2014 `Co-Authored-By: Claude` trailers on main | informational, owner decision | open |
| F-05 | runners | `docs/contributing/ci.md:5,39,58,64-70`; `ci.yml:24,27,94-96,653-657` | internal runner names (`ubuntu-1..4`), shared-machine/utilisation detail | open |
| F-06 | runners | `.github/workflows/scala-nightly.yml:27,74` | hard-coded `self-hosted`, no variable fallback; fork runs queue forever | open |
| F-07 | runners | `ci.yml`, `external-tools.yml` | default `self-hosted` fallback blocks forks without runners | open, low |
| F-08 | secrets | gitleaks FP at `.github/scripts/test_scala_legs.py:56` | none (version string); add allowlist if gitleaks gates CI | informational |

Routed to history purge (section 8): F-01, F-02, F-03, F-04, plus the `/Users/` paths in `planning` branch history.
