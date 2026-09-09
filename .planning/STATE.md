---
gsd_state_version: 1.0
milestone: v1.4
milestone_name: Engine Hardening
status: "Phase 31 (Data Object Derivation) IN PROGRESS (4/6 plans). 31-04 (nested sealed-child object
  route) has landed: kettle-model's Scala3ObjectDef.init pairing invariant narrowed to an explicit
  partition (standalone singleton vs paired case-class companion, discriminated by operatorAlias==null
  on any apply-named method); kettle-mapper routes a nested sealed-hierarchy-child object/data object
  through the parent's companion with an owner-qualified JVM facade name and owner-qualified TERM @Child;
  kettle-tasty-emitter pickles + runtime-backs the standalone nested module (real MODULE$).
  DataObjectFixtureTest's nested-sealed method is now GREEN at rung 3 (real scalac -Werror + real JVM:
  \"mem|str\"). Http4kConsumerProofTest remains RED (all 4 methods) — confirmed via a throwaway
  mapper-only probe that BodyMode itself now maps cleanly (0 mapperUnsupported, isSealed, 2 @Child,
  nestedObjects=[Memory,Stream]); the abort is exclusively the separate, pre-existing fun<R:OUT>
  enclosing-type-param blocker in org.http4k.lens.*, 31-05's job. A real false positive (operator-alias
  apply forwarder on BodyMode.Memory/.Stream's own `invoke`) was found deriving real http4k-core and
  fixed mid-plan. No requirement ticked yet (DATAOBJ-01/02 owned exclusively by 31-06). Next up: 31-05
  (kettle-mapper enclosing-class-type-parameter refuse)."
stopped_at: "Completed 31-04-PLAN.md — nested sealed-child object route across kettle-model +
  kettle-mapper + kettle-tasty-emitter. DataObjectFixtureTest's nested-sealed method GREEN at rung 3;
  Http4kConsumerProofTest still RED but for the SEPARATE, already-known fun<R:OUT> blocker only (BodyMode
  itself confirmed mapping cleanly via a throwaway probe)."
last_updated: "2026-09-10T00:55:00.000Z"
last_activity: "2026-09-10 — resumed and completed 31-04-PLAN.md (nested sealed-child object route).
  Task 1 (31-NESTED-OBJECT-VERDICT.md) was already committed by a prior, stalled session — verified sound
  and complete (all 8 verdict sections, both native TastyPrinter dumps present, no source changed) rather
  than redone. Task 2: kettle-model's Scala3ObjectDef.init nestedObjects/nestedClasses pairing invariant
  narrowed to an explicit partition; kettle-mapper's KotlinToScala3Mapper routes a nested sealed-child
  object/data object through mapObjectDef into the parent's companion with an owner-qualified
  jvmFacadeInternalName; SealedHierarchySynthesis builds an owner-qualified TERM @Child for such a child.
  New NestedObjectSealedChildTest (8 tests, 3 negative/narrowness cases). ./gradlew :kettle-model:test
  and :kettle-mapper:test both green, whole suites. Task 3: Scala3TreePickler.moduleClass emits a
  standalone nestedObjects entry (no nestedClasses sibling) as a plain VALDEF+TYPEDEF pair after the
  paired entries; RuntimeBackingSpec gained standaloneNestedModuleSpecsFor yielding a MODULE_FACADE spec.
  ./gradlew :kettle-tasty-emitter:test — 424 passed, 0 failed, zero golden-byte movement.
  DataObjectFixtureTest — all 4 methods PASS, nested case real-JVM-executes \"mem|str\". Found + fixed a
  real false positive deriving real http4k-core: Scala3ObjectDef.init's orphaned-companion discriminator
  wrongly rejected BodyMode.Memory/.Stream (each declares operator fun invoke(InputStream), forwarded by
  FIDELITY-02 to a method literally named \"apply\") — fixed by keying off operatorAlias==null instead of
  mere method name; added a regression test. Http4kConsumerProofTest still RED (all 4 methods) but
  confirmed via a throwaway, never-committed mapper-only probe that BodyMode maps cleanly (0
  mapperUnsupported, isSealed=true, 2 @Child annotations, nestedObjects=[Memory,Stream]) — the abort is
  exclusively the separate fun<R:OUT> blocker (31-05's job). Evidence written to
  evidence/31-04-nested-green-scala-3.8.4.txt and evidence/31-04-http4k-post-nested-scala-3.8.4.txt.
  Confirmed zero byte-diff across all 5 delivery-layer modules + kettle-metadata-frontend/src/main across
  the whole plan span. Commits: 3153147 (Task 2), cc2cc94 (Task 3); Task 1 was a66e8f1 (prior session)."
progress:
  total_phases: 6
  completed_phases: 1
  total_plans: 6
  completed_plans: 4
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

Phase: 31 (Data Object Derivation) — IN PROGRESS, 4/6 plans.
Next: 31-05-PLAN.md — the `kettle-mapper` enclosing-class-type-parameter `refuse` (a method type
  parameter bounded by an enclosing class type parameter, `fun <R : OUT>` in `LensInjector<IN,OUT>`),
  closing `Http4kConsumerProofTest`'s `fun <R:OUT>` blocker with a graceful per-unit skip instead of a
  whole-jar abort.
Status: Phase 30 (Corrupted Classfile) closed 2026-09-09 via 30-04. Phase 31's Wave-0 scaffolding
  (31-01, 31-02), THE `kettle-model` fix (31-03), and the nested sealed-child object route (31-04) are
  complete. 31-04 measured native dotc TASTY ground truth for a nested singleton child of a sealed parent
  (`31-NESTED-OBJECT-VERDICT.md`: plain `object`, not `case object`) and routed it across `kettle-model` +
  `kettle-mapper` + `kettle-tasty-emitter` — the 08-07 nested-object exclusion narrowed by exactly one
  case (sealed-hierarchy child), pinned by 8 mapper tests including 3 negative/narrowness cases.
  `DataObjectFixtureTest`'s `nested sealed` method now PASSES at rung 3 (real scalac `-Werror` + real JVM:
  `"mem|str"`). `Http4kConsumerProofTest` remains RED (all 4 methods), but confirmed — via a throwaway,
  never-committed mapper-only probe — to be EXCLUSIVELY the separate, pre-existing `fun <R:OUT>`
  enclosing-type-param blocker in `org.http4k.lens.*` (31-05's job); `BodyMode` itself now maps cleanly (0
  mapperUnsupported entries, `classDef.isSealed=true`, 2 real `@Child` annotations,
  `nestedObjects=[Memory,Stream]`). A real false positive (an operator-alias `apply` forwarder from
  `BodyMode.Memory`/`.Stream`'s own `operator fun invoke`) was found deriving real http4k-core and fixed
  mid-plan (`kettle-model`'s orphaned-companion discriminator now keys off `operatorAlias == null`, not
  mere method name). Three `src/main` files changed this plan (`Scala3Tree.kt`, `KotlinToScala3Mapper.kt`,
  `SealedHierarchySynthesis.kt`, `Scala3TreePickler.kt`, `RuntimeBackingSpec.kt` — all within the 4
  unfrozen v1.4 engine modules); zero byte-diff confirmed across all 5 delivery-layer modules +
  `kettle-metadata-frontend/src/main`; no requirement ticked (DATAOBJ-01/02 owned exclusively by the
  closing plan, 31-06).
Last activity: 2026-09-10 — resumed and executed 31-04-PLAN.md (see `last_activity` in frontmatter for
  full detail).

Progress: [██░░░░░░░░] 17% (1/6 phases complete; Phase 30 done, 4 plans; Phase 31 in progress, 4/6 plans).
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

**v1.4 cumulative:** Phase 30 = 4 plans, 10 tasks; Phase 31 (in progress) = 4 plans, 10 tasks.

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

- **31-05 starting point (kettle-mapper enclosing-class-type-parameter refuse):** `Scala3TreePickler.defDef`
  calls `selfAwareConstructorLevelTypeParam(owner=null)`, so a method type-param bound referencing an
  enclosing class type-param (`fun <R : OUT> …` in `LensInjector<IN,OUT>`) throws
  `IllegalArgumentException: type-parameter reference 'IN'/'OUT' has no enclosing class to qualify it` at
  `Scala3TreePickler.typeRef` (now `:1053` post-31-04's own line-shifting edits), aborting the WHOLE jar
  (no per-unit try/catch in `DerivedJarAssembler.assembleFromModule`). PROJECT.md's 2026-09-09 user
  decision: `refuse` this shape in `kettle-mapper` for v1.4 (3 documented skips:
  `LensExtractor`/`LensInjector`/`BiDiLens`), defer the real generics fix (threading `owner` into
  `defDef`) to v1.5. Confirmed THIS run (31-04) to still be the ONLY remaining blocker on the real
  http4k-core jar — a throwaway mapper-only probe (deleted, never committed) measured 0
  enclosing-class-type-parameter refusals today (the mapper does not yet refuse this shape at all) and
  confirmed `BodyMode` itself maps cleanly (0 mapperUnsupported entries) — see
  `evidence/31-04-http4k-post-nested-scala-3.8.4.txt`.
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
- The phase's `evidence/` `.txt` files embed volatile JUnit `@TempDir` paths; expect churn on reruns.
- `kettle-model` and `kettle-metadata-frontend`'s `tasks.test` blocks carry no `testLogging {
  exceptionFormat = FULL }` (only `kettle-testkit`'s does) — a failing test's console output there shows
  only the exception class + one in-test-file frame, never the deep root-cause frame. Verify against each
  module's real JUnit XML report (`build/test-results/test/*.xml`) instead of console grep when checking a
  specific stack frame in those two modules. Non-blocking; documented in `31-02-SUMMARY.md`.

## Session Continuity

Last session: 2026-09-10T00:55:00.000Z
Resume file: None
Stopped at: Completed 31-04-PLAN.md — nested sealed-child object route (31-NESTED-OBJECT-VERDICT.md +
  kettle-model + kettle-mapper + kettle-tasty-emitter). DataObjectFixtureTest's nested-sealed method
  GREEN at rung 3 ("mem|str"); Http4kConsumerProofTest still RED but confirmed exclusively for the
  separate fun<R:OUT> blocker (31-05's job) via a throwaway probe. Next: 31-05-PLAN.md (kettle-mapper
  enclosing-class-type-parameter refuse).
