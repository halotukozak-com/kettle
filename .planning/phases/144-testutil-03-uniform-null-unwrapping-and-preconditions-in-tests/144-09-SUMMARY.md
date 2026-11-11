# Phase 144 Plan 09: kettle-mapper batch 09 Summary

Null unwrapping in 11 kettle-mapper test files moved from `!!` and `requireNotNull` to Kotest `shouldNotBeNull()`; per-testcase outcomes are unchanged (120 tests, all PASS, before and after).

## What changed

- Files: the 11 files listed in the plan (KotlinToScala3MapperTest, NestedClassMappingTest, NestedObjectSealedChildTest, NestedTypeReferenceRefusalAcceptanceTest, OperatorAliasMappingTest, PermittedSubclassesPrecedenceTest, PlatformTypeAliasMappingTest, SealedMappingTest, SuspendMappingTest, TypeAliasMappingTest, UnsupportedFeatureRegistryTest). No production file touched.
- Live inventory at the base commit (residual.py): 111 sites, all converted; 0 kept. Before/after: `!!` 107 -> 0, `requireNotNull` 4 -> 0, `require` 0 (the census `require` entries are gone from these files).
- Scripted rewrite (disclosed): the exact shape `<identifier>!!` -> `<identifier>.shouldNotBeNull()`, applied with one perl substitution over the 11 files (all 107 `!!` in the plan's files were of this shape: a property read such as `unit.classDef!!`, `unit.objectDef!!`, `classParent!!`, followed by `.member`, a line break with `.member`, or end of statement). Evidence: compileTestKotlin with zero `e:` lines and a class-scoped per-testcase parity run that is identical. Note that `x.shouldNotBeNull().member` keeps the same unwrap position as `x!!.member`, so safe-call chains are not altered.
- Hand edits:
  - NestedClassMappingTest: `requireNotNull(ref.owner)` plus two `ref.owner!!` reads became one bound `val owner = ref.owner.shouldNotBeNull()` and two reads of `owner`; `requireNotNull(unit.objectDef)` was removed because the next line already unwraps the same property.
  - NestedObjectSealedChildTest (2 places): `val objectDef = ....unit.objectDef` + `requireNotNull(objectDef)` became `val objectDef = ....unit.objectDef.shouldNotBeNull()`.
- Import `io.kotest.matchers.nulls.shouldNotBeNull` added to 7 files (sorted position); no import became unused.

## Evidence

- Base commit both worktrees were cut from: e4f33fac15210c4a0cfa5395786fdcc41c475bf3. Master advanced to 9c48ea1b (plan 144-08, disjoint kettle-mapper files) before the commit; the baselines were not re-cut because that commit edits other test files and none of this plan's classes.
- Scoped run (11 `--tests` filters, one per class):

| Module | Phase | tests | failures | errors | skipped |
|--------|-------|-------|----------|--------|---------|
| kettle-mapper | before | 120 | 0 | 0 | 0 |
| kettle-mapper | after | 120 | 0 | 0 | 0 |

- `test-counts.py compare` exit code: 0 (allowed additions 0).
- Compile: `e:` 0 before and after; `w:` multiset identical: the two pre-existing `SuspendMappingTest.kt:452:9` and `:480:9` "Unused return value of 'pairNamed'" lines (not a gap).

## Residual

`residual.py` with `144-keep-ledger.tsv` and `144-09-keep.tsv`: `UNEXPLAINED 0`. `ASSUME` unchanged (one `assume` mention, in SuspendMappingTest, untouched). No `!!` remains in the plan's files.

## Kept sites

None. `144-09-keep.tsv` holds only its header line.

## Ledgers

- Boolean fallback: none.
- Type ledger: 0 `==`/`!=` condition sites (no `check`/`require` in this plan's files); no mismatched-type site found.
- Exception-type sites examined: none of the converted constructs sit inside a `shouldThrow`, `catch (e: Exception)` or `runCatching` wrapper in these files; the converted `!!` reads are plain statements or `val` initialisers inside test bodies. No wrapper found.
- Smart-cast rebinds: NestedClassMappingTest 1 (`owner`), NestedObjectSealedChildTest 2 (`objectDef`, bound at first use).
- Name clashes found: none.
- Production-source sites seen: none (never edited).

## Matchers used from the catalogue

`shouldNotBeNull` (Kotest): 108 call sites added (107 from `!!`, plus the bound `owner`; the redundant `requireNotNull` statements were folded into them).

## Deferred: foreign-dirty

None; all 11 paths were clean in the main tree at commit time.

## Deviations

None. One process note: the shared scratchpad file name `run-before.sh` collided with the 144-08 executor's script at launch time; this plan's run used its own `144-09-run-before.sh` and 144-09-prefixed logs.

## Unverified

- IDE inspections not run.
- A failing-assertion render of `shouldNotBeNull()` on these tests was not run (message text taken from 144-MEASUREMENTS).
- Full kettle-mapper module suite not run (CI does that).
