---
phase: 206-arrow-measure-02-surface-and-ratchet
plan: 06
subsystem: dashboard-pipeline
tags: [arrow, measurement, smoke]
requirements: [ARROW-02]
status: complete
---

# Phase 206 Plan 06: Widened smoke table and no-candidate reasons Summary (2026-11-19)

Decision `arrow-no-candidate-smoke` = `widen-table`. No kettle repository file changed (no PR, no commit there); all edits are under `~/gsd-dashboard`. Measured ref: origin/main `380414222` (same as plan 05), Arrow 2.3.0.

## Result (41 packages)

| | before | after |
|---|---|---|
| ok | 16 | 24 |
| linkage | 1 (retrofit `EitherCallAdapterFactory.create`, NoClassDefFoundError) | 1 (same) |
| threw / compile-failed | 0 / 0 | 0 / 0 |
| no-candidate | 24, no reason | 16, each with a reason |

Emitted / refused / scalac failures / runtime failures totals are unchanged (278 / 172 / 77 / 1, plan and build-tool lanes included).

Reason distribution of the 16 (first cause of each package): param-type-outside-table 6, same-shape-overload 4, tasty-unreadable 2, no-public-callable-member 2, interface-or-trait-only 1, widened-candidate-did-not-compile 1. Types behind the parameter blockers: `arrow.core.raise.Raise`, `arrow.optics.PTraversal`, `kotlin.reflect.KProperty1/KClass`, `kotlinx.serialization.KSerializer`, `kotlinx.coroutines.CoroutineScope`, `arrow.core.Option` (applied generic types).

## What changed

- `arrow-build.py`: `smoke.no_candidate_packages = [{package, reason}]`; a `no-candidate` raw line without a reason aborts the build.
- `arrow-scratch/DerivedSurfaceSmoke.kt` (new, copied over the in-repo helper in the throwaway worktree by `measure-arrow.sh`): more scalar and collection table entries, arrays, `Any`, by-name and trailing vararg parameters, type parameters instantiated as `Any`, objects and constructible non-generic classes (depth 2) as arguments, generic classes constructed with `Any`. Widened candidates rank after all plain ones and a widened candidate that does not compile becomes no-candidate with that cause instead of a scalac failure. Per package cause tally gives the reason; suspendapp packages are not called.
- `ScratchArrowConsumerDumpTest.kt` writes `no-candidate:<reason>`; `measure-arrow.sh` copies the overlay.
- Tests: `arrow-scratch/test_arrow_build.py` two new cases, RED first (1 failure, 1 error), then 21/21 green. Fixture `raw-v2/consumer-arrow-surface.txt` carries a reason.
- Backups (`.before-smoke`): `arrow-build.py`, `measure-arrow.sh`, `arrow-failures.json`, `arrow-scratch/ScratchArrowConsumerDumpTest.kt`, `arrow-scratch/test_arrow_build.py`, `arrow-scratch/fixtures/raw-v2/consumer-arrow-surface.txt`. `arrow-failures.json` was regenerated. `decisions.json` and the dashboard server were not touched.

## Findings

- No package newly fails at runtime. One widened candidate did not compile: `arrow.core.raise.Result4k$package.result4k`, `E121 Pattern Match Warning` under -Werror. Not established whether the warning comes from the derived member or from the `Any` instantiation; it is recorded as the package reason, not counted as a scalac failure.
- Calling the widened candidate of the suspendapp packages killed the test JVM (dump test shown SKIPPED, no SMOKE lines for the module; the exit by `SuspendApp` is inferred, not verified). Those two packages are now excluded with an explicit reason.
- The first widened run produced `SMOKE_ERROR` (tasty-query `ClassfileFormatException`, `MemberNotFoundException`) in 9 modules because those exceptions are not `RuntimeException`; fixed by catching `Exception` around the new type resolution.
- In-repo `DerivedSurfaceSmokeTest` has 3 failing tests under the widened helper (the `kettle.smoke.none` fixture package now gets a candidate). They encode the old closed rule; the repo was not changed.

## Not verified

- The consumer lane only was re-run (single Gradle invocation, `:kettle-testkit:test`); the plugin and build-tool raw files were reused from the plan 05 run (`/tmp/kettle-arrow-raw.bizQjB`), not re-measured.
- Dashboard not reloaded or opened. `arrow-snippets.py` reported 22/85 snippets; not compared with before.
- The new smoke table was not checked for equal behaviour on non-Arrow jars.
