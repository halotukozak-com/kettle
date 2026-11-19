# 168 Baseline: check_repo_files on origin/main

Date: 2026-11-19. Repo: /Users/bartlomiejkozak/IdeaProjects/kettle-wt-168, branch `docs/repo-files`, commit c47e428cedcef6cdf2bc5621cd627148d661a425 (origin/main).

## Licence reference

- Source: https://www.apache.org/licenses/LICENSE-2.0.txt, downloaded with curl into an empty scratchpad directory (`apache-ref/`), treated as data only. No offline fallback needed.
- Reference sha256: cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30
- Repo LICENSE sha256: cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30 (byte-identical, unchanged canonical text)

## Command

```
python3 -I /Users/bartlomiejkozak/IdeaProjects/kettle/.planning/tools/check_repo_files.py all /Users/bartlomiejkozak/IdeaProjects/kettle-wt-168 --reference <scratchpad>/apache-ref/LICENSE-2.0.txt
```

## Output (verbatim, exit 1)

```
PASS license
PASS headers
PASS notice
PASS readme
FAIL files
  CONTRIBUTING.md: missing
  SECURITY.md: missing
  .github/PULL_REQUEST_TEMPLATE.md: missing
  .github/ISSUE_TEMPLATE/config.yml: missing
  .github/ISSUE_TEMPLATE/*.yml: no issue form besides config.yml
FAIL contributing-vs-ci
  CONTRIBUTING.md: missing
FAIL templates
  .github/ISSUE_TEMPLATE: no templates
  .github/PULL_REQUEST_TEMPLATE.md: missing or empty
PASS text-hygiene
PASS links
```

## Notes

- `text-hygiene` passes today only because the files it scans (CONTRIBUTING.md, SECURITY.md, PR template) do not exist yet; missing files are reported by `files`, not here. It becomes meaningful once plans 02-04 add them.
- Unit tests: `cd .planning/tools && python3 -m unittest test_check_repo_files` (35 tests, OK). Run without `-I`: with `-I` the working directory is not on `sys.path`, so `-m unittest` cannot import the test module.
- No finding for LICENSE or headers; no repository file was changed.
