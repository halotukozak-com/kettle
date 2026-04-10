# Pitfalls Research

**Domain:** Kotlin inline/value class support in Scala code generator (kettle v1.1)
**Researched:** 2026-04-10
**Confidence:** HIGH (bytecode behavior), HIGH (Scala AnyVal/opaque tradeoffs), MEDIUM (metadata API edge cases)

---

## Critical Pitfalls

### Pitfall 1: BytecodeVerifier silently drops all inline class methods

**What goes wrong:**

`BytecodeVerifier.collectStaticMethods` uses ASM to collect `StaticMethod` records keyed by `(className, methodName)`. Name-mangled methods like `Duration.toIsoString-impl` or `toSeconds-hashXXX` are present in bytecode with their mangled names (containing `-`), but `MetadataReader` produces `KotlinExtensionFunction` records using the *unmangled* Kotlin name (`toIsoString`, `toSeconds`). The `BytecodeVerifier.verify` lookup finds zero matches — so every extension function whose receiver is an inline class is silently dropped before codegen begins. Zero methods are generated, zero errors are reported, and the skip report shows nothing because the filtering happens in the verification step, not in the `SkipReason` tracking step.

**Why it happens:**

The verification pipeline was built for normal (non-mangled) functions. The key `(ext.containingClass, ext.name)` in `BytecodeVerifier.verify` (line 38) will never match a JVM method stored under `methodName-HASHCODE` because the names differ. The system was explicitly designed to skip these: PROJECT.md marks inline classes as "Out of Scope" for v1.0 precisely because they could not be verified.

**How to avoid:**

Two complementary changes are required:

1. **MetadataReader side:** When reading a `KmFunction` whose receiver type is an inline class (detected via `KmClass.isValue` / `Attributes.isValue` on the receiver's class), store the *mangled* JVM name by resolving it from the `JvmMethodSignature` attached to the function via `JvmExtensionsKt.getSignature(fn)`. The JVM signature already contains the mangled name in the `name` field. Do not reconstruct the hash — read the actual JVM signature from metadata.

2. **BytecodeVerifier side:** No change needed if MetadataReader provides the mangled name, because `collectStaticMethods` already stores the full bytecode method name. Alternatively, teach `verify` to try both the plain name and the name from `JvmMethodSignature` when the receiver is an inline class.

**Warning signs:**

- Generator produces zero extensions for `kotlin.time` package when Duration methods should exist.
- Skip report shows `InternalOrUnsupported` or zero entries for a package that should have methods.
- `BytecodeVerifier.collectStaticMethods` returns methods containing `-` in their names for a class, but `verify` produces empty matches for those methods.

**Phase to address:** Phase 1 (detection infrastructure) — before any code generation is attempted.

---

### Pitfall 2: Treating inline class receiver as its underlying type in generated code

**What goes wrong:**

On the JVM, `kotlin.time.Duration`'s underlying type is `Long`. When the generator discovers a function `fun Duration.toIsoString(): String`, the JVM static method is `toIsoString-impl(long): String`. If the generator generates `extension (self: Long)` instead of `extension (self: DurationWrapper)`, the extension pollutes `Long` with Duration-specific methods and breaks type safety entirely. Callers would call `.toIsoString()` on any `Long` value, not just Durations.

**Why it happens:**

JVM type erasure makes `Duration` invisible. Without a Scala wrapper type that represents `Duration`, the generator has no Scala type to use as the extension receiver. If the wrapper-generation phase (AnyVal class or opaque type) is not completed before extension generation, the fallback is to use the erased underlying type — the wrong answer.

**How to avoid:**

Generate the Scala wrapper type *first*, in an earlier phase or earlier stage of the same generator run, before generating any extension methods that reference that type. The `GeneratorMain` pipeline already has a staging structure (Steps 1–8). Inline class wrappers must be written as a distinct step that runs before `CodeGenerator.generateFilesFull`. Extension methods referencing inline classes must import or reference the generated wrapper type by its Scala name, not the JVM underlying type.

**Warning signs:**

- Generated extension blocks use `Long`, `Int`, or `String` as receiver for a method that conceptually belongs to a named class.
- `TypeMapper.toScala` falls back to `Long` for `kotlin/time/Duration` because no mapping entry exists.
- Compile-test passes (the code compiles) but the generated API is semantically wrong.

**Phase to address:** Phase 1 (wrapper type generation) must complete before Phase 2 (extension generation).

---

### Pitfall 3: Name mangling hash is unstable across Kotlin compiler versions

**What goes wrong:**

The mangling hash format changed between Kotlin 1.4.0 and Kotlin 1.4.30. The flag `-Xuse-14-inline-classes-mangling-scheme` exists to restore the old scheme. If the generator hardcodes or reconstructs a hash rather than reading the `JvmMethodSignature` from metadata, the generated static call will use the wrong mangled name, producing a `NoSuchMethodError` at runtime. The hash is derived from the JVM parameter type descriptor string and is not publicly documented as stable.

**Why it happens:**

Developers often assume the hash is simple (e.g. a CRC32 of the type name), attempt to reconstruct it, and ship code that works for the current Kotlin version but breaks on upgrade.

**How to avoid:**

Never reconstruct the mangling hash. Always read the actual JVM method name from `JvmExtensionsKt.getSignature(fn).getName()` in kotlinx-metadata. This field contains the full mangled name as the compiler produced it. The `BytecodeVerifier` already stores the bytecode method name verbatim — the two must be correlated at the metadata read stage, not recomputed.

**Warning signs:**

- Hand-computed method name contains a `-` followed by a fixed hash that matches today but does not match after `kotlin-stdlib` version bump.
- Runtime `NoSuchMethodError` on the generated Scala extension calling a mangled static method.
- Integration tests pass at generation time (compile-test runs against the same Kotlin version) but fail in a project using a different Kotlin stdlib version.

**Phase to address:** Phase 1 (MetadataReader changes) — establish the invariant that JVM names come from JVM signatures, not from reconstruction.

---

### Pitfall 4: AnyVal wrapper inherits AnyVal boxing limitations, breaking generic use

**What goes wrong:**

If the Scala wrapper for `Duration` is `class Duration(val rawValue: Long) extends AnyVal`, then using `Duration` in a generic context — e.g., `List[Duration]`, `Option[Duration]`, or passing to a method `def foo[T](t: T)` — triggers boxing and allocates a heap object. More critically, for code that bridges to Kotlin (e.g. calling `kotlin.time.Duration` companion methods that return `Duration`), the Scala AnyVal class *is a different JVM class* from Kotlin's `Duration` wrapper class. Pattern matching on an AnyVal can fail at runtime if the JVM class identity is wrong.

Additionally: AnyVal classes in Scala have constraints — they cannot be nested inside another class at runtime without boxing, cannot be used in arrays without boxing, and cannot be extended by another class.

**Why it happens:**

AnyVal looks like the direct analog to Kotlin's `@JvmInline value class`. It is not. Kotlin's inline class on the JVM has *two* representations: the unboxed underlying type (a `Long`) used in most positions, and a synthetic boxed wrapper (`kotlin.time.Duration` as a heap object) used in generic positions. Scala's AnyVal has a similar structure, but the generated boxed type is a Scala-generated class, not Kotlin's boxed class. They are different JVM classes and cannot be exchanged at the JVM level.

**How to avoid:**

Use opaque type aliases instead of AnyVal classes. An opaque type `opaque type Duration = Long` in Scala 3 compiles to the underlying type at all call sites within the same compilation unit, avoids any boxing overhead, and does not create a new JVM class that could conflict with Kotlin's boxed wrapper. For cross-module use, the opaque type is still just `Long` at the JVM level — matching what Kotlin passes when the value is unboxed.

**Warning signs:**

- Generated AnyVal wrapper class name collides with the Kotlin boxed class name in the same JVM package.
- Passing a Scala `Duration` AnyVal to a Java/Kotlin method expecting `kotlin.time.Duration` fails to compile or throws `ClassCastException`.
- Pattern matching on Kotlin `Duration` values returned from Kotlin APIs fails because the Scala AnyVal's class is different from Kotlin's boxed Duration class.

**Phase to address:** Phase 1 (type design decision) — choose opaque types before implementing wrapper generation. This decision cannot be changed retroactively without breaking generated API.

---

### Pitfall 5: Opaque type defined at wrong scope — becomes transparent outside its module

**What goes wrong:**

Scala 3 opaque types only maintain their opacity *within the companion object or object scope where they are defined*. If `opaque type Duration = Long` is defined inside `object _ktInterop` in a generated file, callers *within the same file* can access the underlying `Long` value directly. This may be acceptable or intentional, but if the wrapper is defined across multiple generated files (e.g., the opaque type is in `kotlin_time_extensions.scala` but extension methods reference it from `kotlin_collections_extensions.scala`), the opacity boundary creates a problem: the cross-file reference is opaque and the extension methods cannot construct or deconstruct the value without a defined factory.

**Why it happens:**

The generator currently organizes output by package. Opaque type definitions and the extension methods that use them may end up in separate files. The factory method (`Duration.wrap(rawValue: Long): Duration`) and the unwrapping method must be in the same object scope as the `opaque type` declaration to have access to the underlying type.

**How to avoid:**

Define each inline class wrapper in a dedicated companion-like object that also provides `apply` (wrap) and `value`/`rawValue` (unwrap) methods. Extension methods in other files must use these factory methods, not raw casts. Alternatively, define all wrappers in a single generated `InlineClassWrappers.scala` file and scope all extension methods that use them within the same object where the opaque type is defined — matching the pattern the Scala compiler expects.

**Warning signs:**

- Compile error: `type Duration is not a member of package kotlin.time` when referencing from another generated file.
- Extension method body tries to pass a `Duration` opaque type directly to a JVM method expecting `Long` — this compiles within the defining scope but not outside it.
- Generated code compiles in isolation but fails when combined with other generated files.

**Phase to address:** Phase 1 (code structure design) — file layout and scope decisions must be made before any wrapper types are generated.

---

### Pitfall 6: Extension functions on inline class receivers generate duplicate Scala extensions conflicting with existing non-inline extensions

**What goes wrong:**

Kotlin extension functions can have *both* inline-class-receiver variants and non-inline-class-receiver variants. For example, there may be `fun Long.toDuration(...)` (non-inline receiver) and `fun Duration.inWholeSeconds(): Long` (inline class receiver). The generator currently groups extension methods by `receiverType.className`. After adding inline class support, the `kotlin/time/Duration` receiver (which maps to `Long` at JVM level) and any existing `kotlin/Long` receiver extensions may end up in the same Scala extension block, causing duplicate method names on `Long`.

Additionally, the existing `$-named class` filter (line 80 in CodeGenerator) and similar filters apply string checks to class names. Inline class companion classes are named `Duration.Companion` and inner static classes are named `Duration$Companion`, which contain `$`. The existing `ext.containingClass.contains("$")` filter will silently skip these, which is correct for companion method delegation but may accidentally skip legitimate extension functions stored in `Duration$-<hash>` synthetic classes.

**How to avoid:**

The receiver type mapping must explicitly distinguish inline class types from their underlying types. The `TypeMapper.classNameMap` must be extended with entries for all supported inline classes before extension generation. The extension block grouping by Scala receiver type (lines 174-177 in CodeGenerator) must use the *wrapper type name* (e.g., `Duration`) not `Long`. The `$`-filter must be updated to understand that `SomeInlineClass$-impl` static holder classes are valid call targets.

**Warning signs:**

- Two extension blocks for `Long` in the same package file — one from numeric extensions and one from inline class extensions.
- Scala compiler error: ambiguous implicit/extension for `Long.someMethod()`.
- Methods that should appear on `Duration` are instead generated on `Long`.

**Phase to address:** Phase 2 (extension generation for inline class receivers) — after wrapper types exist, extension grouping must use wrapper type names.

---

### Pitfall 7: Compile-test harness cannot catch wrong method dispatch for inline class wrappers

**What goes wrong:**

`CompileTestHarness` validates that generated Scala code compiles. For inline class extensions, the generated code may compile correctly but call the wrong JVM method at runtime. For example, `Duration.inWholeSeconds-impl(rawValue: Long)` and some other `Long`-parameter method may have identical signatures from Scala's perspective, but the generated call routes to the wrong one. The compile-test has no mechanism to detect this: it only checks that the code type-checks, not that the JVM method invocation targets the correct bytecode.

**Why it happens:**

The safety net (compile-test) was built for type-level correctness. Inline class method dispatch is a name-level problem: the mangled JVM name is invisible to the Scala compiler, which sees only the Scala signature. A call `DurationKt.inWholeSeconds-impl(self.rawValue)` vs `DurationKt.inWholeSeconds(self.rawValue)` — one exists in bytecode, one does not — both may type-check fine.

**How to avoid:**

Add an integration test in the `example` module that *actually calls* generated Duration extension methods at runtime. The existing integration test structure (e.g., `KotlinDateTimeConvertersTest.scala`) provides the pattern. A runtime call like `Duration.parse("PT1S").inWholeSeconds` will fail with `NoSuchMethodError` if the wrong name is generated, catching the dispatch error that compile-test cannot detect.

**Warning signs:**

- Compile-test passes, but new integration tests for `Duration` methods throw `NoSuchMethodError` at runtime.
- Generated static call uses the unmangled name (e.g., `DurationKt.inWholeSeconds(...)`) instead of the mangled one.
- No integration tests exist for the newly generated inline class extensions.

**Phase to address:** Each phase that generates inline class extensions must include at least one runtime integration test, not just a compile-test.

---

### Pitfall 8: `kotlin.Result` inline class has special compiler handling that differs from user-defined inline classes

**What goes wrong:**

`kotlin.Result` is an inline class over `Any?` that receives special treatment from the Kotlin compiler. Its constructors and methods are compiled differently: `Result.success(value)` and `Result.failure(exception)` are factory methods that do not follow the standard `constructor-impl` pattern of user-defined inline classes. Additionally, `Result` is a sealed class in the Kotlin type system but not in the JVM sense — its `isFailure`/`isSuccess` properties have bytecode representations that differ from a regular inline class property. Extension functions on `kotlin.Result` are name-mangled the same way, but the receiver type in the JVM descriptor is `Object` (not a primitive), which means the mangled name includes `Object` in the hash computation.

**Why it happens:**

Developers treat `kotlin.Result` as a prototype for "how inline classes work" and then find that their general approach breaks on this specific class. It is a special case in the compiler and must be handled separately.

**How to avoid:**

Test inline class support first on `kotlin.time.Duration` (whose underlying type is `Long` — a primitive). Only after `Duration` works reliably should `kotlin.Result` be attempted. If `kotlin.Result` support is not in scope for v1.1, add it explicitly to the "Out of Scope" list in PROJECT.md and add a `SkipReason` for result class receivers so the skip report categorizes them correctly.

**Warning signs:**

- `kotlin.Result`-receiver extensions are generated but produce `ClassCastException` at runtime.
- `BytecodeVerifier` lookup for `Result` methods finds no matching static methods despite them existing in the bytecode.
- `isValue` returns true for `Result` but the underlying type maps to `Any?` (Object), not a primitive, requiring different boxing logic.

**Phase to address:** Phase 1 — decide scope (Duration first, Result deferred). Phase 2 — if Result is in scope, add dedicated handling.

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| Use AnyVal instead of opaque type for wrapper | Familiar pattern from Scala 2, supports `extends` | Boxing in generic positions, JVM class identity clash with Kotlin's own boxed class | Never — the JVM class conflict is a hard blocker |
| Skip all inline class receivers (current behavior) | Zero risk, generator stays at 1325 methods | Duration extensions missing for all users | Acceptable as the v1.0 status quo, not acceptable once v1.1 is started |
| Reconstruct mangling hash from type descriptors | No need to extend MetadataReader | Breaks on Kotlin version upgrade | Never — always read from JvmMethodSignature |
| Define opaque type wrappers inline in the package object with extensions | Simpler file structure | Type is only opaque inside that object; external callers see `Long` | Only if extension methods are the only consumers, and callers never construct the value themselves |
| Hardcode Duration and Result as the only inline classes | Avoids generic detection logic | Every new inline class (UInt, ULong, etc.) requires manual addition | Acceptable for v1.1 MVP scope; must be made generic in v1.2 |

---

## Integration Gotchas

| Integration | Common Mistake | Correct Approach |
|-------------|----------------|------------------|
| `BytecodeVerifier` + mangled names | Lookup by unmangled metadata name, finds nothing | Read `JvmMethodSignature.name` from kotlinx-metadata; this is the mangled name the bytecode uses |
| `TypeMapper.classNameMap` + inline types | No entry for `kotlin/time/Duration`, falls back to raw JVM name `kotlin.time.Duration` | Add explicit entries that map to the Scala wrapper type name (e.g., `Duration`) |
| `DataClassGenerator.verifyDataClasses` | The current `!t.className.startsWith("kotlin/time")` workaround filters out all duration-typed constructor params | Once Duration has a proper Scala wrapper, remove the workaround and map Duration fields to the wrapper type |
| `CompileTestHarness` classpath | The generated wrapper types must be on the compile-test classpath for extension methods that reference them to compile | Ensure wrapper type files are included in the first compile-test pass; consider two-pass compilation (wrappers first, extensions second) |
| `InlineDecompiler` + inline class static methods | `constructor-impl` and `box-impl`/`unbox-impl` methods will be detected as patterns; they must not be decompiled into extension bodies | Filter out `constructor-impl`, `box-impl`, `unbox-impl`, and `equals-impl` method names from decompilation candidates |

---

## Performance Traps

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|----------------|
| Opaque type used as type argument | `List[Duration]` compiles but allocates boxing wrapper at runtime on some JVM paths | Document in wrapper that `List[Duration]` has overhead; this matches Kotlin behavior exactly | Depends on usage pattern; not a generator bug |
| Two-pass compilation in CompileTestHarness | Wrapper types compiled separately from extension methods means two full compiler invocations | Acceptable for v1.1 scale (few inline classes); cache intermediate results | Not a problem at current scale |

---

## "Looks Done But Isn't" Checklist

- [ ] **Inline class detection:** `isValue` check added to MetadataReader for receiver type classes — verify by checking that Duration-receiver functions appear in scan results
- [ ] **JVM name resolution:** `JvmExtensionsKt.getSignature(fn)` used to read mangled name — verify by asserting the stored name contains `-` for Duration methods
- [ ] **Wrapper type generation:** Opaque type alias (not AnyVal) generated for each detected inline class — verify by checking the generated file for `opaque type Duration = Long` pattern
- [ ] **TypeMapper updated:** `kotlin/time/Duration` → `Duration` entry added to `classNameMap` — verify that `TypeMapper.toScala(KotlinType("kotlin/time/Duration"))` returns `Duration`, not `kotlin.time.Duration`
- [ ] **Extension generation:** Extension block uses wrapper type as receiver, not underlying type — verify no `extension (self: Long)` blocks exist for Duration methods
- [ ] **Static call uses mangled name:** Generated body calls `DurationKt.methodName-HASH(self.rawValue)` — verify with a bytecode-level check or runtime integration test
- [ ] **DataClassGenerator workaround removed:** The `!t.className.startsWith("kotlin/time")` filter removed or updated to use the new wrapper type — verify that data classes with Duration fields generate correct extractors
- [ ] **`$-filter` does not swallow inline class holder classes:** The `containingClass.contains("$")` filter in CodeGenerator does not skip `Duration$-impl` holder classes — verify by checking skip report for unexpected InternalOrUnsupported entries
- [ ] **Runtime integration test exists:** At least one integration test in `example/` calls an actual Duration method end-to-end and asserts the result — compile-test alone is insufficient

---

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|---------------|----------------|
| Wrong wrapper type (AnyVal instead of opaque) | HIGH | Generated API change; remove AnyVal class, replace with opaque type, update all extension method bodies to use wrap/unwrap — requires regenerating all affected files |
| Hardcoded hash in generated static call | MEDIUM | Identify affected methods via `NoSuchMethodError` at runtime, re-read correct name from metadata, regenerate |
| Compile-test passes, runtime dispatch wrong | LOW (if caught early) | Add runtime integration test, identify wrong method name, fix MetadataReader to use JvmMethodSignature |
| Opaque type scope wrong (too narrow) | MEDIUM | Move opaque type definition to a shared object, add factory/unwrap methods, update all extension method files that reference it |
| InlineDecompiler picking up `constructor-impl` | LOW | Add method name filter in InlineDecompiler; `constructor-impl` produces a no-op body that compile-test catches |

---

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| BytecodeVerifier drops all inline class methods | Phase 1: MetadataReader reads JvmMethodSignature | Skip report shows zero `InternalOrUnsupported` for Duration class |
| Receiver generated as underlying type (Long) | Phase 1: TypeMapper updated with inline class entries | No `extension (self: Long)` block for Duration-specific methods |
| Mangling hash instability | Phase 1: MetadataReader uses JvmMethodSignature.name | Kotlin version bump test: regenerate and check method names unchanged |
| AnyVal boxing / JVM class conflict | Phase 1: Use opaque types from the start | No `extends AnyVal` in generated files; opaque type present |
| Opaque type scope too narrow | Phase 1: Wrapper file structure designed before writing | Wrapper types compile from a separate module without seeing implementation |
| Duplicate extensions on Long and Duration | Phase 2: Extension grouping uses wrapper type name | No ambiguous extension blocks; `Duration` and `Long` have separate blocks |
| Compile-test cannot catch wrong dispatch | Phase 2: Runtime integration test added alongside extensions | `KotlinDurationTest.scala` in example module asserts actual values |
| `kotlin.Result` special-case breakage | Phase 1: Scope decision — defer Result to v1.2 | SkipReason entry for Result receivers in skip report |

---

## Sources

- [Kotlin Inline Value Classes — official docs](https://kotlinlang.org/docs/inline-classes.html)
- [Name Mangling in Kotlin — Nicola Corti](https://ncorti.com/blog/name-mangling-in-kotlin)
- [KEEP inline classes proposal](https://github.com/Kotlin/KEEP/blob/master/proposals/inline-classes.md)
- [kotlinx-metadata isValue API](https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata/is-value.html)
- [Scala Value Classes and Universal Traits — official docs](https://docs.scala-lang.org/overviews/core/value-classes.html)
- [Scala 3 Opaque Types — official docs](https://docs.scala-lang.org/scala3/book/types-opaque-types.html)
- [SIP-35 Opaque types](https://docs.scala-lang.org/sips/opaque-types.html)
- kettle codebase: `BytecodeVerifier.scala`, `MetadataReader.scala`, `CodeGenerator.scala`, `DataClassGenerator.scala`, `TypeMapper.scala`

---
*Pitfalls research for: Kotlin inline class support in Scala code generator (kettle v1.1)*
*Researched: 2026-04-10*
