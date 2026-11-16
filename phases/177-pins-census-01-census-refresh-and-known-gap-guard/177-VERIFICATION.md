---
phase: 177-pins-census-01
verified: 2026-11-16
status: partial
---

# Phase 177 verification: PINS-CENSUS-01

Goal: pins are measured, owned, and CI makes the count one-way. Checked against origin/main, read-only.

## Requirements

| Req | Status | Evidence |
|---|---|---|
| PINS-02 (guard + budget + CI) | VERIFIED | PR #64 merged 2026-11-15T11:12:04Z, `f62c58ee1` (14 checks SUCCESS). On main: `.github/scripts/check_known_gaps.py`, `.github/scripts/test_check_known_gaps.py`, `.github/known-gaps-budget.txt`. `ci.yml` line 128: step "Known gaps are marked and never grow" runs `python3 -I .github/scripts/check_known_gaps.py`. Follow-ups: `842888a5a`, `4b7622865` (strict ratchet, dead spike allow-list dropped), budget-lowering commits (`0f86f772e`, `e0818b850`, `fde1adaa0`). Budget is now 48; my count on main: 24 `KNOWN-GAP:` source lines + 24 `knownGapReason=` fixture keys = 48 (ratchet tight) |
| PINS-01 (census) | PARTIAL | `CENSUS.md` exists (63 rows). Plan 177-01 is `status: partial`: the -jar twins, kotlinx-html and ktor star-projection rows were not run (read only); 8 rows `ran`. Not "all 68", and the census is stale (main is at 48 pins after later fixes); never refreshed after 178 |

## Success criteria

1. CENSUS.md lists all 68 pins with evidence and owner: PARTIAL (63 rows at a695335b3 = 22 + 39 + 2; owners assigned; run step skipped).
2. Guard exits 1 on a bare `@Disabled`, malformed marker, count above budget, stale allow-list entry; exits 0 on main; runs in lint: VERIFIED by reading the script (marker, budget and `@Disabled` rules present; `ALLOW_LIST = {}`) and the ci.yml step. The "stale allow-list entry" rule is moot since the allow-list is empty. I did not execute the script on a full checkout (my partial archive was not valid); the 177-02 summary reports 15 unit tests pass and exit 0, and PR #64 CI was green.
3. Deep tests carry markers; spikes allow-listed: SUPERSEDED. Deep markers added; the spike allow-list was removed after PR #58 stripped the spike `@Disabled`.

## Gaps

- ROADMAP: 177-01 and the phase line are `[ ]`; PINS-01 and PINS-02 are `[ ]`. PINS-02 can be checked; PINS-01 stays open.
- The census run step was never executed (needs a CI or scratch-branch leg); the census is out of date versus main.
- No completed CI run on main after the last budget commit was found (latest main runs were cancelled or in progress).
- I did not run the guard or its tests.
