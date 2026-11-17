# Phase 222 Plan 03: Narrowed Unit given Summary

`object unit { given Conversion[Unit, kotlin.Unit] }` in `kettle-coroutines-runtime`, verified on a compiled Kotlin fixture (real classfile-read kotlin.Unit signatures).

## Commits
- 91253641b build(222-03): Kotlin test fixture wiring (testCompileOnly stdlib, compileTestKotlin on the Scala test classpath)
- c118e5aa9 test(222-03): failing tests (the committed file also had a lambda syntax error; fixed in the feat commit)
- 3be337db2 feat(222-03): UnitConversion.scala, raw-view oracle classpath property

## Verification
- `:kettle-coroutines-runtime:compileTestScala`: BUILD SUCCESSFUL
- `:kettle-coroutines-runtime:test --tests '*UnitConversionTest*'` default and 3.3.9: BUILD SUCCESSFUL (8 tests)
- 3.10.1/next: CI only

## Settled unverified items from UNIT-RULE.md
- Given works against real classfile-read signatures (Function1 returning kotlin.Unit, kotlin.Unit parameter, `echo[kotlin.Unit](())`).
- BoxedUnit risk is real: an inferred `T = Unit` (`echo(())`) reaches Kotlin as `BoxedUnit.UNIT`; the given does not fire for a type-variable target. Pinned by a characterization test.
- A Kotlin `fun f(): Unit` compiles to `void`, so there is no kotlin.Unit return value to observe.
- No conflict with `halotukozak.kettle.runtime.*` on 3.9.0 and 3.3.9.

## Deviations
- Oracle probes use a new `kettle.coroutines.rawViewClasspath` (test compileClasspath minus scala libs/tasty-query/testkit): the existing oracle classpath carries the derived stdlib where kotlin.Unit is an object.

## Known stubs
None.
