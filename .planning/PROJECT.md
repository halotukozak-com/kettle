# Kettle — Kotlin Extensions to Scala Extensions

## What This Is

A Scala 3 code generator that reads Kotlin jars and auto-generates idiomatic Scala extension methods for all Kotlin extension functions. Universal — any Kotlin jar in, correct Scala extensions out, zero manual configuration. Generates 1325 methods across kotlin-stdlib, arrow-core, kotlinx-datetime, and kotlinx-io with zero compilation errors.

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

### Active

- [ ] Inline class support (kotlin.time.Duration, kotlin.Result, etc.) — handle like Scala AnyVal

### Out of Scope

- Suspend function support — requires Continuation bridge, major architecture
- kotlinx-coroutines Flow interop — depends on suspend functions
- kotlinx-serialization — requires Kotlin compiler plugin
- Maven Central publishing — separate milestone
- Inline class support (kotlin.Result, kotlin.time.Duration) — JVM-erased, no public API
- Inline decompiler chained call support (+400 methods) — v2 candidate
- Inline decompiler comparison conditional support (+150 methods) — v2 candidate

## Context

**Current state (post Phase 6):** 12,000+ LOC Scala. Generator pipeline: MetadataReader → BytecodeVerifier → InlineDecompiler → WrapperGenerator → CodeGenerator (scalameta) → CompileTestHarness (two-pass). Full inline class extension generation: MetadataReader reads member functions with JVM names, CodeGenerator generates `-impl` dispatch bodies with `_root_` prefix and `rawValue` unwrapping, hash-mangled operators skipped cleanly. Relay pattern for conflicting stdlib classes. 93 plugin tests + runtime Duration tests passing.

The v1.0 milestone removed the `allowedReceivers` whitelist (~40 manual entries) and replaced it with dynamic heuristics + compile-test safety net. Phase 5.1 applied comprehensive code quality improvements (scalafmt, explicit nulls, Arrow fold, named constants, dynamic FunctionN).

Phase 6 complete — extension methods on inline class receivers generated with correct `-impl` static dispatch. Hash-mangled operators skipped. Runtime Duration.toIsoString test proves actual JVM dispatch.

## Constraints

- **Scala 3 compiler**: Some generated patterns cause compiler ICE (internal crash), not just errors — compile-test catches these
- **JVM type erasure**: Generics always boxed on JVM, Scala primitives unboxed
- **Kotlin metadata**: Extension functions on inline classes have mangled names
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
| Parallel registries (not unified) | BytecodeVerifier and TypeMapper each own their inline class maps; avoids coupling risk | ✓ Good — v1.1 P4 |
| Opaque types, not AnyVal | Kotlin inline classes map to Scala 3 opaque types; AnyVal causes JVM class identity conflicts | Decision — v1.1 P4 |
| Two-pass compile-test | Wrapper files compiled first, output on classpath for extension files | ✓ Good — v1.1 P5 |
| Type alias fallback | If opaque type wrapper fails to compile, substitute `type X = Underlying` | ✓ Good — v1.1 P5 |
| _root_ prefix for -impl dispatch | Bypasses Scala opaque type companion to reach Java static methods | ✓ Good — v1.1 P6 |
| Relay pattern for conflicting classes | kotlin.time.Duration.class encoding breaks Scala 3 compiler; relay via kotlin.interop avoids scan | ✓ Good — v1.1 P6 |

## Current Milestone: v1.1 Inline Classes

**Goal:** Generate Scala extensions for Kotlin inline class receivers and parameters, mapping inline classes to AnyVal-style wrappers.

**Target features:**
- Detect inline classes from Kotlin metadata
- Generate AnyVal wrapper types in Scala
- Handle JVM name mangling for inline class methods
- Generate extension methods that use inline class types

---
*Last updated: 2026-04-11 after Phase 6 (Extension Generation) complete*
