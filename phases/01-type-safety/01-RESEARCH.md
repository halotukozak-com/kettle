# Phase 1: Type Safety - Research

**Researched:** 2026-04-08
**Domain:** Scala 3 code generation, Kotlin metadata, JVM type system, overload resolution
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- **Detection aggressiveness:** generate unless proven unsafe — only skip if dynamic checks detect a concrete problem
- Replace both `genericTypes` manual set (30+ entries) and `isLikelyGenericClass` heuristic (20+ entries) with **fully dynamic detection** using `hasUnboundTypeParams` as the primary check
- `problematicReceivers` blacklist: **investigate reducing it** — check if any of the 5 entries (kotlin/Array, UByteArray, UShortArray, UIntArray, ULongArray) can be made to work
- All detection improvements must work regardless of whether `allowedReceivers` whitelist is present
- Deprecated/new method overload pairs: **skip deprecated, keep new only** — if a method name has both variants, generate only the non-deprecated one
- Comparator parameter methods: **try to make them work** — attempt proper generation rather than blanket skip
- Skip reasons must be **categorized** (enum/sealed trait) — not free-text. Categories: `raw-generic`, `unbound-type-param`, `overload-conflict`, `lambda-inner-class`, etc.
- Build skip tracking infrastructure (SkipReason enum, collection) **in Phase 1** — Phase 2 (VALID-03) wires the reporting output
- Generated output **can change** as long as it compiles
- Correct skipping is **better than incorrect generation**
- **Update tests in Phase 1** that break due to type-safety changes
- All 526+ existing tests must pass at the end of Phase 1

### Claude's Discretion
- $-named Kotlin lambda/inner class handling — harden skip vs attempt simple cases
- Primitive array overload disambiguation approach (type-specific signatures vs dynamic skip)
- Boxing scope for primitive arrays (receiver only vs full positions)
- Skip reporting output format and verbosity level

### Deferred Ideas (OUT OF SCOPE)
- None — discussion stayed within phase scope
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| TYPE-01 | Generator detects raw generic receivers dynamically (no manual genericTypes set) | `hasUnboundTypeParams` already exists; need to replace `needsTypeArgs` + `genericTypes` + `isLikelyGenericClass` with it |
| TYPE-02 | Generator detects unbound type parameters in methods and properties | `hasUnboundTypeParams` / `hasUnboundTypeParamsInProp` already exist but some paths still use `genericTypes` set |
| TYPE-03 | Primitive type args in generic positions use boxed types (List[java.lang.Integer] not List[Int]) | `toScalaTypeBoxed` exists and works; currently only wired for `primitiveArrayReceivers` — needs wider application |
| TYPE-04 | Kotlin lambda/inner classes ($-named) never decompiled as constructors | `InlineDecompiler.generateConstructor` already skips `$`-containing classNames; may need hardening in edge cases |
| OVER-01 | Array methods with per-primitive overloads handled without compilation errors | Currently blanket-skipped for 6 method names; need approach that is more surgical or covers more cases |
| OVER-02 | Comparator param methods either work or are cleanly skipped | Currently blanket-skipped via `!ext.parameters.exists(_.paramType.className == "java/util/Comparator")` — decision says try to make work |
| OVER-03 | Deprecated/new method overload pairs don't cause ambiguity | No current handling; need to detect `@Deprecated` via Kotlin metadata annotations |
</phase_requirements>

## Summary

Phase 1 is a targeted refactor of the `CodeGenerator` and `TypeMapper` filtering pipeline to replace manual static lists with dynamic, evidence-based detection. The codebase is Scala 3 with scalameta for AST construction, Kotlin `kotlin-metadata-jvm` for reading function signatures from `.class` files, and ASM for bytecode inspection. All 526 integration tests live in the `example` module and exercise actual generated Scala code.

The key insight is that most infrastructure already exists as prototypes. `hasUnboundTypeParams` is the primary detection primitive and it is already wired into `generateFilesFull` — it just needs to fully replace the static `genericTypes` set and `isLikelyGenericClass` heuristic that still gate the `needsTypeArgs` and `isInternalOrUnsupported` checks. Similarly, `toScalaTypeBoxed` works correctly but is only applied when the receiver is in `primitiveArrayReceivers` — extending its scope is a wiring change, not a new algorithm.

The two genuinely new pieces are: (1) a `SkipReason` enum/sealed trait to replace the ad-hoc boolean filter chain, and (2) deprecated-function detection via `JvmExtensionsKt.getAnnotations(fn)` on `KmFunction` objects in `MetadataReader`.

**Primary recommendation:** Extend the existing dynamic primitives (`hasUnboundTypeParams`, `toScalaTypeBoxed`) to cover all paths, add `SkipReason` categorization as a parallel concern, detect deprecated overloads in `MetadataReader` and surface them as a flag on `KotlinExtensionFunction`, then reassess the `problematicReceivers` and `genericTypes` static lists item by item.

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| scala-meta (`org.scalameta:scalameta`) | 4.15.2 (in build.sbt) | AST construction for generated Scala code | Already used throughout `CodeGenerator` |
| `kotlin-metadata-jvm` | 2.1.20 (matches kotlin version) | Read `@Metadata` from Kotlin .class files | Only supported library for parsing Kotlin metadata |
| ASM (`org.ow2.asm:asm`) | 9.7.1 (in build.sbt) | Bytecode inspection in `BytecodeVerifier` / `InlineDecompiler` | Standard JVM bytecode library |
| munit (`org.scalameta:munit`) | 1.0.3 (in build.sbt) | Test framework | Already used for all tests |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| kotlin-stdlib (test) | 2.1.20 | Real jar for integration test validation | Tests that exercise actual generated extensions |

**No new dependencies needed for Phase 1.** All work happens within existing library APIs.

## Architecture Patterns

### Existing Pipeline Structure
```
GeneratorMain
  ├── MetadataReader.scanJarFull()   → ScanResult (functions, properties, topLevelFunctions)
  ├── BytecodeVerifier.verify()      → List[KotlinExtensionFunction]  (JVM verification)
  ├── InlineDecompiler.decompileJar() → Map[(class,name,count), BodyPattern]
  └── CodeGenerator.generateFilesFull() → Map[String, String]
        ├── filter chain (chained .filter() calls)
        └── renderPackageFile() per package
              └── buildExtensionBlock() per receiver type
```

### Pattern 1: Filter Chain Extension (for new skip checks)
**What:** New detection logic slots into the existing chained `.filter()` block in `generateFilesFull` (lines 120-144 of CodeGenerator.scala).
**When to use:** For any new skip check — raw generic detection, Comparator generation, deprecated skip.
**Example:**
```scala
// Existing pattern in generateFilesFull — add new .filter() at the end of the chain
val filtered = extensions
  .filter(ext => !objectMethods.contains(ext.name))
  .filter(ext => !isInternalOrUnsupported(ext))
  // ... existing filters ...
  .filter(ext => !hasUnboundTypeParams(ext))
  // New Phase 1 filters slot here:
  .filter(ext => !isDeprecatedWithNonDeprecatedAlternative(ext, extensions))
```

### Pattern 2: SkipReason Tracking (new infrastructure)
**What:** Replace the boolean filter chain with a tracking layer that collects skip reasons.
**When to use:** Phase 1 builds the enum and collection; Phase 2 wires reporting output.
**Design:**
```scala
enum SkipReason:
  case RawGeneric(receiverClass: String)
  case UnboundTypeParam(paramName: String)
  case LambdaInnerClass(className: String)
  case OverloadConflict(methodName: String)
  case DeprecatedOverload(methodName: String, replacedBy: String)
  case ComparatorParam(methodName: String)
  case BoxingMismatch(detail: String)

// Collect skips alongside the filter chain
val skippedMethods = mutable.ListBuffer[(KotlinExtensionFunction, SkipReason)]()
```
**Key insight:** The filter chain becomes a `filterWithTracking` that both filters and records reasons. This is purely additive — it doesn't change what gets filtered, just records why.

### Pattern 3: Deprecated Detection in MetadataReader
**What:** Read `@Deprecated` annotations from `KmFunction` in `MetadataReader.extractFromPackage`.
**When to use:** TYPE-03/OVER-03 — detecting deprecated overloads.
**Kotlin metadata API:** `JvmExtensionsKt.getAnnotations(fn)` returns `List<KmAnnotation>`. Each `KmAnnotation` has `getClassName()` returning the annotation class name. Deprecated functions have annotation `kotlin/Deprecated`.
**Required change:** Add `isDeprecated: Boolean = false` to `KotlinExtensionFunction` model, populate in `MetadataReader`.
```scala
// In MetadataReader.extractFromPackage, when building KotlinExtensionFunction:
val isDeprecated = try
  JvmExtensionsKt.getAnnotations(fn).asScala
    .exists(_.getClassName == "kotlin/Deprecated")
catch case _: Exception => false
// Add to KotlinExtensionFunction(..., isDeprecated = isDeprecated)
```

### Pattern 4: Boxed Type Application (TYPE-03)
**What:** `TypeMapper.toScalaTypeBoxed` already boxes primitives in generic positions. It is currently selected only when `primitiveArrayReceivers.contains(fn.receiverType.className)` (CodeGenerator.scala line 316).
**When to use:** Any time the actual JVM signature would use a boxed type — primarily methods on generic collection types where the type argument is primitive.
**Investigation needed:** Verify whether `toScalaTypeBoxed` should be applied to ALL generic-receiver methods or only to specific positions. The current `needsBoxing` flag approach (one flag for the whole method) may be correct — the question is whether to expand which receivers trigger it. Research the `Comparator.compare` signature: JVM takes `Object Object`, so `toScalaTypeBoxed` is exactly what's needed there.

### Pattern 5: Dynamic Generic Detection (TYPE-01/TYPE-02)
**What:** Replace the dual-check `needsTypeArgs` (which uses both `genericTypes` set AND `isLikelyGenericClass` heuristic) with the already-existing `hasUnboundTypeParams`.
**When to use:** As the primary raw-generic filter.
**Current flow:**
```
needsTypeArgs(t) = genericTypes.contains(t.className) && t.arguments.isEmpty
                 || isKnownGenericJavaType(t.className) && t.arguments.isEmpty
                 || t.arguments.isEmpty && isLikelyGenericClass(t.className)
```
**Target flow:**
```
// For receiver: if no type args AND the function references unbound type params → skip
hasUnboundTypeParams(ext) already captures this correctly
```
**Key nuance:** `genericTypes` also guards `isInternalOrUnsupported` (line 647) — the part checking if a *parameter* type is a raw generic. That check needs its own dynamic replacement (extend `hasUnboundTypeParams` to cover parameter positions or check inline).

### Anti-Patterns to Avoid
- **Expanding static sets:** Adding more entries to `genericTypes`, `isLikelyGenericClass`, or `problematicReceivers` — these don't scale and are exactly what we're replacing.
- **Changing `toScalaTypeBoxed` recursion behavior:** The existing boxed mapper correctly recurses; don't flatten it.
- **Assuming `$`-check is sufficient for TYPE-04:** The `$` check in `hasOperatorName` skips functions *whose name* contains `$`. TYPE-04 is about constructors generated for types *whose class name* contains `$`. These are two separate guards.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Kotlin annotation reading | Custom bytecode scanner | `JvmExtensionsKt.getAnnotations(fn)` from `kotlin-metadata-jvm` | Already resolves annotation class names from Kotlin metadata; ASM cannot see Kotlin-specific annotations reliably |
| Type parameter tracking | New data structures | Existing `__TP__` prefix convention in `KotlinType.className` | MetadataReader already maps type parameter references to `__TP__<name>` strings; all detection code uses this convention |
| AST validation | Parse-and-check harness | scalameta `src.parse[Stat]` with `Parsed.Success` match (already in `buildExtensionGroupSyntax`) | Already used for round-trip validation; extend rather than replace |
| Deprecated detection | Bytecode scanning for `@Deprecated` | Kotlin metadata `getAnnotations(fn)` | Kotlin's `@Deprecated` is a Kotlin-specific annotation read from metadata, not bytecode |

**Key insight:** The Kotlin metadata API (`kotlin-metadata-jvm`) is the authoritative source for all Kotlin-level type information including deprecation, annotations, and type parameter binding. ASM/bytecode is for JVM-level verification only.

## Common Pitfalls

### Pitfall 1: Replacing `genericTypes` in `isInternalOrUnsupported` Breaks Parameter Checks
**What goes wrong:** `isInternalOrUnsupported` uses `genericTypes` to also check *parameter* types (line 647: `ext.parameters.exists(p => genericTypes.contains(p.paramType.className) && p.paramType.arguments.isEmpty)`). If `genericTypes` is removed, this check disappears.
**Why it happens:** The set serves double duty — receiver AND parameter type detection.
**How to avoid:** When removing `genericTypes`, separately handle the parameter-type raw-generic check. `hasUnboundTypeParams` already handles return type and parameter type refs; verify it covers the case where a parameter itself is a raw generic (e.g., `(list: java.util.List)` without type args).
**Warning signs:** Methods with raw-generic parameters (no type args) start appearing in generated output and fail to compile.

### Pitfall 2: `toScalaTypeBoxed` Scope is Receiver-Wide, Not Position-Specific
**What goes wrong:** The current `needsBoxing` flag applies `toScalaTypeBoxed` to the entire method (all params AND return type), not just type-argument positions. Applying it too broadly boxes the receiver itself, which is wrong.
**Why it happens:** `TypeMapper.toScalaTypeBoxed` boxes at type-argument level (`mapTypeArgBoxed`), not at top-level. The top-level call stays unboxed even with `toScalaTypeBoxed` because boxedType only fires when inside `mapTypeArgBoxed`. So the architecture is correct — but the `needsBoxing` flag scope must be understood before extending it.
**How to avoid:** Test any new application of `toScalaTypeBoxed` with a primitive receiver type (`kotlin/IntArray`) to confirm the receiver itself is not accidentally boxed to `java.lang.Integer`.
**Warning signs:** `Array[java.lang.Integer]` instead of `Array[Int]` as a receiver type in generated code.

### Pitfall 3: Deprecated Detection via `getAnnotations` Requires JVM Extension Access
**What goes wrong:** `KmFunction.getAnnotations()` doesn't exist as a direct method — annotations are accessed via `JvmExtensionsKt.getAnnotations(fn)`. Calling the wrong API returns empty or throws.
**Why it happens:** Kotlin metadata has Kotlin-level and JVM-level extension points. Annotations are in the JVM extension.
**How to avoid:** Use the pattern already established in `InlineDecompiler` (line ~224): `JvmExtensionsKt.getAnnotations(t).asScala.exists(...)`. Apply same pattern to `KmFunction` in `MetadataReader`.
**Warning signs:** Zero deprecated functions detected even when kotlin-stdlib has many `@Deprecated` functions.

### Pitfall 4: `dedup` Uses Name+ParamTypes Key — Deprecated Pair May Have Identical Keys
**What goes wrong:** The `dedup` function in `CodeGenerator` deduplicates by `fn.name + "(" + fn.parameters.map(_.paramType.className).mkString(",") + ")"`. A deprecated function and its replacement may have the same name and param types (differing only in return type or receiver), and one would be dropped non-deterministically.
**Why it happens:** `dedup` is order-dependent; whichever comes first wins.
**How to avoid:** Filter deprecated functions *before* dedup, at the filter chain stage. Once `isDeprecated` is on the model, add `.filter(ext => !shouldSkipAsDeprecated(ext, extensions))` before the dedup step.
**Warning signs:** Sometimes the deprecated overload is kept, sometimes not, depending on scan order.

### Pitfall 5: `$`-Named Classes Reach the Generator as Constructor Targets
**What goes wrong:** InlineDecompiler already skips `$`-named constructor targets (line 118). However, MetadataReader may emit `KotlinExtensionFunction` records where `containingClass` contains `$` (e.g., a lambda class that has extension functions). These don't fail on the constructor path but may generate unusable code.
**Why it happens:** `$`-named containing classes are Kotlin lambda/anonymous inner class implementations — they're not accessible from Scala.
**How to avoid:** Filter `containingClass.contains("$")` in the main filter chain (add to `isInternalOrUnsupported` or as a separate filter). This is the TYPE-04 hardening.
**Warning signs:** Generated code references a type like `StringsKt$trimIndent$1` in a static call target.

### Pitfall 6: Scala 3 Compiler ICE on Some Generated Patterns
**What goes wrong:** Certain generated patterns (documented in STATE.md) cause the Scala 3 compiler to crash (ICE — internal compiler error), not just emit an error. This is distinct from a compilation failure.
**Why it happens:** Scala 3 compiler has known ICE triggers in extension method resolution with complex type bounds.
**How to avoid:** The compile-test safety net (Phase 2) is the intended mitigation. For Phase 1: when adding new generated patterns (e.g., Comparator methods), test against actual compilation before merging.
**Warning signs:** `scalac` exits with a stack trace rather than an error message, causing the build to hang or produce an uninformative failure.

## Code Examples

Verified patterns from the existing codebase:

### Detecting Unbound Type Parameters (TYPE-01/TYPE-02)
```scala
// Source: plugin/src/main/scala/kotlininterop/CodeGenerator.scala:706
private def hasUnboundTypeParams(ext: KotlinExtensionFunction): Boolean =
  val methodTpNames = ext.typeParameters.map(_.name).toSet
  val receiverTpNames = ext.receiverType.arguments.flatMap(_.argType).collect {
    case t if t.className.startsWith("__TP__") => t.className.stripPrefix("__TP__")
  }.toSet
  val boundNames = methodTpNames ++ receiverTpNames
  def collectTpRefs(t: KotlinType): Set[String] =
    val self = if t.className.startsWith("__TP__") then Set(t.className.stripPrefix("__TP__")) else Set.empty
    self ++ t.arguments.flatMap(_.argType.toList.flatMap(collectTpRefs))
  val allRefs = collectTpRefs(ext.returnType) ++ ext.parameters.flatMap(p => collectTpRefs(p.paramType))
  (allRefs -- boundNames).nonEmpty
```

### Boxed Type Mapping (TYPE-03)
```scala
// Source: plugin/src/main/scala/kotlininterop/TypeMapper.scala:44
// toScalaTypeBoxed boxes primitives in type-argument positions:
//   List[kotlin/Int] → java.util.List[java.lang.Integer]
//   Array[kotlin/Boolean] → Array[java.lang.Boolean]  (type arg boxed, not receiver)
// Selection in CodeGenerator.scala:316:
val needsBoxing = primitiveArrayReceivers.contains(fn.receiverType.className)
val typeMapper: KotlinType => scala.meta.Type =
  if needsBoxing then TypeMapper.toScalaTypeBoxed else TypeMapper.toScalaType
```

### Annotation Reading for Deprecated Detection (OVER-03)
```scala
// Source: plugin/src/main/scala/kotlininterop/InlineDecompiler.scala:224
// Established pattern for reading KmAnnotations via JVM extension:
val isExtFun = try
  JvmExtensionsKt.getAnnotations(t).asScala
    .exists(_.getClassName == "kotlin/ExtensionFunctionType")
catch case _: Exception => false

// Apply same pattern to KmFunction for deprecated detection (in MetadataReader):
val isDeprecated = try
  JvmExtensionsKt.getAnnotations(fn).asScala
    .exists(_.getClassName == "kotlin/Deprecated")
catch case _: Exception => false
```

### $-Named Class Skip (TYPE-04)
```scala
// Source: plugin/src/main/scala/kotlininterop/InlineDecompiler.scala:117-118
// Already in InlineDecompiler.generateConstructor:
if className.contains("$") then return None

// CodeGenerator.scala:743 — already skips functions whose NAME contains $:
name.startsWith("set-") || name.contains("$")

// TYPE-04 hardening: also skip functions whose CONTAINING CLASS contains $
// Add to isInternalOrUnsupported or the filter chain:
ext.containingClass.contains("$")
```

### SkipReason Infrastructure Pattern
```scala
// New: add to Model.scala or a new SkipReason.scala
enum SkipReason:
  case RawGeneric(receiverClass: String)
  case UnboundTypeParam(methodName: String)
  case LambdaInnerClass(containingClass: String)
  case OverloadConflict(methodName: String)
  case DeprecatedOverload(methodName: String)
  case ComparatorParam(methodName: String)
  case PrimitiveArrayAmbiguity(methodName: String)
  case BoxingMismatch(detail: String)

// In CodeGenerator or GeneratorMain, collect alongside filtering:
// (The actual reporting output is Phase 2's concern)
```

## State of the Art

| Old Approach | Current Approach | Target (Phase 1) |
|--------------|------------------|------------------|
| Manual `genericTypes` set (30+ entries) | Used in `needsTypeArgs` and `isInternalOrUnsupported` | Replace with `hasUnboundTypeParams` dynamic check |
| `isLikelyGenericClass` heuristic (20+ entries) | Used in `needsTypeArgs` | Eliminate; `hasUnboundTypeParams` covers it |
| Blanket `Comparator` skip | Skip all methods with `Comparator` params | Try generation; skip only if ambiguity detected |
| Blanket primitive array method skip (6 names) | Hard-coded in filter chain | Investigate surgical disambiguation |
| No skip tracking | Boolean filters with no reason | `SkipReason` enum, collected but not yet reported |
| No deprecated detection | Dedup may keep deprecated | `isDeprecated` flag in model, skip deprecated when non-deprecated exists |

**Deprecated/outdated:**
- `genericTypes` set: replace with dynamic detection
- `isLikelyGenericClass` set: replace with dynamic detection
- Free-form boolean filter chain without tracking: replace with tracked filter that records `SkipReason`

## Open Questions

1. **Can kotlin/Array, UByteArray, UShortArray, UIntArray, ULongArray be removed from `problematicReceivers`?**
   - What we know: These are kept because `boxed Array[T]` conflicts with Scala's stdlib Array extensions; unsigned arrays have no Scala equivalent
   - What's unclear: Whether specific methods on these receivers could be generated with `toScalaTypeBoxed` without causing conflicts
   - Recommendation: Investigate `kotlin/Array` separately from the unsigned arrays. Unsigned arrays (UByteArray etc.) are almost certainly still broken — no JVM primitive backing. `kotlin/Array` may be resolvable for non-conflicting methods.

2. **Comparator parameter methods — what is the actual compilation failure?**
   - What we know: Currently blanket-skipped. Decision says "try to make them work."
   - What's unclear: Whether the failure is in the generated Scala type `java.util.Comparator[T]` with primitive `T`, or in overload resolution at the call site
   - Recommendation: Remove the blanket skip on one test case first; observe the actual compilation error before choosing the fix approach. The `needsBoxing` mechanism may solve it.

3. **Primitive array overload disambiguation — type-specific or dynamic skip?**
   - What we know: `find`, `findLast`, `max`, `min`, `maxOrNull`, `minOrNull` are per-type (one overload per primitive array type). Currently all skipped.
   - What's unclear: Whether the BytecodeVerifier's existing ambiguity check (`!ambiguous` in `verify()`) would already filter the problematic ones if the blanket skip were removed
   - Recommendation: Remove the blanket skip and run BytecodeVerifier against the actual overloads. The verifier's ambiguity detection may handle it automatically.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | munit 1.0.3 |
| Config file | `build.sbt` — `testFrameworks += new TestFramework("munit.Framework")` |
| Quick run command | `sbt plugin/test` |
| Full suite command | `sbt test` (includes `example/test` which requires generated code via `generateKotlinExtensions`) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| TYPE-01 | Raw generic receivers skipped dynamically | unit | `sbt "plugin/testOnly *CodeGeneratorTest"` | Yes |
| TYPE-02 | Unbound type params in methods/props skipped | unit | `sbt "plugin/testOnly *CodeGeneratorTest"` | Yes |
| TYPE-03 | Primitive type args boxed in generic positions | unit | `sbt "plugin/testOnly *TypeMapperTest"` | Yes |
| TYPE-04 | $-named classes never decompiled as constructors | unit | `sbt "plugin/testOnly *CodeGeneratorTest"` | Partial (needs new test) |
| OVER-01 | Primitive array overloads: no ambiguity | integration | `sbt "example/test"` | Yes (KotlinCollectionExtensions*) |
| OVER-02 | Comparator methods work or skip cleanly | integration | `sbt "example/test"` | Yes (KotlinCollectionsSortingTest) |
| OVER-03 | Deprecated overload pairs don't cause ambiguity | unit | `sbt "plugin/testOnly *CodeGeneratorTest"` | No (new test needed) |

### Sampling Rate
- **Per task commit:** `sbt plugin/test` (fast unit tests, ~40 tests)
- **Per wave merge:** `sbt test` (full suite including 526 integration tests)
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — needs test for TYPE-04 ($-named class constructor skip hardening)
- [ ] `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — needs test for OVER-03 (deprecated overload detection)
- [ ] `plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala` — needs test asserting `isDeprecated = true` for known deprecated function in stdlib

## Sources

### Primary (HIGH confidence)
- Direct code reading of `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — full filter chain, `hasUnboundTypeParams`, `isInternalOrUnsupported`, `needsTypeArgs`, `genericTypes`, `isLikelyGenericClass`, `needsBoxing` flag
- Direct code reading of `plugin/src/main/scala/kotlininterop/TypeMapper.scala` — `toScalaType`, `toScalaTypeBoxed`, `mapTypeArgBoxed`
- Direct code reading of `plugin/src/main/scala/kotlininterop/InlineDecompiler.scala` — `$`-class skip in `generateConstructor`, annotation reading pattern with `JvmExtensionsKt`
- Direct code reading of `plugin/src/main/scala/kotlininterop/MetadataReader.scala` — how `KmFunction` is read, `JvmExtensionsKt.getAnnotations` pattern
- Direct code reading of `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` — overload ambiguity detection logic, `isBoxedMatch`
- `build.sbt` — exact dependency versions (munit 1.0.3, kotlin-metadata-jvm 2.1.20, ASM 9.7.1, scalameta 4.15.2)
- Cellar API lookups: `kotlin.metadata.Attributes` companion members (confirmed: `isInline`, `isOperator`, `getVisibility`, `isReified` — but no `isDeprecated` flag directly; annotations path confirmed via `getAnnotations`)
- Cellar API lookup: `kotlin.metadata.KmFunction` members — no `isDeprecated` flag; annotations accessed via `JvmExtensionsKt`
- Test count: 40 unit tests in `plugin/`, 526 integration tests in `example/` (confirmed via grep)

### Secondary (MEDIUM confidence)
- `.planning/phases/01-type-safety/01-CONTEXT.md` — locked decisions, established patterns, integration points
- `.planning/REQUIREMENTS.md` — requirement definitions
- `STATE.md` — Scala 3 compiler ICE documented as known concern

### Tertiary (LOW confidence)
- None

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — all versions read directly from build.sbt
- Architecture: HIGH — read directly from production source files
- Pitfalls: HIGH — derived from direct code analysis; one pitfall (compiler ICE) from project documentation
- Deprecated detection via `getAnnotations`: HIGH — pattern verified in existing `InlineDecompiler.scala` code using same API

**Research date:** 2026-04-08
**Valid until:** 2026-06-08 (stable library versions; Kotlin metadata API stable for 2.x cycle)
