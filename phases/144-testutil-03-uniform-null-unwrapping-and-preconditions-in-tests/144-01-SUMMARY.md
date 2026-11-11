---
phase: 144-testutil-03-uniform-null-unwrapping-and-preconditions-in-tests
plan: 01
subsystem: testing
tags: [census, kotest, measurements, exception-type]
requires:
  - phase: 150-01
    provides: census baseline of the Phase 150 migration
provides:
  - measured census at master 98bf80f3 split TEST / PROD / resources
  - 144-MEASUREMENTS.md (Kotest 6.2.6 behaviour, wins over 144-RULES.md)
  - 144-keep-ledger.tsv (19 EXCEPTION-TYPE sites), 144-prod-ledger.tsv, 144-matcher-shapes.md
affects: [144-02, 144-03, 144-07, 144-12, 144-17, 144-19]
key-files:
  created:
    - 144-census.tsv
    - 144-detail.tsv
    - 144-DRIFT.md
    - 144-prod-ledger.tsv
    - 144-keep-ledger.tsv
    - 144-exception-types.md
    - 144-matcher-shapes.md
    - 144-MEASUREMENTS.md
completed: 2026-11-12
---

# Phase 144 Plan 01: Census, drift, exception-type survey and Kotest measurements Summary

Measured census of 1281 test-side edit sites at master 98bf80f3, 19 EXCEPTION-TYPE keeps found by a wrapper survey, and 11 measured Kotest 6.2.6 behaviours, with no source file changed.

## What was measured

- Census base: detached worktree at master 98bf80f3 (Phase 150 landed through 150-36). Plan 150-37 (dd835be6, infix matchers) was committed by a parallel agent afterwards and is not in the numbers; it rewrites matcher call sites only.
- TEST edit sites 1281 (planning 1309, -2.1 percent): `!!` 566, reqnn 200 (12 are `checkNotNull`), check 228, require 8, error 277 (253 `?: error`), `?: fail` 2; assume 8. PROD 162 sites in 49 files and 3 resource files stay out of scope. Details and per-module table in `144-DRIFT.md`.
- Batch lists: no plan exceeds 150 sites or 25 files; 4 MISSING, 21 CHANGED (all small decreases), 4 UNLISTED (one is a moved file); no regeneration needed.
- Errors: 277 rows classified 253 CONVERT-ELVIS, 15 CONVERT-TAIL-FAIL, 9 CONVERT-WHEN-FAIL, 0 REVIEW; 24 non-elvis rows, 31 elvis rows, 8 `require` and 14 `check` rows read by hand, no reclassification.
- Recurring shapes for plan 144-02 in `144-matcher-shapes.md`: S1 class/function lookup by name (6 sites + 8 access-flag lookups), S2 `@Metadata` key lookup (8 sites), S3b zip entry bytes (16 sites); S3a (80 "property is not set" sites), S3c (98 `check(result is BackingResult...)`) and S3d need no new matcher.

## Measurements that change a rule (details in 144-MEASUREMENTS.md; the file wins)

1. Contract smart cast: the statement form `x.shouldNotBeNull()` / `x.shouldBeInstanceOf<T>()` DOES smart-cast a local `val`, a parameter, a local `var` not reassigned afterwards and a final same-module `val` property; it does NOT for a mutable property, an open or custom-getter property, a call/index expression, nor when the check sits inside a lambda or `withClue` block and the value is used outside. 144-RULES 5.1/6.1 were more conservative; bind when in doubt.
2. `Long shouldBe 1` PASSES in Kotest 6.2.6 and `Long shouldNotBe 1` FAILS (numeric comparison); `List shouldBe Array` passes; `NonEmptyString shouldBe "abc"` fails. 144-RULES 6.5 and the numeric-width item of section 7 are wrong; only wrapper types (NonEmptyString, Name, NonEmptyList, Set vs List) belong in the type ledger.
3. `withClue` and bare matcher statements raise no unused-return-value warning; no `@IgnorableReturnValue` fallback is needed for Kotest calls. Lazy overload `withClue({ ... })` exists and is evaluated only on failure.
4. Imports: `maps` and `sequences` packages for Map/Sequence `shouldBeEmpty`/`shouldNotBeEmpty`/`shouldHaveSize`; String size is `shouldHaveLength`; same-named imports from `collections` and `string` coexist.
5. `fail` is `Nothing` and AssertionError is an `Error`: `catch (e: Exception)` and `shouldThrow<Exception|IllegalStateException>` do not catch it, `runCatching` and `shouldThrow<Throwable>` do. A member `fail` shadows the import (9 declarations in 8 files).

## Residual-tool proof

`residual.py --ledger 144-keep-ledger.tsv --all-tests --assume-count` in the worktree: all 19 ledger rows matched (their lines are absent from the output),
`ASSUME 8` (census assume 8), `UNEXPLAINED 1262`. Arithmetic: census edit-site total 1281 - 19 ledger rows = 1262; there are no `templ` sites to add.

## EXCEPTION-TYPE sites

19 total: 18 in `kettle-compiler-plugin/.../fixture/PluginDeriveFixture.kt` (spec parsing and observation gates asserted by `shouldThrow<IllegalStateException>` in `PluginDeriveEmitChecksTest`), 1 in `kettle-gradle-plugin/.../spike/BspProbeSupport.kt:177` (caught by `catch (e: Exception)` in `MillBspExportProbeTest`). Owners: plan 12 and plan 03. The rest of `PluginDeriveFixture.kt` (36, 72, 145, 148, 440, 452, 478, 510, 563-564, 625-626) converts. `MetadataVersionGroundTruthTest:135` converts with the unwrap hoisted above its `try/catch (e: Exception)` (plan 17).

## Changes needed in the batch plans

- 144-07: `AstDecoder.kt` moved to `kettle-tasty-emitter/src/testFixtures/.../support/AstDecoder.kt` (1 site); the plan lists the old path.
- 144-12 (PluginDeriveFixture.kt, 30 sites): leave the 18 ledger sites; use fully qualified `io.kotest.assertions.fail` inside the fixture classes. 144-03/04: `BspProbeSupport.kt` is all keep.
- 144-02: add S1 (KModule class/function lookup), S3b (jar entry bytes) and S2 only if one import location serves its call sites; do not add a system-property helper.
- 144-17: hoist the `!!` at `MetadataVersionGroundTruthTest:135`; `DataObjectRequireTest`, `ClasspathIndexTest`, `MetadataSurfaceProbeTest`, `DerivedJarCacheTest` have no sites.
- 144-19: picks up the four UNLISTED files (DeepIrNestingTest, KettleCompilationMatchersTest, DeepNestedClassExtractionTest, and the moved AstDecoder if 144-07 does not).
- All batches: `checkNotNull` exists in tests (12 sites) and maps like `requireNotNull`; pre-existing kettle-mapper warnings `SuspendMappingTest.kt:452,480` ("Unused return value of 'pairNamed'") are part of the before multiset.

## Deviations from Plan

None. The plan executed as written; the Neg smart-cast probe was run twice because the first set of receivers (all stable) produced no error.

## Unverified

- No failing-assertion render of the new matcher texts beyond the scratch measurements; IDE inspections not run; no full-module test run (not required by this plan).
- `shouldNotBe` against a differently-typed wrapper (NonEmptyString vs String) passing vacuously is inferred from the `shouldBe` failure, not run.
- Which of `PluginDeriveFixture.kt` 295 and 305 is triggered by the `files = null` test is not determined; both are kept.
- The scratch probe compiled and ran only in kettle-mapper; behaviour in other modules uses the same Kotest 6.2.6 and Kotlin settings.

## Self-Check: PASSED (see commit verification)
