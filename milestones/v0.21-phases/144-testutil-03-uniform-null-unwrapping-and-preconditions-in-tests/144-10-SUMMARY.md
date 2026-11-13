---
phase: 144-testutil-03-uniform-null-unwrapping-and-preconditions-in-tests
plan: 10
subsystem: testing
tags: [kotest, shouldNotBeNull, kettle-mapper]
requirements-completed: [TESTUTIL-03]
---

# Phase 144 Plan 10: kettle-mapper batch 10 Summary

Replaced all 46 `!!` sites in `ValueClassMappingTest.kt` (45) and `VarargMappingTest.kt` (1) with `.shouldNotBeNull()`; per-testcase parity unchanged (56 tests, 0 failures).

Base commit: 9c48ea1b (master). Worktrees cut from it.

## Work done

- Residual inventory at start: 46 `bang` sites (planning census said 48; Phase 150 and 144-08 changed counts). All were `.unit.objectDef!!` or `.unit.classDef!!` on a nullable-property chain.
- Scripted rewrite of the single unambiguous shape `(objectDef|classDef)!!` to `$1.shouldNotBeNull()` (perl, in place with backup suffix). It is safe because every site is a chain element (`...unit.classDef!!.methods`) or a `val x = ...classDef!!` initialiser, so the returned value is used directly and no smart cast is relied on. Evidence: compile 0 `e:`, parity run identical.
- Added `io.kotest.matchers.nulls.shouldNotBeNull` import to `VarargMappingTest.kt` (already present in `ValueClassMappingTest.kt`).

## Ledgers

- Type ledger: 0 `check(a == b)` / `check(a != b)` sites in these files.
- Smart-cast rebinds: 0 (all results used inline or bound at the initialiser).
- `a || b` fallbacks: 0.
- Exception-type sites examined: none; the files contain no `error(`, `check`, `require`, `requireNotNull`, and no wrapper observes exception types.
- Kept sites: none (`144-10-keep.tsv` holds only the header comment).
- `assume*` calls: 0 before and after.
- Compile: 0 `e:`; `w:` multiset identical before and after (the two `SuspendMappingTest.kt` `pairNamed` warnings, pre-existing, other file).
- Parity: `test-counts.py compare` exit 0; kettle-mapper class-scoped run before and after tests=56 failures=0 errors=0 skipped=0.

## Deviations

None. Deferred (foreign-dirty): none (main tree clean at start).

## Unverified

None.
