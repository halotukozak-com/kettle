---
phase: 132-sweep-wave1-reflection-suspend-cluster
plan: 02
subsystem: testing
tags: [community-build, mockk, mockk-jvm, derived-jar, scala3-consumer]
requires:
  - phase: 132-01
    provides: sweep conventions (derived TASTY surface, source-file-stem refusal names)
provides:
  - MockkRealLibraryConsumerProofTest (real derive + real mock/stub/verify)
requirements-completed: [COMMUNITY2-04]
completed: 2026-11-09
---

# Phase 132 Plan 02: MockK real-library sweep Summary

**The real `mockk-jvm-1.14.11.jar` derives skip-free through `DerivedJarAssembler`. A Scala 3 consumer builds a real mock of `java.util.function.Supplier`, stubs it, and verifies it, with every value asserted. Verdict: FULL PASS, 3/3 green, no engine gap on any exercised call site.**

## Verification (measured)

- `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.MockkRealLibraryConsumerProofTest' --rerun --info`: BUILD SUCCESSFUL.
- JUnit XML: `tests="3" failures="0" errors="0" skipped="0"`, timestamp 2026-11-09T20:09:18Z.
- Values: `MOCKK-DSL-RESULT: stubbed-value|verifyFailed=false|wrongCountFailed=true`; `MOCKK-HEADLINE-RESULT: headline-stub,headline-stub|verifyFailed=false|wrongCountFailed=true`.
- Commit `d7eb3151`: only the test file; byte-identical to the copy that ran green. `kettle-testkit/build.gradle.kts` untouched; `git diff --stat` of `src/main` is empty.

## Derivation report (for 132-05)

Headline `mockk-jvm-1.14.11.jar`: skipped 0, frontEndDiagnostics 56, mapperUnsupported 89.
Headline refusals (source-stem `MockK.*`): confirmVerified, mockkStatic, clearConstructorMockk, clearMocks, clearStaticMockk, coVerify, mockk (REIFIED_TYPE_PARAMETER), mockkClass (OTHER), mockkConstructor, mockkObject, registerInstanceFactory, slot, spyk, verify (DEFAULT_ARGUMENT overloads only), withInstanceFactory. `MockK.every` is NOT refused.
`mockk-dsl-jvm` (derived only as a measurement): skipped 3 (operator members `times`/`get` that the host genuinely lacks), frontEndDiagnostics 0, mapperUnsupported 213. `MockKDsl.*` refusals: internalCoVerify, internalConstructorMockk, internalMockk, internalRegisterInstanceFactory, internalSlot, internalSpyk, internalStaticMockk, internalVerify (DEFAULT_ARGUMENT), internalWithInstanceFactory. `internalMockkClass` and `internalEvery` are not refused.

## Findings

- **internalMockk reification: `refused=true` (REIFIED_TYPE_PARAMETER)** when `mockk-dsl-jvm` is derived. So the plan's open question is answered: `internalMockk` is reified.
- **JEP 451 spike:** JDK `openjdk 21.0.10`. Self-attach succeeded; stderr carries only the warning "A Java agent has been loaded dynamically (byte-buddy-agent-1.18.2.jar)". Flag NOT needed; `build.gradle.kts` untouched.
- The headline `mockk<T>()` (reified) and `mockkClass` (vararg not last) are unreachable from Scala; this is why construction uses `MockKDsl.INSTANCE.internalMockkClass`.

## Deviations from Plan (test-harness only)

1. **[Rule 1] MockKDsl stays un-derived on the consumer classpath.** The plan assumed `MockKDsl` was reachable through the headline derivation. It lives in `mockk-dsl-jvm`, a sibling. The consumer calls it as a plain Java-classfile call on the plain `mockk-dsl-jvm` jar; `mockk-dsl-jvm` is derived only in Test 1, as a measurement. Without this, `internalVerify` (DEFAULT_ARGUMENT collision) would not be callable on a derived surface.
2. **[Rule 1] Consumers run inside the derived `MockK.useImpl`**, which installs the `JvmMockKGateway` implementation (what MockK's own sugar does before delegating), because the raw `MockKDsl` call needs a gateway.
3. **[Rule 1] Third test added** driving the headline's derived top-level `every`/`verify` (full-arity `verify` is emitted; only colliding default-omitting overloads are refused), so the headline's own derived surface is exercised, not just its runtime.
4. Refusal-name checks use measured key formats (`MockK.every` source-stem for top-level, `io.mockk.MockKDsl.x` for members), compared directly on `declarationName`, each with a non-empty positive control. `wrongCountFailed=true` is a negative control proving verify can fail.

No engine gap found.

## Foreign dirty files

Tree carried 115 status lines of other sessions' work (cleanup sweep, staged `IO.kt`, staged `AssertThrows.kt` deletion, other phases' untracked dirs). None staged, edited or committed; `git status` was identical before and after apart from this plan's own files.

## Self-Check: PASSED

- FOUND: MockkRealLibraryConsumerProofTest.kt, commit d7eb3151 (1 file), XML tests=3 failures=0 errors=0.
