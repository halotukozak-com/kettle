# Phase 2: Validation + Architecture - Context

**Gathered:** 2026-04-09
**Status:** Ready for planning

<domain>
## Phase Boundary

Add a compile-test safety net inside GeneratorMain that validates generated Scala code compiles, wire the SkipReason tracking into a stderr summary report, and remove the `allowedReceivers` whitelist so any receiver type is accepted if safe. The compile-test catches what heuristics miss; the whitelist removal opens the generator to universal coverage.

</domain>

<decisions>
## Implementation Decisions

### Compile-test integration
- Run **inside GeneratorMain** — after generating .scala files, invoke Scala 3 compiler API to validate before writing final output. Single pipeline, no separate sbt task.
- Use the **Scala compiler API** (dotty programmatic API), not shell-out to scalac. Needs scala3-compiler on the plugin classpath.
- Compile-test granularity: Claude's discretion (per-file bisection or all-at-once with bisect on failure)
- **Enabled by default**, with a flag/env var to disable it for fast iteration
- If compile-test infrastructure itself fails (compiler crash, missing dependency): **continue with warning** and output unvalidated code — don't break builds for safety net issues
- **Single pass** — run compile-test once, remove failures, done. No verification re-pass.

### Skip report output
- Print **stderr summary** at end of generation with category counts: `"Skipped 42 methods: UnboundTypeParam: 15, DeprecatedOverload: 12, ..."`
- **Category counts only** — one line per SkipReason category with count. No per-method breakdown in stderr.
- Add **SkipReason.CompileTestFailure** as a separate category so compile-test removals are visible and distinct from heuristic skips

### Compile-test failure handling
- Methods that fail compile-test: **remove from output** and record as `SkipReason.CompileTestFailure`
- Also **write failing methods + error messages to a compile-failures.txt** alongside generated files for later analysis/heuristic improvement
- No retry, no fix attempt — failed methods are simply removed

### Whitelist removal
- **Just delete** `allowedReceivers` — it's already not referenced in any filter chain (Phase 1 detached it). Clean code removal.
- **Re-investigate `problematicReceivers`** (4 unsigned arrays) using the new compile-test — try generating, let compile-test catch real failures. May reduce blacklist further.
- **Log new receiver type count** after removal: "Generated extensions for N receiver types" — visible proof the whitelist removal expanded coverage

### Claude's Discretion
- Scala 3 compiler API invocation details (which dotty classes to use, classpath setup)
- Compile-test bisection strategy (per-file, per-method, or all-at-once)
- compile-failures.txt format (JSON, plain text, etc.)
- How to disable compile-test (flag name, env var name)

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

No external specs — requirements fully captured in decisions above and in the following project files:

### Project planning
- `.planning/REQUIREMENTS.md` — VALID-01 through VALID-03, ARCH-01 through ARCH-03 requirement definitions
- `.planning/ROADMAP.md` — Phase 2 success criteria and plan structure
- `.planning/PROJECT.md` — Core value, constraints (Scala 3 compiler ICE), key decisions

### Phase 1 artifacts
- `.planning/phases/01-type-safety/01-CONTEXT.md` — Phase 1 decisions (SkipReason built, detection stance, backward compat tolerance)
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` — Existing SkipReason enum (Phase 1 output)
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — `trackFilter` infrastructure, `lastSkippedMethods`, `allowedReceivers` (to be deleted)

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `SkipReason` enum (plugin/src/main/scala/kotlininterop/SkipReason.scala): ~10 categories already defined — just add `CompileTestFailure`
- `trackFilter` + `lastSkippedMethods` (CodeGenerator.scala:108-170): Full skip tracking pipeline ready for report output
- `GeneratorMain.main` (GeneratorMain.scala): 4-step pipeline (metadata → verify → decompile → generate) — compile-test slots as step 5
- Cache mechanism (GeneratorMain.scala:17-22): Hash-based cache skip — compile-test only runs on regeneration

### Established Patterns
- Generator runs as forked JVM via `Fork.java` in build.sbt (line 87) — compile-test classpath must be available in this forked process
- All generator output goes to stderr (`System.err.println`) — skip report follows same pattern
- Pipeline steps log progress to stderr with consistent format: `[kotlin-interop] ...`

### Integration Points
- `GeneratorMain.main` after `CodeGenerator.generateFilesFull` — compile-test validates before file write
- `CodeGenerator.lastSkippedMethods` — skip report reads this after generation
- `build.sbt` plugin classpath — needs scala3-compiler dependency added for compile-test API
- `allowedReceivers` at CodeGenerator.scala:49 — delete this `val` and all references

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

*Phase: 02-validation-architecture*
*Context gathered: 2026-04-09*
