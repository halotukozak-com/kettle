# Phase 11: Foundation - Context

**Gathered:** 2026-04-13
**Status:** Ready for planning

<domain>
## Phase Boundary

Phase 11 delivers the gating infrastructure for v2.1 plus three independent skip→generate conversions. Specifically:

1. **ScalaBuiltinShadow** — new SkipReason + filter wired into CodeGenerator (gating dependency for Phases 14 + parts of 11 itself)
2. **DeprecatedOverload → @deprecated generation** — methods marked `@Deprecated` in Kotlin generate as Scala extensions with `@deprecated` annotation
3. **NullableReceiver no-arg → generate** — methods on `T?` receivers with no args generate as `extension (self: T | Null)` blocks
4. **OperatorName / componentN → generate** — `componentN` destructuring methods stop being skipped

**In scope:** FOUND-01..03, ANNO-01..03, NULL-01..03, OPER-01..02 (11 requirements).

**Out of scope (other phases):** BoxingMismatch + ComparatorParam (Phase 12), Facade closure + DET wiring (Phase 13), InlineClassMangledMethod (Phase 14), success gate verification (Phase 15).

</domain>

<decisions>
## Implementation Decisions

### ScalaBuiltinShadow

- **Storage**: hardcoded `Set[(String, String)]` in source (e.g. inside `SkipReason.scala` companion or a new `ScalaBuiltins.scala`). NOT configurable, NOT auto-discovered. Iterate by adding entries when collisions surface.
- **Initial set**: Claude's discretion — start conservative with AnyVal numeric collisions and Object-method collisions:
  - Numeric: `(Int|Long|UInt|ULong|UByte|UShort|Byte|Short|Float|Double, {toInt, toLong, toByte, toShort, toFloat, toDouble, toChar})`
  - Object: `(Any, {toString, hashCode, equals})` — applied to all receiver types
  - Document the set inline so future expansions are obvious
- **Outcome on match**: silent skip categorized as inherent. No stderr WARN line. Method appears in skip report under inherent section.
- **Filter order**: ScalaBuiltinShadow filter runs BEFORE the InlineClassMangledMethod filter. Shadowing dominates attribution: if `UInt.toInt` would shadow `Int.toInt`, the skip reason is `ScalaBuiltinShadow`, not `InlineClassMangledMethod`.

### DeprecatedOverload → @deprecated generation

- **Level handling**: ALL Kotlin `@Deprecated` levels generate (`WARNING`, `ERROR`, `HIDDEN`). User can decide whether to call them. Maximum coverage. No new SkipReason for HIDDEN-level methods.
- **Message field**: Kotlin `@Deprecated.message` verbatim into Scala `@deprecated` message. No transformation, no level prefix, no ReplaceWith expression appended.
- **Since field**: empty string `""`. We don't know the Kotlin lib version that introduced the deprecation; better honest than wrong.
- **Missing message**: if `@Deprecated.message` is empty/absent, use literal `"Deprecated in Kotlin"` as the Scala @deprecated message. Annotation still emitted.
- **Existing `isDeprecatedWithAlternative` filter**: removed — replaced by annotation emission in `buildMethodDef`.

### NullableReceiver no-arg generation

- **Coverage**: ALL ~42 detected nullable no-arg extensions generate as `extension (self: T | Null)` blocks. No whitelist. Compile-test catches any broken cases.
- **Args on nullable receivers**: explicitly OUT OF SCOPE for v2.1 — defer to v3 if demand arises. Keep `parameters.isEmpty` guard in the existing filter logic, just invert the skip into generation.
- **Body**: direct static delegate — no Scala-side null guard. The Kotlin compiled bytecode handles `self == null` internally; Scala-side guard would be redundant and wrong if Kotlin's logic differs.
- **Conflict with non-nullable variant**: Claude's discretion — start by generating BOTH (different signatures should resolve via Scala 3 overload resolution). If compile-test rejects, fall back to skipping the nullable variant with a new `NullableShadowsNonNullable` SkipReason. Decide during execution based on actual compile-test results.

### componentN generation

- **Approach**: narrow `hasOperatorName` predicate so `componentN` methods (component1, component2, …) no longer trigger OperatorName skip. They generate as regular extension methods using their static delegate.
- **Other `hasOperatorName` matches**: `get-*` and `set-*` (with hyphens) are already covered by InlineClassMangledMethod filter (Phase 14). `$`-named lambdas stay caught by LambdaInnerClass. After Phase 11, OperatorName count drops to inherent residual (true Kotlin operator overrides like `plus` that don't have a clean Scala equivalent — these stay skipped).

### Skip report format

- **Layout**: TWO sections in stderr output:
  - `AVOIDABLE SKIPS (target: 0)` — first
  - `INHERENT SKIPS (documented)` — second
- **Per-category detail**: counts + first 3 example method names per category. E.g. `BoxingMismatch: 4 — examples: rangeTo, downTo, until`.
- **Output destination**: stderr only. No file artifact, no per-build output. Continues current behavior.
- **Headline**: final summary line with baseline comparison: `Avoidable skips: N / Baseline (v2.0): 496 / Reduction: X%`. Tracks progress as Phase 11 lands and continues through Phase 15.
- **Categorization mapping** (frozen for v2.1):
  - **Avoidable**: BoxingMismatch, ComparatorParam, PrimitiveArrayAmbiguity, OverloadConflict, MissingFacadeMethod (avoidable subset), MissingFacadeClass (avoidable subset), InlineClassMangledMethod
  - **Inherent**: RawGeneric, NothingType, ObjectMethod, LambdaInnerClass, UnboundTypeParam, InternalOrUnsupported, NullableReceiver (residual after v2.1, e.g. ones with args), OperatorName (residual non-componentN), CompileTestFailure, WrapperCompileFailed, ScalaBuiltinShadow, MissingFacadeMethod (confirmed-absent subset reclassified in Phase 13), DeprecatedOverload (residual if any survive — should be 0)

### Claude's Discretion

- Initial ScalaBuiltinShadow set composition (start conservative, document inline)
- Scala `@deprecated` `since` field value (using `""`)
- Nullable-vs-nonNullable conflict resolution (start with generate-both, fall back to skip if compile-test fails)
- Internal naming (where to put the `ScalaBuiltins` set, helper method names, file organization within `kotlininterop` package)
- Test approach: leverage existing `SkipReportTest`, `SkipReportIntegrationTest`, `CodeGeneratorTest` patterns; add per-category tests as needed

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Project-level
- `.planning/PROJECT.md` — kettle vision, core invariant ("never produces code that doesn't compile"), v2.1 milestone goals
- `.planning/REQUIREMENTS.md` — v2.1 requirement catalog with REQ-IDs (Phase 11 covers FOUND-01..03, ANNO-01..03, NULL-01..03, OPER-01..02)
- `.planning/STATE.md` — current milestone status, decision log
- `.planning/MILESTONES.md` — historical context (v1.0/v1.1/v2.0)

### Research (this milestone)
- `.planning/research/SUMMARY.md` — synthesized research; Phase 11 rationale and risk analysis
- `.planning/research/STACK.md` — confirms no new dependencies; ASM `AnnotationVisitor.visit("message")` for deprecation message
- `.planning/research/FEATURES.md` — measured skip volumes per category; conversion techniques
- `.planning/research/ARCHITECTURE.md` — integration points; Phase 11 component touch points (MetadataReader, CodeGenerator, SkipReason)
- `.planning/research/PITFALLS.md` — `isDeprecatedWithAlternative` inversion bug; ScalaBuiltinShadow over-skip risk; ReplaceWith malformed expressions

### Source files Phase 11 will modify
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` — add `ScalaBuiltinShadow(receiverClass, methodName)` enum case
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — filter chain modifications (lines ~100-208 contain the trackFilter chain); `buildMethodDef` for `@deprecated` annotation emission
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala` — extend `MethodVisitor.visitAnnotation` to capture Kotlin `@Deprecated.message` (and level if useful for future)
- `plugin/src/main/scala/kotlininterop/Model.scala` — add `KotlinExtensionFunction.deprecationMessage: Option[String]` field
- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` — new `toScalaNullable` helper for `T | Null` rendering
- `plugin/src/main/scala/kotlininterop/SkipReport.scala` — restructure to two-section output with baseline comparison

### Source files Phase 11 will reference (read, not modify)
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` — existing dispatch patterns; ScalaBuiltinShadow placement should not interfere
- `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala` — safety net behavior (relevant if nullable-vs-nonnullable conflict surfaces)
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — pipeline orchestration

### Tests Phase 11 will extend or add
- `plugin/src/test/scala/kotlininterop/SkipReportTest.scala`
- `plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala`
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala`

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets

- **`trackFilter` helper** (`CodeGenerator.scala` line 103-109): records `(KotlinExtensionFunction, SkipReason)` tuples as filters drop methods. ALL Phase 11 filter additions/modifications use this helper. Pattern is locked.
- **`isDeprecatedWithAlternative` predicate** (`CodeGenerator.scala` ~line 711-716): currently returns true → method dropped. Phase 11 inverts: if Kotlin `isDeprecated && hasNonDeprecatedAlternative`, mark for `@deprecated` generation instead of skip. Predicate logic is reusable; only the action changes.
- **`MethodVisitor.visitAnnotation` in MetadataReader**: already detects `Lkotlin/Deprecated;` for the `isDeprecated` flag. Phase 11 extends the same visitor's `AnnotationVisitor` to capture `visit("message", value)` payload.
- **`KotlinExtensionFunction.isDeprecated` field** (`Model.scala`): already populated by ASM scan. Phase 11 adds parallel `deprecationMessage: Option[String]` field via the same code path.
- **Two-pass `CompileTestHarness`**: unchanged in Phase 11. Acts as safety net for nullable-vs-nonNullable conflict resolution and any `@deprecated` annotation emission errors.

### Established Patterns

- **Filter chain order matters** (`CodeGenerator.scala` lines 111-206): each `.pipe(trackFilter(...))` runs in source order. Earlier filters claim attribution; later filters only see survivors. Phase 11 inserts ScalaBuiltinShadow filter BEFORE InlineClassMangledMethod filter (line ~120 region).
- **Skip categorization is enum-based, not free-text**: every drop has a typed `SkipReason` constructor. Phase 11 adds `ScalaBuiltinShadow(receiverClass, methodName)`. No string skips.
- **scalameta `Mod.Annot`**: parsed via `"@deprecated(...)".parse[Mod]` per research SUMMARY. Phase 11 emits annotation as `Mod` prepended to the `defDef` mods list. Pattern verified in scalameta 4.15.2.
- **Skip report categorization**: currently aggregates by enum case in `SkipReport`. Phase 11 introduces a category mapping (avoidable vs inherent) — implement as a method on `SkipReason` (e.g. `def isAvoidable: Boolean`) for centralization.

### Integration Points

- **MetadataReader → Model**: extend `KotlinExtensionFunction` model with `deprecationMessage: Option[String]`. Read in MetadataReader, consumed in CodeGenerator's `buildMethodDef`.
- **SkipReason → CodeGenerator filter chain**: new `ScalaBuiltinShadow` case + new `trackFilter` step. Position before InlineClassMangledMethod.
- **CodeGenerator → SkipReport**: extend SkipReport rendering to use `SkipReason.isAvoidable` for grouping, format two sections with examples + headline.
- **CodeGenerator filter removal**: the existing `isDeprecatedWithAlternative` skip step is removed; the predicate logic stays but is consulted from `buildMethodDef` to decide whether to attach the `@deprecated` annotation.
- **CodeGenerator nullable-receiver step**: existing skip at line ~167-171 is inverted; for matching extensions, generate via new render path that uses `TypeMapper.toScalaNullable`.

</code_context>

<specifics>
## Specific Ideas

- The `Set[(String, String)]` for ScalaBuiltinShadow should live near `SkipReason.scala` (e.g., `ScalaBuiltins.scala` in the same package). Comment block explaining the rationale ("v1.1 known limitation: UInt.toInt shadows Int.toInt") and a TODO marker for additions.
- The `since=""` choice for `@deprecated` should be documented in a code comment so future maintainers don't try to populate it without a real source.
- `"Deprecated in Kotlin"` placeholder string should be a `private val` in CodeGenerator (or a package-level constant) — not inlined into multiple sites.
- Skip report's two-section header format suggestion (Claude's discretion — adjust during planning if a clearer format emerges):
  ```
  ━━━ AVOIDABLE SKIPS (target: 0) ━━━
  BoxingMismatch: 4 — examples: rangeTo, downTo, until
  ComparatorParam: 40 — examples: maxWith, minWith, sortWith
  ...
  ━━━ INHERENT SKIPS (documented) ━━━
  RawGeneric: 12 — examples: kotlin/collections/AbstractList, ...
  ...
  ━━━ Avoidable skips: N / Baseline (v2.0): 496 / Reduction: X% ━━━
  ```

</specifics>

<deferred>
## Deferred Ideas

- Args on nullable receivers (1+ params) — defer to v3
- ReplaceWith expression integration into Scala @deprecated message — defer; verbatim message keeps Phase 11 simple
- Auto-discovery of Scala stdlib members for ScalaBuiltinShadow — defer; hardcoded set with iterative additions
- Configurable ScalaBuiltinShadow set via build.sbt — defer; keep generator self-contained
- Per-build skip report file artifact — defer; stderr is sufficient for current workflow
- New `NullableShadowsNonNullable` SkipReason — only added if compile-test surfaces actual conflicts during execution

</deferred>

---

*Phase: 11-foundation*
*Context gathered: 2026-04-13*
