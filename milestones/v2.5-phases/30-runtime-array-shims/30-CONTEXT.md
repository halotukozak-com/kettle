# Phase 30: Runtime Array Shims - Context

**Gathered:** 2026-04-29
**Status:** Ready for planning

<domain>
## Phase Boundary

10 `contentEquals`/`contentDeepEquals` cases on `kotlin/collections/ArraysKt___ArraysJvmKt` (which are inline-only with no JVM static; per Phase 19.1 SKIP-INVESTIGATION.md they are NullableReceiver Subgroup A — `@kotlin.jvm.JvmName`-annotated inline functions) generate as hand-written runtime extensions on `Array[X] | Null` receivers in the runtime module.

Within scope: 9 `contentEquals` typed array overloads (Byte/Char/Short/Int/Long/Float/Double/Boolean/Object) + 1 `contentDeepEquals` on `Array[Object] | Null`; munit test coverage; generator-side filter wiring so SkipReductionTest accepts these 10 as inherent (their existence in `missingJvmClassMethods` documents the runtime shim path).

Out of scope: UArray contentEquals (Phase 31 — has real mangled JVM statics so plugin-side null-aware emission applies), CharSequence contentEquals (Phase 31 — has real `StringsKt__StringsJVMKt` statics), null-aware with-args support in CodeGenerator filter (Phase 31 — refines `Option.when(ext.receiverType.isNullable && ext.parameters.nonEmpty)` filter).

</domain>

<decisions>
## Implementation Decisions

### Shim location

- File: `runtime/src/main/scala/kotlin/collections/ArrayContentEqualsSyntax.scala`
- Package: `kotlin.collections` — matches Kotlin namespace of the methods being shimmed (precedent: `DurationSyntax.scala` lives in `kotlin/time/`; `ULongRangeSyntax.scala` lives in `kotlin/interop/ulr/`)
- Single file containing all 10 extensions (no per-type-split)

### Receiver shape

- `extension (self: Array[X] | Null)` blocks per typed array — null-aware via Scala 3 `T | Null` union types (consistent with v2.1 NullableReceiver no-args extension precedent)
- 9 typed `contentEquals` extensions on: `Array[Byte] | Null`, `Array[Char] | Null`, `Array[Short] | Null`, `Array[Int] | Null`, `Array[Long] | Null`, `Array[Float] | Null`, `Array[Double] | Null`, `Array[Boolean] | Null`, `Array[Object] | Null`
- 1 `contentDeepEquals` extension on `Array[Object] | Null` (only typed-Object variant has deep-equality semantics; primitive arrays don't recurse)

### Method semantics

- `contentEquals(other: Array[X] | Null): Boolean` — delegates to `java.util.Arrays.equals(self, other)` after null-pair pre-check
- `contentDeepEquals(other: Array[Object] | Null): Boolean` — delegates to `java.util.Arrays.deepEquals(self.asInstanceOf[Array[AnyRef]], other.asInstanceOf[Array[AnyRef]])`
- Null contract per Kotlin: `null.contentEquals(null) == true`; `null.contentEquals(nonNull) == false`; `nonNull.contentEquals(null) == false`
- This matches Kotlin `contentEquals` semantics exactly

### Generator-side wiring

- Add `("kotlin/collections/ArraysKt___ArraysJvmKt", "contentEquals") -> "runtime shim provides extension"` and `("kotlin/collections/ArraysKt___ArraysJvmKt", "contentDeepEquals") -> "runtime shim provides extension"` to `missingJvmClassMethods` in `CodeGenerator.scala`
- Plan-phase decides exact filter shape (single entry per method or one per typed-overload variant — depends on dedup behavior); first attempt: 2 entries (one per method name) since dedup handles overloads
- Effect: SkipReductionTest sees these as inherent `MissingFacadeMethod`, not avoidable `NullableReceiver` — the 10 cases drop from the avoidable bucket

### Method name idempotency

- Method names `contentEquals` / `contentDeepEquals` exist on Scala `Array[X]` already? Verify during planning. If yes (e.g., scala.runtime.ScalaRunTime), the runtime shim must NOT shadow Scala's existing implementation — the `| Null` union receiver typically resolves to the most specific overload, but cross-check
- If conflict: Scala 3 specificity rules will pick the bare-Array version when receiver is non-null Array, and the union-typed shim only when receiver is `Array[X] | Null`. Acceptable.

### Test coverage (per memory rule: generous)

- New file: `runtime/src/test/scala/kotlin/collections/ArrayContentEqualsSyntaxTest.scala`
- ≥ 30 munit tests covering:
  - null + null = true
  - null + non-null = false (both directions)
  - structurally equal (same content, different reference) = true
  - reference different (different content) = false
  - empty + empty = true
  - one empty + one non-empty = false
  - 9 typed array families × ~3-4 cases each + deep-equals special cases (nested arrays)
- Each typed array variant gets at least 3 tests (null-pair, structural-equal, content-different)

### Claude's Discretion

- Single Scala-3 `import scala.language.implicitConversions` not needed (no givens)
- Whether to use `inline def` for performance (likely yes — single-call delegation to java.util.Arrays.equals warrants `inline`; but verify against Scala 3 nullable extension limitations during planning)
- Test method naming convention (matches existing DurationSyntaxTest style)
- Whether to expose deep-equals on primitive Array variants where Kotlin doesn't (NO — match Kotlin's surface; only Object variant has deep semantics)

</decisions>

<canonical_refs>
## Canonical References

### Skip taxonomy
- `.planning/phases/19.1-skip-reason-reduction/SKIP-INVESTIGATION.md` §"NullableReceiver Subgroup A" — full case-by-case for the 10 `ArraysKt___ArraysJvmKt` inline-only cases (lines 259-272: "These methods appear in Kotlin metadata for `ArraysKt___ArraysJvmKt` but NO static method exists in the classfile... `contentEquals` is an `@kotlin.jvm.JvmName`-annotated inline function in Kotlin stdlib that delegates to `java.util.Arrays.equals`")
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` §`isAvoidable` — current `_: NullableReceiver => true` floor; this phase reduces the floor by 10 by routing these to runtime shim path

### Runtime shim precedents
- `runtime/src/main/scala/kotlin/time/DurationSyntax.scala` — 21 hand-written extensions (Long/Int/Double × 7 units); 40-test suite at `runtime/src/test/scala/kotlin/time/DurationSyntaxTest.scala` (DUR-01..05, v2.2)
- `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala` — 26 extensions on ULongProgression/UIntProgression/ULongRange/UIntRange (ULR-RELAY-01..06, v2.3)
- Both files demonstrate the hand-written-runtime-extension pattern with package convention matching the Kotlin namespace of shimmed methods

### Generator-side filter wiring
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` line 162 + filter chain for nullable receiver — `Option.when(ext.receiverType.isNullable && ext.parameters.nonEmpty)(SkipReason.NullableReceiver(ext.name))` is the filter that catches these 10
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` `missingJvmClassMethods` — Phase 30 adds entries here so the 10 are categorized as inherent rather than avoidable

### Skip-reduction gate (downstream impact)
- `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` `SKIP-08e` NullableReceiver threshold — currently `<= 16`; after Phase 30 + Phase 31 it should reach `== 0`. Phase 30 alone reduces by 10 to `<= 6`. Phase 31 closes remaining 6.

### Project rules
- `/Users/bkozak/.claude/projects/-Users-bkozak-IdeaProjects-kettle/memory/MEMORY.md` — global feedback rules

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- **`DurationSyntax.scala`**: Pattern template — single file, package matches Kotlin namespace, extension blocks on multiple receiver types, no implicit conversions, generous munit test counterpart
- **`ULongRangeSyntax.scala`**: Reference for null-relevant receiver patterns; uses Scala 3 type alias bypass for Dotty cyclic refs (not needed here — Array isn't an inline class)
- **`scala.collection.ArrayOps`** (built-in): Provides existing Array operations on non-null Array receivers; the new shim's `| Null` receiver shape disambiguates from these via Scala specificity

### Established Patterns
- **Hand-written runtime extension idiom**: `extension (self: T) def methodName(args): R = body` blocks; `inline def` permitted for single-call delegations; package matches Kotlin namespace (`kotlin.X` for stdlib, `kotlin.interop.Y` for cross-module helpers)
- **munit test layout**: `class XSyntaxTest extends munit.FunSuite { test("...") { assertEquals(...) } }` with branch coverage per logic path

### Integration Points
- **Generator filter** (`CodeGenerator.missingJvmClassMethods`): Phase 30 adds 2 entries; CodeGenerator already handles "missing JVM class method → MissingFacadeMethod inherent skip" correctly
- **SkipReductionTest** consumes `fullPipelineSkipped` from running the actual pipeline; the new entries cause the 10 cases to skip with reason `MissingFacadeMethod` instead of `NullableReceiver`, dropping `NullableReceiver` count from 16 → 6

</code_context>

<specifics>
## Specific Ideas

- This phase adds a single runtime file (`ArrayContentEqualsSyntax.scala`) and a single test file. ~50 LOC + ~150 test LOC. Mechanical work.
- The decision to wire as `MissingFacadeMethod` (inherent) rather than fix-in-place via plugin generator is explicit per CONTEXT.md "Generator wires... so SkipReductionTest accepts them as inherent". The plugin side does NOT learn to emit null-aware extensions for inline-only methods; it just defers to the runtime shim's existence.

</specifics>

<deferred>
## Deferred Ideas

- **Per-typed-array test files**: All 30+ tests live in one file. If file grows unwieldy in v3, can split per primitive type
- **Inline performance optimization**: Whether to use `inline def` for the extensions — defer to planner per Scala 3 nullable extension constraints
- **Generic Array[T] | Null contentEquals**: Out of scope — Kotlin only has 9 typed overloads; matching surface
- **Reflection-fallback path** (if `java.util.Arrays` ever lacks an overload at runtime): not needed; java.util.Arrays.equals has all primitive + Object overloads since Java 5

</deferred>

---

*Phase: 30-runtime-array-shims*
*Context gathered: 2026-04-29 (autonomous mode — locked at milestone-level decisions; Claude proposed defaults)*
