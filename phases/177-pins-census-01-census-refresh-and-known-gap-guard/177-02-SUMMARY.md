---
phase: 177-pins-census-01-census-refresh-and-known-gap-guard
plan: 02
status: complete
requirements: [PINS-02]
---

# 177-02 Summary

Delivered by PR #64 (merged 2026-11-15, f62c58ee1, "ci: fail the build on unmarked pins and keep the pin count one-way"). Verified in a detached worktree of origin/main:
- `.github/scripts/check_known_gaps.py`, `.github/scripts/test_check_known_gaps.py` and `.github/known-gaps-budget.txt` exist; the 15 unit tests pass; the script exits 0 on main ("62 known gaps, budget is 69").
- `ci.yml` lint job runs the script (step "Known gaps are marked and never grow"); the script's tests run through the existing `unittest discover -p 'test_*.py'` step.
- The two Deep tests carry `KNOWN-GAP:` markers; `docs/contributing/test-pins.md` was updated.

Left open (not claimed done):
- The budget is 69 but the count is 62; the script asks to lower it. That is a one-line follow-up, not done here.
- The 16 spike files are still on the script's allow-list (`backlog 999.4`), but PR #58 removed their `@Disabled`, so those entries are now dead. The script does not fail on them because the files exist.
- Phase 177 as a whole is not closed: 177-01 is `status: partial`.
