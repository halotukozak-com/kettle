---
phase: 203-idiom-05-value-class-batches
plan: 01
subsystem: testkit, metadata-frontend
tags: [value-class, NonEmptyString, V2]
requires: [202-02]
provides:
  - typed names in testkit class facts and metadata-frontend class facts (PR #178)
key-files:
  modified:
    - kettle-testkit/src/main/kotlin/halotukozak/kettle/testkit/ClassFileFacts.kt
    - kettle-testkit/src/main/kotlin/halotukozak/kettle/testkit/ClassFactsMatchers.kt
    - kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/AsmClassFacts.kt
    - kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataReader.kt
metrics:
  completed: 2026-11-18
  tasks: 3
---

# Phase 203 Plan 01: V2 typed names Summary

V2 migrated to `NonEmptyString`; PR https://github.com/halotukozak-com/kettle/pull/178 (non-draft, not merged), 5 commits on top of the merged pilot, 35 files, +319/-270.

## Scope done

- testkit: `MemberRef` (3 fields), `DeclaredMember` (2), `ClassFacts` (internalName, superName?, interfaces), `hasMethod`/`hasField`, `readAll` key, `referencesFrom` prefix; matchers keep String params at the public assertion API and convert inside.
- metadata-frontend: `KotlinClassFile.internalName`, `Nesting.outerInternalName`, `hostHoldsReifiedMarker` and `reifiedMarkersAreSimple` (jvmName, descriptor), `hasRealDispatchableTwin(declaredName)`. Removed redundant `NES(...)`/`toString()` round trips at two callers.
- Emitter Bridge classes untouched. Internal-name members are `NonEmptyString` now (to be re-typed later).

## Real versus estimated

Declaration sites about 45 against about 49. Call-site fixes were test-only: about 250 lines across 27 test files (emitter 9, compiler-plugin 6, testkit 11, metadata-frontend 3), found by compiler errors; a regex helper wrapped literals in `NES(...)`.

## Silent traps

`interfaces shouldContain "..."` and `superName shouldBe "..."` (kotest generics, compile on `Any`) in 8 files converted by grep. Final grep for string comparisons on migrated fields is clean.

## Deviations

- [Rule 3] `kettle-testkit` `implementation(project(":kettle-util"))` became `api(...)`: test fixtures and consumers could not see `NonEmptyString` otherwise.
- Rebased onto main after the pilot (#177) merged; no conflicts.
- RED commit is a compile-failing test commit (typed expectations against the old String API).

## Predictions

- P1: only mangled signatures (`getOwnerInternalName-_MszpII()`, `component2-_MszpII()`, etc., javap-checked on MemberRef); boxed collection elements as predicted.
- Verified locally: full `compileKotlin`, `compileTestKotlin`, `compileTestFixturesKotlin`; `ktlintCheck`; `:kettle-metadata-frontend:test`; testkit ClassFileFactsTest, ClassFactsMatchersTest, CallSiteMatchersTest, PackageFacadeMatchersTest, NativeScalaRuntimeShapeTest; emitter ClassFileEditorTest, TargetNameAcceptanceTest, RuntimeBackingPassTest.
- Not run locally (CI): all other suites; P2 pass-set comparison, P3 fixtures.
