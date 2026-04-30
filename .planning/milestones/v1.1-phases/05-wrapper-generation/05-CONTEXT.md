# Phase 5: Wrapper Generation - Context

**Gathered:** 2026-04-10
**Status:** Ready for planning

<domain>
## Phase Boundary

Generate Scala 3 opaque type wrappers for all detected inline classes (Duration, UInt, ULong, UByte, UShort). Each wrapper has factory and unwrap methods, compiles as a standalone unit, and is usable as an extension method receiver type. No extension method generation in this phase — that's Phase 6.

</domain>

<decisions>
## Implementation Decisions

### Wrapper API shape
- Fully opaque types (not transparent) — enforces type safety boundary
- Each wrapper exposes: `inline def apply` (factory), `inline def rawValue` (unwrap using Kotlin property name), `def toString`
- Inline keyword on apply + rawValue for zero overhead at call sites
- Use the Kotlin underlying property name for unwrap (rawValue for Duration, data for unsigned types), not a generic "value"

### File & package layout
- One file per inline class: Duration.scala, UInt.scala, ULong.scala, UByte.scala, UShort.scala
- Mirror Kotlin package structure: Duration in `kotlin.time`, unsigned types in `kotlin`
- File naming uses class name directly (Duration.scala), distinct from extension files (package_extensions.scala)
- Include wrapper types in auto-import convenience object (kotlin.interop.all)

### Compile ordering
- Two-pass compilation in CompileTestHarness: Pass 1 compiles wrapper files only, Pass 2 compiles extension files with wrappers on classpath
- If wrapper file fails compilation, fall back to type alias (`type Duration = Long`) — preserves named type without full opaque machinery
- Add SkipReason for wrapper-compilation-failed fallback

### Claude's Discretion
- Whether wrapper compilation results are cached separately or use the existing single cache
- Exact placement of wrapper generation in GeneratorMain pipeline (between which steps)
- Whether type alias fallback is a separate SkipReason case or reuses existing CompileTestFailure

### Unsigned type handling
- All 5 types generated in Phase 5 (Duration + UInt + ULong + UByte + UShort)
- Same opaque type pattern for all — no special unsigned semantics in wrappers
- Use Kotlin names (UInt, ULong, etc.) — no prefix, package isolation prevents conflicts with Scala types

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Existing codebase (integration points)
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — Current file generation logic; new WrapperGenerator must follow same output patterns
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — Pipeline orchestration; wrapper generation needs new step, auto-import update
- `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala` — Validation harness; needs two-pass compilation support
- `plugin/src/main/scala/kotlininterop/Model.scala` — `InlineClassInfo` case class with className, underlyingPropertyName, underlyingType, typeParams
- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` — `inlineClassScalaNames` overlay map; Phase 5 must update mapped names to wrapper types
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` — Needs new case for wrapper compilation fallback

### Research
- `.planning/research/STACK.md` — API verification for kotlin-metadata-jvm
- `.planning/research/ARCHITECTURE.md` — Integration points and build order
- `.planning/phases/04-detection-registry/04-RESEARCH.md` — Phase 4 research with validation architecture

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `CodeGenerator.generateFilesFull` — Pattern for generating Map[String, String] of fileName → content; WrapperGenerator should follow same output contract
- `CompileTestHarness.validate` — Takes Map[String, String], returns CompileTestResult; needs adaptation for two-pass
- `GeneratorMain.writeFile` — Writes generated files to output dir; reuse for wrapper files
- `InlineClassInfo` — Contains all data needed for wrapper generation (className, underlyingPropertyName, underlyingType)

### Established Patterns
- Generated files use scalameta AST construction (given Dialect = Scala3)
- Pipeline state passed via @volatile vars on objects (e.g., `CodeGenerator.inlineBodies`)
- Skip tracking via `SkipReason` enum with per-case data
- Auto-import in `kotlin_interop_all.scala` uses `export pkg._ktInterop.*` pattern

### Integration Points
- GeneratorMain between Step 1.5 (inline class registration) and Step 5 (extension generation): new wrapper generation step
- CompileTestHarness: wrapper files must be compiled in pass 1, extension files reference them in pass 2
- TypeMapper.inlineClassScalaNames: must be updated to point to opaque type FQN (e.g., kotlin.time.Duration.Duration)
- Auto-import object: add export for wrapper type packages

</code_context>

<specifics>
## Specific Ideas

- User wants inline classes handled "similarly to Scala AnyVal" — opaque types are the Scala 3 equivalent (decided Phase 4)
- Start with Duration as proof-of-concept, but all 5 types ship in Phase 5
- Type alias fallback (`type Duration = Long`) if opaque type fails to compile — user's specific request to preserve named types even on failure

</specifics>

<deferred>
## Deferred Ideas

- `kotlin.Result<T>` support — generic inline class wrapping `Any?`, needs type parameter threading (v1.2)
- Unsigned-aware toString/arithmetic helpers — belong in Phase 6 extensions, not wrapper API

</deferred>

---

*Phase: 05-wrapper-generation*
*Context gathered: 2026-04-10*
