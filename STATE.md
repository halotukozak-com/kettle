---
gsd_state_version: 1.0
milestone: v2.1
milestone_name: Skip Reasons to Zero
status: defining_requirements
stopped_at: Milestone v2.1 started — defining requirements
last_updated: "2026-04-13T00:00:00.000Z"
progress:
  total_phases: 0
  completed_phases: 0
  total_plans: 0
  completed_plans: 0
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-13)

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** v2.1 — eliminate avoidable skip reasons, drive skip count toward zero

## Current Position

Phase: Not started (defining requirements)
Plan: —
Status: Defining requirements
Last activity: 2026-04-13 — Milestone v2.1 started

## Accumulated Context

### Decisions

Full decision log in PROJECT.md Key Decisions table. Carrying forward all v2.0 decisions.

Key v2.1 scoping decisions (locked in questioning):

- Target categories: Hash-mangled operators (InlineClassMangledMethod), Compile failures (BoxingMismatch root causes), Facade gaps (MissingFacadeMethod, MissingFacadeClass), Overload conflicts (OverloadConflict, ComparatorParam, PrimitiveArrayAmbiguity)
- Convert to generated: DeprecatedOverload (with Scala @deprecated), NullableReceiver no-arg, OperatorName (Kotlin operators)
- Inherent (kept and documented): RawGeneric, NothingType, ObjectMethod (no rename), LambdaInnerClass, UnboundTypeParam, InternalOrUnsupported, CompileTestFailure
- New skip reason: ScalaBuiltinShadow for Int.toInt-style collisions
- Compile failures: do NOT retry with workarounds — accept genuine compile failures as inherent skips
- Success metric: zero AVOIDABLE skips. Every remaining skip falls into a small enumerated inherent-skip set

### Pending Todos

None.

### Blockers/Concerns

- Hash-mangled operators (`plus-LRDsOJo`): Scala source can't directly reference these names. Strategies to investigate: runtime reflection (slow, Result-test pattern), `_root_` prefix dispatch, generated bridge proxies in wrapper file
- DeprecatedOverload generation: Scala 3 `@deprecated` annotation requires `since` and `message` fields; need source for these from Kotlin metadata
- Facade gap closure: requires understanding why facades are missing (separate compilation? Kotlin convention?)
- ObjectMethod kept inherent (user said no rename) — these stay skipped

## Session Continuity

Last session: 2026-04-13
Stopped at: Milestone v2.1 defining requirements
Resume file: None
