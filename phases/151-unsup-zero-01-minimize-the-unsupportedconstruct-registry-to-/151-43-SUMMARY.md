# Phase 151 Plan 43: Exclude -impl value-class names from the encoded-name alias path Summary

`buildOperatorAlias` no longer emits a forwarder for the kotlinc-mangled `equals-impl` name, so the 7 VersionSkewConsumerProofTest cases reported by plan 42 pass again.

## Root cause

The mapper adds a JVM-name alias def (`primary.copy(name = jvmMethodName)`) for a member whose `jvmMethodName` differs from its name. For `Meters.equals` that alias is named `equals-impl`. Plan 15 made any unsynthesized def whose name `scalaJvmName` encodes enter `buildOperatorAlias`, and `-` is encoded, so a forwarder `equals$minusimpl(Ljava/lang/Object;)Z` targeting `equals-impl(Ljava/lang/Object;)Z` was built. The real host has only static `equals-impl(int, Object)` and `equals-impl0(int, int)`, hence the skipped diagnostic.

## Fix

`encodedNameForwardDescriptor` returns null when `def.jvmMethodName` ends in `-impl` (one assume line plus KDoc). Authored `@JvmName` names with other non-identifier characters keep the plan-15 behaviour.

## Tests

- New RED-then-GREEN: `NonIdentifierNameBackingSpecTest` "a value class member compiled under a mangled -impl name gets no encoded-name alias" (failed before the fix, passes after).
- Echo.kt: stale `leadingVararg` KDoc now describes the lifted `Array[String]` shape.

## Measured (offline, Scala 3.9.0 force36 init script, base worktree at master 866cab48 vs fix worktree)

| Module / class | Before | After |
|---|---|---|
| :kettle-tasty-emitter:test | 835 tests, 0 failures | 836 tests, 0 failures |
| :kettle-testkit VersionSkewConsumerProofTest | 8 tests, 7 failures | 8 tests, 0 failures |
| :kettle-testkit VarargFixtureTest | 3 / 0 (plan 42) | 3 / 0 |

Verdicts from BUILD lines and JUnit XML only. kettle-testkit was not run as a full suite.

## CI-PENDING

Both Scala legs of the full kettle-testkit and kettle-mapper suites; the mapper module is untouched.

## Deviations from Plan

None - plan executed exactly as written. The fix sits in the emitter builder (as plan 42 proposed), not in the mapper's alias synthesis, so the redundant `equals-impl` facade member in the mapped tree is unchanged.
