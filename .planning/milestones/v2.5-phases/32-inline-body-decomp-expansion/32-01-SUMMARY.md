---
phase: 32-inline-body-decomp-expansion
plan: "01"
subsystem: plugin/CodeGenerator + plugin/InlineDecompiler + plugin/MilestoneGateTest
tags: [inline-body, decomp, code-generation, tdd]
requirements-completed: [DECOMP-01, DECOMP-02, DECOMP-03]
depends-on: []
provides-for: [32-02]
affects: [plugin/CodeGenerator.scala, plugin/MilestoneGateTest.scala, plugin/SkipReasonReductionTest.scala]
tech-stack:
  added: []
  patterns:
    - "Map-key deletion + needsInline widening: 3 inline cases land via existing infrastructure with no new code paths. Pattern reusable for future inline-only methods that already produce valid Constructor/Delegation BodyPattern entries via decompileJar."
    - "!needsBoxing guard removed from decompiledBody computation: needsBoxing only applies to the JVM static delegate call path; decompiled bodies use self as the array object, not as a boxed element — guard was overly restrictive for ByteArray receiver cases."
    - "MilestoneGateTest pipeline now calls InlineDecompiler.decompileJar to build inlineBodies — required for GATE-1d assertions since CodeGenerator.generateFilesFull defaults to Map.empty which skips decompiled body lookup."
key-files:
  modified:
    - plugin/src/main/scala/kotlininterop/CodeGenerator.scala
    - plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala
    - plugin/src/test/scala/kotlininterop/SkipReasonReductionTest.scala
decisions:
  - "Remove !needsBoxing guard from decompiledBody Option.when condition — the guard was written for the old body branch (where decompiled bodies could be confused by array-element patterns), but Constructor/Delegation patterns always use self as the receiver object, not as an element. Removing it enables inputStream (ByteArray receiver) to use the decompiled Constructor body."
  - "Pass inlineBodies from decompileJar in MilestoneGateTest pipeline (not just CodeGenerator.generateFilesFull defaults) — test accuracy requires the same jar-scanned inlineBodies as GeneratorMain uses in production."
  - "SkipReasonReductionTest elementAt test updated to assert generation (not skip) — the plan's change is exactly that elementAt now generates; the old test was asserting the behavior being fixed."
metrics:
  duration-seconds: 505
  completed-date: "2026-04-29"
  tasks-completed: 2
  files-modified: 4
---

# Phase 32 Plan 01: Inline Body Decomp Expansion (inputStream + elementAt) Summary

Opens InlineDecompiler floodgate for 3 of 5 Phase 32 cases by removing their `missingJvmClassMethods` short-circuit and widening `needsInline`; both inputStream variants and elementAt now emit `inline def` with decompiled Constructor/Delegation bodies.

## What Was Built

Removed 2 entries from `CodeGenerator.missingJvmClassMethods`:
- `("kotlin/io/ByteStreamsKt", "inputStream")` — single key covers both 0-arg and 3-arg variants; both now generate via InlineDecompiler Constructor pattern
- `("kotlin/text/StringsKt___StringsJvmKt", "elementAt")` — now generates via InlineDecompiler Delegation pattern (`self.charAt(index)`)

Widened `needsInline` in `buildMethodDef` to fire when `fn.isInline && (hasExtensionFunctionTypeParam || hasDecompiledInlineBody)` — emits `Mod.Inline()` whenever a decompiled inline body was found.

Removed `!needsBoxing` guard from `decompiledBody` computation — `ByteArray` is in `primitiveArrayReceivers` so `needsBoxing = true`, which was blocking the Constructor body for `inputStream`. Decompiled bodies don't call the JVM static delegate so boxing is irrelevant.

Added `inlineBodies = inlineBodies` (from `decompileJar`) to `MilestoneGateTest` pipeline — without this, the test's `generateFilesFull` call used `Map.empty` and decompiled bodies were never found.

Added GATE-01d test block to `MilestoneGateTest` asserting:
- DECOMP-01: `kotlin_io_extensions.scala` contains `new java.io.ByteArrayInputStream(self)`
- DECOMP-02: `kotlin_io_extensions.scala` contains `new java.io.ByteArrayInputStream(self, offset, length)`  
- DECOMP-03: `kotlin_text_extensions.scala` contains `self.charAt(index)`
- Inline modifiers: both files contain `inline def inputStream` / `inline def elementAt`
- Negative guard: no static-call shape `CharSequence.charAt(self, ...)`

Updated `SkipReasonReductionTest` elementAt test from asserting skip to asserting generation.

## Generated Extensions (verified in example/src_managed)

```
kotlin_io_extensions.scala:7:  inline def inputStream(): java.io.ByteArrayInputStream = new java.io.ByteArrayInputStream(self)
kotlin_io_extensions.scala:8:  inline def inputStream(offset: Int, length: Int): java.io.ByteArrayInputStream = new java.io.ByteArrayInputStream(self, offset, length)
kotlin_text_extensions.scala:73:  inline def elementAt(index: Int): Char = self.charAt(index)
```

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] !needsBoxing guard blocked inputStream decompiled body**
- **Found during:** Task 2 (GREEN pass failed: `ByteStreamsKt.inputStream(self)` emitted instead of `new java.io.ByteArrayInputStream(self)`)
- **Issue:** `ByteArray` is in `primitiveArrayReceivers`, so `needsBoxing = true`. The old guard `Option.when(fn.isInline && !needsBoxing)` caused `decompiledBody = None` and fell back to `wrappedDirectCall`. The plan's action block included `!needsBoxing` in the condition without accounting for this case.
- **Fix:** Changed condition to `Option.when(fn.isInline)` with explanatory comment — decompiled bodies don't call JVM static delegate, so boxing is irrelevant.
- **Files modified:** `plugin/src/main/scala/kotlininterop/CodeGenerator.scala`
- **Commit:** af6ce35

**2. [Rule 2 - Missing] MilestoneGateTest pipeline lacked inlineBodies**
- **Found during:** Task 2 (GATE-01d still failed after removing missingJvmClassMethods entries)
- **Issue:** `MilestoneGateTest.pipelineFiles` called `generateFilesFull` with default `inlineBodies = Map.empty`, so the `inlineBodies.get(key)` lookup always returned `None`.
- **Fix:** Added `InlineDecompiler.decompileJar` call in `pipelineFiles` lazy val and passed result to `generateFilesFull`.
- **Files modified:** `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala`
- **Commit:** af6ce35

**3. [Rule 1 - Bug] SkipReasonReductionTest asserted old skip behavior for elementAt**
- **Found during:** Task 2 (`sbt plugin/test` run revealed `SkipReasonReductionTest` failed)
- **Issue:** Test asserted `elementAt` should be skipped as `MissingFacadeMethod`; after Phase 32-01 removes it from `missingJvmClassMethods`, it generates instead.
- **Fix:** Updated test to assert generation (not skip), per Plan 32-01 intent. Added note that `sumOf` still skips (Plan 32-02 handles it).
- **Files modified:** `plugin/src/test/scala/kotlininterop/SkipReasonReductionTest.scala`
- **Commit:** af6ce35

## Commits

| Hash | Message |
|------|---------|
| f3ac161 | test(32-01): add GATE-01d RED assertions for DECOMP-01..03 body emission |
| af6ce35 | feat(32-01): remove inputStream + elementAt from missingJvmClassMethods; widen needsInline for decompiled bodies |

## Handoff to Plan 32-02

Plan 32-02 handles `sumOf` (BigDecimal + BigInteger variants) via hand-template injection in `GeneratorMain` (bytecode name mismatch: `sumOfBigDecimal`/`sumOfBigInteger` ≠ Kotlin metadata `sumOf`). The `verifiedHandTemplate` mechanism is separate from the `verifiedInline` path used in this plan.

Plan 32-03 will tighten SkipReductionTest threshold from 22 → 17 after both 32-01 and 32-02 land.

## Self-Check: PASSED

| Check | Result |
|-------|--------|
| 32-01-SUMMARY.md exists | FOUND |
| Commit f3ac161 exists | FOUND |
| Commit af6ce35 exists | FOUND |
| kotlin_io_extensions.scala contains `new java.io.ByteArrayInputStream(self)` | FOUND (line 7) |
| kotlin_io_extensions.scala contains `new java.io.ByteArrayInputStream(self, offset, length)` | FOUND (line 8) |
| kotlin_text_extensions.scala contains `self.charAt(index)` | FOUND (line 73) |
| All 346 plugin tests green | PASSED |
| example/compile exit 0 | PASSED |
