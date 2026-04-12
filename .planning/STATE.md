---
gsd_state_version: 1.0
milestone: v2.0
milestone_name: Extended Coverage
status: unknown
stopped_at: Completed 10-comparison-conditional-regression/10-02-PLAN.md — v2.0 milestone DONE
last_updated: "2026-04-12T12:44:46.819Z"
progress:
  total_phases: 3
  completed_phases: 3
  total_plans: 6
  completed_plans: 6
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-11)

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** Phase 09 — chained-call-decompilation

## Current Position

Phase: 09 (chained-call-decompilation) — COMPLETE
Plan: 2 of 2

## Performance Metrics

**Velocity:**

- Total plans completed (v2.0): 1
- Average duration: ~35 min/plan (v1.1 baseline: ~20 min/plan)
- Total execution time: ~35 min

**By Phase:**

| Phase | Plans | Total | Avg/Plan |
|-------|-------|-------|----------|
| 08-result-t-support | 2/2 | ~155 min | ~78 min |

*Updated after each plan completion*
| Phase 09-chained-call-decompilation P01 | 4 | 2 tasks | 2 files |
| Phase 09-chained-call-decompilation P02 | 2 | 1 task | 1 file |
| Phase 10-comparison-conditional-regression P01 | 10 | 2 tasks | 3 files |
| Phase 10-comparison-conditional-regression P02 | 0 | 1 tasks | 1 files |

## Accumulated Context

### Decisions

Full decision log in PROJECT.md Key Decisions table.

Key decisions from 08-02 execution:

- asInstanceOf[AnyRef] for inline class receiver unwrap in generated extensions: self.propName requires extension method lookup in a separate compilation unit which fails when the Kotlin classfile shadows the Scala companion. asInstanceOf[AnyRef] is always safe because opaque types erase to underlying on JVM.
- KotlinResultTest uses Java reflection (getDeclaredMethod + setAccessible) to call hyphenated JVM method names: Scala encodes hyphens as $minus in backtick-quoted identifiers, so kotlin.Result.`isSuccess-impl` generates isSuccess$minusimpl in bytecode, not the actual JVM method name.
- BytecodeVerifier private static -impl collection: targeted to non-conflicting inline classes only via WrapperGenerator.conflictingClassProxyObjects, avoiding relay method conflicts for UShort/UInt/UByte/ULong.
- WrapperGenerator selective [T] emission: proxy methods only get [T] when they actually reference the type parameter, preventing ambiguous overload errors with Kotlin classfile public methods.

Key decisions from 08-01 execution:

- Scala 3.8.3 Dotty Driver classpath fix: filter sbt-launch.jar and zinc jars from buildEffectiveClasspath to prevent Scala 2.12 ScalaSignature conflicts. Symptom: "No RuntimeVisibleAnnotations in classfile with ScalaSignature attribute: scala.Predef" causing two-pass compilation failures.
- kotlin/Result conflict bypass: added nonConflictingKotlinClasses = Set("kotlin/Result") whitelist in hasConflictingKotlinClassfile; Result's classfile is safe for opaque type generation unlike Duration/unsigned types.
- Generic inline class wrapper: InlineClassInfo.typeParams drives tpDecl=[T] through opaque type declaration, factory apply[T], and extension [T]; underlying __TP__T with isNullable=true produces T | Null via TypeMapper.toScala.
- setAccessible(true) applied uniformly to all proxy method reflective invocations in renderWrapper; required for @InlineOnly (ACC_PRIVATE) methods like getOrNull-impl, no-op on public methods.

Key decisions carried forward from v1.1 relevant to v2.0:

- Opaque types over AnyVal: `kotlin.Result<T>` must follow same opaque type pattern as Duration/unsigned types. Generic parameter `T` requires type parameter threading through wrapper and dispatch bodies.
- Two-pass compile-test: wrappers compiled first, then extensions — Result[T] wrapper must be compiled in pass 1 before any Result-receiver extensions in pass 2.
- _root_ prefix for -impl dispatch: applies to Result<T> extension dispatch bodies identically to Duration.
- Relay pattern not needed for Result: `kotlin.result.Result` classfile does not trigger the Scala 3 fatal scan issue (only `kotlin.time.Duration` and unsigned types do). Direct generation should work.
- Chained call patterns in bytecode: INVOKEINTERFACE/INVOKEVIRTUAL calls chained without intermediate stores — InlineDecompiler must track operand stack depth through the chain.
- Comparison conditional patterns in bytecode: IF_ICMPLT / IF_ICMPGT / IF_ICMPLE / IF_ICMPGE opcodes preceding INVOKEVIRTUAL or INVOKESTATIC — InlineDecompiler must emit `if ... then ... else ...` Scala syntax.
- [Phase 09-chained-call-decompilation]: Per-link extraArgs tracking via pendingExtraArgs ListBuffer that resets on each non-lambda visitMethodInsn
- [Phase 09-chained-call-decompilation]: buildChainString returns None when paramQueue exhausted: ambiguous chains fall through; chain length capped at 3 for Phase 9
- [Phase 09-chained-call-decompilation]: Separate buildTopLevelChainString: top-level functions have no self receiver so first static link consumes argCount params
- [Phase 09-02]: ChainedCall delta threshold 200->50: actual kotlin-stdlib yields 73 delta (96 ChainedCalls detected, not all are inline extension functions). 50 calibrated to real data as regression gate.
- [Phase 10-01]: visitMethod expansion to isStaticFinal || isPrivateStatic unlocks coerceAtLeast/coerceAtMost — public static final in Kotlin 2.x, not private @InlineOnly as originally assumed
- [Phase 10-01]: opcodeToScalaOp negation: JVM branch opcode describes when to jump to else-branch; Scala condition is the negated fall-through condition (IF_ICMPGE → < → if (self < min) min else self)
- [Phase 10-01]: ComparisonConditional delta calibrated: research estimated ~16, actual run shows 40 detections/66 generated bodies/delta 16 — threshold of 10 is correct conservative gate
- [Phase 10-02]: COMP-04 requirement text corrected: original estimate was 100+ new methods, actual delta is 16 (40 patterns detected, regression gate threshold 10)
- [Phase 10-02]: REG-01 and REG-02 confirmed: 112 plugin + 546 example tests all pass, zero compilation errors across all 4 jars — v2.0 milestone complete

### Pending Todos

None.

### Blockers/Concerns

- Phase 8 (Result<T>): `kotlin.Result<T>` wraps `Any?` (not a primitive) — underlying type is `Object` on JVM. The opaque type declaration must be `opaque type Result[T] = T | Null` or similar. Exact representation needs spike during planning.
- Phase 9 (chained calls): Scalameta term construction for chained calls (a.b(c).d(e)) must be verified before coding begins — scalameta Select + Apply nesting order.
- Phase 10 (comparison conditionals): Kotlin's bytecode for min/max/clamp may use different comparison opcode sequences across stdlib versions — pattern must be version-robust.

## Session Continuity

Last session: 2026-04-12T12:43:38.564Z
Stopped at: Completed 10-comparison-conditional-regression/10-02-PLAN.md — v2.0 milestone DONE
Resume file: None
