---
phase: 178-pins-iface-01-interface-static-forwarders-and-delegated-setters
plan: 01
requirements: [PINS-03]
completed: 2026-11-15
---

# 178-01 Summary: static forwarders on derived interfaces

## Delivered

- A Scala class implementing a derived Kotlin interface called `Greeting.hello$` / `Svc.bar$`, which kotlinc never writes (`NoSuchMethodError`). A new runtime-backing spec, `InterfaceStaticForwarderRuntimeBacking.kt`, adds the `<name>$` static (non-virtual call of the member) for every concrete default method of a derived interface. It runs after all other specs, so members added by default forwarders are covered too.
- The change also touches `RuntimeBackingPass.kt`, `RuntimeBackingSpec.kt`, `RuntimeBackingSpecBuilders.kt` and the sidecar format and codec; `RuntimeBackingPassTest` covers static forwarders for concrete members only, ordering after sibling specs and the sidecar round-trip.
- The fixtures `abstractdefault-...-calls-a` and `-b` were flipped to success first and observed red with the recorded `NoSuchMethodError`s; derived-jar twins `-a-jar` and `-b-jar` were added.
- Legacy jvm-default interfaces (where the body lives in a `DefaultImpls` static) get a static that invokes that body.
- The known-gap budget drops from 62 to 59 together with plan 02 (two pins removed here).
- Merged to `main`.

## Not covered

The delegated generic var setter pin (plan 02). The PR description leaves "Full CI suites" unticked; this summary does not claim a green full CI run.
