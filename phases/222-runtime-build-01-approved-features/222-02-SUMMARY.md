# Phase 222 Plan 02: Collection converters Summary

`toScalaList/Set/Map` and `toKotlinList/Set/Map` copy converters in `kettle-runtime`, plus opt-in givens in `object collections`.

## Commits
- fa91faeba test(222-02): failing tests (RED: `toScalaList is not a member`)
- a54396ffd feat(222-02): collections.scala

## Verification
- `:kettle-runtime:test --tests '*CollectionsTest*'` default and 3.3.9: BUILD SUCCESSFUL (8 tests)
- `:kettle-coroutines-runtime:test --tests '*CollectionConvertersDerivedJarTest*'` default and 3.3.9: BUILD SUCCESSFUL (3 tests; derived-jar round trip, opt-in negative and positive ScalaOracle controls)
- `:kettle-runtime:checkRuntimePurity`: BUILD SUCCESSFUL
- 3.10.1/next: CI only

## Deviations
- Java-side extension parameters use wildcards (`ju.List[? <: A]`) so a derived `java.util.List[? <: Int]` converts directly.
- No Map/pair given ambiguity observed on 3.9.0 or 3.3.9.

## Known stubs
None.
