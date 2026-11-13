# `kettle-runtime` expansion candidates (research, 2026-10-27)

Status: research only, not scoped to any milestone. Written in response to a direct user request
("jak moglibyśmy rozwinąć kettle-runtime"), independent of the post-v0.17 repo-cleanup audit.

## Corrected architectural understanding (load-bearing fact)

`kettle-runtime` and `kettle-coroutines-runtime` are **not** a hand-written Scala reimplementation of
coroutines. The real shape:

- **`kettle-runtime`** (`src/main/scala/dev/kettle/runtime/`, 91 lines across 5 files) is a tiny,
  genuinely hand-written **CPS-shape bridge**: `CoroutineSuspended` (an opaque sentinel type reached via
  `MethodHandles` because `IntrinsicsKt.getCOROUTINE_SUSPENDED` is a package-private multifile part),
  `FutureContinuation`/`Future.fromSuspend` (turns a real Kotlin suspend call into a Scala `Future`),
  `suspend[T,R]` (builds the exact `Function2` shape a real suspend-lambda *parameter* expects, e.g. for
  `FlowKt.onEach`), plus small `Unit`/`kotlin.Unit` conversions and extractors. It contains **zero**
  coroutines-specific logic — no `Job`, no `Flow`, no scheduling.
- **`kettle-coroutines-runtime`** has **no `src/main` at all** (confirmed: `find kettle-coroutines-runtime/src
  -type f` returns only 5 files, all under `src/test/scala`). Its `build.gradle.kts` derives the **whole,
  real, published `kotlinx-coroutines-core-jvm` jar** via a custom `DeriveKettleJar` task that shells out to
  `dev.kettle.consumer.ConsumerMain` — the exact same general-purpose consumer-side derivation entry point the
  Gradle artifact transform uses for any other library. The module is a **test-proof module**: it exists to
  demonstrate that Kettle's existing, general derivation pipeline already handles the real
  `kotlinx-coroutines-core` library end-to-end, not to host hand-authored coroutine primitives.
- A **fresh local derivation of the current `kotlinx-coroutines-core-jvm` (1.11.0)** succeeds with
  `patched=64 created=0 backed=102 skipped=5` — i.e. the whole real jar derives almost completely clean.
  `docs/FEATURE_PARITY.md` (L467-470) independently confirms this was re-measured at 1.11.0 with "zero new
  Kettle derivation gap" and the same 15/15 Scala-side tests passing.

**Consequence for "how to expand kettle-runtime": the real lever is almost never "write new hand-authored
Scala coroutine primitives."** Nearly all of `kotlinx-coroutines-core`'s surface (`Channel`, `select`,
`Mutex`, `StateFlow`/`SharedFlow`, `Semaphore`, `supervisorScope`, `withTimeout`,
`CoroutineExceptionHandler`, Flow operators, etc.) is just regular derived classes/functions in the same
already-derived jar. Expansion is mostly **(a) proof work** — write consumer tests against surface that
isn't exercised today, treating it like the v0.15/v0.16 "real-library sweep" methodology — and
**(b) fixing the small number of genuine derivation/emission bugs that surface along the way**, plus
**(c) occasionally adding a hand-written bridge primitive to `kettle-runtime` itself**, but only where the
gap is a genuine CPS/ABI ergonomics problem (the same category `suspend`/`Future.fromSuspend` already
solve), not a missing feature in the derived library.

## Already-disclosed, currently open gaps (found in docs/tests, not new discoveries)

1. **`CoroutineScope.coroutineContext` → real-JVM `IncompatibleClassChangeError`** — disclosed since v0.9
   Phase 65 (`.planning/milestones/v0.9-phases/65-.../65-GATE-EVIDENCE.md`), still present (no commit found
   fixing it; `CoroutineTypesTest.scala`'s test for it still only typechecks the call via an isolated
   `ScalaOracle` compile and explicitly never invokes it, citing the same gate-evidence doc). `javap -v`
   confirms the derived `.class` is genuinely `ACC_INTERFACE`; the mismatch is in what `scalac` *emits* at
   the call site (an invocation instruction inconsistent with an interface receiver), not in the derived
   bytecode's own flags. Gate evidence names a plausible, unconfirmed lead: `CoroutineScope` is the one of
   the four sliced types with no `$DefaultImpls` companion. **No phase currently owns this fix.**
2. **`COROUTINES-02`/`03`/`04`** (Phases 65-67) are marked "engineering complete... blocked purely by an
   intermittent external Maven Central HTTP 429 condition on `blanket-gate.sh`" (`.planning/PROJECT.md`
   L1179-1183) — never re-confirmed since. Worth a fresh `blanket-gate.sh` run to see if this can simply be
   ticked off as Validated.
3. **`kotlinx-coroutines-flow` reified-generics boundary**: `FlowKt.filterIsInstance`'s 0-arg reified
   overload is unreachable from Scala source (`FlowReifiedNegativeControlTest.scala`) — a **permanent**
   erasure-boundary limitation (same class as other reified-generics gaps elsewhere in the project), not a
   bug to fix.
4. **The whole-jar derivation's current 5 skips** — worth a closer look, not yet investigated line-by-line:
   - 4 of the 5 are `Flow.catch`/`retry`/`retryWhen` forwarding to a non-public static `LintKt` method, plus
     one suspend-forwarder descriptor mismatch on `BuildersKt.apply` — these read as genuine "no safe way to
     call a private static target" / descriptor-mismatch boundary cases, likely permanent.
   - The 5th, `SelectBuilder.invoke`, is reported as "the real operator method genuinely does not exist" —
     this phrasing suggests Kettle's **own** expectation table may be modeling a method shape that was never
     real (a narrow bug in Kettle's own code, not a derivation gap), worth a 30-minute check against the
     actual `kotlinx-coroutines-core` source before assuming it's a permanent boundary.
5. **`kettle-coroutines-runtime` is absent from `publishableModules`**, mirroring `kettle-runtime`'s own
   identical gap (`.planning/PROJECT.md` L1184-1187) — flagged since v0.9 as possibly intentional
   ("bundled, not independently published"), never explicitly decided either way.

## Prioritized new candidates

1. **Fix the `CoroutineScope.coroutineContext` `IncompatibleClassChangeError` (highest value, concrete bug).**
   This is a real tasty-emitter bug blocking a commonly-used real API (`currentCoroutineContext()`'s sibling
   property), matches the `kettle-emitted-hierarchy-load-errors` skill's trigger exactly
   (`IncompatibleClassChangeError` loading a derived stdlib-adjacent class), and already has a disclosed,
   unconfirmed lead (missing `$DefaultImpls` companion) to start from.
2. **Extend `kettle-coroutines-runtime`'s proof-test coverage to the currently-untested real surface**:
   `Channel`/`select`, `Mutex`, `StateFlow`/`SharedFlow`, `Semaphore`, `supervisorScope`,
   `withTimeout`/`withTimeoutOrNull`, `CoroutineExceptionHandler`, and Flow terminal operators beyond
   `onEach` (`collect`, `toList`, `map`, `filter`). Given the whole jar already derives almost clean
   (`skipped=5`), this is low-risk, high-value measurement work — likely to surface a small number of real
   gaps rather than require new runtime code, same methodology as the v0.15/v0.16 real-library sweeps.
3. **A cancellation bridge for `Future.fromSuspend`.** Today `Future.fromSuspend` builds a one-shot
   `FutureContinuation` with no link back to the underlying `Job`: cancelling or timing out the Scala
   `Future` does not cancel the Kotlin-side coroutine, and cancelling the `Job` doesn't fail the `Future`
   early. This is a genuine CPS-bridge ergonomics gap, in the same spirit as `suspend`/`Future.fromSuspend`
   themselves — a plausible, scoped addition to `kettle-runtime` proper (not a new feature, a bridge fix).
4. **A `Flow`-consumption convenience to cut the `new FlowCollector[T] { ... }` boilerplate** every caller
   currently hand-writes (see `SuspendFlowBridgeTest.scala`'s own `decorated.collect(new FlowCollector...)`).
   Before building anything new, first check whether the real library's own `FlowKt.toList`/`toCollection`
   already derive and work directly — if they do, this needs only a proof test, not new runtime code.
5. **Investigate the `SelectBuilder.invoke` skip** (candidate #4 above) as a quick, self-contained task: confirm
   whether it's a genuine permanent gap or a narrow bug in Kettle's own expectation table.
6. **Decide `kettle-coroutines-runtime`'s `publishableModules` membership** — a 10-minute decision, not
   engineering work, but it's been an open question since v0.9.

Candidates 1, 2 and 5 are the best next steps if/when this becomes an actual milestone: 1 is a concrete bug
fix with a real user-facing payoff, 2 is cheap measurement that will likely generate the next round of
candidates, and 5 is a quick clarification that could close one of the 5 standing skips outright.
