# Phase 10: Comparison Conditional + Regression - Research

**Researched:** 2026-04-10
**Domain:** JVM bytecode pattern recognition (IF_ICMP* and type-comparison opcodes), Kotlin stdlib extension functions, full milestone regression validation
**Confidence:** HIGH

## Summary

Phase 10 adds `BodyPattern.ComparisonConditional` to `InlineDecompiler`, targeting the bytecode pattern produced by Kotlin inline extension functions like `coerceAtLeast`, `coerceAtMost`, `maxOf(T,T)`, and `minOf(T,T)`. The canonical form is a binary if/else branch: two operands loaded, a comparison jump, one path returns operand A, the other returns operand B. No method invocation occurs in the pure-primitive variant; the generic Comparable variant uses `invokeinterface compareTo` before the branch.

**Critical discovery:** The target methods (`coerceAtLeast(byte,byte)` etc.) are `public static final`, NOT `private static final`. The current `InlineDecompiler.visitMethod` filter requires `ACC_PRIVATE`, which means these methods are never visited today. Two changes are required: (1) expand `visitMethod` to also process `public static final` methods, and (2) add a new detection branch in `visitEnd` for `invokeCount == 0 && hasJumps(IF_ICMP*)`.

**Method count reality check:** Direct bytecode analysis of kotlin-stdlib 2.2.10 finds exactly 12 pure-numeric coerce variants (byte/short/int/long/float/double × coerceAtLeast/coerceAtMost) and 4 generic Comparable variants (T.coerceAtLeast, T.coerceAtMost, T.maxOf, T.minOf) = 16 total. This is well below the COMP-04 "100+" and the CONTEXT's "50+ floor." The integration test delta gate MUST be calibrated to actual data — set conservatively at 10+ and raise only if empirical runs show more.

**Primary recommendation:** Implement ComparisonConditional with visitMethod expansion + two detection sub-patterns (pure IF_ICMP* and type-cmp + single-operand branch), generate Scala `if (self OP param) param else self` bodies, then run the full milestone regression gate.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

- IF_ICMPLT, IF_ICMPGT, IF_ICMPLE, IF_ICMPGE, IF_ICMPEQ, IF_ICMPNE opcodes are the target
- Pattern: compare two values on operand stack → branch to one of two code paths
- Each path ends with a return (IRETURN/ARETURN/LRETURN)
- Common in Kotlin stdlib: min/max/clamp/coerceIn/coerceAtLeast/coerceAtMost
- Add `BodyPattern.ComparisonConditional` case to InlineDecompiler.BodyPattern enum
- Generate `if (a op b) then expr1 else expr2` using string interpolation
- The comparison operands come from the operand stack (typically self and a parameter)
- The operator maps from JVM opcode: ICMPLT → `<`, ICMPGT → `>`, etc.
- Parse with `.parse[Term]` — consistent with ChainedCall and Delegation patterns
- Method count conservative floor: 50+ (recalibrate gate to actual data)
- Full milestone regression gate: all plugin tests pass (currently 108), all example tests pass (currently 546), `sbt test` across all subprojects succeeds, zero compilation errors
- Braceless formatting: all new code uses colon-lambda syntax

### Claude's Discretion

- Whether comparison conditional detection reuses the existing hasJumps/conditionalJumpOpcode fields or adds new tracking
- How to handle comparison patterns that aren't simple if/else (nested conditionals)
- Whether IFLT/IFGT (single-operand comparisons against zero) are included alongside IF_ICMP*

### Deferred Ideas (OUT OF SCOPE)

None — this is the final phase of v2.0
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| COMP-01 | InlineDecompiler recognizes comparison conditional patterns (if/else with numeric comparisons) in bytecode | visitMethod expansion + visitEnd sub-pattern for pure IF_ICMP*; sub-pattern for type-cmp + single-operand jump |
| COMP-02 | CodeGenerator produces correct Scala bodies for comparison conditional inline functions | generateComparisonConditional produces `if (self OP param) param else self` via string interpolation + `.parse[Term]` |
| COMP-03 | Generated comparison conditional methods compile cleanly via CompileTestHarness | Standard pipeline handles primitives correctly; Scala 3 `if` expression syntax used |
| COMP-04 | Method count increases by 100+ from comparison conditional decompilation | **RECALIBRATION REQUIRED** — bytecode analysis shows ~16 matches in kotlin-stdlib; delta gate must be set empirically |
| REG-01 | Zero compilation errors maintained across all 4 existing jars after v2.0 changes | visitMethod expansion is guarded so existing Delegation/ChainedCall patterns remain unaffected |
| REG-02 | All existing tests (108 plugin + 546 example) continue passing | Regression runs `sbt test` full suite across all subprojects |
</phase_requirements>

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| ASM (ObjectWeb) | 9.x (via `Opcodes.ASM9`) | JVM bytecode visitor | Already used throughout InlineDecompiler |
| Scala Meta | already in project | Term parsing for generated bodies | Used by all existing BodyPattern generators |
| munit | 1.0.3 | Test framework | Existing test infrastructure |

**No new dependencies required.** All changes are within existing InlineDecompiler.scala and CodeGenerator.scala.

## Architecture Patterns

### Exact Opcode Sequences to Recognize

**Pattern A — Pure IF_ICMP* (byte, short, int primitives):**
```
iload_0          // self (receiver)
iload_1          // param (e.g. minimumValue)
if_icmpge LABEL  // or if_icmple / if_icmplt / if_icmpgt / if_icmpeq / if_icmpne
iload_1          // fall-through: return param
goto END
LABEL: iload_0   // else: return self
END: ireturn
```
Real example — `coerceAtLeast(byte, byte)` (7 instructions, 0 invokes):
```
0: iload_0
1: iload_1
2: if_icmpge  9
5: iload_1
6: goto       10
9: iload_0
10: ireturn
```
Real example — `coerceAtMost(byte, byte)` (7 instructions, 0 invokes):
```
0: iload_0
1: iload_1
2: if_icmple  9
5: iload_1
6: goto       10
9: iload_0
10: ireturn
```

**Pattern C — Type-comparison instruction + single-operand branch (long, float, double):**
```
lload_0          // self
lload_2          // param (long takes 2 slots → slot 2)
lcmp             // or fcmpg/fcmpl/dcmpg/dcmpl
ifge LABEL       // or ifle / iflt / ifgt
lload_2          // fall-through: return param
goto END
LABEL: lload_0   // else: return self
END: lreturn
```
Real example — `coerceAtLeast(long, long)` (8 instructions, 0 invokes):
```
0: lload_0
1: lload_2
2: lcmp
3: ifge    10
6: lload_2
7: goto    11
10: lload_0
11: lreturn
```

**Pattern B — invokeinterface compareTo + single-operand branch (generic Comparable T):**
```
[invokestatic Intrinsics.checkNotNullParameter]  // skipped by visitMethodInsn
[invokestatic Intrinsics.checkNotNullParameter]  // skipped
aload_0; aload_1
invokeinterface Comparable.compareTo:(Object)I   // invokeCount=1
ifge LABEL       // or ifle
aload_1          // fall-through: return param
goto END
LABEL: aload_0   // return self
END: areturn
```
Real example — `coerceAtLeast(T, T)` (14 instructions, effective invokeCount=1):
```
13: aload_0
14: aload_1
15: invokeinterface java/lang/Comparable.compareTo:(Ljava/lang/Object;)I, 2
20: ifge    27
23: aload_1
24: goto    28
27: aload_0
28: areturn
```

### Opcode to Scala Operator Mapping

The JVM branch opcode indicates when to jump to the ELSE branch. To write the Scala condition for the IF branch (the "fail-through"), negate:

| IF_ICMP opcode | Taken when | Fall-through when | Scala condition (fall-through) |
|----------------|-----------|-------------------|-------------------------------|
| if_icmplt | a < b | a >= b | `a >= b` |
| if_icmpgt | a > b | a <= b | `a <= b` |
| if_icmple | a <= b | a > b | `a > b` |
| if_icmpge | a >= b | a < b | `a < b` |
| if_icmpeq | a == b | a != b | `a != b` |
| if_icmpne | a != b | a == b | `a == b` |

For single-operand branches after lcmp/fcmp/dcmp/compareTo (result is int, compared against 0):

| Single-operand opcode | Taken when result | Fall-through when result | Scala condition |
|----------------------|------------------|--------------------------|-----------------|
| ifge | >= 0 | < 0 | `self < param` (i.e. compareTo < 0) |
| ifle | <= 0 | > 0 | `self > param` (i.e. compareTo > 0) |
| iflt | < 0 | >= 0 | `self >= param` |
| ifgt | > 0 | <= 0 | `self <= param` |

### BodyPattern.ComparisonConditional Design

```scala
/** Binary comparison if/else: if (self OP param) param else self — or reversed */
case ComparisonConditional(
  opcode: Int,          // The branch opcode (IF_ICMPGE, IFGE, etc.)
  thenIsParam: Boolean, // true if fall-through branch returns the param (not self)
)
```

**Simplification:** For all real Kotlin stdlib coerce patterns, `thenIsParam = true` (the fall-through path is the param value, the else path is self). The planner may choose to hard-code this or track it via load-index observation.

### New Fields Required in InlineBodyVisitor

```scala
// Already present:
private var conditionalJumpOpcode: Int = -1  // tracks IFEQ/IFNE for ConditionalSelf

// NEW: track IF_ICMP* and single-operand comparison-after-type-cmp
private var comparisonJumpOpcode: Int = -1   // IF_ICMPLT/GT/LE/GE/EQ/NE or IFGE/IFLE/IFLT/IFGT
private var hasTypeCmp: Boolean = false       // lcmp/fcmpg/fcmpl/dcmpg/dcmpl seen
```

### visitMethod Filter Expansion

```scala
// BEFORE (current):
if (access & Opcodes.ACC_PRIVATE) != 0 && (access & Opcodes.ACC_STATIC) != 0 then
  val paramCount = AsmType.getArgumentTypes(descriptor).length
  InlineBodyVisitor(className, name, paramCount, results)
else null

// AFTER:
val isStaticFinal = (access & Opcodes.ACC_STATIC) != 0 && (access & Opcodes.ACC_FINAL) != 0
val isPrivateStatic = (access & Opcodes.ACC_PRIVATE) != 0 && (access & Opcodes.ACC_STATIC) != 0
if isStaticFinal || isPrivateStatic then
  val paramCount = AsmType.getArgumentTypes(descriptor).length
  InlineBodyVisitor(className, name, paramCount, results)
else null
```

**Risk:** This expands the set of visited methods to include public static final methods. The existing detection guards in `visitEnd` (isLambdaInvoke, !hasJumps for Delegation, etc.) ensure no existing patterns break. Only the new ComparisonConditional branch adds new detections from the public-static domain.

### visitJumpInsn Expansion

```scala
override def visitJumpInsn(opcode: Int, label: Label): Unit =
  hasJumps = true
  if opcode == Opcodes.IFEQ || opcode == Opcodes.IFNE then
    conditionalJumpOpcode = opcode  // existing: for ConditionalSelf
  // NEW: track comparison opcodes
  val isIfIcmp = opcode >= Opcodes.IF_ICMPEQ && opcode <= Opcodes.IF_ICMPLE
  val isSingleCmp = opcode == Opcodes.IFGE || opcode == Opcodes.IFLE ||
                    opcode == Opcodes.IFLT || opcode == Opcodes.IFGT
  if isIfIcmp || isSingleCmp then
    comparisonJumpOpcode = opcode
```

Note: `IF_ICMPEQ = 159`, `IF_ICMPLE = 164` in ASM Opcodes — the range covers all 6 IF_ICMP variants.

### visitInsn Addition

```scala
override def visitInsn(opcode: Int): Unit =
  if opcode == Opcodes.POP then hasPop = true
  if opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN then hasReturn = true
  else if opcode != Opcodes.POP && opcode != Opcodes.DUP then returnsSelf = false
  // NEW: track type comparison instructions
  if opcode == Opcodes.LCMP || opcode == Opcodes.FCMPG || opcode == Opcodes.FCMPL ||
     opcode == Opcodes.DCMPG || opcode == Opcodes.DCMPL then hasTypeCmp = true
  lastInsn = opcode
```

### visitEnd Detection Sub-pattern

```scala
// NEW detection branch — insert BEFORE the existing detected sequence:
// ComparisonConditional: no invoke (invokeCount==0), has comparison jump, simple binary branch
(
  invokeCount == 0 && (comparisonJumpOpcode != -1) && hasReturn && !hasNew && !hasLambdaInvoke,
  () => BodyPattern.ComparisonConditional(comparisonJumpOpcode, thenIsParam = true)
),
// ComparisonConditional with compareTo: exactly 1 non-intrinsic invoke (compareTo), comparison jump
(
  invokeCount == 1 && (comparisonJumpOpcode != -1) && hasReturn && !hasNew &&
    !isLambdaInvoke && invokeName == "compareTo",
  () => BodyPattern.ComparisonConditional(comparisonJumpOpcode, thenIsParam = true)
),
```

**Guard placement:** These branches must be listed BEFORE the existing Delegation branch in the `Seq(...)` in `visitEnd`, since Delegation requires `!hasJumps` (it won't match anyway, but ordering makes intent clear).

**visitEnd outer guard change:** The outer condition `if invokeCount >= 1 && hasReturn && invokeOwner.nonEmpty` must be relaxed to also process `invokeCount == 0` cases. Change to:
```scala
if hasReturn && (invokeCount >= 1 && invokeOwner.nonEmpty || invokeCount == 0 && hasJumps) then
```

### Body Generation

```scala
private def generateComparisonConditional(
  opcode: Int,
  thenIsParam: Boolean,
  fn: KotlinExtensionFunction,
): Option[Term] =
  // Only handle single-parameter functions (receiver + 1 param)
  if fn.parameters.size != 1 then return None

  val paramName = fn.parameters.head.name
  val op = opcodeToScalaOp(opcode)

  // The fall-through branch (thenIsParam=true) returns param when condition is true
  // Condition for returning param: the IF_ICMP opcode's fall-through condition
  // For if_icmpge (coerceAtLeast): fall-through when self < param → "if (self < param) param else self"
  val condStr = if thenIsParam then
    s"if (self $op $paramName) $paramName else self"
  else
    s"if (self $op $paramName) self else $paramName"

  condStr.parse[Term].toOption

private def opcodeToScalaOp(opcode: Int): String = opcode match
  case Opcodes.IF_ICMPLT => ">="   // taken when a<b → fall-through when a>=b
  case Opcodes.IF_ICMPGT => "<="   // taken when a>b → fall-through when a<=b
  case Opcodes.IF_ICMPLE => ">"    // taken when a<=b → fall-through when a>b
  case Opcodes.IF_ICMPGE => "<"    // taken when a>=b → fall-through when a<b
  case Opcodes.IF_ICMPEQ => "!="   // taken when a==b → fall-through when a!=b
  case Opcodes.IF_ICMPNE => "=="   // taken when a!=b → fall-through when a==b
  case Opcodes.IFGE      => "<"    // lcmp/compareTo result >= 0 → fall-through when < 0
  case Opcodes.IFLE      => ">"    // result <= 0 → fall-through when > 0
  case Opcodes.IFLT      => ">="   // result < 0 → fall-through when >= 0
  case Opcodes.IFGT      => "<="   // result > 0 → fall-through when <= 0
  case _                 => "<"    // safe default
```

**Verification:** `coerceAtLeast(byte)` uses `if_icmpge` → `opcodeToScalaOp(IF_ICMPGE) = "<"` → generates `if (self < minimumValue) minimumValue else self`. Correct.
`coerceAtMost(byte)` uses `if_icmple` → `opcodeToScalaOp(IF_ICMPLE) = ">"` → generates `if (self > maximumValue) maximumValue else self`. Correct.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Opcode constant values | Hard-coded integers | `Opcodes.IF_ICMPLT` etc. | ASM provides all constants; magic numbers break on ASM version changes |
| Body string parsing | Custom AST construction | `expr.parse[Term].toOption` | Existing pattern; scalameta handles edge cases |
| IF_ICMP range check | Manual comparison | `opcode >= IF_ICMPEQ && opcode <= IF_ICMPLE` | ASM opcodes are contiguous: IF_ICMPEQ=159...IF_ICMPLE=164 |

## Common Pitfalls

### Pitfall 1: visitEnd Outer Guard Blocks No-Invoke Methods
**What goes wrong:** `invokeCount == 0` cases fall through the current outer guard `invokeCount >= 1 && invokeOwner.nonEmpty` and are never inspected.
**Why it happens:** The guard was written assuming all useful inline functions make at least one call.
**How to avoid:** Expand outer guard to OR in the no-invoke comparison case: `(invokeCount == 0 && hasJumps && hasReturn)`.
**Warning signs:** Integration test shows 0 ComparisonConditional detections.

### Pitfall 2: visitMethod Only Visits Private Static
**What goes wrong:** `coerceAtLeast(byte, byte)` is `ACC_PUBLIC | ACC_STATIC | ACC_FINAL` — the current `ACC_PRIVATE` check skips it entirely.
**Why it happens:** Original design assumed @InlineOnly → private, but Kotlin 2.x stdlib changed some InlineOnly functions to public.
**How to avoid:** Change visitMethod filter from `ACC_PRIVATE` to `(ACC_STATIC && ACC_FINAL)` or combine with existing private check.
**Warning signs:** Scanning kotlin-stdlib produces 0 ComparisonConditional patterns despite bytecode showing them.

### Pitfall 3: Type-comparison Instructions Not Tracked
**What goes wrong:** `lcmp`/`fcmpg`/`dcmpg` etc. are emitted via `visitInsn`, not `visitJumpInsn`. The jump opcode (`ifge`, `ifle`) follows in a separate `visitJumpInsn` call. If only `visitJumpInsn` is checked, long/float/double variants are detected (because ifge/ifle fire) but may be ambiguous with other patterns.
**Why it happens:** The JVM uses separate compare + branch for long/float/double.
**How to avoid:** Track `hasTypeCmp = true` in `visitInsn` for `LCMP/FCMPG/FCMPL/DCMPG/DCMPL`. Use as an additional guard in Pattern C detection.
**Warning signs:** float/double coerce variants not detected, or incorrectly matched to other patterns.

### Pitfall 4: Opcode Direction is Inverted
**What goes wrong:** The IF_ICMP opcode describes when to JUMP to the else-branch, not the condition for the then-branch.
**Why it happens:** JVM branch semantics: `if_icmpge label` means "jump to label if a >= b" — so the fall-through (then) executes when a < b.
**How to avoid:** Use the mapping table in Architecture Patterns above. Always verify: `if_icmpge` → `<` → generates `if (self < param)`.
**Warning signs:** `coerceAtLeast` generates `if (self >= minimumValue) minimumValue else self` which is semantically inverted (produces wrong result).

### Pitfall 5: Generic T Pattern Has 2 Null-Check Invokes
**What goes wrong:** `T.coerceAtLeast(T)` has 2 Intrinsics.checkNotNullParameter calls before compareTo. The visitor skips Intrinsics calls (correct) but still has `invokeCount = 1` from compareTo.
**Why it happens:** `invokeCount` is only incremented for non-Intrinsics calls. The `invokeName` after visiting will be "compareTo" (the last non-intrinsics invoke seen).
**How to avoid:** The detection condition `invokeCount == 1 && invokeName == "compareTo"` correctly identifies this pattern. Verify with `invokeIsInterface = true`.
**Warning signs:** T variants not detected because of incorrect invokeCount assumption.

### Pitfall 6: coerceIn Has Complex Multi-Branch Body
**What goes wrong:** `coerceIn(byte, byte, byte)` has TWO comparison jumps + a NEW (StringBuilder) for the range validation error. It looks like ComparisonConditional but isn't.
**Why it happens:** The 3-param coerceIn validates min < max before the actual clamping.
**How to avoid:** The `!hasNew` guard excludes coerceIn correctly (it creates a StringBuilder for the error message). Also `paramCount == 2` check would exclude 3-param variants.
**Warning signs:** CompileTestHarness errors if coerceIn is accidentally matched.

### Pitfall 7: COMP-04 Count Expectation vs Reality
**What goes wrong:** COMP-04 says 100+ new methods; CONTEXT says 50+ floor. Actual bytecode shows ~16 matches in kotlin-stdlib.
**Why it happens:** Pre-research estimates were speculative. ChainedCall (Phase 9) had the same issue (300+ estimated → 73 actual).
**How to avoid:** Run the integration test FIRST with a low-ball delta threshold (10+), observe actual count, document recalibration.
**Warning signs:** Integration test fails with threshold > actual count; don't raise threshold without evidence.

## Code Examples

### InlineDecompiler Changes

```scala
// Source: direct bytecode analysis of kotlin-stdlib 2.2.10
// visitMethod expansion (in InlineMethodCollector)
override def visitMethod(access: Int, name: String, descriptor: String, signature: String, exceptions: Array[String])
  : MethodVisitor | Null =
  val isStaticFinal = (access & Opcodes.ACC_STATIC) != 0 && (access & Opcodes.ACC_FINAL) != 0
  val isPrivateStatic = (access & Opcodes.ACC_PRIVATE) != 0 && (access & Opcodes.ACC_STATIC) != 0
  if isStaticFinal || isPrivateStatic then
    val paramCount = AsmType.getArgumentTypes(descriptor).length
    InlineBodyVisitor(className, name, paramCount, results)
  else null
```

```scala
// In InlineBodyVisitor: new fields
private var comparisonJumpOpcode: Int = -1
private var hasTypeCmp: Boolean = false

// visitJumpInsn expansion
override def visitJumpInsn(opcode: Int, label: Label): Unit =
  hasJumps = true
  if opcode == Opcodes.IFEQ || opcode == Opcodes.IFNE then conditionalJumpOpcode = opcode
  val isIfIcmp = opcode >= Opcodes.IF_ICMPEQ && opcode <= Opcodes.IF_ICMPLE
  val isSingleBranch = opcode == Opcodes.IFGE || opcode == Opcodes.IFLE ||
                       opcode == Opcodes.IFLT || opcode == Opcodes.IFGT
  if isIfIcmp || isSingleBranch then comparisonJumpOpcode = opcode

// visitInsn expansion (add to existing)
if opcode == Opcodes.LCMP || opcode == Opcodes.FCMPG || opcode == Opcodes.FCMPL ||
   opcode == Opcodes.DCMPG || opcode == Opcodes.DCMPL then hasTypeCmp = true
```

```scala
// visitEnd outer guard change
if hasReturn && (invokeCount >= 1 && invokeOwner.nonEmpty || invokeCount == 0 && hasJumps) then
  // ... existing detection sequence, with new ComparisonConditional entries prepended
  val detected: Option[BodyPattern] = Seq(
    // NEW: Pure numeric comparison (IF_ICMP*, no invoke)
    (
      invokeCount == 0 && comparisonJumpOpcode != -1 && !hasNew && !hasLambdaInvoke,
      () => BodyPattern.ComparisonConditional(comparisonJumpOpcode, thenIsParam = true)
    ),
    // NEW: compareTo + single-operand branch (Comparable T)
    (
      invokeCount == 1 && comparisonJumpOpcode != -1 && !hasNew && !isLambdaInvoke &&
        invokeName == "compareTo",
      () => BodyPattern.ComparisonConditional(comparisonJumpOpcode, thenIsParam = true)
    ),
    // EXISTING patterns follow...
    (isLambdaInvoke && hasJumps, () => BodyPattern.ConditionalSelf(...)),
    // ...
  ).collectFirst { case (true, mkPattern) => mkPattern() }
```

### Generated Scala Bodies (Expected Output)

```scala
// Byte.coerceAtLeast(minimumValue: Byte): Byte
// Source: kotlin/ranges/RangesKt___RangesKt, if_icmpge opcode
if (self < minimumValue) minimumValue else self

// Byte.coerceAtMost(maximumValue: Byte): Byte
// Source: kotlin/ranges/RangesKt___RangesKt, if_icmple opcode
if (self > maximumValue) maximumValue else self

// Long.coerceAtLeast(minimumValue: Long): Long
// Source: kotlin/ranges/RangesKt___RangesKt, lcmp + ifge opcode
if (self < minimumValue) minimumValue else self

// T.coerceAtLeast(minimumValue: T): T
// Source: kotlin/ranges/RangesKt___RangesKt, compareTo + ifge opcode
if (self < minimumValue) minimumValue else self

// T.maxOf(other: T): T (in ComparisonsKt___ComparisonsJvmKt)
// Source: compareTo + iflt opcode  
if (self >= other) self else other
```

### Integration Test Pattern (mirror of ChainedCallIntegrationTest)

```scala
// Source: plugin/src/test/scala/kotlininterop/ChainedCallIntegrationTest.scala (blueprint)
class ComparisonConditionalIntegrationTest extends munit.FunSuite:

  test("decompileJar detects ComparisonConditional patterns in kotlin-stdlib"):
    val inlineBodies = InlineDecompiler.decompileJar(TestUtils.kotlinStdlibJar)
    val compCond = inlineBodies.filter:
      case (_, _: InlineDecompiler.BodyPattern.ComparisonConditional) => true
      case _ => false
    println(s"ComparisonConditional patterns detected: ${compCond.size}")
    assert(compCond.size >= 10, s"Expected at least 10, found ${compCond.size}")

  test("comparison conditional decompilation increases verified inline count"):
    // delta >= N where N is calibrated from first run
    val delta = verifiedInline.size - verifiedInlineNoComp.size
    assert(delta >= 10, s"Expected delta >= 10, actual: $delta")
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Only private static methods visited | Also visit public static final | Phase 10 (new) | Unlocks coerceAtLeast/coerceAtMost and similar stdlib functions |
| hasJumps=true → no match | hasJumps=true allowed for ComparisonConditional | Phase 10 (new) | 16+ new methods decompiled |
| IFEQ/IFNE tracked only | All IF_ICMP* and single-operand branches tracked | Phase 10 (new) | Detection of comparison branches, not just null/boolean checks |

**Deprecated/outdated:**
- The assumption "all @InlineOnly functions are private static" is FALSE in Kotlin 2.x stdlib — some are public static final

## Open Questions

1. **Actual method count delta**
   - What we know: Bytecode analysis shows ~16 in kotlin-stdlib
   - What's unclear: How many pass through CodeGenerator's type filters and actually generate valid bodies
   - Recommendation: Run integration test with 10+ threshold; observe and document actual count

2. **thenIsParam invariant**
   - What we know: All observed coerce patterns have thenIsParam=true (fall-through returns param)
   - What's unclear: Whether any stdlib comparison conditionals return self in the fall-through
   - Recommendation: Implement thenIsParam=true only; add thenIsParam=false as fallback if tests reveal inverted patterns

3. **IFLT/IFGT standalone (comparisons against zero) in non-compareTo contexts**
   - What we know: IFGE/IFLE after compareTo is documented above
   - What's unclear: Whether IFLT/IFGT (against zero, no preceding type-cmp instruction) appear in any useful inline extension function
   - Recommendation: Include in visitJumpInsn tracking as Claude's Discretion allows; guard with `hasTypeCmp || invokeName == "compareTo"` in visitEnd detection

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | munit 1.0.3 |
| Config file | build.sbt (shared across all subprojects) |
| Quick run command | `sbt "plugin/testOnly *ComparisonConditional*"` |
| Full suite command | `sbt test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| COMP-01 | InlineDecompiler detects ComparisonConditional in stdlib | unit/integration | `sbt "plugin/testOnly *ComparisonConditionalIntegration*"` | ❌ Wave 0 |
| COMP-02 | generateBody for ComparisonConditional produces valid Term | unit | `sbt "plugin/testOnly *ComparisonConditionalIntegration*"` | ❌ Wave 0 |
| COMP-03 | Generated methods compile via CompileTestHarness | integration | `sbt "plugin/testOnly *CompileTestHarness*"` | ✅ existing |
| COMP-04 | Delta >= N verified inline methods (calibrated N) | integration | `sbt "plugin/testOnly *ComparisonConditionalIntegration*"` | ❌ Wave 0 |
| REG-01 | Zero compilation errors across all 4 jars | integration | `sbt "example/compile"` | ✅ existing |
| REG-02 | All 108 plugin + 546 example tests pass | regression | `sbt test` | ✅ existing |

### Sampling Rate
- **Per task commit:** `sbt "plugin/testOnly *ComparisonConditionalIntegration*"`
- **Per wave merge:** `sbt test`
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `plugin/src/test/scala/kotlininterop/ComparisonConditionalIntegrationTest.scala` — covers COMP-01, COMP-02, COMP-04
- [ ] No new fixtures needed (uses TestUtils.kotlinStdlibJar, already exists)

## Sources

### Primary (HIGH confidence)
- Direct bytecode analysis — `javap -p -c kotlin/ranges/RangesKt___RangesKt.class` from kotlin-stdlib 2.2.10
- `plugin/src/main/scala/kotlininterop/InlineDecompiler.scala` — full source read, all fields and detection logic verified
- `plugin/src/test/scala/kotlininterop/ChainedCallIntegrationTest.scala` — blueprint for integration test structure
- ASM Opcodes constants (IF_ICMPEQ=159 through IF_ICMPLE=164) — verified from ASM 9 API

### Secondary (MEDIUM confidence)
- Kotlin stdlib 2.0.0 jar comparison — confirmed `coerceAtLeast(byte)` is public static final in both 2.0 and 2.2
- `javap -verbose` annotation inspection — confirmed no @InlineOnly on coerce methods in 2.x

### Tertiary (LOW confidence)
- Method count estimate of ~16 — based on bytecode analysis of 2.2.10; actual pipeline output (CodeGenerator filters, type compatibility) may differ by ±20%

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new deps, all existing infrastructure reused
- Architecture (opcode mechanics): HIGH — verified against actual bytecode with javap
- Opcode → Scala operator mapping: HIGH — verified by tracing coerceAtLeast/coerceAtMost semantics
- visitMethod expansion design: HIGH — root cause (public vs private) confirmed empirically
- Method count (16 target): MEDIUM — based on bytecode scan; CodeGenerator filtering may change actual delta
- Pitfalls: HIGH — all confirmed by code reading and bytecode tracing

**Research date:** 2026-04-10
**Valid until:** 2026-05-10 (kotlin-stdlib 2.2.x is stable; these patterns are fundamental JVM bytecode)
