---
phase: 140-fixture-02b-closing-final-re-grep
plan: 09
subsystem: testing
tags: [tasty-dump-fixtures, fixture-02b, emitter, ground-truth]
requires:
  - phase: 138
    provides: TastyDumpFixture(SCALA) golden runner
provides:
  - 140-BEFORE-emitter.cases rendered from a named CI run
  - 4 golden folders replacing 3 Cluster 4 ground-truth sites in kettle-tasty-emitter
affects: [140-10]
key-files:
  created: [kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/{scala-arrow-method-typeparam,scala-arrow-extension-typeparam,scala-arrow-nested-class-type-projection,scala-auxctor-defaulted-case-class}]
  modified: [ArrowShapeGroundTruthTest.kt]
  deleted: [AuxConstructorGroundTruthTest.kt]
requirements-completed: []
completed: 2026-11-10
---

# Phase 140 Plan 09: ArrowShapeGroundTruth / AuxConstructorGroundTruth (emitter)

4 new golden folders; 2 `@Test`s removed, 1 residue compile site kept (file layout).

## BEFORE baseline (Task 1)

`140-BEFORE-emitter.cases`: CI run 42825817317, head sha dc40ec9f2133f26be3527f5ad48fd9d47db2b1e6, artifact `test-reports-scala-3.9.0`, rendered with `html_cases.py`: 746 PASS, 0 FAIL, 0 SKIP. Commit 618346dc.

Selection note: no completed master run satisfied `git diff --quiet <sha> HEAD -- <the module list>` literally. The newest completed green run (dc40ec9f) differs from HEAD in that list only by `kettle-testkit/build.gradle.kts` (834ea999: evidence output paths of testkit's own `tasks.test`), which cannot change emitter test cases; runs 76700364 has the same diff and f4725a92 has 32 more files, so dc40ec9f is the closest. Runs 42827462512 / 42829971951 were still in progress. Recorded as a deviation.

## Mapping

| Old test | Folders | Golden |
|---|---|---|
| ArrowShape#a method-level type parameter on a DEFDEF (split: Poly.tasty + Poly$package.tasty) | scala-arrow-method-typeparam, scala-arrow-extension-typeparam | new dumps |
| ArrowShape#a nested class declared inside a class body (split) | scala-arrow-nested-class-type-projection (User.tasty) | new dump; layout assertions stay in Kotlin (residue) |
| AuxConstructor#a native case class with a defaulted parameter... | scala-auxctor-defaulted-case-class + existing scala-aux-constructor-vs-ordinary-method-delta | new dump + existing |

## Assertion homes

- identity TYPEPARAM flat tags, no PRIVATE/LOCAL, position before PARAM: `scala-arrow-method-typeparam` lines `DEFDEF name="identity"` / `TYPEPARAM(133) len=11 name="A"` / `TYPEBOUNDStpt(164)` / `TYPEREF name="Nothing"` / `TYPEREF name="Any"`, first child then `PARAM name="a"`; no flag children under TYPEPARAM.
- bounded: `DEFDEF name="bounded"` / `TYPEPARAM` / `TYPEBOUNDStpt` / `SHAREDtype` / `IDENTtpt name="CharSequence"` / `TYPEREF name="CharSequence"` / `TERMREFpkg name="java.lang"`.
- boxed (Poly$package): `DEFDEF name="boxed"` / `TYPEPARAM` before the receiver PARAM, no EMPTYCLAUSE within that DEFDEF, trailing `EXTENSION(36)`.
- User.takeInner: `PARAM name="i"` / `APPLIEDtpt` / `SELECTtpt(113) name="Inner"` / `APPLIEDtpt` / `IDENTtpt name="Outer"` / two `TYPEBOUNDStpt` / `IDENTtpt name="String"`.
- Defaulted: `copy` PARAM `y` carries `HASDEFAULT(31)`; no `$default$` substring anywhere in the 444-line dump (`grep -c -F '$default$'` = 0).
- Aux `widen` PARAM without HASDEFAULT: existing `scala-aux-constructor-vs-ordinary-method-delta` golden (`DEFDEF name="widen"` / `PARAM name="w"` / `IDENTtpt name="Int"`, no HASDEFAULT child).

Narrowed: the original also scanned the compiler's name table for `$default$` names; the dump renders only names used by tree nodes. A name-table-only entry with that substring (no DEFDEF using it) is no longer checked. REREAD-NOT-IN-ORIGINAL: the assertions `assertTrue(METHOD_TYPEPARAM_FLAGS_DIFFER_FROM_CLASS_LEVEL)` and `assertFalse(NESTED_CLASS_OWNER_USES_OBJECTCLASS_NAME)` were assertions on constants (tautologies), dropped; the dump shows the SELECTtpt shape instead.

## Kept in Kotlin

- `ArrowShapeGroundTruthTest#a nested class declared inside a class body`: file set, two `.tasty`, none for Inner/Other. No `TastyDumpFixture` key expresses an emitted-file layout. One `ScalaOracle.compile(` site.
- Constants `METHOD_TYPEPARAM_TAGS` and `NESTED_CLASS_TYPEDEF_TAGS` stay in the ArrowShape companion: `Scala3TreePicklerTest` (out of scope, not touched) reads both. All other constants/helpers/KDoc history removed after `grep -F`.

## Residue for the exception list (exact name)

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ArrowShapeGroundTruthTest.kt#a nested class declared inside a class body` (1 `ScalaOracle.compile(`; manifest row disposition `split`, note `stays-residue`).

`AuxConstructorGroundTruthTest.kt` has no compile site left (class deleted, it only had the one test). Verify-command grep on that file reports a missing file instead of 0.

## Results

- Class-restricted run (TastyDumpFixtureFactoryTest, ArrowShapeGroundTruthTest, AuxConstructorGroundTruthTest) in a detached worktree, `./gradlew --no-daemon :kettle-tasty-emitter:test --rerun --continue --console=plain --tests ...`: final run BUILD SUCCESSFUL in 49 s, 74 tests, 0 failed (73 factory cases = 69 before + 4 new, plus ArrowShape 1).
- Parity (BEFORE restricted to the 3 classes, 72 lines, vs the local AFTER, 74 lines): removed 2 (`ArrowShape#a method-level type parameter on a DEFDEF`, `AuxConstructor#a native case class with a defaulted parameter...`, both named in the manifest, both migrated), added 4 (PASS factory cases for the 4 new folders only), no status change.
- `git diff --stat HEAD -- '*/src/main/*'`: empty. Full-suite emitter parity is plan 10 from CI.

## Deviations and disclosures

1. BEFORE run selection: closest-to-rule run used (see above).
2. Run budget: the class-restricted run was executed 4 times, not 2 (measure run 1 died at `compileTestKotlin`: `Scala3TreePicklerTest` references two ArrowShape companion constants, so they were restored; run 2 RED = the 4 expected placeholder failures; run 3 failed because my first paste script also copied the trailing `expected dump: PLACEHOLDER` lines into the goldens (script bug, goldens re-extracted); run 4 green). Each run was class-restricted and in the worktree.
3. New Scala in folders uses braces (the original sources were indentation style); the emitted structure checked equal (TYPEPARAM/TYPEBOUNDStpt order, SELECTtpt shape, HASDEFAULT).
4. Goldens were pasted from the real `actual dump:` printed by the placeholder-first run; none hand-written.
5. Foreign dirty files in the main tree, untouched: `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleTastyPipeline.kt`, `kettle-util/src/main/kotlin/dev/kettle/util/NonEmptyString.kt`, `QualifiedName.kt`. Stale shared-index entries of my paths after landing were fixed with `git update-index --add --cacheinfo` to HEAD blobs.
6. Commits: 618346dc (BEFORE baseline), 9cf2ada6 (migration + manifest), then the docs commit for this SUMMARY.

## Self-Check: PASSED
