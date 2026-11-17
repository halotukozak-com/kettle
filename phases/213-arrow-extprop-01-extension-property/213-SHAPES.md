# Phase 213: Extension property shapes, measured

Measured 2026-11-17. Scala versions: 3.3.9, 3.9.0, 3.10.1 (`kettleScalaPushLegs=3.3.9,3.9.0,next`; the `next` leg was taken as 3.10.1 as the plan says, and 3.10.1 resolved and ran). Every row below was compiled with `-Wconf:any:e` (warnings are errors) and RUN on each version; an entry reads "ran" only when the program printed the expected output.

## Method and honest limits

- Jars measured against (original, published, Kotlin-compiled, from the Gradle cache):
  - `arrow-atomic-jvm-2.3.0.jar`, sha256 `9605a129250898db4a8e1011fb6faab1f1ade1dea290dae467eae2e60289f755`
  - `arrow-fx-coroutines-jvm-2.3.0.jar`, sha256 `42dc337808b9d64fb75e0145517afb49e2ac083139d03f1117aff03e43d095d4`
  - `arrow-fx-stm-jvm-2.3.0.jar`, sha256 `9fc9f5034af88c43e47b5c10117131d7bbb40c39f165d416ddce6cc88e0ed717`
  - paths: `~/.gradle/caches/modules-2/files-2.1/io.arrow-kt/<artifact>/2.3.0/<hash>/<artifact>-2.3.0.jar`; `kettleArrowRelease` and `kettleArrowFxProofRelease` are both 2.3.0, so the pinned release was used.
- NOT done: the plan asked for the "real derived" jar. No Kettle derivation was run (no Gradle build, no consumer-fixture cache entry). Reason: today the metadata front end refuses every extension property (`extension property (has a receiver type) is not representable here`) and the IR front end skips them, so a derived jar contains NO extension property; there is nothing derived to compile against for these members. The measurement instead hand-writes the Scala 3 spelling (the thing the emitter must produce) and compiles it against the ORIGINAL Kotlin jars, which is what a derived facade's forwarders call into. What this does not prove: that the TASTY the emitter will pick for these members is accepted when read from a derived jar (that is plan 03/04's test). Not run: the metadata front end against the real jars to confirm its refusal text (read from source only, see "Data availability").
- The `-Yprint-tasty` route was replaced by `-Xprint:typer` (desugared extension) plus `javap -p` on the compiled output; no TASTY dump was taken, so "parameter clauses" below are the typer view, not a raw TASTY tree.
- Kotlin source for the synthetic shapes was compiled with the host `kotlinc` 2.0.21 (Homebrew), not the repo's kctfork route. JVM shapes (`javap`) of static facade accessors are stable across these versions; it is a limit on "same compiler as the fixtures".
- kotlin-stdlib on the Scala class path: 2.4.21 (Gradle cache). scalac does not read Kotlin metadata, so the stdlib version is irrelevant to these results.

## The real members (javap of the ORIGINAL jars)

### arrow-atomic `value`

Facade class `arrow.atomic.AtomicKt` (source file `Atomic.kt`), static, type parameter on the METHOD:

```
public static final <T> T getValue(java.util.concurrent.atomic.AtomicReference<T>);
public static final <T> void setValue(java.util.concurrent.atomic.AtomicReference<T>, T);
```

Important fact: on the JVM, `arrow.atomic.Atomic<T>` is a typealias of `java.util.concurrent.atomic.AtomicReference<T>`; the descriptor carries `AtomicReference`, the metadata carries the alias. The emitter must decide whether the Scala receiver is spelled `Atomic[T]` (alias, only if the derived jar also derives the alias) or the expanded `AtomicReference[T]`. Both erase to the same JVM method. (`class arrow.atomic.Atomic` does not exist in the jar; `javap arrow.atomic.Atomic` fails with "class not found".)

### `errorOrNull`

It is NOT in arrow-core. It is in arrow-fx-coroutines: facade `arrow.fx.coroutines.BracketKt` (source file `Bracket.kt`):

```
public static final java.lang.Throwable getErrorOrNull(arrow.fx.coroutines.ExitCase);
public static void getErrorOrNull$annotations(arrow.fx.coroutines.ExitCase);
```

A `val`, NON-generic, receiver `arrow.fx.coroutines.ExitCase` (a sealed class), return `Throwable?`, getter only. There is also a synthetic static `getErrorOrNull$annotations(ExitCase)` (a property-annotation holder) that is not a callable member and must not be forwarded (it is the carrier of the property's annotations; the front end already has to ignore `$annotations` holders for ordinary properties, plan 03 must check this holds for the extension case).

### arrow-fx-stm `value`

It is a `val` extension property with a GETTER ONLY, and it is a MEMBER extension of the interface `arrow.fx.stm.STM`, receiver `arrow.fx.stm.TVar<A>`. JVM: the interface has `default <A> A getValue(TVar<A>)`, plus the `-Xjvm-default` bridges `static access$getValue$jd(STM, TVar)` and a `STM$DefaultImpls.getValue(STM, TVar)`. The same interface also declares the delegate operators `getValue(TVar<A>, Void, KProperty<?>)` and `setValue(TVar<A>, Void, KProperty<?>, A)` (extension `operator fun` delegates, NOT property accessors; they are ordinary extension functions with a Kotlin-reserved name and are not part of this phase). Implementation class: `arrow.fx.stm.internal.STMFrame implements STM`.

## Target Scala signatures (what the emitter must produce)

Atomic, getter and setter (`var`):

```scala
object AtomicExt:
  extension [T](self: AtomicReference[T])
    def value: T = AtomicKt.getValue(self)
    def value_=(x: T): Unit = AtomicKt.setValue(self, x)
```

Typer-desugared (`-Xprint:typer`, identical shape on 3.3.9 and 3.10.1):

- getter: `def value[T](self: AtomicReference[T]): T` : type-parameter clause, then ONE value clause (the receiver `self`), no further clause. Call site `a.value` becomes `AtomicExt.value[Int](a)`.
- setter: `def value_=[T](self: AtomicReference[T])(x: T): Unit` : type-parameter clause, receiver clause, then the value clause `(x: T)`. The assignment `a.value = 2` is rewritten by the compiler to `AtomicExt.value_=[Int](a)(2)`.
- JVM output (javap of the Scala class, all three versions): `public <T> T value(AtomicReference<T>)` and `public <T> void value_$eq(AtomicReference<T>, T)`. Setter JVM name is `value_$eq` (Scala name encoding of `=`); the Kotlin side calls it `setValue`. The Scala-side member names are `value` / `value_=`, NOT `getValue`/`setValue`; the kotlin getter/setter names only matter inside the forwarder.
- Scala 3.3.9 additionally marks the enclosing module `Serializable` (the `writeReplace` method exists on all three); no behavioral difference.

This is the same "receiver is parameter clause 1" convention `FunctionMapping.kt` already uses for extension FUNCTIONS (`receiverParam`); a property extension is: a getter with a receiver clause and an empty value clause list, plus, for `var`, a second def named `<name>_=` with receiver clause then one `(x: T)` clause. Nothing needs a new TASTY construct; what is new is (1) emitting a getter as a def with NO parameter clause beyond the receiver, and (2) emitting the setter under the name `name_=` (written `name_$eq` when encoded; check the pickler's name-encoding path).

JVM forwarder the file-facade methods need (these call into the original Kotlin facade; the Scala facade object holds the forwarder, same pattern as extension functions today):

- getter: `INVOKESTATIC <facadeOwner>.get<Name>(<receiverErasure>)<returnErasure>` with the receiver as the only argument. Name is the Kotlin accessor name (`getValue`, `getErrorOrNull`, `isFoo` for `Boolean` named `isX` per `JvmAbi`), taken from `KmProperty.getterSignature` in jar mode (not recomputed) and `JvmAbi.getterName` in IR mode.
- setter: `INVOKESTATIC <facadeOwner>.set<Name>(<receiverErasure>, <valueErasure>)V`, receiver FIRST then the value (Kotlin order); it is the Scala `value_=` clause order [self][x] mapped onto the Kotlin JVM argument order [self, x]. Descriptors for the measured members: `getValue(Ljava/util/concurrent/atomic/AtomicReference;)Ljava/lang/Object;`, `setValue(Ljava/util/concurrent/atomic/AtomicReference;Ljava/lang/Object;)V`, `getErrorOrNull(Larrow/fx/coroutines/ExitCase;)Ljava/lang/Throwable;`.
- type parameter: lives on the method, not on a class. The emitter therefore must hang the `[T]` on the def (clause 0), never on an enclosing class. This is exactly the shape that crashed before ("type-parameter reference 'T' has no enclosing class").

## Shape table (compiled and ran, per Scala version)

All rows: compiled, no warning, ran, printed the expected output, on 3.3.9, 3.9.0 and 3.10.1. "ran" means observable behaviour was asserted by printing.

| Shape | Real/synthetic | 3.3.9 | 3.9.0 | 3.10.1 | Scala spelling measured |
|---|---|---|---|---|---|
| generic receiver, `var` (`AtomicReference<T>.value`) | real, arrow-atomic | ran (2) | ran (2) | ran (2) | `extension [T](self: AtomicReference[T]) def value: T` + `def value_=(x: T): Unit`; `a.value = 2; a.value` |
| non-generic receiver, `val`, nullable result (`ExitCase.errorOrNull`) | real, arrow-fx-coroutines | ran | ran | ran | `extension (self: ExitCase) def errorOrNull: Throwable \| Null`; Failure -> message "boom", Completed -> null |
| non-generic `val` (`String.foo`) | synthetic Kotlin | ran | ran | ran | `extension (self: String) def foo: Int` |
| non-generic `var` (`StringBuilder.lastCh`, primitive value `Char`) | synthetic | ran | ran | ran | getter + `lastCh_=(v: Char): Unit`; `sb.lastCh = 'z'` rewrote the last char |
| nullable receiver (`String?.bar`) | synthetic | ran | ran | ran | `extension (self: String \| Null) def bar: Int`; `null.bar` returned -1, `"hello".bar` returned 5 |
| bounded type parameter (`<T : Comparable<T>> T.big`) | synthetic | ran | ran | ran | `extension [T <: Comparable[? >: T]](self: T) def big: Boolean`; the Kotlin JVM bound is `T extends Comparable<? super T>`, so the Scala bound must be `Comparable[? >: T]` (wildcard lower bound), which compiled |
| primitive receiver (`Int.twice`) | synthetic | ran | ran | ran | `extension (self: Int) def twice: Int`; JVM descriptor `getTwice(I)I`, no boxing; `21.twice` = 42 |
| generic `var` on a user class (`Box<T>.item`) | synthetic | ran | ran | ran | like Atomic; `b.item = 5; b.item` = 5 |
| top-level (all of the above) | n/a | ran | ran | ran | `extension` inside a top-level `object`, used after `import Obj.*` |
| member extension property in a class (`class C { val Foo.baz: Int; var Foo.qux: String }`) | synthetic | ran | ran | ran | `class CScala(k: C): extension (self: Foo) def baz: Int = k.getBaz(self)`, `qux`, `qux_=`; used after `import c.*` on an instance; JVM: instance methods `getBaz(Foo)`, `getQux(Foo)`, `setQux(Foo, String)` |
| member extension property in an interface (`interface Stm { var <A> TV<A>.value }`, as arrow-fx-stm) | synthetic, mirrors real STM | ran | ran | ran | `trait StmScala: def k: Stm; extension [A](self: TV[A]) def value: A = k.getValue(self)` and `value_=`; JVM: abstract interface methods `getValue(TV)`, `setValue(TV, Object)` plus `DefaultImpls` statics |

No row failed. Two measurement self-corrections, recorded as evidence rather than hidden:

1. First `errorOrNull` run failed on all three versions: `println(ExitCase.Completed.errorOrNull)` -> `value errorOrNull is not a member of object arrow.fx.coroutines.ExitCase.Completed` (E008). Cause: in Scala, `ExitCase.Completed` names the Java companion-statics object of the nested class `ExitCase$Completed`, NOT its singleton instance; the instance is `ExitCase.Completed.INSTANCE`. This is an input-spelling bug in my probe (and an important fact for any consumer fixture: Kotlin `object` members nested in a sealed class are reached via `.INSTANCE` from a Java-shaped jar unless the derived jar models the object). Re-run with `.INSTANCE` passed on all three versions. It says nothing about the extension property.
2. `-Xprint:tasty` was not used (see limits above); typer output and javap were used instead.

## Data availability per extraction mode (read from source, not executed)

Jar mode (`MetadataMemberExtractor.extractProperty`, `KmProperty`): has everything needed. Available per property: `receiverParameterType` (the receiver, `KmType`, including nullability), `returnType`, `typeParameters` (the property's own, with bounds), `isVar`, `getterSignature` (JVM name + descriptor), `setterSignature` (JVM name + descriptor, present when `isVar`), `getterName`, `kind`, `visibility`, `modality`, `contextParameters`, and the owner (`ownerInternalName`: the file facade for a top-level property, the class/interface for a member extension; the same value the function path already threads as `jvmOwnerInternalName`). The extractor today REFUSES when `receiverParameterType != null` (the diagnostic `extension property (has a receiver type) is not representable here`) and when `contextParameters` is non-empty. It also reads no `typeParameters` and sets no setter name: `KPropertyDecl` has no receiver, no type-parameter list, no setter name/descriptor. Those three fields are what is MISSING in the model (not in the metadata).

IR mode (`IrModuleExtractor.extractProperty` / `hasExtensionReceiver`): available: `IrProperty.getter?.extensionReceiver()` (the receiver parameter), the getter's `typeParameters` (the property's own type parameters live on the getter/setter functions in IR), `isVar`, `setter`, the file (facade owner derived from the `IrFile`), getter name via `JvmAbi.getterName`. Missing: the setter name (not yet computed; use `JvmAbi.setterName`), receiver and type parameters in `KPropertyDecl` (same missing model fields). IR mode currently SKIPS (never errors) every property with an extension receiver, and also contextual ones.

The structural fact that matters: in BOTH modes the data is there; the gap is the model (`KPropertyDecl`) and the mapper/emitter, not extraction access. An included property must carry its type parameter on the property (the model change in plan 02), otherwise the old crash returns.

## Decisions for plans 02-05

INCLUDE (measured compile + run on all three Scala versions, no failure):

1. Top-level `val` extension property with a generic receiver (`val <T> Atomic<T>.x`): include. Getter `[T](self: R[T]): T`.
2. Top-level `var` extension property with a generic receiver (`Atomic<T>.value`): include. Getter plus second def `value_=` with clauses `[T](self)(x: T): Unit`; assignment sugar `a.value = v` proven.
3. Non-generic receiver, `val` (`ExitCase.errorOrNull`) and `var`: include.
4. Nullable receiver (`String?.bar`): include; the Scala receiver is `String | Null`. The nullability is only in metadata (the JVM descriptor is identical to the non-null receiver), so jar mode must read `KmType.isNullable` and IR mode `IrType.isMarkedNullable()`; it follows whatever the existing extension FUNCTION receiver mapping does for a nullable receiver so both stay consistent. Proven to compile and to accept `null`.
5. Bounded type parameter (`<T : Comparable<T>> T.big`): include; bound must be emitted with the JVM-faithful wildcard `Comparable[? >: T]`, reuse the existing type-parameter bound mapping rather than special-casing.
6. Primitive receiver (`Int.twice`): include; JVM descriptor keeps the primitive (`getTwice(I)I`); the existing value-class/primitive erasure path for extension function receivers is the precedent.
7. Member extension property in a CLASS (`class C { val Foo.baz }`): include as an extension member of the class (`extension (self: Foo) def baz`, in the class body), forwarding to the instance method. Usable from Scala via `import instance.*`.
8. Member extension property in an INTERFACE/trait with a getter only (arrow-fx-stm `STM.value`): include in the same plan as 7, as the same shape on a trait. The real jar was measured only through the synthetic `Stm`/`StmImpl` mirror (the real `STMFrame`/`STMTransaction` were not instantiated); plan 04 must run the real stm jar for the final claim. The sibling delegate operators `getValue(TVar, Void, KProperty)` / `setValue(TVar, Void, KProperty, A)` are separate extension FUNCTIONS and stay on the function path.

NARROW (not measured to fail; narrowed because a prerequisite is unproven):

9. Receiver spelled through a typealias (`Atomic<T>`): narrow to the EXPANDED type (`AtomicReference[T]`) for the plan-04 fixture unless the derived jar already provides the `Atomic` alias in the same package; do not add alias derivation in this phase. Record, per fixture, which spelling the fixture imports.
10. Extension property with `@JvmName` on the getter/setter or `@JvmStatic` in an `object`: not measured here. Narrow: take the real name from `getterSignature`/`setterSignature` (jar) and treat a `@JvmName` property as REFUSED with its own reason in IR mode until a fixture proves the IR name path (the existing function path's `jvmMethodName` handling is the precedent, but nothing here measured it for properties).

REFUSE (keep refusing, with the existing wording, in both modes):

11. `contextual property` (non-empty `contextParameters`): refuse. Wording stays `contextual property (has context parameters) is not representable here`. Not measured here and not in the widened scope.
12. Extension property whose receiver or value type is itself unrepresentable by the existing type mapping (for example a generic value class receiver, which `FunctionMapping` refuses with `refuseAndAbort(..., "extension function", ...)`): refuse through the same type-mapping machinery under the construct name `extension property`, not by a property-specific check.
13. Extension property with a backing-field-style accessor not present as a static/instance method (a `private` or `internal` extension property, or one whose accessor the JVM does not generate): refuse as invisible; the existing visibility handling applies.
14. The `getErrorOrNull$annotations` synthetic holder: never forward, never refuse as a user-visible member. Plan 03 must add a test that the property annotation holder does not produce a second member or a spurious diagnostic.

Corrections to the phase's recorded premise, for plans 02-05:

- `errorOrNull` is in arrow-fx-coroutines (`BracketKt`, receiver `ExitCase`), not arrow-core; plan 04's fixture for it must use the fx-coroutines jar (`arrowFxCoroutinesJvm`), not arrow-core.
- Arrow-fx-stm `value` is a getter-only `val` on `TVar<A>` declared as a member extension of `STM`, not a top-level property; it and the arrow-atomic `value` are different shapes (member vs top-level; `val` vs `var`).
- The arrow-atomic receiver is a typealias of `AtomicReference`; see decision 9.
