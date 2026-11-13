---
phase: 105-property-function-name-split-resolution-or-disclosure
plan: 02
subsystem: build-gate / docs / bookkeeping
tags: [gate-evidence, cross-library-reach, feature-parity, requirements-close]

# Dependency graph
requires:
  - "105-01's merge fix (`KotlinToScala3Mapper.kt`'s `mergeCrossFileToplevelCollisions`), base SHA 57a011e6b74f8c3ef59e0e304051f01eaf154225, fix SHA 248fe348e2f52c84b887a483975137f283568ce1"
provides:
  - "105-GATE-EVIDENCE.md: a fresh, cache-cleared 9-task module gate with full failure attribution, PHASE105-GATE: PASS"
  - "Measured cross-library reach of the property/function merge fix: ktor-client-core's SSE (merged) and kotlinx-serialization-core's EmptySerializersModule (narrowed to its zero-argument residual) beyond the synthetic fixture"
  - "docs/FEATURE_PARITY.md and docs/SUPPORT.md corrected from the stale blanket 'still collides' wording to the measured boundary"
  - "HTMLDSL-05 ticked; Phase 105 closed in ROADMAP.md/STATE.md"
affects: [106-kotlinx-html-html-FIDELITY-01-curried-call-shape-mechanism, 107-kotlinx-datetime-ktor-client-core-utcoffset-httpclient-reachability]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Cross-library reach measurement: grep every swept suite's fresh JUnit XML <system-out> for the fix's own diagnostic vocabulary (member name collision, MEMBER_NAME_COLLISION, tracked as, skipped, top-level property, erased JVM signature), base vs HEAD, before trusting a 'this fixture only' claim"
    - "Disposable detached-worktree probe with temporary println instrumentation inside the fix's own merge/skip branches, to tally exact per-library merge/skip counts without ever touching */src/main/* on the main tree"

key-files:
  created:
    - .planning/phases/105-property-function-name-split-resolution-or-disclosure/105-GATE-EVIDENCE.md
  modified:
    - docs/FEATURE_PARITY.md
    - docs/SUPPORT.md
    - .planning/phases/105-property-function-name-split-resolution-or-disclosure/105-VALIDATION.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Corrected 105-RESEARCH.md/105-01's 'no real kotlinx-html call site exercises this shape, so the real-jar clause does not apply' framing: true for kotlinx-html specifically (confirmed zero hits, matching the research's own 28-facade sweep), but not for every real library this gate's own sweep measured — ktor-client-core's SSE and kotlinx-serialization-core's EmptySerializersModule both hit this exact shape and are now disclosed in the gate evidence and both corrected docs."
  - "Treated a transient java.io.EOFException in the probe worktree's first ConsumerFixtureFactoryTest attempt as build contention (a leftover concurrent-run artifact in the same worktree, not a real failure), per the standing parallel-builds guidance, and cited only the clean retry's own fresh XML."

requirements-completed: [HTMLDSL-05]

# Metrics
duration: ~90min (dominated by sequential Gradle test-task wall time: the 9-task module gate plus the base-reproduction worktree, the base-vs-HEAD cross-library diagnostic sweep, and the probe-worktree merge/skip-count measurement)
completed: 2026-10-25
---

# Phase 105 Plan 02: Fresh Gate, Cross-Library Reach, Disclosure & Phase Closure Summary

**Fresh cache-cleared 9-task module gate (3710 tests, 4 pre-existing failures byte-for-byte reproduced on base, `PHASE105-GATE: PASS`) found the property/function merge fix reaches two real libraries beyond the synthetic fixture — ktor-client-core's `SSE` (merged) and kotlinx-serialization-core's `EmptySerializersModule` (narrowed to its genuine zero-argument residual) — corrected `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` from stale blanket wording to the measured boundary, and ticked `HTMLDSL-05`.**

## Performance

- **Duration:** ~90 min (dominated by sequential Gradle wall time, not editing time)
- **Completed:** 2026-10-25
- **Tasks:** 2
- **Files modified:** 7 (1 new gate-evidence file, 2 docs files, 1 VALIDATION file, 3 bookkeeping files)

## Accomplishments

- Ran the full 9-task module gate fresh with `~/.kettle/consumer-cache` cleared first: `kettle-model` (151), `kettle-metadata-frontend` (146), `kettle-mapper` (419, including `CrossFileToplevelMergeTest` 14/0/0), `kettle-consumer` (44), `kettle-compiler-plugin` default line (666), `testKt19` (579, 2 pre-existing failures), `testKt20` (593, 2 pre-existing failures), `kettle-testkit` (361, including the fresh `namesplit-property-function-cross-file-merge` fixture measuring `5|true|1|3|s|7|40`), and `kettle-tasty-emitter` (751, run in a clean detached worktree at HEAD because of the owner's own pre-existing, unrelated, uncommitted `TastyDump.kt` edit) — 3710 tests total, 4 failures, 0 errors, 1 pre-existing standing skip.
- Reproduced both `testKt19`/`testKt20` `ResultValueClassRuntimeRoundTripTest` failures byte-for-byte on the pre-phase base (`57a011e6`) in a disposable detached worktree — confirmed pre-existing, unrelated to this phase's one changed production file.
- Measured the merge fix's real cross-library reach via two independent methods: (a) a base-vs-HEAD diagnostic-line diff across 30 `*ProofTest*` classes, 95 `ConsumerFixtureFactoryTest` fixtures, and 7 `*Arrow*` classes, which found exactly two real-library diagnostic changes (ktor-client-core's `SSE` disappearing from the refusal list entirely — fully merged; kotlinx-serialization-core's `EmptySerializersModule` narrowing from the old blanket "stays split" wording to the new, corrected zero-argument-residual wording) and zero changes anywhere else, including the full `kettle-compiler-plugin` default/`testKt19`/`testKt20` lines (2838 tests); (b) a disposable probe worktree with temporary `println` instrumentation inside the fix's own merge/skip branches, tallying exactly 2 real-library names merged/narrowed (ktor-client-core 1, kotlinx-serialization-core 1 merged + 1 skipped) plus the synthetic fixture's own 4 merged/2 skipped, with zero `kotlinx-html` hits (confirming 105-RESEARCH.md's own 28-facade sweep).
- Corrected `docs/FEATURE_PARITY.md`'s limits bullet and table row, and `docs/SUPPORT.md`'s row, from the stale blanket "a name shared by a top-level property and a function across files still collides" wording to the measured boundary (merges, except a zero-argument function overload of the property's name, which is skipped and reported), via the surgical git-index staging procedure that leaves the owner's own uncommitted whole-file table reformat untouched and uncommitted.
- Finalized `105-VALIDATION.md` (`status: complete`, `nyquist_compliant: true`, all 5 Per-Task rows green, a new Scope Decisions section, Sign-Off ticked) and hand-ticked `HTMLDSL-05` in `REQUIREMENTS.md`, Phase 105 in `ROADMAP.md` (both plan checkboxes, the Progress row 2/2 Complete), and `STATE.md`'s `status:` frontmatter and `## Current Position` section (both with their own "Previously:" history entries preserved).

## Task Commits

1. **Task 1: Fresh cache-cleared gate, failure attribution, cross-library reach, gate evidence** - `2fbb19df` (docs)
2. **Task 2: Disclosure docs, VALIDATION finalization, hand-edited bookkeeping** - `fba2e994` (docs)

## Files Created/Modified

- `.planning/phases/105-property-function-name-split-resolution-or-disclosure/105-GATE-EVIDENCE.md` - new; full 9-task module table, failure attribution, cross-library reach (base-vs-HEAD diagnostic diff + probe merge/skip counts), four Scope Decisions, `PHASE105-GATE: PASS`
- `docs/FEATURE_PARITY.md` - limits bullet corrected (property/function merge now stated, zero-argument residual named); table row's evidence list gains the `namesplit-property-function-cross-file-merge` fixture path. Owner's uncommitted whole-file reformat left untouched and uncommitted throughout, per the surgical git-index staging procedure.
- `docs/SUPPORT.md` - the `⚠️` row's trailing clause corrected from "still collides" to the measured boundary
- `.planning/phases/105-property-function-name-split-resolution-or-disclosure/105-VALIDATION.md` - `status: complete`, `nyquist_compliant: true`, `wave_0_complete: true`; all rows green; Scope Decisions section added; Sign-Off ticked
- `.planning/REQUIREMENTS.md` - `HTMLDSL-05` ticked `[x]`, traceability row `Complete`, coverage line `3/5`, footer date updated
- `.planning/ROADMAP.md` - Phase 105 ticked `[x]` with `(completed 2026-10-25)`, both `105-0N` plan checkboxes ticked, Progress row `2/2 | Complete`
- `.planning/STATE.md` - `status:` frontmatter and `## Current Position` section both updated to Phase 105 complete / next step `/gsd:plan-phase 106`, each with its own prior content pushed into a new "Previously:" entry

## Decisions Made

- The research's "no real kotlinx-html call site exercises this shape" conclusion is corrected, not contradicted: it holds exactly for `kotlinx-html` (zero hits, confirmed), but this gate's own cross-library sweep found two OTHER real, already-shipped libraries do exercise it (`ktor-client-core`'s `SSE`, `kotlinx-serialization-core`'s `EmptySerializersModule`). Both are now named explicitly in `105-GATE-EVIDENCE.md` and in the corrected `docs/` wording, rather than leaving the narrower, kotlinx-html-only framing stand unqualified.
- A transient `java.io.EOFException` during the probe worktree's cross-library measurement (caused by an earlier concurrent Gradle invocation left running in the same worktree from an intermediate step of this same plan) was treated as build contention per the standing parallel-builds guidance, not a real failure; the clean retry's own fresh XML is the one cited in the gate evidence.

## Deviations from Plan

None — plan executed exactly as written, including the Task 1 Step 3(b) probe-worktree instrumentation, its cleanup, and the Task 2 surgical git-index staging procedure for `docs/FEATURE_PARITY.md`.

## Issues Encountered

- A self-inflicted build-contention episode: while measuring the probe worktree's merge/skip counts, a second `ConsumerFixtureFactoryTest` invocation was accidentally launched into the same worktree while an earlier combined job's own trailing `ConsumerFixtureFactoryTest` run was still executing, both writing to the same log file. The concurrent run's own `kettle-testkit:test` task failed with `java.io.EOFException` — recognized as contention (not a real test failure) per `kettle-gradle-build-hygiene`'s "Parallel builds" guidance, and a clean, isolated retry (after confirming no live Gradle daemon was still running) produced the fresh, uncorrupted XML cited in `105-GATE-EVIDENCE.md`. No production or test code was affected; this was purely a measurement-session hygiene issue, logged here for completeness.

## User Setup Required

None — no external service configuration required.

## Scope Note for the Orchestrator: Stale Skill Reference

`.claude/skills/kettle-toplevel-name-collisions/SKILL.md` line 11 still reads: *"Two cases are still refused,
not merged: a top-level property and a function with the same name (refused, nothing moved), and two moved
defs with identical erasure (the duplicate dropped with a located `MEMBER_NAME_COLLISION`)."* The first half of
this sentence ("a top-level property and a function with the same name ... refused, nothing moved") is now
stale: 105-01/105-02 make this case merge (except the genuine zero-argument residual, which stays refused with
corrected wording). This plan's own scope guard explicitly forbids editing `.claude/skills/**`, so this is
flagged here, not fixed, for the orchestrator or a future phase to update directly.

## Next Phase Readiness

- Phase 105 is CLOSED (3rd of v0.17's 5 phases). Phases 106 (HTMLDSL-04, `html`/FIDELITY-01 curried-call-shape
  mechanism, research-gated) and 107 (DATETIME-01, `UtcOffset`/`HttpClient` reachability, research-first)
  remain open and untouched by this plan (confirmed by an empty `git diff` over their own files).
- Next step: `/gsd:plan-phase 106`.

---
*Phase: 105-property-function-name-split-resolution-or-disclosure*
*Completed: 2026-10-25*

## Self-Check: PASSED

- `.planning/phases/105-property-function-name-split-resolution-or-disclosure/105-GATE-EVIDENCE.md` exists on disk, contains `PHASE105-GATE: PASS`.
- `.planning/phases/105-property-function-name-split-resolution-or-disclosure/105-02-SUMMARY.md` (this file) exists on disk.
- Commits `2fbb19df` and `fba2e994` both found in `git log --oneline --all`.
- `git status --short` at this point shows only the owner's original pre-existing dirty files (`docs/FEATURE_PARITY.md`, `gradle.properties`, the `kettle-coroutines-runtime`/`kettle-tasty-emitter` test files, `runtimeBackingSpecFixtures/README.md`) and the four untracked legacy phase directories — unchanged from the session's starting `git status --short`, confirmed by direct comparison.
- `git worktree list` shows only the main tree and the owner's own unrelated `agent-aecb8e3ae47d30fce` worktree — `p105-base`/`p105-head`/`p105-probe` all removed.
- `git diff --stat 57a011e6b74f8c3ef59e0e304051f01eaf154225..HEAD -- '*/src/main/*'` lists exactly `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`.
