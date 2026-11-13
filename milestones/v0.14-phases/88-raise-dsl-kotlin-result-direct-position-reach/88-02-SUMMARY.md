---
phase: 88-raise-dsl-kotlin-result-direct-position-reach
plan: 02
subsystem: derivation
tags: [kotlin-result, direct-box-bridge, runtime-backing, extension-receiver, context-parameters, arrow]

# Dependency graph
requires:
  - phase: 88-01
    provides: the skip-marker split (SHADOWED_RESULT_FORWARDER_SKIP_MARKERS vs OPEN_RESULT_RECEIVER_SKIP_MARKERS) and the measured root-cause note this plan's fix closes
provides:
  - Scala3DefDef.directBridgeReceiver, mapper-computed for a direct, non-nullable kotlin.Result extension receiver
  - RuntimeBackingSpec.buildDirectBoxBridge over the full context+receiver+params+trailing parameter list
  - shadowed-ordinary-forwarder suppression keyed on an actually-built DirectBoxBridge, not on the marker flag alone
  - a real kotlinc fixture (flatMapR/describe/asResult/tagged/Peeker.peek) proving every Result-receiver shape executes from a real Scala call on a real JVM
affects: [88-03, 88-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A direct-position marker field (directBridgeReturn/directBridgeParamIndices/directBridgeReceiver) on Scala3DefDef, consulted by both the mapper (to mark) and RuntimeBackingSpec (to build a bridge and suppress the shadowed ordinary forwarder)"
    - "Shadowed-forwarder suppression keyed on an actual bridge build result (buildDirectBoxBridge(...) == null), never on the marker flag alone -- a bridge that fails to build keeps its own forwarder and located skip"

key-files:
  created: []
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DirectBoxBridgeRuntimeBacking.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/DirectBoxBridgeRuntimeBackingSpecTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ResultValueClassRuntimeRoundTripTest.kt

key-decisions:
  - "buildDirectBoxBridge mirrors VarargOverloadDisambiguation.descriptorsOf's own leading/own/trailing construction exactly (contextParams, then receiverParam, then params, then trailingUsingParam), rather than inventing a second ordering convention"
  - "Shadowed-forwarder suppression is computed inline, per def, inside methodForwarders' own nullable block -- not via a precomputed Set<Scala3DefDef> keyed by structural equality, which would risk a false-positive suppression if two unrelated defs ever happened to be data-class-equal"
  - "buildDirectBoxBridge deliberately omits typeParamBounds (kept scalac-mode, no-bounds, exactly like the pre-existing return/param computation) -- a bounded method type parameter at a bridged position stays a recorded, pre-existing residual, not fixed here"

patterns-established:
  - "A direct-position kotlin.Result marker is now receiver-aware end to end: mapper detection, model field, bridge-descriptor construction, and shadowed-forwarder suppression all key off the same three flags (directBridgeReturn/directBridgeParamIndices/directBridgeReceiver) uniformly"

requirements-completed: []  # VALCLASS-12 stays Pending -- this is plan 2 of 4; 88-04 is the closing plan and owns the tick.

duration: ~3h
completed: 2026-10-17
---

# Phase 88 Plan 02: Result-Receiver Direct Box Bridge Summary

**Fixed the receiver-dropping bug in `RuntimeBackingSpec.buildDirectBoxBridge` that caused the measured `flatMap`/`toResult`/`bind` skips (and a predicted silent miswire), by marking a direct `kotlin.Result` extension receiver and building bridge descriptors over the full context+receiver+params+trailing parameter list, plus suppressing the shadowed always-failing duplicate forwarder only when a bridge actually builds.**

## Performance

- **Duration:** ~3h
- **Tasks:** 3
- **Files modified:** 7 (4 main source, 3 test)

## Accomplishments

- `Scala3DefDef.directBridgeReceiver` added, computed by the mapper from the extension receiver's original `KTypeRef` (direct, non-nullable `kotlin.Result`), scoped to concrete members exactly like its return/param siblings.
- `RuntimeBackingSpec.buildDirectBoxBridge` rewritten to build both the bridge's own descriptor and its host descriptor over the FULL `contextParams + receiverParam + params + trailingUsingParam` list, in the same order `VarargOverloadDisambiguation.descriptorsOf` already uses for a real host — not `def.params` alone. This is exactly what the `ResultKt.flatMap`/`RaiseKt.toResult`/`RaiseContextualKt.bind` skips traced back to, and what predicted the silent 2-arg-`toResult`-vs-1-arg-`toResult` miswire.
- `methodForwarders` now suppresses the ordinary, always-skipping `Lkotlin/Result;`-typed forwarder only when THIS exact def's own `DirectBoxBridge` actually builds (re-checked inline, per def, using the identical host/receiverSource computation the real bridge builder uses) — a bridge that fails to build leaves the ordinary forwarder, and its own located skip, in place.
- `DirectBoxBridgeRuntimeBacking.emitBody` needed no code change — confirmed by the RED→GREEN run showing zero main-source diff beyond the four files already listed. Its stale comment, which claimed a receiver was "already covered by def.params," was corrected.
- A real kotlinc fixture (`RECEIVER_FIXTURE_SOURCE`) covering every shape this plan fixes — `flatMapR` (Arrow's `flatMap` shape: Result receiver + Result return + `Function1` param), `describe` (receiver-only bridge, non-Result return), `asResult` (the `toResult` shape: non-Result receiver + Result return), `tagged` (the `bind` shape: context parameter + Result receiver), and `Peeker.peek` (the class-member path, the `ResultRaise.bind` shape) — derives with **zero** runtime-backing skips and **zero** Kettle warnings, and every shape executes correctly from a real Scala 3 call on a real JVM.
- The original fixture's tolerant skip filter (`assertOnlyExpectedSkips`) was tightened to `assertNoSkips`: the duplicate `ordinaryResultOk`/`ordinaryResultFail`/`ordinaryResultParam` forwarder skips are gone now that the bridge suppresses them.

## Task Commits

1. **Task 1: RED** — `aa54633f` (test) — pinned receiver marking, full-descriptor bridges, and shadowed-forwarder suppression, including two executor-added hardening tests
2. **Task 2: GREEN** — `fd1a5a50` (fix) — `directBridgeReceiver` marker, full-descriptor bridge builder, shadowed-forwarder suppression
3. **Task 3: End-to-end** — `d06b3ba6` (test) — real kotlinc fixture proving every Result-receiver shape executes from a real Scala call

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` — `Scala3DefDef.directBridgeReceiver` field + `init` invariant (`directBridgeReceiver` implies `receiverParam != null`)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — computes `directBridgeReceiver` from the extension receiver's original `KTypeRef`, wired into the primary `Scala3DefDef` construction
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — `buildDirectBoxBridge` rebuilt over the full parameter list; `directBoxBridges` filter extended; shadowed-forwarder suppression added to `methodForwarders`; `DirectBoxBridge.paramBridgedIndices` KDoc corrected
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DirectBoxBridgeRuntimeBacking.kt` — stale `LOAD_LEADING_PARAM` comment corrected (comment-only; `emitBody`'s code is byte-identical)
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt` — 5 new `directBridgeReceiver` detection cases
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/DirectBoxBridgeRuntimeBackingSpecTest.kt` — 9 new cases (5 from the plan, 2 shadowed-forwarder-suppression cases from the plan, 2 executor-added hardening cases)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ResultValueClassRuntimeRoundTripTest.kt` — `RECEIVER_FIXTURE_SOURCE` + 2 new tests; tightened the original fixture's skip assertion

## Decisions Made

- **Suppression keying:** computed inline per def (re-calling `buildDirectBoxBridge` with the same inputs the real bridge-building call site uses) rather than via a precomputed `Set<Scala3DefDef>`. A structural-equality-keyed set risked a false-positive suppression if two unrelated defs were ever data-class-equal; recomputing per def avoids that identity hazard entirely, at the cost of calling `buildDirectBoxBridge` twice for a bridged def (cheap, pure, no side effects).
- **No `typeParamBounds` in the bridge:** kept the pre-existing no-bounds, scalac-mode descriptor computation unchanged for the new full-list build. A bounded method type parameter at a bridged position remains a recorded residual (see below), not a fix this plan attempts.
- **Scala consumer call shapes measured, not assumed:** the plan's own draft Scala spellings (`tagged(using Tag("t"))(ok(9))()`, a stored `val f: Int => Int` passed as receiver) did not compile as written. Measured and corrected: `context(...) fun Result.tagged()` is called the same way `ContextParameterAcceptanceTest`'s own `box.described()` is (`given Tag = Tag("t")` in scope, then `ok(9).tagged()`); the `asResult` receiver needed an explicit `kotlin.jvm.functions.Function1[Int, Int]` type ascription on the lambda literal, since Scala's extension-method resolution does not SAM-convert an already-typed (or unannotated) function value at the RECEIVER position the way it does for an ordinary argument position.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Smart-cast-across-modules compile error in the mapper**
- **Found during:** Task 2
- **Issue:** `extensionReceiver != null && extensionReceiver.type.dottedName == ...` failed to compile: `extensionReceiver` is a public property of `KFunctionDecl`, declared in a different module (`kettle-model`) than the mapper, so Kotlin cannot smart-cast it across the module boundary.
- **Fix:** Introduced a local `val receiverType = extensionReceiver?.type` and smart-cast on that local instead.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- **Committed in:** `fd1a5a50` (Task 2 commit)

### Executor-added hardening (beyond the plan's own text, per explicit orchestrator instruction)

The orchestrator asked for an additional guard against the single highest-risk failure mode: a def flagged for bridging whose `buildDirectBoxBridge` call fails to build must NOT have its ordinary forwarder suppressed, and its own located skip must still surface — i.e., suppression must be keyed off whether the bridge actually built, not off the flag alone.

I investigated this literal scenario exhaustively before writing the test. Given the corrected implementation, `buildDirectBoxBridge`'s own descriptor computation now evaluates the SAME set of per-position types, in the SAME order, that the ordinary forwarder's `VarargOverloadDisambiguation.descriptorsOf` evaluates (by design — the fix deliberately mirrors `descriptorsOf`'s own `leading`/`own`/`trailing` construction, for correctness). I traced every throw site in `JvmDescriptors.descriptorOf`/`methodDescriptor` (the `scala.<repeated>` sentinel, the `scala.Array` single-type-argument requirement) and confirmed that any type causing `buildDirectBoxBridge` to throw also causes `descriptorsOf` to throw identically, because both ultimately need the real declared type at every position, bridged or not. The two remaining asymmetries I found (missing `typeParamBounds`, and `descriptorsOf`'s own vararg-array-shape validity check) both run in the OPPOSITE direction from the one asked for (they make the ordinary path fail or diverge, not the bridge). I could not construct a `Scala3DefDef` where the bridge genuinely fails to build while the ordinary forwarder independently succeeds for the same def.

Given that, I added the closest achievable, still-meaningful proof of the same underlying keying-correctness concern, as two tests in `DirectBoxBridgeRuntimeBackingSpecTest.kt`:

1. **`suppression is keyed per def -- a sibling with no bridge marker keeps its own forwarder in the same facade`** — a facade with both a successfully-bridged def (`f`) and an unflagged sibling (`plain`) in the SAME spec: `f`'s forwarder stays suppressed, `plain`'s forwarder survives, and `f`'s bridge is the sole entry for `f`. This directly proves the suppression check does not leak past the specific def whose bridge actually built — the generalized form of "keyed off an actual build, not off a flag/name shared with an unrelated declaration."
2. **`a flagged def whose own descriptor is fundamentally unrepresentable gets neither a bridge nor a forwarder, and never corrupts a sibling`** — a flagged def (`broken`, `directBridgeParamIndices = {0}`) whose return type is a malformed `scala.Array` reference (two type arguments, where exactly one is required): both the bridge and the ordinary forwarder genuinely fail to build for this def (symmetrically, as the investigation above predicts), and a sibling def in the same facade is confirmed unaffected. This proves the failure mode is safe (no crash, no forwarder silently built with a wrong shape, no cross-contamination) even in the one scenario this implementation can actually produce a genuine build failure for.

Both tests are additive, pin real (measured, not assumed) behavior, and are disclosed here per the orchestrator's instruction to report what this hardening found.

---

**Total deviations:** 1 auto-fixed (1 blocking) + 1 disclosed hardening investigation with 2 added tests.
**Impact on plan:** The blocking fix was a pure compile-error correction, no behavior change. The hardening investigation found the literal requested scenario structurally unreachable given the corrected implementation (a positive finding about the fix's robustness) and substituted the closest achievable equivalent proof.

## Issues Encountered

- The plan's own draft Scala consumer spellings for `tagged` and `asResult` did not compile as written (see Decisions Made above) — measured and corrected per the `kettle-test-authoring` skill's own standing instruction to measure call-site spellings with a real `scalac` compile before trusting them.
- An initial version of the "fundamentally unrepresentable" hardening test used `Scala3TypeRef("scala", "Array", typeArguments = emptyList())`, which does NOT trigger `JvmDescriptors.descriptorOf`'s `require(typeArguments.size == 1)` check, because `Scala3TypeRef.isApplied` is `typeArguments.isNotEmpty()` — an empty-type-args Array ref takes the "unapplied" fallback branch and produces a (harmless but wrong) literal `Lscala/Array;` descriptor with no throw at all. Corrected to two type arguments, which IS `isApplied` and DOES throw.

## Duplicate-Copy Probe

`grep -rn "def.params.map { it.type }" kettle-tasty-emitter/src/main` found four other builders with the identical "drop context params/trailing param" shape `buildDirectBoxBridge` had:

- `buildDefaultForwarder` (`DEFAULT_FORWARD`) — `listOfNotNull(def.receiverParam?.type) + def.params.map { it.type }`, no `contextParams`/`trailingUsingParam`
- `buildOperatorAlias` (`OPERATOR_ALIAS`) — `def.params.map { it.type }` only, by design (an operator alias is a receiverless same-named forwarder)
- `buildValueClassMemberBridge` (`VALUE_CLASS_MEMBER_BRIDGE`) — `def.params.map { it.type }` only
- `buildCtorDefaultForwarder` (`CTOR_DEFAULT_FORWARD`) — `def.params.map { it.type }` only (against `Scala3TypeRef.UNIT`)

All four are explicitly excluded from this plan's scope by the standing scope guard (`DefaultForwarder`/`CtorDefaultForwarder`, `ValueClassMemberBridge`, operator aliases). Recorded here as residuals, not fixed. None of them currently interact with a direct-position `kotlin.Result` receiver or context parameter in any measured real-library case.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `RAISE-01` and `VALCLASS-12` both stay **Pending** in `REQUIREMENTS.md` — unchanged, as this is plan 2 of 4 and not the closing plan.
- `ArrowConsumerProofTest`'s own skip guard is now expected to go RED once a real Arrow derivation is re-measured against this fix (the `OPEN_RESULT_RECEIVER_SKIP_MARKERS` entries this plan's fix makes disappear). That re-measurement and rewrite is explicitly owned by **88-03**, not this plan.
- `88-03` can proceed directly: re-measure the real `arrow-core-jvm` skip list, call `flatMap`/`toResult`/`bind` from real Scala against real Arrow on a real JVM, and record any residual (the four duplicate-copy-probe candidates above, plus the plan's own already-recorded residuals: a suspend function with a `Result` receiver, a `$default` sibling of a Result-receiver function, a bounded type parameter in a bridged function, vararg + direct Result).

## Self-Check: PASSED

All 7 modified/created source files confirmed present on disk; all 3 task commit hashes (`aa54633f`,
`fd1a5a50`, `d06b3ba6`) confirmed present in `git log --oneline --all`; `.planning/REQUIREMENTS.md` confirmed
untouched (`git diff --stat` empty, `git status --short` empty for that path).

---
*Phase: 88-raise-dsl-kotlin-result-direct-position-reach*
*Completed: 2026-10-17*
