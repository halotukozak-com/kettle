---
phase: 140-fixture-02b-closing-final-re-grep
plan: 01
subsystem: testing
tags: [plugin-derive-fixtures, fixture-02b, extension-functions, context-parameters]
requires:
  - phase: 139
    provides: 139-AFTER-plugin.cases baseline, manifest_check.py, parity_diff.py, runner keys
provides:
  - 22 folder fixtures replacing string-embedded Kotlin+Scala tests of 4 classes
affects: [140-10]
key-files:
  created: [kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/ext-*, extamb-*, extrt-*, ctxparam-*]
  modified: [ExtensionAcceptanceTest.kt, ExtensionAmbiguityAcceptanceTest.kt]
  deleted: [ExtensionRuntimeRoundTripTest.kt, ContextParameterAcceptanceTest.kt]
requirements-completed: []
duration: about 45 min (three 9-11 min class-restricted Gradle runs)
completed: 2026-11-10
---

# Phase 140 Plan 01: Extension / ExtensionAmbiguity / ExtensionRuntimeRoundTrip / ContextParameter migration

22 folder fixtures replace 21 migrated `@Test`s; every a-verdict `ScalaOracle.compile(` site of the four classes is gone, with no residue.

## Mapping (old class#name -> folder -> expect)

| Old test | Folder | Expect |
|---|---|---|
| ExtensionAcceptanceTest#a Scala 3 consumer calls the Kotlin extension function with dot-syntax | ext-a-scala-3-consumer-calls-the-kotlin-extension | compile-success |
| ExtensionAcceptanceTest#...extension function that has its own parameter | ext-a-scala-3-consumer-calls-an-extension-function | compile-success |
| ExtensionAcceptanceTest#...top-level function is NOT dot-callable | ext-a-plain-non-extension-kotlin-top-level-function | compile-error (`plainDouble`) |
| ExtensionAcceptanceTest#...still callable the ordinary way | ext-a-plain-non-extension-kotlin-top-level-function-2 | compile-success |
| ExtensionAcceptanceTest#...declared inside a Kotlin object | ext-an-extension-function-declared-inside-a-kotlin | compile-success |
| ExtensionAcceptanceTest#...declared inside a Kotlin class body (split) | ext-an-extension-function-declared-inside-a-kotlin-2 | compile-success |
| ExtensionAmbiguityAcceptanceTest#...from different files | extamb-two-same-named-extensions-from-different-files | compile-success (+blank output) |
| ExtensionAmbiguityAcceptanceTest#...in different Kotlin objects | extamb-two-same-named-extensions-in-different-kotlin | compile-success |
| ExtensionAmbiguityAcceptanceTest#the receiver type genuinely discriminates | extamb-the-receiver-type-genuinely-discriminates-so | compile-error (`Required: String`) |
| ExtensionRuntimeRoundTripTest (5 tests) | extrt-a-scala-3-consumer-executes-a-kotlin-top-level, ...-a-kotlin-extension, ...-an-extension, ...-a-method-on-a, extrt-a-negative-control-proves-the-result-comes-from | success x4 (`hi world`, `42`, `a-b`, `solo`), compile-error |
| ContextParameterAcceptanceTest (8 tests) | ctxparam-the-fixture-compiles-through-the-real-kettle (compile-success), ctxparam-a-top-level-context-parameter-function-executes, ...the-same-context-parameter-function-executes, ...a-function-with-two-context-parameters-executes, ...a-kotlin-class-member-context-parameter, ...a-zero-own-parameter-contextual-function, ...a-contextual-extension-function-the-context (success), ctxparam-a-negative-control-removing-the-given-from (compile-error) | see row |

Counts: manifest rows 26 (migrate 21, split 1, stays-derive-only 4), folders created 22, FAIL->PASS 0, factory cases added 22, removed Kotlin cases 21.

Kept in Kotlin (not migrated): ExtensionAcceptanceTest derive-only test, ExtensionAcceptanceTest ExtKt-facade source-text test, the class-body test (TastyInspector `combined` member, no compile call left), ExtensionAmbiguityAcceptanceTest derive-only test and the SIP-54 version-arithmetic test. Runner-key gaps: none. Residue (compile site kept): none.

## Disclosures

- Literals: all `success` expected.check values were measured from the real `actual:` line and equal the original assertEquals literals (`hi world`, `42`, `a-b`, `solo`, `LOG:greeting bob|hello bob` x2, `LOG:X|hi bob`, `LOG:h7|id-7`, `LOG:bare|bare`, `LOG:d|box:5`). No mismatch.
- Stricter than original: extamb receiver-discriminates (original asserted only failure; now pins `Required: String`); extrt negative control (original asserted a weak `greet`/`found`/`Int` disjunction; now `Required: String`); ctxparam negative control (original: `Logger` in output; now `No given instance of type kettle.sample.Logger was found`). No dual-outcome original needed pinning beyond these.
- Waivers: ctxparam first test `REREAD-NOT-IN-ORIGINAL:expect` (original only derived the Kotlin fixture and never ran or compiled a consumer; the folder adds a compile-only consumer, so it is compile-success, not success). ExtensionAcceptance class-body split `KEPT-IN-KOTLIN:insp`.
- Scalac options: negative folders and extamb/extrt/ctxparam negatives use blank `scalaOptions=` (original `ScalaOracle.compile` default). The extamb "different files" original's `assertFalse("Ambiguous" in output)` is implied by `expectConsumerOutputBlank=true`.
- The `assumeTrue(currentScalaHasSip54())` gate is always true on the single Scala leg, so dropped from the folders; the dead `SIP54_SKIP_REASON` constant and the `consumerResult*`/`compile`/`run`/`kotlinStdlibJar` helpers were removed after grep -F proved no user.
- skipKotlinLines: all eight ctxparam folders carry `skipKotlinLines=19,20,21` (kt19, kt20, kt21 name the whole ContextParameterAcceptanceTest class). Ledger files untouched; ContextParameterAcceptanceTest no longer exists as a class (file deleted, no Kotlin test survives), so its three ledger entries are stale for the closing plan (140-10) to report. ExtensionRuntimeRoundTripTest was not itself a ledger entry (only named in the prose of an ExtensionReceiverIrProbeTest entry); its file is also deleted.
- Foreign dirty files in the main tree at start: none (git status clean).
- ExtensionRuntimeRoundTripTest.kt and ContextParameterAcceptanceTest.kt were deleted whole (all tests migrated).

## Deviations

1. Execution: one measure run plus one final class-restricted run served both task commits (each Gradle run is about 10 min because PluginDeriveFixtureFactoryTest runs the whole fixture set); both commits were landed from that single validated worktree state.
2. Fixture source for ctxparam "compiles" folder: a minimal consumer was added (compile-success) because a folder needs a Scala consumer.

## Commands

- `bash gen/run.sh $WT dev.kettle.plugin.fixture.PluginDeriveFixtureFactoryTest` (measure run, about 10m39s, 13 expected PLACEHOLDER failures)
- `bash gen/run.sh $WT PluginDeriveFixtureFactoryTest ExtensionAcceptanceTest ExtensionAmbiguityAcceptanceTest` (final, about 8m52s): 288/288 pass, 22/22 of this plan's fixture cases pass
- `manifest_check.py ... --prefix ext,extamb,extrt,ctxparam --final --floor-rev <seed>`: MANIFEST CHECK OK rows=26 waivers=2
- `cases.py | sort`, `parity_diff.py --before 139-AFTER-plugin.cases`: removed=21 added=22 fail_to_pass=0 unexplained=0
