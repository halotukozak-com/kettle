# Phase 104: html-receiver-constructor-parameter-mismatch-fix - Context

**Gathered:** 2026-10-24
**Status:** Ready for planning

<domain>
## Phase Boundary

A directly-constructed `HTML` receiver (not obtained via `createHTML()`) can reach `body` and the rest of
the tag-builder DSL, because the derived `HTML` constructor's own second parameter carries its real
`TagConsumer[String]`-shaped type instead of a bare, unparameterized `TagConsumer`.

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure/engine-fix phase, same shape as
Phase 103 and v0.16's own gap-fix phases (95-102), none of which used `/gsd:discuss-phase`. Success criteria
are entirely technical (JVM descriptor / mapper-pass correctness, real-scalac/real-JVM execution), with no
user-facing behavior to design.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `102-GATE-EVIDENCE.md` (Phase 102, `.planning/phases/102-.../`) — names this exact symptom as its own
  "new, unrelated, disclosed-not-fixed finding (102-03)": reaching `body` through a directly-constructed
  `HTML` receiver is blocked by the derived `HTML` constructor's own second parameter being mapped as a
  bare, unparameterized `TagConsumer`, which a real `TagConsumer[String]` value does not satisfy under
  Scala 3's own type rules — explored (including the one allowed fallback), never fixed, never pinned as a
  kotlinx-html tripwire (no fixture was committed for it).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt` —
  existing real-jar proof test infrastructure for this library, reusable for this phase's own real-JVM
  proof.

### Established Patterns
- Per ROADMAP.md Success Criterion 1: the exact root cause must be confirmed by direct measurement (which
  mapper/pickler step drops the type argument), not assumed from Phase 102's own exploratory note — research
  must re-derive and `javap`/dump the real constructor descriptor before any fix is designed.
- This milestone's own fix-phase shape (mirroring Phase 103 and v0.16's 95-102): research locates the exact
  root-cause file/line with real measured evidence, fix lands with a RED-first regression fixture, then a
  real-jar proof test closes the gap, finishing with disclosure in `docs/FEATURE_PARITY.md` and ticking
  HTMLDSL-06 in `REQUIREMENTS.md`.

### Integration Points
- Likely the same general area as Phase 103 (`kettle-tasty-emitter`'s runtime-backing / constructor-descriptor
  machinery) or the mapper's own constructor-parameter-type derivation (`kettle-mapper`) — left for
  `104-RESEARCH.md` to pin down exactly. Not assumed to be the same file Phase 103 touched
  (`RuntimeBackingSpec.kt`'s `buildDefaultForwarder`): this is a plain constructor-parameter type mapping, not
  a `$default` bridge descriptor.

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond the phase's own stated Success Criteria (`ROADMAP.md`) and the explicit
scope guard from the roadmap's own grouping rationale: this phase is independent of Phases 103, 105-107 — no
shared file or mechanism was found with any of them during roadmapping.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope.

</deferred>

---

*Phase: 104-html-receiver-constructor-parameter-mismatch-fix*
*Context gathered: 2026-10-24 via autonomous infrastructure-phase default (no interactive discuss needed)*
