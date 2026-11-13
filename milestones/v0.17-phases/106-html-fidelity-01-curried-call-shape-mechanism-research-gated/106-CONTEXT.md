# Phase 106: html-fidelity-01-curried-call-shape-mechanism-research-gated - Context

**Gathered:** 2026-10-25
**Status:** Ready for planning

<domain>
## Phase Boundary

Kettle's default-argument-overload derivation shape (currently always flat-arity overloads sharing ONE
combined argument list, never two curried lists) either genuinely supports a Scala-callable two-curried-list
shape so the library's own canonical curried call syntax resolves for `html` and every duplicated tag name,
or — if measurement shows the real fix is materially larger than this milestone's scope — the scope is
narrowed and the remainder precisely disclosed.

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure/research-gated phase, mirroring
Phase 105's own two-outcome shape and v0.16's `LOGCRASH-01` research-first discipline. Per `REQUIREMENTS.md`'s
own explicit framing, this is this milestone's single HIGHEST-RISK item: "unlike the other four, its fix
touches the mapper's own default-argument-overload derivation shape (flat single-combined-argument-list vs.
two curried lists) for every default-argument function in the engine, not just kotlinx-html's tag builders
... this requirement may turn out to be a much larger engine change than its one-line description suggests,
or may need its own narrower sub-scope once research measures the real blast radius — treat it as a
hypothesis to verify, not a guaranteed fix."

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kotlinx-html-nested-body-toplevel-collision` and `kotlinx-html-block-overload-gap` (existing tripwire
  consumer fixtures, `kettle-testkit/src/test/resources/consumerFixtures/`) — already pin the current
  (un-fixed) behavior; Success Criterion 5 requires these to be either flipped green or re-confirmed red with
  an updated, accurate disclosure.
- `102-GATE-EVIDENCE.md`/`103-GATE-EVIDENCE.md`'s own "Scope Decision — curried call shape and html overload
  collision" sections (Phases 102 and 103 both explicitly deferred this exact mechanism to "Phase 106" by
  name) — read for what's already measured about these tripwires' current state.
- Every other default-argument-overload consumer across the suite (kotlinx-datetime's `atStartOfDayIn`/
  `toInstant`, Arrow's and http4k's default-argument surfaces) — Success Criterion 4's regression surface;
  research should locate all of them before any change, not assume a short list.

### Established Patterns
- This milestone's own two-outcome phase shape (mirroring Phase 105): research measures first and produces a
  written verdict (full fix / narrower partial fix / disclosed non-fix) BEFORE any production code decision,
  per Success Criterion 1 — this is explicitly not a "measure root cause, then fix" phase like 103/104; the
  OUTCOME itself (fix vs. narrow vs. disclose) is what research must determine, with a real measured blast
  radius across the overload-derivation mechanism engine-wide.
- v0.16's `LOGCRASH-01` precedent (cited directly in `REQUIREMENTS.md`) for how a "treat as a hypothesis to
  verify" requirement was previously handled in this project — worth reading that phase's own research/gate
  evidence for the general pattern of disclosing a narrowed scope rather than forcing an oversized fix.

### Integration Points
- The mapper's own default-argument-overload derivation mechanism (exact file/function — left for
  `106-RESEARCH.md` to pin down; likely in `kettle-mapper`, generating flat-arity overloads from a Kotlin
  function's defaulted trailing parameters) — this is explicitly an ENGINE-WIDE mechanism, not a
  kotlinx-html-specific one, so research must measure every existing consumer of it, not just this library's
  own call sites.

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond the phase's own stated Success Criteria (`ROADMAP.md`) and
`REQUIREMENTS.md`'s own explicit risk-framing paragraph for `HTMLDSL-04`. The roadmap's own grouping
rationale places this phase independent of and after Phases 103-105 by deliberate risk-based sequencing
(easier, narrower fixes land first; this higher-risk, broader-mechanism phase lands last among the
kotlinx-html phases).

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope.

</deferred>

---

*Phase: 106-html-fidelity-01-curried-call-shape-mechanism-research-gated*
*Context gathered: 2026-10-25 via autonomous infrastructure-phase default (no interactive discuss needed)*
