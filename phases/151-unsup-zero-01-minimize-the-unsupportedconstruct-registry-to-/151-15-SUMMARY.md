# Phase 151 Plan 15: Lift NON_IDENTIFIER_NAME Summary

Declarations whose Kotlin name is not a plain identifier (spaces, hyphens, unicode, backticked names) now derive, with a backing forwarder named by scalac's own JVM name encoding that calls the raw Kotlin method.

## What changed

- kettle-model: `scalaJvmName(NonEmptyString)` (ScalaJvmNames.kt) reproduces scalac's NameTransformer (operator words, `$uXXXX` uppercase hex). 5 unit tests, expected values taken from scalac / SPIKE-A.
- kettle-mapper: both PLAIN_IDENTIFIER refusals removed from FunctionMapping.kt. NON_IDENTIFIER_NAME is now raised only for the bridged shapes forwarders cannot carry (value-class owner, mangled real host name, direct Result bridges, vararg). `resolveOperatorAliasCollisions` refuses an encoded name equal to another member's real JVM name with the same erased parameters, as MEMBER_NAME_COLLISION.
- kettle-tasty-emitter: the private operator encoding table is replaced by the model's `scalaJvmName`; facade forwarders and default forwarders carry encoded names; `buildOperatorAlias` also covers encoded-name members (class, object, companion, interface, abstract class), with INVOKEINTERFACE for interface hosts. The sidecar escapes names with `%20` / `%25`.
- Fixtures (8, plugin and derived-jar modes): unsup151-15-top-level-name, -member-name, -context-param-name (each plus `-jar`), and controls unsup151-15-control-encoded-name-collision and unsup151-15-control-nested-class-name.

## Tests

- RED first: mapper tests (flipped pinned refusals), fixtures failing at base.
- ScalaJvmNamesTest (5, model), NonIdentifierNameBackingSpecTest (5, emitter; written after the implementation, not before), mapper additions in ContextParameterMappingTest (spaced and unicode top-level names, class member, collision refusal, vararg/direct-Result refusal) and one flipped test in KotlinToScala3MapperTest.

## Parity (local, offline)

| Module | Base | After |
|---|---|---|
| kettle-model | 239 | 244, 0 failures |
| kettle-mapper | 467 | 471, 0 failures |
| kettle-tasty-emitter | 830 | 835, 0 failures |

The 8 unsup151-15 fixtures pass locally, as do 35 wider fixtures.

## Still refused after this lands

A non-identifier name on a nested class path segment (for example `Outer.\`Weird name\``) cannot be lifted by forwarders. Measured locally: javap shows `p.Outer$Weird name`; scalac emits `invokestatic p/NKt.make:()Lp/Outer$Weird$u0020name;`; running throws `NoSuchMethodError`. The control fixture pins the refusal ("non-identifier path segment"). Shapes carrying value-class owners, mangled hosts, direct Result bridges or varargs also stay refused as NON_IDENTIFIER_NAME.

## Deviations

- The emitter unit test was written after the implementation (fixtures and mapper tests were test-first).
- The collision refusal uses MEMBER_NAME_COLLISION rather than NON_IDENTIFIER_NAME so the latter stays narrow.

## Known pre-existing failure

ExpectActualDefaultExtractionTest's `fetch` refusal-parity case fails at base since plan 07 lifted suspend plus default (reported by plan 12). It is outside this plan's files and is not fixed here.

## CI-PENDING

Compiler-dependent claims (full fixture set across all pinned compilers, kettle-compiler-plugin full suite) need CI confirmation per RULES section 5.
