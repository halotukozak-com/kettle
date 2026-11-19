# Phase 168 Plan 04: Templates, README wiring and PR Summary

Issue forms, issue chooser, PR template, README/docs links and PR #241 (non-draft) for the community files.

## Commits (branch docs/repo-files)
- 4208d1eaf docs: add issue and pull request templates
- 20e786ca2 docs: link the community files from the README and the docs index
- (plans 02/03: cb6fcfd07 CONTRIBUTING.md, dfdb21ad0 SECURITY.md)

## Task 1 (TDD)
RED before the files existed: `templates` exited 1 with `.github/ISSUE_TEMPLATE: no templates` and `.github/PULL_REQUEST_TEMPLATE.md: missing or empty`. After creating bug_report.yml, feature_request.yml, config.yml, PULL_REQUEST_TEMPLATE.md: `templates` and `text-hygiene` PASS. Labels `bug` and `enhancement` exist (checked with gh label list).

## Task 2
Checker `all` (with --reference to the canonical Apache text) exit 0: PASS license, headers, notice, readme, files, contributing-vs-ci, templates, text-hygiene, links. `.github/scripts` unittest: 165 tests OK. README licence line unchanged.

## Task 3
PR https://github.com/halotukozak-com/kettle/pull/241, isDraft=false, body has headings What and why / How it was tested / Checklist. CI pending at time of writing. No comment, no review, no merge. Private vulnerability reporting setting untouched; PR body notes it must be enabled before the repo goes public.
Leak grep (commit messages, added lines, PR title+body): no real hits (only the substring "REQ" in REQUEST and the PR template path).

## Dependency-licence result (open)
169-AUDIT.md section 5 does not exist yet (plan 169-02 not run). The third-party dependency licence compatibility with Apache-2.0 is OPEN. Phase 168 must not be marked verified or complete until it closes.

## Remaining human actions
- Enable private vulnerability reporting before the repo goes public.
- After the merge, open a new PR and /issues/new/choose to see the templates render.

## Deviations
None. Requirements/roadmap/state steps skipped as instructed.
