---
phase: 32-inline-body-decomp-expansion
plan: "02"
subsystem: plugin/CodeGenerator + plugin/GeneratorMain + plugin/MilestoneGateTest
tags: [inline-body, decomp, hand-template, code-generation, tdd, dedup-fix]
requirements-completed: [DECOMP-04, DECOMP-05]
depends-on: [32-01]
provides-for: [32-03]
affects:
  - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
  - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
  - plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala
  - plugin/src/test/scala/kotlininterop/SkipReasonReductionTest.scala
tech-stack:
  added: []
  patterns:
    - "Hand-template injection pattern: explicit (containingClass, methodName) allowlist filters extensions into a `verifiedHandTemplate` list; matching `isSumOfHandTemplate` branch in buildMethodDef emits a string-template body parsed via scalameta. Pattern reusable for any future inline-only Kotlin function whose bytecode name diverges from metadata name (Pitfall 1) or whose loop-with-jumps structure exceeds existing BodyPattern variants."
    - "typeKey() for dedup: include type arguments in the dedup key to distinguish overloads that differ only in function type parameters (e.g. Function1<Char,BigDecimal> vs Function1<Char,BigInteger>). Without this, both sumOf variants collapsed as OverloadConflict."
    - "sumOfHandTemplateBody orElse decompiledBody chain: hand-template checked first; standard inlineBodies path second. sumOf returns None from inlineBodies anyway (bytecode name mismatch) but the orElse ordering makes the precedence explicit."
key-files:
  modified:
    - plugin/src/main/scala/kotlininterop/GeneratorMain.scala
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReasonReductionTest.scala
decisions:
  - "Fix dedup typeKey() to include type arguments: without this, both sumOf overloads produce the same key 'sumOf(kotlin/Function1)' and BigInteger variant is silently dropped as OverloadConflict. RESEARCH.md Open Question 3 assumed dedup key was paramTypes-with-args; actual code used className only. typeKey() recurses into arguments to produce 'kotlin/Function1<kotlin/Char,java/math/BigDecimal>' vs '...BigInteger'."
  - "isSumOfHandTemplate fires before standard inlineBodies lookup: decompiledBody = sumOfHandTemplateBody.orElse(inlineBodies path). Correct even if future inlineBodies ever gets a sumOf entry — hand-template takes precedence."
  - "needsInline widened with || isSumOfHandTemplate: belt-and-suspenders on top of Plan 32-01's decompiledBody.isDefined widening. Both conditions are true for sumOf (fn.isInline=true, decompiledBody=Some), but explicit isSumOfHandTemplate guarantees inline modifier even under hypothetical metadata edge cases."
  - "SkipReasonReductionTest sumOf test updated to assert generation (not skip): mirrors the Plan 32-01 pattern for elementAt. The old assertion 'sumOf should be MissingFacadeMethod' was the behavior being fixed."
metrics:
  duration-seconds: 524
  completed-date: "2026-04-29"
  tasks-completed: 2
  files-modified: 4
---

# Phase 32 Plan 02: sumOf Hand-Template Injection Summary

Lands 2 sumOf overloads (BigDecimal + BigInteger) via hand-written while-loop body template injected through `verifiedHandTemplate` in GeneratorMain and a matching `isSumOfHandTemplate` branch in `buildMethodDef`, closing DECOMP-04 and DECOMP-05.

## What Was Built

Added `verifiedHandTemplate` in `GeneratorMain.main` (Step 4b) — filters extensions to those matching the hand-template allowlist `[("kotlin/text/StringsKt___StringsJvmKt", "sumOf")]` and concatenates into `verified`.

Added `isSumOfHandTemplate` detection in `CodeGenerator.buildMethodDef`:
- Detects by `fn.containingClass == "kotlin/text/StringsKt___StringsJvmKt" && fn.name == "sumOf"`
- Builds `sumOfHandTemplateBody: Option[Term]` selecting `java.math.BigDecimal.ZERO` vs `java.math.BigInteger.ZERO` by `fn.returnType.className`
- Body string: `{ var sum = $zero; var i = 0; while (i < self.length) { sum = sum.add(selector(self.charAt(i))); i += 1 }; sum }` parsed via scalameta
- Wired into `decompiledBody` via `orElse` (before standard `inlineBodies` path)
- `isSumOfHandTemplate` added to `needsInline` condition for `Mod.Inline()` emission

Removed `("kotlin/text/StringsKt___StringsJvmKt", "sumOf")` from `missingJvmClassMethods` — both BigDecimal and BigInteger variants are now handled by the hand-template path.

Fixed `dedup` to use `typeKey()` which includes type arguments recursively. Without this fix, both sumOf variants collapsed to the same dedup key `"sumOf(kotlin/Function1)"` and BigInteger was silently dropped as `OverloadConflict`.

Extended `MilestoneGateTest.GATE-01d` with 6 sumOf assertions (5 positive + 1 negative guard):
- `java.math.BigDecimal.ZERO` present (DECOMP-04)
- `java.math.BigInteger.ZERO` present (DECOMP-05)
- `selector(self.charAt(` present (loop body shape)
- `inline def sumOf` present (inline modifier)
- Both `Char => java.math.BigDecimal` and `Char => java.math.BigInteger` selector types present (overload disambiguation)
- No `???` placeholder (negative guard against parse failure)

Updated `SkipReasonReductionTest` sumOf test to assert generation (not skip) — plan 32-01 pattern for elementAt.

## Generated Extensions (verified in example/src_managed)

```
kotlin_text_extensions.scala:
    inline def sumOf(selector: Char => java.math.BigDecimal): java.math.BigDecimal = {
  var sum = java.math.BigDecimal.ZERO
  var i = 0
  while (i < self.length) {
    sum = sum.add(selector(self.charAt(i)))
    i += 1
  }
  sum
}
    inline def sumOf(selector: Char => java.math.BigInteger): java.math.BigInteger = {
  var sum = java.math.BigInteger.ZERO
  var i = 0
  while (i < self.length) {
    sum = sum.add(selector(self.charAt(i)))
    i += 1
  }
  sum
}
```

Both overloads in the same `extension (self: CharSequence)` block. Scalar overload resolution disambiguates by selector parameter type.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] dedup collapsed both sumOf overloads as OverloadConflict**
- **Found during:** Task 2 (GREEN pass: DECOMP-04 passed but DECOMP-05 failed — only BigDecimal emitted)
- **Issue:** `dedup` key was `fn.name + "(" + fn.parameters.map(_.paramType.className).mkString(",") + ")"`. Both sumOf variants have `paramType.className == "kotlin/Function1"`, producing identical keys `"sumOf(kotlin/Function1)"`. Second variant (BigInteger) was silently dropped as OverloadConflict.
- **Fix:** Added `typeKey(t: KotlinType): String` helper that recurses into `t.arguments` to produce `"kotlin/Function1<kotlin/Char,java/math/BigDecimal>"` vs `"...BigInteger"`. Updated `dedup` to use `typeKey(p.paramType)`.
- **Files modified:** `plugin/src/main/scala/kotlininterop/CodeGenerator.scala`
- **Commit:** 6eef749

**2. [Rule 1 - Bug] SkipReasonReductionTest still asserted old skip behavior for sumOf**
- **Found during:** Task 2 (`sbt plugin/test` revealed SkipReasonReductionTest failure)
- **Issue:** Test asserted `sumOf should be MissingFacadeMethod`; after Phase 32-02 removes it from missingJvmClassMethods and adds hand-template, it generates instead.
- **Fix:** Updated test to assert generation (not skip), per Plan 32-01 pattern for elementAt.
- **Files modified:** `plugin/src/test/scala/kotlininterop/SkipReasonReductionTest.scala`
- **Commit:** 6eef749

## Commits

| Hash | Message |
|------|---------|
| 05822e6 | test(32-02): extend GATE-01d with 5 RED sumOf body assertions (DECOMP-04/05) |
| 6eef749 | feat(32-02): sumOf hand-template via verifiedHandTemplate + isSumOfHandTemplate branch |

## Handoff to Plan 32-03

Plan 32-03 (Wave 3) — threshold ratchet (PostPhaseAvoidableThreshold 22→17; GATE-01a 22→17; GATE-01b MissingFacadeMethod 17→12; FAC-04 18→13) + ≥ 20 example/runtime tests covering inputStream/elementAt/sumOf behavior. DECOMP-06 (skip count drop verification) closes in Plan 32-03.

Cumulative Phase 32 coverage after Plans 32-01 + 32-02: 5 of 5 inline-body cases complete (DECOMP-01..05). DECOMP-06 is the threshold tightening metric.

## Self-Check: PASSED

| Check | Result |
|-------|--------|
| 32-02-SUMMARY.md exists | FOUND |
| Commit 05822e6 exists | FOUND |
| Commit 6eef749 exists | FOUND |
| kotlin_text_extensions.scala contains `java.math.BigDecimal.ZERO` | FOUND (line ~133) |
| kotlin_text_extensions.scala contains `java.math.BigInteger.ZERO` | FOUND (line ~143) |
| kotlin_text_extensions.scala contains `inline def sumOf` x2 | FOUND (lines ~131, ~141) |
| All 346 plugin tests green | PASSED |
| example/compile exit 0 | PASSED |
