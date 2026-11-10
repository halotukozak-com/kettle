---
phase: 139-fixture-02b-bulk-migration-wave
plan: 02
subsystem: testing
tags: [plugin-derive-fixtures, default-arguments, named-arguments, migration]
requires: [139-01]
provides:
  - 34 pluginDeriveFixtures folders (defarg 23, defargclash 2, ctordefgt 4, namedarg 4, appliedparent 1)
affects: [139-05, 139-08]
key-files:
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/{defarg,defargclash,ctordefgt,namedarg,appliedparent}-*/
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentCollisionAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultGroundTruthTest.kt
  deleted:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NamedArgumentAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/AppliedParentAcceptanceTest.kt
requirements-completed: [FIXTURE-02b]
completed: 2026-11-10
---

# Phase 139 Plan 02: Default / named / constructor-default argument fixtures Summary

30 string-embedded Kotlin+Scala acceptance tests across five classes became 34 pluginDeriveFixtures folders that restore every emit-time assertion of the originals; the six E018-collapsed originals recover as passing fixtures.

## Mapping (old class#test -> folder(s) -> expect)

The row-level audit trail with checks is `139-02-MANIFEST.tsv`; every row below is `success` unless stated. Folder names are `<prefix>-<slug>`.

| Old class | Old test | Folder(s) | Checks |
|---|---|---|---|
| DefaultArgumentAcceptanceTest | a top-level function with one trailing default parameter ... | defarg-a-top-level-function-with-one-trailing-default | W+S |
| | the same function called with the argument explicitly ... regression | defarg-the-same-function-called-with-the-argument | W+S |
| | a function with two trailing defaults ... zero, one, and two | defarg-a-function-with-two-trailing-defaults-is | W+S |
| | an instance method with a trailing default ... | defarg-an-instance-method-with-a-trailing-default | W+S |
| | constructor properties and a defaulted member method on the SAME class ... | defarg-constructor-properties-and-a-defaulted-member | W+S |
| | a full-arity call with a non-trailing default ... regression | defarg-a-full-arity-call-with-a-non-trailing-default | W |
| | ... omitted POSITIONALLY | defarg-a-non-trailing-defaulted-parameter-can-be | W+S |
| | ... omitted BY NAME | defarg-a-non-trailing-defaulted-parameter-can-be-2 | W+S |
| | the interleaved dummy lands at the dropped parameter's original position | defarg-the-interleaved-dummy-lands-at-the-dropped | W+S |
| | the full-arity call for the new fixture still works | defarg-the-full-arity-call-for-the-new-fixture-still | W+S |
| | a leading defaulted parameter before a function-typed parameter ... | defarg-a-leading-defaulted-parameter-before-a-function | W+S |
| | a leading defaulted function-typed parameter ... | defarg-a-leading-defaulted-function-typed-parameter | W+S |
| | a middle defaulted parameter between differently-typed parameters ... | defarg-a-middle-defaulted-parameter-between | W+S |
| | an instance method's leading defaulted parameter of a different type ... | defarg-an-instance-method-s-leading-defaulted | W+S |
| | the full-arity call on the mixed-type fixture still works | defarg-the-full-arity-call-on-the-mixed-type-fixture | W+S |
| | two non-adjacent non-trailing defaults ... by name | defarg-two-non-adjacent-non-trailing-defaults-can-be | W+S |
| | two non-adjacent non-trailing defaults ... positionally | defarg-two-non-adjacent-non-trailing-defaults-can-be-2 | W+S |
| | a non-trailing and a trailing default ... same call (2 legs) | defarg-a-non-trailing-and-a-trailing-default-can-be-a, -b | W+S each |
| | three non-trailing defaults ... and any two of them (2 legs) | defarg-three-non-trailing-defaults-can-be-omitted-a, -b | W+S each |
| | an instance method omits two non-adjacent defaults by name ... | defarg-an-instance-method-omits-two-non-adjacent | W+S |
| | the full-arity call on the multi-drop fixture still works | defarg-the-full-arity-call-on-the-multi-drop-fixture | W+S |
| DefaultArgumentCollisionAcceptanceTest | the module still compiles and the surviving overloads execute | defargclash-the-module-still-compiles-and-the-surviving | - |
| | an unrelated function in the same file is unaffected | defargclash-an-unrelated-function-in-the-same-file-is | - |
| ConstructorDefaultGroundTruthTest | a Scala consumer CAN omit a defaulted constructor parameter (2 compiles) | ctordefgt-a-scala-consumer-can-omit-a-defaulted-a, -b | - |
| | a Scala consumer can partially apply copy (2 compiles) | ctordefgt-a-scala-consumer-can-partially-apply-copy-a, -b | - |
| NamedArgumentAcceptanceTest | top-level / instance method / case-class constructor / mix (4 tests) | namedarg-a-top-level-function-is-callable-with-named, namedarg-an-instance-method-is-callable-with-named, namedarg-a-case-class-constructor-is-callable-with-named, namedarg-a-mix-of-named-and-positional-arguments-works | W+S each |
| AppliedParentAcceptanceTest | class X extending Interface of Concrete derives, compiles, and executes | appliedparent-class-x-extending-interface-of-concrete-derives | wm (noWarningsMentioning=StringBox) + blank, scalaOptions blank |

## Counts

- Rows: 39 manifest rows = 30 migrate, 9 stays-derive-only (1 collision test, 8 ClassReader/extraction tests of ConstructorDefaultGroundTruthTest), 0 split, 0 stays-residue.
- Folders created: 34 (defarg 23, defargclash 2, ctordefgt 4, namedarg 4, appliedparent 1). Factory cases added: 34, all PASS.
- BEFORE cases removed: 30 (every one a manifest row). FAIL->PASS recoveries (E018 collapsed-indentation originals, now real brace-style .scala files): 6.
  - ConstructorDefaultGroundTruthTest#a Scala consumer can partially apply copy -> ctordefgt-...-copy-a/-b
  - DefaultArgumentAcceptanceTest#a function with two trailing defaults ... -> defarg-a-function-with-two-trailing-defaults-is
  - DefaultArgumentAcceptanceTest#an instance method with a trailing default parameter ... -> defarg-an-instance-method-with-a-trailing-default
  - DefaultArgumentAcceptanceTest#constructor properties and a defaulted member method ... -> defarg-constructor-properties-and-a-defaulted-member
  - NamedArgumentAcceptanceTest#a case-class constructor ... -> namedarg-a-case-class-constructor-is-callable-with-named
  - NamedArgumentAcceptanceTest#an instance method ... -> namedarg-an-instance-method-is-callable-with-named
- Retained Kotlin cases (DefaultArgumentCollisionAcceptanceTest 1, ConstructorDefaultGroundTruthTest 8) all PASS, unchanged status.

## Verification

- `./gradlew :kettle-compiler-plugin:test --continue --rerun --console=plain --tests PluginDeriveFixtureFactoryTest --tests DefaultArgumentCollisionAcceptanceTest --tests ConstructorDefaultGroundTruthTest` in the detached worktree: BUILD SUCCESSFUL in 4m12s, 92 cases PASS, 0 FAIL (JUnit XML via cases.py): 49 factory baseline + 34 new fixtures + 9 retained Kotlin cases.
- `manifest_check.py --prefix defarg,defargclash,ctordefgt,namedarg,appliedparent --floor-rev 7248aca7 --final`: `MANIFEST CHECK OK rows=39 waivers=0`.
- `parity_diff.py` (BEFORE 139-BEFORE-plugin.cases vs the run above, this plan's manifest and five classes): `removed=30 added=34 fail_to_pass=0 unexplained=0`. fail_to_pass is 0 in the script's own sense because the six recovered originals were renamed into factory cases (the script is rename-blind); the six BEFORE FAIL lines listed above are the recoveries, each folder PASS.
- `git diff --stat` of `*/src/main/*` across this plan's commits is empty.

## Disclosures

- Literal check: every `expected.check` is the original assertEquals literal; all 34 fixtures passed with it first time, so the actual value equals the original literal in each case. No mismatch found. The PLACEHOLDER-first red step was not run (no Gradle red state was observed); the original literals served as the pre-image. Disclosed as a deviation from the PLACEHOLDER-first recipe.
- The plan scan said the collision test's marker is `[default argument; tracked as FIXTURE-01]`; the original asserts `[default argument; tracked as FIDELITY-01]`. That test stays untouched in Kotlin, so nothing was lost.
- Dual-outcome originals: none in these classes.
- Whole-class deletions: DefaultArgumentAcceptanceTest, NamedArgumentAcceptanceTest and AppliedParentAcceptanceTest had every test migrated, so the classes were deleted rather than trimmed.
- scalaOptions: only appliedparent sets `scalaOptions=` (blank), matching the original's empty scalac option list; all others keep the runner default `-Werror`, which the originals passed explicitly. expectConsumerOutputBlank=true on appliedparent was green.
- Waivers: none. Assertions kept in Kotlin: the located-diagnostic test of DefaultArgumentCollisionAcceptanceTest (all of its W/wm/S checks, unchanged) and the eight ASM/extraction tests of ConstructorDefaultGroundTruthTest.
- Residue list for Phase 140 (compile sites that must stay): none in these classes. Remaining `ScalaOracle.compile(` count in the five files is 0.
- Stale references outside this plan's ownership, not touched: `docs/FEATURE_PARITY.md` row "Default and named parameters" cites the deleted DefaultArgumentAcceptanceTest.kt and NamedArgumentAcceptanceTest.kt paths; comments in OperatorOverloadAcceptanceTest, CompanionFactoryAcceptanceTest, CopyPartialApplicationAcceptanceTest, FBoundAcceptanceTest and examples/feature-showcase/README.md mention DefaultArgumentAcceptanceTest by name. They need a doc/comment sweep (Phase 140 or the docs plan).
- Foreign dirty files in the main tree (75 status entries at start and end, IDE reformatting plus others' staged files such as buildSrc/settings.gradle.kts) were not touched; all five test paths this plan edited were clean in the main tree and were refreshed from HEAD (cmp byte-identical to the green worktree copies).

## Deviations from Plan

- [Rule 3 - process] Tasks 1 and 2 were verified with one combined Gradle run (not one per task) because the run is ~4 minutes and both sets are disjoint; two landing commits were still made, one per task.
- No Rule 1/2/4 deviations.

## Commands and times

- Worktree: `git worktree add --detach .../wt-139-02 master` (HEAD e27febbc).
- Gradle run above: 4m12s wall. cases.py + parity_diff.py + manifest_check.py: under 2 s each.

## Commits

- Task 1: `test(139-02): migrate DefaultArgumentAcceptanceTest to plugin-derive fixtures` (23 defarg folders, DefaultArgumentAcceptanceTest.kt deleted; d1f18b10).
- Task 2: `test(139-02): migrate DefaultArgumentCollisionAcceptanceTest, ConstructorDefaultGroundTruthTest, NamedArgumentAcceptanceTest, AppliedParentAcceptanceTest to plugin-derive fixtures` (d8c29ced).
- Task 3: `docs(139-02): summary and manifest`.

## Self-Check: PASSED

All 34 fixture folders exist at HEAD and are byte-identical (cmp) to the worktree copies that ran green; the three deleted classes are absent at HEAD; manifest_check OK; parity unexplained=0.
