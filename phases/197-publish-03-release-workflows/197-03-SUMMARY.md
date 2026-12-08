---
phase: 197-publish-03-release-workflows
plan: 03
subsystem: ci
tags: [release, workflow, environment, docs]
requires: [197-02, 196-03]
status: complete (reconstructed from evidence, 2026-12-08; design differs from the plan)
---

# Phase 197 Plan 03: Release workflow, environment, docs

Written after the fact from `origin/main`, PRs and workflow runs; the plan was not executed as written.

## What shipped
- `.github/workflows/release.yml`, started by a `v*` tag (and `workflow_dispatch` on a tag). Two jobs:
  - `gate`: reads no secret. Version from `release_version.py`; commit must be on `main`; a final release also needs
    `kettleDocsReleaseVersion` to match and a successful `ci.yml` run on the commit.
  - `publish`: GitHub-hosted, `environment: release`, the only job reading secrets. Publishes the Gradle modules, the sbt 1.x,
    sbt 2.x and Mill plugins into one tree, runs `check_publication.py --require-signatures --verify-gpg`, uploads the
    `USER_MANAGED` bundle to Central, runs `publishPlugins`, then creates the GitHub release (pre-release flag from the tag).
- `docs/contributing/release.md` describes the flow, secrets by name, command order and checklist (not `docs/PUBLISHING.md`).
- Environment `release` (user checkpoint done): required reviewer, deployment policy branch `main` and tag `v*`; active
  rulesets for branches and tags.

## Pull requests and commits (all merged, 2026-12-08)
- #386 `cd4d62e06` Add a release workflow started by a v* tag (with `067555ea5` runner-rule wording).
- #389 `9ea7e4c56` a `ci` job branch protection can require.
- #392 `3ee042be3` Derive the release version with `release_version.py`.
- #394 `a1725ce75`, `e4229e71c`, `e923da9d6`, `a121293d3` (merge 36abfe73f): release on a `v*` tag only, a pre-release tag is the trial
  run; green CI required only of finals; an existing GitHub release is kept.

## Evidence
- Release run 48055886405 (tag v1.0.0-RC1, head 76ce4667c): `gate` and `publish` success; Central upload "passed validation"
  as `USER_MANAGED`; plugin-portal step and GitHub release step succeeded; GitHub pre-release `v1.0.0-RC1` exists.

## Deviations from the plan
- No `workflow_call` on `ci.yml` and no `verify`/`gate`/`github-release` job split; CI gate is a run lookup, final releases only.
- No `workflow_dispatch` inputs `tag` / `publishing_type`; trial runs are pre-release tags.
- Secret names follow the org secrets (`PGP_*`, `SONATYPE_*`, `GRADLE_PUBLISH_*`).
- Open: PR #400 (publish the Central deployment automatically) is not merged; first Gradle-plugin publication awaits approval by Gradle engineers.
