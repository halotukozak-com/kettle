# Phase 45: Test Execution Speedups (Flake Fix, JUnit5 Parallel, Configuration Cache) - Context

**Gathered:** 2026-09-18
**Status:** Ready for planning

<domain>
## Phase Boundary

Kettle's test suite runs faster and more reliably: the `TargetNameSpikeTest`/`DerivedTastyLoadSweep` flake
is fixed at its root cause, JUnit5 parallel execution is enabled for the safe modules
(`kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`) while `kettle-gradle-plugin` and
`kettle-testkit`/`kettle-compiler-plugin` stay sequential, and Gradle's `--configuration-cache` is verified
compatible with the project's custom purity-check tasks and `jvmArgumentProviders`/`systemProperty` blocks.
Phase 45 inherits an unmodified build configuration from Phase 44 (which touched zero build files).

</domain>

<decisions>
### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure phase. No user-facing behavior
is being built; every ROADMAP success criterion is a technical, mechanically-verifiable outcome (a specific
test passing N consecutive times, a real `build.gradle.kts` config change, a real configuration-cache report
line). Grey-area discussion is skipped per this project's own infra-phase convention — see Phase 44's
CONTEXT.md for the same treatment of an equivalent build-tooling phase.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `scripts/blanket-gate.sh` (Phase 44) is the real, committed way to run the blanket gate this phase's own
  wall-clock/flake-repeat measurements should be run through or alongside.
- `.planning/milestones/v1.5-phases/40.1-query-facade-supertype-fix/deferred-items.md` already root-caused
  the flake direction: `TargetNameSpikeTest`'s `DerivedTastyLoadSweep`-backed test fails intermittently even
  within a STANDALONE `:kettle-testkit:test` invocation (not only combined with `kettle-tasty-emitter:test`
  as Phase 40's own entry first characterized it) — confirmed via a real A/B git-worktree measurement against
  a pre-plan commit. Suggested root-cause fix (not yet actioned): make `DerivedTastyLoadSweep`'s reader
  non-lazy-singleton (resolve fresh per call, or scope it per-test-class) rather than sharing cross-test
  state via a lazy singleton.
- Flaky test source: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyLoadSweep.kt`
  and `TargetNameSpikeTest.kt` in the same package.
- `kettle-gradle-plugin/build.gradle.kts:301` already has `systemProperty("junit.jupiter.execution.parallel.enabled",
  "false")` — an existing, deliberate, documented exception (spike probes drive external daemons/lock files,
  never run two at once) that SC2 explicitly requires stays sequential; do not remove or override it.
- `gradle.properties` currently has `org.gradle.parallel=true`/`org.gradle.caching=true` but no
  `org.gradle.configuration-cache` setting either way — untried, per prior research
  (`project_kettle_test_speed_research_findings` memory).

### Established Patterns
- Per-construct evidence-dir Gradle properties across the codebase are already
  `rootProject.layout.projectDirectory`-relative (established in Phase 44's own research) — any
  configuration-cache compatibility check should specifically verify these `jvmArgumentProviders`/
  `systemProperty` blocks that reference `rootProject.layout` at configuration time, since that's a common
  configuration-cache incompatibility trigger (serializing `Project` references into cached task state).
- Phase 44's own `44-GATE-EVIDENCE.md` names a concrete, unresolved risk worth carrying into this phase:
  concurrent legs can trigger external Maven/Gradle-Plugin-Portal HTTP 429 rate-limiting on
  `kettle-gradle-plugin`'s network-dependent sbt/mill/scala-cli fixture-probe tests — relevant if this
  phase's own N-run repeat-execution checks or parallel-execution testing exercises those same fixture
  probes concurrently.

### Integration Points
- Depends on Phase 44 (same test-speed track, both touch `build.gradle.kts`/`gradle.properties`) — confirmed
  Phase 44 changed zero build files, so this phase starts from a clean, unmodified build configuration.

</code_context>

<specifics>
## Specific Ideas

No specific requirements — open to standard approaches. This is a pure infrastructure phase; all four
ROADMAP success criteria are already fully specified, measurable, technical outcomes.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope (infra phase, no discussion held).

</deferred>

---

*Phase: 45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache*
*Context gathered: 2026-09-18*
