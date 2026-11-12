# Phase 151 Plan 42: Testkit expectation updates Summary

Six of the 13 Phase 151-induced kettle-testkit failures are fixed by updating their expectations to the new behaviour (5 Sqldelight, 1 Vararg); the 7 VersionSkew cases are REPORTED, not pinned, because the new behaviour is a spurious diagnostic introduced by plan 15.

## Measured at master 189744ef (offline, three classes, force36 init script)

18 tests, 13 failures. After: 18 tests, 7 failures. No `@Test` added, removed or disabled; no production file touched.

| Class | Tests before / after | Failures before / after |
|-------|----------------------|-------------------------|
| SqldelightRuntimeRealLibraryConsumerProofTest | 7 / 7 | 5 / 0 |
| VarargFixtureTest | 3 / 3 | 1 / 0 |
| VersionSkewConsumerProofTest | 8 / 8 | 7 / 7 (REPORT) |

## Evidence table

| # | Test | Old expectation | New observed behaviour | Causing plan | Verdict |
|---|------|-----------------|------------------------|--------------|---------|
| 1 | Sqldelight: the real jar derives and none of the smoke call sites is skipped or refused | `mapperUnsupported` contains `Value`, `SqlDriver.addListener`, `SqlDriver.removeListener` | only `Value` is refused (`Collection should contain all of [...] but was missing [addListener, removeListener]`); no smoke call site is skipped or refused | 16 | FIX |
| 2 | Sqldelight: a Scala Query of String subclass runs executeAsOne ... | stub compiles with `notifyListeners(String*)` | `[E231]` stub needs to be abstract: `notifyListeners(Array[String])` is not implemented by the `Seq[String]` override | 16 | FIX (stub only; the `QueryResult.$init$` NoSuchMethodError assertion is unchanged and still passes) |
| 3 | Sqldelight: a Scala SqlDriver stub's currentTransaction and inherited close dispatch | same stub | same `[E231]` | 16 | FIX (stub only; assertions unchanged) |
| 4 | Sqldelight: the real vararg notifyListeners compiles but neither its override nor its call reaches the Java varargs method | override parameter type `scala.collection.immutable.Seq`; call fails with `NoSuchMethodError ...notifyListeners(scala.collection.immutable.Seq)` | `[E007]` `Found: (String, String) Required: Array[String]`: the trait now declares `Array[String]` | 16 | FIX (renamed; now asserts the override parameter type is `[Ljava.lang.String;` and that `notifyListeners(Array("a","b"))` runs and records `a,b`) |
| 5 | Sqldelight: SqlDriver addListener is not callable ... non-last vararg refused | `mapperUnsupported` has `addListener`; compile fails with `value addListener is not a member of SqlDriver` | `addListener` is no longer refused (no element matched the predicate) and is callable with `Array[String]` | 16 | FIX (renamed; asserts addListener is not in `mapperUnsupported`, the probe compiles `-Werror`, and `addListener(Array("k1","k2"), null)` through a Scala `SqlDriver` stub runs and records `k1,k2`) |
| 6 | VarargFixtureTest: a Scala T-star call against the vararg fixture compiles and executes | `leadingVararg` in `mapperUnsupported` (`expected leadingVararg to stay refused ...; mapperUnsupported was: []`) | derives; facade method `leadingVararg([Ljava/lang/String;I)I` | 16 | FIX (asserts `leadingVararg` is absent from skips and refusals via the `concerning` list, the facade descriptor `([Ljava/lang/String;I)I`, and a Scala probe `leadingVararg(Array("a","b"), 5)` compiles `-Werror` and returns 7) |
| 7-13 | VersionSkewConsumerProofTest kt24, kt21, kt20, kt19 (consumed-or-skipped) and kt21, kt20, kt19 (`-Ycheck:all`) | new skew constructs are never skipped, diagnosed or refused | skipped diagnostic `kettle: expected kettle/skew/Meters.equals-impl(Ljava/lang/Object;)Z, but that host declares no such member (the real operator method genuinely does not exist); skipped` | 15 | REPORT |

The two stub-only rows (2, 3) keep every assertion; only the stub source changed (`notifyListeners`, `addListener`, `removeListener` now override the `Array[String]` members). The strength of row 1 grew: `SqlDriver.addListener` and `SqlDriver.removeListener` joined the forbidden-declaration list.

## REPORT: Meters.equals-impl (rows 7-13), owner plan 15

Bisected: VersionSkewConsumerProofTest passes (8 of 8, `runtime-backing skips: []`) at 12c9a4e9, the parent of the plan-15 commit 55df2f7d, and fails at master. The skipped entry comes from `OperatorAliasRuntimeBacking.verify`, i.e. plan 15's operator-alias builder now emits an instance forwarder for the value class `Meters` that targets `kettle/skew/Meters.equals-impl(Ljava/lang/Object;)Z`. The real host (javap, kt24 fixture jar) has `public static boolean equals-impl(int, java.lang.Object)` and `equals-impl0(int, int)`; the instance `equals(Object)` exists under its bare name. The forwarder descriptor is therefore wrong, the entry is noise about a compiler-synthesised helper that is not a user declaration, and the "never skipped" contract of the test is violated. This is a bug in the new behaviour, not intended behaviour, so no expectation was changed; the 7 cases stay failing. A follow-up lift/fix plan is needed (value-class members whose `jvmMethodName` ends in `-impl` must not enter the encoded-name or alias path in `buildOperatorAlias`). Whether the skip is harmless at runtime was not measured because the test fails before the consumer is compiled.

## Still failing after this lands

VersionSkewConsumerProofTest, 7 cases (rows 7-13), owner: plan 15 follow-up.

## CI-PENDING

Everything here ran locally offline on Scala 3.9.0 with the cached consumer jars; no CI run was available. The Sqldelight and VersionSkew proofs derive real jars, so the CI run on both Scala legs is the final confirmation.

## Deviations from Plan

- The plan's Task 1 and Task 2 commits are one commit (orchestrator requirement: single commit including the SUMMARY); RED/GREEN does not apply to expectation edits.
- `kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt` still carries a KDoc line saying `leadingVararg` must be refused; it is outside this plan's file list and was left unchanged (stale comment, harmless).

## Self-Check

- git diff base..HEAD for `*/src/main/*`: empty.
- Per-class before/after parity measured in a separate base worktree of the same master commit; verdicts come from the BUILD lines and the JUnit XML only.
