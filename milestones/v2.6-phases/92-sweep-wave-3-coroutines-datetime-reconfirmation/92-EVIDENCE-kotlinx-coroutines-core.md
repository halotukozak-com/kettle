# kotlinx-coroutines-core evidence

## Version reconciliation decision

`gradle/libs.versions.toml`'s `kotlinxCoroutinesCore` pin moved from `1.8.0` to `1.11.0`. A fresh grep at
execution time (`grep -rn "libs.kotlinx.coroutines.core.jvm" --include="*.gradle.kts" .`) confirmed exactly
one match, `kettle-coroutines-runtime/build.gradle.kts:55`, so the bump's blast radius is contained entirely
to that one module. This closes divergence (b) named in `89-RESOLUTION-EVIDENCE.md`'s "Flagged for later
phases" section: `kotlinxCoroutinesCoreProbe`'s independently-pinned `1.11.0` and
`kettle-coroutines-runtime`'s real production dependency now agree on the same version.

## Baseline run (1.8.0)

Command: `./gradlew :kettle-coroutines-runtime:test --rerun --console=plain`
Result: `BUILD SUCCESSFUL in 34s`

JUnit XML per class (`kettle-coroutines-runtime/build/test-results/test/TEST-dev.kettle.coroutines.*.xml`,
copied aside before the bump):

| Class | tests | skipped | failures | errors |
|---|---|---|---|---|
| CoroutineTypesTest | 5 | 0 | 0 | 0 |
| DispatchersTest | 4 | 0 | 0 | 0 |
| ExpectActualShapesTest | 4 | 0 | 0 | 0 |
| FlowReifiedNegativeControlTest | 1 | 0 | 0 | 0 |
| SuspendFlowBridgeTest | 1 | 0 | 0 | 0 |

Total: 15 tests, 0 failures, 0 errors, 0 skipped. This confirms the research's claim that the suite is
already fully green at `1.8.0` by direct measurement, not assumption.

## Post-bump run (1.11.0)

Command: `./gradlew :kettle-coroutines-runtime:test --rerun --console=plain` (same command, fresh log, run
after editing the catalog pin)
Result: `BUILD SUCCESSFUL in 24s`

JUnit XML per class (same files, re-measured after the bump):

| Class | tests | skipped | failures | errors |
|---|---|---|---|---|
| CoroutineTypesTest | 5 | 0 | 0 | 0 |
| DispatchersTest | 4 | 0 | 0 | 0 |
| ExpectActualShapesTest | 4 | 0 | 0 | 0 |
| FlowReifiedNegativeControlTest | 1 | 0 | 0 | 0 |
| SuspendFlowBridgeTest | 1 | 0 | 0 | 0 |

Total: 15 tests, 0 failures, 0 errors, 0 skipped.

Full derivation report (`kettle-coroutines-runtime/build/kettle-derived/derivation-report.txt`, from this
post-bump run), verbatim summary line plus the full non-empty skip list:

```
Kettle: derived .../kotlinx-coroutines-core-jvm-derived.jar — patched=64 created=0 backed=107 skipped=7
Kettle: skipped kettle: suspend forwarder expected kotlinx/coroutines/BuildersKt.apply(Lkotlinx/coroutines/CoroutineDispatcher;Lkotlin/jvm/functions/Function2;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;, but that host declares no such member (a real suspend forwarder's descriptor must match the post-lowering compiled shape exactly, trailing Continuation included); skipped
Kettle: skipped kettle: expected kotlinx/coroutines/JobKt.Job0$default(Lkotlinx/coroutines/Job;ILjava/lang/Object;)Lkotlinx/coroutines/Job;, but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
Kettle: skipped kettle: expected kotlinx/coroutines/SupervisorKt.SupervisorJob0$default(Lkotlinx/coroutines/Job;ILjava/lang/Object;)Lkotlinx/coroutines/Job;, but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
Kettle: skipped kettle: kotlinx/coroutines/flow/Lint$package$.catch forwards to non-public static kotlinx/coroutines/flow/LintKt.catch(Lkotlinx/coroutines/flow/SharedFlow;Lkotlin/jvm/functions/Function3;)Lkotlinx/coroutines/flow/Flow;; skipped (no safe way to call a private static target)
Kettle: skipped kettle: kotlinx/coroutines/flow/Lint$package$.retry forwards to non-public static kotlinx/coroutines/flow/LintKt.retry(Lkotlinx/coroutines/flow/SharedFlow;JLkotlin/jvm/functions/Function2;)Lkotlinx/coroutines/flow/Flow;; skipped (no safe way to call a private static target)
Kettle: skipped kettle: kotlinx/coroutines/flow/Lint$package$.retryWhen forwards to non-public static kotlinx/coroutines/flow/LintKt.retryWhen(Lkotlinx/coroutines/flow/SharedFlow;Lkotlin/jvm/functions/Function4;)Lkotlinx/coroutines/flow/Flow;; skipped (no safe way to call a private static target)
Kettle: skipped kettle: expected kotlinx/coroutines/selects/SelectBuilder.invoke(Lkotlin/jvm/functions/Function2;)V, but that host declares no such member (the real operator method genuinely does not exist); skipped
```

Field-name note: the real `derivation-report.txt` this module emits is plain stdout text (`patched=`/
`created=`/`backed=`/`skipped=` on its one summary line, plus one `Kettle: skipped ...` line per item and
one `Kettle: MetadataDiagnostic(...)` line per frontend diagnostic) -- it does NOT literally print JSON-style
`frontEndDiagnostics.size`/`skipped.size`/`mapperUnsupported.size` field names. Mapped onto the measured
reality: **skipped.size = 7** (the explicit `Kettle: skipped` lines above); **frontEndDiagnostics.size = 214**
(a direct `grep -c "MetadataDiagnostic"` count on the same report; mostly `kotlinx/atomicfu/Atomic*`
unresolved-classifier notes and `MemberKind.DELEGATION`/extension-property-not-representable notes, all
pre-existing categories of this library's own internal implementation shape, not new call-site refusals);
**mapperUnsupported.size = 0** (this report has no separate `mapperUnsupported` bucket distinct from the
`skipped`/`MetadataDiagnostic` lines already quoted above).

None of the 7 `skipped` lines or 214 `MetadataDiagnostic` lines name any of the FQNs/members the 5 existing
test files' own call sites touch (`Job`/`JobKt.Job(null)`, `CoroutineScope`/`CoroutineScopeKt.CoroutineScope`,
`Deferred`/`CompletableDeferredKt.CompletableDeferred`, `Dispatchers.Default`/`.IO`/`.Unconfined`/`.Main`,
`FlowKt.flowOf`/`.onEach`, `newFixedThreadPoolContext`, `CancellationException`, `CompletionHandler`) --
confirmed both by direct inspection of the report above and by `DispatchersTest`'s/`ExpectActualShapesTest`'s
own derivation-report assertions (reading `kettle.coroutines.derivationReport` and asserting none of their
named shapes appear in a `skipped` line), which passed in this same post-bump run.

## Comparison

| Class | 1.8.0 tests (pass/fail) | 1.11.0 tests (pass/fail) | Regression? |
|---|---|---|---|
| CoroutineTypesTest | 5/5 pass | 5/5 pass | No |
| DispatchersTest | 4/4 pass | 4/4 pass | No |
| ExpectActualShapesTest | 4/4 pass | 4/4 pass | No |
| FlowReifiedNegativeControlTest | 1/1 pass | 1/1 pass | No |
| SuspendFlowBridgeTest | 1/1 pass | 1/1 pass | No |

Same 5 class names, same test-method count per class (15 total both times), zero newly-failing test,
zero newly-skipped test. The bump from `1.8.0` to `1.11.0` introduces **zero new skip/refuse/runtime-failure**
in this module's existing, already-real-value-asserted suite.

## Gaps found

None. The pre-existing, already-disclosed `scope.coroutineContext` `IncompatibleClassChangeError`
(`CoroutineTypesTest.scala`'s own typecheck-only, never-execute test, citing `65-GATE-EVIDENCE.md`) is
unrelated to this bump -- it is not re-investigated or re-measured here, per this plan's own scope guard.

## Evidence row

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| kotlinx-coroutines-core | FULL PASS | 15/15 | companion/object factory, suspend, generics | 7 (skipped) + 214 (frontend diagnostics) | 0 | none | none (zero extra Kotlin-@Metadata siblings per 89-RESOLUTION-EVIDENCE.md) |

KOTLINX-COROUTINES-CORE-VERDICT: FULL PASS
