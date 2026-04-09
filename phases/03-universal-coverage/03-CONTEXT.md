# Phase 3: Universal Coverage - Context

**Gathered:** 2026-04-09
**Status:** Ready for planning

<domain>
## Phase Boundary

Run the universal generator against all four target jars (kotlin-stdlib, arrow-core, kotlinx-datetime, kotlinx-io) and achieve zero compilation errors in final output with a method count increase toward 900+ (soft target). Fix heuristics where possible across 3 rounds, then accept remaining compile-test removals.

</domain>

<decisions>
## Implementation Decisions

### Failure triage strategy
- **Fix heuristics where possible** — analyze compile-failures.txt, identify patterns, add new heuristic checks. Compile-test removals are acceptable only for genuinely unpredictable failures.
- **Fixed 3 rounds** of run → analyze failures → fix heuristics → rerun. After 3 rounds, accept remaining compile-test removals as edge cases.

### Method count target
- **Soft target of 900+** (up from 779 baseline). If the universal generator produces 850+ with zero errors, that's acceptable. Quality over quantity.
- Per-jar expectations: Claude's discretion based on actual jar sizes

### New method test coverage
- **Compile-test is sufficient** — the compile-test guarantees all generated code compiles. No new tests for individual new methods.
- Full suite (`sbt test`) as final gate: Claude's discretion on whether to re-run 526 existing tests

### End-to-end validation process
- **Zero errors in final output** — after compile-test removes failing methods, the shipped .scala files compile cleanly. compile-failures.txt may have entries, but output is clean.
- **Use existing sbt build** — run `sbt compile` on each module (kotlin, arrow, datetime, example). The sbt plugin already generates extensions per-module. If it compiles, the jar passes.

### Claude's Discretion
- Per-jar method count expectations
- Whether to re-run 526 existing tests as Phase 3 gate
- Which heuristic patterns to fix vs. accept as compile-test removals
- Iteration strategy within the 3 rounds

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

No external specs — requirements fully captured in decisions above and in the following project files:

### Project planning
- `.planning/REQUIREMENTS.md` — COV-01 through COV-05 requirement definitions
- `.planning/ROADMAP.md` — Phase 3 success criteria and plan structure
- `.planning/PROJECT.md` — Core value, constraints, key decisions through Phase 2

### Prior phase artifacts
- `.planning/phases/01-type-safety/01-CONTEXT.md` — Phase 1 decisions (detection stance, backward compat)
- `.planning/phases/02-validation-architecture/02-CONTEXT.md` — Phase 2 decisions (compile-test, skip report, whitelist removal)
- `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala` — Compile-test implementation (Phase 2 output)
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — Pipeline with compile-test wiring, skip report, compile-failures.txt

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `CompileTestHarness` (plugin/src/main/scala/kotlininterop/CompileTestHarness.scala): Validates generated files, removes failing defs, returns CompileTestResult with failures
- `GeneratorMain` (plugin/src/main/scala/kotlininterop/GeneratorMain.scala): Full pipeline with compile-test wiring, skip report output, compile-failures.txt writing
- `SkipReason` enum (plugin/src/main/scala/kotlininterop/SkipReason.scala): ~12 categories including CompileTestFailure
- `trackFilter` (CodeGenerator.scala): Skip tracking infrastructure collects reasons per method

### Established Patterns
- Per-module generation via sbt plugin: each module (kotlin, arrow, datetime, kotlinx) has its own `generateKotlinExtensions` task in build.sbt
- Generator runs as forked JVM via `Fork.java` — each module invokes GeneratorMain independently
- Cache mechanism skips regeneration when jars unchanged

### Integration Points
- `build.sbt` per-module settings: kotlin, arrow, datetime, example modules each configure which jars to process
- `example/` module depends on all 4 generated extension modules — if `sbt example/compile` passes, all 4 jars are validated
- `sbt test` runs all 526 existing tests against generated extensions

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

*Phase: 03-universal-coverage*
*Context gathered: 2026-04-09*
