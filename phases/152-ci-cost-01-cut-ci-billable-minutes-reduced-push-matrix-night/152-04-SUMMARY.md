# Phase 152 Plan 04: Summary

Guard test plus audit-proven filter for the push/pull_request `paths` trigger; PR #248 (branch ci/push-paths-filter-guard).

## Delta found against origin/main (0391c0c53)
- Filter was `**`, `!**.md`, `docs/COMPATIBILITY.md` on both events; docs file is docs/contributing/ci.md (plan said docs/CI.md).
- Selector already treated LICENSE/NOTICE/.editorconfig/.scalafmt.conf/config as EVERYTHING (audit finding 1 was already fixed). Still wrong: docs/guide, docs/COMPATIBILITY.md, examples READMEs selected no test job.
- Tests read markdown: GuideDocsTest (docs/guide/*.md, COMPATIBILITY.md, examples READMEs), UnsupportedFeatureTest, ARROW-COVERAGE-BASELINE.md, test-resource fixture READMEs.

## Commits
- 4233e3427 test: READ list + guard test (red: 2 failures against old filter)
- 4eb170cf8 ci: filter + selector + docs (green)

## Changes
- `.github/scripts/push_paths_read.txt`, `.github/scripts/test_workflow_paths.py` (12 tests).
- ci.yml both filters: added `!renovate.json`, `!.gitignore`, then re-includes `docs/guide/*.md`, `examples/README.md`, `examples/*/README.md`, `kettle-*/src/test/resources/**/*.md`, `docs/COMPATIBILITY.md` last.
- select_tests.py: test-rest rows for those docs (examples/*/README.md also showcase); test_select_tests.py rows updated first (5 red).
- docs/contributing/ci.md updated.

## Tests
unittest discover -s .github/scripts: 182 passed. actionlint clean.

## Notes
- GitHub ordering semantics (later pattern overrides earlier) taken from the documented behaviour; ctx7 was not installed, docs not fetched live.
- Example path sets: only README.md -> no run; docs/guide/usage.md -> run; renovate.json + src change -> run.
- Written here, not in .planning, because the sandbox cannot write there.
