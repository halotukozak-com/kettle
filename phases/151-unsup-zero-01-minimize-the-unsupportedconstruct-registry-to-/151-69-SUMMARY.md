---
phase: 151
plan: 69
subsystem: reified
tags: [reified, default-parameters, singleton-lambda]
requires: [151-64, 151-68]
provides: reified functions with default-valued parameters lifted
key-files:
  modified:
    - kettle-mapper/src/main/kotlin/halotukozak/kettle/mapper/FunctionMapping.kt
    - kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/reified/ReifiedClassVariantRewriter.kt
    - kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/reified/AnonymousClassCloner.kt
    - kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
    - kettle-metadata-frontend/src/main/kotlin/halotukozak/kettle/metadata/AsmClassFacts.kt
metrics:
  completed: 2026-11-17
---

# Phase 151 Plan 69: Reified widening 4 Summary

Reified functions with defaults are lifted: the `$default` body is rewritten into a module-facade helper taking the ClassTags before the mask, and singleton default lambdas are cloned per call. PR: https://github.com/halotukozak-com/kettle/pull/149 (RED 799a307d1, GREEN 5b6d69ddf).

## What shipped
- Mapper: only vararg reified functions stay refused; default overloads are synthesized with ClassTag parameters.
- Emitter: `$default` rewritten from the host body (tags inserted between real parameters and mask, three-band slot map); each default overload calls the helper. Sidecar suffix `reified` on a default forwarder.
- Cloner: a `GETSTATIC X.INSTANCE` of a singleton lambda is replaced by `new X$ct(tags)` (field and `<clinit>` dropped, constructor opened). Instantiation-reached singletons stay refused.
- Metadata scan checks the `$default` variants too.

## Evidence
- Real kotest-assertions-core jar: ClassTag variants 43 to 51, reified refusals 8 to 1 (`EqOverrides.register`). Run on a JVM: `shouldBeInstanceOf[String](any)()` and block form, `shouldBeAnnotatedWith` default block taken and supplied.
- Tests green: `:kettle-tasty-emitter:test --tests *ReifiedClassVariantRewriterTest` (46), `:kettle-testkit:test --tests *KotestAssertionsCoreRealLibraryConsumerProofTest` (10), `:kettle-metadata-frontend:test`, `:kettle-mapper:test --tests *ReifiedTypeParameterMappingTest`; root ktlintCheck green.

## Deviations
- Singleton default lambdas (`block = {}`) threw `ExceptionInInitializerError` at runtime on the replayed `INSTANCE`; handled by the per-call clone above (scope kept inside the reified lane).

## Still failing after this lands
typeOf, jackson TypeReference, reified member functions, suspend lambdas, vararg reified functions, singleton lambdas reached by instantiation, `EqOverrides.register`.

## Not run
Re-measurement of the other four libraries, full fixture suites (CI only), Scala legs beyond the default 3.9.0 for the new fixtures. UNSUP-ZERO-01 not ticked.

## Docs edits wanted
REIFIED_TYPE_PARAMETER KDoc/text in UnsupportedFeature.kt, docs/FEATURE_PARITY.md and SUPPORT.md counts, counts quoted by plans 37 and 39.
