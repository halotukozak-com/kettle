# Phase 9: Chained Call Decompilation - Context

**Gathered:** 2026-04-12
**Status:** Ready for planning
**Source:** Auto-selected defaults (--auto flag)

<domain>
## Phase Boundary

Teach InlineDecompiler to recognize chained invoke bytecode patterns (multiple INVOKE* instructions without intermediate ASTORE, building on the operand stack) and emit correct Scala bodies for them. This unlocks 300+ additional methods currently skipped because InlineDecompiler can't decompile their bytecode. No comparison conditional work — that's Phase 10.

</domain>

<decisions>
## Implementation Decisions

### Chained call bytecode pattern
- Multiple INVOKE* instructions (INVOKEVIRTUAL, INVOKESTATIC, INVOKEINTERFACE) without intermediate ASTORE between them
- The result of one call stays on the operand stack and becomes the receiver/argument of the next call
- Examples: `self.method1(args).method2(args).method3(args)` — common in Kotlin stdlib for fluent APIs, builders, string operations
- Add `BodyPattern.ChainedCall` case to InlineDecompiler.BodyPattern enum

### Body generation approach
- Use string interpolation to generate nested `Select+Apply` chains: `self.method1(args1).method2(args2)`
- Parse with `.parse[Term]` — consistent with existing Delegation/Constructor patterns
- Each link in the chain is a (target, methodName, isStatic, argCount) tuple
- The first call's receiver is `self`, subsequent calls chain on the return value

### Method count validation
- Integration test compares before/after generation counts
- Baseline method count captured before Phase 9 changes
- After decompiler update, count must increase by at least 300
- Test goes in plugin/src/test/ alongside existing SkipReportIntegrationTest

### SkipReason handling
- Currently chained call methods are silently not decompiled (invokeCount > 1 with non-lambda invokes)
- After this phase, they get decompiled as ChainedCall pattern
- Methods that still can't be decompiled remain with existing skip reasons
- No new SkipReason needed — the fix is additive (recognize more patterns)

### Braceless formatting
- All new code uses colon-lambda syntax: `list.map: x => ...`
- Run scalafmt after changes

### Claude's Discretion
- Maximum chain length supported (2? 3? unbounded?)
- How to handle chains that mix static and instance calls
- Whether to track chain statistics in skip report

</decisions>

<canonical_refs>
## Canonical References

### Existing codebase
- `plugin/src/main/scala/kotlininterop/InlineDecompiler.scala` — BodyPattern enum, visitMethodInsn, visitEnd pattern detection
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — generateBody match cases for BodyPattern variants
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — Pipeline orchestration, decompileJar call
- `plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala` — Integration test pattern

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `InlineDecompiler.BodyCollector` — ASM visitor that tracks invoke count, owner, name, static flag
- `CodeGenerator.generateBody` — Pattern match on BodyPattern variants, returns Option[Term]
- `SkipReportIntegrationTest` — Blueprint for method count assertion

### Established Patterns
- `visitMethodInsn` tracks last invoke owner/name/static/paramCount
- `visitEnd` detects pattern from accumulated state and emits BodyPattern
- Current guard: `invokeCount >= 1 && hasReturn && invokeOwner.nonEmpty` — chained calls have invokeCount > 1

### Integration Points
- `InlineDecompiler.BodyCollector.visitEnd` — Add ChainedCall detection for invokeCount > 1
- `InlineDecompiler.generateBody` — Add case for ChainedCall → Term construction
- `CodeGenerator.generateBody` — Already delegates to InlineDecompiler.generateBody, no change needed

</code_context>

<specifics>
## Specific Ideas

- The +300 method target comes from the original review notes estimate and REQUIREMENTS.md
- Chained calls are extremely common in Kotlin stdlib: String operations, collection builders, math operations
- The visitor already tracks invokeCount — chained calls are the invokeCount > 1 case that isn't lambda invoke

</specifics>

<deferred>
## Deferred Ideas

- Comparison conditional decompilation — Phase 10

</deferred>

---

*Phase: 09-chained-call-decompilation*
*Context gathered: 2026-04-12*
