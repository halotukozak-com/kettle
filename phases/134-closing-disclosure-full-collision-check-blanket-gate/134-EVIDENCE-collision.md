# 134-02 Evidence: eight-library collision check and non-vacuous kotlinx-io gate

All verdicts: Scala 3.9.0, single leg. Measured in a detached worktree at `664e2eea` plus the plan's test files.

## COLLISION-CHECK: ZERO COLLISION (8 libraries, Scala 3.9.0 single leg)

Test: `dev.kettle.testkit.consumer.Community2AllEightCollisionTest` (1 test, 0 failures, 0 errors, 0 skipped).
Source of truth: `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.Community2AllEightCollisionTest.xml`.
Test wall time: 33.4 s on the first (measurement) run, 20.5 s on the final run; the Gradle invocation including
compilation took 3m03s on the first run.

Derived headline jars (real `DerivedJarAssembler`): ktor-server-core-jvm-3.6.1, mockk-jvm-1.14.11, clikt-mordant-jvm,
arrow-fx-coroutines-jvm-2.3.0, kotest-assertions-core-jvm-6.2.6, okio-jvm-3.18.2, runtime-jvm-2.4.1 (SQLDelight),
kotlinx-io-core-jvm-0.9.2.

```
COMMUNITY2-DUPLICATE-ENTRIES: []
COMMUNITY2-SHARED-FACADE-PACKAGES: []
COMMUNITY2-DERIVED-VS-SIBLING-DUPLICATES: []
combined compile result.success=true   (-Werror, compiler output empty, no "Toplevel definition")
COMMUNITY2-COMBINED-E2E: admin|hello, kettle||stubbed-value|verifyFailed=false|wrongCountFailed=true||kettle|hi|smoke||ExitCase$Completed$,Cancelled,Failure,Failure|Cancelled(exception=java.util.concurrent.CancellationException: c)|2,1,0||alpha,alpha|5,hello|Hearts,Spades|65,true
```

The E2E string equals the wave-1 string, `||`, then the wave-2 string.

## Sibling-union hazard (kotlinx-io 0.9.1 vs 0.9.2)

`COMMUNITY2-UNION-SIBLINGS-UNFILTERED` contained `kotlinx-io-core-jvm-0.9.1.jar` (Ktor's plain sibling), beside the
derived 0.9.2 headline. `COMMUNITY2-UNION-SIBLINGS` (headline artifact keys removed) no longer contains it; it keeps
`kotlinx-io-bytestring-jvm-0.9.2.jar`. The derived-vs-sibling duplicate set is empty on the filtered classpath.

## Wave-test regression

`Wave1CollisionTest` 1/1 and `KotestOkioSqldelightKotlinxIoCollisionTest` 1/1 green, both untouched (together with the
new test and the kotlinx-io proof test: `BUILD SUCCESSFUL in 1m 9s`).

## kotlinx-io mapperUnsupported gate

`KotlinxIoCoreRealLibraryConsumerProofTest`: 4/4 green (XML `tests="4" failures="0"`). The gate now asserts on the
dotted `declarationName`, gates `kotlinx.io.Buffer` / `kotlinx.io.Utf8Kt` per owner, and has a positive control
that the mapper set equals `{kotlinx.io.Sink, kotlinx.io.Source, kotlinx.io.files.FileSystem}` (the three measured
sealed-hierarchy refusals). `d.skipped` is gated per owner (`kotlinx/io/Buffer`, `kotlinx/io/Utf8Kt`) as well as per member.

Negative control (temporary, reverted): adding `kotlinx.io.Sink` to the forbidden owners failed the test with
`an unsupported entry names 'kotlinx.io.Sink': [kotlinx.io.Sink, kotlinx.io.Source, kotlinx.io.files.FileSystem]
==> expected: <true> but was: <false>` (BUILD FAILED, 1 failing test of 4); after the revert the final file lists only
Buffer and Utf8Kt and is 4/4 green.

## Older proof tests carrying the same vacuous pattern (recorded, not swept)

`mapperUnsupportedText.none { declarationNameOf(it) ... }` (the first token of `render()` is the declaration kind, not
an owner) is present in:

1. AtomicfuRealLibraryConsumerProofTest
2. ExposedCoreRealLibraryConsumerProofTest
3. KotlinLoggingRealLibraryConsumerProofTest
4. KotlinxCollectionsImmutableRealLibraryConsumerProofTest
5. KotlinxHtmlRealLibraryConsumerProofTest
6. KotlinxSerializationJsonRealLibraryConsumerProofTest
7. KtorClientCoreRealLibraryConsumerProofTest
8. SerializationCoreRealLibraryConsumerProofTest
