---
gsd_state_version: 1.0
milestone: v1.4
milestone_name: Engine Hardening
status: Phase 30 in progress — 30-01 + 30-02 (Wave-0 scaffolding) + 30-03 (THE FIX) complete. Trailing
  zero-length KettlePadding TASTY section now emitted unconditionally on both generation paths;
  CorruptedClassfileFixtureTest 4/4 and OkHttpConsumerProofTest 4/4 GREEN on the default leg (Scala 3.8.4).
  Next: 30-04-PLAN.md (closing — both-legs gate, 30-GATE-EVIDENCE.md, tick CORRUPT-01/02).
stopped_at: Completed 30-03-PLAN.md — TastyFileWriter/NameTableWriter fix (kettle-tasty-emitter/src/main
  only, 4 files); tests migrated to the NameTableWriter-taking assemble/uuidBytes overloads; both Wave-0
  regression suites GREEN. Commits 05b415c, 4fa83e0.
last_updated: "2026-09-09T22:30:00.000Z"
last_activity: "2026-09-09 — executed 30-03-PLAN.md (THE FIX): TastyFileWriter.assemble now unconditionally
  appends a well-formed, zero-length, non-dotc-standard KettlePadding TASTY section after ASTs, on both the
  TastyEmitter (compiler-plugin) and Scala3TastyEmitter (consumer) paths. Padding name interned at assemble
  time (last name-table index — no golden name-table shift); old assemble(nameTable, asts) overload deleted;
  TastySectionData gains a per-section nameRef; single-section require replaced by an ASTs-first guard.
  Measured: TastyHash.pjwHash64(ByteArray(0)) = 0L (uuid low half unchanged). Derived .tasty byte lengths
  grew ~17 bytes each (AbstractNoCompanion 214→232, WebSocketListener 499→516, Task 313→330, MemoryCache
  559→576); SC4 whole-jar sweep: all 144 derived okhttp .tasty now carry [ASTs, KettlePadding], none ends on
  0x09; three-class real-JVM probe executes to WebSocketListener|Task|MemoryCache. Every golden ASTs byte
  array unchanged. Only kettle-tasty-emitter/src/main changed. Pre-existing MatchError:162 on Handshake.tasty
  stays out of scope (Phase 34/v1.5). Commits 05b415c, 4fa83e0."
progress:
  total_phases: 5
  completed_phases: 0
  total_plans: 4
  completed_plans: 3
  percent: 0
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

Phase: 30 (Corrupted Classfile — Root-Cause & Fix) — in progress, 3/4 plans complete
Plan: 30-03 complete → next is 30-04-PLAN.md (closing: both-legs gate, 30-GATE-EVIDENCE.md, tick CORRUPT-01/02)
Status: 30-03 landed THE FIX in `kettle-tasty-emitter/src/main` (4 files:
  `NameTableWriter.kt`, `TastyFileWriter.kt`, `Scala3TastyEmitter.kt`, `TastyEmitter.kt`).
  `TastyFileWriter.assemble` now unconditionally emits a well-formed, zero-length, non-dotc-standard
  `KettlePadding` TASTY section after `ASTs` — on both generation paths — closing the physical-EOF hazard
  behind dotc `TreeUnpickler.readModifiers`'s unguarded `ABSTRACT`-case lookahead. The padding name is
  interned at assemble time (last name-table index) so no pre-existing name ref shifts; the old
  padding-less `assemble(nameTable, asts)` overload is deleted; every emission path (production +
  test-helper) routes through the `NameTableWriter`-taking overloads. `CorruptedClassfileFixtureTest` 4/4
  and `OkHttpConsumerProofTest` 4/4 GREEN on the default leg — SC4 sweep confirms all 144 derived okhttp
  `.tasty` carry `[ASTs, KettlePadding]` and none ends on `0x09`; the three-class real-JVM probe executes
  to `WebSocketListener|Task|MemoryCache`. Every golden ASTs byte array unchanged; only
  `kettle-tasty-emitter/src/main` changed among all `src/main` paths. The pre-existing
  `scala.MatchError: 162` (`APPLIEDtpt`) on `okhttp3/Handshake.tasty` remains out of scope (Phase 34/v1.5).
Last activity: 2026-09-09 — executed 30-03-PLAN.md (see `last_activity` in frontmatter for full detail).

Progress: [░░░░░░░░░░] 0% (0/5 phases complete; Phase 30 at 3/4 plans)

## Performance Metrics

**Velocity (v1.0-v1.3 cumulative):** 155 plans across 29 phases (v1.0: 68, v1.1: 29, v1.2: 36, v1.3: 22).

**v1.4:**

| Phase | Plan  | Duration | Tasks | Files | Notes |
|-------|-------|----------|-------|-------|-------|
| 30    | 30-01 | ~40 min  | 3     | 7     | Wave-0 scaffolding; CorruptedClassfileFixtureTest RED by design (AIOOBE 214/214) |
| 30    | 30-02 | ~25 min  | 2     | 5     | OkHttpConsumerProofTest (4 @Test); real okhttp-jvm SC4 sweep + probes RED by design |
| 30    | 30-03 | ~45 min  | 2     | 11    | THE FIX: unconditional trailing KettlePadding section; both Wave-0 suites GREEN (default leg) |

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
- EXAMPLE-01 is the milestone's sole closing phase (34), depending on all four fix phases — cannot run
  standalone or early.

### Pending Todos

None yet.

### Blockers/Concerns

- 30-01 deviation (Rule 3): `ConcreteImpl` needed one constructor `val` so the corruptFixture jar emits a
  `*.kettle-backing` sidecar (`DerivedJarAssembler` step 5 hard-checks this). `AbstractNoCompanion.kt` — the
  actual reproduction — is byte-for-byte untouched. Non-blocking; documented in `30-01-SUMMARY.md`.
- 30-03 deviations (both Rule 1, test-only): `TastyEmitterTest`'s section-list assertion updated to
  `[ASTs, KettlePadding]`; `OkHttpConsumerProofTest`'s three-class probe `classOf` now uses
  `MemoryCache[?, ?]` (generic class — latent probe bug unmasked once the AIOOBE crash was fixed). No
  `src/main` scope creep; documented in `30-03-SUMMARY.md`.
- Pre-existing `scala.MatchError: 162` (`APPLIEDtpt`) on `okhttp3/Handshake.tasty` — surfaces on the full
  `OkHttpClient.Builder().build()` closure, unrelated to CORRUPT-01/02, routed to Phase 34 / v1.5. The
  `OkHttpConsumerProofTest` Builder probe does not assert `result.success`; its 3 unconditional
  `assertFalse`s (no AIOOBE / no `WebSocketListener` diagnostic / no `is broken`) all pass.
- The phase's `evidence/` `.txt` files embed volatile JUnit `@TempDir` paths; expect churn on reruns.

## Session Continuity

Last session: 2026-09-09T22:30:00.000Z
Resume file: None
Stopped at: Completed 30-03-PLAN.md (commits 05b415c, 4fa83e0). Next: execute 30-04-PLAN.md (closing).
