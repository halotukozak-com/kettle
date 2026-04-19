# Phase 20: @volatile Refactor + Success Gate - Context

**Gathered:** 2026-04-19 (autonomous / Claude's Discretion)
**Status:** Ready for planning

<domain>
## Phase Boundary

Replace all 9 `@volatile var` singletons in `WrapperGenerator.scala` (5), `CodeGenerator.scala` (3), and `BytecodeVerifier.scala` (1) with explicit return values + context parameters; enable `parallelExecution := true` in `build.sbt`; ship the v2.2 milestone gate (all 12 STATE/GATE requirements green).

</domain>

<decisions>
## Implementation Decisions

### Plan structure: 3 plans

**Plan 20-01 (Wave 1): Introduce result types + migrate WrapperGenerator**
- Introduce `WrapperResult` case class:
  ```scala
  case class WrapperResult(
    wrapperFiles: Map[String, String],
    classesWithOpaqueWrapper: Set[String],
    conflictingClassProxyObjects: Map[String, String],
    conflictingClassUnderlyingTypes: Map[String, String],
    conflictingRelayObjectNames: List[String],
    inlineClassPropNames: Map[String, String]
  )
  ```
- Change `WrapperGenerator.generate()` signature to return `WrapperResult`.
- Remove 5 `@volatile var` fields.
- Update all call sites and tests in one atomic migration per var (5 tasks would be too granular — bundle as one plan, one commit per var).
- Requirements: STATE-01, STATE-04 (partial).

**Plan 20-02 (Wave 2, depends on 20-01): Introduce GenerationContext + migrate CodeGenerator + BytecodeVerifier**
- Introduce `GenerationContext` case class threading `inlineBodies`, `verifiedTopLevelMethods`, `wrapperResult`, `ambiguousSkips`.
- Introduce `VerificationResult` returned from `BytecodeVerifier.verify`.
- Change `CodeGenerator.generateFilesFull` signature: take `inlineBodies`, `verifiedTopLevelMethods`, `wrapperResult` as params, return `GenerationResult` with `skippedMethods`.
- Remove 3 `@volatile var` in CodeGenerator + 1 in BytecodeVerifier.
- Update all 15 test files (STATE-05).
- Requirements: STATE-02, STATE-03, STATE-04 (completion), STATE-05.

**Plan 20-03 (Wave 3, depends on 20-02): Parallel execution + success gate**
- Remove `Test / parallelExecution := false` from `build.sbt` (STATE-06).
- Run `sbt plugin/test` 3 consecutive times under parallel execution. Document runtime reduction (STATE-07 ≥2x speedup).
- Run the full v2.2 gate:
  - GATE-01: all 776 previously-passing tests still pass
  - GATE-02: MilestoneGateTest thresholds preserved (post-19.1 tightening honored)
  - GATE-03: zero new Scala compilation errors across all 4 jars (runtime, arrow, datetime, example)
  - GATE-04: 3 consecutive parallel runs with identical results
  - GATE-05: generated method count ≥ 1950
- Write v2.2-MILESTONE-COMPLETE.md summarizing all 31 requirements status.
- Requirements: STATE-06, STATE-07, GATE-01, GATE-02, GATE-03, GATE-04, GATE-05.

### Risk mitigation
- Each @volatile var migration committed separately so any regression can be bisected.
- Before Plan 20-03 enables parallel exec, run `sbt plugin/test` sequentially to confirm the refactor itself is clean.
- If parallel exec exposes test-level state sharing beyond the 9 refactored vars, stop and document — do NOT add `parallelExecution := false` back silently.

### Visibility enforcement (STATE-04)
- For each removed `@volatile var`, first change `public` → `private` until the compiler flags every call site. Use that as the migration worklist. Re-make `var` → removed once all call sites take the new param shape.

### Claude's Discretion
- Whether GenerationContext becomes a `given`/Scala 3 context parameter or an explicit arg — planner picks based on call-site depth.
- Naming: `WrapperResult`/`GenerationContext` vs. alternatives (e.g. `WrapperOutputs`, `GenerationOutputs`). Use what reads well at call sites.

</decisions>

<code_context>
## Existing Code Insights

### 9 @volatile vars (grep-confirmed)
- `WrapperGenerator.scala:16,23,32,39,46`
- `CodeGenerator.scala:121,124,127`
- `BytecodeVerifier.scala:17`

### Build
- `build.sbt` contains `Test / parallelExecution := false` (added in v2.1 hotfix — see STATE.md).

### Test files (15+)
- `plugin/src/test/scala/kotlininterop/` — dozens of tests. Expect touches in CodeGeneratorTest, WrapperGeneratorTest, BytecodeVerifierTest, MilestoneGateTest, SkipReportIntegrationTest, OperatorTest, KotlinResultTest, and newer Phase 16-19.1 tests. Each test reading a shared var needs updating to call via return value.

</code_context>

<specifics>
## Specific Ideas

From REQUIREMENTS.md STATE-04: "private visibility enforced until deletion for compiler-aided callsite discovery" — use compiler errors as migration worklist. Don't just delete; first restrict, then observe, then refactor.

From GATE-04: 3 consecutive parallel runs required — document the runtime for all 3 in the SUMMARY to prove stability, not just passing once.

From GATE-05: target 1950 methods. Post-19.1 baseline is 1940 + ~8 @deprecated redirects + 5 recovered extensions from 19.1-02 ≈ 1953. Verify.

</specifics>

<deferred>
## Deferred Ideas

- Context-function (`context using GenerationContext`) refactor beyond parameter threading — possible v3 cleanup, out of v2.2 scope.
- Parallelizing example/test (separate from plugin/test) — if plugin/test passes parallel, the example side can be evaluated in a follow-on task; NOT part of v2.2 gate.

</deferred>
