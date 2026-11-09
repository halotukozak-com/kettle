# Phase 132 gate evidence

Measured 2026-11-09. Single Scala leg 3.9.0 (the roadmap success criteria say "both Scala 3 matrix legs"; the repo has one leg today, so every verdict is single-leg).

## Phase base

`57ad9676` (parent of the phase's first plan commit `eb929de9`).

## Library results

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| `ktor-server-core-jvm:3.6.1` | FULL PASS | 3/3 (front-end health, direct derived `route` call, in-process routing round trip) | top-level extension function (`route`, cross-file top-level merge into `RegexRouting$package`); suspend driver (`testApplication`) reached through a never-derived Kotlin glue fixture | 0 `skipped` + 34 `frontEndDiagnostics` (31 extension properties) + 69 `mapperUnsupported` (25 reified, 24 suspend-with-default, 7 default argument, 6 vararg-not-last/other, 3 type alias, 2 nested class, 1 nested-class type reference, 1 BOUNDS-02 residual); none at a call site | 0 (`route` and `routing` are not refused) | none | the union of `ktor-server-core-jvm`'s and `ktor-server-test-host-jvm`'s resolved siblings (`ktor-http-jvm`, `ktor-utils-jvm`, `ktor-io-jvm`, `ktor-events-jvm`, `ktor-server-test-host-jvm`, `ktor-client-*`, `kotlinx-coroutines-*`, `kotlinx-io-*`, `kotlinx-serialization-core-jvm`, `slf4j-api`, `kotlin-reflect`, `config`, `annotations`; `kotlin-stdlib-2.5.0-Beta2.jar` is the denylisted stdlib) |
| `mockk-jvm:1.14.11` | FULL PASS | 3/3 (front-end health + refusal measurement, `MockKDsl` mock/stub/verify, headline derived `every`/`verify`) | generics (`internalEvery[String]`), lambda-with-receiver DSL (`MockKMatcherScope`/`MockKVerificationScope`), object (`MockKDsl.INSTANCE`) | 0 `skipped` + 56 `frontEndDiagnostics` + 89 `mapperUnsupported` (headline); none at a call site | 0 | none for the exercised call sites; the headline `mockk<T>()` (reified) and `mockkClass` (vararg not last) are unreachable and construction goes through `MockKDsl.internalMockkClass` (category 2 on the unreachable entry points, never called) | `mockk-dsl-jvm` (plain classfile calls; derived only in one test as a measurement), `mockk-core-jvm`, `mockk-agent-jvm`, `mockk-agent-api-jvm`, `byte-buddy`, `byte-buddy-agent`, `objenesis`, `kotlin-reflect`, `kotlinx-coroutines-core-jvm`, `annotations` |
| `clikt-jvm:5.1.0` (headline `clikt-mordant-jvm.jar`) | FULL PASS | 2/2 (front-end health, `CliktCommand` subclass parses a real argv) | class extension from Scala (abstract-class subclass with `run` override), delegated-property DSL driven through `provideDelegate`/`getValue` | 0 `skipped` + 7 `frontEndDiagnostics` (all `terminal`/`theme` extension properties in the Mordant context files) + 3 `mapperUnsupported` (`CliktTesting.test`, `PromptOptions.prompt`, `SuspendingCliktCommand.test`); none at a call site | 0 | none | `clikt-jvm.jar` (clikt-core, which holds `argument()`, `option()`, `parse()` as plain Java statics), `colormath-jvm`, `mordant-jvm`, `mordant-jvm-ffm-jvm`, `mordant-jvm-graal-ffi-jvm`, `mordant-jvm-jna-jvm`, `mordant-omnibus-jvm`, `jna`, `annotations` |
| `arrow-fx-coroutines-jvm:2.3.0` | PARTIAL | 4/4 tests green; the `parZip` assertion passes only through the plain Java `ParZipKt`, because the derived Scala `parZip` is refused | sealed-shaped hierarchy (`ExitCase`), companion/object factory, suspend class member (`CountDownLatch.await`) through `Future.fromSuspend`, multi-branch suspend via the Java static | 0 `skipped` + 9 `frontEndDiagnostics` (`errorOrNull` extension property, four annotation classes) + 44 `mapperUnsupported` | 1: `ParZip.parZip` (all 8 overloads) | `ParZip.parZip`: 2 (suspend function with a default-valued parameter, SUSPEND-02); also refused outside the call path: `NonEmptyList` value-class users (FUTURE-05) and generic type aliases needing a type lambda | `arrow-core-jvm`, `arrow-annotations-jvm`, `arrow-atomic-jvm`, `arrow-autoclose-jvm`, `arrow-exception-utils-jvm`, `kotlinx-coroutines-core-jvm`, `annotations` (plus `kotlin-stdlib-derived.jar` and `kettle-runtime` at run time) |

KTOR-SERVER-CORE-VERDICT: FULL PASS

MOCKK-VERDICT: FULL PASS

CLIKT-VERDICT: FULL PASS

ARROW-FX-COROUTINES-VERDICT: PARTIAL

Per-class XML (final gate run, `kettle-testkit/build/test-results/test/TEST-*.xml`): Ktor 3 tests, MockK 3, clikt 2, arrow-fx-coroutines 4, collision 1; all `skipped="0" failures="0" errors="0"`.

## Findings carried into docs/FEATURE_PARITY.md

No new engine defect was found; every refusal below is an already-tracked limit, disclosed as a Known gap with measured counts (four bullets, one per library).

- Ktor: reified and vararg-not-last overloads refused (category 2, not at a call site); `route`/`routing` work. Same family as the existing reified-generics and suspend-with-default entries.
- MockK: headline `mockk<T>()` and `mockkClass` unreachable from Scala; construction via `internalMockkClass` (category 2 on never-called entry points). The only existing limit hit is the default-argument collision.
- clikt: the delegated-property sugar has no Scala spelling, so the consumer calls `provideDelegate`/`getValue`; the extension-property diagnostics are the existing receiver-type refusal. Not an engine defect.
- arrow-fx-coroutines: every `parZip` overload refused (category 2, SUSPEND-02), at a call site, so the verdict is PARTIAL; reached through the plain Java `ParZipKt`. The accumulate/`fixedRate`/`executor` refusals mention `NonEmptyList` (FUTURE-05) and two generic type aliases need a type lambda.

## MockK internalMockk reification

Measured: `io.mockk.MockKDsl.internalMockk` IS refused (`refused=true`, REIFIED_TYPE_PARAMETER) when `mockk-dsl-jvm` is derived. A measurement, not a defect: `internalMockkClass` (explicit `KClass`) and `internalEvery` are not refused and carry the smoke test.

## JEP 451

JDK `openjdk 21.0.10`. Byte Buddy self-attach succeeded; the only output is the "A Java agent has been loaded dynamically" warning. The `-XX:+EnableDynamicAgentLoading` flag was NOT needed and was not added.

## Cross-library collision check

Test: `Wave1CollisionTest` (JUnit XML `tests="1" skipped="0" failures="0" errors="0"`, `BUILD SUCCESSFUL`). The combined `-Werror` Scala consumer compiled against the four derived jars plus the de-duplicated union of siblings plus the never-derived Ktor glue fixture, `kettle-runtime` and `kotlin-stdlib-derived.jar`, with no `Toplevel definition` message.

WAVE1-DUPLICATE-ENTRIES: []
WAVE1-SHARED-FACADE-PACKAGES: []
WAVE1-COMBINED-E2E: admin|hello, kettle||stubbed-value|verifyFailed=false|wrongCountFailed=true||kettle|hi|smoke||ExitCase$Completed$,Cancelled,Failure,Failure|Cancelled(exception=java.util.concurrent.CancellationException: c)|2,1,0

One printed observation, not a finding: sibling versions differ across the four probes (`kotlinx-coroutines-core-jvm` 1.10.2 on the MockK probe vs 1.11.0 on Ktor and arrow-fx-coroutines; `kotlin-reflect` 2.2.21 vs 2.3.21; `kotlinx-io-core-jvm` 0.9.1 here vs 0.9.2 in the other wave). The union keeps the highest of each, and the combined run executes all four libraries' calls on that union without a runtime failure, so the choice did not matter for the calls made.

COLLISION-CHECK: ZERO COLLISION

## Harness note: vacuous declarationName check

The shared gate template's `declarationNameOf(it.render())` comparison on `mapperUnsupported` is vacuous (the rendered text begins with the declaration kind, e.g. `function`). Checked in all four proof tests of this phase: none declares or calls `declarationNameOf`; every `mapperUnsupported` check compares `it.declarationName.toString()` against the measured source-stem or `io.mockk.MockKDsl.x` name, each with a non-empty positive control (Ktor `RoutingBuilder.*`, MockK `MockK.verify`/`internalVerify`/`internalMockk`, clikt `CliktTesting.test`, arrow `ParZip.parZip`). So the vacuous pattern is absent from this phase.

## Module gate

Command: `./gradlew :kettle-testkit:test --rerun --console=plain` in a detached worktree at master `fc36658c` plus the new collision test file.

BUILD FAILED in 19m 51s

XML totals (all 83 `kettle-testkit/build/test-results/test/TEST-*.xml`): 407 tests, 1 skipped, 10 failures, 0 errors. None of the 10 failures is in a class this phase added; all four proof-test classes and the collision test are green.

| Test | Reproduces on phase base `57ad9676`? | Classification |
|---|---|---|
| `NativeScalaRuntimeShapeTest` > a consumer of a native case class and enum reaches for exactly the frozen member set | yes | pre-existing |
| `NativeScalaRuntimeShapeTest` > the native consumer executes and returns a real value | yes | pre-existing |
| `ActualTypeAliasConsumerProofTest` > a real Scala 3 consumer compiles -Werror ... | yes | pre-existing |
| `MonomorphicActualTypeAliasConsumerProofTest` > a real Scala 3 consumer names both monomorphic aliases ... | yes | pre-existing |
| `AllLibrariesCollisionTest` > all nine derivable sweep libraries ... | yes | pre-existing |
| `CollectionsLoggingHtmlKoinCollisionTest` > the four derived jars ... | yes | pre-existing |
| `CoroutinesDatetimeCollisionTest` > the two wave-3 derived jars ... | yes | pre-existing |
| `JsonReflectiveLibrariesCollisionTest` > the four derived jars ... | yes | pre-existing |
| `KotlinLoggingRealLibraryConsumerProofTest` > setting KotlinLoggingConfiguration's derived var property ... | yes | pre-existing |
| `KotlinxSerializationJsonRealLibraryConsumerProofTest` > JsonObject's Map-style element access ... | yes | pre-existing |

Base reproduction: own detached worktree at `57ad9676` (this phase's own pre-phase commit), the nine classes holding the ten failures run with `--rerun` (`20 tests completed, 10 failed`, `BUILD FAILED in 5m 15s`). The same 10 tests FAILED and the other 10 methods of those classes PASSED. The first 160 characters of every failure message are identical between base and gate run (compared programmatically from the JUnit XML), including the Scala error code: nine of the ten fail with `[E018] Syntax Error` (the two `NativeScalaRuntimeShapeTest` tests as `Consumer.scala fixture compilation failed: [E018] Syntax Error`), and `KotlinLoggingRealLibraryConsumerProofTest` fails with `[E045] Cyclic Error` on both. These are defects in older tests' Scala sources (or their fixtures) that predate this phase. Not attributed to, and not fixed by, this phase.

## Zero engine fix

For each phase commit (`eb929de9`, `48957528`, `d7eb3151`, `7970369e`, `4bdcf530`, `0f9651ce`, `9d798c1d`), `git show --stat --format= <sha> -- '*/src/main/*'` is empty. `eb929de9` is the only commit touching a `*.gradle.kts` file (`kettle-testkit/build.gradle.kts`, +30 lines): it adds the `ktorGlueFixture` source set that builds the never-derived test glue, which is test-harness wiring, not engine code. No other build script changed.

## Carry-forward

- No `docs/` page other than `FEATURE_PARITY.md` needed a change.
- The roadmap success criteria say "both Scala 3 matrix legs"; the repo has a single Scala leg (3.9.0) today, so every verdict is single-leg.
- The 10 pre-existing failures belong to older classes and are not attributed to, nor fixed by, this phase.

PHASE132-GATE: PASS (disclosed: 10 pre-existing kettle-testkit failures reproduced on this phase's own base `57ad9676` with identical error text; arrow-fx-coroutines verdict is PARTIAL with a disclosed gap)
