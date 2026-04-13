# Feature Research

**Domain:** Kotlin-to-Scala code generator — skip reason elimination (v2.1)
**Researched:** 2026-04-13
**Confidence:** HIGH — all skip counts measured by running the actual pipeline against the four production jars

## Skip Count Baseline (Measured 2026-04-13)

Total skips across all four jars before v2.1 work:

| Jar | Total Skips | Functions Scanned |
|-----|-------------|-------------------|
| kotlin-stdlib | 1,540 | 4,747 |
| arrow-core | 186 | 334 |
| kotlinx-datetime | 16 | 90 |
| kotlinx-io | 2 | 80 |
| **TOTAL** | **1,744** | **5,251** |

### Skip counts by category (kotlin-stdlib, arrow-core combined — dominant jars)

| Category | kotlin-stdlib | arrow-core | kotlinx-datetime | kotlinx-io | **Total** |
|----------|--------------|------------|-----------------|------------|-----------|
| UnboundTypeParam | 1,014 | 124 | 3 | 2 | **1,143** |
| InlineClassMangledMethod | 208 | 30 | 0 | 0 | **238** |
| ComparatorParam | 40 | 0 | 0 | 0 | **40** |
| NullableReceiver | 41 | 1 | 0 | 0 | **42** |
| OperatorName | 72 | 5 | 0 | 0 | **77** |
| MissingFacadeMethod | 46 | 0 | 0 | 0 | **46** |
| ObjectMethod | 39 | 9 | 0 | 0 | **48** |
| InternalOrUnsupported | 38 | 12 | 0 | 0 | **50** |
| DeprecatedOverload | 28 | 0 | 13 | 0 | **41** |
| MissingFacadeClass | 8 | 0 | 0 | 0 | **8** |
| BoxingMismatch | 4 | 0 | 0 | 0 | **4** |
| NothingType | 0 | 5 | 0 | 0 | **5** |
| LambdaInnerClass | 2 | 0 | 0 | 0 | **2** |

**Inherent skips (accepted, stay as-is):** UnboundTypeParam (1,143) + ObjectMethod (48) + InternalOrUnsupported (50) + NothingType (5) + LambdaInnerClass (2) + CompileTestFailure (runtime) = ~1,248 non-addressable

**Avoidable skips (v2.1 targets):** ~496 across 8 categories

---

## Feature Landscape

### Table Stakes (Must-Have to Claim "Skip Reasons to Zero")

These are the features that must be delivered to legitimately claim all avoidable skips are eliminated. Without them, the milestone is not met.

#### 1. DeprecatedOverload Generation

**What it covers:** 41 skips total (28 stdlib, 13 kotlinx-datetime).
Method names skipped: `min` (6), `max` (6), `minBy` (4), `maxBy` (4), `append` (4), `maxWith` (2), `minWith` (2) in stdlib; `minus` (13 overloads) in kotlinx-datetime.

**Current behavior:** A method is skipped when `isDeprecated == true` AND a non-deprecated alternative with the same name+receiver exists.

**Conversion technique:** Remove the skip; generate the method normally and attach `@deprecated("Use X instead", since = "Kotlin 1.7")`. The `isDeprecated` flag is already populated by MetadataReader via ASM `Lkotlin/Deprecated;` annotation. The Kotlin `@Deprecated` annotation carries a `message` field (accessible via ASM AnnotationNode) and a `replaceWith.expression` field. Use those to fill the Scala `@deprecated` message. Fallback: generic message if Kotlin deprecation metadata lacks detail.

**Infrastructure required:** Read Kotlin `@Deprecated.message` and optionally `@Deprecated.replaceWith.expression` from ASM AnnotationNode in MetadataReader; pass them to the model; emit `@deprecated` annotation in CodeGenerator via scalameta.

**Complexity:** MODERATE. Model change (KotlinExtensionFunction gains `deprecationMessage: Option[String]`), MetadataReader reads annotation value, CodeGenerator emits `@deprecated`. Filter logic changes from "skip if deprecated + alternative exists" to "always generate, annotate if deprecated."

#### 2. NullableReceiver No-Arg Generation

**What it covers:** 42 skips total (41 stdlib, 1 arrow-core).
Receiver types affected: Array (6), plus CharArray, LongArray, Map, UByteArray, ByteArray, String, ShortArray, FloatArray, DoubleArray, BooleanArray, Collection, IntArray, CharSequence, ULongArray, UIntArray, UShortArray (2 each), Set, Sequence, List (1 each).
Example methods: `orEmpty`, `isNullOrEmpty`, `contentDeepHashCode`, `contentDeepToString`, `contentHashCode`.

**Current behavior:** Skip when `ext.receiverType.isNullable && ext.parameters.isEmpty`.

**Conversion technique:** For nullable-receiver no-arg methods, generate the extension with a nullable receiver type. In Scala 3 with explicit nulls, the receiver type becomes `ReceiverType | Null`. The body either handles null via a conditional (`if self == null then ...`) or delegates to the static JVM method which already handles null (Kotlin's null-safe extension functions check null at the JVM level — the static method accepts the null reference). The simpler approach: change the Scala receiver type to `ReceiverType | Null` and delegate to the same static method, relying on the JVM method's own null handling.

**New ScalaBuiltinShadow skip reason needed:** Some nullable-receiver methods (like `Int?.toInt()` or similarly named methods) would collide with Scala built-in methods after this change. Introduce `SkipReason.ScalaBuiltinShadow(methodName: String)` to guard these cases.

**Infrastructure required:** TypeMapper needs to generate `Type | Null` receiver types; CodeGenerator must emit nullable-receiver extension blocks without the existing null-receiver guard; ScalaBuiltinShadow check needed to exclude methods that would collide with built-ins on the receiver type.

**Complexity:** MODERATE. The explicit-nulls flag is already enabled. The main work is: (a) generating `ReceiverType | Null` receiver in extension block, (b) identifying which methods would conflict with Scala built-ins (filter those to ScalaBuiltinShadow instead), (c) compile-test will catch any remaining cases.

#### 3. OperatorName Generation

**What it covers:** 77 skips total (72 stdlib, 5 arrow-core).
Current `hasOperatorName` filter matches: `component*` (72 in stdlib), `get-*` (0 currently), `set-*` (0 currently), names containing `$` (0 currently). Arrow-core has 5 `get-impl`/`set-impl` operators.
Component receivers: UShortArray, IntArray, LongArray, Array, UByteArray, ULongArray, ByteArray, ShortArray, FloatArray, DoubleArray — 5 each plus more.

**Current behavior:** Skip when name starts with `component`, `get-`, or `set-`, or contains `$`.

**Conversion technique — component decompositions:** The `componentN()` Kotlin destructuring operators map directly to Scala destructuring via `def componentN(): T`. They can be generated as normal extension methods — the names are valid Scala identifiers. No operator symbol alias is needed since Scala destructuring uses `componentN` names directly. The only concern is collision with any pre-existing `componentN` member on the receiver.

**Conversion technique — get-/set- with dash:** These are actually inline-class-mangled names (the dash indicates JVM name mangling), not Kotlin operator names. The `get-*` and `set-*` patterns in the filter are never triggered today (0 matches in stdlib). These patterns may be dead code or forward-defense — needs review.

**Conversion technique — dollar names:** None triggered today in stdlib (0 matches). The filter is defensive.

**Net result:** OperatorName skip is almost entirely `component*` methods. Converting: remove `component*` from `hasOperatorName`, generate them normally. The generated methods would look like `def component1(): T = ReceiverKt.component1(self)`. Scala's pattern matching/destructuring automatically uses `componentN` methods. These are safe to generate — no operator symbol ambiguity, no Scala keyword collision.

**Infrastructure required:** Remove or narrow `hasOperatorName` predicate. No new infrastructure needed — component methods have valid static delegates already.

**Complexity:** LOW. The filter removal is the only change. Verify with compile-test (already in place).

#### 4. InlineClassMangledMethod Generation

**What it covers:** 238 skips total (208 stdlib, 30 arrow-core).
Distribution: UInt (46), ULong (46), UShort (44), UByte (44), Duration (10), TimeSource.Monotonic.ValueTimeMark (6), ULongArray/UShortArray/UByteArray/UIntArray (3 each).
Example methods: `compareTo-7apg3OU`, `plus-7apg3OU`, `minus-7apg3OU` — these are arithmetic/comparison operators on unsigned types with mangled JVM names indicating the overloaded operand type.

**Current behavior:** Skip when `ext.name.contains("-") && !ext.name.endsWith("-impl") && ext.containingClass == ext.receiverType.className`.

**Why mangled:** Kotlin inline classes that have operators like `operator fun plus(other: UInt): UInt` emit JVM methods with name-mangled suffixes (`plus-7apg3OU`) to avoid overload collisions with non-inline types. The suffix encodes the type of the other parameter.

**Conversion technique:** The existing relay/wrapper pattern for conflicting inline classes (Duration, UInt, etc.) already uses reflection proxies in wrapper files. The mangled methods can be accessed via reflection the same way — `declaredMethod(mangledName)`. The approach: in `WrapperGenerator`, when generating the proxy companion for an inline class, also add proxy methods for the mangled operator methods, using the un-mangled base name (e.g., `plus`, `minus`, `compareTo`) but dispatching to the mangled JVM method via reflection. The CodeGenerator then generates extension methods with the clean name (or Scala operator alias like `+`, `-`) that delegate to the proxy.

**Key challenge:** The mangled suffix encodes parameter types. For `plus-7apg3OU` where `7apg3OU` encodes `UInt`, the proxy must call the right overload. Since unsigned types are used with a closed set of operators (`plus`, `minus`, `times`, `div`, `rem`, `compareTo`, `and`, `or`, `xor`, `shl`, `shr`, `ushr`, `floorDiv`, `mod`), the overloads are enumerable.

**New ScalaBuiltinShadow needed here too:** `UInt.toInt`, `ULong.toLong`, `UByte.toInt`, `UShort.toInt` etc. would collide with Scala built-in `AnyVal` methods. These should become `ScalaBuiltinShadow` skips, not generated methods.

**Infrastructure required:** WrapperGenerator extended to add mangled operator proxies; CodeGenerator's `InlineClassMangledMethod` filter replaced with generation logic; BytecodeVerifier updated to recognize mangled names; ScalaBuiltinShadow SkipReason added.

**Complexity:** HARD. The mangled names require reflection-based dispatch (already proven for `-impl` methods). The proxy generation is similar to existing `-impl` proxies but requires decoding which operator/overload each mangled name represents. The suffix decoding or enumeration approach needs design. Approximately 238 skips eliminable but requires careful per-class analysis.

#### 5. BoxingMismatch Root Cause Fix

**What it covers:** 4 skips total (all stdlib).
Affected methods: `rangeTo` on `Double` (returns `ClosedFloatingPointRange`), `rangeUntil` on `Double` (returns `OpenEndRange`), `rangeTo` on `Float`, `rangeUntil` on `Float`.

**Current behavior:** `hasReturnTypeBoxingIssue` returns true for `ClosedFloatingPointRange` and `OpenEndRange` with primitive type args.

**Why it fails:** `ClosedFloatingPointRange<Double>` at JVM level uses boxed `Double` (java.lang.Double), but the Scala code generator uses unboxed `Double`. The generated return type `ClosedFloatingPointRange[Double]` doesn't match the JVM method's `ClosedFloatingPointRange<java.lang.Double>`.

**Conversion technique:** Apply the same `needsBoxing` / `toScalaTypeBoxed` logic that already handles `List<Int>` → `java.util.List[java.lang.Integer]`. Add `ClosedFloatingPointRange` and `OpenEndRange` to `javaGenericContainers` set. This will cause the return type to be rendered as `ClosedFloatingPointRange[java.lang.Double]` instead of `ClosedFloatingPointRange[Double]`, matching the JVM type.

**Infrastructure required:** Add two class names to `javaGenericContainers` in CodeGenerator. No structural changes.

**Complexity:** LOW. One-line set addition. Compile-test validates the fix automatically.

#### 6. MissingFacadeMethod and MissingFacadeClass Closure

**What it covers:** 54 skips total (46 MissingFacadeMethod + 8 MissingFacadeClass).

**MissingFacadeMethod breakdown (46 total):**
- `ArraysKt___ArraysJvmKt.max` (10 overloads) — deprecated in Kotlin 1.7, facade removed
- `ArraysKt___ArraysJvmKt.min` (10 overloads) — deprecated in Kotlin 1.7, facade removed
- `ArraysKt___ArraysKt.find` (9 overloads) — JVM name is `firstOrNull` with predicate
- `ArraysKt___ArraysKt.findLast` (9 overloads) — JVM name is `lastOrNull` with predicate
- `CollectionsKt___CollectionsJvmKt.maxWith` (1) — use `maxWithOrNull` instead
- `CollectionsKt___CollectionsJvmKt.minWith` (1) — use `minWithOrNull` instead
- `SequencesKt___SequencesJvmKt.maxWith` (1) — use `maxWithOrNull`
- `SequencesKt___SequencesJvmKt.minWith` (1) — use `minWithOrNull`
- `ByteStreamsKt.inputStream` (2) — inline, no JVM static
- `StringsKt___StringsKt.zip` (1) — JVM requires Function2 arg
- `StringsKt___StringsKt.zipWithNext` (1) — JVM requires Function2 arg

**MissingFacadeClass breakdown (8 total):** All are `StringsKt__StringsJvmKt` / `StringsKt___StringsJvmKt` class entries — `elementAt`, `toSortedSet`, `max`, `maxWith`, `min`, `minWith`, `sumOf` (8 methods in JVM-only facade).

**Conversion technique — deprecated-removed methods (max/min on Arrays):** These were replaced by `maxOrNull`/`minOrNull` in Kotlin 1.4 and removed from the facade in 1.7. The static methods still exist in the JAR but under the `maxOrNull`/`minOrNull` name. Option A: Generate these as `@deprecated` wrappers redirecting to the non-null version (but the non-null versions throw on empty arrays in old semantics). Option B: Close the specific hardcoded entries by reclassifying as inherent skips with documentation explaining the deprecation. Option B is lower risk.

**Conversion technique — find/findLast on Arrays:** The JVM method is `firstOrNull(predicate)` / `lastOrNull(predicate)`. The metadata exposes as `find`/`findLast`. Add JVM method name mapping: when `containingClass == "kotlin/collections/ArraysKt___ArraysKt"` and `name == "find"`, use JVM method `firstOrNull`; similarly for `findLast` → `lastOrNull`. This is a targeted containingClass+name override in BytecodeVerifier or CodeGenerator.

**Conversion technique — zip/zipWithNext:** JVM requires `Function2<T,T,R>` / `Function1<T,R>` parameter. The Kotlin metadata exposes a simpler signature. These can be generated with a lambda parameter bridged via `FunctionN` wrapper — same pattern as `adaptFunctionArg`. Requires: understanding exact JVM signature, adding to verified methods, generating with proper Function2 bridge.

**Conversion technique — ByteStreamsKt.inputStream:** Inline function with no static JVM delegate. Could be decompiled via InlineDecompiler if the body is simple enough, or skipped as inherent (no delegate = cannot call without inlining).

**Conversion technique — StringsJvmKt class:** JVM-only class where static methods exist but aren't exposed as extension function delegates in the normal pattern. These require direct JVM method name lookup bypassing the facade assumption.

**Infrastructure required:** Mix of: (a) extend JVM name mapping for find/findLast; (b) reclassify truly-impossible entries as inherent; (c) Function2 bridge for zip/zipWithNext; (d) investigate ByteStreamsKt.inputStream bytecode.

**Complexity:** HARD overall (mixed — some entries are LOW, some require new infrastructure). The `find`/`findLast` mapping is LOW; the zip/zipWithNext Function2 bridging is MODERATE; the ByteStreamsKt.inputStream and StringsJvmKt entries may end up reclassified as inherent.

#### 7. ComparatorParam Disambiguation

**What it covers:** 40 skips total (all stdlib).
Methods: `maxWith` (16 — 2 per primitive array receiver), `minWith` (16), `sortedWith` (8 — 1 per primitive array receiver).
Receivers: IntArray, LongArray, ByteArray, ShortArray, FloatArray, DoubleArray, CharArray, BooleanArray (8 primitive arrays).

**Current behavior:** Skip when receiver is a primitive array AND method is one of `{maxWith, minWith, sortedWith, sortWith}`.

**Why skipped:** `Comparator<T>` parameter creates overload ambiguity at JVM level when the receiver is a primitive array — `Comparator<Integer>` vs `Comparator<Int>` collide.

**Conversion technique:** Since `Comparator<T>` is always a JVM interface (not a primitive type), and the JVM erases `Comparator<Integer>` to `Comparator`, there is actually only one static method. The ambiguity is in how Scala generates the call, not in the JVM method itself. Apply `toScalaTypeBoxed` specifically to `Comparator<T>` parameters when the receiver is a primitive array, rendering as `java.util.Comparator[java.lang.Integer]` instead of `java.util.Comparator[Int]`. This matches the JVM erased type. Alternatively: since `Comparator` is already a JVM type (not a Kotlin type), it may not need special boxing — the issue may be that the primitive array receiver triggers needsBoxing which then incorrectly boxes the Comparator type argument. Audit `needsBoxing` behavior for `Comparator<T>`.

**Infrastructure required:** Modify ComparatorParam filter logic; add Comparator-specific boxing rule or remove the filter after confirming needsBoxing handles it correctly.

**Complexity:** MODERATE. Requires careful audit of needsBoxing + compile-test verification.

#### 8. OverloadConflict

**What it covers:** Currently 0 skips measured across all four production jars. The `SkipReason.OverloadConflict` case exists in the enum but is never triggered by the current filter chain.

**Current behavior:** No active filter produces `OverloadConflict` skips in the current codebase. The `dedup` function in CodeGenerator eliminates duplicate methods silently (no skip reason recorded), but this is not `OverloadConflict`.

**Conversion technique:** Not applicable — no skips to eliminate. The `OverloadConflict` case should be retained in the enum for future use or documented as "zero instances across tested jars."

**Complexity:** N/A.

---

### Differentiators (Stretch Goals)

#### ScalaBuiltinShadow New Skip Reason

**What it is:** A new `SkipReason.ScalaBuiltinShadow(methodName: String)` case to properly categorize methods that cannot be generated because their name conflicts with a Scala built-in method on the receiver type.

**Why it matters:** Without this, the NullableReceiver and InlineClassMangledMethod fixes would inadvertently attempt to generate methods that shadow Scala built-ins (e.g., `UInt.toInt` shadows `Int.toInt`, which is a Scala built-in). The compile-test would catch these as `CompileTestFailure` — but that's a less informative category. `ScalaBuiltinShadow` makes the reason explicit and auditable.

**Examples:** `UInt.toInt` (shadows `AnyVal.toInt`), `ULong.toLong`, `UByte.toInt`, `UShort.toInt`, any nullable-receiver method whose name matches a Scala standard library method on that type.

**Detection strategy:** Maintain a set of (receiverScalaType, methodName) pairs that are known Scala built-ins; check before generating. Alternatively, rely on compile-test catching the collision and refine the set based on observed failures.

**Complexity:** LOW for the new enum case; MODERATE for identifying the full set of colliding names.

#### Improved Skip Report — Inherent vs Avoidable Labeling

**What it is:** Enhance `formatSkipReport` (in GeneratorMain) to distinguish inherent skips from avoidable ones, printing two sections: "Avoidable skips remaining: 0" and "Inherent skips (documented): N".

**Why it matters:** After v2.1, the success metric is "zero avoidable skips." The current report is a flat list. A two-section report makes the milestone outcome visible at a glance when running the generator.

**Complexity:** LOW. Purely additive reporting change.

---

### Anti-Features (Explicitly Not Wanted)

| Anti-Feature | Why Avoid | What to Do Instead |
|---|---|---|
| Generate broken stubs just to suppress skip count | Violates the core invariant "generator NEVER produces code that doesn't compile." A method with a stub body (`???`) counts as "generated" but breaks callers at runtime. | Keep the skip — move it to an inherent category with documentation. |
| Retry compile failures with alternative encodings | CompileTestFailure skips are accepted as inherent (user decision, locked). Retrying produces brittleness and maintenance burden. | Document CompileTestFailure instances as expected; leave them in the inherent set. |
| Rename ObjectMethod collisions (hashCode/equals/toString → ktHashCode etc.) | User explicitly said "no rename" for ObjectMethod. Renamed methods create confusing APIs. | Keep ObjectMethod as inherent skip; document why. |
| Suspend function generation | Requires Continuation<T> bridge and major architecture change. Attempting partial support produces unreliable interop. | Out of scope — v3 candidate. |
| Global Kotlin-to-Scala name mapping table | A hand-curated global table doesn't scale and goes stale. | Dynamic detection (hasUnboundTypeParams, compile-test) already handles edge cases. |
| Aggressive inlining / recompiling Kotlin sources | Would require Kotlin compiler on classpath and source access. Out of scope. | Use InlineDecompiler bytecode patterns for inline body generation. |

---

## Feature Dependencies

```
ScalaBuiltinShadow (new SkipReason)
    required by ──> NullableReceiver generation (needs to exclude shadowing methods)
    required by ──> InlineClassMangledMethod generation (UInt.toInt etc. must be excluded)

DeprecatedOverload generation
    requires ──> MetadataReader reads Kotlin @Deprecated.message (model change)
    requires ──> CodeGenerator emits @deprecated annotation via scalameta

NullableReceiver generation
    requires ──> TypeMapper: nullable receiver type rendering (ReceiverType | Null)
    requires ──> ScalaBuiltinShadow check (to exclude collisions)

InlineClassMangledMethod generation
    requires ──> WrapperGenerator: mangled operator proxy methods
    requires ──> ScalaBuiltinShadow check (UInt.toInt etc.)
    requires ──> BytecodeVerifier: recognize mangled JVM names

ComparatorParam disambiguation
    requires ──> Audit of needsBoxing for Comparator<T> parameters

BoxingMismatch fix
    independent ──> Add ClosedFloatingPointRange/OpenEndRange to javaGenericContainers

MissingFacadeMethod/Class closure
    independent (find/findLast) ──> JVM name mapping in BytecodeVerifier/CodeGenerator
    independent (zip/zipWithNext) ──> Function2 bridge in adaptFunctionArg
    some entries ──> reclassify as inherent (no conversion possible)

OperatorName generation (component*)
    independent ──> Remove component* from hasOperatorName predicate
```

### Dependency Notes

- **ScalaBuiltinShadow required before NullableReceiver and InlineClassMangledMethod:** Without it, newly generated methods will hit CompileTestFailure instead of being skipped with a clear reason. Define the new SkipReason case first.
- **DeprecatedOverload is independent** of other changes — model change is self-contained.
- **BoxingMismatch fix is a one-liner** with no dependencies.
- **OperatorName/component* is a one-liner filter removal** with no dependencies.

---

## MVP Definition

The milestone success metric is: zero avoidable skips, every remaining skip falls into the documented inherent set.

### Launch With (v2.1 milestone)

- [x] ScalaBuiltinShadow SkipReason — gating dependency for two other features
- [x] DeprecatedOverload generation with @deprecated annotation
- [x] NullableReceiver no-arg generation with nullable receiver type
- [x] OperatorName generation — component* destructuring operators
- [x] BoxingMismatch root cause fix — 4-line javaGenericContainers addition
- [x] InlineClassMangledMethod generation via mangled proxy methods in WrapperGenerator
- [x] ComparatorParam disambiguation via Comparator boxing audit
- [x] MissingFacadeMethod partial closure — find/findLast JVM name mapping
- [x] Document remaining inherent-only skips (MissingFacadeClass for StringsJvmKt, ByteStreamsKt.inputStream)

### Add After Validation (stretch)

- [ ] MissingFacadeMethod zip/zipWithNext Function2 bridge — useful but low priority (2 methods)
- [ ] Improved skip report with inherent vs avoidable sections

### Future Consideration (v3+)

- [ ] OverloadConflict — no current instances; only add when a real case appears
- [ ] Suspend function generation — requires Continuation bridge, out of scope

---

## Feature Prioritization Matrix

| Feature | Avoidable Skips Eliminated | Implementation Cost | Priority |
|---|---|---|---|
| DeprecatedOverload generation | 41 | MEDIUM | P1 |
| InlineClassMangledMethod generation | 238 | HIGH | P1 |
| NullableReceiver generation | 42 | MEDIUM | P1 |
| OperatorName (component*) generation | 77 | LOW | P1 |
| BoxingMismatch fix | 4 | LOW | P1 |
| ComparatorParam disambiguation | 40 | MEDIUM | P1 |
| MissingFacadeMethod/Class closure (partial) | ~30 of 54 | MEDIUM | P1 |
| ScalaBuiltinShadow new SkipReason | 0 (enabling) | LOW | P1 — gating |
| MissingFacadeMethod zip/zipWithNext bridge | 2 | MEDIUM | P2 |
| Improved skip report format | 0 | LOW | P2 |
| OverloadConflict | 0 instances | N/A | P3 |

**Total avoidable skips targeted:** ~472 of ~496 (the remaining ~24 reclassified as inherent)

---

## Sources

- Live pipeline execution: skip counts measured by running MetadataReader + CodeGenerator against all 4 production jars (kotlin-stdlib 2.1.21, arrow-core-jvm 2.1.2, kotlinx-datetime-jvm 0.6.2, kotlinx-io-core-jvm 0.8.0) — HIGH confidence
- CodeGenerator.scala filter chain analysis: hasOperatorName, isDeprecatedWithAlternative, missingJvmClassReason, hasReturnTypeBoxingIssue, ComparatorParam filter — direct code inspection — HIGH confidence
- SkipReason.scala enum — direct code inspection — HIGH confidence
- STATE.md locked decisions — HIGH confidence

---
*Feature research for: Kotlin-to-Scala generator skip reason elimination*
*Researched: 2026-04-13*
