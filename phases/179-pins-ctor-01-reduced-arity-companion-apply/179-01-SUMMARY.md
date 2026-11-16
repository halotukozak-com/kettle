---
phase: 179-pins-ctor-01-reduced-arity-companion-apply
plan: 01
requirements: [PINS-04]
completed: 2026-11-15
---

# 179-01 Summary: reduced-arity companion apply

## Delivered

- The companion `apply` of a class with a defaulted constructor parameter now accepts the reduced arity, so `Point(1)`, `Point(1, 7)` and `new Point(1)` on a data class compile and print the defaulted value. Mechanism: one companion `apply` per reduced primary-constructor overload, built by allocating the root class and calling the kotlinc marker-and-mask constructor; a forwarder to the full-arity constructor alone does not make `Point(1)` compile because scalac reports a missing argument.
- The `ctordefault-new-companion-apply-gap` fixture is flipped to the target and its known-gap marker removed.
- The census row for this pin is removed and the `FidelityReachProofTest` entry that cited it is reworded.
- The known-gaps budget dropped with the flipped pin (main is 61 after the merge).
- Merged to `main` with green CI.

## Not covered

- Omitting a leading and a trailing default at once (`Prefs(fontSize = 20)`) still fails to compile; the pin in `FidelityReachProofTest` stays.
- A plain (non-data) class with a defaulted constructor parameter has no fixture asserting `Sized(1)` through a companion apply.
- Omitting a defaulted argument on a nested-class constructor stays in the census for its own plan.
