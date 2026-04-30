---
phase: 31-null-aware-with-args-extensions
plan: 02
subsystem: generator
tags: [kotlin-interop, codeGenerator, nullable-receiver, null-guard, contentEquals, CharSequence]

requires:
  - phase: 31-null-aware-with-args-extensions-plan-01
    provides: generateOpaqueOperatorRelays extended for UArray contentEquals + 25 runtime tests
  - phase: 30-runtime-array-shims
    provides: missingJvmClassMethods guard pattern; NullableReceiver filter precedence fix

provides:
  - NullableReceiver-with-args filter removed from CodeGenerator (NULLARG-06)
  - renderPackageFile partition widened to fn.receiverType.isNullable (all nullable fns route to null-aware block)
  - buildNullGuardedDefSyntax helper: string-template 3-branch null-guard body for nullable-with-args fns
  - 2 CharSequence contentEquals overloads emit in kotlin_text_extensions.scala with null-guard bodies
  - NullableWithArgsEmissionTest (8 tests) in CodeGeneratorTest.scala
  - CharSequenceContentEqualsTest (12 tests) in runtime/src/test/scala/kotlin/text/

affects:
  - Plan 31-03 (gate flip) — tightens SKIP-08e == 0, PostPhaseAvoidableThreshold 28 → 22, GATE-01a 28 → 22
  - Any future nullable-with-args extension case: null-guard body path is now the default for isNullable && parameters.nonEmpty fns

tech-stack:
  added: []
  patterns:
    - "Null-guarded with-args body emission via string-template (buildNullGuardedDefSyntax): bypasses scalameta Defn.Def for 3-branch if/else; complements buildMethodDefs for nullable+with-args cases"
    - "Parameter widening to T | Null in buildNullGuardedDefSyntax: all params of nullable-receiver+with-args fns are widened to T | Null so callers can pass null; the null-guard body checks every arg before JVM static delegate"
    - "nullableBlocks split emission: per-receiver-type group splits into withArgsFns (string-template guarded) and noArgFns (scalameta tree path); combined into one extension block with { } braces"

key-files:
  created:
    - runtime/src/test/scala/kotlin/text/CharSequenceContentEqualsTest.scala
  modified:
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala

key-decisions:
  - "buildNullGuardedDefSyntax uses string-template (not scalameta Defn.Def): the 3-branch if/else body requires custom indentation and cannot be built as a scalameta tree without significant complexity. String-template matches the Phase 29/30 relay emission precedent."
  - "Parameter types widened to T | Null in null-guard bodies: the plan assumed Kotlin metadata marks contentEquals params as nullable, but in stdlib 2.1.20 the StringBuffer param is non-nullable. Widening ALL params ensures callers can pass null and the null-guard body handles it correctly."
  - "stdlib 2.1.20 contentEquals NullableReceiver cases differ from RESEARCH.md: actual cases are contentEquals(CharSequence) and contentEquals(CharSequence, ignoreCase:Boolean) on nullable CharSequence receiver — NOT contentEquals(StringBuffer). The StringBuffer overload has a non-nullable receiver. Tests updated to match reality."
  - "CharSequenceContentEqualsTest uses JVM reflection: StringsKt__StringsJVMKt is a Java static class, not a Scala companion object. Direct Scala access not possible under explicit-nulls. Follows UArrayContentEqualsTest (Plan 31-01) precedent."
  - "Existing NullableReceiver-with-args test updated: the old 'should be skipped' assertion now asserts the new Phase 31 behavior (no NullableReceiver skip for nullable-with-args fns)."

patterns-established:
  - "Null-guard with-args body pattern: buildNullGuardedDefSyntax emits 3-branch null guard (allNull→true, anyNull→false, else delegate) for Boolean return types; plain delegate for non-Boolean (compile-test safety net)"
  - "Extension block combination: noArgDefs (scalameta .syntax) + withArgsRendered (string-template) merged into single extension block; avoids duplicate extension headers per receiver type"

requirements-completed:
  - NULLARG-05
  - NULLARG-06

duration: 13min
completed: 2026-04-29
---

# Phase 31 Plan 02: Null-Aware With-Args Extensions — Filter Removal + CharSequence contentEquals Emission Summary

**Removed blanket NullableReceiver-with-args filter from CodeGenerator; added buildNullGuardedDefSyntax helper that emits 3-branch null-guard bodies for all nullable-with-args extension functions, enabling CharSequence contentEquals to emit in kotlin_text_extensions.scala under -Yexplicit-nulls**

## Performance

- **Duration:** ~13 min
- **Started:** 2026-04-29T12:42:52Z
- **Completed:** 2026-04-29T12:56:14Z
- **Tasks:** 2 (Task 1: TDD CodeGenerator changes + unit tests, Task 2: runtime null-contract tests)
- **Files modified:** 3 (CodeGenerator.scala, CodeGeneratorTest.scala, CharSequenceContentEqualsTest.scala)

## Accomplishments

- Removed the blanket `.pipe(trackFilter(_)(ext => Option.when(ext.receiverType.isNullable && ext.parameters.nonEmpty ...)(SkipReason.NullableReceiver)))` filter from `CodeGenerator.scala`. The 10 `ArraysKt___ArraysJvmKt` cases still classify as `MissingFacadeMethod` via `missingJvmClassReason` downstream (Phase 30 invariant preserved)
- Widened `renderPackageFile` partition from `fn.receiverType.isNullable && fn.parameters.isEmpty` to `fn.receiverType.isNullable` — all nullable-receiver fns route to the `nullableBlocks` path
- Added `buildNullGuardedDefSyntax` private helper: for Boolean return types, emits the 3-branch `if allNull then true / else if anyNull then false / else Static.method(args)` pattern; plain delegate for other return types
- Updated `nullableBlocks` emission to split per-group into `withArgsFns` (null-guarded) and `noArgFns` (existing scalameta path); both rendered into a single `extension (self: T | Null) { ... }` block
- Added `NullableWithArgsEmissionTest` (8 tests) to `CodeGeneratorTest.scala` asserting CharSequence `| Null` extension block emission, null-guard body shape, Phase 30 invariant, and filter-removal correctness
- Created `CharSequenceContentEqualsTest.scala` in `runtime/src/test/scala/kotlin/text/` with 12 munit tests covering both JVM statics (CharSequence + StringBuffer overloads) × null-contract (null+null, left-null, right-null, equal, different)

## Task Commits

1. **test(31-02): add failing NullableWithArgsEmissionTest — RED phase** — `ed606e5`
2. **feat(31-02): remove NullableReceiver-with-args filter + emit null-guarded bodies** — `fc067cc`
3. **test(31-02): add CharSequenceContentEqualsTest — 12 munit runtime null-contract tests** — `87ab651`

## Test Counts

| Suite | Before | After | Delta |
|-------|--------|-------|-------|
| plugin/test | 338 | 346 | +8 |
| runtime/test | 262 | 274 | +12 |

## Verification Results

- `sbt "plugin/testOnly kotlininterop.NullableWithArgsEmissionTest"` — 8 tests, 0 failures
- `sbt "plugin/testOnly kotlininterop.SkipReductionTest kotlininterop.MilestoneGateTest"` — 19 tests, 0 failures
- `sbt plugin/test` — 346 tests, 0 failures
- `sbt runtime/test` — 274 tests, 0 failures
- `sbt example/clean example/compile` — 0 errors (null-guard bodies compile cleanly under -Yexplicit-nulls)
- `grep -E "Option.when.*receiverType.isNullable.*parameters.nonEmpty" CodeGenerator.scala` — 0 matches (filter gone)
- `grep -nE "fn.receiverType.isNullable && fn.parameters.isEmpty" CodeGenerator.scala` — 0 matches (partition widened)
- Generated `kotlin_text_extensions.scala` contains `extension (self: CharSequence | Null)` with both contentEquals overloads (CharSequence and CharSequence+ignoreCase variants)
- 0 NullableReceiver-with-args skips in 4-jar pipeline post-filter-removal

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] stdlib 2.1.20 NullableReceiver contentEquals cases differ from RESEARCH.md**
- **Found during:** Task 1 (GREEN phase, NULLARG-05c test)
- **Issue:** RESEARCH.md and the plan stated the 2 NullableReceiver cases on `StringsKt__StringsJVMKt` were `contentEquals(CharSequence)` and `contentEquals(StringBuffer)`. In stdlib 2.1.20, the actual cases are `contentEquals(CharSequence)` and `contentEquals(CharSequence, ignoreCase: Boolean)`. The StringBuffer overload has a NON-nullable `CharSequence` receiver.
- **Fix:** Updated test NULLARG-05c to assert the correct second overload (ignoreCase variant). Updated plan expectation (NULLARG-05c test now verifies the CharSequence+ignoreCase null-guard body rather than a non-existent StringBuffer nullable-receiver variant).
- **Files modified:** CodeGeneratorTest.scala
- **Verification:** 8/8 NullableWithArgsEmissionTest pass; NULLARG-06 passes (0 NullableReceiver-with-args skips)
- **Committed in:** fc067cc

**2. [Rule 1 - Bug] buildNullGuardedDefSyntax parameter type widening required**
- **Found during:** Task 1 (GREEN phase, NULLARG-05c diagnosis)
- **Issue:** Plan assumed Kotlin metadata marks contentEquals params as nullable. The StringBuffer param is NOT nullable in the metadata. The original implementation used `if p.paramType.isNullable then toScalaNullable else toScalaType`, which would produce `java.lang.StringBuffer` (not `| Null`) for non-nullable params.
- **Fix:** Changed to always use `TypeMapper.toScalaNullable(p.paramType)` for all params in `buildNullGuardedDefSyntax` — all args are widened to `T | Null` since the null-guard body checks every param before delegating.
- **Files modified:** CodeGenerator.scala (buildNullGuardedDefSyntax)
- **Verification:** Generated `CharSequence | Null` block params correctly typed as `| Null`; example/compile exits 0
- **Committed in:** fc067cc

**3. [Rule 1 - Bug] Existing "should be skipped as NullableReceiver" test required update**
- **Found during:** Task 1 (GREEN phase, full plugin/test run)
- **Issue:** Test "nullable receiver with args (parameters.nonEmpty) still skipped as NullableReceiver" at CodeGeneratorTest.scala:925 asserted old behaviour. After removing the filter, this test fails because the function is no longer classified as NullableReceiver.
- **Fix:** Updated test to assert the new Phase 31 behaviour: nullable-with-args fns are NOT classified as NullableReceiver.
- **Files modified:** CodeGeneratorTest.scala
- **Verification:** plugin/test 346/346 pass
- **Committed in:** fc067cc

---

**Total deviations:** 3 auto-fixed (all Rule 1 bugs — metadata mismatch between research and actual stdlib version + one stale test)
**Impact on plan:** All auto-fixes necessary for correctness. Scope is unchanged — the CharSequence contentEquals variants still emit correctly, just the specific set of nullable-receiver overloads differs from the plan's expectation due to stdlib version delta.

## Issues Encountered

- The plan assumed `contentEquals(StringBuffer)` has a nullable `CharSequence` receiver in kotlin-stdlib 2.1.20. Investigation revealed the actual 2 NullableReceiver cases are `contentEquals(CharSequence)` and `contentEquals(CharSequence, ignoreCase: Boolean)`. The `contentEquals(StringBuffer)` overload has a non-nullable receiver and emits via the existing non-nullable path. All 2 cases are correctly handled by the null-guard body path.

## Next Phase Readiness

- Plan 31-03 (gate flip) can now tighten SKIP-08e from `<= 6` to `== 0`, update PostPhaseAvoidableThreshold from 28 to 22, and update MilestoneGateTest GATE-01a from `<= 28` to `<= 22`
- All 6 target NullableReceiver-with-args cases are now handled (4 UArray via Plan 31-01 WrapperGenerator relay + 2 CharSequence via this plan)
- The `buildNullGuardedDefSyntax` pattern is established for any future nullable-with-args cases in other packages

---
*Phase: 31-null-aware-with-args-extensions*
*Completed: 2026-04-29*
