# Pitfalls Research

**Domain:** Kotlin-to-Scala extension generator — skip reason elimination (v2.1)
**Researched:** 2026-04-13
**Confidence:** HIGH (all pitfalls derived directly from codebase analysis and established project invariants)

---

## Critical Pitfalls

### Pitfall 1: Hash-mangled operators — silent wrong-method dispatch at runtime

**Tag:** BLOCKER

**Failure mode:** RUNTIME (compiles, throws at runtime or silently returns wrong value)

**What goes wrong:**
A hash-mangled method like `plus-LRDsOJo` is dispatched via reflection using `getDeclaredMethods.find(m => m.getName == "plus-LRDsOJo")`. The generated code compiles. At runtime, two overloads of `plus` exist in the classfile — the normal `plus(Long): Long` and the mangled `plus-LRDsOJo(Long): Long`. If the param count check `m.getParameterCount == N` is wrong by 1 (forgetting the implicit receiver as first arg on static methods) `find` returns `None` and `.get` throws `NoSuchElementException`. Alternatively, if the wrong arity overload is picked, the wrong value is returned silently.

**Why it happens:**
The existing relay pattern (WrapperGenerator) passes `1 + fn.parameters.size` as `totalJvmParams` because the inline class receiver is the first static parameter. Developers adding new hash-mangled dispatch may forget this offset and use `fn.parameters.size` alone, matching arity-0 methods when arity-1 was intended. The operator also has an aliased `plus` without the hash suffix — both exist in the classfile — so a name-only find could return the non-mangled overload whose actual signature does something entirely different.

**How to avoid:**
Do NOT use `.find(_.getName == jvmName).get` — use `.find(m => m.getName == jvmName && m.getParameterCount == totalJvmParams).get` exactly as the existing `renderConflictingWrapper` does. The `totalJvmParams` must be `1 + fn.parameters.size` for static inline class methods (receiver is param 0). Add a dedicated runtime test for each newly generated mangled operator that asserts the actual return value, not just that it doesn't throw.

**Warning signs:**
- `NoSuchElementException: None.get` at runtime (arity mismatch — find returned None)
- Correct result but wrong value (picked non-mangled overload instead of mangled one)
- Compilation succeeds but the generated body does not reference the hash suffix in quotes

**Phase to address:** InlineClassMangledMethod elimination phase. Introduce runtime integration test alongside the generation logic, not after.

---

### Pitfall 2: Hash-mangled operators — `$minus` bytecode encoding vs actual JVM name

**Tag:** BLOCKER

**Failure mode:** RUNTIME (compiles fine, reflection lookup always fails)

**What goes wrong:**
Backtick-quoted hyphenated identifiers like `` `plus-LRDsOJo` `` in Scala source encode hyphens as `$minus` in bytecode. If you attempt to look up the method using the Scala-encoded name `plus$minusLRDsOJo` via `Class.getDeclaredMethods`, you find nothing — the JVM bytecode actually stores the method as `plus-LRDsOJo` (the Kotlin compiler preserves hyphens verbatim in the class file). This is documented in the KotlinResultTest pattern: the test explicitly uses `callStatic("isSuccess-impl", ...)` not `callStatic("isSuccess$minusimpl", ...)`.

**Why it happens:**
The existing proxy methods in WrapperGenerator's companion object use backtick names in the Scala source (`` def `isFinite-impl`(...) ``) which is correct for the Scala declaration. But if any code path constructs the JVM lookup string from a Scala source identifier (e.g. via reflection on the generated companion object itself, or via `.getClass.getMethod`), it will see `$minus`. The safe path is to embed the literal hyphenated string as a string constant in `getDeclaredMethods.find(_.getName == "plus-LRDsOJo")`, never derive it programmatically from a Scala identifier.

**How to avoid:**
Always pass the JVM method name as a string literal in the reflection lookup, never as `fn.name` post-encoding. Verify in tests by calling `resultCls.getDeclaredMethods.map(_.getName)` and asserting the expected hyphenated name appears directly.

**Warning signs:**
- Reflection lookup returns `None` despite the class existing on the classpath
- Running `getDeclaredMethods.map(_.getName)` in a test shows hyphens, but the lookup string uses `$minus`
- Compilation of the generated wrapper succeeds, runtime always throws `NoSuchElementException`

**Phase to address:** InlineClassMangledMethod elimination phase. Cross-check string literal vs Scala encoding before any commit that uses new reflection lookups.

---

### Pitfall 3: DeprecatedOverload — wrong `isDeprecated` detection causes living method to be skipped

**Tag:** BLOCKER

**Failure mode:** SILENT SKIP (avoidable method never generated; count stays wrong)

**What goes wrong:**
`isDeprecatedWithAlternative` skips a method when `ext.isDeprecated && exists(same-name same-receiver non-deprecated)`. The `isDeprecated` flag comes from ASM scanning for `Lkotlin/Deprecated;` on the JVM method. The v2.1 goal is to generate deprecated methods WITH Scala `@deprecated`. If the generation logic checks `isDeprecated` to decide whether to emit `@deprecated(...)` but accidentally inverts the guard — skipping non-deprecated methods instead — previously-live methods are silently removed. The compile-test will not catch this because the generated file is simply shorter.

**How to avoid:**
The elimination strategy is: stop skipping deprecated methods entirely and instead emit `@deprecated("Use X instead", "")` from Kotlin's `@ReplaceWith`. When removing the `isDeprecatedWithAlternative` skip, add an assertion that the generated output for a known-deprecated function (e.g. a method from kotlin-stdlib with a documented replacement) contains `@deprecated`. If `@ReplaceWith` message is unavailable or malformed, emit `@deprecated("Deprecated in Kotlin", "")` as a safe fallback — do NOT emit a `@deprecated` annotation with an empty or null message, which causes a Scala compiler warning-as-error under `-Wunused` or similar.

**Warning signs:**
- Skip report shows `DeprecatedOverload` count is now zero but total method count did not increase by the expected delta
- The generated file for a known-deprecated function omits `@deprecated` entirely
- `@deprecated(null, "")` in generated source (triggers compiler warning or error)

**Phase to address:** DeprecatedOverload elimination phase.

---

### Pitfall 4: DeprecatedOverload — `@ReplaceWith` expression is Kotlin syntax, not Scala

**Tag:** TAX

**Failure mode:** COMPILE ERROR in generated Scala (compile-test catches it, but wastes a slot)

**What goes wrong:**
Kotlin's `@Deprecated(replaceWith = ReplaceWith("someFunc(this)"))` carries an expression string in Kotlin syntax. If the generator naively embeds this string in `@deprecated(replaceWith.expression, "")`, the Scala compiler receives Kotlin-flavored syntax in the annotation string. Scala's `@deprecated` takes a plain message string, not executable code — so this is actually safe as a message. But if future code tries to embed the expression in the generated method body (as a redirect), Kotlin expressions like `this.newName()` will not compile in Scala.

**How to avoid:**
Use the `@ReplaceWith` expression string only as the `message` argument to Scala `@deprecated`, e.g. `@deprecated("Use ${replaceWith.expression}", "")`. Never attempt to generate a body from the `@ReplaceWith` expression — it is Kotlin syntax. If `replaceWith` is null or empty, fall back to `@deprecated("Deprecated in Kotlin", "")`.

**Warning signs:**
- Generated source contains `@deprecated("someKotlinExpr(self)", "")` — that is fine
- Generated source contains a method body derived from `replaceWith.expression` — that is wrong

**Phase to address:** DeprecatedOverload elimination phase.

---

### Pitfall 5: OperatorName — generating duplicate defs via `operatorMap` for skipped operator names

**Tag:** BLOCKER

**Failure mode:** COMPILE ERROR in generated Scala (duplicate definition)

**What goes wrong:**
`hasOperatorName` currently skips methods whose names start with `component`, `get-`, `set-`, or contain `$`. The v2.1 goal is to generate some of these. `buildMethodDefs` already emits two defs for operator functions — the original name and the Scala operator alias from `operatorMap`. If a method is both in `operatorMap` (e.g. `get` → `apply`) and also present in `hasOperatorName` exclusion (e.g. `get-something`), removing it from the hasOperatorName guard without also checking for name conflicts produces two `apply` methods with identical signatures on the same receiver, which is a compile error.

**How to avoid:**
When eliminating the `OperatorName` skip for a specific name pattern, also audit `buildMethodDefs` + `operatorMap` to ensure the alias name (`apply`, `update`, `unary_+`) does not already exist on the same receiver from another non-skipped method. Run dedup check after extending the operator set. The existing `dedup` function keys on `name + paramTypes` — verify the alias name is included in the dedup key or add a separate alias-dedup pass.

**Warning signs:**
- Compile-test removes a method that should have been generated
- Two generated defs with the same name and same parameter types on the same receiver
- Skip report shows `CompileTestFailure` with "double definition" or "ambiguous" error text

**Phase to address:** OperatorName elimination phase.

---

### Pitfall 6: OperatorName — Kotlin operators without Scala equivalents produce invalid syntax

**Tag:** BLOCKER

**Failure mode:** COMPILE ERROR or SEMANTIC MISMATCH

**What goes wrong:**
Several Kotlin operators have no direct Scala equivalent:
- `rangeTo` (`..` in Kotlin) — no Scala `..` operator, would need to return a Scala `Range` compatible type
- `iterator` — Kotlin uses `for` destructuring; Scala uses `foreach` protocol
- `hasNext` / `next` — Kotlin iterator protocol, clashes with `java.util.Iterator` which Scala code already uses
- `compareTo` (0-param variant on inline classes) — already filtered via `compareTo && parameters.size == 1`
- `inc` / `dec` — `++`/`--` don't exist in Scala; `operatorMap` maps these to `+`/`-` which is semantically wrong (increment returns new value, plus takes an argument)

Generating `inc` → `+` with no parameters creates a `def +(...)` that takes no arguments but the same receiver may also have a genuine `plus` → `+` that takes one argument. Both compile, but the no-arg `+` is semantically `unary_+` not `+`.

**How to avoid:**
Do NOT generate `inc` → `+` or `dec` → `-`. Map `inc` → `unary_+` only if the receiver is a type where that makes sense, otherwise skip as inherent. Only generate operators with a clear, non-ambiguous Scala mapping. The current `operatorMap` already has the correct entries — do not extend it without a runtime test that validates the Scala calling syntax (e.g. `x + y` actually calls the intended JVM method).

**Warning signs:**
- Generated `def +()` with zero parameters on a numeric type (should be `def unary_+()`)
- `operatorMap` contains `"inc" -> "+"` — the `+` alias takes no param but Scala's `+` is binary
- Runtime test: `x.inc()` works but `x + 0` calls `+` and crashes

**Phase to address:** OperatorName elimination phase.

---

### Pitfall 7: NullableReceiver — generating nullable extension method breaks non-nullable overload

**Tag:** BLOCKER

**Failure mode:** COMPILE ERROR (ambiguous overload) or RUNTIME (null deref in non-null path)

**What goes wrong:**
The current skip is: `ext.receiverType.isNullable && ext.parameters.isEmpty`. If this guard is removed to generate `Option`-based or `T | Null`-based extensions, the same receiver type may already have a non-nullable extension block. Scala 3 with `-Yexplicit-nulls` treats `T` and `T | Null` as distinct types. However, if a caller passes a non-null value, Scala may resolve either overload depending on import scope. The `Option`-based approach (`extension (self: Option[T])`) avoids the null clash but adds a new overload on `Option` that may conflict with methods Scala's `Option` already has (e.g. `Option.get`, `Option.contains`).

**How to avoid:**
Generate nullable receivers as `extension (self: T | Null)` (not `Option[T]`), which is distinct from `extension (self: T)` in Scala 3 explicit-nulls mode. Add a compile-test with both the nullable and non-nullable extension in the same file to confirm the compiler accepts both without ambiguity. Do NOT introduce an `Option` receiver unless there is a specific reason — the `Option` approach creates a second implicit conversion surface that may shadow stdlib methods.

**Warning signs:**
- Compile-test removes the newly generated nullable extension (ambiguous overload)
- A test calling the non-nullable method starts failing after the nullable extension is added
- Generated file has two extension blocks on the same Scala type with and without `| Null`

**Phase to address:** NullableReceiver no-arg elimination phase.

---

### Pitfall 8: OverloadConflict / PrimitiveArrayAmbiguity — skip reason declared but never emitted

**Tag:** BLOCKER (for correct skip reporting) / TAX (for actual generation)

**Failure mode:** SILENT WRONG BEHAVIOR — methods that should be tagged as `OverloadConflict` currently fall through to other skip reasons or compile-test failure

**What goes wrong:**
`SkipReason.OverloadConflict` and `SkipReason.PrimitiveArrayAmbiguity` are declared in the `SkipReason` enum but are never emitted anywhere in CodeGenerator. Methods that produce these conditions are currently being caught by: (a) the `ComparatorParam` guard for the specific `maxWith`/`minWith`/`sortWith`/`sortedWith` set, (b) compile-test failure for others, or (c) falling through silently. When the v2.1 phase tries to "resolve via disambiguation", it needs to identify these methods first — but the skip report shows 0 for both categories, making them invisible.

**How to avoid:**
Before attempting to eliminate these categories, first wire the detection: add emission of `OverloadConflict(methodName)` for any method where dedup causes a method with a different signature to be silently dropped (the current `dedup` function drops duplicates silently without recording a reason). Similarly wire `PrimitiveArrayAmbiguity` for the remaining primitive array + comparator combinations. Once the skip report shows actual counts, the elimination work has a defined scope.

**Warning signs:**
- Skip report shows `OverloadConflict: 0` and `PrimitiveArrayAmbiguity: 0` but you know conflicts exist
- `dedup` drops a method silently — no skip reason recorded anywhere
- The v2.1 milestone tries to "eliminate" a category that shows 0 in the report but the root cause still exists

**Phase to address:** Must be the FIRST sub-phase of OverloadConflict / PrimitiveArrayAmbiguity work — wire detection before attempting elimination.

---

### Pitfall 9: Overload conflict resolution — disambiguation generates ambiguous overloads that compile but confuse callers

**Tag:** BLOCKER

**Failure mode:** COMPILE ERROR at call site (not in generated code itself)

**What goes wrong:**
A disambiguation strategy might generate two methods with the same Scala name but different parameter types: `def sortWith(comparator: java.util.Comparator[Int])` and `def sortWith(comparator: java.util.Comparator[Integer])`. Both compile in the generated extension file. But at a call site where the caller writes `arr.sortWith(Comparator.naturalOrder())`, Scala's overload resolution fails with "ambiguous overload" because `Comparator.naturalOrder()` satisfies both `Comparator[Int]` and `Comparator[Integer]` under the implicit boxing. Compile-test validates the generated file in isolation — it does not test call sites.

**How to avoid:**
For each disambiguation, write a call-site test in the example module (where actual usage occurs) that exercises the disambiguated method with a concrete argument. Verify the test compiles AND calls the correct JVM method. Prefer renaming one overload (e.g. `sortWithBoxed`) over generating two identically-named overloads, unless Kotlin's API guarantees only one is useful in practice.

**Warning signs:**
- Generated file compiles cleanly but example integration tests start failing with "ambiguous overload"
- Two generated defs with the same name where parameter types differ only by boxed vs unboxed primitive
- `dedup` key collision that was previously silently dropped is now exposed as two distinct defs

**Phase to address:** OverloadConflict elimination phase. Each disambiguated pair needs a call-site test.

---

### Pitfall 10: MissingFacadeMethod/Class — generating a method that calls a non-existent static

**Tag:** BLOCKER

**Failure mode:** COMPILE ERROR caught by compile-test, but wastes a compile-test slot and inflates `CompileTestFailure` counts

**What goes wrong:**
`missingJvmClassMethods` and `skipContainingClasses` are hardcoded maps. When the v2.1 phase attempts to eliminate `MissingFacadeMethod` skips by adding code to handle the missing facade, a developer may try generating the method anyway and rely on compile-test to catch it if the facade is truly missing. This is the wrong approach: the compile-test is a safety net for unexpected failures, not a trial-and-error oracle. Intentionally generating methods known to hit a missing facade inflates `CompileTestFailure` counts and obscures other real failures.

**How to avoid:**
Before removing an entry from `missingJvmClassMethods` or `skipContainingClasses`, verify via `Class.forName` + `getDeclaredMethods` that the static method actually exists in the loaded classfile. Only remove the skip entry when the method is confirmed present. If the method is genuinely absent from the facade (e.g. `ByteStreamsKt.inputStream` was inlined away), keep the entry — it is an inherent skip, not an avoidable one.

**Warning signs:**
- `CompileTestFailure` count increases after supposedly "fixing" a facade gap
- `NoSuchMethodException` in a runtime test for a method claimed to be unblocked
- The method appears in Kotlin metadata but not in `getDeclaredMethods` output

**Phase to address:** MissingFacadeMethod/Class elimination phase. Probe existence before generating.

---

### Pitfall 11: BoxingMismatch — fixing one site triggers a previously-suppressed failure at another site

**Tag:** BLOCKER

**Failure mode:** COMPILE ERROR in a previously clean file (regression)

**What goes wrong:**
`hasReturnTypeBoxingIssue` currently blocks methods returning `ClosedFloatingPointRange`, `OpenEndRange`, or `ClosedRange` with primitive type args. If the v2.1 phase adds these types to `javaGenericContainers` (so `needsBoxing` is true for them), the `toScalaTypeBoxed` path fires for the return type. This changes the declared Scala return type of the method. Any existing test that imports and uses the return type will see a changed API. Additionally, `needsBoxing` is a `||`-chain — adding one new condition to it can make it true for methods where it was previously false, activating the boxed path and changing type signatures for unrelated methods that happened to match the new condition.

**How to avoid:**
Do not add new types to `javaGenericContainers` without reviewing which OTHER methods will have their `needsBoxing` flag flipped. Run the full test suite after every addition to the container set. For `BoxingMismatch` elimination specifically: prefer fixing the boxing at the individual method level (add the specific method's return type to `hasReturnTypeBoxingIssue` logic) rather than broadening `javaGenericContainers`.

**Warning signs:**
- A previously-green test fails with a type mismatch after a `javaGenericContainers` change
- `needsBoxing` is true for a method that previously generated as non-boxed, changing its signature
- Integration tests that worked on `ClosedRange[Int]` receivers start failing

**Phase to address:** BoxingMismatch elimination phase. Add before/after method count assertions to detect unintended signature changes.

---

### Pitfall 12: ScalaBuiltinShadow — over-broad or under-broad shadowing detection

**Tag:** BLOCKER for incorrect shadowing, TAX for missed cases

**Failure mode:** COMPILE ERROR (Scala built-in collision) or silent method loss (over-filtering)

**What goes wrong:**
The v2.1 plan introduces `ScalaBuiltinShadow` as a new `SkipReason` for `Int.toInt`-style collisions (the known example from v1.1 Known Limitations: "Unsigned type relay dispatch: method name collisions with Scala built-ins"). A naïve implementation enumerates Scala built-in method names as a hardcoded `Set[String]` and skips any extension whose name matches. The risk is two-sided:

1. **Under-broad:** `Any.toString`, `AnyVal.toInt`, `AnyVal.toLong`, etc. exist on the built-in type. An extension named `toString` on `Int` is a collision. But `toString` on a custom `MyResult` type is NOT a collision. The shadow check must be receiver-type-aware, not just name-aware.
2. **Over-broad:** A hardcoded set of "Scala built-in names" is incomplete and changes between Scala versions. In Scala 3.8.3, `AnyVal` has: `toByte`, `toShort`, `toInt`, `toLong`, `toFloat`, `toDouble`, `toChar`. But `String` has many additional methods. If the set includes `length`, any extension named `length` on any receiver is incorrectly skipped.

**How to avoid:**
The shadow check must be `(receiverScalaType, methodName)` pairs, not just `methodName`. Enumerate the built-ins per receiver type: for `Int`/`Long`/etc. the AnyVal set is small and stable. Do NOT attempt to dynamically enumerate built-ins via `classOf[Int].getMethods` — that returns Java `int` methods (boxed), not Scala unboxed extension methods. Use a hardcoded per-type map (e.g. `scalaBuiltinsByType: Map[String, Set[String]]`) populated from the Scala 3 spec for AnyVal types. For non-AnyVal types (String, List, etc.), skip shadow detection — extension methods on reference types rarely collide meaningfully.

**Warning signs:**
- An extension named `toInt` on a non-numeric type is incorrectly skipped
- A method named `length` on `String`-receiver that IS a legitimate Kotlin extension gets skipped
- Skip report shows `ScalaBuiltinShadow` count far higher than the 4-6 known collision names

**Phase to address:** ScalaBuiltinShadow detection phase. Start with known collisions only (`toInt`/`toLong`/`toByte`/`toShort`/`toFloat`/`toDouble` on AnyVal-mapped receivers), do not generalize until the known cases are correct.

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| Widen `hasOperatorName` exclusion to cover all edge cases | Avoids compile errors for new operators | Leaves more methods ungenerated; hides future fixable cases | Never — prefer explicit case-by-case handling |
| Add new entries to `missingJvmClassMethods` without runtime probe | Fast skip of problematic methods | Inherent vs. avoidable skips become indistinguishable | Only when method is confirmed absent from classfile |
| Rely on compile-test to catch disambiguation errors instead of call-site tests | Faster generation loop | Ambiguous overloads at call sites are missed entirely | Never for overload conflicts |
| Broaden `javaGenericContainers` to fix one BoxingMismatch | Eliminates one skip | Flips `needsBoxing` for unrelated methods, changes signatures | Only when full test suite passes after the change |
| Use a name-only (not receiver-aware) `ScalaBuiltinShadow` set | Simple implementation | Over-skips legitimate extensions on non-numeric receivers | Never |

---

## Integration Gotchas

| Integration Point | Common Mistake | Correct Approach |
|-------------------|----------------|------------------|
| Reflection lookup for hash-mangled operators | Use `fn.name` from Kotlin metadata directly in string literal | Verify `fn.name` matches the exact JVM method name (hyphens verbatim, no `$minus`) |
| `renderConflictingWrapper` for new mangled operators | Forget `1 + fn.parameters.size` offset for static inline class methods | Copy the `totalJvmParams = 1 + fn.parameters.size` pattern from existing proxy blocks |
| Two-pass compile-test with new wrapper types | Add new inline class type without wiring `conflictingClassProxyObjects` | All three WrapperGenerator volatile maps must be updated together: `classesWithOpaqueWrapper`, `conflictingClassProxyObjects`, `inlineClassPropNames` |
| DeprecatedOverload generation with `@deprecated` | Omit the `@deprecated` annotation on the generated def | The method must carry `@deprecated` to preserve API compatibility signal; otherwise Scala callers get no warning |
| ScalaBuiltinShadow detection on relay types | Check name against all-receivers set instead of per-receiver | Relay types extend the underlying type (e.g. Long) — shadow check must use the underlying type's built-ins, not the Kotlin type name |
| `dedup` after OverloadConflict wiring | `dedup` silently drops the second overload without recording a reason | Wire `OverloadConflict` emission inside `dedup` before any disambiguation logic |

---

## "Looks Done But Isn't" Checklist

- [ ] **Hash-mangled operators:** Runtime test asserts actual return value (not just no exception) — verify for each new operator
- [ ] **DeprecatedOverload:** Generated `@deprecated` annotation appears in the output file — verify by grepping generated source
- [ ] **OperatorName:** Scala alias `def +(...)` does not duplicate an existing non-alias def with same name/arity — run dedup check
- [ ] **NullableReceiver:** Non-nullable extension on same receiver still compiles after nullable extension added — add both to compile-test input
- [ ] **OverloadConflict:** Skip report shows non-zero `OverloadConflict` count BEFORE elimination work begins — if still 0, wiring is missing
- [ ] **ScalaBuiltinShadow:** Skip count matches exactly the known `toInt`/`toLong` family collisions — investigate any excess
- [ ] **BoxingMismatch:** Full integration test suite passes (not just compile-test) after any `javaGenericContainers` change
- [ ] **MissingFacade:** Each removed entry from `missingJvmClassMethods` has a corresponding `getDeclaredMethods` probe confirming method presence

---

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| Hash-mangled operators: wrong arity in reflection | InlineClassMangledMethod phase | Runtime test asserting return value for each new operator |
| Hash-mangled operators: `$minus` encoding confusion | InlineClassMangledMethod phase | Assert JVM method name (with hyphen) appears in `getDeclaredMethods` output |
| DeprecatedOverload: wrong isDeprecated guard inversion | DeprecatedOverload phase | Grep generated file for `@deprecated`; assert count matches known deprecated functions |
| DeprecatedOverload: ReplaceWith as Kotlin syntax in body | DeprecatedOverload phase | Generated body must NOT contain `replaceWith.expression` — only as message string |
| OperatorName: duplicate alias defs | OperatorName phase | `dedup` key must cover alias names; compile-test must see no double-definition errors |
| OperatorName: operators without Scala equivalent | OperatorName phase | Each new operator mapping has a call-site test with correct Scala syntax |
| NullableReceiver: breaks non-nullable overload | NullableReceiver phase | Compile-test input includes both nullable and non-nullable extension on same receiver |
| OverloadConflict/PrimitiveArrayAmbiguity: never emitted | Wiring sub-phase (first) | Skip report shows non-zero counts after wiring, before elimination |
| Overload disambiguation: ambiguous at call site | OverloadConflict phase | Call-site tests in example module, not just compile-test of generated file |
| MissingFacade: relying on compile-test as oracle | MissingFacade phase | `Class.forName` + `getDeclaredMethods` probe before removing skip entry |
| BoxingMismatch: ripple from broadening javaGenericContainers | BoxingMismatch phase | Full suite (not just compile-test) after each container set change |
| ScalaBuiltinShadow: over-broad name-only check | ScalaBuiltinShadow phase | Skip count equals exactly known AnyVal collisions on numeric relay receivers |

---

## Sources

- `/Users/bkozak/IdeaProjects/kettle/plugin/src/main/scala/kotlininterop/SkipReason.scala` — enum definition; `OverloadConflict` and `PrimitiveArrayAmbiguity` confirmed never emitted
- `/Users/bkozak/IdeaProjects/kettle/plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — skip filter chain, `hasOperatorName`, `isDeprecatedWithAlternative`, `hasReturnTypeBoxingIssue`, `dedup`, `javaGenericContainers`
- `/Users/bkozak/IdeaProjects/kettle/plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` — `renderConflictingWrapper`, `primBoxed`, `castInvoke`, `totalJvmParams` pattern
- `/Users/bkozak/IdeaProjects/kettle/example/src/test/scala/KotlinResultTest.scala` — establishes the `$minus` encoding vs JVM name distinction
- `/Users/bkozak/IdeaProjects/kettle/.planning/MILESTONES.md` — v1.1 Known Limitations: toComponents lambda FunctionN incompatibility, unsigned type relay name collisions
- `/Users/bkozak/IdeaProjects/kettle/.planning/PROJECT.md` — project invariant ("Generator NEVER produces code that doesn't compile"), Key Decisions table

---
*Pitfalls research for: kettle v2.1 Skip Reasons → Zero*
*Researched: 2026-04-13*
