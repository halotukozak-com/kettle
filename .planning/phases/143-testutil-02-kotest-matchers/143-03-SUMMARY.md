---
phase: 143-testutil-02-kotest-matchers
plan: 03
status: complete
requirements: [TESTUTIL-02]
---

# 143-03 kettle-metadata-frontend: assertTrue/assertFalse to Kotest matchers

## Result

86 of the module's 118 `assertTrue`/`assertFalse` calls, in 17 test files, are now Kotest matchers
(`shouldBeTrue`/`shouldBeFalse`, `shouldBeEmpty`/`shouldNotBeEmpty`, `shouldContain`/`shouldNotContain`,
`shouldExist`, `shouldBeInstanceOf` (value-returning where a later cast was needed), `shouldNotBeNull`, `shouldBe`,
`shouldNotBe`, `shouldBeGreaterThan(OrEqual)`). A hand-written message was kept as `withClue` only where it said
more than the matcher prints (why / which fixture); messages that only restated values were dropped. Redundant `!!`
and `as` after a smart-cast matcher were removed. Edits were made by hand per site, no scripted rewrite of assertions
(a small script only inserted/sorted imports and applied the per-site replacements I wrote out).
`kettle-metadata-frontend/build.gradle.kts` gained `testImplementation(libs.kotest.assertions.core)`.

## Parity

`python3 -I 143-tools/test-counts.py compare` on `:kettle-metadata-frontend:cleanTest :kettle-metadata-frontend:test`:
before `tests=152 failures=0 errors=0 skipped=0`, after `tests=152 failures=0 errors=0 skipped=0`
(allowed additions: 0), exit 0. Artifacts: `143-baselines/kettle-metadata-frontend.{before,after}.{totals,cases}`.

`compileTestKotlin`: zero `e:` lines. One `w:` (`Unused return value of 'KClassDecl'` at
`PermittedSubclassesExtractionTest.kt` inside an `assertThrows` block this plan did not touch); the before-compile log
was a cached run and printed none, so it is recorded here as unchanged-code, not caused by a matcher.

## Kept-sites ledger

None in the migrated files. No `assertTrue(`/`assertFalse(` remains in them.

## Deferred: foreign-dirty

These files were dirty in the main tree (IDE import reordering / re-wrapping), so they were not edited. Plan 143-25
picks them up. Remaining call counts in master are what is left in the module:

| File | Status in main tree | Remaining calls |
|---|---|---|
| ClassifierRefNormalizationTest.kt | ` M` | 9 |
| DataEnumSealedExtractionTest.kt | ` M` | 5 |
| MetadataMemberExtractionTest.kt | ` M` | 18 |
| SplitClassNameTest.kt | ` M` (import line only) | 0 (nothing to migrate) |

## Module residual grep

`git grep -nE 'assert(True|False)\(' -- kettle-metadata-frontend/src` after the edits: 32 hits, all in the three
deferred files above (9 + 5 + 18). None elsewhere.

## Transitive dependencies

`:kettle-metadata-frontend:dependencies --configuration testRuntimeClasspath` resolves
`kotlinx-coroutines-core` 1.10.2 and `kotlin-reflect` 2.2.21 (newly present, test-only; nothing in this module
pinned a different version, so no constraint or exclude was needed). The full module test run passed with them.

## Deviations

None.

Self-Check: PASSED
