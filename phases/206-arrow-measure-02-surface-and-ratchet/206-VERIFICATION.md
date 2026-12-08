---
phase: 206-arrow-measure-02-surface-and-ratchet
verified: 2026-12-08
status: gaps_found
verdict: PARTIAL
score: 1/4 PASS, 1 FAIL, 2 NOT PROVEN
requirements: [ARROW-02]
---

# Phase 206 (ARROW-MEASURE-02) Verification

Verified against `origin/main` fc66ab69e in a detached worktree (removed afterwards). SUMMARY text was not used as evidence.

## Cited commits and PRs

| Item | State |
|---|---|
| PR #179 (whole-surface scalac helper) | MERGED, merge commit 89b137a60 is an ancestor of origin/main |
| PR #180 (Gradle/sbt/Mill on arrow-core + arrow-fx-coroutines) | MERGED, 93274dc9f on main |
| PR #181 (runtime smoke) | MERGED, e175bce82 on main |
| PR #79 (ClassTag fix) | MERGED, 7abc8243b on main |
| Branch commits 5823bdcbe, 826ba0fa6, e026589a5, 253473b19, 164a6853a, dffbfe786 | not ancestors of main (squash-merged; content is in the merge commits) |
| Plans 04, 05, 06 | no repo commit by design; all edits live under `~/gsd-dashboard` (untracked, outside the repo) |

Plan 206-03 frontmatter says `requirements: [ARROW-03]`; that is a typo (ARROW-03 is Phase 207). It delivers ARROW-02 work.

## Success criteria

| # | Criterion | Verdict | Evidence |
|---|---|---|---|
| 1 | A generated Scala file references EVERY emitted public member of every in-scope module; scalac -Werror compiles it; failures recorded per cause | FAIL | Helper `DerivedSurfaceScalac.kt` exists and `DerivedSurfaceScalacTest` ran green here (7 tests). But the helper by design leaves members unreferenced: local `arrow-failures.json` lane `consumer-arrow-core` shows members=1190, ok=760, unreferenced=430 (36%); the original measurement had 368 of 919 (overloads with same arity, context parameters, abstract constructors). The criterion text says every member. Three lanes (arrow-optics-compose, arrow-stack, arrow-version-catalog) are `measured: false`. The module-wide run exists only in an untracked scratch overlay (`ScratchArrowConsumerDumpTest`), not in the repo. |
| 2 | Real-JVM smoke per module, one representative per derived package; the 4 ClassTag variants pass after PR #79 | PASS for the ClassTag part, mechanism PASS | `DerivedSurfaceSmoke.kt` on main; I ran `DerivedSurfaceSmokeTest` (14 tests), `ReifiedClassTagSmokeTest` (6) and `ReifiedSuspendClassTagSmokeTest` (3), all green. Per-module smoke across all modules was run only by the out-of-repo scratch overlay (dashboard JSON smoke counts: arrow-core 3/3 ok); not reproducible from the repo. |
| 3 | Gradle, sbt and Mill each resolve and derive arrow-core plus one more module | NOT PROVEN | Tests exist on main: `ArrowSecondModuleTransformAcceptanceTest`, `MillPluginArrowSecondModuleValidationTest`, `SbtPluginArrowSecondModuleValidationTest`. I did not run them (network and launchers; disk 1.4 GB left). Only evidence of a green run is the local dashboard JSON (6 `build-tool-*` lanes, `outcome: ok`, Arrow 2.3.0). The CI step that uploaded the per-tool `.tsv` was later removed (commit 1d6a3f292, "Stop uploading test reports from CI"), so the result is not retrievable from CI artifacts. |
| 4 | `measure-arrow.sh` and the dashboard Arrow tab report every lane in one JSON schema and that JSON is the only source Phase 215 reads | NOT PROVEN | Schema v2 is present in `~/gsd-dashboard/arrow-failures.json` (lane, emitted, refused, scalac_failures, runtime_failures, causes, surface_causes). `measure-arrow.sh`, `arrow-build.py` and the JSON are untracked files outside the repo. Decision `arrow-ratchet-location` = `dashboard-only`, so CI cannot read it; Phase 215 (the reader) is not built, so "only source Phase 215 reads" cannot be checked. |

## Other findings

- The widened smoke helper (what produced the no-candidate reasons) is not in the repo; ARROW-14 (Phase 235) tracks that.
- In-repo `DerivedSurfaceSmokeTest` passes today, so the "3 failing tests under the widened helper" in plan 06 concern only the scratch overlay.
- 206-03 SUMMARY says CI uploads `**/build/arrow-build-tools/*.tsv`; `grep -rn arrow-build-tools .github` finds nothing on main (superseded).

## Requirements

- ARROW-02: PARTIAL. Do not tick. Missing: every-member reference (36% of arrow-core members unreferenced), measured lanes for the three excluded modules, in-repo reproducibility of the module-wide scalac and smoke run, a CI-readable ratchet source.

## Gaps

1. Unreferenced members (overload/context-parameter/abstract-constructor cases) mean criterion 1 is not met as written; either extend the reference forms or reword the criterion with approval.
2. Module-wide scalac and smoke runs live only in untracked dashboard scripts.
3. Build-tool results have no retrievable CI evidence.
