# Phase 4: Detection + Registry - Research

**Researched:** 2026-04-10
**Domain:** Kotlin inline/value class detection, inline class registry, BytecodeVerifier and TypeMapper integration
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

- **Type representation:** Opaque types, not AnyVal — decided during research. AnyVal causes JVM class identity conflicts with Kotlin's boxed wrapper. This is irreversible.
- **Registry design:** Add `InlineClassInfo` to Model.scala (className, underlyingPropertyName, underlyingType, typeParams). Extend `ScanResult` with `inlineClasses: List[InlineClassInfo]` field. TypeMapper gets `registerInlineClasses()` to populate `kotlinTypeToJvm` + `classNameMap` dynamically. BytecodeVerifier should consult the same registry (currently has duplicate `kotlinTypeToJvm`).
- **Detection scope:** Scan k=1 entries gated by `Attributes.isValue(kmClass)` — same pattern as DataClassGenerator uses `Attributes.isData`. Extract underlying type via `KmClass.getInlineClassUnderlyingType()` and property name via `getInlineClassUnderlyingPropertyName()`. Track member functions separately from extension functions — member functions have `-impl` suffix and mangled JVM names. Hash-mangled operator methods (e.g. `plus-LRDsOJo`) detected but skipped with `SkipReason.InlineClassMangledMethod`.
- **Mangled name resolution:** Use `JvmExtensionsKt.getSignature(fn).getName()` to get actual JVM method name — already imported in MetadataReader. Never reconstruct the hash — algorithm changed in Kotlin 1.4.30 and is not public API.

### Claude's Discretion

- Whether to unify BytecodeVerifier and TypeMapper `kotlinTypeToJvm` into shared code or just fix them in parallel
- Exact placement of registry population in GeneratorMain pipeline
- Whether `SkipReason.InlineClassMangledMethod` is a single reason or split into sub-reasons

### Deferred Ideas (OUT OF SCOPE)

- `kotlin.Result<T>` support — generic inline class wrapping `Any?`, needs type parameter threading (v1.2)
- Replace DataClassGenerator's hardcoded `kotlin/time` filter with registry check — nice but not blocking
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| DET-01 | MetadataReader scans `k=1` (Class) entries and detects inline classes via `Attributes.isValue` | `DataClassGenerator.DataClassCollector` is the exact blueprint: reads `KotlinClassMetadata.Class`, calls `Attributes.isData`. Replace with `Attributes.isValue`. API confirmed via cellar: `getInlineClassUnderlyingType()` and `getInlineClassUnderlyingPropertyName()` both exist on `KmClass`. |
| DET-02 | Inline class registry maps Kotlin class name → underlying JVM type + property name | `TypeMapper.classNameMap` is a private immutable `Map`. Making it `var` or wrapping in a mutable map enables `registerInlineClasses()` to add dynamic entries. BytecodeVerifier's `kotlinTypeToJvm` (line 142) needs the same treatment. |
| VER-01 | BytecodeVerifier accepts underlying JVM type when matching inline class receivers | `receiverTypeMatches` (line 102) calls `kotlinTypeToJvm(kotlinType.className)`. For `kotlin/time/Duration`, this currently falls through to the default `case n if n.startsWith("kotlin/") => n` returning `kotlin/time/Duration`, which never matches `J` (the actual JVM param type). Adding registry lookup before the default case fixes this. |
| VER-02 | TypeMapper resolves inline class types using the registry | `mapClassName` (line 122) checks `classNameMap`. Adding `kotlin/time/Duration -> "kotlin.time.Duration"` (the opaque type name) to the registry makes `toScala` return the right Scala type name for extension method receivers and return types. |
</phase_requirements>

---

## Summary

Phase 4 is a pure infrastructure phase — no code generation, only detection and plumbing. The goal is that by the end of the phase, the skip report shows Duration methods as _detected but skipped for inline class reasons_, not silently absent. Three surgical changes are required across four files, all following patterns already established in the codebase.

The code is in excellent shape for this work. `DataClassGenerator` provides a verbatim blueprint for scanning `KotlinClassMetadata.Class` entries. `TypeMapper` and `BytecodeVerifier` each have a single private map that needs to become dynamic. `GeneratorMain` has a clean step boundary between Step 1 (metadata scan) and Step 2 (bytecode verify) where registry population slots in naturally.

The most important constraint is that `TypeMapper` is used by both `BytecodeVerifier` (for JVM type descriptors) and `CodeGenerator` (for Scala type names) — these are different representations. The registry must serve both. The design decision left to Claude's discretion is whether to unify `BytecodeVerifier.kotlinTypeToJvm` and `TypeMapper`'s JVM mapping into shared code, or keep them parallel. Research supports parallel-for-now: the coupling risk of merging two private functions at this phase outweighs the code-duplication cost.

**Primary recommendation:** Add `InlineClassInfo` to Model.scala, extend `ScanResult` with a default-`Nil` field, add scanning to `MetadataReader` using the `DataClassCollector` blueprint, make `TypeMapper.classNameMap` dynamic via `registerInlineClasses()`, extend `BytecodeVerifier.kotlinTypeToJvm` with a mutable map populated from the same registration call, wire the call in `GeneratorMain` between steps 1 and 2, and add `InlineClassMangledMethod` to `SkipReason`.

---

## Standard Stack

### Core (all already on classpath — no new dependencies)

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| kotlin-metadata-jvm | 2.1.20 | `Attributes.isValue(kmClass)`, `KmClass.getInlineClassUnderlyingType()`, `getInlineClassUnderlyingPropertyName()` | Already imported in MetadataReader and DataClassGenerator; these are the stable public APIs for this exact purpose |
| asm | 9.7.1 | Already used by BytecodeVerifier to collect static methods | No change needed to ASM usage — the mangled names are already stored in `StaticMethod.methodName` |
| scalameta | 4.15.2 | Already used by TypeMapper | No scalameta change for this phase — opaque type generation is Phase 5 |
| munit | existing | Test framework for all plugin tests | Pattern established in BytecodeVerifierTest, MetadataReaderTest, TypeMapperTest |

**Installation:** No new dependencies. All required APIs are already on the classpath.

---

## Architecture Patterns

### Recommended Project Structure (no new files)

All changes in Phase 4 are additive modifications to existing files:

```
plugin/src/main/scala/kotlininterop/
├── Model.scala              # ADD InlineClassInfo case class
├── MetadataReader.scala     # ADD inline class scanning to scanJarFull
├── TypeMapper.scala         # ADD registerInlineClasses(), make classNameMap dynamic
├── BytecodeVerifier.scala   # ADD inline class entries to kotlinTypeToJvm
├── SkipReason.scala         # ADD InlineClassMangledMethod case
└── GeneratorMain.scala      # WIRE registration between Step 1 and Step 2

plugin/src/test/scala/kotlininterop/
├── MetadataReaderTest.scala   # ADD: Duration detected as inline class with underlying Long
├── TypeMapperTest.scala       # ADD: Duration maps to "kotlin.time.Duration" after registration
└── BytecodeVerifierTest.scala # ADD: Duration receiver matches long JVM type after registration
```

### Pattern 1: DataClassCollector blueprint for inline class scanning

The existing `DataClassGenerator.DataClassCollector` is the exact blueprint. The only change is the condition: `Attributes.isData(kmClass)` becomes `Attributes.isValue(kmClass)`.

```scala
// Source: DataClassGenerator.scala lines 163-166 (blueprint), adapted for inline classes
case cls: KotlinClassMetadata.Class =>
  val kmClass = cls.getKmClass
  if Attributes.isValue(kmClass) && Attributes.getVisibility(kmClass) == Visibility.PUBLIC then
    val underlyingPropName = kmClass.getInlineClassUnderlyingPropertyName()
    val underlyingType = kmClass.getInlineClassUnderlyingType()
    val tpMap = kmClass.getTypeParameters.asScala.map(tp => tp.getId -> tp.getName).toMap
    val tpNames = kmClass.getTypeParameters.asScala.toList.map(_.getName)
    Some(InlineClassInfo(
      className = className,               // JVM name e.g. "kotlin/time/Duration"
      underlyingPropertyName = underlyingPropName, // e.g. "rawValue"
      underlyingType = toKotlinType(underlyingType, tpMap), // KotlinType("kotlin/Long")
      typeParams = tpNames
    ))
  else None
```

The `toKotlinType` helper already exists in `MetadataReader.MetadataCollector` — reuse it or duplicate it in the new scanner.

### Pattern 2: Dynamic TypeMapper registration

`TypeMapper.classNameMap` is currently `private val` — an immutable Map. The minimal change: promote to `private var` and add a `registerInlineClasses` method. Alternatively, add a separate mutable map overlaid with `||`:

```scala
// Source: TypeMapper.scala lines 78-120 (current classNameMap), pattern for adding dynamic entries
// Add alongside the existing val:
private val inlineClassNameMap = mutable.Map.empty[String, String]
private val inlineClassJvmMap  = mutable.Map.empty[String, String]

def registerInlineClasses(classes: List[InlineClassInfo]): Unit =
  for ic <- classes do
    // For TypeMapper.toScalaType: map kotlin/time/Duration -> "kotlin.time.Duration"
    inlineClassNameMap(ic.className) = ic.className.replace('/', '.')
    // For BytecodeVerifier-style JVM mapping: Duration -> "J" (if underlying is Long)
    inlineClassJvmMap(ic.className)  = toJvmDescriptor(ic.underlyingType.className)
```

`mapClassName` checks `inlineClassNameMap` before falling through to the static map.

### Pattern 3: BytecodeVerifier registry lookup

`BytecodeVerifier.kotlinTypeToJvm` (line 142) is a pure function today. The registry makes it stateful. The minimal approach: a companion `var` map that `registerInlineClasses` populates:

```scala
// Source: BytecodeVerifier.scala line 142 (current kotlinTypeToJvm)
// Add to BytecodeVerifier object:
private val inlineClassJvmTypes = mutable.Map.empty[String, String]

def registerInlineClasses(classes: List[InlineClassInfo]): Unit =
  for ic <- classes do
    inlineClassJvmTypes(ic.className) = toJvmDescriptor(ic.underlyingType.className)

private def kotlinTypeToJvm(name: String): String = name match
  // ... existing cases unchanged ...
  case n if inlineClassJvmTypes.contains(n) => inlineClassJvmTypes(n)  // NEW: inline class lookup
  case n if n.startsWith("__TP__")     => "java/lang/Object"
  case n if n.startsWith("kotlin/")    => n
  case other                           => other
```

### Pattern 4: GeneratorMain wiring — between steps 1 and 2

```scala
// Source: GeneratorMain.scala lines 28-47 (Steps 1 and 2)
// Add between the two steps:

// ── Step 1: Read metadata ────────────────────────────────
val scanResults = jarPaths.map { jar => MetadataReader.scanJarFull(jar) }
val extensions      = scanResults.flatMap(_.functions)
val properties      = scanResults.flatMap(_.properties)
val topLevelFns     = scanResults.flatMap(_.topLevelFunctions)
val inlineClasses   = scanResults.flatMap(_.inlineClasses)   // NEW

// ── Step 1.5: Register inline classes ───────────────────  NEW
TypeMapper.registerInlineClasses(inlineClasses)
BytecodeVerifier.registerInlineClasses(inlineClasses)
System.err.println(s"  Inline classes: ${inlineClasses.size} detected")

// ── Step 2: Verify bytecode ──────────────────────────────
val staticMethods = ...
```

### Pattern 5: JVM descriptor from KotlinType class name

A shared helper converts KotlinType class names to JVM single-char descriptors:

```scala
private def toJvmDescriptor(kotlinClass: String): String = kotlinClass match
  case "kotlin/Long"    => "J"
  case "kotlin/Int"     => "I"
  case "kotlin/Short"   => "S"
  case "kotlin/Byte"    => "B"
  case "kotlin/Double"  => "D"
  case "kotlin/Float"   => "F"
  case "kotlin/Boolean" => "Z"
  case "kotlin/Char"    => "C"
  case other            => other.replace('/', '.')  // reference type: use dotted FQN
```

This helper belongs in TypeMapper (shared between TypeMapper and BytecodeVerifier) or duplicated in each (simpler, avoids coupling).

### Anti-Patterns to Avoid

- **Hardcoding Duration in maps:** Both `kotlinTypeToJvm` in BytecodeVerifier and `classNameMap` in TypeMapper currently have no entry for `kotlin/time/Duration`. The temptation is to add it as a hardcoded entry. Do not — the registry pattern handles any inline class in any jar.
- **Calling `registerInlineClasses` after Step 2:** BytecodeVerifier must have the registry populated before `verify` runs (Step 4). Register during Step 1.5.
- **Making `TypeMapper` a class instead of object:** TypeMapper is `object TypeMapper`. Keep it as an object with mutable companion state — the `CodeGenerator.inlineBodies = ...` pattern (GeneratorMain line 84) shows this is the established approach for passing pipeline state.
- **Touching `DataClassGenerator.verifyDataClasses`:** The hardcoded `kotlin/time` filter in `verifyDataClasses` (lines 56-62) is deferred — leave it in place for Phase 4. It is not a blocker for DET-01/DET-02/VER-01/VER-02.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Detecting inline/value classes | Custom annotation inspection or class-name heuristics | `Attributes.isValue(kmClass)` | Authoritative API; handles pre-Kotlin-1.5 inline classes and Kotlin 1.5+ value classes uniformly |
| Getting underlying type | Parsing class structure manually | `KmClass.getInlineClassUnderlyingType()` | Confirmed on classpath (cellar verified); returns `KmType` directly, handles nullability |
| Getting underlying property name | Guessing "value", "rawValue", "data" | `KmClass.getInlineClassUnderlyingPropertyName()` | The name varies per class; this API is authoritative |
| Scanning K=1 class entries | New ASM visitor from scratch | `DataClassGenerator.DataClassCollector` blueprint | Already reads `KotlinClassMetadata.Class`, handles the `KotlinClassHeader` construction, catches exceptions per entry |
| Converting KmType to KotlinType | Re-implement | `MetadataCollector.toKotlinType` (MetadataReader line 214) | Already handles Classifiers, TypeParameters, TypeAliases, nullability, extension function types |

**Key insight:** The entire scanning infrastructure already exists. Phase 4 is assembly and wiring, not invention.

---

## Common Pitfalls

### Pitfall 1: BytecodeVerifier silently drops all inline class methods

**What goes wrong:** BytecodeVerifier lookup uses `(ext.containingClass, ext.name)` as key. For extension functions on inline class receivers, `ext.name` is the Kotlin metadata name (e.g. `toIsoString`). The JVM static method is named `toIsoString-impl`. The lookup finds zero matches — the extension function is silently dropped. Zero methods generated, zero errors, nothing in the skip report.

**Why it happens:** The verify pipeline was built for normal functions where metadata name == JVM method name. Extension functions on inline class receivers that live in file facades are NOT mangled — they're regular static methods. The issue is only for **member functions** of the inline class itself (like `Duration.plus`), which have mangled names.

**Critical distinction established in ARCHITECTURE.md:**
- Extension functions in file facades (e.g., `DurationKt.toIsoString`) take `long` as first param — NOT mangled — because they're already static methods in a facade class
- Member functions of `Duration` itself (e.g., `Duration.plus-LRDsOJo`) are mangled

For Phase 4, the fix is to make `receiverTypeMatches` succeed for extension functions (VER-01). The mangled member function skip (VER for members) is already handled by BytecodeVerifier finding no match — that's correct behavior documented as `SkipReason.InlineClassMangledMethod`.

**How to avoid:** Fix `kotlinTypeToJvm` to map `kotlin/time/Duration` → `"J"` via the registry. This makes `receiverTypeMatches` return `true` when the JVM first param is `long`.

**Warning signs:** Skip report shows zero methods for `kotlin.time` package. `BytecodeVerifier.collectStaticMethods` returns methods with `long` as first param type but `verify` finds no matches.

### Pitfall 2: Two separate `kotlinTypeToJvm` maps — no single source of truth

**What goes wrong:** TypeMapper has `classNameMap` (for Scala type names) and BytecodeVerifier has its own `kotlinTypeToJvm` function (for JVM descriptors). They're independent. When `registerInlineClasses` is called, it must update BOTH. If only one is updated, TypeMapper produces correct Scala names but BytecodeVerifier still rejects the receiver, or vice versa.

**How to avoid:** Design the registration as two explicit calls: `TypeMapper.registerInlineClasses(classes)` and `BytecodeVerifier.registerInlineClasses(classes)`. The Claude's-discretion question (unify vs parallel) resolves to: keep parallel for Phase 4, since unification risks breaking the existing 62 tests. Add a TODO comment for unification in a later cleanup phase.

**Warning signs:** TypeMapper returns `kotlin.time.Duration` correctly but BytecodeVerifier still rejects it, or the reverse.

### Pitfall 3: `ScanResult.inlineClasses` field breaks existing call sites if not given a default

**What goes wrong:** `ScanResult` is constructed in multiple places. Adding `inlineClasses: List[InlineClassInfo]` without a default value breaks all existing `ScanResult(fns, props, topLevel)` instantiations (and `ScanResult(Nil, Nil)` in the error paths).

**How to avoid:** Add the field with default `= Nil`: `inlineClasses: List[InlineClassInfo] = Nil`. The existing `ScanResult(Nil, Nil)` calls in MetadataReader error paths (lines 86, 103) continue to compile. Check: MetadataReader line 41 also constructs `ScanResult(fns.toList, props.toList, topLevel.toList)` — add `inlineClasses = classes.toList` there only.

**Warning signs:** Compile error `"not enough arguments for constructor ScanResult"` at any existing call site.

### Pitfall 4: `toKotlinType` in MetadataReader is on `MetadataCollector` — private inner class

**What goes wrong:** `MetadataReader.toKotlinType` is a private method on `MetadataCollector` (line 214). A new inline class scanner (analogous to `DataClassGenerator.DataClassCollector`) cannot call it directly. `DataClassGenerator` has its own duplicate `toKotlinType` (line 209) for the same reason.

**How to avoid:** Two options — (a) duplicate `toKotlinType` in the inline class scanner the same way DataClassGenerator does, or (b) extract to a shared object. Option (a) is lower risk for Phase 4. The inline class scanner is a private inner class of `MetadataCollector` or a separate private class alongside it — either way, it gets its own `toKotlinType`.

**Warning signs:** Compile error accessing `MetadataCollector`'s private method from outside.

### Pitfall 5: The underlying type of Duration is `long`, not `Long`

**What goes wrong:** `KmClass.getInlineClassUnderlyingType()` returns a `KmType` for `kotlin/Long`. `toKotlinType` converts this to `KotlinType("kotlin/Long")`. When we convert to JVM descriptor for the registry, `kotlin/Long` must map to `"J"` (primitive `long`), not `"java/lang/Long"` (boxed). The receiver in the JVM bytecode is `long`, not `Long`.

**How to avoid:** `toJvmDescriptor("kotlin/Long")` returns `"J"`. The same logic already exists in `BytecodeVerifier.kotlinTypeToJvm` line 147: `case "kotlin/Long" => "J"`. Reuse that mapping directly.

**Warning signs:** `receiverTypeMatches` still fails because the registry maps Duration → `"java/lang/Long"` (the boxed type) but the actual JVM param is `J` (primitive).

---

## Code Examples

### Adding InlineClassInfo to Model.scala

```scala
// Add to plugin/src/main/scala/kotlininterop/Model.scala
case class InlineClassInfo(
  className: String,              // JVM name: "kotlin/time/Duration"
  underlyingPropertyName: String, // "rawValue"
  underlyingType: KotlinType,     // KotlinType("kotlin/Long")
  typeParams: List[String] = Nil  // empty for non-generic inline classes
)
```

### Extending ScanResult (MetadataReader.scala line 11)

```scala
// Current (line 11-15):
case class ScanResult(
  functions: List[KotlinExtensionFunction],
  properties: List[KotlinExtensionProperty],
  topLevelFunctions: List[KotlinTopLevelFunction] = Nil
)

// Modified:
case class ScanResult(
  functions: List[KotlinExtensionFunction],
  properties: List[KotlinExtensionProperty],
  topLevelFunctions: List[KotlinTopLevelFunction] = Nil,
  inlineClasses: List[InlineClassInfo] = Nil             // NEW — default Nil preserves existing call sites
)
```

### Adding InlineClassMangledMethod to SkipReason.scala

```scala
// Add to enum SkipReason:
case InlineClassMangledMethod(className: String, methodName: String)
```

Phase 4 surfaces this reason for member functions of inline classes that have `-HASH` suffixed JVM names (e.g. `plus-LRDsOJo` on Duration). Extension functions in file facades do NOT get this reason — they get detected and flow through BytecodeVerifier normally once VER-01 is fixed.

### BytecodeVerifier registration call signature

```scala
// BytecodeVerifier.scala — add to object BytecodeVerifier:
private val inlineClassJvmTypes: mutable.Map[String, String] = mutable.Map.empty

def registerInlineClasses(classes: List[InlineClassInfo]): Unit =
  for ic <- classes do
    // Convert underlying Kotlin type name to JVM type descriptor
    val jvmDesc = ic.underlyingType.className match
      case "kotlin/Long"    => "J"
      case "kotlin/Int"     => "I"
      case "kotlin/Short"   => "S"
      case "kotlin/Byte"    => "B"
      case "kotlin/Double"  => "D"
      case "kotlin/Float"   => "F"
      case "kotlin/Boolean" => "Z"
      case "kotlin/Char"    => "C"
      case other            => other   // reference type inline class
    inlineClassJvmTypes(ic.className) = jvmDesc
```

### TypeMapper registration call signature

```scala
// TypeMapper.scala — add alongside classNameMap:
private val inlineClassScalaNames: mutable.Map[String, String] = mutable.Map.empty

def registerInlineClasses(classes: List[InlineClassInfo]): Unit =
  for ic <- classes do
    // Map kotlin/time/Duration -> "kotlin.time.Duration" (dotted FQN for opaque type — Phase 5)
    inlineClassScalaNames(ic.className) = ic.className.replace('/', '.')

// In mapClassName — check dynamic map before static map:
private def mapClassName(name: String): Type =
  if name.startsWith("__TP__") then
    Type.Name(name.stripPrefix("__TP__"))
  else
    val mapped = inlineClassScalaNames.get(name)
      .orElse(classNameMap.get(name))
      .getOrElse(name.replace('/', '.'))
    parseFqn(mapped)
```

---

## State of the Art

| Old Approach | Current Approach | Phase Changed | Impact |
|--------------|------------------|---------------|--------|
| MetadataReader only reads FileFacade/MultiFileClassPart | Add K=1 Class scanning for inline classes | Phase 4 | DET-01 satisfied |
| TypeMapper.classNameMap is a static immutable Map | Add mutable overlay populated at startup | Phase 4 | DET-02 / VER-02 satisfied |
| BytecodeVerifier.kotlinTypeToJvm has no inline class cases | Add registry lookup before the kotlin/ catchall | Phase 4 | VER-01 satisfied |
| SkipReason has no inline-class-specific variant | Add InlineClassMangledMethod | Phase 4 | Skip report accuracy |
| DataClassGenerator filters `kotlin/time` by hardcoded prefix | Filter unchanged in Phase 4, registry replaces it in later phase | Deferred | Not blocking |

**Deprecated/outdated:**
- The pattern of hardcoding `kotlin/time` in `DataClassGenerator.verifyDataClasses` was a correct stopgap for v1.0. It stays for Phase 4 but should be registry-driven eventually (deferred per CONTEXT.md).

---

## Open Questions

1. **Discretion: Unify kotlinTypeToJvm or keep parallel?**
   - What we know: Two independent implementations of the same Kotlin→JVM mapping exist. Unifying reduces drift risk. Keeping parallel reduces coupling risk.
   - Recommendation: Keep parallel for Phase 4. Add a comment `// TODO: unify with BytecodeVerifier.kotlinTypeToJvm in a follow-up`. The two call sites serve different purposes (Scala type for CodeGenerator vs JVM descriptor for BytecodeVerifier) and the maps contain slightly different representations.

2. **Discretion: Single InlineClassMangledMethod reason or split into sub-reasons?**
   - What we know: Two distinct categories exist — member functions with `-HASH` suffix (e.g. `Duration.plus-LRDsOJo`) and constructor/impl methods (`constructor-impl`, `box-impl`). Both are skipped.
   - Recommendation: Single `InlineClassMangledMethod(className, methodName)` case for Phase 4. The distinction between member mangled and impl-method is informational, not actionable at this phase.

3. **Discretion: Placement of `registerInlineClasses` in GeneratorMain**
   - What we know: Must happen after Step 1 (scan) and before Step 4 (verify). Step 2 (collect static methods) is independent and can run before or after registration.
   - Recommendation: Register between Steps 1 and 2 (makes the log output readable in sequence — inline class count printed before bytecode verification). GeneratorMain line 38: after `topLevelFns` assignment, before Step 2.

---

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | munit (existing, version from build.sbt) |
| Config file | none — discovered by sbt |
| Quick run command | `sbt "plugin/testOnly kotlininterop.MetadataReaderTest kotlininterop.TypeMapperTest kotlininterop.BytecodeVerifierTest"` |
| Full suite command | `sbt "plugin/test"` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| DET-01 | MetadataReader.scanJarFull returns inlineClasses with kotlin/time/Duration | unit | `sbt "plugin/testOnly kotlininterop.MetadataReaderTest"` | ✅ MetadataReaderTest.scala — add new test |
| DET-01 | Duration's inlineClasses entry has underlyingPropertyName "rawValue" | unit | same | ✅ add assertion to same test |
| DET-02 | After registerInlineClasses, TypeMapper.toScala(Duration) returns "kotlin.time.Duration" | unit | `sbt "plugin/testOnly kotlininterop.TypeMapperTest"` | ✅ TypeMapperTest.scala — add new test |
| DET-02 | After registerInlineClasses, registry contains entry for kotlin/time/Duration | unit | same | ✅ add assertion |
| VER-01 | BytecodeVerifier.verify passes extension fn with Duration receiver after registration | unit | `sbt "plugin/testOnly kotlininterop.BytecodeVerifierTest"` | ✅ BytecodeVerifierTest.scala — add new test |
| VER-01 | Skip report shows Duration methods in detection output (not zero entries) | integration | `sbt "plugin/test"` | ✅ SkipReportTest.scala — add assertion |
| VER-02 | TypeMapper resolves kotlin/time/Duration via registry to correct Scala type | unit | `sbt "plugin/testOnly kotlininterop.TypeMapperTest"` | ✅ add to TypeMapperTest |

### Sampling Rate

- **Per task commit:** `sbt "plugin/testOnly kotlininterop.MetadataReaderTest kotlininterop.TypeMapperTest kotlininterop.BytecodeVerifierTest"`
- **Per wave merge:** `sbt "plugin/test"`
- **Phase gate:** Full `plugin/test` suite green (all 62 + new tests) before `/gsd:verify-work`

### Wave 0 Gaps

None — existing test infrastructure covers all phase requirements. New tests are additions to existing test files, not new files.

---

## Sources

### Primary (HIGH confidence)

- Cellar API inspection `cellar get --module plugin kotlin.metadata.KmClass` — confirmed `getInlineClassUnderlyingType()` and `getInlineClassUnderlyingPropertyName()` exist on KmClass
- Cellar API inspection `cellar get --module plugin kotlin.metadata.Attributes` — confirmed `isValue` is a companion member
- Cellar API inspection `cellar get --module plugin kotlin.metadata.jvm.JvmExtensionsKt` — confirmed `getSignature` is a companion member
- Direct source read of all 5 target files: Model.scala, MetadataReader.scala, BytecodeVerifier.scala, TypeMapper.scala, GeneratorMain.scala, DataClassGenerator.scala, SkipReason.scala
- `.planning/research/STACK.md` — full stack analysis with bytecode inspection evidence
- `.planning/research/ARCHITECTURE.md` — full component analysis with integration point mapping
- `.planning/research/PITFALLS.md` — comprehensive pitfall catalog with source attribution

### Secondary (MEDIUM confidence)

- [Kotlin inline value classes docs](https://kotlinlang.org/docs/inline-classes.html) — name mangling, isValue flag, underlying type API
- [Scala 3 opaque types docs](https://docs.scala-lang.org/scala3/book/types-opaque-types.html) — confirms Phase 5 design (opaque types, not AnyVal)

### Tertiary (LOW confidence)

None — all key facts verified via cellar or direct source read.

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — all APIs confirmed via cellar on the actual classpath
- Architecture: HIGH — based on direct source read of all 5 integration-point files
- Pitfalls: HIGH (bytecode behavior), HIGH (duplicate map issue identified from source), MEDIUM (new scanner toKotlinType scoping issue — identified from DataClassGenerator pattern, not yet tested)

**Research date:** 2026-04-10
**Valid until:** 2026-07-10 (kotlin-metadata-jvm API is stable; these APIs have been stable since Kotlin 1.5)
