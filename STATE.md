---
gsd_state_version: 1.0
milestone: v2.3
milestone_name: Success Gate
status: unknown
stopped_at: Completed 22-02-PLAN.md — Phase 22 KotlinScalaConversion migration complete (8 families, 932 tests)
last_updated: "2026-04-27T16:06:42.428Z"
progress:
  total_phases: 4
  completed_phases: 2
  total_plans: 3
  completed_plans: 3
---

# Project State

## Project Reference

See: .planning/PROJECT.md

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** Phase 22 — kotlinscalaconversion-typeclass

## Current Position

Phase: 22 (kotlinscalaconversion-typeclass) — EXECUTING
Plan: 2 of 2

## Performance Metrics

| Metric | v2.2 Baseline | v2.3 Target |
|--------|---------------|-------------|
| Plugin tests | 261 | ≥ 261 |
| Example tests | 578 | ≥ 578 |
| Total tests | 839 | ≥ 839 + new typeclass + ULR-RELAY |
| Generated methods | 1950+ | > 1950 (target +12 from ULR-RELAY) |
| Avoidable skips | 36 | ≤ 41 (threshold unchanged) |
| parallelExecution | true | true (must stay deterministic) |
| Phase 21-collection-givens-removal P01 | 319 | 4 tasks | 3 files |
| Phase 22-kotlinscalaconversion-typeclass P02 | 8 | 4 tasks | 2 files |

## Accumulated Context

### Decisions

Carrying forward all v2.0/v2.1/v2.2 decisions.

**Phase 22-01 decisions (KotlinScalaConversion typeclass):**

- `object conversions` exports `KotlinScalaConversion.{conversionToScala, conversionToKotlin}` so callers need only `import kotlin.interop.conversions.given` — backward compatible
- Generic type params in typeclass instances use Scala native types (Int, Boolean) not boxed (Integer, java.lang.Boolean); autoboxing is JVM-level
- No `@targetName` on typeclass instances — single given of KotlinScalaConversion type avoids JVM collision
- Migration template established: remove 2 given Conversion + 2 extension blocks, add 1 `given [X]Conversion: KotlinScalaConversion[S, K] with` — 22-02 reuses this for Function*/Sequence/Range
- kotlin.Unit and Map.Entry intentionally exempted from typeclass migration (singleton/asymmetric)

**v2.3 scope decisions (locked at roadmap):**

- Phase 21 removes ONLY the 6 Java↔Scala collection `given Conversion[...]` entries (lines 44-66) and 3 `.toScala` extensions (lines 130-136) from `conversions.scala`. All other givens (Pair, Triple, Function, Sequence, Range) are untouched until Phase 22.
- Phase 22 migrates the remaining conversions to `KotlinScalaConversion[S, K]` typeclass. `kotlin.Unit` decision is explicit: either migrate (typeclass shape allows it as a degenerate case) or document why standalone givens are clearer. Either outcome is acceptable — must be recorded in SUMMARY.
- Phase 23 MUST NOT touch `unsupportedReceiverTypes` in `CodeGenerator.scala`. Proven 194-test regression in v2.1. The relay emission path (Long/Int surrogate receiver + conversion at call site) is the architectural answer, following the precedent of the Phase 14 Duration relay (`kotlin_interop_duration_relay.scala`). The `problematicReceivers` Set may stay or shrink; document the choice.
- Phase 23 relay spike (ULR-RELAY-01) must produce `ULR-RELAY-DECISION.md` comparing relay shape options before any implementation begins.
- Phase 24 gate runs 3 consecutive `sbt test` invocations to confirm determinism is preserved across CONV/TYPECLASS/ULR-RELAY changes.

**Permanent hard constraints (from earlier milestones):**

- NEVER add `ULongProgression`/`UIntProgression`/`ULongRange`/`UIntRange` to `unsupportedReceiverTypes` — 194-test regression proven in v2.1 (ULR-02)
- `problematicReceivers` currently holds `{"kotlin/ranges/ULongProgression", "kotlin/ranges/UIntProgression"}` — relay path may remove them as part of Phase 23 implementation, but must not regress the 0-error compile
- `@volatile var` state eliminated in Phase 20 — no regression; all per-invocation state flows through `WrapperResult`/`GenerationResult`/`VerificationResult`
- [Phase 21-collection-givens-removal]: Map.Entry → Tuple2 extension kept (distinct semantics; not a stdlib duplicate; Phase 22 may revisit)
- [Phase 21-collection-givens-removal]: import scala.jdk.CollectionConverters.* retained in conversions.scala (still used by Sequence↔Iterator givens)
- [Phase 22-kotlinscalaconversion-typeclass]: kotlin.Unit kept as standalone givens (singleton degenerate case); Map.Entry kept as standalone given+extension (asymmetric — no Tuple2→Map.Entry direction)
- [Phase 22-kotlinscalaconversion-typeclass]: toScalaList preserved as asymmetric sibling of sequenceConversion; toKotlinRange legacy alias preserved for KotlinConversionsTest line 115 dependency

### Pending Todos

None.

### Blockers/Concerns

None at roadmap time. Phase 23 spike (ULR-RELAY-01) will surface the concrete relay shape decision before implementation.

## Session Continuity

Last session: 2026-04-27T16:06:42.425Z
Stopped at: Completed 22-02-PLAN.md — Phase 22 KotlinScalaConversion migration complete (8 families, 932 tests)
Resume file: None
