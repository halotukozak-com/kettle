# Phase 6: Extension Generation - Context

**Gathered:** 2026-04-11
**Status:** Ready for planning

<domain>
## Phase Boundary

Generate extension methods on inline class receivers with correct `-impl` static dispatch call bodies. Skip hash-mangled operator methods cleanly. Add runtime integration tests that prove actual method dispatch works. No new inline class detection or wrapper generation — that's Phases 4-5.

</domain>

<decisions>
## Implementation Decisions

### -impl call body shape
- Explicit `self.rawValue` unwrap in generated method body — no implicit conversions
- Generated body: `extension (self: Duration) def toIsoString: String = DurationKt.`toIsoString-impl`(self.rawValue)`
- Use string interpolation + `.parse[Term]` for method names with hyphens — avoids scalameta AST backtick issues flagged in STATE.md
- All inline class parameters also get unwrapped (not just receiver) — `-impl` methods always take underlying JVM types

### Mangled method boundary
- Hash pattern detection: methods containing hyphen + hash-like suffix (e.g. `plus-LRDsOJo`) → skip with `InlineClassMangledMethod`
- Methods with `-impl` suffix only → normal, generate them
- Use `JvmExtensionsKt.getSignature(fn).getName()` for JVM name (already in MetadataReader)
- Skip report counts by category (`InlineClassMangledMethod: 15`), not individual methods

### Runtime test strategy
- Tests in `example/src/test/` module (same pattern as `KotlinScopeFunctionsTest`)
- Exercise `Duration.toIsoString()` — returns String like `PT1H30M`, easy to assert, stable API
- The test imports generated Duration extensions, creates a Duration via the opaque type factory, calls the extension method, asserts return value

### Receiver type integration
- TypeMapper's `inlineClassScalaNames` overlay maps `kotlin/time/Duration` to the opaque wrapper FQN
- CodeGenerator's existing `toScala()` calls pick up the wrapper type automatically — no special case
- Extension methods go in same package file (`kotlin_time_extensions.scala`) alongside other kotlin.time extensions
- Import for the opaque type added to the extension file header

### Claude's Discretion
- Exact string template for -impl body generation
- Whether BytecodeVerifier needs additional changes for -impl method verification
- How to handle extension methods that return inline class types (wrap return value?)

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Existing codebase (integration points)
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — `buildMethodDefs`, `renderExtensionDef` — where extension method bodies are generated
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` — `verify`, `receiverTypeMatches`, `inlineClassJvmTypes` overlay
- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` — `inlineClassScalaNames` overlay, `toScala()` method
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala` — `extractAll` method, `JvmExtensionsKt.getSignature` usage
- `plugin/src/main/scala/kotlininterop/Model.scala` — `InlineClassInfo`, `KotlinExtensionFunction`
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` — `InlineClassMangledMethod` case
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` — `fileNameFor`, `packageAndName` for opaque type FQN
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — Pipeline orchestration, Step 1.5 (inline class registration)

### Prior phase context
- `.planning/phases/04-detection-registry/04-CONTEXT.md` — Detection decisions, mangled name resolution strategy
- `.planning/phases/05-wrapper-generation/05-CONTEXT.md` — Wrapper API shape, rawValue unwrap pattern

### Test infrastructure
- `example/src/test/scala/KotlinScopeFunctionsTest.scala` — Blueprint for runtime integration test

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `CodeGenerator.renderExtensionDef` — Current extension method rendering; needs inline class body variant
- `TypeMapper.toScala(kotlinType)` — Already consults `inlineClassScalaNames` overlay
- `BytecodeVerifier.receiverTypeMatches` — Already handles inline class JVM type matching via `inlineClassJvmTypes`
- `InlineDecompiler.generateBody` — Existing body generation patterns (Delegation, Constructor, etc.)

### Established Patterns
- String interpolation for complex Scala code generation (SealedClassGenerator, WrapperGenerator)
- `.parse[Term]` for converting string code to scalameta AST
- `SkipReason` tracking with per-method skip recording
- Pipeline state via `@volatile var` on object singletons

### Integration Points
- CodeGenerator needs to detect when an extension function's receiver is an inline class and generate the -impl call body instead of the normal static dispatch
- TypeMapper `inlineClassScalaNames` must map to the wrapper object's opaque type FQN (e.g. `kotlin.time.Duration.Duration`)
- Extension file needs an `import kotlin.time.Duration.Duration` (or similar) for the opaque type

</code_context>

<specifics>
## Specific Ideas

- STATE.md flagged: "Scalameta backtick quoting for Term.Name('method-impl') containing a hyphen is unverified" — resolved by using string interpolation approach
- Start with Duration as proof-of-concept, then unsigned types follow the same pattern
- `toIsoString` as the primary runtime test target

</specifics>

<deferred>
## Deferred Ideas

- Member functions on inline classes (not extension functions) — different dispatch pattern, future phase
- `kotlin.Result<T>` generic inline class support — v1.2

</deferred>

---

*Phase: 06-extension-generation*
*Context gathered: 2026-04-11*
