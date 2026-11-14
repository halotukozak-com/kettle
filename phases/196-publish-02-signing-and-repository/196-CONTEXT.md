# Phase 196: Signing and Repository Targets - Context

**Gathered:** 2026-11-14 (planning only; nothing executed)
**Requirements:** PUBLISH-02
**Depends on:** Phase 195 (and through it Phase 170, which supplies `check_publication.py` and `docs/PUBLISHING.md`; not on main yet)

## Goal

Artifacts are signed with an in-memory key supplied only through the environment, and the two remote targets (Maven Central through the Central Publisher Portal, Gradle plugin portal for the plugin) are configured so that nothing can be uploaded without credentials and an explicit release flag.

## Decisions already made

- Licence: Apache-2.0 (user decision 2026-11-14; PR #62). The licence entry in every POM is Phase 170 plan 04.
- First published tag is `v1.0.0`. Tags stay local until then; rehearsals use pre-release or staging versions only and never publish a final version.
- The repository stays private until `v1.0.0`. No account, token, key or secret is created by an agent; each is a user-action checkpoint named in the plan that needs it.
- Decided by the user 2026-11-14 (`.planning/DECISIONS-2026-11-14.md`, final, not asked again): publishing namespace `com.halotukozak` (same as alpaca, Sonatype Central); no licence headers in sources; security contact is GitHub private vulnerability reporting (no mailbox); jobs with secrets run on GitHub-hosted runners only; v0.28 also publishes the sbt and Mill plugins, once their launchers are verified on a GitHub-hosted runner. What stays a user action is credentials, tokens, keys and repository settings only.
- Secrets are only ever read from the environment (`ORG_GRADLE_PROJECT_*` or named env variables); no key, token or password is written to a file in the repository, a log, a plan or a commit message.

## Verified starting facts (read-only grep, 2026-11-14)

- Root `build.gradle.kts` sets `version = "0.1.0-SNAPSHOT"` (line 11); the `-SNAPSHOT` suffix is load-bearing for the `kettleTestRepo` changing-module fixtures, so a release version must be an opt-in override, not a replacement of the default.
- `val publishableModules` (root `build.gradle.kts` line 26) lists 10 modules: kettle-model, -util, -mapper, -tasty-emitter, -compiler-plugin, -gradle-plugin, -consumer, -metadata-frontend, -consumer-support, -runtime. `kettle-testkit`, `kettle-coroutines-runtime` and `examples/` are not published.
- Only `maven-publish` is applied, with the one `kettleTestRepo` repository pointing at `build/kettle-test-repo`. There is no `signing` plugin, no sources or javadoc jar configuration, no remote repository in any `*.kts` (grep over all build scripts).
- `kettle-gradle-plugin` applies `java-gradle-plugin` (it generates its own `pluginMaven` and marker publications); `gradlePlugin { }` is at `kettle-gradle-plugin/build.gradle.kts:22`. No `com.gradle.plugin-publish` plugin is applied.
- `kettle-sbt-plugin/` (build.sbt) and `kettle-mill-plugin/` (build.mill) are separate builds outside Gradle; Phase 170 plan 03 aligns their metadata only. Both hard-code `kettleVersion = "0.1.0-SNAPSHOT"` by hand and publish to the local `kettle-test-repo`; on CI the launchers are `/usr/local/bin/sbt` and `/usr/local/bin/mill` on the self-hosted runners only (ci.yml lines 369-374), so hosted-runner availability is unverified.
- Workflows: `.github/workflows/ci.yml` (push to main and pull_request, every job `runs-on: self-hosted`, header comment: several self-hosted runners share one machine) and `scala-nightly.yml` (also self-hosted). No workflow is triggered by tags and none uses `secrets.` for publishing. `.github/actions/maven-mirror` exists; `.github/scripts/` holds `scala_legs.py` and `failing_tests.py` (Python, stdlib, unittest style).
- Phase 170 (v0.24) plans: `check_publication.py` under `.github/scripts`, shared `pom { }` metadata, `docs/PUBLISHING.md`, licence in POMs. v0.28 reuses all of them and does not redo them.
- Gradle has no first-party Central Portal upload. Candidate mechanisms to compare in plan 02: a community Gradle publishing plugin, JReleaser, or a hand-built bundle zip uploaded to the portal HTTP API (staged as `USER_MANAGED` or `AUTOMATIC`). The comparison is a spike with a recorded decision, not a pre-decided choice.
- The Gradle plugin portal requires `com.gradle.plugin-publish` and its key and secret (`gradle.publish.key`, `gradle.publish.secret`); it offers `publishPlugins --validate-only` and no staging.

## Out of scope

No workflow files (Phase 197). Creating the Central namespace, portal account, tokens or the signing key (user actions). Nothing else: sbt and Mill artifact publication is IN scope (user decision 2026-11-14) as plan 196-03, conditional on the launchers being verified on a GitHub-hosted runner.
