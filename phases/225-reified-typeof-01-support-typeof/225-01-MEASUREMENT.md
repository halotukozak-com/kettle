# 225-01 typeOf measurement

All probes ran outside Gradle (dotty `dotty.tools.dotc.Main`, `K2JVMCompiler`, plain `java` with `-Xverify:all`) against Gradle-cached jars, because another Gradle build was running throughout. Nothing was written to the worktree (`measure/typeof-spike` @ 89a371a63, clean). Probe sources are in `probe-src/`, logs in `dumps/`.

## Verdicts

- Macro (mechanism A) GO
- Marker rewrite GO
- Suspend-lambda clone GO
- RECOMMENDED MECHANISM: A + bytecode rewrite for the bodies (A for Scala call sites, rewrite plus clone for the Kotlin library bodies) because B is wrong for generics and C cannot supply type arguments.

## Q1-Q3 Macro `KTypeOf[T]` (inline given, compiled on 3.3.9, expanded on 3.3.9 / 3.9.0 / 3.10.1)

Q1 GO. Q2 GO. Q3 GO, with caveats.
- Matrix 25 rows per leg. Without `-Yexplicit-nulls`: 5 fail on all three consumer versions (`List<User?>?`, `Int?`, `String?`, `fwd T=User: List<T>?`, `MutableList<User>`). Cause for the four nullable rows: `X | Null` collapses to `X` during given resolution, so the macro never sees the null. With `-Yexplicit-nulls` in the consumer, only `MutableList<User>` fails (3.3.9 and 3.10.1; 3.9.0 same, see `leg-3.9.0-explicitnulls.log`).
- `MutableList<User>` cannot be represented: Scala sees a read-only `java.util.List`, the information is gone. Expected, document as a limit.
- Under explicit-nulls on 3.3.9 direct Java calls return `| Null`; fixed by routing through Scala helper functions in the KTypeOf companion.
- Negative cases give compile-time errors with a clear message (Scala-only types such as List/Option/Tuple2/Unit, union types, abstract T): `negative-cases.log`.
- Cost: 100 call sites 2.4 to 3.1 s vs 1.6 to 2.1 s for 0 (about 1 s over baseline, 22.7 KB of classes): `perf-100-callsites.log`.
- Mechanism B control (`Reflection.typeOf(ClassTag.runtimeClass)`): matches 7 of 19 rows, every generic row wrong (`mechB-matrix.log`). C cannot supply type arguments at all.
- Not verified: Scala.js/Native consumers; a consumer that does not use `-Yexplicit-nulls` and needs nullable rows (needs a documented rule).

## Q4 Marker rewrite

GO. Rewriting `bipush 6; ldc T; reifiedOperationMarker; aconst_null` into a `Reflection.typeOf(Class,...)` chain (and kinds 1/3/4) with local shifting, COMPUTE_FRAMES with a custom getCommonSuperClass: CheckClassAdapter OK on every rewritten class (`q4/checkclassadapter.log`), `-Xverify:all` loads them, and the real arrow `raise` function returns `TypeInfo.kotlinType == typeOf<...>()` for `List<User>`, `String` and `List<List<User>>` (`run-real-raise.log`, FAILS=0).

## Q5 SuspendLambda clone

GO. Extra `(Class, KType)` ctor params stored in fields, extended `create()`, markers rewritten in `invokeSuspend` and `invokeSuspend$$forInline`, and a host variant `name$kt` that instantiates the `$ct` clone. `needClassReification` calls are stripped.
- Real `RoutingKt$getOrRaise$1`: real ktor-server-test-host GET returns 200, `call.response.responseType.kotlinType == typeOf<List<User>>()` is true (`q5-run-real-request.log`).
- Real `RoutingReceivingKt$patchOrRaise$1` (two reified params): PATCH with String body, handler received the body, TypeInfo equal to expected.
- Real resources chain `getOrRaise$1` + `$$inlined$get$1` (holds `Ref$ObjectRef`) + `$$inlined$get$1$1`: the clone closure is 3 classes, 4 methods with markers rewritten, serialization plugin generated `serializer` for `@Resource` class resolved through `serializer(KType)`; 200 and TypeInfo equal (`q5-resources-chain-run.log`).
- Control: the unrewritten original throws `UnsupportedOperationException: This function has a reified type parameter...` in both cases.
- Cost: a clone chain is depth-driven, not per Function1. The resources jar has 12 hosts, each with `$1`, `$$inlined$x$1`, `$$inlined$x$1$1` (queryOrRaise has a 4th level): about 3 to 4 classes per function, 72 nested clones counted by the scan (`q6-per-function.md`). The cloner discovers the chain by transitive `NEW` closure, so no per-function manual list is needed.
- Not verified: `invokeSuspend$$forInline` with real suspension points beyond `delay` (the probes use `delay(30)`); chains of depth 4.

## Q6 Census (from the real jars, `dumps/q6-per-function.md`)

Methods scanned: 85 (server), 24 (resources), 25 (ktor-server-core). Functions holding markers: 13 + 24 + 13 = 50 (4 + 12 + 7 suspend). All holders have a try/catch region. All 24 resources functions capture `Ref$ObjectRef`, have multiple reified names, and 12 of them default arguments. Of the server ones, 2 have multiple names and 5 have default args.
Reconciliation open: the plan expected 54 functions (42 server + 12 resources). My scan counts 13 server holders, not 42, probably because it counts functions that hold the marker directly, not wrappers that call an inline function. Not reconciled; treat the plan number as unverified.

## Q7 Plugin placement

NOT executed (no Gradle available). Derived from reading `ReifiedMarkerScan.kt`, `ReifiedClassVariantRewriter.kt`, `ReifiedMarkerOps.kt`: existing marker scanning and class-variant machinery are the natural home for the rewriter. Unverified claim, needs a real plugin run.

## Q8 kotlinx-serialization fixture feasibility

PARTIAL. The serialization compiler plugin jar is in `~/.m2` (2.4.0, 2.4.10, 2.5.0-Beta2) and compiled an `@Serializable` class with plain `K2JVMCompiler` (`-Xplugin=`), but it is NOT in the Gradle cache and `pluginDeriveFixtures/README.md` documents only `kotlincArgs` for extra flags, with no plugin-jar token. `serializer(KType)` works with a `Reflection.typeOf(Class[, projection])` KType, including `List<It>` (`q8-run.log`); that is the same KType shape the macro emits, but not tested with the macro itself.
Cheapest honest alternative: a hand-written KSerializer fixture, or a prebuilt fixture jar in the style of `ktorGlueFixture`.

## Decisions for the user

1. Nullable rows need `-Yexplicit-nulls` in the consumer, or a separate `KTypeOf.nullable[T]` entry point. Choose.
2. `MutableList` cannot be represented; accept as a documented limit?
3. Reconcile the 54 vs 50 function count before sizing the census plan.
4. Q7 needs one real run through the plugin pipeline.
