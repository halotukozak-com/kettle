# Kettle — Kotlin Extensions to Scala Extensions

## What This Is

A Scala 3 code generator that reads Kotlin jars and auto-generates idiomatic Scala extension methods for all Kotlin extension functions. Currently requires manual whitelisting of receiver types. This milestone makes the generator universal — any Kotlin jar in, correct Scala extensions out, zero manual configuration.

## Core Value

The generator NEVER produces code that doesn't compile. When given any Kotlin jar, it either generates a correct extension method or silently skips it — never a compilation error.

## Requirements

### Validated

- Generates extension methods from Kotlin @Metadata (existing)
- BytecodeVerifier validates JVM signatures match metadata (existing)
- InlineDecompiler handles 5 bytecode patterns (existing)
- TypeMapper maps Kotlin types to Scala types (existing)
- 526 tests passing, 779 methods generated (existing)
- sbt plugin with publishLocal workflow (existing)
- Runtime, arrow, datetime companion modules (existing)

### Active

None — v1 milestone complete.

### Validated (Phase 3: Universal Coverage)

- [x] Zero compilation errors with kotlin-stdlib, arrow-core, kotlinx-datetime, kotlinx-io
- [x] 1325 generated methods (up from 779 baseline — 70% increase)
- [x] takeIf/takeUnless generated via ConditionalSelf inline body pattern
- [x] Nested boxing detection fixed (recursive hasJavaContainerPrimitiveBoxing)

### Validated (Phase 2: Validation + Architecture)

- [x] Remove allowedReceivers whitelist — support any receiver type
- [x] Post-generation compile-test validation (safety net via Scala 3 Driver API)
- [x] Skip report with categorized counts printed to stderr
- [x] problematicReceivers emptied — unsigned arrays validated safe by compile-test

### Validated (Phase 1: Type Safety)

- [x] Dynamic unbound type parameter detection (replace manual genericTypes set)
- [x] Boxed type mapping for primitive array receivers and generic positions
- [x] JVM overload resolution for array static methods
- [x] Comparator param support (handle deprecated/new overloads)
- [x] Inline decompiler: skip broken patterns gracefully ($-named classes hardened)

### Out of Scope

- Suspend function support — requires Continuation bridge, major architecture
- kotlinx-coroutines Flow interop — depends on suspend functions
- kotlinx-serialization — requires Kotlin compiler plugin
- Maven Central publishing — separate milestone
- Inline class support (kotlin.Result, kotlin.time.Duration) — JVM-erased, no public API

## Context

The generator pipeline: MetadataReader → BytecodeVerifier → InlineDecompiler → CodeGenerator (scalameta).

Current filtering approach uses `allowedReceivers` whitelist (~40 types) which blocks all unknown receivers. Removing it exposes several categories of compilation failures:
1. Raw generic receivers without type args (AtomicReference without [T])
2. Primitive type boxing in generic positions (List[Boolean] vs List[java.lang.Boolean])
3. JVM overload resolution (ArraysKt has per-primitive-type overloads)
4. Inline decompiler generating wrong bodies for some receiver types
5. Unresolvable type parameters from Kotlin inner/lambda classes

The `hasUnboundTypeParams` dynamic check was prototyped and catches most raw generic issues. `TypeMapper.toScalaTypeBoxed` exists but isn't wired in. A compile-test safety net would catch anything the heuristics miss.

## Constraints

- **Scala 3 compiler**: Some generated patterns cause compiler ICE (internal crash), not just errors
- **JVM type erasure**: Generics always boxed on JVM, Scala primitives unboxed
- **Kotlin metadata**: Extension functions on inline classes have mangled names
- **Backward compatibility**: Existing 526 tests must keep passing
- **sbt plugin**: Generator runs as forked JVM process, compile-test needs same setup

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Heuristics + compile-test | Heuristics alone can't catch all edge cases; compile-test is the safety net | Done (Phase 2) |
| Skip instead of error | Zero compilation errors is the invariant; better to skip a method than break the build | Confirmed (Phase 1) |
| No allowedReceivers whitelist | Manual lists don't scale; every new jar needs manual updates | Done (Phase 2) |
| Keep problematicReceivers for truly broken types | Unsigned arrays have no JVM primitive backing; kotlin/Array removed in Phase 1 | Reduced to 4 entries |
| Dynamic detection replaces static lists | genericTypes and isLikelyGenericClass replaced by hasUnboundTypeParams | Done (Phase 1) |
| SkipReason categorized tracking | Every skip has an enum reason for Phase 2 reporting | Done (Phase 1) |

---
*Last updated: 2026-04-10 after Phase 3 completion — v1 milestone complete*
