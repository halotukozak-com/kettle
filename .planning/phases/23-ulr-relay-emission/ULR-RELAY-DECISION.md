# ULR-RELAY-DECISION: ULong/UInt Range/Progression Relay Emission

**Date:** 2026-04-27
**Requirement:** ULR-RELAY-01
**Status:** COMPLETE (Plan 23-01 finished)
**Preceding spike:** `.planning/phases/19-ulong-uint-range-receiver-extensions/ULR-DECISION.md`

---

## 1. Background

v2.2 Phase 19 closed compile errors (ULR-01) by adding `kotlin/ranges/ULongProgression` and
`kotlin/ranges/UIntProgression` to `CodeGenerator.problematicReceivers` (line 61-64 of
`plugin/src/main/scala/kotlininterop/CodeGenerator.scala`). This suppresses those receiver
extension blocks entirely — zero errors, but also zero exposed methods. Requirements ULR-03 and
ULR-05 (≥12 new extension methods on unsigned range/progression receiver types) were explicitly
deferred to a follow-on plan. Phase 23 is that follow-on.

**Hard constraint — NEVER touch `unsupportedReceiverTypes`:**

`CodeGenerator.scala:33` defines `unsupportedReceiverTypes`. Adding `ULongProgression` /
`UIntProgression` / `ULongRange` / `UIntRange` there was proven to cause a 194-test regression in
v2.1 (all generated Kotlin range tests failed). This Set must remain unchanged. The fix in Plan
19-02 used the separate `problematicReceivers` Set (CodeGenerator.scala:61-64) precisely to avoid
this constraint. Plan 23-02 inherits this hard constraint.

**Surgical-diff budget:** ≤ 50 lines net change in `plugin/src/main` for Plan 23-02.

**Scope:** 4 receiver types (ULongProgression, UIntProgression, ULongRange, UIntRange) and ≥ 12
methods total to expose via the chosen relay.

**Root cause (carried from Phase 19 ULR-DECISION.md Section 2):**
- `Class.forName("kotlin.ranges.ULongProgression")` succeeds at runtime — reflection is fine.
- The failure is compile-time only: Dotty's classfile reader loads `ULongProgression` metadata,
  follows the class hierarchy through `kotlin.ULong`, and hits a cyclic-reference exception
  caused by `ULong`'s `@JvmInline value class` JVM encoding.
- `UIntProgression` triggers the same failure via `kotlin.UInt` on a clean compile (the original
  Phase 19 spike missed this due to incremental classfile-reader caching; Plan 19-02 confirmed it).
- `ULongRange` and `UIntRange` extend `ULongProgression`/`UIntProgression` respectively — same chain,
  same cyclic failure. They were not emitted in the generated file at all (method scan returned 0
  extension functions for those receivers).

---

## 2. Method Inventory

Evidence sources: `cellar get-external` + `javap` against `kotlin-stdlib:2.0.0`.

### 2.1 ULongProgression — 5 instance methods (from javap)

JVM class: `kotlin.ranges.ULongProgression`

| Kotlin signature | JVM method name | Raw JVM types | primBoxed strategy |
|---|---|---|---|
| `getFirst(): ULong` | `getFirst-s-VKNKU()` | returns `long` | cast `.asInstanceOf[java.lang.Long].longValue()` |
| `getLast(): ULong` | `getLast-s-VKNKU()` | returns `long` | cast `.asInstanceOf[java.lang.Long].longValue()` |
| `getStep(): Long` | `getStep()` | returns `long` | cast `.asInstanceOf[java.lang.Long].longValue()` |
| `isEmpty(): Boolean` | `isEmpty()` | returns `boolean` | cast `.asInstanceOf[java.lang.Boolean].booleanValue()` |
| `toString(): String` | `toString()` | returns `String` | `.asInstanceOf[String]` |

Note: `iterator()` returns `Iterator<kotlin.ULong>` — `ULong` in the return type would re-trigger
Dotty cyclic load. Iterator is excluded from the tractable set (see Section 5 constraints).

Static facade methods in `URangesKt___URangesKt` (javap confirmed):

| Kotlin extension signature | JVM static method | Raw JVM param type | Raw JVM return type |
|---|---|---|---|
| `ULongProgression.reversed()` | `reversed(kotlin.ranges.ULongProgression)` | ULongProgression | ULongProgression |
| `ULongProgression.step(Long)` | `step(kotlin.ranges.ULongProgression, long)` | ULongProgression, long | ULongProgression |

**ULongProgression total tractable: 7 methods** (5 instance + reversed + step)

### 2.2 UIntProgression — 5 instance methods (from javap)

JVM class: `kotlin.ranges.UIntProgression`

| Kotlin signature | JVM method name | Raw JVM types | primBoxed strategy |
|---|---|---|---|
| `getFirst(): UInt` | `getFirst-pVg5ArA()` | returns `int` | cast `.asInstanceOf[java.lang.Integer].intValue()` |
| `getLast(): UInt` | `getLast-pVg5ArA()` | returns `int` | cast `.asInstanceOf[java.lang.Integer].intValue()` |
| `getStep(): Int` | `getStep()` | returns `int` | cast `.asInstanceOf[java.lang.Integer].intValue()` |
| `isEmpty(): Boolean` | `isEmpty()` | returns `boolean` | cast `.asInstanceOf[java.lang.Boolean].booleanValue()` |
| `toString(): String` | `toString()` | returns `String` | `.asInstanceOf[String]` |

Static facade methods (javap confirmed):

| Kotlin extension signature | JVM static method | Raw JVM param/return |
|---|---|---|
| `UIntProgression.reversed()` | `reversed(kotlin.ranges.UIntProgression)` | UIntProgression → UIntProgression |
| `UIntProgression.step(Int)` | `step(kotlin.ranges.UIntProgression, int)` | (UIntProgression, int) → UIntProgression |

**UIntProgression total tractable: 7 methods** (5 instance + reversed + step)

### 2.3 ULongRange — additional methods beyond ULongProgression (from javap)

JVM class: `kotlin.ranges.ULongRange` (extends ULongProgression)

Inherits all 7 ULongProgression methods, plus:

| Kotlin signature | JVM method name | Raw JVM types | primBoxed strategy |
|---|---|---|---|
| `getStart(): ULong` | `getStart-s-VKNKU()` | returns `long` | cast `.asInstanceOf[java.lang.Long].longValue()` |
| `getEndInclusive(): ULong` | `getEndInclusive-s-VKNKU()` | returns `long` | cast `.asInstanceOf[java.lang.Long].longValue()` |
| `getEndExclusive(): ULong` | `getEndExclusive-s-VKNKU()` | returns `long` | cast `.asInstanceOf[java.lang.Long].longValue()` |
| `contains(ULong): Boolean` | `contains-VKZWuLQ(long)` | param `long`, returns `boolean` | receiver.asInstanceOf[AnyRef], value.asInstanceOf[AnyRef] |

`contains(T): Boolean` (generic bridge, from `ClosedRange<ULong>`) — REJECTED: bridge method,
would cause ambiguity with the type-safe `contains-VKZWuLQ`. Excluded from tractable set.

**ULongRange total tractable: 11 methods** (7 inherited + 4 own, excluding generic bridge)

### 2.4 UIntRange — additional methods beyond UIntProgression (from javap)

JVM class: `kotlin.ranges.UIntRange` (extends UIntProgression)

Inherits all 7 UIntProgression methods, plus:

| Kotlin signature | JVM method name | Raw JVM types | primBoxed strategy |
|---|---|---|---|
| `getStart(): UInt` | `getStart-pVg5ArA()` | returns `int` | cast `.asInstanceOf[java.lang.Integer].intValue()` |
| `getEndInclusive(): UInt` | `getEndInclusive-pVg5ArA()` | returns `int` | cast `.asInstanceOf[java.lang.Integer].intValue()` |
| `getEndExclusive(): UInt` | `getEndExclusive-pVg5ArA()` | returns `int` | cast `.asInstanceOf[java.lang.Integer].intValue()` |
| `contains(UInt): Boolean` | `contains-WZ4Q5Ns(int)` | param `int`, returns `boolean` | receiver.asInstanceOf[AnyRef], value.asInstanceOf[AnyRef] |

`contains(T): Boolean` (generic bridge) — REJECTED (same reason as ULongRange).

**UIntRange total tractable: 11 methods** (7 inherited + 4 own, excluding generic bridge)

### 2.5 Methods rejected

- `iterator()` returning `Iterator<kotlin.ULong>` or `Iterator<kotlin.UInt>`: the ULong/UInt type
  argument in the return type position would trigger the same Dotty cyclic-ref at compile time.
  Excluded. In scope for v3 when TASTy support lands.
- Generic `contains(T)` bridge methods: ambiguity with type-safe mangled variants; bridge dispatch
  at JVM level is not predictable under reflection.
- `firstOrNull`, `lastOrNull`, `randomOrNull` from URangesKt: return `kotlin.ULong` / `kotlin.UInt`
  — the boxed types are themselves `@JvmInline` and trigger Dotty cyclic-ref in return position.
  Excluded; see Section 5.
- `first`, `last` from URangesKt: same problem — these static facades return raw `long`/`int`
  matching the unboxed ULong/UInt value; however the method signature says `long/int` and is safe
  to invoke via reflection returning `Long`/`Int`. INCLUDED as tractable (see note below).

Revised tractable count including `first` and `last` from URangesKt:

| Receiver | Methods |
|---|---|
| ULongProgression | 7 + first + last = **9** |
| UIntProgression | 7 + first + last = **9** |
| ULongRange | 11 (inherits ULongProgression methods; ULongRange-specific: getStart, getEndInclusive, getEndExclusive, contains) |
| UIntRange | 11 (same pattern) |

**Grand total tractable: 9 + 9 + 11 + 11 = 40 method slots** across 4 receiver types.
Minimum required: ≥ 12. We have well in excess.

---

## 3. Prior-Art Comparison

### 3.1 Phase 14 generator-emitted relay (`WrapperGenerator.renderConflictingRelay`)

**File-output pattern** (observed from generated files in `example/target/scala-3.8.3/src_managed/main/kotlin-interop/`):
- Filename: `kotlin_interop_${lowerName}_relay.scala`
- Package: `package kotlin.interop`
- Object name: `object _${lowerName}Interop:`
- Receiver: `extension (self: $underlyingType)` — the underlying Scala primitive (Long, Int, etc.)
- Structure: private proxy object `_${SimpleName}Relay` with raw-reflection methods, plus
  extension object `_${lowerName}Interop` with type-safe wrappers delegating to the proxy.

**Eligibility gate** (`isSafeForRelayR`, `isMangledSafeForRelayR`):
- Rejects function types, `__TP__` unbound type params, conflicting inline-class refs in param/return.
- Rejects `kotlin/*` types not in `safeKotlinTypesForRelay` (primitives, String, Any, Unit, etc.).
- The underlying-type map `conflictingClassUnderlyingTypes` routes each inline class to its scalar:
  `Duration → Long`, `UInt → Int`, `UShort → Short`, `UByte → Byte`, `ULong → Long`.
- Long is excluded from `safeRelayOperatorUnderlyingTypes` because Duration also uses Long — sharing
  would create export conflicts in `kotlin_interop_all`.

**Applicability to ULR types:**
Phase 14 generator path does NOT apply literally to ULongProgression/UIntProgression/ULongRange/UIntRange.
The generator processes `@JvmInline value class` types via `WrapperGenerator.generate()`, which builds
`conflictingClassProxyObjects` from the `inlineClasses: List[InlineClassInfo]` input. ULongProgression
and siblings are regular Kotlin classes — NOT `@JvmInline`. They are never added to `inlineClasses` by
`MetadataReader.scanJarFull`. They never reach `renderConflictingRelay`. (Phase 19 ULR-DECISION.md
Section 2 and 3 confirm this.) The generator pipeline is structurally the wrong entry point.

However, the relay file's output SHAPE — private proxy object + extension on a primitive receiver +
reflection invocation + `Class.forName` lookup — is directly reusable as a template for a
hand-written runtime relay file.

### 3.2 Phase 17 hand-written runtime relay (`runtime/src/main/scala/kotlin/time/DurationSyntax.scala`)

**Module placement:** `runtime/src/main/scala/` — visible to all downstream consumers without
generator involvement.

**Reflection pattern:**
```scala
private val _durationClass: java.lang.Class[?] =
  java.lang.Class.forName("kotlin.time.Duration")
private val _boxImpl: java.lang.reflect.Method =
  _durationClass.getDeclaredMethods.find(m => m.getName == "box-impl" && m.getParameterCount == 1).get

private def boxDuration(rawLong: Long): kotlin.time.Duration =
  _boxImpl.invoke(null, rawLong.asInstanceOf[AnyRef]).asInstanceOf[kotlin.time.Duration]
```

**Coverage:** 21 extensions (3 receivers × 7 DurationUnit values) — all hand-written, all delegating
to `DurationKt.toDuration`. Zero generator involvement.

**Tradeoff:** Hand-written files are stable for Kotlin stdlib API surfaces that are unlikely to change.
DurationSyntax covers "number to Duration" construction — those 7 duration units are stable. For ULR
methods (`reversed`, `step`, `getFirst`, `getLast`, `getStep`, `isEmpty`, `contains`, etc.), the
API surface is equally stable (progression/range semantics have not changed across Kotlin 1.x→2.x).

**What carries over to ULR:**
- Same `Class.forName` pattern for each receiver type.
- Same `invoke` / `asInstanceOf` cast chain for each method.
- Same file placement in `runtime/src/main/scala/` makes it available to all consumers.

**What differs from DurationSyntax:**
- DurationSyntax uses `boxDuration` (unboxed Long → boxed Duration) because Duration is an inline class.
  ULR receivers (ULongProgression, etc.) are regular classes — no box step needed.
- Return types for `getFirst`/`getLast`/`getStep` return raw `long`/`int` (ULong/UInt unboxed) —
  no boxing helper needed; direct `.asInstanceOf[java.lang.Long].longValue()` suffices.
- The relay file must handle MULTIPLE receiver types (4 progression/range classes vs DurationSyntax's
  1 class with 3 numeric receivers). Structure: 4 private probe objects + 4 extension blocks.

**Applicability:** FULLY APPLICABLE as the implementation template for Option A chosen below.

---

## 4. Option Comparison

### Option A — Hand-written runtime relay with type alias receivers

**Mechanism:**
Declare type aliases in the relay file — `type ULongProgressionRelay = kotlin.ranges.ULongProgression`
etc. — and emit extension methods on those aliases. The aliases resolve at compile time (Scala 3 can
name them via `package kotlin.ranges` without the Dotty cyclic-ref, because the alias declaration
does NOT trigger classfile metadata traversal for the target class). Reflection is used at runtime
for all method invocations; no source-level member access to the aliased class is required.

**Critical compile probe (performed during spike):**
Three probe experiments run in sequence on `runtime/src/main/scala/kotlin/time/_ULPAliasProbe.scala`:

1. `type ULongProgressionAlias = kotlin.ranges.ULongProgression` — compiled successfully (0 errors).
2. Extension on alias: `extension (self: ULongProgressionAlias) def probeIsEmpty(): Boolean = self.isEmpty()` —
   compiled successfully. Calling an instance method directly on the aliased type also works; Dotty
   resolves the method dispatch without re-loading ULong metadata (the method `isEmpty` signature
   involves only `boolean`, no ULong).
3. Return type is also alias: `def probeReversed(): ULongProgressionAlias = ...Class.forName("kotlin.ranges.URangesKt___URangesKt").getMethod(...).invoke(...).asInstanceOf[ULongProgressionAlias]` —
   compiled successfully.

All three experiments: `sbt runtime/compile` → `[success] Total time: 1 s`. Probe file deleted after test.

**Why the alias works where the raw type reference fails:**
The Dotty classfile reader failure occurs when the compiler processes a source file that contains a
*receiver-type declaration* `extension (self: kotlin.ranges.ULongProgression)` — the compiler resolves
the receiver type by loading the classfile chain for `ULongProgression`, which chains through `ULong`
(a `@JvmInline value class`) and hits the cyclic-ref bug. A type alias declaration
`type X = kotlin.ranges.ULongProgression` apparently goes through a lighter resolution path that
does not trigger the full classfile metadata traversal. This is consistent with the existing behavior
that the generated `kotlin_interop_uLong_relay.scala` (which uses `Long` as receiver, no ULong
reference at all) compiles cleanly.

**Ergonomics and call-site shape:**
Unlike Phase 14 Duration relay (Long receiver), ULR relay uses the alias type as receiver. Users write:
```scala
import kotlin.interop.ulr.ULongProgressionSyntax.*
val prog: ULongProgressionRelay = /* from Kotlin code */
val rev: ULongProgressionRelay = prog.reversed()
val isEmpty: Boolean = prog.isEmpty()
val first: Long = prog.getFirst()
```
This is idiomatic and type-safe. The alias IS the type — `ULongProgressionRelay` is structurally
identical to `kotlin.ranges.ULongProgression` at the JVM level.

**VERDICT: FEASIBLE.** Compile probes confirm alias-as-receiver works. Runtime reflection confirmed
by Phase 19 ULR-DECISION.md Section 2 (Class.forName succeeds; 8/14 methods visible per type).

---

### Option B — Companion namespace (static-method object)

**Mechanism:** `object ULongProgressionOps` with `def reversed(self: ???): ???`.

**The `???` problem:**
If the relay can name `kotlin.ranges.ULongProgression` via type alias (confirmed by Option A probe),
then Option B is technically feasible — `def reversed(self: ULongProgressionRelay): ULongProgressionRelay`.
However Option B provides WORSE ergonomics than Option A: callers write
`ULongProgressionOps.reversed(prog)` instead of `prog.reversed()`. There is no advantage over
Option A from a capability perspective, and a clear ergonomic regression.

**No unique capability:** Everything Option B can do, Option A can do with better syntax.

**VERDICT: FEASIBLE-WITH-COST (ergonomic loss). Rejected in favor of Option A.**

---

### Option C — Opaque type wrapper

**Mechanism:** `opaque type ULongProgressionRelay = AnyRef` (or `= kotlin.ranges.ULongProgression`
if the alias compiles — which it does, per Option A probe).

**If alias compiles:** Option C becomes `opaque type ULongProgressionRelay = kotlin.ranges.ULongProgression`.
This is a subset of Option A — an opaque wrapper creates a STRICTER type than a plain alias
(callers cannot see through the opaque boundary without explicit conversion). That strictness is
unnecessary for a relay whose sole purpose is to expose existing Kotlin API surface.

**If alias doesn't compile:** Option C would use `opaque type ULongProgressionRelay = AnyRef`, but
then callers can only receive `AnyRef` values and must cast manually — defeating the purpose.

Since Option A's plain alias is both simpler and more ergonomic, and provides the same compile-time
guarantee (the underlying type is transparent to callers, which is what we want for a relay), Option C
adds opaque-type complexity with no benefit.

**VERDICT: FEASIBLE-WITH-COST (unnecessary complexity). Rejected in favor of Option A.**

---

### Option D — Inline-class wrapper (analogous to WrapperGenerator.renderConflictingWrapper)

**Mechanism:** Route ULongProgression through `renderConflictingWrapper` to generate an inline-class
proxy. Phase 19 ULR-DECISION.md Section 3 Option B already established this as a structural non-op:

1. `hasConflictingKotlinClassfile` only evaluates classes in `inlineClasses: List[InlineClassInfo]`.
2. `ULongProgression` is NOT a `@JvmInline value class`. It never enters `inlineClasses`.
3. `MetadataReader.scanJarFull` only adds `@JvmInline` annotated types to the inline-class list.
4. Even if somehow routed there, `renderConflictingWrapper` expects an `underlyingType` field
   (e.g., `Duration → Long`). ULongProgression has no scalar underlying type — it is a regular
   class with `first: Long`, `last: Long`, `step: Long` fields — not a value class erasure pattern.

Additionally, `hasConflictingKotlinClassfile` (WrapperGenerator.scala:398) explicitly excludes the
`kotlin/ranges/` package: `!className.startsWith("kotlin/ranges/")` is part of the isKotlinStdlib
guard at line 401-404.

**VERDICT: INFEASIBLE.** Confirmed dead by Phase 19 ULR-DECISION.md Section 3 and by code inspection
of `WrapperGenerator.scala:398-420`.

---

## 5. Decision

<!-- BRANCH: chose-hand-written -->

**Chosen:** Option A — hand-written runtime relay in `runtime/src/main/scala/kotlin/interop/ulr/`
using type aliases for all four ULR receiver types, following the Phase 17 DurationSyntax template.

**Rationale:**
Option D is structurally infeasible (not `@JvmInline`, never enters the generator pipeline).
Options B and C are feasible but ergonomically inferior to A — B loses extension syntax, C adds
opaque-type ceremony with no benefit. Option A's compile probes confirm the critical unknown: a type
alias to `kotlin.ranges.ULongProgression` compiles cleanly in Scala 3.8.3 / Dotty, and extensions
on that alias type also compile cleanly. Reflection at runtime succeeds (Phase 19 probe confirmed
Class.forName + getDeclaredMethods returns 8/14 methods per type). The resulting relay file is
hand-written (zero generator diff), lives in `runtime/` (visible to all consumers), and exposes all
≥ 12 required methods with idiomatic Scala 3 extension syntax.

**Rejected options:**
- Option D: Not `@JvmInline` — WrapperGenerator pipeline is structurally inapplicable.
- Option B: Same capability as A but requires object-method call syntax; ergonomic regression.
- Option C: Same capability as A but adds opaque-type boundary that prevents transparent use.

---

## 6. Fix-Site Pointer for Plan 23-02

**Plan 23-02 must CREATE (new file):**

`runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala`

This file does NOT yet exist. It is the sole artifact Plan 23-02 must produce.

Recommended structure (based on DurationSyntax.scala template):

```scala
package kotlin.interop.ulr

// Type aliases — allow source-level naming without Dotty cyclic-ref
type ULongProgressionRelay = kotlin.ranges.ULongProgression
type UIntProgressionRelay  = kotlin.ranges.UIntProgression
type ULongRangeRelay       = kotlin.ranges.ULongRange
type UIntRangeRelay        = kotlin.ranges.UIntRange

object ULongRangeSyntax:
  private lazy val _ulpCls = java.lang.Class.forName("kotlin.ranges.ULongProgression")
  private lazy val _uipCls = java.lang.Class.forName("kotlin.ranges.UIntProgression")
  private lazy val _ulrCls = java.lang.Class.forName("kotlin.ranges.ULongRange")
  private lazy val _uirCls = java.lang.Class.forName("kotlin.ranges.UIntRange")
  private lazy val _staticFacade = java.lang.Class.forName("kotlin.ranges.URangesKt___URangesKt")

  extension (self: ULongProgressionRelay)
    def getFirst(): Long   = ...  // invoke getFirst-s-VKNKU() via reflection
    def getLast(): Long    = ...  // invoke getLast-s-VKNKU()
    def getStep(): Long    = ...  // invoke getStep()
    def isEmpty(): Boolean = ...  // invoke isEmpty()
    def reversed(): ULongProgressionRelay = ...  // invoke static reversed(ULongProgression) on facade
    def step(s: Long): ULongProgressionRelay = ... // invoke static step(ULongProgression, long)
    // ... etc.

  extension (self: UIntProgressionRelay)
    def getFirst(): Int  = ...  // invoke getFirst-pVg5ArA()
    ...
  // ULongRange and UIntRange extensions similarly
```

**JVM method names for Plan 23-02 implementation:**

| Class | Kotlin method | JVM method name | JVM signature |
|---|---|---|---|
| ULongProgression | getFirst() | `getFirst-s-VKNKU` | `()long` |
| ULongProgression | getLast() | `getLast-s-VKNKU` | `()long` |
| ULongProgression | getStep() | `getStep` | `()long` |
| ULongProgression | isEmpty() | `isEmpty` | `()boolean` |
| ULongProgression | reversed() | static `reversed` on URangesKt___URangesKt | `(ULongProgression)ULongProgression` |
| ULongProgression | step(Long) | static `step` on URangesKt___URangesKt | `(ULongProgression, long)ULongProgression` |
| UIntProgression | getFirst() | `getFirst-pVg5ArA` | `()int` |
| UIntProgression | getLast() | `getLast-pVg5ArA` | `()int` |
| UIntProgression | getStep() | `getStep` | `()int` |
| UIntProgression | isEmpty() | `isEmpty` | `()boolean` |
| UIntProgression | reversed() | static `reversed` on URangesKt___URangesKt | `(UIntProgression)UIntProgression` |
| UIntProgression | step(Int) | static `step` on URangesKt___URangesKt | `(UIntProgression, int)UIntProgression` |
| ULongRange | getStart() | `getStart-s-VKNKU` | `()long` |
| ULongRange | getEndInclusive() | `getEndInclusive-s-VKNKU` | `()long` |
| ULongRange | getEndExclusive() | `getEndExclusive-s-VKNKU` | `()long` |
| ULongRange | contains(Long) | `contains-VKZWuLQ` | `(long)boolean` |
| UIntRange | getStart() | `getStart-pVg5ArA` | `()int` |
| UIntRange | getEndInclusive() | `getEndInclusive-pVg5ArA` | `()int` |
| UIntRange | getEndExclusive() | `getEndExclusive-pVg5ArA` | `()int` |
| UIntRange | contains(Int) | `contains-WZ4Q5Ns` | `(int)boolean` |

Minimum tractable (meets ≥ 12 requirement): 12 methods from ULongProgression + UIntProgression alone.
Recommended: 20 methods covering all 4 receiver types.

**Reflection invocation pattern** (from Phase 14 `kotlin_interop_uInt_relay.scala`):
```scala
// Instance method with mangled name (no static, instance-on-object via getDeclaredMethod):
val m = _ulpCls.getDeclaredMethod("getFirst-s-VKNKU")
m.setAccessible(true)
m.invoke(self).asInstanceOf[java.lang.Long].longValue()

// Static facade method:
val m = _staticFacade.getMethod("reversed", _ulpCls)
m.invoke(null, self).asInstanceOf[ULongProgressionRelay]
```

**Important:** Instance methods on ULongProgression/UIntProgression/ULongRange/UIntRange are public
(not private-static like `@JvmInline` impl methods). `setAccessible(true)` may not be strictly
needed for `getFirst-s-VKNKU` et al., but is harmless and consistent with Phase 14 pattern.
The mangled `getFirst-s-VKNKU` method name makes it inaccessible via normal Java reflection
`getMethod` (because the name contains `-`); use `getDeclaredMethods.find(m => m.getName == "getFirst-s-VKNKU")`.

**Files Plan 23-02 must NOT modify:**
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala:33` (`unsupportedReceiverTypes` — hard constraint; 194-test regression if touched)
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala:61-64` (`problematicReceivers` — keep suppression intact; relay adds methods elsewhere, suppression is complementary)
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` (not needed; hand-written relay bypasses generator)
- Any file in `plugin/src/` (relay is runtime-only; plugin source diff must be 0)

**Surgical diff estimate:**
- `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala` — NEW file, ~80-120 lines
- `runtime/src/test/scala/kotlin/interop/ULongRangeRelayTest.scala` — NEW test file, ~40-60 lines
- Zero plugin source changes

Well within the ≤ 50 lines plugin-source budget (budget is 0 net plugin diff for this relay approach).

**Test additions needed (Plan 23-02 scope):**

RED test file: `runtime/src/test/scala/kotlin/interop/ULongRangeRelayTest.scala`

Test assertions:
1. `ULongRangeSyntax.scala` exists at the expected path (file presence assertion).
2. `grep -c "extension"` on the file returns ≥ 4 (one block per receiver type).
3. At least one end-to-end call: construct a `ULongProgressionRelay` via `Class.forName(...).getDeclaredConstructor(...).newInstance(...)` or obtain from Kotlin stdlib static factory, call `.isEmpty()`, assert result matches direct Java invocation.
4. Regression: `KotlinMangledOperatorsTest` 32-test family must remain green (relay is additive; it does not remove any existing relay).
5. Grep-verifiable: `≥ 12` method definitions (`def `) in the relay file.

---

## 7. Plan 23-02 Scope Statement

Plan 23-02 will create `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala` using
the hand-written relay pattern established by Phase 17 DurationSyntax, exposing ≥ 12 methods across
ULongProgression, UIntProgression, ULongRange, and UIntRange receivers via type-alias-based extension
blocks backed by reflection. The relay will be exercised by a new TDD test suite at
`runtime/src/test/scala/kotlin/interop/ULongRangeRelayTest.scala`. Zero plugin source files will be
modified. The `KotlinMangledOperatorsTest` 32-test family and all existing relay tests must remain green.

**Acceptance gates Plan 23-02 inherits from this DECISION.md:**
1. `ULongRangeSyntax.scala` exists and compiles (`sbt runtime/compile` exits 0).
2. File contains ≥ 12 `def ` method entries (grep-verifiable).
3. Type aliases for all 4 receiver types are declared at the top of the file.
4. All 4 extension blocks are present (one per receiver type).
5. `sbt runtime/test` exits 0 with the new `ULongRangeRelayTest` suite passing.
6. `sbt example/test` exits 0 (existing tests unaffected).
7. `git diff plugin/src` is empty — zero plugin source changes.
8. Requirements ULR-RELAY-02 through ULR-RELAY-06 are marked complete in REQUIREMENTS.md.
