# Phase 168 Plan 01: Repo-files checker Summary

A local, test-first checker (`.planning/tools/check_repo_files.py`, 35 unit tests) that turns each DOCS-04 criterion into a pass/fail line, plus a baseline of its output on origin/main.

## Tasks

1. Failing tests written first (RED: module missing).
2. Checker implemented (GREEN, 35 tests OK), worktree `/Users/bartlomiejkozak/IdeaProjects/kettle-wt-168` on `docs/repo-files` created from origin/main (c47e428ce), baseline recorded in `168-BASELINE.md`.

## Result

- LICENSE sha256 equals the apache.org reference (cfc7749b...523d30); headers: zero licence header lines; NOTICE and README licence line pass.
- Fail today only for missing files: CONTRIBUTING.md, SECURITY.md, PR template, issue template config and forms.

## Deviations

- Unit tests run without `-I` (with `-I` the cwd is not on sys.path, so `-m unittest` cannot import the module); the checker itself runs under `-I`.
- `text-hygiene` skips missing files, so it passes today; `files` reports the absence.
- Commits of the planning files were denied by the permission classifier in this session; files are on disk uncommitted in `.planning` (branch `planning`).

## Self-Check: PASSED (files exist; commits pending, see above)
