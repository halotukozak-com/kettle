# Stack Research

**Domain:** Kotlin inline class (value class) support in Scala code generator
**Researched:** 2026-04-10
**Confidence:** HIGH

## Recommended Stack

### Core Technologies

All required libraries are already on the classpath. No new dependencies are needed.

| Technology | Version | Purpose | Why Recommended |
|------------|---------|---------|-----------------|
| kotlin-metadata-jvm | 2.1.20 (existing) | Detect inline/value classes via `Attributes.isValue(kmClass)` and read underlying type via `KmClass.getInlineClassUnderlyingType()` | Already imported; these APIs are stable and specifically designed for this purpose |
| asm | 9.7.1 (existing) | Read bytecode to get actual JVM signatures of mangled methods; verify receiver type is the underlying type, not the boxed class | BytecodeVerifier already uses this; inline class extension functions expose their receiver as the underlying JVM primitive |
| scalameta | 4.15.2 (existing) | Generate `opaque type` alias + companion `object` with extension methods for each detected inline class | Already used for all code generation |
| scala3-compiler | 3.6.4 (existing) | CompileTestHarness validates all generated opaque type wrappers compile correctly | Safety net already in place |

### Supporting Libraries

No new libraries needed. The complete set of required API surface is already available:

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| kotlin-metadata-jvm | 2.1.20 | `KmClass.getInlineClassUnderlyingPropertyName()`, `getInlineClassUnderlyingType()`, `Attributes.isValue(kmClass)` | During inline class scanning phase — new `InlineClassScanner` component |
| asm | 9.7.1 | `JvmExtensionsKt.getSignature(fn).getName()` returns mangled JVM method name; BytecodeVerifier must match against the mangled name | Extending `BytecodeVerifier.receiverTypeMatches` to accept underlying type for inline class receivers |

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| cellar | JVM API lookup | Confirmed `Attributes.isValue`, `KmClass.getInlineClassUnderlyingType`, `JvmExtensionsKt.getSignature` all exist in the 2.1.20 jar on classpath |
| javap | Bytecode inspection | Used to verify Duration/Result mangling pattern (`unaryMinus-UwyO8pc`, `plus-LRDsOJo`) and that receiver type is `long` not `Duration` |

## Installation

No new dependencies. The existing `build.sbt` already declares everything needed:

```scala
// These already exist — do not add anything new
"org.jetbrains.kotlin" % "kotlin-metadata-jvm" % kotlinVersion,  // 2.1.20
"org.ow2.asm" % "asm" % "9.7.1",
"org.scalameta" %% "scalameta" % "4.15.2",
"org.scala-lang" %% "scala3-compiler" % scala3Version,           // 3.6.4
```

## Key API Surface (verified via Cellar + javap)

### Inline Class Detection

```scala
// Detect value/inline class — Attributes.isValue takes a KmClass
import kotlin.metadata.{Attributes, KmClass}
Attributes.isValue(kmClass)  // true for @JvmInline value class

// Get underlying type info
kmClass.getInlineClassUnderlyingPropertyName()  // e.g. "rawValue" for Duration
kmClass.getInlineClassUnderlyingType()           // KmType for the underlying type (e.g. Long)
```

### JVM Mangled Name Resolution

```scala
// Get the ACTUAL JVM method name (mangled) — not the Kotlin metadata name
import kotlin.metadata.jvm.JvmExtensionsKt
val sig = JvmExtensionsKt.getSignature(fn)   // JvmMethodSignature | null
// sig.getName() = "plus-LRDsOJo" (mangled), not "plus" (metadata name)
// sig.getDescriptor() = "(JJ)J" (underlying types, not inline class)
```

`JvmExtensionsKt` is already imported in `MetadataReader.scala`. The mangled name from `getSignature` is the key: BytecodeVerifier must look up static methods by the mangled name, not the Kotlin metadata name.

### JVM Receiver Type for Inline Class Extensions

`kotlin.time.Duration` is a `value class` wrapping `long`. Extension functions on `Duration` appear in bytecode as:

```java
// In DurationKt (the façade class for extension functions on Duration):
public static long plus-LRDsOJo(long $this$plus, long other) { ... }
```

The first parameter type is `long` (the underlying type), not `kotlin/time/Duration`. `BytecodeVerifier.receiverTypeMatches` must be extended to handle: when the Kotlin type is an inline class, accept its underlying JVM type as a match.

### Scala 3 Representation: Opaque Type, Not AnyVal

Generate an opaque type alias in Scala 3, not an `AnyVal` wrapper:

```scala
// Generate this for kotlin.time.Duration:
package kotlin.time
opaque type Duration = Long
object Duration:
  def fromRaw(raw: Long): Duration = raw
  extension (self: Duration)
    def +(other: Duration): Duration = Duration.plus-LRDsOJo(self, other)
```

**Why opaque type, not AnyVal:**
- `AnyVal` cannot wrap `Long` when the Kotlin inline class uses a JVM primitive — `AnyVal` wrapping a primitive causes boxing in generic positions, defeating the purpose
- `AnyVal` has 7 compiler restrictions that generated code frequently violates (no nested defs, no companion, must be top-level)
- Scala 3 opaque types erase completely at runtime (zero overhead), matching Kotlin's erasure semantics exactly
- Opaque type aliases are the Scala 3 intended replacement for `AnyVal` wrappers

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|-------------------------|
| Opaque type alias | `AnyVal` subclass | Never for code-generated wrappers — AnyVal has 7 restrictions, boxes unexpectedly in generic positions, and doesn't support class-based methods cleanly |
| Opaque type alias | Type alias (`type Duration = Long`) | Only if type safety is not needed; type alias provides no distinction between Duration and raw Long at compile time |
| `JvmExtensionsKt.getSignature` for mangled names | Reconstructing mangled name from hash | Never reconstruct — the hash algorithm is internal and changed in Kotlin 1.4.30; always read the actual signature from metadata |
| `Attributes.isValue(kmClass)` for detection | Checking `@JvmInline` annotation at bytecode level | `Attributes.isValue` is the authoritative API; annotation checking is fragile (annotation may not be visible, or class is pre-Kotlin-1.5 inline class) |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| `AnyVal` for generated wrappers | Cannot wrap `Long`/`Int` etc. without boxing in generic positions; has 7 restrictions limiting generated code; scala 3 deprecated in favor of opaque types | `opaque type T = UnderlyingType` |
| Reconstructing mangled suffix algorithmically | The hash algorithm changed in Kotlin 1.4.30 and is not public API | `JvmExtensionsKt.getSignature(fn).getName()` reads the actual mangled name from metadata |
| New dependency for mangling | kotlin-stdlib-jdk8 or kotlin-compiler expose mangling internals but add significant classpath weight | The mangled name is already stored in kotlin-metadata-jvm's `JvmMethodSignature` — no additional library needed |
| Scanning `KotlinClassMetadata.Class` in `MetadataReader` | MetadataReader currently only handles `FileFacade` and `MultiFileClassPart` — inline class definitions are `KotlinClassMetadata.Class` entries | A new `InlineClassScanner` component (parallel to `DataClassGenerator`) scans for `isValue` classes |

## Stack Patterns by Variant

**If the inline class wraps a JVM primitive (Long, Int, Double):**
- Generate `opaque type T = Long` (or `Int`, `Double`, etc.)
- The companion `extension` methods delegate to the mangled static methods directly
- No boxing occurs because the underlying type IS the Scala primitive

**If the inline class wraps a reference type (String, Object):**
- Generate `opaque type T = String` (or whatever reference type)
- Same pattern; `JvmExtensionsKt.getSignature` still gives the correct name
- No mangling suffix may be needed if no clash exists — check `getSignature` rather than assuming mangling

**If the inline class has type parameters (e.g., `kotlin.Result<T>`):**
- Generate `opaque type Result[T] = AnyRef` (Result wraps `Object` on JVM)
- Extension methods need `[T]` type parameter threaded through
- `KmClass.getInlineClassUnderlyingType()` gives `Object` for generic inline classes

## Version Compatibility

| Package | Compatible With | Notes |
|---------|-----------------|-------|
| kotlin-metadata-jvm 2.1.20 | asm 9.7.1 | No conflict; independent libraries |
| kotlin-metadata-jvm 2.1.20 | Kotlin 2.1.20 stdlib | Same release — value class APIs stable since Kotlin 1.5 |
| scalameta 4.15.2 | Scala 3.6.4 | No conflict; scalameta parses Scala 3 syntax |
| `Attributes.isValue` | kotlin-metadata-jvm ≥ 1.6 | API introduced when `value class` replaced `inline class` in Kotlin 1.5; safe to use with any recent version |

## Integration Points with Existing Pipeline

| Existing Component | Change Required | Detail |
|-------------------|-----------------|--------|
| `MetadataReader` | No change | Continues reading `FileFacade`/`MultiFileClassPart`; inline class definitions are in `Class` entries, handled by new scanner |
| `BytecodeVerifier.receiverTypeMatches` | Extend | When receiver `KotlinType` is a known inline class, also accept its underlying JVM type (e.g., `long` / `J`) as a match |
| `BytecodeVerifier.collectStaticMethods` | No change | Already collects all public static methods; mangled names like `plus-LRDsOJo` are already collected with their actual JVM name |
| `TypeMapper.classNameMap` | Extend | Add entries for known inline classes mapping to their Scala opaque type (e.g., `"kotlin/time/Duration" -> "kotlin.time.Duration"`) |
| `TypeMapper.kotlinTypeToJvm` | Extend | When a Kotlin type is an inline class, return its underlying JVM type descriptor (e.g., `"J"` for Duration wrapping `long`) |
| `CodeGenerator` | Extend | Add filter: skip extension functions whose receiver is a known inline class (until opaque type wrapper is generated and available) OR generate using the opaque type |
| `GeneratorMain` | Extend | Add Step between Step 1 and Step 2: scan for inline class definitions, build registry; use registry in BytecodeVerifier and TypeMapper |
| `SkipReason` | Extend | Add `InlineClassReceiver(className: String)` case for tracking skipped methods whose receiver is an unhandled inline class |
| `DataClassGenerator.verifyDataClasses` | Simplify | Currently filters `kotlin/time` and `kotlin/UInt` — once inline class registry exists, use registry instead of hardcoded package prefixes |

## Sources

- Cellar API inspection (`cellar get --module plugin kotlin.metadata.KmClass`) — `getInlineClassUnderlyingType`, `getInlineClassUnderlyingPropertyName`, `Attributes.isValue` confirmed present (HIGH confidence)
- `javap` on `kotlin-stdlib-2.1.20.jar` — confirmed Duration mangling pattern `plus-LRDsOJo`, receiver type is `long` not `Duration` (HIGH confidence)
- `javap` on `kotlin-metadata-jvm` jar — confirmed `JvmExtensionsKt.getSignature(KmFunction): JvmMethodSignature` returns the actual mangled name (HIGH confidence)
- [Kotlin inline classes docs](https://kotlinlang.org/docs/inline-classes.html) — mangling format `name-<hashcode>`, changed in 1.4.30 (MEDIUM confidence — official docs)
- [Name Mangling in Kotlin — ncorti.com](https://ncorti.com/blog/name-mangling-in-kotlin) — confirmed hyphen in actual bytecode (MEDIUM confidence — verified against javap output)
- [Scala AnyVal docs](https://docs.scala-lang.org/overviews/core/value-classes.html) — 7 restrictions, boxing in generic positions (HIGH confidence — official docs)
- [Scala 3 opaque types](https://docs.scala-lang.org/scala3/book/types-opaque-types.html) — zero runtime overhead, full erasure (HIGH confidence — official docs)

---
*Stack research for: Kotlin inline class support (v1.1 milestone)*
*Researched: 2026-04-10*
