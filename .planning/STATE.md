---
gsd_state_version: 1.0
milestone: v1.1
milestone_name: Inline Classes
status: unknown
stopped_at: Completed 05-02-PLAN.md
last_updated: "2026-04-10T18:51:19.612Z"
progress:
  total_phases: 4
  completed_phases: 2
  total_plans: 4
  completed_plans: 4
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-10)

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** Phase 05 — wrapper-generation

## Current Position

Phase: 05 (wrapper-generation) — COMPLETE
Plan: 2 of 2

## Performance Metrics

**Velocity:**

- Total plans completed: 1 (v1.1)
- Average duration: — (v1.0 baseline: ~20 min/plan)
- Total execution time: —

**By Phase:**

| Phase | Plans | Total | Avg/Plan |
|-------|-------|-------|----------|
| - | - | - | - |

*Updated after each plan completion*
| Phase 04-detection-registry P01 | 4 | 2 tasks | 5 files |
| Phase 04-detection-registry P02 | 3 | 2 tasks | 5 files |
| Phase 05 P01 | 116 | 1 tasks | 3 files |
| Phase 05 P02 | 218 | 2 tasks | 3 files |

## Accumulated Context

### Decisions

Full decision log in PROJECT.md Key Decisions table.
Key decisions for v1.1:

- Opaque types over AnyVal: `opaque type Duration = Long` — AnyVal causes JVM class identity conflict with Kotlin's boxed wrapper. Irreversible API decision.
- Start with Duration, defer Result: `kotlin.Result<T>` has generic inline class behavior requiring special handling; tackle after Duration infrastructure is proven.
- Read mangled names from JvmExtensionsKt.getSignature: Never reconstruct hash — algorithm changed in Kotlin 1.4.30 and is not public API.
- Runtime tests mandatory: CompileTestHarness cannot catch wrong dispatch names; runtime integration test required for each inline class.
- [Phase 04-detection-registry]: InlineClassInfo model uses KmClass.getInlineClassUnderlyingType/PropertyName API; toKotlinType reused from MetadataCollector without duplication; ScanResult.inlineClasses = Nil default preserves all existing call sites
- [Phase 04-detection-registry]: Mutable overlay map checked first in TypeMapper and BytecodeVerifier type resolution — inline class registrations win over static map, enabling Phase 5 to change mapped names without touching static map
- [Phase 04-detection-registry]: Duration Scala name stays kotlin.time.Duration in Phase 4 (same as replace('/','.')); registry critical in Phase 5 when switching to opaque wrapper type
- [Phase 04-detection-registry]: GeneratorMain Step 1.5 registration gated on inlineClasses.nonEmpty to avoid overhead when no inline classes detected
- [Phase 05]: WrapperGenerator uses string interpolation (not scalameta AST) for opaque type content, matching SealedClassGenerator pattern; renderTypeAliasFallback comment avoids the word 'opaque' to allow test-assertion-based fallback detection
- [Phase 05]: validateWithWrappers short-circuits to single-pass validate when either input map is empty — zero overhead when no inline classes
- [Phase 05]: Two-pass classpath extension: compile wrappers to tmpWrappersOut, then pass effectiveCp+pathSeparator+tmpWrappersOut to extension compiler args

### Pending Todos

None.

### Roadmap Evolution

- Phase 05.1 inserted after Phase 5: Code Quality (Review Notes) (INSERTED)

### Blockers/Concerns

- Phase 6 (CodeGenerator): Scalameta backtick quoting for `Term.Name("method-impl")` containing a hyphen is unverified — needs spike during planning.

## Session Continuity

Last session: 2026-04-10T18:47:56.761Z
Stopped at: Completed 05-02-PLAN.md
Resume file: None
