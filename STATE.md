---
gsd_state_version: 1.0
milestone: v1.0
milestone_name: milestone
status: unknown
stopped_at: Completed 13-02-PLAN.md (detection wiring complete — DET-01, DET-02, DET-03)
last_updated: "2026-04-15T10:00:23.501Z"
progress:
  total_phases: 5
  completed_phases: 3
  total_plans: 7
  completed_plans: 7
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-13)

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** Phase 13 — facade-closure-detection-wiring

## Current Position

Phase: 13 (facade-closure-detection-wiring) — EXECUTING
Plan: 2 of 2

## Performance Metrics

| Metric | Baseline (v2.0) | v2.1 Target |
|--------|-----------------|-------------|
| Generated methods | ~1400 | ≥ 1850 |
| Avoidable skips | ~496 | 0 |
| Total tests | 658 | 658+ |
| Compilation errors | 0 | 0 |
| Phase 11 P02 | 7min | 2 tasks | 5 files |
| Phase 11 P04 | 7min | 1 tasks | 2 files |
| Phase 11 P03 | 4min | 1 tasks | 4 files |
| Phase 12-type-system-boxing P01 | 3 | 2 tasks | 2 files |
| Phase 13-facade-closure P01 | 10 min | 2 tasks | 5 files | 17 new tests |
| Phase 13-facade-closure-detection-wiring P02 | 8 minutes | 2 tasks | 8 files |

## Accumulated Context

### Decisions

Full decision log in PROJECT.md Key Decisions table. Carrying forward all v2.0 decisions.

v2.1 Plan 11-01 decisions (2026-04-13):

- ScalaBuiltinShadow is inherent (not avoidable): fundamental Kotlin-Scala name collision
- Shadow set conservative start: AnyVal numeric conversions only (49 pairs); expand when CompileTestFailure surfaces new collisions
- V2_0_BASELINE = 496 hardcoded in GeneratorMain; tracks avoidable skip reduction through Phase 15
- isAvoidable + exampleName placed on SkipReason enum for cohesion; all future cases must implement both

Key v2.1 scoping decisions (locked in questioning):

- Target categories: Hash-mangled operators (InlineClassMangledMethod), Compile failures (BoxingMismatch root causes), Facade gaps (MissingFacadeMethod, MissingFacadeClass), Overload conflicts (OverloadConflict, ComparatorParam, PrimitiveArrayAmbiguity)
- Convert to generated: DeprecatedOverload (with Scala @deprecated), NullableReceiver no-arg, OperatorName (Kotlin operators)
- Inherent (kept and documented): RawGeneric, NothingType, ObjectMethod (no rename), LambdaInnerClass, UnboundTypeParam, InternalOrUnsupported, CompileTestFailure
- New skip reason: ScalaBuiltinShadow for Int.toInt-style collisions — keyed on (receiverScalaType, methodName) pairs, not name alone
- Compile failures: do NOT retry with workarounds — accept genuine compile failures as inherent skips
- Success metric: zero AVOIDABLE skips. Every remaining skip falls into a small enumerated inherent-skip set
- Phase ordering is data-dependency constrained: ScalaBuiltinShadow must exist before NullableReceiver and InlineClassMangledMethod; boxing fixes before Facade audit; OverloadConflict wiring before InlineClassMangledMethod generation
- [Phase 11]: deprecatedMethods changed from Set[String] to Map[String, String] in MetadataReader — key=JVM method name, value=@Deprecated message string
- [Phase 11]: isDeprecatedWithAlternative filter removed from CodeGenerator — deprecated methods now generate with @deprecated annotation instead of being skipped
- [Phase 11]: hasOperatorName predicate loses name.startsWith('component') clause — componentN methods now generate as regular extension methods
- [Phase 11]: renderPackageFile hasParameterizedReceiver guard: Pair[A,B].component1 allowed through raw-type filter since buildExtensionBlock handles receiver type args
- [Phase 11]: Generate-both strategy for nullable vs non-nullable extensions: separate blocks coexist, Scala 3 overload resolution handles dispatch without ambiguity; no NullableShadowsNonNullable SkipReason needed
- [Phase 11]: NullableReceiver filter inverted: parameters.isEmpty changed to parameters.nonEmpty — no-arg nullable methods generate in T | Null blocks; args-on-nullable deferred to v3
- [Phase 12-01]: Add ClosedFloatingPointRange, OpenEndRange, Comparator to javaGenericContainers; remove dead BoxingMismatch + ComparatorParam filters and hasReturnTypeBoxingIssue helper; preserve SkipReason enum cases for Phase 13
- [Phase 13-01]: DeprecatedRemoved + FacadeReplacedByOrNull are inherent (isAvoidable=false); Sequences maxWith/minWith had JVM statics in 2.2.10 — removed from missingJvmClassMethods directly; Collections maxWith/minWith → FacadeReplacedByOrNull; ArraysJvmKt max/min → DeprecatedRemoved (since Kotlin 1.7); find/findLast removed from skip list (generate via adaptFunctionArg)
- [Phase 13-02]: dedup buffer threaded through renderPackageFile + buildExtensionBlock; lastSkippedMethods snapshot moved after renderPackageFile
- [Phase 13-02]: PrimitiveArrayAmbiguity isAvoidable=false (inherent: JVM primitive/boxed collision cannot be resolved); OverloadConflict stays avoidable
- [Phase 13-02]: BytecodeVerifier.lastAmbiguousSkips volatile var follows same pattern as CodeGenerator.lastSkippedMethods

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

Last session: 2026-04-15T10:00:23.499Z
Stopped at: Completed 13-02-PLAN.md (detection wiring complete — DET-01, DET-02, DET-03)
Resume file: None
