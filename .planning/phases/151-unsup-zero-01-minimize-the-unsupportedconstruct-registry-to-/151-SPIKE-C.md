# Spike C: nested/inner/sealed, bounds, naming/collision and (c)-proof ground truth

Evidence only, no production change. Probe sources: `151-spike-c/kt/`, `151-spike-c/scala/`, `151-spike-c/java/`;
raw outputs: `151-spike-c/out/`. Paths below are relative to `151-spike-c/`.

## Method and tool provenance

- Local `kotlinc` is 2.0.21 (not the pin). The pinned `kotlin-compiler-embeddable-2.4.0.jar` from the Gradle cache ran
  every Kotlin probe (`K2JVMCompiler`, stdlib 2.4.0). Compile diagnostics for the four inner-class refusals were also run
  on 2.0.21 (`out/kotlinc-2.0.21-inner-diagnostics.txt`) and are identical. The reified reflection run was also done on
  2.0.21 (`out/run-Reified-reflective-kotlinc-2.0.21.txt`) with the same result.
- `scalac` is 3.9.0 (the single Scala leg), JVM JDK 21. TASTY dumps are `scalac -print-tasty`.
- Per 151-RULES section 5 every fact below is tagged `CI-confirm` until a committed `pluginDeriveFixtures` folder
  asserts it on the pinned compiler in a green CI run. Local measurement never resolves a CI-confirm line. `javac` models
  (the descriptor-reconciling bridge) stand in for classfile bytes the real emitter would write.
- Class legend: (a) unreachable or unobservable, stop reporting; (b) liftable; (c) provably impossible.
- `scala/scala3#27176` is unrelated to any shape here and is not cited.

## 1. Nested object and nested enum (probe `kt/Outer.kt`, `scala/NestedShapes.scala`)

kotlinc 2.4.0 (`javap -p`): `Outer$Registry` is `public final` with `public static final Outer$Registry INSTANCE`;
`Outer$Mode` is `public final ... extends java.lang.Enum<Outer$Mode>` with `A`, `B`, `$VALUES`, `$ENTRIES`, `values()`,
`valueOf(String)`, `getEntries()`. The outer `Outer` has only its constructor.

scalac 3.9.0 for `class Outer; object Outer { object Registry; enum Mode { case A, B } }` emits (`out/scalac-NestedShapes-classes.txt`):
`Outer`, `Outer$`, `Outer$Mode`, `Outer$Mode$`, `Outer$Mode$$anon$1`, `Outer$Registry$`. TASTY (`out/tasty-NestedShapes.txt`)
carries `Registry` and `Mode` as members of the module class `Outer$`. A Scala consumer using `Outer.Registry.tag()`,
`Outer.Mode.A`, `Outer.Mode.values.length` and an exhaustive `match` over `Outer.Mode` compiles and runs against the
Scala-emitted shape (`out/run-NestedShapes.txt`: `reg`, `A`, `2`, `2`).

JVM names the Scala shape resolves to versus the Kotlin classes:

| Declaration | Kotlin JVM class | Scala 3 JVM class | Same name |
|---|---|---|---|
| `Outer.Mode` enum root | `Outer$Mode` | `Outer$Mode` (+ `Outer$Mode$` companion) | yes (same pairing as a top-level enum) |
| `Outer.Registry` object | `Outer$Registry` (`INSTANCE`) | `Outer$Registry$` (`MODULE$`) | no: forwarders must `GETSTATIC Outer$Registry.INSTANCE`, which is exactly the existing nested sealed-child-object path (`jvmFacadeInternalName` override to `Outer$Case`) |

Both shapes need no new classfile mechanism. `CI-confirm` (needs `pluginDeriveFixtures` fixtures on the pin).
verdict: (b) nested object
verdict: (b) nested enum

## 2. Inner shapes (probes `kt/Inner.kt`, `kt/InnerIn*.kt`, `kt/InnerOk.kt`, `scala/InnerChain.scala`)

kotlinc 2.4.0 rejects all of these (`out/kotlinc-2.4.0-*.txt`; identical on 2.0.21):

- `inner data class Row` inside a class: `modifier 'inner' is incompatible with 'data'` and the mirror diagnostic.
- `inner class` inside `object`: `modifier 'inner' is not applicable inside 'standalone object'`.
- `inner class` inside `interface`: `... inside 'interface'`.
- `inner class` inside `companion object`: `... inside 'companion object'`.

The mapper arms in `innerRefusalReason` (`inner.isData`, `owner.isCompanion || owner.kind == OBJECT`) can therefore not be
reached from kotlinc-compiled input, so there is no shape to lift and no copy/componentN/Mirror synthesis question
(it never arises). `CI-confirm`: the measurement is itself the CI row (a negative kotlinc compile of the probe).
verdict: (a) inner data class
verdict: (a) inner class in object
verdict: (a) inner class in interface
verdict: (a) inner class in companion

Multi-level `inner class Mid { inner class Leaf(val z: Int) }` is valid (`out/javap-InnerOk.txt`): `Host$Mid$Leaf` has ctor
`(Host$Mid, int)`, `Host$Mid` has ctor `(Host)`. The scalac shape `object Host { class Mid(outer: Host); object Mid {
class Leaf(outer: Mid, val z: Int) } }` emits `Host$Mid`, `Host$Mid$`, `Host$Mid$Leaf` (`out/scalac-InnerChain-classes.txt`),
the same JVM names as kotlinc. The single-level shape `Host$Plain` already matches, so the multi-level form is the existing
companion-hosted nested-class model applied recursively (class inside the nested class's companion), outer instance first.
`CI-confirm`.
verdict: (b) multi-level inner (A.B.C)

## 3. Non-public sealed child (D-5 option 4) and the `PermittedSubclasses` disagreement (probe `kt/Sealed.kt`)

kotlinc 2.4.0 (`out/javap-Sealed-child-flags.txt`): a `private` nested or top-level child is a package-private JVM class
(flags `ACC_FINAL, ACC_SUPER`, no `ACC_PUBLIC`); an `internal` top-level child is `ACC_PUBLIC`. `internal` is rejected as
a nested member of an interface.

Scala shape measured with scalac 3.9.0, library compiled separately from the client (`scala/PrivChild*.scala`,
`out/scalac-PrivChild-clients.txt`): `sealed trait S` with public nested `Pub`, `private class Priv` in the companion,
public `Top`, top-level `private class PrivTop`. Scala emits the private classes as `public` JVM classes
(`S$Priv`, `PrivTop`). Clients:

- partial `match` (`Pub`, `Top`): warning E029 `match may not be exhaustive. It would fail on pattern case: _: spike.S.Priv, _: spike.PrivTop`;
- same plus `case _ =>`: no diagnostic;
- naming `S.Priv` in a client: error E173 `private class Priv can only be accessed from object S`.

So scalac keeps `sealed`, knows the private children from TASTY, and gives native Scala behaviour. Emitter gap, from
`Scala3TreePickler` (class `TYPEDEF` flags written: `CASE`, `ENUM`, `SEALED`, `TRAIT`, `ABSTRACT` only) and
`Scala3ClassDef` (fields: no visibility): a `PRIVATE` modifier on a class TYPEDEF and a visibility field on the model are
the missing pieces; the `@Child` list is already emitted by `SealedHierarchySynthesis.childAnnotations`. Not measured here:
the emitter writing `PRIVATE` end to end. `CI-confirm` plus UNVERIFIED for the emitter step.
verdict: (b) private/internal-non-public sealed child (emit sealed, private child)

`PermittedSubclasses` versus `@Metadata` (`out/dump-Sealed-metadata-vs-permitted.txt`, tool `kt/DumpSealed.kt`, 2.4.0
output, jvm-target 21): for `S` (public, private nested, nested object, top-level public/private/internal children and a
sealed sub-interface), for `SC` (private child) and for `Mid` the two lists are identical sets in all three hierarchies.
The disagreement is produced only by the ASM-patched jars in `PermittedSubclassesDisagreementTest` (`patchedJar`
removes or adds a `permittedSubclasses` entry), never by kotlinc. With `-jvm-target` below 17 the attribute is absent and
`@Metadata` is authoritative (existing rule). The input is inconsistent by construction, so the refusal is a defensive
check over tampered or post-processed jars, not a representability gap. `CI-confirm`: a `pluginDeriveFixtures` fixture
with a private child asserting that no `PermittedSubclasses` refusal appears.
verdict: (c) PermittedSubclasses-vs-@Metadata disagreement (input inconsistent by construction; stays as defensive refusal)

## 4. Bounds (probes `kt/Bounds.kt`, `scala/Bounds.scala`, `java/Fns$.java`)

Erased descriptors (`out/javap-Bounds-scalac-vs-kotlinc.txt`):

| Shape | kotlinc 2.4.0 | scalac 3.9.0 |
|---|---|---|
| `class Paired<A, B : Comparable<A>>` ctor | `(Object, Comparable)V` | `(Object, Comparable)V` identical |
| `class Ranked<T : Comparable<T>, Serializable>` ctor / `one()` / `cmp` | `(Comparable)V`, `()Comparable`, `(Comparable)I` | `(Serializable)V`, `()Serializable`, `(Serializable)I` |
| `where T : Serializable, Comparable<T>` (reversed) | `(Serializable)` | `(Serializable)` identical |
| `fun <T> pick(x: T, y: T) where T : Comparable<T>, T : Serializable` | `(Comparable, Comparable)Comparable` | `(Serializable, Serializable)Serializable` |
| `pickRev` (reversed bound order) | `(Serializable, Serializable)Serializable` | `(Serializable, Serializable)Serializable` |

kotlinc erases to the FIRST bound; scalac picks one erasure independent of order (here `Serializable` both ways).

Sibling bound: scalac TASTY for `class Paired[A, B <: Comparable[A]]` (`out/tasty-Bounds.txt`): `B`'s `TYPEBOUNDS` upper is
`APPLIEDtype(Comparable, TYPEREFsymbol <A's TYPEPARAM>)` with prefix `THIS -> TYPEREFsymbol <class>`; the same machinery as a
self-referencing F-bound, referencing the sibling's symbol instead. Erasure is identical on both sides, so only the
pickling of the sibling reference is open. `CI-confirm`.
verdict: (b) CLASS_LEVEL_APPLIED_FBOUND sibling-parameter bound

Multi-bound at method level: a consumer compiled against the Scala shape calls `Fns$.pick:(Serializable,Serializable)Serializable`
(`out/run-Bounds-bridge.txt`, call-site excerpt). A forwarder carrying the Scala-erased descriptor, casting both arguments
to `Comparable` and calling kotlinc's `BoundsKt.pick:(Comparable,Comparable)Comparable`, then casting the result to
`Serializable`, runs and prints `pear`. Without the reconciliation (stub carrying kotlinc's descriptor) the same consumer
fails: `NoSuchMethodError: 'java.io.Serializable spike.Fns$.pick(java.io.Serializable, java.io.Serializable)'`. No dotc
erasure is touched. The bridge was modelled in Java; the real emitter writes the same bytecode.
`CI-confirm` and UNVERIFIED in the emitter.
verdict: (b) FBOUNDED_METHOD_TYPE_PARAMETER multi-bound via descriptor-reconciling forwarder

Multi-bound at class level (`Ranked`): constructor and member descriptors differ the same way, so the Scala-facing
descriptors must exist on the Kotlin class itself (added overloads via `ClassFileEditor`, precedent: the value-class
erasure bridge). Not measured end to end here.
verdict: (b) CLASS_LEVEL_APPLIED_FBOUND multi-bound (UNVERIFIED: host-class overload addition not run)

## 5. UNNAMED_PACKAGE (probe `kt/NoPackage.kt`, `scala/NoPkg*.scala`)

kotlinc 2.4.0 puts everything in the default package: `NoPackageKt` (static `greet`), `Plain`, `Reg` (`INSTANCE`)
(`out/javap-NoPackage.txt`). Consumers, scalac 3.9.0 against the raw Kotlin classes (`out/scalac-NoPackage-consumers.txt`):

- consumer in a named package: `Not found: Plain`, `Not found: NoPackageKt`; `_root_.Plain`: `value Plain is not a member of <root>`;
- consumer in the empty package: `Plain(3).twice()` and `NoPackageKt.greet("x")` compile; `Reg.id()` fails only because
  the raw Kotlin `Reg` is a Java class, not a Scala object.

The empty-package TASTY shape DOES exist: scalac emits `PACKAGE` with `TERMREFpkg 1 [<empty>]` (a simple, unqualified
name) for a package-less Scala file (`out/tasty-NoPackage.txt`, name table entry `1: <empty>`), and an empty-package Scala
consumer compiles against the scalac-emitted shape (`out/scalac-NoPackage-scala-shape-consumers.txt`) while a
named-package consumer cannot reference it (`Not found: Plain`), a native Scala/Java reachability rule independent of
Kettle. The mapper comment "no measured TASTY shape" (`ModuleMapping.toScala3`) is therefore false: the shape is
measured above, and what remains is the emitter writing a bare `<empty>` simple name where `NameTableWriter.qualified`
currently rejects a blank dotted name.

What an empty-package consumer can do: use a derived Scala-view `object`/class/facade of the default-package module.
What no consumer can do: reach it from any named package (true of the raw Kotlin classes too).

This is NOT a measured (c): the claim "unreachable" is false for the empty package, so UNNAMED_PACKAGE is reclassified (b)
with a documented reach limit. Per 151-RULES section 6 this must be reported to the orchestrator; 151-27 assumes (c).
`CI-confirm`.
verdict: (b) UNNAMED_PACKAGE (liftable for empty-package consumers; named-package consumers unreachable natively)

## 6. Reified (probe `kt/Reified.kt`, `java/ReifiedInvoke.java`, `scala/InlineBody.scala`)

kotlinc 2.4.0 compiles `inline fun <reified T> isA(x: Any?) = x is T` and `clsOf<T>(): Class<T> = T::class.java` to
public static methods flagged `ACC_PUBLIC, ACC_STATIC, ACC_FINAL, ACC_SYNTHETIC` whose bodies call
`Intrinsics.reifiedOperationMarker` (`out/javap-Reified.txt`). Invoking them reflectively from a JVM
(`out/run-Reified-reflective.txt`; identical on 2.0.21):

```
isA -> InvocationTargetException cause: java.lang.UnsupportedOperationException: This function has a reified type parameter and thus can only be inlined at compilation time, not called directly.
clsOf -> InvocationTargetException cause: java.lang.UnsupportedOperationException: This function has a reified type parameter and thus can only be inlined at compilation time, not called directly.
```

Scala `inline` cannot carry a Kotlin body: scalac's TASTY for `inline def isA[T](x: Any) = x.isInstanceOf[T]` stores the
body as Scala trees under an `INLINE` DEFDEF (`out/tasty-InlineBody.txt`) and the JVM class has no `isA` method at all
(`javap` of `ScalaInline$`: only `MODULE$`, constructor, `writeReplace`). A Kettle `inline` forwarder would have to
re-express the Kotlin IR body as Scala trees, i.e. translate arbitrary Kotlin code. The non-inlined host cannot be the
target, as measured above. So the call-site-inlining half (reified type parameter actually used in the body) cannot be
backed by calling the host; the only routes are body translation (out of scope) or generating a `Class`-taking variant
by bytecode rewriting (the separate route-a plan). `CI-confirm`.
verdict: (c) reified call-site inlining via a plain host call (7a) (host throws; Scala inline needs Scala body trees)

Side finding: a `reified` parameter that the body never uses reifiedly gets NO marker call and runs when invoked
non-inlined (`plainInline(T)`: `javap -c` shows only `areturn`; reflective call prints `x`). That subset is directly
callable and is not covered by the (c) above. Detecting it needs a bytecode scan for `reifiedOperationMarker` in the host
method. `CI-confirm`.
verdict: (b) reified type parameter unused by the body (no marker; host callable)

## 7. Naming and collision causes (probes `kt/coll/*.kt`, `scala/coll/*.scala`)

kotlinc descriptors: `out/javap-Collisions-kotlinc.txt`; scalac results: `out/scalac-Collisions-candidates.txt` and
`out/scalac-Collisions-consumers.txt`.

1. Receiver or context-parameter name equal to a parameter name (`FunctionMapping`, two raises). JVM descriptors ignore
   names: `Int.addTo(receiver: Int)` is `addTo(II)I`, `String.joinWith(self, \`$this\`)` is `(String,String,String)String`,
   `context(ctx: String) withCtx(ctx2)` is `(String,I)String`. The Scala shape with the synthesized receiver parameter
   renamed (`def addTo(receiver: Int, receiver0: Int)`) compiles (S1). Names are not part of the Scala call shape
   for a Kotlin extension/contextual call. `CI-confirm`.
   verdict: (b) receiver/context name collision (rename the synthesized parameter)

2. Cross-file same-erasure top-level function. kotlinc accepts `pick(List<String>)` in one file and `pick(List<Int>)` in
   another (two facades, both `(Ljava/util/List;)Ljava/lang/String;`); the same signature in two files is a Kotlin error
   (`conflicting overloads`, `out/kotlinc-2.4.0-crossfile-redeclaration.txt`). One merged Scala object with both fails:
   `Conflicting definitions ... have the same type (xs: List): String after erasure` (S2a). With
   `@targetName("pick$C2b")` on one it compiles, emits `pick` and `pick$C2b` with the same erased descriptor but different
   names, and a consumer calling both overloads compiles (S2b/S2c). The forwarder for `pick$C2b` targets the other facade's
   real `pick`. `CI-confirm`.
   verdict: (b) cross-file same-erasure top-level function (`@targetName` disambiguation)

3. Cross-file same-name top-level PROPERTY (`ModuleMapping` value-value raise): kotlinc 2.4.0 reports
   `conflicting declarations` for the same package-level property in two files (`out/kotlinc-2.4.0-crossfile-redeclaration.txt`),
   so the raise is unreachable from kotlinc input.
   verdict: (a) top-level property declared in two files

4. Top-level property `foo` plus no-argument function `foo()` in one package (`ModuleMapping` function-vs-getter raise):
   kotlinc accepts it (`getFoo()` and `foo()` distinct). Scala `val foo` plus `def foo()` in one object fails
   (`Conflicting definitions`, S6). With `@targetName("getFoo") val foo` and `@targetName("foo") def foo()` it compiles, a
   consumer using `C6Kt.foo` and `C6Kt.foo()` compiles, and the JVM names are `getFoo()` and `foo()`, the Kotlin names
   (S6b/S6c). Not one of the five named causes; owned by the cross-file merge lane. `CI-confirm`; UNVERIFIED that the
   pickler can write `@targetName` on a `val`.
   verdict: (b) top-level property vs same-name no-arg function

5. Companion `apply` re-homing. `fun Foo(s: String): Foo` beside `class Foo` with companion: Scala package-level
   `def Foo` next to `object Foo` fails with `Foo is already defined as object Foo` (S3a_b), and so does an extension
   `extension (r: Int) def Foo(): Foo` (S3a_c). A consumer cannot then call `5.Foo()`. For the plain-argument case the
   existing re-homing as `Foo.apply` is the only shape; the extension-receiver form (`fun Int.Foo()`) has no Scala shape under
   that name. The other not-re-homed reasons (context parameters, suspend, value-class mangled default, operator alias,
   synthesized copy overload) are expressible as `object Foo { def apply(...)(using ...) }`, but Kettle's forwarder wiring for
   each was not measured here. `CI-confirm`.
   verdict: (c) extension-receiver function named like a companion object (Scala "already defined")
   verdict: (b) other re-homing reasons (context parameter, suspend, mangled default, copy overload; UNVERIFIED in Kettle)

6. Operator alias collision (`get(Int)` plus `invoke(Int)` both mapping to `apply(Int)`). Two `apply(i: Int): String` with
   distinct `@targetName("get")`/`@targetName("invoke")` compile as a class (S4) but any call is rejected:
   `Ambiguous overload. The overloaded alternatives of method apply in class Table with types (i: Int): String (i: Int): String
   both match arguments ((1 : Int))` (S4c). Only one `apply` alias can exist; the plain `get`/`invoke` forms remain callable
   (S4b shape compiles). The only loss is the `t(1)` sugar for the second operator.
   verdict: (c) second operator alias onto the same Scala `apply` signature (plain-named Kotlin members stay)

7. Synthesized companion member versus a declared one (`CompanionSynthesis`). Scalac 3.9.0 accepts a user companion
   `def apply(x: Int): P` beside `case class P(x: Int)` (the synthetic `apply` is suppressed) and a companion `def copy(p: P)`
   plus `def apply(s: String)` (S5a/S5b). Distinct signatures coexist; the same signature lets the declared one win, so
   emitting the synthesized member whenever the signatures differ loses nothing and the refusal can be narrowed to the
   same-signature case, where the declared member replaces the synthesized sugar. `CI-confirm`.
   verdict: (b) synthesized companion member colliding with a declared one (emit when signatures differ)

## 8. Shape table and routing

| Shape | Class | Owning plan | Note |
|---|---|---|---|
| nested `object` | (b) | 19 | forwarders to `Outer$Registry.INSTANCE` |
| nested `enum class` | (b) | 19 | `Outer$Mode` name pairs as top-level enum |
| inner data class | (a) | 21 | kotlinc rejects |
| inner in object/interface/companion | (a) | 21 | kotlinc rejects |
| multi-level inner | (b) | 21 | nested-in-nested companion hosting |
| non-public sealed child | (b) | 22 | needs PRIVATE class flag in model and pickler |
| `PermittedSubclasses` disagreement | (c) | 22/23 | inconsistent by construction, defensive |
| class sibling bound | (b) | 32 | identical erasure, pickle sibling ref |
| class multi-bound | (b, UNVERIFIED) | 32 | host-class overloads |
| method multi-bound | (b) | 33 | reconciling forwarder, measured model |
| UNNAMED_PACKAGE | (b) | NONE | reclassified; 151-27 assumes (c) |
| reified call-site inlining (7a) | (c) | 36/37 | host throws; Scala inline needs trees |
| reified unused by body | (b) | NONE | marker-free host is callable |
| receiver/context name | (b) | 24 | rename |
| cross-file same-erasure fn | (b) | 25 | `@targetName` |
| cross-file property redeclaration | (a) | 25 | kotlinc rejects |
| property vs no-arg fn | (b) | 25 | `@targetName` on val and def |
| extension fn named like companion | (c) | 24/27 | Scala "already defined" |
| other re-homing reasons | (b, UNVERIFIED) | 24 | `apply` with `using` |
| operator alias duplicate | (c) | 24/27 | ambiguous overload |
| synthesized vs declared companion member | (b) | 25 | narrow to same signature |
