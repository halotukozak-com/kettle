# Phase 38: Companion-Surface Backing - Context

**Gathered:** 2026-09-13 (auto mode — already fully root-caused engine fix, no user-facing gray areas; each
finding already has a written diagnosis in `post-v1.4-candidates.md` Thread 7)
**Status:** Ready for planning

<domain>
## Phase Boundary

Two related real Kettle engine bugs in how companion-object surface members get their runtime classfile
backing, both found on real `org.http4k.core` classes:

1. **COMPANION-01** — `@JvmField`-hoisted static constants (`Status.OK`, `Status.CREATED`, etc.) are
   `@JvmField`-hoisted PUBLIC STATIC FIELDS declared directly on the class itself in real Kotlin — no
   `Status$Companion` getter exists for any of them (confirmed via `javap`). Kettle's derived TASTY models
   them as companion-object GETTER methods with no backing → `NoSuchMethodError` at runtime, compiles clean.
2. **COMPANION-02** — Kotlin invoke-style companion factories (`operator fun invoke`, e.g.
   `Response(status, version)`) derive an `apply(...)` member with NO classfile backing (`NoSuchMethodError`
   at runtime) — while the REAL, correctly-backed companion factory siblings (`Response.create(...)`,
   confirmed present via `javap`) aren't reachable under EITHER `Response.create(...)` nor
   `Response.Companion.create(...)` (both fail to COMPILE, "not a member of object").

Both are suspected to share ONE broader root cause: Kettle's companion-surface derivation doesn't always
verify a member has real classfile backing reachable from Scala before exposing it as a Scala-callable
member. Fixing any of the other v1.5 gaps (Phases 39/40) or rewriting `examples/consumer-showcase`
(Phase 41) is explicitly OUT of this phase.

</domain>

<decisions>
## Implementation Decisions

### Shared root cause investigation
- [auto] Research MUST investigate COMPANION-01 and COMPANION-02 together as ONE research pass before
  deciding whether they need one unified fix or two separate ones — per `post-v1.4-candidates.md` Thread 7's
  own explicit suggestion ("worth investigating together as one research pass rather than two separate
  point-fixes"). Do not assume a shared fix; measure first.

### Backing verification, not blind trust
- [auto] The likely-needed fix shape (to be confirmed by research): before Kettle emits a companion-surface
  member as a Scala-callable name, verify real classfile backing exists for it (via ASM on the real,
  already-derived bytecode) rather than trusting the Kotlin metadata's own declared shape. `@JvmField`
  members need to be exposed as real static-field-backed accessors (or the field itself), not synthesized
  companion getters. Invoke-style `apply` needs either real backing synthesized to match, or the refusal
  redirected toward the REAL backed name (`create`) instead of the fictitious unbacked one.
- [auto] `Response.create(...)`/`Response.Companion.create(...)` currently fails to COMPILE (not just throw
  at runtime) — this is a DIFFERENT, more severe symptom than the `apply` case (which at least compiles).
  Research must root-cause why the real, correctly-backed `create` factory isn't reachable under any name
  Kettle currently exposes.

### Regression proof shape
- [auto] Real `org.http4k.core.Status`/`Response` (`http4k-core:6.58.0.0`) — rung-3: real derive → real
  scalac compile → real JVM execution, both Scala 3 matrix legs. Matches this project's own "measured, not
  assumed" discipline and this phase's own ROADMAP success criterion 4.

### Claude's Discretion
- Exact mechanism for exposing `@JvmField` constants (static-field-backed Scala `val` vs. a real getter with
  real backing)
- Whether COMPANION-01/COMPANION-02 end up as one shared fix or two, once research determines the actual
  root cause(s)
- Whether any existing `kettle-mapper` refuse needs narrowing/removal (same pattern as Phase 37's
  `ENCLOSING_CLASS_TYPE_PARAM_BOUND`/`FBOUNDED_METHOD_TYPE_PARAMETER`) or this is purely an emitter-side
  backing fix with no mapper-side refuse currently in place — research to confirm which

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Root cause and rationale
- `.planning/research/post-v1.4-candidates.md` § Thread 7 — full technical detail for both COMPANION-01 and
  COMPANION-02, including the exact `javap`/derivation-log evidence quoted from v1.4 Phase 34
  (`Kettle: skipped kettle: org/http4k/core/Status$.OK expected org/http4k/core/Status$Companion.getOK()`;
  `Kettle: skipped kettle: org/http4k/core/Response$.invoke expected
  org/http4k/core/Response$Companion.invoke(...)`)
- `.planning/research/unsupported-construct-triage.md` bucket A5 — the internal tracking entry for this
  "companion-surface backing gaps" pattern
- `.planning/PROJECT.md` § "Current Milestone: v1.5 Engine Gap Closure" — full milestone framing
- `.planning/ROADMAP.md` § Phase 38 — phase goal, success criteria, frozen-boundary expectation
  (`kettle-mapper`'s `KotlinToScala3Mapper` companion-surface derivation; `kettle-tasty-emitter`'s
  `CompanionClassWriter`, `ModuleFacadeRuntimeBacking`, `TastyAttributionPass`, `RuntimeBackingSpec`)
- `.planning/phases/37-lens-f-bound-erasure-fixes/37-04-SUMMARY.md` — Phase 37's own rung-3 measurement
  independently RE-CONFIRMED COMPANION-02 (not just cited it secondhand) while probing the http4k Lens API's
  real JVM execution; also found a new, still-unnamed `Query$` module-facade supertype-backing defect that
  is a SEPARATE, not-yet-requirement-scoped finding — worth checking during this phase's own research
  whether it shares a root cause with COMPANION-01/02 (same companion/module-facade backing family) or is
  genuinely distinct

### The code this phase touches
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — companion-surface derivation
  (exact call sites TBD by research)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CompanionClassWriter.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionPass.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`
- Sibling backing-mechanism files for pattern reference: `DefaultForwarderRuntimeBacking.kt`,
  `OperatorAliasRuntimeBacking.kt`, `CaseClassRuntimeBacking.kt`, `PlainAccessorRuntimeBacking.kt`,
  `RuntimeBackingPass.kt` (the orchestrating pass)

No other external specs — requirements fully captured in ROADMAP.md's COMPANION-01/COMPANION-02 wording and
the decisions above.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- The `*RuntimeBacking.kt` family (`DefaultForwarderRuntimeBacking`, `OperatorAliasRuntimeBacking`,
  `CaseClassRuntimeBacking`, `PlainAccessorRuntimeBacking`, `ModuleFacadeRuntimeBacking`) is this project's
  established pattern for "verify/synthesize real classfile backing for a specific derived-member shape" —
  COMPANION-01/02's fix likely either extends `ModuleFacadeRuntimeBacking` or adds a sibling backing pass
  following the same shape, rather than inventing a new mechanism.
- `RuntimeBackingSpec.kt` and `RuntimeBackingPass.kt` are the orchestration layer that decides which backing
  pass applies to which derived member and records skips — read these first to understand the current
  decision point where a companion member either gets backed or silently skipped today.

### Established Patterns
- This project's "narrow, never delete" refuse-editing convention (Phase 37's own precedent) — if research
  finds an existing mapper-side refuse causing the silent skip, narrow/remove it with a test-first regression
  guard, same as Phase 37 did for `ENCLOSING_CLASS_TYPE_PARAM_BOUND`/`FBOUNDED_METHOD_TYPE_PARAMETER`.
- Golden-byte / differential-equivalence gating whenever `Scala3TreePickler.kt`-adjacent pickler code
  changes (may not apply here if the fix is purely in the classfile-backing layer, not the pickler itself —
  research to confirm scope).

### Integration Points
- Wherever `KotlinToScala3Mapper` currently maps a Kotlin companion object's `@JvmField` constants and
  `operator fun invoke` factories into Scala3 model members is the single mapper-side integration point;
  wherever `RuntimeBackingPass`/`ModuleFacadeRuntimeBacking`/`CompanionClassWriter` currently either backs
  or skips those members is the emitter-side integration point. Research must locate both precisely.

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond the ROADMAP.md wording and the auto-selected decisions above — this phase
was pre-scoped during `/gsd:new-milestone`'s requirements-definition pass, and both findings are already
fully diagnosed (not exploratory) per `post-v1.4-candidates.md` Thread 7.

</specifics>

<deferred>
## Deferred Ideas

None new — the other four v1.5 requirements (DEFAULTBRIDGE-01, VARARG-01, EXAMPLE-02, plus the already-closed
ROBUST-01/LENS-01/FBOUND-01) are already scoped to their own phases in ROADMAP.md. The new, unnamed `Query$`
module-facade supertype-backing defect found during Phase 37's rung-3 measurement is NOT automatically
in-scope here — research should check whether it's the SAME root cause as COMPANION-01/02 (in which case
fixing it here is a natural side-effect, not scope creep) or genuinely separate (in which case it stays
routed to Phase 41/a future milestone, per Phase 37's own GATE-EVIDENCE routing).

</deferred>

---

*Phase: 38-companion-surface-backing*
*Context gathered: 2026-09-13*
