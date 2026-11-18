# 226-03 summary

PR #204 (merged by the user). Docs and build logic describe the ktlint setup that exists: `docs/contributing/ci.md` names 2.0.0-ALPHA-4 as a pre-release and says the CLI comes from the GitHub release asset; the pin comment in `gradle/libs.versions.toml` matches.

The empty unparseable-list machinery was removed (task class, stale-entry check, list input, `KtlintRun.unparseable`; `KettleKtlint.kt` about 75 lines shorter). A new `KettleKtlintTest` was written first and failed before the removal; a file ktlint cannot parse now fails `ktlintCheck` naming the file. `ktlintBaseline` is kept.

Verification: `:buildSrc:test` and `ktlintCheck` pass locally; CI `lint` and `build` passed; `detekt` failed on `:kettle-mapper:detektMain` outside this diff (LongMethod on `erasePrimarySignature`, fix in progress). The remaining jobs were pending when the PR merged and were not observed.

The build-hygiene skill's stale ktlint paragraph was fixed by the orchestrator (untracked file in the main checkout).
