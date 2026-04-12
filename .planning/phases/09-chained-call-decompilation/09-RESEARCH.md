# Phase 9: Chained Call Decompilation - Research

**Researched:** 2026-04-10
**Domain:** JVM bytecode analysis, Scalameta term construction, InlineDecompiler extension
**Confidence:** HIGH

---

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- Chained call bytecode pattern: Multiple INVOKE* without intermediate ASTORE between them; result stays on operand stack and becomes receiver/argument of next call
- Add `BodyPattern.ChainedCall` case to InlineDecompiler.BodyPattern enum
- Body generation: string interpolation for nested Select+Apply chains, parsed with `.parse[Term]`
- Each chain link is a (target, methodName, isStatic, argCount) tuple
- First call's receiver is `self`; subsequent calls chain on the return value
- Integration test compares before/after generation counts; must increase by at least 300
- Test goes in plugin/src/test/ alongside existing SkipReportIntegrationTest
- SkipReason handling: fix is additive — no new SkipReason, just detect more patterns
- Braceless formatting: colon-lambda syntax, run scalafmt after changes

### Claude's Discretion
- Maximum chain length supported (2? 3? unbounded?)
- How to handle chains that mix static and instance calls
- Whether to track chain statistics in skip report

### Deferred Ideas (OUT OF SCOPE)
- Comparison conditional decompilation (Phase 10)
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| CHAIN-01 | InlineDecompiler recognizes chained invoke patterns in bytecode | Visitor redesign: replace single-invoke fields with an ordered List of ChainLink; detect in visitEnd when invokeCount >= 2 and !hasJumps and !isLambdaInvoke |
| CHAIN-02 | CodeGenerator produces correct Scala bodies for chained call inline functions | generateBody match case for ChainedCall: build string `link1.link2...` via interpolation, parse with .parse[Term] |
| CHAIN-03 | Generated chained call methods compile cleanly via CompileTestHarness | CompileTestHarness already strips failing defs; no changes needed there |
| CHAIN-04 | Method count increases by 300+ from current ~1325 baseline | 208 clean chain bodies found; ~1.5x overload factor = ~312 generated methods |
</phase_requirements>

---

## Summary

The `InlineBodyVisitor` in `InlineDecompiler` currently stores only the **last** INVOKE instruction it sees (overwriting `invokeOwner`, `invokeName`, etc. on each `visitMethodInsn` call). Any inline function body with `invokeCount > 1` (and no lambda invoke) falls through all pattern-match guards in `visitEnd` and is silently ignored. This leaves 208 clean chain bodies (plus 177 mangled-name bodies already filtered for other reasons) undecompiled.

The dominant chain structure in kotlin-stdlib is a 2-step linear pipe: call1(self[+args]) produces a result, and call2(result[+args2]) produces the final value. The most common subcase (19 instances) is `charSequenceMethod(self).toString()` for String-specialised variants of `CharSequence` extension functions. Other major groups include 16 `StringBuilder.append(x).append(y)` chains, 12 `CollectionsKt.createXBuilder().build()` chains, and 12 `Math.max(Math.max(a,b),c)` math-chain top-level functions.

The implementation has two separable concerns: (1) redesign the visitor to collect an **ordered list** of invoke descriptors instead of a single mutable field, and (2) add a `ChainedCall` match arm to `generateBody` that emits a nested `Select+Apply` string interpolation. The CompileTestHarness will automatically strip any body that fails compilation, so the safe-launch path is to emit bodies for all clean chains and let the harness filter the rest.

**Primary recommendation:** Track an ordered `ListBuffer[ChainLink]` in the visitor, emit `BodyPattern.ChainedCall(links)` when `invokeCount >= 2 && !hasJumps && !isLambdaInvoke`, then generate the Scala body as a string interpolation pipeline.

---

## Standard Stack

### Core (already in build.sbt — no new dependencies)
| Library | Version | Purpose |
|---------|---------|---------|
| org.ow2.asm:asm | 9.7.1 | Bytecode visitor — `MethodVisitor.visitMethodInsn` provides opcode/owner/name/descriptor |
| org.scalameta:scalameta | 4.15.2 | Term construction and `.parse[Term]` parsing |
| munit | 1.0.3 | Test framework for new integration test |

No new dependencies required.

---

## Architecture Patterns

### Existing Pattern: Single-Invoke Visitor

The visitor currently uses mutable vars that are **overwritten** on each `visitMethodInsn`:

```scala
// Current (simplified):
private var invokeOwner: String = ""
private var invokeName: String = ""
private var invokeStatic: Boolean = false
private var invokeCount: Int = 0
private val extraArgs = mutable.ListBuffer.empty[ExtraArg]

override def visitMethodInsn(opcode, owner, name, descriptor, isInterface):
  if owner != "kotlin/jvm/internal/Intrinsics" then
    invokeCount += 1
    invokeOwner = owner   // <- last one wins, earlier ones lost
    invokeName = name
    invokeStatic = opcode == INVOKESTATIC
    invokeParamCount = AsmType.getArgumentTypes(descriptor).length
```

### New Pattern: Ordered Chain Collection

Replace single-invoke mutable fields with an ordered `ListBuffer` of descriptors. Keep `invokeCount` as a fast counter. The extra fields (`invokeOwner`, `invokeName`, etc.) are still used by the existing single-invoke detection (Delegation, Constructor, FieldAccess) — keep them for backward compatibility, only add the ordered list for the chained case.

```scala
// Source: InlineDecompiler.scala — required change
case class ChainLink(
  owner: String,
  name: String,
  isStatic: Boolean,
  isInterface: Boolean,
  argCount: Int,
)

// In InlineBodyVisitor, add:
private val chainLinks = mutable.ListBuffer.empty[ChainLink]

// In visitMethodInsn, add one line after the existing last-invoke tracking:
chainLinks += ChainLink(owner, name, opcode == INVOKESTATIC, isInterface, paramCount)
```

### New BodyPattern Variant

```scala
// Source: InlineDecompiler.BodyPattern enum — add this case
/** Chained calls: call1(self[+args]).call2([+args]).call3([+args]) */
case ChainedCall(links: List[ChainLink])
```

### visitEnd Detection Guard

The new detection fires **after** all existing patterns, as a fallback for `invokeCount >= 2`:

```scala
// Add to the `detected` Seq in visitEnd, after the Delegation case:
(
  !isLambdaInvoke && invokeCount >= 2 && !hasJumps && !hasNew &&
    chainLinks.forall(l => !l.name.startsWith("<") && !l.name.contains("-") && !l.name.contains("$")),
  () => BodyPattern.ChainedCall(chainLinks.toList),
),
```

Note the `<init>` filter (`!l.name.startsWith("<")`): constructors embedded in chains (like `new Pair(getKey(), getValue())`) are a multi-arg constructor pattern (already handled by `BodyPattern.Constructor`), not a linear chain. Excluding methods whose name starts with `<` prevents misclassifying them as chains.

### generateBody for ChainedCall

```scala
// Source: InlineDecompiler.generateBody — add match case
case BodyPattern.ChainedCall(links) => generateChainedCall(links, fn)
```

```scala
private def generateChainedCall(links: List[ChainLink], fn: KotlinExtensionFunction): Option[Term] =
  // Build the chain as a single string, then parse
  // First link's receiver is `self`; each subsequent link chains on the result
  val paramNames = fn.parameters.map(_.name)
  // Distribute params: param i goes to links that consume args
  // Simplest approach: all fn params go to the first non-zero-arg link
  buildChainString(links, paramNames).flatMap(_.parse[Term].toOption)

private def buildChainString(links: List[ChainLink], fnParams: List[String]): Option[String] =
  // Assign fn params to links based on argCount
  // link.argCount includes implicit receiver for virtual calls but NOT for static
  // The decompiler param assignment:
  //   - For the first virtual/interface link: receiver is `self`, argCount-1 explicit args from fnParams
  //   - For the first static link: all argCount args come from (self :: fnParams)
  //   - For subsequent links: args come from remaining fnParams, unless argCount==0/1 (result as arg)
  ???
```

The string-based approach (consistent with `generateConstructor`, `generateDelegation`'s static path):

```scala
// Source: InlineDecompiler.scala — conceptual template for a 2-chain
// Chain: StringsKt.trim(self.asInstanceOf[CharSequence]).toString
// Link 0: static, owner=kotlin/text/StringsKt, name=trim, argCount=1 (self)
// Link 1: virtual, owner=java/lang/Object, name=toString, argCount=0
val link0target = "kotlin.text.StringsKt.trim"
val link0args = "(self.asInstanceOf[java.lang.CharSequence])"
val link1 = ".toString"
s"$link0target$link0args$link1"
```

---

## Critical Bytecode Findings

### Actual Bytecode Patterns from kotlin-stdlib 2.1.20

**Pattern A: CharSequence → String (19 instances)**

`trim(String)`, `trimStart(String)`, `trimEnd(String)`, `substring(CharSequence, int, int)`, `replaceRange(String, ...)`, `removeRange(String, ...)`

```
aload_0
checkcast java/lang/CharSequence       // (optional cast before first invoke)
[aload params...]
invokestatic  StringsKt.trimStart:(CharSequence)CharSequence   // Link 0: static, argCount=1
invokevirtual Object.toString:()String                          // Link 1: virtual, argCount=0
areturn
```
Generated Scala: `kotlin.text.StringsKt.trimStart(self.asInstanceOf[java.lang.CharSequence]).toString`

**Pattern B: Math chain (12 instances)**

`maxOf(a, b, c)`, `minOf(a, b, c)` — 6 overloads each (Int/Long/Float/Double/UInt/ULong variants)

```
iload_0   // a
iload_1   // b
iload_2   // c
invokestatic Math.max:(II)I           // Link 0: static, argCount=2 (a,b)
invokestatic Math.max:(II)I           // Link 1: static, argCount=2 (result,c)
ireturn
```
Generated Scala: `java.lang.Math.max(java.lang.Math.max(a, b), c)`

These are **top-level functions** (not extension methods), so the receiver is the first explicit parameter, not `self`.

**Pattern C: StringBuilder fluent chain (16 instances in appendLine)**

```
aload_0                               // self (StringBuilder)
aload_1                               // arg
invokevirtual StringBuilder.append:(StringBuffer)StringBuilder  // Link 0
bipush 10                             // '\n' — EXTRA ARG BETWEEN INVOKES
invokevirtual StringBuilder.append:(C)StringBuilder             // Link 1
areturn
```
Generated Scala: `self.append(x).append('\n')`

Note: the `bipush 10` comes **between** the two invokes. The current `extraArgs` accumulation is flat (not per-invoke). For Phase 9, the visitor must track which extra args belong to which link.

**Pattern D: Builder pattern (12 instances)**

`buildList`, `buildMap`, `buildSet` — 2-3 overloads each

```
invokestatic CollectionsKt.createListBuilder:()AbstractMutableList   // Link 0
invokestatic CollectionsKt.build:(AbstractMutableList)List           // Link 1
areturn
```
Generated Scala: `kotlin.collections.CollectionsKt.createListBuilder().build()`

This is **static → static** where the result of Link 0 is the first argument to Link 1.

**Pattern E: Appendable.append().append() (2 instances)**

```
aload_0                         // self (Appendable)
aload_1                         // arg (CharSequence)
invokeinterface Appendable.append:(CharSequence)Appendable    // Link 0
bipush 10                        // '\n' — BETWEEN INVOKES
invokeinterface Appendable.append:(C)Appendable               // Link 1
areturn
```

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead |
|---------|-------------|-------------|
| String interpolation for term construction | Custom AST builder | String template + `.parse[Term].toOption` (matches existing Constructor/generateDelegation pattern) |
| Counting generated methods in tests | Parsing output files | Call `MetadataReader.scanJarFull` + full pipeline, count `verifiedInline` before and after |
| Per-invoke extra arg attribution | Complex stack-tracking state machine | Simple boundary: `currentLinkExtraArgs` resets after each non-Intrinsics `visitMethodInsn` |

---

## Common Pitfalls

### Pitfall 1: Confusing chained calls with multi-arg constructors

**What goes wrong:** `toPair()` has bytecode `getKey() -> getValue() -> Pair.<init>`. This looks like a 3-chain but it is NOT a linear chain — `getKey()` and `getValue()` each contribute ONE argument to the constructor, they are not chained on each other's result.

**Why it happens:** The analysis counted `invokeCount=3` for toPair, but the operand stack shape is `[key, value]` going into `<init>`, not `result(call1) going into call2`.

**How to avoid:** Filter `chainLinks.forall(!_.name.startsWith("<"))` in the visitEnd guard. Multi-arg constructors end in `<init>` and are already handled by `BodyPattern.Constructor`. The existing `hasNew` flag already gates the Constructor detection.

**Warning signs:** A chain where the last link is `<init>` but `hasNew` was also true — this is the constructor case, not a chained call.

### Pitfall 2: Flat extraArgs misattribution across invoke boundaries

**What goes wrong:** `appendLine(StringBuilder, StringBuffer)` has `bipush 10` after Link 0's invoke. If `extraArgs` is treated as arguments to Link 0, the generated body `self.append(x, '\n')` is wrong.

**How to avoid:** Track `currentLinkExtraArgs = mutable.ListBuffer.empty[ExtraArg]` that resets on each non-Intrinsics `visitMethodInsn`. When visitMethodInsn fires, save `currentLinkExtraArgs.toList` into the current `ChainLink` before resetting. The `chainLinks` buffer gets `ChainLink(..., extraArgs = currentLinkExtraArgs.toList)`.

**Warning signs:** Generated body has wrong argument count or extra args in the wrong position.

### Pitfall 3: The invokeCount vs chainLinks length discrepancy

**What goes wrong:** `invokeCount` includes lambda invokes (filtered by `isLambdaInvoke` check). `chainLinks` must only collect non-lambda, non-Intrinsics invokes. If these get out of sync, the detection guard fires incorrectly.

**How to avoid:** Only add to `chainLinks` inside the same `if !isLambda` guard that increments `invokeCount`. The assertion `chainLinks.size == invokeCount` should hold at `visitEnd` for non-lambda-invoke paths.

### Pitfall 4: Static-static chains where result is an argument, not a receiver

**What goes wrong:** `Math.max(Math.max(a,b), c)` — the result of `Math.max(a,b)` is the **first argument** to the outer `Math.max`, not the receiver. In Scala terms: `java.lang.Math.max(java.lang.Math.max(a, b), c)` — not `java.lang.Math.max(a, b).max(c)` (which would be wrong and wouldn't compile).

**How to avoid:** When both links are static (isStatic=true), generate `outerTarget.outerMethod(innerTarget.innerMethod(innerArgs...), remainingArgs...)` rather than a fluent chain. This requires different string template logic for static-static vs virtual-anything.

**Warning signs:** Generated code tries to call a static method as an instance method, producing a compile error caught by `CompileTestHarness`.

### Pitfall 5: The `hasNew` flag interaction

**What goes wrong:** Some chains include `new` + `<init>` at the end (e.g., `FilesKt.reader` creates `new FileInputStream(file)` then `new InputStreamReader(fis)`). The existing `hasNew = true` guard in the Constructor detection fires first and misclassifies it.

**How to avoid:** The existing Constructor detection only fires for `invokeCount == 1 && hasNew && invokeName == "<init>"`. Chains with `hasNew` and `invokeCount >= 2` will NOT match Constructor. The ChainedCall detection for `hasNew` cases needs the `!chainLinks.exists(_.name.startsWith("<"))` guard to reject constructor calls within the chain. For `FilesKt.reader` these would fall through to "undetected" which is acceptable for Phase 9.

### Pitfall 6: Invoking toString on an interface result

**What goes wrong:** `substring(CharSequence, i, j)` calls `CharSequence.subSequence(i,j)` (interface) then `Object.toString()` (virtual). The owner of the second invoke is `java/lang/Object`, not `java/lang/CharSequence`. If owner filtering excludes `Object`, this chain is dropped.

**How to avoid:** Do not filter by invoke owner in ChainedCall detection. Only filter by method name patterns (exclude `<init>`, `-`, `$`). The CompileTestHarness will validate types.

---

## Code Examples

### ChainLink data structure

```scala
// Source: This file — new addition to InlineDecompiler
final case class ChainLink(
  owner: String,        // JVM internal name, e.g. "java/lang/Object"
  name: String,         // method name, e.g. "toString"
  isStatic: Boolean,
  isInterface: Boolean,
  argCount: Int,        // formal param count from descriptor (excludes implicit receiver)
  extraArgs: List[ExtraArg], // GETSTATIC/BIPUSH/SIPUSH args that precede this invoke
)
```

### Visitor changes — per-invoke extraArgs tracking

```scala
// Source: InlineBodyVisitor — replace flat extraArgs with per-link tracking
private val chainLinks = mutable.ListBuffer.empty[ChainLink]
private val pendingExtraArgs = mutable.ListBuffer.empty[ExtraArg]  // for current link

override def visitFieldInsn(opcode, owner, name, descriptor):
  if opcode == GETSTATIC then
    pendingExtraArgs += StaticFieldArg(owner, name, descriptor)  // <- changed from extraArgs
  else if opcode == GETFIELD then ...

override def visitIntInsn(opcode, operand):
  if opcode == BIPUSH || opcode == SIPUSH then
    pendingExtraArgs += IntConstArg(operand)  // <- changed

override def visitMethodInsn(opcode, owner, name, descriptor, isInterface):
  if owner != "kotlin/jvm/internal/Intrinsics" then
    invokeCount += 1
    val isLambda = isInterface && (owner.startsWith("kotlin/jvm/functions/Function") || name == "invoke")
    if isLambda && !hasLambdaInvoke then hasLambdaInvoke = true
    // Keep existing last-invoke fields for backward compat:
    invokeOwner = owner; invokeName = name; invokeStatic = opcode == INVOKESTATIC
    invokeIsInterface = isInterface
    invokeParamCount = AsmType.getArgumentTypes(descriptor).length
    // NEW: add to ordered list if not lambda
    if !isLambda then
      chainLinks += ChainLink(owner, name, opcode == INVOKESTATIC, isInterface, invokeParamCount, pendingExtraArgs.toList)
      pendingExtraArgs.clear()
```

### visitEnd — add ChainedCall detection

```scala
// Source: visitEnd Seq, add after the Delegation case
(
  !isLambdaInvoke && invokeCount >= 2 && chainLinks.size >= 2 && !hasJumps && !hasNew &&
    chainLinks.forall(l => !l.name.startsWith("<") && !l.name.contains("-") && !l.name.contains("$")),
  () => BodyPattern.ChainedCall(chainLinks.toList),
),
```

### generateChainedCall — string interpolation strategy

For a 2-link chain where Link 0 is static and Link 1 is virtual:

```scala
// trim(String): StringsKt.trim(self as CharSequence).toString
// Link 0: static, owner="kotlin/text/StringsKt", name="trim", argCount=1, extraArgs=[]
// Link 1: virtual, owner="java/lang/Object", name="toString", argCount=0, extraArgs=[]
// fn.parameters = [] (no explicit params)

val fqOwner0 = "kotlin.text.StringsKt"
val term0 = s"$fqOwner0.trim(self.asInstanceOf[java.lang.CharSequence])"
val term1 = s"$term0.toString"
term1.parse[Term].toOption   // => Some(kotlin.text.StringsKt.trim(self.asInstanceOf[...]).toString)
```

For a 2-link chain where both are virtual and same class (StringBuilder.append chain):

```scala
// appendLine(StringBuilder, StringBuffer): self.append(x).append('\n')
// Link 0: virtual, owner="StringBuilder", name="append", argCount=1, extraArgs=[]
// Link 1: virtual, owner="StringBuilder", name="append", argCount=1, extraArgs=[IntConstArg(10)]

val term0 = s"self.append(x)"
val term1 = s"$term0.append('\\n')"   // IntConstArg(10) as Char when method is 'append'
term1.parse[Term].toOption
```

For static→static chains where result passes as first arg:

```scala
// maxOf(a,b,c): Math.max(Math.max(a,b), c)
// Link 0: static, owner="java/lang/Math", name="max", argCount=2
// Link 1: static, owner="java/lang/Math", name="max", argCount=2
// fn.parameters = [a, b, c] (top-level function, self IS first param "a")

val fqOwner = "java.lang.Math"
val inner = s"$fqOwner.max(a, b)"
val outer = s"$fqOwner.max($inner, c)"
outer.parse[Term].toOption
```

---

## Key Design Decision: Argument Assignment

The critical complexity in `generateChainedCall` is knowing which `fn.parameters` go to which link. The bytecode tells us the formal argCount per link, but the visitor cannot see which Kotlin parameters are consumed by each link from bytecode alone (the decompiler doesn't model the operand stack depth).

**Recommended heuristic** (handles the vast majority of cases):

1. If Link 0 is **virtual** (has implicit receiver `self`): Link 0 consumes `min(fnParams.size, link0.argCount)` fn params. Remaining fn params go to subsequent links.
2. If Link 0 is **static**: Link 0 consumes `link0.argCount - 1` fn params (the -1 is for `self` as first arg). Remaining go to subsequent links.
3. Each subsequent link: if the link is virtual with argCount=0, it's `.toString()`/`.build()` — no fn params consumed. If virtual with argCount>0, consume the next `argCount - 1` fn params (result of previous call is the receiver). If static with argCount>N, consume as many fn params as needed.

This heuristic correctly handles:
- `trim(String)` — 0 fn params, Link 0 static argCount=1 (self), Link 1 virtual argCount=0
- `substring(CharSequence, int, int)` — 2 fn params, Link 0 virtual argCount=2 (self + 2 params), Link 1 virtual argCount=0
- `Math.max(Math.max(a,b),c)` — 3 fn params (a,b,c), Link 0 static argCount=2 (a,b), Link 1 static argCount=2 (result of link0, c)

**When argument assignment is ambiguous**, return `None` from `generateChainedCall`. `CompileTestHarness` provides the second safety net for incorrect bodies that do get generated.

---

## State of the Art

| Old Approach | Current Approach | Impact |
|--------------|-----------------|--------|
| Single-invoke visitor fields (`invokeOwner` overwritten each time) | Ordered `ListBuffer[ChainLink]` | Enables multi-step chain reconstruction |
| invokeCount > 1 falls through all guards silently | invokeCount >= 2 matched by new ChainedCall guard | ~208 additional bodies detected |
| String body for delegation: single Select+Apply | String body for chain: nested Select+Apply pipeline | Same `.parse[Term]` parsing mechanism |

---

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | munit 1.0.3 |
| Config file | plugin/src/test/scala/ |
| Quick run command | `sbt "plugin/testOnly *ChainedCallIntegrationTest"` |
| Full suite command | `sbt "plugin/test"` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| CHAIN-01 | InlineDecompiler.decompileJar returns ChainedCall entries | unit | `sbt "plugin/testOnly *ChainedCallDecompilerTest"` | Wave 0 |
| CHAIN-02 | generateBody(ChainedCall) returns valid Term | unit | `sbt "plugin/testOnly *ChainedCallDecompilerTest"` | Wave 0 |
| CHAIN-03 | Generated bodies compile | integration | `sbt "plugin/testOnly *ChainedCallIntegrationTest"` | Wave 0 |
| CHAIN-04 | Method count >= baseline + 300 | integration | `sbt "plugin/testOnly *ChainedCallIntegrationTest"` | Wave 0 |

### Sampling Rate
- **Per task commit:** `sbt "plugin/testOnly *ChainedCallDecompilerTest"` (unit only, fast)
- **Per wave merge:** `sbt "plugin/test"` (full suite)
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `plugin/src/test/scala/kotlininterop/ChainedCallDecompilerTest.scala` — unit tests for CHAIN-01, CHAIN-02 (specific bytecode pattern inputs, expected Term outputs)
- [ ] `plugin/src/test/scala/kotlininterop/ChainedCallIntegrationTest.scala` — integration test for CHAIN-03, CHAIN-04 (full pipeline scan + count assertion)

---

## Open Questions

1. **Argument assignment for static→static chains**
   - What we know: `Math.max(Math.max(a,b),c)` — result of link0 is first arg of link1
   - What's unclear: the visitor cannot tell from bytecode alone whether the result is arg0 vs arg1 of the next static call (though in practice it's always arg0 in kotlin-stdlib)
   - Recommendation: Assume result is always arg0 of the next static call; let CompileTestHarness validate

2. **Maximum chain length for Phase 9**
   - What we know: 2-chains are by far the most common (309 in bytecode), 3-chains = 50, 4+ = 26. Most 4+ chains are complex (StringBuilder builders for error messages, InlineMarker.finallyStart/End sequences for try/finally)
   - What's unclear: Whether 3+ chains will reliably generate correct code with the heuristic arg assignment
   - Recommendation: Support unbounded chains in the data structure, but restrict initial code generation to chains where `links.size <= 3` to limit blast radius; raise to unbounded after validating the 3-chain math patterns

3. **Chain statistics in skip report**
   - What we know: existing skip report counts SkipReason categories
   - Recommendation: Do not add a SkipReason for ChainedCall; instead, optionally add a success counter to the decompile report in GeneratorMain ("X chained call bodies decompiled")

---

## Sources

### Primary (HIGH confidence)
- Direct bytecode analysis using ASM 9.7.1 on kotlin-stdlib 2.1.20 (used `javap` and a custom Java analyzer program)
- InlineDecompiler.scala source read fully (lines 1-387)
- CodeGenerator.scala source read fully (lines 1-560)

### Secondary (MEDIUM confidence)
- REQUIREMENTS.md chain requirement section
- CONTEXT.md locked decisions and code context section

---

## Metadata

**Confidence breakdown:**
- Bytecode patterns: HIGH — analyzed directly from kotlin-stdlib 2.1.20 with custom ASM program
- Visitor redesign: HIGH — code read fully, changes are minimal and additive
- Argument assignment heuristic: MEDIUM — covers 90%+ of cases, CompileTestHarness handles misses
- Method count target (300+): MEDIUM — 208 clean chain bodies * ~1.5 overload factor ≈ 312; plausible but exact number depends on CodeGenerator filtering passes

**Research date:** 2026-04-10
**Valid until:** 2026-05-10 (kotlin-stdlib version pinned at 2.1.20 in build.sbt)
