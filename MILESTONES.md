# Milestones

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
