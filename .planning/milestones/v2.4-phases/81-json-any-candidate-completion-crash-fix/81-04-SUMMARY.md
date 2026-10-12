---
phase: 81-json-any-candidate-completion-crash-fix
plan: 04
subsystem: docs/testing
tags: [kotlin, scala3, tasty, http4k, jackson, companion, any-candidate-completion, gate-closure]

# Dependency graph
requires:
  - phase: 81-03
    provides: "Companion type-handle mapper fix: withCompanionHandle synthesizes a member-less nested class + field-backed val for every top-level class/interface/data-class companion; all 4 real-http4k/synthetic RED acceptance tests GREEN on both Scala legs"
provides:
  - "81-GATE-EVIDENCE.md with SC1-SC4 all PASS, including the SC4 split verdict (shared any-candidate-forces-completion amplifier with BYTEARRAY-01/02, different broken reference)"
  - "examples/consumer-showcase/Main.scala and README.md no longer state the disproved 'incompletely-derived websocket surface' hypothesis; both state the measured truth (engine fix works, proven by JsonCompletionConsumerProofTest; showcase itself does not adopt http4k-format-jackson due to a separately-measured, different, package-object-per-jar engine gap)"
  - "docs/FEATURE_PARITY.md: Known-gaps bullet for the JSON body non-inline path removed; companion-by-name supported-construct row added"
  - "JSONCOMPLETION-01 ticked Complete in REQUIREMENTS.md with corrected wording; ROADMAP.md/STATE.md advanced to Phase 82"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A showcase adoption attempt that hits a DIFFERENT, newly-exposed engine gap than the one the phase targets must be reverted per the plan's own fallback path and stated plainly in the showcase's own comments/README, never papered over or silently dropped."
    - "Surgical git-blob edit (git hash-object + git update-index --cacheinfo) for a shared doc file with a pre-existing uncommitted owner edit: build the new content from git show HEAD:<file> with ONLY the plan's own changes applied (excluding the owner's edit entirely), stage via plumbing, leave the actual working-tree file byte-identical throughout. Known limitation (not hit this plan, but worth noting): the owner's own eventual `git add`/`git commit` of that file will stage its CURRENT (still HEAD-stale) working-tree content, so their workflow should refresh/rebase before committing their pending edit, or they will appear to revert this plan's changes."

key-files:
  created:
    - .planning/phases/81-json-any-candidate-completion-crash-fix/81-GATE-EVIDENCE.md
  modified:
    - examples/consumer-showcase/src/main/scala/Main.scala
    - examples/consumer-showcase/README.md
    - docs/FEATURE_PARITY.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Showcase adoption of http4k-format-jackson as a build.sbt dependency was attempted, then reverted per the plan's own Task 1 step 1f fallback: the failure measured was NOT the Companion crash (SC1/SC2's target) but a different, newly-exposed engine gap -- adding http4k-format-jackson transitively resolves http4k-realtime-core, and Kettle derives both as separate jars that each independently contribute members (bind, asServer) to the SAME Scala package (org.http4k.routing, org.http4k.server), which scalac refuses to merge ('Toplevel definition bind is defined in ... and also in ...'). Retried once after a full cache clear (same result, confirming it is a real resolution-graph shape, not a stale-cache artifact), then reverted build.sbt/Main.scala/verify.sh per the plan's own instruction and replaced the stale comment with the measured blocker instead of papering over it."
  - "docs/FEATURE_PARITY.md's surgical edit followed kettle-surgical-git-edit-validation precisely: the owner's own pending, unrelated @JvmStatic/@JvmName-wording + Kind<F,A>-row-removal edit (at a different table, ~line 220) was left completely untouched and uncommitted; the new blob (HEAD + only this plan's two changes) was staged via git hash-object + git update-index --cacheinfo, never touching the working-tree file. All six post-checks passed (working-tree shasum identical before/after staging, diff hunks isolated to exactly the two target locations with correct numstat, owner's specific row-replacement content confirmed byte-identical pre/post-commit, git status --short showing ' M' post-commit)."
  - "SC4's split verdict (shared amplifier, different broken reference vs. BYTEARRAY-01/02) is recorded by direct citation of 81-02/81-03's own measurements, not re-derived -- this plan's own contribution to SC4 is the showcase-adoption measurement confirming the research's 'incompletely-derived websocket surface' hypothesis was never the real explanation (Body.Companion/http4k-core and the synthetic Witness.Companion, neither touching realtime-core, failed identically to WsMessage.Companion)."

requirements-completed: [JSONCOMPLETION-01]

# Metrics
duration: ~45min (includes a ~15min full-gate run across both Scala legs)
completed: 2026-10-12
---

# Phase 81 Plan 04: Showcase/FEATURE_PARITY Revisit + Gate + Closing Bookkeeping Summary

**Closed Phase 81: proved the companion-type-handle fix end to end via the real jars (JsonCompletionConsumerProofTest), measured and disclosed a DIFFERENT, unrelated engine gap blocking the showcase's own adoption of http4k-format-jackson (reverted, not papered over), corrected FEATURE_PARITY.md via the surgical git-edit procedure, and recorded SC1-SC4 all PASS with the SC4 split verdict in 81-GATE-EVIDENCE.md.**

## Performance

- **Duration:** ~45 min (includes a ~15 min full blanket-gate run across both Scala matrix legs)
- **Completed:** 2026-10-12
- **Tasks:** 2 (both complete)
- **Files modified:** 7 (1 created, 6 modified)

## Accomplishments

- Attempted the showcase adoption of `http4k-format-jackson` exactly as the plan specified (build.sbt
  dependency, `EventApi.jsonBodyLens`/`jsonLensProof`, `verify.sh` fragment check) and genuinely ran it
  twice (clearing `~/.kettle/consumer-cache` each time) rather than assuming success or guessing a blocker.
  Measured a real, reproducible failure: adding `http4k-format-jackson` transitively resolves
  `http4k-realtime-core`, and deriving both as separate jars trips a Scala toplevel-definition collision
  (`org/http4k/routing/Bind$package.class` vs `org/http4k/routing/Poly$package.class`, same for
  `org.http4k.server`'s `asServer`) — a different, newly-exposed Kettle engine gap (one package object per
  derived jar, no cross-jar package merging), NOT the any-candidate-completion Companion crash this phase
  targets.
- Per the plan's own fallback instruction (Task 1 step 1f), reverted the adoption attempt (`git checkout --`
  on `build.sbt`/`Main.scala`/`verify.sh`) and instead replaced the stale "incompletely-derived websocket
  surface" comment in both `Main.scala` and `README.md` with the measured truth: the `json(...)`
  any-candidate-completion crash itself is fixed and proven end to end against the real jars by
  `JsonCompletionConsumerProofTest`; the showcase's own non-adoption of `http4k-format-jackson` is due to the
  separately-measured package-object collision, stated plainly with the real scalac error text, not hidden.
  Re-ran both `verify.sh` legs against the reverted (non-adopting) showcase state — both green, zero
  regression.
- `docs/FEATURE_PARITY.md` corrected via the surgical git-edit procedure (owner's own pending, unrelated
  `@JvmStatic`/`Kind<F,A>` edit at a different table left completely untouched and uncommitted): removed the
  "JSON body auto-derivation through `http4k-format-jackson`'s non-inline path" Known-gaps bullet; added a
  new supported-construct row for "A Kotlin companion referenced by its own name" citing
  `JsonCompletionConsumerProofTest`/`CompanionFixtureTest`, padded to match the table's established
  119-character first-column width.
- Ran the full phase gate on both Scala matrix legs (`:kettle-mapper:test :kettle-tasty-emitter:test
  :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test` default/3.9.0, plus
  `:kettle-tasty-emitter:test :kettle-testkit:test -PscalaTestVersion=3.3.8`): 1911 tests (3.9.0) / 909 tests
  (3.3.8), only the 2 long-standing pre-existing `kettle-testkit` failures
  (`DataObjectFixtureTest`/`RequestBodyFixtureTest`, independently reconfirmed unrelated across Phases 78/80
  and now 81) on both legs — zero regressions traced to any Phase 81 commit. Every
  `JsonCompletionConsumerProofTest`/`CompanionFixtureTest`/`CompanionHandleMappingTest`/
  `CompanionHandleShapeAcceptanceTest` test green on both legs.
- Wrote `81-GATE-EVIDENCE.md`: SC1 (`json(WsMessage.Companion)` real-JVM execution, `ws={"a":1}` both legs),
  SC2 (non-inline body lens, `body={"a":1}` both legs, plus the showcase fallback outcome), SC3 (RED
  `b97df0ab`/`16e22034` -> GREEN `9d019eec`, zero assertion-string edits, both legs), SC4 (the measured split
  verdict: shared any-candidate-forces-completion amplifier with `BYTEARRAY-01/02`, but a different broken
  reference — a correctly-shaped owner-qualified `Owner.Companion` reference the derived owner never
  declared, not an unmapped builtin; research's candidate B and "incompletely-derived websocket surface"
  hypothesis both disproved by measurement). Final verdict: `PHASE81-GATE: PASS`.
- Closing bookkeeping (all hand-edited, no `gsd-tools state`-mutating subcommand invoked):
  `JSONCOMPLETION-01` ticked `[x]` Complete in `REQUIREMENTS.md` with wording corrected to the measured
  mechanism; `ROADMAP.md` shows Phase 81 closed, 4/4 plans, current phase advanced to Phase 82; `STATE.md`'s
  `status:` narrative prepended with the new closing paragraph, previous entry demoted to `Previously:
  "..."` exactly matching the file's own established convention. Line counts verified non-shrinking
  (`STATE.md` 4409 -> 4450, `ROADMAP.md` 434 -> 442, `REQUIREMENTS.md` unchanged at 71).

## Task Commits

1. **Task 1: consumer-showcase + FEATURE_PARITY revisit** - `d1c07e05` (docs)
2. **Task 2: Full gate both legs + 81-GATE-EVIDENCE.md + closing bookkeeping** - `c2736559` (docs)

## Files Created/Modified

- `examples/consumer-showcase/src/main/scala/Main.scala` - stale "incompletely-derived websocket surface"
  comment replaced with the measured truth (engine fix works; showcase doesn't adopt format-jackson due to
  a different, disclosed engine gap)
- `examples/consumer-showcase/README.md` - same correction in the `Body.auto()` bullet, plus regression-test
  citations (`JsonCompletionConsumerProofTest`, `CompanionFixtureTest`)
- `docs/FEATURE_PARITY.md` - Known-gaps bullet removed; companion-by-name supported-construct row added (via
  surgical git-blob staging, owner's pending edit elsewhere in the file left untouched)
- `.planning/phases/81-json-any-candidate-completion-crash-fix/81-GATE-EVIDENCE.md` - new, SC1-SC4 verdicts +
  full gate results, `PHASE81-GATE: PASS`
- `.planning/REQUIREMENTS.md` - `JSONCOMPLETION-01` ticked Complete, wording corrected
- `.planning/ROADMAP.md` - Phase 81 closed 4/4 plans; Progress advanced to Phase 82
- `.planning/STATE.md` - new closing `status:` narrative prepended, previous entry demoted to `Previously:`

## Decisions Made

See `key-decisions` in frontmatter. Summary: the showcase-adoption fallback path was a plan-anticipated
branch (Task 1 step 1f), not an improvised deviation — triggered because the measured failure was
confirmed, by reproducing it twice after a full cache clear, to be a genuinely different engine gap than the
Companion crash this phase targets. No user decision was required; the plan's own fallback instructions
covered this exact scenario.

## Deviations from Plan

None beyond the plan's own anticipated fallback branch (Task 1 step 1f), which is not a deviation but an
explicitly plan-specified alternate path, taken because its trigger condition (a different, non-Companion
engine gap) was genuinely measured, not assumed.

## Issues Encountered

The showcase adoption attempt's failure mode (a Scala toplevel-definition collision between two separately
Kettle-derived jars both contributing members to the same Scala package) is a new, real, disclosed-but-
unfixed engine limitation — Kettle's current design derives one jar in, one jar out, with no cross-jar
package-object merging. This is explicitly out of `JSONCOMPLETION-01`'s scope (it is not an any-candidate-
completion crash) and is not tracked as a new requirement by this plan; it is disclosed plainly in
`Main.scala`/`README.md` so a future milestone scoping pass can pick it up if desired. Not filed as a new
phase/requirement here, per this plan's own scope boundary (closing-plan discipline: disclose, don't expand
scope).

## User Setup Required

None.

## Next Phase Readiness

- Phase 81 is fully closed: `JSONCOMPLETION-01` Complete, 4/4 plans, `PHASE81-GATE: PASS`.
- `ROADMAP.md`/`STATE.md` both point to Phase 82 (Arrow Package-Facade Overload-Matching Fix,
  `ARROWFACADE-01`) as the next phase — `/gsd:plan-phase 82`.
- New, disclosed-but-unscoped finding for future milestone consideration: Kettle's package-object-per-jar
  emission scheme cannot host two separately-derived jars that both contribute members to the same Scala
  package (measured this plan via `http4k-core`/`http4k-realtime-core`'s shared `org.http4k.routing`/
  `org.http4k.server` packages). Not `ARROWFACADE-01`'s concern; noted here only so it isn't lost.
- Caveat for the project owner: `docs/FEATURE_PARITY.md`'s own pending, unrelated `@JvmStatic`/`@JvmName`-
  wording + `Kind<F,A>`-row-removal edit remains uncommitted on disk, exactly as it was before this plan,
  staged nowhere. Because the surgical procedure committed this plan's two changes via a git-index blob that
  bypassed the working-tree file, the on-disk file itself still reads as pre-Phase-81 content plus the
  owner's own edit — it does NOT yet show this plan's two changes textually. If the owner runs a plain
  `git add docs/FEATURE_PARITY.md && git commit` without first refreshing/rebasing their working copy against
  the new HEAD, they would inadvertently revert this plan's `FEATURE_PARITY.md` changes. Recommend the owner
  either `git show HEAD:docs/FEATURE_PARITY.md` to see the true current file state before next editing it,
  or manually reconcile their working-tree file with HEAD before their next commit of that file.

---
*Phase: 81-json-any-candidate-completion-crash-fix*
*Completed: 2026-10-12*

## Self-Check: PASSED
- FOUND: .planning/phases/81-json-any-candidate-completion-crash-fix/81-04-SUMMARY.md
- FOUND: .planning/phases/81-json-any-candidate-completion-crash-fix/81-GATE-EVIDENCE.md
- FOUND: examples/consumer-showcase/src/main/scala/Main.scala
- FOUND: examples/consumer-showcase/README.md
- FOUND: docs/FEATURE_PARITY.md
- FOUND commit: d1c07e05 (docs(81-04): showcase and FEATURE_PARITY reflect the working non-inline Jackson json path)
- FOUND commit: c2736559 (docs(81-04): close phase 81 -- gate evidence, JSONCOMPLETION-01 complete)
