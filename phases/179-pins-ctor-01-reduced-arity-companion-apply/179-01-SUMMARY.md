---
phase: 179-pins-ctor-01-reduced-arity-companion-apply
plan: 01
requirements: [PINS-04]
completed: 2026-11-15
---

# 179-01 Summary: reduced-arity companion apply

## Delivered

- The companion `apply` of a class with a defaulted constructor parameter now accepts the reduced arity, so `Prefs(fontSize = 20)` and `Point(1)` compile and print the defaulted value.
- The `ctordefault-new-companion-apply-gap` fixture is flipped to the target and its known-gap marker removed.
- The census row for this pin is removed and the `FidelityReachProofTest` entry that cited it is reworded.
- The known-gaps budget dropped with the flipped pin (main is 61 after the merge).
- Merged to `main` with green CI.

## Not covered

- Omitting a defaulted argument on a nested-class constructor stays in the census for its own plan.
