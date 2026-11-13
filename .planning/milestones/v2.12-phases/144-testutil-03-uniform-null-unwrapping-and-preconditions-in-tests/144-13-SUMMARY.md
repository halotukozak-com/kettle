# Phase 144 Plan 13 Summary: kettle-testkit null unwrapping and preconditions, batch 13

Test-side `!!`, `?: error` and `check` in 25 kettle-testkit test files are now Kotest `shouldNotBeNull()` / `withClue` / `shouldCompile` / `shouldBeInstanceOf` / `shouldBeEmpty` / `shouldExist` or a catalogue matcher; per-testcase parity is identical.

## What changed

Base commit both worktrees were cut from: 81c27636e91e26ab33ae29a24e95775a4d90ce89 (master moved to f1d13404 meanwhile, touching only kettle-compiler-plugin and planning files, so the baselines stay valid).

Live inventory at that base: 71 sites in 25 files (bang 11, check 14, `?: error` 45, plain `error` 1). All were converted; none stays.

| Construct | Before | After | Replacement |
|-----------|--------|-------|-------------|
| `System.getProperty(..) ?: error("... is not set ...")` (jar paths, file lists) | 26 | 0 | `withClue("..." verbatim) { System.getProperty(..).shouldNotBeNull() }` |
| `zip.getBytes(..)!!` / `getBytes(..)!!.toString(..)` | 11 | 0 | `.shouldNotBeNull()` |
| `zip.getBytes(..) ?: error("x not found in jar")`, `zip[entry] ?: error(..)`, `classBytes` helper | 6 | 0 | `withClue("..") { ..shouldNotBeNull() }` |
| `singleOrNull { .. } ?: error("expected exactly one ..: $files")` | 5 | 0 | `withClue("..: $files") { ..singleOrNull { .. }.shouldNotBeNull() }` |
| `metadataAnnotation()?.toKotlinMetadata() ?: error(..)`, `typeAliases.firstOrNull { .. } ?: error(..)` | 4 | 0 | `withClue(..) { ..shouldNotBeNull() }` |
| `dir.parent ?: error(..)` | 1 | 0 | `withClue(..) { dir.parent.shouldNotBeNull() }` |
| `check(result.success) { "..compilation failed:\n" + result.output }` | 6 | 0 | `result.shouldCompile()` (message is the compiler output, carried by the matcher) |
| `check(Files.exists(p)) { "no .tasty .." }` | 2 | 0 | `p.shouldExist()` |
| `check(x is KotlinClassMetadata.FileFacade) { .. }` | 2 | 0 | bare `x.shouldBeInstanceOf<KotlinClassMetadata.FileFacade>()` (local `val`, smart-cast kept) |
| `check(list.isEmpty()) { "..: $list" }` | 4 | 0 | `withClue({ "..: $list" }) { list.shouldBeEmpty() }` (message carries the whole list, lazy) |
| Pair2 `mv` loop ending in three `error(..)` (SkewFixtureHygieneTest) | 3 | 0 | `ClassNode.metadataVersion()` from the 144-02 catalogue, in `withClue("<entry> in <jar>")` |
| `node.methods?.firstOrNull { .. } ?: error(..)` | 1 | 0 | `withClue(..) { ..shouldNotBeNull() }` |

SkewFixtureHygieneTest: the unused `METADATA_DESC` and `AnnotationNode` imports and the `@Suppress("UNCHECKED_CAST")` were removed with the loop. The matcher is not weaker: it fails on a missing annotation, a missing `mv` key, and a non-`Int` element.

No scripted rewrite beyond a Python helper that applied each exact-text replacement once (asserting a single match) and inserted imports in order; every edit was written by hand and proven by compile plus the parity run.

## Evidence

| Module | Before (tests/fail/err/skip) | After | compare exit |
|--------|------------------------------|-------|--------------|
| kettle-testkit (26 classes selected) | 107/0/0/0 | 107/0/0/0 | 0 |

Compile: `e:` 0 before and after; `w:` multiset identical (5 pre-existing `Unused return value of 'fold'`). Run with `--offline` and an external init script forcing scala3-library 3.9.0 for the testFixtures configurations.

## Residual

`residual.py` with the shared ledger and `144-13-keep.tsv`: `UNEXPLAINED 0` (71 before). `ASSUME 0` before and after (the plan's files contain no `assume*` calls). `git grep '!!'` on the plan's files shows only KDoc/comment text and the word "required" in identifiers.

## Kept sites

None. `144-13-keep.tsv` holds only its header.

## Ledgers

- Boolean fallback: none.
- Type ledger: 0 `check(a == b)` / `check(a != b)` sites; "no mismatched-type site found".
- Exception-type sites examined: `ArrowConsumerProofTest` is on the survey list (`catch (e: IllegalStateException)` rewrap blocks around `ConsumerJarOracle`/`ScalaOracle` calls). The converted `check(.. isEmpty())` calls sit in `derived()`, outside those blocks, and the survey already cleared the rewraps (an `AssertionFailedError` passes through and fails the test either way). No `shouldThrow<IllegalStateException>`, `catch (e: Exception)` or `runCatching` wraps any other converted construct in these files; the property-initialiser failures (missing system property) are not observed by any test.
- Smart-cast rebinds: none needed as new names; `jvmFacade` and `commonFacade` (ActualTypeAliasFixtureHygieneTest, local `val`s) stay smart-cast by the bare `shouldBeInstanceOf` statements.
- Name clashes: none (no member `fail`, `check`, `require` or `error` in these files).
- Production-source sites seen: none, no `src/main` file edited.
- Matchers used: Kotest `shouldNotBeNull` (69 sites incl. pre-existing), `withClue` (64 new), `shouldBeEmpty` (4), `shouldBeInstanceOf` (2), `shouldExist` (2); catalogue `shouldCompile` (6, kettle-testkit testFixtures), `metadataVersion` (1, 144-02).

## Deferred: foreign-dirty

None; the main tree was clean at start and every migrated path was clean at commit time.

## Deviations

None. Plan counts matched the live inventory (71 sites).

## Unverified

- Failing-assertion render of the new `withClue` and matcher texts was not run (only the passing path is exercised).
- IDE inspections and full-module runs were not run (CI does that).
