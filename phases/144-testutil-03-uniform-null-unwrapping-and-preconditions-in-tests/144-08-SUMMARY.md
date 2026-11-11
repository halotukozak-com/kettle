# Phase 144 Plan 08: kettle-mapper null unwrapping (batch 08) Summary

All 122 live `!!` / `requireNotNull` sites in 21 kettle-mapper test files now use `shouldNotBeNull()`; per-testcase parity is unchanged.

## What changed

21 files under `kettle-mapper/src/test/kotlin/dev/kettle/mapper/`. Live inventory at the base HEAD: 118 `!!` and 4 `requireNotNull`
(census listed 120 + 4; Phase 150 had already converted two). After: 0 `!!`, 0 `requireNotNull`, 0 `check`/`require`/`error` in the files
(none existed). No `assume*` call exists in these files (ASSUME unchanged at 0).

- `X!!` (all 118 are `...unit.objectDef!!`, `...unit.classDef!!`, one `thrown.message!!`) became `X.shouldNotBeNull()`, with
  `import io.kotest.matchers.nulls.shouldNotBeNull` added in sorted position.
- 4 `requireNotNull(classDef)` statements (FBoundedMethodTypeParamNarrowingTest) became the statement form `classDef.shouldNotBeNull()`;
  `classDef` is a local `val`, so the contract smart cast (144-MEASUREMENTS section 2) keeps `classDef.methods` compiling.
- Scripted-rewrite disclosure: the `!!` -> `.shouldNotBeNull()` substitution was a single-shape script run over the 21 files
  (every `!!` was a plain postfix unwrap of a property access; no lambdas, no nullable-receiver chains, no strings). Evidence: compile
  with 0 `e:`, per-testcase compare exit 0, `residual.py` UNEXPLAINED 0.

## Evidence

Both worktrees cut from master e4f33fac.

| Module | tests | failures | errors | skipped | compare |
|--------|-------|----------|--------|---------|---------|
| kettle-mapper before | 190 | 0 | 0 | 0 | |
| kettle-mapper after | 190 | 0 | 0 | 0 | exit 0 |

Scope: 21 test classes selected by `scope-tests.py`. Compile: `e:` 0 before and after; `w:` multiset: the two pre-existing
`SuspendMappingTest` "Unused return value of 'pairNamed'" lines in both, none gained.

## Residual

`residual.py` over the 21 files with the shared ledger and `144-08-keep.tsv`: `UNEXPLAINED 0`.

## Kept sites

None (`144-08-keep.tsv` has only the header). No EXCEPTION-TYPE or NPE-SUBJECT site in the plan's files.

## Ledgers

- Boolean fallback: none.
- Type ledger: 0 `==`/`!=` conditions rewritten; no mismatched-type site.
- Exception-type sites examined: none of the 21 files contains a `check`/`require`/`error`; the `!!` sites are test-body unwraps, not helper
  code called from `shouldThrow`/`runCatching`/`catch (e: Exception)`. `ExtensionMappingTest.kt` `thrown.message!!` sits after a completed
  `shouldThrow`, outside the wrapper.
- Smart-cast rebinds: 0 new bindings; 4 statement-form `classDef.shouldNotBeNull()` (local val).
- Name clashes: none.
- Production-source sites seen: none (no production file edited).

## Matchers used

`io.kotest.matchers.nulls.shouldNotBeNull` only: 122 sites.

## Deferred: foreign-dirty

None; all 21 paths were clean in the main tree at commit time.

## Deviations

None. Note: the first before-run failed spuriously at compileTestKotlin ("Unresolved reference 'mapped'") while an after compile ran
concurrently; rerun alone succeeded and is the baseline.

## Unverified

IDE inspections; a failing-assertion render of `shouldNotBeNull()` at these sites; full-module run (CI).
