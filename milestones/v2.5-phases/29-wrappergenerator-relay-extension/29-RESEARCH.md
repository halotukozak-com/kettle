# Phase 29: WrapperGenerator Relay Extension - Research

**Researched:** 2026-04-28
**Domain:** WrapperGenerator relay infrastructure / Kotlin inline-class operator statics
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- Receiver for UArray `apply`/`update`: **opaque-type wrappers** (`kotlin.UByteArray` etc.), NOT bare `Array[Byte/Int/Long/Short]`
- Method names: Kotlin `get`/`set` → Scala `apply`/`update` (idiomatic array syntax)
- Dispatch: match v2.1 inline reflection pattern verbatim (`getDeclaredMethods.find(...).get; setAccessible(true); invoke(null, ...)`)
- No MethodHandle, no caching — per-call lookup acceptable for v2.5
- Generic threading: reuse v2.0 `Result<T>` opaque-wrapper pattern for `NEL[E]`, `Cache[K, V]`
- `hasOperatorName` filter in CodeGenerator is correct as-written — Phase 29 extends WrapperGenerator only, never touches CodeGenerator
- Append to existing relay/wrapper file when it already exists; new file only when class is new
- OperatorName threshold: drop `SKIP-08f: OperatorName avoidable count <= 13` to `== 0` atomically

### Claude's Discretion
- Exact Scala signatures for cache `apply`/`update` (order of K/V type params, return type of `update`)
- Whether `update` returns `V` or `Unit` — verify against bytecode
- Test file naming and grouping
- Relay helper naming if minor adaptation needed

### Deferred Ideas (OUT OF SCOPE)
- MethodHandle dispatch optimization (v3)
- Method-handle caching in private val (v3)
- Bare `Array[Byte]` etc. extension emission (rejected: shadowing risk)
- Kotlin-name preservation (`get`/`set` alongside `apply`/`update`)
- Clearer error messages on missing methods (v3+)
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| OPUARR-01 | `kotlin.UByteArray.get(index: Int): UByte` extension via relay calling `get-w2LRezQ` | JVM sig confirmed: `static final byte get-w2LRezQ(byte[], int)` |
| OPUARR-02 | `kotlin.UByteArray.set(index: Int, value: UByte): Unit` via relay calling `set-VurrAj0` | JVM sig confirmed: `static final void set-VurrAj0(byte[], int, byte)` |
| OPUARR-03 | `kotlin.UIntArray.get/set` extensions via relay | `static final int get-pVg5ArA(int[], int)` / `static final void set-VXSXFK8(int[], int, int)` |
| OPUARR-04 | `kotlin.ULongArray.get/set` extensions via relay | `static final long get-s-VKNKU(long[], int)` / `static final void set-k8EXiF4(long[], int, long)` |
| OPUARR-05 | `kotlin.UShortArray.get/set` extensions via relay | `static final short get-Mh2AYeg(short[], int)` / `static final void set-01HTLdE(short[], int, short)` |
| OPUARR-06 | Correct `setAccessible(true)` reflection dispatch for all 8 mangled UArray operators | Pattern exists in WrapperGenerator; needs opaque-receiver variant |
| OPUARR-07 | No shadow of Scala built-in `Array[Byte/Int/Long/Short].apply`/`update` | Guaranteed by using opaque-type wrapper receiver, not `Array[X]` |
| OPUARR-08 | SkipReductionTest `OperatorName UArray avoidable count == 0` | `SKIP-08f` at line 158–164 needs threshold change to `== 0` |
| OPARROW-01 | `arrow.core.NonEmptyList.get(index: Int): E` via relay calling `get-impl` | JVM sig confirmed: `static E get-impl(List<? extends E>, int)` |
| OPARROW-02 | `arrow.core.AtomicMemoizationCache.get(K): V` + `set(K, V): V` extensions | JVM sigs confirmed; `set-impl` returns `V` not `void` |
| OPARROW-03 | `arrow.core.ConcurrentMapMemoizationCache.get(K): V` + `set(K, V): V` extensions | JVM sigs confirmed; same pattern as AtomicMemoizationCache |
| OPARROW-04 | SkipReductionTest `OperatorName Arrow avoidable count == 0` | Same `SKIP-08f` threshold flip to `== 0` covers both |
</phase_requirements>

---

## Summary

Phase 29 extends WrapperGenerator to emit 13 missing Scala extension methods for inline-class operator statics that CodeGenerator correctly skips via `hasOperatorName`. Two architecturally distinct sub-problems exist under the same phase umbrella:

**UArray sub-problem (8 cases):** The four UArray types (`UByteArray`, `UIntArray`, `ULongArray`, `UShortArray`) are conflicting Kotlin stdlib classes — they go through `renderConflictingWrapper` (type-alias path) and their relay extensions go through `generateConflictingRelays`. The existing relay infrastructure emits extensions on the *underlying* type (e.g., `Array[Byte]`). Phase 29 needs extensions on the *opaque-type wrapper* itself (`kotlin.UByteArray`). This requires a new relay section or new `generateOpaqueExtensionRelays` method that emits `extension (self: kotlin.UByteArray) def apply(i: Int): kotlin.UByte` with the same reflection dispatch pattern.

**Arrow sub-problem (5 cases):** The Arrow cache/NEL classes are non-conflicting — they go through `renderWrapper` (opaque type path). Their `-impl` proxy methods already appear in the generated companion `object`. Phase 29 needs to additionally emit `apply`/`update` extensions within `renderWrapper` (alongside the existing `def propName` extension) for those `-impl` methods that are recognized operator methods (`get-impl` / `set-impl`).

**Primary recommendation:** Implement two targeted additions in `WrapperGenerator.scala`: (1) a new `generateOpaqueWrapperOperatorExtensions` method called after `generateConflictingRelays` for the UArray case, and (2) a new section in `renderWrapper` that emits `apply`/`update` extensions for `get-impl`/`set-impl` methods found in the impl list. Both use the v2.1 reflection dispatch pattern verbatim.

---

## Standard Stack

### Core
| Component | Version | Purpose | Why Standard |
|-----------|---------|---------|--------------|
| `WrapperGenerator.scala` | project | Inline-class relay emission | Existing relay infrastructure to extend |
| `MetadataReader.scala` | project | `isValue` detection of inline classes | Already detects all 9 target classes |
| `SkipReductionTest.scala` | project | OperatorName threshold guard | SKIP-08f assertion at line 158–164 |
| kotlin-stdlib | 2.1.20 | UArray operator statics | Verified via javap |
| arrow-core-jvm | 2.1.2 | NEL/Cache operator statics | Verified via javap |

### No new external dependencies

All work is within the existing WrapperGenerator infrastructure. No new libraries required.

---

## Architecture Patterns

### Pattern 1: Conflicting-class relay (existing — for UArray)

The existing `generateConflictingRelays` method generates a `kotlin_interop_${lowerName}_relay.scala` file in `package kotlin.interop`. It emits:
- `private object _${Name}Relay { private lazy val _cls = Class.forName("kotlin.UByteArray"); def \`get-w2LRezQ\`(rawValue: Array[Byte], i: Int): Byte = { val _m = ...; _m.setAccessible(true); _m.invoke(null, rawValue, i) } }`
- `object _uByteArrayInterop { extension (self: Array[Byte]) { ... } }`

The Phase 29 UArray extensions CANNOT use this pattern because:
1. The receiver must be `kotlin.UByteArray` (the opaque wrapper), not `Array[Byte]` (the underlying type)
2. Extensions on `Array[Byte]` would shadow Scala built-in array operations

### Pattern 2: New opaque-receiver relay section (Phase 29 addition — for UArray)

A new method (or new section within a new relay file type) emits extensions on the opaque wrapper. The relay helper object is reused for the JVM lookup:

```scala
// In kotlin_interop_uByteArray_relay.scala or appended to existing:
package kotlin.interop

// Opaque-receiver operator extensions for kotlin.UByteArray
// Extension on the opaque wrapper type, not the underlying Array[Byte]
object _uByteArrayOpsInterop:
  extension (self: _root_.kotlin.UByteArray) {
    def apply(i: Int): _root_.kotlin.UByte =
      { val _m = _UByteArrayRelay._cls.getDeclaredMethods.find(m => m.getName == "get-w2LRezQ" && m.getParameterCount == 2).get
        _m.setAccessible(true); _m.invoke(null, self.asInstanceOf[AnyRef], i.asInstanceOf[AnyRef]) }.asInstanceOf[java.lang.Byte].byteValue()
    def update(i: Int, v: _root_.kotlin.UByte): Unit =
      { val _m = _UByteArrayRelay._cls.getDeclaredMethods.find(m => m.getName == "set-VurrAj0" && m.getParameterCount == 3).get
        _m.setAccessible(true); _m.invoke(null, self.asInstanceOf[AnyRef], i.asInstanceOf[AnyRef], v.asInstanceOf[AnyRef]) }
  }
```

Key details:
- `self: _root_.kotlin.UByteArray` — must use `_root_` prefix to avoid the Scala compiler trying to load the conflicting Kotlin classfile when the package `kotlin` is in scope
- `_root_.kotlin.UByte` — same `_root_` prefix for return/parameter types
- `UByteArray` in Scala = `Array[Byte]` (type alias), so `self.asInstanceOf[AnyRef]` boxes the underlying `Array[Byte]` for reflection
- `UByte` in Scala = `Byte` (type alias), so `v.asInstanceOf[AnyRef]` boxes the `Byte` for reflection; return unboxed via `.byteValue()`

### Pattern 3: Opaque-wrapper `-impl` extensions in `renderWrapper` (Phase 29 addition — for Arrow)

Arrow classes use `renderWrapper` (opaque type path). The current template emits:
```scala
opaque type AtomicMemoizationCache[K, V] = java.util.concurrent.atomic.AtomicReference[java.util.Map[K, V]]
object AtomicMemoizationCache:
  inline def apply[K, V](ref: ...) = ref
  extension [K, V](self: AtomicMemoizationCache[K, V])
    def ref: ... = self
    def toString: String = self.toString
  // proxy methods (get-impl, set-impl, etc.)
```

Phase 29 extends the extension block to include:
```scala
extension [K, V](self: AtomicMemoizationCache[K, V])
  def ref: ... = self
  def toString: String = self.toString
  def apply(k: K): V =
    { val _m = _implClass.getDeclaredMethods.find(m => m.getName == "get-impl" && m.getParameterCount == 2).get
      _m.setAccessible(true); _m.invoke(null, self.asInstanceOf[AnyRef], k) }.asInstanceOf[V]
  def update(k: K, v: V): V =
    { val _m = _implClass.getDeclaredMethods.find(m => m.getName == "set-impl" && m.getParameterCount == 3).get
      _m.setAccessible(true); _m.invoke(null, self.asInstanceOf[AnyRef], k, v) }.asInstanceOf[V]
```

Note: `update` returns `V` (NOT `Unit`) because the JVM `set-impl` static returns `V` — confirmed by bytecode (see JVM Signatures section below). The Scala `update` convention normally returns `Unit`, but since the JVM contract returns the previous value, the generated extension matches the JVM return type. Callers using `cache(k) = v` assignment syntax naturally discard the return value.

### Anti-Patterns to Avoid
- **Extension on `Array[Byte]` receiver:** Would shadow `Array[Byte].apply`/`update` built-ins. Use `kotlin.UByteArray` receiver only.
- **Modifying `hasOperatorName` in CodeGenerator:** This filter is correct. Do NOT touch it.
- **Adding `kotlin/UByte` etc. to `safeKotlinTypesForRelay`:** This would allow the existing `generateConflictingRelays` to try to emit hash-mangled operators, but they'd go on the wrong receiver type (`Array[Byte]` not `kotlin.UByteArray`).
- **Adding `Array[Byte]` etc. to `safeRelayOperatorUnderlyingTypes`:** Same problem — wrong receiver.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| JVM method lookup | Custom classloader | `Class.forName(fqName).getDeclaredMethods.find(...)` | Already in WrapperGenerator; setAccessible handles ACC_PRIVATE |
| Primitive boxing for reflect | Manual box/unbox | `.asInstanceOf[AnyRef]` + `castInvoke` pattern | Already correct in `primBoxed`/`castInvoke` — reuse exactly |
| Generic type threading | New type-param machinery | Existing `tpDecl`/`methodTpDecl`/`referencesTypeParam` logic in `renderWrapper` | v2.0 Result[T] precedent already solved this |
| Dedup of relay files | Re-implement dedup | Append to existing relay file key if it exists | `renderConflictingRelay` already returns a file key — append logic needed |

---

## Common Pitfalls

### Pitfall 1: Wrong receiver type for UArray extensions
**What goes wrong:** Emitting `extension (self: Array[Byte])` instead of `extension (self: _root_.kotlin.UByteArray)`.
**Why it happens:** The conflicting-class relay naturally emits on the underlying type. UArray is a conflicting class.
**How to avoid:** New relay section explicitly uses `_root_.kotlin.UByteArray` as receiver type, not the underlying `Array[Byte]`.
**Warning signs:** Test passes on the relay-file content check but `arr(0)` syntax ambiguity at call site.

### Pitfall 2: Missing `_root_` prefix for kotlin stdlib types
**What goes wrong:** Referencing `kotlin.UByteArray` without `_root_` prefix in a file in `package kotlin.interop` causes cyclic reference.
**Why it happens:** The Scala compiler resolves `kotlin.UByteArray` relative to the current package, triggering the broken Kotlin classfile load.
**How to avoid:** Always use `_root_.kotlin.UByteArray`, `_root_.kotlin.UByte` etc. in relay file source.
**Warning signs:** Compile error "Cyclic reference involving class UByteArray" in the relay file.

### Pitfall 3: Incorrect `getParameterCount` for UArray operators
**What goes wrong:** Using `getParameterCount == 1` for a `get(index)` call when the JVM static takes `(byte[], int)` = 2 params.
**Why it happens:** The static always takes the receiver as first parameter. `get-w2LRezQ(byte[], int)` has 2 JVM params total.
**How to avoid:** Count = 1 (receiver) + explicit params. For `apply(i)` → `getParameterCount == 2`. For `update(i, v)` → `getParameterCount == 3`.

### Pitfall 4: `update` return type mismatch for Arrow caches
**What goes wrong:** Emitting `def update(k: K, v: V): Unit` when `set-impl` returns `V`.
**Why it happens:** Scala `update` convention is Unit, but the JVM static contract is `V`.
**How to avoid:** Use `V` as return type. Callers discarding the value via assignment syntax is fine in Scala.
**Warning signs:** ClassCastException at runtime when trying to void-cast a V return.

### Pitfall 5: `self.asInstanceOf[AnyRef]` for opaque types vs underlying-type wrappers
**What goes wrong:** For UArray (type alias path), `self` IS already `Array[Byte]`. For Arrow opaque types, `self` is an opaque type that erases to `AtomicReference[Map[K,V]]` on JVM. Both need `.asInstanceOf[AnyRef]` for `Method.invoke`.
**Why it happens:** `Method.invoke` always takes `Object` parameters.
**How to avoid:** Both paths already use `self.asInstanceOf[AnyRef]` in existing relay templates — maintain this.

### Pitfall 6: Arrow cache `get-impl` / `set-impl` having 2/3 JVM params not 1/2
**What goes wrong:** The `get-impl(AtomicReference, K)` has 2 params (receiver + key). `set-impl(AtomicReference, K, V)` has 3 params. The receiver type in Kotlin metadata is `AtomicMemoizationCache` but the JVM static receiver is `AtomicReference<Map<K,V>>`.
**Why it happens:** Inline class static methods take the underlying type as receiver, not the inline class itself.
**How to avoid:** `getParameterCount` = 2 for `get-impl`, 3 for `set-impl`. The `self.asInstanceOf[AnyRef]` boxing is correct because opaque `AtomicMemoizationCache` erases to its underlying `AtomicReference` at runtime.

---

## JVM Signatures (Verified via javap — HIGH confidence)

### UArray operators — kotlin-stdlib 2.1.20

| Class | JVM static name | Signature | Scala name | Params count |
|-------|-----------------|-----------|------------|--------------|
| `kotlin.UByteArray` | `get-w2LRezQ` | `static final byte get-w2LRezQ(byte[], int)` | `apply(i: Int): UByte` | 2 |
| `kotlin.UByteArray` | `set-VurrAj0` | `static final void set-VurrAj0(byte[], int, byte)` | `update(i: Int, v: UByte): Unit` | 3 |
| `kotlin.UIntArray` | `get-pVg5ArA` | `static final int get-pVg5ArA(int[], int)` | `apply(i: Int): UInt` | 2 |
| `kotlin.UIntArray` | `set-VXSXFK8` | `static final void set-VXSXFK8(int[], int, int)` | `update(i: Int, v: UInt): Unit` | 3 |
| `kotlin.ULongArray` | `get-s-VKNKU` | `static final long get-s-VKNKU(long[], int)` | `apply(i: Int): ULong` | 2 |
| `kotlin.ULongArray` | `set-k8EXiF4` | `static final void set-k8EXiF4(long[], int, long)` | `update(i: Int, v: ULong): Unit` | 3 |
| `kotlin.UShortArray` | `get-Mh2AYeg` | `static final short get-Mh2AYeg(short[], int)` | `apply(i: Int): UShort` | 2 |
| `kotlin.UShortArray` | `set-01HTLdE` | `static final void set-01HTLdE(short[], int, short)` | `update(i: Int, v: UShort): Unit` | 3 |

**Critical: All UArray `set-*` statics return `void`.** Scala `update` returns `Unit`. This is consistent.

### Arrow inline-class operators — arrow-core-jvm 2.1.2

| Class | JVM static name | Signature | Scala name | Params count |
|-------|-----------------|-----------|------------|--------------|
| `arrow.core.NonEmptyList<E>` | `get-impl` | `static E get-impl(List<? extends E>, int)` | `apply(i: Int): E` | 2 |
| `arrow.core.AtomicMemoizationCache<K,V>` | `get-impl` | `static V get-impl(AtomicReference<Map<K,V>>, K)` | `apply(k: K): V` | 2 |
| `arrow.core.AtomicMemoizationCache<K,V>` | `set-impl` | `static V set-impl(AtomicReference<Map<K,V>>, K, V)` | `update(k: K, v: V): V` | 3 |
| `arrow.core.ConcurrentMapMemoizationCache<K,V>` | `get-impl` | `static V get-impl(ConcurrentMap<K,V>, K)` | `apply(k: K): V` | 2 |
| `arrow.core.ConcurrentMapMemoizationCache<K,V>` | `set-impl` | `static V set-impl(ConcurrentMap<K,V>, K, V)` | `update(k: K, v: V): V` | 3 |

**Critical: Arrow cache `set-impl` returns `V` (the previous value).** This is the `MemoizationCache` interface contract. Scala `update` must return `V`, not `Unit`. The planner must NOT emit `Unit` return type for these.

**NEL receiver note:** `NonEmptyList`'s `get-impl` JVM receiver type is `List<? extends E>` (the underlying `java.util.List`), but in Kotlin metadata it's `NonEmptyList<E>`. The proxy receiver must be `self.asInstanceOf[AnyRef]` to pass the opaque wrapper (which erases to `java.util.List` at runtime).

---

## Pass 1 Detection Analysis (HIGH confidence)

### Does `MetadataReader.scala:138` detect UArray types?

**YES.** All four UArray types (`kotlin/UByteArray`, `kotlin/UIntArray`, `kotlin/ULongArray`, `kotlin/UShortArray`) are Kotlin `@JvmInline value class` declarations. Their Kotlin metadata carries the `IS_VALUE` flag. `Attributes.isValue(kmClass)` returns `true`.

Detection produces `InlineClassInfo` with:
- `kotlin/UByteArray` → `underlyingPropertyName = "storage"`, `underlyingType = KotlinType("kotlin/ByteArray")` → Scala: `Array[Byte]`
- `kotlin/UIntArray` → underlying `kotlin/IntArray` → `Array[Int]`
- `kotlin/ULongArray` → underlying `kotlin/LongArray` → `Array[Long]`
- `kotlin/UShortArray` → underlying `kotlin/ShortArray` → `Array[Short]`

Post-detection, `hasConflictingKotlinClassfile` returns `true` (they start with `kotlin/`, not in excluded sub-packages, and have `-impl` methods on the classpath). So they go through `renderConflictingWrapper` (type alias path).

**No wrapper file emits the opaque type.** Instead: `type UByteArray = Array[Byte]` + `inline def UByteArray(storage: Array[Byte]) = storage`.

### Does `MetadataReader.scala:138` detect Arrow cache types?

**YES (confirmed by javap).** Both `arrow.core.AtomicMemoizationCache<K,V>` and `arrow.core.ConcurrentMapMemoizationCache<K,V>` have `box-impl`, `unbox-impl`, and protocol `-impl` methods, confirming they are `@JvmInline value class`. `Attributes.isValue(kmClass)` returns `true`.

Detection produces:
- `arrow/core/AtomicMemoizationCache` → `typeParams = ["K", "V"]`, `underlyingPropertyName` (from Kotlin metadata — likely `"ref"` or `"cache"`), `underlyingType` = `KotlinType("java/util/concurrent/atomic/AtomicReference", ...)` with Map<K,V> type arg
- `arrow/core/ConcurrentMapMemoizationCache` → similar, `underlyingType` = `KotlinType("java/util/concurrent/ConcurrentMap", ...)`

Post-detection, `hasConflictingKotlinClassfile` returns `false` (they start with `arrow/`, not `kotlin/`). So they go through `renderWrapper` (opaque type path). NEL already has Pass 1 wrapper (v2.2 NEL-01..06 confirmed this).

### Where do current wrappers land?

- UByteArray/UIntArray/ULongArray/UShortArray: in the generated output as conflicting-class type aliases (e.g., `kotlin_UByteArray_wrapper.scala`). These files exist in the generator output but do NOT currently have `apply`/`update` extensions.
- AtomicMemoizationCache, ConcurrentMapMemoizationCache: opaque type wrappers (e.g., `arrow_core_AtomicMemoizationCache_wrapper.scala`). The proxy methods for `get-impl`/`set-impl` are ALREADY PRESENT in the companion object (since `implMethodsByClass` collects them at `GeneratorMain.scala:58`). The extension block currently only has `def ref: ...` and `def toString`.
- NonEmptyList: opaque type wrapper confirmed by NEL-01..06. `get-impl` proxy already in companion.

---

## `relaySafeTypes` Gap Analysis (HIGH confidence)

### `safeKotlinTypesForRelay` (WrapperGenerator.scala:190-206)

Current set:
```
kotlin/String, kotlin/Int, kotlin/Long, kotlin/Short, kotlin/Byte,
kotlin/Float, kotlin/Double, kotlin/Boolean, kotlin/Char, kotlin/Any,
kotlin/Unit, kotlin/Nothing, kotlin/CharSequence, kotlin/Number, kotlin/Comparable
```

**Missing for UArray relay:** `kotlin/UByte`, `kotlin/UInt`, `kotlin/ULong`, `kotlin/UShort`.

However, Phase 29 does NOT use `safeKotlinTypesForRelay` for the UArray extensions because the new opaque-receiver relay bypasses the `generateConflictingRelays` path. The new relay section emits directly from a new method that hardcodes the known-safe type references. No additions to `safeKotlinTypesForRelay` are needed.

### `safeRelayOperatorUnderlyingTypes` (WrapperGenerator.scala:131)

Current: `Set("Int", "Byte", "Short")` — excludes `Array[Byte]`, `Array[Int]`, etc.

**Phase 29 does not modify this set.** The new relay for UArray uses a different code path.

### `primBoxed` (WrapperGenerator.scala:604-615)

Already handles `kotlin/UByte`, `kotlin/UInt`, `kotlin/ULong`, `kotlin/UShort`:
```scala
case "kotlin/UInt"   => s"$name.asInstanceOf[AnyRef]"   // UInt = Int
case "kotlin/ULong"  => s"$name.asInstanceOf[AnyRef]"   // ULong = Long
case "kotlin/UByte"  => s"$name.asInstanceOf[AnyRef]"   // UByte = Byte
case "kotlin/UShort" => s"$name.asInstanceOf[AnyRef]"   // UShort = Short
```

**No changes needed** to `primBoxed`.

### `castInvoke` (WrapperGenerator.scala:621-634)

Already handles unsigned types:
```scala
case "kotlin/Int" | "kotlin/UInt"   => ".asInstanceOf[java.lang.Integer].intValue()"
case "kotlin/Long" | "kotlin/ULong" => ".asInstanceOf[java.lang.Long].longValue()"
case "kotlin/Short" | "kotlin/UShort" => ".asInstanceOf[java.lang.Short].shortValue()"
case "kotlin/Byte" | "kotlin/UByte"  => ".asInstanceOf[java.lang.Byte].byteValue()"
```

**No changes needed** to `castInvoke`.

---

## Code Architecture for Phase 29

### Sub-problem A: UArray opaque-receiver relay

`generateConflictingRelays` currently generates files where the extension receiver is the underlying type (e.g., `extension (self: Array[Byte])`). Phase 29 needs a NEW method in `WrapperGenerator`:

```scala
def generateOpaqueOperatorRelays(
  operatorMethodsByClass: Map[String, List[KotlinExtensionFunction]],
  wrapperResult: WrapperResult,
): RelayResult
```

This method:
1. Filters `operatorMethodsByClass` to only conflicting classes (`wrapperResult.conflictingClassProxyObjects.contains(className)`)
2. For each such class with `get-`/`set-` methods, emits a relay file with `extension (self: _root_.${fqClass}) def apply/update`
3. Returns files to be merged with existing relay output, or appended to the same file key

The relay file for UByteArray would be `kotlin_interop_uByteArrayOps_relay.scala` (distinct from the existing `kotlin_interop_uByteArray_relay.scala` which extends `Array[Byte]`).

Alternatively, both sections (underlying-type relay + opaque-receiver relay) can coexist in the same file under different extension objects.

### Sub-problem B: Arrow `-impl` operator extensions in wrapper

`renderWrapper` currently emits a fixed extension block with `def propName` and `def toString`. Phase 29 extends this to also emit `apply`/`update` when `implFns` contains `get-impl` / `set-impl`:

```scala
// Detect operator impl methods
val operatorImplFns = implFns.filter: fn =>
  fn.name == "get-impl" || fn.name == "set-impl"

// Emit additional extensions for operator impls
val operatorExtensions = operatorImplFns.map: fn =>
  if fn.name == "get-impl" then
    s"    def apply${methodTpDecl}(${paramDecls}): $returnType = $dispatchExpr"
  else // set-impl
    s"    def update${methodTpDecl}(${paramDecls}): $returnType = $dispatchExpr"
```

These are appended to the existing extension block in `renderWrapper`.

### Integration point in `GeneratorMain.scala`

`generateOpaqueOperatorRelays` is called after `generateConflictingRelays` in Step 7b. Its output files are merged into the same relay output map. No changes to the Plugin call site are needed.

---

## SkipReductionTest Threshold Update

### Current assertion (lines 158–164):
```scala
test("SKIP-08f: OperatorName avoidable count <= 13 (documented floor from SKIP-INVESTIGATION.md)"):
  val (avoidable, _) = fullPipelineSkipped.partition(_._2.isAvoidable)
  val operatorName = avoidable.filter(_._2.isInstanceOf[SkipReason.OperatorName])
  assert(
    operatorName.size <= 13,
    s"expected <= 13 OperatorName avoidable skips ..."
  )
```

### Phase 29 change:
```scala
test("SKIP-08f: OperatorName avoidable count == 0 (Phase 29: all 13 UArray + Arrow cases now relay)"):
  val (avoidable, _) = fullPipelineSkipped.partition(_._2.isAvoidable)
  val operatorName = avoidable.filter(_._2.isInstanceOf[SkipReason.OperatorName])
  assertEquals(
    operatorName.size,
    0,
    s"expected 0 OperatorName avoidable skips (Phase 29 gate: 8 UArray + 5 Arrow now generate); got ${operatorName.size}: ..."
  )
```

Also update `PostPhaseAvoidableThreshold` from `41` to `28` (41 - 13 = 28), with a comment explaining the derivation:
- Pre-phase-29: 36 floor (NullableReceiver:16, OperatorName:13, MissingFacadeMethod:7)
- Post-phase-29: 23 floor (NullableReceiver:16, OperatorName:0, MissingFacadeMethod:7)
- +5 tolerance = 28

---

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | munit 1.x (existing) |
| Config file | `plugin/build.sbt` — `libraryDependencies += "org.scalameta" %% "munit" % "..."` |
| Quick run command | `sbt "plugin/testOnly kotlininterop.SkipReductionTest"` |
| Full suite command | `sbt plugin/test` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| OPUARR-01 | UByteArray `apply` emits correct JVM dispatch string | unit | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` | ✅ (extend) |
| OPUARR-02 | UByteArray `update` emits correct JVM dispatch string | unit | same | ✅ (extend) |
| OPUARR-03 | UIntArray `apply`/`update` emits correct strings | unit | same | ✅ (extend) |
| OPUARR-04 | ULongArray `apply`/`update` emits correct strings | unit | same | ✅ (extend) |
| OPUARR-05 | UShortArray `apply`/`update` emits correct strings | unit | same | ✅ (extend) |
| OPUARR-06 | `setAccessible(true)` present in all 8 relay methods | unit | same | ✅ (extend) |
| OPUARR-07 | No shadow of Scala built-in `Array[X].apply`/`update` | compile+unit | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` | ✅ (extend) |
| OPUARR-08 | SkipReductionTest OperatorName count == 0 | integration | `sbt "plugin/testOnly kotlininterop.SkipReductionTest"` | ✅ (modify) |
| OPARROW-01 | NEL `apply` emits correct `get-impl` dispatch | unit | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` | ✅ (extend) |
| OPARROW-02 | AtomicMemoizationCache `apply`/`update` emits `get-impl`/`set-impl` dispatch | unit | same | ✅ (extend) |
| OPARROW-03 | ConcurrentMapMemoizationCache `apply`/`update` emits dispatch | unit | same | ✅ (extend) |
| OPARROW-04 | SkipReductionTest OperatorName count == 0 (same as OPUARR-08) | integration | `sbt "plugin/testOnly kotlininterop.SkipReductionTest"` | ✅ (modify) |

### Additional test dimensions (per memory rule: generous coverage)

| Test | Type | What It Validates |
|------|------|------------------|
| UByteArray: `arr(0)` returns byte value from underlying array | runtime/munit | Roundtrip correctness |
| UByteArray: `arr(0) = 42.toByte` sets value | runtime/munit | Mutation correctness |
| UByteArray: out-of-bounds → IndexOutOfBoundsException | runtime/munit | Bounds propagated from JVM |
| UIntArray: apply/update roundtrip | runtime/munit | Positive + negative |
| ULongArray: apply/update roundtrip | runtime/munit | Positive + negative |
| UShortArray: apply/update roundtrip | runtime/munit | Positive + negative |
| UByte value range: 0 to 255 stored correctly | runtime/munit | Unsigned semantics |
| NEL: `nel(0)` returns head element | runtime/munit | Integration |
| AtomicMemoizationCache: `cache(k)` / `cache(k) = v` semantics | runtime/munit | K/V generics |
| Relay file does NOT contain `extension (self: Array[Byte])` for UArray ops | unit | Shadow prevention |
| Relay file DOES contain `_root_.kotlin.UByteArray` as receiver | unit | Correct receiver |

### Sampling Rate
- **Per task commit:** `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` (< 10s)
- **Per wave merge:** `sbt plugin/test` (full plugin suite)
- **Phase gate:** `sbt test` full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` — extend with UArray/Arrow operator relay tests (file exists, needs new test cases)
- [ ] `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` — update SKIP-08f threshold + PostPhaseAvoidableThreshold (file exists, modify 2 assertions)
- [ ] New runtime test file for UArray operator round-trips (e.g., `runtime/src/test/scala/UArrayOperatorTest.scala`)

---

## Open Questions

1. **AtomicMemoizationCache underlying property name**
   - What we know: `constructor-impl` takes `AtomicReference<Map<K,V>>` as parameter; javap shows field name not directly
   - What's unclear: The exact `underlyingPropertyName` string that `MetadataReader` extracts from Kotlin metadata (could be `"ref"` or another name)
   - Recommendation: Run the actual pipeline against arrow-core-jvm and inspect the generated wrapper file, OR check kotlin metadata with `getInlineClassUnderlyingPropertyName()` directly. The property name affects the extension `def propName: T = self` getter already emitted.

2. **File merging for UArray relay**
   - What we know: `renderConflictingRelay` returns a file key like `kotlin_interop_uByteArray_relay.scala` for the existing underlying-type relay
   - What's unclear: Whether the planner should produce a SEPARATE file (e.g., `kotlin_interop_uByteArrayOps_relay.scala`) or append the opaque-receiver section to the same file
   - Recommendation: Separate file key avoids collision with existing relay file merge logic; keep separate

3. **`update` return type for NEL `set` — NEL has no `set-impl`**
   - What we know: NEL is immutable — there is no `set-impl` in the javap output, only `get-impl`
   - What's unclear: nothing unclear — NEL only needs `apply`, no `update`
   - Recommendation: Only emit `apply` for NEL; only emit both `apply`/`update` for cache classes

---

## Sources

### Primary (HIGH confidence)
- javap inspection of `kotlin-stdlib-2.1.20.jar` — verified `get-w2LRezQ`, `set-VurrAj0` (UByteArray), `get-pVg5ArA`, `set-VXSXFK8` (UIntArray), `get-s-VKNKU`, `set-k8EXiF4` (ULongArray), `get-Mh2AYeg`, `set-01HTLdE` (UShortArray) all return correct JVM primitives
- javap inspection of `arrow-core-jvm-2.1.2.jar` — verified `get-impl`/`set-impl` for `NonEmptyList`, `AtomicMemoizationCache`, `ConcurrentMapMemoizationCache`; confirmed `set-impl` returns `V` not `void`
- `/plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` — full read confirming `safeKotlinTypesForRelay`, `safeRelayOperatorUnderlyingTypes`, `renderConflictingWrapper`, `renderWrapper`, `generateConflictingRelays`
- `/plugin/src/main/scala/kotlininterop/MetadataReader.scala` — confirmed `Attributes.isValue(kmClass)` detection path at line 138
- `/plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — confirmed `implMethodsByClass` predicate collects `get-impl`/`set-impl`
- `/plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` — confirmed exact SKIP-08f assertion text and line numbers
- `/plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — confirmed `hasOperatorName` at line 1461–1462; OperatorName filter at line 170

### Secondary (MEDIUM confidence)
- SKIP-INVESTIGATION.md — case-by-case analysis of all 13 OperatorName cases, confirmed correct

---

## Metadata

**Confidence breakdown:**
- JVM signatures: HIGH — verified via javap on actual jars
- Pass 1 detection: HIGH — code read confirms `Attributes.isValue` path; UArray confirmed conflicting, Arrow confirmed non-conflicting
- Architecture patterns: HIGH — read full WrapperGenerator source
- `relaySafeTypes` gaps: HIGH — code read confirms sets; confirmed neither path needs modification
- `update` return type: HIGH — javap confirms `set-VurrAj0` is `void`; `set-impl` on Arrow caches returns `V`
- SkipReductionTest threshold: HIGH — exact lines 158–164 read

**Research date:** 2026-04-28
**Valid until:** 2026-05-28 (stable libraries; kotlin-stdlib 2.1.x and arrow-core 2.1.x unlikely to change mangled names)
