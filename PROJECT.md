# Kettle — Kotlin Extensions to Scala Extensions

## What This Is

A Scala 3 code generator that reads Kotlin jars and auto-generates idiomatic Scala extension methods for all Kotlin extension functions, including inline class receivers and generic inline classes like `Result<T>`. Supports chained call and comparison conditional inline decompilation. Universal — any Kotlin jar in, correct Scala extensions out, zero manual configuration. Generates 1400+ methods across kotlin-stdlib, arrow-core, kotlinx-datetime, and kotlinx-io with zero compilation errors.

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

- `kotlin.Result<T>` generic inline class with type parameter threading — v2.0
- Chained call decompilation: 96 patterns, +73 verified-inline methods — v2.0
- Comparison conditional decompilation: 40 patterns, +16 verified-inline methods — v2.0
- Scala upgraded 3.6.4 → 3.8.3 — v2.0
- 658 total tests (112 plugin + 546 example) — v2.0

- ScalaBuiltinShadow SkipReason + filter wired before InlineClassMangledMethod — v2.1
- Two-section skip report (avoidable/inherent) with v2.0 baseline comparison — v2.1
- @deprecated annotation emission for Kotlin @Deprecated methods (DeprecatedOverload eliminated) — v2.1
- Nullable no-arg receiver extensions generate as `extension (self: T | Null)` blocks — v2.1
- componentN destructuring methods generate (hasOperatorName narrowed) — v2.1
- 143 plugin tests passing — v2.1
- BoxingMismatch + ComparatorParam skip categories eliminated via javaGenericContainers additions (ClosedFloatingPointRange, OpenEndRange, java/util/Comparator) — v2.1
- Dead hasReturnTypeBoxingIssue helper removed; 145 plugin tests passing — v2.1
- Facade closure: DeprecatedRemoved + FacadeReplacedByOrNull inherent SkipReasons; find/findLast generate; maxWith/minWith reclassified or generated per facade probe — v2.1
- Detection wiring: OverloadConflict emitted from dedup; PrimitiveArrayAmbiguity emitted from BytecodeVerifier; 176 plugin tests passing — v2.1
- Hash-mangled operator proxies: predicate widened, reflection dispatch via setAccessible(true), Scala operator symbols (+, -, *, /, %), unary operators, Ordering[T] givens; 238 InlineClassMangledMethod skips eliminated — v2.1
- 192 plugin + 578 example = 770 tests passing — v2.1
- v2.1 milestone success gate: MilestoneGateTest runs against all 4 jars (production scope); 198 plugin + 578 example = 776 tests; 1940 generated methods; 91% avoidable skip reduction (496 → 44 live, ~16 inherent-documented; 28 OverloadConflict structural reclassified) — v2.1
- OverloadConflict reclassified as inherent: 28/28 cases structural (same signature across Kotlin facade classes, no metadata disambiguation possible) — v2.1

### Active

- [ ] **v2.2 Operator Symbols + Arrow Parity**: Close v2.1 gaps discovered during Ktor+Arrow validation (KtorArrowDemo)
  - Operator symbol generation (+, -, *, /, %) — Phase 14 spec vs reality gap; actual output only has named (plus, minus)
  - Arrow NonEmptyList + NonEmptySet wrapper fix (2 WrapperCompileFailed) — NEL is a core Arrow type
  - ULongProgression / UIntRange receiver handling — Scala 3 classfile reader crashes
  - Shared `@volatile var` state refactor → unblock test parallelization
  - kotlin.time.Duration Scala-side UX — currently relay-only with Long underlying; users can't write `500.milliseconds`

### Validated in v2.2 (Phase 16)

- SYM-01: Diagnostic script landed (`OperatorSymbolDiagnosticTest`). Per-family isOperator count table printed. Phase 16 count: 126 mangled-operator candidates, 0→126 with isOperator=true after fix.
- SYM-02: Verdict = **bug**. See `.planning/phases/16-operator-symbol-verification/16-VERDICT.md`. Root cause: `MetadataReader.scala` lines 167-189 omitted `isOperator`, `isInfix`, `isInline`, `isDeprecated`, `deprecationMessage` in inline class member extraction path.
- SYM-03: Fix landed at `MetadataReader.scala:167-189` (`Attributes.isOperator/isInfix/isInline` now propagated on inline class member path). Verified by `MetadataReaderTest` unit assertion (Duration mangled operators have `isOperator=true` post-fix). Symbol emission for relay-path types (Duration, UInt, ULong, UByte, UShort) remains suppressed at WrapperGenerator.scala:355 — structural, not a bug.
- Bonus fix: `WrapperGenerator.renderConflictingWrapper` now filters proxy methods whose return type is `isSafeForRelay`-unsafe, eliminating 12 pre-existing `kotlin.ranges.UIntRange` cyclic-reference compile errors in the generated wrapper files.

### Out of Scope

- `kotlin.Result<T>` support — COMPLETED in v2.0
- Suspend function support — requires Continuation bridge, major architecture
- kotlinx-coroutines Flow interop — depends on suspend functions
- kotlinx-serialization — requires Kotlin compiler plugin
- Maven Central publishing — separate milestone
- Inline decompiler chained call support — COMPLETED in v2.0
- Inline decompiler comparison conditional support — COMPLETED in v2.0
- Skip reason empty (all methods generated, none skipped) — v3 candidate
- TASTy generation instead of Scala source code — v3 candidate
- Operator symbols on relay-type inline class receivers (Duration, UInt, ULong, UByte, UShort) — structural per Phase 16 diagnostic (see `16-VERDICT.md`). Relay path declares extensions on Long/Int, so `def +` would collide with built-in `Long.+`/`Int.+`. Symbol emission correct for non-relay inline classes (kotlinx.datetime DateTimePeriod — see `kotlinx_datetime_extensions.scala:64,70,106,108,112`). SYM-03 closed.

## Context

**Current state (post v2.0):** 13,000+ LOC Scala 3.8.3. Generator pipeline: MetadataReader → BytecodeVerifier → InlineDecompiler (Delegation, ChainedCall, ComparisonConditional, ConditionalSelf, Constructor, FieldAccess) → WrapperGenerator → CodeGenerator (scalameta) → CompileTestHarness (two-pass). Full inline class support including generic `Result<T>`. 112 plugin tests + 546 example integration tests = 658 total. Zero compilation errors across 4 jars.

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
| Generic opaque types for Result<T> | `opaque type Result[T] = Any | Null` with type-threaded extensions | ✓ Good — v2.0 |
| ChainLink per-invoke extraArgs | Each link in chained call tracks its own extra arguments (e.g. appendLine bipush 10) | ✓ Good — v2.0 |
| ComparisonConditional opcode negation | JVM branch = else path, Scala condition uses negated operator | ✓ Good — v2.0 |
| Scala 3.8.3 Dotty classpath fix | Filter sbt infrastructure jars from embedded Dotty Driver classpath | ✓ Good — v2.0 |
| Explicit nulls enabled | `-Yexplicit-nulls` compiler flag catches null safety issues at compile time | ✓ Good — v1.1 |
| ScalaBuiltinShadow hardcoded set | (receiverScalaType, methodName) pairs; AnyVal numeric + Object collisions; silent inherent skip | ✓ Good — v2.1 |
| Generate deprecated, not skip | @deprecated annotation emission replaces DeprecatedOverload filter; all Kotlin levels generate | ✓ Good — v2.1 |
| Nullable extension via T or Null | Direct delegate, trust JVM null safety; no Scala-side guard; generate-both strategy (no ambiguity) | ✓ Good — v2.1 |
| Probe-and-branch for facade coverage | Runtime `Class.forName` + `getDeclaredMethod` probe decides whether to generate wrapper or classify as inherent | ✓ Good — v2.1 |
| Four-level priority chain in missingJvmClassReason | skipContainingClasses → deprecatedRemovedMethods → facadeReplacedByOrNull → missingJvmClassMethods | ✓ Good — v2.1 |
| Discriminating OverloadConflict vs PrimitiveArrayAmbiguity | Primitive array receivers emit PrimitiveArrayAmbiguity (inherent); other receivers emit OverloadConflict (avoidable) | ✓ Good — v2.1 |
| Hash-mangled operators via setAccessible reflection | Kotlin inline class operators are private static final on JVM; setAccessible(true) required on all relay proxies | ✓ Good — v2.1 |
| Named + Scala-symbol operator generation | plus + `+`, minus + `-`, times + `*`, etc. Scala callers get idiomatic syntax without losing Kotlin names | ✓ Good — v2.1 |
| Ordering[T] given from compareTo | Emit `given Ordering[T]` at package level when mangled compareTo exists; free `<`, `>`, `<=`, `>=` via Ordering.Implicits | ✓ Good — v2.1 |
| OverloadConflict is inherent, not avoidable | Same JVM signature in multiple Kotlin facade classes is structural; first-seen policy is correct; no metadata disambiguation available | ✓ Good — v2.1 |
| Milestone gate runs against 4 jars | MilestoneGateTest scans kotlin-stdlib + arrow-core + kotlinx-datetime + kotlinx-io merged; matches production reality | ✓ Good — v2.1 |

## Completed Milestones

- **v1.0 Universal Generator** — 3 phases, 6 plans (shipped 2026-04-10)
- **v1.1 Inline Classes** — 5 phases, 14 plans (shipped 2026-04-11)
- **v2.0 Extended Coverage** — 3 phases, 6 plans (shipped 2026-04-12)

---
*Last updated: 2026-04-19 — v2.2 Operator Symbols + Arrow Parity milestone started*
