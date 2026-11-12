# Phase 151 CI fixes: three test pins stale after Phase 151 lifts

First full CI run on the self-hosted runner (run 43228737985, job test-rest) showed 3 failures. All three reproduced
locally with targeted `--tests` (offline, force36 init script, Scala 3.9.0) and all three are stale pins, not
production regressions. Production code is unchanged.

| # | Test | Cause | Verdict |
|---|---|---|---|
| 1 | `JvmDescriptorsTest` "live mapper plus descriptorsOf pipeline erases a Comparable-bounded vararg element" | the fixture put `sortedOf` in a plain class; class members are mapped with `seqForwarded = false` (ClassDefMapping/CompanionSynthesis, 151-16 Array encoding), so the vararg param keeps its host `Array` type, `isVararg = false`, and `descriptorsOf` correctly returns `varargElementInternalName = null` | stale pin |
| 2 | `KotlinxDatetimeConsumerProofTest` "UtcOffset's cross-file factory merge ..." | 151-25 keeps both cross-file same-erasure overloads under the host facade (`UtcOffset$package`, smallest simpleName, merged first, so the declared zero-arg wins). The redundant `UtcOffsetJvm$package` zero-arg copy is now refused once at relocation as "an existing apply already occupies apply()", attributed to the host facade; the old "same erased JVM signature UtcOffset()" entry under `UtcOffsetJvm$package` no longer exists | stale pin |
| 3 | `KotlinxIoCoreRealLibraryConsumerProofTest` "none of the I-O-primitive smoke call sites is skipped or refused" | Sink, Source, FileSystem were refused as sealed-with-unemittable-child; 151-22 (hidden children as private companion classes) and 151-45 lifted that, so `mapperUnsupported` is now empty | stale pin |

## Changes

1. `JvmDescriptorsTest.kt`: the fixture moved to a top-level function (`topLevelFunctions` plus `jvmFacadeInternalName`),
   the one place a Seq forwarder (and thus `varargElementInternalName`) still exists; assertions unchanged.
2. `KotlinxDatetimeConsumerProofTest.kt`: pin now expects exactly one occupied-apply refusal for
   `UtcOffset$package.UtcOffset` and no other `UtcOffset$package.UtcOffset` or `UtcOffsetJvm$package` entry. Caveat: the
   diagnostic no longer names the origin facade, so "the copy (not the declared one) is the one refused" rests on the
   merge ordering above and on the entry count, not on the rendered text.
3. `KotlinxIoCoreRealLibraryConsumerProofTest.kt`: the three-refusal positive control became "no mapper refusal at all".

## Verification

Local, offline, force36: `:kettle-tasty-emitter:test --tests '*JvmDescriptorsTest*'` green;
`:kettle-testkit:test --tests '*KotlinxDatetimeConsumerProofTest*' --tests '*KotlinxIoCoreRealLibraryConsumerProofTest*'`
green (11 tests; both failures reproduced before the edit). The consumer jars were present in the gradle cache.
CI re-run remains the final confirmation.
