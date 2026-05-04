# Phase 35: Function3+ Bridge - Context

**Gathered:** 2026-05-04
**Status:** Ready for planning

<domain>
## Phase Boundary

Widen the Function2 bridge already wired up in v2.5 Phase 33 (`isSimpleType` at `CodeGenerator.scala:1299`, `adaptFunctionArg` at line 902, `functionNWrapper` arity 0-22 at line ~1215) to admit Function3..Function22 parameter types in production scope. Verify the existing 4-jar surface (kotlin-stdlib + arrow-core + kotlinx-datetime + kotlinx-io) emits Function3+ extension fns correctly — `javap -p` audit (FEATURES.md) counted 135 unique non-suspend Function3+ fns latently waiting (kotlin-stdlib: 91, arrow-core: 43, kotlinx-io: 1).

In scope:
- Filter widening so arity-3..22 lambda-typed extension fns reach the existing `functionNWrapper` emission
- Verification on existing 4 jars only — KCI joins in Phase 36
- ≥6 munit tests in `example/src/test/scala/KotlinFunction3BridgeTest.scala` covering real production fns
- ≥130-method generated-output delta vs v2.5 baseline

Out of scope (per REQUIREMENTS Out of Scope):
- Suspend Function3+ bridge (Continuation-bridge architecture; v3+)
- arrow-fx-coroutines parZip (suspend-only)
- kotlinx-collections-immutable jar (Phase 36)
- Synthetic Kotlin test fixtures (production surface already covers Function3+)
- `Path.copyToRecursively` test (filesystem-setup heavy; optional)

</domain>

<decisions>
## Implementation Decisions

### Filter widening strategy — `isSimpleType`

Phase 33 widened `isSimpleType` from `arguments.size <= 2` to `arguments.nonEmpty` for the Function2 case but preserved an `ext.isInline` constraint per the original gate (line 1299 reference in REQUIREMENTS FUNCN-01).

**Locked decision:** widen `isSimpleType` to admit Function3..Function22 regardless of `ext.isInline`. Consistent with Phase 31/33 filter-removal pattern (compile-test acts as the safety net). InlineDecompiler still wins on real inline bodies — `decompiledBody.getOrElse(wrappedDirectCall)` short-circuit at line ~852 unchanged.

**Rejected:** allowlist (per-method tuples) or arity allowlist (`arity <= N`) — both invent constraint surface for no measurable benefit. Compile-test catches mis-emissions deterministically.

### Bridge wrapper — `adaptFunctionArg` + `functionNWrapper`

`functionNWrapper` already supports arity 0-22 (verified in REQUIREMENTS FUNCN-02 success criteria). `adaptFunctionArg` at line 902 already routes to it. Phase 33 added the `arity >= 2 && arity <= 22` branch.

**Locked decision:** verify the existing `arity >= 2 && arity <= 22` branch fires for arity 3..22 — no new code path. If `adaptFunctionArg` already covers, the only edit is the `isSimpleType` widening. If a hidden gate exists, document and remove.

### Test fixture

**Locked decision:** real production functions only — `kotlin.collections.foldIndexed`, `reduceIndexed`, `mapIndexed`, `forEachIndexed` (Function3 stdlib), `arrow.core.IterableKt.zip` (Function3..11 arity overloads), `arrow.core.zipOrAccumulate` (Function3..9). No synthetic Kotlin jar built for this phase. Per FEATURES.md MVP — production scope already covers the surface.

**Test file:** `example/src/test/scala/KotlinFunction3BridgeTest.scala` — mirrors `KotlinFunction2BridgeTest.scala` template (13 munit cases pattern).

### Method-count yield assertion

**Locked decision:** assert `≥130-method delta` in MilestoneGateTest or as part of FUNCN-04 verification. Threshold conservative — audit found 135 unique fns. Some may overlap with already-generated overload sets; budget 5-method drift is acceptable.

### Commit cadence

Two-plan split (FUNCN-01 + FUNCN-02 in one plan, FUNCN-03 + FUNCN-04 in second) — atomic plumbing edit + test/verification. Mirrors Phase 33 33-01 / 33-02 split.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets

- `CodeGenerator.scala:902` `adaptFunctionArg` — already routes arity 2..22 to `functionNWrapper` per Phase 33
- `CodeGenerator.scala:1215` `functionNWrapper` — emits `new kotlin.jvm.functions.Function$arity[$anyTypes] { def invoke($params): Any = ... }` for arbitrary arity
- `CodeGenerator.scala:1299` `isSimpleType` — gate currently `arguments.nonEmpty` post-Phase-33 (verify exact predicate)
- `Model.scala:60` `isFunctionType` — predicate that classifies KmType as `kotlin.Function${N}`
- `example/src/test/scala/KotlinFunction2BridgeTest.scala` — 13-munit-case template for FUNCN-03 mirror

### Established Patterns

- v2.5 Phase 33 33-01 plan: 2 line edits to CodeGenerator (`isSimpleType` widen + `adaptFunctionArg` arity branch). Phase 35 mirrors.
- v2.5 Phase 33 33-02 plan: atomic threshold ratchet + new munit test file. Phase 35 mirrors test-only half (no skip-floor ratchet — that's Phase 37).
- Test pattern: import generated extensions, exercise on production receivers (CharSequence, Iterable, Sequence, Path), assert size + per-element correctness.

### Integration Points

- MilestoneGateTest extension count assertion (5-jar version lands in Phase 37; for Phase 35, 4-jar count must rise ≥130)
- SkipReductionTest — no per-jar avoidable change for Phase 35 (Function3+ wasn't classified as skip pre-v2.5; the unlock is pure new emission, not skip-floor reduction)
- KotlinFunction2BridgeTest already validates arity-2 path works post-Phase-33 (verified earlier this session, 13/13 green)

</code_context>

<specifics>
## Specific Ideas

- Test fixtures must use REAL production fns from kotlin-stdlib + arrow-core. No `synthetic-test-fixture-jar` per OOS.
- `Path.copyToRecursively` test is OPTIONAL per FUNCN-03 — filesystem-setup heavy.
- `arrow.core.IterableKt.zip` arity-3 to arity-11 may double-count vs `Sequence.zip` and `Map.zip` — count distinct method *names*, not overload sets, when validating ≥130-method delta.

</specifics>

<deferred>
## Deferred Ideas

- Suspend Function3+ bridge — depends on SUSPEND-01 (Continuation bridge), tracked in REQUIREMENTS Out-of-Scope.
- arrow-fx-coroutines parZip — suspend-only, blocked on SUSPEND-01.

</deferred>
