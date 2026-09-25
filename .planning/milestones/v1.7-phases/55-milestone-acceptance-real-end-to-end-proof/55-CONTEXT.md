# Phase 55: Milestone Acceptance — Real End-to-End Proof - Context

**Gathered:** 2026-09-25
**Status:** Ready for planning

<domain>
## Phase Boundary

v1.7's closing acceptance phase. A real, purpose-built, honestly-labeled Kotlin fixture is compiled, derived,
and called from real Scala 3 code, executed on a real JVM, exercising both real CPS outcomes end-to-end —
this milestone's own stated, falsifiable acceptance bar. Depends on all six prior phases (49-54, all closed).
No new engine/runtime capability is expected — this phase proves the whole pipeline, it doesn't extend it.

</domain>

<decisions>
## Implementation Decisions

### Target fixture
Already locked by explicit user decision during requirements definition (2026-09-23), restated in
ROADMAP.md's Phase 55 section: a purpose-built, honestly-labeled Kotlin fixture — NOT one of the four
existing `examples/consumer-showcase` libraries (none of which exercise `suspend fun`). Planning proceeds
directly to fixture construction; the target-library question is not open for re-litigation.

### Required coverage (verbatim from REQUIREMENTS.md SUSPEND-08 / ROADMAP.md SC1-4)
- Compiled, derived, and consumed from real Scala 3 code, real-`scalac`-compiled, on BOTH Scala 3 matrix
  legs (not just the default leg — this is the one phase in the milestone where the repo-wide both-legs
  blanket gate applies, per Phase 51-54's own precedent of deferring it here).
- The "did not suspend" fast path exercised on a real JVM, returns the correct real value.
- The "genuinely suspends and resumes later" path — via `kotlin.coroutines.suspendCoroutine`, stdlib-only,
  no `kotlinx-coroutines` dependency pulled in — exercised on a real JVM.
- A cross-thread asynchronous-failure case (`resumeWith(Result.failure(...))` from a different thread than
  the original call) surfaces correctly as `Future.failed` through `kettle-runtime`'s adapter
  (`Future.fromSuspend`, Phase 50/this-session's rename).

### Claude's Discretion
- Whether the fixture lives as a new dedicated `kettle-testkit` fixture source set (mirroring
  `varargFixture`/`arrowGlueFixture` conventions) or as a Kotlin fixture file directly under
  `kettle-compiler-plugin/src/test/kotlin/.../fixture/`, reusing the harness pattern established by Phase
  53/54's `SuspendClassMemberRuntimeRoundTripTest.kt`/`SuspendOverloadRuntimeRoundTripTest.kt` — left to the
  planner/executor's judgment based on which is more consistent with what "both Scala 3 matrix legs" actually
  requires structurally (the matrix-leg gate is a Gradle-level `scalaTestVersion` property swap, not
  in-test looping — confirmed in `kettle-testkit/build.gradle.kts`).
- Exact fixture narrative/domain (what the suspend function conceptually does) — any honestly-labeled,
  self-contained example is acceptable; it must not overlap with or duplicate the four `consumer-showcase`
  libraries' own domains.
- Whether to build one fixture exercising all four SCs, or split into two (one for the "does suspend
  fast/slow path" SCs, one for the "cross-thread failure" SC) — whichever keeps each test's assertion
  honest and minimal.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Phase boundary / requirements
- `.planning/ROADMAP.md` §"Phase 55: Milestone Acceptance — Real End-to-End Proof" — the four success
  criteria verbatim, the "proceed directly to fixture construction" note
- `.planning/REQUIREMENTS.md` line ~72 — SUSPEND-08's full wording

### Precedent phases (same milestone)
- `.planning/phases/53-suspend-class-interface-members/53-GATE-EVIDENCE.md` and
  `.planning/phases/54-overloaded-suspend-non-suspend-pairs/54-GATE-EVIDENCE.md` — the GATE-EVIDENCE
  structure and "both-legs gate reserved for Phase 55" statement this phase now has to actually deliver
- `.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/50-CONTEXT.md` — `kettle-runtime`'s
  purity boundary (no `kotlinx-coroutines`), relevant since SC3 requires `kotlin.coroutines.suspendCoroutine`
  stdlib-only

### Cross-milestone acceptance precedent (same shape of phase)
- v1.4 Phase 34 / v1.5 Phase 41's own real-library-acceptance phases — the precedent this phase's shape
  (closing acceptance phase, depends on all prior phases) matches, per ROADMAP.md's own citation

No other external specs/ADRs apply — requirements are fully captured above.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt`
  (Phase 53) and `SuspendOverloadRuntimeRoundTripTest.kt` (Phase 54) — the closest real
  kotlinc → plugin → derived facade → scalac → JVM harness pattern already proven for suspend specifically;
  both CPS outcomes (sync fast-path, async suspend-then-resume) and cross-thread failure propagation
  already have working test idioms in these files (via the `dev.kettle.runtime.fixture.SuspendFixture.kt`-
  style raw fixtures and `Future.fromSuspend`-based Scala consumer snippets) that this phase's e2e fixture
  can mirror end-to-end rather than invent from scratch.
- `kettle-runtime/src/test/scala/dev/kettle/runtime/FutureContinuationOutcomesTest.scala` (this session's
  rewrite) — real, working examples of all three CPS outcomes (sync success, sync throw, async
  success-on-another-thread, async failure-on-another-thread) using `Future.fromSuspend`, directly relevant
  to SC2/SC3/SC4's real-JVM assertions.
- `kettle-testkit/src/varargFixture/` — the closest existing dedicated-fixture-source-set precedent (a real,
  purpose-built Kotlin fixture compiled and consumed by real Scala, both overloads executed on a real JVM),
  useful as a structural template if the planner picks the dedicated-source-set path.

### Established Patterns
- "Both Scala 3 matrix legs" is a Gradle-level concern (`scalaTestVersion` property swap in
  `kettle-testkit/build.gradle.kts`/`kettle-compiler-plugin/build.gradle.kts`, `VERSCFG-01`), not an
  in-test parameterization — confirmed by grep, no `bothLegs`-style in-test helper exists in the codebase.
- Every phase in this milestone (51-54) explicitly deferred the both-legs blanket gate to Phase 55 — this
  phase is the first point in the milestone where that gate is actually expected to run for real.

### Integration Points
- None new — this phase composes entirely existing mapper/pickler/runtime-backing/kettle-runtime machinery
  from Phases 49-54. No new `RuntimeBackingKind` or TASTY emission shape is anticipated.

</code_context>

<specifics>
No specific requirements beyond the phase boundary and locked decisions above.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope. (No interactive discussion was needed: SUSPEND-08's wording,
the ROADMAP's four success criteria, and the explicit 2026-09-23 target-fixture decision leave no
founder-level gray area — this is a "prove the pipeline end-to-end" phase, matching Phase 51/53/54's own
measured, not-assumed pattern. Codebase scout found reusable harness patterns from Phases 53/54 and this
session's `kettle-runtime` test rewrite that materially de-risk fixture construction.)

</deferred>

---

*Phase: 55-milestone-acceptance-real-end-to-end-proof*
*Context gathered: 2026-09-25*
