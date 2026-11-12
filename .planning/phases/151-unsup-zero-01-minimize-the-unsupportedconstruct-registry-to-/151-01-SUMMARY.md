---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 01
subsystem: planning-evidence
tags: [census, baselines, evidence-only]
requires: []
provides:
  - "151-CENSUS.md: entry table, raise sites, pinned strings, runners, non-registry refusals, frozen baselines"
affects: [151-02, 151-03, every later lift plan]
tech-stack:
  added: []
  patterns: []
key-files:
  created:
    - .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-CENSUS.md
    - .planning/phases/151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-/151-01-SUMMARY.md
  modified: []
decisions: []
metrics:
  completed: 2026-11-12
---

# Phase 151 Plan 01: Census and frozen baselines Summary

Evidence-only census of all 18 `UnsupportedConstruct` entries (live raise sites, pinning tests, fixtures and docs) plus frozen
per-library `mapperUnsupported` baselines, taken at master `1dee3278` with no production change.

## What was measured

- 18 live enum entries (matches research). Mapper raises go through two funnels (`refuse`, `refuseAndAbort`); 39 literal
  code sites plus 2 dynamic pass-throughs (research said 45; it counted 4 comment-only lines and a KDoc line as sites).
  No bare-name uses of any entry in `src/main` (no `when` arms or imports), so retirement edits only qualified sites.
- Pinned strings and the eight `expected.warnings` fixtures are listed verbatim; the fixture runner is
  `PluginDeriveFixtureFactoryTest` (discovery) over `PluginDeriveFixtureRunner` (`PluginDeriveFixture.kt:423`), modes
  `IR_PLUGIN` and `DERIVED_JAR`; 418 fixture folders exist, none prefixed `unsup151` yet.
- Testkit proof classes for all eleven named libraries are mapped to their count prints and `shouldBeEmpty`/pinned-set
  assertions a lift must edit. Only `Http4kConsumerProofTest` prints a per-construct grouping.
- Non-registry refusals: the full `MetadataDiagnostic` raise-site table (extension property, contextual property,
  annotation class, unresolved supertype, module-level kinds) as the follow-up candidate list.
- Baselines: per-category counts for ktor-server-core (69), okio (22), sqldelight-runtime (11), kotlinx-io (3) and a
  partial split for kotest (127; 79 categorised) from committed 132/133/134 evidence.

## UNMEASURED-locally cells (CI-PENDING)

mockk (total 89, no split), arrow-fx-coroutines (total 44, no split), clikt (total 8, no split), http4k-core (no committed
total), exposed-core (last committed 76 is pre-Phase-97, stale), kotlinx-html (last committed 85 is Phase 104 vintage,
uncategorised), and kotest's remaining 48 entries. Reason: `~/.kettle/consumer-cache` is absent, so a local re-derivation
means downloading six libraries from Maven Central while sharing the Gradle pool with two other executors; the plan permits
marking such cells with the CI command rather than guessing. The CI command is recorded in the Baselines section of the
census. Recommendation for the orchestrator: have the first lift plan that needs one of these baselines add a
`groupBy { it.construct }` print (copy of `Http4kConsumerProofTest:162-170`) in its own RED task, since the proofs
otherwise print only flat totals.

## Deviations from Plan

None - plan executed as written. The Task 2 option of deriving missing baselines in a worktree was not taken (see above);
this is the plan's explicit `UNMEASURED-locally` branch, not an unresolved failure.

## Gate

`git diff --stat <base>..HEAD -- '*/src/main/*'` is empty (commit touches only the two files under
`.planning/phases/151-`). Nothing was pushed; ROADMAP, REQUIREMENTS and STATE were not edited.

## Unverified

- All `UNMEASURED-locally` baseline cells above.
- Committed per-category counts are as printed by earlier sweeps; none were re-run at HEAD.

## Self-Check: PASSED
