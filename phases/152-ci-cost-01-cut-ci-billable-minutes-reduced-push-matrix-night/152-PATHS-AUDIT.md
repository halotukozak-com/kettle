# 152 push paths-filter audit (delta only)

Audited 2026-11-20 against origin/main with `git grep -nI ... origin/main -- ':!*.md' ':!.planning'` (no builds run).
Current push/PR filter: `**`, `!**.md`, `docs/COMPATIBILITY.md`. Classification: READ (a build, test or job reads it),
NOT-READ (grep evidence of no reader), UNKNOWN (counts as READ, threat T-152-02-01).

## Candidates (non-markdown paths the filter still runs on)

| Path | Verdict | Evidence |
|------|---------|----------|
| `LICENSE` | READ | `build.gradle.kts:113` packages it into `META-INF` of every published jar (Apache-2.0). Selector row `LICENSE* -> NOTHING` is wrong for jar contents. |
| `NOTICE` | READ | `build.gradle.kts:114`, same packaging step. Selector row `NOTICE -> NOTHING` is wrong. |
| `renovate.json` | NOT-READ | only mentions: `.github/scripts/select_tests.py:38` and its test; no build, test or job opens it. Safe to skip. |
| `.gitignore` | NOT-READ | only mentions: select_tests.py:43 and its test; nothing parses it. Safe to skip. |
| `.editorconfig` | READ | `buildSrc/.../KettleKtlint.kt:263` runs ktlint with it (lint job); also a `[examples/...]` glob inside. Selector row `NOTHING` is wrong. |
| `.scalafmt.conf` | READ | `KettleScalafmt.kt:124` reads it for the version and CLI config (`scalafmtCheck`, ci.yml:144). Selector row `NOTHING` is wrong. |
| `config/detekt/detekt.yml`, `config/detekt/fixtures/RedPath.kt`, `config/detekt/ratchet.json` | READ | `build.gradle.kts:183,204` (detekt config), `detektRedPathCheck` task, `check_detekt_ratchet.py:16`, `test_ci_workflow_parity.py:84,87`. |
| `config/ktlint/**` (`baseline.xml`) | READ | `KettleKtlint.kt:29` BASELINE_PATH; the file is not on main today, kept READ because the code path reads it. |
| `docs/**` non-markdown | none exist | `git ls-tree` shows only `.md` files under `docs/`. |
| `docs/COMPATIBILITY.md` | READ | lint greps it for pinned versions (ci.yml:188-197); `GuideDocsTest` reads it. Already in the filter. |
| `examples/feature-showcase/**` | READ | ci.yml:679-680 (`showcase` job) publishes `kotlin-lib` and runs `scala-consumer/Main.scala`; `check_suppress_justification.py:28`; `.editorconfig:107`. |
| `examples/consumer-showcase/**` | UNKNOWN (READ) | No CI job runs `run.sh`/`verify.sh`. Content is not read, but `GuideDocsTest` (`kettle-model`, lines 172-190) asserts every backticked path on an examples README exists, so renaming or deleting a file here can break `test-rest`. Existence-only read, kept READ. |
| `examples/coroutines-showcase/**` | UNKNOWN (READ) | same as consumer-showcase. |
| `examples/arrow-showcase/**` | gone | directory no longer exists; stale glob in `.editorconfig:90` and `check_suppress_justification.py` test only. |
| top level `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradlew*`, `gradle/**`, `buildSrc/**`, `.github/**`, `kettle-*/**` | READ | the build itself. |

## Verdict

The delta is small. Only `renovate.json` and `.gitignore` are provably unread, so the recommended positive ignore list for
a push is exactly those two. Skipping the example sbt projects would save nothing measurable (no job runs them) but is
unsafe because of the README-path existence test, so they stay READ unless that test is changed first.

## Findings outside the plan scope (not acted on, read-only)

1. Selector `select_tests.py` rows `NOTHING` for `LICENSE*`, `NOTICE`, `.editorconfig`, `.scalafmt.conf` and `config/**` are
   wrong on pull requests (jar packaging, ktlint, scalafmt, detekt read them), as is `docs/** -> NOTHING` for markdown that
   tests read. Candidate cleanup for a later plan.
2. Markdown that tests read is skipped by `!**.md` on push and PR: `docs/guide/*.md`, `docs/COMPATIBILITY.md` (kept),
   `examples/*/README.md` (`GuideDocsTest`), `docs/guide/unsupported-constructs.md` (`UnsupportedFeatureTest:77`), and
   `kettle-compiler-plugin/src/test/resources/arrow-baseline/ARROW-COVERAGE-BASELINE.md` (loaded via
   `getResourceAsStream` in `ValueClassAcceptanceTest:22` and `ArrowModuleCompileSmokeTest:180`). Editing only these runs no
   tests on push. Pre-existing; the READ list below records them so plan 04's guard knows.

The READ list is in `152-PUSH-PATHS-READ.txt` next to this file (see SUMMARY for why it is not under `.github/scripts/`).
