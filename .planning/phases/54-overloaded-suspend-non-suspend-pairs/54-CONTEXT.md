# Phase 54: Overloaded Suspend/Non-Suspend Pairs - Context

**Gathered:** 2026-09-24
**Status:** Ready for planning

<domain>
## Phase Boundary

Two Kotlin members sharing a declared name — one `suspend fun f(...)`, one ordinary `fun f(...)` — must
derive as two distinguishable, independently callable Scala members. Proven two ways: (a) direct TASTY
inspection confirming the derived facade genuinely carries two distinct `DefDef`s with diverging descriptors
(the suspend one's trailing `Continuation` param + `Object`-erased return), not merely assumed from JVM
overload resolution; (b) both overloads called from real, compiled Scala consumer code and executed on a
real JVM, each returning its own correct result.

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion
Codebase scout (this session) found no founder-level gray area — this phase is expected to be closer to
Phase 51/53's "measure and verify" pattern than new mapper/pickler work:
- The mapper (`KotlinToScala3Mapper.kt`) has no name-keyed collision logic that would drop or merge a
  suspend/non-suspend pair — every `KFunctionDecl` maps independently into a plain `List<Scala3DefDef>`
  (`Scala3ClassDef.methods`/`Scala3ObjectDef.methods`, `kettle-model`'s `Scala3Tree.kt`), with no
  uniqueness invariant enforced on that list.
- `VarargOverloadDisambiguation.descriptorsOf` (`kettle-tasty-emitter`) already computes the suspend
  descriptor correctly (`effectiveReturn = OBJECT` when `isSuspend`, trailing `Continuation` param
  appended) — confirmed still accurate by `VarargOverloadDisambiguationSuspendTest.kt`. Since a suspend
  member's descriptor already diverges from any same-named non-suspend sibling (extra trailing param,
  `Object`-erased return), the two are "naturally" distinguishable at the JVM level the same way
  vararg-vs-array overloads are — `targetNames`' renaming path (used only when facade descriptors
  genuinely collide) is expected to never fire for this case, but that expectation itself should be
  measured against a real fixture, not assumed.
- Whether the real end-to-end proof reuses the `kettle-compiler-plugin` round-trip test harness pattern
  (established in Phase 53's `SuspendClassMemberRuntimeRoundTripTest.kt`) or adds a new dedicated
  `suspendFixture` source set to `kettle-testkit` (mirroring `varargFixture`/`Echo.kt`'s
  `VarargFixtureTest.kt` — the closest existing same-name-overload precedent, proving two colliding
  `merge(...)` overloads both link and execute) is left to the planner/executor's judgment based on which
  is more consistent with this phase's actual measured needs.
- One edge case flagged by the scout, worth a deliberate measure-not-assume check during planning/Wave 0:
  a non-suspend sibling that itself happens to take a trailing `Continuation`-typed parameter or return an
  `Object`-boxed value (a contrived but not impossible shape) — confirm this doesn't produce a genuine
  descriptor collision before assuming the general case is fully covered.
- TASTY itself does not structurally forbid two same-named `DefDef`s in one template (confirmed: the
  mapper's own existing collision-refusal comments describe the failure mode as a real scalac
  double-definition error at the CONSUMER's compile time, i.e. ordinary Scala/JVM overload-uniqueness
  enforcement by the reading compiler — not a TASTY pickle-format restriction). This phase's SC1
  ("confirmed via direct TASTY inspection, not assumed from JVM overload resolution alone") should still
  independently verify this via a real TASTY dump, per the phase's own stated skepticism.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt` (test: "two colliding
  merge vararg overloads both link and execute with real T-star syntax", ~L275) + fixture
  `kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt` (L22-27: `fun merge(vararg parts:
  String)` / `fun merge(vararg pairs: Pair<String,Int>)`) — the closest existing real same-name-overload
  end-to-end precedent, real Scala consumer compiled via `ConsumerJarOracle.compileAgainst`, both overloads
  called and executed on a real JVM.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt`
  (Phase 53) — the closest real kotlinc -> plugin -> derived facade -> scalac -> JVM harness for suspend
  specifically, reusable pattern for this phase's suspend/non-suspend pair fixture.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt` (`descriptorsOf`
  L38-55, `targetNames` L69-95) — the existing descriptor-computation/collision-renaming machinery this
  phase's real-fixture measurement should be checked against.

### Established Patterns
- `resolveOperatorAliasCollisions` (`KotlinToScala3Mapper.kt` L1015-1035) is explicitly scoped to
  synthesized operator aliases only and does not key on `isSuspend` — confirmed it never sees/touches a
  suspend/non-suspend pair.

### Integration Points
- None new — this phase composes entirely existing mapper/pickler/runtime-backing machinery from Phases
  44-53; no new `RuntimeBackingKind` or TASTY emission shape is anticipated unless Wave 0 measurement finds
  otherwise.

</code_context>

<specifics>
No specific requirements beyond the phase boundary above.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope.

</deferred>

---

*Phase: 54-overloaded-suspend-non-suspend-pairs*
*Context gathered: 2026-09-24*
