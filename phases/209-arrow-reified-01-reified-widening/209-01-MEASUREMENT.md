# 209-01 MEASUREMENT (measured 2026-11-22, origin/main 89a371a63, arrow 2.3.0, Scala leg 3.10.1)

SCRATCH = /private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p209-01
Probe sources (never committed, removed from the worktree, worktree `git status` empty): SCRATCH/probe-sources/.
Raw output: SCRATCH/probe-*.txt, SCRATCH/gradle-*.log, SCRATCH/q4-*.txt, SCRATCH/arrow-*-derived.jar.

## 1. Consumer lanes: real facts per function (jar mode, `MetadataModuleExtractor` facts, one derivation per module)

Mapper gate (`reifiedClassVariantParams`): marker==true AND simple AND jvmOwnerIsStatic AND !valueClassOwner AND !isSuspend AND !isAbstract AND no context params AND no vararg.
jvmOwnerIsStatic as passed by callers: top-level function = true (ModuleMapping.kt:342); companion/object member = false (CompanionSynthesis.kt:119,165); class member = false (ClassDefMapping.kt:72).

| function | hostHoldsReifiedMarker | reifiedMarkersAreSimple | isSuspend | owner | jvmOwnerIsStatic | real blocking condition | 209-COMMON A2 hypothesis |
|---|---|---|---|---|---|---|---|
| ScheduleKt.retry | true | true | true | top-level | true | isSuspend only | CONFIRMED |
| ScheduleKt.retryOrElse | true | true | true | top-level | true | isSuspend only | CONFIRMED |
| ScheduleKt.retryOrElseEither | true | true | true | top-level | true | isSuspend only | CONFIRMED |
| RaiseKt.catch (Effect receiver, `(Function2,Function3)Function2`, jvm name catchReified) | true | FALSE | false | top-level | true | markers not simple (suspend-lambda state machine class) | CONFIRMED (this is the refused overload; the EagerEffect overload has simple=true and is emitted) |
| Either.Companion.catchOrThrow | NULL (host bytes unreadable) | false (default) | false | companion (KObject) | false | (a) facts unreadable, (b) jvmOwnerIsStatic false, (c) rewriter rejects "the host method is not static" | REFUTED as stated ("only jvmOwnerIsStatic"); after fixing (a) in a scratch run: marker=true simple=true, so (b)+(c) remain |
| PPrism.Companion.instanceOf | NULL (host bytes unreadable) | false (default) | false | companion (KObject) | false | same (a), (b), (c). Hidden fourth issue, see Q2 | REFUTED as stated; with (a) fixed the fact flips to marker=FALSE (wrong) |
| ReflectionKt.instance | true | FALSE | false | top-level | true | marker kind 2 (`as?`) inside the cloned object expression `ReflectionKt$instance$2`; rewriter Skip reason: "marker kind 2 for 'A' is not an is-check, as-cast or class literal" | CONFIRMED |
| ktor-server 42 + ktor-server-resources 12 (54 `typeOf` functions) | n/a | n/a | n/a | top-level | n/a | marker kind 6 (typeOf); javap scan of arrow-raise-ktor-server-jvm: kinds {4:87, 3:87, 6:87}; the -resources jar is the same family | CONFIRMED, Phase 225 |

Root cause of the NULL facts (new finding, not in COMMON): `MetadataClassExtractor.kt:319-321` calls
`members.extractFunction(fn, classInternalName, owner = ownerFacts) { index.bytesOf(classInternalName) }`. The
trailing lambda binds to the LAST parameter, `classBytes`, not `hostBytes` (the parameter order is
`hostBytes, classBytes`). So for EVERY class member (companion, object, ordinary class) `hostBytes` stays
`{ null }`: `hostHoldsReifiedMarker` is null and `reifiedMarkersAreSimple` false, always. Top-level facade
functions use named arguments (MetadataModuleExtractor.kt:112,197) and are fine. Measured: a debug print showed
`catchOrThrow bytes=null`, and with named `hostBytes = {...}, classBytes = index::bytesOf` in a scratch run the
facts became `catchOrThrow marker=true simple=true`, `instanceOf marker=false simple=true`.

### Emitted ClassTag variants per module (descriptor contains `Lscala/reflect/ClassTag;`, `ClassTagVariantScan.signatures`)

| module | count | variants |
|---|---|---|
| arrow-core | 7 | `EitherKt$package$.catch(Either,Function2,ClassTag)`; `Map$package$.filterIsInstance(Option,ClassTag)`; `Map$package$.filterIsInstance(Map,ClassTag)`; `RaiseKt$package$.catch(Function0,Function1,Function1,ClassTag)`; `catch(Function0,Function1,ClassTag)`; `catch(Function1,Function2,ClassTag)` (EagerEffect); `recover(Function1,Function1,Function1,ClassTag)` |
| arrow-fx-coroutines | 0 | no reified function |
| arrow-resilience | 0 | 3 refused (suspend) |
| arrow-optics | 0 | 1 refused (companion) |
| arrow-optics-reflect | 0 | 1 refused (kind 2) |

arrow-core: 9 reified candidates = 7 emitted + 2 refused (`catchOrThrow`, Effect `catch`), as COMMON A1 says.
kind scan of all Arrow 2.3.0 jars (SCRATCH/q4-kinds-arrow.txt): the only marker-bearing jars are core {3:10}, optics {3:1}, optics-reflect {2:1}, resilience {4:3}, raise-ktor-server {4,3,6 x87}. No other jar has a marker.

## 2. Source lane (plugin, vendored Arrow sources) real reasons for the 9 functions

Probe: throwaway print in `ReifiedMarkerScan.reifiedUseScan` (flags and which IR node set `unclassifiable`) plus the extracted `KFunctionDecl` facts. All 9 answer found=true, unclassifiable=true (so mapper refuses).

| function (receiver / params) | IR nodes that set `unclassifiable` | jar-mode equivalent |
|---|---|---|
| Either.Companion.catchOrThrow(f) | reifiedCallee (calls `catch<T,_,_>`, function refs `::Right`/`::Left`) | refused (companion) |
| Either<Throwable,A>.catch(catch) | lambdaExpression + typeOperator IMPLICIT_CAST | emitted |
| Option<Any>.filterIsInstance() | lambdaExpression + IMPLICIT_CAST | emitted |
| Map<K,*>.filterIsInstance() | lambdaExpression + typeOperator CAST | emitted |
| Raise.recover(block, recover, catch) | lambdaExpression + IMPLICIT_CAST | emitted |
| Raise.catch(block, catch) | lambdaExpression + IMPLICIT_CAST | emitted |
| Raise.catch(block, transform, catch) | lambdaExpression + IMPLICIT_CAST | emitted |
| ErrorHandlers.catch (EagerEffect/Function1 receiver) | lambdaExpression + reifiedCallee | emitted |
| ErrorHandlers.catch (Effect/SuspendFunction1 receiver) | lambdaExpression + reifiedCallee | refused (simple=false) |

Two facts that change 209-02: (1) `IMPLICIT_CAST` of the reified type is NOT in `SIMPLE_OPERATORS`, so five of the six "lambda only" functions would stay unclassifiable even if lambdas were accepted; (2) three functions (catchOrThrow and the two ErrorHandlers.catch) carry `reifiedCallee`, which IR cannot classify, so they stay refused in plugin mode whatever is done to lambdas (D5 accept).

## 3. Questions Q1..Q4

### Q1 (gates 209-02): what happens when the scan says "simple" but the bytes cannot be rewritten?
Probe: scratch fixture pair (plugin and `-jar` twin) `inline fun <reified T> pick(x: Any?, n: Int)` with a 4-way `when (n)` (tableswitch, the rewriter rejects "tableswitch") plus `x is T`; Scala consumer `pick[String]("x", 2)`. Command: `:kettle-compiler-plugin:test --tests *PluginDeriveFixtureFactoryTest* -Pkettle.fixtureFilter=zz-q1` (log SCRATCH/gradle-q1.log).
Answer: NOT dropped cleanly. Both modes compile the Scala consumer (the TASTY def with `ClassTag` exists) and the run fails with `java.lang.NoSuchMethodError: 'String kettle.sample.Switch$package$.pick(Object, int, scala.reflect.ClassTag)'`. So a scan/rewriter disagreement is a runtime failure, in plugin mode AND jar mode (a latent defect on main independent of this phase; a fixture-backed fix candidate).
Consequence: 209-02 = GO CHANGED. The IR gate must be exact (accept only shapes the rewriter handles: no switch, no non-static host, etc.), or a variant must be dropped when the rewriter returns Skip. Task 3 of 209-02 must say which; the safe path is to keep the gate exact.

### Q2 (gates 209-03): companion members
- catchOrThrow body: the marker-bearing body IS in `Either$Companion.catchOrThrow(Function0)Either` (instance method, `iconst_3 ... reifiedOperationMarker`, try/catch). `Either` has NO static twin of it (only the non-inline `@JvmStatic catch` has one), so there is no stub to resolve.
- Derivation of companion members today (SCRATCH/arrow-core-derived.jar, javap): Scala `object Either$` instance method `catch(Function0)` = `getstatic Either.Companion; aload_1; invokevirtual Either$Companion.catch; areturn`.
- The rewriter (`Capture`, rejected = "the host method is not static") rejects an instance host. Measured on real bytes: `catchOrThrow` and `instanceOf` both Skip with exactly that reason (SCRATCH/probe-rewriter.txt).
- `instanceOf()` host holds no marker call itself: it calls `needClassReification` and `GETSTATIC PPrism$Companion$instanceOf$1.INSTANCE` / `$2.INSTANCE` (singleton lambdas with the markers). `AsmClassFacts.hostHoldsReifiedMarker` counts only NEW of own classes, so once the host-bytes wiring bug is fixed the fact flips to false and the function would be emitted as an ordinary method that throws at runtime. Fixing the wiring alone is therefore unsafe.
Consequence: four separate changes (wiring fix; GETSTATIC-singleton fact; mapper gate for companion owner; rewriter instance-host mode plus a facade method that forwards from `Either$`). Not one small pull request. NO-GO as one PR (D2 default: intended negative). Yield: 2 consumer functions; 0 source-lane functions (catchOrThrow stays on reifiedCallee).

### Q3 (gates 209-04): reified suspend
- Plain suspend facade function (derived arrow-resilience, SCRATCH/arrow-resilience-derived.jar): instance method on `Schedule$package$`, `Continuation` is the LAST JVM parameter, returns Object, forwards by `invokestatic ScheduleKt.m(..., Continuation)`.
- The host `ScheduleKt.retry(Schedule,Function1,Continuation)Object` is `iconst_0 istore; reifiedOperationMarker(4,"E"); ldc Throwable; getOrCreateKotlinClass; ... InlineMarker.mark(0); invokestatic retry(Schedule,KClass,Function1,Continuation); InlineMarker.mark(1); areturn`. A plain tail call, no continuation class on the reified body.
- `ReifiedClassVariantRewriter.rewrite` returns Ok for all three (retry 15 ops, retryOrElse 16, retryOrElseEither 16, no clones). Tag is appended after `Continuation`.
- Real run: the rewritten `retry` wrapped in a facade `retry(Schedule,Function1,Continuation,ClassTag)`, loaded with the real arrow-resilience, arrow-core, kotlinx-coroutines 1.10.1 and kotlin-stdlib 2.4.0 jars, `Schedule.recurs(2)`, a block that always throws `IllegalStateException`: `tag=IllegalStateException` -> 3 attempts then rethrow; `tag=IOException` -> 1 attempt, rethrown at once. The tag is honoured.
NOT measured: the Scala TASTY signature (a `using ClassTag` clause must sit AFTER the Continuation using-clause so the descriptor ends in ClassTag) and a Scala consumer call; retryOrElse/retryOrElseEither were rewritten but not executed.
Consequence: 209-04 GO (gate change is just dropping `!isSuspend` for this shape; the signature clause order is the open design point for the plan's first task).

### Q4 (gates 209-05): `as?`
`ReflectionKt$instance$2.getOrModify`: `aload_1; iconst_2; ldc "A"; invokestatic reifiedOperationMarker; checkcast Object; dup; ifnull L; invokestatic EitherKt.right; dup; ifnull L; checkcast Either; goto E; L: pop; aload_1; invokestatic EitherKt.left; E: areturn` (SCRATCH/q4-javap.txt). The marker is directly followed by the placeholder `checkcast Object`. A stack-neutral replacement: `dup; aload cls; swap; invokevirtual Class.isInstance; ifne ok; pop; aconst_null; ok:` (value if instance else null).
Counts: Arrow 2.3.0 jars: 1 (`ReflectionKt$instance$2`); koin-core-jvm 4.2.2: 3 (`ExtensionManager`, `Scope`), matching the expectation (SCRATCH/q4-kinds-*.txt).
The host (`instance()`) is static and the object class is reached by NEW, so the existing cloner path applies; the rewriter's first rejection is only the kind. Other cloner rejections (generic supertype) were not shown because `reject` keeps the first reason.
Consequence: 209-05 GO CHANGED (small: facts SIMPLE_MARKER_KINDS, IR scan `as?`, rewriter kind 2 in host and clones, one real-code fixture); yield 1 Arrow function, 3 koin.

## 4. Verdict table (every census `reified` row once)

| rows | owner plan or intended negative |
|---|---|
| 54 (ktor-server 42, ktor-server-resources 12), consumer | intended negative: marker kind 6 `typeOf`, owner Phase 225 |
| 3 resilience (retry, retryOrElse, retryOrElseEither), consumer | 209-04 |
| 1 RaiseKt.catch Effect overload, consumer | intended negative (suspend-lambda state machine, simple=false; D5) |
| 1 Either.Companion.catchOrThrow, consumer | 209-03 or intended negative (D2) |
| 1 PPrism.Companion.instanceOf, consumer | 209-03 or intended negative (D2) |
| 1 Reflection.instance, consumer | 209-05 |
| 6 source: Either.catch, Option.filterIsInstance, Map.filterIsInstance, Raise.recover, Raise.catch x2 | 209-02 |
| 3 source: catchOrThrow, ErrorHandlers.catch x2 | intended negative in plugin mode (reifiedCallee; companion), jar mode emits the EagerEffect one (D5) |
Totals: consumer 54+3+1+1+1+1 = 61; source 6+3 = 9.

## 5. Per-plan go/no-go and expected census counts

| plan | verdict | reason |
|---|---|---|
| 209-02 | GO CHANGED | add IMPLICIT_CAST as simple, accept only lambdas that are arguments of inline non-crossinline parameters; keep the gate exact because Q1 shows a mismatch is a runtime NoSuchMethodError. Source lane 9 -> 3 |
| 209-03 | NO-GO as one pull request | 4 coupled changes (Q2); per D2 default intended negative. If built: consumer -2 |
| 209-04 | GO | Q3; consumer -3 |
| 209-05 | GO CHANGED | Q4; consumer -1 |

Expected `reified` refusals per lane after each plan (consumer lanes unless noted):
| lane | now | after 02 | after 03 (if built) | after 04 | after 05 |
|---|---|---|---|---|---|
| ktor-server | 42 | 42 | 42 | 42 | 42 |
| ktor-server-resources | 12 | 12 | 12 | 12 | 12 |
| arrow-resilience | 3 | 3 | 3 | 0 | 0 |
| arrow-core | 2 | 2 | 1 | 1 | 1 |
| arrow-optics | 1 | 1 | 0 | 0 | 0 |
| arrow-optics-reflect | 1 | 1 | 1 | 1 | 0 |
| consumer total | 61 | 61 | 59 | 56 | 55 (57 if 03 is not built, 55+2) |
| plugin-source | 9 | 3 | 3 | 3 | 3 |
Final consumer total: 55 + (2 if 03 not built) -> 55 (03 built) or 57 (03 not built); of these 54 are Phase 225 and 1 is the Effect `catch` intended negative.

## 6. Decisions still for the user (D1..D7 with the settling fact)

- D1 (54 typeOf out of 209): YES. Fact: kinds 4/3/6 x87 in arrow-raise-ktor-server; 54 of 54 are typeOf functions.
- D2 (companion members): intended negative unless the user wants 4 coupled changes. Fact: Q2, instance host rejected by the rewriter; wiring bug hides the facts; singleton-lambda fact is wrong.
- D3 (suspend): IN. Fact: Q3 real-JVM run, tag honoured; only isSuspend blocks.
- D4 (`as?`): IN. Fact: Q4 shape is the simple placeholder form; 1 Arrow + 3 koin hits.
- D5 (source-lane crossinline asymmetry): ACCEPT. Fact: both ErrorHandlers.catch carry reifiedCallee in IR, so they cannot be classified there; Effect form is simple=false in bytecode too.
- D6 (planning corrections): YES, text in 209-06.
- D7 (phase size): keep. Fact: no new cause appeared.
- NEW D8 (outside the phase): the host-bytes wiring bug in `MetadataClassExtractor.kt:319` and the Q1 `NoSuchMethodError` for a rewriter-rejected shape (switch in the body) are two existing defects. Recommend a separate small fix PR for Q1 (variant must not be listed when the rewriter skips) with a real-code fixture; the wiring fix only together with the singleton-lambda fact (Q2).
