---
phase: 209-arrow-reified-01-reified-widening
plan: 04
status: complete (PR open, CI being watched)
---
# 209-04 SUMMARY: suspend reified tail forwarders

PR: https://github.com/halotukozak-com/kettle/pull/271 (branch `feat/reified-suspend-resilience`, worktree `.claude/worktrees/reified-04`, cut from origin/main 1111ae318). Commits: 7d7562e83 red (fixtures + mapper pin), e42ad7557 implementation + docs, 42be7e945 rename, 32d542b78 drop of a `@Suppress` (the suppress budget check in lint rejected it). SCRATCH = /private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p209-04 (logs red-*, g*, green-*, smoke*).

## Where the plan and the measurement disagree (measurement followed)
- Plan: "extend the facade forwarder generation for the trailing Continuation". Measured: nothing to extend in the descriptor code. `VarargOverloadDisambiguation.descriptorsOf` and `Scala3MemberPickler` already order `Continuation` before the tag, so the Scala signature is `(...)(using $completion: Continuation[A], evidence$1: ClassTag[E])` and the facade descriptor ends in `ClassTag` (proven on the real arrow-resilience jar: `(Schedule, Function1, Continuation, ClassTag)Object`). Only two code changes were needed for emission: the `suspendForwarders` builder did not pass `reifiedClassParams` (the `Forwarder` invariant threw), and the suspend loop in `ModuleFacadeRuntimeBacking` had no reified branch.
- Plan: "drop `!isSuspend` only when facts say tail forwarder; the existing simple flag may already suffice". It does not suffice. Measured with a control fixture: after dropping `!isSuspend` alone, `suspend inline fun <reified T> probe(...) { val n = settle(); return (x is T).toString() + n }` was accepted in both modes and Scala compiled a call to it (a TASTY def whose body would continue with `COROUTINE_SUSPENDED`; an inline suspend function has no state machine). So the gate is exact now: jar mode (`AsmClassFacts.reifiedMarkersAreSimple`): at most one call whose descriptor ends in `Continuation)Object`, followed by `areturn` (InlineMarker calls skipped); plugin mode (`ReifiedMarkerScan`): IR body ends in `return <suspend call>` with no other suspend call. The control fixture pair is refused in both modes (`value probe is not a member`), and plugin mode prints the located warning.
- Plan names fixtures with a suspend lambda parameter (`action: suspend () -> A`). Plugin mode maps a suspend function type parameter / return to `SuspendFunction0`, which the real host does not declare (runtime-backing skip `expected ... SuspendFunction0 ... host declares ... Function1`); that gap is independent and was not fixed. The fixtures therefore pass plain parameters (`Attempts`, `Int` failures, `Throwable`, `String` label) to a reified `retry` that is a tail call to a `KClass`-taking overload; the real suspend-lambda shape is covered by the jar-mode smoke test on the real library.
- Plan listed `ReifiedClassTagSmokeTest` for the real-library call; added a separate `ReifiedSuspendClassTagSmokeTest` instead (that class has a count assertion tied to arrow-core and a file-private arrow-core derivation).
- Plan said fixtures in `reified-suspend-retry-kclass`(-jar): names kept.

## Results
- Red (7d7562e83): mapper pin failed (`a suspend reified function whose markers are simple ...`); both fixtures failed with the Scala compile error `method apply in trait FunctionN does not take type parameters` (no `retry[E]` variant, only the `KClass` overload). Real first-run output kept in SCRATCH/red-fixtures*.log.
- Fixture output (both modes, identical): `ok#1/1,ok#3/3,IllegalArgumentException:other/1,IllegalStateException:boom/4` = success, matching failure retried twice then success, non-matching propagated after 1 attempt, matching failure exhausts the 3-attempt schedule.
- Green on Scala 3.3.9, 3.9.0, 3.10.1: fixture folders matching `reified` (13) and `suspend` (91) all pass (per leg).
- `ReifiedTypeParameterMappingTest`, `ReifiedMarkerScanTest` (4 new pins: forward, no suspend call, result used, two calls), `kettle-tasty-emitter` `*Reified*`, `ReifiedTypeParameterAcceptanceTest`: pass. ktlintCheck and the suppress-justification check pass.
- Real arrow-resilience 2.3.0 derived (jar mode), called from Scala through `Future.fromSuspend` with real kotlinx-coroutines: `retry` -> `IllegalStateException/3,IllegalArgumentException/1` (tagged type retried 3 attempts, other type propagates at once); `retryOrElse` -> `fallback IllegalStateException/3,IllegalArgumentException/1`. The jar carries exactly three variants: `Flow$package$.retry`, `Schedule$package$.retryOrElse`, `Schedule$package$.retryOrElseEither`. `ReifiedClassTagSmokeTest` (arrow-core, 5 non-Map variants) and `ArrowFxCoroutinesRealLibraryConsumerProofTest` still pass.
- Consumer lane arrow-resilience `reified` count: 3 -> 0, derived from the signature scan of the real jar (the census script `measure-arrow.sh` was NOT run).

## Not proven
- `retryOrElseEither` is derived (signature present) but was not executed from Scala; `retryOrElse` and `retry` were.
- Parity (TASTY hash snapshot, `javap-parity.py`, digests of arrow-core / arrow-fx-coroutines before vs after) was not run. Only indirect evidence: arrow-core still emits the same 5 non-Map variants (`ReifiedClassTagSmokeTest`), arrow-fx-coroutines proof test passes, and the changes are gated to suspend functions with a reified marker.
- The plugin-mode lane for a suspend reified function with a suspend-function-type parameter (see above) is not covered; the IR tail rule was exercised only by the two fixtures and the control.
- Latent defect noted in 209-01 (scan accepts, rewriter skips, TASTY def without a body) still exists for other shapes; the new suspend gate keeps the two judges aligned for suspend hosts only.
- Docs sentence updated in `docs/guide/unsupported-constructs.md`.

## CI (PR 271)
First run on 42be7e945: lint failed on the suppress budget (41 > 40: my `@Suppress("ForbiddenMethodCall")`), fixed in 32d542b78; remaining results below.
Final on head 32d542b78: pass: build, detekt, lint, showcase, test-gradle-plugin, test-plugin, test-rest, plugin on Kotlin 1.9 / 2.0 / 2.1 / 2.2 / 2.3 / 2.4, CodeRabbit; test-launchers skipped (matrix job, not run for this change). No failures.
