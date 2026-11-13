# Phase 4: Data Classes & Enums - Research

**Researched:** 2026-08-02 **Domain:** Cross-compiler semantic translation — Kotlin IR data classes/enum classes → Scala
3 TASTY case classes/enums **Confidence:** HIGH (every TASTY shape claim below is either a byte-level measurement taken
directly from a real, pinned `scala3-compiler_3:3.8.4` in this environment, or a direct read of dotc's own synthesis
source (`SyntheticMembers.scala`, `Desugar.scala`, `DesugarEnums.scala`) fetched from `scala/scala3` master; every
Kotlin-IR claim is either a direct read of `JetBrains/kotlin` master source or an official kotlinlang.org doc. No claim
in this document rests on training-data recollection alone.)

<user_constraints>

## User Constraints (from CONTEXT.md)

### Locked Decisions

None — this phase has no user-facing/visual decisions. All implementation choices are at Claude's discretion, guided by:

- Research findings in `.planning/research/FEATURES.md` (data classes → case classes: "Kotlin auto-generates
  equals/hashCode/toString/copy/componentN; Scala case classes auto-generate
  equals/hashCode/toString/copy/unapply/productElement. The generated methods differ in name and shape... faithful
  emission means synthesizing genuine case-class-shaped TASTY members, not just copying Kotlin's synthetic methods
  as-is"; enum classes → Scala 3 enums: "direct conceptual match... much cleaner 1:1 mapping than sealed-class-hierarchy
  handling")
- Dependency note from `.planning/research/FEATURES.md`: data classes are also a prerequisite for Phase 5's sealed
  hierarchies (most real sealed subtypes are data classes) — get this right and general enough to be reused there, not
  narrowly special-cased for this phase alone
- Phase 3's general intermediate model and mapper (once it lands) — this phase extends that model with
  data-class/enum-specific extraction, not a parallel pipeline

### Claude's Discretion

Everything: exact extraction rules for `isData`/`ClassKind.ENUM_CLASS`, exact TASTY node shapes for synthetic members,
exact strategy for enum-entry-with-body-override translation (see Pitfall 1 below — no Scala 3 surface-syntax equivalent
exists to diff against).

### Deferred Ideas (OUT OF SCOPE)

- Sealed class/interface hierarchies (Phase 5) — this phase's data-class work is an explicit prerequisite, but
  sealed-hierarchy discovery/emission itself is out of scope here
- Extension functions, method-body translation — Phases 6-7
  </user_constraints>

<phase_requirements>

## Phase Requirements

| ID      | Description                                                                                                                                                                   | Research Support                                                                                                                                                                                                                                            |
|---------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| DATA-01 | Generated TASTY represents Kotlin data classes as genuine Scala 3 case classes (correct `copy`/`equals`/`hashCode`/`unapply` shape, not a copy of Kotlin's synthetic methods) | "Kotlin Data Class IR Shape", "Scala 3 Case Class TASTY Encoding" sections give the exact, measured/sourced member list and body shapes to synthesize; "Don't Hand-Roll" gives the exact `unapply` shape (identity, not `Option`)                           |
| DATA-02 | Generated TASTY represents Kotlin enum classes as Scala 3 enums                                                                                                               | "Kotlin Enum Class IR Shape", "Scala 3 Enum TASTY Encoding" sections give the exact, measured node shapes for both "simple" (parameterless) and "class" (parameterized/overridden) enum cases; Pitfall 1 flags the one open risk (per-entry body overrides) |

</phase_requirements>

## Summary

Both translations are "shape, not semantics" problems: Kotlin data classes and Scala 3 case classes already agree
conceptually (value-style equality, structural destructuring, defaulted `copy`), and Kotlin enum classes and Scala 3
enums already agree conceptually (closed set of singleton/class cases, optional per-entry state). The work is producing
the *exact* TASTY member list and body shape a real `scalac` would produce for the equivalent Scala 3 source — not
adapting Kotlin's own synthetic members, which have different names, different arity conventions, and are missing entire
protocol surfaces (`Product`, `Mirror.Product`/`Mirror.Sum`) that Scala 3 code (and macros/derivation that consume
`Mirror`) expect to find.

Kotlin's frontend (Fir2Ir) already generates `componentN`, `copy`, `equals`, `hashCode`, `toString` as real
`IrSimpleFunction` declarations — with bodies — before `IrGenerationExtension` ever runs, tagged with a checkable
`IrDeclarationOrigin.GENERATED_DATA_CLASS_MEMBER`. Kettle's extractor must detect `IrClass.isData` and this origin tag,
discard Kotlin's own bodies for these five methods, and instead synthesize the Scala-shaped equivalents from scratch —
while any *user-authored* `equals`/`hashCode`/`toString` override (Kotlin permits overriding these three but not `copy`/
`componentN`) must be preserved as real user logic (translated in Phase 7).

On the Scala 3 side, a real case class's parents are always `<explicit or AnyRef> with Product with Serializable`, the
class carries the `CASE` modifier flag, and it gets ten synthesized members beyond its declared body: `hashCode`,
`equals`, `canEqual`, `toString`, `productArity`, `productPrefix`, `productElement`, `productElementName`, `copy`, and
one `_N` selector per constructor parameter. The companion gets `apply`, `unapply` (critically: **not** `Option`
-returning — modern Scala 3's default is the identity function `unapply(x: C): C = x`, relying on the "irrefutable
product match" protocol, not Scala 2's `Option`-wrapping convention), `toString`, plus `Mirror.Product` support
(`MirroredMonoType` type alias, `fromProduct`, and an added `Mirror.Product` parent) and `writeReplace` for
serialization. All of this was captured either as byte-exact measurements from a real, pinned `scala3-compiler_3:3.8.4`
compile, or read directly from dotc's own synthesis source — see "Sources" for exactly which of each.

Scala 3 `enum` desugars, at the TASTY level, into a `sealed abstract class` (flags `ENUM | SEALED | ABSTRACT`) extending
`scala.reflect.Enum`, plus a companion `object` that is the actual case registry: each parameterless ("simple") case
becomes a `val` in the companion holding an anonymous-class singleton (`$new(ordinal, name)` factory), each
parameterized/overridden ("class") case becomes a genuine nested case class exactly like a Phase-4 data class, plus
`values`/`valueOf`/`fromOrdinal` scaffolding and `@scala.annotation.internal.Child` annotations on the sealed root for
separate-compilation exhaustiveness (same mechanism `PITFALLS.md` already flags for Phase 5's sealed hierarchies).
Kotlin's `enum class` maps case-by-case onto this shape via `IrEnumEntry` (`initializerExpression` = constructor args,
`correspondingClass` = non-null only when the entry has an anonymous-class body) — a clean, near-1:1 correspondence,
**except** for one real gap: Scala 3's `case` shorthand syntax cannot itself express a per-entry body override
(confirmed by direct compile-error testing, not just docs), whereas Kotlin explicitly allows this for *any* entry
regardless of arity. Since Kettle emits TASTY directly rather than going through dotc's parser, this is not a blocking
gap — it's a "no golden source to diff against" flag: Kettle should represent **every** Kotlin enum entry (whether or
not it has a body) using the "class case" TASTY shape (a genuine per-entry case class/singleton with an `ordinal`
override and any extra members), which is measured and case-class-shaped, rather than attempting to replicate the
simple-case `$new`-shared-anonymous-class shape for entries that need overrides.

**Primary recommendation:** Treat data-class translation as "detect `isData` + Fir2Ir's `GENERATED_DATA_CLASS_MEMBER`
origin, discard those five Kotlin bodies, synthesize the ten-member Scala shape from primary-constructor properties
only" and enum translation as "map every `IrEnumEntry` to a Scala 3 enum *class case* (never the simple-case shorthand
shape), reusing the data-class pickling path for each case's body, plus the `Enum`/`Mirror.Sum`/`values`/`valueOf`/
`fromOrdinal`/`@Child` companion scaffolding measured below."

## Standard Stack

No new libraries are needed. This phase adds data-class/enum-specific extraction and pickling rules on top of Phase 2's
proven primitives (`NameTableWriter`, `TastyFileWriter`, `TastyVersionTarget`, `CompanionClassWriter`, `StdlibSymbols`)
and whatever general pickler Phase 3 lands — see `03-RESEARCH.md`'s "Evolving Phase 2's Model" (`ClassPickler`/
`MinimalClassDef` are frozen phase-2 artifacts; new pickling logic is new code, not an adapter).

### Verified toolchain versions (checked against this repo's actual resolved dependencies, not recollection)

| Component                       | Version                                                  | How verified                                                                                                                                                                |
|---------------------------------|----------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Kotlin compiler                 | 2.4.0                                                    | Pinned per `03-RESEARCH.md` (Fir2Ir/K2 APIs referenced below assume this version)                                                                                           |
| `scala3-compiler_3` (LTS floor) | 3.3.8                                                    | `./gradlew :kettle-testkit:dependencies --configuration scalaOracle`                                                                                                        |
| `scala3-compiler_3` (latest)    | 3.8.4                                                    | same, and used for all ground-truth measurements in this document                                                                                                           |
| `scala-library` (3.8.4 leg)     | **3.8.4** (self-hosted, Scala-3-compiled — NOT `2.13.x`) | `org.scala-lang:scala-library:3.8.4` resolved transitively from `tasty-core_3:3.8.4`; confirms `STATE.md`'s 02-03 note that the 3.8.4 leg's real stdlib is not the 2.13 jar |

### Alternatives Considered

None — this phase is pure semantic-mapping/pickling logic, not a library-selection decision.

## Kotlin Data Class IR Shape

**Confidence: HIGH** — read directly from `JetBrains/kotlin` master,
`compiler/fir/fir2ir/src/org/jetbrains/kotlin/fir/backend/generators/Fir2IrDataClassMembersGenerator.kt`.

By the time `IrGenerationExtension.generate()` runs, a Kotlin `data class`'s synthetic members **already exist as real
`IrSimpleFunction` declarations with bodies**, not something Kettle needs to detect-and-synthesize-from-nothing on the
Kotlin side:

- `equals`, `hashCode`, `toString` are created by
  `Fir2IrDataClassMembersGenerator.MyDataClassMethodsGenerator.generateHeaders()` — real `IrSimpleFunction`s tagged
  `origin = IrDeclarationOrigin.GENERATED_DATA_CLASS_MEMBER` (a real, checkable enum constant), then their bodies are
  filled in by `Fir2IrDataClassGeneratedMemberBodyGenerator` (`generateHashCodeMethod`/`generateEqualsMethod`/
  `generateToStringMethod` on `IrBasedDataClassMembersGenerator`), all still inside Fir2Ir — i.e. strictly before
  `IrGenerationExtension` fires (per `03-RESEARCH.md`'s already-confirmed pipeline ordering).
- `copy` and `componentN` are **not** created by this generator at all — they exist as ordinary FIR-level function
  declarations from an earlier stage (Kotlin's raw-FIR builder treats them as regular class members), and
  `Fir2IrDataClassGeneratedMemberBodyGenerator.generateBodies` only fills in their *bodies* (`DATA_CLASS_COPY` and
  `DataClassResolver.isComponentLike(name)` branches), reusing the header that Fir2Ir's normal declaration translation
  already produced.

**Practical consequence for extraction:** Kettle must detect `IrClass.isData == true` (confirmed field on `IrClass`, per
`03-RESEARCH.md`'s own fetch of `IrClass.kt`) and, for the five synthetic names (`equals`, `hashCode`, `toString`,
`copy`, `component1..componentN`), **ignore Kotlin's IR bodies entirely** and synthesize the Scala-shaped equivalents
fresh (see next section) — matching `FEATURES.md`'s existing conclusion, now confirmed at the exact IR-declaration level
rather than assumed. The one nuance: `equals`/`hashCode`/`toString` *can* be legitimately user-overridden in Kotlin
(their origin would then be `IrDeclarationOrigin.DEFINED`, not `GENERATED_DATA_CLASS_MEMBER`) — Kettle must check the
origin tag per-method, not just `isData`, before deciding to discard vs. translate-as-real-user-code (the latter needs
Phase 7's method-body translation and is out of this phase's scope, but should not be silently dropped — flag as an
explicit limitation if hit before Phase 7 lands).

### Kotlin's own synthesis rules (official docs, HIGH confidence —

`kotlinlang.org/docs/data-classes.html`, fetched directly)

- "The primary constructor must have at least one parameter." — **Kotlin data classes cannot have zero fields.** (Scala
  case classes *can* — `case class Empty()` compiles and is measured below — so Kettle will never need to emit the
  zero-field Scala shape from real Kotlin input; it's documented here only because it was the cleanest ground-truth
  measurement available, see next section.)
- "All primary constructor parameters must be marked as `val` or `var`."
- "Data classes can't be abstract, open, sealed, or inner."
- **"The compiler only uses the properties defined inside the primary constructor for the automatically generated
  functions."** Body-declared properties are excluded from `equals`/`hashCode`/`toString`/`copy`/`componentN` — this is
  a clean, exact match for Scala's own rule (`clazz.caseAccessors`, i.e. exactly the primary-constructor parameters, per
  `SyntheticMembers.scala` read below). No translation-layer adjustment needed here; map "Kotlin primary-constructor
  `val`/`var` params, in order" directly to "Scala case-class primary-constructor params, in order."
- "Providing explicit implementations for the `componentN()` and `copy()` functions is not allowed" — confirms Kettle
  can *always* discard Kotlin's `copy`/`componentN` IR bodies unconditionally when `isData`; only `equals`/`hashCode`/
  `toString` need the origin-tag check above.

## Scala 3 Case Class TASTY Encoding

**Confidence: HIGH.** Combines (a) a byte-exact `-Yprint-tasty` dump from a real, pinned `scala3-compiler_3:3.8.4` for a
zero-field case class (`case class Empty()`), and a real compile of a multi-field non-case class
(`class PlainPoint(val x: Int, val y: Int)`) to confirm the general constructor-parameter/field shape, plus (b) a direct
read of dotc's own synthesis source (`SyntheticMembers.scala`, `Desugar.scala`) for the exact per-field bodies that a
printer bug in this environment prevented measuring by byte-dump for a real multi-field case class (see Pitfall 2).
Every body shape quoted below is dotc's own doc comment or code, not inferred.

### Parents, flags, and member inventory (measured, zero-field case)

Compiling `package kettle.ref; case class Empty()` with `scalac 3.8.4` and dumping via `-Yprint-tasty` gives, on the
class `Empty`:

- **Parents:** `java.lang.Object`, `scala.Product`, `scala._root_.Serializable` — confirmed via `Desugar.scala` line
  969:
  `if (isNonEnumCase) parents1 = parents1 :+ scalaDot(str.Product.toTypeName) :+ scalaDot(nme.Serializable.toTypeName)`.
- **`TYPEDEF` modifier:** `CASE` (tag value `12`, confirmed against `TastyFormat.scala`) — appears as a trailing
  modifier on the class's own `TYPEDEF` node, exactly where the grammar
  `TYPEDEF Length NameRef (type_Term|Template) Modifier*` says a modifier goes.
- **Class-body synthetic members present** (all `SYNTHETIC`, most also `OVERRIDE`): `hashCode`, `equals`, `toString`,
  `canEqual`, `productArity`, `productPrefix`, `productElement`, `productElementName`, `copy`.
- **Companion module** (`Empty$`, tagged `OBJECT | SYNTHETIC` on the `VALDEF`+`TYPEDEF` pair): extends `AnyRef` **and**
  `scala.deriving.Mirror.Product` (a self-type `_: Empty.type` is present); members: `writeReplace`
  (`PRIVATE SYNTHETIC`), `apply`, `unapply`, `toString` (`OVERRIDE SYNTHETIC`), `MirroredMonoType` (`SYNTHETIC` type
  alias to `Empty`), `fromProduct` (`SYNTHETIC`).

For the zero-field case specifically: `unapply(): Boolean = true` (no extraction needed — see below); `hashCode` is
constant-folded to a literal int; `productArity = 0`; `productElement`/`productElementName` always throw
`IndexOutOfBoundsException` (no valid index exists).

### Per-field body shapes (sourced from dotc's own synthesis code, not measured — see Pitfall 2)

All quotes below are `scala/scala3`'s own doc comments in `compiler/dotc/transform/SyntheticMembers.scala` (fetched
directly, master branch), for `case class C(x: T, y: U)`:

```scala
// equals — note: canEqual test is skipped only if the class is `final` and canEqual is un-overridden
def equals(that: Any): Boolean =
  (this eq that) || {
    that match {
      case x$0 @ (_: C @unchecked) => this.x == x$0.x && this.y == x$0.y && that.canEqual(this)
      case _ => false
    }
  }

// canEqual
def canEqual(that: Any): Boolean = that.isInstanceOf[C @unchecked]

// hashCode (fields are Murmur3-mixed; primitive-typed accessors bypass a slow path)
def hashCode: Int = {
  var acc: Int = 0xcafebabe
  acc = Statics.mix(acc, "C".hashCode)   // class-name seed, constant-folded
  acc = Statics.mix(acc, x)               // or Statics.anyHash(x) if non-primitive
  acc = Statics.mix(acc, Statics.anyHash(y))
  Statics.finalizeHash(acc, 2)
}
// (If ALL fields are non-primitive: uses `MurmurHash3.productHash(this, seed, ignorePrefix = true)` instead.
//  If zero fields: constant-folds to `"C".hashCode`.)

// productElement / productElementName — index-based match, IndexOutOfBoundsException on the default case
def productElement(index: Int): Any = index match {
  case 0 => this.x
  case 1 => this.y
  case _ => throw new IndexOutOfBoundsException(index.toString)
}
```

`_1`, `_2`, ..., `_N` are **also** real synthesized `DefDef`s (`def _1: T = this.x`) — separate from both the named
accessors (`x`, `y`) and the reflective `productElement(Int)` — added at desugaring time (`ast/Desugar.scala`'s
`productElemMeths`), unless a same-named member already exists in the body.

`copy` (desugared, `Desugar.scala` lines 911, 938-957): defined **on the class itself**, not the companion:

```scala
// def copy(x: T = x, y: U = y): C = new C(x, y)   -- each param defaults to referencing its own field
```

This directly confirms the phase's own open question: **Kotlin's `copy` (all fields defaulted to current values) and
Scala 3's case-class `copy` (identical: all fields defaulted to current values) are already aligned — no
translation-layer adjustment needed**, beyond emitting the Scala-shaped defaulted-parameter/`HASDEFAULT`-flagged
`DEFDEF` instead of copying Kotlin's own `copy` body.

`apply`/`unapply` (companion, `Desugar.scala` lines 1003-1050):

```scala
def apply(x: T, y: U): C = new C(x, y)

// unapply — THE critical, easy-to-get-wrong detail:
def unapply(x$1: C): C = x$1          // arity >= 1: plain IDENTITY, no Option wrapping at all
def unapply(): Boolean = true          // arity == 0 only
```

See "State of the Art" below — this is Scala 3's modern "irrefutable product match" protocol, a deliberate departure
from Scala 2's `Option`-returning `unapply`.

## Kotlin Enum Class IR Shape

**Confidence: HIGH** — `IrClass.kind`/`ClassKind` confirmed directly in `03-RESEARCH.md` (`ClassKind.ENUM_CLASS`,
`ENUM_ENTRY` are real enum values on the same `IrClass.kind: ClassKind` field data-class extraction already needs);
`IrEnumEntry` fetched directly, master branch,
`compiler/ir/ir.tree/gen/org/jetbrains/kotlin/ir/declarations/IrEnumEntry.kt`:

```kotlin
abstract class IrEnumEntry : IrDeclarationBase(), IrDeclarationWithName {
    abstract var initializerExpression: IrExpressionBody?  // the `EntryName(ctorArgs)` call
    abstract var correspondingClass: IrClass?               // non-null ONLY if the entry has a body
}
```

- `IrClass.kind == ClassKind.ENUM_CLASS` identifies the enum class itself; its `declarations` contain `IrEnumEntry`
  nodes (one per case) alongside ordinary members (constructor, abstract/concrete methods).
- A parameterless entry with **no** body override still has `initializerExpression` (calling the primary constructor
  with whatever args the entry supplies, possibly none) but `correspondingClass == null`.
- An entry with a body override (Kotlin: `WAITING { override fun signal() = TALKING }`) has `correspondingClass`
  pointing to a real, synthesized anonymous `IrClass` (`kind == ClassKind.CLASS`) that extends the enum class and
  carries the overridden members as its own declarations.

### Kotlin's own rules (official docs, HIGH confidence — `kotlinlang.org/docs/enum-classes.html`, fetched directly)

```kotlin
enum class ProtocolState {
    WAITING { override fun signal() = TALKING },
    TALKING { override fun signal() = WAITING };
    abstract fun signal(): ProtocolState
}
```

- Per-entry anonymous-class body overrides are legal for **any** entry, constructor args or not (`ProtocolState` above
  has zero constructor args per entry and still overrides a method) — this is the exact point of divergence flagged in
  Pitfall 1 below.
- Constructor args per entry: `enum class Color(val rgb: Int) { RED(0xFF0000), GREEN(0x00FF00), BLUE(0x0000FF) }` — maps
  directly onto `IrEnumEntry.initializerExpression`.

## Scala 3 Enum TASTY Encoding

**Confidence: HIGH** — the "simple case" (parameterless, no override) shape below is a byte-exact `-Yprint-tasty`
measurement against real, pinned `scala3-compiler_3:3.8.4` (`enum Color: case Red, Green, Blue`). The "class case"
existence (parameterized/needs-override) is confirmed both by a real compile (crashed only the *printer*, not the
compiler — the `.class`/`.tasty` files were written successfully) and by direct source reads of
`ast/DesugarEnums.scala`.

### Measured: simple (parameterless) enum, `enum Color: case Red, Green, Blue`

Class `Color`:

- Parents: `java.lang.Object`, **`scala.reflect.Enum`** (not `scala.Enum` — verify this exact path if hand-writing
  TASTY; a plausible-sounding guess would have been wrong).
- Flags on the class's own `TYPEDEF`: `ENUM`, `SEALED`, `ABSTRACT`.
- Synthesized `IMPORT` of `Red`/`Green`/`Blue` from the companion into the class's own scope (so bare `Red` is usable
  inside the enum body).
- Three `@scala.annotation.internal.Child` annotations on the class, one per case, each `TERMREFsymbol`-pointing to the
  case's `VALDEF` in the companion — this is the same JVM-level sealed-hierarchy-exhaustiveness metadata `PITFALLS.md`
  already documents for Phase 5's sealed hierarchies; enums get it "for free" from the same underlying `sealed`
  machinery.

Companion `Color$` (`OBJECT | SYNTHETIC`): extends `AnyRef` + `scala.deriving.Mirror.Sum` (self-type `_: Color.type`);
members:

```scala
// one VALDEF per simple case — CASE | STATIC | ENUM flags
val Red: Color = $new(0, "Red")
val Green: Color = $new(1, "Green")
val Blue: Color = $new(2, "Blue")

private val $values: Array[Color] = Array[Color](Red, Green, Blue)(ClassTag(classOf[Color]))
def values: Array[Color] = $values.clone().asInstanceOf[Array[Color]]

def valueOf($name: String): Color = $name match {
  case "Red" => Red; case "Green" => Green; case "Blue" => Blue
  case _ => throw new IllegalArgumentException("enum kettle.ref.Color has no case with name: " + $name)
}

// the shared per-case factory: instantiates one anonymous class, called once per case with different args
private def $new(_$ordinal: Int, $name: String): Color =
  new Color with scala.runtime.EnumValue with scala.Singleton {
    def ordinal: Int = _$ordinal                         // OVERRIDE SYNTHETIC
    override def productPrefix: String = $name           // OVERRIDE SYNTHETIC
    override def toString: String = $name                // OVERRIDE SYNTHETIC
    override def hashCode: Int = $name.hashCode()         // OVERRIDE SYNTHETIC (name-based, NOT Murmur3!)
    private def readResolve(): AnyRef = Color.fromOrdinal(this.ordinal)  // PRIVATE SYNTHETIC
  }

// Fast path since ALL cases here are simple (an "isEnumeration"): array lookup + fallback
def fromOrdinal(ordinal: Int): Color =
  try $values(ordinal)
  catch { case _: Throwable => throw new NoSuchElementException("enum kettle.ref.Color has no case with ordinal: " + ordinal) }

type MirroredMonoType = Color                            // SYNTHETIC type alias
def ordinal(x$0: Color): Int = x$0.ordinal                // Mirror.Sum's own generic member, SYNTHETIC
```

### Confirmed (compile succeeded; not byte-dumped due to the printer bug — see Pitfall 2): "class case" enums

`enum Shape: case Circle(radius: Double); case Square(side: Double)` compiles cleanly with real `scalac 3.8.4` (both
`.class` and `.tasty` written). Per `ast/DesugarEnums.scala`'s `CaseKind.Class` path (read directly): a case with its
own parameter list — or (per Pitfall 1) an entry needing a body override — is desugared as a genuine **nested case
class** inside the enum's companion, flagged `Final | EnumCase`, that:

- extends the enum base class with the appropriate constructor args (exactly like any other
  Kotlin-data-class-to-case-class translation in this phase — **reuse the exact same pickling path**),
- gets an extra `ordinal: Int` override (a literal, via `DesugarEnums.ordinalMethLit`, computed per-case at desugar time
  via `nextOrdinal`),
- gets all the usual case-class synthetic members from the previous section (`equals`/`hashCode`/`copy`/`productElement`
  /etc., since it *is* a real case class),
- is registered into the parent enum's `fromOrdinal`/`values` scaffolding via a `Match`-based lookup (not the
  array-based fast path, since not all cases are "simple") — see `DesugarEnums.enumLookupMethods`'s `else` branch.

**Practical consequence:** Kettle's DATA-01 pickling path and DATA-02's "class case" path are the same code, just with
an added `ordinal` override and enum-specific companion registration — confirming `CONTEXT.md`'s framing that data-class
support must be "general enough to be reused" elsewhere (here, immediately, inside this same phase).

## Don't Hand-Roll

| Problem                                                              | Don't Build                                            | Use Instead                                                                                                                                                                                 | Why                                                                                                                                                                                                                                                                                            |
|----------------------------------------------------------------------|--------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Case-class member shapes (`equals`/`hashCode`/`copy`/`unapply`/etc.) | A guessed or Kotlin-derived shape                      | The exact shapes measured/sourced above                                                                                                                                                     | `SyntheticMembers.scala`/`Desugar.scala` are the actual production source scalac uses — there is no simpler "close enough" version that will satisfy real Scala 3 consumers expecting `Product`/`Mirror.Product`                                                                               |
| `unapply` for case classes with 1+ fields                            | An `Option`-returning `unapply` (Scala 2 style)        | The plain identity function `unapply(x: C): C = x`                                                                                                                                          | Scala 3's default case-class `unapply` does **not** wrap in `Option` (confirmed directly in `Desugar.scala`); building the Scala-2-style shape would still typecheck as *a* valid extractor but is not what `scalac` itself emits, and diverges from the "genuine case class" bar DATA-01 sets |
| Stdlib/name-table/file-container primitives                          | New versions of these                                  | Phase 2's `StdlibSymbols`, `NameTableWriter`, `TastyFileWriter`, `TastyVersionTarget`, `CompanionClassWriter` (already proven shape-agnostic per `03-RESEARCH.md`)                          | Already verified against both Scala 3 matrix legs; no per-shape assumptions block reuse                                                                                                                                                                                                        |
| Ground-truth verification methodology                                | Guessing TASTY shapes from documentation/training data | Compile the equivalent real Scala 3 source with the project's pinned `scala3-compiler_3` and dump via `-Yprint-tasty` (or `ScalaOracle`/`TastyDump`/`TastyInspector` inside the test suite) | This is the same discipline Phase 2/3 already established, and it directly caught a wrong assumption in this research cycle (`scala.reflect.Enum`, not `scala.Enum`)                                                                                                                           |

**Key insight:** every synthetic member this phase must emit already has a canonical, unambiguous production
implementation inside dotc itself — the work is transcription into TASTY tree shape, not design.

## Common Pitfalls

### Pitfall 1: Scala 3's

`case` keyword shorthand cannot express a per-entry body override — but Kotlin can, for any entry

**What goes wrong:** Assuming "Kotlin allows `WAITING { override fun signal() = ... }` with zero constructor args, so
there must be an equivalent one-line Scala 3 `case` shape to diff against" and spending time hunting for that syntax.

**Why it happens:** A Scala Users forum thread titled "Scala 3 enum: case with body" reads, out of context, like a
solved feature request — but is actually a discussion of *whether this is possible at all*, and the official reference
doc directly confirms the restriction: **enum case declarations cannot carry their own body of extra members via the
`case` keyword shorthand.** This was independently reproduced empirically in this research cycle:
`case Venus(extra: Int) extends Planet(2.0) { def describe = ... }` and the colon-indented equivalent both fail with
`end of statement expected` under real `scalac 3.8.4` — this is not a stale doc, it is current, reproducible behavior.

**How to avoid:** Kettle emits TASTY directly, bypassing dotc's parser entirely, so the *source-syntax* restriction does
not block Kettle — but it does mean there is no dotc-compiled golden source to diff a "case with override" shape
against. Represent **every** Kotlin enum entry (regardless of whether it has a body/`correspondingClass`) using the
measured "class case" TASTY shape (a genuine nested case class with an `ordinal` override), which trivially supports
arbitrary extra members since it's an ordinary case class body. Do not attempt to replicate the "simple case" `$new`
-shared-anonymous-class shape for entries that have overrides.

**Warning signs:** Any plan/task that tries to compile a Scala 3 `case Foo extends Bar { ... }` fixture as a
verification reference for an overridden enum entry — it will not compile, and that is expected, not a Kettle bug.

**Phase to address:** This phase (DATA-02) — flag explicitly in the plan as "no golden Scala 3 source exists for this
shape; verify via hand-constructed TASTY + `tasty-query` read-back + real-`scalac`-consumer round trip only", per the
project's existing three-tier verification discipline.

### Pitfall 2: A printer bug in `scala3-compiler_3:3.8.4`'s own `TastyPrinter`/

`-Yprint-tasty` crashes on any case-class-with-fields tree — do not treat this as a Kettle-side signal

**What goes wrong:** During this research, `-Yprint-tasty` (and the standalone
`dotty.tools.dotc.core.tasty.TastyPrinter` CLI) threw `UnpickleException: Expected a 31-bit nat, got: 33470462654` for
**every** case class with one or more constructor parameters (`case class OneField(x: Int)`,
`case class Point(x: Int, y: Int)`, and the `Shape` class-case enum) — but compilation itself succeeded both times
(valid `.class`+`.tasty` written to disk); only the *debug pretty-printer's* own tree-walking logic failed. Zero-field
case classes (`case class Empty()`) and parameterless enum cases printed correctly.

**Why it happens:** Not diagnosed to a specific line (out of scope to fix a third-party debug tool), but isolated
precisely: the crash is specific to trees containing real per-field `equals`/`canEqual`/`productElement` bodies (`BIND`/
`MATCH`/`UNAPPLY`-shaped subtrees), not to case classes in general and not to compilation correctness in general.

**How to avoid:** Do not use `-Yprint-tasty`/`TastyPrinter` as a verification tool for multi-field case classes in this
Scala 3 version. Use `tasty-query`/`TastyInspector` (semantic-model read-back, already proven in Phase 1/2) or a
from-scratch structural byte-walker (aware of `TastyFormat.scala`'s exact per-tag operand shapes — see Warning below)
instead. This is exactly why this document sources the per-field body shapes from dotc's own `SyntheticMembers.scala`/
`Desugar.scala` source rather than a byte dump.

**Warning signs:** A naive flat "read tag, read Length-if-category-5" byte walker (not aware that `TYPEDEF`/`DEFDEF`/
`VALDEF`/`TYPEPARAM`/`PARAM`/`SELECTin`/`TERMREFin`/`TYPEREFin`/`BIND`/`REFINEDtype`/`PARAMtype`/`HOLE` all have a
**bare** `Nat`/`NameRef` as their *first* payload item before any nested tag tree) will misparse almost immediately —
nat-encoded indices numerically collide with real tag bytes (already flagged in `STATE.md`'s 02-04 note); this bit the
differential-decoder attempt made during this research and is worth calling out again since Phase 4's general pickler
will need a correct decoder for its own tests.

**Phase to address:** Test-infrastructure awareness for this phase's plans — do not block on getting `-Yprint-tasty`
working; use `TastyInspector`/`tasty-query` assertions plus the real-`scalac` round trip (tier 2/3 of the project's
existing verification pyramid) as the acceptance bar, exactly as `PITFALLS.md`'s Pitfall 10 already prescribes.

### Pitfall 3: Kotlin's default `hashCode`/

`equals` algorithm differs from Scala's — this is fine, and not what "genuine case class" is actually about

**What goes wrong:** Worrying that Kotlin's per-field `31 * result + field.hashCode()`-style hash (Java convention)
doesn't bit-for-bit match Scala's `Statics.mix`/MurmurHash3-seeded hash, and treating this mismatch as something to
"fix."

**Why it happens:** DATA-01's phrasing ("not just a copy of Kotlin's synthetic methods") reads as if the *algorithm*
must match Scala's exactly.

**How to avoid:** It doesn't need to. `hashCode`'s only contract is internal consistency with `equals`, not agreement
with any other implementation's specific formula — two unrelated classes are never required to hash the same way. What
"genuine case class" actually requires (and what Kotlin's shape is missing entirely) is the **protocol surface**:
`Product` (`productArity`/`productElement`/`productElementName`/`canEqual`), `Mirror.Product` (`MirroredMonoType`/
`fromProduct`), the `CASE` flag, and the identity-shaped `unapply` — none of which Kotlin's own `componentN`/`copy`/
`equals`/`hashCode` provide, regardless of algorithm. Focus verification on protocol-surface presence and correctness,
not hash-value equivalence with a reference implementation.

**Phase to address:** Verification-criteria wording for this phase's plans — avoid writing an acceptance test that
asserts a specific hash *value*; assert `Product`/`Mirror.Product` membership, `canEqual`/`unapply` behavior, and
pattern-match/destructuring behavior instead.

## Code Examples

See "Scala 3 Case Class TASTY Encoding" and "Scala 3 Enum TASTY Encoding" above for the full, sourced member-body
shapes — reproduced here would be redundant; those sections *are* the code examples, each explicitly tagged measured vs.
source-read.

## State of the Art

| Old Approach                                                                         | Current Approach                                                                                                                                                                                                        | When Changed                                                                                                                                                                                                                                                            | Impact                                                                                                                                                                                           |
|--------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Scala 2 case-class `unapply` returns `Option[T]` (or `Option[TupleN]` for arity > 1) | Scala 3 case-class `unapply` returns the case class itself directly (`x$1`), relying on the "irrefutable product match" protocol (`isEmpty`/`get`-less extraction via `Product` methods at the pattern-match call site) | Scala 3's original design (not a later addition — `caseClassInScala2Library` in `Desugar.scala` is the *only* place the old `Option`-wrapping shape still appears, reserved for the Scala 2 standard library's own case classes for cross-version binary compatibility) | Kettle must not build an `Option`-wrapping `unapply` for ordinary Kotlin-derived case classes — only Scala's own stdlib-internal case classes use that shape, and Kettle is never emitting those |
| Assuming a case's companion "functional" parent (`(T1, T2) => C`)                    | Companion parent is always plain `AnyRef` (+ `Mirror.Product`) in the actual current code path, despite an old doc comment in `Desugar.scala` still describing the function-type parent                                 | Confirmed empirically in this research (measured `Empty$` extends `AnyRef` + `Mirror.Product`, not any `FunctionN`)                                                                                                                                                     | A stale doc comment in dotc's own source is not authoritative where it disagrees with the actual code path and a real measurement — always prefer the measurement                                |

**Deprecated/outdated:** The `scala2LibCompatUnapplyRhs` `Option`-wrapping `unapply` shape is not deprecated in the
sense of being removable (Scala 2 library compatibility still needs it), but it is **irrelevant** to this phase — never
emit it for Kotlin-derived case classes.

## Open Questions

1. **Exact Fir2Ir handling when a Kotlin data class's `equals`/`hashCode`/`toString` is user-overridden**
    - What we know: Kotlin permits overriding these three (not `copy`/`componentN`); when overridden, Fir2Ir would not
      tag them `GENERATED_DATA_CLASS_MEMBER`.
    - What's unclear: The exact origin/flag Kettle should check to distinguish "Kotlin-synthesized, safe to discard and
      replace" from "user-authored, must be preserved" was confirmed at the `IrDeclarationOrigin` level but not measured
      against a real user-override fixture in this research cycle.
    - Recommendation: Add a small ground-truth IR-dump task early in this phase's plan (compile a Kotlin data class with
      an explicit `override fun equals(...)`, inspect the resulting `IrSimpleFunction.origin` directly) before
      finalizing the detection rule.

2. **Whether Kettle should ever emit the Scala 3 "simple case" enum shape at all**
    - What we know: Kotlin enum entries can always have body overrides, regardless of arity; Scala 3's "class case"
      shape (measured, case-class-based) supports this uniformly.
    - What's unclear: Whether emitting *only* class-case shapes (even for Kotlin entries with no body and no ctor args)
      causes any observable behavioral difference from Scala 3's own "simple case" shape for a real downstream consumer
      (e.g. `values`/`valueOf`/`fromOrdinal` semantics, serialization via `readResolve`, or `Mirror.Sum` derivation) —
      the two companion-scaffolding shapes measured above (array-based fast path vs. `Match`-based lookup) are not
      proven byte-identical in observable behavior, only both individually measured/sourced as valid.
    - Recommendation: Have this phase's plan pick one shape (class-case, uniformly) and verify each of `values`/
      `valueOf`/`fromOrdinal`/pattern-matching/exhaustiveness/serialization behaves correctly end-to-end via the real-
      `scalac` round trip — do not assume "measured for one shape" transfers to "provably fine for the other" without an
      explicit test.

## Validation Architecture

### Test Framework

| Property           | Value                                                                                                                                         |
|--------------------|-----------------------------------------------------------------------------------------------------------------------------------------------|
| Framework          | JUnit 5 (`junit-jupiter:5.14.4`, project-wide standard, already wired in every module)                                                        |
| Config file        | Per-module `tasks.test { useJUnitPlatform() }` (already present)                                                                              |
| Quick run command  | `./gradlew :kettle-tasty-emitter:test --tests "*DataClass*"` / `--tests "*Enum*"` (pickler-level, no full plugin round trip)                  |
| Full suite command | `export JAVA_HOME=$(/usr/libexec/java_home -v 25) && ./gradlew build --continue` (both `-PscalaTestVersion` legs, per Phase 1/2/3 convention) |

### Phase Requirements → Test Map

| Req ID     | Behavior                                                                                                                                                                                                      | Test Type                                                                     | Automated Command                                                                   | File Exists? |
|------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------|-------------------------------------------------------------------------------------|--------------|
| DATA-01    | A Kotlin data class (1+ fields) pickles to a TASTY class carrying `CASE` flag, `Product`+`Serializable` parents, and correct `copy`/`equals`/`hashCode`/`canEqual`/`productElement`/`_N` bodies               | acceptance (`TastyInspector` structural + `ScalaOracle` real-compile-and-run) | `./gradlew :kettle-compiler-plugin:test --tests "*DataClassAcceptanceTest*"`        | ❌ Wave 0    |
| DATA-01    | The companion's `unapply` is the identity shape (not `Option`-wrapping) and a real Scala 3 `match`/`case` destructures the class correctly                                                                    | acceptance (real `scalac` consumer compile + execute)                         | `./gradlew :kettle-compiler-plugin:test --tests "*DataClassUnapplyAcceptanceTest*"` | ❌ Wave 0    |
| DATA-02    | A Kotlin enum class (parameterless entries) pickles to a `sealed abstract class extends scala.reflect.Enum` + companion with `values`/`valueOf`/`fromOrdinal` that a real Scala 3 consumer can call correctly | acceptance (`TastyInspector` + `ScalaOracle`)                                 | `./gradlew :kettle-compiler-plugin:test --tests "*SimpleEnumAcceptanceTest*"`       | ❌ Wave 0    |
| DATA-02    | A Kotlin enum entry with constructor args and/or a body override pickles to a correct "class case" (nested case class + `ordinal` override) usable from Scala 3                                               | acceptance (`TastyInspector` + `ScalaOracle`)                                 | `./gradlew :kettle-compiler-plugin:test --tests "*EnumClassCaseAcceptanceTest*"`    | ❌ Wave 0    |
| DATA-01/02 | Ground-truth IR dump confirming Kotlin's `IrDeclarationOrigin` tagging for synthesized vs. user-overridden `equals`/`hashCode`/`toString` (Open Question 1)                                                   | unit (kctfork in-process IR inspection, once Phase 3 lands the harness)       | `./gradlew :kettle-compiler-plugin:test --tests "*DataClassIrOriginTest*"`          | ❌ Wave 0    |

### Sampling Rate

- **Per task commit:** targeted `--tests "*<Feature>*"` run (fast, no full Gradle-in-Gradle build)
- **Per wave merge:** full `TastyInspector`/`ScalaOracle` acceptance tier for every feature touched in that wave, on the
  default Scala 3 leg
- **Phase gate:** full suite green on **both** `-PscalaTestVersion` legs (3.3.8 LTS + 3.8.4 latest) before
  `/gsd:verify-work`, matching every prior phase's established discipline

### Wave 0 Gaps

- [ ] `kettle-tasty-emitter/src/test/kotlin/.../CaseClassGroundTruthTest.kt` — extends Phase 2's `TastyGroundTruthTest`
  pattern with a multi-field case class fixture, using `TastyInspector`/`tasty-query` (not `-Yprint-tasty`, per Pitfall
    2) to confirm `Product`/`Mirror.Product` membership and `canEqual`/`unapply` shape
- [ ] `kettle-tasty-emitter/src/test/kotlin/.../EnumGroundTruthTest.kt` — same, for both a simple-case and a class-case
  enum fixture
- [ ] `kettle-compiler-plugin/src/test/kotlin/.../DataClassIrOriginTest.kt` — resolves Open Question 1
  (`IrDeclarationOrigin` for overridden `equals`/`hashCode`/`toString`) before the extraction rule is finalized
- [ ] Framework install: none needed — JUnit 5, `tasty-query`, and `scala3-compiler` (via `ScalaOracle`) are already
  resolvable from every relevant module's existing `build.gradle.kts`

## Sources

### Primary (HIGH confidence)

- Real, pinned `scala3-compiler_3:3.8.4` + `scala-library:3.8.4` + `tasty-core_3:3.8.4` (exact jars resolved from this
  repo's own Gradle cache, classpath confirmed via
  `./gradlew :kettle-testkit:dependencies --configuration scalaOracle`) — compiled and `-Yprint-tasty`-dumped:
  `case class Empty()` (full byte-exact dump, zero-field case class), `class PlainPoint(val x: Int, val y: Int)` (full
  byte-exact dump, non-case multi-param class), `enum Color: case Red, Green, Blue` (full byte-exact dump, simple
  enum) — all in this session, this environment
- `github.com/scala/scala3`, `tasty/src/dotty/tools/tasty/TastyFormat.scala` (fetched directly, main branch) — full
  AST/name/attribute tag grammar including the 5-category tag-shape system and the exact per-tag operand shapes that a
  correct decoder needs
- `github.com/scala/scala3`, `compiler/dotc/transform/SyntheticMembers.scala` (fetched directly, master branch) —
  authoritative source for `equals`/`hashCode`/`canEqual`/`productElement`/`productElementName`/`productArity`/
  `toString`/`fromProduct`/`Mirror.Product`/`Mirror.Sum` synthesis, doc-commented with exact generated-code shapes
- `github.com/scala/scala3`, `compiler/dotc/ast/Desugar.scala` (fetched directly, master branch) — authoritative source
  for `copy`/`apply`/`unapply`/`_N` selector synthesis, including the exact `unapply` arity-0-vs-arity-N branch
- `github.com/scala/scala3`, `compiler/dotc/ast/DesugarEnums.scala` (fetched directly, master branch) — authoritative
  source for `values`/`valueOf`/`fromOrdinal`/`$new`/`ordinal` enum scaffolding, including the "simple" vs. "class" case
  distinction
- `github.com/JetBrains/kotlin`,
  `compiler/fir/fir2ir/src/org/jetbrains/kotlin/fir/backend/generators/Fir2IrDataClassMembersGenerator.kt` (fetched
  directly, master branch) — authoritative source confirming Kotlin's own data-class synthetic members exist as real,
  body-filled `IrSimpleFunction`s (tagged `GENERATED_DATA_CLASS_MEMBER`) before `IrGenerationExtension` runs
- `github.com/JetBrains/kotlin`, `compiler/ir/ir.tree/gen/org/jetbrains/kotlin/ir/declarations/IrEnumEntry.kt` (fetched
  directly, master branch) — authoritative `IrEnumEntry` shape (`initializerExpression`, `correspondingClass`)
- `kotlinlang.org/docs/data-classes.html` (fetched directly) — official Kotlin data-class rules (constructor-param
  requirement, `val`/`var` requirement, abstract/open/sealed/inner restriction, primary-constructor-only participation
  rule, `copy`/`componentN` override prohibition)
- `kotlinlang.org/docs/enum-classes.html` (fetched directly) — official Kotlin enum-class rules (constructor args,
  per-entry anonymous body overrides for any entry)
- This project's own `.planning/phases/03-kotlin-ir-extraction-core-type-mapping/03-RESEARCH.md` — `IrClass.isData`,
  `IrClass.kind`/`ClassKind` enum values, pipeline-ordering confirmation (`IrGenerationExtension` runs after Fir2Ir),
  and the "supersede, don't adapt" `ClassPickler` guidance this phase's pickler must follow

### Secondary (MEDIUM confidence)

- Scala Users forum thread "Scala 3 enum: case with body" — used only to *locate* the restriction, then independently
  confirmed both by the official reference doc and by direct compile-error reproduction against real `scalac 3.8.4` in
  this environment (promoted to HIGH via that reproduction)

### Tertiary (LOW confidence)

- None asserted as load-bearing — every claim in this document was either measured directly or read from primary
  compiler source in this research cycle

## Metadata

**Confidence breakdown:**

- Standard stack: HIGH — no new libraries; all toolchain versions confirmed against this repo's actual resolved Gradle
  dependencies
- Architecture (case-class/enum TASTY shapes): HIGH — combination of byte-exact measurement (zero-field/simple-case
  shapes) and direct primary-source reads (multi-field/class-case body shapes, blocked from byte-measurement only by a
  third-party debug-tool bug documented in Pitfall 2, not by any uncertainty in the underlying shape)
- Pitfalls: HIGH for the enum-case-body syntax restriction (independently reproduced via real compiler, not just
  documentation) and the printer bug (directly reproduced and isolated to a specific tree shape); MEDIUM-HIGH for the
  hashCode-algorithm-doesn't-need-to-match framing (reasoned from the measured/sourced protocol-surface requirements,
  not independently documented as "the answer" anywhere)

**Research date:** 2026-08-02 **Valid until:** 30 days (stable, released-version Scala 3/Kotlin compiler internals;
re-verify against the exact resolved `kotlin-compiler`/`scala3-compiler` jars if this research is consumed after either
toolchain's pinned version changes)

---
*Research for: Phase 4 (Data Classes & Enums)*
*Researched: 2026-08-02*
