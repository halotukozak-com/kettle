---
phase: 195-publish-01-release-version-and-artifacts
verified: 2026-12-08
status: passed
score: 4/4 success criteria verified
---

# Phase 195: PUBLISH-01 Verification

**Goal:** A release version can come from a tag without touching the snapshot default, and every published module ships the artifact set Maven Central requires.
**Method:** evidence only, from `origin/main` (fc66ab69e), PRs and runs. No builds were run.

| # | Success criterion | Status | Evidence |
|---|---|---|---|
| 1 | `release_version.py` maps tags, rejects malformed ones, tests first | VERIFIED | `.github/scripts/release_version.py` and `test_release_version.py` on main; PR #71 merged 2026-11-15 (713e95610); red commit preceded the script per 195-01 summary. CI `matrix` job runs `python3 -I -m unittest discover -s .github/scripts -p 'test_*.py'` (ci.yml line 66). `release.yml` calls the script for the version and `--is-prerelease`. |
| 2 | `-PreleaseVersion` sets every module version; default stays `0.1.0-SNAPSHOT` | VERIFIED | Root `build.gradle.kts` on main: `version = releaseVersion?.also(::requireReleaseVersion) ?: "0.1.0-SNAPSHOT"`; snapshot and non-semver values rejected (lines 14-24). |
| 3 | main, sources, javadoc jars, POM, module metadata for every publishable module; checker fails when missing | VERIFIED | PR #324 merged 2026-11-26 (0f343b6a2): `withSourcesJar()` and `withJavadocJar()`; 11 modules now (roadmap said 10, `kettle-runtime-reflect` was added). `check_publication.py` and `test_check_publication.py` are on main (delivered by PR #351, not in this phase, after the 195-02 decision to keep it local). It runs in `publish-dry-run.yml` and in `release.yml` ("Check the published tree"). Release run 48055886405 passed that step. |
| 4 | Nothing uploaded | VERIFIED | Phase's own PRs (#71, #324) add no upload path; uploads arrived later behind three guards (phase 196). |

## Notes
- The criterion "enforced by a test and a checker" was only local when 195-02 closed; it is now met on main through #351 and the dry run.
- Plain javadoc jar (Dokka deferred) is an accepted decision, not a gap.

## Requirement
PUBLISH-01: fully delivered, safe to tick.
