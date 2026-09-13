---
gsd_state_version: 1.0
milestone: v1.5
milestone_name: Engine Gap Closure
status: "Phase 37 plan 37-04 (LENS-01 rung-3 consumer-surface measurement) COMPLETE 2026-09-13 -- measured
  rungs A (bare BiDiLens[Request,String] reference), B (the literal LENS-01 fun <R : OUT> inject(...)
  acceptance surface), C (SC2's literal Query.string()/Path.of() DSL construction, via LensSpecKt.string(Query)
  -- a top-level Kotlin extension function maps to a plain leading parameter, never a Scala 3 extension
  clause), and D (real JVM execution) against real, unmodified org.http4k:http4k-core:6.58.0.0. Rungs A/B/C
  all compile -Werror clean with zero enclosing-class diagnostics -- LENS-01 itself is proven at compile
  time, including SC2's own named construction examples. Rung D is honestly BLOCKED on both attempted paths
  by two gaps that are NOT LENS-01: (1) an as-yet-UNNAMED finding -- the derived org/http4k/lens/Query$.class
  module-facade's real super_class is java/lang/Object, not BiDiLensSpec, so the JVM verifier rejects passing
  Query where BiDiLensSpec is statically required despite clean compile-time typechecking (no existing v1.5
  requirement ID covers this; root-caused via javap on the actual derived jar, not guessed); (2) COMPANION-02
  (Phase 38, still open) -- Request.create(...) (the exact shape REQUIREMENTS.md's own Response.create(...)
  example names) is absent from the derived Request$ module facade, which only forwards invoke/apply.
  Body.auto() (SC2's third named example) was not attempted -- it belongs to a separate http4k-format-*
  artifact never resolved into this plan's classpath, not a Kettle gap. Landed one permanent,
  anti-vacuity-guarded regression test asserting Rung C, green on both Scala 3 matrix legs (3.9.0 default:
  7/7 tests 0 failures/errors; 3.3.8 LTS floor: 7/7 tests 0 failures/errors). Zero production code touched
  (git diff --name-only HEAD~1 -- '*/src/main/*' empty). LENS-01 is NOT ticked in REQUIREMENTS.md by this
  plan -- only plan 37-07 (the phase's closing plan) does that; it should render SC2 SATISFIED for the
  compile-time surface with both Rung-D blockers carried forward by name, not silently dropped. Commits:
  af36072 (Task 1 measurement), 14e3fe2 (Task 2 permanent test, both matrix legs). See
  .planning/phases/37-lens-f-bound-erasure-fixes/37-04-SUMMARY.md. NEXT STEP: plan 37-05 (FBOUND-01 engine
  fix: thread typeParamBounds through JvmDescriptors/JvmErasure and RuntimeBackingSpec's method-forwarder
  call site, backed by fresh kotlinc+javap ground truth and a second golden-byte-movement audit).
  // PRIOR: Phase 37 plan 37-03 (LENS-01 mapper half) COMPLETE 2026-09-13 -- flipped the four POSITIVE
  EnclosingClassTypeParamBoundRefusalTest cases RED-first (assert survival with a concrete upperBound
  instead of refusal), then deleted the obsolete ENCLOSING_CLASS_TYPE_PARAM_BOUND refuse block in
  KotlinToScala3Mapper.kt's mapTypeParam (all 10 tests green). Removed the entire now-dead
  enclosingClassTypeParamNames threading mechanism (mapTypeParam/mapFunction/mapObjectDef parameters, the
  referencedEnclosingClassTypeParam helper, every per-owner local and call-site argument) -- zero surviving
  readers confirmed by grep + compile-guided removal; :kettle-mapper:test, :kettle-tasty-emitter:test,
  :kettle-compiler-plugin:test all green, confined to KotlinToScala3Mapper.kt. Flipped
  Http4kConsumerProofTest's real-http4k assertEquals (previously pinning exactly three refused types) to an
  empty-set assertion plus a new anti-vacuity check that LensExtractor/LensInjector/BiDiLens still emit real
  .tasty; all 6 tests green against real, unmodified org.http4k:http4k-core:6.58.0.0. LENS-01 is now closed
  end-to-end (37-01 pickler fix + 37-02 fixture re-point + 37-03 mapper refuse removal) but NOT yet ticked in
  REQUIREMENTS.md -- only plan 37-07 (the phase's closing plan) does that, per this project's own
  multi-plan-requirements bookkeeping discipline. Commits: d90833e (RED flip), d43e628 (refuse removal),
  3bc0d67 (dead-code removal), 532b0a7 (real-http4k assertion flip). See
  .planning/phases/37-lens-f-bound-erasure-fixes/37-03-SUMMARY.md. Also logged one unrelated, pre-existing
  discovery (deferred-items.md): kettle-testkit's kettle.dataObjectEvidence.dir Gradle property still points
  at the pre-archival .planning/phases/31-data-object-derivation/evidence path; gitignored the stray
  regenerated directory, did not fix the underlying Gradle wiring (out of scope). NEXT STEP: plan 37-04
  (LENS-01 rung-3: measure the reachable real-http4k Lens consumer surface rung by rung, then land the
  highest achievable rung as a permanent test on both Scala 3 matrix legs).
  // PRIOR: Phase 37 plan 37-02 (LENS-01 robustness-fixture addendum) COMPLETE 2026-09-13 -- measured the
  predicted staleness for real (PerUnitEmissionRobustnessTest's METHOD-level trigger stopped throwing
  after 37-01, skipped went empty), spiked a CLASS-level replacement against the real pipeline (raw stack
  trace confirmed primaryConstructor -> selfAwareConstructorLevelTypeParam(owner = null) ->
  upperBoundTreePicked -> selfAwareTypeRef -> typeRef, Scala3TreePickler.kt:1161), then re-pointed the real
  fixture onto LensInjector's own CLASS type parameter IN (injectDanglingClassTypeParameterBound replacing
  the now-deleted, unreferenced method-scoped helper). All four PerUnitEmissionRobustnessTest cases green
  again (skipped.size == 1 intact, zero assertions weakened), whole :kettle-consumer:test suite green (37
  tests, 0 failures/0 errors across 7 classes), zero production code touched. Commits: fc423a5 (spike
  evidence), cbc5315 (re-point). See
  .planning/phases/37-lens-f-bound-erasure-fixes/37-02-SUMMARY.md.
  // PRIOR: Phase 37 plan 37-01 (LENS-01 engine fix) COMPLETE 2026-09-13 -- threaded the real enclosing
  owner through Scala3TreePickler.defDef's type-parameter-bound chain
  (selfAwareConstructorLevelTypeParam/upperBoundTreePicked/andTypePicked); a method type parameter bounded
  by an enclosing class's own type parameter (http4k's LensInjector<IN, OUT> shape) now emits real,
  scalac-accepted TASTY. primaryConstructor's own call site deliberately keeps owner = null so a
  class-level dangling bound still throws. Golden-byte audit: 55/441/0/0/0 post-fix vs. 54/438/0/0/0
  pre-fix, delta fully accounted for by this plan's own 3 new tests, UNEXPECTED: 0. Commits: 18a7df6 (RED
  test + baseline), 7ded714 (the fix), df811ea (golden-movement audit). See
  .planning/phases/37-lens-f-bound-erasure-fixes/37-01-SUMMARY.md.
  // PRIOR: Phase 36 (Per-Unit Derivation Robustness) COMPLETE 2026-09-12 -- ROBUST-01 Validated, 2 plans,
  full blanket gate green (:kettle-consumer:check + :kettle-testkit:test), frozen boundary honored (only
  kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt changed).
  // PRIOR: v1.5 Engine Gap Closure ROADMAP CREATED 2026-09-12. 6 phases (36-41), 8 requirements
  (ROBUST-01, LENS-01, FBOUND-01, COMPANION-01, COMPANION-02, DEFAULTBRIDGE-01, VARARG-01, EXAMPLE-02),
  100% coverage, zero orphaned requirements. Phase 36 (Per-Unit Derivation Robustness) is next, lands
  first by explicit user decision to de-risk every phase below (turns a throwing derivation unit into a
  graceful located skip instead of an aborted whole-jar derivation). Sequencing: 36 (robustness) -> 37
  (Lens owner=null + FBOUNDED_METHOD_TYPE_PARAMETER erasure, batched -- same pickler/erasure territory
  per unsupported-construct-triage.md buckets A6/A7) -> 38 (Status/Response companion-surface backing,
  batched -- suspected one root cause per bucket A5) -> 39 (kotlinx-datetime $default/OverloadMarker
  bridge exposure, independent) -> 40 (kotlin.Array<T> vararg support for http4k routes(vararg ...),
  independent) -> 41 (milestone acceptance -- examples/consumer-showcase rewritten to use the real,
  idiomatic API for all five original gaps, zero workarounds remaining, matching v1.4 Phase 34's own
  real-library milestone-acceptance precedent; zero Kettle engine src/main expected to be touched this
  phase). Frozen-boundary expectation for the milestone: kettle-model/kettle-mapper/kettle-tasty-emitter/
  kettle-metadata-frontend src/main (the modules v1.4 touched for similar engine-fix work), plus
  kettle-consumer specifically for Phase 36's DerivedJarAssembler fix. Files written this session:
  ROADMAP.md (Phase Details for 36-41 + Progress table rows + v1.5 milestone summary paragraph),
  REQUIREMENTS.md (Traceability table filled, Coverage 8/8 mapped), STATE.md (this file) -- all
  hand-edited per this project's own multi-plan-requirements bookkeeping discipline (no gsd-tools
  state-mutating subcommand invoked).
  // UPDATE 2026-09-12 (36-01 execution, COMPLETE): Task 1 done/committed (db00993, kctfork wired into
  kettle-consumer + working in-process fixture-jar harness). Task 2 was initially BLOCKED (docs commit
  10feb48): measured FOUR LensInjector trigger shapes against the real DerivedJarAssembler.assemble()
  pipeline, all four refused upstream by kettle-mapper's own Phase-31 ENCLOSING_CLASS_TYPE_PARAM_BOUND
  guard (KotlinToScala3Mapper.kt:1620-1644) before reaching the emitter -- LENS-01 is no longer reachable
  at DerivedJarAssembler's emission-time catch site. Further research confirmed every OTHER currently-open
  v1.5 gap (FBOUND-01, COMPANION-01/02, DEFAULTBRIDGE-01, VARARG-01) is likewise mapper-refused or
  non-crashing -- no natural trigger exists today. RE-SCOPED (commit f0ee759, per 36-CONTEXT.md's own
  sanctioned synthetic-fault-injection fallback) to a forged @kotlin.Metadata dangling type-parameter-id
  bound, reaching the identical real Scala3TreePickler.typeRef throw site/IllegalArgumentException shape
  LENS-01 itself exercises. Task 3 (commit 5c4b0c6) implemented the per-unit try/catch(RuntimeException)
  fix exactly as originally specified in DerivedJarAssembler.kt. Full kettle-consumer + kettle-testkit
  suites green, zero regressions, frozen boundary honored (only kettle-consumer touched).
  See .planning/phases/36-per-unit-derivation-robustness/36-01-SUMMARY.md. NEXT STEP: plan 36-02 (full
  blanket gate, 36-GATE-EVIDENCE.md, ROBUST-01 tick in REQUIREMENTS.md).
  // PRIOR: v1.4 Engine Hardening MILESTONE COMPLETE 2026-09-12 -- all 7 phases (30, 31, 32, 33, 34,
  34.1, 35) done, 15/15 requirements Validated. Milestone audit PASSED
  (.planning/v1.4-MILESTONE-AUDIT.md): 15/15 requirements Validated across 3 independent sources, 7/7
  phases independently goal-backward verified, zero critical gaps, zero orphaned requirements, zero
  broken E2E flows. Full v1.4 phase-by-phase history archived in ROADMAP.md's v1.4 Progress-section
  narrative and .planning/milestones/v1.4-ROADMAP.md / v1.4-REQUIREMENTS.md."
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-09-12)

**Core value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it
directly from Kettle-generated TASTY, no Java-interop fallback needed.
**Current focus:** Phase 37 — Lens & F-Bound Erasure Fixes (v1.5 Engine Gap Closure)

## Current Position

Phase: 37 of 41 (Lens & F-Bound Erasure Fixes)
Plan: 4 of 7 in current phase
Status: Plan 37-04 (LENS-01 rung-3 consumer-surface measurement) COMPLETE. 3 plans remain in Phase 37
  (37-05 through 37-07).
Last activity: 2026-09-13 — Executed plan 37-04: measured rungs A/B/C/D against real, unmodified
  http4k-core-6.58.0.0. Rungs A (bare reference), B (the literal LENS-01 fun <R : OUT> inject surface), and
  C (SC2's literal Query.string()/Path.of() DSL construction) all compile -Werror clean. Rung D (real JVM
  execution) is honestly BLOCKED by two non-LENS-01 gaps: an unnamed Query$ module-facade supertype defect
  (new finding) and COMPANION-02 (Request.create bridging, Phase 38's scope) — both root-caused via javap on
  the real derived jar. Landed one permanent, anti-vacuity-guarded test asserting Rung C, green on both
  Scala 3 matrix legs. LENS-01 is proven at compile time for its own surface (37-01+37-02+37-03+37-04) but
  not yet ticked in REQUIREMENTS.md. Plan 37-05 is next (FBOUND-01 engine fix).

Progress: [███░░░░░░░] 23% (v1.5; v1.0-v1.4 all previously shipped, see MILESTONES.md; 1 of 6 v1.5 phases
  fully done, Phase 37 in progress at 4/7 plans)

## Performance Metrics

**Velocity (cumulative, v1.0-v1.4):**
- Total plans completed: 218 (68 + 29 + 36 + 22 + 41 + 8 across 34.1, folded into the 41, + 2 for 36)
- v1.5: 6 plans completed so far (36-01, 36-02, 37-01, 37-02, 37-03, 37-04)

**By Milestone:**

| Milestone | Phases | Plans | Status |
|-----------|--------|-------|--------|
| v1.0 | 10 | 68 | Shipped 2026-08-28 |
| v1.1 | 8 | 29 | Shipped 2026-09-04 |
| v1.2 | 6 | 36 | Shipped 2026-09-06 |
| v1.3 | 5 | 22 | Shipped 2026-09-09 |
| v1.4 | 7 | 41 | Shipped 2026-09-12 |
| v1.5 | 6 | 6 | In progress |

**Recent Trend:**
- v1.4 ran 2026-09-09 → 2026-09-12 (4 days, 7 phases). v1.5 Phase 36 (2 plans) completed 2026-09-12, same
  day as v1.5's own kickoff. Phase 37 plan 01 (LENS-01 engine fix) completed 2026-09-13, ~14 min. Phase 37
  plan 02 (robustness-fixture addendum) completed 2026-09-13, ~20 min. Phase 37 plan 03 (LENS-01 mapper
  half) completed 2026-09-13, ~55 min. Phase 37 plan 04 (LENS-01 rung-3 consumer-surface measurement)
  completed 2026-09-13, ~30 min.

*Updated after each plan completion*

## Accumulated Context

### Decisions

Decisions are logged in PROJECT.md Key Decisions table.
Recent decisions affecting current work:

- v1.5 scope confirmed 2026-09-12 (locked during v1.4 close-out, reconfirmed at `/gsd:new-milestone`
  time): fix the five real, still-open engine gaps navigated around in `examples/consumer-showcase`
  during v1.4, plus two closely-related already-diagnosed items (LENS-01, FBOUND-01), then rewrite
  `examples/consumer-showcase` to remove every workaround.
- Phase 36 (ROBUST-01) lands first, ahead of any other fix — de-risks every subsequent phase by turning
  a throwing derivation unit into a graceful skip.
- Phase 37 batches LENS-01 + FBOUND-01 (same pickler/erasure territory); Phase 38 batches COMPANION-01 +
  COMPANION-02 (suspected shared root cause); Phase 39 (DEFAULTBRIDGE-01) and Phase 40 (VARARG-01) are
  each independent root-cause investigations; Phase 41 is the milestone's closing acceptance phase.
- Plan 37-01 (2026-09-13): `primaryConstructor`'s call site deliberately keeps `owner = null` while only
  `defDef` receives the real enclosing owner — a class is not its own enclosing class, and
  `ctorTypeParamLabels` already resolves a class's own-type-parameter self-references before `typeRef`'s
  owner branch is ever reached. This asymmetry was deliberate and load-bearing for plan 37-02's re-point
  (see below — RESOLVED).
- Plan 37-02 (2026-09-13): `PerUnitEmissionRobustnessTest`'s regression trigger re-pointed from
  `LensInjector.inject`'s METHOD type parameter `R` (fixed by 37-01, no longer throws) onto
  `LensInjector`'s own CLASS type parameter `IN` (still throws via `primaryConstructor`'s `owner = null`
  path). `injectDanglingTypeParameterBound` (the method-scoped forging helper) was deleted, not kept
  dead, once its only call site was replaced. `primaryConstructor`'s `owner = null` is now an explicitly
  documented, load-bearing dependency of ROBUST-01's only regression coverage — a future phase that also
  threads a real owner through `primaryConstructor` will correctly make this fixture's `skipped`
  assertions fail loudly again, per the refreshed STALENESS MARKER in
  `PerUnitEmissionRobustnessTest.kt`'s own class KDoc.
- Plan 37-03 (2026-09-13): the mapper's `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse (Phase 31's stopgap) is
  fully removed, along with its entire `enclosingClassTypeParamNames` threading mechanism (confirmed zero
  surviving readers by grep + compile-guided removal) — nothing narrower was left in place, matching the
  plan's own RECOMMENDED full-deletion option. The `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND`
  enum entry itself is retained, unused, per `UnsupportedFeature.kt`'s own retained-but-unused convention
  (do not delete it in a future plan). `Http4kConsumerProofTest`'s real-http4k assertion now requires an
  EMPTY refusal set plus a positive anti-vacuity check that `LensExtractor`/`LensInjector`/`BiDiLens` still
  emit real `.tasty` — a future regression in either direction (refusal reappears, OR the types silently
  stop deriving) will fail this test.
- Plan 37-04 (2026-09-13): Rung D (real JVM execution) is measured but deliberately NOT asserted by the
  permanent regression test — it is blocked by two real, distinct, non-LENS-01 gaps found by extracting and
  `javap`-ing the actual derived jar (not just reading the surface diagnostic): a new, unnamed `Query$`
  module-facade supertype-backing defect (no existing v1.5 requirement ID covers it — `Query$`'s real
  `super_class` is `java/lang/Object`, not `BiDiLensSpec`, despite the `.tasty` signature typechecking it as
  one), and COMPANION-02 (`Request.create(...)`, the exact shape REQUIREMENTS.md's own `Response.create(...)`
  example names, absent from the derived `Request$` facade which only forwards `invoke`/`apply`). Both are
  named explicitly in the permanent test's own KDoc and in `evidence/37-04-lens-rung3-scala-3.8.4.txt` for
  Phase 38/41 to pick up — carried forward, not silently dropped.

### Pending Todos

None yet for v1.5 — see `.planning/todos/pending/` if any exist from prior milestones.

### Blockers/Concerns

No active blockers. Phase 37 is 4/7 plans complete; plan 37-05 (FBOUND-01 engine fix) is next.

**Non-blocking, new finding (37-04, 2026-09-13):** the derived `org/http4k/lens/Query$.class` module-facade
(Kettle's synthetic Scala-module wrapper for a plain Kotlin `object X : SomeGenericSuperclass(...)`, as
opposed to a companion object) does not propagate that object's own real supertype onto the facade class —
real, measured JVM `VerifyError` (`Type 'org/http4k/lens/Query$' ... is not assignable to
'org/http4k/lens/BiDiLensSpec'`) when a value typed via that object is passed where its declared supertype is
statically required, even though it type-checks cleanly at compile time from the `.tasty` signature. Not
caught by any existing `frontEndDiagnostics`/`mapperUnsupported`/`skipped` diagnostic. Does not match
COMPANION-01 (constant getters) or COMPANION-02 (invoke-style factories) by their own REQUIREMENTS.md
definitions — no requirement ID names it today. Full technical detail:
`.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-04-lens-rung3-scala-3.8.4.txt`. Not fixed (outside
this plan's frozen boundary); handed to Phase 38/41 for scoping.

**Non-blocking (37-03, 2026-09-13):** `kettle-testkit`'s `kettle.dataObjectEvidence.dir` Gradle property
still points at the pre-archival `.planning/phases/31-data-object-derivation/evidence` path (v1.4's own
milestone archival moved that phase directory to `.planning/milestones/v1.4-phases/31-data-object-
derivation/evidence/` without updating the Gradle wiring). Any `Http4kConsumerProofTest` run regenerates a
stray, now-gitignored directory at the old path. Logged in
`.planning/phases/37-lens-f-bound-erasure-fixes/deferred-items.md`; not fixed (unrelated to LENS-01, outside
this plan's frozen boundary).

**RESOLVED (37-02, 2026-09-13):** `PerUnitEmissionRobustnessTest`'s synthetic dangling-bound trigger (a
forged `@kotlin.Metadata` dangling type-parameter-id bound, landed 36-01) sat at a METHOD-level type
parameter — the exact path plan 37-01 fixed, which would have silently disabled ROBUST-01's only
regression coverage. Measured the staleness for real (staleness proof:
`.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-02-repoint-spike.txt`), then re-pointed the
trigger onto `LensInjector`'s own CLASS type parameter `IN` (`primaryConstructor`'s call site, which 37-01
deliberately keeps at `owner = null`). All four robustness tests green again, `skipped.isNotEmpty()`
assertions unchanged. See `.planning/phases/37-lens-f-bound-erasure-fixes/37-02-SUMMARY.md`.

**RESOLVED (36-01, 2026-09-12):** Plan 36-01's Task 2 regression fixture could not reproduce LENS-01 (the
`Lens owner=null` emission-time throw) at `DerivedJarAssembler`'s catch site — `kettle-mapper`'s
`KotlinToScala3Mapper.kt:1620-1644` (Phase 31's `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse) already
intercepts every measured `LensInjector`-shaped trigger upstream of the emitter. Further research confirmed
no natural, currently-open construct throws at this catch site at all (every other v1.5 gap is likewise
mapper-refused or non-crashing). Re-scoped per CONTEXT.md's own sanctioned synthetic-fault-injection
fallback: a forged `@kotlin.Metadata` dangling type-parameter-id bound reaches the identical real throw
site/exception shape. Plan 36-01 is now COMPLETE (all 3 tasks). Full trace:
`.planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix.txt` (current, re-scoped
measurement), `evidence/36-01-red-before-fix-v1-lens01-superseded.txt` (original 4-shape measurement,
preserved), and `.planning/phases/36-per-unit-derivation-robustness/36-01-SUMMARY.md`.

Carried awareness from v1.4 research (non-blocking, informational): `okio.ByteString`'s
A1-family status remains deliberately unmeasured (not in v1.5 scope); A8/A9/A10 (`Wildcard` stale
`toString`, `Sorter` cyclic-reference, `AppliedIntRepo` `NoSuchMethodError`) explicitly deferred past v1.5.

## Session Continuity

Last session: 2026-09-13 — Executed 37-04-PLAN.md (Phase 37's fourth plan): Task 1 (`af36072`) measured
  rungs A/B/C/D against real, unmodified `org.http4k:http4k-core:6.58.0.0` in a scratch probe. Rungs A (bare
  reference), B (the literal `fun <R : OUT> inject(...)` LENS-01 surface), and C (SC2's literal
  `Query.string()`/`Path.of()` DSL construction, real spelling `LensSpecKt.string(Query)`) all compiled
  `-Werror` clean. Rung D (real JVM execution) failed on both attempted paths; extracted and `javap`'d the
  actual derived jar to root-cause both: a new, unnamed `Query$` module-facade supertype-backing defect, and
  COMPANION-02 (`Request.create(...)` bridging). Task 2 (`14e3fe2`) replaced the scratch probe with one
  permanent, anti-vacuity-guarded test asserting Rung C, run STRICTLY SEQUENTIALLY on both Scala 3 matrix
  legs (3.9.0 default, 3.3.8 LTS floor) — both `BUILD SUCCESSFUL`, 7/7 tests, 0 failures/errors each, zero
  production code touched.
Stopped at: Plan 37-04 COMPLETE — see .planning/phases/37-lens-f-bound-erasure-fixes/37-04-SUMMARY.md.
  Next: plan 37-05 (FBOUND-01 engine fix: thread `typeParamBounds` through `JvmDescriptors`/`JvmErasure` and
  `RuntimeBackingSpec`'s method-forwarder call site, backed by fresh `kotlinc`+`javap` ground truth and a
  second golden-byte-movement audit).
Resume file: .planning/phases/37-lens-f-bound-erasure-fixes/37-04-SUMMARY.md
