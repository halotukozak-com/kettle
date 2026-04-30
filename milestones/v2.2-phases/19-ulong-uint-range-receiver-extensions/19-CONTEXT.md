# Phase 19: ULong/UInt Range Receiver Extensions - Context

**Gathered:** 2026-04-19 (autonomous / Claude's Discretion)
**Status:** Ready for planning

<domain>
## Phase Boundary

Eliminate the 3 `type ULongProgression is not a member of kotlin.ranges` compile errors at `kotlin_ranges_extensions.scala:135/138/139` (confirmed pre-existing by Phase 16 verification) and restore the 16 absent extension methods on `ULongProgression`, `ULongRange`, `UIntProgression`, and `UIntRange` receiver types without (a) adding any of those types to `CodeGenerator.unsupportedReceiverTypes` — per ULR-02 this caused a 194-test regression — and (b) breaking `KotlinMangledOperatorsTest` (32/32 UByte/UShort/UInt/ULong operator tests).

</domain>

<decisions>
## Implementation Decisions

### Phase structure: investigation-first
- **Plan 19-01 (ULR-01):** Investigation spike. Write `ULR-DECISION.md`. Compare:
  - **Option A — TypeMapper deflection:** Map `kotlin/ranges/ULongProgression` → some Scala-representable surrogate so emission doesn't produce `kotlin.ranges.ULongProgression` literal. Risk: receivers cannot be "deflected" without changing what the extension attaches to.
  - **Option B — Extend `hasConflictingKotlinClassfile`:** Remove the `kotlin/ranges/` exclusion at `WrapperGenerator.scala:416` OR add `ULongProgression/ULongRange/UIntProgression/UIntRange` specifically. This routes them through the wrapper/relay path instead of direct extension emission. Risk: wrapper generation for these types may itself fail; UByte/UShort operators that depend on these types through method signatures may break.
  - **Option C — Emission-time filter:** Add a guard at the point of extension emission (analogous to `isSafeForRelay`) that skips ONLY the receiver-type emission when the classfile cannot be read, falling back to a relay/proxy path. This is narrower than Option B.

- **Plan 19-02 (ULR-02..05):** Implementation of the chosen option + tests. Must include:
  - Negative guard: `KotlinMangledOperatorsTest` still 32/32.
  - Positive assertion: `kotlin_ranges_extensions.scala` compiles on clean build (`sbt example/clean example/compile` → 0 errors from Phase 16's 3-error baseline).
  - Method-count assertion: generated method count increases by ≥12 (target 16).

### NEVER add ULong/UInt range/progression to `unsupportedReceiverTypes`
- Documented regression in Phase 14 context: adding these types to that Set caused 194-test regression. Plan verification MUST include a git-grep check that `unsupportedReceiverTypes` is untouched or, if changed, the diff is explicitly whitelisting a different kind of type.

### Surgical-diff constraint
- Whatever option wins, the fix should be ≤ 30 lines of diff in `WrapperGenerator.scala` or `CodeGenerator.scala` (plus tests). If investigation reveals a larger refactor is needed, STOP and split into further plans.

### Claude's Discretion
- Which option wins — depends on actual classfile read behavior in spike.
- Whether `unsupportedReceiverTypes` and `problematicReceivers` need consolidation (currently `problematicReceivers = Set.empty`; if we start using it, that's a scope widening — defer unless necessary).
- Exact form of the test assertion for "≥12 new methods" — planner picks based on what's observable in the generated output post-fix.

</decisions>

<code_context>
## Existing Code Insights

### Key Files
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala:33-46` — `unsupportedReceiverTypes` Set. **Do not add unsigned range/progression types here.**
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala:410-430` — `hasConflictingKotlinClassfile` detection. Currently excludes `kotlin/ranges/` from stdlib detection at line 416. Option B would reverse that.
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala:250-300` — `isSafeForRelay`. Option C would emulate this at the receiver-type level.
- Generated failing output: `example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlin_ranges_extensions.scala:135/138/139` — the 3 offending extensions.

### Existing Tests
- `plugin/src/test/scala/kotlininterop/KotlinMangledOperatorsTest.scala` — 32 tests for UByte/UShort/UInt/ULong operators. Regression guard for ULR-04.
- `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` — avoidable skip thresholds. Generated method count observability.

</code_context>

<specifics>
## Specific Ideas

From REQUIREMENTS.md:
- `kotlin_ranges_extensions.scala` MUST contain ≥12 new extension methods on unsigned range/progression receiver types (target 16: ~6 per Progression type, ~2 per Range type).
- KotlinMangledOperatorsTest MUST remain 32/32 green.
- NEVER use `unsupportedReceiverTypes` for these types — ULR-02 explicit.

The 3 specific errors from Phase 16 sbt run:
```
kotlin_ranges_extensions.scala:135:35 type ULongProgression is not a member of kotlin.ranges
kotlin_ranges_extensions.scala:138:34 type ULongProgression is not a member of kotlin.ranges
kotlin_ranges_extensions.scala:139:40 type ULongProgression is not a member of kotlin.ranges
```

Confirmed root cause in 16-VERIFICATION.md: Scala 3 Dotty classfile reader failing on kotlin-stdlib's `ULong`/`ULongProgression` inline-class metadata. `Cyclic reference involving class ULong` exception during class loading.

</specifics>

<deferred>
## Deferred Ideas

- `ULongArray`, `UByteArray`, `UShortArray`, `UIntArray` receiver extensions — separate class of problem (array types, not range types). If spike reveals they share root cause with range types and the fix is free, include; otherwise defer.
- Any TASTy-level solution — v3 scope per PROJECT.md.

</deferred>
