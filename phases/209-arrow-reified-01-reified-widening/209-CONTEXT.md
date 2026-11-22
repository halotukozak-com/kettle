# Phase 209: Reified Type Parameters - Context

**Gathered:** 2026-11-22 (planning only; nothing executed, no Gradle run; evidence is read-only data and bytecode analysis)
**Requirements:** ARROW-05
**Depends on:** Phase 206 (done). The old work items, plans 151-65..69, are ALL DONE AND MERGED (see below); they are referenced, never edited.

## Goal

Every Arrow function with a reified type parameter either derives and runs on a real JVM (Scala `using ClassTag` variant) or sits on an intended-negatives list with the user's approval and a stated reason; no ClassTag variant throws at runtime.

## What changed since the roadmap entry was written (the entry is stale)

| Roadmap statement | Measured state (census `arrow-failures-207-05.json`, `origin/main` `35f4d7ae2`, 2026-11-22) |
|---|---|
| "plans 151-65..69 are the work" | All five are DONE and merged (151-65 multifile stub, 151-66 bounded/outside-jar/concat, 151-67 try/catch replay, 151-68 anonymous-class clone, 151-69 default parameters). Their summaries are in `phases/151-*/151-6{5..9}-SUMMARY.md`. Nothing is left to "execute from Phase 151". |
| "PR #79 fixes the 4 throwing ClassTag variants" | PR #79 is MERGED. `ReifiedClassTagSmokeTest` (5 Scala-called variants on a real JVM: `Raise.catch` x3, `Raise.recover`, `Either.catch`) and `ArrowConsumerProofTest` ("no derived arrow ClassTag variant reaches an unrewritten reified body") pass on main. Criterion "the 4 runtime-throwing variants pass the real-JVM smoke" is already met; 209 only has to keep it as a guard. |
| "consumer lane `reified` is 0 (3 refusals today)" | 61 refusals in 6 consumer lanes today (the three earlier numbers predate the `arrow-raise-ktor-server*` and `arrow-resilience` modules entering the census). 54 of the 61 are `typeOf` functions that belong to Phase 225, not here. |
| "source lane variant (9 today)" | 9 today, unchanged. |

## Evidence (full table with per-function reasons: `209-COMMON.md` section A)

Consumer lanes (jar mode), exact counts from `errors[]` of the census (70 reified rows = 61 consumer + 9 plugin-source):

| lane / module | count | functions | cause (bytecode scan of the real 2.3.0 jar, see COMMON A) |
|---|---|---|---|
| consumer-arrow-raise-ktor-server | 42 | `Routing/RoutingReceiving.{get,post,put,patch,delete,head,options,query}OrRaise` (3 overloads each, 39), `respondOrRaise` x2, `RespondOrRaise.raise`, `Response.payload/Response/invoke` | `typeOf` marker (kind 6) in every one: Phase 225 |
| consumer-arrow-raise-ktor-server-resources | 12 | `RoutingResources.*OrRaise` (8), `RoutingReceivingResources.{patch,post,put,query}OrRaise` | `typeOf` marker (kind 6) in every one: Phase 225 |
| consumer-arrow-resilience | 3 | `Schedule.retry`, `retryOrElse`, `retryOrElseEither` | suspend host (marker kind 4, class literal; host body is a tail call into a non-reified `retry(Schedule, KClass, ...)`) |
| consumer-arrow-core | 2 | `Either.Companion.catchOrThrow` (`@JvmStatic` in a companion), `RaiseKt.catch` (the `Effect` receiver form, whose crossinline lambda is a suspend lambda class) | member/static-twin owner; suspend-lambda state machine |
| consumer-arrow-optics | 1 | `PPrism.Companion.instanceOf` | member of a companion (singleton lambdas are already clonable) |
| consumer-arrow-optics-reflect | 1 | `Reflection.instance` | `as?` marker (kind 2) inside an object expression |
| plugin-source (arrow-core vendored sources, 28 files) | 9 | `catchOrThrow`, `Either.catch`, `Option.filterIsInstance`, `Map.filterIsInstance`, `Raise.recover`, `Raise.catch` x2, `EagerEffect.catch` / `Effect.catch` (both named `ErrorHandlers.catch`) | IR scan: lambdas of inline callees (6), delegation to a reified callee (1), crossinline lambdas (2). All 9 except `catchOrThrow`, `EagerEffect.catch` and `Effect.catch` are ALREADY emitted and run in jar mode |

So the real Phase 209 work is 7 consumer functions and 9 source-lane functions (4 of them overlap by name), not 61.

## Decisions already made (by the user, recorded; none is reopened here)

- Milestone v0.32 is measurement first; the census JSON is the ratchet source; intended negatives need the user's approval entry by entry (dashboard decisions `arrow-milestone-scope`, `reified-prototype-scope`).
- `typeOf` (KType macro) is its own milestone item, Phase 225 (user 2026-11-17, `reified-ktype-macro-v213`, `ktype-macro-next`). Phase 209 does not touch it.
- Test-first, real-code fixtures in plugin mode and `-jar` twin; no full local test runs, push and read CI; never merge PRs, never post GitHub comments unasked.

## Open (decided in 209-01, gating the later plans)

- Whether a reified function that is a member of an object or companion (2 consumer, 1 more in source) can reuse the facade-forwarder mechanism.
- Whether a suspend host can take a trailing ClassTag (3 consumer functions).
- Whether `as?` (kind 2) is a small rewriter addition (1 consumer function, 3 in koin-core).
- What a runtime-backing Skip leaves behind in plugin mode, because 209-02 loosens an IR gate and relies on the bytecode rewriter as the safety net.
