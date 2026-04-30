# Phase 33: Function2 Bridge - Context

**Gathered:** 2026-04-29
**Status:** Ready for planning

<domain>
## Phase Boundary

2 remaining MissingFacadeMethod cases in production scope:
- `kotlin.text.StringsKt___StringsKt.zip(this: CharSequence, other: CharSequence, transform: (Char, Char) -> R): List<R>`
- `kotlin.text.StringsKt___StringsKt.zipWithNext(this: CharSequence, transform: (Char, Char) -> R): List<R>`

Both require Function2 (`(A, B) -> R`) lambda parameters. The plugin already generates Function0/Function1 bridges — check whether existing `nestedAdapter` infrastructure at `CodeGenerator.scala:1205-1213` (which is parameterized by arity) needs only filter relaxation, OR a true new code path.

In scope:
- Enable Function2 bridge generation/use for zip + zipWithNext
- Reusable: any future Function2-typed parameter automatically generates bridge
- Document Function3+ deferral in PROJECT.md Out-of-Scope

Out of scope:
- Function3+ bridges (no current use cases in 4-jar production scope)
- Suspend function support (separate v3+ milestone)

</domain>

<decisions>
## Implementation Decisions

### Bridge approach

The existing `nestedAdapter` at `CodeGenerator.scala:1205-1213` is parameterized by `arity`:
```scala
s"new kotlin.jvm.functions.Function$arity[$anyTypes] { def invoke($params): Any = $paramName($body) }"
```

It already produces correct Function2/3/N bridges. The blocker is likely:
1. A filter that rejects Function2+ params before reaching emission
2. OR a TypeMapper gap for `(Char, Char) -> R` mapping
3. OR a missing call-site that doesn't invoke `nestedAdapter` for non-Function0/1 cases

Phase research determines exact blocker. Locked decision: minimum-viable change to enable Function2 reaching the existing bridge emission. NO new bridge architecture.

### Filter relaxation strategy

Current filter at `CodeGenerator.scala:1289` allows "Function0/Function1 params for inline". Phase 33 widens this to allow Function2 in select cases (zip/zipWithNext on CharSequence). Approaches:
1. Remove `arity <= 1` constraint entirely — let compile-test catch genuine issues
2. Allowlist (containingClass, methodName, arity) tuples
3. Generalize: support arbitrary arity lambdas IF the bridge emits cleanly

**Locked decision**: option 1 (remove blanket arity<=1 filter) — consistent with Phase 31 filter-removal approach. Compile-test acts as the safety net.

### zip/zipWithNext inline-body handling

Per Phase 19.1 SKIP-INVESTIGATION.md, zip/zipWithNext are inline functions with no JVM static for the Kotlin metadata key — the static exists but only for the Function2-typed signature. Two paths:

A. **Inline-body decomp** (Phase 32 pattern): InlineDecompiler decompiles to a fold-pair-and-map loop body
B. **Direct JVM static call** with Function2 bridge: emit `extension (self) inline def zip(other, transform): List[R] = StringsKt___StringsKt.zip(self, other, new kotlin.jvm.functions.Function2[Char, Char, R] { def invoke(a: Char, b: Char): R = transform(a, b) })`

**Locked decision**: option B — direct JVM static call with bridge wrapper. Reuses existing `nestedAdapter` arbitrary-arity emission. Avoids extending InlineDecompiler with a new fold-pair pattern.

### Receiver and signatures

```scala
extension (self: CharSequence) inline def zip[R](
    other: CharSequence,
    transform: (Char, Char) => R
  ): java.util.List[R] =
  _root_.kotlin.text.StringsKt___StringsKt.zip(
    self, other,
    new kotlin.jvm.functions.Function2[Char, Char, R] { def invoke(a: Char, b: Char): R = transform(a, b) }
  )
```

Same shape for `zipWithNext` (no `other` parameter, `(Char, Char) => R` for adjacent pair).

### Test coverage (memory rule: generous)

- Plugin: assert generated extensions contain Function2 bridge instantiation; assert TypeMapper handles Function2 type correctly
- Runtime: ≥ 10 munit tests covering zip + zipWithNext with various transforms (Int, String, custom data types); empty CharSequence; single-char; mixed types
- Example: integration test using `"abc".zip("123", (c, d) => s"$c$d")` and `"hello".zipWithNext((a, b) => s"$a$b")` to confirm end-to-end

### Threshold update

After Phase 33: MissingFacadeMethod count drops by 2 (was 7 → 2 after Phase 32 → 0 after Phase 33). PostPhaseAvoidableThreshold 17 → 15. MilestoneGateTest GATE-01a 17 → 15. GATE-01b MissingFacadeMethod `<= 12` → `<= 10`.

`SkipReason.MissingFacadeMethod.isAvoidable`: still `true` IF other cases remain in non-production scope; flip to `false` only if 0 across all jars. Phase research confirms.

### PROJECT.md Out-of-Scope update

Add: "Function3+ Kotlin lambda bridges — Function2 covers zip/zipWithNext; higher arities have no current use cases (deferred to v3 if surfaced)" — already in REQUIREMENTS.md v3 list as FUNCN-01.

### Claude's Discretion

- Whether to expose Function3+ bridge generation latently via `nestedAdapter` or restrict at filter (planner picks based on filter shape)
- Test grouping and exact transform examples
- Bridge wrapper anonymous class vs SAM conversion (Scala 3 supports SAM; might emit cleaner code)

</decisions>

<canonical_refs>
## Canonical References

### Skip taxonomy
- `.planning/phases/19.1-skip-reason-reduction/SKIP-INVESTIGATION.md` §"MissingFacadeMethod" cases 3-4 (zip/zipWithNext) — root cause: Function2 bridge gap

### Existing bridge infrastructure
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` lines 1205-1213 — `nestedAdapter` arbitrary-arity FunctionN bridge generator
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` line 1289 — `Allow Function0/Function1 params for inline` filter (likely blocker)
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` lines 882-908 — `generateAdapter` method for context functions / lambdas → Function1

### Bytecode side
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` line 13 — `KtJvmFunctionPrefix = "kotlin/jvm/functions/Function"`
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` line 189 — `FunctionN in metadata → kotlin/jvm/functions/FunctionN on JVM`

### Skip threshold gates
- `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala`
- `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala`

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- **`nestedAdapter` arbitrary-arity bridge** at `CodeGenerator.scala:1205-1213` — emits `new kotlin.jvm.functions.Function$arity[Any, …, Any]` with `def invoke(args): Any = paramName(args.asInstanceOf, …)`. Already supports Function2.
- **Existing Function0/1 emission paths** at lines 882-908 — pattern for plain functions; Phase 33 enables analogous Function2 path

### Established Patterns
- **Filter relaxation precedent** (Phase 31): blanket filter at line 193 was removed; compile-test caught any genuine issues. Same approach applicable here for Function2 filter.
- **Anonymous class lambda bridge** (existing): generated as `new FunctionN[Any, …] { def invoke(...) }`. Scala 3 SAM conversion may produce cleaner code; planner picks.

### Integration Points
- **CodeGenerator emission**: zip/zipWithNext flow through standard extension emission once filter relaxed
- **TypeMapper**: must handle Function2 type signatures correctly (likely already does — `kotlin/Function2` ↔ `(A, B) => R`)
- **CompileTestHarness**: emitted bridge code must compile under -Yexplicit-nulls

</code_context>

<specifics>
## Specific Ideas

- The phase is genuinely much smaller than originally believed if the existing `nestedAdapter` covers Function2 — only filter relaxation needed
- 2-method scope (zip + zipWithNext) suggests 1-2 plans + threshold flip
- Phase 33 is sequential to Phase 32 (per ROADMAP), but waves within can be parallel

</specifics>

<deferred>
## Deferred Ideas

- **Function3+ bridges**: explicitly deferred per FUNC2-04 / REQUIREMENTS.md v3 list (FUNCN-01)
- **SAM conversion optimization**: anonymous-class bridge works; SAM is potential future cleanup

</deferred>

---

*Phase: 33-function2-bridge*
*Context gathered: 2026-04-29 (autonomous mode — milestone-locked)*
