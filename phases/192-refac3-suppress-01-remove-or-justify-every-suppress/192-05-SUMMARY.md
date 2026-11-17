---
phase: 192-refac3-suppress-01-remove-or-justify-every-suppress
plan: 05
completed: 2026-11-17
---

# 192-05 Summary: closing

- No allow-list or ceiling change was needed: budget already equals the real count (19), the allow-list holds only the 4 fixture-input entries, guard exit 0, its 19 unit tests pass (see 192-05-FINAL.md).
- Added the contributor rule (reason comment required, guard enforces it, budget only goes down) to `docs/contributing/ci.md` (the plan's `docs/CI.md` does not exist). Draft PR #165, not merged; draft PRs run no CI.
- Totals: 185 / 16 justified at planning time; 19 by the guard's count now, dashboard 9 with 0 unjustified.
- Removed: all max-line-length, filename, wildcard, UnstableApiUsage, NOTHING_TO_INLINE, UNUSED_PARAMETER and most UNCHECKED_CAST cases (earlier PRs). Justified: the 9 dashboard cases, 2 Scala `@nowarn`. Deferred: none.
- Dashboard owner: no change needed, numbers follow origin/main.
- Ticking REFAC3-SUPPRESS-01 / Phase 192 waits for PR #165 to merge (the rule line must be on main).
