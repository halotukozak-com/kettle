# Phase 33: Function2 Bridge - Research

**Researched:** 2026-04-29
**Domain:** CodeGenerator filter relaxation + adaptFunctionArg arity extension
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**Bridge approach:** Minimum-viable change to enable Function2 reaching existing bridge emission. No new bridge architecture. The existing `functionNWrapper` at `CodeGenerator.scala:1208-1213` already produces correct `Function2` bridges for arity 0-22.

**Filter relaxation strategy:** Option 1 — remove the `arguments.size <= 2` constraint in `isSimpleType` entirely. Compile-test acts as the safety net.

**zip/zipWithNext handling:** Path B — direct JVM static call with Function2 bridge wrapper at call site. Reuse existing `functionNWrapper`. No InlineDecompiler extension.

**Receiver and signatures:**
```scala
extension (self: CharSequence) inline def zip[R](
    other: CharSequence,
    transform: (Char, Char) => R
  ): java.util.List[R] =
  _root_.kotlin.text.StringsKt___StringsKt.zip(
    self, other,
    new kotlin.jvm.functions.Function2[Char, Char, R] { def invoke(a: Char, b: Char): R = transform(a, b) }
  )
```
Same shape for `zipWithNext` (no `other` parameter).

**Test coverage:** ≥ 10 munit tests covering zip + zipWithNext with various transforms (Int, String, custom); empty CharSequence; single-char; mixed types. Plugin: assert generated extensions contain Function2 bridge instantiation; assert TypeMapper handles Function2 correctly.

**Threshold update:** PostPhaseAvoidableThreshold 17 → 15; MilestoneGateTest GATE-01a 17 → 15; GATE-01b MissingFacadeMethod `<= 12` → `<= 10`.

### Claude's Discretion

- Whether to expose Function3+ bridge generation latently via `functionNWrapper` or restrict at filter
- Test grouping and exact transform examples
- Bridge wrapper anonymous class vs SAM conversion

### Deferred Ideas (OUT OF SCOPE)

- Function3+ bridges (no current use cases; deferred to v3 as FUNCN-01)
- SAM conversion optimization
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| FUNC2-01 | WrapperGenerator emits `(A, B) => R` → `kotlin.jvm.functions.Function2[A, B, R]` bridge for any extension requiring Function2 | `functionNWrapper(2, paramName)` already emits this; two blockers must be removed |
| FUNC2-02 | `zip(this: CharSequence, other: CharSequence, transform: (Char, Char) -> R): List<R>` extension generates via Function2 bridge | JVM static confirmed present; blocked by `isSimpleType` arity filter and `adaptFunctionArg` arity gap |
| FUNC2-03 | `zipWithNext(this: CharSequence, transform: (Char, Char) -> R): List<R>` extension generates via Function2 bridge | Same two blockers as FUNC2-02 |
| FUNC2-04 | Bridge scope limited to Function2 in v2.5; documented as future-extensible | Filter relaxation allows arity >= 2; `functionNWrapper` already handles any arity up to 22 |
</phase_requirements>

## Summary

Phase 33 is a **two-site change** — no new architecture. Both zip and zipWithNext have public JVM statics in `kotlin.text.StringsKt___StringsKt` that accept `kotlin.jvm.functions.Function2` — confirmed via `javap`. The existing `functionNWrapper(arity, paramName)` in `CodeGenerator` already generates correct anonymous-class Function2 bridges for any arity 0-22. The reason zip/zipWithNext skip today is two independent blockers:

**Blocker 1 — `isSimpleType` filter (`CodeGenerator.scala:1291`):**
```scala
(p.paramType.isFunctionType && ext.isInline && p.paramType.arguments.size <= 2 && !p.paramType.isNullable)
```
A `(Char, Char) -> R` param has 3 arguments (Char, Char, R), so `arguments.size <= 2` is `false`. The extension is classified as having a "non-simple type" and filtered out before reaching bridge emission.

**Blocker 2 — `adaptFunctionArg` (`CodeGenerator.scala:882-902`):**
This method wraps Scala lambdas into Kotlin FunctionN anonymous classes. For arity 0 and 1, it emits the bridge. For arity >= 2, it falls through to `else Term.Name(pName)` — emitting the raw Scala lambda with no wrapping. If Blocker 1 were fixed alone without fixing Blocker 2, the extension would reach emission but generate code that passes a Scala `(Char, Char) => R` directly to a JVM method expecting `kotlin.jvm.functions.Function2` — a type mismatch that would fail compile-test.

**The fix:** (1) In `isSimpleType`, change `arguments.size <= 2` to `arguments.size >= 1` (allow any non-empty function type, i.e., arity >= 0). (2) In `adaptFunctionArg`, replace the `else Term.Name(pName)` fallthrough with `functionNWrapper(arity, pName).parse[Term].getOrElse(Term.Name(pName))` — reusing the already-correct `functionNWrapper` that `generateTopLevelDelegation` already calls for the same arity range.

**Primary recommendation:** Fix both `isSimpleType` and `adaptFunctionArg` in a single commit. Remove the two zip/zipWithNext entries from `missingJvmClassMethods`. Update thresholds. Write ≥ 10 munit runtime tests.

## Standard Stack

### Core (no new libraries)
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| ASM (org.ow2.asm) | bundled | Bytecode verification — already in use | BytecodeVerifier.allParamTypesMatch already handles kotlin/FunctionN → kotlin/jvm/functions/FunctionN matching at line 190 |
| scalameta | bundled | Term.parse for bridge emission | `functionNWrapper` string parsed via `.parse[Term]` — pattern already used for Function0/1 |

No new dependencies.

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Anonymous class bridge `new Function2[Any,Any,Any] { def invoke... }` | Scala 3 SAM conversion | SAM cleaner; anonymous class is consistent with existing Function0/1 bridge pattern; CONTEXT.md defers SAM to future |
| Filter relaxation (remove arity cap) | Allowlist `(containingClass, methodName, arity)` | Allowlist is more conservative but inconsistent with Phase 31 filter-removal approach; compile-test is the safety net |

## Architecture Patterns

### The Two Blockers in Full Detail

#### Blocker 1: `isSimpleType` — `CodeGenerator.scala:1287-1297`

```scala
// CURRENT (line 1291):
(p.paramType.isFunctionType && ext.isInline && p.paramType.arguments.size <= 2 && !p.paramType.isNullable)
```

`arguments.size` for function types:
- `() -> R`: 1 argument (just R) → Function0 → `size <= 2` passes
- `(A) -> R`: 2 arguments (A, R) → Function1 → `size <= 2` passes
- `(A, B) -> R`: 3 arguments (A, B, R) → Function2 → `size <= 2` FAILS

Fix:
```scala
// PROPOSED (line 1291):
(p.paramType.isFunctionType && ext.isInline && p.paramType.arguments.nonEmpty && !p.paramType.isNullable)
```

`arguments.nonEmpty` allows any non-empty function type (arity 0 through N), which subsumes `<= 2`. Since extension function types (`isExtensionFunctionType`) also have nonEmpty arguments, they would still pass — but they were already passing via the `ext.isInline` path, so no regression.

#### Blocker 2: `adaptFunctionArg` — `CodeGenerator.scala:882-902`

```scala
// CURRENT (line 902):
else Term.Name(pName)  // arity >= 2: falls through, emits raw Scala lambda
```

The `generateTopLevelDelegation` method at line 1163 already calls `functionNWrapper(arity, p.name)` for arity 0-22 (line 1187) — the SAME helper available in scope. The gap is that `adaptFunctionArg` (used for extension functions) doesn't call it.

Fix:
```scala
// PROPOSED (replace the else branch):
else
  val arity = kt.arguments.size - 1  // already computed above
  if arity >= 0 && arity <= 22 then
    s"(${functionNWrapper(arity, pName)}).asInstanceOf[kotlin.jvm.functions.Function$arity[${List.fill(arity + 1)("Any").mkString(", ")}]]"
      .parse[Term]
      .getOrElse(Term.Name(pName))
  else Term.Name(pName)
```

Or more precisely, since `functionNWrapper` already produces the uncast form, and the existing Function0/Function1 branches in `adaptFunctionArg` wrap with `.asInstanceOf[...]`, the fix can follow the same pattern:
```scala
else
  s"(${functionNWrapper(arity, pName)}).asInstanceOf[kotlin.jvm.functions.Function$arity[${List.fill(arity + 1)("Any").mkString(", ")}]]"
    .parse[Term].getOrElse(Term.Name(pName))
```

#### Blocker 3: `missingJvmClassMethods` entries (must be removed)

Currently both zip and zipWithNext are listed in `missingJvmClassMethods` at `CodeGenerator.scala:1361-1368`:
```scala
("kotlin/text/StringsKt___StringsKt", "zip") ->
  "metadata exposes 1-param version but JVM method requires Function2 arg",
("kotlin/text/StringsKt___StringsKt", "zipWithNext") ->
  "metadata exposes 0-param version but JVM method requires Function2 arg",
```
These entries short-circuit to `SkipReason.MissingFacadeMethod` before any other filter runs. They must be removed once Blockers 1 and 2 are fixed.

### JVM Static Signatures (javap-verified, HIGH confidence)

```
// kotlin.text.StringsKt___StringsKt — both are public static final
public static final <V> java.util.List<V> zip(
  java.lang.CharSequence,
  java.lang.CharSequence,
  kotlin.jvm.functions.Function2<? super java.lang.Character, ? super java.lang.Character, ? extends V>);

public static final <R> java.util.List<R> zipWithNext(
  java.lang.CharSequence,
  kotlin.jvm.functions.Function2<? super java.lang.Character, ? super java.lang.Character, ? extends R>);
```

Two additional statics also exist (no-transform overloads):
```
public static final java.util.List<kotlin.Pair<java.lang.Character, java.lang.Character>> zip(CharSequence, CharSequence);
public static final java.util.List<kotlin.Pair<java.lang.Character, java.lang.Character>> zipWithNext(CharSequence);
```

The no-transform overloads (`zip(CharSequence, CharSequence)` and `zipWithNext(CharSequence)`) already generate — they have no function type parameter and are not in `missingJvmClassMethods`. Only the 2-parameter (with transform) variants are blocked. Post-fix, the transform variants join the no-transform variants in the generated output.

### BytecodeVerifier Function2 Handling (lines 176-191)

`allParamTypesMatch` at line 188-190:
```scala
// Function types: kotlin/FunctionN in metadata → kotlin/jvm/functions/FunctionN on JVM
(expected.startsWith(KtFunctionPrefix) && jvmType.startsWith(KtJvmFunctionPrefix))
```

`kotlinTypeToJvm("kotlin/Function2")` returns `"kotlin/Function2"` (starts with `kotlin/Function`). The JVM type is `kotlin/jvm/functions/Function2` (starts with `kotlin/jvm/functions/Function`). So `allParamTypesMatch` already handles Function2 at line 190. **BytecodeVerifier requires no changes.**

### TypeMapper Function2 Handling

`mapFunctionType` at `TypeMapper.scala:202-210`:
```scala
private def mapFunctionType(kt: KotlinType): Type =
  val retType = kt.functionReturnType.map(toScalaType).getOrElse(Type.Name("Unit"))
  val paramTypes = kt.functionParamTypes.map(toScalaType)
  if kt.isExtensionFunctionType then ...
  else Type.Function(Type.FuncParamClause(paramTypes), retType)
```

`kotlin/Function2[Char, Char, R]` maps via `Type.Function(FuncParamClause([Char, Char]), R)` → Scala `(Char, Char) => R`. This is correct. **TypeMapper requires no changes.**

### Why `isInline` Is True for zip/zipWithNext

From the Kotlin metadata, zip and zipWithNext are marked `inline` functions. This is why they appear in `missingJvmClassMethods` with the note "metadata exposes 1-param version but JVM method requires Function2 arg" — the Kotlin source-level signature hides the Function2 transform (it's a lambda parameter in idiomatic Kotlin usage), but the JVM static takes an explicit `Function2`. Since `ext.isInline == true`, the `isSimpleType` function-type branch fires — but the `arguments.size <= 2` guard blocks it.

### The `isInline` Requirement in `isSimpleType`

The current condition `ext.isInline && p.paramType.arguments.size <= 2` couples arity-gating to the inline flag. After the fix, the condition becomes `ext.isInline && p.paramType.arguments.nonEmpty`. This maintains the existing invariant that function-type params only pass through for inline functions (where the body is decompiled or bridged). Non-inline functions with function-type params would still be excluded — which is correct since non-inline non-extension-function-type lambdas can't be bridged without the inline path.

### Anti-Patterns to Avoid

- **Changing only `isSimpleType` without `adaptFunctionArg`**: Extension reaches bridge emission but generates `StringsKt___StringsKt.zip(self, other, transform)` — Scala `(Char, Char) => R` passed where `kotlin.jvm.functions.Function2` is expected. Compile-test catches this but produces a misleading failure in place of a real extension.
- **Using `functionNWrapper` directly in the generated Scala source** (not as a bridge): The bridge is a JVM anonymous class, not a Scala value. It lives in the generated source as an argument expression, not as a standalone val.
- **Forgetting to remove missingJvmClassMethods entries**: Even with both filter fixes, the `missingJvmClassReason` probe runs early in the filter chain (line 237-243) and would still short-circuit to `MissingFacadeMethod` if the entries remain.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Function2 anonymous class bridge | New bridge code | `functionNWrapper(2, paramName)` at line 1208 | Already supports arity 0-22; used by `generateTopLevelDelegation` |
| Type mapping for `(Char, Char) => R` | Custom mapper | `TypeMapper.mapFunctionType` | Handles arbitrary-arity function types generically |
| BytecodeVerifier Function2 check | New param-type match | Existing `KtFunctionPrefix`/`KtJvmFunctionPrefix` check at line 190 | Already matches any FunctionN |

## Common Pitfalls

### Pitfall 1: Fix `isSimpleType` but not `adaptFunctionArg`
**What goes wrong:** Extension emits `StringsKt___StringsKt.zip(self, other, transform)` — raw Scala `(Char, Char) => R` passed as `Function2`. Compile-test fails with a type mismatch.
**Why it happens:** `adaptFunctionArg` has a hardcoded arity-1 ceiling.
**How to avoid:** Always fix both sites in the same commit.
**Warning signs:** Generated file contains the extension but compile-test fails on `zip`/`zipWithNext`.

### Pitfall 2: Forget to remove `missingJvmClassMethods` entries
**What goes wrong:** zip/zipWithNext still skip with `MissingFacadeMethod` even after both filter fixes, because `missingJvmClassReason` runs before `isSimpleType` in the pipeline (line 237-243).
**Why it happens:** `missingJvmClassMethods` acts as an early short-circuit — it preempts all later filter logic.
**How to avoid:** Remove both entries in the same commit as the filter fixes.
**Warning signs:** `SkipReductionTest.SKIP-08a` still shows avoidable count 17 after fixes.

### Pitfall 3: Wrong `arguments.size` boundary
**What goes wrong:** If the fix changes `<= 2` to `<= 3` instead of `nonEmpty`, Function3 params would accidentally pass — then compile-test silently rejects them and future phases have unexpected latent behavior.
**Why it happens:** Off-by-one reasoning about argument list structure.
**How to avoid:** The correct condition is `arguments.nonEmpty` (arity >= 0, i.e., at least a return type). This matches `generateTopLevelDelegation`'s `arity >= 0 && arity <= 22` guard.

### Pitfall 4: `adaptFunctionArg` for already-generated arity-0/1 cases
**What goes wrong:** The existing Function0 and Function1 branches in `adaptFunctionArg` produce `.asInstanceOf[kotlin.jvm.functions.Function0[Any]]` and `.asInstanceOf[kotlin.jvm.functions.Function1[Any, Any]]` respectively. The new arity-2 case must produce `.asInstanceOf[kotlin.jvm.functions.Function2[Any, Any, Any]]` for consistency. Using `functionNWrapper` alone without the cast produces an untyped wrapper that may confuse scalac under `-Yexplicit-nulls`.
**How to avoid:** Add the `.asInstanceOf[...]` cast for arity >= 2, matching the existing Function0/1 pattern exactly.

### Pitfall 5: `SkipReason.MissingFacadeMethod.isAvoidable` flip
**What goes wrong:** After Phase 33, zip and zipWithNext are the ONLY avoidable MissingFacadeMethod cases. Once they generate, the floor drops to 0 for production scope. Should `isAvoidable` flip to `false`?
**Why this matters:** The `contentEquals`/`contentDeepEquals` entries for `ArraysKt___ArraysJvmKt` are still in `missingJvmClassMethods` (Phase 30 runtime shim reclassification), and they also classify as `MissingFacadeMethod`. They remain in the map but their shim provides coverage — so avoidable count for `MissingFacadeMethod` drops to 0 in production scope (all remaining entries are inherent-by-shim or maxWithOrNull/minWithOrNull which are inherent-by-design).
**Recommendation:** Flip `isAvoidable` on `MissingFacadeMethod` to `false` only if 0 MissingFacadeMethod avoidable cases remain across ALL 4 jars. Phase research confirms 12 MissingFacadeMethod entries remain (2 zip/zipWithNext + 2 maxWithOrNull/minWithOrNull + 8 contentEquals/contentDeepEquals). After Phase 33, only 10 remain — all of which are either structural-inherent-by-shim or deprecated-removed-by-design. The planner should confirm whether to flip or leave avoidable=true as a regression detector.

## Code Examples

Verified patterns from source inspection:

### Fix 1: `isSimpleType` filter (CodeGenerator.scala ~line 1291)
```scala
// BEFORE:
(p.paramType.isFunctionType && ext.isInline && p.paramType.arguments.size <= 2 && !p.paramType.isNullable)

// AFTER:
(p.paramType.isFunctionType && ext.isInline && p.paramType.arguments.nonEmpty && !p.paramType.isNullable)
```

### Fix 2: `adaptFunctionArg` — add arity-2+ case (CodeGenerator.scala ~line 893-902)
```scala
// BEFORE:
val arity = kt.arguments.size - 1
if arity == 0 then
  s"(new kotlin.jvm.functions.Function0[Any] { def invoke(): Any = $pName() }).asInstanceOf[kotlin.jvm.functions.Function0[Any]]"
    .parse[Term].getOrElse(Term.Name(pName))
else if arity == 1 then
  s"(new kotlin.jvm.functions.Function1[Any, Any] { def invoke(_a: Any): Any = $pName(_a.asInstanceOf) }).asInstanceOf[kotlin.jvm.functions.Function1[Any, Any]]"
    .parse[Term].getOrElse(Term.Name(pName))
else Term.Name(pName)   // <-- the gap

// AFTER:
val arity = kt.arguments.size - 1
if arity == 0 then
  s"(new kotlin.jvm.functions.Function0[Any] { def invoke(): Any = $pName() }).asInstanceOf[kotlin.jvm.functions.Function0[Any]]"
    .parse[Term].getOrElse(Term.Name(pName))
else if arity == 1 then
  s"(new kotlin.jvm.functions.Function1[Any, Any] { def invoke(_a: Any): Any = $pName(_a.asInstanceOf) }).asInstanceOf[kotlin.jvm.functions.Function1[Any, Any]]"
    .parse[Term].getOrElse(Term.Name(pName))
else if arity >= 2 && arity <= 22 then
  val anyTypes = List.fill(arity + 1)("Any").mkString(", ")
  s"(${functionNWrapper(arity, pName)}).asInstanceOf[kotlin.jvm.functions.Function$arity[$anyTypes]]"
    .parse[Term].getOrElse(Term.Name(pName))
else Term.Name(pName)
```

### Fix 3: Remove from `missingJvmClassMethods` (CodeGenerator.scala ~line 1361-1368)
```scala
// REMOVE these two entries:
("kotlin/text/StringsKt___StringsKt", "zip") ->
  "metadata exposes 1-param version but JVM method requires Function2 arg",
("kotlin/text/StringsKt___StringsKt", "zipWithNext") ->
  "metadata exposes 0-param version but JVM method requires Function2 arg",
```

### Expected Generated Output
```scala
// In kotlin_text_extensions.scala — StringsKt___StringsKt block:
extension (self: CharSequence) {
  // zip with transform (new — Phase 33)
  inline def zip[V](other: CharSequence, transform: (Char, Char) => V): java.util.List[V] =
    StringsKt___StringsKt.zip(self, other,
      (new kotlin.jvm.functions.Function2[Any, Any, Any] {
        def invoke(_arg0: Any, _arg1: Any): Any = transform(_arg0.asInstanceOf, _arg1.asInstanceOf)
      }).asInstanceOf[kotlin.jvm.functions.Function2[Any, Any, Any]]
    ).asInstanceOf[java.util.List[V]]

  // zipWithNext with transform (new — Phase 33)
  inline def zipWithNext[R](transform: (Char, Char) => R): java.util.List[R] =
    StringsKt___StringsKt.zipWithNext(self,
      (new kotlin.jvm.functions.Function2[Any, Any, Any] {
        def invoke(_arg0: Any, _arg1: Any): Any = transform(_arg0.asInstanceOf, _arg1.asInstanceOf)
      }).asInstanceOf[kotlin.jvm.functions.Function2[Any, Any, Any]]
    ).asInstanceOf[java.util.List[R]]

  // zip without transform already generates (no change needed):
  def zip(other: CharSequence): java.util.List[kotlin.Pair[java.lang.Character, java.lang.Character]] = ...
}
```

Note: the `functionNWrapper`-generated bridge uses `Any` types (not `Char`) for all positions — this is intentional and consistent with the existing Function0/Function1 bridge pattern. The `asInstanceOf` calls handle the type erasure.

### Threshold Updates

`SkipReductionTest.scala`:
- `PostPhaseAvoidableThreshold`: `17` → `15` (floor 10: was 12 - 2 zip/zipWithNext + 0 other floor change; +5 tolerance = 15)
- Comment: update to reflect Phase 33 floor of 10 (maxWithOrNull x2 + contentEquals x8)

`MilestoneGateTest.scala`:
- `GATE-01a` threshold: `<= 17` → `<= 15`
- `GATE-01b` MissingFacadeMethod: `missingFacadeMethod.size <= 12` → `<= 10`
- Update comments to reference Phase 33

`SkipReason.scala` comment on `MissingFacadeMethod`:
- Update: "Post-Phase-32 floor: 2 cases (zip + zipWithNext)" → "Post-Phase-33 floor: 0 production-scope cases (zip/zipWithNext now generate; remaining 10 entries are structural-inherent)"

## State of the Art

| Old Approach | Current Approach After Phase 33 | When Changed | Impact |
|--------------|--------------------------------|--------------|--------|
| `arguments.size <= 2` in `isSimpleType` blocks Function2 | `arguments.nonEmpty` allows any arity | Phase 33 | zip/zipWithNext (+ any future Function2 methods) pass filter |
| `adaptFunctionArg` falls through to raw lambda for arity >= 2 | `functionNWrapper` called for arity 2-22 | Phase 33 | Function2 parameters correctly wrapped in anonymous-class bridge |
| zip/zipWithNext in `missingJvmClassMethods` | Both entries removed | Phase 33 | Methods reach generation pipeline |
| MissingFacadeMethod avoidable floor: 12 | MissingFacadeMethod avoidable floor: 0 (production scope) | Phase 33 | MissingFacadeMethod completely resolved for v2.5 production scope |

## Open Questions

1. **Should `MissingFacadeMethod.isAvoidable` flip to `false` after Phase 33?**
   - What we know: After Phase 33, zip/zipWithNext generate. The 10 remaining `missingJvmClassMethods` entries are: 2 (maxWithOrNull/minWithOrNull — deprecated-removed, structural) + 8 (contentEquals/contentDeepEquals ArraysKt — runtime shim covers these). All are inherent-by-rationale.
   - What's unclear: Whether the enum flip should happen in Phase 33 or Phase 34 (which does final gate checks).
   - Recommendation: The planner should flip `isAvoidable` to `false` in Phase 33 if all avoidable MissingFacadeMethod entries across 4 jars reach 0 after the fixes. The `SkipReductionTest.SKIP-08a` avoidable count will confirm this.

2. **Will `arguments.nonEmpty` accidentally allow non-inline function-type params?**
   - What we know: The outer condition `ext.isInline &&` still gates the function-type parameter allowance to inline functions only. Non-inline extension functions with function-type params were never generated (no bridge in the non-inline path). The change from `<= 2` to `nonEmpty` only widens WITHIN the `ext.isInline` sub-path.
   - Recommendation: No regression expected. Compile-test is the final safety net.

3. **Function3+ bridge latent enablement**
   - What we know: With `arguments.nonEmpty` in `isSimpleType` and `arity <= 22` in `adaptFunctionArg`, Function3+ lambdas WOULD pass through the filter chain if any Kotlin extension uses them. Currently none do in the 4-jar production scope.
   - What's unclear: Is it preferable to add a comment noting this latent support, or to keep the `<= 22` ceiling explicit as documentation of intentional future scope?
   - Recommendation: Leave `arity <= 22` in the new `adaptFunctionArg` branch with a comment "Function2+ supported; 22 is the Kotlin FunctionN ceiling." This documents that the ceiling is architectural (Kotlin's FunctionN cap), not an artificial limitation.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | munit (FunSuite) |
| Config file | plugin/build.sbt + example/build.sbt |
| Quick run command | `sbt "plugin/testOnly kotlininterop.MilestoneGateTest kotlininterop.SkipReductionTest"` |
| Full suite command | `sbt plugin/test example/test runtime/test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| FUNC2-01 | `adaptFunctionArg` produces Function2 bridge for arity-2 params | plugin unit | `sbt "plugin/testOnly kotlininterop.CodeGeneratorTest"` | ❌ Wave 0: add assertion |
| FUNC2-02 | zip(transform) extension generated with Function2 bridge body | plugin integration | `sbt "plugin/testOnly kotlininterop.MilestoneGateTest"` | ❌ Wave 0: add GATE-01e assertion |
| FUNC2-03 | zipWithNext(transform) extension generated with Function2 bridge body | plugin integration | same | ❌ Wave 0: add GATE-01e assertion |
| FUNC2-04 | MissingFacadeMethod avoidable count drops by 2 (was 12, now <= 10) | SkipReductionTest | `sbt "plugin/testOnly kotlininterop.SkipReductionTest"` | ✅ update threshold |
| Runtime | zip("abc", "123", (c, d) => c.toString + d.toString) returns correct list | example munit | `sbt "example/testOnly *Function2BridgeTest*"` (new) | ❌ Wave 0 |
| Runtime | zip empty + single-char edge cases | example munit | same | ❌ Wave 0 |
| Runtime | zipWithNext("hello", (a, b) => ...) returns adjacent pairs | example munit | same | ❌ Wave 0 |
| Runtime | zip/zipWithNext with Int result type | example munit | same | ❌ Wave 0 |
| Runtime | zip/zipWithNext with custom data type result | example munit | same | ❌ Wave 0 |
| Compile | Generated bridge compiles under -Yexplicit-nulls | compile-test (auto) | `sbt "example/compile"` | ✅ automated |

### Plugin Test: Bridge Content Assertions (Wave 0 gap)

Add to `MilestoneGateTest` (new `GATE-01e` test or appended to existing GATE-01d):
```scala
test("GATE-01e: FUNC2-02..03 zip/zipWithNext generated extensions contain Function2 bridge"):
  val textFile = pipelineFiles("kotlin_text_extensions.scala")
  assert(textFile.contains("Function2"),
    "FUNC2-02/03: Function2 bridge missing in kotlin_text_extensions.scala")
  assert(textFile.contains("zipWithNext") && textFile.contains("transform"),
    "FUNC2-03: zipWithNext(transform) extension missing")
  assert(textFile.contains("zip") && textFile.contains("other") && textFile.contains("transform"),
    "FUNC2-02: zip(other, transform) extension missing")
```

### Threshold Updates (Wave 0 gap)

`SkipReductionTest.scala`:
- `PostPhaseAvoidableThreshold`: `17` → `15`
- Comment: "15 = post-Phase-33 floor (MissingFacadeMethod:0 production-scope + 5 tolerance)"

`MilestoneGateTest.scala`:
- GATE-01a: `avoidable.size <= 17` → `avoidable.size <= 15`
- GATE-01b MissingFacadeMethod: `missingFacadeMethod.size <= 12` → `<= 10`
- Update comments: "Phase 33 closes FUNC2-01..04 (zip + zipWithNext)"

`SkipReason.scala`:
- Comment on `_: MissingFacadeMethod => true`: update to note Phase 33 closes zip/zipWithNext; remaining entries are structural-inherent

### Runtime Tests: New Example Test File (Wave 0 gap)

New file: `example/src/test/scala/KotlinFunction2BridgeTest.scala` — ≥ 10 munit tests covering:
- `zip(other, transform)`: two non-empty equal-length strings
- `zip(other, transform)`: unequal lengths (shorter determines count)
- `zip(other, transform)`: empty receiver → empty list
- `zip(other, transform)`: single-char strings
- `zip(other, transform)`: transform to Int (char codes)
- `zip(other, transform)`: transform to String (concatenation)
- `zipWithNext(transform)`: multi-char string → adjacent pairs
- `zipWithNext(transform)`: single-char string → empty list
- `zipWithNext(transform)`: two-char string → one pair
- `zipWithNext(transform)`: transform to Int (sum of char codes)

### Sampling Rate
- **Per task commit:** `sbt "plugin/testOnly kotlininterop.MilestoneGateTest kotlininterop.SkipReductionTest"`
- **Per wave merge:** `sbt plugin/test example/test`
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `example/src/test/scala/KotlinFunction2BridgeTest.scala` — covers FUNC2-02/03 runtime verification (≥ 10 tests)
- [ ] Bridge content assertion in `MilestoneGateTest` GATE-01e — covers FUNC2-02/03 plugin-level
- [ ] Threshold updates in `SkipReductionTest.scala` and `MilestoneGateTest.scala` — covers FUNC2-04
- [ ] Comment update in `SkipReason.scala` on `MissingFacadeMethod` case

## Sources

### Primary (HIGH confidence)
- `javap -p -classpath kotlin-stdlib-2.1.20.jar kotlin.text.StringsKt___StringsKt` — confirmed both `zip(CharSequence, CharSequence, Function2)` and `zipWithNext(CharSequence, Function2)` are public static finals
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` lines 1287-1297 — `isSimpleType` filter, `arguments.size <= 2` confirmed as Blocker 1
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` lines 882-902 — `adaptFunctionArg`, `else Term.Name(pName)` confirmed as Blocker 2
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` lines 1203-1213 — `functionNWrapper` existing arbitrary-arity implementation confirmed
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` lines 1163-1201 — `generateTopLevelDelegation` already calls `functionNWrapper(arity, p.name)` for 0-22
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` lines 1361-1368 — `missingJvmClassMethods` entries for zip/zipWithNext confirmed still present
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` lines 176-191 — `allParamTypesMatch` confirmed handles `kotlin/FunctionN → kotlin/jvm/functions/FunctionN` at line 190
- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` lines 202-210 — `mapFunctionType` confirmed handles arbitrary-arity function types generically
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` lines 54-64 — `MissingFacadeMethod.isAvoidable = true` confirmed
- `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` — `PostPhaseAvoidableThreshold = 17`, `MissingFacadeMethod <= 12` confirmed as current floor post-Phase-32
- `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` — `GATE-01a <= 17`, `GATE-01b MissingFacadeMethod <= 12` confirmed
- `.planning/phases/33-function2-bridge/33-CONTEXT.md` — locked decisions, signatures, threshold targets, deferred items

### Secondary (MEDIUM confidence)
- `.planning/phases/19.1-skip-reason-reduction/SKIP-INVESTIGATION.md` — zip/zipWithNext original deferral rationale; "Function2 bridge generator (STRETCH-05, v3 scope)" — now in scope for v2.5
- `.planning/phases/32-inline-body-decomp-expansion/32-RESEARCH.md` — Phase 32 precedent for filter removal + threshold methodology
- `example/src/test/scala/KotlinInlineBodyDecompTest.scala` — existing runtime test pattern for Phase 32 inline bodies

### Tertiary (LOW confidence)
- None. All findings backed by source-level or bytecode evidence.

## Metadata

**Confidence breakdown:**
- JVM static existence: HIGH — confirmed via javap
- Blocker 1 (isSimpleType): HIGH — source-confirmed, exact line cited
- Blocker 2 (adaptFunctionArg): HIGH — source-confirmed, exact fallthrough cited
- Blocker 3 (missingJvmClassMethods): HIGH — source-confirmed, entries read verbatim
- Fix correctness: HIGH — `functionNWrapper` already used for same purpose in `generateTopLevelDelegation`
- BytecodeVerifier no-change: HIGH — line 190 explicitly handles FunctionN
- TypeMapper no-change: HIGH — `mapFunctionType` is arity-agnostic
- Threshold numbers: HIGH — current values read directly from SkipReductionTest + MilestoneGateTest
- `-Yexplicit-nulls` compile-safe: HIGH — anonymous class bridge uses `Any` types; no null-typed positions

**Research date:** 2026-04-29
**Valid until:** 90 days (stable codebase; Kotlin stdlib version pinned at 2.1.20)
