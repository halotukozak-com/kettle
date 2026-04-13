# Project Research Summary

**Project:** kettle — Kotlin-to-Scala extension generator
**Domain:** JVM bytecode analysis / Scala 3 code generation
**Researched:** 2026-04-13
**Confidence:** HIGH

## Executive Summary

The v2.1 milestone "Skip Reasons → Zero" targets ~496 avoidable skips across 8 categories in kettle's Kotlin-to-Scala extension generator. Research confirms that every target category is solvable with the existing classpath (ASM 9.7.1, kotlin-metadata-jvm 2.1.20, scalameta 4.15.2, java.lang.reflect) — no new dependencies are required. The work is entirely within the existing pipeline: narrowing or removing filter predicates in CodeGenerator's skip chain, extending WrapperGenerator's proxy mechanism to cover hash-mangled operator names, and fixing TypeMapper boxing for a small set of known return types.

The dominant category by volume is InlineClassMangledMethod (238 skips), which requires the most complex work: extending the existing `-impl` reflection proxy pattern in WrapperGenerator to cover hash-suffix-mangled operators (`plus-LRDsOJo` etc.) on unsigned types and Duration. All other categories are either straightforward filter removals (OperatorName/componentN at 77 skips: one-line predicate narrowing) or targeted model/annotation changes (DeprecatedOverload at 41 skips, NullableReceiver at 42 skips). Two SkipReason cases — `OverloadConflict` and `PrimitiveArrayAmbiguity` — are declared in the enum but never emitted; they must be wired to detectors before their scope can be defined.

The principal risks are runtime-silent failures in reflection dispatch (wrong arity offset for static inline class methods produces a successful compile that throws or returns wrong values at runtime), and inadvertent signature regressions from broadening `javaGenericContainers` (flips `needsBoxing` for unrelated methods). Both are mitigated by the existing two-pass CompileTestHarness and by mandatory runtime integration tests for every newly generated mangled operator. The implementation order is strictly constrained by data dependencies: ScalaBuiltinShadow wiring first (prevents compile-test noise from masking real failures), then DeprecatedOverload and NullableReceiver (independent, Phase 1), then BoxingMismatch + ComparatorParam together (both touch the same TypeMapper surface, Phase 2), then MissingFacade audit and OverloadConflict wiring (Phase 3), then InlineClassMangledMethod proxy extension (Phase 4), then cleanup (Phase 5).

---

## Key Findings

### Recommended Stack

No new dependencies. Every skip category maps to an existing library and an already-proven pattern in the codebase. The reflection dispatch pattern (`getDeclaredMethods.find(m => m.getName == jvmName && m.getParameterCount == totalJvmParams)`) established in `WrapperGenerator.renderConflictingWrapper` is the single reusable mechanism for all mangled-name categories. Scalameta's `Mod.Annot` + string-parse approach (`"@deprecated(...)".parse[Mod]`) is confirmed correct for `@deprecated` emission without AST construction. Note: `JvmExtensionsKt.getAnnotations` does NOT exist on `KmFunction` — ASM is required for function-level annotation reading.

**Core technologies in scope:**
- **kotlin-metadata-jvm 2.1.20** — `isDeprecated`, `isOperator`, `isInline` flags; `KmFunction` access. Function-level annotation data (e.g. `@Deprecated.message`) must be read via ASM, not this library.
- **ASM 9.7.1** — `AnnotationVisitor.visit("message")` extracts Kotlin `@Deprecated.message`; `visitEnum` for `DeprecationLevel`. Authoritative path for function annotations.
- **scalameta 4.15.2** — `Mod.Annot`, `defDef(..., mods: List[Mod])` already accepts annotation lists; string-parse route confirmed working.
- **java.lang.reflect** — existing relay/proxy pattern in WrapperGenerator; the `1 + fn.parameters.size` arity offset is the load-bearing invariant for static inline class dispatch.

### Expected Features

**Must have (table stakes — milestone cannot close without these):**
- ScalaBuiltinShadow new SkipReason — gating dependency for NullableReceiver and InlineClassMangledMethod
- DeprecatedOverload generation with `@deprecated` annotation — 41 skips; model change, MetadataReader reads annotation value, CodeGenerator emits annotation
- NullableReceiver no-arg generation — 42 skips; `extension (self: ReceiverType | Null)` blocks; new `TypeMapper.toScalaNullable`
- OperatorName (componentN) generation — 77 skips; remove `component` from `hasOperatorName` predicate
- BoxingMismatch root cause fix — 4 skips; add `ClosedFloatingPointRange` and `OpenEndRange` to `javaGenericContainers`
- InlineClassMangledMethod generation — 238 skips; extend `implMethodsByClass` predicate + WrapperGenerator proxy generation + remove CodeGenerator filter
- ComparatorParam disambiguation — 40 skips; add `java/util/Comparator` to `javaGenericContainers`
- MissingFacadeMethod partial closure — ~30 of 54 skips; `find`/`findLast` JVM name mapping; reclassify confirmed-absent entries
- OverloadConflict + PrimitiveArrayAmbiguity wiring — currently 0 emitted; wire detection before scope is defined

**Should have (stretch):**
- MissingFacadeMethod zip/zipWithNext Function2 bridge — 2 skips; MODERATE complexity
- Improved skip report (inherent vs avoidable two-section format)

**Defer (v3+):**
- OverloadConflict full elimination — 0 current instances; actionable only after wiring
- Suspend function generation — requires Continuation bridge
- ObjectMethod renaming — explicitly rejected; inherent skip category

**Anti-features (hard no):**
- Stub bodies (`???`) to suppress skip count
- `kotlin-reflect` jar on classpath
- Rename-on-collision for ObjectMethod

### Architecture Approach

The pipeline is a linear 5-stage process: MetadataReader → WrapperGenerator → (BytecodeVerifier || InlineDecompiler) → CodeGenerator → CompileTestHarness. Every v2.1 change occurs within this existing structure; no new stages are added. The filter chain in `CodeGenerator.generateFilesFull` is the primary modification surface. The WrapperGenerator proxy mechanism (volatile registries + companion object proxy defs) is extended for mangled methods. CompileTestHarness is unchanged — it remains the safety net for all generated code.

**Major components and their v2.1 touch points:**
1. **MetadataReader** — extend `MethodVisitor.visitAnnotation` to capture Kotlin `@Deprecated.message`; populate `KotlinExtensionFunction.deprecationMessage: Option[String]`
2. **GeneratorMain** — widen `implMethodsByClass` predicate from `endsWith("-impl")` to also include `contains("-") && containingClass == receiverType.className`
3. **WrapperGenerator** — extend `renderWrapper` / `renderConflictingWrapper` proxyBlock to include hash-mangled operator methods alongside `-impl` proxies
4. **CodeGenerator** — remove/narrow 6 filter predicates; add `ScalaBuiltinShadow` filter; add `@deprecated` annotation emission in `buildMethodDef`; add `java/util/Comparator` and range types to `javaGenericContainers`
5. **TypeMapper** — new `toScalaNullable` helper for `ReceiverType | Null` receiver rendering
6. **SkipReason** — add `ScalaBuiltinShadow(methodName: String, receiverClass: String)`; wire `OverloadConflict` inside `dedup`; wire `PrimitiveArrayAmbiguity`

### Critical Pitfalls

1. **Hash-mangled operators: wrong arity in reflection lookup** — `totalJvmParams` must be `1 + fn.parameters.size` (the inline class receiver is param 0 on static methods). A name-only `find` may pick the non-mangled overload and silently return a wrong value. Prevention: copy the exact `totalJvmParams` pattern from `renderConflictingWrapper`; add runtime integration tests asserting actual return values for each new operator.

2. **Hash-mangled operators: `$minus` bytecode encoding vs literal JVM name** — Backtick Scala identifiers encode hyphens as `$minus` in bytecode; the JVM classfile stores them as `plus-LRDsOJo` (hyphen verbatim). A lookup using the Scala-encoded form finds nothing. Prevention: always embed the JVM method name as a string literal in the reflection lookup.

3. **OverloadConflict / PrimitiveArrayAmbiguity never emitted** — Both SkipReason cases are declared but never produced. Attempting to "eliminate" them before wiring detection yields 0 scope and hidden failures. Prevention: wire emission inside `dedup` and BytecodeVerifier first; confirm non-zero counts in skip report before elimination begins.

4. **BoxingMismatch: broadening `javaGenericContainers` flips `needsBoxing` for unrelated methods** — Any addition to this set activates the boxed-type path for all matching return types, potentially changing previously-stable Scala type signatures. Prevention: run the full test suite after each container set addition; prefer per-method fixes over broad set expansion.

5. **ScalaBuiltinShadow: name-only shadow detection over-skips** — A flat `Set[String]` incorrectly skips `toString` on non-String receivers, `length` on non-String receivers, etc. Prevention: key on `(receiverScalaType, methodName)` pairs; start with known AnyVal collision set only (`toInt/toLong/toByte/toShort/toFloat/toDouble` on AnyVal-mapped receivers).

---

## Implications for Roadmap

Based on the data dependency graph from ARCHITECTURE.md and the pitfall-to-phase mapping from PITFALLS.md, a 5-phase structure is recommended. Phase ordering is non-negotiable due to hard data dependencies.

### Phase 1: Foundation — ScalaBuiltinShadow + Independent Filter Removals

**Rationale:** ScalaBuiltinShadow must exist before NullableReceiver and InlineClassMangledMethod work begins; without it, newly generated methods cause CompileTestFailure that obscures all other signal. DeprecatedOverload and NullableReceiver have no upstream dependencies and together eliminate 83 skips. OperatorName (componentN) is a one-line predicate change with no dependencies.

**Delivers:** 163 skips eliminated (41 DeprecatedOverload + 42 NullableReceiver + 77 OperatorName/componentN) plus ScalaBuiltinShadow wiring.

**Addresses:** DeprecatedOverload (41), NullableReceiver (42), OperatorName/componentN (77), ScalaBuiltinShadow (enabling)

**Avoids:** Wrong `isDeprecated` guard inversion (test for `@deprecated` on known deprecated methods); ReplaceWith expression used only as message string; nullable extension uses `T | Null` not `Option[T]`; ScalaBuiltinShadow keyed on receiver+name pairs not name alone

### Phase 2: Type System — BoxingMismatch + ComparatorParam Together

**Rationale:** Both modify `javaGenericContainers` and `toScalaTypeBoxed` in the same CodeGenerator/TypeMapper surface. Doing them in separate phases risks conflicting edits and double test runs. BoxingMismatch (add range types) must complete first so changes are validated before Comparator is added to the same set.

**Delivers:** 44 skips eliminated (4 BoxingMismatch + 40 ComparatorParam).

**Addresses:** BoxingMismatch (4), ComparatorParam (40)

**Avoids:** Full suite after each `javaGenericContainers` addition (not just compile-test)

### Phase 3: Facade Audit + OverloadConflict Wiring

**Rationale:** MissingFacadeMethod audit after Phase 2 boxing fixes — some entries may auto-resolve. OverloadConflict/PrimitiveArrayAmbiguity detection wiring must happen here so skip report shows accurate counts before Phase 4 generates 238 new methods into the same namespace.

**Delivers:** ~30 of 54 MissingFacade skips eliminated; OverloadConflict and PrimitiveArrayAmbiguity skip counts become non-zero (scope defined).

**Addresses:** MissingFacadeMethod (46), MissingFacadeClass (8), OverloadConflict wiring, PrimitiveArrayAmbiguity wiring

**Avoids:** Wire detection before elimination (verify non-zero counts); probe `Class.forName` + `getDeclaredMethods` before removing any facade skip entry

### Phase 4: InlineClassMangledMethod — Proxy Extension

**Rationale:** Highest-volume category (238 skips), most complex. Depends on -impl proxy mechanism being stable (established v2.0), reduced overload space after Phase 1, and boxing fixes from Phase 2. The three-component change (GeneratorMain predicate → WrapperGenerator proxy → CodeGenerator filter removal) must land atomically — removing the filter before the proxy exists causes every mangled method call to fail compile-test.

**Delivers:** 238 skips eliminated across UInt/ULong/UShort/UByte/Duration/ValueTimeMark/array families.

**Addresses:** InlineClassMangledMethod (238)

**Avoids:** Arity offset `1 + fn.parameters.size` (copy exact pattern, runtime test per operator); string literal in reflection lookup (never Scala identifier); filter removal only after proxy generation is confirmed

### Phase 5: Cleanup + Stretch Goals

**Rationale:** Resolve OverloadConflict cases surfaced in Phase 3 (if count > 0), add zip/zipWithNext Function2 bridge (stretch), produce improved skip report, formally document remaining inherent skips.

**Delivers:** Zero avoidable skip count confirmed; inherent skips formally documented; stretch features if time permits.

**Addresses:** OverloadConflict elimination (if applicable), MissingFacade zip/zipWithNext (stretch), skip report improvement (stretch)

**Avoids:** Call-site tests in example module for each disambiguated overload pair (not just compile-test of generated file)

### Phase Ordering Rationale

- ScalaBuiltinShadow is first within Phase 1 — reduces compile-test noise for all subsequent phases
- BoxingMismatch before ComparatorParam — both touch `javaGenericContainers`; validate range types stable before adding Comparator to the same set
- MissingFacade after Phase 2 — auditing before boxing fixes wastes effort on stale entries
- OverloadConflict wiring before InlineClassMangledMethod — Phase 4 generates 238 new methods; disambiguation detection must be in place to correctly categorize any conflicts they introduce
- InlineClassMangledMethod last among substantive work — generates the most code; all other skip reductions should be confirmed before layering the highest-volume change

### Research Flags

Phases likely needing deeper research during planning:
- **Phase 3 (MissingFacadeMethod zip/zipWithNext):** The Function2 bridge needs confirmation that `adaptFunctionArg` handles `Function2<T,T,R>` or needs extension. Scan the two method signatures before committing.
- **Phase 4 (InlineClassMangledMethod suffix enumeration):** Enumerate all mangled operator variants per unsigned type class from actual classfiles. The set is bounded (UInt, ULong, UShort, UByte, Duration) but needs a concrete list before WrapperGenerator extension is designed.

Phases with well-documented patterns (skip additional research):
- **Phase 1** — all patterns verified against live classpath; implementation points identified to source line
- **Phase 2** — mechanism fully understood; one-line container set additions
- **Phase 5** — standard output formatting; no unknowns

---

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | All APIs verified via cellar against live classpath; source code inspected; no speculative claims |
| Features | HIGH | Skip counts measured by running the actual pipeline against all 4 production jars |
| Architecture | HIGH | All findings from direct source reading; every integration point cited with file and line number |
| Pitfalls | HIGH | Derived from codebase analysis, existing test patterns, and confirmed project invariants |

**Overall confidence:** HIGH

### Gaps to Address

- **OverloadConflict / PrimitiveArrayAmbiguity actual scope:** True count unknown until wiring added in Phase 3. If counts remain 0 after wiring, these categories are inherently empty and should be documented as such.
- **InlineClassMangledMethod suffix enumeration:** Which exact mangled suffixes exist per unsigned type operator is not fully enumerated. A one-time scan of `kotlin.UInt`, `kotlin.ULong`, etc. classfiles is a Phase 4 planning prerequisite.
- **MissingFacadeMethod ByteStreamsKt.inputStream:** Believed to be an inherent skip (inline function, no static delegate) but not confirmed by bytecode inspection. Classify pending a `getDeclaredMethods` probe at Phase 3 time.

---

## Sources

### Primary (HIGH confidence)
- Live classpath queries via cellar — `kotlin.metadata.Attributes`, `kotlin.metadata.KmFunction`, `kotlin.metadata.jvm.JvmExtensionsKt`, `org.objectweb.asm.AnnotationVisitor`, `scala.meta.Mod`
- Direct source inspection: `CodeGenerator.scala`, `WrapperGenerator.scala`, `MetadataReader.scala`, `BytecodeVerifier.scala`, `CompileTestHarness.scala`, `GeneratorMain.scala`, `Model.scala`, `SkipReason.scala`
- Live pipeline execution measuring skip counts against kotlin-stdlib 2.1.21, arrow-core-jvm 2.1.2, kotlinx-datetime-jvm 0.6.2, kotlinx-io-core-jvm 0.8.0
- `kotlin-metadata-jvm-2.1.20-sources.jar` `JvmExtensions.kt` — confirmed `getAnnotations` not available on `KmFunction`
- `example/src/test/scala/KotlinResultTest.scala` — establishes the `$minus` encoding vs JVM hyphen distinction

---
*Research completed: 2026-04-13*
*Ready for roadmap: yes*
