# Phase 6: Extension Generation - Research

**Researched:** 2026-04-11
**Domain:** Kotlin inline class member function extraction + Scala 3 extension method code generation
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- **-impl call body shape:** Explicit `self.rawValue` unwrap in generated method body — no implicit conversions. Generated body: `extension (self: Duration) def toIsoString: String = Duration.` `` `toIsoString-impl` `` `(self.rawValue)`. Use string interpolation + `.parse[Term]` for method names with hyphens — avoids scalameta AST backtick issues.
- **All inline class parameters also get unwrapped** (not just receiver) — `-impl` methods always take underlying JVM types.
- **Hash pattern detection:** methods containing hyphen + hash-like suffix (e.g. `plus-LRDsOJo`) → skip with `InlineClassMangledMethod`. Methods with `-impl` suffix only → normal, generate them.
- Use `JvmExtensionsKt.getSignature(fn).getName()` for JVM name (already in MetadataReader).
- **Skip report counts by category** (`InlineClassMangledMethod: 15`), not individual methods.
- **Runtime test target:** `example/src/test/` using the `KotlinScopeFunctionsTest` pattern. Exercise `Duration.toIsoString()` — returns String like `PT1H30M`, asserts return value.
- **Receiver type integration:** TypeMapper's `inlineClassScalaNames` overlay maps `kotlin/time/Duration` to the opaque wrapper FQN. CodeGenerator's existing `toScala()` calls pick up the wrapper type automatically — no special case.
- **Extension methods go in same package file** (`kotlin_time_extensions.scala`) alongside other kotlin.time extensions. Import for the opaque type added to the extension file header.

### Claude's Discretion
- Exact string template for -impl body generation
- Whether BytecodeVerifier needs additional changes for -impl method verification
- How to handle extension methods that return inline class types (wrap return value?)

### Deferred Ideas (OUT OF SCOPE)
- Member functions on inline classes (not extension functions) — different dispatch pattern, future phase
- `kotlin.Result<T>` generic inline class support — v1.2
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| GEN-01 | Extension methods on inline class receivers generate correct `-impl` static call bodies | MetadataReader must read `KmClass.getFunctions()` for inline classes; CodeGenerator body must call `Duration.`toIsoString-impl`(self.rawValue)` using string interpolation + `.parse[Term]` |
| GEN-02 | Hash-mangled operator methods skipped with `SkipReason.InlineClassMangledMethod` | `InlineClassMangledMethod` case exists in SkipReason; filter in CodeGenerator's `generateFilesFull` trackFilter pipeline; detection regex: name contains `-` and NOT ending in `-impl` |
| GEN-03 | Runtime integration tests validate actual method dispatch (not just compilation) | `example/src/test/` module, munit framework, `Duration.toIsoString()` returns ISO-8601 string (e.g., "PT1H30M") — asserts correct value; follows `KotlinScopeFunctionsTest` pattern |
</phase_requirements>

---

## Summary

Phase 6 implements code generation for member functions of Kotlin inline classes, surfacing them as Scala extension methods with correct `-impl` static dispatch call bodies. The core architectural challenge is that Duration's methods (like `toIsoString`, `isNegative`, `getInWholeDays`, etc.) are **member functions of the `Duration` class** — they are NOT extension functions in a `DurationKt` facade. They appear in `kotlin/time/Duration.class` as `public static final String toIsoString-impl(long)`. The `MetadataReader` currently extracts `InlineClassInfo` from `KotlinClassMetadata.Class` entries but discards member functions — Phase 6 must extend it to also read `kmClass.getFunctions()` and emit them as `KotlinExtensionFunction` records with the inline class as receiver.

The second critical challenge is the two categories of static methods on `Duration.class`:
1. `-impl` methods (safe to wrap): `toIsoString-impl`, `isNegative-impl`, `getInWholeDays-impl`, etc. (~20 methods)
2. Hash-mangled operators (skip): `plus-LRDsOJo`, `unaryMinus-UwyO8pc`, etc. (~12 methods)

The detection rule is straightforward: if the JVM name (from `JvmExtensionsKt.getSignature(fn).getName()`) ends with `-impl`, generate; if it contains a hyphen with a hash-like suffix, skip with `InlineClassMangledMethod`. The generated body uses string interpolation to avoid scalameta backtick issues with hyphens: `` s"Duration.`${jvmName}`(self.rawValue)".parse[Term] ``.

The runtime integration test in `example/src/test/` is mandatory — compile-test alone cannot catch wrong dispatch (calling wrong method name, wrong receiver unwrap).

**Primary recommendation:** Extend `MetadataReader.extractAll` for `KotlinClassMetadata.Class` inline classes to also read member functions, storing the JVM method name in `KotlinExtensionFunction.name`; add a new `implMethodName: Option[String]` field to the model (or encode directly as the function name), then in `CodeGenerator.buildMethodDef` detect when `fn.containingClass` is an inline class and emit the `-impl` body shape.

---

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `kotlin-metadata-jvm` | 2.1.20 | Read Kotlin metadata from `.class` files | Only official API for metadata; `KmClass.getFunctions()` reads member functions |
| `org.ow2.asm:asm` | 9.7.1 | Bytecode scanning for static method verification | Already in project; `StaticMethodCollector` reads `-impl` method names |
| `org.scalameta:scalameta` | 4.15.2 | Scala code generation via string interpolation + `.parse[Term]` | Already in project; string interpolation pattern (not AST builder) verified for hyphenated method names |
| `org.scalameta:munit` | 1.0.3 | Runtime integration tests | Already in project; `KotlinScopeFunctionsTest` is the blueprint |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `kotlin-stdlib` | 2.1.20 | Provides `Duration` class with `-impl` JVM methods | Available at test time; `Duration.toIsoString-impl(long)` is the primary test target |

**No new dependencies.** All required libraries are already in the project.

---

## Architecture Patterns

### Recommended Project Structure

The changes touch exactly these files:

```
plugin/src/main/scala/kotlininterop/
├── MetadataReader.scala     # NEW: read kmClass.getFunctions() for inline class types
├── Model.scala              # POSSIBLE: add jvmMethodName to KotlinExtensionFunction, or use name field
├── CodeGenerator.scala      # NEW: detect inline class receiver, emit -impl body
├── GeneratorMain.scala      # UNCHANGED: pipeline already handles inlineClasses
└── SkipReason.scala         # ALREADY EXISTS: InlineClassMangledMethod case ready

example/src/test/scala/
└── KotlinDurationTest.scala  # NEW: runtime integration test for Duration.toIsoString
```

### Pattern 1: Reading Inline Class Member Functions in MetadataReader

**What:** Extend `extractAll` for `KotlinClassMetadata.Class` to call `kmClass.getFunctions()` and emit `KotlinExtensionFunction` records where the inline class IS the receiver.

**When to use:** When the class is an inline class (`Attributes.isValue(kmClass)` is true)

**Key insight:** `fn.getReceiverParameterType` is `null` for member functions (they have no explicit receiver in Kotlin metadata — the class IS the receiver). The function is emitted as `KotlinExtensionFunction` with `receiverType = KotlinType(className)` (the inline class itself).

**JVM name lookup:** `JvmExtensionsKt.getSignature(fn)?.getName()` returns the JVM method name, e.g. `toIsoString-impl` or `plus-LRDsOJo`. The Kotlin metadata `fn.getName()` returns the clean name `toIsoString`.

```scala
// Source: MetadataReader.scala extractAll branch for KotlinClassMetadata.Class
case cls: KotlinClassMetadata.Class =>
  val kmClass = cls.getKmClass
  if Attributes.isValue(kmClass) && Attributes.getVisibility(kmClass) == Visibility.PUBLIC then
    val tpMap = kmClass.getTypeParameters.asScala.map(tp => (tp.getId, tp.getName)).toMap
    val tpNames = kmClass.getTypeParameters.asScala.toList.map(_.getName)
    val underlyingType = kmClass.getInlineClassUnderlyingType()
    val underlyingPropName = kmClass.getInlineClassUnderlyingPropertyName()
    if underlyingType != null && underlyingPropName != null then
      val inlineInfo = InlineClassInfo(className, underlyingPropName, toKotlinType(underlyingType, tpMap), tpNames)
      // Also read member functions as extension functions on the inline class receiver
      val memberFns = kmClass.getFunctions.asScala.toList
        .filter(fn => Attributes.getVisibility(fn) == Visibility.PUBLIC)
        .flatMap { fn =>
          val jvmSig = try Option(JvmExtensionsKt.getSignature(fn)).map(_.getName) catch case NonFatal(_) => None
          jvmSig.map { jvmName =>
            KotlinExtensionFunction(
              name = jvmName,  // Use JVM name directly (e.g. "toIsoString-impl")
              receiverType = KotlinType(className),
              returnType = toKotlinType(fn.getReturnType, tpMap),
              parameters = fn.getValueParameters.asScala.toList.map { vp =>
                KotlinParam(vp.getName, toKotlinType(vp.getType, tpMap), Attributes.getDeclaresDefaultValue(vp))
              },
              containingClass = className,
              facadeClass = None,
            )
          }
        }
      ScanResult(memberFns, Nil, Nil, List(inlineInfo))
    else ScanResult(Nil, Nil)
  else ScanResult(Nil, Nil)
```

**Alternative approach:** Store JVM name as `name` field directly. The clean Kotlin name is recoverable by stripping `-impl` suffix. This avoids adding a new field to Model.

### Pattern 2: Hash-Mangled Method Detection and Skip

**What:** In `CodeGenerator.generateFilesFull`, before generating bodies, filter inline class member functions whose JVM name contains a hash-like suffix.

**Detection rule** (HIGH confidence from bytecode inspection):
- JVM name ends with `-impl` → safe to generate (`toIsoString-impl`, `isNegative-impl`)
- JVM name contains `-` but NOT ending in `-impl` → hash-mangled → `InlineClassMangledMethod`
- Specific patterns seen: `-LRDsOJo`, `-UwyO8pc` (7-8 char base64-like hash after hyphen)

```scala
// Source: CodeGenerator.generateFilesFull trackFilter pipeline
// Add after existing filters, before verify step:
.pipe(trackFilter(_) { ext =>
  val isInlineMemberFn = TypeMapper.isInlineClass(ext.containingClass) // new helper
  if isInlineMemberFn then
    val name = ext.name // already the JVM name
    if name.endsWith("-impl") then None  // safe: generate
    else if name.contains("-") then
      Some(SkipReason.InlineClassMangledMethod(ext.containingClass, name))
    else None  // no hyphen: not an -impl, skip anyway or handle separately
  else None
})
```

**Important:** The skip must happen BEFORE `BytecodeVerifier.verify` since the mangled names exist in bytecode (the verifier would not find a normal match for them with a `Duration` receiver type check).

### Pattern 3: Generating the -impl Call Body

**What:** In `CodeGenerator.buildMethodDef`, detect when the extension function is an inline class member (indicated by JVM name ending in `-impl`) and generate the static dispatch body with receiver unwrap.

**Generated body shape for `toIsoString-impl`:**
```scala
extension (self: kotlin.time.Duration)
  def toIsoString: String = Duration.`toIsoString-impl`(self.rawValue)
```

**String interpolation approach** (resolves the STATE.md scalameta backtick concern):
```scala
// Source: CodeGenerator.scala buildMethodDef
val isImplMethod = fn.name.endsWith("-impl")
val body: Term =
  if isImplMethod then
    val targetClass = fn.containingClass.split('/').last  // "Duration"
    val cleanName = fn.name  // "toIsoString-impl" — keep hyphens, use backticks
    val argExprs = ("self.rawValue" :: fn.parameters.map(p => s"${p.name}.rawValue_if_inline_or_just_name")).mkString(", ")
    s"$targetClass.`$cleanName`($argExprs)".parse[Term].get
  else
    // existing body generation path
```

**Scala method name (shown to user):** Strip `-impl` suffix for the Scala method name:
```scala
val scalaMethodName = if fn.name.endsWith("-impl") then fn.name.stripSuffix("-impl") else fn.name
```

**Parameter unwrapping:** For parameters that are also inline class types, their values must be unwrapped too. `TypeMapper.isInlineClass(paramType.className)` should check the registry. In practice, Duration's `-impl` methods all take `long` primitives directly; parameter unwrapping matters for cross-inline-class methods.

### Pattern 4: BytecodeVerifier for -impl Methods

**Current state:** `BytecodeVerifier.verify` looks up `(ext.containingClass, ext.name)` in the static method map. For inline class member functions stored with `name = "toIsoString-impl"` and `containingClass = "kotlin/time/Duration"`, the bytecode scan WILL find `(kotlin/time/Duration, toIsoString-impl)` with `paramTypes = ["J"]` (the long rawValue). The `receiverTypeMatches` check is the issue: it expects to match Duration → `J`, but the function's `receiverType` is `KotlinType("kotlin/time/Duration")` and the first param is `J` (long).

**Verification:** `receiverTypeMatches(KotlinType("kotlin/time/Duration"), "J")` calls `kotlinTypeToJvm("kotlin/time/Duration")` which returns `"J"` via `inlineClassJvmTypes` overlay (registered in Phase 4). So the existing `receiverTypeMatches` logic ALREADY handles this correctly — no BytecodeVerifier changes needed for the receiver.

**Parameter count:** `expectedParamCount = fn.parameters.size + 1` — for `toIsoString-impl(long)`, parameters is empty, expected = 1. The bytecode method `toIsoString-impl(long)` has paramCount = 1. Match.

**Conclusion:** BytecodeVerifier does not need changes if functions are stored with JVM names and correct receiver type. The existing overlay mechanism handles inline class JVM type matching.

### Pattern 5: Runtime Integration Test Structure

**Blueprint:** `example/src/test/scala/KotlinScopeFunctionsTest.scala` — creates Kotlin values, calls extension methods, asserts results.

**Duration factory:** The opaque type wrapper provides `Duration.apply(rawValue: Long): Duration`. To get a known Duration, use `Duration(3_600_000_000_000L)` for 1 hour (in nanoseconds) or use `DurationKt.toDuration(1, DurationUnit.HOURS)` which returns a `Long` that can be wrapped.

**Import pattern:**
```scala
import kotlin.time._ktInterop.*      // toDuration extension (Int/Long/Double)
import kotlin.time.Duration          // opaque type
import kotlin.time.Duration.Duration // if needed for factory access
import kotlin.time.DurationUnit
```

**Test assertion:**
```scala
test("Duration.toIsoString returns ISO-8601 string") {
  val oneHour = 1.toDuration(DurationUnit.HOURS)  // via generated extension
  val iso = oneHour.toIsoString                    // via Phase 6 generated extension
  assertEquals(iso, "PT1H")
}
```

**Why `toIsoString`:** It is stable across Kotlin versions, returns a human-readable `String`, easy to assert without floating-point tolerance. Confirmed JVM signature: `public static final String toIsoString-impl(long)` in `kotlin.time.Duration`.

### Pattern 6: Extension File Header Import

**What:** The `kotlin_time_extensions.scala` file currently has `package kotlin.time`. The opaque type `Duration` is in the same package, so it is directly accessible — **no import needed** for `Duration` from within `kotlin.time` package. Similarly, the generated extension block for Duration receiver uses `self: Duration` (not `self: kotlin.time.Duration`).

**Verification from existing file:** `kotlin_time_extensions.scala` already has extensions for `Double`, `Int`, `Long` with return type `kotlin.time.Duration` (fully qualified). Phase 6 extensions will be in the same file, adding a new `extension (self: Duration)` block.

### Anti-Patterns to Avoid

- **Using scalameta Term.Name for hyphenated names:** `Term.Name("toIsoString-impl")` does NOT generate backtick-quoted names — it produces invalid syntax. Use string interpolation: `` s"Duration.`toIsoString-impl`(self.rawValue)".parse[Term].get ``. This is the confirmed approach from CONTEXT.md.
- **Calling fn.name for the Scala method name without stripping -impl:** The user sees `def toIsoString-impl(...)` instead of `def toIsoString(...)`. The Scala name must strip the suffix.
- **Using `ext.name` (JVM name) for `BytecodeVerifier.verify` lookup before registration:** This only works after `registerInlineClasses` runs. GeneratorMain already calls registration at Step 1.5.
- **Attempting to access Duration member functions via `fn.getReceiverParameterType`:** It returns `null` for member functions — use the class name directly as receiver.
- **Generating bodies for `toString-impl`, `hashCode-impl`, `equals-impl`:** These are already provided by the opaque type wrapper in `kotlin_time_Duration_wrapper.scala`. Skip them to avoid duplicate definitions.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Backtick-quoting hyphenated method names | Custom name-escaper | String interpolation + `.parse[Term]` | Scalameta `Term.Name` does not generate backtick-quoted output for hyphenated names; string interpolation confirmed working in WrapperGenerator/SealedClassGenerator |
| Deriving JVM name from Kotlin name | Manual `-impl` suffix addition | `JvmExtensionsKt.getSignature(fn).getName()` | Kotlin may change mangling rules; always read from metadata |
| Hash detection algorithm | Regex on name length/chars | Simple rule: contains `-` AND does NOT end in `-impl` | The known patterns (`-LRDsOJo`, `-UwyO8pc`) are all hash-mangled operators; `-impl` suffix is the only safe form |

**Key insight:** The critical complexity is that Duration methods live on the `Duration.class` itself, not on a separate `DurationKt` facade. Never assume inline class member functions follow the facade-class pattern of regular Kotlin extension functions.

---

## Common Pitfalls

### Pitfall 1: toString-impl / hashCode-impl / equals-impl Collision
**What goes wrong:** MetadataReader reads `toString-impl`, `hashCode-impl`, `equals-impl` as member functions. CodeGenerator attempts to generate them. The opaque wrapper already provides `def toString: String = self.toString`. Duplicate method definition causes compile error.
**Why it happens:** `KmClass.getFunctions()` returns all public functions including standard object protocol methods.
**How to avoid:** Skip functions whose JVM name is in `Set("toString-impl", "hashCode-impl", "equals-impl", "compareTo-impl", "constructor-impl", "box-impl", "unbox-impl", "equals-impl0")`.
**Warning signs:** Compile-test failure mentioning "already defined" or "ambiguous".

### Pitfall 2: JvmExtensionsKt.getSignature Returns Null
**What goes wrong:** `JvmExtensionsKt.getSignature(fn)` can return `null` for functions without a JVM signature annotation. Calling `.getName()` throws NPE.
**Why it happens:** Not all Kotlin metadata functions have JVM signature annotations (some abstract interface methods, etc.).
**How to avoid:** `Option(JvmExtensionsKt.getSignature(fn)).map(_.getName)` — skip if None.
**Warning signs:** NullPointerException in MetadataReader during scan.

### Pitfall 3: TypeMapper.registerInlineClasses Points to Wrong FQN
**What goes wrong:** `inlineClassScalaNames("kotlin/time/Duration")` currently returns `"kotlin.time.Duration"` (from `ic.className.replace('/', '.')`). The generated extension block uses `self: kotlin.time.Duration`. If the opaque wrapper is in scope as just `Duration` (same package), there may be a type mismatch.
**Why it happens:** The extension file is in `package kotlin.time`, where `Duration` is directly accessible. `kotlin.time.Duration` and `Duration` resolve to the same type within the package, so this is NOT a problem — but the TypeMapper should update the overlay to the full qualified name for use in OTHER packages' extension files.
**How to avoid:** Current behavior is correct for `kotlin.time` package. For extensions on Duration from other packages, the FQN `kotlin.time.Duration` works.
**Warning signs:** "not found: type Duration" in generated extension files from packages other than `kotlin.time`.

### Pitfall 4: Parameter Unwrapping for Inline Class Parameters
**What goes wrong:** Some Duration methods take another Duration as a parameter: e.g., `compareTo-LRDsOJo(long, long)`. If CodeGenerator emits `Duration.compareTo-LRDsOJo(self.rawValue, other)` without unwrapping `other`, the call fails because `other` has type `Duration` (opaque = Long) but the method expects `long`.
**Why it happens:** `-impl` methods always take underlying JVM types for ALL inline class parameters, not just the receiver.
**How to avoid:** For each parameter, check if its type is a registered inline class and emit `.rawValue` (or the property name) unwrap. This is the locked decision in CONTEXT.md.
**Warning signs:** Compile error "type mismatch: found kotlin.time.Duration, required Long".

### Pitfall 5: containingClass Used for Static Call Target
**What goes wrong:** Current `buildMethodDef` derives `targetClassName = fn.containingClass.split('/').last`. For Duration member functions, `containingClass = "kotlin/time/Duration"`, so `targetClassName = "Duration"`. The call `Duration.toIsoString-impl(self.rawValue)` is correct — Duration is the class holding the static methods. BUT: if the extension file is in `package kotlin.time`, `Duration` is the opaque type, NOT the Java class. Scala and the JVM resolve `Duration.toIsoString-impl` against the opaque type's companion object, not the Java class.
**Why it happens:** The opaque type companion `object Duration` is Scala — it does not expose Java static methods of `kotlin.time.Duration`. Scala will not forward `Duration.toIsoString-impl(...)` to the Java static method automatically.
**How to avoid:** Use the fully qualified Java class reference: `` `kotlin.time.Duration`.`toIsoString-impl`(self.rawValue) `` or cast via `classOf` — BUT actually the standard pattern used in all other extensions is `ClassName.methodName(args)` where `ClassName` refers to the Kotlin Kt class. For inline class member functions, the class itself (`kotlin.time.Duration`) is both the opaque type AND the Java class holding the statics. In Scala 3, calling a Java static method via `ClassName.staticMethod()` uses the Java class name. The Scala opaque type `Duration` has the same name as the Java class `Duration` — in `package kotlin.time`, `Duration` resolves to the Scala opaque type, which does NOT have `-impl` methods. **Resolution:** Use the fully qualified class: `` `kotlin.time.Duration`.`toIsoString-impl`(self.rawValue) `` OR import the Java class explicitly under an alias. This is the key unsolved question that needs a spike.
**Warning signs:** "value toIsoString-impl is not a member of object kotlin.time.Duration" (Scala companion, not Java class).

---

## Code Examples

Verified from bytecode inspection and existing codebase patterns:

### Duration.toIsoString-impl JVM Signature
```
// Source: javap kotlin.time.Duration
public static final java.lang.String toIsoString-impl(long);
descriptor: (J)Ljava/lang/String;
```

### Duration -impl Methods (generate these)
```
// Source: javap kotlin.time.Duration - all public static final
boolean isNegative-impl(long)          // returns Boolean
boolean isPositive-impl(long)          // returns Boolean
boolean isInfinite-impl(long)          // returns Boolean
boolean isFinite-impl(long)            // returns Boolean
int getHoursComponent-impl(long)       // returns Int
int getMinutesComponent-impl(long)     // returns Int
int getSecondsComponent-impl(long)     // returns Int
int getNanosecondsComponent-impl(long) // returns Int
double toDouble-impl(long, DurationUnit) // returns Double
long toLong-impl(long, DurationUnit)   // returns Long
int toInt-impl(long, DurationUnit)     // returns Int
long getInWholeDays-impl(long)         // returns Long
long getInWholeHours-impl(long)        // returns Long
long getInWholeMinutes-impl(long)      // returns Long
long getInWholeSeconds-impl(long)      // returns Long
long getInWholeMilliseconds-impl(long) // returns Long
long getInWholeMicroseconds-impl(long) // returns Long
long getInWholeNanoseconds-impl(long)  // returns Long
String toString-impl(long, DurationUnit, int) // override - SKIP (duplicate)
String toIsoString-impl(long)          // returns String  <- TEST TARGET
// toComponents-impl (Function param) - complex, may be out of scope for P01
```

### Duration Hash-Mangled Methods (skip these, ~12 methods)
```
// Source: javap kotlin.time.Duration
long unaryMinus-UwyO8pc(long)       // InlineClassMangledMethod
long plus-LRDsOJo(long, long)       // InlineClassMangledMethod
long minus-LRDsOJo(long, long)      // InlineClassMangledMethod
long times-UwyO8pc(long, int)       // InlineClassMangledMethod
long times-UwyO8pc(long, double)    // InlineClassMangledMethod
long div-UwyO8pc(long, int)         // InlineClassMangledMethod
long div-UwyO8pc(long, double)      // InlineClassMangledMethod
double div-LRDsOJo(long, long)      // InlineClassMangledMethod
long getAbsoluteValue-UwyO8pc(long) // InlineClassMangledMethod
int compareTo-LRDsOJo(long, long)   // InlineClassMangledMethod
long truncateTo-UwyO8pc$kotlin_stdlib(long, DurationUnit) // skip ($)
```

### Body Generation via String Interpolation
```scala
// Source: CONTEXT.md + WrapperGenerator pattern (string interpolation)
// For JVM name "toIsoString-impl", containing class "kotlin/time/Duration":
val targetClass = fn.containingClass.split('/').last  // "Duration"
val jvmName = fn.name                                  // "toIsoString-impl"
val bodyStr = s"""_root_.kotlin.time.Duration.`$jvmName`(self.rawValue)"""
val body: Term = bodyStr.parse[Term].get
```
**Note:** Using `_root_.kotlin.time.Duration` bypasses the Scala opaque type and resolves directly to the Java class reference, accessing its static methods. This avoids the Pitfall 5 collision.

### KotlinExtensionFunction Model for Duration.toIsoString
```scala
// Constructed by MetadataReader.extractAll for kotlin/time/Duration.class
KotlinExtensionFunction(
  name = "toIsoString-impl",         // JVM name — drives both skip check and body gen
  receiverType = KotlinType("kotlin/time/Duration"),
  returnType = KotlinType("kotlin/String"),
  parameters = Nil,
  containingClass = "kotlin/time/Duration",
  facadeClass = None,
)
```

### Scala Method Name (user-facing, strip -impl)
```scala
// Source: CodeGenerator.buildMethodDef
val scalaMethodName = if fn.name.endsWith("-impl") then fn.name.stripSuffix("-impl") else fn.name
// "toIsoString-impl" -> "toIsoString"
// Used for: termName(scalaMethodName) in the Defn.Def
```

### Runtime Test Pattern
```scala
// Source: KotlinScopeFunctionsTest.scala pattern (munit)
// New file: example/src/test/scala/KotlinDurationTest.scala
import kotlin.time._ktInterop.*
import kotlin.time.{Duration, DurationUnit}

class KotlinDurationTest extends munit.FunSuite:

  test("Duration.toIsoString returns ISO-8601 representation") {
    val oneHour: Duration = 1.toDuration(DurationUnit.HOURS)
    assertEquals(oneHour.toIsoString, "PT1H")
  }

  test("Duration.isNegative returns true for negative duration") {
    val neg: Duration = (-1).toDuration(DurationUnit.SECONDS)
    assert(neg.isNegative)
  }
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Kotlin inline class operator encoding: `-LRDsOJo` suffix (hash changed in Kotlin 1.4.30) | Hash is not public API; derived from internal algorithm | Kotlin 1.4.30 | Never reconstruct hash; read JVM name from metadata |
| `fn.getName()` returns Kotlin name | `JvmExtensionsKt.getSignature(fn).getName()` returns JVM name with `-impl` suffix | kotlin-metadata-jvm 1.x → 2.x | Must use JVM signature API for accurate JVM names |
| Manual static dispatch call | String interpolation + `.parse[Term]` for hyphenated names | Phase 5 established pattern | Backtick quoting via string interpolation is the project standard |

**Deprecated/outdated:**
- `Term.Name("method-impl")`: Does not produce backtick-quoted output in scalameta — use string interpolation template instead.

---

## Open Questions

1. **Static method access conflict: Scala opaque type `Duration` vs Java class `Duration`**
   - What we know: In `package kotlin.time`, `Duration` refers to the Scala opaque type (companion object), NOT the Java class holding static `-impl` methods. Calling `Duration.toIsoString-impl(...)` would fail as "not a member of object Duration" unless the Scala companion forwards it.
   - What's unclear: Does Scala 3's opaque type interaction with Java static methods provide any automatic forwarding? (Almost certainly not — requires verification.)
   - Recommendation: Use `_root_.kotlin.time.Duration.`toIsoString-impl`` or an `import kotlin.time.{Duration as DurationKt}` alias in the generated body. The simplest and most consistent path is the `_root_` prefix. Spike required before planning.

2. **`toComponents-impl` with Function parameters**
   - What we know: `toComponents-impl` takes `Function2/3/4/5` generic parameters — the function lambda wrapping pattern is already in `CodeGenerator.adaptFunctionArg`.
   - What's unclear: Whether these 4 overloads are within Phase 6 scope or should be deferred.
   - Recommendation: Skip for Phase 6 (mark as `InternalOrUnsupported("FunctionParamInlineImpl")`), implement in Phase 7 with full coverage work.

3. **Unsigned type member functions (UInt, ULong, UByte, UShort)**
   - What we know: `UInt.class` has `toString-impl(int)`, `hashCode-impl(int)`, `equals-impl(int, Object)` — only standard protocol methods, no domain-specific methods like Duration has.
   - What's unclear: Where are UInt arithmetic extensions? Answer: `UnsignedKt` has hash-mangled `uintRemainder-J1ME1BU`, `uintDivide-J1ME1BU` — all hash-mangled, all must be skipped.
   - Recommendation: Phase 6 generates very few UInt methods (probably just `toString-impl` which should be skipped anyway). Focus on Duration. COV-02 (unsigned type extensions) is Phase 7.

---

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | munit 1.0.3 |
| Config file | `build.sbt` (testFrameworks += new TestFramework("munit.Framework")) |
| Quick run command | `sbt "plugin/testOnly kotlininterop.CodeGeneratorTest"` |
| Full suite command | `sbt "plugin/test; example/test"` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| GEN-01 | CodeGenerator emits `-impl` body for Duration receiver | unit | `sbt "plugin/testOnly kotlininterop.CodeGeneratorTest"` | ❌ Wave 0 |
| GEN-01 | MetadataReader reads Duration member functions | unit | `sbt "plugin/testOnly kotlininterop.MetadataReaderTest"` | ✅ (file exists, new test case needed) |
| GEN-02 | Hash-mangled methods skip with InlineClassMangledMethod | unit | `sbt "plugin/testOnly kotlininterop.CodeGeneratorTest"` | ❌ Wave 0 |
| GEN-03 | Runtime Duration.toIsoString dispatch returns "PT1H" | integration | `sbt "example/testOnly KotlinDurationTest"` | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** `sbt "plugin/testOnly kotlininterop.CodeGeneratorTest kotlininterop.MetadataReaderTest"`
- **Per wave merge:** `sbt "plugin/test; example/test"`
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — add test for `-impl` body generation with Duration receiver (add to existing file)
- [ ] `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — add test for InlineClassMangledMethod skip for `plus-LRDsOJo`
- [ ] `plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala` — add test: `scanJarFull` on stdlib yields `toIsoString-impl` as function name for Duration receiver (add to existing file)
- [ ] `example/src/test/scala/KotlinDurationTest.scala` — new runtime integration test file (REQ GEN-03)

---

## Sources

### Primary (HIGH confidence)
- `javap kotlin.time.Duration` — confirmed all `-impl` JVM signatures, hash-mangled method names, param/return types
- `javap kotlin.time.DurationKt` — confirmed Duration member functions are NOT in DurationKt facade
- `cellar get-external org.jetbrains.kotlin:kotlin-metadata-jvm:2.1.20 kotlin.metadata.KmClass` — confirmed `getFunctions()` member
- `cellar get-external org.jetbrains.kotlin:kotlin-metadata-jvm:2.1.20 kotlin.metadata.jvm.JvmExtensionsKt` — confirmed `getSignature()` companion method
- Project source files: `MetadataReader.scala`, `CodeGenerator.scala`, `BytecodeVerifier.scala`, `TypeMapper.scala`, `WrapperGenerator.scala`, `Model.scala`, `SkipReason.scala`, `GeneratorMain.scala`
- `plugin/src/test/scala/kotlininterop/BytecodeVerifierTest.scala` — confirmed inline class JVM type matching already works for Duration
- `plugin/src/test/scala/kotlininterop/InlineClassModelTest.scala` — confirmed `InlineClassMangledMethod` case exists

### Secondary (MEDIUM confidence)
- `kotlin.time.DurationKt.javap` cross-referenced with MetadataReader source — confirmed Duration extensions (toDuration) are in DurationKt facade, Duration member functions are in Duration.class itself
- `example/target/scala-3.6.4/src_managed/main/kotlin-interop/kotlin_time_Duration_wrapper.scala` — confirmed opaque type wrapper content and package placement
- `example/target/scala-3.6.4/src_managed/main/kotlin-interop/kotlin_time_extensions.scala` — confirmed current state: no Duration-receiver extensions generated

### Tertiary (LOW confidence)
- Assumption: Scala 3 opaque type companion `object Duration` does NOT expose Java static methods from the underlying `kotlin.time.Duration` Java class — this requires a spike to confirm. The `_root_` prefix approach is proposed as the workaround.

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — all libraries already in project, versions verified
- Architecture: HIGH — JVM bytecode inspected directly, metadata API verified via cellar, existing code patterns confirmed
- Pitfalls: HIGH — Pitfall 5 (opaque type vs Java class name conflict) identified from first principles and requires spike confirmation; others are HIGH
- Open Questions: MEDIUM — static method access resolution requires spike

**Research date:** 2026-04-11
**Valid until:** 2026-05-11 (stable: kotlin-metadata-jvm 2.1.x, Scala 3.6.x, JVM inline class encoding)
