# Deferred Items -- Phase 39 (Default-Parameter Bridge Exposure)

Residual, carried-forward findings and one explicit closing-time scope change, logged per this project's own
deviation-tracking convention rather than silently absorbed into or expanded past this phase's own scope.
None of these are fixed by plan 39-04.

## Phase 39 blanket gate (full-suite, both Scala 3 matrix legs) deferred to milestone-end v1.5 full rerun

**Found during:** plan 39-04 (this closing plan)'s own Task 1, mid-execution of a PRIOR attempt at this same
plan.

**Issue:** This plan's own Task 1, as originally written, specifies a six-command, both-Scala-3-matrix-leg
`--rerun-tasks` blanket gate (`:kettle-mapper:test`, `:kettle-tasty-emitter:test`,
`:kettle-compiler-plugin:test`, `:kettle-consumer:check`, `:kettle-testkit:test`, and the root `check`
whole-build sweep), mirroring every prior v1.5 closing plan's own precedent (36-02, 37-07, 38-06). A prior
execution attempt of this plan was already mid-flight through the default leg's own module-scoped commands
when the user explicitly interrupted it (2026-09-16, Polish: "skipnijmy te testy. zrobimy full rerun na
koniec milestone" -- "let's skip these tests, we'll do a full rerun at the end of the milestone"). That
attempt was killed cleanly (no orphaned Gradle daemons/processes left running); its one side effect -- six
evidence files elsewhere in this repo regenerated with non-deterministic temp-dir paths by the already-known
`kettle.companionEvidence.dir`/`kettle.dataObjectEvidence.dir`-class stale-property bug (first logged 37-03,
recurring through every Phase 38 plan) -- was reverted via `git checkout --` before this plan's own resumed
execution began; the working tree was confirmed clean both before and after.

**Why not run here:** Explicit, direct user scope-change instruction given mid-session, overriding this
plan's own originally-written Task 1. This closing plan instead relies on already-established evidence:
the `InnerClassDifferentialTest` regression fix (commit `504c9b4d`, confirmed this session via a full
`:kettle-compiler-plugin:test --rerun-tasks` run -- 452 tests, BUILD SUCCESSFUL, 0 failures -- itself
unrelated to DEFAULTBRIDGE-01, cited only to establish that module's current health), and each of plans
39-01/39-02/39-03's own already-committed task-level test evidence (golden-byte-movement audits and rung-3
proofs, both matrix legs, all green). Full detail and citations: `39-GATE-EVIDENCE.md`'s own "Blanket Gate"
section.

**Suggested follow-up (not actioned):** Phase 39 blanket gate (full-suite, both Scala 3 matrix legs) deferred
to milestone-end v1.5 full rerun, per user direction 2026-09-16 -- to be run once covering Phases 39, 40, and
41 together at the milestone's own close, rather than three separate per-phase sweeps.

## The class/object-member extension-function-with-default-parameter shape

**Found during:** plan 39-02's own planning/execution (this phase's own PLANNER DECISION, 39-02's own
objective statement), reconfirmed unchanged by this closing plan.

**Issue:** `KotlinToScala3Mapper.mapFunction`'s default-overload-synthesis gate
(`receiverParam == null || jvmOwnerIsStatic`) admits a top-level/file-facade extension function with a
trailing default parameter (the shape every real `kotlinx-datetime` `$default`/`OverloadMarker` bridge has),
but `receiverParam != null && !jvmOwnerIsStatic` -- a class/object/companion-MEMBER extension function with a
default parameter -- still produces only the uncallable full-arity form, unmeasured and unfixed. Confirmed
unchanged by `DefaultArgumentMappingTest.kt`'s own pre-existing exclusion test (unchanged assertion, per
39-02-SUMMARY.md).

**Why not fixed here:** A real, narrower gap than DEFAULTBRIDGE-01's own literal scope (which names only
`atStartOfDayIn`/`toInstant`, both top-level/static-owner shapes) -- deliberately excluded from plan 39-02's
own gate-relaxation shape (`|| jvmOwnerIsStatic`, not `|| true`), per that plan's own key-decision. No
regression (it already didn't work before this phase). No requirement ID; not previously tracked anywhere.

**Suggested follow-up (not actioned):** Route to Phase 41's own milestone-acceptance convergence, or a future
milestone, per this plan's own "Carried forward, not fixed" convention.

## The `invoke$default`/`jvmMethodName` bonus fix

**Found during:** 39-RESEARCH.md's own Pitfall 5 / Open Question 1, re-confirmed unchanged by this closing
plan (`grep -c jvmMethodName DefaultForwarderRuntimeBacking.kt` still shows the hardcoded
`"${forwarder.name}\$default"` shape, never `def.jvmMethodName`).

**Issue:** `DefaultForwarderRuntimeBacking.verify`/`emitBody` still hardcode `"${forwarder.name}\$default"` as
the target `$default` method name, never consulting `def.jvmMethodName` (the real JVM-ABI fact Phase 38's own
`JvmSignatureFacts` plumbing introduced). `Response$Companion`/`Request$Companion`'s own residual
`invoke$default(...)` skips (38-05-SUMMARY.md's own finding) are NOT fixed by this phase.

**Why not fixed here:** Deliberately deferred by plan 39-02's own planning-stage PLANNER DECISION, to avoid
unnecessary `Http4kConsumerProofTest.kt` cross-phase coupling while Phase 38 was still closing at this
phase's own planning time. Still has no dedicated requirement ID.

**Suggested follow-up (not actioned):** Route to Phase 41's own milestone-acceptance convergence, or a future
milestone, per 39-RESEARCH.md's own routing recommendation.

---

This file is COMPLETE as of Phase 39's close (plan 39-04, 2026-09-16). All three entries above are carried
forward, named, and routed to their respective future phases/milestones; none are fixed by Phase 39. No
further entries are expected to be added to this file -- a future phase that discovers a NEW deferred item
should create its own `deferred-items.md` under its own phase directory, per this project's own
per-phase-scoped convention.
