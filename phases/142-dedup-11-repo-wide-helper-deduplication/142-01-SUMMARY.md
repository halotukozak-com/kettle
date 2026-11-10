---
phase: 142-dedup-11-repo-wide-helper-deduplication
plan: 01
subsystem: kettle-mapper tests
tags: [dedup, test-support]
requires: []
provides: [kettle-mapper MapperTestSupport (fileWith, mapOne, mapAlias)]
affects: [143-07, 143-08, 143-09]
key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/support/MapperTestSupport.kt
  modified: 16 kettle-mapper test files (see files_modified in the plan)
requirements-completed: []
completed: 2026-11-10
---

# Phase 142 Plan 01: kettle-mapper test helper dedup Summary

One `MapperTestSupport.kt` now holds `fileWith`, `mapOne` and `mapAlias` for all kettle-mapper tests; 20 private copies were removed.

## Verdicts

| Group | Verdict | Copies removed | Target |
|---|---|---|---|
| `fileWith` | CONSOLIDATE | 14 (13 `Fixture.kt` copies + `InnerClassMappingTest` `Inner.kt` variant) | `support/MapperTestSupport.kt` |
| `mapOne` (varargs) | CONSOLIDATE | 4 (KotlinToScala3MapperTest, EnumMappingTest, DataClassMappingTest, SealedMappingTest) | same |
| `mapAlias` | CONSOLIDATE | 2 (TypeAliasMappingTest, PlatformTypeAliasMappingTest) | same |
| `mapOne(decl)` in AbstractPropertyTargetNameTest | KEEP (R-DIVERGE) | 0 | stays private |

`mapped()` is a public production extension (`KotlinToScala3Mapper.kt`), not a test copy, so nothing extra moved.

## Deviations from Plan

**1. [Rule 3 - blocking] `fileWith`/`mapOne` take the package as an explicit first parameter.**
The plan signature `fileWith(vararg classes, fileName = "Fixture.kt")` assumed one shared `PKG`. Each test file declares its own private top-level `PKG` with eight distinct values (`arrow.core`, `com.x`, `kettle.ib`, `kettle.sample`, `kettle.fx`, `kettle.dataobj`, `kettle.enclosingbound`, `dev.kettle.mapper.classfbound`, `dev.kettle.mapper.fbound`), so the constants cannot be moved or imported. The shared signatures are therefore `fileWith(packageName: NES, vararg classes: KClassDecl, fileName: String = "Fixture.kt")` and `mapOne(packageName: NES, vararg classes: KClassDecl)`; every call site passes its own `PKG` (mechanical rewrite, no assertion or fixture change). Bodies are otherwise identical to the deleted copies. 143-07..09 should call `fileWith(PKG, ...)` / `mapOne(PKG, ...)`.

**2. InnerClassMappingTest uses the default `Fixture.kt`.** `"Inner.kt"` appears only in the test's own `loc` literal and the removed helper; no assertion references a file name, so per the plan the default is used.

**3.** KDoc of `NestedTypeReferenceRefusalAcceptanceTest` said it copies the `fileWith`/constant idiom; reworded to "keeps its own package constant" (the helper no longer exists per file). Also removed imports left unused (`KFileDecl`, `KModule`, `Scala3SourceUnit`, ... where no longer referenced).

## KEEP

`AbstractPropertyTargetNameTest.mapOne(decl: KClassDecl)` builds `KModule([KFileDecl(pkg, NES("Fixture.kt"), classes = [decl])]).mapped()` inline instead of `fileWith(*classes).mapped()` (single declaration, lower-case `pkg`); body differs beyond literals, stays.

## Static gates

- `142-near-duplicate-scan.py` + `142-group-check.py --module kettle-mapper --names "fileWith,mapOne,mapAlias"`: `unexplained groups: 0`.
- `grep "fun fileWith|fun mapOne|fun mapAlias"` in kettle-mapper/src/test: only MapperTestSupport.kt plus the kept AbstractPropertyTargetNameTest copy.
- No Gradle/tests run locally (standing rule).
- IDE duplicate-fragment cross-check (`mcp__idea__lint_files`): UNMEASURED, the tool was not available to this executor. Targeted fragments (the identical helper bodies) are gone per the group scan.

## Pending CI run (Task 3 CI evidence not fabricated)

For the orchestrator after push of commit `ab60795b`:

```
gh run list --commit <sha> --json databaseId,conclusion,url
gh run view <id>            # then download the kettle-mapper test report artifact
```

Record tests/failures/skipped for `:kettle-mapper:test` for the run on `ab60795b` (AFTER) and for the CI run on its parent `208ae36e` (BEFORE); they must be equal (no `@Test` was added/removed). Compile risk to watch: imports/`internal` visibility in `dev.kettle.mapper.support` (same module test source set).

## Commits

- `ab60795b` refactor(142-01): share fileWith/mapOne/mapAlias across kettle-mapper tests

Foreign dirty file seen and untouched: `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleTastyPipeline.kt`.
