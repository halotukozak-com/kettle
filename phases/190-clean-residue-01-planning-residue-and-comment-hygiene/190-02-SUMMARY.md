# 190-02 summary: non-code residue

Outcome: no change needed. On main (17e58f454, 2026-11-18) the non-code files in scope are already free of phase, plan and requirement citations. The 190-01 census was taken against an older main and is stale for them. The orchestrator re-checked with `git grep` over .gitignore, .github, verify.sh, *.sbt, gradle.properties and docs: no hits except SIP-54 (a real proposal name) and fixture names in suppress-allowlist.

- `scripts/blanket-gate.sh` no longer exists; the arrow baseline moved to `kettle-compiler-plugin/src/test/resources/arrow-baseline/`.
- PR #126 (`scripts/check-residue.py`) was closed, not merged, so the plan's `--check` command does not exist; equivalent greps were used.
- Kept on purpose: the `.planning` ignore pattern, `.planning/**` in select_tests.py and its test, the scala-cli version in ci.yml, release tag examples.
- docs/* skipped per the plan's blocker (167 open). Open rows: `docs/guide/feature-parity.md:339` milestone label; `docs/contributing/ci.md` lines 7 and 157 mention `.planning/` (decide reword vs keep).
- No PR, no CI run, no commit. CLEAN-02 not complete (code slice remains).

Before 190-03: refresh the census rows; many are stale.
