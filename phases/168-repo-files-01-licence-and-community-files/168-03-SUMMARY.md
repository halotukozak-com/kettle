# Phase 168 Plan 03: SECURITY.md Summary

SECURITY.md added at the repo root with GitHub private vulnerability reporting as the single channel, no e-mail, no response-time promise.

## Commits (branch docs/repo-files, worktree kettle-wt-168, not pushed)

- dfdb21ad0 docs: add SECURITY.md (SECURITY.md only)

## Facts and sources

- Contact: dashboard `security-contact` = github-advisory (answered). URL https://github.com/halotukozak-com/kettle/security/advisories/new appears exactly once.
- Supported versions: build version is `0.1.0-SNAPSHOT` (build.gradle.kts, `releaseVersion` unset); tags v0.x are milestone tags, not published releases. Page says pre-1.0, fixes on `main`, latest release only once releases exist. Tested combinations point to docs/COMPATIBILITY.md.

## Private reporting setting

`gh api repos/halotukozak-com/kettle/private-vulnerability-reporting` returns 404 (not enabled; private repository). Dashboard `private-reporting-enabled` = user-before-public (answered), so the setting was NOT changed. The page phrases the link as the channel the project uses and does not claim it is enabled.

Open user action: enable private vulnerability reporting (Settings, Code security) before the repository goes public.

## Checker

- text-hygiene (whole repo; the checker takes no file argument, the plan's `text-hygiene . SECURITY.md` form prints usage and exits 2): PASS, including the advisories/new URL check.
- files: still FAIL only for the PR template and issue templates (plan 04); SECURITY.md and CONTRIBUTING.md now present.

## Deviations

None beyond the checker invocation form noted above.

## Self-Check: PASSED
