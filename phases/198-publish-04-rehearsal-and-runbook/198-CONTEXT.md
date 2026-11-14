# Phase 198: Rehearsal and Runbook - Context

**Gathered:** 2026-11-14 (planning only; nothing executed)
**Requirements:** PUBLISH-04
**Depends on:** Phase 197 (and through it Phase 170; not on main yet). Rehearsal runs from `main`, so `release.yml` must be merged by the user first

## Goal

The whole path is proven once with a pre-release or staging version that is verified and then dropped, and a runbook says how to release v1.0.0 and what is still open.

## Decisions already made

- Licence: Apache-2.0 (user decision 2026-11-14; PR #62). The licence entry in every POM is Phase 170 plan 04.
- First published tag is `v1.0.0`. Tags stay local until then; rehearsals use pre-release or staging versions only and never publish a final version.
- The repository stays private until `v1.0.0`. No account, token, key or secret is created by an agent; each is a user-action checkpoint named in the plan that needs it.
- Decided by the user 2026-11-14 (`.planning/DECISIONS-2026-11-14.md`, final, not asked again): publishing namespace `com.halotukozak` (same as alpaca, Sonatype Central); no licence headers in sources; security contact is GitHub private vulnerability reporting (no mailbox); jobs with secrets run on GitHub-hosted runners only; v0.28 also publishes the sbt and Mill plugins, once their launchers are verified on a GitHub-hosted runner. What stays a user action is credentials, tokens, keys and repository settings only.

## Verified starting facts (read-only grep, 2026-11-14)

- Root `build.gradle.kts` sets `version = "0.1.0-SNAPSHOT"` (line 11); the `-SNAPSHOT` suffix is load-bearing for the `kettleTestRepo` changing-module fixtures, so a release version must be an opt-in override, not a replacement of the default.
- `val publishableModules` (root `build.gradle.kts` line 26) lists 10 modules: kettle-model, -util, -mapper, -tasty-emitter, -compiler-plugin, -gradle-plugin, -consumer, -metadata-frontend, -consumer-support, -runtime. `kettle-testkit`, `kettle-coroutines-runtime` and `examples/` are not published.
- Only `maven-publish` is applied, with the one `kettleTestRepo` repository pointing at `build/kettle-test-repo`. There is no `signing` plugin, no sources or javadoc jar configuration, no remote repository in any `*.kts` (grep over all build scripts).
- `kettle-gradle-plugin` applies `java-gradle-plugin` (it generates its own `pluginMaven` and marker publications); `gradlePlugin { }` is at `kettle-gradle-plugin/build.gradle.kts:22`. No `com.gradle.plugin-publish` plugin is applied.
- `kettle-sbt-plugin/` (build.sbt) and `kettle-mill-plugin/` (build.mill) are separate builds outside Gradle; Phase 170 plan 03 aligns their metadata only.
- Workflows: `.github/workflows/ci.yml` (push to main and pull_request, every job `runs-on: self-hosted`, header comment: several self-hosted runners share one machine) and `scala-nightly.yml` (also self-hosted). No workflow is triggered by tags and none uses `secrets.` for publishing. `.github/actions/maven-mirror` exists; `.github/scripts/` holds `scala_legs.py` and `failing_tests.py` (Python, stdlib, unittest style).
- Phase 170 (v0.24) plans: `check_publication.py` under `.github/scripts`, shared `pom { }` metadata, `docs/PUBLISHING.md`, licence in POMs. v0.28 reuses all of them and does not redo them.
- Central deployments are immutable once released; a Central Portal deployment in `USER_MANAGED` state can be inspected and dropped, which is the only reversible rehearsal. The plugin portal has `--validate-only` and no staging, so its real upload is first exercised at v1.0.0 (a recorded residual risk).

## Out of scope

Releasing `v1.0.0` (next milestone). Making the repository public.
