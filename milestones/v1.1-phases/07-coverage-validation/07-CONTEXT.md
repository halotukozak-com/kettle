# Phase 7: Coverage + Validation - Context

**Gathered:** 2026-04-11
**Status:** Ready for planning
**Source:** Auto-selected defaults (user requested continuous execution)

<domain>
## Phase Boundary

Validate that the full inline class pipeline works end-to-end: Duration extensions generate and pass runtime tests, unsigned type extensions generate without compilation errors, zero compilation errors maintained across all four existing jars (kotlin-stdlib, arrow-core, kotlinx-datetime, kotlinx-io), and skip report shows categorized InlineClassMangledMethod counts.

</domain>

<decisions>
## Implementation Decisions

### Duration validation (COV-01)
- Verify existing KotlinDurationTest passes with correct values (created in Phase 6)
- Add additional Duration extension method tests if coverage is thin
- Ensure Duration extensions appear in generated output files

### Unsigned type validation (COV-02)
- Run generator against kotlin-stdlib, verify UInt/ULong/UByte/UShort wrapper files generated
- Verify unsigned type extension methods compile cleanly in two-pass
- Add runtime tests for at least one unsigned type if feasible

### Zero compilation regression (COV-03)
- Run full generation pipeline against all 4 jars: kotlin-stdlib, arrow-core, kotlinx-datetime, kotlinx-io
- Compare compilation error count: must be zero (same as v1.0 gate)
- Skip report must show InlineClassMangledMethod as a categorized entry

### Claude's Discretion
- Whether to add unsigned type runtime tests or just compile-test validation
- How to structure the zero-regression validation (integration test vs manual verification)
- Whether additional Duration methods beyond toIsoString need runtime testing

</decisions>

<canonical_refs>
## Canonical References

### Existing codebase
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — Full pipeline orchestration
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` — Wrapper file generation
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — Extension method generation with -impl bodies
- `example/src/test/scala/KotlinDurationTest.scala` — Existing runtime Duration test
- `example/src/test/scala/KotlinScopeFunctionsTest.scala` — Example test pattern

### Prior phase context
- `.planning/phases/06-extension-generation/06-CONTEXT.md` — Extension generation decisions
- `.planning/phases/05-wrapper-generation/05-CONTEXT.md` — Wrapper generation decisions

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- KotlinDurationTest.scala — Already has 5 Duration runtime tests from Phase 6
- CompileTestHarness.validateWithWrappers — Two-pass compilation already working
- GeneratorMain — Full pipeline with skip report output

### Integration Points
- example module build.sbt — Where runtime tests live
- sbt plugin forked process — Where generation runs against real jars

</code_context>

<specifics>
## Specific Ideas

- This is primarily a validation/coverage phase, not new features
- The main risk is compilation regressions from the inline class changes in Phases 4-6
- Skip report should show InlineClassMangledMethod counts alongside existing categories

</specifics>

<deferred>
## Deferred Ideas

None — this is the final phase of v1.1

</deferred>

---

*Phase: 07-coverage-validation*
*Context gathered: 2026-04-11*
