---
phase: 178-pins-iface-01-interface-static-forwarders-and-delegated-setters
plan: 02
requirements: [PINS-03]
completed: 2026-11-15
---

# 178-02 Summary: unboxing setter for delegated generic vars

## Delivered

- A delegated primitive-bound generic `var` compiles `getValue(): Integer` next to `setValue(int)`. The plain accessor setter (`PlainAccessorRuntimeBacking.kt`) now falls back to the primitive setter and unboxes the argument when the box-typed overload is absent.
- The fixture `ifacedelegmeta-a-delegated-primitive-bound-generic-var-getter` was flipped to success first and observed red with the recorded `NoSuchMethodError`; it now passes.
- `RuntimeBackingPassTest` gained an unboxing-setter test.
- One known-gap pin removed; the budget drop from 62 to 59 is shared with plan 01. The plan named `FunctionMapping.kt` as the edit site; the merged diff fixes it in the emitter's runtime-backing layer instead and does not touch the mapper.
- Merged to `main`.

## Not covered

The interface static forwarder pins (plan 01). The PR description leaves "Full CI suites" unticked; this summary does not claim a green full CI run.
