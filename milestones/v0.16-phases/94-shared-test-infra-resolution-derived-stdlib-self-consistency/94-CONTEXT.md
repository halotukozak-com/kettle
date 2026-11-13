# Phase 94: Shared Test-Infra Resolution & Derived-Stdlib Self-Consistency - Context

**Gathered:** 2026-10-20
**Status:** Ready for planning

<domain>
## Phase Boundary

`kettle-testkit`'s shared `ConsumerJarOracle.kotlinStdlibJar` helper resolves the real published
`kotlin-stdlib` jar even inside a module (like `kettle-testkit` itself) whose own project dependency on
`kettle-runtime` would otherwise shadow it, and the derived-stdlib `kotlin.collections.ArrayDeque`/
`AbstractMutableList` self-inconsistency it silently substituted is made internally consistent. Closed
first, before any other v0.16 phase, since this is cross-cutting test infrastructure that later phases' own
new real-library proof tests may otherwise silently inherit (already confirmed recurring: two independent
v0.15 sweep-wave tests hit the identical stdlib-pair crash).

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion

This is a pure internal-engine/test-infrastructure bug-fix phase, not a user-facing design surface — there
is no DSL, API shape, or visual/interaction choice to discuss. ROADMAP.md's own success criteria are already
fully specific and falsifiable (exact jar sha256 identity check, exact `IncompatibleClassChangeError`
elimination, exact regression-fixture requirements). All implementation choices (where exactly to intercept
the shadowed resolution, how exactly to fix the `ArrayDeque`/`AbstractMutableList` override inconsistency)
are at Claude's discretion, to be determined by the phase's own research reading the real
`ConsumerJarOracle.kt` and the derivation pass that marks `AbstractMutableList.size()` `final`.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarOracle.kt` — the shared helper
  whose `kotlinStdlibJar` property needs the fix
- `kettle-runtime`'s own derived-stdlib jar (built via the project's own derivation pipeline) — the
  `ArrayDeque`/`AbstractMutableList` self-inconsistency to fix lives in whatever production pass marks
  `AbstractMutableList`'s relevant method `final`

### Established Patterns
- This project's own "measure before designing a fix" discipline (v0.14 Phases 86/87/88) — research first,
  confirm the exact root-cause location, before writing the fix
- Regression fixtures accompany every engine fix, not just the real-library proof test

### Integration Points
- `koin-core`'s own `ThreadLocal<ArrayDeque<ParametersHolder>>` smoke test (in
  `KoinCoreRealLibraryConsumerProofTest.kt`) and the earlier v0.15 sweep test that independently hit the same
  bug are both named in `docs/FEATURE_PARITY.md` as places that locally worked around this — this phase's
  own success criteria (SC3) explicitly expects those workarounds to become removable

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond ROADMAP.md's own 4 success criteria — open to whatever fix mechanism the
phase's own research determines is correct.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope.

</deferred>
