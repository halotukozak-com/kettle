---
phase: 213-arrow-extprop-01-extension-property
plan: 02
subsystem: extraction
tags: [extension-property, metadata-frontend, ir-extractor, model]
requires: [213-01]
provides:
  - extension properties extracted as accessor KFunctionDecls in jar mode and IR mode
affects: [213-03, 213-04]
key-files:
  modified:
    - kettle-model/src/main/kotlin/halotukozak/kettle/model/intermediate/KotlinDecls.kt
    - kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataMemberExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataModuleExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/MetadataClassExtractor.kt
    - kettle-compiler-plugin/src/main/kotlin/halotukozak/kettle/plugin/ir/IrModuleExtractor.kt
  created:
    - kettle-metadata-frontend/src/test/kotlin/halotukozak/kettle/metadata/MetadataExtensionPropertyExtractionTest.kt
    - kettle-compiler-plugin/src/test/kotlin/halotukozak/kettle/plugin/IrExtensionPropertyExtractionTest.kt
decisions:
  - "Model option (a): lower to KFunctionDecl; no new model field (jvmMethodName, hasParameterClause, typeParameters, extensionReceiver already suffice)."
  - "Shared lowering extensionPropertyAccessors and result type PropertyExtraction live in the model, used by both extractors."
metrics:
  tasks: 3
  completed: 2026-11-17
---

# Phase 213 Plan 02: Extension property extraction Summary

Both front ends now hand an extension property to the mapper as its accessor functions: a getter named after the property (parameterless, `hasParameterClause=false`) and, for a `var`, a setter `<name>_=` with one value parameter, each with the receiver, the property's type parameters and the real JVM accessor name in `jvmMethodName`.

PR: https://github.com/halotukozak-com/kettle/pull/167 (draft), branch `feat/extension-property-extraction`.

## Commits

- 812d43386 refactor: extractors return `PropertyExtraction`, all callers route both lists (Task 1)
- 4a0c31fa3 test: failing extraction tests in both modes (Task 2, RED)
- 3d154e178 feat: extraction in both modes (Task 3, GREEN)

## Model decision

Option (a). `KFunctionDecl` already carries the JVM name separately (`jvmMethodName`), so no field was added. `KPropertyDecl` KDoc rewritten. `extensionPropertyAccessors(...)` builds getter+setter; setter value parameter is named `value` (fresh against the receiver name `self`).

## RED evidence

- Jar mode: 12 of 13 new tests failed (every extension property refused with "has a receiver type"; reason-text assertions mismatched).
- IR mode: 7 of 9 failed (`NoSuchElementException` / "collection is []"); the two skip guards (renamed getter, contextual) passed by construction.

## Verify (local, targeted)

- `:kettle-metadata-frontend:test --tests '*ExtensionProperty*' '*MetadataMemberExtractionTest*' '*JvmAbiFactThreadingTest*'`: BUILD SUCCESSFUL (13 new tests green).
- `:kettle-compiler-plugin:compileKotlin`, `:kettle-compiler-plugin:test --tests '*ExtensionProperty*' '*IrModuleExtractorTest*' '*ExtensionAcceptanceTest*'`: BUILD SUCCESSFUL.

## Narrowing applied (per SHAPES)

- Jar mode: accessor names only from `getterSignature`/`setterSignature`; missing getter or (for `var`) setter signature skips with a reason. A JVM-renamed getter is therefore included in jar mode (real name read).
- IR mode: accessor with `@JvmName` skipped (name not read in IR). Contextual properties skipped in both modes (contextual check now runs before the receiver handling).
- Not done here: typealias receiver spelling (mapper/emitter concern), `@JvmStatic` in objects (no special handling), `getErrorOrNull$annotations` holder (jar mode reads `KmProperty`, never sees the synthetic method; plan 03 still owes its test).

## Deviations from Plan

1. [Rule 3] The result type `PropertyExtraction` and `extensionPropertyAccessors` are in the model (KotlinDecls.kt, already in files_modified) rather than per-extractor, to avoid duplicating the lowering. Not a new file.
2. Hand-built abstract-getter fixture in the jar test needed `visibility = PUBLIC` (default flags read as INTERNAL); added in the GREEN commit, no assertion changed.
3. The pre-existing test "extension property and contextual property are both skipped" was renamed to say the extension property has no getter signature (it still passes, now for that reason).
4. Existing-test edits were call-site only (`.properties.single()` / `.singleOrNull()` / `.properties.shouldBeEmpty()`).

## Risks for CI

The mapper now receives extension accessor functions it did not see before (parameterless getter with receiver, `name_=` setter). Mapping is plan 03; Arrow/consumer suites on CI may show mapper behaviour for these until then.

## Known Stubs

None.

## Self-Check: PASSED
