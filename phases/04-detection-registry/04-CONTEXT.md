# Phase 4: Detection + Registry - Context

**Gathered:** 2026-04-10
**Status:** Ready for planning

<domain>
## Phase Boundary

Make the generator pipeline aware of Kotlin inline classes. Scan k=1 Class entries for `Attributes.isValue`, build an inline class registry mapping class name → underlying JVM type, fix BytecodeVerifier and TypeMapper so inline class extensions pass verification instead of being silently dropped. No code generation in this phase — that's Phases 5-6.

</domain>

<decisions>
## Implementation Decisions

### Type representation
- Opaque types, not AnyVal — decided during research. AnyVal causes JVM class identity conflicts with Kotlin's boxed wrapper. This is irreversible.
- User specifically said "handle it similarly to Scala AnyVal" — opaque types are the Scala 3 equivalent that avoids the boxing pitfalls.

### Registry design
- Add `InlineClassInfo` to Model.scala (className, underlyingPropertyName, underlyingType, typeParams)
- Extend `ScanResult` with `inlineClasses: List[InlineClassInfo]` field
- TypeMapper gets `registerInlineClasses()` to populate `kotlinTypeToJvm` + `classNameMap` dynamically
- BytecodeVerifier should consult the same registry (currently has duplicate `kotlinTypeToJvm`)

### Detection scope
- Scan k=1 entries gated by `Attributes.isValue(kmClass)` — same pattern as DataClassGenerator uses `Attributes.isData`
- Extract underlying type via `KmClass.getInlineClassUnderlyingType()` and property name via `getInlineClassUnderlyingPropertyName()`
- Track member functions separately from extension functions — member functions have `-impl` suffix and mangled JVM names
- Hash-mangled operator methods (e.g. `plus-LRDsOJo`) detected but skipped with `SkipReason.InlineClassMangledMethod`

### Mangled name resolution
- Use `JvmExtensionsKt.getSignature(fn).getName()` to get actual JVM method name — already imported in MetadataReader
- Never reconstruct the hash — algorithm changed in Kotlin 1.4.30 and is not public API

### Claude's Discretion
- Whether to unify BytecodeVerifier and TypeMapper `kotlinTypeToJvm` into shared code or just fix them in parallel
- Exact placement of registry population in GeneratorMain pipeline
- Whether `SkipReason.InlineClassMangledMethod` is a single reason or split into sub-reasons

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Existing codebase (integration points)
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala` — k=2/k=3 scanning; needs k=1 addition
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` — `receiverTypeMatches` and `kotlinTypeToJvm` need inline class entries
- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` — `classNameMap` needs inline class entries from registry
- `plugin/src/main/scala/kotlininterop/Model.scala` — Data types; needs `InlineClassInfo` added
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — Pipeline orchestration; needs wiring
- `plugin/src/main/scala/kotlininterop/DataClassGenerator.scala` — Blueprint for k=1 scanning pattern (uses `Attributes.isData`)

### Research
- `.planning/research/STACK.md` — API verification (Attributes.isValue, getInlineClassUnderlyingType confirmed on classpath)
- `.planning/research/ARCHITECTURE.md` — Integration points and build order
- `.planning/research/PITFALLS.md` — BytecodeVerifier silent-drop bug, mangled name resolution

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `DataClassGenerator.DataClassCollector` — ASM visitor for k=1 entries with metadata extraction; exact blueprint for inline class scanning
- `MetadataReader.toKotlinType` — Converts `KmType` to `KotlinType`; reuse for underlying type extraction
- `SkipReason` enum — Add `InlineClassMangledMethod` variant for skip tracking

### Established Patterns
- Global state transfer: `CodeGenerator.inlineBodies = ...` pattern for passing data between pipeline stages
- Metadata extraction: `KotlinClassMetadata.readLenient(header)` → pattern match → extract attributes
- Type mapping: `classNameMap` hardcoded Map in TypeMapper; registry makes it dynamic

### Integration Points
- `GeneratorMain` line 30: `MetadataReader.scanJarFull(jar)` → add `inlineClasses` to `ScanResult`
- `GeneratorMain` between Steps 1 and 4: Register inline classes with TypeMapper before BytecodeVerifier runs
- `BytecodeVerifier.kotlinTypeToJvm` line 178: Fallback path currently returns name unchanged — inline classes need to map to underlying type here
- `DataClassGenerator.verifyDataClasses` lines 53-62: Hardcoded `kotlin/time` blocklist should be replaced by registry check

</code_context>

<specifics>
## Specific Ideas

- User wants inline classes handled "similarly to Scala AnyVal" — the Scala 3 equivalent is opaque types
- Start with `kotlin.time.Duration` as the proof-of-concept (underlying: `Long`), then unsigned types

</specifics>

<deferred>
## Deferred Ideas

- `kotlin.Result<T>` support — generic inline class wrapping `Any?`, needs type parameter threading (v1.2)
- Replace DataClassGenerator's hardcoded `kotlin/time` filter with registry check — nice but not blocking

</deferred>

---

*Phase: 04-detection-registry*
*Context gathered: 2026-04-10*
