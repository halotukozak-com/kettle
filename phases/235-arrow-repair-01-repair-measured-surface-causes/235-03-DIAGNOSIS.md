# 235-03 DIAGNOSIS: the 28 `tasty-unreadable` members

SCRATCH: `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad`
Source: `origin/main` `04153f422`, worktree `/Users/bartlomiejkozak/IdeaProjects/kettle-tasty-unreadable`, branch `fix/tasty-unreadable-classes`. Leg 3.9.0 (the probe is tasty-query 1.10.0, leg-independent).

## Commands
1. Scratch test `ScratchUnreadableProbeTest` (untracked, deleted before commit): derives arrow-core, arrow-eval, arrow-fx-coroutines, arrow-core-jackson, arrow-core-jackson2 with `DerivedJarAssembler.assemble`, copies derived jars to `$SCRATCH/jars/`, runs the private `MemberLister.membersOf` reflectively per `.tasty` entry to keep the full stack (listMembers flattens it to `ClassName: message`).
2. `TastyPrinter` (scala-library 3.9.0 + scala3-library + tasty-core + scala3-compiler + scala3-interfaces on the classpath) on the extracted `arrow/core/Some.tasty` (Kettle) and on `ref/Sm.tasty` (scalac via `ScalaOracle.compile`, hand-written).
3. Reproduction small: emitter test class `TastyUnreadableGroupsTest`.

## Count
28 on current main: arrow-core 5, jackson 10, jackson2 10, eval 1, fx-coroutines 2 (scratch probe re-measured 5+10+10+1+2 = 28). Plan 235-02 is not merged yet; the count after it is re-taken in the parity step.

## Group 1 (all 28): one trace head
All 28 have the identical head (counted on the 18 distinct entries of the first run; jackson2 repeats the 10):
```
java.lang.ClassCastException: class tastyquery.Types$AppliedType cannot be cast to class tastyquery.Types$TypeRef
	at tastyquery.reader.tasties.TreeUnpickler.readTypeRef(TreeUnpickler.scala:1252)
	at tastyquery.reader.tasties.TreeUnpickler.doReadTerm(TreeUnpickler.scala:1015)
	at tastyquery.reader.tasties.TreeUnpickler.readTerm(TreeUnpickler.scala:939)
	at tastyquery.reader.tasties.TreeUnpickler.doReadTerm(TreeUnpickler.scala:959)
	at tastyquery.reader.tasties.TreeUnpickler.readTerm(TreeUnpickler.scala:939)
	at tastyquery.reader.tasties.TreeUnpickler.$anonfun$10(TreeUnpickler.scala:698)
	at tastyquery.reader.tasties.TreeUnpickler.readTemplate(TreeUnpickler.scala:702)
```
Entries: arrow.core.{Either, Ior, None, Some}, arrow.core.raise.RaiseAccumulate, arrow.eval.Eval, arrow.fx.coroutines.{Race3, ScopedRaiseAccumulate}, and in each Jackson module arrow.integrations.jackson.module.{NonEmptyCollectionDeserializer, NonEmptyCollectionSerializer, NonEmptyListDeserializer, NonEmptySetDeserializer, OptionDeserializer, OptionSerializer, internal.ProductTypeDeserializer, internal.ProductTypeSerializer, internal.UnionTypeDeserializer, internal.UnionTypeSerializer}.

tasty-query 1.10.0 source (`-sources.jar`):
```scala
    case SELECTin =>
      ...
      val name = readSignedName()
      val qual = readTerm
      val owner = readTypeRef()        // line 1015
      Select(qual, name)(Some(owner))(spn)
  private def readTypeRef()(using SourceFile): TypeRef =
    readTypeMappable().asInstanceOf[TypeRef]      // line 1252
```
The trailing owner type of a `SELECTin` must be a `TypeRef`; `readTemplate` line 702 is the parent list, so the failing node is the parent constructor call.

### Kettle TASTY (`arrow/core/Some.tasty`)
```
    39:       APPLY(30)
    41:         SELECTin(28) 13 [<init>[Signed Signature(List(),arrow.core.Option) @<init>]]
    44:           NEW
    45:             APPLIEDtype(11)  TYPEREF 11 [Option] ... TYPEREF 5 [T]
    58:           APPLIEDtype(11)                 <- owner type of the SELECTin: applied
    60:             TYPEREF 11 [Option] ... TYPEREF 5 [T]
```
`Scala3TreePickler.constructorApply` writes `selectIn = ctorRef + NEW + typeTree + typeTree`: the owner is a second copy of the `NEW` type, applied when the class parent has type arguments.

### scalac canonical (hand-written `sealed abstract class Opt[+A]; final case class Sm[+T](value: T) extends Opt[T]`)
```
    39:       APPLY(22)
    41:         TYPEAPPLY(20)
    43:           SELECTin(16) 11 [<init>[Signed Signature(List(1),ref.Opt) @<init>]]
    46:             NEW
    47:               APPLIEDtpt(10) ... Opt, T
    59:             SHAREDtype 51          <- owner = unapplied TYPEREF Opt
    61:           SHAREDtype 31            <- type argument T
```

### Cross-check
- tasty-query reads scalac's own output: `TQ-OK ref.Sm parents=[AppliedType(TypeRef(PackageRef(ref), Opt), List(...T)), Product, Serializable]` (also ref.Sub extends Base[B]) (`$SCRATCH/jars/oracle-3.9.0/tq-read.txt`).
- dotc reader (TastyPrinter) and scalac as consumer accept Kettle's output (new test `an applied class parent still typechecks under -Werror in scalac` is green on unmodified main).
- tasty-query rejects Kettle's node and accepts scalac's, so the emitted node differs from canonical.

### Reproduction small
`TastyUnreadableGroupsTest` on unmodified main, leg 3.9.0 (`$SCRATCH/235-03-emitter-red.log`): BUILD FAILED, tests=4 failures=3; the three tasty-query cases (`Some[T] : Opt[T]`, `None : Opt[Nothing]`, `StringIntPair : Pair[String, Int]`) throw the identical ClassCastException; the scalac -Werror case passes. No Kotlin source involved: the cause is generic to "class parent with type arguments".

## Verdict
VERDICT: generator-bug
(Emitted owner type of a constructor `SELECTin` differs from what dotc writes; dotc tolerates it, tasty-query does not. Kettle's probe is tasty-query, so each affected class also hides its other members from the surface measurement.)

DECIDES: task 2 runs for the single group. No user decision needed (not a Kotlin limit; canonical form exists and is accepted by both readers).

## Fix design and expected differences
`Scala3TreePickler.classParentApply` writes the SELECTin owner type as the head of the parent type (`parent.withTypeArguments([])`), keeping the applied `NEW` type; `constructorApply` receives the owner tree as its own argument. An unapplied parent: head == parent, byte-identical.
Expected differing classes: exactly classes with an applied class parent (their `TEMPLATE` parent `APPLY(SELECTin ...)` only); every other class byte-identical.

## Proposed intended-negative entry
None (no real-kotlin-limit group).
