# Phase 46: dotc Context-Reuse Canary Spike (High-Risk, Canary-Gated) - Context

**Gathered:** 2026-09-22
**Status:** Ready for planning

<domain>
## Phase Boundary

A real, measured go/no-go verdict on reusing a single `dotc` `Context` across `ScalaOracle` test
compilations, scoped to exactly one `@TestInstance(PER_CLASS)` test class and gated by a canary proving no
cross-compile symbol-table leakage — never rolled out as a repo-wide default. This is a research/measurement
phase, not a feature-delivery phase: a well-argued, precisely-evidenced NO-GO is as valid a phase outcome as
a GO, per ROADMAP SC4's own explicit "GO / NO-GO / GO-with-caveats" framing.

</domain>

<decisions>
### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure/spike phase. Every ROADMAP
success criterion is a technical, mechanically-verifiable outcome (a canary test's real red/green runs, a
real diff proving scope, a real wall-clock measurement, a written verdict document) with zero user-facing
behavior. Grey-area discussion is skipped per this project's own infra-phase convention — see Phase 44/45's
CONTEXT.md for the same treatment of equivalent build-tooling/test-infrastructure phases. The canary's exact
design (what symbol, what leakage scenario, what assertion), the Context-reuse mechanism's exact shape (which
dotc API, what gets reset between compiles), and the specific test class chosen are all technical judgment
calls for research/planning, not user preference.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt` (172 lines) — the Tier-3 acceptance
  oracle, `object ScalaOracle` (JVM singleton) wrapping `dotty.tools.dotc.Driver` reflectively inside an
  isolated `URLClassLoader`. `compile()` (line 69) currently instantiates a **fresh `Driver`** via
  `driverClass.getDeclaredConstructor().newInstance()` on every call (line 96-97) and invokes the explicit
  3-arg `process(String[], Reporter, CompilerCallback)` overload — dotc's `Driver.process` internally builds
  its own fresh `Context` per invocation today. This is the exact call site SPEED-06's Context-reuse spike
  needs to change, and only within whatever new canary-gated test class this phase adds — `ScalaOracle`
  itself and every existing consumer of `ScalaOracle.compile()` must stay byte-identical/behaviorally
  unchanged (SC2's "no other test class's Context management changed").
- `loader: URLClassLoader by lazy` (line 57) is the shared isolated classloader all compiles already run
  through — Context reuse would layer on top of this, not replace it.
- Phase 45 precedent for the exact lifecycle shape this phase's canary-gated class will need:
  `DerivedTastyLoadSweep.kt` was converted from a JVM-singleton `object` with `by lazy` state to an
  `AutoCloseable` class instantiated per `@TestInstance(PER_CLASS)` test class and closed in `@AfterAll` —
  same per-class-scoped resource lifecycle pattern this phase's reused `Context` needs.

### Established Patterns
- `kettle-gradle-plugin/build.gradle.kts:301`'s `systemProperty("junit.jupiter.execution.parallel.enabled",
  "false")` and the fact that `kettle-testkit`/`kettle-compiler-plugin` carry zero JUnit5 parallel config
  (Phase 45) mean a new `kettle-testkit` test class runs sequentially by default — no interaction with
  Phase 45's parallel-execution work to account for.
- The configuration cache is FLAG-ONLY as of Phase 45's close (`GATE-CC-OPTIN-MODE: flag-only` in
  `gradle.properties` — not a persisted default), and `:kettle-gradle-plugin:test` specifically cannot be
  stored in it on a fresh checkout — do not assume `--configuration-cache` works for a full `check` when
  measuring this phase's own wall-clock comparisons; use plain Gradle invocations for timing unless a
  narrower, already-proven-compatible target is used.
- `.planning/research/` (per `project_kettle_test_speed_research_findings` memory) already recommended
  canary-gating any `dotc` `Context`-reuse spike and scoping it to a single test class, never a repo-wide
  default — this phase's own ROADMAP entry is that recommendation being actioned.

### Integration Points
- Independent of Phases 42-45 — no `build.gradle.kts` overlap, touches only one new/modified
  `kettle-testkit` test source file. Can be researched/planned/executed without any dependency on those
  phases' now-closed state, beyond the two build-config facts above (JUnit5 sequential-by-default,
  configuration-cache flag-only) which affect measurement methodology, not implementation.

</code_context>

<specifics>
## Specific Ideas

No specific requirements — open to standard approaches. This is a pure infrastructure/spike phase; all four
ROADMAP success criteria are already fully specified, measurable, technical outcomes, and the phase's own
goal explicitly accepts NO-GO as a legitimate, well-evidenced result rather than requiring the mechanism to
ship working.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope (infra/spike phase, no discussion held).

</deferred>

---

*Phase: 46-dotc-context-reuse-canary-spike-high-risk-canary-gated*
*Context gathered: 2026-09-22*
