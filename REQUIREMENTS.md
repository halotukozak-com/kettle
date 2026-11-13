# Requirements: Kettle (v0.22, plus carry-over from v0.21)

v0.21 shipped on 2026-11-13; its requirements are archived in `milestones/v0.21-REQUIREMENTS.md`. These five were not
met in v0.21 and moved to later milestones by user decision (2026-11-13). `/gsd:new-milestone` replaces this file.

## v0.22 Requirements (Repository Move & Rename)

- [x] **REPO-MOVE-01** (user decision 2026-11-12): The repository is transferred from `halotukozak/kettle` to the
  `halotukozak-com` organization and everything that names the old owner works on the new one (self-hosted runners,
  `MAVEN_MIRROR_URL`, Renovate and Actions permissions, remotes in the clone and its worktrees), proven by a green CI
  run. The transfer itself runs only on the user's explicit command.
- [x] **PKG-RENAME-01** (user decision 2026-11-13): The package root `dev.kettle` becomes `halotukozak.kettle`, the Maven
  group `com.halotukozak`, and the Gradle plugin id `com.halotukozak.kettle`, with no alias or relocation for the old
  names; fixtures and golden files follow, and per-module test counts are unchanged.
- [x] **PLANNING-BRANCH-01** (user decision 2026-11-11, restated 2026-11-13): `.planning/` is kept on a dedicated
  `planning` branch with its own history, is gitignored on master and absent from every master commit; a backup exists
  before the rewrite. Runs only on the user's explicit command, after REPO-MOVE-01 and PKG-RENAME-01.
- [ ] **REPO-SETTINGS-01** (user decision 2026-11-13): After Phase 157, the repository settings match the sibling repositories
  (`made`, `alpaca`, `mcodec`, `sure`, `mrpc`): merge-commit-only merging, branch deletion on merge, auto-merge, update
  branch, default branch `main`, the `default` ruleset and branch protection with the CI checks, secret scanning and push
  protection. Ruleset, protection and scanning are blocked on a private free-plan repository until it is public or the
  plan is upgraded; they are then recorded as blocked, not skipped silently.

### Traceability (v0.22)

| Requirement | Phase | Status |
|-------------|-------|--------|
| REPO-MOVE-01 | 155 | Complete |
| PKG-RENAME-01 | 156 | Complete |
| PLANNING-BRANCH-01 | 157 | Complete |
| REPO-SETTINGS-01 | 158 | Pending |

## Carried over from v0.21

| Requirement | Phase | Milestone | Status |
|-------------|-------|-----------|--------|
| SCALA-NIGHTLY-01 | 145 | v0.24 | Pending (plans 145-01..05 done; recorded-run bookkeeping and the `next`-leg blocking decision remain) |
| LINT-01 | 148 | v0.24 | Pending (148-01..06 done; 148-07 and a green CI proof remain) |
| CI-COST-01 | 152 | v0.24 | Pending |
| WARN-ZERO-01 | 153 | v0.24 | Pending (depends on 145 and 148) |
| UNSUP-ZERO-01 | 151 | v0.23 | Pending |

## Requirement text

- [ ] **SCALA-NIGHTLY-01** (added 2026-11-09, user-initiated; REVISED twice, second revision user-decided
  2026-11-10): Kettle tests against three Scala legs on every push and pull request: (a) the newest Scala 3.3.x
  patch (the TASTY emit target 28.3-0 is Scala 3.3.8's stamp, so this leg is the only CI check of the "accepted
  from 3.3.8 up" promise in `TastyVersionTarget.kt`), (b) Scala 3.9 LTS (3.9.0 today), (c) Scala 3-next (the
  pre-release stream of the next minor, resolved at run time; 3.10.1 today). The legs live in `gradle.properties`
  (`kettleScalaPushLegs`, `kettleScalaNonBlockingLegs`) and CI validates the list is well-formed with the 3.3 floor
  leg required. `test-default`, showcase and report collection run on all legs; `lint`, `build` and the six
  `test-kt` jobs run once, on the LTS leg. 3-next is non-blocking by recommendation (one property overrules it).
  A manual-only trigger (`workflow_dispatch`, never scheduled, never on push) runs 3.3-nightly, 3.9-nightly and
  3-nightly (main). Measure first: the real failing lists on 3.3.x and 3-next come from a CI run before any
  guard/skip decision; Scala-line exclusions live in a ledger like the Kotlin-line ones, measured failures only,
  no silent skips. README, COMPATIBILITY and FEATURE_PARITY state the tested legs correctly and claim nothing on
  the basis of 3-next or a nightly.
- [ ] **CI-COST-01** (added 2026-11-12, user-initiated; revised 2026-11-13): The CI workflow's wall-clock time
  (run duration, critical path, runner queue time) is measured from `gh run view` data and reduced. The three push
  Scala legs stay; the runner is selectable by repository variable `CI_RUNNER` (default self-hosted);
  `paths-ignore` is widened only for audit-proven unread paths. Details in `152-DECISIONS.md`.
- [ ] **WARN-ZERO-01** (added 2026-11-12, user report): Compiling the repository prints zero compiler warnings,
  fixed at the root (no `-nowarn`, no blanket `@Suppress`), and no code references `org.junit.jupiter.api.Assumptions`
  (tests are not skipped: loud Kotest failures, or not run at all when disabled by property).
  A guard keeps the warning count at zero in CI.
- [ ] **LINT-01** (added 2026-11-10, user-initiated): The CI `lint` job runs a real ktlint check (`ktlintCheck` on the
  repo's `.editorconfig`), the violation count is measured before any source change, and the check is green on
  master without mass-reformat noise in feature commits.
- [ ] **UNSUP-ZERO-01** (added 2026-11-12, user decision): The `UnsupportedConstruct` registry is minimized to zero.
  Every refusal Kettle declares today (the `kettle-model` enum, `docs/UNSUPPORTED_CONSTRUCTS.md`, the refusals in
  `docs/FEATURE_PARITY.md`) is censused and classified as liftable now, liftable with a named mechanism, or
  fundamentally impossible with a documented proof; every liftable entry is lifted test-first with real-library
  evidence, and only proven-impossible entries remain.
