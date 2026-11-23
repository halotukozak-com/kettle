# 225-05 Summary

PR: https://github.com/halotukozak-com/kettle/pull/279 (branch feat/reified-suspend-lambda-clone, head 0e2657a7a27af1b27821d511d818ff54c623d747)
Commits: dd55e69b6 (red tests), 0e2657a7a (green).

## Delivered
- AnonymousClassCloner clones kotlinc SuspendLambda; extras appended after the trailing Continuation; kind-6 (typeOf) support via KType extras present only for closures that reach a typeOf marker; nullable marker via the shared typeOfValue helper (Reflection.nullableTypeOf).
- ReifiedClassVariantRewriter passes the extras at call sites and reports typeOf parameters reached inside clones.
- AsmClassFacts.isCloneableClass mirrors the accepted/refused shapes.

## Test counts (XML, per Scala version)
| leg | emitter reified.* | ReifiedMarkerScanTest | ktor/arrow consumer proofs |
|---|---|---|---|
| 3.3.9 | 82/0 fail | 35/0 fail | 6/0 fail |
| 3.9.0 | 82/0 fail | 35/0 fail | 6/0 fail |
| 3.10.1 | 82/0 fail | 35/0 fail | 6/0 fail |
ModuleFacadeRuntimeBackingTest 32/32 (default leg).
Red run before the fix: 20 of 22 emitter rows failed with the refusal "is a suspend lambda, whose state machine a Class field does not fix" (the two control rows passed); 2 of 35 fact rows failed.

## Deviations from the plan
1. Real kotlinc output has suspend lambdas with no `create` at all (the published arrow-raise-ktor-server-resources classes); `invoke` instantiates them. Accepting condition: one constructor, and if a create exists it instantiates only the lambda itself among its own family.
2. The host walker rejected instance field access; the real resources host reads `Ref$ObjectRef.element`. Instance field access on platform/stdlib owners is now accepted in the host variant.
3. Real-request rows live in kettle-tasty-emitter tests (internal API), with test-scope dependencies on arrow-raise-ktor-server(-resources), ktor-server-test-host/resources, kotlinx-serialization-core, kotlin-reflect (file only).
4. No fixture folders (plan specifies none). Jar-mode LIFT (suspend lambda with kinds 1/3/4 only now derivable) is not fixtured here.
5. Two doc/KDoc sentences listing suspend lambdas as refused were updated.

## KTypeOf.nullable measurement (read-only, kotlin-stdlib 2.5.0-Beta2)
`new TypeReference(classifier, args, true)` (what KTypeOf.nullable builds) vs kotlinc `typeOf<String?>()` / `typeOf<List<..>?>()`:
- kotlin-reflect NOT on class path: equal both directions, same hashCode.
- kotlin-reflect ON the class path: NOT equal in either direction and the hashCodes differ (String?: -817068984 hand-built vs -817067754 kotlinc; same for List<Int>?). kotlinc's value is kotlin.reflect.jvm.internal.types.SimpleKType, the hand-built one is kotlin.jvm.internal.TypeReference. Full probe output: probe/Probe.java in this scratchpad.
- `Reflection.nullableTypeOf(Class, KTypeProjection[])` equals kotlinc's in both cases (what clones use).
KTypeOf was not changed.

## Unverified
- No fixture-level (consumer jar twin) check of the newly derivable suspend-lambda functions.
- Plugin-mode (source) behaviour unchanged and untested here.
- Only Kotlin 2.5.0-Beta2 kotlinc output for CloneHosts and the published arrow 2.3.0 jars were measured.
