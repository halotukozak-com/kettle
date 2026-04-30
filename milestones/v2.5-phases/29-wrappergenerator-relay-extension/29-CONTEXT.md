# Phase 29: WrapperGenerator Relay Extension - Context

**Gathered:** 2026-04-28
**Status:** Ready for planning

<domain>
## Phase Boundary

Extend the existing WrapperGenerator relay path (which already emits hash-mangled arithmetic operators like `plus-WZ4Q5Ns` via `setAccessible(true)` reflection on per-class `_${name}Relay` private objects) to cover **13 OperatorName-mangled inline-class operator statics**:

- 8 UArray get/set: `kotlin.UByteArray.get-w2LRezQ`, `set-VurrAj0`, `kotlin.UIntArray.get-pVg5ArA`, `set-VXSXFK8`, `kotlin.ULongArray.get-s-VKNKU`, `set-k8EXiF4`, `kotlin.UShortArray.get-Mh2AYeg`, `set-01HTLdE`
- 5 Arrow inline-class -impl operators: `arrow.core.NonEmptyList.get-impl`, `arrow.core.AtomicMemoizationCache.get-impl`, `set-impl`, `arrow.core.ConcurrentMapMemoizationCache.get-impl`, `set-impl`

Within this scope: emit Scala extensions on opaque-type wrappers; reuse v2.1 reflection pattern; reuse v2.0 generic-threading pattern. Tighten SkipReductionTest `OperatorName` threshold to `== 0` in this phase.

Out of this phase: NullableReceiver-with-args (Phase 31), MissingFacadeMethod inline-only (Phase 32), Function2 bridge (Phase 33), success gate (Phase 34).

</domain>

<decisions>
## Implementation Decisions

### Receiver type for UArray operators

- Generated `apply`/`update` extensions live on **opaque-type wrappers** (`kotlin.UByteArray`, `kotlin.UIntArray`, `kotlin.ULongArray`, `kotlin.UShortArray`), NOT on bare `Array[Byte/Int/Long/Short]`
- Avoids shadowing Scala built-in `Array[X].apply`/`update`
- Matches v1.1 inline-class precedent (opaque types not AnyVal — opaque-types-not-AnyVal decision in PROJECT.md key decisions)
- **Conflict resolution: N/A** — no bare `Array[X]` extension means no built-in collision possible
- **Phase 31 contentEquals follows same pattern** — null-aware `extension (self: UIntArray | Null)` etc., not `Array[Int] | Null`

### Method names in Scala

- Map Kotlin `get`/`set` operators to Scala `apply`/`update`
- Scala callers write `arr(i)` (apply) and `arr(i) = v` (update) — idiomatic Scala array syntax
- Loses Kotlin name 1:1, but matches receiver-side convention chosen in v1.1 (opaque type wrappers feel like Scala collections to callers)

### UArray opaque wrapper bootstrap

- **Verify Pass 1 detection first** — `MetadataReader.scala:138` uses `Attributes.isValue(kmClass)`; UByteArray/UIntArray/ULongArray/UShortArray are Kotlin `value class` — they should already be detected
- If detection produces wrappers: extend existing relay file (`kotlin_interop_uXArray_relay.scala`-style) with `apply`/`update`
- If detection misses: research finding for the planner; do NOT hard-code UArray classes (would violate "universal generator" principle)
- Outcome belongs in research deliverable (`gsd-phase-researcher`)

### Arrow inline-class detection

- **Trust `isValue` detection uniformly** — NEL already has Pass 1 wrapper (v2.2 NEL-01..06)
- AtomicMemoizationCache + ConcurrentMapMemoizationCache assumed to be Kotlin value classes — same detection path applies
- No special-case allowlists; no hard-coded Arrow class lists

### Generic type threading

- **Reuse v2.0 Result<T> opaque wrapper generic pattern** for NEL.get-impl returning `E`:
  - Emit `extension [E](self: NonEmptyList[E]) def apply(i: Int): E`
- **Same approach for K, V on cache classes:**
  - Emit `extension [K, V](self: AtomicMemoizationCache[K, V]) def apply(k: K): V`
  - Emit `extension [K, V](self: AtomicMemoizationCache[K, V]) def update(k: K, v: V): Unit`
  - Same for ConcurrentMapMemoizationCache

### Mangled-name dispatch

- **Match v2.1 inline reflection pattern verbatim** — no MethodHandle, no caching:
  ```scala
  { val _m = _cls.getDeclaredMethods.find(m => m.getName == "$jvmName" && m.getParameterCount == $totalJvmParams).get
    _m.setAccessible(true); _m.invoke(null, $argsInvoke) }
  ```
- Per-call lookup acceptable for v2.5; performance work is v3 candidate
- Auto-boxing via `Method.invoke` handles primitive wrapping (Int → Integer, Byte → java.lang.Byte etc.) — same as v2.1
- Failure mode on missing method: `NoSuchElementException` from `.find(...).get` — same as v2.1; no clearer-error wrapping

### Relay file location

- **Append to existing `kotlin_interop_${lowerName}_relay.scala`** when wrapper exists
- New per-class files only when wrapper is created fresh (Arrow caches likely; verify in research)

### Test surface

- **All three layers asserted:**
  - **Plugin:** unit tests on `WrapperGenerator` output — assert generated `def apply`/`def update` strings contain correct mangled JVM dispatch
  - **Example:** integration tests via example module — generated extensions compile and integrate with example code; verify NEL/Cache wrappers exist in `example/src/main/scala`
  - **Runtime:** generous munit tests — happy path + bounds (IndexOutOfBoundsException) + null receiver + get/set roundtrip + value range, ~20 tests for the 4 UArray types
- Per memory rule: generous test coverage per phase (positive + negative + edge + integration), not bare RED/GREEN

### Threshold tightening

- **Drop `OperatorName` SkipReductionTest threshold to `== 0` in Phase 29** (atomic gate)
- Failure of phase = clear regression of this requirement
- Phase 34 picks up the global `<= 0` avoidable threshold; per-category counts already maintained per `SKIP-08e`/`SKIP-08f` style

### Claude's Discretion

- Exact Scala signatures for cache `apply`/`update` (order of K/V type params, return type of `update`)
- Whether `update` returns the inserted value or `Unit` (Kotlin `set` returns the previous value via interface contract — verify against generated bytecode)
- Test file naming and grouping
- Relay helper naming if existing pattern needs minor adaptation

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Skip taxonomy and prior investigation
- `.planning/phases/19.1-skip-reason-reduction/SKIP-INVESTIGATION.md` — Full case-by-case analysis of all 13 OperatorName cases including JVM static existence and root cause for each (UArray subgroup A: §"OperatorName", Arrow subgroup B: same §)
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` §`isAvoidable` — Current `_: OperatorName => true` floor + line comments naming "8 UArray + 5 arrow inline; all defer-v3 WrapperGenerator" — the comment that this phase makes obsolete

### WrapperGenerator relay codepath (existing pattern to extend)
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` §lines 97-365 — `generateRelayFiles` method; reflection emission template at lines 283-301 (safe methods) and 333-351 (mangled non-impl methods)
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` §lines 188-209 — `relaySafeTypes` allowlist that constrains relay signatures
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` §lines 167-188 — `stripMangledSuffix` for hash-mangled name normalization

### Inline-class detection
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala` §line 138 — `Attributes.isValue(kmClass)` detection (Phase 29 verifies this catches UArray + Arrow caches)
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala` §lines 144+ — `InlineClassInfo` construction (relevant fields for relay surface)

### Generic-threading precedent (Result<T>)
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` §lines 423-590 — opaque type with type parameters; this is the pattern to reuse for NEL[E] / AtomicMemoizationCache[K, V] / ConcurrentMapMemoizationCache[K, V]

### Skip reduction gate
- `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` §lines 158-163 — `SKIP-08f: OperatorName avoidable count <= 13` test that this phase tightens to `== 0`

### Filter-side constraints
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` §line 162 — `ScalaBuiltins.isScalaBuiltinShadow` (irrelevant for opaque-receiver emission, but noted for understanding why bare `Array[X]` was rejected as a receiver choice)
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` §line 1461 — `hasOperatorName` filter (correct as written; this phase does NOT modify it — relay path bypasses CodeGenerator entirely)

### Project rules
- `/Users/bkozak/.claude/projects/-Users-bkozak-IdeaProjects-kettle/memory/MEMORY.md` — global feedback rules (no semicolons, no `isInstanceOf`, `Option.when`, generous tests, etc.)

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets

- **`WrapperGenerator.generateRelayFiles`** (lines 97-365): Emits `_${name}Relay` private object + `_${name}Interop` extension object. Phase 29 extends `mangledFns` collection to include `get-`/`set-` mangled operators that are currently filtered as `safeFns.isEmpty && mangledFns.isEmpty`-skipped
- **Result<T> opaque wrapper** (lines 423-590): Templated generic threading via `tpDecl`/`underlyingWithTp`; same template parameterized for NEL[E], Cache[K, V]
- **`relaySafeTypes` allowlist** (lines 188-209): Constrains relay signatures to known-safe types — verify Int, Byte, etc. (UArray index/value types) are present; add if missing
- **`InlineClassInfo` data class** (`MetadataReader.scala:17`): Source of `inlineClasses` for WrapperGenerator entrypoint. Relay-eligible classes are filtered from this list

### Established Patterns

- **`setAccessible(true)` reflection per call**: every relay method emits `_cls.getDeclaredMethods.find(...).get; setAccessible(true); invoke(null, ...)` inline. Phase 29 keeps this pattern (no MethodHandle migration)
- **`_root_.kotlin.X` package prefix** to bypass Scala opaque companion (v1.1 decision)
- **Per-class private companion `_${name}Relay`** holds reflection lookups; `_cls = Class.forName("kotlin.UByteArray")` etc.
- **Arrow `NonEmptyList` Pass-1 wrapper exists** (v2.2 NEL-01..06): generated at `runtime/src/main/scala/.../arrow/`-ish path — verify exact location during planning

### Integration Points

- **`InlineClassInfo` → `WrapperGenerator.generate(...)`** (entry from `kotlininterop.Plugin`): Phase 29 changes are confined to `WrapperGenerator` internals; no changes to the call site
- **`CompileTestHarness`** (lines 199+) consumes wrapper files first then extension files (two-pass) — generated relay output must compile cleanly in Pass 1
- **`SkipReductionTest`** consumes `fullPipelineSkipped` from running the actual pipeline — assertion change is a one-line threshold flip
- **Example module** (`example/src/main/scala/`): generated source goes here; integration test asserts `arr(0) = arr(1) + 1` style usage compiles + runs

</code_context>

<specifics>
## Specific Ideas

- "Match existing inline pattern" was chosen 4× in this discussion — strong preference for consistency with v2.1 patterns; the planner should default to mirroring v2.1 unless a concrete blocker is found in research
- Scala-idiomatic `apply`/`update` chosen over Kotlin-name-preserving `get`/`set` — this user values Scala-side ergonomics over Kotlin-name 1:1 correspondence on the surface API (a notable difference from v2.1's "Named + Scala-symbol operator generation" decision which kept BOTH `plus` and `+`)

</specifics>

<deferred>
## Deferred Ideas

- **MethodHandle dispatch optimization** — explicitly v3 candidate; not Phase 29 scope
- **Method-handle caching in private val** — v3 candidate; performance milestone
- **Bare `Array[Byte]`/`Array[Int]` etc. extension emission** — explicitly rejected (shadowing risk); could be reopened if user demand surfaces
- **Kotlin-name preservation (`get`/`set` as well as `apply`/`update`)** — not generated; only `apply`/`update` per this discussion
- **Clearer error messages on missing methods** — match-existing decision; nicer DX is v3+ candidate
- **NonEmptyList.apply (OPARROW-01) full-pipeline integration** — Plan 29-02's operatorImplExtensions correctly emits the apply extension at WrapperGenerator output level (verified by ArrowOperatorWrapperPipelineTest unit test). However, the full 4-jar real pipeline's CompileTestHarness strips the NEL wrapper to a type-alias fallback (`type NonEmptyList[E] = java.util.List[E]`) due to a pre-existing v1.1+ "Not found: type E" compile failure on the Pass 1 wrapper compile (confirmed by Plan 29-06 diagnostic on 2026-04-28: NEL WrapperCompileFailed exists in pipeline output BOTH with and without the becf765 commit). This pre-existing structural NEL wrapper compilation issue is OUT OF Phase 29 scope ("extend WrapperGenerator relay path", not "fix v1.1+ NEL type-alias-fallback bug"). Deferred to v3 — see also OPARROW-01 status DEFERRED in 29-VERIFICATION.md re-verification.

</deferred>

---

*Phase: 29-wrappergenerator-relay-extension*
*Context gathered: 2026-04-28*
