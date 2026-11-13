# Phase 95: kotlinx-serialization-json — Json.Default Name-Collision Fix - Context

**Gathered:** 2026-10-21
**Status:** Ready for planning

<domain>
## Phase Boundary

A bare, qualified reference to `kotlinx.serialization.json.Json.Default`, and an explicit `import` of it, both
resolve from a real Scala 3 caller against the real published `kotlinx-serialization-json-jvm` jar, resolving
the derived-package name collision between class `Json` (companion `Default`) and the colliding top-level
`Json(...)` builder function — without disturbing the builder function's own already-correct default-argument
forwarding (`from: Json = Json.Default`).

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion

This is a pure internal-engine bug-fix phase, not a user-facing design surface — there is no DSL, API shape, or
visual/interaction choice to discuss. ROADMAP.md's own 4 success criteria are already fully specific and
falsifiable (bare qualified reference, explicit import, zero regression to the builder function, real
value-asserted JVM execution on both Scala matrix legs). All implementation choices (exactly where the derived
package facade's name collision is introduced and how to disambiguate it) are at Claude's discretion, to be
determined by this phase's own research reading the real derived TASTY/class output for
`kotlinx-serialization-json-jvm`.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-testkit/.../KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` — the existing real-library
  proof test for this library (already has its stdlib-ordering workaround removed by Phase 94's closing plan);
  this phase extends it with the `Json.Default` reachability assertions
- `docs/FEATURE_PARITY.md`'s "Known gaps" entry for the `Json.Default` collision — exact measured symptom and
  file locations already disclosed there from the v0.15 sweep

### Established Patterns
- This project's own "measure before designing a fix" discipline (v0.14 Phases 86/87/88, v0.16 Phase 94) —
  research first, confirm the exact root-cause location (which derived package facade or member table actually
  collides), before writing the fix
- Regression fixtures accompany every engine fix, not just the real-library proof test

### Integration Points
- Depends only on Phase 94 (shared test-infra fixes); independent of Phases 96-102 — no code overlap expected
  with any other in-flight v0.16 phase

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond ROADMAP.md's own 4 success criteria — open to whatever fix mechanism this
phase's own research determines is correct.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope.

</deferred>
