# Milestones

## v2.0 Extended Coverage (Shipped: 2026-04-12)

**Phases completed:** 3 phases, 6 plans
**Timeline:** 1 day (2026-04-12)
**Tests:** 112 plugin + 546 example = 658 total

**Key accomplishments:**

- `kotlin.Result<T>` generic inline class: opaque type `Result[T] = Any | Null`, 4 proxy methods, 8 runtime tests
- Scala upgraded 3.6.4 → 3.8.3 with Dotty Driver classpath fix
- Chained call decompilation: 96 patterns detected, 73 new verified-inline methods (+5.5% method count)
- Comparison conditional decompilation: 40 patterns detected, 16 new verified-inline methods
- WrapperGenerator generic type support: type parameter threading, inlineClassPropNames registry, setAccessible
- Full regression gate: 658 tests, zero compilation errors across all 4 jars

**Known limitations:**
- CHAIN-04 actual yield was 73 methods (not 300+ projected) — research overestimated overload factor
- COMP-04 actual yield was 16 methods (not 100+ projected) — coerce methods are fewer than estimated

---

## v1.1 Inline Classes (Shipped: 2026-04-11)

**Phases completed:** 5 phases (4 + 5.1 code quality), 14 plans
**Timeline:** 2 days (2026-04-10 → 2026-04-11)
**Commits:** 71 | **Files changed:** 106 | **LOC delta:** +11,928 / -1,574

**Key accomplishments:**

- Inline class detection: MetadataReader scans k=1 Class entries, InlineClassInfo registry maps Kotlin inline classes to underlying JVM types
- Opaque type wrappers: WrapperGenerator produces `opaque type Duration = Long` with inline factory/unwrap, two-pass CompileTestHarness, type alias fallback
- Extension generation: CodeGenerator produces `-impl` static dispatch bodies with `_root_` prefix and `rawValue` unwrapping for inline class receivers
- Hash-mangled skip: `InlineClassMangledMethod` SkipReason categorizes operator methods (`plus-LRDsOJo`) across all jars
- Relay pattern: Solves Scala 3 compiler failure with Kotlin classfile encoding for conflicting stdlib classes (Duration, unsigned types)
- Code quality (Phase 5.1): scalafmt, explicit nulls, optional braces, Arrow fold, dynamic FunctionN (arity 0-22), MissingFacadeMethod SkipReason, named constants
- Runtime validation: Duration.toIsoString dispatch proved end-to-end, zero compilation errors across all 4 jars maintained

**Known limitations:**

- toComponents lambda: Kotlin FunctionN incompatible with Scala lambdas via reflection
- Unsigned type relay dispatch: method name collisions with Scala built-ins (Int.toInt)
- Named tuples: blocked by Scala 3.6.4 field access limitation

---

## v1.0 Universal Generator (Shipped: 2026-04-10)

**Phases completed:** 3 phases, 6 plans
**Timeline:** 2 days (2026-04-08 → 2026-04-10)
**Commits:** 42 | **Files changed:** 41 | **LOC:** 10,973 Scala

**Key accomplishments:**

- Dynamic generic detection replaces 50+ manual entries (hasUnboundTypeParams + raw-generic guard)
- Compile-test safety net via Scala 3 Driver API — auto-removes failing defs from output
- allowedReceivers whitelist deleted — any receiver type accepted if safe
- 1325 generated methods across 4 jars, up 70% from 779 baseline, zero compilation errors
- takeIf/takeUnless generated via ConditionalSelf inline body decompilation
- SkipReason categorized tracking with stderr skip report

---
