# Project Research Summary

**Project:** kettle — Kotlin inline class support (v1.1)
**Domain:** Scala code generator for Kotlin JVM interop — inline/value class extension methods
**Researched:** 2026-04-10
**Confidence:** HIGH

## Executive Summary

Kettle is a Scala code generator that reads Kotlin jar metadata and produces extension methods, data class extractors, and sealed class mirrors for use from Scala. The v1.1 milestone adds support for Kotlin `@JvmInline value class` types, the most prominent examples being `kotlin.time.Duration` (backing type `Long`) and `kotlin.Result<T>` (backing type `Object`). Experts building this kind of JVM interop layer treat inline classes as a distinct category requiring explicit detection, a dedicated type-mapping registry, and generated Scala wrapper types before any extension methods can reference them.

The recommended approach is a strict four-phase pipeline addition: (1) detect inline classes from `KotlinClassMetadata.Class` metadata via `Attributes.isValue`, build an inline class registry, and make a scope decision to start with `Duration` and defer `Result`; (2) update `TypeMapper` and `BytecodeVerifier` so that extension functions on inline class receivers flow through verification rather than being silently dropped; (3) generate Scala `opaque type` wrappers (not `AnyVal`) in a new `InlineClassGenerator` component; (4) fix `CodeGenerator` call expressions so generated bodies pass the underlying raw value when invoking mangled static methods. No new dependencies are needed — kotlin-metadata-jvm, ASM, scalameta, and the Scala 3 compiler are all already on the classpath.

The key risks are: (a) the current pipeline silently drops all inline class methods with zero error output — this must be the first thing fixed; (b) the representation choice between `opaque type` and `AnyVal` is a hard, irreversible API decision that must be made in Phase 1 — research confirms `opaque type` is correct and `AnyVal` will cause JVM class identity conflicts with Kotlin's own boxed wrapper; (c) method name mangling is stable only if the actual JVM signature is read from `JvmExtensionsKt.getSignature(fn)` — reconstructing the hash is never safe; and (d) the compile-test harness cannot catch wrong dispatch names, so runtime integration tests are mandatory alongside the compile-test safety net.

## Key Findings

### Recommended Stack

All required libraries are already on the classpath. The complete API surface is available with zero new dependencies. `kotlin-metadata-jvm 2.1.20` provides `Attributes.isValue(kmClass)`, `KmClass.getInlineClassUnderlyingType()`, and `JvmExtensionsKt.getSignature(fn)` — all verified via Cellar against the project's actual classpath. `asm 9.7.1` is already used by `BytecodeVerifier`; mangled method names like `plus-LRDsOJo` are already collected verbatim in `collectStaticMethods`, waiting to be matched. `scalameta 4.15.2` is already used for all code generation and handles the `opaque type` Scala 3 syntax. The existing `CompileTestHarness` safety net using `scala3-compiler 3.6.4` remains unchanged.

**Core technologies:**
- `kotlin-metadata-jvm 2.1.20`: inline class detection and JVM name resolution — `Attributes.isValue`, `getInlineClassUnderlyingType`, `JvmExtensionsKt.getSignature` all verified present
- `asm 9.7.1`: bytecode scanning already collects mangled names; `BytecodeVerifier` is the only component needing modification
- `scalameta 4.15.2`: generates `opaque type` aliases and companion extension objects; `Term.Name` backtick quoting for hyphenated method names needs verification
- `scala3-compiler 3.6.4`: `CompileTestHarness` unchanged; must be supplemented with runtime integration tests

### Expected Features

The feature scope is tightly defined by what JVM bytecode inspection reveals. The generator must be augmented to: scan `KotlinClassMetadata.Class` entries (not just `FileFacade`), build a dynamic inline class registry, fix the verification layer, generate wrapper types, and fix call-expression bodies. Operator support (hash-mangled names like `plus-LRDsOJo`) and `kotlin.Result<T>` support are validated post-MVP.

**Must have (v1.1 table stakes):**
- Detect inline/value classes via `Attributes.isValue` in `MetadataReader` — without this, zero Duration methods are ever seen
- Build `inlineClassUnderlyingJvmType` registry during scan — maps `"kotlin/time/Duration"` to `"J"` (long)
- `BytecodeVerifier` inline receiver matching — accept underlying JVM type when receiver is a known inline class
- `CodeGenerator` call body fix — generated code calls static `-impl` method with `self.rawValue`, not `self`
- `SkipReason.InlineClassMangledMethod` — clean tracking of deferred operator methods (hash-mangled names)

**Should have (v1.x after Duration validated):**
- `kotlin.Result<T>` generic inline class support — same scan path, `Object` underlying type
- Extension properties on inline classes (`inDays`, `inHours` as `val`s) — requires `verifyProperties` to get same inline-receiver fix

**Defer (v2+):**
- Operator extensions for hash-mangled names (`plus-LRDsOJo` → `+`) — backtick quoting in scalameta is an edge case; defer until core `-impl` path is stable
- Scala `opaque type` generation as standalone Scala types (zero Kotlin dependency at use-sites) — high complexity, low user demand relative to the extension method approach

### Architecture Approach

The existing eight-step `GeneratorMain` pipeline needs four additive changes and one new component. `MetadataReader.scanJarFull` gains a parallel pass for `KotlinClassMetadata.Class` entries. `ScanResult` gains an `inlineClasses: List[InlineClassInfo] = Nil` field (backward compatible default). A new `InlineClassGenerator` component (analogous to `DataClassGenerator` and `SealedClassGenerator`) generates `opaque type` wrapper files. `TypeMapper` gains a dynamic registry populated from `InlineClassInfo` objects. `BytecodeVerifier` delegates to the updated `TypeMapper` for inline class JVM type resolution. `CodeGenerator` gains a new branch in `buildMethodDef` for inline receiver call expressions. The entire addition is strictly additive — no existing component behavior changes for non-inline-class inputs.

**Major components:**
1. `InlineClassInfo` (new model type in `Model.scala`) — carries className, underlyingPropertyName, underlyingJvmType, typeParams
2. `MetadataReader` (modified) — adds `KotlinClassMetadata.Class` scan pass gated on `Attributes.isValue`
3. `TypeMapper` (modified) — gains `registerInlineClasses` method populating dynamic JVM and Scala type maps
4. `BytecodeVerifier` (modified) — `receiverTypeMatches` delegates to TypeMapper registry for inline class receivers
5. `InlineClassGenerator` (new) — generates `opaque type T = UnderlyingType` with companion `apply`/`rawValue` and extension block
6. `CodeGenerator` (modified) — new call body branch: `ClassName.method-impl(self.rawValue, args...)` with backtick quoting
7. `GeneratorMain` (modified) — wires scan output through new components between existing Steps 5 and 6

### Critical Pitfalls

1. **Silent drop of all inline class methods** — `BytecodeVerifier` matches by unmangled metadata name but bytecode stores mangled names (`toIsoString-impl`); zero methods are generated, zero errors reported. Prevention: read `JvmExtensionsKt.getSignature(fn).getName()` in `MetadataReader` to store the actual JVM name. Detection: skip report shows zero `InternalOrUnsupported` for Duration class after fix.

2. **`AnyVal` wrapper causes JVM class identity conflict** — Scala's `class Duration(...) extends AnyVal` is a different JVM class from Kotlin's boxed `kotlin.time.Duration`; passing one where the other is expected throws `ClassCastException`. Prevention: use `opaque type Duration = Long` exclusively. This decision cannot be reversed without breaking generated API.

3. **Mangling hash reconstruction is version-unsafe** — the hash algorithm changed in Kotlin 1.4.30 and is not public API; hardcoded or reconstructed hashes will break on Kotlin version upgrade. Prevention: always read the mangled name from `JvmExtensionsKt.getSignature(fn)`, never reconstruct.

4. **Compile-test cannot catch wrong dispatch** — `CompileTestHarness` validates type-correctness only; a call to the wrong static method name (`DurationKt.inWholeSeconds` instead of `DurationKt.inWholeSeconds-impl`) type-checks but throws `NoSuchMethodError` at runtime. Prevention: mandatory runtime integration test in `example/` module for each inline class — `KotlinDurationTest.scala` calling actual methods and asserting values.

5. **Opaque type scope — transparency leaks** — `opaque type` is transparent within its defining object; extension methods defined in a different file cannot construct or unwrap the value. Prevention: define wrapper types and their companion `apply`/`rawValue` methods in the same object scope; use a dedicated `InlineClassWrappers.scala` pattern where needed.

## Implications for Roadmap

Based on the dependency graph established in ARCHITECTURE.md and the pitfall-to-phase mapping in PITFALLS.md, a four-phase structure is strongly indicated. The phases have hard sequential dependencies — Phase N cannot begin until Phase N-1 is complete, and the architectural research documents this explicitly.

### Phase 1: Foundation — Detection, Registry, and Type Design

**Rationale:** Everything downstream depends on knowing which classes are inline and what their underlying JVM types are. The type design decision (`opaque type` vs `AnyVal`) is irreversible and must be made here. The silent-drop bug in `BytecodeVerifier` blocks all progress until the registry exists. No risk to existing functionality because `ScanResult.inlineClasses` defaults to `Nil`.

**Delivers:** `InlineClassInfo` model type, `ScanResult.inlineClasses` field, `MetadataReader` Class scan pass, `TypeMapper.registerInlineClasses`, `BytecodeVerifier` registry delegation, `SkipReason.InlineClassMangledMethod`. Scope decision: `Duration` in v1.1, `Result` deferred to v1.2.

**Addresses:** Table-stakes features: inline class detection, `inlineClassUnderlyingJvmType` map, BytecodeVerifier matching.

**Avoids:** Pitfalls 1 (silent drop), 3 (hash reconstruction), 4 (AnyVal boxing), 5 (opaque scope).

### Phase 2: Wrapper Generation — InlineClassGenerator

**Rationale:** Wrapper types must exist in generated output before `CodeGenerator` can reference them as extension receivers. This phase has no dependency on Phase 3 (call expressions) but Phase 3 depends on it. The `InlineClassGenerator` is a new component with no risk of breaking existing generators.

**Delivers:** `InlineClassGenerator` producing `opaque type T = UnderlyingType` files with companion `apply`/`rawValue`/`unboxImpl` methods. One file per package, wired into `GeneratorMain` Step 6.5. `CompileTestHarness` two-pass compilation if needed (wrappers first).

**Uses:** scalameta 4.15.2 for AST construction; `InlineClassInfo` list from Phase 1 scan.

**Implements:** `InlineClassGenerator` architecture component. Removes `DataClassGenerator`'s hardcoded `!t.className.startsWith("kotlin/time")` workaround once wrapper types exist.

**Avoids:** Pitfall 2 (receiver generated as underlying type), Pitfall 5 (opaque type scope).

### Phase 3: Extension Method Generation — CodeGenerator Call Fix

**Rationale:** With verification fixed (Phase 1) and wrapper types existing (Phase 2), extension functions on inline class receivers now reach `CodeGenerator`. The only remaining work is the call expression: generating `ClassName.method-impl(self.rawValue, args...)` with backtick quoting for hyphenated names. This is the highest-risk implementation step (scalameta backtick rendering, the `unbox-impl()` vs direct `.rawValue` question) and is saved for last within the core scope.

**Delivers:** Working extension methods for `kotlin.time.Duration` member functions. Runtime integration test in `example/` module (`KotlinDurationTest.scala`) that calls actual Duration methods and asserts values.

**Uses:** All Phase 1 and Phase 2 outputs. `JvmExtensionsKt.getSignature` names for call expressions.

**Implements:** `CodeGenerator.buildMethodDef` inline receiver branch; `SkipReason.InlineClassMangledMethod` in skip report.

**Avoids:** Pitfall 4 (compile-test insufficient — runtime test added here), Pitfall 6 (duplicate extensions on Long vs Duration — extension grouping uses wrapper type name).

### Phase 4: Validation and Scope Expansion (v1.x)

**Rationale:** After Duration is fully working, `kotlin.Result<T>` follows the same pattern but with `Object` underlying type and special compiler handling. Extension properties (`inDays`, `inHours` as `val`s) require `verifyProperties` to get the same inline-receiver fix as `verify`. These are additive once the core infrastructure exists.

**Delivers:** `kotlin.Result<T>` support (if in scope), extension properties on inline classes, removal of remaining hardcoded inline class workarounds in `DataClassGenerator`, `SkipReason` entry for Result receivers if deferred.

**Avoids:** Pitfall 8 (`kotlin.Result` special-case breakage — only attempt after Duration works reliably).

### Phase Ordering Rationale

- The dependency graph in ARCHITECTURE.md is explicit: MetadataReader must produce `InlineClassInfo` before TypeMapper can be registered, TypeMapper must be registered before BytecodeVerifier can pass inline receivers, wrapper types must be generated before CodeGenerator can reference them in extension receiver types.
- The irreversible decisions (opaque type vs AnyVal, file layout for opaque scope) must be made in Phase 1 before any generated code is written.
- Phases 1 and 2 carry no risk to existing pipeline output because `inlineClasses` defaults to `Nil` and `InlineClassGenerator` is a new step.
- Phase 3 is the only phase that modifies `CodeGenerator` — existing extension generation is gated by receiver type; inline class receivers currently fail verification and never reach CodeGenerator, so the new branch adds behavior without altering existing paths.
- `kotlin.Result` is explicitly deferred to Phase 4 because it receives special compiler treatment and is confirmed as a distinct case that will break a naive generalization of the Duration approach.

### Research Flags

Phases likely needing deeper research during planning:
- **Phase 3 (CodeGenerator call fix):** Scalameta backtick quoting behavior for `Term.Name("method-impl")` containing a hyphen is unverified — needs a targeted spike to confirm whether scalameta renders backticks automatically or requires string interpolation with `.parse[Term]`. The `unbox-impl()` vs `.rawValue` call path also needs a CompileTestHarness spike to confirm which compiles correctly.
- **Phase 2 (two-pass compilation):** Whether `CompileTestHarness` needs structural changes to compile wrapper type files before extension method files that reference them — depends on how the harness currently orders input files.

Phases with well-documented patterns (skip research-phase):
- **Phase 1 (detection and registry):** All APIs verified via Cellar against live classpath. `Attributes.isValue`, `getInlineClassUnderlyingType`, `JvmExtensionsKt.getSignature` — HIGH confidence, stable since Kotlin 1.5.
- **Phase 4 (scope expansion):** Once Phase 1-3 infrastructure exists, adding `Result<T>` follows the same scan/register/generate/call pattern. No new architectural patterns needed.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | All APIs verified via Cellar against project classpath; bytecode patterns confirmed via javap on kotlin-stdlib 2.1.20; zero new dependencies |
| Features | HIGH | Feature boundaries derived from direct bytecode inspection and source read of all 11 generator files; MVP scope is tight and well-constrained |
| Architecture | HIGH | Based on full source read of existing pipeline; component boundaries and data flow match established patterns in the codebase |
| Pitfalls | HIGH (bytecode), MEDIUM (metadata edge cases) | Bytecode behavior confirmed empirically; some metadata API edge cases (generic inline class type args, nullable inline class parameters) need implementation-time validation |

**Overall confidence:** HIGH

### Gaps to Address

- **Scalameta backtick quoting:** `Term.Name("isNegative-impl")` rendering — unknown whether scalameta auto-quotes or requires `s"...".parse[Term]`. Resolve with a spike in Phase 3 planning before implementing `CodeGenerator` changes.
- **Generic inline class type parameter threading:** `Result<T>` with `Object` underlying type — `kotlinTypeToJvm` mapping for generic type args needs validation. Deferred to Phase 4 planning.
- **Nullable inline class parameters:** `Duration?` is boxed (`kotlin.time.Duration` object, not `long`); TypeMapper nullable handling needs coordination with inline class registry. Flag for Phase 3 implementation.
- **CompileTestHarness ordering:** Whether wrapper types and extensions that reference them can be compiled in a single pass or require two passes. Resolve during Phase 2 implementation.
- **`DataClassGenerator` workaround removal timing:** The existing `!t.className.startsWith("kotlin/time")` filter should be removed once Duration has a proper wrapper type — needs a targeted test to confirm the workaround removal does not break data class extractor generation for classes with Duration-typed fields.

## Sources

### Primary (HIGH confidence)
- Cellar API inspection (`cellar get --module plugin kotlin.metadata.KmClass`) — `getInlineClassUnderlyingType`, `getInlineClassUnderlyingPropertyName`, `Attributes.isValue` confirmed present in `kotlin-metadata-jvm 2.1.20`
- `javap` on `kotlin-stdlib-2.1.20.jar` — confirmed Duration mangling patterns (`plus-LRDsOJo`, `unaryMinus-UwyO8pc`), receiver type is `long` not `Duration`
- `javap` on `kotlin-metadata-jvm` jar — confirmed `JvmExtensionsKt.getSignature(KmFunction): JvmMethodSignature`
- Full source read of all 11 files in `plugin/src/main/scala/kotlininterop/` — pipeline architecture confirmed
- [Scala AnyVal docs](https://docs.scala-lang.org/overviews/core/value-classes.html) — 7 restrictions, boxing in generic positions
- [Scala 3 opaque types](https://docs.scala-lang.org/scala3/book/types-opaque-types.html) — zero runtime overhead, full erasure
- [SIP-35 Opaque Types](https://docs.scala-lang.org/sips/opaque-types.html) — scope/opacity rules

### Secondary (MEDIUM confidence)
- [Kotlin Inline value classes documentation](https://kotlinlang.org/docs/inline-classes.html) — mangling format `name-<hashcode>`, changed in 1.4.30
- [Name Mangling in Kotlin — ncorti.com](https://ncorti.com/blog/name-mangling-in-kotlin) — confirmed hyphen in actual bytecode (verified against javap output)
- [KmClass API reference](https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata/-km-class/) — `isValue`, `inlineClassUnderlyingType`
- [KEEP inline classes proposal](https://github.com/Kotlin/KEEP/blob/master/proposals/inline-classes.md) — compiler behavior for special cases

---
*Research completed: 2026-04-10*
*Ready for roadmap: yes*
