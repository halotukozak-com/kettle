---
phase: 209-arrow-reified-01-reified-widening
verified: 2026-12-08
status: gaps_found
verdict: PARTIAL
score: 1/2 PASS, 1 FAIL (plans 209-05 and 209-06 not executed)
requirements: [ARROW-05]
---

# Phase 209 (ARROW-REIFIED-01) Verification

Verified against `origin/main` fc66ab69e in a detached worktree (removed afterwards).

## Cited commits and PRs

| Item | State |
|---|---|
| PR #270 (209-02 source-lane gate) | MERGED (996bd6ba5); commits 5b4e95fd3, d6175ab53 on main. SUMMARY cites head `5b5c6a9b0`, which does not exist in the repo (typo; the real head commits are on main) |
| PR #271 (209-04 suspend reified) | MERGED (250e5a0b9); 7d7562e83, e42ad7557, 32d542b78 on main |
| PR #297 (209-03 companion members) | MERGED, 6f4fb661a on main |
| 209-01 | measurement only (no commit, as stated) |
| 209-05 (`as?` marker), 209-06 (closure, intended-negatives list, guard pins, docs) | PLAN only, no SUMMARY, not executed |

## Success criteria

| # | Criterion | Verdict | Evidence |
|---|---|---|---|
| 1 | Consumer lane `reified` is 0 and the source lane variant is 0, or each entry is on the intended-negatives list with user approval; the ClassTag variants pass the real-JVM smoke | FAIL | Local `arrow-failures.json` (2026-11-26): consumer `reified` = 2 in `consumer-arrow-raise-ktor-server` (`RespondOrRaise.respondOrRaise`), plugin-source `reified` = 1 (`ErrorHandlers.catch`); both marked `planned 151-66..69`, not on any approved intended-negatives list (209-06 was never executed; no list file in the repo, `docs/guide/unsupported-constructs.md` lines 16-30 list refusals in prose only). The 54 typeOf rows were moved to Phase 225 (decision `reified-typeof-intended-negative-until-225` = fold-in) and are gone from the JSON. Source lane went 9 to 3 to 1. The ClassTag smoke part passes: I ran `ReifiedClassTagSmokeTest` (6 tests) and `ReifiedSuspendClassTagSmokeTest` (3 tests), all green. arrow-resilience 3 to 0 (209-04) is consistent with the JSON. |
| 2 | Every reified function in the other modules gets a verdict (works, intended negative, new plan) | PASS | `209-01-MEASUREMENT.md` section 4 "Verdict table (every census `reified` row once)" assigns each row an owner. Deliverables behind the verdicts exist on main: fixtures `reified-companion-member(-jar)`, `reified-suspend-retry-kclass(-jar)`, `reified-inline-lambda-*` (incl. switch guard control), `reified-safe-cast-*`, `unsup151-19-control-nested-class-reified-member(-jar)`. Weakness: verdicts for the three remaining entries are "intended negative" proposals without recorded user approval. |

## Not delivered

- 209-05: `as?` marker rewrite (1 Arrow function, `Reflection.instance`). Not built; D4 was never settled.
- 209-06: final measurement, committed intended-negatives list, guard pins per remaining refusal, docs rewrite. Not executed.
- Test pins quoted in SUMMARYs that I could not find: `ReifiedMarkerScanTest` exists only as a bytecode-side file in metadata-frontend (the SUMMARY already notes the plugin-side one does not exist).

## Requirements

- ARROW-05 ("Reified inline functions work or are approved intended negatives, and no ClassTag variant throws at runtime"): PARTIAL. The "no ClassTag variant throws" half is verified; the "work or approved negatives" half is not (3 refusals unowned by an approval). Do not tick.
