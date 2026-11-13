---
phase: 132-sweep-wave1-reflection-suspend-cluster
plan: 03
subsystem: testing
tags: [community-build, clikt, clikt-jvm, derived-jar, scala3-consumer]
requires:
  - phase: 132-02
    provides: sweep conventions
provides:
  - CliktRealLibraryConsumerProofTest (real derive + CliktCommand subclass + argument/option parse)
requirements-completed: [COMMUNITY2-06]
completed: 2026-11-09
---

# Phase 132 Plan 03: clikt real-library sweep Summary

**The real `clikt-mordant-jvm.jar` (headline of `clikt-jvm:5.1.0`) derives skip-free. A Scala 3 subclass of the derived `CliktCommand` registers an argument and an option, parses a real argv, and returns `kettle|hi|smoke`. Verdict: FULL PASS, 2/2 green, no engine gap on any exercised call site.**

## Verification (measured)

- `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.CliktRealLibraryConsumerProofTest' --rerun --info`: BUILD SUCCESSFUL.
- JUnit XML: `tests="2" failures="0" errors="0" skipped="0"`, timestamp 2026-11-09T20:17:23Z.
- `CLIKT-RESULT: kettle|hi|smoke`.
- Commit `7970369e`: only the test file, byte-identical to the copy that ran green. No `src/main` or build-script change.

## Derivation report (for 132-05)

Headline: skipped 0, frontEndDiagnostics 7, mapperUnsupported 8.
- Front-end diagnostics: all "extension property (has a receiver type) is not representable here" for `terminal`/`theme` in `MordantContext.kt` and `MordantTransformContext.kt`.
- Refusals (source-stem names): `CliktTesting.test`, `PromptOptions.prompt`, `SuspendingCliktCommand.test`.
- Derived .tasty entries: ChainedCliktCommand(+$package), SuspendingCliktCommand, SuspendingNoOpCliktCommand, core/CliktCommand, MordantContext$package, NoOpCliktCommand, MordantHelpFormatter, PromptOptions$package, CliktCommandTestResult, CliktTesting$package.

## Findings

- **The headline jar does not contain `argument()`, `option()` or `parse()`.** Those facades (`ArgumentKt`, `OptionWithValuesKt`, `CoreCliktCommandKt`) and `CoreCliktCommand` live in the `clikt-core-jvm` sibling (`clikt-jvm.jar`), which stays un-derived on the consumer classpath. The consumer therefore calls them as plain Java-classfile statics (`ArgumentKt.argument(...)`), which is correct here; only `CliktCommand` is on the derived surface. The plan's `Argument.argument`-style refusal checks were not applicable, so Test 1 asserts on what the headline really holds.
- **`option()` signature re-confirmed via javap:** `option(ParameterHolder, String[] names, String help, String metavar, boolean required, String envvar, Map<String,String> tags, CompletionCandidates, String valueSourceKey, boolean hidden)` (10 params), matching the plan's guess. `argument(BaseCliktCommand<?>, String name, String help, Map<String,String> tags, CompletionCandidates)`.

## Deviations from Plan (test-harness only)

1. **[Rule 1] `provideDelegate`/`getValue` cannot take a `null` KProperty.** The plan claimed null is safe; Clikt null-checks the parameter (NPE in `ProcessedArgumentImpl.provideDelegate`). The consumer builds a real property via `kotlin.jvm.internal.Reflection.property1(new PropertyReference1Impl(...))`.
2. **[Rule 1] Test 1 refusal checks rewritten** to the measured facts (see Findings), with a positive control (`CliktTesting.test` must match) and a direct check that all front-end diagnostics are in the Mordant context files.

No engine gap found.

## Foreign dirty files

Tree carried 115 status lines of other sessions' work; none staged, edited or committed. `git status --short` was identical before and after apart from this plan's own files.

## Self-Check: PASSED

- FOUND: CliktRealLibraryConsumerProofTest.kt, commit 7970369e (1 file), XML tests=2 failures=0 errors=0.
