# Feature Research

**Domain:** Kotlin inline/value class support in Scala extension generator
**Researched:** 2026-04-10
**Confidence:** HIGH (verified against live JVM bytecode and kotlin-metadata-jvm API)

---

## Technical Ground Truth

Before features, the JVM facts that constrain every design choice.

### How Kotlin Inline Classes Work at the JVM Level

An `@JvmInline value class` has a **dual representation**:

- **Unboxed** (preferred): The underlying type is used directly everywhere the compiler can prove the static type.
- **Boxed**: A wrapper class exists when the inline class must be used as another type (nullable, generic position, interface bound).

`kotlin.time.Duration` wraps `Long`. `kotlin.Result<T>` wraps `Any?` (Object). These are confirmed by decompiling the actual classes from `kotlin-stdlib-2.0.0.jar`.

### JVM Name Mangling Patterns (HIGH confidence — from javap on stdlib)

Three distinct patterns appear in bytecode:

| Pattern | Example | Trigger |
|---------|---------|---------|
| `-impl` suffix | `isNegative-impl(J)Z` | Instance methods of the inline class itself (member functions, properties) |
| Hash suffix | `plus-LRDsOJo(J,J)J` | Operators and functions where the inline class is a **parameter type** (prevents JVM overload clash) |
| Hash + `-impl` | `truncateTo-UwyO8pc$kotlin_stdlib(J, DurationUnit)J` | Internal/restricted visibility members |

The `-impl` methods take the **underlying primitive type** as first argument instead of the inline class reference. For `Duration`, all `-impl` methods take `long` (JVM `J`). For `Result<T>`, they take `Object`.

### What the Current MetadataReader Misses

`MetadataReader.extractAll()` only handles:
- `KotlinClassMetadata.FileFacade` (k=2) — top-level functions in Kt files
- `KotlinClassMetadata.MultiFileClassPart` (k=3) — multi-file facades

It explicitly returns `ScanResult(Nil, Nil)` for all other metadata kinds. `Duration.class` has `k=1` (`KotlinClassMetadata.Class`). Its ~40 member functions (properties like `inDays`, `inHours`; methods like `toComponents`, `toDouble`, `toInt`, `toIsoString`) are **invisible** to the current generator.

### Kotlin Metadata API: Inline Class Detection

`Attributes.isValue(kmClass)` returns `Boolean` — confirmed available in the project's `kotlin-metadata-jvm` classpath. `KmClass.getInlineClassUnderlyingType()` returns the `KmType` of the underlying property. These are the correct API entry points.

The metadata `d2` array for `Duration` confirms all function names including their `-impl` JVM names are stored in Kotlin metadata — the generator can read function names directly from metadata, then look up the `-impl`-suffixed static method in bytecode.

---

## Feature Landscape

### Table Stakes (Users Expect These)

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Detect inline/value classes via `Attributes.isValue` | Without detection, the generator skips entire classes silently — users would never get Duration extensions | LOW | `Attributes.isValue(kmClass)` is already on the classpath. Need a new scan path in `MetadataReader` for `KotlinClassMetadata.Class` kind |
| Read member functions from `KmClass` (not just `KmPackage`) | Duration's `toDouble`, `toInt`, `toIsoString`, `toComponents`, `inDays` etc. live in the class metadata, not in any file facade | MEDIUM | `MetadataReader.extractAll` needs a new case for `KotlinClassMetadata.Class`. Member functions have no `receiverType` in metadata; the receiver IS the inline class itself |
| Map inline class type in `TypeMapper` | Generated extensions need `def inDays(self: kotlin.time.Duration): Double` — the type `kotlin.time.Duration` must appear as a valid Scala type in extension position | LOW | Add `"kotlin/time/Duration"` and similar to `classNameMap`, or derive the FQN from the class name. The receiver type in Scala is the boxed wrapper class (not the underlying `Long`) |
| Resolve `-impl` static method in `BytecodeVerifier` | Each Duration member function `foo(self: Duration)` compiles to `Duration.foo-impl(long)` or `Duration.foo-HashSuffix(long)`. The verifier must match these | MEDIUM | `BytecodeVerifier.receiverTypeMatches` currently checks `kotlinTypeToJvm("kotlin/time/Duration")` → maps to `"kotlin/time/Duration"` which never matches JVM's `J` (long). Needs special handling for inline class receivers: check underlying type instead |
| Generate correct call body for `-impl` methods | Generated Scala code `Duration.foo-impl(self.unbox-impl())` — or equivalently, call the static method directly since Scala/JVM will accept the unboxed form | HIGH | The call target is `Duration.foo-impl(self)` where `self` is `kotlin.time.Duration` on the Scala side but `long` on the JVM. Scala's type system sees Duration; JVM invokes the static method with the unboxed long. This requires calling `self.unbox-impl()` or generating a cast/adapter. Name contains `-` which is not a valid Scala identifier — must use backtick quoting or reflective call |

### Differentiators (Competitive Advantage)

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| Generate `opaque type` or `AnyVal` Scala wrapper | Instead of exposing `kotlin.time.Duration` (a final Java class) as the receiver, generate a thin Scala `opaque type Duration = kotlin.time.Duration` or a companion object that gives Scala-idiomatic syntax | HIGH | Requires generating new Scala type declarations in addition to extensions. Likely out of scope for v1.1 — the compiler sees `kotlin.time.Duration` just fine as a receiver type. Pure extensions on the existing Kotlin class is sufficient and correct |
| Handle `Result<T>` inline class with generic underlying type | `Result<T>` wraps `Any?`. Its `-impl` methods take `Object`. This is the generic inline class case — different from `Duration`'s primitive case | HIGH | After Duration works, Result follows the same pattern but underlying type is `Object` not `long`. The receiver type resolution differs: `kotlinTypeToJvm("kotlin/Result")` → needs to produce `"java/lang/Object"` for the `-impl` receiver match |
| Property extensions on inline classes (e.g. `inDays`, `inHours`) | Duration has many computed properties accessed via `getInDays-impl(long)` etc. These should map to Scala extension `val`s | MEDIUM | `MetadataReader` already reads properties from `KmPackage`. Need parallel reading from `KmClass`. `BytecodeVerifier.verifyProperties` needs the same inline receiver fix |
| Inline decompiler support for `-impl` bodies | Some Duration methods may be `isInline` and have bytecode bodies that could be decompiled directly | MEDIUM | Lower priority — call-through to `-impl` works correctly without decompilation. Decompilation would be a further optimization |

### Anti-Features (Commonly Requested, Often Problematic)

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|-----------------|-------------|
| Generate Scala `AnyVal` wrappers for every inline class | Seems like the "right" Scala equivalent | Scala `AnyVal` has restrictions (no nested classes, no type params in some contexts). Kotlin inline classes have none of these restrictions. Generating AnyVal wrappers would require generating a parallel type hierarchy that mirrors the Kotlin one — massive scope, fragile | Generate extensions directly on `kotlin.time.Duration` as the receiver. Users call `myDuration.inDays` — this is idiomatic Scala and requires zero extra types |
| Operator extension generation for hash-mangled methods | `plus-LRDsOJo` could map to `+`. Users would love `d1 + d2` | Mangled method names containing `-` cannot be called from Scala directly. Generating `def +(other: Duration): Duration = Duration.`plus-LRDsOJo`(self, other)` requires backtick-quoted method invocation in generated code, which is an edge case in scalameta. The operators ARE present in `Duration.class` as static methods. | Add as a follow-on feature once the core `-impl` path works. Operator support on inline classes is a separate sub-problem |
| Support `suspend` members of inline classes | Some Kotlin classes combine inline + coroutines | Suspend functions require `Continuation` bridge — already out of scope for the entire project. This applies to inline classes too | Skip any member function where `Attributes.isSuspend(fn)` is true, same as for regular extension functions |
| Scan all `KotlinClassMetadata.Class` entries indiscriminately | Would catch inline classes automatically | Would also attempt to generate extensions for every Kotlin class — `String`, `List`, regular data classes. These have no `-impl` methods and would fail `BytecodeVerifier` in mass, producing noise | Gate the `Class` scan path on `Attributes.isValue(kmClass)`. Only process inline/value classes |

---

## Feature Dependencies

```
[MetadataReader: scan KotlinClassMetadata.Class with isValue check]
    └──produces──> [KotlinExtensionFunction list with inline class receivers]
                       └──requires──> [TypeMapper: inline class → Scala type mapping]
                       └──requires──> [BytecodeVerifier: inline receiver → underlying type match]
                                          └──produces──> [verified function list]
                                                             └──requires──> [CodeGenerator: -impl call body]
                                                                                └──requires──> [SkipReason: new InlineClassMethod category]

[TypeMapper: inline class mapping] ──used by──> [CodeGenerator receiver type]
[BytecodeVerifier: underlying type match] ──blocks──> [CodeGenerator: without this, all inline class methods fail verification and get dropped]
```

### Dependency Notes

- **MetadataReader must come first:** All downstream components (TypeMapper, BytecodeVerifier, CodeGenerator) work on the already-extracted `KotlinExtensionFunction` list. Until MetadataReader emits inline class member functions, nothing else can work.

- **BytecodeVerifier is the hardest blocker:** `receiverTypeMatches("kotlin/time/Duration", "J")` currently returns false. The verifier needs to know that `kotlin/time/Duration` has underlying type `J` (long) so it can accept the `-impl` method signature. This requires passing inline class metadata into the verifier, or adding a pre-populated map of `inlineClassToUnderlyingJvm` built during the scan phase.

- **TypeMapper is low risk:** `kotlin/time/Duration` is already handled by the `classNameMap` fallback path (`name.replace('/', '.')` → `"kotlin.time.Duration"`). The Kotlin class exists on the JVM, so Scala can reference it by its Java name without a new mapping entry.

- **CodeGenerator call body is the subtle part:** The generated call `Duration.foo-impl(self)` — Scala sees `self: kotlin.time.Duration`, JVM needs `long`. This works **if and only if** Scala's bridge sees the static method accepts a `kotlin.time.Duration` — but the actual JVM method takes `long`. The call will fail at the JVM level. Must call `self.unbox-impl()` to get the `long` value, then pass it. Alternatively, the inline class boxing/unboxing is transparent when calling via the boxed API — need to test whether `Duration.foo-impl(self)` works or whether `Duration.foo-impl(self.unbox-impl())` is needed.

---

## MVP Definition

### Launch With (v1.1)

Minimum viable: Duration extensions work. Result can follow using the same pattern.

- [ ] **MetadataReader reads `KotlinClassMetadata.Class`** — add `case cls: KotlinClassMetadata.Class` to `extractAll`, gate on `Attributes.isValue(kmClass)`, extract member functions treating the class itself as the receiver type. **Depends on:** nothing (pure addition). **Risk:** low.

- [ ] **`inlineClassUnderlyingJvmType` map built during scan** — while reading Class metadata, record `className → underlying JVM descriptor` (e.g. `"kotlin/time/Duration"` → `"J"`). Pass to BytecodeVerifier. **Depends on:** MetadataReader change. **Risk:** low.

- [ ] **BytecodeVerifier: inline receiver matching** — in `receiverTypeMatches`, if the Kotlin receiver is in the `inlineClassUnderlyingJvmType` map, accept the JVM match against the underlying type (`"J"` for Duration). **Depends on:** inline type map. **Risk:** medium.

- [ ] **CodeGenerator: `-impl` call body** — for inline class receivers, the generated body calls `ClassName.methodName-impl(self.unbox-impl(), args...)` using backtick quoting for the hyphenated method name, or routes through the boxed form. The exact form must be validated by CompileTestHarness. **Depends on:** MetadataReader, TypeMapper, BytecodeVerifier. **Risk:** medium-high (method name contains `-`, backtick quoting in scalameta needs verification).

- [ ] **`SkipReason.InlineClassMangledMethod`** — add a skip reason for hash-mangled names (operators like `plus-LRDsOJo`). These contain `-` followed by a hash, and generating them requires a different strategy from `-impl`. Defer operators; skip cleanly with a reason. **Depends on:** nothing. **Risk:** low.

### Add After Validation (v1.x)

- [ ] **Operator extensions on inline classes** — once `-impl` path works, add support for hash-mangled operator methods. Requires detecting the mangling pattern and generating backtick-quoted delegations. Trigger: users request `+`, `-`, `*` on Duration.

- [ ] **`kotlin.Result<T>` support** — the generic inline class case. Same scan path, but underlying type is `Object`. The `receiverTypeMatches` extension for `Object` is simpler. Trigger: confirmed working with Duration.

- [ ] **Extension properties on inline classes** — `inDays`, `inHours` as `val`s. Requires `verifyProperties` to get the same inline-receiver fix as `verify`. Trigger: Duration method coverage complete.

### Future Consideration (v2+)

- [ ] **Scala `opaque type` generation for inline classes** — generate `opaque type Duration = kotlin.time.Duration` and a companion with constructors. Only valuable if users want pure Scala types without the kotlin dependency at use-sites. High complexity, low demand.

- [ ] **Inline decompiler for `-impl` bodies** — decompile bytecode of `-impl` static methods and inline the body directly. Saves a static dispatch. Low priority — the static call is already cheap.

---

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| MetadataReader: scan Class metadata for value classes | HIGH | LOW | P1 |
| Build `inlineClassUnderlyingJvmType` map | HIGH | LOW | P1 |
| BytecodeVerifier: inline receiver matching | HIGH | MEDIUM | P1 |
| CodeGenerator: `-impl` call body | HIGH | MEDIUM | P1 |
| SkipReason for hash-mangled operators | MEDIUM | LOW | P1 |
| TypeMapper entry for inline classes | LOW | LOW | P1 (already works via fallback) |
| Result<T> generic inline class support | MEDIUM | LOW | P2 |
| Extension properties on inline classes | MEDIUM | LOW | P2 |
| Operator extensions (hash-mangled) | MEDIUM | HIGH | P3 |
| Scala opaque type generation | LOW | HIGH | P3 |

**Priority key:**
- P1: Must have for v1.1 launch
- P2: Should have, add when core is validated
- P3: Nice to have, future milestone

---

## Key Technical Risks

### Risk 1: Calling `-impl` from Scala (HIGH risk, must validate early)

The generated call `kotlin.time.Duration.`foo-impl`(self)` may not compile because Scala sees `self: kotlin.time.Duration` but the JVM method signature is `(J)ReturnType`. Scala's type checker may reject the mismatch before JVM boxing/unboxing can apply.

**Mitigation:** Test with CompileTestHarness immediately. If `Duration.`isNegative-impl`(self)` fails, try `Duration.`isNegative-impl`(self.`unbox-impl`())`. The `unbox-impl()` method is public and returns `long`. The CompileTestHarness safety net will catch failures automatically.

**If both fail:** Fall back to reflection for inline class calls, or skip inline class methods entirely with `SkipReason.InlineClassMangledMethod`.

### Risk 2: scalameta backtick quoting of hyphenated names

Method names like `isNegative-impl` contain `-`. Scala source `Duration.`isNegative-impl`(...)` requires backtick quoting. `scalameta`'s `Term.Name("isNegative-impl")` may not render with backticks automatically.

**Mitigation:** Check how scalameta renders `Term.Name` with special chars. If it quotes automatically, no issue. If not, use string interpolation to construct the call expression and parse it: `s"kotlin.time.Duration.`isNegative-impl`($args)".parse[Term]`.

### Risk 3: MetadataReader confusing member functions with extension functions

When reading `KmClass` member functions, `fn.getReceiverParameterType` will be `null` (members don't have an explicit receiver in metadata — the class itself IS the receiver). The current code skips functions where `receiver == null`. The new path must explicitly set the receiver to `KotlinType(kmClass.getName)`.

**Mitigation:** The new Class scan path is separate from the existing Package scan path. No risk of confusing the two if implemented as a separate method.

---

## Subsystem Impact Map

| Subsystem | Change Required | Scope |
|-----------|----------------|-------|
| `MetadataReader` | Add `KotlinClassMetadata.Class` case in `extractAll`; add `inlineClassUnderlyingType` map building | MEDIUM — new code path, not modifying existing |
| `BytecodeVerifier` | `receiverTypeMatches` needs inline class underlying type lookup; `kotlinTypeToJvm` needs inline class entries | SMALL — add a lookup before the existing checks |
| `TypeMapper` | No change needed — existing fallback `name.replace('/', '.')` correctly produces `kotlin.time.Duration` | NONE |
| `CodeGenerator` | Call body construction for `-impl` methods; backtick quoting; `unbox-impl()` handling | MEDIUM — new branch in `buildMethodDef` |
| `SkipReason` | Add `InlineClassMangledMethod(methodName: String)` for hash-suffixed operator names | SMALL |
| `Model` | Possibly add `isInlineClassMember: Boolean` field to `KotlinExtensionFunction` to distinguish the new scan path | SMALL |
| `InlineDecompiler` | No change for v1.1 — `-impl` methods are not the private static bodies the decompiler looks for | NONE |
| `CompileTestHarness` | No change — already validates all generated code | NONE |

---

## Sources

- `kotlin-stdlib-2.0.0.jar` decompiled via `javap` — primary source for JVM representation facts
- [Kotlin Inline value classes documentation](https://kotlinlang.org/docs/inline-classes.html) — mangling scheme, boxed/unboxed rules
- `kotlin.metadata.Attributes` API via `cellar get --module plugin kotlin.metadata.Attributes` — confirmed `isValue` availability
- `kotlin.metadata.KmClass` API via `cellar get --module plugin kotlin.metadata.KmClass` — confirmed `getInlineClassUnderlyingType()` and `getInlineClassUnderlyingPropertyName()` availability
- [KmClass API reference](https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata/-km-class/) — `isValue`, `inlineClassUnderlyingType`, `inlineClassUnderlyingPropertyName`
- Existing codebase: `MetadataReader.scala`, `BytecodeVerifier.scala`, `TypeMapper.scala`, `CodeGenerator.scala`, `Model.scala`

---
*Feature research for: Kotlin inline class support (v1.1 milestone)*
*Researched: 2026-04-10*
