---
gsd_state_version: 1.0
milestone: v2.5
milestone_name: Empty Skip Reason
status: unknown
stopped_at: Completed 33-01-PLAN.md
last_updated: "2026-04-29T17:28:21.651Z"
progress:
  total_phases: 5
  completed_phases: 5
  total_plans: 16
  completed_plans: 16
---

# Project State

## Project Reference

See: .planning/PROJECT.md

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** Phase 34 — v2.5 Success Gate

## Current Position

Phase: 34 (v2.5 Success Gate) — EXECUTING
Plan: 1 of 1

## Performance Metrics

**Baseline (v2.4 ship):**

| Metric | v2.4 Baseline | v2.5 Target |
|--------|---------------|-------------|
| Plugin tests | 288 | ≥ 288 |
| Example tests | 578 | ≥ 578 |
| Runtime tests | 147 | ≥ 197 (NULLSHIM ≥ 30; phases 29/31/32/33 add ~20) |
| Total tests | 1013 | ≥ 1080 |
| Generated methods | 1950+ | ≥ 1985 (~35 new from skip reduction) |
| Avoidable skips | 36 | == 0 (gate target) |
| parallelExecution | true | true (must stay deterministic) |
| Compile errors | 0 | 0 |

**By Phase:**

| Phase | Plans | Total | Avg/Plan |
|-------|-------|-------|----------|
| - | - | - | - |

*Updated after each plan completion.*
| Phase 29-wrappergenerator-relay-extension P01 | 5 | 3 tasks | 3 files |
| Phase 29-wrappergenerator-relay-extension P02 | 4 | 2 tasks | 2 files |
| Phase 29-wrappergenerator-relay-extension P03 | 338 | 2 tasks | 3 files |
| Phase 29-wrappergenerator-relay-extension P04 | 337 | 2 tasks | 4 files |
| Phase 29-wrappergenerator-relay-extension P05 | 5 | 3 tasks | 1 files |
| Phase 29-wrappergenerator-relay-extension P06 | 7 | 4 tasks | 3 files |
| Phase 30-runtime-array-shims P01 | 198 | 2 tasks | 2 files |
| Phase 30-runtime-array-shims P02 | 15 | 2 tasks | 4 files |
| Phase 31-null-aware-with-args-extensions P01 | 18 | 2 tasks | 4 files |
| Phase 31-null-aware-with-args-extensions P02 | 13 | 2 tasks | 3 files |
| Phase 31-null-aware-with-args-extensions P03 | 8 | 1 tasks | 5 files |
| Phase 32-inline-body-decomp-expansion P01 | 505 | 2 tasks | 4 files |
| Phase 32-inline-body-decomp-expansion P02 | 524 | 2 tasks | 4 files |
| Phase 32-inline-body-decomp-expansion P03 | 644 | 2 tasks | 5 files |
| Phase 33-function2-bridge P01 | 6 | 2 tasks | 2 files |

## Accumulated Context

### Decisions

Carrying forward all v2.0/v2.1/v2.2/v2.3/v2.4 decisions.

**v2.5 scope decisions (locked at roadmap):**

- Phases derived by code path, not requirement category — OPUARR + OPARROW share the WrapperGenerator relay codepath and merge into Phase 29
- FUNC2 isolated as its own phase (33) — most architecturally complex; separate to bound risk and enable independent rollback
- Phase 30 (runtime shims) ordered before Phase 31 (null-aware with-args) so the 10 `ArraysKt___ArraysJvmKt` cases clear via shim before the CodeGenerator filter change in NULLARG-06; isolates the remaining 6 cases (4 UArray + 2 CharSequence) to plugin-side handling
- Phase 32 (InlineDecompiler) ordered before Phase 33 (Function2 bridge) — simpler decomp path tackled first; Function2 bridge is dependency for zip/zipWithNext only
- Runtime shims live in `runtime/src/main/scala/kotlin/collections/ArrayContentEqualsSyntax.scala` per DurationSyntax (`kotlin/time/`) and ULongRangeSyntax (`kotlin/interop/ulr/`) precedent; package convention follows the Kotlin namespace of the methods being shimmed
- Function3+ bridges explicitly deferred to v3 (FUNC2-04); zip/zipWithNext are the only Function2 cases in current 4-jar scope
- GATE-03 method count target ≥ 1985 = 1950 v2.4 baseline + ~35 newly generated (8 UArray ops + 5 Arrow ops + 6 null-aware with-args + 5 inline-body decomp + 2 zip/zipWithNext + ~10 runtime-shim-counted-as-extension)
- GATE-05 test count target ≥ 1080 = 1013 v2.4 baseline + ≥ 50 new (≥ 30 NULLSHIM munit + ~20 across phase 29/31/32/33 plugin tests)

**Permanent hard constraints (carried from earlier milestones):**

- NEVER add `ULongProgression`/`UIntProgression`/`ULongRange`/`UIntRange` to `unsupportedReceiverTypes` (v2.1 ULR-02; 194-test regression proven)
- `parallelExecution := true` must stay enabled and deterministic across all 3 sample runs in GATE-04
- 0 compile errors invariant across all 4 jars on clean build (core value of project — never regress)
- v2.5 is pure skip-reduction milestone — no new external jar coverage (per Out-of-Scope)
- OverloadConflict (28 cases) reclassified as inherent in v2.1 — DO NOT REOPEN; structural per Phase 15-02 investigation
- `hasOperatorName` filter is correct — Phase 29 extends WrapperGenerator (not CodeGenerator) for inline-class operator statics
- NullableReceiver-with-args was deferred from v2.1 per CONTEXT.md decision; Phase 31 is the chosen reopening
- Phase 30 wires shimmed methods into `missingJvmClassMethods` with reason `"runtime shim provides extension"` so SkipReductionTest accepts them as inherent (alternative: direct filter removal — plan-phase decides shape)
- Phase 31 must enforce no shadowing of Scala built-in `Array[Byte/Int/Long/Short].apply`/`update` for UArray get/set generation — disambiguation strategy documented and tested
- Phase 33 bridge must be reusable (not zip-specific) — wired through WrapperGenerator path, parameterized by Function arity, scoped to Function2 in v2.5
- [Phase 29-01]: Separate file keys for opaque-receiver relay (kotlin_interop_uByteArrayOps_relay.scala etc.) to avoid collision with existing underlying-type relay files
- [Phase 29-01]: Hardcoded element-type table inside generateOpaqueOperatorRelays to avoid coupling to castInvoke/primBoxed which operate at a different class-name granularity
- [Phase 29-02]: Extension apply/update delegate to existing companion proxy methods (not new reflection sites) — no new setAccessible() call needed in the extension body
- [Phase 29-02]: Cache update returns V (not Unit) to match JVM set-impl static return type — callers using cache(k) = v syntax naturally discard the value
- [Phase 29-wrappergenerator-relay-extension]: Rule 3 auto-fix: arrow-core-jvm % Test added to runtime module — ArrowOperatorTest requires Arrow classes on test classpath
- [Phase 29-wrappergenerator-relay-extension]: Rule 1 auto-fix: MemoizationCache set-impl is memoize-once (write-once CAS/putIfAbsent) not 'returns previous value' — javap-verified. Tests corrected to assert actual contract.
- [Phase 29-wrappergenerator-relay-extension]: SkipReason.OperatorName.isAvoidable flipped to false in Phase 29 close-out — all 13 UArray+Arrow cases handled by WrapperGenerator relay; CodeGenerator still skips via hasOperatorName but relay provides implementation
- [Phase 29-wrappergenerator-relay-extension]: pipelineFiles lazy val extended to include wrapperFiles + opaqueOpRelayFiles — plan's interface block was incorrect; generationResult.files only has _extensions.scala from CodeGenerator; GATE-01c needs relay/wrapper file content
- [Phase 29-wrappergenerator-relay-extension]: MilestoneGateTest.GATE-01a threshold 41->28 + GATE-01b strict-zero upgrade + GATE-01c file-content regression guard: three-part gap-closure pattern for test gates after SkipReason reclassification
- [Phase 29-wrappergenerator-relay-extension]: [Phase 29-06]: OPARROW-01 reclassified DEFERRED to v3 — NEL WrapperCompileFailed pre-exists becf765; Phase 29 did not introduce the 'Not found: type E' compile failure
- [Phase 30-runtime-array-shims]: object ArrayContentEqualsSyntax wrapper (matches DurationSyntax precedent; no inline def to avoid Scala 3 nullable-extension interactions)
- [Phase 30-runtime-array-shims]: 9 separate extension blocks per primitive type (binds to specialised java.util.Arrays.equals overload; avoids boxing via generic Array[T])
- [Phase 30-02]: NullableReceiver filter guard: added !missingJvmClassMethods.contains() to NullableReceiver predicate so missingJvmClassMethods entries take precedence and classify as MissingFacadeMethod (inherent) not NullableReceiver (avoidable)
- [Phase 30-02]: SKIP-08e tightened 16->6; MilestoneGateTest GATE-01b floor updated 9->17; SkipReportIntegrationTest FAC-04 updated <10-><18 to reflect MissingFacadeMethod rising from 7 to 15 after Phase 30
- [Phase 31-null-aware-with-args-extensions]: ceqJvmNames hardcoded table: MetadataReader returns Kotlin-metadata names not JVM-mangled for facade extension fns; hardcoded lookup provides correct JVM names
- [Phase 31-null-aware-with-args-extensions]: Runtime tests use direct JVM reflection (not relay object imports): runtime/ module has no access to example/src_managed generated relay objects
- [Phase 31-null-aware-with-args-extensions]: buildNullGuardedDefSyntax uses string-template (not scalameta Defn.Def): 3-branch if/else body requires custom indentation; string-template matches Phase 29/30 relay emission precedent
- [Phase 31-null-aware-with-args-extensions]: stdlib 2.1.20 NullableReceiver contentEquals cases: actual cases are contentEquals(CharSequence) and contentEquals(CharSequence,ignoreCase:Boolean) — NOT contentEquals(StringBuffer) which has non-nullable receiver
- [Phase 31-null-aware-with-args-extensions]: Parameter widening in buildNullGuardedDefSyntax: all params widened to T | Null regardless of metadata nullability — null-guard body checks every param before JVM static delegate
- [Phase 31-null-aware-with-args-extensions]: SkipReason.NullableReceiver.isAvoidable flipped to false in Phase 31 close-out — all 16 NullableReceiver cases handled (10 runtime shim + 4 UArray relay + 2 CharSequence emit); mirrors Phase 29-04 OperatorName pattern
- [Phase 32-01]: Remove !needsBoxing guard from decompiledBody: guard blocked ByteArray receiver Constructor bodies (inputStream); boxing only applies to JVM static delegate path, not to decompiled inline bodies
- [Phase 32-01]: MilestoneGateTest pipeline now calls InlineDecompiler.decompileJar to build inlineBodies — required for GATE-01d assertions; CodeGenerator.generateFilesFull defaults to Map.empty which skips decompiled body lookup
- [Phase 32-01]: Map-key deletion pattern for inline-body cases: 3 of 5 Phase 32 cases land via existing Constructor/Delegation infrastructure by removing missingJvmClassMethods entries; no new code paths needed
- [Phase 32-inline-body-decomp-expansion]: [Phase 32-02]: Fix dedup typeKey() to include type arguments — both sumOf variants had same 'sumOf(kotlin/Function1)' key without args; typeKey() recurses into arguments producing distinct keys for BigDecimal/BigInteger variants
- [Phase 32-inline-body-decomp-expansion]: [Phase 32-02]: Hand-template injection pattern: verifiedHandTemplate allowlist in GeneratorMain + isSumOfHandTemplate branch in buildMethodDef; selects BigDecimal.ZERO vs BigInteger.ZERO by fn.returnType.className
- [Phase 32-inline-body-decomp-expansion]: [Phase 32-03]: Import kotlin.io._ktInterop.* + kotlin.text._ktInterop.{elementAt, sumOf} explicitly in runtime test — inputStream lives in a different package than elementAt/sumOf; wildcard import kotlin._ktInterop.* alone is insufficient
- [Phase 32-inline-body-decomp-expansion]: [Phase 32-03]: Commit threshold changes before running runtime/test — ULongRangeRelayTest asserts git diff HEAD on plugin/src/main is empty; uncommitted SkipReason.scala changes cause spurious failure
- [Phase 33-function2-bridge]: isSimpleType uses arguments.nonEmpty — enables all future Function2+ without case-by-case allowlisting
- [Phase 33-function2-bridge]: adaptFunctionArg arity >= 2 branch reuses functionNWrapper (not duplicated string template)
- [Phase 33-function2-bridge]: Three CodeGenerator edits (isSimpleType + adaptFunctionArg + missingJvmClassMethods removal) must land atomically

### Pending Todos

None.

### Blockers/Concerns

None at roadmap time.

## Session Continuity

Last session: 2026-04-29T16:57:32.248Z
Stopped at: Completed 33-01-PLAN.md
Resume file: None
