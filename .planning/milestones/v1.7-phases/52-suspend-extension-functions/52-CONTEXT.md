# Phase 52: Suspend Extension Functions - Context

**Gathered:** 2026-09-24
**Status:** Ready for planning

<domain>
## Phase Boundary

A Kotlin `suspend` extension function derives a Scala 3 facade that correctly composes the already-shipped
receiver-as-leading-parameter mechanism (EXT-01/02) with Phase 51's new trailing `Continuation` `using`
parameter — proven under real composition (real JVM execution, both did-not-suspend and did-suspend-and-
resumed paths), not assumed by analogy from the two mechanisms each working independently. No class/interface
members (Phase 53), no overloaded suspend/non-suspend pairs (Phase 54). Fourth phase of v1.7 (Suspend
Function Support).

</domain>

<decisions>
## Implementation Decisions

No locked implementation decisions beyond the phase boundary above. This session's own codebase scout
(2026-09-24) confirmed there is no founder-level gray area to discuss for this phase — every mechanism
involved (mapper param-clause construction, pickler clause ordering, descriptor computation, runtime-backing
forwarder emission) already treats the extension receiver and the suspend trailing-Continuation parameter as
independent, composable fields, architecturally correct by construction. User confirmed (2026-09-24, via the
recommended "Gotowe, idźmy dalej" option): proceed directly to research/planning without further discussion.

### Claude's Discretion
Everything — this is a pure composition-proof phase, matching the established pattern of every phase since
44 ("pure infrastructure/mechanical-ABI-mapping"). Both ROADMAP success criteria (SC1-SC2) are already fully
prescriptive:
- SC1: derived facade places receiver leading, `Continuation` trailing `using`, matching the real compiled
  descriptor
- SC2: proven via real JVM execution, both CPS outcomes (did-not-suspend, did-suspend-and-resumed) — not
  assumed to "just work" from the two mechanisms' isolated passing cases

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Phase 51's own real, committed measurements (direct prerequisite — the trailing-using mechanism this
phase composes against)
- `.planning/phases/51-suspend-abi-construction-base-mapping/51-GATE-EVIDENCE.md` — SC1-SC4 verdicts, the
  real `orTypePicked`/trailing-using-clause pickler mechanism, `RuntimeBackingKind.SUSPEND_FORWARD`
- `.planning/phases/51-suspend-abi-construction-base-mapping/51-VERIFICATION.md` — independent re-derivation
  confirming Phase 51's mechanisms are real and correctly wired

### This milestone's own domain research (2026-09-23)
- `.planning/research/SUMMARY.md`, `.planning/research/STACK.md`, `.planning/research/ARCHITECTURE.md`,
  `.planning/research/PITFALLS.md`

### Prior project context
- `.planning/PROJECT.md` §"Current Milestone: v1.7 Suspend Function Support"
- `.planning/REQUIREMENTS.md` — SUSPEND-03's full wording and acceptance bar
- `.planning/ROADMAP.md` §"Phase 52: Suspend Extension Functions" — the two authoritative success criteria

</canonical_refs>

<code_context>
## Existing Code Insights

*(From this session's own codebase scout, 2026-09-24 — full detail in the scout agent's report; summarized
here for planning/research to build on directly.)*

### Reusable Assets
- **Receiver mapping (EXT-01/02)**: `kettle-mapper/.../KotlinToScala3Mapper.kt` `KFunctionDecl.map`
  (~line 1126) builds `receiverParam` at ~lines 1205-1227, fully independent of the `trailingUsingParam`
  construction Phase 51 added at ~lines 1364-1368 — both passed as separate `Scala3DefDef` constructor
  fields. No refusal or special-case exists anywhere keyed on `extensionReceiver != null && isSuspend`
  (confirmed via grep, zero hits).
- **Pickler clause order**: `kettle-tasty-emitter/.../Scala3TreePickler.kt` `defDef()` (line 386) assembles
  `contextClause, contextSplitClause, receiverClause, splitClause, clause, trailingSplitClause,
  trailingUsingClause, returnType, ...` — `receiverClause` (position 3) and `trailingUsingClause` (position
  7) are maximally far apart, each computing its own SPLITCLAUSE independently. No reordering risk.
- **`VarargOverloadDisambiguation.descriptorsOf`** (`kettle-tasty-emitter/.../VarargOverloadDisambiguation.kt`
  lines 38-55) is the ONE place receiver-param and suspend-aware descriptor computation are already exercised
  TOGETHER — `leading = def.contextParams.map { it.type } + listOfNotNull(def.receiverParam?.type)` is
  pre-existing, unchanged code; Phase 51 only added `trailing`/`effectiveReturn`. Already has a passing
  pinned unit test (`VarargOverloadDisambiguationSuspendTest.kt`, "a suspend def with a leading context param
  and a receiver keeps leading order, trailing continuation last") asserting the exact composed descriptor:
  `(Lkettle/sample/Logger;Lkettle/sample/Box;ILkotlin/coroutines/Continuation;)Ljava/lang/Object;`.
- **Runtime backing**: `RuntimeBackingSpec.kt`'s `suspendForwarders` (line 895) and `methodForwarders`
  (line 827) both call the same `descriptorsOf(def)`; `ModuleFacadeRuntimeBacking.kt`'s body-emission is
  purely descriptor-driven (loads args by descriptor list + slot arithmetic, no semantic "this is a receiver"
  awareness) — receiver-as-leading-param composition already proven transparent for non-suspend extension
  forwarders; the suspend forwarder body-emission reuses the identical shape.

### Established Patterns
- What's genuinely untested (not a design gap, an integration-proof gap): a real Kotlin `suspend fun
  T.foo()` compiled through the FULL pipeline (mapper → pickler → runtime-backing → real scalac → real JVM
  execution) — no existing test combines `isSuspend` and an extension receiver end-to-end.
- `SuspendRuntimeBacking.kt`'s own KDoc flags one explicit caveat: a suspend member combined with a
  value-class-mangled host is untested (already refused in the mapper per Phase 51, `SUSPEND_VALUE_CLASS_
  COMPOUNDING`) — that's the value-class gap, not a receiver gap; not this phase's concern.

### Integration Points / Test Precedents to Model New Tests After
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionGroundTruthTest.kt` — real-scalac
  TASTY-byte-shape ground truth for `EXTENSION`/`PARAM`/`SPLITCLAUSE` receiver shapes; template for a
  suspend-extension byte-shape ground-truth test.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionRuntimeRoundTripTest.kt` — the
  strongest existing precedent: real Kotlin extension fun, through the real plugin, real `-Werror` scalac,
  executed on a real JVM via `ScalaOracle.invokeObjectMethod`. Combine this idiom with
  `SuspendAbiGroundTruthTest.kt`'s/`SuspendRuntimeBackingTest.kt`'s suspend-execution idiom for Phase 52's
  own end-to-end proof.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionContextParamProofTest.kt` — the closest
  structural sibling (extension receiver composed with ANOTHER leading-clause feature, context parameters) —
  worth reading directly as a template for how a "compose two independent clause mechanisms" proof is
  structured in this codebase.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt` (Phase 51) and
  `ExtensionMappingTest.kt` — mapper-unit-level precedents for the new suspend+extension mapper test.

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond the phase boundary — open to standard approaches. Research/planning should
build directly on the codebase scout findings above (especially `VarargOverloadDisambiguationSuspendTest.kt`,
already proving the target descriptor shape at the unit level) rather than re-deriving them from scratch.

</specifics>

<deferred>
## Deferred Ideas

- Class/interface members (SUSPEND-04) — Phase 53
- Overloaded suspend/non-suspend pairs (SUSPEND-05) — Phase 54
- End-to-end real-fixture proof (SUSPEND-08) — Phase 55
- Full `kotlinx-coroutines` primitives, suspend-lambda-as-parameter — already out of this milestone's scope

</deferred>

---

*Phase: 52-suspend-extension-functions*
*Context gathered: 2026-09-24*
