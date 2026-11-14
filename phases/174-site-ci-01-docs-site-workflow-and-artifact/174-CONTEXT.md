# Phase 174: SITE-CI-01 - Docs Site Workflow and Preview Artifact

**Milestone:** v0.31 Documentation Site

## Goal

CI builds the site on every pull request and on main, fails on a broken link or a failed build, and uploads the built site as an artifact for preview. A deploy job exists but is switched off, and nothing is exposed.

## Decisions

- New workflow `.github/workflows/docs-site.yml` with its own path filter (`site/**`, `docs/**`, the workflow itself). Jobs: `build` (Node 22 from `site/.nvmrc`, `npm ci`, `CHECK_LINKS=true npm run build`, sync tests, upload `site/dist` with `actions/upload-pages-artifact` or `upload-artifact`), `deploy` guarded by `if: false` and a comment saying it is switched on in the public-release milestone (v1.0.0) together with the repository setting "Pages source: GitHub Actions".
- Artifact: plain `actions/upload-artifact` of `site/dist` named `site-preview`, retention 14 days, so a reviewer downloads and opens `index.html` through `npx serve` or a local server (documented in `site/README.md`). The Pages-specific artifact action is used only by the guarded deploy job.
- Existing `ci.yml` path filter currently runs the full Gradle matrix for any non-Markdown change, so `site/**` would trigger it. Add `!site/**` there; the CI selector tests and `docs/contributing/ci.md` are updated accordingly.
- Runner: `ubuntu-latest` (decided at planning: the job uses no secrets, and self-hosted runners are removed before the repository goes public); `permissions: contents: read` only.
- Action versions are pinned by full commit SHA with the version in a trailing comment, as far as the existing workflows already do so; otherwise the same style as `ci.yml`.

## Scope fence

In: the new workflow, `ci.yml` path exclusion, selector-test and CI-doc updates, `site/README.md` (how to build and preview locally).
Out: any deploy, repository settings, secrets.

## Inputs

`.github/workflows/ci.yml`, `.github/workflows/scala-nightly.yml`, `.planning/tools` selector tests (find with grep for `paths:`), Phase 171-172 output.

## Blockers

Phase 171 and 172 merged. PR #60 merged (174-02 edits `docs/contributing/ci.md`, which exists only on that branch; main has `docs/CI.md`). Changing `ci.yml` waits for a window with no conflicting open PR on that file (current ones: none known; check at execution).
