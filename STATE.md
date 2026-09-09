---
gsd_state_version: 1.0
milestone: v1.4
milestone_name: Engine Hardening
status: "Phase 31 (Data Object Derivation) IN PROGRESS (5/6 plans). 31-05 (kettle-mapper
  enclosing-class-type-parameter refuse) has landed: new UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND;
  mapFunction/mapTypeParam/mapObjectDef thread enclosingClassTypeParamNames through every class/interface/
  enum/companion/nested-sealed-child owner call site, refusing a method/constructor type parameter whose
  bound references an ENCLOSING CLASS type parameter (http4k's real `fun <R : OUT>` in
  `LensInjector<IN,OUT>`) instead of crashing Scala3TreePickler and aborting the whole jar; the method's own
  type-param names are subtracted first so a shadowing name never misfires. 10 new mapper tests (4
  positive incl. the real LensInjector shape + a nested-in-type-argument bound; 6 negative incl. Arrow's
  real Atomic.update<V,U:V,R> sibling-bound shape). Http4kConsumerProofTest is now FULLY GREEN (4/4) against
  the real, unmodified http4k-core:6.58.0.0 — ROADMAP Phase 31 SC3 MET: all 207 units now emit (up from
  204/207), the refusal set reduces to exactly {LensExtractor,LensInjector,BiDiLens}, BodyMode.Memory/.Stream
  real-scalac-compile + real-JVM-execute to \"memory|stream\" (REQUIRED, hard-asserted), and the whole-jar
  real-dotc TASTY sweep is 0/207 failures. TWO findings surfaced mid-plan and were each explicitly
  coordinator-authorized rather than silently fixed: (1) a pre-existing test typo (Wildcard's real package
  is org.http4k.core, not .routing — javap-confirmed) was corrected; (2) a SECOND, independent,
  previously-unmeasured kettle-tasty-emitter defect was found (Wildcard's own `implements SimpleRange<Object>`
  hits the SAME APPLIEDtpt(162)/APPLIEDtype(161) tag-confusion family as the already-documented
  CLASS_LEVEL_APPLIED_FBOUND, but at a class's PARENT-type position rather than a type-parameter bound) —
  NOT fixed (kettle-tasty-emitter/src/main stays frozen this plan), routed to v1.5, Wildcard's own execution
  sub-probe recorded-not-asserted (OkHttpConsumerProofTest/30-02 precedent). No requirement ticked yet
  (DATAOBJ-01/02 owned exclusively by 31-06). Next up: 31-06 (closing plan: both-legs gate, GATE-EVIDENCE,
  frozen-boundary proof, v1.5 routings incl. BOTH the generics bug and the new APPLIEDtpt-family finding,
  DATAOBJ-01/02 ticked)."
stopped_at: "Completed 31-05-PLAN.md — kettle-mapper enclosing-class-type-parameter refuse.
  Http4kConsumerProofTest fully green (4/4) against real http4k-core:6.58.0.0; ROADMAP Phase 31 SC3 met.
  Two findings routed forward this session (Wildcard package typo, fixed; a second, independent
  APPLIEDtpt/162-family kettle-tasty-emitter defect on Wildcard's class-parent position, NOT fixed, routed
  to v1.5)."
last_updated: "2026-09-10T02:30:00.000Z"
last_activity: "2026-09-10 — executed 31-05-PLAN.md (kettle-mapper enclosing-class-type-parameter refuse).
  Task 1: new UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND (kettle-model); mapFunction/
  mapTypeParam/mapObjectDef thread a new enclosingClassTypeParamNames set through every owner call site
  (class/interface/enum/companion/nested-sealed-child; file-facade keeps the empty default); the guard
  fires only for ownerIsMethod, checks root-or-nested-in-type-argument bound references, and subtracts the
  method's own type-param names first to prevent shadowing false positives; a new
  referencedEnclosingClassTypeParam predicate kept separate from boundReferencesTypeParam (byte-unchanged).
  EnclosingClassTypeParamBoundRefusalTest: 10 tests. kettle-model:test, kettle-mapper:test,
  kettle-tasty-emitter:test all green. Task 2: re-running Http4kConsumerProofTest surfaced two successive
  findings, each stopped-and-reported rather than force-fixed: (1) Wildcard's real package is
  org.http4k.core not .routing (javap-confirmed, matches 31-RESEARCH.md's own correct citation) —
  coordinator-authorized 2-reference fix; (2) after that fix, Wildcard's own execution still failed with a
  NEW symptom (scala.MatchError: 162 / an ambiguous-implicit-extension-method fallback) — isolated via a
  throwaway, never-committed scratch probe to Wildcard's own `implements SimpleRange<Object>` (an applied
  interface in the class's PARENT position) hitting the SAME APPLIEDtpt/162 tag-confusion family
  CLASS_LEVEL_APPLIED_FBOUND already documents, at a previously-unmeasured emission site — coordinator
  decided: route to v1.5, do not touch kettle-tasty-emitter, split the Wildcard probe into a
  record-not-assert sub-probe (OkHttpConsumerProofTest/30-02 precedent) while keeping BodyMode.Memory/
  .Stream (ROADMAP SC3's own literal example) required and hard-asserted. Http4kConsumerProofTest now
  4/4 PASS; full :kettle-testkit:test (191 tests, incl. Arrow proofs) and :kettle-metadata-frontend:test
  both green. Evidence: evidence/31-05-http4k-green-scala-3.8.4.txt (new) + refreshed
  evidence/31-02-http4k-*-scala-3.8.4.txt. Confirmed zero byte-diff across kettle-tasty-emitter and all 5
  delivery-layer modules + kettle-metadata-frontend/src/main across the whole plan span. Commits: f4e8bcf
  (Task 1), 96d44af + bab7b66 + 6df5dfd (Task 2, three coordinator-authorized steps)."
progress:
  total_phases: 6
  completed_phases: 1
  total_plans: 6
  completed_plans: 5
  percent: 17
---

# Project State

## Project Reference

See: `.planning/PROJECT.md` (updated 2026-09-09 — v1.3 shipped; v1.4 scoped).

**Core value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it directly
from Kettle-generated TASTY, no Java-interop fallback needed.

**Current focus:** v1.4 (Engine Hardening) — fix five real, already-root-caused Kettle engine gaps found via
`examples/consumer-showcase/` during v1.3 (`data object` derivation crash, kotlinx-datetime multi-file-class
merge, `ByteArray` overload-poisoning, wrongly-abstract TASTY flags, a corrupted derived classfile). The
frozen-engine boundary (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`
`src/main`) is deliberately LIFTED this milestone — the first time since v1.2 Phase 22 — since that's exactly
where all five bugs live. Every other module's `src/main` stays frozen: no delivery-layer changes are in
scope. `SCALACLI-02`/`METALS-01`/`DOCTOR-01`/plugin-publishing remain deferred, not part of v1.4.

## Current Position

Phase: 31 (Data Object Derivation) — IN PROGRESS, 5/6 plans.
Next: 31-06-PLAN.md — closing plan: both-legs gate (3.8.4 + 3.3.8), `31-GATE-EVIDENCE.md`, frozen-boundary
  proof, v1.5 routings (the `fun <R:OUT>` generics bug AND the newly-found `APPLIEDtpt`/162 class-parent
  finding), DATAOBJ-01/02 ticked Validated.
Status: Phase 30 (Corrupted Classfile) closed 2026-09-09 via 30-04. Phase 31's Wave-0 scaffolding
  (31-01, 31-02), THE `kettle-model` fix (31-03), the nested sealed-child object route (31-04), and the
  enclosing-class-type-parameter refuse (31-05) are all complete. 31-05 added
  `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND` and threaded `enclosingClassTypeParamNames`
  through every `kettle-mapper` owner call site, so a method/constructor type parameter bounded by its
  ENCLOSING CLASS's own type parameter (`fun <R : OUT>` in real `LensInjector<IN,OUT>`) is refused per
  member instead of crashing `Scala3TreePickler` and aborting the whole jar — pinned by 10 new mapper
  tests including Arrow's real `Atomic.update<V,U:V,R>` sibling-bound shape. `Http4kConsumerProofTest` is
  now FULLY GREEN (4/4) against the real, unmodified `org.http4k:http4k-core:6.58.0.0` — **ROADMAP Phase
  31 SC3 is MET**: all 207 units emit (up from 204/207), the refusal set reduces to exactly
  `{LensExtractor, LensInjector, BiDiLens}`, `BodyMode.Memory`/`.Stream` real-scalac-compile + real-JVM-
  execute to `"memory|stream"` (required, hard-asserted), and the whole-jar real-dotc TASTY sweep is
  0 failures out of 207 entries. TWO findings surfaced mid-plan, each stopped-and-reported rather than
  silently fixed: (1) a pre-existing test typo — `Wildcard`'s real package is `org.http4k.core`, not
  `.routing` (`javap`-confirmed) — corrected with coordinator authorization; (2) a SECOND, independent,
  previously-unmeasured `kettle-tasty-emitter` defect — `Wildcard`'s own `implements SimpleRange<Object>`
  hits the SAME `APPLIEDtpt`(162)/`APPLIEDtype`(161) tag-confusion family the already-documented
  `CLASS_LEVEL_APPLIED_FBOUND` names, but at a class's PARENT-type position rather than a type-parameter's
  own bound — diagnosed via a throwaway, never-committed scratch probe, NOT fixed (kettle-tasty-emitter
  stays frozen this plan), routed to v1.5 by explicit coordinator decision, `Wildcard`'s own execution
  sub-probe now recorded-not-asserted (mirrors `OkHttpConsumerProofTest`/30-02's exact precedent for the
  pre-existing `okhttp3/Handshake` finding). Two `src/main` files changed this plan (`UnsupportedFeature.kt`,
  `KotlinToScala3Mapper.kt`); zero byte-diff confirmed across `kettle-tasty-emitter` + all 5 delivery-layer
  modules + `kettle-metadata-frontend/src/main`; no requirement ticked (DATAOBJ-01/02 owned exclusively by
  the closing plan, 31-06).
Last activity: 2026-09-10 — executed 31-05-PLAN.md (see `last_activity` in frontmatter for full detail).

Progress: [██░░░░░░░░] 17% (1/6 phases complete; Phase 30 done, 4 plans; Phase 31 in progress, 5/6 plans).
  Phase count 5 → 6: Phase 35 (Scala 3.9 LTS matrix bump, SCALA39-01/02) added 2026-09-09 by user decision —
  a dedicated closing infra phase after the five engine fixes, not folded into any of them. See ROADMAP.md
  § Phase 35.

## Performance Metrics

**Velocity (v1.0-v1.3 cumulative):** 155 plans across 29 phases (v1.0: 68, v1.1: 29, v1.2: 36, v1.3: 22).

**v1.4:**

| Phase | Plan  | Duration | Tasks | Files | Notes |
|-------|-------|----------|-------|-------|-------|
| 30    | 30-01 | ~40 min  | 3     | 7     | Wave-0 scaffolding; CorruptedClassfileFixtureTest RED by design (AIOOBE 214/214) |
| 30    | 30-02 | ~25 min  | 2     | 5     | OkHttpConsumerProofTest (4 @Test); real okhttp-jvm SC4 sweep + probes RED by design |
| 30    | 30-03 | ~45 min  | 2     | 11    | THE FIX: unconditional trailing KettlePadding section; both Wave-0 suites GREEN (default leg) |
| 30    | 30-04 | ~55 min  | 3     | 8     | Closing: both-legs engine gate green (3.8.4 + 3.3.8, 1492 tests / 0 fail each), 30-GATE-EVIDENCE.md, frozen-boundary proof, CORRUPT-01/02 ticked |
| 31    | 31-01 | ~45 min  | 3     | 13    | Wave-0 scaffolding A: dataObjectFixture source set (javap-confirmed real data object bytecode), http4kProbe, DataObjectEvidence, DerivedTastyLoadSweep; DataObjectFixtureTest RED on KotlinDecls.kt:404 |
| 31    | 31-02 | ~50 min  | 2     | 7     | Wave-0 scaffolding B: DataObjectRequireTest (5/5, 1 RED), MetadataDataObjectExtractionTest (2/2, 1 RED, front end exonerated), Http4kConsumerProofTest (4/4 RED, identical root cause) against real http4k-core:6.58.0.0 |
| 31    | 31-03 | ~40 min  | 2     | 12    | THE FIX: KClassDecl.init's two data-class guards relaxed (2-line diff); DataObjectFixtureTest bare/sealed-sibling GREEN at rung 3; nested-sealed + Http4kConsumerProofTest re-measured, each RED for a new, later, independent, pre-existing blocker, handed to 31-04/31-05 |
| 31    | 31-04 | ~45 min  | 3     | 11    | Nested sealed-child object route: 31-NESTED-OBJECT-VERDICT.md (native dotc TASTY ground truth, plain-object decision) + kettle-model/kettle-mapper/kettle-tasty-emitter route; DataObjectFixtureTest nested-sealed GREEN at rung 3 ("mem|str"); Http4kConsumerProofTest still RED but confirmed exclusively the separate fun<R:OUT> blocker (BodyMode itself maps cleanly) |
| 31    | 31-05 | ~3h      | 2     | 8     | Enclosing-class-type-parameter refuse: new UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND + threaded enclosingClassTypeParamNames; Http4kConsumerProofTest FULLY GREEN (4/4) against real http4k-core:6.58.0.0 — SC3 MET (207/207 units emit, exactly 3 refused types, "memory|stream" required-pass, 0/207 TASTY-sweep failures); 2 mid-plan findings coordinator-routed (Wildcard package typo fixed; a second APPLIEDtpt/162-family kettle-tasty-emitter defect on Wildcard's class-parent position found + routed to v1.5, not fixed) |

**v1.4 cumulative:** Phase 30 = 4 plans, 10 tasks; Phase 31 (in progress) = 5 plans, 12 tasks.

## Accumulated Context

### Decisions

Full decision log lives in `.planning/PROJECT.md`'s Key Decisions table. v1.4-specific decisions made during
roadmap creation:

- Frozen-engine boundary lifted for exactly 4 modules (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
  `kettle-metadata-frontend`) — all 5 delivery-layer modules (`kettle-consumer`, `kettle-gradle-plugin`,
  `kettle-consumer-support`, `kettle-sbt-plugin`, `kettle-mill-plugin`) remain frozen; v1.4 is exclusively
  engine-correctness work.
- BYTEARRAY-01/02 and ABSTRACT-01/02 combined into one phase (32) since both are independently diagnosed but
  share the same real triggering library/class shape (`okhttp3.RequestBody`).
- MULTIFILE-01/02 given its own dedicated phase (33), scheduled after the other three independent fixes,
  since it requires a genuinely new metadata-extraction capability (multi-classfile merging), not just a
  validation-check relaxation.
- CORRUPT-01/02 scheduled first (Phase 30) among the five fixes per the milestone brief's own recommendation —
  most severe finding, real bytecode corruption, root-causing it first may inform the other fixes.
- EXAMPLE-01 is the milestone's real-library acceptance phase (34), depending on all four fix phases — cannot
  run standalone or early.
- **Scala 3.9 LTS matrix bump = Phase 35, a dedicated closing infra phase** (user decision 2026-09-09, during
  Phase 30, after Scala 3.9.0 LTS shipped 2026-09-03). Chosen over folding the bump into an engine-fix phase
  or deferring to v1.5 — keeps each fix phase's theme clean while still shipping v1.4 validated on the current
  LTS. Latest leg `3.8.4 → 3.9.x`; `3.3.8` floor unchanged. SCALA39-01/02.
- **Dependency-scoped phase gate for Phases 32-33** (user decision 2026-09-09, during Phase 31 — speed): the
  closing gate runs `:test` only for changed-`src/main` modules + their reverse-deps + `kettle-testkit`
  (skips justified by the frozen-boundary proof, listed in GATE-EVIDENCE); scalac-version-sensitive suites
  (Scala-oracle / consumer-proof) run both legs, pure Kettle-output unit suites run once. Phases 31, 34, 35
  keep the full blanket both-legs gate. See PROJECT.md § Constraints.

v1.4 decisions made during Phase 30 execution:

- The trailing TASTY section Kettle emits after `ASTs` is named `KettlePadding`, deliberately NOT one of
  dotc's four standard section names (`ASTs`/`Positions`/`Comments`/`Attributes`) — dotc registers a real
  `PositionsSectionUnpickler` for `"Positions"`, so that name would hand it a zero-length reader and MOVE
  the crash rather than remove it. An unrecognised name is recorded by `TastyUnpickler.loadSections` and
  never parsed, which is exactly the "physical margin, no semantics" behaviour wanted. (`30-GATE-EVIDENCE.md`
  § Deviations 1; `30-03-SUMMARY.md`.)
- The Phase 30 fix is UNCONDITIONAL — `TastyFileWriter.assemble` appends the zero-length `KettlePadding`
  section for every emitted unit on both generation paths, never special-cased to `ABSTRACT`-ending files —
  closing the whole bug class (any pickled tree ending on a lookahead-sensitive byte) rather than the one
  `WebSocketListener` instance. (`30-RESEARCH.md` Open Question 1; `30-GATE-EVIDENCE.md` § SC4.)

### Pending Todos

- **31-06 starting point (closing plan):** `Http4kConsumerProofTest` is now fully green (4/4) — 31-05's
  own job is done. 31-06 needs: both-legs gate (3.8.4 + 3.3.8), `31-GATE-EVIDENCE.md`, frozen-boundary
  proof (confirm zero byte-diff across `kettle-tasty-emitter`/delivery-layer/`kettle-metadata-frontend`
  across ALL of 31-01..31-05, not just this plan), v1.5 routing of BOTH open findings (see Blockers/
  Concerns below), and DATAOBJ-01/02 ticked Validated in REQUIREMENTS.md.
- **Phase 32 (ABSTRACT-01) starting point:** `Scala3TreePickler.defDef`'s own `flags` block
  (`kettle-tasty-emitter/.../pickle/Scala3TreePickler.kt:539-544`) writes ONLY `EXTENSION` — it never
  writes `ABSTRACT`/`Deferred` for a method at all. Concrete entry point for ABSTRACT-01's method-level
  abstractness work. Found incidentally during Phase 30 research (`30-RESEARCH.md` step 10), deliberately
  untouched there. Recorded in `30-GATE-EVIDENCE.md` § 7.

### Blockers/Concerns

- 30-01 deviation (Rule 3): `ConcreteImpl` needed one constructor `val` so the corruptFixture jar emits a
  `*.kettle-backing` sidecar (`DerivedJarAssembler` step 5 hard-checks this). `AbstractNoCompanion.kt` — the
  actual reproduction — is byte-for-byte untouched. Non-blocking; documented in `30-01-SUMMARY.md`.
- 30-03 deviations (both Rule 1, test-only): `TastyEmitterTest`'s section-list assertion updated to
  `[ASTs, KettlePadding]`; `OkHttpConsumerProofTest`'s three-class probe `classOf` now uses
  `MemoryCache[?, ?]` (generic class — latent probe bug unmasked once the AIOOBE crash was fixed). No
  `src/main` scope creep; documented in `30-03-SUMMARY.md`.
- **KNOWN, ROUTED FORWARD, NOT FIXED** — the separate pre-existing `scala.MatchError: 162` (`APPLIEDtpt`)
  on `okhttp3/Handshake` (reached via `okhttp3/Call` → `okhttp3/Response`). Different exception type
  (`MatchError`, not AIOOBE) at a different code path (type-reading, not modifier-reading); named by
  neither CORRUPT-01 nor CORRUPT-02; already on PROJECT.md's deferred-to-v2 list. Confirmed present on
  BOTH matrix legs in Phase 30's gate (3.8.4 routes via `Handshake.tasty`, 3.3.8 via `Handshake.class`).
  Routed explicitly to **Phase 34** (`examples/consumer-showcase`'s real-OkHttp acceptance will hit it —
  `Handshake` is in `OkHttpClient.Builder().build()`'s reachable closure) and as a **v1.5 candidate**. See
  `30-GATE-EVIDENCE.md` § 7. The `OkHttpConsumerProofTest` Builder probe does not assert `result.success`;
  its 3 unconditional `assertFalse`s (no AIOOBE / no `WebSocketListener` diagnostic / no `is broken`) all
  pass on both legs — CORRUPT-01/02's own symptom is closed.
- **KNOWN, ROUTED FORWARD, NOT FIXED (31-05)** — the `fun <R : ClassTypeParam>` generics bug itself
  (`Scala3TreePickler.defDef` calling `selfAwareConstructorLevelTypeParam(owner=null)`) is refused (not
  fixed) per the 2026-09-09 user decision — the real fix (thread `owner` into `defDef`'s type-param-bound
  pickling, plus a per-unit `try/catch` in `DerivedJarAssembler`'s emit loop) stays a **v1.5 candidate**.
  Known downstream cost: Phase 34's showcase gets no typed http4k `Lens` API (`LensExtractor`/
  `LensInjector`/`BiDiLens` each lose their generic accessor methods). See
  `.planning/research/post-v1.4-candidates.md` § "Thread 2" and `31-05-SUMMARY.md`.
- **KNOWN, ROUTED FORWARD, NOT FIXED (31-05)** — a SECOND, independent, previously-unmeasured
  `kettle-tasty-emitter` defect: `org.http4k.core.Wildcard`'s own `implements SimpleRange<Object>` (an
  applied interface in the class's PARENT position) hits the SAME `APPLIEDtpt`(162)/`APPLIEDtype`(161)
  tag-confusion family the already-documented `UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND` names for
  a type-parameter's own bound — a previously-unmeasured emission site (a class's PARENT-type reference).
  Two measured symptoms of the identical crash: a plain `Wildcard.toString` reference degrades to dotc's
  implicit-extension-method fallback ("Required: ?{ toString: ? }"); an explicit upcast
  (`Wildcard: AnyRef`) instead throws the literal `scala.MatchError: 162`. Fixing the pickler's tag-
  selection logic is `kettle-tasty-emitter/src/main` work, outside 31-05's `kettle-mapper`-only scope —
  routed to **v1.5** by explicit coordinator decision, to be folded into
  `.planning/research/post-v1.4-candidates.md` § "Thread 1" / `unsupported-construct-triage.md`'s bucket-A
  "APPLIEDtpt family". `Http4kConsumerProofTest`'s Wildcard sub-probe does not assert `wildcardResult.success`
  (mirrors the `Handshake` precedent immediately above); `BodyMode.Memory`/`.Stream` — ROADMAP SC3's own
  literal example — remain a required, hard-asserted pass. See `31-05-SUMMARY.md` and
  `evidence/31-05-http4k-green-scala-3.8.4.txt`.
- The phase's `evidence/` `.txt` files embed volatile JUnit `@TempDir` paths; expect churn on reruns.
- `kettle-model` and `kettle-metadata-frontend`'s `tasks.test` blocks carry no `testLogging {
  exceptionFormat = FULL }` (only `kettle-testkit`'s does) — a failing test's console output there shows
  only the exception class + one in-test-file frame, never the deep root-cause frame. Verify against each
  module's real JUnit XML report (`build/test-results/test/*.xml`) instead of console grep when checking a
  specific stack frame in those two modules. Non-blocking; documented in `31-02-SUMMARY.md`.

## Session Continuity

Last session: 2026-09-10T02:30:00.000Z
Resume file: None
Stopped at: Completed 31-05-PLAN.md — kettle-mapper enclosing-class-type-parameter refuse.
  Http4kConsumerProofTest fully green (4/4) against real, unmodified http4k-core:6.58.0.0; ROADMAP Phase
  31 SC3 met. Two findings routed forward this session: a pre-existing Wildcard package typo (fixed) and
  a second, independent APPLIEDtpt/162-family kettle-tasty-emitter defect on Wildcard's own class-parent
  position (NOT fixed, routed to v1.5). Next: 31-06-PLAN.md (closing plan: both-legs gate,
  31-GATE-EVIDENCE.md, frozen-boundary proof, v1.5 routings, DATAOBJ-01/02 ticked).
