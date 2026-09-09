---
gsd_state_version: 1.0
milestone: v1.4
milestone_name: Engine Hardening
status: "Phase 30 COMPLETE (4/4 plans) — Corrupted Classfile root-caused and fixed. CORRUPT-01 / CORRUPT-02
  ticked Validated in REQUIREMENTS.md (the only two requirement IDs this phase touches). Full engine gate
  green on BOTH Scala matrix legs (3.8.4 + 3.3.8), run strictly sequentially; frozen boundary held — only
  kettle-tasty-emitter/src/main changed (4 files). Next up is Phase 31 (Data Object Derivation)."
stopped_at: "Completed 30-04-PLAN.md — the phase closing plan. Wrote 30-GATE-EVIDENCE.md (4 SC verdicts
  PASS), ran the both-legs gate, proved the frozen boundary, ticked CORRUPT-01/02. Phase 30 done."
last_updated: "2026-09-09T23:55:00.000Z"
last_activity: "2026-09-09 — executed 30-04-PLAN.md (Phase 30 closing). Ran the full engine gate on both
  matrix legs strictly sequentially: 3.8.4 → BUILD SUCCESSFUL 9m48s, exit 0, 210 test classes / 1492 tests
  / 0 failures / 0 errors; 3.3.8 → BUILD SUCCESSFUL 11m23s, exit 0, 210 / 1492 / 0 / 0 / 3 skipped
  (pre-existing Scala-version-gated ExtensionAmbiguityAcceptanceTest). All :test tasks forced fresh via
  --rerun-tasks (a first --rerun attempt returned cached no-ops). CorruptedClassfileFixtureTest 4/4 and
  OkHttpConsumerProofTest 4/4 PASSED on both legs. Gradle-transform regression subset (10 real-GradleRunner
  classes, spike.* deliberately excluded — kettle-gradle-plugin/src/main is frozen): exit 0, 30/30.
  Frozen-boundary proof vs git-log-derived anchor 543e355 (parent of Phase 30's first commit): eight frozen
  src/main paths empty diff; kettle-tasty-emitter/src/main = exactly 4 files (NameTableWriter.kt,
  TastyFileWriter.kt, Scala3TastyEmitter.kt, TastyEmitter.kt). Wrote 30-GATE-EVIDENCE.md with 4 '## Verdict:
  PASS' sections (SC4 = SYSTEMIC/BOUNDED/ALL THREE FIXED, 3 of 144 derived .tasty). Ticked CORRUPT-01 /
  CORRUPT-02 Validated in REQUIREMENTS.md (unticked count 11 → 9). Routed forward: the separate pre-existing
  scala.MatchError: 162 (APPLIEDtpt) on okhttp3/Handshake → Phase 34 + v1.5 candidate; and
  Scala3TreePickler.defDef never writing ABSTRACT → Phase 32 (ABSTRACT-01) starting point."
progress:
  total_phases: 6
  completed_phases: 1
  total_plans: 4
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

Phase: 30 (Corrupted Classfile — Root-Cause & Fix) — COMPLETE, 4/4 plans.
Next: Phase 31 (Data Object Derivation) — DATAOBJ-01/02; `kettle-model/src/main` `KotlinDecls.kt:404`
  `require(!isData || primaryConstructorParams.isNotEmpty())` guard doesn't account for `KDeclKind.OBJECT`.
Status: Phase 30 closed via 30-04. THE FIX (30-03) landed in `kettle-tasty-emitter/src/main` (4 files:
  `NameTableWriter.kt`, `TastyFileWriter.kt`, `Scala3TastyEmitter.kt`, `TastyEmitter.kt`) — an
  unconditional zero-length `KettlePadding` TASTY section after `ASTs` on both generation paths, closing the
  physical-EOF hazard behind dotc `TreeUnpickler.readModifiers`'s unguarded `ABSTRACT`-case lookahead.
  30-04 ran the full engine gate on BOTH matrix legs strictly sequentially (3.8.4 + 3.3.8, exit 0, 1492
  tests / 0 failures each), the Gradle-transform regression subset (10 classes / 30 tests / 0 failures,
  `spike.*` excluded), and proved the frozen boundary against git-log anchor `543e355` (only
  `kettle-tasty-emitter/src/main`, 4 files). `30-GATE-EVIDENCE.md` records 4 `## Verdict: PASS` sections;
  SC4 = SYSTEMIC-but-BOUNDED (3 of 144 derived `.tasty`, all fixed). CORRUPT-01 / CORRUPT-02 ticked
  Validated in REQUIREMENTS.md (unticked 11 → 9). Out-of-scope: the separate pre-existing
  `scala.MatchError: 162` (`APPLIEDtpt`) on `okhttp3/Handshake` routed to Phase 34 / v1.5.
Last activity: 2026-09-09 — executed 30-04-PLAN.md (see `last_activity` in frontmatter for full detail).

Progress: [██░░░░░░░░] 17% (1/6 phases complete; Phase 30 done, 4 plans). Phase count 5 → 6: Phase 35
  (Scala 3.9 LTS matrix bump, SCALA39-01/02) added 2026-09-09 by user decision — a dedicated closing infra
  phase after the five engine fixes, not folded into any of them. See ROADMAP.md § Phase 35.

## Performance Metrics

**Velocity (v1.0-v1.3 cumulative):** 155 plans across 29 phases (v1.0: 68, v1.1: 29, v1.2: 36, v1.3: 22).

**v1.4:**

| Phase | Plan  | Duration | Tasks | Files | Notes |
|-------|-------|----------|-------|-------|-------|
| 30    | 30-01 | ~40 min  | 3     | 7     | Wave-0 scaffolding; CorruptedClassfileFixtureTest RED by design (AIOOBE 214/214) |
| 30    | 30-02 | ~25 min  | 2     | 5     | OkHttpConsumerProofTest (4 @Test); real okhttp-jvm SC4 sweep + probes RED by design |
| 30    | 30-03 | ~45 min  | 2     | 11    | THE FIX: unconditional trailing KettlePadding section; both Wave-0 suites GREEN (default leg) |
| 30    | 30-04 | ~55 min  | 3     | 8     | Closing: both-legs engine gate green (3.8.4 + 3.3.8, 1492 tests / 0 fail each), 30-GATE-EVIDENCE.md, frozen-boundary proof, CORRUPT-01/02 ticked |

**v1.4 cumulative:** Phase 30 = 4 plans, 10 tasks.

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

## Session Continuity

Last session: 2026-09-09T23:55:00.000Z
Resume file: None
Stopped at: Completed 30-04-PLAN.md — Phase 30 closed (both-legs gate green, 30-GATE-EVIDENCE.md,
  CORRUPT-01/02 ticked Validated). Next: Phase 31 (Data Object Derivation).
