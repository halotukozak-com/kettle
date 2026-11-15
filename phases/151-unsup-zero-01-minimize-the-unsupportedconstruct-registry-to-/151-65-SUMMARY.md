---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 65
requirements: [UNSUP-ZERO-01]
completed: 2026-11-15
---

# 151-65 Summary: reified variants through a multifile facade

UNSUP-ZERO-01 stays unticked; only plan 39 completes it.

## Delivered

- `ReifiedClassVariantRewriter` counts the reified markers per method and resolves a multifile facade stub one hop to the `<hostOwner>__*` part class that holds the real body, so a variant is rewritten in the class where the markers live. Before this, the four ClassTag variants of `arrow-core` that go through a facade threw at runtime.
- Unit tests cover the marker count and the stub resolution (3 new tests; 19 and 14 pass in the two affected classes, as reported by the executing agent).
- `ArrowConsumerProofTest` now calls every emitted variant on a real JVM and allows exactly four try/catch skips.
- New fixture `pluginDeriveFixtures/unsup151-65-multifile-reified/`.
- Merged to `main` with green CI.

## Not covered

try/catch bodies, anonymous classes, default parameters and `typeOf` (plans 67 to 69 and the deferred KType macro).
