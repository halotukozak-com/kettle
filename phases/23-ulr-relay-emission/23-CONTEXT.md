# Phase 23: ULR Relay Emission - Context

**Gathered:** 2026-04-27 (autonomous / Claude's Discretion)
**Status:** Ready for planning

<domain>
## Phase Boundary

Make the ULong/UInt range/progression extensions reachable via a relay-emission path. v2.2 Phase 19 added `kotlin/ranges/ULongProgression` + `kotlin/ranges/UIntProgression` to `CodeGenerator.problematicReceivers` (line 61-64), eliminating Dotty cyclic-reference errors but dropping the ~12 receiver-method definitions. v2.3 Phase 23 keeps the suppression of native receivers (Dotty cyclic-ref blocker is permanent without TASTy support) and emits the dropped methods through a relay file with a non-conflicting receiver — analogous to the Phase 14 `kotlin_interop_duration_relay.scala` pattern, which made `Duration` reachable via Long-receiver delegation despite its inline-class metadata being unreadable.

</domain>

<decisions>
## Implementation Decisions

### Two-plan split

**Plan 23-01 (Wave 1): Investigation spike → ULR-RELAY-DECISION.md**
- Compare candidate relay shapes:
  - **Option A — Long surrogate receiver**: emit `extension (self: Long) def reversed: ULongProgression = ...` with conversion at call site. Symmetric with Phase 14 Duration relay. Issue: Long is too broad — extension would shadow / collide with non-ULong contexts.
  - **Option B — Companion namespace**: emit `object kotlin.interop.ulr.ULongProgressionOps` with static-style methods `def reversed(self: ???): ???`. Caller invokes as `ULongProgressionOps.reversed(progression)`. No receiver conflict, but ergonomic loss.
  - **Option C — Wrapper opaque type**: emit `opaque type ULongProgressionRelay = SomethingDottyCanRead` plus extensions on the relay type. User constructs via factory.
  - **Option D — Reflection-based extension on a Wrapper class**: similar to inline-class wrapper pattern (`kotlin.time.Duration`) but ULongProgression isn't `@JvmInline value class` (Phase 19 spike confirmed). May not apply.
- Compare prior art: `kotlin_interop_duration_relay.scala` uses Long surrogate receiver pattern with Duration delegation through reflection.
- Pick winning option, document in `ULR-RELAY-DECISION.md`.
- Requirements: ULR-RELAY-01.

**Plan 23-02 (Wave 2, depends on 23-01): Implement chosen option + tests**
- TDD RED: write test asserting ≥12 method defs in expected relay output location.
- GREEN: implement chosen relay path. ≤ 50 lines plugin source diff (per REQUIREMENTS.md surgical constraint). NEVER touch `unsupportedReceiverTypes`. `problematicReceivers` may stay (preferred — keep suppression intact, relay adds methods elsewhere) OR shrink (only if relay completely replaces the problematic emission path).
- Verify: KotlinMangledOperatorsTest 32-test family green; `sbt example/clean example/compile` exits 0; new `ULongRangeRelayTest` exercises a sample call site end-to-end; ≥12 grep-verifiable extension defs.
- Requirements: ULR-RELAY-02..06.

### Hard constraints
- NEVER add unsigned range/progression types to `unsupportedReceiverTypes` (line 33 in CodeGenerator). Documented 194-test regression in v2.1.
- Surgical diff: ≤ 50 lines net change in plugin/src/main (excluding tests + relay file template).
- Phase 14 relay pattern is the prior art — read `kotlin_interop_duration_relay.scala` carefully before designing.

### Risk mitigation
- ULong/UInt have NO Long/Int conversion that's lossless and preserves semantics for all use sites. Investigation must confirm Option A's call-site ergonomics work for the methods we want to expose (`reversed`, `step`, `contains`, `isEmpty`).
- If no option is genuinely viable, the spike output may be: "relay path not feasible; defer ULR-RELAY-03/05 to v3 or document permanent deferral". That's an acceptable spike outcome — surfaces honest capability boundary, doesn't force a fix.

### Claude's Discretion
- Which option wins — depends on spike findings.
- Whether the relay file is generator-emitted (CodeGenerator branch on receiver type) OR hand-written runtime (like DurationSyntax.scala). Hand-written is simpler if the method count is small and stable; generator-emitted is correct if the methods need to track upstream Kotlin stdlib changes.
- Test count + style (planner picks based on chosen option).

</decisions>

<code_context>
## Existing Code Insights

### Key Files
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — `problematicReceivers` Set at line 61-64; usage at lines 250, 1174-1178 (filter + isInternalOrUnsupported guard).
- `.planning/milestones/v2.2-phases/19-ulong-uint-range-receiver-extensions/ULR-DECISION.md` (or `.planning/phases/19-ulong-uint-range-receiver-extensions/ULR-DECISION.md`) — Phase 19 spike findings; BRANCH D-hybrid verdict.
- Phase 14 prior art: search for `kotlin_interop_duration_relay.scala` in generated example output OR `WrapperGenerator.scala:renderConflictingWrapper` for relay-emission code path.
- `runtime/src/main/scala/kotlin/time/DurationSyntax.scala` — Phase 17 hand-written runtime extensions for Duration. Could serve as template if relay is hand-written.

### Known patterns (from prior phases)
- Phase 14 `WrapperGenerator.renderConflictingWrapper` emits relay objects for inline classes whose classfile cannot be read.
- Phase 16 fix: `WrapperGenerator.renderConflictingWrapper` filters proxy methods via `isSafeForRelay` — relevant if Phase 23 emission goes through similar path.
- Phase 17 hand-written runtime extension pattern: file in `runtime/src/main/scala/kotlin/time/`, delegates via direct stdlib calls (`DurationKt.toDuration`), reflection-based boxing where needed.

</code_context>

<specifics>
## Specific Ideas

Phase 14 Duration relay shape (illustrative — verify before assuming):
```scala
// kotlin_interop_duration_relay.scala
package kotlin.interop

object Duration:
  extension (self: Long)
    @targetName("durationPlus")
    def +(other: Long): Long = ...  // delegated via DurationKt static
```

Possible Phase 23 shape (Option A speculative):
```scala
// kotlin_interop_ulong_range_relay.scala (hand-written or generator-emitted)
package kotlin.interop.ulr

extension (self: kotlin.ranges.LongRange) // Long-backed; valid Scala 3 receiver
  def asULongProgression: ??? = ???  // reflection bridge

object ULongProgressionOps:
  def reversed(progression: ???): ??? = URangesKt___URangesKt.reversed(progression)
```

The exact shape is for the spike to determine.

</specifics>

<deferred>
## Deferred Ideas

- ULongRange / UIntRange (separate from Progression) — investigation spike treats them as same family; if the relay shape extends naturally, include; otherwise document.
- TASTy generation for ULong types — v3 architectural change; not addressable in v2.3.
- Auto-conversion `(1uL..10uL).asScala` — depends on Kotlin literal syntax + Scala bridge; may require runtime-side helper, design during Plan 23-02.

</deferred>
