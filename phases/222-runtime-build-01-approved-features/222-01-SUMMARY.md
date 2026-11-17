# Phase 222 Plan 01: Flow terminal helpers Summary

Flow `collectAll`, `foreach` and `fold` extensions in `kettle-coroutines-runtime` hide the Continuation and the CoroutineSuspended cast; real derived kotlinx-coroutines jar.

## Commits (branch feat/runtime-v034-build, PR #137)
- 80663b4bb test(222-01): failing tests (RED: `value collectAll is not a member of Flow`)
- 2e9eed491 feat(222-01): FlowOps.scala plus `compileScala dependsOn deriveCoroutinesJar`

## Verification
- `:kettle-coroutines-runtime:test --tests '*FlowOpsTest*'` default leg: BUILD SUCCESSFUL (6 tests)
- same with `-PscalaTestVersion=3.3.9`: BUILD SUCCESSFUL (6 tests)
- 3.10.1/next: CI only

## Deviations
- Implementation uses a private-per-call FlowCollector plus a `MappedContinuation` wrapper (maps Continuation[R] to the Continuation[Unit] that `Flow.collect` completes) instead of `FlowKt.toList/fold`; avoids the S4/S6/S7 overload problems. Same real suspension path, no runBlocking.
- Raw view: `Continuation` exposes `getContext()` (not `context`).
- Cancellation test wraps the source in `FlowKt.cancellable` because `asFlow(Iterable)` uses an unchecked flow (not a bug in the helpers).

## Known stubs
None.
