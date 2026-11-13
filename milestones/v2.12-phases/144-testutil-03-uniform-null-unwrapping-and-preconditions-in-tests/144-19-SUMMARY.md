---
phase: 144-testutil-03-uniform-null-unwrapping-and-preconditions-in-tests
plan: 19
subsystem: testing
tags: [kotest, shouldNotBeNull, closing-verification]
requirements: [TESTUTIL-03]
key-files:
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ir/DeepIrNestingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilationMatchersTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/DeepNestedClassExtractionTest.kt
    - kettle-model/src/testFixtures/kotlin/dev/kettle/model/testing/KModuleLookupMatchers.kt
    - kettle-testkit/src/testFixtures/kotlin/dev/kettle/testkit/testing/AnnotationNodeMatchers.kt
    - kettle-util/src/testFixtures/kotlin/dev/kettle/util/JarEntryBytesMatchers.kt
duration: n/a
completed: 2026-11-12
---

# Phase 144 Plan 19: Closing verification and straggler migration Summary

Migrated the nine remaining `!!`/`checkNotNull`/`requireNotNull` sites in six files no batch listed, proved zero unexplained sites repo-wide, and ran full-module parity for the six light modules.

## What changed

Both worktrees were cut from master 43aee1db. Manual per-site edits (no script), all `shouldNotBeNull()`:

| File | Sites | Rewrite |
|------|-------|---------|
| `DeepIrNestingTest.kt` | 2 `checkNotNull` | `x.shouldNotBeNull()` (value used) |
| `KettleCompilationMatchersTest.kt` | 1 `message!!` | `failure.message.shouldNotBeNull() shouldStartWith ...` |
| `DeepNestedClassExtractionTest.kt` (metadata-frontend) | 1 `requireNotNull` | `extractClass(...).shouldNotBeNull()` |
| `KModuleLookupMatchers.kt` | 2 `checkNotNull` after the matcher already asserted | `findClass(..).shouldNotBeNull()` / `findFunction(..).shouldNotBeNull()` |
| `AnnotationNodeMatchers.kt` | 2 `checkNotNull` after the matcher already asserted | `.shouldNotBeNull()` |
| `JarEntryBytesMatchers.kt` | 1 `checkNotNull` | `it.getBytes(name).shouldNotBeNull()` |

The last three files are matcher sources added by plan 144-02 and Phase 150 after the batch lists were generated; `AstDecoder.kt` was handled by 144-07, the other three drift files are the first three rows.
The six unlisted files are exactly what `check-lists.py` printed as UNLISTED at the start; after the edits none remains. No keep rows added (`144-19-keep.tsv` header only).

## Evidence

- BEFORE tree for the light-module runs: master with the 17 Phase 144 source commits reverted by path-limited reverse patches (`git diff C^ C -- '*/src/*' | git apply -R`, newest first); a plain `git revert` conflicts on `144-03-SUMMARY.md` (created in cc75ca50, edited in the later docs commit). Reverted commits: 43aee1db 02b90c44 652bed47 605e17e9 cc75ca50 2aba94f9 9b7016cc f221d3ef f7cbaeb2 f1d13404 81c27636 e46540b8 6767c701 a43c846e a8a3b946 fa96ac1f 9c48ea1b.
- Compile of every module's test and testFixtures sources (offline, force36 init script, `--rerun-tasks --no-build-cache`): `e:` 0 before and after; `w:` multiset after = before minus one line (an unnecessary `!!` warning in `SuspendRuntimeBackingTest.kt` is gone).
- Class-scoped: kettle-compiler-plugin 4 tests / 0 failures before and after, compare exit 0; kettle-testkit `AnnotationNodeMatchersTest` 8 / 0 before and after, compare exit 0 (extra evidence, the fixture is consumed there).
- Full light modules, consumer-cache cleared before each tree, trees sequential: util 16 -> 20 (4 added PASS cases of `JarEntryBytesMatchersTest`, added by 144-02), model 229 -> 237 (8 added PASS cases of `KModuleLookupMatchersTest`, added by 144-02), mapper 453, metadata-frontend 163, consumer-support 40, consumer 45; all 0 failures and 0 skipped; every compare exits 0 (util and model with `--allow-added-class` for the named added classes, mapper, metadata-frontend, consumer-support, consumer without).

## Residual

`residual.py --all-tests --assume-count` with all ledgers: `ASSUME 8`, `UNEXPLAINED 0`. Plain per-construct greps are in `144-VERIFICATION.md` (every match explained). No production source changed in Phase 144; PROD and FIXT census equal `144-prod-ledger.tsv`.

## Kept sites

19 EXCEPTION-TYPE rows (18 `PluginDeriveFixture.kt`, 1 `BspProbeSupport.kt:177`), unchanged from `144-keep-ledger.tsv`.

## Ledgers

Type ledger: 0 comparison sites in this plan; no mismatched-type site. Boolean fallback: none. Name clashes: none in the six files. Smart-cast rebinds: none (`child.shouldNotBeNull()` result used directly). Production-source sites seen: unchanged.

## Batch misses

None: `residual.py` found no leftover in a file a batch owned.

## Deferred: foreign-dirty

None (every batch SUMMARY says None; the main tree was clean for all plan paths).

## Deferred / open decisions

- 17 testkit-main assertion rows in `144-prod-ledger.tsv` (`produkcyjny helper testkit-main, poza zakresem wg CONTEXT`): OPEN DECISION for the user, rewrite in a later phase or keep.
- 19 EXCEPTION-TYPE keeps stay.

## Deviations

- Production-footprint expectation: the plan expected one new `kettle-testkit/src/main` matcher file; 144-02 put all matchers into `testFixtures`, so the Phase 144 `src/main` footprint is 0 files.
- Reverted tree built by reverse patches instead of `git revert` (reason above).
- The plan statement "Phase 144 adds no test class" is false for 144-02 (two matcher test classes), handled with `--allow-added-class`.
- During setup a `git clean -n` dry run was executed once in my own fresh before worktree (no deletions); not repeated.

## Unverified

Heavy modules (tasty-emitter, compiler-plugin full, testkit full, gradle-plugin) are left to CI: `./gradlew :<module>:test --console=plain --continue`. kettle-gradle-plugin tests fail locally (Maven Central HTTP 429, offline launchers): baselines 40/58 (144-03) and 43/55 (144-04) failures are identical before and after. IDE inspections and the rendering of new `withClue` texts on a real failure were not checked.

## Self-Check: PASSED
