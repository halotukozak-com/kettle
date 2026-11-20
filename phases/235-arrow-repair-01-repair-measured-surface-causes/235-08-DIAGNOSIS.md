# 235-08 DIAGNOSIS: the 16 no-candidate smoke packages and the SuspendApp exit

SCRATCH: `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p235-08`
Cut: `origin/main` `0391c0c53`; Scala 3.10.1 for the derived output reads (derived jars in `out-3101/`, derive output is the same on every leg).
Method: `DerivedSurfaceSmoke.survey` (reasons recorded while listing candidates), `javap -p` of the derived facade and companion classes, tasty-query declaration listing of the module classes, and `javap` of the original jars for the packages that look empty.

## Result of the widened helper (PR 249)

16 packages had no candidate before; 11 remain, 4 now run ok, 1 is observed in a child JVM.

| Package (lane) | Before | After | Cause read from the derived output |
|---|---|---|---|
| `arrow.integrations.jackson.module.internal` (core-jackson, core-jackson2) | no-candidate | ok | companion `ElementDeserializer.Companion` reachable as a property read; constructors need `Option`/`JavaType` |
| `arrow.core.raise` (core-result4k) | no-candidate (earlier widened attempt) | ok | `result4k[Any, Any](...)` compiled once the result is bound to a named val (`val _ =` raised E121 on the sealed `Result`) |
| `arrow.core.serialization` (core-serialization) | no-candidate | ok | only member callable without arguments is the property `ArrowModule` |
| `arrow.continuations` (suspendapp) | assumed skip | `Exited(0)` | child JVM, empty environment: the process ends with status 0 before a result is reported |

## Remaining 11 packages

| # | Lane / package | Reason (helper) | What the derived output holds | VERDICT |
|---|---|---|---|---|
| 1 | core-high-arity `arrow.core` | same-shape-overload x46 | `Iterable$package$.zip` x10 (`Iterable`), x10 (`Map`), x12+ (`Sequence`) overloads with equal parameter counts and different erased types | probe-gap: overloads differing only in parameter type are excluded because constant-lambda arguments would be ambiguous; a rule would have to type each argument |
| 2 | core-high-arity `arrow.core.raise` | applied `Raise` x11 | `RaiseAccumulate$package.zipOrAccumulate(Raise, Function1 x N ...)`: first parameter is the interface `Raise<Error>` | probe-gap: an interface has no constructible instance without an implementation class |
| 3 | fx `arrow.fx.coroutines.await` | `CoroutineScope` x2, context parameters x1 | `awaitAll(Function2, Continuation)` and `awaitAll(CoroutineScope, ...)` (an interface, the class `AwaitAllScope implements CoroutineScope`) | probe-gap: a `CoroutineScope` could be built from `GlobalScope`; no rule written |
| 4 | optics `arrow.optics.dsl` | same-shape-overload x58, `PTraversal` x6 | overloads of the same name and arity, `PTraversal` is an interface | probe-gap |
| 5 | optics `arrow.optics.regex` | `PTraversal` x5 | members take `PTraversal` | probe-gap |
| 6 | optics `arrow.optics.regex.dsl` | `PTraversal` x2 | same | probe-gap |
| 7 | optics-reflect `arrow.optics` | `KProperty1` x4, `KClass` x1 | members take Kotlin reflection types | probe-gap (needs a `KClass`/`KProperty1` from `kettle-runtime`); the only other member is an inline reified `Reflection.instance` (refused, see below) |
| 8 | platform `arrow.platform.test` | no-public-callable-member | derived `Flaky$package` is empty (`javap`: `public class Flaky$package { <init>; equals }`); original jar: `FlakyKt` is empty and `NonFlakyOnThisPlatform` is an annotation (a Java interface extending `java.lang.annotation.Annotation`) | intended: the package holds only an annotation class, which is out of scope by decision (works from the classfile as a Java annotation, no TASTY) |
| 9 | raise-ktor-server `arrow.raise.ktor.server.routing` | interface-or-trait-only x1 | `ReceivingRespondingRaiseRoutingHandler` is an interface; the facade `RoutingHandler$package` is empty because its functions `respondOrRaise` are inline reified (refused in the mapper output) | real-kotlin-limit (reified), already a documented limit |
| 10 | raise-ktor-server-resources `arrow.raise.ktor.server.resources` | no-public-callable-member | both facades `RoutingReceivingResources$package`, `RoutingResources$package` are empty; 12 `reified type parameter` refusals in the mapper output | real-kotlin-limit (reified), already a documented limit |
| 11 | suspendapp-ktor `arrow.continuations.ktor` | same-shape-overload x17, `ResourceScope` x2 | server-starting entry points; the package is in the side-effect list and every callable overload has a same-arity sibling | probe-gap, and by design not called (starts a server) |

Counts by verdict: probe-gap 7 (rows 1 to 7) plus row 11 = 8, intended 1 (row 8), real-kotlin-limit 2 (rows 9, 10). No generator-bug: for each package the original jar was compared with the derived facade and no flag, constructor or member was lost. Intended negatives are only proposed: row 8 (annotation-only package, no callable surface).

`ArrowNoCandidateSmokeTest` pins rows 8, 9, 10 (three real jars) by package name and reason.

## SuspendApp exit

`arrow.continuations.SuspendApp$package.SuspendApp` called in a child JVM (empty environment, 5 minute timeout): the process ends with status 0 without printing the result line. The previous skip was an inference (the test JVM was observed to die earlier); it is now an observed `Exited(0)`. The exit status is recorded in the lane as `exited:0` and is not counted as ok, failure or no-candidate by the dashboard builder (it counts the package only in `packages`).

VERDICT: probe-gap (8 packages), real-kotlin-limit (2), intended (1); no generator-bug
DECIDES: Task 2 runs: property reads, widened candidates with ranking and fallback, injectable side-effect list, child JVM. No rule for interfaces or overloads (documented above, not written).
