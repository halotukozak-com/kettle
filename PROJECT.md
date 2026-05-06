# Kettle — Kotlin Extensions to Scala Extensions

## What This Is

A Scala 3 code generator that reads Kotlin jars and auto-generates idiomatic Scala extension methods for all Kotlin
extension functions, including inline class receivers and generic inline classes like `Result<T>`. Supports chained call
and comparison conditional inline decompilation. Universal — any Kotlin jar in, correct Scala extensions out, zero
manual configuration. Generates 1400+ methods across kotlin-stdlib, arrow-core, kotlinx-datetime, and kotlinx-io with
zero compilation errors.

## Core Value

The generator NEVER produces code that doesn't compile. When given any Kotlin jar, it either generates a correct
extension method or silently skips it — never a compilation error.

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
- Code quality: scalafmt, explicit nulls, optional braces, Arrow fold, dynamic FunctionN, MissingFacadeMethod
  SkipReason — v1.1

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
- BoxingMismatch + ComparatorParam skip categories eliminated via javaGenericContainers additions (
  ClosedFloatingPointRange, OpenEndRange, java/util/Comparator) — v2.1
- Dead hasReturnTypeBoxingIssue helper removed; 145 plugin tests passing — v2.1
- Facade closure: DeprecatedRemoved + FacadeReplacedByOrNull inherent SkipReasons; find/findLast generate;
  maxWith/minWith reclassified or generated per facade probe — v2.1
- Detection wiring: OverloadConflict emitted from dedup; PrimitiveArrayAmbiguity emitted from BytecodeVerifier; 176
  plugin tests passing — v2.1
- Hash-mangled operator proxies: predicate widened, reflection dispatch via setAccessible(true), Scala operator
  symbols (+, -, *, /, %), unary operators, Ordering[T] givens; 238 InlineClassMangledMethod skips eliminated — v2.1
- 192 plugin + 578 example = 770 tests passing — v2.1
- v2.1 milestone success gate: MilestoneGateTest runs against all 4 jars (production scope); 198 plugin + 578 example =
  776 tests; 1940 generated methods; 91% avoidable skip reduction (496 → 44 live, ~16 inherent-documented; 28
  OverloadConflict structural reclassified) — v2.1
- OverloadConflict reclassified as inherent: 28/28 cases structural (same signature across Kotlin facade classes, no
  metadata disambiguation possible) — v2.1

### Validated in v2.2 (shipped 2026-04-22)

- SYM-01..03: Operator symbol propagation bug fix — `MetadataReader` inline-class member path now propagates
  `isOperator/isInfix/isInline/isDeprecated`. 0/126 → 126/126 mangled stdlib operators flag correctly.
- DUR-01..05: Hand-written runtime extensions for Duration syntax —
  `runtime/src/main/scala/kotlin/time/DurationSyntax.scala`. 21 extensions (Long/Int/Double × 7 units), 40 munit tests,
  zero generator changes.
- NEL-01..06: Arrow `NonEmptyList` + `NonEmptySet` wrappers compile via Pass 1. `TypeMapper.classNameMap` gains
  `kotlin/collections/ListIterator` + `MutableListIterator` → `java.util.ListIterator`. `usesTypeParam` recursion
  confirmed already correct (no WrapperGenerator change).
- ULR-01, ULR-02, ULR-04: `ULongProgression`/`UIntProgression` suppressed via `CodeGenerator.problematicReceivers` (line
  51) — eliminates 3 Dotty cyclic-reference compile errors. `unsupportedReceiverTypes` untouched (ULR-02 hard constraint
  honored).
- SKIP-01..08: Avoidable skip count 41 → 36. `DeprecatedRemoved` + `FacadeReplacedByOrNull` `isAvoidable` flipped to
  `true`; `tryEmitDeprecatedRedirect` emits `@deprecated` redirects (~10 methods recovered). `MissingFacadeClass` = 0.
- STATE-01..07, GATE-01..05: All 9 `@volatile var` removed. `WrapperResult`/`GenerationResult`/`VerificationResult`
  carry per-invocation state. `parallelExecution := true` enabled — 3 deterministic runs (6s/8s/6s). 839 tests, 1950+
  generated methods.

### Validated in v2.3 (shipped 2026-04-27)

- CONV-01..06: Removed 6 duplicate `Conversion[java.util.{List,Set,Map,Iterable}, ...]` givens + 3 `.toScala` extensions
  on java.util collections. Doc comment redirects callers to `scala.jdk.CollectionConverters.*`.
- TYPECLASS-01..10: `trait KotlinScalaConversion[Scala, Kotlin]` with extension methods + companion-derived
  `Conversion[S,K]`/`Conversion[K,S]` givens. 6 conversion families migrated (Pair, Triple, Function0/1/2, Sequence,
  IntRange, LongRange). Unit + Map.Entry exempted with documented rationale.
- ULR-RELAY-01..06: Hand-written runtime relay at `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala` —
  26 extension methods across 4 unsigned range/progression receiver types via Scala 3 type-alias bypass of Dotty
  cyclic-ref blocker. Closes v2.2 ULR-03/05 deferrals. Zero plugin source diff.
- GATE-01..05: 986 tests (261 plugin + 578 example + 147 runtime); 3 deterministic parallel runs (7s/5s/5s);
  MilestoneGateTest post-19.1 thresholds preserved; 0 compile errors across 4 jars on clean build.

### Validated in v2.4 (shipped 2026-04-28)

- CLEAN-CNM-01..06: TypeMapper.classNameMap shrunk by 16 entries; `deriveCollectionMapping` rule + `jvmCollectionNames`
  allowlist auto-handle `kotlin/collections/* → java.util.*` and `kotlin/{Throwable,Exception,Error} → java.lang.*`.
- CLEAN-BOX-01..05: 0 `Integer.valueOf` plugin sites; 18 ULongRangeSyntax `asInstanceOf[java.lang.X].xValue()` patterns
  simplified to bare `asInstanceOf[Long/Int/Boolean]`.
- CLEAN-RES-01..08: 12 `try/finally close()` sites replaced with `scala.util.Using.resource` across 6 plugin files.
- GATE-01..05: 1013 tests, 3 deterministic parallel runs (6s/4s/4s), generated method count ≥ 1950 unchanged, 0 compile
  errors.

### Validated in v2.5 (shipped 2026-04-30)

- OPUARR-01..08, OPARROW-02..04: 13 inline-class operator statics generate via WrapperGenerator relay (8 UArray
  apply/update on opaque-type receivers, 5 Arrow `-impl` apply/update). NEL.apply emitted at generator level but
  stripped by full-pipeline `WrapperCompileFailed` (pre-existing v1.1+ limitation, deferred to v3).
- NULLSHIM-01..05: 10 `Array[X] | Null` contentEquals/contentDeepEquals extensions in
  `runtime/.../ArrayContentEqualsSyntax.scala` (56 munit tests). Generator wires `missingJvmClassMethods` map to route
  the 10 inline-only `ArraysKt___ArraysJvmKt` cases to runtime shim path.
- NULLARG-01..06: 4 UArray + 2 CharSequence `contentEquals` null-aware extensions generate. Blanket nullable-with-args
  filter removed from CodeGenerator; `renderPackageFile` partition widened.
- DECOMP-01..06: 5 inline-only methods generate via InlineDecompiler (inputStream × 2 Constructor, elementAt Delegation,
  sumOf BigDecimal/BigInteger hand-template). `dedup typeKey` includes type arguments to prevent BigDecimal/BigInteger
  collapse.
- FUNC2-01..04: zip + zipWithNext on CharSequence generate via existing `nestedAdapter` arbitrary-arity Function2
  bridge (2 CodeGenerator line edits). Function3+ deferred to v2.6 (FUNCN-01); bridge infrastructure latent.
- GATE-01..06: 1242 tests (347 plugin + 274 runtime + 621 example); 0 compile errors clean build; generated method
  count ≥ 1950; 3 deterministic parallel runs (14.6s/9.2s/12.1s); avoidable skip count == 0 across 4 production jars;
  PROJECT.md Out-of-Scope updated with Function3+ deferral.

### Validated in v2.6 (shipped 2026-05-04)

- JAR-01..05: `kotlinx-collections-immutable-jvm:0.4.0` added as 5th production-scope jar. 41 generated methods in
  `kotlinx_collections_immutable_extensions.scala` (re-baselined from ≥80 audit estimate to ≥40 actual; KCI-FOLLOWUP
  captures wider unlock). Internal HAMT/CHAMP impl + adapter packages suppressed. KCI `mutate { mutator -> Unit }`
  Function1 surface generates via existing bridge (PersistentList + PersistentSet — 2 sites). KotlinKciSmokeTest 7/7
  pass.
- FUNCN-01..04: Function3+ Kotlin lambda bridge live for arity 3..22. `isSimpleType` widened to admit non-inline arity
  3..22 (Phase 33 invariant preserved for arity 0/1/2). Existing `adaptFunctionArg` arity-2..22 branch +
  `functionNWrapper` reach Function3..Function10 emissions. 12 distinct method emissions (re-baselined from ≥130 audit
  estimate; FUNCN-FOLLOWUP captures wider unlock — relax `hasUnboundTypeParams` for raw Iterable/List/Array receivers).
  KotlinFunction3BridgeTest 15/15 pass on Sequence/Map receivers.
- GATE-01..05: 5-jar `MilestoneGateTest` (kotlin-stdlib + arrow-core + kotlinx-datetime + kotlinx-io + KCI). GATE-03
  ≥2000 (re-baselined from ≥2050 → ≥2040 → ≥2000 via two audit corrections). GATE-01g KCI regression guard. Per-jar
  avoidable count == 0 across all 5 jars (preserves v2.5 hard invariant). 3 deterministic `sbt plugin/test` runs:
  349/349 each (7s/5s/5s). example/test 643/643. 0 compile errors across 5 jars.

### Active

**Current Milestone: v3.0 TASTy Generation**

**Goal:** Ship TASTy + classfile artifacts as the primary kettle output (instead of Scala source) so downstream
consumers no longer recompile generated code on every build. Source synthesis remains an internal intermediate; only the
deliverable shifts from `*.scala` to `*.tasty + *.class`. Reframed 2026-05-04 from "direct TASTy emission" to "TASTy
harvesting" after research established no public TASTy-writer library exists.

**Target features:**

- TASTy harvesting pipeline: drive existing `dotty.tools.dotc.Driver.process()` (already used in `CompileTestHarness`);
  capture `.tasty + .class` pair from Dotty's own Pickler + GenBCode phases instead of discarding the temp output dir
- Legacy source-code generator preserved + reused: existing
  CodeGenerator/WrapperGenerator/InlineDecompiler/CompileTestHarness move to `kotlininterop.legacy.*` package marker (
  same module); source synthesis still feeds the Driver in TASTy mode
- Driver: `Driver.process()` LOCKED (no new TASTy emitter; piggyback Dotty's own pipeline)
- Compile-test harness: Driver-emit IS the validator (refactor `CompileTestHarness` → `DriverEmissionHarness` that
  captures output)
- Backward compat: dual-emit (TASTy + source) during transition; `kotlinInteropEmitMode=Source|Tasty|Both` toggle;
  cutover criteria = N≥3 deterministic runs with same emit count + same skip-reason categorization across 5 jars + 0
  categorical divergence

### Out of Scope

- `kotlin.Result<T>` support — COMPLETED in v2.0
- Suspend function support — requires Continuation bridge, major architecture
- kotlinx-coroutines Flow interop — depends on suspend functions
- kotlinx-serialization — requires Kotlin compiler plugin
- Maven Central publishing — separate milestone
- Inline decompiler chained call support — COMPLETED in v2.0
- Inline decompiler comparison conditional support — COMPLETED in v2.0
- (TASTy generation instead of Scala source code — moved to v3.0 Active scope)
- Skip reason empty (avoidable skip floor == 0) — ACHIEVED in v2.5; can be removed if no follow-up surface emerges
- NEL.apply via WrapperGenerator full-pipeline integration — pre-existing v1.1+
  `WrapperCompileFailed("Not found: type E")` blocks pipeline; generator-level emission works (Phase 29-06 Branch A
  diagnostic). Deferred to v3.
- Operator symbols on relay-type inline class receivers (Duration, UInt, ULong, UByte, UShort) — structural per Phase 16
  diagnostic (see `16-VERDICT.md`). Relay path declares extensions on Long/Int, so `def +` would collide with built-in
  `Long.+`/`Int.+`. Symbol emission correct for non-relay inline classes (kotlinx.datetime DateTimePeriod — see
  `kotlinx_datetime_extensions.scala:64,70,106,108,112`). SYM-03 closed.
- (Function3+ Kotlin lambda bridges — VALIDATED in v2.6 as FUNCN-01..04)
- (kotlinx-collections-immutable as 5th production-scope jar — VALIDATED in v2.6 as JAR-01..05)
- FUNCN-FOLLOWUP — relax `hasUnboundTypeParams` for Function3+ extension fns on raw-generic receivers (
  Iterable/List/Array). Surfaced during Phase 35 verification when audit yield collapsed +135 → +12. Estimated unlock ~
  120 methods. Multi-day arch work; v2.7+ candidate.
- KCI-FOLLOWUP — investigate KCI yield gap (audit estimated ≥80, actual 41) + mutate semantics bug (`InlineDecompiler`
  loses `apply(mutator)` chain step in inline body, generated mutate body becomes `self.builder.build` no-op). v2.7+
  candidate.

## Context

**Current state (post v2.6):** ~20,000 LOC Scala 3.8.3 across **5 jars** (kotlin-stdlib + arrow-core +
kotlinx-datetime + kotlinx-io + kotlinx-collections-immutable). Plugin source: WrapperGenerator opaque-receiver relay +
Function2/3+ bridge (arity 0..22 — Phase 33 + 35 widening; non-inline admitted for arity 3..22); InlineDecompiler with
hand-template for sumOf; CodeGenerator nullable-with-args extension emission + KCI internal-package suppression. Runtime
API surface: `KotlinScalaConversion[Scala, Kotlin]` typeclass + ULong/UInt range relay + `ArrayContentEqualsSyntax` +
Arrow Either/Option typeclass migration. **349 plugin + 274 runtime + 643 example = 1266 tests**. ≥2000 generated
methods. **Avoidable skip count == 0 across 5 production jars**. Zero compile errors on clean build. 3 deterministic
`sbt plugin/test` runs (7s/5s/5s).

## Constraints

- **Scala 3 compiler**: Some generated patterns cause compiler ICE (internal crash) — compile-test catches these
- **Scala 3 classfile encoding**: kotlin.time.Duration.class triggers fatal compiler error when scanned — relay pattern
  required
- **JVM type erasure**: Generics always boxed on JVM, Scala primitives unboxed
- **Kotlin metadata**: Extension functions on inline classes have mangled names; member functions have `-impl` suffix
- **Kotlin FunctionN**: Incompatible with Scala lambdas via reflection — limits relay toComponents testing
- **sbt plugin**: Generator runs as forked JVM process, compile-test needs same classpath setup

## Key Decisions

| Decision                                                   | Rationale                                                                                                                              | Outcome                             |
|------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------|
| Heuristics + compile-test                                  | Heuristics alone can't catch all edge cases; compile-test is the safety net                                                            | ✓ Good — v1.0                       |
| Skip instead of error                                      | Zero compilation errors is the invariant; better to skip a method than break the build                                                 | ✓ Good — v1.0                       |
| No allowedReceivers whitelist                              | Manual lists don't scale; every new jar needs manual updates                                                                           | ✓ Good — v1.0                       |
| problematicReceivers emptied                               | Unsigned arrays validated safe via compile-test; kotlin/Array removed in Phase 1                                                       | ✓ Good — v1.0                       |
| Dynamic detection replaces static lists                    | genericTypes and isLikelyGenericClass replaced by hasUnboundTypeParams                                                                 | ✓ Good — v1.0                       |
| SkipReason categorized tracking                            | Every skip has an enum reason for reporting                                                                                            | ✓ Good — v1.0                       |
| ASM for deprecated detection                               | JvmExtensionsKt.getAnnotations not supported for KmFunction                                                                            | ✓ Good — v1.0                       |
| ConditionalSelf body pattern                               | takeIf/takeUnless inline body decompiled instead of calling private static                                                             | ✓ Good — v1.0                       |
| Parallel registries (not unified)                          | BytecodeVerifier and TypeMapper each own their inline class maps; avoids coupling risk                                                 | ✓ Good — v1.1                       |
| Opaque types, not AnyVal                                   | Kotlin inline classes map to Scala 3 opaque types; AnyVal causes JVM class identity conflicts                                          | ✓ Good — v1.1                       |
| Two-pass compile-test                                      | Wrapper files compiled first, output on classpath for extension files                                                                  | ✓ Good — v1.1                       |
| Type alias fallback                                        | If opaque type wrapper fails to compile, substitute `type X = Underlying`                                                              | ✓ Good — v1.1                       |
| _root_ prefix for -impl dispatch                           | Bypasses Scala opaque type companion to reach Java static methods                                                                      | ✓ Good — v1.1                       |
| Relay pattern for conflicting classes                      | kotlin.time.Duration.class encoding breaks Scala 3 compiler; relay via kotlin.interop avoids scan                                      | ✓ Good — v1.1                       |
| Generic opaque types for Result<T>                         | `opaque type Result[T] = Any                                                                                                           | Null` with type-threaded extensions | ✓ Good — v2.0 |
| ChainLink per-invoke extraArgs                             | Each link in chained call tracks its own extra arguments (e.g. appendLine bipush 10)                                                   | ✓ Good — v2.0                       |
| ComparisonConditional opcode negation                      | JVM branch = else path, Scala condition uses negated operator                                                                          | ✓ Good — v2.0                       |
| Scala 3.8.3 Dotty classpath fix                            | Filter sbt infrastructure jars from embedded Dotty Driver classpath                                                                    | ✓ Good — v2.0                       |
| Explicit nulls enabled                                     | `-Yexplicit-nulls` compiler flag catches null safety issues at compile time                                                            | ✓ Good — v1.1                       |
| ScalaBuiltinShadow hardcoded set                           | (receiverScalaType, methodName) pairs; AnyVal numeric + Object collisions; silent inherent skip                                        | ✓ Good — v2.1                       |
| Generate deprecated, not skip                              | @deprecated annotation emission replaces DeprecatedOverload filter; all Kotlin levels generate                                         | ✓ Good — v2.1                       |
| Nullable extension via T or Null                           | Direct delegate, trust JVM null safety; no Scala-side guard; generate-both strategy (no ambiguity)                                     | ✓ Good — v2.1                       |
| Probe-and-branch for facade coverage                       | Runtime `Class.forName` + `getDeclaredMethod` probe decides whether to generate wrapper or classify as inherent                        | ✓ Good — v2.1                       |
| Four-level priority chain in missingJvmClassReason         | skipContainingClasses → deprecatedRemovedMethods → facadeReplacedByOrNull → missingJvmClassMethods                                     | ✓ Good — v2.1                       |
| Discriminating OverloadConflict vs PrimitiveArrayAmbiguity | Primitive array receivers emit PrimitiveArrayAmbiguity (inherent); other receivers emit OverloadConflict (avoidable)                   | ✓ Good — v2.1                       |
| Hash-mangled operators via setAccessible reflection        | Kotlin inline class operators are private static final on JVM; setAccessible(true) required on all relay proxies                       | ✓ Good — v2.1                       |
| Named + Scala-symbol operator generation                   | plus + `+`, minus + `-`, times + `*`, etc. Scala callers get idiomatic syntax without losing Kotlin names                              | ✓ Good — v2.1                       |
| Ordering[T] given from compareTo                           | Emit `given Ordering[T]` at package level when mangled compareTo exists; free `<`, `>`, `<=`, `>=` via Ordering.Implicits              | ✓ Good — v2.1                       |
| OverloadConflict is inherent, not avoidable                | Same JVM signature in multiple Kotlin facade classes is structural; first-seen policy is correct; no metadata disambiguation available | ✓ Good — v2.1                       |
| Milestone gate runs against 4 jars                         | MilestoneGateTest scans kotlin-stdlib + arrow-core + kotlinx-datetime + kotlinx-io merged; matches production reality                  | ✓ Good — v2.1                       |

## Completed Milestones

- **v1.0 Universal Generator** — 3 phases, 6 plans (shipped 2026-04-10)
- **v1.1 Inline Classes** — 5 phases, 14 plans (shipped 2026-04-11)
- **v2.0 Extended Coverage** — 3 phases, 6 plans (shipped 2026-04-12)
- **v2.1 Skip Reasons → Zero** — 5 phases, 10 plans (shipped 2026-04-19)
- **v2.2 Operator Symbols + Arrow Parity** — 6 phases, 13 plans (shipped 2026-04-22)
- **v2.3 Conversion Refactor + ULR Relay** — 4 phases, 6 plans (shipped 2026-04-27)
- **v2.4 Code Quality & Cleanup** — 4 phases, 4 plans (shipped 2026-04-28)
- **v2.5 Empty Skip Reason** — 6 phases (29-34), 16 plans (shipped 2026-04-30)
- **v2.6 Coverage Expansion + Function3+ Bridge** — 3 phases (35-37), 5 plans (shipped 2026-05-04)

## v3.0 In-Flight Phase Tracker

- Phase 38 ✓ Driver-Harvest Spike + Scope Reframe Lock (shipped 2026-05-04)
- Phase 39 ✓ Module Split + Package Marker (shipped 2026-05-05) — 5 emission classes relocated to
  `kotlininterop.legacy.*`; empty `kotlininterop.tasty.TastyEmitter` placeholder; `NoLegacyImportsFromTastyTest` lint
  installed; 358/358 plugin tests; ≥2000 generated methods preserved.
- Phase 40 ✓ TastyEmitter Skeleton + DriverEmissionHarness (shipped 2026-05-05) — `tasty-core_3:3.8.3` promoted to Compile;
  `tasty-query_3:1.8.0 % Test` added; `SkipReason.TastyEmissionFailed` (inherent) wired; `kotlininterop.PathUtil` shared
  utility extracted; `kotlininterop.tasty.DriverEmissionHarness` copy-fork emits `Either[SkipReason, Path]` with
  `retainOutput: Boolean = true` flag; 7-case smoke + 17 net new plugin tests (358 → 375); legacy harness untouched;
  `avoidable_skip == 0` invariant preserved.
- Phase 41 ✓ Dual-Emit Wiring in GeneratorMain (shipped 2026-05-06) — `kotlininterop.tasty.EmitMode` enum (Source|Tasty|Both)
  + sys-prop `kotlinInteropEmitMode` single-read at GeneratorMain entry (default Source; invalid → WARN+fallback);
  `legacy.SourceWriter` extraction; `tasty.TastyEmitter.emitAll` orchestrator over DriverEmissionHarness; `emitMode match`
  branch in GeneratorMain (Source/Tasty/Both arms); `tasty.DivergenceReport` with frozen `[KETTLE-DUAL-EMIT]` prefix;
  new sbt task `generateKotlinTastyArtifacts` parallel to `generateKotlinExtensions` + `Compile / unmanagedClasspath`
  wiring; relocateCaptures helper copies temp `.tasty + .class` to outputDir; 32 net new plugin tests (375 → 407);
  MilestoneGateTest 12/12 green; default Source mode behavior unchanged; `avoidable_skip == 0` preserved.

---
*Last updated: 2026-05-06 — Phase 41 complete*
