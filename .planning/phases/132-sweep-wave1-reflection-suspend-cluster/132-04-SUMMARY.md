---
phase: 132-sweep-wave1-reflection-suspend-cluster
plan: 04
subsystem: testing
tags: [community-build, arrow-fx-coroutines, derived-jar, scala3-consumer, suspend]
requires:
  - phase: 132-03
    provides: sweep conventions
provides:
  - ArrowFxCoroutinesRealLibraryConsumerProofTest (real derive + ExitCase + parZip + CountDownLatch)
requirements-completed: [COMMUNITY2-08]
completed: 2026-11-09
---

# Phase 132 Plan 04: arrow-fx-coroutines real-library sweep Summary

**The real `arrow-fx-coroutines-jvm-2.3.0.jar` derives skip-free. A Scala 3 consumer builds the whole `ExitCase` hierarchy (including via its companion factory), runs a real `parZip` on two suspend branches through `Future.fromSuspend`, and awaits a real `CountDownLatch`. Verdict: PASS with one disclosed engine gap (derived `parZip` is refused). 4/4 green.**

## Verification (measured)

- `./gradlew :kettle-testkit:test --tests '*ArrowFxCoroutinesRealLibraryConsumerProofTest' --rerun`: BUILD SUCCESSFUL.
- JUnit XML: `tests="4" skipped="0" failures="0" errors="0"`, timestamp 2026-11-09T20:29:57Z.
- Values: `ARROWFX-PARZIP: 3`, `ARROWFX-LATCH: 2|1|0`, `ARROWFX-EXITCASE: ExitCase$Completed$,Cancelled,Failure,Failure|Cancelled(exception=java.util.concurrent.CancellationException: c)`.
- Commit `4bdcf530`: only the test file, byte-identical (cmp) to the copy that ran green in the detached worktree. No `src/main` or build-script change.

## Derivation report (for 132-05)

Headline jar: skipped 0, frontEndDiagnostics 9, mapperUnsupported 44.
- Front-end diagnostics: `errorOrNull` extension property (Bracket.kt), plus four annotation classes (`ExperimentalRacingApi`, `ResourceDSL`, `ScopeDSL`, `ExperimentalAwaitAllApi`) reported twice each as "out of scope: ANNOTATION_CLASS" / "unhandled ClassKind ANNOTATION_CLASS".
- Refusals (source-stem names): `ParZip.parZip` (x8), `ParMap.parMap`/`parMapNotNull`/`parMapOrAccumulate`, `ParZipOrAccumulate.parZipOrAccumulate`, `Race2.raceN`, `Race3.raceN`, `Resource.autoCloseable`, `ResourceExtensions.closeable`/`executor`, `FlowExtensions.fixedRate`, class `ScopedRaiseAccumulate`, generic type aliases `RaiseHandler` and `Resource` (x2).
- Reasons: suspend function with a default-valued parameter (SUSPEND-02) for most; `@JvmInline value class` `NonEmptyList` (FUTURE-05) for the accumulate variants and `fixedRate`/`executor`; generic type alias needing a type lambda.

## Engine gap (disclose, not fixed)

- **Suspend function with a default-valued parameter is refused**, so every `parZip` overload is absent from the derived Scala surface (taxonomy: unsupported-by-design refusal, tracked SUSPEND-02). The consumer reaches `parZip` through the plain Java static `ParZipKt.parZip(...)`, which survives untouched in the derived jar. `ExitCase`, its three cases, the companion factory and `CountDownLatch` (including suspend `await`) derive cleanly.

## Deviations from Plan (test-harness only)

1. **[Rule 1] The plan assumed `parZip` is on the derived surface.** It is refused. Test 1 asserts `ParZip.parZip` IS refused (positive control proving the source-facade-name check can match) and that no `ExitCase*`/`CountDownLatch*` declaration is refused; the parZip test calls `ParZipKt.parZip` as a Java static with the `Function2`/`Function4` bridges from `suspend`/`suspend3`.
2. **[Rule 1] Receiver type is `kotlinx.coroutines.CoroutineScope`** (javap re-confirmed), not `CoroutineContext`.
3. **[Rule 1] Derived Scala spellings** replace the Java-interop ones: `ExitCase.Completed` (Scala object, not `.INSTANCE`), `ExitCase.ExitCase(t)` (companion factory flattened onto the class), `Future.fromSuspend[Unit]` (derived `await` wants `Continuation[Unit]`, not `kotlin.Unit`), and `fromSuspend` imported as the `dev.kettle.runtime` extension on `scala.concurrent.Future`.
4. **[Rule 3] The run-time classpath also needs `kotlin-stdlib-derived.jar`** (taken from the test JVM classpath) besides `kettle-runtime`: `Future.fromSuspend` references the Scala module class `kotlin.coroutines.EmptyCoroutineContext$`.
5. **Kotlin pitfall found:** `List<Path> + Path` resolves to `plus(Iterable)` because `Path` is `Iterable<Path>`, flattening the path into its components; use `+ listOf(path)`.
6. ExitCase expected literal measured: `getSimpleName` of the Scala module is `ExitCase$Completed$`; the companion factory returns `Failure` for a plain `RuntimeException`. `Cancelled.toString()` is `Cancelled(exception=...)` as bytecode-confirmed.

## Scaling-rule categories exercised

sealed hierarchy, companion/object factory, generics (`parZip`), suspend (class member `await`, multi-branch `parZip`), plain class members (`count`/`countDown`).

## Foreign dirty files

Main tree carried 115 status lines of other sessions' work; none staged, edited or committed (a later `docs/FEATURE_PARITY.md` modification appeared from another session during the run and was left alone).

## Self-Check: PASSED

- FOUND: ArrowFxCoroutinesRealLibraryConsumerProofTest.kt, commit 4bdcf530 (1 file), XML tests=4 failures=0 errors=0.
