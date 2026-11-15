---
phase: 180-pins-companion-01-companion-nested-types-and-real-class-names
plan: 01
requirements: [PINS-05]
completed: 2026-11-15
---

# 180-01 Summary: companion-nested types

## Delivered

- A class, interface or enum declared inside a Kotlin companion (real class `Widget$Companion$Row`) is reachable from Scala as `Widget.Row` / `Widget.Kind`. It is hosted on the Scala companion object under the flat-encoding name `Companion$Row`, so the JVM name is unchanged, with a bare type alias; enums also get a bare-named facade object forwarding `values`, `valueOf` and the entries (`NestedClassRouting.kt`, +103 lines).
- Fixtures `unsup151-54-{class,enum,enum-in-interface}-in-companion` and their `-jar` twins flipped to the target, seen failing first ("not a member of object"), then green. New `CompanionNestedTypeMappingTest` (10 tests).
- Known-gap budget lowered 62 to 54 (8 pins removed, shared with plan 02).
- Merged to `main` as PR #95 (plans 01 and 02 together).

## Not covered

- Objects nested in a companion are hosted under the prefixed name but get no bare alias.
- The `SqldelightRuntimeRealLibraryConsumerProofTest` `QueryResult.Value` pin is unchanged by this fix and stays in the census for Phase 181.
