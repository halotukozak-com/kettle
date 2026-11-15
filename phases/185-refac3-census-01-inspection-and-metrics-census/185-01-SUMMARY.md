---
phase: 185-refac3-census-01-inspection-and-metrics-census
plan: 01
requirements: [REFAC3-01]
completed: 2026-11-15
---

# Plan 185-01 summary: metrics census

## Outcome
- The metrics script already existed at `.planning/tools/code_metrics.py` (tests in `.planning/tools/test_code_metrics.py`, 28 tests for the script; the directory also holds 8 tests for `check_md_links.py`). `python3 -I -m unittest discover -s .planning/tools` from the repo root: Ran 36 tests, OK. Task 1 was therefore not repeated.
- `METRICS.md` was re-measured on origin/main a695335b3 (the earlier version used e9af640e2; main moved by 10 commits). The measuring worktree was a detached clean `git worktree add` under the scratchpad and has been removed.
- No file outside `.planning` was touched; no branch switched, no Gradle run.

## Verified numbers (origin/main a695335b3)
- 180 tracked non-test .kt/.scala/.kts files, 30,743 lines; Kotlin only: 150 files, 25,614 lines (25,486 under src/main).
- 13 files above 500 lines (12 .kt plus kettle-testkit/build.gradle.kts 1384); 70 functions above 40 lines (2 in .kts).
- Largest files: Scala3TreePickler.kt 1774, RuntimeBackingSpecBuilders.kt 1367, Scala3Tree.kt 1050, ModuleFacadeRuntimeBacking.kt 971.
- Pickler functions above 40: defDef 97, pickleClass 60, primaryConstructor 42, classLevelTypeParam 41; RuntimeBackingPass.kt is 495 lines.
- Duplication: `jvmOwnerIsStatic = ` 62 sites (28 true, 30 false, 4 other; 38 lines in RuntimeBackingSpecTest.kt); URLClassLoader in 10 files; `AnnotationNode.value` has one public definition; 0 hand-rolled Scala3TypeRef constants; 0 class-body literal constants in tests; 0 TODO/FIXME; KTypeRef( / Scala3TypeRef( 390 / 364 lines.
- Versus the e9af640e2 run only these moved: RuntimeBackingSpecBuilders 1351 to 1367, Scala3Tree 1040 to 1050, RuntimeBackingSpec 562 to 583, RuntimeBackingSpecCodec 640 to 646, ModuleFacadeRuntimeBacking 969 to 971, FunctionMapping 760 to 750, RuntimeBackingSpecTest `jvmOwnerIsStatic` lines 22 to 38; the 13-file and 70-function counts are unchanged.

## Deviations
- Task 1 skipped (script existed). The plan's `files_modified` lists the script, but it was only run, not changed.
- Pre-existing uncommitted change in `.planning/phases/177-*/CENSUS.md` belongs to someone else and was not staged.
