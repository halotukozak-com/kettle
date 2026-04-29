# Phase 31: Null-Aware With-Args Extensions - Context

**Gathered:** 2026-04-29
**Status:** Ready for planning

<domain>
## Phase Boundary

Refine the CodeGenerator filter that currently rejects ALL nullable-receiver+with-args methods (`Option.when(ext.receiverType.isNullable && ext.parameters.nonEmpty)(SkipReason.NullableReceiver)` at `CodeGenerator.scala:193`). After Phase 30 wired the 10 `ArraysKt___ArraysJvmKt` inline-only cases to runtime shim path (NullableReceiver count: 16 → 6), the remaining 6 are:

- 4 UArray `contentEquals` mangled JVM statics on `UArraysKt___UArraysKt` (`contentEquals-KJPZfPQ`, `contentEquals-lec5QzE`, `contentEquals-kV0jMPg`, `contentEquals-FGO6Aew`)
- 2 CharSequence `contentEquals` overloads on `StringsKt__StringsJVMKt` (`contentEquals(CharSequence, CharSequence): Boolean`, `contentEquals(CharSequence, StringBuffer): Boolean`)

These all have **real JVM statics** (verified via Phase 19.1 SKIP-INVESTIGATION.md). The fix is to ALLOW nullable-receiver+with-args emission when the JVM static actually exists.

Within scope: refine the filter to permit emission; emit `extension (self: T | Null) def contentEquals(other: T | Null): Boolean` blocks; route UArray cases through WrapperGenerator relay (same pattern as Phase 29 mangled-name dispatch); route CharSequence cases through CodeGenerator standard extension emission.

Out of scope: contentEquals on the 10 `ArraysKt___ArraysJvmKt` typed array variants (covered by Phase 30 runtime shims); generic null-aware with-args support beyond contentEquals (no other use cases in current 4-jar production scope); modifying `hasOperatorName` filter (locked from prior phases).

</domain>

<decisions>
## Implementation Decisions

### Filter refinement strategy

- Current filter at `CodeGenerator.scala:193`: `Option.when(ext.receiverType.isNullable && ext.parameters.nonEmpty)(SkipReason.NullableReceiver(ext.name))`
- Refinement: relax to ONLY skip when no JVM dispatch path exists. Once the runtime shim path (Phase 30) and WrapperGenerator relay path (Phase 29) handle the hard cases, the remaining 6 cases have real statics and can emit
- Practical refinement options (planner decides):
  1. Remove filter entirely — all nullable-with-args attempt emission; failures fall to compile-test net
  2. Add allowlist of `(containingClass, methodName)` tuples that pass through
  3. Re-architecture: change filter to `isNullable && noStaticsExist` — but distinguishing "static exists" requires bytecode pass already done elsewhere
- **Locked decision**: option 1 (remove the blanket filter) — let compile-test catch any genuine issues. The 10 ArraysKt___ArraysJvmKt cases from Phase 30 are already handled by `missingJvmClassMethods` so they won't accidentally reattempt emission

### UArray contentEquals dispatch

- 4 mangled JVM statics on `kotlin/collections/unsigned/UArraysKt___UArraysKt`:
  - `contentEquals-KJPZfPQ(int[], int[]): boolean` (UIntArray)
  - `contentEquals-lec5QzE(long[], long[]): boolean` (ULongArray)
  - `contentEquals-kV0jMPg(byte[], byte[]): boolean` (UByteArray)
  - `contentEquals-FGO6Aew(short[], short[]): boolean` (UShortArray)
- These need mangled-name reflection dispatch — same pattern as Phase 29 WrapperGenerator relay
- Route through WrapperGenerator opaque-receiver relay (extend `generateOpaqueOperatorRelays` from Phase 29 to also emit `contentEquals` per mangled JVM name)
- OR: route through CodeGenerator with bytecode-derived JVM name lookup (more general but more work)
- **Locked decision**: extend Phase 29's `generateOpaqueOperatorRelays` — already has the mangled-name dispatch infrastructure; add a `contentEquals` emission alongside `apply`/`update`. Receiver: `_root_.kotlin.UByteArray | Null` (Scala 3 union with opaque type)

### CharSequence contentEquals dispatch

- 2 real JVM statics on `kotlin/text/StringsKt__StringsJVMKt`:
  - `contentEquals(CharSequence, CharSequence): Boolean`
  - `contentEquals(CharSequence, StringBuffer): Boolean`
- Route through CodeGenerator standard extension emission (no mangled name; standard JVM static dispatch via `JvmName`-resolved class call)
- Receiver: `extension (self: CharSequence | Null) def contentEquals(other: CharSequence): Boolean` and `def contentEquals(other: StringBuffer): Boolean`

### Null contract semantics

- Same as Kotlin: `null.contentEquals(null) == true`; either-side-null returns false
- Pre-check in extension body before delegating to JVM static
- Pattern (CharSequence example):
```scala
extension (self: CharSequence | Null)
  def contentEquals(other: CharSequence | Null): Boolean =
    if self == null && other == null then true
    else if self == null || other == null then false
    else StringsKt__StringsJVMKt.contentEquals(self, other)
```

### Generator emission shape

- Plugin emits null-aware with-args extension blocks as part of standard generated extensions (not runtime shim path)
- The compile-test gate must accept these — Scala 3 allows `extension (self: T | Null)` with parameters; no special syntax required
- For UArray case via WrapperGenerator relay: extension on `_root_.kotlin.UByteArray | Null` with mangled-name reflection dispatch matching Phase 29 pattern

### Test surface (per memory rule: generous)

- Plugin: assert filter refinement no longer rejects the 6 cases (`grep` for absence of NullableReceiver entries in pipeline diagnostic for these 6 specific containingClass+name pairs)
- Plugin: assert WrapperGenerator emits `contentEquals` in UArray relay files; assert CodeGenerator emits CharSequence `contentEquals` in StringsKt extension file
- Runtime: ≥ 20 munit tests covering null/non-null × structural-equal/different across the 6 cases
- Example: integration test using `someUByteArray.contentEquals(otherUByteArray)` and `someCharSequence.contentEquals(otherCharSequence)` to confirm end-to-end

### Threshold tightening

- SkipReductionTest SKIP-08e NullableReceiver: `<= 6` → `== 0` (atomic close-out for Phase 31)
- After Phases 30 + 31, all 16 NullableReceiver cases are accounted for: 10 inherent (runtime shim — MissingFacadeMethod) + 6 generated (with this phase)
- PostPhaseAvoidableThreshold: 28 → 22 (drops 6)

### Claude's Discretion

- Whether to merge UArray contentEquals into existing `kotlin_interop_uXArrayOps_relay.scala` files or create new `_contentEquals` relay files (single file is fine; merge if no naming collision)
- Whether to use `inline def` for null-aware extensions (verify Scala 3 union-type extension supports inline)
- Test file naming and grouping
- Order of compile-test runs (UArray relay first since it depends on Phase 29 infra)

</decisions>

<canonical_refs>
## Canonical References

### Skip taxonomy
- `.planning/phases/19.1-skip-reason-reduction/SKIP-INVESTIGATION.md` §"NullableReceiver" Subgroup B (lines 273-287, 4 UArray cases) and Subgroup C (lines 288-298, 2 CharSequence cases) — full case-by-case with javap-verified JVM statics

### Phase 29 infrastructure (extend)
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` `generateOpaqueOperatorRelays` (added in Phase 29-01 commit 7093993) — UArray opaque-receiver relay path with mangled-name reflection dispatch; Phase 31 extends this to also emit `contentEquals` per UArray
- `runtime/src/main/scala/kotlin/collections/ArrayContentEqualsSyntax.scala` (Phase 30 hand-written shims) — pattern for `Array[X] | Null` extensions; UArray will follow the same null-pre-check shape but with mangled-JVM dispatch

### CodeGenerator filter chain
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` line 193 — current `Option.when(ext.receiverType.isNullable && ext.parameters.nonEmpty)` filter that this phase removes/refines
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` line 198 — Phase 30's `missingJvmClassMethods` guard added in Phase 30-02; do NOT regress this guard

### Skip-reduction gate
- `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` SKIP-08e — currently `<= 6` after Phase 30; Phase 31 tightens to `== 0`
- `MilestoneGateTest.scala` GATE-01a threshold `<= 28` post-Phase-29; Phase 31 reduces to `<= 22`

### Project rules
- `/Users/bkozak/.claude/projects/-Users-bkozak-IdeaProjects-kettle/memory/MEMORY.md`

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- **Phase 29 `generateOpaqueOperatorRelays`** at `WrapperGenerator.scala`: Phase 31 extends this to emit `contentEquals` blocks per UArray with same mangled-name reflection dispatch
- **Phase 30 `ArrayContentEqualsSyntax.scala` pattern**: Null-pre-check + delegate-to-JVM-static shape; UArray contentEquals follows but with reflection invoke instead of direct static call
- **Phase 30 `missingJvmClassMethods` guard** (`CodeGenerator.scala:198`): Already filters out the 10 ArraysKt___ArraysJvmKt cases before NullableReceiver filter; Phase 31's filter refinement composes correctly with this guard

### Established Patterns
- **Null-aware extension emission**: Scala 3 `extension (self: T | Null)` with parameters works (per v2.1 NULL-01..03 no-args path). No special syntax for with-args case
- **Mangled JVM name reflection dispatch**: Phase 29 pattern — `_cls.getDeclaredMethods.find(m => m.getName == "$jvmName" && m.getParameterCount == $totalJvmParams).get; setAccessible(true); invoke(null, args)`

### Integration Points
- **CodeGenerator filter chain**: Phase 31 modifies line 193 — must compose with Phase 30's `missingJvmClassMethods` guard at line 198. Plan-phase decides exact shape (likely keep guard at 198, refine 193 to allow with-args through)
- **WrapperGenerator opaque-receiver relay**: Phase 31 extends Phase 29's emission to add contentEquals per UArray
- **CompileTestHarness**: Generated extensions go through compile-test; null-aware with-args blocks must compile cleanly
- **MilestoneGateTest GATE-01a**: Threshold update from 28 to 22 in Phase 31 close-out (not a separate plan but threshold-flip task)

</code_context>

<specifics>
## Specific Ideas

- The Phase 30 auto-fix added `&& !missingJvmClassMethods.contains(...)` guard that composed correctly with Phase 31's needs. The guard means refining line 193's filter doesn't accidentally re-attempt emission for the 10 ArraysKt cases — they remain inherent
- Plan 31-01 (UArray contentEquals via WrapperGenerator) and Plan 31-02 (CharSequence contentEquals via CodeGenerator) are architecturally distinct — different code paths, can run as parallel waves
- The threshold flip (SKIP-08e to == 0) and MilestoneGateTest update (GATE-01a to <= 22) should be a separate gate-flip plan that runs last (Wave 3)

</specifics>

<deferred>
## Deferred Ideas

- **Generic null-aware with-args support beyond contentEquals**: Filter refinement opens this surface but no other 4-jar production scope cases need it. Future jars may surface more — covered by removing the blanket filter
- **Inline def optimization**: Defer to planner per Scala 3 union-type extension constraints
- **Bytecode-derived JVM-static-existence detection in filter**: Cleaner architecture (filter checks if static exists rather than allowlist) but more work — defer to v3

</deferred>

---

*Phase: 31-null-aware-with-args-extensions*
*Context gathered: 2026-04-29 (autonomous mode — milestone-locked decisions; Claude-proposed paths)*
