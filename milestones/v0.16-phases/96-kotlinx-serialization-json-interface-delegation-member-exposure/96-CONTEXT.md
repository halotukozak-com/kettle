# Phase 96: kotlinx-serialization-json — Interface-Delegation Member Exposure - Context

**Gathered:** 2026-10-21
**Status:** Ready for planning

<domain>
## Phase Boundary

`JsonObject`'s own Map-style element access (`get`/`containsKey`/`size`), inherited via Kotlin interface
delegation (`by content`), is reachable from a real Scala 3 caller against the real published jar — the
metadata front-end's member classifier no longer drops a `MemberKind.DELEGATION` member outright. A bare
regression fixture (a plain `class X(...) : Interface by delegate` shape, not just this one real library) must
confirm the fix generalizes to interface delegation broadly.

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion

This is a pure internal-engine bug-fix phase, not a user-facing design surface — there is no DSL, API shape, or
visual/interaction choice to discuss. ROADMAP.md's own 4 success criteria are already fully specific and
falsifiable (`JsonObject.get` real value on real JVM, `containsKey`/`size` likewise, zero regression to
`JsonPrimitive.getContent()`, and a generalized bare-delegation regression fixture). All implementation choices
(exactly where `MemberKind.DELEGATION` is filtered out and how it should instead be surfaced) are at Claude's
discretion, to be determined by this phase's own research reading `MetadataMemberExtractor.kt`'s existing
`MemberKind.DELEGATION` filter (confirmed to exist, per the v0.16 roadmap's own phase-grouping rationale).

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-metadata-frontend/.../MetadataMemberExtractor.kt` — the metadata front-end's member classifier,
  confirmed (during v0.16 roadmap creation) to have a `MemberKind.DELEGATION` filter that drops delegated
  interface members
- `kettle-testkit/.../KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` — the existing real-library
  proof test for this library (already has its stdlib-ordering workaround removed by Phase 94's closing plan);
  this phase extends it with the `JsonObject` Map-style access assertions

### Established Patterns
- This project's own "measure before designing a fix" discipline — research first, confirm the exact
  mechanism `MemberKind.DELEGATION` members are dropped by, before writing the fix
- "Generality probe" discipline (per `kettle-measurement-first-planning`) — a fix must be checked against a
  generic interface-delegation shape, not just the one measured symptom (`JsonObject`); ROADMAP SC4 makes this
  an explicit, mandatory success criterion for this phase, not optional polish

### Integration Points
- Depends only on Phase 94 (shared test-infra fixes); independent of Phase 95 and Phases 97-102 — no code
  overlap expected with any other in-flight v0.16 phase (Phase 95 touches the same real library's proof test
  file but a different assertion area — `Json.Default` vs `JsonObject` — so both phases extend the same test
  file in different, non-conflicting sections; this is a genuine files_modified overlap risk the planner must
  account for if both execute in the same working tree before the other commits)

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
