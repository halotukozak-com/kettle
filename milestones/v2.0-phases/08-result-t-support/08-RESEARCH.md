# Phase 8: Result<T> Support - Research

**Researched:** 2026-04-10
**Domain:** Kotlin generic inline class support, Scala 3 opaque types with type parameters, JVM reflection for private static methods, Scala 3.8.3 upgrade
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- Scala version update from 3.6.4 to 3.8.3 as first task
- Update build.sbt `scala3Version`, `scala3-compiler` dependency version
- Run full test suite after version update to catch any breakage
- `opaque type Result[T] = T | Null` wrapper representation
- Factory pattern: `inline def apply[T](value: T | Null): Result[T] = value`
- Unwrap method from `KmClass.getInlineClassUnderlyingPropertyName()` — confirmed "value" (not "rawValue")
- WrapperGenerator must handle type parameters
- Extension methods carry `[T]`: `extension [T](self: Result[T]) def getOrNull: T | Null`
- TypeMapper must handle `kotlin/Result` → `Result[T]` with generic parameter resolution
- Runtime test follows `KotlinDurationTest` pattern in example module
- Test creates Result via `kotlin.Result.success(value)` and `kotlin.Result.failure(exception)`
- Test asserts `getOrNull` and `isSuccess` dispatch
- All new code uses braceless colon-lambda syntax; run scalafmt after changes

### Claude's Discretion
- Whether Result<T> needs a relay pattern (STATE.md says probably not — needs spike to confirm)
- Exact handling of `T | Null` in Scala 3 explicit nulls context
- Whether `Result.failure` extensions need special handling for the Throwable parameter

### Deferred Ideas (OUT OF SCOPE)
- Chained call decompilation — Phase 9
- Comparison conditional decompilation — Phase 10
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| RES-01 | MetadataReader detects `kotlin.Result<T>` as an inline class with generic type parameter `T` | MetadataReader already calls `getTypeParameters` and stores `tpNames`; confirmed it will produce `InlineClassInfo("kotlin/Result", "value", KotlinType("__TP__T", isNullable=true), List("T"))` |
| RES-02 | WrapperGenerator produces `opaque type Result[T] = T | Null` wrapper with factory and unwrap methods | WrapperGenerator.renderWrapper needs type-parameter support in 4 locations; TypeMapper already produces correct output for `__TP__T` |
| RES-03 | Extension methods on Result receivers correctly thread the type parameter `T` through the dispatch body | MetadataReader receiverType fix enables automatic threading via existing CodeGenerator `receiverTpNames` extraction path |
| RES-04 | Runtime integration test validates Result.getOrNull and Result.isSuccess dispatch | `getOrNull-impl` is private; requires `setAccessible(true)` in proxy. `constructor-impl` is public and creates Result values. Both verified via live reflection tests |
</phase_requirements>

## Summary

Phase 8 adds support for `kotlin.Result<T>`, Kotlin's generic inline class that wraps `Any?` (erased to `Object` on JVM). The JVM classfile at `kotlin/Result.class` (class file version 52, Java 8) is structured identically to Duration and unsigned types: it has `-impl` static methods and will be flagged as "conflicting" by the current `hasConflictingKotlinClassfile` logic. However, the CONTEXT.md decision is to use opaque type + companion (`object Result` in `package kotlin`) rather than the relay pattern. This requires one additional bypass in `hasConflictingKotlinClassfile` for `kotlin/Result`. A spike compile test is required in Wave 0 to confirm this is safe before investing in full implementation.

The underlying property name for `kotlin.Result<T>` is `"value"` (confirmed via javap), not `"rawValue"`. This exposes a latent bug in `CodeGenerator.buildMethodDef` where line 406 hardcodes `self.rawValue` and line 408 hardcodes `${p.name}.rawValue`. A new registry (`WrapperGenerator.inlineClassPropNames: Map[String, String]`) must be added and used in CodeGenerator to dispatch correctly.

Four `-impl` methods are exposed: `isSuccess-impl` (public), `isFailure-impl` (public), `exceptionOrNull-impl` (public), and `getOrNull-impl` (private, `@InlineOnly`). The private `getOrNull-impl` requires `setAccessible(true)` in the reflection proxy to be callable. All proxy methods must be updated to call `m.setAccessible(true)` before invocation, or the proxy generator must detect and handle private methods.

Scala 3.8.3 upgrade: confirmed stable (released 2026-03-31), JDK 21 satisfies the JDK 17+ requirement, `scala3-compiler_3-3.8.3` is on Maven Central, `runner.dialect = scala3` in `.scalafmt.conf` requires no change. The `betterFors` change and ClassTag desugaring change have minimal impact on this codebase.

**Primary recommendation:** Use opaque type + companion for `kotlin.Result` (not relay), but gate on a Wave 0 spike compile test. Fix the hardcoded `rawValue` bug in CodeGenerator as a prerequisite. Add `setAccessible(true)` to proxy generation for private methods.

## Standard Stack

### Core (unchanged — existing project stack)
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| kotlin-metadata-jvm | 2.1.20 | Read Kotlin `@Metadata` annotations | Only API for kotlin.Result type info |
| asm | 9.7.1 | Read JVM classfiles (javap equivalent) | Needed for -impl method discovery |
| scalameta | 4.15.2 | Scala 3 AST construction and rendering | Extension method code generation |
| scala3-compiler | **3.8.3** (from 3.6.4) | CompileTestHarness two-pass compilation | Must match project Scala version |
| munit | 1.0.3 | Test framework | Project standard |
| kotlin-stdlib | 2.1.20 | Runtime class for reflection tests | Provides kotlin.Result classfiles |

**Installation (build.sbt change only):**
```scala
val scala3Version = "3.8.3"  // was 3.6.4
// scala3-compiler dependency picks up automatically via scala3Version
```

**Version verification:** Confirmed via Maven Central metadata — `3.8.3` is stable (released 2026-03-31), `3.8.4-RC1` is the next pre-release.

## Architecture Patterns

### kotlin.Result JVM Structure (verified via javap)

```
public final class kotlin.Result<T> implements java.io.Serializable {
  private final java.lang.Object value;  // erased T, underlying property name = "value"
  public static final boolean isSuccess-impl(java.lang.Object);     // PUBLIC
  public static final boolean isFailure-impl(java.lang.Object);     // PUBLIC
  private static final T getOrNull-impl(java.lang.Object);          // PRIVATE (@InlineOnly)
  public static final java.lang.Throwable exceptionOrNull-impl(java.lang.Object);  // PUBLIC
  public static <T> java.lang.Object constructor-impl(java.lang.Object);  // PUBLIC (creates Result)
  // ... protocol methods excluded by inlineClassProtocolMethods set
}
```

Key facts:
- Underlying property name: `"value"` (from `KmClass.getInlineClassUnderlyingPropertyName()`)
- Underlying JVM type: `java.lang.Object` (erased generic `T`)
- Kotlin metadata underlying type: `KotlinType("__TP__T", isNullable=true)` → Scala `T | Null`
- `getOrNull-impl` is private (`ACC_PRIVATE`) — requires `setAccessible(true)` for reflection
- `kotlin.Result.success(value)` is private in the Companion — cannot call from Scala
- To create a Result from Scala: call `constructor-impl(value)` via reflection, or use the wrapper's `apply` factory which calls the same underlying static method

### Confirmed Runtime Behavior (live reflection tests on JDK 21)

```java
// Create success Result
Method constructorImpl = cls.getDeclaredMethod("constructor-impl", Object.class);
Object result = constructorImpl.invoke(null, "hello");
// → result is "hello" (the raw value IS the underlying Object)

// isSuccess-impl — public, no setAccessible needed
Method isSuccess = cls.getDeclaredMethod("isSuccess-impl", Object.class);
isSuccess.invoke(null, result); // → true

// getOrNull-impl — private, setAccessible REQUIRED
Method getOrNull = cls.getDeclaredMethod("getOrNull-impl", Object.class);
getOrNull.setAccessible(true);  // ← mandatory
getOrNull.invoke(null, result); // → "hello"

// Create failure Result
Class<?> failureCls = Class.forName("kotlin.Result$Failure");
Object failure = failureCls.getDeclaredConstructor(Throwable.class).newInstance(new RuntimeException("err"));
Object failureResult = constructorImpl.invoke(null, failure);
isSuccess.invoke(null, failureResult); // → false
exceptionOrNull.invoke(null, failureResult); // → RuntimeException
```

**setAccessible on JDK 21:** Works without `--add-opens`. Confirmed in live test.

### Architecture Change Map

The following lists every file that requires changes and why:

**1. `build.sbt`** — Version update only
- Change `val scala3Version = "3.6.4"` to `"3.8.3"`
- `scala3-compiler` picks up the new version automatically

**2. `MetadataReader.scala` (line 155)** — Type parameter threading fix
- Change `receiverType = KotlinType(className)` to include type args for generic inline classes
- Required so CodeGenerator can extract `["T"]` from receiver args for the extension block

```scala
// BEFORE (line 155):
receiverType = KotlinType(className),

// AFTER:
receiverType = KotlinType(
  className,
  arguments = tpNames.map(name => KotlinTypeArg(Some(KotlinType("__TP__" + name)))),
),
```

This fix is the key enabler for RES-03. With this change:
- `receiverType.arguments` = `[KotlinTypeArg(Some(KotlinType("__TP__T")))]`
- `CodeGenerator.receiverTpNames` extraction finds `["T"]`
- `buildExtensionGroupSyntax(["T"], "kotlin.Result[T]", defs)` generates correct extension blocks
- `hasUnboundTypeParams` correctly finds `T` in `boundNames` (receiver args), passes filter

**3. `WrapperGenerator.scala`** — Four changes for generic type support

*3a. `hasConflictingKotlinClassfile`* — Add bypass for `kotlin/Result`

The current logic flags any `kotlin/*` class with `-impl` methods as conflicting. `kotlin.Result` has `-impl` methods but per CONTEXT.md decision should use opaque type + companion.

```scala
// In hasConflictingKotlinClassfile, after the isKotlinStdlib check:
// Add to the NOT-conflicting exceptions:
val nonConflictingKotlinClasses = Set("kotlin/Result")  // Result doesn't trigger scan issue
if nonConflictingKotlinClasses.contains(className) then return false
```

*3b. `renderWrapper`* — Add type parameter support

```scala
private def renderWrapper(ic: InlineClassInfo, implFns: List[KotlinExtensionFunction]): String =
  val (scalaPackage, simpleName) = packageAndName(ic)
  val underlyingScala = TypeMapper.toScala(ic.underlyingType.copy(isNullable = false))
  val propName = ic.underlyingPropertyName
  val tpDecl = if ic.typeParams.nonEmpty then ic.typeParams.mkString("[", ", ", "]") else ""
  // opaque type declaration:
  //   opaque type Result[T] = T | Null
  // factory apply:
  //   inline def apply[T](value: T | Null): Result[T] = value
  // extension block:
  //   extension [T](self: Result[T])
  //     inline def value: T | Null = self
  //     def toString: String = self.toString
  // ... and proxy methods each need [T] type param
```

*3c. `inlineClassPropNames` registry* — Fix hardcoded `rawValue` in CodeGenerator

```scala
// In WrapperGenerator — add alongside classesWithOpaqueWrapper:
@volatile var inlineClassPropNames: Map[String, String] = Map.empty
// Populated in generate():
inlineClassPropNames = inlineClasses.map(ic => ic.className -> ic.underlyingPropertyName).toMap
```

**4. `CodeGenerator.scala` (lines 406, 408)** — Use registry instead of hardcoded `rawValue`

```scala
// BEFORE line 406:
argParts += "self.rawValue"
// AFTER:
val propName = WrapperGenerator.inlineClassPropNames.getOrElse(fn.containingClass, "rawValue")
argParts += s"self.$propName"

// BEFORE line 408:
argParts += s"${p.name}.rawValue"
// AFTER: (same propName lookup for param's class)
val pPropName = WrapperGenerator.inlineClassPropNames.getOrElse(p.paramType.className, "rawValue")
argParts += s"${p.name}.$pPropName"
```

**5. `WrapperGenerator.renderWrapper` proxy block** — Add `setAccessible(true)` for private methods

The current proxy code calls `getDeclaredMethods.find(...).get.invoke(null, ...)` without `setAccessible`. This fails for `getOrNull-impl` which is private.

```scala
// Pattern for each proxy method — add setAccessible:
val invokeCall =
  s"""{ val _m = _implClass.getDeclaredMethods.find(m => m.getName == "$jvmName" && m.getParameterCount == $totalJvmParams).get; _m.setAccessible(true); _m.invoke(null, $argsInvoke) }"""
```

**6. `BytecodeVerifier.scala` (registerInlineClasses)** — Clean up type param JVM mapping

```scala
// In registerInlineClasses, before `case other => other`:
case other if other.startsWith("__TP__") => "java/lang/Object"  // type params erase to Object
```

Note: This is a correctness fix, not strictly required (the cascaded lookup accidentally works). Add for clarity.

**7. `example/src/test/scala/KotlinResultTest.scala`** — New test file (RES-04)

```scala
// RES-04: Runtime test for kotlin.Result<T> dispatch
// Pattern: same structure as KotlinDurationTest
import kotlin.interop.all.*

class KotlinResultTest extends munit.FunSuite:

  // Note: kotlin.Result companion's success/failure are private.
  // Create via constructor-impl reflection or via the opaque type apply factory.
  private def mkSuccess[T](value: T): kotlin.Result[T] =
    // kotlin.Result.constructor-impl(value) via the opaque apply
    kotlin.Result.apply(value.asInstanceOf[T | Null])

  private def mkFailure[T](ex: Throwable): kotlin.Result[T] =
    val failureCls = Class.forName("kotlin.Result$Failure")
    val failure = failureCls.getDeclaredConstructor(classOf[Throwable]).newInstance(ex)
    kotlin.Result.apply(failure.asInstanceOf[T | Null])

  test("Result.isSuccess returns true for success value") {
    val r = mkSuccess("hello")
    assert(r.isSuccess())
  }

  test("Result.isSuccess returns false for failure") {
    val r = mkFailure[String](new RuntimeException("err"))
    assert(!r.isSuccess())
  }

  test("Result.getOrNull returns value for success") {
    val r = mkSuccess("hello")
    assertEquals(r.getOrNull(), "hello")
  }

  test("Result.getOrNull returns null for failure") {
    val r = mkFailure[String](new RuntimeException("err"))
    assertEquals(r.getOrNull(), null)
  }
```

Note: The exact import path depends on whether Result uses opaque type in `package kotlin` or type alias. If opaque type is confirmed safe, the above works. If relay is needed, test pattern matches `KotlinDurationTest` (Long-based relay).

### Recommended Project Structure (unchanged)

The existing two-pass compile pipeline remains:
```
Plugin pipeline:
  MetadataReader → BytecodeVerifier → WrapperGenerator (Wave 1) → 
  CodeGenerator → CompileTestHarness (Wave 2)
```

Wave 0: Spike test + Scala version bump (can run independently)
Wave 1: MetadataReader + WrapperGenerator + TypeMapper + BytecodeVerifier changes
Wave 2: CodeGenerator changes + CompileTestHarness validation
Wave 3: Test file + integration verification

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Kotlin type reading | Custom annotation parser | `kotlin-metadata-jvm` `KotlinClassMetadata.readLenient` | Handles all Kotlin metadata edge cases |
| Scala 3 code generation | String concatenation | Existing string interpolation pattern in `renderWrapper` | Consistent with Phase 5 decision; scalameta for extensions |
| Compile validation | Custom compile check | Existing `CompileTestHarness` | Already handles two-pass, error extraction, classpath |
| Type param name lookup | Custom metadata walking | `KmClass.getTypeParameters()` already called in MetadataReader | `tpNames` is already populated in `InlineClassInfo.typeParams` |
| Result creation in tests | Calling private `kotlin.Result.success()` | Reflect `constructor-impl` or use the opaque `apply` factory | `success()` and `failure()` are private in the Companion |

**Key insight:** The entire inline class detection, type parameter extraction, and filtering infrastructure is already in place from Phase 4. This phase wires up the existing machinery for a generic class — it is mostly a matter of threading type parameters through the code generation, not building new systems.

## Common Pitfalls

### Pitfall 1: Hardcoded `rawValue` in CodeGenerator
**What goes wrong:** `CodeGenerator.buildMethodDef` line 406 uses `self.rawValue` for all opaque inline class receiver unwrapping. For `kotlin.Result`, the underlying property is `"value"`, not `"rawValue"`. The generated extension body `_root_.kotlin.Result.\`isSuccess-impl\`(self.rawValue)` will not compile because the opaque wrapper exposes `self.value`, not `self.rawValue`.
**Why it happens:** `rawValue` was the first (and until now, only) inline class added, so no generalization was needed.
**How to avoid:** Add `WrapperGenerator.inlineClassPropNames: Map[String, String]` registry; look up per-class in CodeGenerator.
**Warning signs:** `CompileTestHarness` reports `value rawValue is not a member of kotlin.Result[T]`.

### Pitfall 2: `getOrNull-impl` is private — reflection fails without `setAccessible`
**What goes wrong:** The generated proxy for `getOrNull-impl` calls `getDeclaredMethods.find(...).get.invoke(null, ...)` without `setAccessible(true)`. At runtime this throws `IllegalAccessException: class X cannot access a member of class kotlin.Result with modifiers "private static final"`.
**Why it happens:** All previous `-impl` methods on Duration and unsigned types are public. `getOrNull-impl` is annotated `@InlineOnly` which makes it private at the JVM level while remaining `PUBLIC` in Kotlin metadata.
**How to avoid:** Update proxy generation to call `m.setAccessible(true)` before `m.invoke()`. Verified safe on JDK 21.
**Warning signs:** Tests pass compilation but throw `IllegalAccessException` at runtime.

### Pitfall 3: Conflict detection incorrectly flags kotlin.Result
**What goes wrong:** `hasConflictingKotlinClassfile("kotlin/Result")` returns `true` (starts with `kotlin/`, has `-impl` methods), routing Result to the type-alias+relay path instead of opaque-type+companion.
**Why it happens:** The conflict detection was designed for kotlin.time.Duration and unsigned types; Result is also in the `kotlin.*` namespace.
**How to avoid:** Add `kotlin/Result` to a `nonConflictingKotlinClasses` set in `hasConflictingKotlinClassfile`. Confirm with Wave 0 spike that `object Result` in `package kotlin` does not trigger the Scala 3 classfile scan error.
**Warning signs:** `WrapperGeneratorTest` shows Result gets `type Result[T] = T | Null` (alias) not `opaque type Result[T] = T | Null`.

### Pitfall 4: MetadataReader creates receiver type without type arguments
**What goes wrong:** `KotlinExtensionFunction.receiverType = KotlinType("kotlin/Result")` has no type arguments. `CodeGenerator` cannot extract type parameter names from the receiver, so the extension block has no `[T]` type parameter. The method body references `T` (from return type `T | Null`) but `T` is unbound → compile error.
**Why it happens:** MetadataReader line 155 creates `KotlinType(className)` without the class's type parameters.
**How to avoid:** Fix line 155 to create `KotlinType(className, arguments = tpNames.map(n => KotlinTypeArg(Some(KotlinType("__TP__" + n)))))`.
**Warning signs:** `hasUnboundTypeParams` filter removes all Result member functions; or compile errors `Not found: type T`.

### Pitfall 5: Scala 3.8 `betterFors` changes for Map comprehensions
**What goes wrong:** If any code uses `for (k, v) <- someMap yield ...` with consecutive vals, behavior may change. (For Scala 3.8 default-on `betterFors`.)
**Why it happens:** Scala 3.8 changed for-comprehension desugaring.
**How to avoid:** The project has no yield-based map comprehensions — all `for` loops are imperative (`do`). Low risk. Verify by running full test suite after version bump.
**Warning signs:** Test failures involving Map.groupBy results where order-dependent comparisons fail.

### Pitfall 6: Opaque type companion triggers kotlin.Result classfile scan
**What goes wrong:** Defining `object Result` in `package kotlin` causes Scala 3 compiler to load `kotlin/Result.class`, which may produce a fatal "class file broken" error (same as Duration).
**Why it happens:** Scala 3 companion lookup reads the classfile to check for existing companions.
**How to avoid:** Run a spike compile test in Wave 0 using `CompileTestHarness.validate` with a minimal `package kotlin; opaque type Result[T] = T | Null; object Result { ... }` file. If it fails, fall back to type alias + relay.
**Warning signs:** CompileTestHarness reports `error: class file broken: kotlin/Result.class`.

### Pitfall 7: kotlin.Result.success/failure are private in Companion
**What goes wrong:** Test code calls `kotlin.Result.success(value)` directly, but the Companion's `success` and `failure` methods are `private`. Even via reflection from Scala, this fails unless `setAccessible(true)` is used.
**Why it happens:** These factory methods are `@PublishedApi` internal to Kotlin's inline expansion mechanism.
**How to avoid:** In test code, create Result values using:
1. The generated opaque `kotlin.Result.apply(value)` factory, which calls `constructor-impl` transparently
2. OR directly via `constructor-impl` reflection as shown in the Code Examples section.

## Code Examples

### Creating kotlin.Result values for testing
```scala
// Source: Live reflection test on JDK 21 (verified 2026-04-10)
// Method 1: Use generated opaque type apply factory (cleanest)
val successResult: kotlin.Result[String] = kotlin.Result.apply("hello")
val check: Boolean = successResult.isSuccess()  // true

// Method 2: Create failure via kotlin.Result$Failure reflection
val failureCls = Class.forName("kotlin.Result$Failure")
val exc = new RuntimeException("something went wrong")
val failure = failureCls.getDeclaredConstructor(classOf[Throwable]).newInstance(exc)
val failureResult: kotlin.Result[String] = kotlin.Result.apply(failure.asInstanceOf[String | Null])
val check2: Boolean = failureResult.isSuccess()  // false
```

### Opaque type wrapper pattern for generic inline class (string interpolation)
```scala
// WrapperGenerator.renderWrapper output for kotlin.Result
// Source: Derived from existing WrapperGenerator renderWrapper + type param extension

package kotlin

opaque type Result[T] = T | Null

object Result:
  inline def apply[T](value: T | Null): Result[T] = value
  private lazy val _implClass: java.lang.Class[?] = java.lang.Class.forName("kotlin.Result")

  def `isSuccess-impl`(value: T | Null): Boolean =
    val _m = _implClass.getDeclaredMethods.find(m => m.getName == "isSuccess-impl" && m.getParameterCount == 1).get
    _m.setAccessible(true)
    _m.invoke(null, value).asInstanceOf[java.lang.Boolean].booleanValue()

  // ... other public impl methods

  extension [T](self: Result[T])
    inline def value: T | Null = self
    def toString: String = self.toString
```

### MetadataReader fix for receiver type parameter threading
```scala
// Source: MetadataReader.scala extractAll → inline class member function creation
// Fix: include type parameter args in receiverType

val memberFns = kmClass.getFunctions.asScala.toList
  .filter(fn => Attributes.getVisibility(fn) == Visibility.PUBLIC)
  .flatMap { fn =>
    val jvmSig: Option[String] = ...
    jvmSig.filterNot(inlineClassProtocolMethods.contains).map { jvmName =>
      KotlinExtensionFunction(
        name = jvmName,
        // FIXED: include type args so CodeGenerator can extract [T]
        receiverType = KotlinType(
          className,
          arguments = tpNames.map(n => KotlinTypeArg(Some(KotlinType("__TP__" + n)))),
        ),
        returnType = toKotlinType(fn.getReturnType, tpMap),
        parameters = fn.getValueParameters.asScala.toList.map { vp =>
          KotlinParam(vp.getName, toKotlinType(vp.getType, tpMap), ...)
        },
        containingClass = className,
        facadeClass = None,
      )
    }
  }
```

### Proxy method with setAccessible (for private -impl methods)
```scala
// WrapperGenerator proxy method template — updated to handle private methods
// Source: Derived from WrapperGenerator.renderWrapper proxy block pattern
s"""  def `$jvmName`($paramsDecl): $returnScala = {
    val _m = _implClass.getDeclaredMethods.find(m => m.getName == \"$jvmName\" && m.getParameterCount == $totalJvmParams).get
    _m.setAccessible(true)
    $cast
  }"""
```

### CodeGenerator dispatch using propName registry
```scala
// Source: CodeGenerator.buildMethodDef isImplMethod branch
// BEFORE (line 406): argParts += "self.rawValue"
// AFTER:
val propName = WrapperGenerator.inlineClassPropNames.getOrElse(fn.containingClass, "rawValue")
argParts += s"self.$propName"

// BEFORE (line 408): argParts += s"${p.name}.rawValue"
// AFTER:
val pPropName = WrapperGenerator.inlineClassPropNames.getOrElse(p.paramType.className, "rawValue")
argParts += s"${p.name}.$pPropName"
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Type alias fallback for all `kotlin.*` classes | Opaque type + companion for non-scan-conflicting classes | Phase 5 | Duration/UInt still need relay; Result may not |
| `rawValue` assumed for all inline class props | Per-class prop name lookup | Phase 8 | Fixes latent bug for any inline class with non-`rawValue` underlying prop |
| No setAccessible in proxy | setAccessible(true) for private -impl methods | Phase 8 | Enables `getOrNull-impl` dispatch |
| Simple `KotlinType(className)` receiver | `KotlinType(className, args=tpNames)` receiver | Phase 8 | Enables type parameter threading through extension generation |
| Scala 3.6.4 | Scala 3.8.3 | Phase 8 | JDK 17+ required (JDK 21 already in use) |

**Deprecated/outdated in this phase:**
- Hardcoded `"rawValue"` string in `CodeGenerator.buildMethodDef` lines 406, 408

## Open Questions

1. **Does `object Result` in `package kotlin` trigger Scala 3 classfile scan failure?**
   - What we know: `hasConflictingKotlinClassfile` would return `true` for `kotlin/Result`. CONTEXT.md says relay pattern "probably not needed."
   - What's unclear: Whether `kotlin/Result.class` (class file version 52, with `-impl` mangled names) actually causes a fatal scan error when Scala 3 compiles a file with `package kotlin; object Result`.
   - Recommendation: Wave 0 spike — use `CompileTestHarness.validate` with minimal `package kotlin; opaque type Result[T] = T | Null; object Result { inline def apply[T](v: T | Null): Result[T] = v }`. If it fails, use type alias + relay (same as Duration pattern). The code path for type alias already handles `typeParams` in `renderTypeAliasFallback`.

2. **Do proxy methods for generic inline classes need `[T]` type parameter?**
   - What we know: The proxy method signature would be `def \`isSuccess-impl\`(value: T | Null): Boolean`. With explicit nulls, `T | Null` is a union type; `T` must be bound somewhere.
   - What's unclear: Whether the proxy lives inside `object Result` (where `Result[T]` is transparent and T is meaningful) or needs its own type parameter.
   - Recommendation: Make each proxy method individually polymorphic: `def \`isSuccess-impl\`[T](value: T | Null): Boolean = ...`. Alternatively, erase to `AnyRef | Null`. Test via CompileTestHarness.

3. **Is `T | Null` correct with `-Yexplicit-nulls` in this project?**
   - What we know: The project compiles with `-Yexplicit-nulls` (in `scalacOptions += "-Yexplicit-nulls"` for the plugin module). `T | Null` is a union type valid in Scala 3.
   - What's unclear: Whether the generated Scala files (emitted to the example/runtime modules) also need explicit-nulls or use regular nullable semantics.
   - Recommendation: Check if example/runtime modules also use `-Yexplicit-nulls`. If not, `T | Null` in generated code may cause warnings but should compile.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | munit 1.0.3 |
| Config file | `testFrameworks += new TestFramework("munit.Framework")` in build.sbt |
| Quick run command | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` |
| Full suite command | `sbt test` (all modules) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| RES-01 | MetadataReader detects kotlin.Result with typeParam="T" | unit | `sbt "plugin/testOnly kotlininterop.MetadataReaderTest"` | ✅ (extend existing) |
| RES-01 | InlineClassInfo.typeParams = List("T") for Result | unit | `sbt "plugin/testOnly kotlininterop.InlineClassModelTest"` | ✅ (extend existing) |
| RES-02 | WrapperGenerator produces `opaque type Result[T] = T | Null` | unit | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` | ✅ (extend existing) |
| RES-02 | Generated wrapper compiles via CompileTestHarness | integration | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` | ✅ (extend existing) |
| RES-03 | Extension methods have `[T]` type param in generated code | unit | `sbt "plugin/testOnly kotlininterop.CodeGeneratorTest"` | ✅ (extend existing) |
| RES-04 | Runtime isSuccess/getOrNull dispatch on actual JVM | integration | `sbt "example/test"` | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** `sbt "plugin/test"` (95 plugin tests)
- **Per wave merge:** `sbt test` (full suite: 95 plugin + 538+ example)
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `example/src/test/scala/KotlinResultTest.scala` — covers RES-04
- [ ] Spike file: `package kotlin; opaque type Result[T] = T | Null; object Result {...}` — validates conflict detection bypass (temporary, discardable after spike)

## Sources

### Primary (HIGH confidence)
- `javap` output for `kotlin.Result` (class from kotlin-stdlib-2.1.0.jar) — underlying type, property name, method access modifiers
- Live JDK 21 reflection tests (`CheckResult.java`, `CheckResultFailure.java`, `CheckGetOrNull.java`, `CheckSetAccessible.java`) — confirmed runtime behavior
- `WrapperGenerator.scala`, `MetadataReader.scala`, `CodeGenerator.scala`, `TypeMapper.scala`, `BytecodeVerifier.scala` — current codebase read 2026-04-10
- `build.sbt` — confirmed current versions and module structure
- Maven Central `maven-metadata.xml` for `scala3-compiler_3` — confirmed 3.8.3 is latest stable
- `https://www.scala-lang.org/news/3.8.3/` — Scala 3.8.3 release notes (2026-03-31)

### Secondary (MEDIUM confidence)
- Scala 3.8 breaking changes (WebSearch + official release page) — betterFors, ClassTag, JDK 17 requirement
- `.scalafmt.conf` — `runner.dialect = scala3` confirmed compatible with 3.8.x

### Tertiary (LOW confidence)
- STATE.md hypothesis: "relay pattern likely NOT needed for Result" — unverified by live compile test, needs Wave 0 spike

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — all versions verified on Maven Central, existing project versions confirmed
- Architecture: HIGH — all findings from live javap + reflection tests + codebase reading
- Pitfalls: HIGH for items 1-4 (directly observed in code); MEDIUM for items 5-7 (reasoned from evidence)
- Scala 3.8.3 impact: MEDIUM — no breaking changes found relevant to this project, but full test run needed

**Research date:** 2026-04-10
**Valid until:** 2026-06-01 (stable APIs; kotlin-metadata-jvm and Scala 3 are stable)
