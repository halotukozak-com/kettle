# Phase 10: Comparison Conditional + Regression - Context

**Gathered:** 2026-04-12
**Status:** Ready for planning
**Source:** Auto-selected defaults (--auto flag)

<domain>
## Phase Boundary

Teach InlineDecompiler to recognize comparison conditional bytecode patterns (IF_ICMP* opcodes with numeric comparisons producing if/else branches) and emit correct Scala bodies. This is the final feature phase of v2.0. Also run full milestone regression gate: all plugin tests, all example tests, zero compilation errors across all 4 jars.

</domain>

<decisions>
## Implementation Decisions

### Comparison conditional bytecode pattern
- IF_ICMPLT, IF_ICMPGT, IF_ICMPLE, IF_ICMPGE, IF_ICMPEQ, IF_ICMPNE opcodes
- Pattern: compare two values on operand stack → branch to one of two code paths
- Each path ends with a return (IRETURN/ARETURN/LRETURN)
- Common in Kotlin stdlib: min/max/clamp/coerceIn/coerceAtLeast/coerceAtMost
- Add `BodyPattern.ComparisonConditional` case to InlineDecompiler.BodyPattern enum

### Body generation approach
- Generate `if (a op b) then expr1 else expr2` using string interpolation
- The comparison operands come from the operand stack (typically self and a parameter)
- The operator maps from JVM opcode: ICMPLT → `<`, ICMPGT → `>`, etc.
- Parse with `.parse[Term]` — consistent with ChainedCall and Delegation patterns

### Method count calibration
- Conservative floor: 50+ new methods from comparison conditionals
- Phase 9 showed research projections can overestimate — use achievable target
- Integration test asserts delta >= 30 as regression gate

### Full milestone regression gate (REG-01, REG-02)
- All plugin tests pass (currently 108)
- All example tests pass (currently 546+)
- `sbt test` across all subprojects succeeds
- Zero compilation errors across kotlin-stdlib, arrow-core, kotlinx-datetime, kotlinx-io
- Skip report shows all new categories (InlineClassMangledMethod, MissingFacadeMethod, ChainedCall stats)

### Braceless formatting
- All new code uses colon-lambda syntax

### Claude's Discretion
- Whether comparison conditional detection reuses the existing hasJumps/conditionalJumpOpcode fields or adds new tracking
- How to handle comparison patterns that aren't simple if/else (nested conditionals)
- Whether IFLT/IFGT (single-operand comparisons against zero) are included alongside IF_ICMP*

</decisions>

<canonical_refs>
## Canonical References

### Existing codebase
- `plugin/src/main/scala/kotlininterop/InlineDecompiler.scala` — BodyPattern enum, visitJumpInsn (already tracks conditionalJumpOpcode for IFEQ/IFNE), visitEnd pattern detection
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — generateBody dispatch
- `plugin/src/test/scala/kotlininterop/ChainedCallIntegrationTest.scala` — Integration test pattern with method count delta

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `InlineBodyVisitor.visitJumpInsn` — Already tracks `hasJumps` and `conditionalJumpOpcode` (for IFEQ/IFNE)
- ChainedCall pattern from Phase 9 — Blueprint for adding new BodyPattern variant
- `ChainedCallIntegrationTest` — Blueprint for method count integration test

### Established Patterns
- BodyPattern enum + generateBody dispatch
- String interpolation → `.parse[Term]` for body generation
- Integration test with decompileJar + method count assertion

### Integration Points
- `visitJumpInsn` needs to track IF_ICMP* opcodes (currently only IFEQ/IFNE)
- `visitEnd` needs ComparisonConditional detection guard
- `generateBody` needs new case for ComparisonConditional

</code_context>

<specifics>
## Specific Ideas

- This is the FINAL phase of v2.0 — after this, milestone complete
- coerceIn/coerceAtLeast/coerceAtMost are the primary targets (very common in Kotlin stdlib for numeric ranges)
- The comparison conditional is simpler than chained calls — it's a binary branch, not a chain

</specifics>

<deferred>
## Deferred Ideas

None — this is the final phase of v2.0

</deferred>

---

*Phase: 10-comparison-conditional-regression*
*Context gathered: 2026-04-12*
