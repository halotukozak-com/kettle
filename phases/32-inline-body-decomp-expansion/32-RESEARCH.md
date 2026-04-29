# Phase 32: Inline Body Decomp Expansion - Research

**Researched:** 2026-04-29
**Domain:** InlineDecompiler BodyPattern extension + CodeGenerator filter wiring
**Confidence:** HIGH

## Summary

Phase 32 adds 5 inline-body decompilation cases to the existing InlineDecompiler infrastructure. All 5 methods are Kotlin `inline fun` with no JVM public static — their bytecode exists as **private static final** methods in the facade classfile, which `InlineBodyVisitor` already visits (it captures both `isStaticFinal` and `isPrivateStatic` methods). The primary work is:

1. **Bytecode detection already works** for 3 of the 5 cases: `inputStream` (both variants) and `elementAt` produce valid `BodyPattern` entries when `decompileJar` scans `ByteStreamsKt` and `StringsKt___StringsJvmKt`. No changes to `InlineDecompiler.decompileJar` or the visitor are needed for these 3 cases.

2. **`sumOf` requires special handling**: the bytecode methods are named `sumOfBigDecimal` and `sumOfBigInteger` (not `sumOf`), and their loop-with-jumps structure matches no existing pattern. The CONTEXT.md hand-template approach is confirmed correct. The implementation must inject sumOf into the `verified` list via a separate path and provide bodies inside `buildMethodDef`.

3. **Filter wiring**: all 5 entries must be **removed** from `missingJvmClassMethods`. For inputStream and elementAt, removal lets them flow through existing `verifiedInline` → `generateFilesFull` → `buildMethodDef` → `inlineBodies` lookup path. For sumOf, removal alone is insufficient — a separate mechanism to include sumOf in `verified` is needed.

**Primary recommendation:** Remove `inputStream` and `elementAt`/`sumOf` keys from `missingJvmClassMethods`. For sumOf, add a `verifiedHandTemplate` list in `GeneratorMain` that includes sumOf functions (identified by containingClass + name + return type); inject them into `verified`. In `buildMethodDef`, detect sumOf by `fn.containingClass + fn.name` and select the template by `fn.returnType.className`. No new `BodyPattern` variant required.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- Cases 1+2 (inputStream): use existing `BodyPattern.Constructor`
- Case 3 (elementAt): use existing `BodyPattern.Delegation`
- Cases 4+5 (sumOf): hand-written string-template body. NO new BodyPattern variant.
- All 5 emit `inline def` extensions on non-nullable receivers
- Filter wiring: remove from `missingJvmClassMethods`; register so they no longer count as MissingFacadeMethod skip
- sumOf body template is the while-loop fold shown in CONTEXT.md

### Claude's Discretion
- Whether to share inline-body generation infrastructure between the 5 cases or hand-roll each
- Test grouping (per-method or shared file)
- Whether sumOf fold uses while-loop or tail-recursive helper
- Exact mechanism for injecting sumOf into `verified` (see research section on filter wiring)

### Deferred Ideas (OUT OF SCOPE)
- Generalized fold pattern as `BodyPattern.Fold`
- Other inline functions beyond the 5
- Bytecode-derived sumOf body (visitor approach)
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| DECOMP-01 | InlineDecompiler handles `kotlin.io.ByteStreamsKt.inputStream(this: ByteArray)` 0-arg form | Constructor pattern already detected; remove from missingJvmClassMethods |
| DECOMP-02 | InlineDecompiler handles `kotlin.io.ByteStreamsKt.inputStream(this: ByteArray, offset: Int, length: Int)` | Same; 3-arg private static already detected by visitor |
| DECOMP-03 | InlineDecompiler handles `kotlin.text.StringsKt___StringsJvmKt.elementAt(this: CharSequence, index: Int): Char` | Delegation pattern detected; CharSequence receiver passes guards |
| DECOMP-04 | InlineDecompiler handles `sumOf(this: CharSequence, selector: (Char) -> BigDecimal): BigDecimal` | Hand-template; bytecode name mismatch; inject via special path |
| DECOMP-05 | Same as DECOMP-04 for BigInteger variant | Same hand-template; distinguish by fn.returnType.className |
| DECOMP-06 | Decompiled methods registered as inline body pattern; counted as generated (not skipped) | Remove from missingJvmClassMethods; inject sumOf into verified |
</phase_requirements>

## Standard Stack

### Core (no new libraries)
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| ASM (org.ow2.asm) | bundled | Bytecode visitor already in use | InlineDecompiler.decompileJar uses ClassReader/MethodVisitor |
| scalameta | bundled | Term.parse for body emission | generateBody returns `Option[Term]` already |

No new dependencies needed.

**Version verification:** Not applicable — no new libraries.

## Architecture Patterns

### Key Architecture Finding: `inlineBodies` Map Key Scheme

The `inlineBodies` map uses key `(containingClass: String, methodName: String, paramCount: Int)` where `paramCount` is the JVM bytecode argument count (including receiver as first arg for static methods). CodeGenerator looks up the key as `(fn.containingClass, fn.name, fn.parameters.size + 1)`.

**Critical: bytecode name vs Kotlin metadata name**

For `inputStream` and `elementAt`, the bytecode method name matches the Kotlin metadata name exactly. The private static methods in the classfile are named `inputStream` and `elementAt`.

For `sumOf`, the bytecode names are `sumOfBigDecimal` and `sumOfBigInteger` — NOT `sumOf`. The Kotlin metadata exposes both as `sumOf`. Therefore, `inlineBodies` map keys for sumOf are `("kotlin/text/StringsKt___StringsJvmKt", "sumOfBigDecimal", 2)` and `("kotlin/text/StringsKt___StringsJvmKt", "sumOfBigInteger", 2)`, while CodeGenerator looks up `("kotlin/text/StringsKt___StringsJvmKt", "sumOf", 2)` for both variants. **These will never match** via the standard path.

### Bytecode Analysis: All 5 Methods Confirmed (HIGH confidence, javap-verified)

**inputStream 0-arg** (`private static final ByteArrayInputStream inputStream(byte[])`):
```
new           java/io/ByteArrayInputStream
dup
aload_0         // self (byte[])
invokespecial  ByteArrayInputStream.<init>([B)
areturn
```
Pattern detected: `BodyPattern.Constructor("java/io/ByteArrayInputStream", 1)`
Key: `("kotlin/io/ByteStreamsKt", "inputStream", 1)`

**inputStream 3-arg** (`private static final ByteArrayInputStream inputStream(byte[], int, int)`):
```
new           java/io/ByteArrayInputStream
dup
aload_0         // self (byte[])
iload_1         // offset
iload_2         // length
invokespecial  ByteArrayInputStream.<init>([BII)
areturn
```
Pattern detected: `BodyPattern.Constructor("java/io/ByteArrayInputStream", 3)`
Key: `("kotlin/io/ByteStreamsKt", "inputStream", 3)`

**elementAt** (`private static final char elementAt(CharSequence, int)`):
```
aload_0         // self (CharSequence)
iload_1         // index
invokeinterface CharSequence.charAt:(I)C   // 1 arg
ireturn
```
Pattern detected: `BodyPattern.Delegation("java/lang/CharSequence", "charAt", isStatic=false, extraArgs=Nil, targetParamCount=1)`
Key: `("kotlin/text/StringsKt___StringsJvmKt", "elementAt", 2)`

**sumOfBigDecimal** (loop with jumps, 3+ invokes): `hasJumps=true`, `invokeCount=4+` — no existing pattern matches. Hand-template required.

**sumOfBigInteger** (same structure, different type). Hand-template required.

### Pattern Fit Verification

**Constructor for inputStream**: `generateConstructor` builds `new java.io.ByteArrayInputStream(self)` (0-arg) and `new java.io.ByteArrayInputStream(self, offset, length)` (3-arg). Guards:
- `!className.contains("$")` — `java/io/ByteArrayInputStream` passes ✓
- FQN = `"java.io.ByteArrayInputStream"`, args = `Term.Name("self") :: paramNames`
- Result parses cleanly ✓

**Delegation for elementAt**: `generateDelegation` guards:
- `body.methodName = "charAt"` — nonEmpty, not `<`-prefixed, not `getChars` ✓
- `callTarget = "java/lang/CharSequence"` — not kotlin/jvm/internal or kotlin/Unsigned ✓
- `argCountOk`: `targetParamCount=1`, `isStatic=false`, `expectedArgs = fn.parameters.size + extraArgs.size = 1 + 0 = 1` ✓
- `receiverOk`: `kotlinToJvm("kotlin/CharSequence") = "java/lang/CharSequence"` exact match with `callTarget` ✓
- `isStatic=false` branch: `args = paramNames (index) ++ extraArgTerms (nil)` → `Term.Apply(Term.Select(self, "charAt"), [index])` → `self.charAt(index)` ✓

### Critical Flow: Filter Wiring

The pipeline in `GeneratorMain.main` is:

```
1. extensions (all from MetadataReader)
2. inlineBodies = InlineDecompiler.decompileJar(...)   // Map[(class,name,paramCount), BodyPattern]
3. verifiedNonInline = BytecodeVerifier.verify(extensions.filterNot(_.isInline), ...)
4. verifiedInline = extensions.filter(ext => ext.isInline &&
     inlineBodies.get(key).flatMap(generateBody(_, ext)).isDefined)
5. verified = verifiedNonInline ++ verifiedInline ++ verifiedReified
6. CodeGenerator.generateFilesFull(verified, ..., inlineBodies=inlineBodies)
   — inside: missingJvmClassMethods filter runs on `verified` list
```

**inputStream and elementAt** already appear in `inlineBodies` via decompileJar. After removing them from `missingJvmClassMethods`:
- `generateBody(Constructor(...), fn)` returns `Some(Term)` for inputStream → enters `verifiedInline` → passes CodeGenerator filter (not in missingJvmClassMethods) → body emitted via `inlineBodies.get(key)` lookup at line 834-837 of `buildMethodDef`.

**sumOf**: not in `inlineBodies` under the Kotlin metadata name. Must be explicitly added to `verified` via a `verifiedHandTemplate` list built in `GeneratorMain`. In `buildMethodDef`, detect sumOf by `fn.containingClass == "kotlin/text/StringsKt___StringsJvmKt" && fn.name == "sumOf"` and emit the appropriate body template based on `fn.returnType.className` (`"java/math/BigDecimal"` or `"java/math/BigInteger"`).

### inline def Modifier

The existing `needsInline` check in `buildMethodDef`:
```scala
val needsInline = fn.isInline && fn.parameters.exists(_.paramType.isExtensionFunctionType)
```

For inputStream/elementAt: `fn.isInline = true` but no extension function type params → `needsInline = false`. These generate as regular `def`, not `inline def`. This is consistent with other Constructor/Delegation decompiled bodies (e.g., BigDecimal operators).

For sumOf: `fn.isInline = true`, `selector: Char => BigDecimal` is a function type but not an extension function type → `needsInline = false`. However, the CONTEXT.md explicitly specifies `inline def` for all 5. The planner must add `Mod.Inline()` unconditionally for all 5 methods (or add `fn.isInline` to `baseMods` directly for these cases).

Actually, the `needsInline` check is the ONLY place `Mod.Inline()` is added in `buildMethodDef`. For the 5 new cases, since the body IS the inlined implementation (not a JVM static delegate), `inline def` is semantically correct. The planner should emit `Mod.Inline()` for these — either by adjusting `needsInline` logic or by special-casing in body selection.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Bytecode scanning for private statics | Custom classfile reader | Existing `InlineBodyVisitor` | Already visits `isStaticFinal || isPrivateStatic` |
| Constructor body emission | Custom string builder | `generateConstructor(className, fn)` | Existing method handles FQN + arg threading |
| Delegation body emission | Custom Term construction | `generateDelegation(body, fn)` | Existing method handles receiver + param guards |
| sumOf loop body | Runtime helper object | Inline while-loop template in `buildMethodDef` | Single call site; no new visitor complexity |
| Type mapping for CharSequence, Array[Byte], BigDecimal | Custom mapping | `TypeMapper.classNameMap` + fallthrough | All mappings already exist |

## Common Pitfalls

### Pitfall 1: sumOf Name Mismatch
**What goes wrong:** Assuming `inlineBodies.get(("kotlin/text/StringsKt___StringsJvmKt", "sumOf", 2))` finds anything — it doesn't. The bytecode methods are named `sumOfBigDecimal`/`sumOfBigInteger`.
**Why it happens:** Kotlin compiler renames inline function bodies when specializing for different type parameters.
**How to avoid:** Do not rely on `inlineBodies` for sumOf. Use a separate `verifiedHandTemplate` injection and body selection by `fn.returnType.className` in `buildMethodDef`.

### Pitfall 2: sumOf Not Entering `verified`
**What goes wrong:** Removing sumOf from `missingJvmClassMethods` is necessary but insufficient. sumOf must also appear in `verified` (the list passed to `generateFilesFull`) — otherwise it's never processed at all and silently ungenerated.
**Why it happens:** `verifiedNonInline` requires a public static (sumOf has none). `verifiedInline` requires a matching `inlineBodies` entry (sumOf has none under its Kotlin name). Neither path includes sumOf without explicit injection.
**How to avoid:** In `GeneratorMain`, build `verifiedHandTemplate` from `extensions` filtered to known hand-template functions and add to `verified` before calling `generateFilesFull`.

### Pitfall 3: Both sumOf Variants Share the Same `inlineBodies` Key Slot
**What goes wrong:** If you try to use `inlineBodies` for sumOf with key `("kotlin/text/StringsKt___StringsJvmKt", "sumOf", 2)`, both BigDecimal and BigInteger variants would need the SAME key (same method name, same parameter count). You can only store one BodyPattern per key.
**Why it happens:** `inlineBodies` key has no return type component.
**How to avoid:** Select the body in `buildMethodDef` using `fn.returnType.className` to distinguish `"java/math/BigDecimal"` from `"java/math/BigInteger"`.

### Pitfall 4: inputStream Not Emitting `inline def`
**What goes wrong:** Constructor/Delegation bodies don't trigger `needsInline` (no extension function type params), so they emit as plain `def`. CONTEXT.md requires `inline def` for all 5.
**Why it happens:** `needsInline` only checks `fn.parameters.exists(_.paramType.isExtensionFunctionType)` — none of the 5 have extension function type params.
**How to avoid:** For these 5 cases, emit `Mod.Inline()` based on `fn.isInline` directly. The planner may add `fn.isInline` to `baseMods` when a decompiled inline body is used (i.e., when `inlineBodies.get(key)` hits). For sumOf, add `Mod.Inline()` in the hand-template branch.

### Pitfall 5: sumOf `selector` Parameter Type
**What goes wrong:** The `selector: (Char) -> BigDecimal` parameter is a `kotlin/jvm/functions/Function1` in JVM terms. If CodeGenerator tries to `adaptFunctionArg`, it wraps it in a `Function1` adapter — but the sumOf body calls `selector(self.charAt(i))` directly as a Scala function. The Kotlin bridge is not needed for an inlined body.
**Why it happens:** `adaptFunctionArg` is called for function-type params in the JVM static delegate path. The hand-template body bypasses the JVM delegate entirely.
**How to avoid:** The hand-template body must call `selector.apply(self.charAt(i))` or just `selector(self.charAt(i))` as a Scala lambda call. Since sumOf's body is a hand-written string, it won't go through `adaptFunctionArg` at all — the params are declared with `TypeMapper.toScalaType` types (which renders `(Char) -> BigDecimal` as `Char => java.math.BigDecimal`), so calling `selector(self.charAt(i))` works directly.

### Pitfall 6: missingJvmClassMethods Entry Key for `inputStream` Covers Both Variants
**What goes wrong:** The `missingJvmClassMethods` map uses `(containingClass, methodName)` as key — no parameter count. One key `("kotlin/io/ByteStreamsKt", "inputStream")` covers BOTH 0-arg and 3-arg variants. Removing this key unblocks both simultaneously.
**How to avoid:** Confirm both variants work after removal. Both `("kotlin/io/ByteStreamsKt", "inputStream", 1)` and `("kotlin/io/ByteStreamsKt", "inputStream", 3)` already exist in `inlineBodies` via `decompileJar`.

## Code Examples

Verified patterns from javap + existing InlineDecompiler source:

### Constructor body for inputStream 0-arg (existing pattern, no change needed)
```scala
// InlineDecompiler.generateConstructor (existing, line 144-153)
// For className = "java/io/ByteArrayInputStream", fn.parameters = Nil:
// fqn = "java.io.ByteArrayInputStream"
// args = List(Term.Name("self"))  // paramNames is Nil
// result: "new java.io.ByteArrayInputStream(self)".parse[Term]
```

### Constructor body for inputStream 3-arg (existing pattern, no change needed)
```scala
// For fn.parameters = [offset, length]:
// args = List(Term.Name("self"), Term.Name("offset"), Term.Name("length"))
// result: "new java.io.ByteArrayInputStream(self, offset, length)".parse[Term]
```

### Delegation body for elementAt (existing pattern, no change needed)
```scala
// BodyPattern.Delegation("java/lang/CharSequence", "charAt", isStatic=false, Nil, targetParamCount=1)
// With fn.parameters = [index]:
// args = [Term.Name("index")]
// result: Term.Apply(Term.Select(Term.Name("self"), Term.Name("charAt")), [Term.Name("index")])
// renders as: self.charAt(index)
```

### Hand-template body for sumOf BigDecimal (to be injected in buildMethodDef)
```scala
// Source: CONTEXT.md decisions block (confirmed against javap bytecode)
// fn.returnType.className == "java/math/BigDecimal"
val bodyStr =
  s"""{ var sum = java.math.BigDecimal.ZERO; var i = 0; while (i < self.length) { sum = sum.add(selector(self.charAt(i))); i += 1 }; sum }"""
bodyStr.parse[Term].getOrElse(Term.Name("???"))
```

### Hand-template body for sumOf BigInteger
```scala
// fn.returnType.className == "java/math/BigInteger"
val bodyStr =
  s"""{ var sum = java.math.BigInteger.ZERO; var i = 0; while (i < self.length) { sum = sum.add(selector(self.charAt(i))); i += 1 }; sum }"""
bodyStr.parse[Term].getOrElse(Term.Name("???"))
```

### Remove from missingJvmClassMethods (CodeGenerator.scala ~line 1332)
```scala
// REMOVE these 3 entries:
("kotlin/io/ByteStreamsKt", "inputStream") -> "...",
("kotlin/text/StringsKt___StringsJvmKt", "elementAt") -> "...",
("kotlin/text/StringsKt___StringsJvmKt", "sumOf") -> "...",
// KEEP: zip, zipWithNext, contentEquals, contentDeepEquals, maxWithOrNull, minWithOrNull
```

### verifiedHandTemplate injection in GeneratorMain (sumOf)
```scala
// After verifiedReified, before building `verified`:
val handTemplateFns = List(
  "sumOf" -> "kotlin/text/StringsKt___StringsJvmKt",
)
val verifiedHandTemplate = extensions.filter: ext =>
  handTemplateFns.exists((name, cls) => ext.name == name && ext.containingClass == cls)
val verified = verifiedNonInline ++ verifiedInline ++ verifiedReified ++ verifiedHandTemplate
```

### buildMethodDef special case for sumOf (early branch before inlineBodies lookup)
```scala
// In the `else` (non -impl, non-mangled) branch of buildMethodDef, before line 830:
val isSumOfHandTemplate =
  fn.containingClass == "kotlin/text/StringsKt___StringsJvmKt" && fn.name == "sumOf"

val body: Term =
  if isSumOfHandTemplate then
    val (zero, _) =
      if fn.returnType.className == "java/math/BigDecimal" then
        ("java.math.BigDecimal.ZERO", "java.math.BigDecimal")
      else ("java.math.BigInteger.ZERO", "java.math.BigInteger")
    val bodyStr =
      s"{ var sum = $zero; var i = 0; while (i < self.length) { sum = sum.add(selector(self.charAt(i))); i += 1 }; sum }"
    bodyStr.parse[Term].getOrElse(Term.Name("???"))
  else if fn.isInline && !needsBoxing then
    val key = (fn.containingClass, fn.name, fn.parameters.size + 1)
    inlineBodies
      .get(key)
      .flatMap(InlineDecompiler.generateBody(_, fn))
      .getOrElse(wrappedDirectCall)
  else wrappedDirectCall
```

## Type Mappings (Verified)

| Kotlin Type | Scala Type | Source |
|-------------|------------|--------|
| `kotlin/ByteArray` | `Array[Byte]` | TypeMapper.classNameMap line 125 |
| `kotlin/CharSequence` | `CharSequence` | TypeMapper.classNameMap line 119 |
| `java/math/BigDecimal` | `java.math.BigDecimal` | TypeMapper fallthrough `name.replace('/', '.')` |
| `java/math/BigInteger` | `java.math.BigInteger` | TypeMapper fallthrough |
| `(Char) -> BigDecimal` | `Char => java.math.BigDecimal` | TypeMapper.mapFunctionType |
| `java/io/InputStream` | `java.io.InputStream` | TypeMapper fallthrough |

All 5 type mappings produce correct Scala types via existing TypeMapper logic. No TypeMapper changes needed.

## Generated Extension Signatures

The 5 emitted extensions (confirmed against CONTEXT.md, types verified via TypeMapper):

```scala
// In kotlin_io_extensions.scala:
extension (self: Array[Byte]) {
  inline def inputStream(): java.io.InputStream = new java.io.ByteArrayInputStream(self)
  inline def inputStream(offset: Int, length: Int): java.io.InputStream = new java.io.ByteArrayInputStream(self, offset, length)
}

// In kotlin_text_extensions.scala (merged with StringsKt___StringsJvmKt extensions):
extension (self: CharSequence) {
  inline def elementAt(index: Int): Char = self.charAt(index)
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
}
```

Note: the two `sumOf` overloads differ only in the selector's return type and the zero element — Scala can distinguish them by the `selector` parameter type.

## State of the Art

| Old Approach | Current Approach | Impact |
|--------------|------------------|--------|
| missingJvmClassMethods blocks all 5 | Remove 3 entries; let inputStream/elementAt flow via verifiedInline | 3 cases auto-generate via existing constructor/delegation patterns |
| sumOf silently ungenerated | verifiedHandTemplate + buildMethodDef special case | 2 new sumOf overloads generate with while-loop body |
| 17 avoidable MissingFacadeMethod skips | 17 - 5 = 12 avoidable MissingFacadeMethod skips | PostPhaseAvoidableThreshold 22 → 17; GATE-01a 22 → 17 |

**Deprecated/outdated in context of Phase 32:**
- `missingJvmClassMethods` entries for inputStream, elementAt, sumOf: remove all 3 keys
- Comment in SkipReason.scala line 55 "Current floor: 7 cases…": update to reflect new floor of 2 (zip + zipWithNext remain)

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | munit (FunSuite) |
| Config file | plugin/build.sbt + example/build.sbt |
| Quick run command | `sbt "plugin/testOnly kotlininterop.MilestoneGateTest"` |
| Full suite command | `sbt plugin/test example/test runtime/test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| DECOMP-01 | inputStream() generates body `new ByteArrayInputStream(self)` | plugin integration | `sbt "plugin/testOnly kotlininterop.MilestoneGateTest"` | ❌ Wave 0: add assertion to MilestoneGateTest GATE-01c |
| DECOMP-02 | inputStream(offset, length) generates body with all 3 args | plugin integration | same | ❌ Wave 0: add assertion |
| DECOMP-03 | elementAt generates `self.charAt(index)` body | plugin integration | same | ❌ Wave 0: add assertion |
| DECOMP-04 | sumOf BigDecimal generates while-loop body with BigDecimal.ZERO | plugin integration | same | ❌ Wave 0: add assertion |
| DECOMP-05 | sumOf BigInteger generates while-loop body with BigInteger.ZERO | plugin integration | same | ❌ Wave 0: add assertion |
| DECOMP-06 | MissingFacadeMethod count drops from 17 to 12 | SkipReductionTest | `sbt "plugin/testOnly kotlininterop.SkipReductionTest"` | ✅ update threshold |
| DECOMP-06 | Generated method count ≥ 1955 (1950 + 5) | SkipReductionTest SKIP-08d | same | ✅ update if needed |
| Runtime | inputStream() returns correct ByteArrayInputStream | example munit | `sbt "example/testOnly *ByteStreamTest*"` (new) | ❌ Wave 0 |
| Runtime | inputStream(offset, len) returns offset/length view | example munit | same | ❌ Wave 0 |
| Runtime | elementAt returns correct char | example munit | same | ❌ Wave 0 |
| Runtime | sumOf BigDecimal empty sequence returns ZERO | example munit | same | ❌ Wave 0 |
| Runtime | sumOf BigDecimal single char | example munit | same | ❌ Wave 0 |
| Runtime | sumOf BigDecimal multi-char | example munit | same | ❌ Wave 0 |
| Runtime | sumOf BigInteger equivalents | example munit | same | ❌ Wave 0 |
| Compile | Bodies compile under -Yexplicit-nulls | compile-test (auto) | `sbt "example/compile"` | ✅ automated |

### Plugin Test: Body Content Assertions (Wave 0 gap)

Add to `MilestoneGateTest` (GATE-01c block or new test):
```scala
test("GATE-01d: DECOMP-01..05 generated extension bodies contain expected inline implementations"):
  val ioFile = pipelineFiles("kotlin_io_extensions.scala")
  assert(ioFile.contains("new java.io.ByteArrayInputStream(self)"),
    "DECOMP-01/02: inputStream body missing")
  val textFile = pipelineFiles("kotlin_text_extensions.scala")
  assert(textFile.contains("self.charAt(index)"),
    "DECOMP-03: elementAt body missing")
  assert(textFile.contains("java.math.BigDecimal.ZERO"),
    "DECOMP-04: sumOf BigDecimal body missing")
  assert(textFile.contains("java.math.BigInteger.ZERO"),
    "DECOMP-05: sumOf BigInteger body missing")
```

### Threshold Updates (Wave 0 gap)

`SkipReductionTest.scala`:
- `PostPhaseAvoidableThreshold`: `22` → `17` (floor drops from 17 to 12; +5 tolerance = 17)
- Comment: update "17 = post-Phase-31 floor" to "12 = post-Phase-32 floor"

`MilestoneGateTest.scala`:
- `GATE-01a`: threshold `<= 22` → `<= 17` (floor 12 + 5 tolerance)
- `GATE-01b` MissingFacadeMethod: `missingFacadeMethod.size <= 17` → `<= 14` (floor 12 + 2 tolerance)
- Update comment: Phase 32 closes DECOMP-01..05 (5 cases)

`SkipReason.scala` comment on `MissingFacadeMethod`:
- Update "Current floor: 7 cases (zip/zipWithNext + inputStream + elementAt + sumOf x2)" → "Current floor: 2 cases (zip/zipWithNext only; inputStream/elementAt/sumOf handled in Phase 32)"

### Runtime Tests: New Example Test File (Wave 0 gap)

New file: `example/src/test/scala/KotlinInlineBodyDecompTest.scala` — ≥ 20 munit tests covering:
- `inputStream()`: empty array, single-byte, 100-byte roundtrip, read-all matches array
- `inputStream(offset, length)`: normal range, offset=0, zero-length, exact-length
- `elementAt(index)`: first char, last char, middle char, various CharSequence subtypes (String, StringBuilder)
- `sumOf` BigDecimal: empty string → ZERO, single char, ASCII chars, mixed digits
- `sumOf` BigInteger: same cases

### Sampling Rate
- **Per task commit:** `sbt "plugin/testOnly kotlininterop.MilestoneGateTest kotlininterop.SkipReductionTest"`
- **Per wave merge:** `sbt plugin/test example/test`
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `example/src/test/scala/KotlinInlineBodyDecompTest.scala` — covers DECOMP-01..05 runtime verification (≥ 20 tests)
- [ ] Body content assertions in `MilestoneGateTest` GATE-01d — covers DECOMP-01..05 plugin-level
- [ ] Threshold updates in `SkipReductionTest.scala` and `MilestoneGateTest.scala` — covers DECOMP-06

## Open Questions

1. **`inline def` modifier for Constructor/Delegation bodies**
   - What we know: `needsInline` only fires for extension function type params; inputStream/elementAt have none
   - What's unclear: CONTEXT.md says "emit `inline def`" for all 5. Is this an absolute requirement or aspirational?
   - Recommendation: Force `Mod.Inline()` in `baseMods` when `fn.isInline && (isSumOfHandTemplate || inlineBodies.get(key).isDefined)`. This is a narrow addition to `buildMethodDef` that only affects successfully decompiled inline methods.

2. **sumOf selector invocation: `selector(char)` vs `selector.apply(char)`**
   - What we know: Scala lambdas are called as `f(arg)` which desugars to `f.apply(arg)`; both compile identically
   - What's unclear: under `-Yexplicit-nulls`, does `selector(self.charAt(i))` cause any null-narrowing issue?
   - Recommendation: Use `selector(self.charAt(i))` — cleaner syntax; `self.charAt(i)` returns `Char` (non-null primitive), no null issue.

3. **Both sumOf overloads in the same extension block**
   - What we know: CodeGenerator groups extensions by receiver Scala type. Both sumOf variants have receiver `CharSequence` → same extension block.
   - What's unclear: dedup logic in CodeGenerator — does it collapse methods by name? The `dedup` function in CodeGenerator deduplicates by `(name, paramTypes)`. The two sumOf have different param types (`Char => BigDecimal` vs `Char => BigInteger`) so they are NOT collapsed.
   - Recommendation: Both will generate in the same extension block. No issue.

## Sources

### Primary (HIGH confidence)
- `plugin/src/main/scala/kotlininterop/InlineDecompiler.scala` — BodyPattern ADT, InlineBodyVisitor, generateBody, all pattern generators; full read
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — missingJvmClassMethods map (line 1332), inlineBodies lookup (line 834), needsInline logic (line 841), generateFilesFull signature
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — verifiedInline construction (line 112-117), full pipeline flow
- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` — classNameMap (line 106-139), CharSequence/ByteArray/BigDecimal mappings verified
- `javap -p -c kotlin.io.ByteStreamsKt` — confirmed private static final inputStream (1-arg, 3-arg) with Constructor bytecode pattern
- `javap -p -c kotlin.text.StringsKt___StringsJvmKt` — confirmed private static final elementAt (Delegation/charAt), sumOfBigDecimal/sumOfBigInteger (loop pattern, name mismatch)
- `.planning/phases/19.1-skip-reason-reduction/SKIP-INVESTIGATION.md` — case-by-case history for all 7 MissingFacadeMethod cases; MissingFacadeClass reclassification history
- `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` — current PostPhaseAvoidableThreshold = 22; MissingFacadeMethod floor 17
- `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` — GATE-01a threshold 22, GATE-01b MissingFacadeMethod <= 17
- `.planning/phases/32-inline-body-decomp-expansion/32-CONTEXT.md` — locked decisions, sumOf body template, threshold targets

### Secondary (MEDIUM confidence)
- `example/src/test/scala/KotlinInlineDecompiledTest.scala` — existing inline decompilation test pattern (BigDecimal operators, Int bit ops) — confirms test structure for runtime verification

### Tertiary (LOW confidence)
- None. All findings backed by source-level or bytecode evidence.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new libraries; existing ASM + scalameta
- Architecture (Constructor/Delegation patterns): HIGH — bytecode confirmed via javap; pattern guards verified against source
- Architecture (sumOf hand-template): HIGH — name mismatch confirmed; hand-template approach matches CONTEXT.md decision and no existing pattern fits
- Filter wiring: HIGH — pipeline traced completely from GeneratorMain through CodeGenerator
- Type mappings: HIGH — verified in TypeMapper source
- Threshold updates: HIGH — exact numbers derived from current SkipReductionTest constants

**Research date:** 2026-04-29
**Valid until:** 60 days (stable codebase; no external dependencies changing)
