---
phase: 140-fixture-02b-closing-final-re-grep
plan: 08
subsystem: testing
tags: [plugin-derive-fixtures, fixture-02b, suspend, runtime-contract]
requires:
  - phase: 139-fixture-02b-bulk-migration-wave
    provides: 139-AFTER-plugin.cases baseline, manifest_check.py, parity_diff.py, runner keys
provides:
  - 20 folder fixtures (suspendext 7, suspendoverload 7, suspendresult 6) replacing 17 string-embedded tests of 3 classes
affects: [140-10]
key-files:
  created: [kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/{suspendext,suspendoverload,suspendresult}-*]
  modified: [SuspendExtensionRuntimeRoundTripTest.kt, SuspendOverloadRuntimeRoundTripTest.kt]
  deleted: [SuspendResultRuntimeRoundTripTest.kt]
requirements-completed: []
completed: 2026-11-10
---

# Phase 140 Plan 08: SuspendExtension / SuspendOverload / SuspendResult / RuntimeContractGroundTruth

20 folders replace 13 removed `@Test`s (SuspendResultRuntimeRoundTripTest is now empty and deleted). Two named residues keep a compile site.

## Mapping (old class#name -> folder -> expect)

| Old test | Folder | Expect |
|---|---|---|
| SuspendExt#SC2 did-not-suspend arity-0 | suspendext-sc2-did-not-suspend-arity-0-suspend-extension | success (`true:42`) |
| SuspendExt#SC2 did-not-suspend own params | suspendext-sc2-did-not-suspend-suspend-extension-with-own | success (`true:hello, bob`) |
| SuspendExt#SC2 did-not-suspend context param | suspendext-sc2-did-not-suspend-context-param-receiver-and | success (`true:BOB!`) |
| SuspendExt#SC2 did-suspend primitive | suspendext-sc2-did-suspend-and-resumed-a-primitive | success (`false:42`) |
| SuspendExt#SC2 did-suspend reference | suspendext-sc2-did-suspend-and-resumed-a-reference | success (`false:hi!@kettle-resumer`) |
| SuspendExt#value-class receiver (split) | suspendext-value-class-receiver-the-non-suspend-twin-now-a / -b | success (`6.0`) / compile-error |
| SuspendOverload#edge case (split) | suspendoverload-edge-case-a-non-suspend-twin-taking-an-ordinary | success (`plain-edge\|true:7`) |
| SuspendOverload#SC2 load | suspendoverload-sc2-top-level-load-pair-plain-and-suspend-each | success |
| SuspendOverload#SC2 tally | suspendoverload-sc2-erasure-colliding-tally-pair-dispatches-by | success |
| SuspendOverload#SC2 fetch | suspendoverload-sc2-top-level-fetch-pair-suspend-member | success |
| SuspendOverload#SC2 class get | suspendoverload-sc2-class-member-get-pair | success |
| SuspendOverload#SC2 class describe | suspendoverload-sc2-class-member-describe-pair-suspend-member | success |
| SuspendOverload#SC2 interface | suspendoverload-sc2-interface-pair-dispatched-through-the | success |
| SuspendResult#SC1/SC2/SC3 sync and async (6) | suspendresult-sc{1,2,3}-{sync,async}-* (6 folders) | success |

Counts: manifest rows 29 (migrate 17, split 2 with folders, 10 rows stay in Kotlin incl. the two residues), folders created 20, FAIL->PASS 0, factory cases added 20, Kotlin cases removed 17 (parity: removed=17 added=20 fail_to_pass=0 unexplained=0).

## Residue for the exception list (compile site kept, exact names)

- `SuspendOverloadRuntimeRoundTripTest#SC2 -- consumer call sites target two distinct real host methods` -- asserts the consumer's own output bytecode (call-site `ClassReader` over the scalac output); no runner key. Unchanged Kotlin test, one `ScalaOracle.compile(` (inside `compileConsumer`). Both consumers it compiles also execute in the `suspendoverload-sc2-top-level-load-pair...` and `suspendoverload-sc2-class-member-get-pair` folders.
- `RuntimeContractGroundTruthTest#real scalac compiling against Kettle TASTY emits exactly the frozen contract` -- asserts `ClassFileFacts.referencesFrom(consumerOut)` equals `RuntimeContract.REQUIRED`; consumer-output bytecode, no runner key, a compile-success folder would only duplicate the compile. Unchanged; one `ScalaOracle.compile(`.

## Kept in Kotlin (no compile call)

- `RuntimeContractGroundTruthTest`: the other three tests have no scalac compile (reflection probe / `ClassFileFacts.read`); file otherwise unchanged. Whole class unchanged, no folders (`rtcontract-*` none created).
- `SuspendExtensionRuntimeRoundTripTest#SC1` (ClassReader descriptors of the derivation; no scalac in the original), now without a consumer; still asserts no Kettle warnings and no runtime-backing skips.
- `SuspendExtensionRuntimeRoundTripTest#value-class receiver ...`: trimmed to the facade-member ClassReader assertions (plusOne present, plusOneSuspend absent), no runner key for them (runner-key gap). The warning assertions (singleOrNull, SUSPEND-02, skips empty) moved into the `-a` fixture (`expected.warnings`, `no-runtime-backing-skips`).
- `SuspendOverloadRuntimeRoundTripTest#ground truth`, `#SC1` (TASTY signed names), `#both front-ends` (typed-model comparison, b-style), `#kotlinc rejects ...` (stays-derive-only): unchanged. `#edge case` keeps the descriptor count (2) and TASTY signed-name count (2) plus the clean-measure assertion, now without a compile call (no runner key); its consumer compile+run is the fixture.

## Disclosures

- Literals: all 19 success folders' `expected.check` were written from the original `assertEquals` literals; the measure run matched all of them (no mismatch). The one placeholder (`suspendext-value-class...-b`) was pasted from the real diagnostic: `value plusOneSuspend is not a member of kettle.sample`.
- Stricter than the original: `-b` pins that diagnostic (the original asserted only `!success`); `-a` pins exactly one Kettle warning containing `plusOneSuspend:` and `SUSPEND-02` (original `singleOrNull`, plus no other warning now allowed); edge fixture applies W+S unscoped (original filtered warnings/skips on "edge"; the fixture source has only edge members so the outcome is the same) and the original's `error(...)` branch for a not-clean measure is a single pinned outcome (the clean one).
- Scalac options: `-b` has blank `scalaOptions=` (original `werror = false`); all others keep the runner default `-Werror`, as the originals did.
- Waivers in the manifest (`KEPT-IN-KOTLIN:...,expect:`) for the 4 rows whose original had no scalac compile (SC1, ground truth, SC1 signed names, front-ends) and 5 rtcontract rows; checker: `MANIFEST CHECK OK rows=29 waivers=9`.
- skipKotlinLines: `19,20,21` on the 5 `suspendext-sc2-*` folders (ledgers kt19/kt20/kt21 name those original tests; the kt19-24 files are untouched). The value-class `-a/-b` folders carry none (that original is not in a ledger) and do not use `context(...)` syntax in the fixture. The five SC2 ledger lines in kt19/kt20/kt21 now name deleted tests (stale entries for the closing plan to report; `#SC1` is still a live test and stays valid, the class survives).
- Dead helpers removed after `grep -F`: the jar lazies, `compileConsumer` and `run` in SuspendExtension; `run` and `kettleRuntimeDerivedStdlibJars` in SuspendOverload (its `compileConsumer`, jar lazies and call-site helpers stay for the residue test). The embedded fixture constants stay in the Kotlin tests that inspect them; the folder `.kt` files are copies (a duplicated source, noted as the `suspendext`/`suspendoverload` shared-constant trade-off).
- Scala in folders is brace style (HEAD sources were indentation style).
- Task 1 and Task 2 landed as two commits (as planned). Foreign dirty file in the main tree: `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleTastyPipeline.kt` (not touched). The main HEAD advanced while I worked (208ae36e); landing used a temporary index from worktree blobs.
- Runs: `./gradlew --no-daemon :kettle-compiler-plugin:test --rerun --continue --console=plain --tests <factory + 4 classes>` in the detached worktree. Measure run: 12m14s, one expected PLACEHOLDER failure. Final run: 11m38s (699 s wall), BUILD SUCCESSFUL, 397 PASSED / 0 FAILED, 20/20 of this plan's fixture cases PASSED. No sandbox denials (`rm` worked).
- manifest_check.py `--prefix suspendext,suspendoverload,suspendresult,rtcontract --floor-rev f98cff4b --final` and `--classes`: OK. cases.py + parity_diff.py (`--classes` the four classes): removed=17 added=20 fail_to_pass=0 unexplained=0 (no `--allow-added-class` needed: the Kotlin cases in the surviving classes did not change names).
- `grep -c -F 'ScalaOracle.compile('`: SuspendExtension 0, SuspendOverload 1 (residue), SuspendResult (deleted), RuntimeContract 1 (residue).

## Self-Check: PASSED
