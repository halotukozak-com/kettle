# Phase 13: Facade Closure + Detection Wiring - Context

**Gathered:** 2026-04-15
**Status:** Ready for planning

<domain>
## Phase Boundary

Phase 13 delivers two distinct workstreams:

**A) Facade closure** — reduce `MissingFacadeMethod` avoidable count from ~46 to <5 by:
- Generating `maxWith`/`minWith` as thin wrappers delegating to `*OrNull` variants
- Using the existing `adaptFunctionArg` helper to unblock `find`/`findLast` on arrays
- Reclassifying ~20 deprecated-and-removed entries under a new inherent `DeprecatedRemoved` SkipReason

**B) Detection wiring** — wire emission for two currently-never-produced SkipReason cases:
- `OverloadConflict` — emit inside `dedup` when a same-signature function is dropped
- `PrimitiveArrayAmbiguity` — emit in `BytecodeVerifier` when >1 static method matches on receiver + arity

**In scope:** FAC-01..04, DET-01..03 (7 requirements).

**Out of scope (other phases / deferred):**
- `zip`/`zipWithNext` Function2 bridge (deferred to v3 or Phase 13.x)
- InlineClassMangledMethod (Phase 14)
- Success gate verification (Phase 15)

</domain>

<decisions>
## Implementation Decisions

### maxWith / minWith generation

- **Strategy**: generate a thin Scala wrapper that delegates to `*OrNull` and returns `T | Null`. Example:
  ```scala
  extension [T](self: java.util.Collection[T]) def maxWith(c: Comparator[? >: T]): T | Null =
    CollectionsKt.maxWithOrNull(self, c)
  ```
- **Naming**: match Kotlin naming (`maxWith`, `maxWithOrNull`, `minWith`, `minWithOrNull`). Consistent with generator's one-to-one mapping principle.
- **Scope**: targets all `maxWith`/`minWith` entries in `missingJvmClassMethods` across CollectionsJvmKt, SequencesJvmKt, and any other affected facades.
- **Return type**: `T | Null` — aligns with *OrNull semantics and Scala 3 explicit nulls.
- **Fallback**: new `SkipReason.FacadeReplacedByOrNull(containingClass, methodName, replacement)` (inherent) for edge cases where the *OrNull variant also isn't available.

### find / findLast on arrays

- **Strategy**: use the existing `adaptFunctionArg` helper to bridge Scala `T => Boolean` lambdas → Kotlin `Function1<T, Boolean>` wrappers. The pattern is already proven for other higher-order methods.
- **Return type**: `T | Null` (find returns null when predicate matches nothing).
- **Target count**: ~18 method instances eliminated (per research FEATURES.md measurement).
- **Failure mode**: if adaptFunctionArg fails on a specific signature, fall back to existing `MissingFacadeMethod` skip — don't force generation.

### Deprecated-and-removed reclassification

- **New SkipReason**: `case DeprecatedRemoved(containingClass: String, methodName: String, sinceVersion: String, replacement: Option[String])`
- **Category**: inherent (isAvoidable → false).
- **Migration**: move ~20 entries from `missingJvmClassMethods` to a new `deprecatedRemovedMethods: Map[(String, String), DeprecatedRemovalInfo]` map. Structure:
  ```scala
  case class DeprecatedRemovalInfo(since: String, replacement: Option[String])
  deprecatedRemovedMethods += (
    ("kotlin/collections/ArraysKt___ArraysJvmKt", "max") ->
      DeprecatedRemovalInfo(since = "Kotlin 1.7", replacement = Some("maxOrNull"))
  )
  ```
- **Scope**: only for JVM-removed cases. Kotlin `@Deprecated` methods that still have a JVM delegate continue through Phase 11's `@deprecated` annotation emission path.
- **Skip report format**: `DeprecatedRemoved: 20 — examples: max (Kotlin 1.7 → maxOrNull), min (Kotlin 1.7 → minOrNull), maxWith (Kotlin 1.7+)`

### OverloadConflict emission

- **Emission site**: inside the `dedup` function in `CodeGenerator.scala` (~line 1173). When a function is dropped because its (name, param types) key is already in `seen`, record `SkipReason.OverloadConflict(methodName)` in the tracking buffer.
- **Winning policy**: Claude's discretion — keep the existing first-seen semantics (`.values.map(_.head)`). No policy change; the skip reason simply surfaces what already happens silently.
- **Generated source comments**: none. Skip report alone carries the info.
- **Tracking buffer**: dedup currently has no access to `skippedMethods`. Option 1 — thread it through. Option 2 — return a `(List[kept], List[(dropped, SkipReason)])` tuple. Claude's discretion during planning.

### PrimitiveArrayAmbiguity emission

- **Emission site**: inside `BytecodeVerifier` where it checks static method ambiguity on receiver + arity.
- **Criterion**: fire when >1 static method in the facade class matches (receiver type, method name, param arity). Discriminator: if receiver is a primitive array (IntArray, LongArray, etc.), emit `PrimitiveArrayAmbiguity`; otherwise emit `OverloadConflict` (reusing the same enum case).
- **Category**: inherent (isAvoidable → false) — when the JVM can't distinguish primitives from boxed forms at the arity level.
- **Target count**: unknown until wired. Could be 0 — that's fine; we document it as reserved and the count stays visible in the skip report.

### Claude's Discretion

- OverloadConflict winning policy (keeping first-seen).
- Threading the skippedMethods buffer into dedup (pass-through vs tuple return).
- Exact sinceVersion strings for DeprecatedRemovalInfo entries (some may need checking against Kotlin stdlib changelogs during execution — use the comment text already in `missingJvmClassMethods` as the source of truth).
- Whether to split into multiple plans (e.g., `13-01 Facade Closure`, `13-02 Detection Wiring`) or single plan — planner decides based on file surface.

</decisions>

<specifics>
## Specific Ideas

- DeprecatedRemovalInfo entries should extract since-version from the existing reason strings in `missingJvmClassMethods` (e.g., "deprecated in Kotlin 1.7" → since = "Kotlin 1.7", replacement = None unless also documented).
- Skip report formatting for inherent `DeprecatedRemoved` should include replacement hints when available: `max → maxOrNull`. Users reading the report should see the migration path.
- When a facade class no longer exists AT ALL (not just a method), it stays under `skipContainingClasses` with `MissingFacadeClass` — not reclassified.
- The `adaptFunctionArg` helper has been proven for other HOF methods; if Phase 13 surfaces new edge cases, capture them in Deferred Ideas for v3 rather than fighting them here.

</specifics>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Project-level
- `.planning/PROJECT.md` — kettle vision and v2.1 active milestone
- `.planning/REQUIREMENTS.md` — FAC-01..04, DET-01..03 requirement text
- `.planning/STATE.md` — current milestone status

### Research (this milestone)
- `.planning/research/SUMMARY.md` — Phase 13 rationale; detection wiring must precede Phase 14 to correctly categorize new skips
- `.planning/research/FEATURES.md` — measured counts: MissingFacadeMethod 46 with breakdown by category (18 find/findLast, 4 maxWith/minWith, 20 deprecated-removed, 2 Function2, 2 inherent)
- `.planning/research/ARCHITECTURE.md` — Phase 13 touch points: CodeGenerator (dedup + maps), BytecodeVerifier (ambiguity check), SkipReason (2-3 new enum cases)
- `.planning/research/PITFALLS.md` — OverloadConflict/PrimitiveArrayAmbiguity declared but never emitted; wire emission BEFORE scope can be defined

### Phase 11 + 12 context (carries forward)
- `.planning/phases/11-foundation/11-CONTEXT.md` — skip report two-section format; ScalaBuiltinShadow key pattern; isAvoidable convention
- `.planning/phases/11-foundation/11-VERIFICATION.md` — Phase 11 verified state
- `.planning/phases/12-type-system-boxing/12-CONTEXT.md` — javaGenericContainers pattern (data-driven Set); BoxingMismatch/ComparatorParam preservation convention
- `.planning/phases/12-type-system-boxing/12-VERIFICATION.md` — Phase 12 verified state

### Source files Phase 13 will modify
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` — add `DeprecatedRemoved` + `FacadeReplacedByOrNull` enum cases; update `isAvoidable` and `exampleName` matches
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala`:
  - Extract `deprecatedRemovedMethods` map from `missingJvmClassMethods` (~line 990-1014)
  - Modify `missingJvmClassReason` to check both maps (~line 1027-1035)
  - Modify `dedup` to emit OverloadConflict (~line 1173)
  - Add maxWith/minWith wrapper generation in buildMethodDef paths
  - Add find/findLast generation via adaptFunctionArg
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` — add PrimitiveArrayAmbiguity / OverloadConflict emission on >1 match
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — skip report format for DeprecatedRemoved (since + replacement)

### Tests
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — positive tests for maxWith, find wrappers; negative test for dedup emitting OverloadConflict
- `plugin/src/test/scala/kotlininterop/BytecodeVerifierTest.scala` — PrimitiveArrayAmbiguity emission test
- `plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala` — DeprecatedRemoved appears in inherent section; OverloadConflict non-zero if any found

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- **`missingJvmClassReason`** (`CodeGenerator.scala:1027-1035`): already consults `skipContainingClasses` + `missingJvmClassMethods`. Extend to also consult `deprecatedRemovedMethods` with the new SkipReason.
- **`adaptFunctionArg`** helper (existing in CodeGenerator): already proven for HOF methods. find/findLast should slot into the same pattern.
- **`dedup`** (`CodeGenerator.scala:1173`): single function, minimal change needed to emit tracked skip reason. Threading the buffer is the main design decision.
- **SkipReason enum pattern**: adding cases is well-understood (Phase 11 added `ScalaBuiltinShadow`). Update `isAvoidable` and `exampleName` matches — compiler's exhaustiveness check catches any misses.

### Established Patterns
- **Inherent vs avoidable categorization**: controlled by `SkipReason.isAvoidable`. Phase 11 established the pattern; Phase 13 extends it with `DeprecatedRemoved` and `FacadeReplacedByOrNull`.
- **Two-section skip report**: Phase 11's `GeneratorMain.formatSkipReport` groups by `isAvoidable`. New inherent cases slot in automatically once `isAvoidable` returns false.
- **Map-driven config**: `missingJvmClassMethods`, `skipContainingClasses`, `javaGenericContainers` — all static maps/sets. `deprecatedRemovedMethods` follows the same convention.
- **Emit-where-you-drop**: filter chain steps emit SkipReason at the drop site. Phase 13 extends this pattern into `dedup` (which previously dropped silently).

### Integration Points
- SkipReason.scala → CodeGenerator (new enum cases consumed in filter chain + dedup)
- SkipReason.scala → GeneratorMain.formatSkipReport (exhaustive match; auto-groups via isAvoidable)
- CodeGenerator.dedup → tracking buffer (threading or tuple return)
- BytecodeVerifier → tracking buffer (needs to report ambiguities upstream — currently silent)

</code_context>

<deferred>
## Deferred Ideas

- **Function2 bridge for zip/zipWithNext** — 2 methods, HIGH complexity (Scala lambda → Kotlin Function2 with two type params). Deferred to v3.
- **ObjectMethod renaming** — stays out of scope (user confirmed in Phase 11 CONTEXT).
- **Prefer-non-deprecated overload policy** — deferred. First-seen is sufficient for v2.1.
- **Inline decompilation for ByteStreamsKt.inputStream** — 1 method, requires bytecode probe to confirm the inline body is decompilable. Staying as inherent for now.
- **Cross-containingClass overload warning comments** — deferred; skip report carries attribution.
- **Scala idiomatic renaming (maxOption, etc.)** — rejected; breaks 1:1 naming principle.

</deferred>

---

*Phase: 13-facade-closure-detection-wiring*
*Context gathered: 2026-04-15*
