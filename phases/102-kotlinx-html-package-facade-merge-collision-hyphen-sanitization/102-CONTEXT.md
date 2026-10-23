# Phase 102: kotlinx-html-package-facade-merge-collision-hyphen-sanitization - Context

**Gathered:** 2026-10-23
**Status:** Ready for planning

<domain>
## Phase Boundary

`kotlinx-html`'s own canonical receiver-lambda tag-builder DSL is reachable from Scala for its two
in-scope disclosed causes — the duplicate-toplevel-definition merge refusal, and the hyphenated-source-file
package-object name mismatch — without touching the already-tracked, explicitly out-of-scope `html`
default-argument-overload collision (`FIDELITY-01`).

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure/engine-fix phase. Success
criteria are entirely technical (compiler diagnostics, class-naming sanitization, real-JVM execution), with
no user-facing behavior to design. This mirrors every other gap-fix phase in this milestone (95-101), none
of which used `/gsd:discuss-phase` — the sweep's own disclosure (Phase 91) and the existing pinned-failure
tests already fully specify what "fixed" means.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt` —
  existing pinned-failure tripwire tests for both root causes, to be flipped to real value assertions.
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-*` — folders already captured real,
  measured compile-error substrings for both root causes (migrated this session from the same file).
- `docs/FEATURE_PARITY.md`'s Known-gaps section already has the root-cause disclosure text for kotlinx-html.

### Established Patterns
- This milestone's own fix-phase shape (95-101): research locates the exact root-cause file/line with real
  measured evidence, fix lands with a RED-first regression fixture, then the phase's existing
  pinned-failure/tripwire test flips to a real value assertion, closing disclosure in
  `docs/FEATURE_PARITY.md` and ticking the requirement in `REQUIREMENTS.md`.

### Integration Points
- Likely `kettle-tasty-emitter`/`kettle-mapper`'s multi-file package-object/`$package` facade merging logic
  (duplicate-toplevel refusal) and Kettle's own file-facade naming/sanitization logic (hyphen handling) —
  left for 102-RESEARCH.md to locate precisely.

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond the phase's own stated Success Criteria (ROADMAP.md) and the explicit
out-of-scope guard: `FIDELITY-01` (the `html` default-argument-overload collision) must stay untouched and
unregressed.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope.

</deferred>

---

*Phase: 102-kotlinx-html-package-facade-merge-collision-hyphen-sanitization*
*Context gathered: 2026-10-23 via autonomous infrastructure-phase default (no interactive discuss needed)*
