# Architecture Research

**Domain:** Kotlin-to-Scala code generator — skip-reason elimination
**Researched:** 2026-04-13
**Confidence:** HIGH (derived entirely from reading the current source)

## System Overview

```
Jars on disk
    │
    ▼
┌──────────────────────────────────────────────────────────────────┐
│  MetadataReader.scanJarFull                                       │
│  Reads @kotlin.Metadata annotations via ASM.                     │
│  Produces: List[KotlinExtensionFunction] (incl. isDeprecated),   │
│            List[InlineClassInfo]                                  │
└────────────────────────┬─────────────────────────────────────────┘
                         │
                         ▼ (Step 1.5) TypeMapper.registerInlineClasses
                             BytecodeVerifier.registerInlineClasses
                         │
                         ▼ (Step 1.7)
┌──────────────────────────────────────────────────────────────────┐
│  WrapperGenerator.generate                                        │
│  Produces wrapper .scala files, populates volatile registries:   │
│    classesWithOpaqueWrapper, conflictingClassProxyObjects,       │
│    conflictingClassUnderlyingTypes, inlineClassPropNames         │
└────────────────────────┬─────────────────────────────────────────┘
                         │
    ┌────────────────────┴───────────────────────────┐
    ▼                                                ▼
BytecodeVerifier.collectStaticMethods        InlineDecompiler.decompileJar
Produces Set[StaticMethod]                   Produces Map[(cls,name,arity), BodyPattern]
    │                                                │
    └──────────────────┬─────────────────────────────┘
                       │ (Step 4) BytecodeVerifier.verify → List[verified]
                       ▼
┌──────────────────────────────────────────────────────────────────┐
│  CodeGenerator.generateFilesFull                                  │
│  Filter chain (trackFilter pipe):                                 │
│    ObjectMethod → InternalOrUnsupported → InlineClassMangled     │
│    → UnboundTypeParam → OperatorName → LambdaInnerClass          │
│    → nullable-receiver-args filter → compareTo(1) filter         │
│    → ComparatorParam → BoxingMismatch → NothingType              │
│    → NullableReceiver → hasUnboundTypeParams → FunctionReceiver  │
│    → OutVarianceArray → NonLastVararg → MissingFacadeClass/Method│
│    → DeprecatedOverload                                           │
│  Produces Map[String, String] (fileName → Scala source)          │
└────────────────────────┬─────────────────────────────────────────┘
                         │
                         ▼
┌──────────────────────────────────────────────────────────────────┐
│  CompileTestHarness.validateWithWrappers                          │
│  Pass 1: compile wrapper files → tmpWrappersOut                  │
│  Pass 2: compile extension files with tmpWrappersOut on classpath│
│  Removes failing defs via scalameta; records CompileTestFailure  │
│  Produces CompileTestResult (cleanedFiles, failures, warning)    │
└──────────────────────────────────────────────────────────────────┘
```

## Component Responsibilities

| Component | File | Responsibility |
|-----------|------|----------------|
| MetadataReader | MetadataReader.scala | Parse @kotlin.Metadata; produce KotlinExtensionFunction with isDeprecated, isOperator, isInline, typeParameters |
| BytecodeVerifier | BytecodeVerifier.scala | Collect public static methods from JVM bytecode; verify metadata-declared functions against actual JVM signatures; own inlineClassJvmTypes registry |
| InlineDecompiler | InlineDecompiler.scala | Decompile inline function bodies into BodyPattern; supports Delegation, ChainedCall, ComparisonConditional, ConditionalSelf, Constructor, FieldAccess |
| WrapperGenerator | WrapperGenerator.scala | Generate opaque type wrapper .scala files; populate volatile registries read by CodeGenerator; handle conflicting-classfile relay pattern |
| CodeGenerator | CodeGenerator.scala | Filter chain that removes unmappable methods with SkipReasons; scalameta tree construction; -impl static dispatch, operator alias generation |
| CompileTestHarness | CompileTestHarness.scala | Two-pass Scala 3 Driver invocation; per-def failure extraction via scalameta; type-alias fallback substitution for failed wrappers |
| GeneratorMain | GeneratorMain.scala | Top-level orchestration; step sequencing; cache check; skip report; writes output files |
| Model | Model.scala | Data classes: KotlinExtensionFunction, KotlinParam, KotlinType, InlineClassInfo, KotlinTypeParam |

## Integration Points Per Skip Category

This is the core deliverable. Each section identifies which pipeline components need to change, what new data/components are required, and how CompileTestHarness validates the result.

---

### InlineClassMangledMethod (e.g. `plus-LRDsOJo`)

**Current behaviour:** CodeGenerator filter chain — the pipe at line 120–126 in CodeGenerator.scala — drops any `KotlinExtensionFunction` where `name.contains("-") && !name.endsWith("-impl") && containingClass == receiverType.className`.

**Target behaviour:** Generate the method via runtime reflection (same pattern as the existing -impl proxy mechanism in WrapperGenerator).

**Components modified:**

- `WrapperGenerator.renderWrapper` and `renderConflictingWrapper` — extend the proxyBlock generation to include hash-mangled operator methods, not just `-impl` methods. Currently `implMethods` passed to `generate()` is filtered in `GeneratorMain` to only `fn.name.endsWith("-impl")` (line 56–58). Extend that filter to also include mangled names (`fn.name.contains("-") && !fn.name.endsWith("-impl")`).
- `GeneratorMain` — widen the `implMethodsByClass` collection predicate from `fn.name.endsWith("-impl")` to `fn.name.endsWith("-impl") || (fn.name.contains("-") && fn.containingClass == fn.receiverType.className)`.
- `CodeGenerator` filter chain — remove the InlineClassMangledMethod skip step once the proxy mechanism covers these methods. The dispatch body generator for -impl at `buildMethodDef` (line 391–439) already handles backtick-quoted JVM names like `` `plus-LRDsOJo` ``; mangled methods route through the same code path.

**Data flow change:** No new fields on `KotlinExtensionFunction`. The mangled method already arrives in metadata as a member function (`containingClass == receiverType.className`). The only change is widening what the `implMethodsByClass` map collects.

**WrapperGenerator registry dependency:** `conflictingClassProxyObjects` must be populated before `GeneratorMain` calls `BytecodeVerifier.verify` (it already is — step 1.7 precedes step 2). No ordering change needed.

**CompileTestHarness validation:** Mangled-name methods will appear in wrapper companion objects as reflection proxy defs with backtick-quoted names. Pass 1 compiles wrapper files. Pass 2 compiles extension files that call the proxy. Any remaining failures are caught by the per-def removal logic.

**Build order constraint:** Must be done after confirming the -impl proxy pattern works correctly on the full jar set (it already does in v2.0), because this is a direct extension of that mechanism.

---

### DeprecatedOverload

**Current behaviour:** `CodeGenerator.isDeprecatedWithAlternative` (line 957–960) drops the entire `KotlinExtensionFunction` when `ext.isDeprecated && all.exists(other => same name/receiver, !other.isDeprecated)`. When no non-deprecated alternative exists, the method still passes this filter and gets generated without annotation.

**Target behaviour:** Generate deprecated methods — even those with a non-deprecated alternative — with a `@deprecated` annotation attached to the generated `def`.

**Components modified:**

- `CodeGenerator.buildMethodDef` — when `fn.isDeprecated`, prepend `Mod.Annot(Init(...))` for `@deprecated("Use X instead", "")` to the `mods` list passed to `defDef`. The Scala `@deprecated` annotation accepts `(message: String, since: String)`.
- `CodeGenerator` filter chain — remove the `isDeprecatedWithAlternative` filter step (or replace it with a no-op). The `DeprecatedOverload` SkipReason case can be retired.
- `SkipReason` — `DeprecatedOverload` becomes an inherent-skip only if there's a JVM overload conflict that cannot be resolved; otherwise retire it.

**Data flow change:** `KotlinExtensionFunction.isDeprecated` already exists (populated by `MetadataReader` at line 226). No new fields needed.

**Overload conflict sub-case:** A deprecated overload that has the same Scala signature as the non-deprecated version (after Kotlin parameter defaults are erased) will still cause ambiguity. For these, `DeprecatedOverload` remains valid. The filter should become: skip only when the signatures would be identical at the Scala call site, not just when both versions share a name.

**CompileTestHarness validation:** Scala `@deprecated` does not cause compilation errors — only warnings (which the Dotty Driver does not surface through `SimpleReporter.report` at ERROR level). So compile-test passes; no special handling needed.

**Build order constraint:** `isDeprecated` field is populated at MetadataReader time, so no upstream change is required. This category can be tackled independently.

---

### NullableReceiver (no-arg extension on nullable receiver)

**Current behaviour:** CodeGenerator filter at line 167–170 — drops `KotlinExtensionFunction` where `ext.receiverType.isNullable && ext.parameters.isEmpty`. These are typically `.isNullOrEmpty()`, `.isNullOrBlank()` etc., which have a nullable receiver type `String?`.

**Target behaviour:** Generate these via an `Option`-based extension or a nullable-safe Scala extension that accepts `String | Null`.

**Components modified:**

- `CodeGenerator` filter chain — remove the `NullableReceiver` skip step.
- `CodeGenerator.buildMethodDef` — detect `fn.receiverType.isNullable && fn.parameters.isEmpty` and emit a different dispatch pattern. Two options:
  - Option A: Emit `extension (self: ReceiverType | Null)` block. Works under `-Yexplicit-nulls` which is already enabled; the JVM dispatch call is unchanged.
  - Option B: Wrap in `Option(self).map(...)`. Less idiomatic for zero-arg methods.
  - **Recommended: Option A**. The receiver type `String | Null` is valid Scala 3 under explicit nulls. The static delegate call `StringsKt.isNullOrEmpty(self)` still accepts null at JVM level.
- `TypeMapper.toScala` — may need a variant that renders `KotlinType(isNullable=true)` as `T | Null` for receiver position. Currently `toScala` drops nullability for most types. A new `toScalaNullable` function that emits `T | Null` would be cleaner than modifying the existing one.

**Data flow change:** No new fields. `KotlinType.isNullable` is already populated.

**CompileTestHarness validation:** `String | Null` in an extension receiver position compiles under `-Yexplicit-nulls`. Any method that can't be expressed this way fails compile-test and falls back to per-def removal.

**Build order constraint:** None. Independent of other categories. However, since this changes how TypeMapper renders nullable types, implement and test in isolation before merging with other TypeMapper changes.

---

### OperatorName (`component1`, `get-X`, `set-X`, `$`-containing names)

**Current behaviour:** `CodeGenerator.hasOperatorName` (line 1143–1144) drops methods whose names start with `component`, `get-`, `set-`, or contain `$`.

**Target behaviour:** Split into sub-cases with different treatments:

- `componentN` destructuring operators — generate as `def componentN(): T`. These are simple static delegates. The filter is overly broad.
- `get-X` and `set-X` property-style operators — these are rare; evaluate case by case.
- `$`-containing names — keep as SkipReason.InternalOrUnsupported (these are Kotlin compiler artifacts).

**Components modified:**

- `CodeGenerator.hasOperatorName` — narrow the predicate. Remove `component` from the broad pattern. `componentN` (where N is a digit) is a valid Kotlin destructuring operator that should generate `def component1()` etc.
- `CodeGenerator` filter chain — the OperatorName skip step becomes narrower; `componentN` methods pass through.
- `CodeGenerator.buildMethodDef` — no change needed; `componentN` dispatch follows the standard static-delegate path.
- `SkipReason.OperatorName` — retained for `get-X`, `set-X`, and `$`-names; `componentN` is no longer skipped.

**Data flow change:** None.

**CompileTestHarness validation:** `def component1()` compiles normally. The compile-test catches any edge cases (e.g. duplicate `component1` across receiver merge).

**Build order constraint:** Independent. The `$`-containing-name guard is separate from the -impl member function guard already in place; no interaction.

---

### BoxingMismatch (ClosedFloatingPointRange, OpenEndRange with primitive type args)

**Current behaviour:** `CodeGenerator.hasReturnTypeBoxingIssue` (line 1131–1138) drops methods that return `ClosedFloatingPointRange<Double>`, `OpenEndRange<Int>` etc.

**Target behaviour:** Fix root cause — emit the correct boxed Scala type for these return types so the JVM delegation call type-checks.

**Components modified:**

- `TypeMapper` — add `ClosedFloatingPointRange`, `OpenEndRange`, and `ClosedRange` to the `javaGenericContainers` set inside `CodeGenerator` (they already exist there at line 1077) **and** ensure `toScalaTypeBoxed` maps their primitive type args to boxed equivalents. The root issue is that `toScalaTypeBoxed` boxes args for generic containers but the return-type check (`hasReturnTypeBoxingIssue`) fires before the boxed mapper is applied. The fix: remove `hasReturnTypeBoxingIssue` from the filter chain and rely on `needsBoxing` + `toScalaTypeBoxed` to handle these types correctly.
- `CodeGenerator.hasReturnTypeBoxingIssue` — delete or narrow. The `needsBoxing` flag at line 449–458 checks `fn.returnType.arguments` for primitive args — add the three problematic return type classes to `javaGenericContainers` so `hasJavaContainerPrimitiveBoxing` catches them, which triggers `needsBoxing = true`, which routes through `toScalaTypeBoxed`.
- `CodeGenerator` filter chain — remove the `BoxingMismatch` skip step once `toScalaTypeBoxed` handles these return types. `BoxingMismatch` SkipReason becomes inherent-only for genuinely irresolvable cases.

**Data flow change:** None. The fix is entirely within CodeGenerator's type mapping logic.

**CompileTestHarness validation:** After removing the filter, any method that still fails to compile (e.g. because the boxed return type doesn't match the static method's erased type) will be caught by compile-test and recorded as `CompileTestFailure`. This is the correct safety net.

**Build order constraint:** Should be done before addressing `OverloadConflict` because `ClosedRange` overlaps with primitive array receivers that also appear in overload scenarios.

---

### MissingFacadeMethod / MissingFacadeClass

**Current behaviour:** `CodeGenerator.missingJvmClassMethods` and `skipContainingClasses` (lines 968–1013) are static Maps with hardcoded entries for specific `(containingClass, methodName)` pairs known to have facade gaps.

**Target behaviour:** Make the facade check dynamic — verify each extension against `staticMethods` at the CodeGenerator stage rather than maintaining a static allowlist of known bad entries. Methods that genuinely have no static JVM method are already filtered out by `BytecodeVerifier.verify` at step 4 in GeneratorMain. The `MissingFacadeMethod` / `MissingFacadeClass` skip exists for methods that **pass** BytecodeVerifier (a static method exists with a matching name) but where the body generation would fail at Scala call site.

**Components modified:**

- `CodeGenerator.missingJvmClassMethods` — audit each entry against the current kotlin-stdlib jar. Entries for `zip`, `zipWithNext`, `maxWith`, `minWith` in SequencesJvmKt were missing because the JVM method requires a Function2 arg that wasn't matched. With the function-type parameter support now in place, these may already pass `BytecodeVerifier.verify`. Remove entries that are no longer needed.
- `CodeGenerator.skipContainingClasses` — same audit. `StringsKt__StringsJvmKt` and `StringsKt___StringsJvmKt` are JVM-only helper classes; verify whether any methods from them are now reachable.
- No new component needed. The fix is incremental removal of hardcoded entries as each is resolved.

**New component (FacadeRegistry) assessment:** Not warranted. The dynamic verification is already done by BytecodeVerifier. What is needed is a pass to validate which hardcoded entries are still necessary versus which are stale.

**Data flow change:** None. The static maps in CodeGenerator are reduced; no new fields or registries.

**CompileTestHarness validation:** Any entry removed that still causes a failure will be caught at compile-test time and reported as `CompileTestFailure`. This is acceptable — the compile-test is precisely the safety net for this.

**Build order constraint:** Should be done after BoxingMismatch fix, because some facade gaps were introduced by incorrect type mappings that are fixed by the BoxingMismatch work.

---

### OverloadConflict

**Current behaviour:** `BytecodeVerifier.verify` already filters out ambiguous overloads via the `ambiguous` check (lines 90–98): if two static methods match the same `(name, arity, receiver, param types)` at JVM level, the one that BytecodeVerifier selects first passes but all others would cause ambiguous Scala overload resolution. The `SkipReason.OverloadConflict` is emitted by... checking the code — it is in SkipReason.scala but is not actively emitted in the current CodeGenerator filter chain (the `isDeprecatedWithAlternative` logic uses `DeprecatedOverload`, not `OverloadConflict`). Searching the codebase confirms `OverloadConflict` is declared but not currently produced. It was likely intended for explicit disambiguation.

**Target behaviour:** Emit the correct `OverloadConflict` reasons where the BytecodeVerifier ambiguity check fires, and for cases where the Scala compiler would still see ambiguity at the call site (not JVM level).

**Components modified:**

- `BytecodeVerifier.verify` — when the `ambiguous` check fires (lines 90–98), instead of silently dropping the method, record the ambiguity reason. Currently the method is dropped silently (returns `false` from the filter). To surface this as `OverloadConflict`, BytecodeVerifier would need to return a richer result type. However, BytecodeVerifier currently returns `List[KotlinExtensionFunction]` (passed through or dropped). **Option:** change `verify` to return `List[Either[SkipReason, KotlinExtensionFunction]]` — but this is a large refactor. **Simpler option:** add a secondary `collectAmbiguousOverloads` method that returns `List[(KotlinExtensionFunction, SkipReason.OverloadConflict)]` for reporting purposes, leaving the filter result unchanged.
- `GeneratorMain` — call `collectAmbiguousOverloads` after `verify` and include the results in `allSkips`.
- Resolution strategies per conflict type:
  - **JVM erasure collision** (two methods same-arity same-erased-types): add a disambiguating suffix parameter. Not viable in general — skip as inherent.
  - **Scala overload resolution collision** (same name, different arity or different typed params): these usually compile fine. Ensure the BytecodeVerifier `isSupertype` check at line 103–106 does not over-fire and drop valid non-ambiguous overloads.

**Data flow change:** Optional new method on BytecodeVerifier; no new model fields.

**CompileTestHarness validation:** Overload conflicts that slip past BytecodeVerifier cause `ambiguous reference` Scala compiler errors, which compile-test catches. The existing per-def removal handles these.

**Build order constraint:** OverloadConflict resolution depends on DeprecatedOverload being handled first (removing deprecated overloads reduces the ambiguity space). Tackle after DeprecatedOverload.

---

### ComparatorParam (primitive array `maxWith`, `minWith`, `sortedWith`, `sortWith`)

**Current behaviour:** CodeGenerator filter at lines 144–151 drops these four methods on all primitive array receivers. The root issue is that `Comparator<T>` at JVM level is a generic interface; when the receiver is `IntArray`, the Comparator parameter erases to `Comparator<Object>` and Scala sees ambiguity between the primitive-specific overloads.

**Target behaviour:** Generate these with explicit `java.util.Comparator[java.lang.Integer]` parameter types (already boxed) so overload resolution is unambiguous.

**Components modified:**

- `CodeGenerator` filter chain — remove the `ComparatorParam` skip step.
- `CodeGenerator.buildMethodDef` — detect `Comparator` parameters on primitive array receivers and apply `toScalaTypeBoxed` to those parameters regardless of the general `needsBoxing` flag. The comparator's type arg (`T` in `Comparator<T>`) must be boxed to `java.lang.Integer` etc. when the receiver is `IntArray`.
- `TypeMapper` — ensure `toScalaTypeBoxed` correctly handles `Comparator<Int>` → `java.util.Comparator[java.lang.Integer]`. The `javaGenericContainers` set does not currently include `java/util/Comparator`. Add it.

**Data flow change:** None.

**CompileTestHarness validation:** After removing the filter, the generated `sortWith(java.util.Comparator[java.lang.Integer])` must compile and the static delegate call must type-check. Compile-test catches failures.

**Build order constraint:** Depends on BoxingMismatch work being complete, since both touch `javaGenericContainers` and `toScalaTypeBoxed`. Tackle in the same phase as BoxingMismatch.

---

### PrimitiveArrayAmbiguity

**Current behaviour:** The filter for `maxWith`, `minWith`, `sortedWith`, `sortWith` in ComparatorParam covers some of this. There may be additional primitive-array methods where multiple JVM overloads exist for different primitive types and Scala sees ambiguity.

**Target behaviour:** Same approach as ComparatorParam — explicit boxing of parameter types on primitive array receivers to disambiguate.

**Components modified:** Same as ComparatorParam — `CodeGenerator` filter chain removal, `buildMethodDef` boxing logic, `TypeMapper` Comparator entry.

**Data flow change:** None.

**CompileTestHarness validation:** Same as ComparatorParam.

**Build order constraint:** Same phase as ComparatorParam.

---

### ScalaBuiltinShadow (new SkipReason to introduce)

**Current behaviour:** Not yet a separate SkipReason. Methods like `Int.toInt()`, `String.length()` that shadow Scala built-ins are currently either passing through (causing compile-test failures) or silently failing inside the ambiguity check.

**Target behaviour:** Add `ScalaBuiltinShadow` to `SkipReason` enum. Detect methods that collide with Scala AnyVal / String built-ins and skip them with this explicit reason.

**Components modified:**

- `SkipReason.scala` — add `case ScalaBuiltinShadow(methodName: String, receiverClass: String)`.
- `CodeGenerator` filter chain — add a new step using a `scalaBuiltinMethods` Set (similar to `objectMethods`) that covers known Scala AnyVal and String intrinsics that cannot be safely overloaded.
- `CodeGenerator` — populate the new Set. Candidates: `toInt`, `toLong`, `toDouble`, `toFloat`, `toByte`, `toShort`, `toChar`, `toBoolean`, `toString`, `length`, `charAt` etc. on their respective receivers.

**Data flow change:** New Set in CodeGenerator; new SkipReason variant.

**CompileTestHarness validation:** These methods currently cause `CompileTestFailure` which is the correct interim behavior. After adding the filter, they are removed before compile-test, improving compile-test signal-to-noise.

**Build order constraint:** Add ScalaBuiltinShadow early — before addressing OperatorName and OverloadConflict — because it cleans up compile-test noise that would otherwise obscure real failures in those categories.

---

## Data Flow Through the Pipeline

```
MetadataReader          BytecodeVerifier         CodeGenerator
─────────────           ────────────────         ─────────────
KotlinExtensionFunction  inlineClassJvmTypes     filter chain
  .isDeprecated ──────────────────────────────►  isDeprecatedWithAlternative
  .isOperator                                    hasOperatorName
  .receiverType.isNullable                       NullableReceiver filter
  .name (contains -)                             InlineClassMangledMethod filter

WrapperGenerator volatile registries
  conflictingClassProxyObjects ─────────────────► buildMethodDef (isConflicting check)
  classesWithOpaqueWrapper ─────────────────────► buildMethodDef (returnTypeHasOpaqueWrapper)
  inlineClassPropNames (currently unused in CG)

GeneratorMain implMethodsByClass filter (line 56–58)
  currently: fn.name.endsWith("-impl")
  v2.1 target: also fn.name.contains("-") && fn.containingClass == fn.receiverType.className
```

## Build Order

The categories have data dependencies that constrain the implementation order:

### Phase 1 (no cross-category dependencies)

1. **ScalaBuiltinShadow** — add new SkipReason + filter. Reduces compile-test noise for all subsequent work.
2. **DeprecatedOverload** — `isDeprecated` field already populated. No upstream changes. Narrows overload space for Phase 2.
3. **NullableReceiver** — isolated TypeMapper change. No dependency on other categories.

### Phase 2 (depends on Phase 1 reducing overload space)

4. **BoxingMismatch + ComparatorParam + PrimitiveArrayAmbiguity** — all touch `javaGenericContainers` and `toScalaTypeBoxed`. Do in one pass to avoid conflicting edits. BoxingMismatch removal must happen first within this group, then ComparatorParam/PrimitiveArrayAmbiguity which build on the same mechanism.

### Phase 3 (depends on Phase 2 boxing fixes)

5. **MissingFacadeMethod / MissingFacadeClass** — audit after boxing fixes; some entries may auto-resolve.
6. **OverloadConflict** — tackle after DeprecatedOverload reduces candidates and after boxing fixes narrow the ambiguity space.

### Phase 4 (depends on WrapperGenerator proxy mechanism)

7. **InlineClassMangledMethod** — extends the existing -impl proxy mechanism in WrapperGenerator. Depends on the proxy mechanism working correctly on the full jar set (established in v2.0).

### Phase 5 (isolated)

8. **OperatorName (componentN narrowing)** — independent filter change. No data dependencies.

## New vs Modified Components

| Category | New Component | Modified Component |
|---|---|---|
| InlineClassMangledMethod | None | GeneratorMain (implMethodsByClass predicate), WrapperGenerator.renderWrapper/renderConflictingWrapper (proxyBlock inclusion), CodeGenerator (remove filter step) |
| DeprecatedOverload | None | CodeGenerator (replace filter with @deprecated annotation emission in buildMethodDef) |
| NullableReceiver | TypeMapper.toScalaNullable (new helper) | CodeGenerator (remove filter, detect nullable receiver in buildExtensionBlock), CompileTestHarness (no change) |
| OperatorName | None | CodeGenerator.hasOperatorName (narrow predicate) |
| BoxingMismatch | None | CodeGenerator (remove hasReturnTypeBoxingIssue filter, add range types to javaGenericContainers) |
| MissingFacadeMethod/Class | None | CodeGenerator (audit and shrink static maps) |
| OverloadConflict | Optional BytecodeVerifier.collectAmbiguousOverloads | GeneratorMain (report ambiguous drops), SkipReason (surface reason) |
| ComparatorParam | None | CodeGenerator (remove filter, box Comparator params), TypeMapper (add Comparator to javaGenericContainers) |
| PrimitiveArrayAmbiguity | None | Same as ComparatorParam |
| ScalaBuiltinShadow | SkipReason.ScalaBuiltinShadow case | CodeGenerator (new scalaBuiltinMethods Set + filter step) |

## Anti-Patterns

### Splitting BoxingMismatch and ComparatorParam Across Phases

Both modify `javaGenericContainers` in CodeGenerator and the `toScalaTypeBoxed` dispatch path in TypeMapper. Implementing one in phase 2 and the other in phase 3 risks merge conflicts and requires retesting the full jar set twice. Do both in one pass.

### Removing Filters Before the Proxy Mechanism Is Proven

The InlineClassMangledMethod category requires the reflection proxy to exist in the wrapper companion before the filter is removed. Removing the CodeGenerator filter before WrapperGenerator emits the proxy would cause every mangled method call to fail compile-test and get dropped — worse than the current skip.

### Using a New FacadeRegistry Object for MissingFacadeMethod

The static maps in CodeGenerator are the right structure for this narrow concern. Introducing a separate FacadeRegistry object adds indirection without benefit — the fix is to shrink the maps, not to encapsulate them.

### Changing BytecodeVerifier.verify Return Type for OverloadConflict Reporting

BytecodeVerifier.verify returns `List[KotlinExtensionFunction]`. Changing the return to `List[Either[SkipReason, KotlinExtensionFunction]]` is a large interface change that touches GeneratorMain and several tests. A separate `collectAmbiguousOverloads` method is a lower-risk extension.

## CompileTestHarness Validation Strategy Per Category

| Category | What Compile-Test Validates |
|---|---|
| InlineClassMangledMethod | Proxy method signatures in wrapper companion; backtick-quoted call in extension body |
| DeprecatedOverload | `@deprecated` annotation compiles; no duplicate-def errors |
| NullableReceiver | `T \| Null` extension receiver compiles under `-Yexplicit-nulls` |
| OperatorName (componentN) | `def component1()` compiles; no conflict with existing defs |
| BoxingMismatch | `ClosedFloatingPointRange[java.lang.Double]` return type matches JVM static |
| MissingFacadeMethod/Class | Removed entries: static call compiles in pass 2 |
| OverloadConflict | Residual ambiguity errors caught per-def and recorded as CompileTestFailure |
| ComparatorParam | `java.util.Comparator[java.lang.Integer]` parameter compiles; call site type-checks |
| ScalaBuiltinShadow | Not validated (removed before compile-test); improves signal of other failures |

## Sources

All findings derived from direct source reading of:
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` (filter chain, lines 111–207; buildMethodDef, lines 387–523)
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` (proxy mechanism, lines 403–476; conflicting relay, lines 181–272)
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala` (isDeprecated population, line 226)
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` (ambiguity check, lines 90–98)
- `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala` (two-pass model, lines 156–368)
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` (implMethodsByClass predicate, lines 54–58)
- `plugin/src/main/scala/kotlininterop/Model.scala` (KotlinExtensionFunction shape)
- `plugin/src/main/scala/kotlininterop/SkipReason.scala`

---
*Architecture research for: v2.1 Skip Reasons → Zero (kettle project)*
*Researched: 2026-04-13*
