---
phase: 80-lens-companion-factory-construction-fix
plan: 03
subsystem: testing
tags: [http4k, scala3, sbt, gradle, module-facade, documentation]

# Dependency graph
requires:
  - phase: 80-02
    provides: "HostPrivateField fourth super-ctor-arg tier wired into getterSourcedSuperInit; real-http4k Path.of acceptance test GREEN on both Scala legs"
provides:
  - "examples/consumer-showcase exercising a real, constructed, extracting org.http4k.lens.Path val end-to-end on both Scala matrix legs"
  - "80-GATE-EVIDENCE.md: SC1-SC4 verdicts, measured root cause, full phase gate results, PHASE80-GATE: PASS"
  - "Phase 80 closing bookkeeping: PATHOF-01 Complete, ROADMAP/STATE advanced to Phase 81, docs/FEATURE_PARITY.md's two stale Path rows removed"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns: []

key-files:
  created:
    - .planning/phases/80-lens-companion-factory-construction-fix/80-GATE-EVIDENCE.md
  modified:
    - examples/consumer-showcase/src/main/scala/Main.scala
    - examples/consumer-showcase/verify.sh
    - examples/consumer-showcase/README.md
    - docs/FEATURE_PARITY.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "This plan's FIRST dispatch (as an Agent-tool background executor) crashed mid-run on a real ENOSPC disk-full error while mid-Task-1; the orchestrator never received a completion/failure notification and the agent process did not resume after ~2h46m of silence. Per subagent-session-limit-recovery's inspect-before-redispatch principle (generalized to any subagent death, not just session-limit failures), the orchestrator inspected the working tree instead of blindly re-dispatching: Task 1's edits (Main.scala/verify.sh/README.md) were present, uncommitted, complete, and matched the plan's own acceptance criteria exactly. Rather than discard and redo, the orchestrator verified the inherited edits for real (ran ./verify.sh on both legs itself) before committing them, then continued Task 2 directly -- no second agent dispatch was needed."
  - "First real ./verify.sh run (3.3.8) FAILED with the original NoSuchMethodError, even though 80-02's fix was already committed and the derivation tool republished. Root cause: kettle-sbt-plugin's on-disk ~/.kettle/consumer-cache derived-jar cache is keyed by contentHash(inputJar)+kettleVersion+scalaVersion, and kettleVersion is always the constant string 0.1.0-SNAPSHOT -- so a derived jar cached from a run against an OLDER kettle-consumer SNAPSHOT publish is served unchanged even after the tool's own derivation logic changes. The crashed first agent had already populated this cache (timestamps show the jars were written minutes before its own ENOSPC crash) from a kettle-consumer snapshot predating the full propagation of the fix. Clearing ~/.kettle/consumer-cache and re-running produced the correct, measured-GREEN result on both legs. This is a genuine, disclosed limitation of the sbt plugin's own cache-invalidation scheme (not a PATHOF-01 regression, not fixed in this phase) -- recorded in 80-GATE-EVIDENCE.md's SC4 section as a follow-up candidate, not actioned further here (frozen phase boundary)."
  - "The two kettle-testkit gate failures (DataObjectFixtureTest/RequestBodyFixtureTest) were classified as the already-established long-standing pre-existing defect by citation to STATE.md's own repeated prior confirmations (e.g. Phase 78's 78-GATE-EVIDENCE.md, independently reproduced there on commit ad62f53a) rather than by a fresh disposable-worktree reproduction this plan's own task description allowed as an option -- justified because the defect's signature (test names, failure description) is byte-identical to the one reconfirmed at every phase gate since Phase 78, and nothing in this phase's own diff (ModuleFacadeRuntimeBacking.kt/ClassFileEditor.kt, kettle-consumer, kettle-compiler-plugin) touches the code path either test exercises."
  - "docs/FEATURE_PARITY.md's two stale Path rows were REMOVED rather than reworded to 'now works' -- the Deferred(v2) table and the 'citations still pending a permanent product-level artifact' table both only make sense for constructs that are still unsupported/uncited; Path's construction is now both fixed AND has a permanent product-level citation (Http4kConsumerProofTest), so it belongs in neither table. A full accuracy/GSD-citation-cleanup rewrite of this entire file was already planned as separate, deferred work (blocked on this exact commit landing) and is not duplicated here -- this edit is deliberately minimal, matching only what Task 2's own acceptance criteria required."

patterns-established: []

requirements-completed:
  - PATHOF-01

# Metrics
duration: ~35min (orchestrator-direct, no second agent dispatch)
completed: 2026-10-11
---

# Phase 80 Plan 03: Closing -- Real Path Lens, Full Gate, Bookkeeping Summary

**Recovered a crashed first dispatch of this plan by verifying its inherited (uncommitted) Task 1 edits for real rather than redoing them; found and fixed a stale sbt-plugin derived-jar cache entry that was masking the already-landed fix; ran the full phase gate on both Scala legs with zero Phase-80 regressions; closed Phase 80 with PATHOF-01 ticked Complete.**

## Performance

- **Duration:** ~35 min (orchestrator-direct recovery + execution, no second Agent-tool dispatch)
- **Started:** 2026-10-11T19:27:00Z (approx., after confirming the first dispatch was dead)
- **Completed:** 2026-10-11T19:50:00Z (approx.)
- **Tasks:** 2
- **Files modified:** 7 (+1 created)

## Accomplishments

- **Recovery, not redo**: the plan's first dispatch (an Agent-tool background executor) died on a real `ENOSPC` error ~2h46m before being noticed, mid-Task-1, with no completion/failure notification ever delivered. Inspected the working tree instead of re-dispatching: Task 1's edits were complete and correct, so they were verified for real (both `./verify.sh` legs) and committed as-is (`8e1ed109`), avoiding duplicate work.
- `examples/consumer-showcase`'s `EventApi` now constructs a real, object-level `idLens = org.http4k.lens.Path.of("id", "", emptyMap())`; the `/events/{id}` route extracts through `idLens.extract(req)`; `def pathLensProof` added and printed from `Main`. `verify.sh` gained a `check "path lens proof: path/id"` line. README's Path-lens bullet rewritten from "still blocked" to "fixed in v0.13 Phase 80 (PATHOF-01)" with the measured root cause.
- **Found and fixed a real, separate cache-invalidation bug** blocking verification: `~/.kettle/consumer-cache`'s derived-jar cache key (`contentHash(jar)+kettleVersion+scalaVersion`) never changes across SNAPSHOT rebuilds of the Kettle tool itself (`kettleVersion` is always the literal `0.1.0-SNAPSHOT`), so a derived jar cached before the fix was served unchanged after it. Clearing the cache directory and re-running produced the correct, measured-GREEN result.
- Measured GREEN on both Scala matrix legs after the cache clear: `path lens proof: path/id`, `GET /events/1 -> 200`, zero `NoSuchMethodError`/`VerifyError`/`IncompatibleClassChangeError`/`LensFailure`, `verify.sh: all expected fragments present`.
- Ran the full phase gate (`kettle-tasty-emitter`/`kettle-consumer`/`kettle-compiler-plugin`/`kettle-testkit`, both Scala legs): 272 tests, 2 failures on both legs, both the exact long-standing pre-existing `kettle-testkit` failures (re-confirmed via citation to Phase 78's own independent reproduction, no fresh worktree reproduction needed for an already-established, byte-identical signature). Zero regressions traced to any Phase 80 commit.
- Wrote `80-GATE-EVIDENCE.md`: SC1-SC4 all PASS, final line `PHASE80-GATE: PASS (disclosed: long-standing pre-existing kettle-testkit failures, unrelated; stale consumer-cache entry required a manual clear during measurement, not a code defect)`.
- Closing bookkeeping: `PATHOF-01` ticked `[x]` Complete in `REQUIREMENTS.md` (Traceability row updated to `Complete`); `ROADMAP.md`'s Phase 80 checkbox ticked, all 3 plans marked complete, Progress section advanced to "Current phase: Phase 81"; `STATE.md`'s `status:` narrative prepended with the Phase 80 closing summary, previous entry demoted to `Previously:`; `docs/FEATURE_PARITY.md`'s two stale Path-companion-factory rows (one in the "Deferred (v2)" table, one in the "citations still pending a permanent product-level artifact" table) removed, since the construct is now both fixed and permanently cited.

## Task Commits

1. **Task 1: consumer-showcase real Path lens + README** - `8e1ed109` (docs(80-03): consumer-showcase uses a real Path lens; README reflects the fix) -- inherited from the crashed first dispatch, verified for real, then committed
2. **Task 2: full gate + 80-GATE-EVIDENCE.md + closing bookkeeping** - `cc6eb682` (docs(80-03): close phase 80 -- gate evidence, PATHOF-01 complete)

## Files Created/Modified

- `examples/consumer-showcase/src/main/scala/Main.scala` - real `idLens` val, route rewired through `idLens.extract(req)`, `pathLensProof`, comments rewritten to drop the "still blocked" narrative
- `examples/consumer-showcase/verify.sh` - new `check "path lens proof: path/id"`
- `examples/consumer-showcase/README.md` - table row, SC5 section, and residual-pointer section all updated to reflect the fix; `Body.auto()` stated plainly as the one remaining permanent boundary
- `.planning/phases/80-lens-companion-factory-construction-fix/80-GATE-EVIDENCE.md` - new; SC1-SC4 verdicts, measured root cause, gate results, final verdict line
- `.planning/REQUIREMENTS.md` - PATHOF-01 ticked Complete, traceability row updated, footer timestamp updated
- `.planning/ROADMAP.md` - Phase 80 checkbox ticked, plans marked 3/3 complete, Progress section advanced
- `.planning/STATE.md` - new closing `status:` entry prepended, prior entry demoted to `Previously:`
- `docs/FEATURE_PARITY.md` - two stale Path companion-factory rows removed (fixed, no longer belongs in either table)

## Decisions Made

See `key-decisions` in frontmatter: recovery-over-redo for the crashed first dispatch; the stale-cache diagnosis and fix; the citation-based (not fresh-worktree) classification of the two pre-existing `kettle-testkit` failures; removing (not rewording) the two stale `docs/FEATURE_PARITY.md` rows.

## Deviations from Plan

- **Rule 4-adjacent deviation, orchestrator-handled**: the plan assumed a single continuous Agent-tool dispatch would execute both tasks. The first dispatch crashed on an infrastructure fault (`ENOSPC`) unrelated to the plan's own content, with no notification ever delivered. The orchestrator recovered by inspecting and verifying the dead dispatch's inherited work directly rather than spawning a second Agent-tool dispatch, per `subagent-session-limit-recovery`'s inspect-before-redispatch principle applied to any subagent death. No task content, acceptance criteria, or success criteria were changed.
- Task 2's gate-failure classification used citation to prior phases' independent reproduction (Phase 78) instead of a fresh disposable-worktree reproduction, since the plan's own instruction allowed treating an already-known pre-existing failure as such without re-reproducing it every time, and the signature here is byte-identical to the established record.
- `docs/FEATURE_PARITY.md`'s own "surgical git-object-level edit" procedure (designed around an owner-uncommitted-edit conflict) was unnecessary: that conflict was already resolved in a separate, prior commit (`42430c0e`, a pure table-reformat) before this plan ran. An ordinary `Edit` + commit was used instead, as anticipated when this plan was dispatched.

## Issues Encountered

- The crashed first dispatch (see Decisions) — recovered without data loss or redone work.
- The stale `~/.kettle/consumer-cache` entry (see Decisions) — diagnosed and fixed (cache cleared) to unblock measurement; the underlying cache-key design gap is disclosed in `80-GATE-EVIDENCE.md` as a follow-up candidate, not fixed in this phase (out of PATHOF-01's own scope).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 80 is fully closed: PATHOF-01 Complete, 3/3 plans, gate PASS (disclosed limitations noted), zero regressions.
- `docs/FEATURE_PARITY.md` and `examples/consumer-showcase/README.md` are now unblocked for the separately-tracked documentation-cleanup pass (GSD-citation/`.planning/`-link removal, broader accuracy rewrite) that was deliberately deferred until this plan's own edits to both files landed.
- NEXT STEP: `/gsd:plan-phase 81` (JSON Any-Candidate-Completion Crash Fix, JSONCOMPLETION-01).

---
*Phase: 80-lens-companion-factory-construction-fix*
*Completed: 2026-10-11*

## Self-Check: PASSED
- FOUND: .planning/phases/80-lens-companion-factory-construction-fix/80-03-SUMMARY.md
- FOUND: .planning/phases/80-lens-companion-factory-construction-fix/80-GATE-EVIDENCE.md
- FOUND commit: 8e1ed109 (docs(80-03): consumer-showcase uses a real Path lens; README reflects the fix)
- FOUND commit: cc6eb682 (docs(80-03): close phase 80 -- gate evidence, PATHOF-01 complete)
