# SKIP-INVESTIGATION.md — Avoidable Skip Case Analysis

**Date:** 2026-04-19
**Phase:** 19.1-skip-reason-reduction
**Requirements:** SKIP-01, SKIP-02, SKIP-03, SKIP-04

---

## Diagnostic Output (verbatim)

Run: `sbt "plugin/testOnly kotlininterop._SkipDiagnostic19_1"` (temporary file deleted after capture)
Pipeline: 4-jar (kotlin-stdlib 2.1.20 + arrow-core-jvm 2.1.2 + kotlinx-datetime + kotlinx-io-core)

```
=== AVOIDABLE SKIP DIAGNOSTIC (plan 19.1-01) ===
Total avoidable: 41

--- NullableReceiver (16 cases) ---
  kotlin/collections/ArraysKt___ArraysJvmKt/contentDeepEquals  |  NullableReceiver(contentDeepEquals)
  kotlin/collections/ArraysKt___ArraysJvmKt/contentEquals  |  NullableReceiver(contentEquals)  [x9 variants]
  kotlin/collections/unsigned/UArraysKt___UArraysKt/contentEquals  |  NullableReceiver(contentEquals)  [x4 variants]
  kotlin/text/StringsKt__StringsJVMKt/contentEquals  |  NullableReceiver(contentEquals)  [x2 variants]

--- OperatorName (13 cases) ---
  arrow/core/AtomicMemoizationCache/get-impl  |  OperatorName(get-impl)
  arrow/core/AtomicMemoizationCache/set-impl  |  OperatorName(set-impl)
  arrow/core/ConcurrentMapMemoizationCache/get-impl  |  OperatorName(get-impl)
  arrow/core/ConcurrentMapMemoizationCache/set-impl  |  OperatorName(set-impl)
  arrow/core/NonEmptyList/get-impl  |  OperatorName(get-impl)
  kotlin/UByteArray/get-w2LRezQ  |  OperatorName(get-w2LRezQ)
  kotlin/UByteArray/set-VurrAj0  |  OperatorName(set-VurrAj0)
  kotlin/UIntArray/get-pVg5ArA  |  OperatorName(get-pVg5ArA)
  kotlin/UIntArray/set-VXSXFK8  |  OperatorName(set-VXSXFK8)
  kotlin/ULongArray/get-s-VKNKU  |  OperatorName(get-s-VKNKU)
  kotlin/ULongArray/set-k8EXiF4  |  OperatorName(set-k8EXiF4)
  kotlin/UShortArray/get-Mh2AYeg  |  OperatorName(get-Mh2AYeg)
  kotlin/UShortArray/set-01HTLdE  |  OperatorName(set-01HTLdE)

--- MissingFacadeClass (8 cases) ---
  kotlin/text/StringsKt___StringsJvmKt/elementAt
  kotlin/text/StringsKt___StringsJvmKt/max
  kotlin/text/StringsKt___StringsJvmKt/maxWith
  kotlin/text/StringsKt___StringsJvmKt/min
  kotlin/text/StringsKt___StringsJvmKt/minWith
  kotlin/text/StringsKt___StringsJvmKt/sumOf  [x2 variants]
  kotlin/text/StringsKt___StringsJvmKt/toSortedSet

--- MissingFacadeMethod (4 cases) ---
  kotlin/io/ByteStreamsKt/inputStream  [x2 variants]
  kotlin/text/StringsKt___StringsKt/zip
  kotlin/text/StringsKt___StringsKt/zipWithNext
```

---

## Expected vs Actual Breakdown

| Category | CONTEXT.md estimate | Actual (4-jar) | Delta | Explanation |
|----------|--------------------|--------------------|-------|-------------|
| MissingFacadeClass | 6 | 8 | +2 | sumOf has 2 parameter overloads (BigDecimal/BigInteger) |
| OperatorName | 4 | 13 | +9 | CONTEXT.md counted only get-impl/set-impl; full pipeline includes 8 UArray mangled ops + 5 arrow classes |
| MissingFacadeMethod | 4 | 4 | 0 | Exact match |
| NullableReceiver | 2 | 16 | +14 | CONTEXT.md counted only contentEquals; full count includes contentDeepEquals + all typed array overloads + UArray variants |
| **Total** | **16** | **41** | **+25** | All delta from 4-jar scope (CONTEXT.md was stdlib-only estimate) |

The CONTEXT.md estimate (6/4/4/2 = 16) appears to have been a **stdlib-only, single-jar count**. The 4-jar production pipeline adds:
- Arrow-core: 5 OperatorName (3 arrow classes)
- UArray overloads: 8 OperatorName get/set mangled operators
- Array typed overloads for contentEquals: 13 additional NullableReceiver

The MilestoneGateTest comments confirm the 4-jar expected baselines: NullableReceiver ~20, OperatorName ~13, MissingFacadeClass ~8, MissingFacadeMethod ~4.

---

## Scope Boundaries

**DO-NOT-REOPEN: OverloadConflict (28 cases) — 100% structural per Phase 15-02 investigation.**
See `.planning/phases/15-success-gate/15-02-OverloadConflict-INVESTIGATION.md`.
All 28 production OverloadConflict cases arise from Kotlin return-type overloads within a single
containingClass (Groups A/B in the investigation). The JVM/Scala type system cannot represent these
as distinct overloads. OverloadConflict is correctly classified as inherent (isAvoidable = false).

**In-scope (this phase, avoidable side): MissingFacadeClass, MissingFacadeMethod, OperatorName, NullableReceiver.**

**Also-in-scope (plan 19.1-03): DeprecatedRemoved, FacadeReplacedByOrNull — emission, not investigation.**

---

## Case-by-case Verdicts

### MissingFacadeClass (8 cases, all from `kotlin/text/StringsKt___StringsJvmKt`)

**Root cause analysis:**

`skipContainingClasses` in `CodeGenerator.scala:1192` marks the entire class as skip-worthy.
The stated reason is "JVM-only class; static methods not exposed as extension function delegates."
This is **partially correct**: javap confirms `StringsKt___StringsJvmKt` is a real classfile with
some statics AND some metadata-only (inline) entries.

javap output for `kotlin.text.StringsKt___StringsJvmKt`:
```
public static final java.util.SortedSet<java.lang.Character> toSortedSet(java.lang.CharSequence);   // REAL static
public static final java.lang.Character max(java.lang.CharSequence);                                  // REAL static
public static final java.lang.Character maxWith(java.lang.CharSequence, java.util.Comparator);        // REAL static
public static final java.lang.Character min(java.lang.CharSequence);                                  // REAL static
public static final java.lang.Character minWith(java.lang.CharSequence, java.util.Comparator);        // REAL static
// no elementAt static     <- inline function: appears in @kotlin.Metadata d2 but no JVM static
// no sumOf static         <- inline function: appears in @kotlin.Metadata d2 but no JVM static
```

Skipped methods breakdown:
- `toSortedSet` — real static `SortedSet<Character> toSortedSet(CharSequence)` **exists** in classfile
- `max` — real static `Character max(CharSequence)` **exists** in classfile
- `maxWith` — real static `Character maxWith(CharSequence, Comparator)` **exists** in classfile
- `min` — real static `Character min(CharSequence)` **exists** in classfile
- `minWith` — real static `Character minWith(CharSequence, Comparator)` **exists** in classfile
- `elementAt` — **inline function only**; in Kotlin metadata d2 annotation but no JVM static generated
- `sumOf` (x2 BigDecimal/BigInteger variants) — **inline functions only**; same reason

**Verdict detail:**

The `skipContainingClasses` entry for `StringsKt___StringsJvmKt` was added to skip the whole class
because some methods are missing. But **5 of the 8 methods DO have real statics**. The correct fix
is NOT a whole-class skip, but to:
1. Remove the `StringsKt___StringsJvmKt` entry from `skipContainingClasses`.
2. Add the 3 actually-missing methods (`elementAt`, `sumOf` x2) to `missingJvmClassMethods`.

The 5 methods with real statics (`toSortedSet`, `max`, `maxWith`, `min`, `minWith`) can then generate.

Note: `max`/`maxWith`/`min`/`minWith` on CharSequence are fine to generate — they are NOT in the
`deprecatedRemovedMethods` table (those are on `ArraysKt___ArraysJvmKt` and `CollectionsKt___CollectionsJvmKt`,
not on the text StringsKt family). They remain valid Kotlin 2.1 CharSequence extensions.

| Case | containingClass | method | JVM static exists? | Root cause | Verdict | Action for 19.1-02 |
|------|-----------------|--------|--------------------|------------|---------|---------------------|
| 1 | StringsKt___StringsJvmKt | toSortedSet | YES | Over-broad skipContainingClasses entry | fix-in-place | Remove class from skipContainingClasses; method generates normally |
| 2 | StringsKt___StringsJvmKt | max | YES | Over-broad skipContainingClasses entry | fix-in-place | Same |
| 3 | StringsKt___StringsJvmKt | maxWith | YES | Over-broad skipContainingClasses entry | fix-in-place | Same |
| 4 | StringsKt___StringsJvmKt | min | YES | Over-broad skipContainingClasses entry | fix-in-place | Same |
| 5 | StringsKt___StringsJvmKt | minWith | YES | Over-broad skipContainingClasses entry | fix-in-place | Same |
| 6 | StringsKt___StringsJvmKt | elementAt | NO | Kotlin inline function; no JVM static | defer-with-rationale | Move to missingJvmClassMethods: `("kotlin/text/StringsKt___StringsJvmKt","elementAt") -> "inline function; no JVM static"` |
| 7 | StringsKt___StringsJvmKt | sumOf (BigDecimal) | NO | Kotlin inline function; no JVM static | defer-with-rationale | Move to missingJvmClassMethods: `("kotlin/text/StringsKt___StringsJvmKt","sumOf") -> "inline function variants; no JVM static"` |
| 8 | StringsKt___StringsJvmKt | sumOf (BigInteger) | NO | Kotlin inline function; no JVM static | defer-with-rationale | Same key as case 7 (same method name, different types handled by dedup) |

**Net effect:** Remove `StringsKt___StringsJvmKt` from `skipContainingClasses` (CodeGenerator.scala:1195).
Add `("kotlin/text/StringsKt___StringsJvmKt","elementAt")` and `("kotlin/text/StringsKt___StringsJvmKt","sumOf")`
to `missingJvmClassMethods` (CodeGenerator.scala:1180). This converts 5 fix-in-place skips to generated methods.
Remaining 3 are correctly placed in MissingFacadeMethod (structural: inline-only, no JVM static exists).

Also remove `StringsKt__StringsJvmKt` (single underscore) from `skipContainingClasses` if the same pattern
applies. javap shows this class does NOT exist in the jar (`Error: class not found`), so the entry is
dead code. Remove it (CodeGenerator.scala:1193).

---

### MissingFacadeMethod (4 cases)

| Case | containingClass | name | Root cause | Verdict | Action for 19.1-02 |
|------|-----------------|------|------------|---------|---------------------|
| 1 | kotlin/io/ByteStreamsKt | inputStream (variant 1) | `inputStream` is an inline function in Kotlin that inlines to `ByteArrayInputStream(bytes, offset, length)`. javap of ByteStreamsKt shows it in Kotlin metadata d2 annotation (`"inputStream","","offset","","length"`) but no JVM static method exists. | defer-with-rationale | Retain in missingJvmClassMethods (CodeGenerator.scala:1181); SkipReason.MissingFacadeMethod correctly models this; no isAvoidable flip needed — keep avoidable=true as the skip represents a recoverable gap (a shim could be written); document in SKIP-INVESTIGATION.md |
| 2 | kotlin/io/ByteStreamsKt | inputStream (variant 2) | Same as case 1; the two entries represent the 2-argument form `inputStream(offset, length)` which appears separately from the 0-arg form in metadata. Both are inline-only. | defer-with-rationale | Same as case 1; both map to the same missingJvmClassMethods key |
| 3 | kotlin/text/StringsKt___StringsKt | zip | Kotlin metadata exposes a 1-param `zip(transform: (Char, Char) -> R)` form. JVM facade expects a `Function2` which requires a proper bridge generator (STRETCH-05, v3 scope). | defer-with-rationale | Retain in missingJvmClassMethods (CodeGenerator.scala:1182); STRETCH-05 deferred; no action in 19.1-02 |
| 4 | kotlin/text/StringsKt___StringsKt | zipWithNext | Kotlin metadata exposes 0-param form but JVM method requires `Function2` transform param. Same bridge generator requirement as zip (STRETCH-05, v3 scope). | defer-with-rationale | Retain in missingJvmClassMethods (CodeGenerator.scala:1183); no action in 19.1-02 |

All 4 MissingFacadeMethod cases are structural deferrals. The `isAvoidable = true` classification is
**intentionally preserved** to maintain visibility — these are theoretically fixable with enough work
(inline shim for inputStream; Function2 bridge generator for zip/zipWithNext). Do NOT flip to inherent.
The MilestoneGateTest tolerance `< 10` already accounts for these.

---

### OperatorName (13 cases)

**Root cause analysis:**

`hasOperatorName` at `CodeGenerator.scala:1342` filters any method whose name starts with `get-` or `set-`
or contains `$`. This is a blanket filter designed to exclude mangled Kotlin operator names that would
produce invalid Scala identifiers.

The 13 cases split into two subgroups:

**Subgroup A — UArray mangled operators (8 cases: kotlin/UByteArray, UShortArray, UIntArray, ULongArray):**
Methods: `get-w2LRezQ(byte[], int): byte`, `set-VurrAj0(byte[], int, byte)` (and analogues for each array type).
These are the `operator fun get(index: Int): UByte` / `operator fun set(index: Int, value: UByte)` members
of Kotlin unsigned array inline classes. The name mangling (e.g., `-w2LRezQ`) is a Kotlin internal hash
to avoid JVM name collisions with `Object.get` semantics.

Generating these would require:
- Demangling: calling them `get(index: Int): UByte` / `set(index: Int, value: UByte)` in Scala
- Return/param type: `UByte` maps to `Array[Byte]` underlier — but UByte is itself an inline class
  backed by `Byte`. The actual JVM return type is `byte`, but Scala type should be `kotlin.UByte = Byte`.
  Getting this right requires the WrapperGenerator relay pattern already in use for `isEmpty-impl` etc.
- Conflict: the Scala built-in `Array[Byte]` already has `.apply(index)` (same as `get`) and `update`
  (same as `set`). Exposing `get(index)` extension would shadow built-in array access.

javap confirms the statics exist: `get-w2LRezQ(byte[], int): byte` etc. But they are inline class
member function statics — they belong in the WrapperGenerator relay path, not the CodeGenerator
extension path. The current relay for UByteArray only generates `isEmpty` and `getSize`.

Generating via relay IS feasible but requires: (a) extending WrapperGenerator to emit `get`/`set`
relay methods for UArray types, (b) avoiding conflict with Scala Array built-in, (c) using correct
Kotlin type aliases as return types. This is non-trivial and involves WrapperGenerator changes.

**Subgroup B — Arrow inline class operator members (5 cases):**
Methods: `get-impl(List<E>, int): E` on `arrow.core.NonEmptyList`, and `get-impl`/`set-impl` on
`AtomicMemoizationCache` and `ConcurrentMapMemoizationCache`.

These are:
- `NonEmptyList.get-impl`: the `operator fun get(index: Int): E` — indexed access on NEL
- `AtomicMemoizationCache.get-impl` / `set-impl`: the `get(K)` and `set(K, V)` methods on the
  `MemoizationCache` interface — these are NOT operators in the Kotlin sense, they're interface
  method implementations that happen to have mangled `-impl` names as inline class statics.

For `NonEmptyList.get-impl`: This is `get(index: Int): E` — feasible to generate as
`extension (self: java.util.List[E]) def get(index: Int): E` but would shadow `java.util.List.get`.

For `AtomicMemoizationCache`/`ConcurrentMapMemoizationCache`: `get(K): V` and `set(K, V): V`
are interface-required methods. The `-impl` suffix is standard inline class static pattern.
These could be useful but their receiver types (AtomicReference[Map[K,V]], ConcurrentMap[K,V])
are the underlying JVM types — calling these directly from Scala is uncommon.

| Case | name | containingClass | Root cause | Verdict | Action for 19.1-02 |
|------|------|-----------------|------------|---------|---------------------|
| 1 | get-w2LRezQ | kotlin/UByteArray | UByte indexed access; WrapperGenerator relay path, not extension path; Scala Array.apply conflict | defer-with-rationale | `isAvoidable` stays true (WrapperGenerator extension is feasible); reduce MilestoneGateTest OperatorName threshold from <20 to reflect actual floor; document as STRETCH for WrapperGenerator in future milestone |
| 2 | set-VurrAj0 | kotlin/UByteArray | Same as above | defer-with-rationale | Same |
| 3 | get-pVg5ArA | kotlin/UIntArray | UInt indexed access; same pattern | defer-with-rationale | Same |
| 4 | set-VXSXFK8 | kotlin/UIntArray | Same | defer-with-rationale | Same |
| 5 | get-s-VKNKU | kotlin/ULongArray | ULong indexed access; same pattern | defer-with-rationale | Same |
| 6 | set-k8EXiF4 | kotlin/ULongArray | Same | defer-with-rationale | Same |
| 7 | get-Mh2AYeg | kotlin/UShortArray | UShort indexed access; same pattern | defer-with-rationale | Same |
| 8 | set-01HTLdE | kotlin/UShortArray | Same | defer-with-rationale | Same |
| 9 | get-impl | arrow/core/NonEmptyList | NEL indexed access; `get` shadows java.util.List.get; WrapperGenerator path | defer-with-rationale | `isAvoidable` stays true; same rationale as UArray; WrapperGenerator future work |
| 10 | get-impl | arrow/core/AtomicMemoizationCache | Interface impl static; receiver is AtomicReference[Map]; uncommon to call from Scala | defer-with-rationale | `isAvoidable` stays true; document as low-value skip — rarely called from Scala |
| 11 | set-impl | arrow/core/AtomicMemoizationCache | Interface impl static; same pattern | defer-with-rationale | Same |
| 12 | get-impl | arrow/core/ConcurrentMapMemoizationCache | Interface impl static; receiver is ConcurrentMap; uncommon | defer-with-rationale | Same |
| 13 | set-impl | arrow/core/ConcurrentMapMemoizationCache | Same | defer-with-rationale | Same |

All 13 OperatorName cases are **defer-with-rationale**. No fix-in-place cases.

The `hasOperatorName` filter is correct as written — the issue is not the filter, but that these
are inline class operator statics that require WrapperGenerator changes, not CodeGenerator changes.
`isAvoidable = true` is preserved for visibility. The MilestoneGateTest threshold update in 19.1-04
should tighten OperatorName from `< 20` to `≤ 13` (the current floor is exactly 13).

---

### NullableReceiver (16 cases)

**Root cause analysis:**

Filter at `CodeGenerator.scala:190`:
```scala
Option.when(ext.receiverType.isNullable && ext.parameters.nonEmpty)(SkipReason.NullableReceiver(ext.name))
```

This catches extension functions where the receiver type is nullable AND the function has parameters.
(No-arg nullable extensions already generate correctly via nullable extension blocks — NULL-01..03.)

**Subgroup A — Array content comparisons (10 cases, ArraysKt___ArraysJvmKt):**
Methods: `contentDeepEquals(other: Array<out T>?): Boolean` and `contentEquals(other: Array<out T>?): Boolean`
across 9 typed array overloads (Boolean/Byte/Char/Double/Float/Int/Long/Short/Object).

javap investigation: These methods appear in Kotlin metadata (`d2` annotation) for
`ArraysKt___ArraysJvmKt` but NO static method exists in the classfile for these.
This is because `contentEquals` is an `@kotlin.jvm.JvmName`-annotated inline function
in Kotlin stdlib that delegates to `java.util.Arrays.equals`. The `inline` annotation
prevents any JVM static from being generated in the facade class.

This means these 10 cases have a **double problem**: (1) nullable receiver (which the filter catches
first), AND (2) no JVM static exists (they're inline). Even if we fixed the nullable receiver
handling, there would be no static to dispatch to. They are structurally ungeneratable.

**Subgroup B — UArray content comparisons (4 cases, UArraysKt___UArraysKt):**
Methods: `contentEquals` for UIntArray/ULongArray/UByteArray/UShortArray.

javap confirms: `UArraysKt___UArraysKt` DOES have mangled statics:
```
contentEquals-KJPZfPQ(int[], int[]): boolean    (UIntArray)
contentEquals-lec5QzE(long[], long[]): boolean   (ULongArray)
contentEquals-kV0jMPg(byte[], byte[]): boolean   (UByteArray)
contentEquals-FGO6Aew(short[], short[]): boolean (UShortArray)
```
These are JVM mangled names (`@JvmName` annotation). The receiver in Kotlin metadata is `UIntArray?`
(nullable). These DO have real statics — but the mangle name means they'd need a dispatch helper.
The nullable receiver is also a real constraint — the Kotlin function accepts `null` as receiver and
returns `false` if either side is null.

**Subgroup C — CharSequence contentEquals (2 cases, StringsKt__StringsJVMKt):**
Methods: `contentEquals(other: CharSequence): Boolean` and `contentEquals(other: StringBuffer): Boolean`.

javap confirms `StringsKt__StringsJVMKt` has real statics:
```
contentEquals(CharSequence, CharSequence): boolean
contentEquals(CharSequence, StringBuffer): boolean
```
Kotlin metadata marks the RECEIVER as `CharSequence?` (nullable). These DO have real statics
and would be generatable if nullable receivers were supported.

**Per CONTEXT.md decision:** NullableReceiver with-args is deferred to v3 scope (SKIP-04).
The `isAvoidable = true` classification is preserved to keep the gap visible.

| Case | containingClass | name | JVM static exists? | Root cause | Verdict | Action for 19.1-02 |
|------|-----------------|------|--------------------|------------|---------|---------------------|
| 1 | ArraysKt___ArraysJvmKt | contentDeepEquals | NO (inline only) | Nullable receiver + no JVM static | defer-with-rationale | No action; isAvoidable stays true; MilestoneGateTest threshold update |
| 2-10 | ArraysKt___ArraysJvmKt | contentEquals (9 variants) | NO (inline only) | Nullable receiver + no JVM static | defer-with-rationale | Same |
| 11-14 | UArraysKt___UArraysKt | contentEquals (4 variants) | YES (mangled name) | Nullable receiver + mangled JVM name | defer-with-rationale | UArray contentEquals IS feasible with nullable receiver support; leave for v3; isAvoidable=true |
| 15-16 | StringsKt__StringsJVMKt | contentEquals (2 variants) | YES | Nullable receiver (CharSequence?) | defer-with-rationale | Fix IF nullable receiver support added; v3 scope; isAvoidable=true preserved |

All 16 NullableReceiver cases are **defer-with-rationale**. No fix-in-place cases in v2.2 scope.

The recommended action for 19.1-02 is: leave `NullableReceiver.isAvoidable = true`, update
MilestoneGateTest threshold to accurately reflect the current floor (`≤ 16` in isolation).
Note: MilestoneGateTest currently uses `< 30` as tolerance; tightening to `≤ 16` in 19.1-04 is correct.

---

## Action list for 19.1-02 (fix-in-place cases)

- [ ] `CodeGenerator.scala:1192-1197` — Remove `"kotlin/text/StringsKt___StringsJvmKt"` entry from `skipContainingClasses` (methods `toSortedSet`, `max`, `maxWith`, `min`, `minWith` have real JVM statics that can generate)
- [ ] `CodeGenerator.scala:1192-1197` — Remove `"kotlin/text/StringsKt__StringsJvmKt"` (single underscore) entry from `skipContainingClasses` (class does NOT exist in the jar — dead code entry)
- [ ] `CodeGenerator.scala:1180-1186` — Add to `missingJvmClassMethods`:
  ```scala
  ("kotlin/text/StringsKt___StringsJvmKt", "elementAt") -> "inline function; no JVM static generated",
  ("kotlin/text/StringsKt___StringsJvmKt", "sumOf") -> "inline function (BigDecimal/BigInteger variants); no JVM static generated",
  ```

Net result: 5 MissingFacadeClass cases convert to generated extensions; 3 move to MissingFacadeMethod.

---

## Action list for 19.1-02 (defer-with-rationale / threshold updates)

- [ ] MissingFacadeMethod (4 cases): No change. Entries already correct in `missingJvmClassMethods`. Keep `isAvoidable = true`. No isAvoidable flip.
- [ ] OperatorName (13 cases): No code changes. `hasOperatorName` filter is correct. Keep `isAvoidable = true`. Update MilestoneGateTest GATE-01b OperatorName threshold from `< 20` to `≤ 13` (exact current floor).
- [ ] NullableReceiver (16 cases): No code changes. Keep `isAvoidable = true`. Update MilestoneGateTest GATE-01b NullableReceiver threshold from `< 30` to `≤ 16` (exact current floor in isolation).
- [ ] MissingFacadeClass (remaining 3 cases: elementAt + sumOf x2): Move to `missingJvmClassMethods`. `isAvoidable = true` (MissingFacadeMethod). No isAvoidable flip for the category.

The `isAvoidable = false` flip to the category level is NOT proposed for any of the above because:
1. Some cases within each category ARE theoretically fixable (just not in v2.2 scope).
2. Flipping the whole category to inherent would hide legitimate future work.
3. The honest approach per CONTEXT.md is to document structural cases individually, not reclassify the enum.

---

## Expected post-fix avoidable count

Starting point: **41 avoidable** (4-jar pipeline baseline)

Fix-in-place actions:
- Remove 5 MissingFacadeClass cases (toSortedSet, max, maxWith, min, minWith on StringsKt___StringsJvmKt) → they convert to generated methods, leaving the avoidable pool

Defer-with-rationale / re-classification:
- 3 cases (elementAt, sumOf x2) move from MissingFacadeClass to MissingFacadeMethod (still avoidable, just correctly categorized)
- 0 cases removed from avoidable total by isAvoidable flips

**Post-fix expected avoidable count: 41 - 5 = 36**

Breakdown after fix:
- NullableReceiver: 16 (unchanged)
- OperatorName: 13 (unchanged)
- MissingFacadeMethod: 4 + 3 = 7 (3 moved from MissingFacadeClass)
- MissingFacadeClass: 8 - 5 - 3 = 0 (5 fixed, 3 reclassified to MissingFacadeMethod)

The avoidable count decreases from 41 to **36** because 5 methods now generate (are no longer skipped).
The MissingFacadeClass category reaches **0 avoidable** (SKIP-01 satisfied for this category).

This count (36) becomes the target for SKIP-08 / MilestoneGateTest GATE-01a threshold in plan 19.1-04.

**Note for plan 19.1-03:** DeprecatedRemoved (8) and FacadeReplacedByOrNull (2) are currently
`isAvoidable = false` (inherent). Plan 19.1-03 flips them to avoidable=true AND implements
@deprecated emission, so the avoidable count increases by 10 before plan 19.1-04 tightens the gate.
The final gate threshold in 19.1-04 should be: `≤ 36 + 10 = 46` avoidable BEFORE emission,
but after emission those 10 stop being skipped (they get @deprecated generated methods), so
the net avoidable after 19.1-02 + 19.1-03 emission is back to **≤ 36**.

---

## SKIP Requirements Status

| Requirement | Description | Status after 19.1-02 |
|-------------|-------------|----------------------|
| SKIP-01 | MissingFacadeClass avoidable → 0 | SATISFIED (5 fixed, 3 reclassified to MissingFacadeMethod) |
| SKIP-02 | MissingFacadeMethod reclassification | DEFERRED (all structural; zip/zipWithNext/inputStream inherently ungenerable in v2.2) |
| SKIP-03 | OperatorName reclassification | DEFERRED (all defer-with-rationale; WrapperGenerator changes needed for UArray ops) |
| SKIP-04 | NullableReceiver reclassification | DEFERRED (v3 scope per CONTEXT.md decision; contentEquals inline-only issue) |
