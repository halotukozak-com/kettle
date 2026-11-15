---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 67
requirements: [UNSUP-ZERO-01]
completed: 2026-11-15
---

# 151-67 Summary: reified try/catch replay

UNSUP-ZERO-01 stays unticked; only plan 39 completes it.

## Delivered

- `ReifiedClassVariantRewriter` records `visitTryCatchBlock` and replays the exception table ahead of the body with the same labels. A handler type must be a platform, stdlib or public class; a non-public handler type stays refused (negative control kept). A reified marker inside a handler is an ordinary is-check on the caught value, so the rethrow-if-not-matching shape needed no second mechanism.
- `AsmClassFacts.reifiedMarkersAreSimple` now accepts string-concat `invokedynamic` bootstraps only, matching the rewriter gate. Before this, every string-concat host stayed refused by the mapper although the rewriter already replayed concat.
- Measured on real jars (PR #99): kotest-assertions-core 6.2.6 ClassTag variants 8 to 20 (`shouldThrow` family and `customComparison`), `mapperUnsupported` 47 to 36; arrow-core 2.2.3 reified `catch` (x3) and `recover` backed, runtime-backing skips 4 to 0.
- Tests: `ReifiedClassVariantRewriterTest` (34 tests, real JVM with verifier and `CheckClassAdapter`), `ReifiedMarkerScanTest`, updated `ArrowConsumerProofTest` (the skip allowance is deliberately lowered), `KotestAssertionsCoreRealLibraryConsumerProofTest`. On a real JVM the derived `shouldThrow` passes for a matching exception and fails on none or another type; derived arrow `catch` returns the handler result and rethrows a non-matching throwable.
- Merged to `main`.

## Not covered

Anonymous classes (plan 68), default parameters and `typeOf` (plan 69 and the deferred KType macro).
