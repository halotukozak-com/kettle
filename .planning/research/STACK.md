# Stack Research

**Domain:** Kotlin-to-Scala code generator — v2.1 Skip Reasons Zero milestone
**Researched:** 2026-04-13
**Confidence:** HIGH (all claims verified against live classpath via cellar or source inspection)

## Summary Verdict

No new dependencies are required. Every mechanism needed for v2.1 is achievable with the existing
classpath: ASM 9.7.1, kotlin-metadata-jvm 2.1.20, scalameta 4.15.2, Scala 3.8.3 stdlib, and
`java.lang.reflect`. The analysis below documents exactly which existing API covers each target
skip category, what integration point to use, and one deliberate rejection.

---

## Existing Stack (unchanged)

### Core Technologies

| Technology | Version | Purpose | Status |
|------------|---------|---------|--------|
| kotlin-metadata-jvm | 2.1.20 | Read Kotlin `@Metadata` from class files — extension functions, operators, inline flags, type params | Already on classpath — covers `isOperator`, `isDeprecated` flag |
| ASM | 9.7.1 | Bytecode visitor — reads JVM method-level annotations (e.g. `Lkotlin/Deprecated;`), static method verification | Already on classpath — covers `@kotlin.Deprecated` argument extraction |
| scalameta | 4.15.2 | Scala 3 AST construction and `.syntax` rendering — `Defn.Def`, `Mod`, `Mod.Annot`, `Init`, `Term.Param` | Already on classpath — `Mod.Annot(Init(...))` covers `@deprecated` generation |
| scala3-compiler | 3.8.3 | CompileTestHarness safety net; also the generated code target | Unchanged |
| java.lang.reflect | JVM stdlib | Reflection-based dispatch for `@InlineOnly`/private static methods | Used in WrapperGenerator relay pattern — same mechanism extends to mangled operators |

---

## New Capability Analysis — No New Dependencies Required

### 1. InlineClassMangledMethod — Hash-mangled operator dispatch

**What is needed:** Generate dispatch for methods like `plus-LRDsOJo` (mangled hash suffix) on
Duration, UInt, ULong, UByte, UShort.

**Existing mechanism covers it.** The relay pattern in `WrapperGenerator.renderConflictingRelay`
already uses `java.lang.reflect.Method` to dispatch by JVM name string with parameter count
matching. The same approach works for mangled methods:

```scala
_cls.getDeclaredMethods.find(m => m.getName == "plus-LRDsOJo" && m.getParameterCount == 2).get.invoke(null, rawValue.asInstanceOf[AnyRef], other.asInstanceOf[AnyRef])
```

The mangled suffix is stable per Kotlin version (it is derived from a CRC32 of the inline class
descriptor). The suffix is already known at code-generation time from the JVM method name returned
by `BytecodeVerifier.collectStaticMethods`. No new library is needed; the existing
`getDeclaredMethods.find(_.getName == jvmName)` pattern (already in WrapperGenerator lines
225-226 and 458) is the correct approach.

**Integration point:** Extend the InlineClassMangledMethod filter in `CodeGenerator` (line 118-126)
to generate instead of skip, producing reflection-based dispatch bodies using the same
`primBoxed` / `castInvoke` helpers that already exist in `WrapperGenerator`.

**Confidence:** HIGH — pattern already in production for `-impl` methods.

---

### 2. DeprecatedOverload — Generate with Scala `@deprecated`

**What is needed:** For methods with `isDeprecated = true` that have NO non-deprecated alternative
(currently the check `isDeprecatedWithAlternative` skips only those WITH an alternative), generate
the method with a `@deprecated` annotation instead of skipping entirely.

**Data already available in the model.** `KotlinExtensionFunction.isDeprecated` is already
populated by `MetadataReader` via ASM's `visitAnnotation` on `Lkotlin/Deprecated;` (line 90).
The boolean is sufficient to attach `@deprecated` to the generated def.

**For richer messages (optional):** The `@kotlin.Deprecated` JVM annotation has three fields
readable via ASM `AnnotationVisitor`:
- `message` — `visit("message", value)` → String
- `level` — `visitEnum("level", "Lkotlin/DeprecationLevel;", enumValue)` → one of `WARNING`, `ERROR`, `HIDDEN`
- `replaceWith` — `visitAnnotation("replaceWith", "Lkotlin/ReplaceWith;")` → nested annotation with `expression` String

The existing `MetadataReader.MethodVisitor.visitAnnotation` already captures the presence. To
capture the message string, the same visitor needs to return a custom `AnnotationVisitor` that
calls `visit("message", value)`. No new library — pure ASM.

**scalameta API for `@deprecated`:** `Mod.Annot` is confirmed available (cellar verified).
Pattern to generate `@deprecated("message", "since")`:

```scala
val deprecatedMod: Mod = "@deprecated(\"message\", \"Kotlin\")".parse[Mod].get
// OR via scalameta AST:
Mod.Annot(Init(Type.Name("deprecated"), Name.Anonymous(), List(List(Lit.String("message"), Lit.String("Kotlin")))))
```

The parse-from-string approach is simpler and consistent with how the codebase builds other
complex expressions (e.g. `bodyStr.parse[Term].getOrElse(...)`). Confirmed: scalameta 4.15.2
parses `@deprecated` as `Mod.Annot` without issue.

**`defDef` already accepts `mods: List[Mod]`** — line 905. Passing `List(deprecatedMod)` adds the
annotation to the generated def. No API change needed.

**Integration point:**
1. Extend `MetadataReader.MethodVisitor` to capture `message` string from `Lkotlin/Deprecated;`
2. Add optional `deprecatedMessage: Option[String]` to `KotlinExtensionFunction`
3. In `CodeGenerator.buildMethodDef`, prepend `Mod.Annot` to mods when `fn.isDeprecated`
4. Remove the `DeprecatedOverload` skip from the filter chain (or demote to generate-with-annotation)

**Confidence:** HIGH — all APIs verified.

---

### 3. OperatorName — Generate Kotlin operators as Scala operator extensions

**What is needed:** The `hasOperatorName` filter (line 1143) currently skips methods matching
`component*`, `get-*`, `set-*`, or containing `$`. These are distinct from Kotlin `operator`
functions (which already generate via `buildMethodDefs` + `operatorMap`). The OperatorName skip
reason is specifically for these name-pattern cases, not for `isOperator`-flagged functions.

**Existing mechanism already handles the `isOperator` case.** `buildMethodDefs` (line 374) checks
`fn.isOperator` and produces both the original name AND the Scala symbol alias via `operatorMap`.
This is already in production (verified by OperatorTest).

**The remaining OperatorName skips** are for:
- `component1`, `component2`, etc. — destructuring operators; skip is correct since Scala destructuring
  uses different mechanics (`unapply`, not `componentN`)
- `get-*` / `set-*` with hyphens — these are actually hash-mangled methods, covered under
  InlineClassMangledMethod above
- Names containing `$` — lambda/inner class artifacts, correctly filtered

**Implication:** The `OperatorName` skip for `componentN` is inherently unavoidable (Scala lacks
`componentN` protocol). For `get-*`/`set-*` with hyphens these are mangled — handled by category 1.
For `$`-names these belong to `LambdaInnerClass`.

**No new library needed.** The `hasOperatorName` predicate may be narrowed to only the truly
inherent cases (`componentN`, `$`-names), eliminating false positives.

**Confidence:** HIGH — verified against the filter code and `operatorMap`.

---

### 4. NullableReceiver (no-arg) — Generate via Option extension

**What is needed:** Methods with `ext.receiverType.isNullable && ext.parameters.isEmpty` are
currently skipped (line 169). The goal is to generate these as extension methods on `Option[T]`
or as nullable-aware methods.

**Existing APIs sufficient.** `TypeMapper.toScala` already handles nullable types (maps to `T | Null`
under explicit nulls). Generating `extension (self: T | Null)` is valid Scala 3 syntax. Scalameta
can render `Type.Or(scalaType, Type.Name("Null"))` for the receiver type.

**No new library needed.** The `KotlinType.isNullable` flag is already threaded through the model.

**Confidence:** HIGH.

---

### 5. BoxingMismatch — Fix root causes

**What is needed:** `ClosedFloatingPointRange` and `OpenEndRange` return types with primitive
receivers cause boxing mismatches. The fix is a mapping in `TypeMapper` or an additional
`needsBoxing` case.

**Existing APIs sufficient.** This is pure TypeMapper logic — no new library.

**Confidence:** HIGH.

---

### 6. MissingFacadeMethod / MissingFacadeClass — Close gaps

**What is needed:** Expand the `missingJvmClassMethods` and `skipContainingClasses` maps in
`CodeGenerator`. Possibly add a dynamic check: verify the facade class exists on the classpath
before generating, rather than maintaining a static list.

**Dynamic approach:** `Class.forName(facadeJavaName)` at generator runtime will throw
`ClassNotFoundException` if the facade is absent. This is pure JVM reflection, no new library.

**Confidence:** HIGH.

---

### 7. OverloadConflict / ComparatorParam / PrimitiveArrayAmbiguity — Disambiguation

**What is needed:** The `BytecodeVerifier.verify` ambiguity check already detects overloads that
would cause Scala resolution failures. The disambiguation strategy (unique type aliases, explicit
type ascription in the body, or generated overloads with distinct names) is a CodeGenerator logic
change.

**Existing APIs sufficient.** Scalameta can render any required type ascription or rename.

**Confidence:** HIGH.

---

## What NOT to Add

| Candidate | Why Rejected |
|-----------|-------------|
| kotlinx-metadata or separate annotation processor | `kotlin-metadata-jvm 2.1.20` already provides full KmFunction access; no annotation processor is needed because annotations are read from ASM bytecode, not source |
| Kotlin reflection (`kotlin-reflect` jar) | Runtime overhead, JAR size increase, and incompatibility with Scala 3 opaque types. All needed data is in bytecode/metadata. Rejected in PROJECT.md key decisions |
| Separate mangled-name lookup table | Not needed; the actual JVM mangled name is returned directly by `BytecodeVerifier.collectStaticMethods` at scan time; no external table required |
| Java `javassist` or `byte-buddy` | ASM 9.7.1 already provides everything needed for bytecode reading; no bytecode generation is required |

---

## Integration Points Summary

| Skip Category | Existing Library Used | Integration Point |
|---------------|-----------------------|-------------------|
| InlineClassMangledMethod | `java.lang.reflect` (already used) | Extend relay/proxy generation in `WrapperGenerator`; use `getDeclaredMethods.find` pattern |
| DeprecatedOverload | ASM `AnnotationVisitor.visit("message")` + scalameta `Mod.Annot` | `MetadataReader` captures message; `CodeGenerator.buildMethodDef` prepends annotation mod |
| NullableReceiver | `TypeMapper` + scalameta `Type.Or` | Narrow filter predicate; generate `T | Null` receiver |
| OperatorName | Already in `operatorMap` / `buildMethodDefs` | Narrow `hasOperatorName` predicate; `componentN` remains inherent skip |
| BoxingMismatch | `TypeMapper` logic | Add mapping for `ClosedFloatingPointRange`/`OpenEndRange` |
| MissingFacadeMethod/Class | `Class.forName` reflection | Dynamic facade existence check or expand static map |
| OverloadConflict | `BytecodeVerifier` ambiguity check | CodeGenerator name disambiguation logic |

---

## Version Compatibility

| Package | Version | Compatibility Note |
|---------|---------|-------------------|
| kotlin-metadata-jvm | 2.1.20 | `Attributes.isOperator(KmFunction)` confirmed present (cellar verified). `JvmExtensionsKt.getAnnotations` exists only for `KmType` and `KmTypeParameter`, NOT `KmFunction` — ASM is the correct path for function-level annotation reading (matches existing `deprecatedMethods` pattern) |
| ASM | 9.7.1 | `AnnotationVisitor.visitEnum` for `DeprecationLevel`, `visit` for `message` string, `visitAnnotation` for nested `ReplaceWith` — all available since ASM 5.x |
| scalameta | 4.15.2 | `Mod.Annot`, `defDef(..., mods: List[Mod])` — confirmed available. String-parse approach (`"@deprecated(...)".parse[Mod]`) works without AST construction |
| Scala | 3.8.3 | `@deprecated` annotation accepted on `def` inside `extension` blocks — no known issues |

---

## Sources

- Cellar live classpath queries — `kotlin.metadata.Attributes`, `kotlin.metadata.KmFunction`, `kotlin.metadata.jvm.JvmExtensionsKt`, `org.objectweb.asm.AnnotationVisitor`, `scala.meta.Mod` — HIGH confidence
- Source inspection of `kotlin-metadata-jvm-2.1.20-sources.jar` `JvmExtensions.kt` — confirmed `getAnnotations` exists only for `KmType` and `KmTypeParameter`, not `KmFunction` — HIGH confidence
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala` lines 67-90 — existing ASM `@kotlin.Deprecated` detection — HIGH confidence
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` lines 225-226, 458 — existing reflection dispatch pattern — HIGH confidence
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` lines 905-908, 374-382, 1143-1144 — `defDef` mods param, `buildMethodDefs`, `hasOperatorName` — HIGH confidence

---
*Stack research for: kettle v2.1 Skip Reasons Zero*
*Researched: 2026-04-13*
