---
phase: 208-arrow-default-01-default-argument-collision
verified: 2026-12-08
status: gaps_found
verdict: PARTIAL
score: 1/2 PASS, 1 NOT PROVEN (plan 208-04 never executed)
requirements: [ARROW-04]
---

# Phase 208 (ARROW-DEFAULT-01) Verification

Verified against `origin/main` fc66ab69e in a detached worktree (removed afterwards).

## Cited commits and PRs

| Item | State |
|---|---|
| PR #262 (208-02), merge 3ddb23f0d | MERGED, on main |
| 6fddb9501, 60f1ec6f3, 468b76407, e2703fcc5, ecda13579 | all ancestors of origin/main |
| 208-01, 208-03 | measurement and a decision write-up; no code, no commit (as stated) |
| 208-04 | no SUMMARY; the plan (census on three legs, docs section, baseline) was not executed as a plan |

## Important context

The shipped 208-02 fix removed 10 of the 13 refusals. The 3 `fixedRate` refusals were NOT lifted by 208 (208-03 chose Branch B, "propose an intended negative"). They were later lifted by other work on main: PR #284 (aceebc08b, "Keep the Long overload when a value-class overload has the same Scala signature"), then PR #309 and related value-class-in-defaults commits, after the owner picked `duration-type` for decision `fixedrate-intended-negative`. So the criterion is met at HEAD, but not by this phase's own plans.

## Success criteria

| # | Criterion | Verdict | Evidence |
|---|---|---|---|
| 1 | `default-arg` cause is 0 in arrow-fx-coroutines and every measured module; a smoke call omitting the defaulted argument returns the Kotlin result | PASS (with attribution caveat) | `ArrowFxCoroutinesRealLibraryConsumerProofTest` on main asserts `refused.shouldBeEmpty()` on the real arrow-fx-coroutines jar (comment: "fixedRate's Duration overload keeps its own type next to the Long one") and contains a Scala-side `fixedRate(period)` test (defaulted arguments omitted, ticks through both overloads) plus a `parZip` call without the CoroutineContext. `ARROW-COVERAGE-BASELINE.md` lists `default argument | 0`. Local `arrow-failures.json` (2026-11-26) has no `default-arg` cause in any lane. I did not run the arrow-fx proof test (network, disk). Fixtures `defaultarg-declared-overload-wins-suspend`, `-generic` and their `-jar` twins exist on main. Real `raceN` call from Scala is covered by the fixture, not by the real jar. |
| 2 | Non-colliding functions keep the shipped overload strategy (javap of their API unchanged) | NOT PROVEN | Only evidence of "unchanged" is the 208-02 PR body (520 arrow-fx entries byte-identical by SHA-256), which is not in the repo. I ran `kettle-mapper` `DefaultArgumentMappingTest`: 26 tests, 0 failures, including pins "a new subset overload with the call shape of a declared overload is dropped silently, every other sibling survives", "an erased-signature collision refuses that overload ...", "an erasure-equal declared overload with different Scala parameter types still refuses the synthesized one". Those support the claim but are not a javap comparison. |

## Other findings

- 208-04 deliverables: `docs/guide/unsupported-constructs.md` section "Default argument" now describes the shipped behaviour (commit 8f2eb4cac), so the docs goal is met by other work; the census re-run on three legs and the attached before/after cause table were never produced.
- ROADMAP lines for 208-01/03/04 still show `[ ]`.

## Requirements

- ARROW-04: substantively delivered at HEAD (criterion 1 true, via 208-02 plus later value-class work), criterion 2 not independently proven. I would call it tickable only if the owner accepts the mapper pins as the "javap unchanged" evidence; otherwise PARTIAL.
