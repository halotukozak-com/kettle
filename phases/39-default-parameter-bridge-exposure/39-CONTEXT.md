# Phase 39: Default-Parameter Bridge Exposure - Context

**Gathered:** 2026-09-14 (auto mode — pre-scoped engine fix, no user-facing gray areas requiring a live
interactive session; ran in parallel with Phase 38's closing-gate builds, so this pass is READ-ONLY: no
Gradle/build/test commands were run)
**Status:** Ready for planning (research still needed — see below; this is lighter-diagnosed than Phase 38
was going into its own research pass)

<domain>
## Phase Boundary

A Kotlin function using the compiler's internal `$default`/`OverloadMarker` default-parameter
overload-bridging convention derives a Scala-callable form (a real default value, or a synthesized
no-marker overload) instead of requiring an uncallable internal sentinel parameter — confirmed fixed
against real `kotlinx.datetime.TimeZoneKt.atStartOfDayIn`/`toInstant`. This is DEFAULTBRIDGE-01 only.
Fixing VARARG-01 (Phase 40) or rewriting `examples/consumer-showcase` (Phase 41) is explicitly OUT of this
phase, matching the milestone's established one-requirement-per-phase-except-batched-pairs sequencing
(Phase 39 is deliberately independent, per ROADMAP.md/PROJECT.md's own sequencing rationale).

</domain>

<decisions>
## Implementation Decisions

### Depth of pre-existing diagnosis (sets research's starting point)
- [auto] Unlike Phase 38 (COMPANION-01/02), which went into its own research pass already root-caused to
  the exact `KmProperty`/`KmFunction`-signature level, DEFAULTBRIDGE-01's existing research
  (`post-v1.4-candidates.md` Thread 6b) is SHALLOWER: symptom-level only ("Kettle derives the raw
  internal-marked signature instead of recognizing the `$default` bridge convention"), explicitly flagged
  there as "Not previously tracked anywhere in this project's gap-tracking; a genuinely new finding" and
  "possibly a wide-reaching gap once surveyed, not necessarily kotlinx-datetime-specific." Phase 39's own
  research step (`/gsd:plan-phase 39` → `gsd-phase-researcher`) must do the same depth of fresh, direct
  measurement Phase 38's research did (read the real `kotlinx-metadata-jvm`/ASM facts off the real jar, not
  just re-cite Thread 6b) before any fix design is committed.

### Primary acceptance target stays kotlinx-datetime (avoid silent scope drift)
- [auto] REQUIREMENTS.md's own DEFAULTBRIDGE-01 wording and ROADMAP Phase 39 SC1-3 name
  `kotlinx.datetime.TimeZoneKt.atStartOfDayIn`/`toInstant` specifically as the falsifiable acceptance
  target — that stays the hard bar. Two http4k-adjacent residuals surfaced during Phase 38 that LOOK
  related are explicitly named below as investigation leads, not additional hard requirements, per this
  project's "carry forward, don't silently absorb nor silently drop" discipline (same pattern Phase 37/38
  used for the `Query$` defect and the `create(Status)` overload):
  1. **The residual `invoke$default(...)` skips on `Response$Companion`/`Request$Companion`** — confirmed
     still present AFTER COMPANION-02's own fix landed (38-05-SUMMARY.md: "three genuine, unrelated
     `invoke$default(...)` skips ... `Response`/`Request`'s own `@JvmOverloads`-style default-parameter
     bridge methods, DEFAULTBRIDGE-01's own already-routed-to-Phase-39 territory"). This looks like the
     SAME general pattern as COMPANION-02 (a Kotlin-source-name-vs-real-JVM-name divergence,
     `invoke$default` vs. the real `create$default`) but manifesting in the *reduced-arity default-overload*
     code path (`DefaultForwarderRuntimeBacking`/DEFARG-02) rather than the full-arity path COMPANION-02
     fixed — i.e. `JvmSignatureFacts.jvmName` awareness may not yet be threaded into
     `DefaultForwarderRuntimeBacking`'s/`RuntimeBackingSpec.DefaultForwarder`'s own target-name computation.
     Worth checking fresh whether fixing this is a natural side effect of DEFAULTBRIDGE-01's own fix
     mechanism, a trivial follow-on of COMPANION-02's already-landed `JvmSignatureFacts` plumbing, or a
     third, separate thing.
  2. **The metadata-invisible 1-arg `create(Status)` `@JvmOverloads` overload on `Response`'s companion**
     — real bytecode (`javap`-confirmed by 38-RESEARCH.md), genuinely absent from Kotlin's own
     `KmClass.functions` metadata (only the full-arity `create(Status,String)`/`invoke` declaration is
     visible there). `deferred-items.md`'s own suggested follow-up explicitly routes this here ("Route to
     Phase 39 (DEFAULTBRIDGE-01) or Phase 41's own milestone convergence"). Reaching it needs
     bytecode-level `@JvmOverloads` detection (ASM-level, not `kotlin-metadata-jvm`-level) — genuinely
     `@JvmOverloads`-shaped, structurally close to but not identical to the `OverloadMarker` convention
     Thread 6b names for kotlinx-datetime; research should determine whether one mechanism covers both or
     they need separate handling.
  If research finds the kotlinx-datetime fix mechanism naturally covers either or both residuals, land that
  coverage as a bonus (matches this phase's own frozen-boundary files anyway); if not, re-defer them by name
  to Phase 41/a future phase exactly as Phase 38 did for `Query$` — do not treat either as a blocking gate
  for DEFAULTBRIDGE-01's own acceptance criteria (SC1-3 name kotlinx-datetime specifically).

### No regression to the existing DEFARG-01/02/03 mechanism
- [auto] ROADMAP Phase 39 SC4 is explicit: "No regression to functions already correctly deriving default
  arguments via the existing v1.1 DEFARG-01/02/03 mechanism." The existing `DefaultForwarderRuntimeBacking`/
  `CtorDefaultForwarderRuntimeBacking`/`RuntimeBackingSpec.DefaultForwarder`/
  `CaseClassSynthesis`/`KotlinToScala3Mapper`'s DEFARG-02 trailing/non-trailing-overload-synthesis logic
  (v1.1 Phase 14, `14-DEFARG-VERDICT.md`) is the ordinary, ALREADY-WORKING plain-int-mask `$default`
  convention — DEFAULTBRIDGE-01 must NOT weaken or replace it. The likeliest fix shape (to be confirmed by
  research, see code_context below) is a GENERALIZATION alongside it, not a rewrite.

### Regression proof shape
- [auto] Real `org.jetbrains.kotlinx:kotlinx-datetime-jvm` (the same artifact/version already resolved by
  Phase 33's own fixture work, per `unsupported-construct-triage.md`/`post-v1.4-candidates.md` — research
  to confirm exact pinned version) — rung-3: real derive → real scalac compile → real JVM execution, both
  Scala 3 matrix legs. Matches this project's own "measured, not assumed" discipline and this project's
  established Phase 36/37/38 closing-plan convention (full blanket gate + `*-GATE-EVIDENCE.md` + a permanent
  hard-asserted rung-3 test, not a scratch probe).

### Claude's Discretion
- Exact fix shape: whether OverloadMarker-based functions can reuse the EXISTING `DEFAULT_FORWARD`
  `RuntimeBackingKind`/`DefaultForwarderRuntimeBacking` mechanism (recognizing a trailing
  sentinel-typed parameter the same way the existing mechanism recognizes the trailing `int mask,
  Object marker` pair) versus needing a new, adjacent `RuntimeBackingKind` — research's call, following
  this project's own "narrow, never delete; generalize an existing family where the shape matches" bias
  (Phase 37's FBOUND-01 narrowing, Phase 38's `*RuntimeBacking.kt` sibling-file convention).
- Whether the fix needs new `kettle-model` IR fields (`KFunctionDecl`/parameter-level "this parameter is an
  internal overload-bridging sentinel, not real user-supplied data" fact) or can be computed entirely from
  existing ASM/metadata facts at mapper time, mirroring COMPANION-01/02's `JvmSignatureFacts`-threading
  pattern (ROADMAP Phase 39's own frozen-boundary expectation names `kettle-model` as conditional: "if the
  bridge needs a new IR shape").
- Whether `kettle-metadata-frontend` needs new detection at all, or whether `OverloadMarker`-typed
  parameters are already visible as ordinary `KmValueParameter`s with no special metadata flag (in which
  case detection would need to be by TYPE, e.g. recognizing a parameter typed
  `kotlinx.datetime.internal.OverloadMarker`-shaped, or by a `-Xno-param-assertions`-style
  bytecode signature pattern) — an open research question, not yet measured this session (READ-ONLY
  constraint below).
- Whether the two http4k residuals above get their own dedicated regression tests in this phase or are
  purely investigated/noted — Claude's call once research determines whether they share the fix mechanism.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Root cause and rationale (existing, pre-phase research — SHALLOW, treat as a starting point not a
verdict; re-measure fresh per this project's own discipline)
- `.planning/research/post-v1.4-candidates.md` § Thread 6 (specifically 6b, "Kotlin's internal
  default-parameter bridge (`$default`/`OverloadMarker`) not exposed to Scala callers") — the only existing
  root-cause writeup for this gap; symptom-level, not yet measured to the `KmFunction`/ASM-signature level
  the way Phase 38's research measured COMPANION-01/02.
- `.planning/research/unsupported-construct-triage.md` bucket B6 — the internal tracking entry, cross-links
  B3 (`DEFAULT_ARGUMENT` residual, `FIDELITY-01`) as related-but-distinct: B3 is about defaults Kettle
  REFUSES to derive at all (secondary ctor, abstract member, extension/contextual function defaults); B6 is
  about defaults Kettle DOES derive, just with the wrong (uncallable) shape.
- `.planning/PROJECT.md` § "Current Milestone: v1.5 Engine Gap Closure" — full milestone framing.
- `.planning/ROADMAP.md` § Phase 39 — phase goal, 4 success criteria, frozen-boundary expectation
  (`kettle-mapper`'s `KotlinToScala3Mapper` default-argument derivation; `kettle-model` conditionally;
  `kettle-metadata-frontend` conditionally).
- `.planning/REQUIREMENTS.md` — DEFAULTBRIDGE-01's exact wording (Default-Parameter Bridging section) and
  the Traceability table row (Phase 39, currently Pending).
- `.planning/phases/38-companion-surface-backing/deferred-items.md` — the metadata-invisible
  `create(Status)` 1-arg overload finding, explicitly routed here.
- `.planning/phases/38-companion-surface-backing/38-05-SUMMARY.md` — the residual `invoke$default(...)`
  skip finding on `Response`/`Request` post-COMPANION-02-fix, explicitly named as DEFAULTBRIDGE-01
  territory.
- `.planning/phases/38-companion-surface-backing/38-RESEARCH.md` — worth reading in full as a MODEL for how
  this phase's own research pass should be conducted (direct `kotlin-metadata-jvm`/`javap` measurement
  against the real jar, not symptom-inference), even though its own subject (companion backing) is a
  different, already-closed gap. Its "Don't Hand-Roll" table and `JvmSignatureFacts`-is-already-built
  pattern are directly relevant precedent.

### The existing DEFARG-01/02/03 mechanism this phase must not regress, and the most likely reuse target
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt` —
  the shared body-emission + real-host verification for `RuntimeBackingKind.DEFAULT_FORWARD` (DEFARG-01/02);
  its own KDoc documents kotlinc's real `<name>$default(<receiver?>, <all original value-parameter types>,
  int mask, java.lang.Object marker)` ABI convention this mechanism already targets — the most likely
  starting point for generalizing to an `OverloadMarker`-typed trailing sentinel instead of/alongside the
  plain `int mask`.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — the
  `DefaultForwarder`/`CtorDefaultForwarder` spec shapes and the orchestrating
  `RuntimeBackingPass.kt` — read `RuntimeBackingKind`'s full enum before deciding whether to extend
  `DEFAULT_FORWARD` or add a sibling kind (same open-question shape Phase 38's research flagged for its own
  new kind).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — the DEFARG-02
  trailing/non-trailing-overload-synthesis logic (search `DEFARG-02`) and the one existing nearby refuse at
  ~line 1305-1319 (`VALCLASS-01`'s "value-class-mangled function with a Kotlin default parameter" refuse —
  confirmed UNRELATED to DEFAULTBRIDGE-01 by this pass's own read, but worth knowing it exists as the
  nearest precedent for a function-level default-parameter refuse in this file).
- `.planning/milestones/v1.1-*` / `14-DEFARG-VERDICT.md` (v1.1 Phase 14, archived) — the original
  ground-truth measurement this whole mechanism was built from; read if research needs to reconfirm the
  plain-mask ABI shape before comparing it against `OverloadMarker`'s shape.

No other external specs — requirements fully captured in ROADMAP.md's DEFAULTBRIDGE-01 wording, the
decisions above, and the canonical refs list.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- The `*RuntimeBacking.kt` family (`DefaultForwarderRuntimeBacking`, `CtorDefaultForwarderRuntimeBacking`,
  `OperatorAliasRuntimeBacking`, `CaseClassRuntimeBacking`, `ModuleFacadeRuntimeBacking`,
  `CompanionFieldRuntimeBacking` — the last one landed THIS milestone, Phase 38) is this project's
  established pattern for "verify/synthesize real classfile backing for a specific derived-member shape."
  `DefaultForwarderRuntimeBacking` is almost certainly the direct ancestor/reuse target for
  DEFAULTBRIDGE-01 — it already solves "kotlinc's own `$default` bridge needs a Scala-callable
  reduced-arity forwarder," which is structurally the SAME problem DEFAULTBRIDGE-01 names, just for a
  richer/different bridge-parameter shape (`OverloadMarker` sentinel vs. plain `int` mask).
- `JvmSignatureFacts.kt` (`kettle-metadata-frontend`), wired for the first time this milestone by
  COMPANION-01/02 (Phase 38) — if DEFAULTBRIDGE-01 also turns out to be a source-name-vs-real-JVM-name
  divergence (plausible for the `invoke$default` residual specifically), this is the exact
  already-built-and-now-proven-wireable mechanism to reuse, following Phase 38's own precedent.
- `CaseClassSynthesis.kt`'s DEFARG-01 partial-`copy` overload-set construction — a second, independent
  precedent (alongside `DefaultForwarderRuntimeBacking`) for "synthesize N reduced-arity Scala overloads
  from one Kotlin declaration with defaults," in case the fix needs its own synthesis logic rather than
  reusing DEFARG-02's directly.

### Established Patterns
- This project's "narrow, never delete" refuse-editing convention (Phase 37/38 precedent) — IF research
  finds an existing refuse causing today's uncallable-sentinel derivation (not yet located this pass — see
  Open Question below), narrow/remove it with a test-first regression guard.
- "Verify against real host bytes before emitting, skip with a located reason otherwise, never emit
  bytecode that lies" — the `*RuntimeBacking.kt` family's universal discipline; any new backing mechanism
  this phase adds should follow it.
- Synthetic, real-`kotlinc`-compiled `.jar` fixtures (not in-repo IR/compiler-plugin source) for fast,
  network-independent regression coverage of a real-jar-derivation-path bug — Phase 38's own
  `companionFixture` precedent (38-RESEARCH.md Open Question 2's recommendation), likely reusable shape for
  a `kotlinx-datetime`-adjacent OverloadMarker fixture here.

### Integration Points
- Wherever `KotlinToScala3Mapper` currently maps a Kotlin function whose real JVM signature carries an
  `OverloadMarker`-shaped (or otherwise non-plain-int-mask) default-bridge sentinel is the mapper-side
  integration point — NOT YET LOCATED this pass (no existing test/refuse names `OverloadMarker` anywhere in
  `kettle-mapper`/`kettle-model`/`kettle-metadata-frontend` `src/main`, confirmed by this pass's own grep).
  Locating this exact code path (today it must be falling through to ordinary parameter derivation, since
  nothing refuses it) is Phase 39's own research pass's first job.
- `DefaultForwarderRuntimeBacking`'s `verify`/`emitBody` pair is the emitter-side integration point IF the
  fix generalizes the existing `DEFAULT_FORWARD` mechanism; a new sibling `*RuntimeBacking.kt` file is the
  alternative, per the `RuntimeBackingKind` open question above.

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond ROADMAP.md's wording and the decisions above — this phase was pre-scoped
during `/gsd:new-milestone`'s requirements-definition pass. Unlike Phase 38, this gap's existing research
(Thread 6b) is genuinely shallow ("a genuinely new finding," "not previously tracked") — Phase 39's own
`/gsd:plan-phase 39` research step should expect to do real root-cause measurement work, not just confirm
an already-diagnosed fix shape. This pass is READ-ONLY (Phase 38's closing gate was running concurrent
Gradle builds against the same checkout at the time this context was gathered — no build/test command was
run to verify anything above; every claim here is either read directly from source or cited from an
existing written document).

</specifics>

<deferred>
## Deferred Ideas

None new beyond what's already named above as investigation leads (the `invoke$default` residual and the
`create(Status)` 1-arg overload) — both explicitly carried forward from Phase 38, not scope creep introduced
here. VARARG-01 (Phase 40) and EXAMPLE-02 (Phase 41) remain their own phases, untouched by this context.

</deferred>

---

*Phase: 39-default-parameter-bridge-exposure*
*Context gathered: 2026-09-14*
