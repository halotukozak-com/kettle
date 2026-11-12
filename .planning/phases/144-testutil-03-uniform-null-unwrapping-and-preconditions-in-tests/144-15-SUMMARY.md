# Phase 144 Plan 15: kettle-testkit null unwrapping and preconditions (batch 15) Summary

25 consumer-proof test files in kettle-testkit: all 63 census sites (`!!` 2, `check` 4, `error` 57 of which `?: error` 56) rewritten to `shouldNotBeNull()` / `withClue` / Kotest matchers; no site stays, per-testcase parity unchanged.

## What changed

Worktrees cut from master 2aba94f9. Files: the 25 listed in the plan, all under `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/`.

| Kind | Before | After | Rewrite |
|------|--------|-------|---------|
| `System.getProperty(..) ?: error("..")` (property reads, 28) | 28 | 0 | `withClue("msg") { System.getProperty(..).shouldNotBeNull() }` (messages are plain literals, eager form) |
| `x.singleOrNull {..} ?: error("..: $files")` and other lookups (28) | 28 | 0 | `withClue({ "msg" }) { x.singleOrNull {..}.shouldNotBeNull() }` (lazy form because the message interpolates) |
| `getBytes(..)!!` | 2 | 0 | `.shouldNotBeNull()` |
| `check(d.frontEndDiagnostics.isEmpty()) { .. }` (2) | 2 | 0 | `withClue({ "front-end diagnostics: ${..}" }) { d.frontEndDiagnostics.shouldBeEmpty() }` |
| `check(Files.isDirectory(dir)) { .. }` | 1 | 0 | `dir.shouldBeADirectory()` (message restated the path, dropped) |
| `check(decoded is MultiFileClassFacade) { .. }` | 1 | 0 | `val decoded = readLenient(..).shouldBeInstanceOf<MultiFileClassFacade>()` (bound, smart cast was used afterwards) |
| tail `error("could not locate repo root ..")` in `repoRoot()` | 1 | 0 | `fail(..)` from `io.kotest.assertions` |

Scripted rewrite disclosure: three regex-driven passes (scratchpad scripts `e15-edit1.py` .. `e15-edit3.py`, in-memory text rewrite with an exact line shape each) handled (a) `= (\n System.getProperty("k")\n ?: error(MSG)\n).split(..)`, (b) `Path.of(\n System.getProperty("k")\n ?: error(MSG),\n)`, (c) a single-line `x.singleOrNull { .. }` followed by `?: error("..")`, plus a line-length reflow of the result. Every other site (13) was edited by exact-string replacement with an asserted single match. Evidence: zero `e:` on compile, residual `UNEXPLAINED 0`, 75/75 per-testcase parity, and full diff read.

Imports added only where used (`withClue`, `shouldNotBeNull`; `fail`, `shouldBeADirectory`, `shouldBeInstanceOf` where named above); no import removed (`Files` is still used in `MirrorFormalValidationTest`).

## Evidence

| Module | Base commit | Before tests/fail/err/skip | After tests/fail/err/skip | compare |
|--------|-------------|----------------------------|---------------------------|---------|
| kettle-testkit | 2aba94f9 | 75 / 0 / 0 / 0 | 75 / 0 / 0 / 0 | exit 0 (allowed additions 0) |

Scoped run: 27 class filters from `scope-tests.py` (the 25 files plus the support classes ClassFacts and DatetimeClassFacts, selected because test classes mention them); test count identical before and after (75) before trusting compare. Compile: `e:` 0 before and after; `w:` multiset identical (5 lines, `Unused return value of 'fold'` in files outside this plan). Run flags: `--offline` plus the `force36.init.gradle` init script, `--no-daemon --rerun-tasks`.

## Residual

`residual.py` over the 25 files with the shared ledger and `144-15-keep.tsv`: `UNEXPLAINED 0`, `ASSUME 0` (before also 0; no `assume*` in these files). `git grep '!!'` over the files: no hit.

## Kept sites

None. `144-15-keep.tsv` holds only its header. Exception-type check: none of the 25 files contains `shouldThrow`, `runCatching`, `assertFails`, or a `catch`, and the converted constructs sit in class property initialisers, private lookup helpers and test bodies, none called from a wrapper that observes `IllegalStateException`; no EXCEPTION-TYPE or NPE-SUBJECT site exists.

## Ledgers

- Boolean fallback (`a || b`): none.
- Type ledger: 0 `==`/`!=` conditions checked (no `check(a == b)` site in these files); no mismatched-type site.
- Smart-cast rebinds: `MultiFileClassGroundTruthTest.kt` 1 (`decoded` bound from `shouldBeInstanceOf`, later `decoded.partClassNames`). Elsewhere results are used directly as expressions.
- Name clashes: none (no `fun fail/check/error/require` in the files; `fail` import in `MirrorFormalValidationTest` resolves to Kotest, the `repoRoot()` tail is typed `Nothing`).
- Production-source sites seen: none, no `src/main` file touched.

## Matchers used

`shouldNotBeNull` 58, `withClue` 58, `shouldBeEmpty` 2, `shouldBeADirectory` 1 (paths), `shouldBeInstanceOf` 1, `fail` 1. No domain matcher from the 144-02 catalogue was needed (all remaining sites were property and jar-lookup reads).

## Deferred: foreign-dirty

None; main tree was clean at start and every path of this plan was clean at commit time.

## Deviations

None.

## Unverified

- IDE inspections not run; ktlint/detekt not run locally (lines kept at or under 120 columns by hand).
- Failing-assertion rendering of the new `withClue` messages not exercised (all tests pass, the lookups never fail).
- Full kettle-testkit module run not done (CI does it); the scoped run covers the 25 classes.
