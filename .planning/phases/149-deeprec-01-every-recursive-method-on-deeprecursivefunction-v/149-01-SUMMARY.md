---
phase: 149-deeprec-01-every-recursive-method-on-deeprecursivefunction-v
plan: 01
subsystem: tooling
tags: [deeprecursivefunction, census, stack-probe]
requires: []
provides:
  - 149-CENSUS.md: 304 rows (39 convert, 265 keep) with owning plans
  - 149-STACK-PROBE.md: measured STACK_BYTES=262144, DEPTH=20000
affects: [149-03, 149-04, 149-05, 149-06, 149-07, 149-08, 149-09, 149-10, 149-11, 149-12, 149-13, 149-14]
key-files:
  created:
    - .planning/phases/149-deeprec-01-every-recursive-method-on-deeprecursivefunction-v/149-CENSUS.md
    - .planning/phases/149-deeprec-01-every-recursive-method-on-deeprecursivefunction-v/149-STACK-PROBE.md
    - .planning/phases/149-deeprec-01-every-recursive-method-on-deeprecursivefunction-v/149-01-SUMMARY.md
  modified: []
metrics:
  completed: 2026-11-10
---

# Phase 149 Plan 01: Recursion census and stack probe Summary

304-row census of every recursive or recursion-looking function (39 convert, 265 keep) plus a measured overflow pair (256 KiB stack, depth 20000) that overflows plain `JvmErasure.descriptor` 10 of 10 times.

## Counts

rows=304, convert=39, keep=265. Convert by shape: 23 direct, 16 mutual (counted per function). Convert by plan: 149-03=5, 149-04=2, 149-05=2, 149-06=1, 149-07=5, 149-08=1, 149-09=2, 149-10=1, 149-11=15, 149-12=2, 149-13=3. Every convert row has exactly one owning plan in 03..13. Every keep row carries reason shape (a); no (b) or (c) was needed. The verify command of Task 1 passes (304 rows, 0 bad).

## Stack probe

STACK_BYTES = 262144, DEPTH = 20000 (JDK 21.0.11). On 256 KiB plain recursion overflowed at every measured depth 2000..200000, 5 of 5 in each of two runs. Default test-thread stack: 2000 deep does NOT overflow (so the existing JvmErasureTest 2000-deep array test is not RED proof), 5000 deep overflows. See 149-STACK-PROBE.md for the full grid.

## Premise corrections

- The c7e303e4 claim "a 2000-deep array erases fine" is true but is not evidence of safety: the default-stack overflow point lies between 2000 and 5000.
- The seed (139 hits) was mostly false positives (ASM wrappers, String delegates, overload delegation) and also missed real rows: property getter `Scala3TypeRef.dottedName`, hand-written `toString` on `Scala3TypeRef`/`KTypeRef`, local functions (`renamed`, `refs`, `search`, `visit`), mutual groups in the pickler and extractors.
- Plan 149-11 names `defDef` (~389): not recursive. Plan 149-05 names the `toScala3` overloads: not recursive.

## Rows that fit no plan

None.

## Needs orchestrator decision (verbatim from 149-CENSUS.md)

- D1: MetadataClassExtractor.extractClass (4 params + context(location) via `context(locationOf(...)) {}` and `contextOf<TypeParameterScope>()`) and IrModuleExtractor.extractClass (4 params: pkg, irClass, file, ownerInternalName). More than 3 arguments, no domain type (protocol rule 2). Blocks plans 149-08 and 149-12 for these two functions.
- D2: MetadataTypeMapperImpl mutual group: classifierRef (4 args incl. 2 contexts) and typeArgumentsOf (5 args incl. 2 contexts). A bundle for the pair context(location, scope) would reduce both to 3. Blocks plan 149-07.
- D3: Scala3TreePickler.selfBoundType (5 params), selfAwareTypeRef and selfAwareApplied (4 params). Blocks plan 149-11 for these.
- D4: MetadataModuleExtractor.processEntries is `tailrec` (compiled to a loop). Recorded keep (a) with that note; not a listed keep shape. Recommend removing it from plan 149-08.
- D5: 9 test-class-local recursive helpers (listed in the census) are outside the plan scope: convert, keep or ignore.
- D6: compiler-generated recursion: data classes Scala3TypeRef.{TopLevel,TypeParam,Nested,Alias}, Scala3ObjectDef, KTypeRef, KTypeAbbreviation, KClassDecl generate recursive equals/hashCode/toString/copy/componentN. A function census cannot convert these.
- D7: Scala3Tree.kt, KotlinDecls.kt (rows owned by 149-03) and NestedClassRouting.kt (149-06) carry uncommitted foreign diffs in the main tree: hand-merge, never sync.

## Plan file-list discrepancies (orchestrator revises the plans)

See the section of the same name in 149-CENSUS.md. In short: 149-03 gains Scala3Tree.kt and KotlinDecls.kt; 149-05 loses ModuleMapping.kt; 149-07 has a 5-function mutual group, not two toKotlin overloads; 149-08 shrinks to MetadataClassExtractor.extractClass; 149-09 only RuntimeBackingSpecBuilders.kt; 149-10 only NameTableWriter.qualified; 149-11 gets 15 rows (no defDef); 149-12 gets two rows (IrType.toKotlin, extractClass); 149-13 gains three kettle-compiler-plugin test-support rows.

## Deviations from Plan

None. No production or test code landed; the probe test and probe worktree changes were never committed and the probe test file was deleted.

## Unverified

- The census graph resolves calls by name (same file, or repo-wide for names declared at most twice); names declared 3+ times were read by hand, but a recursive cycle running through a name that is declared 3+ times AND whose edge I did not read could still be missing. 149-13 re-reads after the conversions.
- Test-support keep rows (a) were spot-checked (first lines of most bodies) rather than read end to end.
- AstDecoder.readNode body was not read for non-inline lambdas (protocol rule 3); 149-11 must read it first.
- Converted-version run time at DEPTH 20000 is unmeasured (no conversion here).
- The probe measures `JvmErasure.descriptor` (array axis) only; other axes re-measure in their own plans.

## Self-Check: PASSED

Census and probe files exist; verify commands pass.
