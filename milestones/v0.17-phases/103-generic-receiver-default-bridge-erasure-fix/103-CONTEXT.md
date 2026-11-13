# Phase 103: generic-receiver-default-bridge-erasure-fix - Context

**Gathered:** 2026-10-24
**Status:** Ready for planning

<domain>
## Phase Boundary

`kotlinx-html`'s generic-receiver tag-builder functions (`html`, `body`, `div`, `p`, `htmlObject`,
`htmlVar`) resolve their real compiled `$default` bridge method from a real Scala 3 caller instead of
being skipped, by threading the generic receiver's own bounded type parameter through the `$default`
descriptor computation instead of erasing it to `java.lang.Object`.

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure/engine-fix phase. Success
criteria are entirely technical (JVM descriptor correctness, real-scalac/real-JVM execution), with no
user-facing behavior to design. This mirrors v0.16's own gap-fix phases (95-102), none of which used
`/gsd:discuss-phase` — the roadmap's own grouping rationale (checked against the real source during
roadmapping) already fully specifies what "fixed" means.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `102-GATE-EVIDENCE.md` (Phase 102, `.planning/phases/102-.../`) — names the measured symptom (`html`/
  `body`/`div`/`p`/`htmlObject`/`htmlVar` each carrying exactly 2 `$default` skip entries) as its own Scope
  Decision, out of HTMLDSL-01/02's literal scope.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt` —
  existing real-jar proof test infrastructure for this library, reusable for this phase's own real-JVM
  proof.

### Established Patterns
- `RuntimeBackingSpec.buildDefaultForwarder` (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/
  classfile/RuntimeBackingSpec.kt`) is the roadmap's own already-identified root-cause location: it never
  threads a `typeParamBounds` map through its `JvmDescriptors.descriptorOf`/`methodDescriptor` calls, so a
  generic receiver's own bounded type parameter erases to `Object` instead of its real bound when computing
  the `$default` bridge's JVM descriptor used to locate the real compiled host method.
- This milestone's own fix-phase shape (mirroring v0.16's 95-102): research locates the exact root-cause
  file/line with real measured evidence, fix lands with a RED-first regression fixture, then a real-jar
  proof test flips from a skip/tripwire to a real value assertion, closing disclosure in
  `docs/FEATURE_PARITY.md` and ticking HTMLDSL-03 in `REQUIREMENTS.md`.

### Integration Points
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`'s
  `buildDefaultForwarder` and its `JvmDescriptors.kt`/`JvmErasure.kt` collaborators (confirmed by the
  roadmap's own code read before planning) — left for `103-RESEARCH.md` to pin down exactly.

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond the phase's own stated Success Criteria (`ROADMAP.md`) and the explicit
scope guard from the roadmap's own grouping rationale: this phase is independent of Phases 104-107 — no
shared file or mechanism was found with any of them during roadmapping, so this fix must not reach into
`mergeCrossFileToplevelCollisions` (Phase 105's own mechanism) or the default-argument-overload derivation
shape (Phase 106's own mechanism).

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope.

</deferred>

---

*Phase: 103-generic-receiver-default-bridge-erasure-fix*
*Context gathered: 2026-10-24 via autonomous infrastructure-phase default (no interactive discuss needed)*
