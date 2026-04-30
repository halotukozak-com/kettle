# Phase 31: Null-Aware With-Args Extensions - Research

**Researched:** 2026-04-28
**Domain:** CodeGenerator filter refinement + WrapperGenerator relay extension + null-aware Scala 3 extension emission
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

- **Filter refinement**: Remove the blanket `isNullable && parameters.nonEmpty` filter entirely (option 1). The 10 `ArraysKt___ArraysJvmKt` cases are already guarded by `missingJvmClassMethods` — they will not re-attempt emission. Let compile-test catch any genuine issues.
- **UArray contentEquals via WrapperGenerator**: Extend `generateOpaqueOperatorRelays` from Phase 29 to also emit `contentEquals` per UArray (4 cases: UIntArray, ULongArray, UByteArray, UShortArray with mangled JVM names `contentEquals-KJPZfPQ`, `contentEquals-lec5QzE`, `contentEquals-kV0jMPg`, `contentEquals-FGO6Aew`).
- **CharSequence contentEquals via CodeGenerator standard path**: Route the 2 `StringsKt__StringsJVMKt` cases through CodeGenerator standard extension emission (real JVM statics, no mangled names).
- **Receiver types**: `extension (self: _root_.kotlin.UByteArray | Null)` for UArray; `extension (self: CharSequence | Null)` for CharSequence.
- **Null contract**: Pre-check before JVM dispatch. `null.contentEquals(null) == true`; either-null returns false.
- **Null-check pattern** (CharSequence example):
  ```scala
  extension (self: CharSequence | Null)
    def contentEquals(other: CharSequence | Null): Boolean =
      if self == null && other == null then true
      else if self == null || other == null then false
      else StringsKt__StringsJVMKt.contentEquals(self, other)
  ```
- **Threshold close-out**: SKIP-08e NullableReceiver `<= 6` → `== 0`; `PostPhaseAvoidableThreshold` 28 → 22; `MilestoneGateTest` GATE-01a `<= 28` → `<= 22`.
- **Wave structure**: Plan 31-01 (UArray via WrapperGenerator), Plan 31-02 (CharSequence via CodeGenerator), Plan 31-03 (filter removal + gate flip).
- **NullableReceiver.isAvoidable**: Currently `true` — flip to `false` in Phase 31 close-out (all 6 cases handled).

### Claude's Discretion

- Whether to merge UArray contentEquals into existing `kotlin_interop_uXArrayOps_relay.scala` files or create new files (single file merge is fine if no naming collision).
- Whether to use `inline def` for null-aware extensions (research needed — see findings below).
- Test file naming and grouping.
- Order of compile-test runs (UArray relay first since it depends on Phase 29 infra).

### Deferred Ideas (OUT OF SCOPE)

- Generic null-aware with-args support beyond contentEquals.
- Inline def optimization for union-type extensions.
- Bytecode-derived JVM-static-existence detection in filter.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| NULLARG-01 | `extension (self: UIntArray \| Null) def contentEquals(other: UIntArray \| Null): Boolean` generates with mangled JVM dispatch | WrapperGenerator relay extension of `generateOpaqueOperatorRelays`; mangled name `contentEquals-KJPZfPQ` confirmed in `kotlin/collections/unsigned/UArraysKt___UArraysKt` companion members |
| NULLARG-02 | `extension (self: ULongArray \| Null) def contentEquals(other: ULongArray \| Null): Boolean` generates | Same path; mangled name `contentEquals-lec5QzE` confirmed |
| NULLARG-03 | `extension (self: UByteArray \| Null) def contentEquals(other: UByteArray \| Null): Boolean` generates | Same path; mangled name `contentEquals-kV0jMPg` confirmed |
| NULLARG-04 | `extension (self: UShortArray \| Null) def contentEquals(other: UShortArray \| Null): Boolean` generates | Same path; mangled name `contentEquals-FGO6Aew` confirmed |
| NULLARG-05 | `extension (self: CharSequence \| Null) def contentEquals(other: CharSequence): Boolean` + StringBuffer overload via `StringsKt__StringsJVMKt` statics | CodeGenerator standard extension emission; filter removal unlocks it; `contentEquals(CharSequence, CharSequence)` and `contentEquals(CharSequence, StringBuffer)` confirmed in `kotlin.text.StringsKt__StringsJVMKt` companion members |
| NULLARG-06 | `CodeGenerator` filter refined; null-aware with-args extension blocks emit correctly | Filter at line 194-200 removed; `missingJvmClassMethods` guard (line 198) already prevents re-attempt of 10 ArraysKt___ArraysJvmKt cases; `renderPackageFile` partition at line 316-317 updated to include with-args nullable fns |
</phase_requirements>

---

## Summary

Phase 31 resolves the final 6 avoidable `NullableReceiver` skips by two complementary mechanisms: (1) extending the existing Phase 29 `generateOpaqueOperatorRelays` in `WrapperGenerator` to also emit `contentEquals` per UArray class with mangled-name reflection dispatch, and (2) removing the blanket `isNullable && parameters.nonEmpty` filter in `CodeGenerator` so the 2 `CharSequence contentEquals` variants on `StringsKt__StringsJVMKt` flow through the standard extension-emission path.

The JVM signatures for all 6 cases have been confirmed via `cellar get-external`: the 4 UArray mangled names (`contentEquals-KJPZfPQ`, `contentEquals-lec5QzE`, `contentEquals-kV0jMPg`, `contentEquals-FGO6Aew`) are confirmed as companion members on `kotlin.collections.unsigned.UArraysKt___UArraysKt`; the 2 CharSequence overloads (`contentEquals(CharSequence, CharSequence)` and `contentEquals(CharSequence, StringBuffer)`) are confirmed as companion members on `kotlin.text.StringsKt__StringsJVMKt`. No new infrastructure is required: Phase 29 already provides the mangled-dispatch pattern and Phase 30 already provides the null-check pattern.

The filter removal is safe because the `missingJvmClassMethods` guard added in Phase 30 (`!missingJvmClassMethods.contains((ext.containingClass, ext.name))`) already prevents the 10 `ArraysKt___ArraysJvmKt` inline-only cases from re-entering the NullableReceiver path — they remain classified as `MissingFacadeMethod`. The `renderPackageFile` partition (line 316-317) currently only routes `isNullable && parameters.isEmpty` functions into the nullable-blocks path; updating this to include with-args nullable functions is the key enabler for the CodeGenerator path.

**Primary recommendation:** Remove the filter at `CodeGenerator.scala:194-200` (keep the `missingJvmClassMethods` guard by restructuring if needed). Update `renderPackageFile` partition to include nullable with-args fns. Extend `generateOpaqueOperatorRelays` with a `contentEquals` emission block. Write `>= 20` munit runtime tests covering the 6 cases.

---

## Standard Stack

### Core (already in use — no new dependencies)
| Library | Version | Purpose | Notes |
|---------|---------|---------|-------|
| Scala 3.8.3 | 3.8.3 | Union types `T \| Null` for nullable extensions | Already in project |
| kotlin-stdlib | 2.1.20 | Source of the 6 extension functions being generated | Already in project |
| java.lang.reflect | JVM | `getDeclaredMethods.find(...).get; setAccessible(true); invoke(null, args)` for mangled-name dispatch | Phase 29 pattern already in use |
| munit | current | Runtime tests asserting null contract | Already in project |

### No New Dependencies Required

Phase 31 is purely a filter removal + extension to existing generation code. All patterns are established.

---

## Architecture Patterns

### Pattern 1: Filter Removal at CodeGenerator.scala:194-200

**Current code (lines 189-201):**
```scala
// Skip methods where nullable receiver has arguments (out of scope for v2.1)
// No-arg nullable methods now generate via nullable extension blocks (NULL-01..03)
// Phase 30: methods listed in missingJvmClassMethods are excluded here so they are classified
// as MissingFacadeMethod (inherent) rather than NullableReceiver (avoidable). The actual
// MissingFacadeMethod skip fires in the missingJvmClassReason step below.
.pipe(
  trackFilter(_)(ext =>
    Option.when(
      ext.receiverType.isNullable && ext.parameters.nonEmpty &&
        !missingJvmClassMethods.contains((ext.containingClass, ext.name)),
    )(SkipReason.NullableReceiver(ext.name)),
  ),
)
```

**After Phase 31 (entire `.pipe(trackFilter(...))` block removed):**

The 6 remaining cases have real JVM statics. The `missingJvmClassMethods` guard was added in Phase 30 specifically to protect those 10 cases — it is not needed as a separate predicate once the filter is removed because those 10 entries will still be caught downstream by `missingJvmClassReason` at line 244. They have nullable receivers + parameters, but with the NullableReceiver filter gone they will reach `missingJvmClassReason` naturally. The guard in Phase 30 was only necessary because the filter was catching them BEFORE `missingJvmClassReason` ran. With the filter entirely removed, `missingJvmClassReason` fires for all entries in `missingJvmClassMethods` regardless of nullability.

**Confidence: HIGH** — verified by reading both filter at lines 189-201 and `missingJvmClassReason` at lines 1336-1354.

### Pattern 2: renderPackageFile Partition Update

**Current code (lines 315-317):**
```scala
val (nullableFns, nonNullableFns) = extensions.partition: fn =>
  fn.receiverType.isNullable && fn.parameters.isEmpty
```

The comment at line 313-315 says "Methods with args on nullable receivers are already filtered out upstream". After removing the filter, this is no longer true — nullable with-args functions will arrive at `renderPackageFile`. The partition must be widened:

```scala
val (nullableFns, nonNullableFns) = extensions.partition: fn =>
  fn.receiverType.isNullable
```

This routes ALL nullable-receiver functions (whether or not they have args) into the `nullableBlocks` path, which uses `TypeMapper.toScalaNullable` to produce the `T | Null` receiver and calls `buildMethodDefs` for each function.

**Key insight:** The `nullableBlocks` path at lines 359-369 calls `buildMethodDefs(fn, wrapperResult, inlineBodies)` for each deduplicated function. `buildMethodDefs` already handles functions with parameters — the `buildMethodDef` call inside it handles param rendering. There is no special case needed for with-args functions.

**Confidence: HIGH** — verified by reading `renderPackageFile` lines 312-370 and `buildMethodDefs` line 515.

### Pattern 3: WrapperGenerator Extension for UArray contentEquals

**Current `generateOpaqueOperatorRelays` only processes `get-` and `set-` mangled methods:**
```scala
// Keep only get- / set- mangled operators (not -impl)
val opFns = allFns.filter: fn =>
  (fn.name.startsWith("get-") || fn.name.startsWith("set-")) && !fn.name.endsWith("-impl")
```

The filter is on JVM name pattern — `contentEquals-*` names do NOT start with `get-` or `set-`, so they are currently excluded. Phase 31 must either widen this filter or add a separate pass for `contentEquals-*` within the same method.

**Recommended approach — add a separate `contentEqualsFns` pass within `generateOpaqueOperatorRelays`:**

The existing emission structure produces `apply`/`update` extensions. `contentEquals` requires a different emission pattern: a null-pre-check body (not a direct mangled-name forward). The cleanest approach is to handle contentEquals-* names as a second set within the same method:

```scala
// In generateOpaqueOperatorRelays, after collecting opFns:
val ceqFns = allFns.filter(fn => fn.name.startsWith("contentEquals-"))
```

For each `ceqFns` entry, emit a null-aware extension:
```
    def contentEquals(other: _root_.kotlin.UXxxArray | Null): Boolean =
      if self == null && other == null then true
      else if self == null || other == null then false
      else { val _m = _cls.getDeclaredMethods.find(m => m.getName == "$jvmName" && m.getParameterCount == 2).get
             _m.setAccessible(true); _m.invoke(null, self.asInstanceOf[AnyRef], other.asInstanceOf[AnyRef]).asInstanceOf[java.lang.Boolean].booleanValue() }
```

**Receiver type for the extension block:** The existing relay file uses `extension (self: _root_.kotlin.UXxxArray)`. For contentEquals, the receiver must be `_root_.kotlin.UXxxArray | Null`. This means either:
- Adding a second separate `extension (self: _root_.kotlin.UXxxArray | Null)` block in the same file, OR
- Creating a new file with the null-aware receiver block.

**Decision (Claude's discretion):** A second extension block in the same relay file is cleaner — one file per UArray class. The null-aware block and the non-null block can coexist in the same file because they have different receiver types (Scala 3 allows multiple extension blocks for the same type with different nullability).

**Confidence: HIGH** — verified by reading `generateOpaqueOperatorRelays` lines 402-467; the extension-block emission pattern is string template, not scalameta trees, so adding a second block is straightforward.

### Pattern 4: JVM Parameter Count for contentEquals

All 4 UArray contentEquals JVM statics have 2 parameters: `(receiverArray, otherArray)`. From the SKIP-INVESTIGATION.md javap output:

```
contentEquals-KJPZfPQ(int[], int[]): boolean    (UIntArray)
contentEquals-lec5QzE(long[], long[]): boolean   (ULongArray)
contentEquals-kV0jMPg(byte[], byte[]): boolean   (UByteArray)
contentEquals-FGO6Aew(short[], short[]): boolean (UShortArray)
```

So `m.getParameterCount == 2` is correct. Both args must be `asInstanceOf[AnyRef]` for `invoke`. Return type is `boolean` (primitive) — needs `.asInstanceOf[java.lang.Boolean].booleanValue()` unboxing, same as `castInvoke("kotlin/Boolean", ...)` pattern.

**Confirmed via `cellar get-external org.jetbrains.kotlin:kotlin-stdlib:2.1.20 kotlin.collections.unsigned.UArraysKt___UArraysKt`** — all 4 names appear in companion members: `contentEquals-FGO6Aew`, `contentEquals-KJPZfPQ`, `contentEquals-kV0jMPg`, `contentEquals-lec5QzE`. **Confidence: HIGH.**

### Pattern 5: CharSequence contentEquals via Existing nullableBlocks Path

When the filter is removed and the partition is widened, the `CharSequence contentEquals` variants on `StringsKt__StringsJVMKt` will flow into `nullableBlocks`. The `buildMethodDefs` call will produce the body using the standard extension emission — which generates a call to the static JVM method.

However, there is a subtlety: the standard emission in `buildMethodDefs` calls `StringsKt__StringsJVMKt.contentEquals(self, other)`. With `-Yexplicit-nulls`, `self` has type `CharSequence | Null` but the JVM static expects `CharSequence`. This may produce a compile-test failure because passing a `CharSequence | Null` where `CharSequence` is expected violates explicit-nulls.

**Resolution:** The null-aware with-args body cannot be a plain forward — it needs the null-pre-check pattern. The `buildMethodDefs` function produces standard dispatch bodies without null guards. There are two options:

1. The standard body `StringsKt__StringsJVMKt.contentEquals(self, other)` — will fail compile-test under `-Yexplicit-nulls` because `self: CharSequence | Null` is passed where `CharSequence` is required.
2. A custom emission path that adds the null guard before dispatch.

**Recommended approach:** When `renderPackageFile` processes a nullable with-args function through `nullableBlocks`, emit a custom null-guarded body instead of delegating to `buildMethodDefs`. The null guard pattern:

```scala
if self == null && other == null then true
else if self == null || other == null then false
else StringsKt__StringsJVMKt.contentEquals(self, other)
```

This requires either:
- A new overload of `buildMethodDefs` that accepts a null-guard mode, OR
- Inline body emission in `nullableBlocks` for methods with parameters.

**Simpler alternative:** Emit the null-guard body as a hand-crafted string (not via scalameta Defn.Def) when `fn.receiverType.isNullable && fn.parameters.nonEmpty`. This follows the pattern established for `buildExtensionGroupSyntax` which accepts pre-built strings.

**Confidence: MEDIUM** — the explicit-nulls issue is inferred from `-Yexplicit-nulls` being enabled (confirmed in PROJECT.md "Explicit nulls enabled"). Direct confirmation would require running a compile test, but the pattern is well-established in `ArrayContentEqualsSyntax.scala`.

### Pattern 6: `inline def` for Null-Aware Extensions — NOT Recommended

The deferred item (Claude's discretion) is whether to use `inline def` for the null-aware extensions. The Phase 30 decision for `ArrayContentEqualsSyntax` was **no `inline def`** — see STATE.md: "object ArrayContentEqualsSyntax wrapper (matches DurationSyntax precedent; no inline def to avoid Scala 3 nullable-extension interactions)". The same applies here. Do not use `inline def`.

**Confidence: HIGH** — explicit decision in STATE.md.

### Anti-Patterns to Avoid

- **Removing the `missingJvmClassMethods` guard without understanding its purpose:** The guard was added in Phase 30 to prevent NullableReceiver from eating entries that should be classified as `MissingFacadeMethod`. When the NullableReceiver filter is removed entirely, the guard becomes unnecessary — but only because `missingJvmClassReason` will catch those entries via its own `missingJvmClassMethods` lookup downstream. Do not confuse "guard unnecessary after filter removal" with "entries can be removed from `missingJvmClassMethods`."
- **Emitting UArray contentEquals on the underlying-type relay (Array[Byte] etc.):** Phase 29 specifically created separate opaque-receiver relay files to avoid shadowing `Array[Byte].apply`/`update`. The same principle applies here: `contentEquals` should be on `_root_.kotlin.UByteArray | Null`, not on `Array[Byte] | Null` (which would shadow the Phase 30 runtime shim).
- **Using scalameta Defn.Def for the null-guard body:** The null-guard body contains `if/else` which would need to be constructed as a scalameta tree. The existing `nullableBlocks` path already uses `buildMethodDefs` which delegates to scalameta tree construction. For with-args nullable functions, a simpler approach is string-template emission.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Mangled-name reflection dispatch for contentEquals | New reflection helper | `generateOpaqueOperatorRelays` pattern from Phase 29 | Already handles `_cls.getDeclaredMethods.find(m => m.getName == "$jvmName" && m.getParameterCount == N).get; setAccessible(true); invoke(null, ...)` |
| Null-check pattern for `T \| Null` extensions | Custom null checker | Phase 30 `ArrayContentEqualsSyntax` pattern: `if self == null && other == null then true; else if self == null \|\| other == null then false; else delegate` | Proven across 9 primitive array types in Phase 30 |
| `T \| Null` receiver syntax | New TypeMapper method | `TypeMapper.toScalaNullable` already produces `"T \| Null"` strings | Line 88-92 of TypeMapper.scala |

---

## Common Pitfalls

### Pitfall 1: NullableReceiver Filter Removal Exposes Implicit Assumptions in `renderPackageFile`

**What goes wrong:** The partition at `renderPackageFile:316-317` explicitly checks `fn.parameters.isEmpty` — it was written with the assumption that all nullable-with-args functions were already filtered upstream. Removing the filter without updating the partition means nullable with-args functions fall into `nonNullableFns` and get processed via the standard extension-block path — which does NOT produce `T | Null` receivers.

**Why it happens:** The comment at line 313-315 states the assumption explicitly: "Methods with args on nullable receivers are already filtered out upstream". This assumption becomes false after Phase 31.

**How to avoid:** Update the partition to `fn.receiverType.isNullable` (drop the `fn.parameters.isEmpty` condition) so ALL nullable-receiver functions route to `nullableBlocks`.

**Warning signs:** If generated files contain `extension (self: CharSequence)` (non-null) for a function that should have `CharSequence | Null` receiver, the partition is incorrect.

### Pitfall 2: explicit-nulls Compile Failure in CharSequence contentEquals Body

**What goes wrong:** Standard `buildMethodDefs` emission produces `StringsKt__StringsJVMKt.contentEquals(self, other)` where `self: CharSequence | Null`. Under `-Yexplicit-nulls`, this is a type error — `CharSequence | Null` is not a subtype of `CharSequence`.

**Why it happens:** The standard extension body is emitted assuming a non-null receiver. The `nullableBlocks` path using `buildMethodDefs` directly will produce a body that doesn't compile.

**How to avoid:** For with-args nullable functions, emit a null-guarded body that unwraps after the null check before delegating to the JVM static.

**Warning signs:** Compile-test failure on `kotlin_text_extensions.scala` with message "type mismatch: found CharSequence | Null, required CharSequence".

### Pitfall 3: UArray contentEquals Shadowing Phase 30 Runtime Shim

**What goes wrong:** If UArray contentEquals is emitted with an `Array[Byte] | Null` receiver, it would create a naming collision with `ArrayContentEqualsSyntax.contentEquals(Array[Byte] | Null)` from Phase 30.

**Why it happens:** `UByteArray` in the type-alias relay path IS `Array[Byte]` — the conflicting wrapper makes `UByteArray` a transparent type alias for `Array[Byte]`. An extension on `_root_.kotlin.UByteArray | Null` is fine; an extension on `Array[Byte] | Null` is a collision.

**How to avoid:** The relay file uses `_root_.kotlin.UXxxArray` receivers (confirmed in `generateOpaqueOperatorRelays` at line 458: `extension (self: _root_.$fqJvmClass)`). Add `| Null` to this receiver for contentEquals without changing from the opaque type.

**Warning signs:** Compile error "ambiguous extension method" or method resolution failure when both Phase 30 and Phase 31 shims are in scope.

### Pitfall 4: Filter Cascade — Will Other Methods Unexpectedly Emit?

**What goes wrong:** Removing the blanket `isNullable && parameters.nonEmpty` filter means other methods with nullable receivers and parameters (not just the 6 target cases) will now attempt emission. Some of them may fail compile-test.

**Why this is acceptable:** The locked decision is "let compile-test catch genuine issues." The compile-test harness (`CompileTestHarness`) already filters out methods that don't compile. Any new emission failure will be caught and classified as `CompileTestFailure` (inherent). The key question is: are there cases that would compile but produce incorrect behavior?

**Diagnostic:** Run a pre-Phase-31 diagnostic to enumerate all methods currently rejected by NullableReceiver+with-args that are NOT in `missingJvmClassMethods`. After Phase 30, this should be exactly 6 (the 4 UArray + 2 CharSequence cases). See `SkipReductionTest.SKIP-08e` which asserts `<= 6`. If the count IS exactly 6, removing the filter means exactly those 6 attempt emission — no surprise additional cases.

**Confidence: HIGH** — SKIP-08e already verifies the floor is exactly 6 post-Phase-30.

---

## Code Examples

### Example 1: UArray contentEquals Emission (WrapperGenerator pattern, verified from Phase 29)

```scala
// Pattern: extend generateOpaqueOperatorRelays to also handle contentEquals-* names
// Source: WrapperGenerator.scala generateOpaqueOperatorRelays (Phase 29 verified pattern)

val ceqFns = allFns.filter(fn => fn.name.startsWith("contentEquals-"))
val ceqExtensions = ceqFns.map: fn =>
  val jvmName = fn.name  // e.g. "contentEquals-kV0jMPg"
  val (retOpaque, _) = elementMeta.getOrElse(className, ("AnyRef", ""))
  // retOpaque is e.g. "_root_.kotlin.UByteArray"
  s"""    def contentEquals(other: $retOpaque | Null): Boolean =
      if self == null && other == null then true
      else if self == null || other == null then false
      else { val _m = _cls.getDeclaredMethods.find(m => m.getName == "$jvmName" && m.getParameterCount == 2).get
             _m.setAccessible(true); _m.invoke(null, self.asInstanceOf[AnyRef], other.asInstanceOf[AnyRef]).asInstanceOf[java.lang.Boolean].booleanValue() }"""
```

This is added as a second extension block in the relay file with `| Null` receiver.

### Example 2: CharSequence contentEquals emission (hand-crafted null guard body)

```scala
// Generated output in kotlin_text_extensions.scala (package kotlin.text)
// Source: renderPackageFile nullableBlocks path, with custom null-guard emission

extension (self: CharSequence | Null)
  def contentEquals(other: CharSequence | Null): Boolean =
    if self == null && other == null then true
    else if self == null || other == null then false
    else kotlin.text.StringsKt__StringsJVMKt.contentEquals(self, other)

  def contentEquals(other: java.lang.StringBuffer | Null): Boolean =
    if self == null && other == null then true
    else if self == null || other == null then false
    else kotlin.text.StringsKt__StringsJVMKt.contentEquals(self, other)
```

### Example 3: Confirmed JVM static calls (cellar-verified)

```
// From cellar get-external on kotlin.text.StringsKt__StringsJVMKt companion members:
contentEquals   -- appears twice (two overloads)

// From SKIP-INVESTIGATION.md javap output:
contentEquals(CharSequence, CharSequence): boolean
contentEquals(CharSequence, StringBuffer): boolean
```

### Example 4: Confirmed UArray mangled names (cellar-verified)

```
// From cellar get-external on kotlin.collections.unsigned.UArraysKt___UArraysKt companion members:
contentEquals-FGO6Aew   (UShortArray)
contentEquals-KJPZfPQ   (UIntArray)
contentEquals-kV0jMPg   (UByteArray)
contentEquals-lec5QzE   (ULongArray)
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Blanket `isNullable && parameters.nonEmpty` skip | Removed filter; let compile-test catch genuine failures | Phase 31 | Enables 6 new extensions to emit |
| NullableReceiver 16 cases (v2.1) | 6 remaining after Phase 30 (10 reclassified to MissingFacadeMethod) | Phase 30 | Phase 31 closes the final 6 |
| `renderPackageFile` partition only routing `isNullable && isEmpty` | Widened to route all `isNullable` fns to nullableBlocks | Phase 31 | Enables with-args nullable functions to use the `T \| Null` receiver path |
| `generateOpaqueOperatorRelays` only handling `get-` and `set-` | Extended to also handle `contentEquals-` | Phase 31 | 4 UArray contentEquals extensions added |
| SkipReason.NullableReceiver.isAvoidable = true | Flipped to false | Phase 31 close-out | Avoidable count drops 6; SKIP-08e `== 0` |
| PostPhaseAvoidableThreshold 28 | 22 | Phase 31 close-out | Reflects accurate floor post-Phase-31 |

**Deprecated/outdated after Phase 31:**
- The NullableReceiver filter predicate (entire `.pipe(trackFilter(_)(ext => Option.when(ext.receiverType.isNullable && ext.parameters.nonEmpty ...))` block) is removed.
- The stale comment at `renderPackageFile:313-315` ("Methods with args on nullable receivers are already filtered out upstream") must be updated to reflect the new behavior.

---

## Open Questions

1. **Do other currently-rejected nullable+with-args methods exist that Phase 30 guard did NOT suppress?**
   - What we know: `SKIP-08e` asserts `<= 6` NullableReceiver avoidable skips after Phase 30. The floor IS 6 — confirmed by the Phase 30-02 SUMMARY ("SKIP-08e tightened from <= 16 to <= 6").
   - What's unclear: The assertion is `<= 6`, not `== 6`. It is possible the actual count is less than 6 in some pipeline runs (dedup variance).
   - Recommendation: Run a fresh diagnostic before Plan 31-01 to confirm exactly 6 NullableReceiver cases remain. The planner should include a diagnostic task in Wave 0.

2. **Does `buildMethodDefs` produce compilable bodies for CharSequence with explicit-nulls?**
   - What we know: `-Yexplicit-nulls` is enabled. Standard dispatch bodies pass `self` (of type `CharSequence | Null`) to a JVM static expecting `CharSequence`.
   - What's unclear: Whether the Scala 3 compiler accepts the implicit widening under explicit-nulls mode, or whether a `nn` (non-null assertion) or guard is required.
   - Recommendation: The null-guard pattern (pre-check before dispatch) is the correct approach per Phase 30 precedent; don't rely on implicit widening. Emit custom null-guard bodies for all nullable+with-args cases.

3. **Should the UArray contentEquals block be in the existing relay file or a new file?**
   - What we know: The existing relay files (`kotlin_interop_uByteArrayOps_relay.scala` etc.) have `extension (self: _root_.kotlin.UByteArray)` blocks (non-null). Adding a `| Null` block is syntactically valid.
   - What's unclear: Whether having two extension blocks with related receiver types in the same file causes any Scala 3 compilation issue.
   - Recommendation: Merge into the same relay file (Claude's discretion). Two extension blocks in the same file is idiomatic Scala 3.

---

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | munit (all test modules) + sbt plugin/test |
| Config file | `build.sbt` — no separate config file |
| Quick run command | `sbt "plugin/testOnly kotlininterop.SkipReductionTest"` |
| Full suite command | `sbt plugin/test` |
| Runtime test command | `sbt runtime/test` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| NULLARG-01 | UIntArray contentEquals extension present in relay file | unit | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` | ✅ (extend WrapperGeneratorTest) |
| NULLARG-02 | ULongArray contentEquals extension present in relay file | unit | same | ✅ |
| NULLARG-03 | UByteArray contentEquals extension present in relay file | unit | same | ✅ |
| NULLARG-04 | UShortArray contentEquals extension present in relay file | unit | same | ✅ |
| NULLARG-05 | CharSequence contentEquals extensions present in generated kotlin_text_extensions.scala | unit | `sbt "plugin/testOnly kotlininterop.CodeGeneratorTest"` | ✅ |
| NULLARG-06 | Filter removed; NullableReceiver count == 0 | unit | `sbt "plugin/testOnly kotlininterop.SkipReductionTest"` | ✅ (tighten SKIP-08e) |
| All 6 (runtime) | contentEquals returns correct boolean for null/non-null combos | munit integration | `sbt runtime/test` | ❌ Wave 0 gap — new test file needed |

### Sampling Rate

- **Per task commit:** `sbt "plugin/testOnly kotlininterop.SkipReductionTest"` (covers NULLARG-06 gate)
- **Per wave merge:** `sbt plugin/test` (full plugin suite)
- **Phase gate:** `sbt plugin/test; sbt runtime/test` — both green before `/gsd:verify-work`

### Wave 0 Gaps

- [ ] `runtime/src/test/scala/kotlin/collections/UArrayContentEqualsTest.scala` — covers NULLARG-01..04 runtime null contract (UByteArray, UIntArray, ULongArray, UShortArray contentEquals null/non-null × equal/different)
- [ ] `runtime/src/test/scala/kotlin/text/CharSequenceContentEqualsTest.scala` — covers NULLARG-05 runtime null contract (CharSequence contentEquals and StringBuffer overload)
- [ ] Update `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` — add `NullAwareUArrayContentEqualsTest` class with unit tests asserting contentEquals emission in relay files (mirroring `OperatorRelayPipelineTest` pattern from Phase 29)
- [ ] Update `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` — tighten SKIP-08e from `<= 6` to `== 0`; update PostPhaseAvoidableThreshold comment from 28 to 22

---

## Sources

### Primary (HIGH confidence)

- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` lines 142-260 — filter chain, NullableReceiver filter at 194-200, partition at 316-317
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` lines 385-467 — `generateOpaqueOperatorRelays` full implementation
- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` lines 88-92 — `toScalaNullable`
- `.planning/phases/19.1-skip-reason-reduction/SKIP-INVESTIGATION.md` §NullableReceiver Subgroups B and C — javap-verified JVM statics for all 6 cases
- `.planning/phases/30-runtime-array-shims/30-02-SUMMARY.md` — Phase 30 precedence fix and guard pattern
- `cellar get-external org.jetbrains.kotlin:kotlin-stdlib:2.1.20 kotlin.collections.unsigned.UArraysKt___UArraysKt` — confirmed 4 mangled contentEquals names in companion members
- `cellar get-external org.jetbrains.kotlin:kotlin-stdlib:2.1.20 kotlin.text.StringsKt__StringsJVMKt` — confirmed `contentEquals` × 2 in companion members

### Secondary (MEDIUM confidence)

- `runtime/src/main/scala/kotlin/collections/ArrayContentEqualsSyntax.scala` — Phase 30 null-guard pattern; confirmed idiom for `T | Null` extensions with pre-check
- `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` SKIP-08e — confirms exactly `<= 6` NullableReceiver cases after Phase 30

---

## Metadata

**Confidence breakdown:**
- Filter chain analysis: HIGH — read all relevant lines directly
- JVM signatures: HIGH — cellar-verified and javap-confirmed in SKIP-INVESTIGATION.md
- WrapperGenerator extension approach: HIGH — read `generateOpaqueOperatorRelays` fully
- renderPackageFile partition update: HIGH — read partition + nullableBlocks path fully
- CharSequence emit path (explicit-nulls issue): MEDIUM — inferred from `-Yexplicit-nulls` constraint; needs compile-test confirmation
- Test coverage design: HIGH — follows Phase 29/30 test patterns exactly

**Research date:** 2026-04-28
**Valid until:** Stable (no fast-moving dependencies; kotlin-stdlib 2.1.20 pinned)
