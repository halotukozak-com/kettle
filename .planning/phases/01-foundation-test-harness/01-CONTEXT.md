# Phase 1: Foundation & Test Harness - Context

**Gathered:** 2026-08-01 **Status:** Ready for planning

<domain>
## Phase Boundary

A developer can trust that any TASTY Kettle emits later can be verified three ways (structural parse via `tasty-query`,
semantic diff against an expected golden model, and a real-compiler round trip where an actual `scalac`/Scala 3 compiler
consumes and executes against emitted output). The project is scaffolded into separate modules (`kettle-model`,
`kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-testkit`) with no
cross-module compiler-dependency leaks, and CI is wired to a pinned Kotlin version plus both a pinned minimum
(LTS-floor) and latest Scala 3 version.

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion

This is a pure infrastructure phase — no user-facing behavior, only technical scaffolding and verification tooling. All
implementation choices (exact module layout details, build tool configuration specifics, CI provider/workflow syntax,
exact test framework wiring) are at Claude's discretion, guided by:

- Research findings in `.planning/research/STACK.md` (Kotlin 2.4.0 + `kotlin-compiler` not `-embeddable`,
  `tasty-core_3`, `tasty-query_3:1.8.0`, `scala3-compiler_3` for the acceptance oracle, Gradle 9.6.1, JUnit 5,
  `kctfork`/`kotlin-compiler-internal-test-framework`)
- Architecture findings in `.planning/research/ARCHITECTURE.md` (five-plus-one module split: `kettle-model`,
  `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-testkit`; compiler
  plugin and Gradle plugin must be separate artifacts to avoid classloader conflicts)
- Pitfalls findings in `.planning/research/PITFALLS.md` (Pitfall 10: three-tier verification pyramid must exist from day
  one; Pitfall 2/8: version-matrix CI discipline established here, not discovered later)

</decisions>

<code_context>

## Existing Code Insights

### Reusable Assets

None — greenfield project, no existing code or codebase maps.

### Established Patterns

None yet established. Follow the module structure and stack choices from `.planning/research/ARCHITECTURE.md` and
`.planning/research/STACK.md` as the starting convention for the rest of the project.

### Integration Points

N/A for this phase — this phase creates the integration points (module boundaries) that later phases build within.

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond what's already captured in PROJECT.md, REQUIREMENTS.md (INFRA-01 through INFRA-04), and
the research documents — open to standard approaches for CI configuration and test-harness implementation.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope.

</deferred>
