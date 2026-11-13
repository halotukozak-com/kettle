# Phase 144 Plan 17 Summary: kettle-metadata-frontend and kettle-model null unwrapping and preconditions

Test-side `!!`, `requireNotNull`, `?: error`, `?: fail` and `check` in 18 files of kettle-metadata-frontend and kettle-model are now Kotest `shouldNotBeNull()` / `withClue` / `shouldBeInstanceOf`; per-testcase parity is identical.

## What changed

Base commit both worktrees were cut from: e4f33fac15210c4a0cfa5395786fdcc41c475bf3.

Live inventory at that base (planning-time counts are stale): 91 sites in 16 files. `ClasspathIndexTest.kt`, `MetadataSurfaceProbeTest.kt` and `DataObjectRequireTest.kt` no longer had sites (Phase 150 removed them) and were not edited.

| Construct | Before | After | Replacement |
|-----------|--------|-------|-------------|
| `x!!` / `f()!!` | 42 | 0 | `.shouldNotBeNull()` (value returned) |
| `exception.message!! shouldContain` | 18 | 0 | `exception.message.shouldNotBeNull() shouldContain` |
| `?: error(..)` | 24 | 0 | `withClue(msg) { x.shouldNotBeNull() }` (lazy `withClue({ .. })` where the message has a template) |
| `?: fail(..)` | 2 | 0 | same `withClue` form; unused `io.kotest.assertions.fail` import removed |
| `requireNotNull(..)` | 4 | 0 | `.shouldNotBeNull()`; the one with a message became `withClue(msg) { .. }` |
| `check(x is T)` | 1 | 0 | `val classifier = ....shouldBeInstanceOf<ResolvedClassifier.KotlinAuthored>()` |

Scripted rewrites (disclosed): the exact text `...)!!` at end of line in JvmAbiFactThreadingTest, MetadataClassExtractionTest, MetadataTypeMappingTest, OverrideBoxingMetadataExtractionTest, MetadataMemberExtractionTest (36 sites) and `exception.message!! shouldContain` in KotlinDeclsTest and Scala3TreeTest (18 sites) were replaced by regex; each shape is a single call result unwrapped, proven by compile plus the parity run. Everything else is hand-edited with exact-text replacements.

`MetadataVersionGroundTruthTest` (readStrict inside `try { } catch (e: Exception)`): the unwrap was hoisted above the `try` as `val patchedAnnotation = patchedNode.reconstructMetadataAnnotation().shouldNotBeNull()`, so an `AssertionFailedError` cannot slip past the `Exception` catch. The test is green, so the value is non-null.

## Evidence

| Module | Before (tests/fail/err/skip) | After | compare exit |
|--------|------------------------------|-------|--------------|
| kettle-metadata-frontend (24 classes) | 140/0/0/0 | 140/0/0/0 | 0 |
| kettle-model (3 classes) | 124/0/0/0 | 124/0/0/0 | 0 |

Compile: `e:` 0, `w:` 0 before and after for both modules.

## Residual

`residual.py` with the shared ledger and `144-17-keep.tsv`: `UNEXPLAINED 0`, `ASSUME 0` (the plan's files had 0 `assume*` calls before, 0 after). `git grep '!!'` over the plan's files: no hits.

## Kept sites

None. `144-17-keep.tsv` holds only its header. No EXCEPTION-TYPE or NPE-SUBJECT site exists in these files.

## Ledgers

- Boolean fallback: none.
- Type ledger: 0 `check(a == b)` / `check(a != b)` sites; "no mismatched-type site found".
- Exception-type sites examined: `MetadataVersionGroundTruthTest:135` (catch of `Exception`, hoisted, see above); `runCatching` at `MetadataVersionGroundTruthTest:106` and the `shouldThrow<IllegalArgumentException>` blocks in KotlinDeclsTest wrap production `require`, not an edited construct. Helpers in `CoreFixtureJars.kt`, `MetadataFixtures.kt` and the `extract` helpers of the Property/StaticOnly/CollectionSupertype tests have no `shouldThrow`/`catch` caller.
- Smart-cast rebinds: MetadataMemberExtractionTest 4 sites (`decl.shouldNotBeNull().member`, the last one followed by `decl.isOverride` which still compiles: the statement-in-chain contract smart-casts the stable local `decl`); PropertyOverrideExtractionTest 1 (`classifier` bound from `shouldBeInstanceOf`); ValueClassMetadataExtractionTest 1 (`decl` bound from the `withClue` result because a cast made inside the block is lost outside); KmpLibraryMetadataSkewTest 2 (destructured from the unwrapped pair).
- Name clashes: none (no member `fail`, `check`, `require` or `error` in these files).
- Production-source sites seen: none, no `src/main` file edited.
- Matchers from the catalogue: only Kotest `shouldNotBeNull`, `shouldBeInstanceOf`, `withClue`.

## Deferred: foreign-dirty

None; the main tree was clean at start and every migrated path was clean at commit time.

## Deviations

None. Plan counts (21 files, 99 sites) were stale after Phase 150; the live inventory above was used.

## Unverified

- Failing-assertion render of the new `withClue` texts was not run (only the passing path is exercised).
- IDE inspections and full-module runs were not run (CI does that).
