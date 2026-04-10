# Architecture Research

**Domain:** Kotlin inline class support integration into Scala extension method generator
**Researched:** 2026-04-10
**Confidence:** HIGH (based on direct bytecode inspection, API verification via Cellar, and full source read)

## Existing Pipeline Architecture

```
GeneratorMain
    │
    ├─ Step 1: MetadataReader.scanJarFull(jar)
    │           → ScanResult(functions, properties, topLevelFunctions)
    │
    ├─ Step 2: BytecodeVerifier.collectStaticMethods(jar)
    │           → Set[StaticMethod] (all public static methods)
    │
    ├─ Step 3: InlineDecompiler.decompileJar(jar)
    │           → Map[(className,methodName,paramCount), BodyPattern]
    │
    ├─ Step 4: BytecodeVerifier.verify(extensions, staticMethods)
    │           → List[KotlinExtensionFunction] (verified subset)
    │
    ├─ Step 5: CodeGenerator.generateFilesFull(verified, props, topLevel)
    │           → Map[fileName, content]
    │
    ├─ Step 5b: CompileTestHarness.validate(files, classpath)
    │           → CleanedFiles (removes individual defs that fail to compile)
    │
    ├─ Step 6: DataClassGenerator.scanJar + generate
    │           → unapply extractors
    │
    ├─ Step 7: SealedClassGenerator.scanJar + generate
    │           → Mirror.SumOf instances
    │
    └─ Step 8: Auto-import file
```

## Kotlin Inline Class JVM Reality

Verified by direct bytecode inspection of `kotlin.time.Duration`:

### What the JVM sees

Inline classes compile to **static methods on the class itself**, taking the underlying type as the first parameter:

```
// Duration is backed by Long
public static final long unaryMinus-UwyO8pc(long);    // member function, mangled
public static final long plus-LRDsOJo(long, long);    // member function, mangled
public static final long getAbsoluteValue-UwyO8pc(long); // member function, mangled
public static final long box-impl(long);              // boxing support
public static long constructor-impl(long);            // construction
public static int hashCode-impl(long);                // equals/hashCode
```

### Name mangling scheme

Two patterns exist:
- **`-impl` suffix**: Used for `equals`, `hashCode`, `toString`, `compareTo`, `constructor`, `box`, `unbox`, and simple accessors that do not conflict. These are NOT exposed as public API.
- **`-XxxYyyy` suffix (stable hash)**: Used for all public member methods (`plus-LRDsOJo`, `unaryMinus-UwyO8pc`). The hash is derived from the mangling key (stable across compilations for the same signature).

Extension functions on inline class receivers (e.g., functions in `DurationKt` that take `Duration` as receiver) appear as **regular static methods taking `long`** — the receiver type is erased to the underlying type. These are not mangled because they are already static methods in a file-facade class.

### What MetadataReader currently reads

`MetadataReader` reads `KotlinClassMetadata.FileFacade` and `MultiFileClassPart` — the `*Kt` file facade classes. It does NOT read `KotlinClassMetadata.Class`, which is what inline class definitions live in.

Therefore: **MetadataReader does not currently see inline class definitions at all.** It will see extension functions whose receiver type is an inline class (e.g., `fun Duration.inSeconds(): Double`) but those functions exist in file facades, not in the inline class itself.

### The `isValue` flag in metadata

`kotlin.metadata.Attributes.isValue(KmClass)` — confirmed available in kotlin-metadata-jvm 2.0.0 — returns `true` for `@JvmInline value class` declarations.

`KmClass` also exposes:
- `getInlineClassUnderlyingPropertyName(): String` — e.g. `"rawValue"`
- `getInlineClassUnderlyingType(): KmType` — e.g. `KmType` for `kotlin/Long`

These are available by reading `KotlinClassMetadata.Class` entries (not file facades).

## Component Integration Analysis

### MetadataReader — What Changes

**Currently:** Only processes `FileFacade` and `MultiFileClassPart`. Skips `KotlinClassMetadata.Class` entirely.

**New responsibility:** Add a parallel scan pass that reads `KotlinClassMetadata.Class` entries and detects value classes using `Attributes.isValue(kmClass)`.

**New output type needed:**
```scala
case class InlineClassInfo(
  className: String,          // JVM name: "kotlin/time/Duration"
  underlyingPropertyName: String, // "rawValue"
  underlyingType: KotlinType,    // KotlinType("kotlin/Long")
  typeParams: List[String]       // for generic inline classes
)
```

This scan is an **additive pass** — existing `ScanResult` grows a new field:
```scala
case class ScanResult(
  functions: List[KotlinExtensionFunction],
  properties: List[KotlinExtensionProperty],
  topLevelFunctions: List[KotlinTopLevelFunction] = Nil,
  inlineClasses: List[InlineClassInfo] = Nil  // NEW
)
```

### TypeMapper — What Changes

**Currently:** `classNameMap` has no entries for inline class types. When `KotlinType("kotlin/time/Duration")` is encountered as a receiver or parameter type, `mapClassName` falls through to `name.replace('/', '.')` → `"kotlin.time.Duration"`. This is actually correct for the **boxed** representation, but wrong for the unboxed JVM representation (which is `long`).

**Problem:** Extension functions on `Duration` receivers appear in metadata as taking `kotlin/time/Duration`. On the JVM, the static method actually takes `long`. BytecodeVerifier currently cannot match these because `kotlinTypeToJvm("kotlin/time/Duration")` returns `"kotlin/time/Duration"` (no mapping), not `"J"` (long).

**New responsibility:** TypeMapper needs a registry of known inline classes and their underlying JVM types, used in two ways:
1. For `toScalaType`: map `kotlin/time/Duration` → `kotlin.time.Duration` (using the Scala AnyVal wrapper type we generate)
2. For `kotlinTypeToJvm` in BytecodeVerifier: map `kotlin/time/Duration` → `"J"` (underlying type descriptor)

The registry is populated dynamically from `InlineClassInfo` objects discovered during the scan phase, not hardcoded. TypeMapper becomes aware of inline classes at generation time.

### BytecodeVerifier — What Changes

**Currently:** `kotlinTypeToJvm` has no case for inline class types. `receiverTypeMatches` will fail for any extension function whose receiver is an inline class because the JVM param is the underlying primitive but the metadata says the class name.

**New responsibility:** `kotlinTypeToJvm` needs to resolve inline class names to their underlying JVM descriptors. This requires BytecodeVerifier to be initialized with the inline class registry before verification runs.

The pattern already exists for `allParamTypesMatch` — inline class params in parameters also erase to the underlying type.

**Also:** Methods that are **members** of an inline class (not extension functions from file facades) have mangled names like `plus-LRDsOJo`. BytecodeVerifier's current approach matches by `(className, methodName)` — mangled names will not match the metadata name `plus`. This means member functions of inline classes will be systematically filtered out by BytecodeVerifier. This is acceptable for Phase 1 (focus on AnyVal wrapper generation and extension functions on inline class receivers first; member function generation can follow).

### CodeGenerator — What Changes

**Currently:** No awareness of inline classes. Extension methods on inline class receivers would fail at BytecodeVerifier (receiver type mismatch) and never reach CodeGenerator.

**New responsibility:** Once BytecodeVerifier is fixed to recognize inline class types, CodeGenerator needs to:

1. **Accept inline class types as valid receivers** — they will map to the generated AnyVal wrapper type via TypeMapper.

2. **Build correct call expressions** — the static method call for an extension on `Duration` receiver takes `self.rawValue` (or `self.unbox-impl()`) as the first argument, not `self`. But wait: from Scala's perspective, if we generate `extension(self: kotlin.time.Duration)`, then `self` is the Kotlin boxed type. Calling `DurationKt.someExtension(self)` where `DurationKt` expects a `long` requires unboxing. The correct call is `DurationKt.someExtension(self.unbox$impl())` where `unbox$impl()` returns the underlying long. Alternatively, call the static method directly since Kotlin's boxed Duration provides `unbox-impl()`.

   A simpler approach: keep `self` as the boxed Kotlin type (`kotlin.time.Duration`) and call the extension method via its static accessor in the facade class — but the static method takes `long`, not `Duration`. The type system prevents direct calls.

   **Practical resolution**: Generate the Scala AnyVal wrapper as a `opaque type` or a class extending `AnyVal` that wraps the underlying type. Then extension methods call the static method passing the underlying value directly.

3. **Skip inline class method members with mangled names** — these are already filtered by BytecodeVerifier since their JVM names don't match metadata names. Document this as intentional and track with a new `SkipReason`.

### New Component: InlineClassGenerator

This is the primary new component. Analogous to `DataClassGenerator` and `SealedClassGenerator`.

**Responsibility:** Generate Scala AnyVal-style wrappers for detected Kotlin inline classes.

**Input:** `List[InlineClassInfo]` from MetadataReader scan

**Output:** `Map[fileName, content]` — one file per package, emitted in GeneratorMain Step 6.5 (between data class extractors and sealed class mirrors)

**Generated code shape** (for `kotlin.time.Duration` with `Long` underlying):

```scala
// Auto-generated AnyVal wrappers for Kotlin inline classes
package kotlin.time

opaque type Duration = Long
object Duration:
  def apply(rawValue: Long): Duration = rawValue
  extension (self: Duration)
    def rawValue: Long = self
    def unboxImpl: Long = self
```

Or alternatively, using a class extending AnyVal for more compatibility:

```scala
class Duration(val rawValue: Long) extends AnyVal
```

The `opaque type` approach is cleaner in Scala 3 but has implications for how extension methods call through. The `class ... extends AnyVal` approach mirrors what Scala uses and allows calling existing static methods via `self.rawValue` in generated extension methods.

**Decision needed during implementation:** Whether to use `opaque type` or `class extends AnyVal`. The `class extends AnyVal` approach is safer because it makes `rawValue` accessible as a field, and existing static methods in extension facades already take `long` — passing `self.rawValue` works without boxing.

## Data Flow for Inline Classes

```
Jar file
   │
   ├─ MetadataReader.scanJarFull (MODIFIED)
   │       ├─ existing: extract FileFacade/MultiFileClassPart → extensions, props, topLevel
   │       └─ NEW: extract KotlinClassMetadata.Class with isValue=true → InlineClassInfo list
   │
   ├─ InlineClassInfo list
   │       │
   │       ├─ populates TypeMapper registry (NEW: registerInlineClasses)
   │       │       → classNameMap gains entries for inline class → Scala wrapper name
   │       │       → kotlinTypeToJvm gains entries for inline class → underlying JVM descriptor
   │       │
   │       └─ InlineClassGenerator.generate(inlineClasses) (NEW)
   │               → Map[fileName, wrapperContent]
   │
   ├─ BytecodeVerifier.verify (MODIFIED)
   │       → now recognizes inline class receiver types via TypeMapper registry
   │       → extension functions on inline class receivers pass verification
   │
   └─ CodeGenerator (MODIFIED — call expression fix)
           → extension methods on Duration receiver call DurationKt.method(self.rawValue)
           → new SkipReason: InlineClassMemberMangled for skipped member functions
```

## Component Responsibility Table

| Component | Change Type | What Changes | Depends On |
|-----------|-------------|--------------|------------|
| `InlineClassInfo` (Model.scala) | NEW data type | New case class added to Model.scala | Nothing |
| `ScanResult` (MetadataReader) | MODIFIED | New `inlineClasses` field | InlineClassInfo |
| `MetadataReader` | MODIFIED | Scan `KotlinClassMetadata.Class`, detect `isValue` | InlineClassInfo |
| `TypeMapper` | MODIFIED | Dynamic inline class registry, JVM type mapping | InlineClassInfo |
| `BytecodeVerifier` | MODIFIED | Use TypeMapper registry for receiver/param matching | TypeMapper registry |
| `InlineClassGenerator` | NEW | Generate AnyVal-style Scala wrappers | InlineClassInfo |
| `CodeGenerator` | MODIFIED | Call expression fix for inline class receivers | TypeMapper, wrappers |
| `SkipReason` | MODIFIED | Add `InlineClassMember` reason | Nothing |
| `GeneratorMain` | MODIFIED | Wire new scan output through pipeline | All above |

## Suggested Build Order

The components have strict dependency ordering:

### Phase 1: Foundation — Data model and detection

**Goal:** Detect inline classes from metadata. No code generation yet.

1. Add `InlineClassInfo` to `Model.scala` — no dependencies, pure data type
2. Extend `ScanResult` with `inlineClasses: List[InlineClassInfo] = Nil` — backward compatible default
3. Extend `MetadataReader` to scan `KotlinClassMetadata.Class` entries, detect `isValue`, extract underlying type — uses existing `toKotlinType` helper already in scope (DataClassCollector has it; can share or duplicate)
4. Write unit tests: verify Duration, Result, UInt are detected as inline classes with correct underlying types
5. Add `InlineClassMember` to `SkipReason`

**Why first:** Everything downstream depends on having `InlineClassInfo` populated. No risk of breaking existing functionality since `inlineClasses` defaults to `Nil`.

### Phase 2: TypeMapper and BytecodeVerifier registry

**Goal:** Make verification work for extension functions on inline class receivers.

6. Add `registerInlineClasses(classes: List[InlineClassInfo]): Unit` to TypeMapper (or a companion registry object) — populates mappings from inline class name to underlying JVM descriptor
7. Extend `kotlinTypeToJvm` in BytecodeVerifier to use the registry for inline class resolution
8. Wire `GeneratorMain` to call `registerInlineClasses` after scanning, before verification
9. Write verification tests: `fun Duration.foo(): Duration` should pass BytecodeVerifier after registration

**Why second:** TypeMapper and BytecodeVerifier changes are independent of code generation. Fixing verification first means existing extension functions on inline class receivers will start flowing through the pipeline (currently they are silently dropped). This validates the detection is working before generation is built.

**Risk:** Some extension functions on inline class receivers may reach CodeGenerator and fail at compile-test. CompileTestHarness will catch these and emit `CompileTestFailure` skips — existing safety net handles this.

### Phase 3: InlineClassGenerator — AnyVal wrapper generation

**Goal:** Generate usable Scala types for inline classes.

10. Implement `InlineClassGenerator.generate(classes: List[InlineClassInfo]): Map[String, String]` — generates one file per package with `class Foo(val underlying: Bar) extends AnyVal` (or opaque type, decide during implementation)
11. Wire into `GeneratorMain` Step 6.5
12. Write generation tests with scalameta assertions (pattern established by existing generators)

**Why third:** The wrapper types must exist before CodeGenerator can reference them in extension method return types and receiver types.

### Phase 4: CodeGenerator call expression fix

**Goal:** Extension methods on inline class receivers produce correct call expressions.

13. Modify `buildMethodDef` in CodeGenerator: detect when receiver is an inline class type, adjust the call expression to pass `self.underlyingPropertyName` instead of `self` as the first argument to the static method
14. Adjust return type handling: if return type is an inline class, the static method returns the underlying type — wrap in the AnyVal constructor (`Duration(result)`)
15. Write integration tests: generate extensions for `kotlin.time.Duration`, verify compilation, verify runtime behavior

**Why last:** Requires all prior phases to be working. The compile-test safety net catches any remaining issues.

## Anti-Patterns to Avoid

### Anti-Pattern 1: Hardcoding inline class names

**What people do:** Add `"kotlin/time/Duration" -> "J"` to `kotlinTypeToJvm` as a static map entry.

**Why it's wrong:** Every user-defined inline class in every Kotlin library breaks. The generator is supposed to be universal (any jar in, correct output out).

**Do this instead:** Discover inline classes dynamically via `MetadataReader`, populate TypeMapper registry at startup.

### Anti-Pattern 2: Trying to call mangled member functions

**What people do:** Attempt to generate extension methods for `Duration.plus(other: Duration)` by calling `Duration.plus-LRDsOJo(self.rawValue, other.rawValue)`.

**Why it's wrong:** The mangled name contains a `-` character which is not valid in a Scala identifier. Calling it requires reflection or `JvmStatic` workarounds. The hash is technically stable but brittle to depend on.

**Do this instead:** Skip inline class member functions (they have mangled names that BytecodeVerifier will not match). These are `SkipReason.InlineClassMember`. Extension functions on inline class receivers (in file facades) work normally and are the primary target.

### Anti-Pattern 3: Generating opaque types without companion apply

**What people do:** Generate `opaque type Duration = Long` without providing a way to construct values.

**Why it's wrong:** Callers who receive a `Duration` from Kotlin (boxed) cannot convert it to the opaque type without the companion `apply` or `from`.

**Do this instead:** Generate `class Duration(val rawValue: Long) extends AnyVal` with appropriate companion. This is more compatible with how Kotlin itself boxes/unboxes the type.

### Anti-Pattern 4: Skipping all inline class receivers in filters

**What people do:** Add inline class names to `problematicReceivers` or a new filter as a blanket skip.

**Why it's wrong:** Extension functions on inline class receivers are valid and useful — `fun Duration.format(): String` is real API. The point of this milestone is to make them work.

**Do this instead:** Fix the underlying verification and type mapping so they flow through naturally.

## Integration Points Summary

| Boundary | Communication | Notes |
|----------|---------------|-------|
| MetadataReader → GeneratorMain | `ScanResult.inlineClasses` new field | Backward compatible: defaults to Nil |
| GeneratorMain → TypeMapper | `TypeMapper.registerInlineClasses(list)` call | Must happen before BytecodeVerifier.verify |
| TypeMapper → BytecodeVerifier | Shared inline class registry | BytecodeVerifier delegates to TypeMapper for JVM type resolution |
| InlineClassGenerator → GeneratorMain | `Map[String, String]` same as other generators | Slotted between DataClassGenerator and SealedClassGenerator |
| CodeGenerator → TypeMapper | Uses updated `classNameMap` via registry | Extension methods reference generated wrapper type names |
| InlineClassInfo → CodeGenerator | Passed via GeneratorMain global state (same pattern as `inlineBodies`) | Or passed explicitly |

## Key Technical Facts (Verified)

| Fact | Source | Confidence |
|------|--------|------------|
| `Attributes.isValue(KmClass)` exists and detects inline classes | Cellar: kotlin-metadata-jvm 2.0.0 | HIGH |
| `KmClass.getInlineClassUnderlyingType()` exists | Cellar: kotlin-metadata-jvm 2.0.0 | HIGH |
| `KmClass.getInlineClassUnderlyingPropertyName()` exists | Cellar: kotlin-metadata-jvm 2.0.0 | HIGH |
| Duration underlying type is `long` (JVM `J`) | Bytecode inspection of kotlin-stdlib | HIGH |
| Duration member methods are mangled (`plus-LRDsOJo`) | Bytecode inspection of kotlin-stdlib | HIGH |
| Extension functions in file facades take unboxed underlying type | Bytecode inspection of `DurationKt` | HIGH |
| MetadataReader currently only reads FileFacade/MultiFileClassPart | Source read: MetadataReader.extractAll | HIGH |
| BytecodeVerifier.kotlinTypeToJvm has no inline class cases | Source read: BytecodeVerifier | HIGH |
| DataClassGenerator already filters out `kotlin/time` types | Source read: DataClassGenerator.verifyDataClasses | HIGH |

## Gaps Requiring Phase-Specific Research

1. **Generic inline classes**: Some inline classes have type parameters (e.g., `Result<T>`). The underlying type for `Result<T>` is `Any?`. How TypeMapper handles generic inline class type args needs investigation during Phase 3.

2. **Nullable inline class parameters**: When an inline class appears as a nullable type (`Duration?`), it is boxed on the JVM (`kotlin.time.Duration` object, not `long`). The generated extension method signature must use the boxed type in nullable position. The existing nullable handling in TypeMapper may need coordination with the inline class registry.

3. **Inline classes in parameter position** (not just receiver): Extension functions may have inline class parameters. BytecodeVerifier's `allParamTypesMatch` needs the same fix as receiver matching. This is the same code path, same fix, but needs explicit test coverage.

4. **`constructor-impl` vs `box-impl`**: For constructing the Scala wrapper from a static method return value, the correct call is the AnyVal constructor, not a static Kotlin method. This is straightforward but needs verification with actual compile tests.

## Sources

- Direct bytecode inspection: `kotlin/time/Duration.class` from kotlin-stdlib 2.0.x
- Cellar API lookup: `kotlin.metadata.Attributes`, `kotlin.metadata.KmClass`, `kotlin.metadata.ClassKind` from `org.jetbrains.kotlin:kotlin-metadata-jvm:2.0.0`
- Source read: All 11 files in `plugin/src/main/scala/kotlininterop/`
- [Kotlin inline value classes documentation](https://kotlinlang.org/docs/inline-classes.html)
- [KEEP inline classes proposal](https://github.com/Kotlin/KEEP/blob/master/proposals/inline-classes.md)

---
*Architecture research for: Kotlin inline class support in Scala extension generator*
*Researched: 2026-04-10*
