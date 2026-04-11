# Phase 8: Result<T> Support - Context

**Gathered:** 2026-04-11
**Status:** Ready for planning
**Source:** Auto-selected defaults (--auto flag)

<domain>
## Phase Boundary

Support `kotlin.Result<T>` as a generic inline class: detect it, generate an opaque type wrapper with type parameter `T`, generate extension methods that thread `T` through dispatch bodies, and validate with runtime tests. Also update Scala to latest version (3.6.4 → 3.8.3). No chained call or comparison conditional work — that's Phases 9-10.

</domain>

<decisions>
## Implementation Decisions

### Scala version update
- Update from 3.6.4 to 3.8.3 (latest stable) as first task
- Update build.sbt `scala3Version`, scala3-compiler dependency, and scalafmt runner.dialect if needed
- Run full test suite after update to catch any breakage
- User explicitly requested this update

### Result<T> wrapper representation
- `opaque type Result[T] = T | Null` — matches Kotlin's JVM representation where Result wraps `Any?` (Object on JVM)
- Follow same pattern as Duration wrapper: inline apply factory, inline unwrap method
- Unwrap method name from `KmClass.getInlineClassUnderlyingPropertyName()` (likely "value")
- WrapperGenerator must handle type parameters — currently generates simple `opaque type X = Underlying`, needs `opaque type Result[T] = T | Null`

### Type parameter threading
- Generated extension methods carry `[T]` type parameter: `extension [T](self: Result[T]) def getOrNull: T | Null`
- The `-impl` dispatch body must pass the type parameter through to the static method
- TypeMapper must handle `kotlin/Result` → `Result[T]` with generic parameter resolution
- InlineClassInfo.typeParams field (already exists from Phase 4) carries the type parameter info

### Runtime test approach
- Test in example module (same pattern as KotlinDurationTest)
- Exercise `Result.getOrNull` and `Result.isSuccess` via generated extensions
- Create Result values using `kotlin.Result.success(value)` and `kotlin.Result.failure(exception)`
- Assert return values prove actual JVM dispatch

### Braceless formatting
- All new code uses colon-lambda syntax: `list.map: x => ...` not `list.map { x => ... }`
- Run scalafmt after changes to ensure consistency

### Claude's Discretion
- Whether Result<T> needs a relay pattern (STATE.md says probably not — Result classfile doesn't trigger the fatal scan issue)
- Exact handling of `T | Null` in Scala 3 explicit nulls context
- Whether `Result.failure` extensions need special handling for the Throwable parameter

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Existing codebase
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` — Current wrapper generation (no type params), needs generic support
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala` — k=1 scanning with InlineClassInfo extraction, typeParams field
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — `-impl` dispatch body generation, isImplMethod guard
- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` — inlineClassScalaNames overlay, toScala() for type resolution
- `plugin/src/main/scala/kotlininterop/Model.scala` — InlineClassInfo case class with typeParams field
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` — inlineClassJvmTypes overlay
- `build.sbt` — Scala version configuration

### Prior phase context
- `.planning/phases/04-detection-registry/04-CONTEXT.md` — Detection decisions, InlineClassInfo design
- `.planning/phases/05-wrapper-generation/05-CONTEXT.md` — Wrapper API shape decisions
- `.planning/phases/06-extension-generation/06-CONTEXT.md` — Extension dispatch decisions

### Test infrastructure
- `example/src/test/scala/KotlinDurationTest.scala` — Runtime test blueprint
- `example/src/test/scala/KotlinUnsignedTypesTest.scala` — Import-safety test pattern

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `WrapperGenerator.generate` — Needs extension for type parameters, but structure reusable
- `WrapperGenerator.packageAndName` — Extracts package and simple name from className
- `InlineClassInfo.typeParams` — Already captures type parameter info from Kotlin metadata
- `CodeGenerator.isImplMethod` — Already detects inline class member functions

### Established Patterns
- Opaque type generation via string interpolation
- Two-pass compilation (wrappers → extensions)
- `_root_` prefix for `-impl` dispatch
- Relay pattern for conflicting classfiles (may not be needed for Result)

### Integration Points
- `build.sbt` — Scala version bump
- `WrapperGenerator` — Type parameter support in opaque type declaration
- `TypeMapper` — Result[T] type resolution with generic parameter
- `CodeGenerator` — Type parameter on extension methods for Result receivers

</code_context>

<specifics>
## Specific Ideas

- User wants Scala updated to latest (3.8.3) as part of this phase
- User wants braceless formatting (map: syntax) throughout all new code
- `kotlin.Result<T>` wraps `Any?` which is `Object | Null` on JVM — the `T | Null` representation is the natural Scala 3 equivalent
- STATE.md notes: relay pattern likely NOT needed for Result (no classfile encoding issue)

</specifics>

<deferred>
## Deferred Ideas

- Chained call decompilation — Phase 9
- Comparison conditional decompilation — Phase 10

</deferred>

---

*Phase: 08-result-t-support*
*Context gathered: 2026-04-11*
