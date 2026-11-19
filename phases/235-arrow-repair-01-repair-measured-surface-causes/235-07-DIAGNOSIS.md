# 235-07 DIAGNOSIS: arrow-collectors "Bad superClass for class Collectors"

SCRATCH used: /private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p235-07
Measured on origin/main 91d5bf979 (contains #228), worktree branch fix/collectors-superclass (no commits), Arrow 2.3.0.
Scratch tests (untracked, never committed): $SCRATCH/p235-07/repro/ScratchCollectorsTest.kt (4 classes: derive+scalac check, per-member compile, tasty-query dump, oracle).

## Commands
- Derive: DerivedJarAssembler.assemble(arrow-collectors-jvm-2.3.0.jar, probe classpath + kettle-runtime) -> `out/derived-collectors.jar` (fe=0, skipped=0, mapper=0: nothing refused).
- Check: DerivedSurfaceScalac.check(listMembers(...)) on Scala 3.9.0 (default leg), then each of 79 members compiled alone with ScalaOracle.compile (`out/members.txt`), then legs 3.3.9 / 3.9.0 / 3.10.1 (`leg-*/`).

## Scalac assertion site (stack, Scala 3.9.0, full trace in out/result.txt)
```
Caused by: java.lang.AssertionError: assertion failed: Bad superClass for class Collectors: val <none>
  at dotty.tools.backend.jvm.BTypeLoader.createClassInfo(BTypeLoader.scala:179)
  at dotty.tools.backend.jvm.BTypeLoader.classBTypeFromSymbol(BTypeLoader.scala:91)
  at dotty.tools.backend.jvm.BTypeLoader.bTypeFromType(BTypeLoader.scala:134)
  at dotty.tools.backend.jvm.BCodeSkelBuilder$PlainSkelBuilder.paramTKs(BCodeSkelBuilder.scala:153)
  at dotty.tools.backend.jvm.BCodeBodyBuilder$PlainBodyBuilder.genApply(BCodeBodyBuilder.scala:868)
```
It is the JVM backend (after typer), while computing the erased parameter types of a method being CALLED. The class symbol `Collectors` it resolves has no superclass.

## Which members trigger it (per-member compile, out/members.txt)
Exactly four of 79 members crash the backend, every other referenced member compiles `OK`:
- arrow.collectors.Collectors$package.concurrentSet / concurrentMapFromEntries / concurrentMap
- arrow.collectors.JvmCollector$package.jvm
All four are Kotlin extension functions whose RECEIVER type is `arrow.collectors.Collectors`, which is a Kotlin `object`.
Source facts: `CollectorsKt.concurrentSet(Larrow/collectors/Collectors;)` (javap of the original), `Collectors.class` is `public final class` with `INSTANCE`.

## Emitted output (tasty-query over the derived jar, out/tq.txt)
- Class tree: `arrow.collectors.Collectors` exists ONLY as a module: `topLevelClass` -> `MemberNotFoundException: cannot find class Collectors in symbol[package arrow.collectors]`; `moduleClass` parents `[TypeRef(PackageRef(java.lang), Object)]`, members `[constant, mapFromEntries, reducer, reducer, intReducer, sum, map, <init>, length, list, set, bestBy]`.
- Failing member signature, verbatim:
  `arrow.collectors.Collectors$package.concurrentSet : PolyType(List(T))(..., MethodType(List(self))(List(TypeRef(PackageRef(arrow.collectors), Collectors)), MethodType(List())(List(), AppliedType(TypeRef(PackageRef(arrow.collectors), NonSuspendCollectorI), ...))))`
  The receiver `self` is `TypeRef(PackageRef(arrow.collectors), Collectors)`: a reference to a CLASS `Collectors` that Kettle's own TASTY never defines (and a Scala 3 `object` has no class, only its module class `Collectors$`).
- `signedName` of the member throws in tasty-query: `Member Collectors/T not found in PackageRef(arrow.collectors)` (same unresolvable reference seen by a second reader).
- Facade bytecode: `Collectors$package$.concurrentSet(Larrow/collectors/Collectors;)` forwarding `invokestatic CollectorsKt.concurrentSet(Larrow/collectors/Collectors;)` (javap -c): the facade descriptor takes the Kotlin class.
- TastyPrinter (`DerivedTastyLoadSweep.readTasty`) printed an empty string for these entries (the printer wrote nothing, no exception); tasty-query is the reader quoted above.

## Small reproduction
Kotlin (coreFixture) `object Hub { val tag = "hub" }; fun Hub.describe(): String; fun label(hub: Hub, suffix: String): String` plus a Scala consumer `Hub.describe() + label(Hub, "!")` (`repro/ObjectReceiver.kt`, `repro/core-object-as-type/`). On origin/main, ConsumerFixtureFactoryTest with `-Pkettle.fixtureFilter=core-object-as-type`:
```
value describe is not a member of object kettle.core.Hub.
An extension method was tried, but could not be fully constructed:  kettle.core.describe(Hub)
  Found:    kettle.core.Hub.type
  Required: kettle.core.Hub
```
So the same wrong type shows at the typer when the argument is real (no backend crash); the probe's `???` argument hides it and reaches the backend, which then asserts. Reproduces small: yes.

## Cross-check against scalac (ScalaOracle, repro out/oracle.txt)
Hand-written `package p; object Collectors { def x: Int = 1 }` compiled by scalac, then a second source naming the type:
- `val f: p.Collectors => Int` -> `[E008] type Collectors is not a member of p` (scalac itself rejects a class reference to an object that has no class).
- `val f: p.Collectors.type => Int` -> accepted (the singleton type; the only error in that file was my unrelated call `p.Collectors.ext`).
So the canonical Scala 3 form exists and scalac accepts it; Kettle's emitted parameter type is the form scalac rejects. The assertion is how the backend reports the same defect when the class symbol is a stale placeholder instead of a typer error.

## Legs (3.3.9 / 3.9.0 / 3.10.1)
- 3.9.0 and 3.10.1: whole `DerivedSurfaceScalac.check` aborts with the AssertionError above (crashed lane: no member results).
- 3.3.9: the backend reports `Error while emitting Surface.scala` instead of throwing; the 4 members above fail the same way, but because the batch error is unattributable the check returns `SCALACSUM 79 ok=0 failed=48 unref=31` (every referenced member `scalac-unparsed`). Per-member compile on 3.3.9 shows the same 4 members `ERR Error while emitting`, plus `Collector$package.Collector` and `NonSuspendCollector` type aliases failing on 3.3.9 only (a separate, unexamined 3.3 effect).
- The crash kills the whole module run (not one member) on 3.9.0/3.10.1; the cause is exactly the four object-receiver members.

## Why a fix is larger than this plan's declared files
Making the type valid needs ALL of: (1) the frontends mark a referenced Kotlin `object` (KTypeRef carries `isInterface` today, nothing for objects; both `MetadataTypeMapperImpl` and `IrModuleExtractor.toKotlin` build it), (2) kettle-model / Scala3TypeRef gets a singleton form, (3) kettle-mapper maps it, (4) the pickler writes `TERMREF` (the `Collectors.type` singleton), (5) JvmErasure/backing spec: scalac erases `Collectors.type` to `Collectors$` while the host method takes `Collectors`, so the facade forwarder must take `Collectors$` and push `Collectors.INSTANCE` for the host call (same divergence mechanism as the existing `Nothing`/`Void` bridge in `RuntimeBackingSpec`/`JvmDescriptors`). Not confinable to `kettle-tasty-emitter/.../classfile` and `.../pickle`; (1) to (3) are in kettle-model, kettle-metadata-frontend, kettle-compiler-plugin and kettle-mapper (the module plan 235-04 edits).

VERDICT: generator-bug
DECIDES: task 2 takes the generator-bug branch, but the smallest fix spans model + both frontends + mapper + emitter (not the files plan 235-07 lists); not started, needs a decision on scope and ordering against 235-04 (mapper).

Proposed intended-negative wording: none. A `real-kotlin-limit` verdict is NOT supported: a valid Scala 3 form (`Collectors.type`) exists and scalac accepts it.
