# 209-03 Summary

PR: https://github.com/halotukozak-com/kettle/pull/297 (branch feat/reified-companion-instance-members, head ee2f04262260548d3e5aab5548ac6a7660f8b3db), merged as 6f4fb661a. Main run 45588710623 on 6f4fb661a: success.

## Delivered
- A reified function that is a final, non-suspend instance member of an object or companion derives a ClassTag or KTypeOf variant (ModuleFacadeRuntimeBacking reaches the host through the object INSTANCE or the outer class's companion field; ReifiedClassVariantRewriter stores the instance host into local 0; DefaultForwarderRuntimeBacking accepts instance receivers; `reifiedClassVariantParams` allows object/companion members that are not suspend).
- Second blocker found and fixed: MetadataClassExtractor passed the host-bytes lambda to the wrong parameter, so class members never received marker facts. The generic refusal text hid it.
- Fixtures reified-companion-member and reified-companion-member-jar (T::class, is T, typeOf isMarkedNullable, sibling companion call, defaulted parameter), green on Scala 3.3.9, 3.9.0, 3.10.1; red before the change.

## Measured on real arrow 2.3.0 jars (reified refusals, before to after)
- arrow-core 1 to 0 (`Companion.catchOrThrow`), arrow-optics 1 to 0 (`Companion.instanceOf`), arrow-raise-ktor-server 41 to 38 at that point (`Response.Companion.Response/payload/invoke`).
- Re-measure on origin/main 6f4fb661a: reified refusals left are raise-ktor-server 2 and optics-reflect 1.

## Deviations from the plan
1. Negative control `unsup151-19` (reified member of a nested OBJECT) now derives, which is correct for an object; the fixture was renamed `unsup151-19-control-nested-class-reified-member` and made a plain nested class, which still refuses. The plan's wording kept the nested object refused.
2. No source-lane widening for `catchOrThrow` (Task 3 optional); plugin-mode behaviour of this path not covered beyond the plugin fixture.
3. `Companion.instanceOf` carries no marker itself, so it was not exercised end to end.

## Unverified
- No real arrow call run end to end for the companion members (refusal counts and fixtures only).
- Full :kettle-compiler-plugin:test was not rerun in full after the control rename (only the control and new fixtures); CI on the PR was green.
