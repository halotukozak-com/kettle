# Phase 17 — Value Class & Unsigned Primitive Target-Shape & Ship-or-Refuse Verdict

**Measured:** 2026-09-03 against the pinned `kotlin-compiler:2.4.0` and `scala3-compiler_3` (both matrix
legs, `3.8.4` and `3.3.8`, run sequentially), via
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt` (10 tests) and
`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ValueClassGroundTruthTest.kt` (4 tests).

**This note carries NO requirement ID.** VALCLASS-01 / VALCLASS-02 are ticked only by the closing plan
17-04. 17-02 / 17-03 / 17-04 grep for the machine-readable verdict lines below and branch on them without
re-measuring.

target shape: erase-everywhere

valclass-01 route: ship

valclass-02 route: rides-01

valclass scope: functions

iface-impl guard: targeted

Nothing else in this file is load-bearing for automation — the tables and fact sections are the human
record of how each verdict line was derived from a measured value.

---

## Decision rules (each verdict line, derived — not freehanded)

### Table A → the target-shape verdict (`erase-everywhere`)

| Condition | Rule needs | Measured |
|-----------|-----------|----------|
| `stretch` / `raw` at a direct non-nullable param/return position erase to the underlying in the real compiled descriptor (`BOX_VS_ERASE_MATRIX`) | yes | **yes** — `stretch-WBzxQrk(D)D`, `raw-WBzxQrk(D)D`; both param and return collapse to `D` |
| the real compiled method is reachable by `startsWith("<name>-") && endsWith(<erased descriptor>)` with exactly ONE match (`MANGLED_METHOD_HAS_UNMANGLED_BRIDGE == false`, or the bridge has a different descriptor) | yes | **yes** — `MANGLED_METHOD_HAS_UNMANGLED_BRIDGE == false`; `ValueClassIrProbeTest.realMember()` (`singleOrNull { it.name == base || it.name.startsWith("$base-") }`) resolved exactly one candidate per function on `MetersKt` / `NameKt` / `UnsignedKt` / `OrdinalKt` |
| `opaque type` needs new `Scala3TreePickler` `OPAQUE` support (`NATIVE_OPAQUE_TYPEDEF_TAGS` carries a flag byte Kettle never emits) | expected `yes` | **yes** — native `opaque type Meters = Double` pickles `[TYPEDEF, IDENTtpt, TYPEREF, TERMREFpkg, OPAQUE]`; `OPAQUE` is tag `35`; `grep -n 'opaque\|OPAQUE' kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` → **0 hits** |

**Rule:** rows 1–2 both `yes` → `target shape: erase-everywhere`. Row 3 `yes` confirms `opaque` would be
genuinely new, risky pickler work on the milestone's last feature phase — additional weight against it, not
required for the verdict. `AnyVal` is strictly worse (Scala's own erasure/boxing rules to reconcile with
kotlinc's). Neither the "kotlinc boxes everywhere → `refuse`" branch nor the "team wants the name surfaced
→ `opaque` ROADMAP deviation" branch fires.

### Table B → the VALCLASS-01 route verdict (`ship`)

| Condition | Required for `ship` | Measured |
|-----------|---------------------|----------|
| the target-shape verdict is `erase-everywhere` (or `opaque`) | yes | **yes** — `erase-everywhere` (Table A) |
| the mangled-name `.class` scan yields exactly one candidate for `stretch` and for `greet` (`String` underlying) | yes | **yes** — `stretch-WBzxQrk(D)D` unique on `MetersKt`; `greet-u2C2qPs(Ljava/lang/String;)Ljava/lang/String;` unique on `NameKt` |
| `runtimeBacking.skipped` would be empty — no `private`+synthetic public-bridge ambiguity | yes | **yes** — the only `private`+synthetic member is the real `<init>(D)V`; its name never collides with a `stretch-`/`greet-` prefix scan, and there is no unmangled public bridge |

**Rule:** all `yes` → `valclass-01 route: ship`. No position in the fixture is problematic (param and
return both erase; no `ship-partial`), and row 1 is not `no` (no `refuse-better-diagnostic`).

### Table C → the VALCLASS-02 route verdict (`rides-01`)

| Condition | Measured |
|-----------|----------|
| `UINT_IR_MATCHES_SOURCE_VC == true` — `kotlin.UInt` exposes `constructor-impl` / `box-impl` / `unbox-impl` + a single underlying field the same way a source value class does | **yes** — measured via ASM read of `kotlin/UInt`, `kotlin/ULong`, `kotlin/UByte`, `kotlin/UShort` from the pinned kotlin-stdlib 2.4.0 jar (see § Unsigned primitives) |
| `addU` / `wideU` / `byteU` / `shortU` real descriptors are `(II)I` / `(J)J` / `(B)B` / `(S)S` and the erased-underlying allowlist covers `kotlin.Int` / `Long` / `Byte` / `Short` | **yes** — `addU-feOb9K0(II)I`, `wideU-VKZWuLQ(J)J`, `byteU-7apg3OU(B)B`, `shortU-xj2QHRw(S)S`; all four mangled + erased exactly like `Meters`'s own functions |

**Rule:** both `yes` → `valclass-02 route: rides-01` — 17-03 is a small guards-plus-fixtures plan reusing
17-02's mechanism unchanged. Row 1 is not `no` (no `own-table` hardcoded `kotlin.UInt → kotlin.Int`
mapping needed); `valclass-01 route:` is `ship` (not `refuse-better-diagnostic`), so VALCLASS-02 is not
forced to refuse either.

### Table D → the interface-impl guard verdict (`targeted`)

| Condition | Measured |
|-----------|----------|
| `IFACE_VC_DETECTABLE_FROM_CLASSFILE == true` AND `classSymbol.owner.superTypes` is reachable in `IrType.toKTypeRef` | **yes** — `kettle/sample/Ordinal`'s compiled `.class` carries `java/lang/Comparable` in its `interfaces` list; `classSymbol.owner` is an `IrClass` whose `.superTypes` is an ordinary always-populated property already read on the SAME `owner` by `IrModuleExtractor.extractClass` (`irClass.superTypes.partition { it.isInterfaceType() }`) — no not-yet-run phase, no lowering dependency |

**Rule:** `yes` → `iface-impl guard: targeted` — 17-03 reads `classSymbol.owner.superTypes` in
`IrType.toKTypeRef` (or `mapClassDef`) and refuses a value class with any non-`kotlin.Any` supertype with a
located diagnostic. It is NOT a `documented-hole`.

**Surprising measured fact recorded for completeness (does not change the verdict):** `bump(o: Ordinal):
Ordinal` STILL compiles to an erased, mangled `bump-3ee8mFU(I)I` — direct-position erase is NOT suppressed
merely because `Ordinal` implements `Comparable<Ordinal>`. Interface-implementing value classes are kept
refused in v1.1 because `17-CONTEXT.md`'s deferred list says so (a scope decision), not because the
table-stakes erase would functionally fail for an ordinary top-level function. The guard exists to refuse
the cases where boxing genuinely *would* occur (passing `Ordinal` where a `Comparable[Ordinal]` is
expected, calling `compareTo` through the interface) which Kettle's table-stakes scope never reaches
anyway.

### `valclass scope: functions`

Per `17-RESEARCH.md` Open Question 4 and the DEFARG-01 / DEFARG-03 "top-level only, documented" precedent:
the fixture is entirely top-level functions (→ `ModuleFacadeRuntimeBacking`). A class-member value-class
function would additionally need `PlainAccessorRuntimeBacking` / direct-root patching plus the same
mangled-name resolution there — deferred, documented as a follow-up. So the scope verdict is `functions`,
not `functions+members`.

---

## kotlinc value-class ABI (kotlin 2.4.0)

### `kettle/sample/Meters` — `@JvmInline value class Meters(val v: Double)`

`interfaces: []`. Field: `v : D` (`private final`, `0x12`). Full declared method set (name+descriptor,
sorted), verbatim from ASM:

```
<init>(D)V                                    private synthetic          (0x1002)
box-impl(D)Lkettle/sample/Meters;             public static final synthetic (0x1019)
constructor-impl(D)D                          public static              (0x9)
equals(Ljava/lang/Object;)Z                   public                     (0x1)
equals-impl(DLjava/lang/Object;)Z             public static              (0x9)
equals-impl0(DD)Z                             public static final        (0x19)
getV()D                                       public final               (0x11)
hashCode()I                                   public                     (0x1)
hashCode-impl(D)I                             public static              (0x9)
toString()Ljava/lang/String;                  public                     (0x1)
toString-impl(D)Ljava/lang/String;            public static              (0x9)
unbox-impl()D                                 public final synthetic     (0x1011)
```

Measured facts beyond `ValueClassAcceptanceTest`'s pre-2026-08-29 KDoc: the real `<init>` is
`private`+`synthetic` (not merely `private`); `constructor-impl` returns the **unboxed** underlying `D`
(not `Lkettle/sample/Meters;`); a public instance `getV()D` getter for the `val` exists; public instance
`equals`/`hashCode`/`toString` delegate to their `-impl` static twins; `box-impl` and `unbox-impl` are
both `synthetic`.

### `kettle/sample/Name` — `@JvmInline value class Name(val s: String)`

Same `-impl` shape with `Ljava/lang/String;` substituted for `D` (ABI is underlying-type-agnostic):

```
<init>(Ljava/lang/String;)V
box-impl(Ljava/lang/String;)Lkettle/sample/Name;
constructor-impl(Ljava/lang/String;)Ljava/lang/String;
equals(Ljava/lang/Object;)Z
equals-impl(Ljava/lang/String;Ljava/lang/Object;)Z
equals-impl0(Ljava/lang/String;Ljava/lang/String;)Z
getS()Ljava/lang/String;
hashCode()I
hashCode-impl(Ljava/lang/String;)I
toString()Ljava/lang/String;
toString-impl(Ljava/lang/String;)Ljava/lang/String;
unbox-impl()Ljava/lang/String;
```

### Box-vs-erase matrix (`BOX_VS_ERASE_MATRIX`, verbatim)

The five `kettle/sample/VCKt`-hosted top-level functions, as the exact compiled `name+descriptor` ASM
reads back, plus whether the name is kotlinc-mangled (`-<hash>` suffix):

```
stretch -> stretch-WBzxQrk(D)D [mangled=true; direct param+return both ERASE to underlying D]
raw -> raw-WBzxQrk(D)D [mangled=true; param m:Meters ERASEs to D, return was already Double]
boxNullable -> boxNullable-ZHXpzh4(Lkettle/sample/Meters;)Lkettle/sample/Meters; [mangled=true; nullable position BOXES to Lkettle/sample/Meters;]
inList -> inList(Ljava/util/List;)I [mangled=false; List<Meters> generic position erases via ordinary Java generics, no value-class-specific mangle]
asAny -> asAny-WBzxQrk(D)Ljava/lang/Object; [mangled=true; direct param position still ERASEs to D even though the function's OWN return type is Any]
```

Every `-<hash>` mangled name seen in the fixture:

| Function | Real compiled name+descriptor |
|----------|-------------------------------|
| `stretch` | `stretch-WBzxQrk(D)D` |
| `raw` | `raw-WBzxQrk(D)D` |
| `asAny` | `asAny-WBzxQrk(D)Ljava/lang/Object;` |
| `boxNullable` | `boxNullable-ZHXpzh4(Lkettle/sample/Meters;)Lkettle/sample/Meters;` |
| `inList` | `inList(Ljava/util/List;)I` — **not mangled** |
| `greet` (`Name`) | `greet-u2C2qPs(Ljava/lang/String;)Ljava/lang/String;` |
| `label` (`Name`) | `label-u2C2qPs(Ljava/lang/String;)Ljava/lang/String;` |
| `bump` (`Ordinal`) | `bump-3ee8mFU(I)I` |
| `first` (`Names`) | `first-PEs3938(Ljava/util/List;)Ljava/lang/String;` |
| `addU` | `addU-feOb9K0(II)I` |
| `wideU` | `wideU-VKZWuLQ(J)J` |
| `byteU` | `byteU-7apg3OU(B)B` |
| `shortU` | `shortU-xj2QHRw(S)S` |

Key derived facts:
- The mangle hash depends on the **erased value-class parameter shape**, not the full descriptor:
  `stretch`, `raw`, `asAny` all share `-WBzxQrk` (all take one non-nullable `Meters` → `D`), regardless of
  their different return descriptors.
- A **nullable** `Meters?` parameter BOXES (`Lkettle/sample/Meters;`) and takes a distinct suffix
  (`-ZHXpzh4`).
- A value class in **generic position** (`List<Meters>`) is NOT mangled at all — ordinary Java generic
  erasure already collapses it, no signature clash to disambiguate.
- **`MANGLED_METHOD_HAS_UNMANGLED_BRIDGE == false`** — `MetersKt` declares no plain unmangled `stretch(...)`
  alongside `stretch-WBzxQrk`. Pitfall 2's ambiguity risk does not materialize for this fixture. The
  `.class`-scan resolution in 17-02 is a clean single-match.

---

## Unsigned primitives

Measured via ASM read of `kotlin/UInt`, `kotlin/ULong`, `kotlin/UByte`, `kotlin/UShort` from the pinned
`kotlin-stdlib-2.4.0.jar`, plus the four user functions in `kettle/sample/UnsignedKt`.

**`UINT_IR_MATCHES_SOURCE_VC == true`.** Each stdlib unsigned class carries the SAME
`constructor-impl` / `box-impl` / `unbox-impl` / `equals-impl` / `hashCode-impl` / `toString-impl` set as a
source-defined value class, over a single private-final field named `data`:

| Type | `constructor-impl` descriptor | underlying | user fn real name+descriptor | mangled? |
|------|------------------------------|-----------|------------------------------|----------|
| `kotlin.UInt` | `(I)I` | `kotlin.Int` | `addU-feOb9K0(II)I` | yes |
| `kotlin.ULong` | `(J)J` | `kotlin.Long` | `wideU-VKZWuLQ(J)J` | yes |
| `kotlin.UByte` | `(B)B` | `kotlin.Byte` | `byteU-7apg3OU(B)B` | yes |
| `kotlin.UShort` | `(S)S` | `kotlin.Short` | `shortU-xj2QHRw(S)S` | yes |

**The one shape difference from a source value class** (does NOT affect the erase+mangle mechanism):
`kotlin.UInt` etc. do NOT expose a public `getData()I` getter — a `getData$annotations()` synthetic
annotation-holder is present instead. A source value class like `Meters` DOES expose `getV()D`. Kettle's
erase-everywhere design never surfaces a value-class getter, so this is immaterial to VALCLASS-02. The
IR-relevant read (`classSymbol.owner.primaryConstructor?.parameters?.singleOrNull { it.kind ==
IrParameterKind.Regular }?.type`) resolves from IR/metadata, not from bytecode getter presence, and the
functional proof — `addU`/`wideU`/`byteU`/`shortU` all mangle + erase exactly like `Meters`'s own
functions — is unambiguous.

Open Question 2 resolves **YES**: VALCLASS-02 rides VALCLASS-01's mechanism unchanged.

---

## Interface-implementing value class

`@JvmInline value class Ordinal(val v: Int) : Comparable<Ordinal>`:

- **`IFACE_VC_SUPERTYPES == ["java.lang.Comparable"]`** — `kettle/sample/Ordinal`'s compiled `.class`
  `interfaces` list is `[java/lang/Comparable]`.
- **`IFACE_VC_DETECTABLE_FROM_CLASSFILE == true`** — the interface survives to the JVM class file
  unconditionally; and `classSymbol.owner.superTypes` is reachable at `IrType.toKTypeRef` time (ordinary
  `IrClass` property, already read on the same `owner` by `IrModuleExtractor.extractClass`).
- `bump(o: Ordinal): Ordinal` real compiled descriptor: **`bump-3ee8mFU(I)I`** — erased to `int`,
  mangled. kotlinc does NOT box at the interface type for an ordinary direct-position function parameter.
- `Ordinal` also carries a `compareTo(Ljava/lang/Object;)I` `public synthetic bridge` plus a real mangled
  `compareTo-3ee8mFU(I)I` (instance) and `compareTo-3ee8mFU(II)I` (static) — the `Comparable` impl itself
  is name-mangled, which is exactly why passing `Ordinal` through the `Comparable` interface would require
  boxing and is out of table-stakes scope.

---

## Native opaque type reference (comparison only)

Real scalac's own `opaque type Meters = Double` (dumped by `ValueClassGroundTruthTest`, both legs, from
`kettle/ref/meters.tasty` — note the real path is `meters.tasty`, not `meters$.tasty`):

- **`NATIVE_OPAQUE_TYPEDEF_TAGS`** (preorder-flattened tags of the `Meters` member `TYPEDEF` inside the
  `meters$` module-class `TEMPLATE`): `[TYPEDEF(131), IDENTtpt(111), TYPEREF(117), TERMREFpkg(64),
  OPAQUE(35)]`.
- It pickles as a PLAIN type-alias `TYPEDEF` — `IDENTtpt` sugar over a `TYPEREF` to `scala.Double` — with
  a trailing **`OPAQUE` flag byte (tag 35)** as the only thing distinguishing it from a transparent alias.
  There is NO `TYPEBOUNDS` / `TYPEBOUNDStpt` node (a no-explicit-bounds `opaque type` carries the alias
  type directly). The enclosing `meters$` module-class `TEMPLATE` ALSO carries its own `OPAQUE` flag byte.
- Underlying node: `TYPEREF "Double"` under `TERMREFpkg "scala"` → **`scala.Double`**.
- `kettle.ref.MetersProbe.run` = `meters.raw(meters.stretch(meters.apply(3.0)))` executes on a real JVM to
  exactly **`6.0`** on both legs — the SAME round-trip value 17-02's `ValueClassAcceptanceTest` must
  reproduce through the ERASE path, with the Scala consumer writing `Double`, never `Meters`.

**Kettle is NOT emitting this shape.** `Scala3TreePickler` has never emitted tag 35 (`OPAQUE`); under
erase-everywhere the pickler only ever sees `Double` / `Int` / `String` where `Meters` / `UInt` appeared.
This dump is a written reference for a possible v2 that surfaces the value-class name, exactly like 13-01's
native-inner-class dump.

---

## Today's refusal (pinned)

`ValueClassIrProbeTest` pins the pre-17-02/17-03 behaviour:

- `stretch`, `raw` (and `addU`) each produce a located `w: Kettle: ... [@JvmInline value class; tracked as
  FUTURE-05]` diagnostic and are **genuinely absent from emitted TASTY** — a `-Werror` Scala consumer
  importing `kettle.sample.stretch` fails to compile (unresolved). **These three pins are EXPECTED to be
  INVERTED** by 17-02 (`stretch`, `raw`) and 17-03 (`addU`); a red there after those plans is the feature
  LANDING, not a regression. 17-04's regression guard does NOT include these three assertions in their
  current form.
- `first` (`Names`, non-primitive `List<String>` underlying) and `asAny` (`Any`-position value class) also
  produce located `FUTURE-05` diagnostics. **These two pins MUST STAY GREEN** after 17-02/17-03 — they are
  criterion-4 still-refused sub-cases.

---

## Consequences for 17-02 / 17-03 / 17-04

### 17-02 — VALCLASS-01 (`valclass-01 route:` is `ship`)

Files to touch:
- **`kettle-model/.../intermediate/KotlinDecls.kt`**: `KTypeRef` gains
  `valueClassUnderlying: KTypeRef? = null` (additive, defaulted — every existing caller unaffected).
- **`kettle-compiler-plugin/.../ir/IrModuleExtractor.kt`**: populate it in `IrType.toKTypeRef` from
  `classSymbol.owner.primaryConstructor?.parameters?.singleOrNull { it.kind == IrParameterKind.Regular }?.type?.toKTypeRef()`
  when `classSymbol.owner.isValue` (the `import org.jetbrains.kotlin.ir.util.primaryConstructor` is already
  present at `:45`). Measured reachable for a source value class AND for `kotlin.UInt`.
- **`kettle-mapper/.../Scala3TypeMapping.kt`**: a NEW `fun tableStakesValueClassUnderlying(ref): Scala3TypeRef?`
  helper — returns the mapped underlying `Scala3TypeRef` when `ref.isValueClass && !ref.isNullable && ref.valueClassUnderlying?.dottedName in
  VALUE_CLASS_UNDERLYING_ALLOWLIST` (allowlist = `kotlin.Int/Long/Short/Byte/Boolean/Char/Float/Double/String`,
  reuse the `BUILTINS` keys), else `null`. `unrepresentableConstruct` / `unrepresentableReason` KEEP
  refusing ALL value classes unchanged — so generic-position (`List<Meters>`) stays refused by
  construction (the erase is position-scoped, never a `toScala3` branch).
- **`kettle-mapper/.../KotlinToScala3Mapper.kt`**: call the helper at `mapFunction`'s return-type site
  (`~:1157`) and value-parameter site (`~:1227`) ONLY — `val eff = tableStakesValueClassUnderlying(t); if
  (eff != null) use eff else <existing unrepresentableReason path>`. Extension receiver / context param /
  primary-ctor param / property stay refused.
- **`kettle-tasty-emitter/.../classfile/RuntimeBackingSpec.kt` + `ModuleFacadeRuntimeBacking.kt`**: the
  forwarder gains a "host method name is kotlinc value-class-mangled" marker; the `.class` scan resolves
  the real name by `k.startsWith("${forwarder.name}-") && k.endsWith(forwarder.descriptor)` (the descriptor
  is already erased — `(D)D` etc.). Exactly-one match → emit the body; 0 or >1 → SKIP with a reason
  (populates `runtimeBacking.skipped`, which criterion 4 asserts empty for shipped sub-cases). Measured:
  the match is a clean single hit for `stretch` / `greet` (`MANGLED_METHOD_HAS_UNMANGLED_BRIDGE == false`).
- **`Scala3TreePickler.kt`: byte-identical.** No `OPAQUE`, no new node. Confirmed by the closing plan's
  golden-byte guard.
- `ValueClassAcceptanceTest`: flip the two `stretch`/`raw`-shaped refusal assertions to positive
  round-trip (`raw(stretch(3.0)) == 6.0`, dual-channel, `-Werror`); ADD a `String`-underlying
  (`value class Name(val s: String)`) round-trip.

### 17-03 — VALCLASS-02 (`valclass-02 route:` is `rides-01`) + still-refused guards

- Apply 17-02's mechanism to `kotlin.UInt` / `ULong` / `UByte` / `UShort` — the allowlist already covers
  `kotlin.Int` / `Long` / `Byte` / `Short`, and the IR read is measured-identical, so this is fixtures +
  a `UnsignedPrimitiveAcceptanceTest` (rung-3, fast leg), no `Scala3TypeMapping` special-casing.
- Add the still-refused guards (criterion 4): nullable value class (predicate `!ref.isNullable` — already
  in the helper); non-primitive underlying (the allowlist — `Names`/`NonEmptyList`/`Result` fail it);
  interface-implementing value class (**`iface-impl guard:` is `targeted`** — read
  `classSymbol.owner.superTypes` in `toKTypeRef`/`mapClassDef`, refuse when any supertype is not
  `kotlin.Any`); an explicit named `kotlin.Result` check whose diagnostic names `Result`.
- Keep `ValueClassIrProbeTest`'s `Names` / `asAny` `FUTURE-05` pins green.

### 17-04 — closing plan (only plan with `requirements: [VALCLASS-01, VALCLASS-02]`)

- Tick VALCLASS-01 / VALCLASS-02 `[x]` "Validated (fast leg)" (the fast-leg-provisional convention).
- Mandatory regression guard: `Scala3TreePicklerTest` golden bytes, all `*GroundTruthTest`,
  `TastyQueryReadBackTest`, `MirrorAcceptanceTest`, Phase 15 `IntersectionBoundGroundTruthTest`, Phase 16
  `Row27GroundTruthTest` — all byte-unmoved. `ARROW-COVERAGE-BASELINE.md` `@JvmInline value class` count
  unmoved at **111** (all `List`/collection-underlying, refused by the allowlist guard). Both Arrow
  acceptance tests green + unedited.
- Reconcile against the post-Phase-16 pickler (`Scala3TreePickler.primaryConstructor` change from
  GENINFER-02 must be unmoved).
- `./gradlew build --continue -PscalaTestVersion=3.8.4` green + both showcases rebuilt on the 3.8.4
  consumer leg.

---

## Still refused either way

Value class at a **generic** position (`List<Meters>`, `Box<Meters>`); at a **nullable** position
(`Meters?`); at an **`Any`** / type-parameter position; **non-primitive underlying** (`value class
Names(val all: List<String>)`, Arrow's `NonEmptyList` / `NonEmptySet` — the 111-strong
`ARROW-COVERAGE-BASELINE.md` cohort); **nested value class** (underlying `isValueClass` ∉ allowlist);
**interface-implementing value class** (`iface-impl guard: targeted` refuses it with a located
diagnostic — a scope decision per `17-CONTEXT.md`, even though the ground truth shows a direct-position
`bump(o: Ordinal)` would functionally erase); **`kotlin.Result<T>`** (explicit named check); **unsigned
arithmetic semantics** (a Scala consumer gets the raw round-trip value, never unsigned-correct addition);
**class-member / property / constructor-param** value-class positions (`valclass scope: functions` — the
`.class`-scan forwarder is `ModuleFacadeRuntimeBacking`-only for the shipped tick).
