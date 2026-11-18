# 226-02 summary

ktlint is bumped to 2.0.0-ALPHA-4 and the unparseable list is emptied (PR #200, merged by the user 2026-11-18, with 9 CI jobs still running at merge; the stale post-merge runs were cancelled, so the matrix result was never observed for that head).

- All 154 changed .kt files were in the former `unparseable.txt`; 0 of the files ktlint 1.8 already checked changed (measured before merge).
- `ktlintFormat`'s indent autofix crashes on three files; they were fixed by hand.
- Rules disabled by user decision: `when-entry-bracing` (its autofix drops a guarded entry's type condition) and `property-naming` (SCREAMING_CASE companion constants); `function-naming` is exempted per file for `NES`.
- No suppress was added; justifications sit directly above `@Suppress`.
- Gap: the ktlint release asset has no SHA-256 entry (threat T-226-01 not mitigated).
- Not compared: ktlint 1.8 vs 2.0 default rule lists.
