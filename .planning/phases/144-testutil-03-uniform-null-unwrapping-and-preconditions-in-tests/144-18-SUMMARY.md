# Phase 144 Plan 18 Summary: kettle-consumer and kettle-util fixture null unwrapping and preconditions

Test-side `!!`, `?: error`, `require` and `check` in 7 kettle-consumer test files and the kettle-util `JarEntries.kt` fixture are now Kotest `shouldNotBeNull()` / `withClue` / `shouldHaveSize` / `shouldBe`; per-testcase parity is identical in all five modules run.

## What changed

Base commit both worktrees were cut from: 605e17e951fc919415ff5fca3660ef19d1722dc8 (no later master commit touched kettle-consumer, kettle-consumer-support or kettle-util).

Live inventory at that base: 24 sites in 8 files (planning-time 26 in 9). `DerivedJarCacheTest.kt` no longer had sites (Phase 150) and was not edited.

| Construct | Before | After | Replacement |
|-----------|--------|-------|-------------|
| `x!!` / `getBytes(..)!!` | 8 | 0 | `.shouldNotBeNull()` (value returned) |
| `.unit.classDef!!` | 5 | 0 | `.unit.classDef.shouldNotBeNull()` |
| `?: error(..)` | 9 | 0 | `withClue("msg") { x.shouldNotBeNull() }`; lazy `withClue({ "..." })` where the message has a template |
| `require(uuid.size == 16)` | 1 | 0 | `uuid shouldHaveSize 16` |
| `check(exitCode == OK) { msg }` | 1 | 0 | `withClue({ "...${result.messages}" }) { result.exitCode shouldBe KotlinCompilation.ExitCode.OK }` (message carries the compiler output, so it is kept) |

No scripted regex rewrite beyond a one-off exact-text replacement script (every old text asserted to occur the expected number of times); proven by compile plus the parity run.

## Evidence

| Module | Filter | Before (tests/fail/err/skip) | After | compare exit |
|--------|--------|------------------------------|-------|--------------|
| kettle-consumer | 7 classes | 36/0/0/0 | 36/0/0/0 | 0 |
| kettle-consumer-support | DerivedJarCacheTest | 8/0/0/0 | 8/0/0/0 | 0 |
| kettle-util | empty (JarEntries.kt selects 0 classes: whole light module ran unfiltered) | 20/0/0/0 | 20/0/0/0 | 0 |
| kettle-metadata-frontend (parity only) | MetadataSurfaceProbeTest, MetadataVersionGroundTruthTest | 13/0/0/0 | 13/0/0/0 | 0 |
| kettle-testkit (parity only) | ArrowConsumerProofTest, ContextReceiverTypesMeasurementTest, KotlinxHtmlRealLibraryConsumerProofTest | 17/0/0/0 | 17/0/0/0 | 0 |

Gradle ran `--offline` with the scala3-library force init script; `~/.kettle/consumer-cache` was removed before each module run of each tree; trees ran sequentially. Compile: `e:` 0 before and after for all five modules; the normalised `w:` multiset (12 lines, pre-existing "Unused return value" warnings) is identical before and after.

## Residual

`residual.py` with the shared ledger and `144-18-keep.tsv`: `UNEXPLAINED 0`, `ASSUME 0` (0 `assume*` calls before, 0 after). `git grep '!!'` over the plan's files: no hits.

## Kept sites

None. `144-18-keep.tsv` holds only its header. No EXCEPTION-TYPE or NPE-SUBJECT site exists in these files.

## Ledgers

- Boolean fallback: none.
- Type ledger: 0 `check(a == b)` / `check(a != b)` sites; one `check(x.exitCode == OK)` became `shouldBe` on the same enum type, and one `require(size == 16)` became `shouldHaveSize` on a `ByteArray`; "no mismatched-type site found".
- Exception-type sites examined: `fakeTasty` (`require`) is called only from two test bodies with no `shouldThrow`/`runCatching`/`catch` around it; `classBytesFromJar` (`?: error`) is called from kettle-metadata-frontend and kettle-testkit tests, none of which catches `IllegalStateException` around it (parity run of both consumers identical); `injectDanglingClassTypeParameterBound` and `compileFixtureJar` have no wrapper. Nothing kept.
- Smart-cast rebinds: none needed (every unwrap is used inline as a value).
- Name clashes: none (no member `fail`, `check`, `require` or `error` in these files).
- Production-source sites seen: none, no `src/main` file edited.
- Matchers used: Kotest `shouldNotBeNull` (22), `withClue` (10), `shouldHaveSize` (1), `shouldBe` (1).

## Deferred: foreign-dirty

None; every migrated path was clean in the main tree at commit time.

## Deviations

None. The plan's file count and site counts (9 files, 26 sites) were stale after Phase 150; the live inventory above was used and `DerivedJarCacheTest.kt` was skipped.

## Unverified

IDE inspections, the failing-assertion rendering of the new `withClue` messages, and full-module runs of kettle-consumer, kettle-metadata-frontend and kettle-testkit were not run (class-scoped parity only; kettle-util and kettle-consumer-support ran their whole module).
