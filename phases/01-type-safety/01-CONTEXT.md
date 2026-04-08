# Phase 1: Type Safety - Context

**Gathered:** 2026-04-08
**Status:** Ready for planning

<domain>
## Phase Boundary

Fix all known type-safety failure categories so the generator produces correct code or cleanly skips for raw generics, boxed primitives, overloaded arrays, and broken decompiler patterns. The `allowedReceivers` whitelist stays in place (removed in Phase 2), but all detection logic must work independently of it.

</domain>

<decisions>
## Implementation Decisions

### Detection aggressiveness
- Default stance: **generate unless proven unsafe** — only skip if dynamic checks detect a concrete problem
- Replace both `genericTypes` manual set (30+ entries) and `isLikelyGenericClass` heuristic (20+ entries) with **fully dynamic detection** using `hasUnboundTypeParams` as the primary check
- `problematicReceivers` blacklist: **investigate reducing it** — check if any of the 5 entries (kotlin/Array, UByteArray, UShortArray, UIntArray, ULongArray) can be made to work with better boxing/type mapping
- All detection improvements must work regardless of whether `allowedReceivers` whitelist is present — Phase 2 just removes it

### Overload resolution strategy
- Deprecated/new method overload pairs: **skip deprecated, keep new only** — if a method name has both variants, generate only the non-deprecated one
- Comparator parameter methods: **try to make them work** — attempt proper generation rather than blanket skip
- Primitive array per-type overloads (find, findLast, max, min): Claude's discretion on approach

### Skip reporting behavior
- Skip reasons must be **categorized** (enum/sealed trait) — not free-text. Categories like `raw-generic`, `unbound-type-param`, `overload-conflict`, `lambda-inner-class`, etc.
- Build skip tracking infrastructure (SkipReason enum, collection) **in Phase 1** — Phase 2 (VALID-03) wires the reporting output
- Reporting format: Claude's discretion (structured log, summary, or per-method)

### Backward compatibility tolerance
- Generated output **can change** as long as it compiles — signature changes (e.g., `List[Int]` → `List[java.lang.Integer]`) are acceptable
- Correct skipping is **better than incorrect generation** — if a previously-generated method was producing wrong/risky code, skip it
- **Update tests in Phase 1** that break due to type-safety changes — don't defer to later phases
- All 526+ existing tests must pass at the end of Phase 1

### Claude's Discretion
- $-named Kotlin lambda/inner class handling — harden skip vs attempt simple cases
- Primitive array overload disambiguation approach (type-specific signatures vs dynamic skip)
- Boxing scope for primitive arrays (receiver only vs full positions)
- Skip reporting output format and verbosity level

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

No external specs — requirements fully captured in decisions above and in the following project files:

### Project planning
- `.planning/REQUIREMENTS.md` — TYPE-01 through TYPE-04, OVER-01 through OVER-03 requirement definitions
- `.planning/ROADMAP.md` — Phase 1 success criteria and plan structure
- `.planning/PROJECT.md` — Core value ("never produces code that doesn't compile"), constraints, key decisions

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `TypeMapper.toScalaTypeBoxed` (plugin/src/main/scala/kotlininterop/TypeMapper.scala:44): Already implements boxed type mapping for primitives in generic positions — needs to be wired into more code paths
- `hasUnboundTypeParams` (plugin/src/main/scala/kotlininterop/CodeGenerator.scala:706): Dynamic check for unbound type parameters — foundation for replacing `genericTypes` manual set
- `hasUnboundTypeParamsInProp` (plugin/src/main/scala/kotlininterop/CodeGenerator.scala:718): Same check for extension properties
- `InlineDecompiler` lambda skip (plugin/src/main/scala/kotlininterop/InlineDecompiler.scala:117): Already skips $-named classes — needs hardening

### Established Patterns
- Filtering chain: `generateFilesFull` (CodeGenerator.scala:120-143) uses chained `.filter()` calls. New detection should follow same pattern
- Type mapping: `TypeMapper` has separate `toScalaType` and `toScalaTypeBoxed` paths, selected by `needsBoxing` flag (CodeGenerator.scala:317)
- Model types: `KotlinType`, `KotlinExtensionFunction`, `KotlinExtensionProperty` in Model.scala — all detection works against these

### Integration Points
- `CodeGenerator.generateFilesFull` — main filtering pipeline, all type-safety detection runs here
- `CodeGenerator.isInternalOrUnsupported` — secondary filter that also checks `problematicReceivers` and `genericTypes`
- `CodeGenerator.needsTypeArgs` — checks both `genericTypes` set and `isLikelyGenericClass` heuristic
- `BytecodeVerifier.isBoxedMatch` — already handles boxed/unboxed primitive matching for JVM verification

</code_context>

<specifics>
## Specific Ideas

No specific requirements — open to standard approaches

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope

</deferred>

---

*Phase: 01-type-safety*
*Context gathered: 2026-04-08*
