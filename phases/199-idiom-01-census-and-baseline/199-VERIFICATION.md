---
phase: 199-idiom-01-census-and-baseline
verified: 2026-11-16
status: partial
score: 2/3 roadmap criteria fully verified, 1 with gaps
---

# Phase 199 verification: IDIOM-01 census and baseline

Goal: a script-backed census, a measured baseline and one ranked list the user approves. Verified against `.planning/` (planning branch) and `origin/main` (fetched 2026-11-16). No Gradle or full suites were run.

## Requirement table

| Item | Status | Evidence |
|---|---|---|
| SC1: `kotlin_census.py` counts every lens over `src/main`, comments and strings stripped, tests first | VERIFIED | `.planning/tools/kotlin_census.py` and `test_kotlin_census.py` exist (history: `7209cc2e5` on the planning branch). `python3 -I -m unittest discover -s .planning/tools` re-run now: `OK`. The script runs against the current checkout and prints the per-module table. Test-first order is only claimed in SUMMARY (RED/GREEN commits "done earlier"); not independently checked. |
| SC2: BASELINE.md per-module table over the file set plus CI test counts | VERIFIED (with a drift note) | BASELINE.md has the 17-lens per-module table (124 files, 24549 lines, not the roadmap's 123, drift explained in the file) and a test-count table. Commit `bea0ddf0b` (PR #52 merge) and CI run 43613751912 (head `a695335b3`, event push, conclusion `success`, confirmed with `gh run view`) are real and both on `origin/main`. Test counts are from a run 11 Kotlin files behind the measured commit (disclosed). The census output re-run today differs from the table (e.g. kettle-compiler-plugin 1064 lines vs 1015, `.let` 10 vs 9) because main moved since `bea0ddf0b`; expected, not a defect. |
| SC3: RANKED-LIST.md holds every idiom row and value-class candidate with real site counts and an owning plan; user approved | PARTIAL | RANKED-LIST.md has rows R1..R11, I1, I2, V1..V6 with module, sites, risk, proof, owner. The "Approval (user, 2026-11-14)" section records decisions (a)-(d). The approval is a transcription in the planning file; no independent artifact (chat log) exists to check. Gap: V3 is "not measured, spans 14+ fields over 3 modules", so "real site counts for every row" is not met. The list counts `.let` as 102 and the file set as 123 while BASELINE (2026-11-15) says 105 and 124; the ranked list was not refreshed. |
| IDIOM-01 requirement | PARTIAL | ROADMAP.md line 805 ticks Phase 199, but the requirement line `- [ ] **IDIOM-01**` (ROADMAP.md ~1885) is still unticked. |

## Plan/summary consistency

- 199-01-SUMMARY and 199-02-SUMMARY claims checked above; deviations (script in `.planning/tools`, not `.github/scripts`, PR #65 closed) are consistent with the ROADMAP text. Nothing under `.github/scripts` for the census exists on main, matching the stated decision.
- 199-02-PLAN truth "the user approves the final order before `/gsd:new-milestone`" is satisfied only by the recorded approval text.

## Gaps

1. V3 candidate site count not measured (SC3 wording "real site counts").
2. RANKED-LIST.md numbers (123 files, `.let` 102) are older than BASELINE.md (124, 105); no refresh note on the list itself.
3. IDIOM-01 requirement checkbox still open although the phase is ticked.
4. User approval and test-first ordering rest on planning-file text only.

Status is partial: the deliverables exist and the script and CI evidence check out, but SC3 is not fully met and bookkeeping is inconsistent.
