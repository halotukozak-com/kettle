---
gsd_state_version: 1.0
milestone: v1.4
milestone_name: Engine Hardening
status: "Phase 32 (RequestBody Fidelity) IN PROGRESS — Wave-0 scaffolding complete (32-01 synthetic +
  32-02 real-library). 32-02 landed: `RequestBodyConsumerProofTest` (kettle-testkit/src/test, 6 @Test)
  drives the REAL unmodified okhttp-jvm:5.5.0 through the real DerivedJarAssembler, okhttpProbe reused
  verbatim, OkHttpConsumerProofTest.kt + build.gradle.kts byte-unchanged, zero src/main anywhere. Method 3
  (BYTEARRAY-02, SC4 ByteArray half) RED for exactly `Cannot resolve reference to type kotlin.type.ByteArray`
  (x5, clean, incl. non-byte[] overloads = real-dotc overload-group poisoning) — turns GREEN with 32-03.
  Method 1 RE-MEASURES the real jar surface with ASM: 15 create overloads / 7 taking byte[] BOTH MATCH
  research; create$default bridges 7 not 6 (research prose miss); the 6-method abstract/concrete/final
  table an EXACT match; zero properties. Method 4 = measured refinement (bare RequestBody type ref
  resolves). FINDING (routed v1.5, NOT fixed, NOT a sixth gap): the ABSTRACT-02 *real-okhttp* subclass
  proof is pre-empted by a pre-existing okhttp3.MediaType APPLIEDtpt/162 crash (same A1 family as
  Handshake/Wildcard, new emission site) — methods 5 & 6 re-cast as pinned-blocker records (GREEN);
  ABSTRACT-02 carried in v1.4 by method 1's ASM measurement + the synthetic RequestBodyFixtureTest (32-01).
  Task 2 captured the pre-fix engine baseline (7 modules, default leg, exit 0, 177 cls / 1338 tests /
  0 fail — identical to Phase 31) for 32-05's golden-byte diff, and MEASURED the dependency-scoped gate
  split (BOTH LEGS: tasty-emitter/compiler-plugin/testkit; DEFAULT ONLY: model/mapper/metadata-frontend/
  consumer/consumer-support) for 32-06. Commits 557db7f, f1d8a57. No gsd-tools state mutation; all
  bookkeeping hand-edited; no requirement ticked. Next: 32-03 (BYTEARRAY fix — PRIMITIVE_ARRAY_ELEMENTS
  table in Scala3TypeMapping.toScala3)."
stopped_at: "Completed 32-02-PLAN.md — Phase 32 Wave-0 real-library half. RequestBodyConsumerProofTest
  (6 @Test) vs real unmodified okhttp-jvm:5.5.0: exit 1, method 3 RED (BYTEARRAY-02, `kotlin.type.ByteArray`
  x5, clean); methods 1/2/4/5/6 GREEN. Method 1 re-measured the real surface with ASM (15/7 MATCH research,
  create$default 7 not 6, the 6-method abstractness table EXACT MATCH, zero properties). Method 4 measured
  refinement. Methods 5/6 pin a PRE-EXISTING okhttp3.MediaType APPLIEDtpt/162 blocker (A1 family, routed
  v1.5, NOT fixed by 32-04) — the ABSTRACT-02 real-okhttp subclass proof is carried instead by 32-01's
  synthetic fixture + method 1's ASM flags. okhttpProbe reused verbatim (build.gradle.kts byte-unchanged);
  OkHttpConsumerProofTest.kt byte-unchanged; zero src/main. Task 2: pre-fix engine baseline (177 cls /
  1338 tests / 0 fail, default leg, exit 0) for 32-05; dependency-scoped gate split MEASURED for 32-06.
  Commits 557db7f (test + evidence), f1d8a57 (baseline + gate-scope). No gsd-tools state mutation; all
  bookkeeping hand-edited; no requirement ticked. Next: 32-03 (BYTEARRAY fix).
  // PRIOR: Completed 32-01-PLAN.md — Phase 32 Wave-0 synthetic scaffolding. New plain-kotlinc
  requestBodyFixture source set (package kettle.requestbody: ByteBody 3-overload create cluster, AllArrays
  8-primitive-array cluster, AbstractBody abstract/open/final/property cluster), build wiring in
  kettle-testkit/build.gradle.kts reusing okhttpProbe verbatim (count unchanged at 6), RequestBodyEvidence
  recorder, and RequestBodyFixtureTest (6 @Test methods). Test lands RED as designed: methods 2/3/4 fail
  with `Cannot resolve reference to type kotlin.type.IntArray` / `Required: kotlin.ByteArray` (BYTEARRAY-01,
  fixed by 32-03); method 5 fails with dotc listing all 6 concrete members (contentLengthLike, isDuplexLike,
  isOneShotLike, sha256Like, tag, derivedLabel) as unimplemented (ABSTRACT-01, fixed by 32-04); methods 1+6
  (anti-vacuity guards) GREEN. Derivation does NOT throw; skipped non-empty (10 kettle/requestbody entries).
  Zero src/main changes anywhere; kettle-metadata-frontend untouched; NO requirement ticked (BYTEARRAY-01/02
  + ABSTRACT-01/02 stay unchecked until 32-06). No gsd-tools state-mutating subcommand invoked; ROADMAP.md
  and STATE.md hand-edited. Commits: 50356ac (Task 1 fixture + wiring), 6b5230e (Task 2 evidence recorder),
  5c54f87 (Task 3 RequestBodyFixtureTest + RED evidence). Next: Phase 32 plan 02 (RequestBodyConsumerProofTest,
  real okhttp-jvm half)."
last_updated: "2026-09-10T05:45:00.000Z"
last_activity: "2026-09-10 — executed 32-02-PLAN.md (Phase 32 Wave-0 real-library half, 2 tasks).
  Task 1: created kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyConsumerProofTest.kt
  (680 lines, 6 @Test each @Timeout 20m, record-before-assert, drives the REAL DerivedJarAssembler.assemble
  over the REAL unmodified okhttp-jvm:5.5.0 via okhttpProbe reused verbatim; never assertRoundTrips).
  Ran it: exit 1, 1 failure (method 3, the BYTEARRAY-02 Wave-0 RED — `Cannot resolve reference to type
  kotlin.type.ByteArray` x5, incl. the non-byte[] String/ByteString create overloads = real-dotc
  overload-group poisoning; turns GREEN with 32-03). Method 1 (ASM, real jar): 15 create overloads / 7
  taking byte[] BOTH MATCH 32-RESEARCH.md; create$default bridges MEASURED 7 (research prose said 6 — real
  jar wins); the 6-method abstract/concrete/final table an EXACT match to ABSTRACT-02's wording; zero
  properties. Method 2 (derivation health) GREEN — companion inside okhttp3/RequestBody.tasty, no separate
  $Companion.tasty. Method 4 GREEN (measured refinement: bare classOf[okhttp3.RequestBody] resolves +
  executes despite the broken create overloads — BYTEARRAY-01's poisoning is companion-reaching-path
  specific). Methods 5 & 6 GREEN as pinned-blocker records. FINDING (Rule 3, routed v1.5, NOT fixed): ANY
  Scala subclass of the real derived okhttp3.RequestBody fails to compile because completing its
  genuinely-abstract contentType(): MediaType reads okhttp3/MediaType.tasty, which hits the pre-existing
  APPLIEDtpt/162 (scala.MatchError: 162) A1-family crash — SAME family as Phase 30 Handshake / Phase 31
  Wildcard, a PREVIOUSLY-UNMEASURED emission site (okhttp3.MediaType). NOT a sixth v1.4 gap. The
  ABSTRACT-02 real-scalac-subclass proof is therefore carried by the synthetic RequestBodyFixtureTest
  (32-01); its javap-side by method 1's ASM measurement. Recorded evidence/32-02-okhttp-red-scala-3.8.4.txt
  (command+exit, six verdicts, resolved file list, re-measured surface table, derivation report, both
  root-caused signatures, the Handshake/MediaType/enclosing-bound PRESENT/ABSENT lines) + six per-method
  RequestBodyEvidence recordings. Task 2: ran the pre-fix engine baseline `:kettle-model:test ...
  :kettle-compiler-plugin:test --rerun-tasks` (default leg) — exit 0, BUILD SUCCESSFUL 18m 58s, 177
  classes / 1338 tests / 0 fail / 0 err / 0 skip (identical to Phase 31's figures, no src/main change
  yet); kettle-testkit deliberately excluded (32-01/02 made it intentionally RED). MEASURED the
  dependency-scoped gate split via raw grep -c scalaOracle: BOTH LEGS = kettle-tasty-emitter (7) /
  kettle-compiler-plugin (7) / kettle-testkit (7); DEFAULT LEG ONLY = kettle-model (0) / kettle-mapper (0)
  / kettle-metadata-frontend (0) / kettle-consumer (0 — corrects the rule text's parenthetical) /
  kettle-consumer-support (0). Confirms 32-VALIDATION.md's own flagged correction with raw proof;
  32-VALIDATION.md NOT edited (32-06's gate doc carries it). evidence/32-02-prefix-baseline.txt +
  evidence/32-02-gate-scope.txt. Zero src/main changes; no gsd-tools state mutation; ROADMAP.md + STATE.md
  hand-edited; no requirement ticked (BYTEARRAY/ABSTRACT stay unchecked until 32-06). Commits: 557db7f
  (test + roll-up + 6 per-method evidence), f1d8a57 (baseline + gate-scope). // PRIOR: executed 32-01-PLAN.md
  (Phase 32 Wave-0 synthetic scaffolding, 3 tasks).
  Task 1: created the requestBodyFixture plain-kotlinc source set (kettle/requestbody/ByteBody.kt,
  AllArrays.kt, AbstractBody.kt), wired it into kettle-testkit/build.gradle.kts (SourceSet + Jar +
  consumable elements + `requestBodyFixtureImplementation`(kotlin(\"stdlib\")) + inputs.files +
  two -D properties kettle.requestBodyFixture.jar / kettle.requestBodyEvidence.dir), okhttpProbe reused
  verbatim (grep -c unchanged at 6, captured before editing), no pre-existing entry edited/reordered;
  built the jar and recorded javap -p of all three classes to evidence/32-01-fixture-javap.txt (three
  create descriptors String/byte[]/int[]; all 8 primitive-array param types; abstract on
  contentTypeLike/writeToLike/getKindLike, concrete on contentLengthLike/isDuplexLike/isOneShotLike,
  final on sha256Like/getTag/getDerivedLabel). Task 2: RequestBodyEvidence.kt — structural twin of
  DataObjectEvidence, reads kettle.requestBodyEvidence.dir, bakes ScalaOracle.scalaVersion into the file
  name; CorruptEvidence/DataObjectEvidence byte-unchanged; :kettle-testkit:compileTestKotlin exits 0.
  Task 3: RequestBodyFixtureTest.kt (589 lines, 6 @Test methods each @Timeout 20m, record-before-assert,
  drives the REAL DerivedJarAssembler.assemble + ConsumerJarOracle.compileAgainst/run, never
  assertRoundTrips). Ran it: exit 1, exactly 4 failures (methods 2/3/4/5), methods 1+6 PASS — matches the
  plan's verification step 3. Recorded evidence/32-01-fixture-red-scala-3.8.4.txt (command+exit, six
  verdicts, full pre-fix derivation report incl. the exact 10-entry skipped list, both RED signatures, the
  full `needs to be abstract` block) plus six per-method RequestBodyEvidence recordings. Deviations: (1)
  method 5's Scala subclass overrides `kindLike` as `override val` not `override def` — the derived TASTY
  models the Kotlin property as a Scala val (Rule 1, the plan's snippet was `override def`); (2) method 4's
  dotc surface is a `Required: kotlin.ByteArray` type-mismatch not the `kotlin.type.<X>Array` MissingType
  wording (non-overloaded call resolves further) — same missing BUILTINS entry, recorded explicitly per the
  plan's own \"confirm, do not assume\" instruction, signature matcher broadened to accept both forms.
  Zero src/main changes; no gsd-tools state mutation; ROADMAP.md + STATE.md hand-edited. Commits: 50356ac,
  6b5230e, 5c54f87. // PRIOR (31-06): executed 31-06-PLAN.md (Phase 31's closing plan). Task 1: ran the full engine
  gate on both Scala matrix legs strictly sequentially (3.8.4 then 3.3.8, --rerun-tasks forcing genuine
  fresh execution) — both exit 0, 216 classes / 1529 tests / 0 failures each (3.3.8 carries 3 pre-existing
  version-gated skips, unchanged from Phase 30's own baseline). All six Phase-31 test classes
  (DataObjectFixtureTest, Http4kConsumerProofTest, DataObjectRequireTest, MetadataDataObjectExtractionTest,
  NestedObjectSealedChildTest, EnclosingClassTypeParamBoundRefusalTest) pass on both legs.
  DerivedTastyLoadSweep resolved the same dotc TastyPrinter.main static-forwarder entry point on both legs;
  whole-jar http4k-core sweep 207 entries / 0 failures on both legs. Ran the Gradle-transform regression
  subset (30-04's identical 10-class list, spike.* excluded) — 10 classes / 30 tests / 0 failures. Derived
  the frozen-boundary anchor from git log (b1f9245, parent of Phase 31's first commit): five delivery-layer
  modules + kettle-metadata-frontend byte-unchanged; exactly kettle-model/kettle-mapper/kettle-tasty-emitter
  changed (7 real content files, named). Task 2: wrote 31-GATE-EVIDENCE.md — three `## Verdict: PASS`
  sections quoting ROADMAP's SC wording verbatim and real evidence (hi from BareSingleton; dot|line(3) and
  mem|str; memory|stream plus the 207/0-failure whole-jar sweep), a correction sub-section for SC3's own
  GzipCompressionMode$Memory error, a bounded-skip-set sub-section, the both-legs gate table, the frozen-
  boundary section, three Deviations (the emitter unfreeze cited against 31-CONTEXT.md's own conditional
  clause + 31-NESTED-OBJECT-VERDICT.md's measurement; the 3-code-change vs 1-line-guard scope correction;
  the spike.* exclusion), and a Routed-forward section naming both v1.5 findings plus the case-object
  fidelity deferral. Task 3: hand-edited REQUIREMENTS.md (DATAOBJ-01/02 ticked, DATAOBJ-02's wording
  corrected in place, Traceability rows Pending->Validated, Coverage 4/13), ROADMAP.md (Phase 31 [x] with
  completion date, 31-06-PLAN.md line [x] with real outcome, Progress row 6/6 Complete, execution-order
  line updated), and STATE.md (this file) — all hand-edited, re-read to confirm YAML frontmatter parses; no
  `gsd-tools` state-mutating subcommand invoked anywhere. Commits: c9d96ed (Task 1 evidence), 9099486
  (Task 2 gate document), plus this closing docs commit (Task 3)."
progress:
  total_phases: 6
  completed_phases: 2
  total_plans: 10
  completed_plans: 10
  percent: 33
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

Phase: 31 (Data Object Derivation) — COMPLETE, 6/6 plans.
Next: Phase 32 (RequestBody Fidelity — ByteArray Overloads & Abstract/Concrete Flags) —
  BYTEARRAY-01/02, ABSTRACT-01/02.
Status: Phase 30 (Corrupted Classfile) closed 2026-09-09 via 30-04. Phase 31 (Data Object Derivation)
  closed 2026-09-09 via 31-06. Full engine gate green on BOTH Scala matrix legs, run strictly sequentially:
  3.8.4 — 216 classes / 1529 tests / 0 failures; 3.3.8 — same + 3 pre-existing version-gated skips
  (`ExtensionAmbiguityAcceptanceTest`, unrelated to Phase 31). All six Phase-31 test classes
  (`DataObjectFixtureTest`, `Http4kConsumerProofTest`, `DataObjectRequireTest`,
  `MetadataDataObjectExtractionTest`, `NestedObjectSealedChildTest`,
  `EnclosingClassTypeParamBoundRefusalTest`) pass on both legs. `DerivedTastyLoadSweep` resolved the SAME
  dotc reader entry point on both legs; whole-jar http4k-core sweep 207 entries / 0 failures on both legs.
  Gradle-transform regression subset (30-04's identical 10-class list, `spike.*` excluded): 10 classes / 30
  tests / 0 failures. Frozen boundary proven against git-log anchor `b1f9245` (parent of Phase 31's first
  commit): five delivery-layer modules + `kettle-metadata-frontend` byte-unchanged; exactly `kettle-model`
  (3 files), `kettle-mapper` (2 files), `kettle-tasty-emitter` (2 files) changed across the WHOLE phase
  (31-01 through 31-06), enumerated by name in `31-GATE-EVIDENCE.md`. `31-GATE-EVIDENCE.md` backs all three
  ROADMAP Phase 31 success criteria with a `## Verdict: PASS` section each, quoting real committed evidence
  verbatim: SC1 (`"hi from BareSingleton"`), SC2 (top-level-sibling `"dot|line(3)"` + class-body-nested
  `"mem|str"`, http4k's own real `BodyMode` shape), SC3 (`"memory|stream"` + the 207/0-failure whole-jar
  sweep). SC3's own `GzipCompressionMode$Memory` factual error is corrected (`javap`-measured — it is NOT a
  `data object`; the real nested `data object`s are `BodyMode.Memory`/`.Stream`, `ParamMeta.FileParam`,
  `ServerConfig.StopMode.Immediate`, plus the bare top-level `routing.Wildcard`). The `kettle-tasty-emitter`
  unfreeze is surfaced as an authorization-cited Deviation (31-CONTEXT.md's own conditional clause, measured
  true by `31-NESTED-OBJECT-VERDICT.md`). Two findings routed forward to v1.5 by name: the
  `fun <R:EnclosingClassTypeParam>` generics bug (with its known Phase-34 Lens-API downstream cost) and the
  `Wildcard` applied-type PARENT-position `APPLIEDtpt`/162 finding (already folded into the shared v1.5
  triage documents by the orchestrator, commit `4beb131`) — plus the `case object`/`Mirror.Singleton`
  fidelity deferral with its full measured spec on record. **DATAOBJ-01 and DATAOBJ-02 are ticked Validated
  in REQUIREMENTS.md** (Coverage now `Validated: 4/13`) — the ONLY requirement IDs this phase ticked. No
  `gsd-tools` state-mutating subcommand was invoked; REQUIREMENTS.md/ROADMAP.md/STATE.md were all
  hand-edited.
Last activity: 2026-09-10 — executed 32-02-PLAN.md (Wave-0 real-library half: RequestBodyConsumerProofTest
  against real okhttp-jvm:5.5.0 — BYTEARRAY-02 half of SC4 lands RED for `kotlin.type.ByteArray`; ABSTRACT-02
  real-okhttp subclass proof found blocked by a pre-existing okhttp3.MediaType APPLIEDtpt/162, routed to
  v1.5, carried instead by 32-01's synthetic fixture + ASM flag measurement; pre-fix engine baseline +
  MEASURED dependency-scoped gate split captured for 32-05/32-06).

Progress: [███░░░░░░░] 33% (2/6 phases complete; Phase 30 done, 4 plans; Phase 31 done, 6 plans; Phase 32
  in progress — Wave-0 scaffolding done, 32-01 + 32-02; 12 plans total across v1.4 so far). Phase count
  5 → 6: Phase 35 (Scala 3.9 LTS matrix bump, SCALA39-01/02) added
  2026-09-09 by user decision — a dedicated closing infra phase after the five engine fixes, not folded into
  any of them. See ROADMAP.md § Phase 35.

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
| 31    | 31-06 | ~2.5h    | 3     | 4     | Closing: both-legs engine gate green (3.8.4 + 3.3.8, 1529 tests / 0 fail each, 3 pre-existing skips on 3.3.8), Gradle-plugin regression subset (10/30/0), 31-GATE-EVIDENCE.md (3 SC verdicts), frozen-boundary proof (only kettle-model/kettle-mapper/kettle-tasty-emitter, 7 files), DATAOBJ-01/02 ticked |
| 32    | 32-01 | ~45 min  | 3     | 8     | Wave-0 synthetic half: requestBodyFixture source set (javap-measured), RequestBodyEvidence, RequestBodyFixtureTest (6 @Test, 4 RED for the two root causes, 2 anti-vacuity guards GREEN); okhttpProbe count unchanged at 6; zero src/main |
| 32    | 32-02 | ~3h      | 2     | 10    | Wave-0 real-library half: RequestBodyConsumerProofTest (6 @Test, real unmodified okhttp-jvm:5.5.0) — m3 RED for BYTEARRAY-02 (`kotlin.type.ByteArray` x5, clean); m1 re-measures the real surface with ASM (15/7 MATCH research, create$default 7 not 6, the 6-method table EXACT MATCH); m4 measured refinement; m5/m6 pin a pre-existing okhttp3.MediaType APPLIEDtpt/162 blocker (v1.5). Pre-fix engine baseline (177 cls/1338 tests/0 fail, default leg) + MEASURED dependency-scoped gate split. Zero src/main; no requirement ticked |

**v1.4 cumulative:** Phase 30 = 4 plans, 10 tasks; Phase 31 = 6 plans, 15 tasks; Phase 32 = 2 plans (of 6), 5 tasks.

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

v1.4 decisions made during Phase 32 execution:

- **The ABSTRACT-02 real-library subclass proof is carried by the SYNTHETIC fixture, not real okhttp**
  (32-02). MEASURED: ANY Scala subclass of the real derived `okhttp3.RequestBody` — even a bare
  `class X extends okhttp3.RequestBody` — fails to compile because completing its genuinely-abstract
  `contentType(): MediaType` reads `okhttp3/MediaType.tasty`, which hits the pre-existing `APPLIEDtpt`/162
  (`scala.MatchError: 162`) A1-family crash. `RequestBodyConsumerProofTest` methods 5 & 6 are therefore
  re-cast from "RED-then-GREEN abstract-subclass probe" to **pinned-blocker records** (assert the failure
  is exactly the characterised MediaType/162, no `kotlin.type.*` conflation, GREEN). ABSTRACT-02's
  javap-side is carried by method 1's ASM measurement of the real jar; its real-scalac-subclass side by
  `RequestBodyFixtureTest` (32-01, synthetic `AbstractBody`). 32-04 must NOT try to fix MediaType/162;
  32-06 must NOT block close on methods 5/6. (`32-02-SUMMARY.md` § Deviations → Finding.)
- **Dependency-scoped gate split MEASURED** (32-02, raw `grep -c scalaOracle`): BOTH LEGS =
  `kettle-tasty-emitter` (7 refs) / `kettle-compiler-plugin` (7) / `kettle-testkit` (7); DEFAULT LEG ONLY =
  `kettle-model` / `kettle-mapper` / `kettle-metadata-frontend` / `kettle-consumer` (0 — corrects the rule
  text's parenthetical) / `kettle-consumer-support`. Confirms 32-VALIDATION.md's own flagged correction
  (`kettle-tasty-emitter` is NOT scalac-free). 32-VALIDATION.md NOT edited; 32-06's gate doc carries it.
  (`evidence/32-02-gate-scope.txt`.)

v1.4 decisions made during Phase 31 execution:

- A Kotlin `data object` (top-level OR nested-sealed-child) is emitted as a PLAIN Scala 3 `object`, never a
  `case object` — measured against real native dotc TASTY for both variants (`31-NESTED-OBJECT-VERDICT.md`):
  the `@Child` TERM-argument shape that gives exhaustiveness is byte-identical between the two, so
  case-ness buys nothing any Phase 31 success criterion requires; `case object` fidelity (`Product`/
  `Serializable`/`Singleton` parents + 6 synthesized methods) is deferred to v1.5 with its full measured
  spec on record. (`31-NESTED-OBJECT-VERDICT.md` § "Verdict: emitted shape"; `31-GATE-EVIDENCE.md` §
  "Routed forward" item 3.)
- A nested sealed-child `object`/`data object` (http4k's real `BodyMode.Memory`/`.Stream` shape) is routed
  through the parent's companion via the SAME machinery `kettle-mapper` already uses for nested `data class`
  children, discriminated from an orphaned case-class companion by `Scala3DefDef.operatorAlias == null` on
  any `"apply"`-named method (not method name alone) — a real false positive was found and fixed mid-31-04
  (http4k's own `BodyMode.Memory.invoke` operator-alias forwarder). (`31-04-SUMMARY.md`.)
- A method/constructor type parameter bounded by its ENCLOSING CLASS's own type parameter
  (`fun <R : OUT>` in `LensInjector<IN,OUT>`) is REFUSED per-member (new
  `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND`), not fixed at the generics level — the real fix
  (thread `owner` into `defDef`'s type-param-bound pickling) is a v1.5 candidate, per the 2026-09-09 user
  decision. (`31-05-SUMMARY.md`; `.planning/research/post-v1.4-candidates.md` § "Thread 2".)

### Pending Todos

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
- **KNOWN, ROUTED FORWARD, NOT FIXED (31-05, closed out by 31-06)** — the `fun <R : ClassTypeParam>`
  generics bug itself (`Scala3TreePickler.defDef` calling `selfAwareConstructorLevelTypeParam(owner=null)`)
  is refused (not fixed) per the 2026-09-09 user decision — the real fix (thread `owner` into `defDef`'s
  type-param-bound pickling, plus a per-unit `try/catch` in `DerivedJarAssembler`'s emit loop) stays a
  **v1.5 candidate**. Known downstream cost: Phase 34's showcase gets no typed http4k `Lens` API
  (`LensExtractor`/`LensInjector`/`BiDiLens` each lose their generic accessor methods). See
  `.planning/research/post-v1.4-candidates.md` § "Thread 2", `31-05-SUMMARY.md`, and
  `31-GATE-EVIDENCE.md` § "Routed forward" item 1 (the phase's final citation of this finding).
- **KNOWN, ROUTED FORWARD, NOT FIXED (31-05, closed out by 31-06)** — a SECOND, independent,
  previously-unmeasured `kettle-tasty-emitter` defect: `org.http4k.core.Wildcard`'s own `implements
  SimpleRange<Object>` (an applied interface in the class's PARENT position) hits the SAME
  `APPLIEDtpt`(162)/`APPLIEDtype`(161) tag-confusion family the already-documented
  `UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND` names for a type-parameter's own bound — a
  previously-unmeasured emission site (a class's PARENT-type reference). Two measured symptoms of the
  identical crash: a plain `Wildcard.toString` reference degrades to dotc's implicit-extension-method
  fallback ("Required: ?{ toString: ? }"); an explicit upcast (`Wildcard: AnyRef`) instead throws the
  literal `scala.MatchError: 162`. Fixing the pickler's tag-selection logic is `kettle-tasty-emitter/src/main`
  work, outside 31-05's `kettle-mapper`-only scope — routed to **v1.5** by explicit coordinator decision,
  already folded into `.planning/research/post-v1.4-candidates.md` § "Thread 1" sibling finding /
  `unsupported-construct-triage.md` § A1 by the orchestrator (commit `4beb131`).
  `Http4kConsumerProofTest`'s Wildcard sub-probe does not assert `wildcardResult.success` (mirrors the
  `Handshake` precedent immediately above); `BodyMode.Memory`/`.Stream` — ROADMAP SC3's own literal example
  — remain a required, hard-asserted pass. See `31-05-SUMMARY.md`,
  `evidence/31-05-http4k-green-scala-3.8.4.txt`, and `31-GATE-EVIDENCE.md` § "Routed forward" item 2.
- **KNOWN, ROUTED FORWARD, NOT FIXED (32-02)** — `okhttp3.MediaType`'s derived `.tasty` hits the
  pre-existing `APPLIEDtpt`/162 (`scala.MatchError: 162`) A1-family crash — the SAME family as Phase 30's
  `Handshake` and Phase 31's `Wildcard`, a PREVIOUSLY-UNMEASURED emission site. The engine is byte-identical
  to what Phases 30/31 shipped, so this is unambiguously pre-existing; it was never probed before because
  nothing subclassed a `RequestBody`-like abstract class whose abstract method returns a 162-triggering
  type. **NOT a sixth v1.4 gap** — routed to v1.5 (Wildcard precedent). Blocks the ABSTRACT-02
  *real-okhttp* subclass proof only; ABSTRACT-02 is still fully covered in v1.4 by (a) method 1's ASM
  measurement of the real jar's flags + (b) the synthetic `RequestBodyFixtureTest` (32-01). `Handshake`
  itself stayed ABSENT from every `RequestBodyConsumerProofTest` method (RequestBody's reachable closure
  genuinely differs from `OkHttpClient.Builder`'s, as 32-CONTEXT.md predicted). **Coordinator/closing
  action:** add `okhttp3.MediaType` to the A1/APPLIEDtpt-162 manifestation list in
  `.planning/research/post-v1.4-candidates.md` / `unsupported-construct-triage.md`. See `32-02-SUMMARY.md`
  § Deviations → Finding and `evidence/32-02-okhttp-red-scala-3.8.4.txt`.
- The phase's `evidence/` `.txt` files embed volatile JUnit `@TempDir` paths; expect churn on reruns.
- `kettle-model` and `kettle-metadata-frontend`'s `tasks.test` blocks carry no `testLogging {
  exceptionFormat = FULL }` (only `kettle-testkit`'s does) — a failing test's console output there shows
  only the exception class + one in-test-file frame, never the deep root-cause frame. Verify against each
  module's real JUnit XML report (`build/test-results/test/*.xml`) instead of console grep when checking a
  specific stack frame in those two modules. Non-blocking; documented in `31-02-SUMMARY.md`.

## Session Continuity

Last session: 2026-09-10T03:30:00.000Z
Resume file: None
Stopped at: Completed 32-02-PLAN.md — Phase 32's Wave-0 real-library half. `RequestBodyConsumerProofTest`
  (kettle-testkit/src/test, 6 @Test) drives the REAL unmodified `com.squareup.okhttp3:okhttp-jvm:5.5.0`
  through the real `DerivedJarAssembler`, reusing `okhttpProbe` verbatim (build.gradle.kts byte-unchanged),
  Phase 30's `OkHttpConsumerProofTest.kt` byte-unchanged, zero src/main anywhere. Commits 557db7f (test +
  roll-up + 6 per-method evidence), f1d8a57 (baseline + gate-scope).
  RESULT: exit 1, 1 RED (method 3, BYTEARRAY-02 — `Cannot resolve reference to type kotlin.type.ByteArray`
  x5, clean, incl. the non-byte[] String/ByteString create overloads = real-dotc overload-group poisoning;
  turns GREEN with 32-03). RE-MEASURED real RequestBody surface with ASM: 15 create overloads / 7 taking
  byte[] BOTH MATCH 32-RESEARCH.md; create$default bridges 7 not 6 (research prose miss, real jar wins);
  the 6-method abstract/concrete/final table an EXACT match; zero properties.
  FINDING (routed v1.5, NOT fixed): the ABSTRACT-02 *real-okhttp* subclass proof is pre-empted by a
  pre-existing `okhttp3.MediaType` `APPLIEDtpt`/162 crash (same A1 family as Handshake/Wildcard, new
  emission site). Methods 5 & 6 re-cast as pinned-blocker records (GREEN). ABSTRACT-02 carried in v1.4 by
  method 1's ASM measurement + the synthetic `RequestBodyFixtureTest` (32-01). See STATE Blockers +
  `32-02-SUMMARY.md`.
  Task 2: pre-fix engine baseline captured (7 modules, default leg, exit 0, 177 cls / 1338 tests / 0 fail /
  0 err / 0 skip — identical to Phase 31) for 32-05's golden-byte diff; dependency-scoped gate split
  MEASURED (BOTH LEGS: tasty-emitter/compiler-plugin/testkit; DEFAULT ONLY: model/mapper/metadata-frontend/
  consumer/consumer-support) for 32-06. No gsd-tools state-mutating subcommand invoked; all bookkeeping
  hand-edited. No requirement ticked. Next: 32-03 (BYTEARRAY fix — PRIMITIVE_ARRAY_ELEMENTS table).
