# Phase 31 Plan 04 — Nested Sealed-Child Object Verdict

**Measured:** 2026-09-10, against real `org.scala-lang:scala3-compiler_3:3.8.4` (this project's default
matrix leg, resolved from `kettle-testkit`'s own `scalaOracle` Gradle configuration — jars found via
`./gradlew :kettle-testkit:dependencies --configuration scalaOracle` then located in the Gradle module
cache; no permanent Gradle task added) and against the CURRENT `kettle-model`/`kettle-mapper`/
`kettle-tasty-emitter` source on `master` at commit `a774e8d`.

**This note carries NO requirement ID.** DATAOBJ-01/DATAOBJ-02 are ticked exclusively by 31-06.

verdict: plain nested Scala 3 `object`, NOT `case object`

layers that change: kettle-model/src/main, kettle-mapper/src/main, kettle-tasty-emitter/src/main

31-04's own Task 2/Task 3 grep for `## Verdict: emitted shape`, `## Verdict: layers that must change`,
and `## FLAGGED: frozen-boundary finding` below; nothing else in this file is load-bearing for automation.

---

## Question

Can a Kotlin `object`/`data object` that is a sealed-hierarchy child declared in its parent's class body
(http4k's real `sealed class BodyMode { data object Memory; data object Stream }` shape) be emitted so the
hierarchy stays `sealed` and exhaustive, and its singletons are real, executable Scala 3 terms? At what
cost — which layers, and is the fidelity a plain `object` or a `case object`?

---

## Method

**A. Native Scala ground truth.** Compiled two throwaway fixtures with the real, unmodified
`scala3-compiler_3:3.8.4` jar (and its own real `scala3-library_3`/`scala3-interfaces`/`tasty-core_3`/
`scala-library`/`scala-asm`/`compiler-interface`/`util-interface` dependency closure, exactly as resolved
by `kettle-testkit`'s `scalaOracle` configuration), then dumped the resulting `.tasty` with the real
`dotty.tools.dotc.core.tasty.TastyPrinter` entry point:

```bash
CP="<scalaOracle's 8 resolved jars, from ~/.gradle/caches/modules-2/...>"
java -cp "$CP" dotty.tools.dotc.Main -classpath "$CP" -d out-plain src/Body3.scala
java -cp "$CP" dotty.tools.dotc.Main -classpath "$CP" -d out-case  src/Body4.scala
java -cp "$CP" dotty.tools.dotc.core.tasty.TastyPrinter out-plain/kettle/groundtruth/Body3.tasty
java -cp "$CP" dotty.tools.dotc.core.tasty.TastyPrinter out-case/kettle/groundtruth/Body4.tasty
```

Plain-object variant (`Body3.scala`):
```scala
package kettle.groundtruth
sealed abstract class Body3
object Body3 { object Mem extends Body3; object Str extends Body3 }
```

Case-object variant (`Body4.scala`):
```scala
package kettle.groundtruth
sealed abstract class Body4
object Body4 { case object Mem extends Body4; case object Str extends Body4 }
```

Both compiled clean (exit 0). Full raw dumps committed verbatim at
`evidence/31-04-native-scala-nested-object.txt` (384 lines) and
`evidence/31-04-native-scala-nested-case-object.txt` (672 lines).

**B. Kettle-layer audit.** Read the CURRENT `master` source (commit `a774e8d`) for every location the
plan's `<interfaces>` block named — not this plan's own prior paraphrase of them.

---

## Measured: native dotc target shape

Side-by-side extract from the two real dumps:

| Aspect | Plain `object` (`Body3`) | `case object` (`Body4`) |
|---|---|---|
| Node sequence inside the companion `TEMPLATE` for `Mem` | `VALDEF([36m21) 46 [Mem]` ... `OBJECT` flag, then `TYPEDEF([36m55) 47 [Mem[ModuleClass]]` ... `OBJECT` flag. **No separate bare `TYPEDEF Mem` class** — confirmed: the sibling entries in the companion's member list are exactly `VALDEF Mem` then `TYPEDEF Mem[ModuleClass]`, nothing else named `Mem`. | Identical shape (`VALDEF Mem` then `TYPEDEF Mem[ModuleClass]`), but **each of the two carries an extra `CASE` flag before `OBJECT`**: `VALDEF(...) ... CASE, OBJECT` and the `Mem[ModuleClass]` `TYPEDEF`'s own template additionally declares `Product`/`Serializable`/`Singleton` parents (see below) plus a long synthesized-method tail, ending `... CASE, OBJECT`. |
| Module-class FLAGS | `TYPEDEF Mem[ModuleClass]` ends with a single `OBJECT` flag (dump line 259: `OBJECT`; nothing else follows in that TYPEDEF's own tag list). | `TYPEDEF Mem[ModuleClass]` ends with `CASE`, `OBJECT` (dump lines 330-331 for the VALDEF twin, 480-481 for the TYPEDEF's own template close — both singleton-related nodes gain the extra `CASE` tag the plain variant never writes). |
| `Mem` module class's own parents | `TEMPLATE` parent is a single `APPLY(SELECTin <init> of Body3)` — i.e. `extends Body3`, nothing else (dump lines 208-220: `APPLY -> SELECTin <init>[...Body3]`, then straight to `SELFDEF`). | `TEMPLATE` parents are THREE: `APPLY(SELECTin <init> of Body4)` (`extends Body4`), then `SELECTtpt Product` (`scala.Product`), then `SELECTtpt Serializable` (`scala.Serializable`), then a bare `TYPEREF Singleton` (`scala.Singleton`) (dump lines 211-243). |
| `@Child` annotation argument shape on the sealed parent | On `Body3`'s own `TYPEDEF`: two `ANNOTATION(Child)` blocks, each `APPLY(TYPEAPPLY(SELECTin <init>[Child])) -> TERMREFsymbol <the sibling VALDEF's own symbol>` — a **TERM** argument, referencing the module VALDEF's symbol directly via dotc's internal symbol table (not a name-qualified `TERMREF`, because dotc's own pickler resolves the sibling by address once compiling in one pass). | Identical shape on `Body4`'s own `TYPEDEF` — `@Child` is unaffected by `case`-ness; it is purely a function of "this child is a term symbol", true for both variants. |
| What `case object` carries that plain does NOT | Nothing beyond the base module shape. | `scala.deriving.Mirror.Singleton` is NOT explicitly synthesized as a parent here (dotc derives it structurally for any object, `case` or not, via `Mirror.Sum`'s ordinal machinery on the ENCLOSING sealed parent — both `Body3` and `Body4`'s own `TYPEDEF` carry an identical `Mirror.Sum`/`ordinal` companion member, confirmed identical in both dumps). What IS unique to `case`: `Product`/`Serializable`/`Singleton` PARENTS on the module class itself, plus six synthesized `OVERRIDE, SYNTHETIC` methods on it — `hashCode` (a fixed `INTconst`, e.g. `77237` for `Mem`), `toString` (`STRINGconst "Mem"`), `canEqual(that: Any): Boolean`, `productArity: Int = 0`, `productPrefix: String = "Mem"`, `productElement(n: Int)` (throws `IndexOutOfBoundsException`, since arity 0), `productElementName(n: Int)` (same). None of these appear anywhere in the plain-object dump. |

**Confirmed/refuted against the plan's own `<action>` bullet list:**
- "is it `VALDEF Mem` + `TYPEDEF Mem$` with NO separate `TYPEDEF Mem` class?" — **CONFIRMED** for both
  variants (the TASTY name table uses a `[ModuleClass]`-tagged interned name, not a literal `$`-suffixed
  string; functionally identical to what "`Mem$`" describes — same name index reused with a distinct name
  tag, not a second string).
- "module-class FLAGS: `OBJECT` alone vs `OBJECT`+`CASE`+…" — **CONFIRMED**, exactly `OBJECT` alone for
  plain, `CASE, OBJECT` for case (order: `CASE` before `OBJECT` in both the `VALDEF` and the `TYPEDEF`).
- "`@Child` TERM or TYPE, how qualified" — **CONFIRMED TERM**, identical in both variants, via
  `TERMREFsymbol` (a direct back-reference dotc's own single-pass pickler can use; Kettle's own pickler
  already uses the equivalent OWNER-QUALIFIED `TERMREF <name> -> THIS -> TYPEREF <owner>$` shape for
  enum-case `@Child`s instead of a raw symbol back-reference, since Kettle names by description rather than
  address — see "Measured: Kettle's current layers" below).
- "everything `case object` carries that plain does not" — **CONFIRMED**: `Product`/`Serializable`/
  `Singleton` parents + `hashCode`/`toString`/`canEqual`/`productArity`/`productPrefix`/`productElement`/
  `productElementName`. `Mirror.Singleton` itself is NOT separately emitted in either dump at the object
  level — it is a derivable/structural instance a downstream `summon[Mirror.Singleton]` call would
  synthesize on demand from the `case`-ness + zero-arity shape, not a TASTY-visible flag or parent on the
  object itself. (`Mirror.Sum` IS visible — on the ENCLOSING sealed parent, identical in both dumps,
  unrelated to plain-vs-case.)

---

## Measured: Kettle's current layers

Read fresh from `master` @ `a774e8d` (not from this plan's own prior paraphrase):

- **`Scala3TreePickler.moduleClass`** (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:701-709`):
  ```kotlin
  val nested =
      obj.nestedClasses.flatMap { cls ->
          listOf(pickleClass(cls)) +
              (
                  obj.nestedObjects.firstOrNull { it.simpleName == cls.simpleName }?.let {
                      listOf(plain(moduleValue(it, owner = cls.owner)), moduleClass(it, owner = cls.owner))
                  } ?: emptyList()
              )
      }
  ```
  Nested emission is driven ENTIRELY by iterating `obj.nestedClasses`; a `nestedObjects` entry is only ever
  looked up as `.firstOrNull { it.simpleName == cls.simpleName }` INSIDE that iteration. **CONFIRMED**: a
  `nestedObjects` entry with no matching `nestedClasses` sibling of the same `simpleName` is never visited
  by this loop at all — it is silently unreachable, not merely mishandled.

- **`RuntimeBackingSpec.nestedSpecsFor`** (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt:559-560`):
  ```kotlin
  private fun nestedSpecsFor(objectDef: Scala3ObjectDef): List<RuntimeBackingSpec> =
      objectDef.nestedClasses.filter { it.isCase }.flatMap { cls -> ... }
  ```
  **CONFIRMED**: the walk is over `objectDef.nestedClasses` filtered to `.isCase`, never over
  `objectDef.nestedObjects` directly. No `RuntimeBackingKind.MODULE_FACADE` spec is ever produced for a
  standalone nested module class by this function. `RuntimeBackingSpec.allFor`'s own `ownSpec`/
  `companionFacadeSpec` branches (lines 339-537) likewise only ever build a `MODULE_FACADE` for a UNIT's
  own top-level companion, never recursing into a nested module — the ONLY caller that recurses into nested
  shapes at all is `nestedSpecsFor`, and it is `isCase`-gated.

- **`Scala3ObjectDef.init`** (`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:621-624`):
  ```kotlin
  require(nestedClasses.map { it.simpleName }.toSet().containsAll(nestedObjects.map { it.simpleName })) {
      "$simpleName has a nestedObjects entry with no matching nestedClasses entry: " +
          "${nestedObjects.map { it.simpleName } - nestedClasses.map { it.simpleName }.toSet()}"
  }
  ```
  **CONFIRMED**: the model itself throws `IllegalArgumentException` at construction time for any
  `nestedObjects` entry lacking a same-named `nestedClasses` sibling. A standalone nested module cannot
  even be BUILT today, let alone pickled.

- **`Scala3Annotation`** (`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:445-467`)
  already declares `termArgumentOwner: Scala3TypeRef?` + `termArgumentName: String?` as one of its three
  mutually-exclusive argument shapes, with its own KDoc naming exactly this use: *"a member term of another
  declaration, e.g. an enum case `val` in the enum's companion (Phase 4, 04-06). Pickles as `TERMREF <name>
  -> THIS -> TYPEREF <owner>$`."* — **CONFIRMED already supported, no model or emitter change needed for
  the annotation shape itself.** `Scala3TreePickler`'s own annotation-argument pickling
  (`kettle-tasty-emitter/.../Scala3TreePickler.kt`, the region around lines 200-250 the plan's `<interfaces>`
  cites) already threads `termArgumentOwner` through `ownerReference` for the enum-case case — reused
  verbatim, not re-measured this task, since it is orthogonal to nested-module emission.

---

## Verdict: emitted shape

**Plain nested Scala 3 `object`, NOT `case object`.** Four reasons:

1. **31-RESEARCH.md already rung-3-proved a plain `object` under a `sealed` parent gives real
   exhaustiveness** (`Shape2`/`Dot`, real scalac `-Werror`, no warning), and 31-03 re-confirmed it this
   phase (`Shape2` exhaustive match compiling `-Werror` and executing `dot|line(3)`). This task's own
   native-dotc measurement (above) confirms the MECHANISM: `@Child` is a pure function of "this child is a
   term symbol", completely independent of `case`-ness — both `Body3` and `Body4` carry byte-identical
   `@Child` TERM-argument shapes on their sealed parent. A plain `object` therefore participates in
   exhaustiveness exactly as well as a `case object` does; `case`-ness buys nothing here.
2. **It is IDENTICAL to what Kettle already emits for a TOP-LEVEL Kotlin `data object`.** `mapObjectDef`
   never reads `isData` at all (confirmed again this task, unchanged from 31-RESEARCH.md's own reading) —
   a top-level `data object` and a top-level plain `object` already produce the exact same
   `Scala3ObjectDef` shape. Routing the nested case through the identical mechanism keeps BOTH routes
   consistent with each other instead of diverging into "top-level `data object` → plain object" vs.
   "nested `data object` → case object" — two different fidelity policies for the same Kotlin source
   construct would be an unforced inconsistency.
3. **Kotlin's own compiled bytecode already provides the structural `equals`/`hashCode`/`toString`** —
   confirmed by 31-01's real `javap` dump: `Body2$Mem`'s real `.class` (compiled by real kotlinc from the
   `dataObjectFixture` source set) already carries `public java.lang.String toString()` /
   `public int hashCode()` / `public boolean equals(java.lang.Object)`, with `toString` measured at runtime
   in 31-03 returning `"BareSingleton"` for the bare case — with ZERO mapper work. The observable fidelity
   delta a `case object` would add on TOP of that is therefore confined to `Product`/`Serializable`/
   `Singleton` parent traits and `productArity`/`productPrefix`/`productElement`/`productElementName`/
   `canEqual` (this task's own measurement, table above) — no Phase 31 success criterion (ROADMAP SC1/SC2/
   SC3, all about "derives", "participates in exhaustive pattern matching", "real JVM execution referencing
   these singletons") requires any of those.
4. **`case object` needs new, unmeasured TASTY ground truth in `kettle-tasty-emitter`** — a `CASE` module
   flag (measured this task, `Scala3TreePickler.moduleFlags` writes ONLY `OBJECT` today, confirmed at
   `kettle-tasty-emitter/.../Scala3TreePickler.kt:769-773`), PLUS `Product`/`Serializable`/`Singleton`
   parent wiring, PLUS six new synthesized methods with real semantics (`hashCode`'s Scala-string-hash
   `INTconst`, `productElement`'s `IndexOutOfBoundsException` throw, etc.) — in a phase this plan's own
   `<frozen_boundary_finding>` already documents as forced into ONE unplanned emitter touch (the
   standalone-nested-module route). Adding a SECOND, larger, unmeasured emitter surface (the `CASE` shape)
   in the same phase violates this project's own "refuse more, ship less" precedent
   (31-RESEARCH.md § "Anti-Patterns to Avoid" already flags "'Fixing' the `fun <R : OUT>` emitter blocker
   speculatively" as out of scope for the identical reason — an unrelated gap must not piggyback on this
   one). `case object` fidelity is deferred to v1.5 as a named candidate (below), not silently dropped.

---

## Verdict: layers that must change

1. **`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`**,
   `Scala3ObjectDef.init` (`:621-624`) — the `containsAll` guard must be relaxed to a narrower, explicit
   partition: every `nestedObjects` entry is EITHER (a) a nested class's own companion (paired with a
   `nestedClasses` sibling of the same `simpleName`, the pre-existing shape) OR (b) a standalone nested
   singleton (Phase 31 / DATAOBJ-01's new shape) — expressed as an explicit `require` on the UNPAIRED
   remainder rather than deleted outright, per this plan's own `<action>` instruction. Reason: the model
   itself is the FIRST gate; a standalone nested module cannot even be constructed today.
2. **`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`**,
   `mapTopLevelClass`'s `CLASS`/`INTERFACE` branch (~`:305-347`) and `mapObjectDef` (~`:904-980`) — must
   partition nested objects into "sealed-hierarchy child" (routed through the parent's companion, given an
   owner-qualified `jvmFacadeInternalName`) vs. everything else (still refused `NESTED_CLASS`), and add the
   routed child to `childIsEmittable`. Reason: this is where the 08-07 exclusion currently refuses EVERY
   nested object unconditionally; the narrowing happens here.
3. **`kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt`**,
   `childAnnotations` (~`:43-57`) — the `sub.isObject` branch must build an OWNER-qualified TERM `@Child`
   argument (`termArgumentOwner`/`termArgumentName`) instead of the package-qualified top-level form, for a
   child whose declared name is dotted (nested). Reason: `Scala3Annotation` already supports this shape
   (confirmed above); only the MAPPER'S choice of which shape to build needs to change.
4. **`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`**,
   `moduleClass` (`:679-725`) — must additionally emit each `nestedObjects` entry that has NO matching
   `nestedClasses` sibling, using the SAME `moduleValue`/`moduleClass` pair the paired branch already calls,
   owner-threaded the same way. Reason: measured above — this loop is the ONLY place standalone nested
   emission can happen, and it currently cannot reach such an entry at all.
5. **`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`**,
   `nestedSpecsFor` (`:559-580`) — must additionally yield a `RuntimeBackingKind.MODULE_FACADE` spec for
   each standalone nested `Scala3ObjectDef`, not just for a nested case class's paired companion. Reason:
   measured above — without this, `Body2.Mem` would TYPECHECK (once layers 1-4 land) but fail at EXECUTION
   with a missing `MODULE$`, exactly like the pre-08-05 top-level `object` gap this same `MODULE_FACADE`
   mechanism already closed.

**Not changed:** `Scala3Annotation`'s three-shape union (already sufficient), `Scala3TreePickler`'s
annotation term-argument pickling (`ownerReference`, already proven for enum-case `@Child`s),
`kettle-metadata-frontend/src/main` (31-02 Task 1 already exonerated it by measurement — the front end
already extracts a nested `object`'s `isData`/`kind`/nesting correctly; the gap is entirely on the
representation side).

---

## FLAGGED: frozen-boundary finding

**`kettle-tasty-emitter/src/main` must change for this plan to reach SC2/SC3's nested shape.** This is a
FLAGGED, authorization-cited finding, not a silent expansion.

31-CONTEXT.md § "Frozen boundary this phase" states: *"`kettle-mapper/src/main` and
`kettle-tasty-emitter/src/main` are IN scope **only if** research shows the representation path is
genuinely missing/broken downstream — do not pre-emptively edit them; investigate first."* This task's own
measurement (above) confirms the representation path IS genuinely missing/broken downstream, at two exact,
quoted, file:line locations: `Scala3TreePickler.moduleClass`'s `nestedClasses`-driven loop
(`:701-709`, unreachable for a standalone `nestedObjects` entry) and `RuntimeBackingSpec.nestedSpecsFor`'s
`.filter { it.isCase }` (`:559-560`, produces nothing for a standalone nested module). The condition is
met; `kettle-tasty-emitter/src/main` is IN scope.

ROADMAP.md § "Cross-cutting rules for every v1.4 phase" states: *"**Frozen-engine boundary LIFTED, precisely
scoped.** `kettle-model/src/main`, `kettle-mapper/src/main`, `kettle-tasty-emitter/src/main`, and
`kettle-metadata-frontend/src/main` are IN scope for real edits this milestone — the first time since v1.2
Phase 22 — because that's exactly where all five bugs live. Every OTHER module's `src/main` remains frozen
and untouched: `kettle-consumer`, `kettle-gradle-plugin`, `kettle-consumer-support`, `kettle-sbt-plugin`,
`kettle-mill-plugin` — v1.4 is exclusively engine-correctness work, no delivery-layer changes expected or in
scope."* All four engine modules are unfrozen for v1.4 as a whole; this plan's edit to
`kettle-tasty-emitter/src/main` falls squarely inside that milestone-level authorization AND inside
31-CONTEXT's own phase-level conditional clause (the condition — genuinely missing downstream — is met by
measurement, not assumption).

**The five delivery-layer modules remain untouched by this plan**: `kettle-consumer`,
`kettle-gradle-plugin`, `kettle-consumer-support`, `kettle-sbt-plugin`, `kettle-mill-plugin`. So does
`kettle-metadata-frontend/src/main` (31-02 already exonerated it; this task's own re-read of the mapper/
emitter/model layers found no reason to revisit that exoneration).

This measurement does **not** contradict the plan's own `<frozen_boundary_finding>` note — it confirms it
exactly, at the same two file:line locations that note already named, now backed by a fresh read of current
`master` source rather than the note's own prior paraphrase.

---

## Deferred to v1.5

**`case object` fidelity for a Kotlin `data object`** (module `CASE` flag + `Product`/`Serializable`/
`Singleton` parents + `hashCode`/`toString`/`canEqual`/`productArity`/`productPrefix`/`productElement`/
`productElementName`), with the measured delta as the concrete spec a future phase would implement:

- `Scala3ObjectDef` gains an `isCase: Boolean` field (mirroring `Scala3ClassDef.isCase`).
- `Scala3TreePickler.moduleFlags` gains a `CASE` byte before `OBJECT` when `obj.isCase` (measured order:
  `CASE`, `OBJECT`, both on the paired `VALDEF` and the module's own `TYPEDEF` close).
- `Scala3TreePickler.moduleClass`'s parent-building step gains, for a case module, `SELECTtpt Product`
  (`scala.Product`, via `_root_.scala`), `SELECTtpt Serializable` (`scala.Serializable`), and a bare
  `TYPEREF Singleton` (`scala.Singleton`) — three additional parents beyond the existing `classParent`
  `APPLY`.
- Six new synthesized `OVERRIDE, SYNTHETIC` methods on the module class: `hashCode(): Int` (a
  Scala-string-hash-derived `INTconst`, measured `77237` for `"Mem"` — the exact hash algorithm would need
  its own small ground-truth spike, likely `scala.util.hashing.MurmurHash3.stringHash` applied to the case
  name, matching `case object`'s own real runtime `hashCode`), `toString(): String` (the case's own bare
  name as a `STRINGconst`), `canEqual(that: Any): Boolean` (an `isInstanceOf` check against the module's own
  singleton type), `productArity: Int = 0`, `productPrefix: String = <case name>`,
  `productElement(n: Int): Any` (throws `IndexOutOfBoundsException` for any `n`, since arity 0), and
  `productElementName(n: Int): String` (same throw).
- `RuntimeBackingSpec`'s corresponding `MODULE_FACADE`/`CASE_CLASS`-adjacent spec would need to decide
  whether these six methods need real JVM bytecode backing (a `data object`'s real Kotlin bytecode already
  has `equals`/`hashCode`/`toString`, but NOT `canEqual`/`productArity`/`productPrefix`/`productElement`/
  `productElementName` — those five would need genuine NEW forwarders or synthesized bodies, an open
  question this note flags but does not resolve).
- Full raw dumps backing every line above: `evidence/31-04-native-scala-nested-case-object.txt`.

---

## Out of scope

The general 08-07 nested-object exclusion is **NOT lifted**. Only a nested `object`/`data object` that is a
declared child of its enclosing class's own `sealedSubclasses` is routed through the new mechanism.
Every other nested object shape keeps the pre-existing `NESTED_CLASS` refusal and its pre-existing message,
unchanged:

- a nested `object` inside a NON-sealed class,
- a nested `object` inside a sealed class that is NOT among that class's `sealedSubclasses`,
- a nested `object` inside another `object` (not a class body at all),
- a nested `enum class`.

`NestedObjectSealedChildTest` (31-04 Task 2) pins all four negative cases plus the narrow positive case.

---

## Metadata

**Confidence:** HIGH for every row in "Measured: native dotc target shape" and "Measured: Kettle's current
layers" — every claim is backed by a real command run this session (native dotc dumps) or a fresh read of
current `master` source at the cited file:line (Kettle layers), not by re-quoting a prior document's own
summary of either.

**Measured:** 2026-09-10, Scala 3.8.4 (this project's default matrix leg). Not re-measured against 3.3.8 —
Phase 31's own validation strategy runs the FULL engine suite on both legs at the phase gate (31-06), which
would surface any leg-specific TASTY-shape divergence; this plan's own Task 3 verify only requires the
default leg green with zero golden-byte movement, per the plan's own `<verification>` block.
