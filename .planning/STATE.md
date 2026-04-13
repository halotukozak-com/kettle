---
gsd_state_version: 1.0
milestone: v1.0
milestone_name: milestone
status: completed
stopped_at: Phase 11 context gathered
last_updated: "2026-04-13T10:21:05.656Z"
last_activity: 2026-04-13 — Roadmap created
progress:
  total_phases: 5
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

Phase: 11 (Foundation) — not started
Plan: —
Status: Roadmap complete; awaiting first plan
Last activity: 2026-04-13 — Roadmap created

```
[Phase 11] [ ] [ ] [ ] [ ]
  11    12    13    14    15
0/5 phases complete
```

## Performance Metrics

| Metric | Baseline (v2.0) | v2.1 Target |
|--------|-----------------|-------------|
| Generated methods | ~1400 | ≥ 1850 |
| Avoidable skips | ~496 | 0 |
| Total tests | 658 | 658+ |
| Compilation errors | 0 | 0 |

## Accumulated Context

### Decisions

Full decision log in PROJECT.md Key Decisions table. Carrying forward all v2.0 decisions.

Key v2.1 scoping decisions (locked in questioning):

- Target categories: Hash-mangled operators (InlineClassMangledMethod), Compile failures (BoxingMismatch root causes), Facade gaps (MissingFacadeMethod, MissingFacadeClass), Overload conflicts (OverloadConflict, ComparatorParam, PrimitiveArrayAmbiguity)
- Convert to generated: DeprecatedOverload (with Scala @deprecated), NullableReceiver no-arg, OperatorName (Kotlin operators)
- Inherent (kept and documented): RawGeneric, NothingType, ObjectMethod (no rename), LambdaInnerClass, UnboundTypeParam, InternalOrUnsupported, CompileTestFailure
- New skip reason: ScalaBuiltinShadow for Int.toInt-style collisions — keyed on (receiverScalaType, methodName) pairs, not name alone
- Compile failures: do NOT retry with workarounds — accept genuine compile failures as inherent skips
- Success metric: zero AVOIDABLE skips. Every remaining skip falls into a small enumerated inherent-skip set
- Phase ordering is data-dependency constrained: ScalaBuiltinShadow must exist before NullableReceiver and InlineClassMangledMethod; boxing fixes before Facade audit; OverloadConflict wiring before InlineClassMangledMethod generation

### Phase Dependency Chain

11 (Foundation) → 12 (Boxing) → 13 (Facade + Wiring) → 14 (MangledProxy) → 15 (Gate)

### Pending Todos

None.

### Blockers/Concerns

- Hash-mangled operators (`plus-LRDsOJo`): Scala source can't directly reference these names; resolved via `getDeclaredMethods.find(_.getName == jvmName)` reflection pattern — copy `1 + fn.parameters.size` arity offset exactly from `renderConflictingWrapper`
- DeprecatedOverload: `JvmExtensionsKt.getAnnotations` does NOT exist on `KmFunction` — must use ASM `AnnotationVisitor.visit("message")` for function-level annotation reading
- Phase 4 planning prerequisite: enumerate all mangled operator suffixes per unsigned type classfile before WrapperGenerator extension is designed
- OverloadConflict / PrimitiveArrayAmbiguity actual scope unknown until wiring in Phase 13; cannot eliminate before wiring confirms non-zero counts

## Session Continuity

Last session: 2026-04-13T10:21:05.654Z
Stopped at: Phase 11 context gathered
Resume file: .planning/phases/11-foundation/11-CONTEXT.md
