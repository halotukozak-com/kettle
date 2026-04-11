# Kettle — Kotlin Extensions to Scala Extensions

## What This Is

A Scala 3 code generator that reads Kotlin jars and auto-generates idiomatic Scala extension methods for all Kotlin extension functions, including inline class receivers. Universal — any Kotlin jar in, correct Scala extensions out, zero manual configuration. Generates 1325+ methods across kotlin-stdlib, arrow-core, kotlinx-datetime, and kotlinx-io with zero compilation errors.

## Core Value

The generator NEVER produces code that doesn't compile. When given any Kotlin jar, it either generates a correct extension method or silently skips it — never a compilation error.

## Requirements

### Validated

- Generates extension methods from Kotlin @Metadata — v0 (existing)
- BytecodeVerifier validates JVM signatures match metadata — v0 (existing)
- InlineDecompiler handles 5 bytecode patterns — v0 (existing)
- TypeMapper maps Kotlin types to Scala types — v0 (existing)
- sbt plugin with publishLocal workflow — v0 (existing)
- Runtime, arrow, datetime companion modules — v0 (existing)
- Dynamic unbound type parameter detection (replaces manual genericTypes set) — v1.0
- Boxed type mapping for primitive array receivers and generic positions — v1.0
- JVM overload resolution for array static methods — v1.0
- Comparator param support (deprecated/new overloads) — v1.0
- Inline decompiler: skip broken patterns gracefully ($-named classes hardened) — v1.0
- Remove allowedReceivers whitelist — any receiver type accepted if safe — v1.0
- Post-generation compile-test validation (safety net via Scala 3 Driver API) — v1.0
- Skip report with categorized counts printed to stderr — v1.0
- problematicReceivers emptied — unsigned arrays validated safe by compile-test — v1.0
- Zero compilation errors across kotlin-stdlib, arrow-core, kotlinx-datetime, kotlinx-io — v1.0
- 1325 generated methods (up from 779 baseline, +70%) — v1.0
- takeIf/takeUnless generated via ConditionalSelf inline body pattern — v1.0
- Nested boxing detection (recursive hasJavaContainerPrimitiveBoxing) — v1.0
- 526 integration tests + 62 plugin tests passing — v1.0
- Inline class detection via Attributes.isValue on k=1 Class entries — v1.1
- Opaque type wrappers with inline factory/unwrap (Duration, UInt, ULong, UByte, UShort) — v1.1
- Two-pass CompileTestHarness (wrappers before extensions) — v1.1
- Extension methods on inline class receivers with `-impl` static dispatch — v1.1
- Hash-mangled operator methods categorized as InlineClassMangledMethod — v1.1
- Relay pattern for conflicting stdlib classes (Duration, unsigned types) — v1.1
- Runtime Duration.toIsoString dispatch validated end-to-end — v1.1
- Zero compilation errors maintained across all 4 jars after inline class changes — v1.1
- Code quality: scalafmt, explicit nulls, optional braces, Arrow fold, dynamic FunctionN, MissingFacadeMethod SkipReason — v1.1

### Active

- [ ] `kotlin.Result<T>` generic inline class support — wraps `Any?`, needs type parameter threading
- [ ] Inline decompiler chained call support — +400 methods currently skipped
- [ ] Inline decompiler comparison conditional support — +150 methods currently skipped

### Out of Scope

- `kotlin.Result<T>` support — MOVED TO ACTIVE for v2.0
- Suspend function support — requires Continuation bridge, major architecture
- kotlinx-coroutines Flow interop — depends on suspend functions
- kotlinx-serialization — requires Kotlin compiler plugin
- Maven Central publishing — separate milestone
- Inline decompiler chained call support (+400 methods) — v2 candidate
- Inline decompiler comparison conditional support (+150 methods) — v2 candidate
- Skip reason empty (all methods generated, none skipped) — v3 candidate
- TASTy generation instead of Scala source code — v3 candidate

## Context

**Current state (post v1.1):** 12,000+ LOC Scala. Generator pipeline: MetadataReader → BytecodeVerifier → InlineDecompiler → WrapperGenerator → CodeGenerator (scalameta) → CompileTestHarness (two-pass). Full inline class support: detection, opaque type wrappers, `-impl` dispatch, relay pattern. 95 plugin tests + 538 example integration tests passing. Zero compilation errors across 4 jars.

## Constraints

- **Scala 3 compiler**: Some generated patterns cause compiler ICE (internal crash) — compile-test catches these
- **Scala 3 classfile encoding**: kotlin.time.Duration.class triggers fatal compiler error when scanned — relay pattern required
- **JVM type erasure**: Generics always boxed on JVM, Scala primitives unboxed
- **Kotlin metadata**: Extension functions on inline classes have mangled names; member functions have `-impl` suffix
- **Kotlin FunctionN**: Incompatible with Scala lambdas via reflection — limits relay toComponents testing
- **sbt plugin**: Generator runs as forked JVM process, compile-test needs same classpath setup

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Heuristics + compile-test | Heuristics alone can't catch all edge cases; compile-test is the safety net | ✓ Good — v1.0 |
| Skip instead of error | Zero compilation errors is the invariant; better to skip a method than break the build | ✓ Good — v1.0 |
| No allowedReceivers whitelist | Manual lists don't scale; every new jar needs manual updates | ✓ Good — v1.0 |
| problematicReceivers emptied | Unsigned arrays validated safe via compile-test; kotlin/Array removed in Phase 1 | ✓ Good — v1.0 |
| Dynamic detection replaces static lists | genericTypes and isLikelyGenericClass replaced by hasUnboundTypeParams | ✓ Good — v1.0 |
| SkipReason categorized tracking | Every skip has an enum reason for reporting | ✓ Good — v1.0 |
| ASM for deprecated detection | JvmExtensionsKt.getAnnotations not supported for KmFunction | ✓ Good — v1.0 |
| ConditionalSelf body pattern | takeIf/takeUnless inline body decompiled instead of calling private static | ✓ Good — v1.0 |
| Parallel registries (not unified) | BytecodeVerifier and TypeMapper each own their inline class maps; avoids coupling risk | ✓ Good — v1.1 |
| Opaque types, not AnyVal | Kotlin inline classes map to Scala 3 opaque types; AnyVal causes JVM class identity conflicts | ✓ Good — v1.1 |
| Two-pass compile-test | Wrapper files compiled first, output on classpath for extension files | ✓ Good — v1.1 |
| Type alias fallback | If opaque type wrapper fails to compile, substitute `type X = Underlying` | ✓ Good — v1.1 |
| _root_ prefix for -impl dispatch | Bypasses Scala opaque type companion to reach Java static methods | ✓ Good — v1.1 |
| Relay pattern for conflicting classes | kotlin.time.Duration.class encoding breaks Scala 3 compiler; relay via kotlin.interop avoids scan | ✓ Good — v1.1 |
| Explicit nulls enabled | `-Yexplicit-nulls` compiler flag catches null safety issues at compile time | ✓ Good — v1.1 |

## Current Milestone: v2.0 Extended Coverage

**Goal:** Generate 550+ additional methods by supporting kotlin.Result<T> generic inline class, chained call decompilation, and comparison conditional decompilation.

**Target features:**
- `kotlin.Result<T>` generic inline class with type parameter threading
- Inline decompiler: chained call patterns (method1().method2().method3()) — +400 methods
- Inline decompiler: comparison conditional patterns (if x > y then ... else ...) — +150 methods

## Completed Milestones

- **v1.0 Universal Generator** — 3 phases, 6 plans (shipped 2026-04-10)
- **v1.1 Inline Classes** — 5 phases, 14 plans (shipped 2026-04-11)

---
*Last updated: 2026-04-11 after v2.0 milestone start*
