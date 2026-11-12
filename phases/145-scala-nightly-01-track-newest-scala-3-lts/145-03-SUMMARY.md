---
phase: 145-scala-nightly-01-track-newest-scala-3-lts
plan: 03
subsystem: tests
tags: [scala-legs, leg-aware-tests, scala-3.3, scala-3.10]
requires: [145-01]
provides:
  - leg-aware version assertions, goldens and fixtures; kettle-runtime compiling on Scala 3.3.9
  - measured failure triage for 3.3.9 and 3.10.1 with a local re-measurement
key-files:
  modified:
    - kettle-runtime/src/main/scala/dev/kettle/runtime/conversions.scala
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/fixture/TastyDumpFixture.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveFixture.kt
metrics:
  completed: 2026-11-12
---

# Phase 145 Plan 03: Leg-aware tests and measured fixes Summary

Every measured failure on 3.3.9 and every 3.10.1 failure except the dump goldens and one fixture is fixed at its root cause; no ledger entry was needed, so neither the ledger file nor its reader exists. The CI gate did not complete (shared runners lost the jobs); local runs of the same tasks are green on 3.3.9 and 3.9.0.

## Per category decision

| category (measured in 145-MEASUREMENT.md) | n | decision |
|---|---|---|
| HARDCODED-VERSION-ASSERT | 9 / 6 | fixed. Stamp minor derives from `ScalaVersions.parse(ScalaOracle.scalaVersion)`; the three "oracle is the single leg" guards (Scala3Shape, StdlibSymbols, ConsumerJarOracleSmoke) were removed as duplicates of `ScalaOracleSmokeTest`, which now checks the version parses. `Attributes` section only from 3.4 (3.3.8 has no AttributePickler). Bare-.tasty outcomes (TastyGroundTruth, ConsumerJarProof) assert both sides of the 3.8 line. |
| TASTY-READER (15 on 3.10.1) | 15 | fixed by tasty-query 1.10.0 locally (see decision below); not bumped on master. |
| E190 `Discarded non-Unit value of type kotlin.Unit` | 13 | root cause fixed: the Scala lambdas passed to Kotlin `Function1<_, Unit>` params expect scala `Unit`, so `kotlin.Unit.INSTANCE` was a discarded value. 7 consumer fixtures, 2 plugin fixtures and 3 Kotlin-embedded sources now return `()`. Sites whose expected type is kotlin.Unit (SerializationJsonProbes lines 25 and 54, Mockk, Supplier lambdas) were left unchanged, they were not flagged. |
| TastyDump goldens 3.3.9 | 22 | leg-aware goldens: `expected.scala-3.3.check` generated from the real scalac 3.3.9 output of run 43302368249 (the parsed expected text equalled the committed `expected.check` for all 22, so extraction is exact); `TastyDumpFixtureRunner` prefers `expected.scala-<major>.<minor>.check` for `scala` fixtures. A test-method ledger cannot exclude dynamic tests, so no ledger. |
| TastyDump goldens 3.10.1 | 73 | NOT changed. One measured cause in 73 of 73: scalac 3.10 no longer writes the `@SourceFile` annotation into the ASTs section. Decision for the user (see below). |
| other behavioural 3.10.1 | 3 | ConstructorDefaultAcceptanceTest was the tasty-query reader (passes with 1.10.0). RuntimeContractGroundTruthTest and NativeScalaRuntimeShapeTest: scalac 3.10 compiles the last case of an exhaustive enum match without referencing that case's field (BLUE / Blue); the expected member set is leg-aware for 3.10+, verified on 3.10.1. |
| COMPILE-TASK 3.3.9 | 1 | `kettle-runtime/conversions.scala` used `.runtimeChecked` (Scala 3.4+). Rewritten as `(unit: Any) match { case _: kotlin.Unit.type => (); case other => other.asInstanceOf[T] }`, same semantics, `-Werror` clean; kettle-runtime tests (35) pass on 3.3.9 and 3.9.0, ConversionsTest unchanged. A 3.3 consumer needs a runtime jar built by 3.3 (TASTy is forward-incompatible), so this stays a leg-built artefact; whether the published jar must be built with 3.3 is part of 145-04/05 packaging, not decided here. |
| newly surfaced on 3.3.9 (hidden modules) | 3 | the three `extamb-*` fixtures need SIP-54 (3.4+, never backported to 3.3.x, already documented in ExtensionAmbiguityAcceptanceTest). New fixture key `minScalaVersion=3.4` (the Scala analogue of `skipKotlinLines`) excludes them below 3.4; the gate test for the floor still runs everywhere. The other hidden modules (runtime, coroutines-runtime, compiler-plugin, testkit) pass on 3.3.9 locally. |
| INFRA (Mill, 8) | 8 | `COURSIER_REPOSITORIES` added to the measure workflow (branch only). Unverified: no completed CI run. |
| residual on 3.10.1 | 1 | `stdlibcmp-...-facade-statics-are-b`: a direct call to `CollectionsKt.sorted` compiles on scalac 3.10 where the fixture expects "value sorted is not a member". Unanalysed beyond that; stays visible on the non-blocking leg. |

## Decisions needing the user

1. tasty-query 1.10.0: local evidence says bump. On 3.10.1 the 15 reader failures disappear with no emitter-test failure besides the dump goldens; 3.9.0 (emitter, compiler-plugin, testkit, runtime, coroutines-runtime) and 3.3.9 (emitter, runtime, coroutines-runtime, compiler-plugin, testkit) are green with 1.10.0. gradle/libs.versions.toml on master is untouched (DECISIONS.md item 3: report first). The CI three-leg confirmation did not run. The bump itself is the one-line `tastyQuery = "1.10.0"` plus the rationale comment rewrite (drop the "newest matrix leg's oracle" wording).
2. 73 TastyDump goldens on 3-next: a `expected.scala-3.10.check` per fixture would turn the non-blocking leg nearly green (about 25k generated lines) but adds a golden set per future minor; leaving them visible costs nothing. Recommended: leave visible until 3-next is promoted.
3. Kotest 6.2.7 (master bump 16d197cc) is absent from the JetBrains mirror (404) and Maven Central answers 429 to the runner; master CI only passes through its Gradle cache. Any workflow outside the master cache scope fails at resolution.

## Deviations from Plan

- No ledger file or buildSrc reader: no measured failure qualified (plan allows a header-only ledger; an unused reader would be dead code).
- gradle/libs.versions.toml and the measure workflow were changed only on branch `measure-145` (commits c5ddb7c1 tastyQuery, workflow, 3.9.0 control leg, Coursier env, showcase job dropped; 2b29b48b Kotest pinned to 6.2.6 on the branch). `measure-145` was force-updated once to rebase it on master (throwaway branch).
- Gate not met by CI: see 145-03-GATE-EVIDENCE.md (VERDICT: FAIL, infrastructure).

## Known Stubs

None.

## Self-Check: PASSED (files and commits verified; CI gate explicitly not met)
