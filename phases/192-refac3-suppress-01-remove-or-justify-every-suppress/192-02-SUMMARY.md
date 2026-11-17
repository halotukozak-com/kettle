---
phase: 192-refac3-suppress-01-remove-or-justify-every-suppress
plan: 02
completed: 2026-11-17
status: obsolete-no-work-needed
---

# 192-02 Summary: max-line-length suppresses

## Finding

At origin/main (d101e109d) there are 0 `ktlint:standard:max-line-length` suppresses (the plan's 134-case pool no longer exists). Commits e04c4a218 (ktlint ignores back-ticked test names for max-line-length) and 27c5ef028 (remove or justify suppresses in main and test code) removed them. `git grep` for max-line-length across `*.kt`, `*.txt` and `*.py` (excluding vendored Arrow) finds nothing, the suppress allow-list holds only 4 fixture entries (UNCHECKED_CAST), and `.github/suppress-budget.txt` is 19. `check_suppress_justification.py` exits 0.

## Not done

- No batch table, no code changes, no PR: nothing to remove.
- The editorconfig checkpoint decision (Task 1) is moot.
- Remaining suppresses (13 `@Suppress` lines outside Arrow) belong to 192-03/04.
