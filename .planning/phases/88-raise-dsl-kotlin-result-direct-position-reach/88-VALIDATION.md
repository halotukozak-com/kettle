---
phase: 88
slug: raise-dsl-kotlin-result-direct-position-reach
status: closed
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-17
---

# Phase 88 — Validation Strategy

> **Planner refinement, 2026-10-17 (source read plus skip-text arithmetic, not yet measured; the 88-0N PLAN
> objectives, not this file, are what executors follow).** `RuntimeBackingSpec.buildDirectBoxBridge` builds
> both bridge descriptors from `def.params` alone. It never includes `def.contextParams`, `def.receiverParam`
> or `def.trailingUsingParam`, even though `DirectBoxBridgeRuntimeBacking.emitBody`'s comment says the receiver
> is "already covered by def.params". This explains two skip entries exactly: `ResultKt.flatMap(Function1)Object`
> and the zero-argument `RaiseKt.toResult()Object` are the receiver-dropped bridges of
> `Result<A>.flatMap(transform)` and `EagerEffect<Throwable, A>.toResult()`. It also predicts a silent miswire:
> the 2-argument `EagerEffect.toResult(recover)` bridge drops its receiver to `(Function1)Object`, which is
> the real host of the 1-argument overload, so it is "backed" against the wrong method. So Open Question 2 is
> most likely the same root cause, not a third bug. `emitBody` already unboxes any descriptor index in
> `paramBridgedIndices`, so the fix belongs in `buildDirectBoxBridge` plus a new mapper receiver marker, not in
> `emitBody`. The remaining `flatMap`/`result`/`toResult`/`bind` entries carrying `Lkotlin/Result;` on the host
> side are the always-failing duplicate ordinary-`Forwarder` attempts that every bridged def also gets. 88-02
> suppresses them when a bridge is built, so VALCLASS-12's "removed from the skip list" holds literally.
> `ResultRaise.bind` is a final class member extension with the same receiver shape, so it is reached through
> the class-member bridge path. 88-03 measures it.

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle's `test` task per module |
| **Config file** | none per-module beyond Gradle's own JUnit Platform wiring |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.*Result*" --tests "dev.kettle.mapper.ContextParameterMappingTest"` (mapper-level, sub-second) |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| **Estimated runtime** | Quick run: sub-second. Full single-leg `./gradlew build --continue` closing gate: roughly an hour (matching Phases 84-87's own measured runtimes; single Scala leg only, `kettleScalaLtsVersion`/`kettleScalaLatestVersion` both `3.9.0`). |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.*Result*"` (fast unit tier)
- **After every plan wave:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --continue`
- **Before `/gsd:verify-work`:** `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` plus the full single-leg `./gradlew build --continue` gate, with every failure freshly reproduced on THIS phase's own pre-phase base commit in a disposable worktree
- **Max feedback latency:** ~1 second (quick run)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|--------------------|-------------|--------|
| 88-01-T1 | 88-01 | 1 | RAISE-01 (SC1/SC2, zero engine change) | acceptance: new permanent `ArrowConsumerProofTest` methods for `either`/`ensure`/`raise` (SC1) and `recover` (SC2), unqualified package-call form, un-annotated lambda literal, real JVM | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ | ✅ |
| 88-01-T2 | 88-01 | 1 | RAISE-01 (SC3, dead-gate regression pin) + VALCLASS-12 (already-working half) | regression: explicit assertion that zero `CONTEXT_RECEIVER_OR_RAISE` diagnostics appear for the real Arrow derivation; new `result`/`context.result` boxed-`kotlin.Result` proof; skip-marker guard split into shadowed-duplicate (2) vs still-open (6) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ | ✅ |
| 88-02-T1 | 88-02 | 2 | VALCLASS-12 (receiver-aware bridge, RED) | unit: `ValueClassMappingTest`/`DirectBoxBridgeRuntimeBackingSpecTest` cases pinning the receiver-dropped bridge gap | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test` | ✅ | ✅ |
| 88-02-T2 | 88-02 | 2 | VALCLASS-12 (receiver-aware bridge, GREEN) | unit+runtime: `Scala3DefDef.directBridgeReceiver` + full context+receiver+params+trailing-parameter `buildDirectBoxBridge`; shadowed-ordinary-forwarder suppression keyed on an actual bridge build | same command as T1, now green | ✅ | ✅ |
| 88-02-T3 | 88-02 | 2 | VALCLASS-12 (real kotlinc fixture, end-to-end) | acceptance: `flatMapR`/`describe`/`asResult`/`tagged`/`Peeker.peek` fixture derives with zero skips and executes correctly from a real Scala call on a real JVM | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.ResultValueClassRuntimeRoundTripTest"` | ✅ | ✅ |
| 88-03-T1 | 88-03 | 3 | VALCLASS-12 (real-jar re-measurement) | acceptance: fresh, cache-cleared re-measurement of the real `arrow-core-jvm:2.2.3` skip list — `0` entries, all 8 pre-fix markers gone; skip guard rewritten to one skip-free assertion | `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ | ✅ |
| 88-03-T2 | 88-03 | 3 | VALCLASS-12 (real Scala calls) | acceptance: `toResult` (both overloads), context `bind`, and `ResultRaise` class-member `bind` all execute on a real JVM; `flatMap` structural-only proof + disclosed residual (Scala 3 cross-file toplevel collision) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ | ✅ |
| 88-04-T1 | 88-04 | 3 | RAISE-01 + VALCLASS-12 (docs correction) | `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` corrected to the measured Raise DSL / `kotlin.Result`-receiver boundary; `docs/USAGE.md` Scala call-site guidance section added | `grep` checks against `git show HEAD:docs/*` (see 88-04-PLAN.md Task 1 `<verify>`) | ✅ | ✅ |
| 88-04-T2 | 88-04 | 3 | RAISE-01 + VALCLASS-12 (closing gate + ticks) | single-leg closing gate, `88-GATE-EVIDENCE.md`, RAISE-01/VALCLASS-12 ticked per the pre-declared decision rule | `./gradlew build --continue` | ✅ | ✅ |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky.*

---

## Wave 0 Requirements

- [x] `ArrowConsumerProofTest.kt` — new permanent test methods for SC1 (`either`/`ensure`), SC2 (`recover`), and VALCLASS-12's already-working half (`RaiseKt.result`/`RaiseContextualKt.result`), all using the UNQUALIFIED package-call form (never a bare `XxxKt` class import — that silently resolves to the real, un-derived class) and an un-annotated lambda literal (explicit param types break Scala 3's SAM conversion against Kotlin's doubly-wildcarded generic signature). `kettleRuntimeJar` added to `extraRuntimeJars` for each, mirroring the existing context-parameter `raise` test. (88-01)
- [x] An explicit assertion (not a `println`) that zero `CONTEXT_RECEIVER_OR_RAISE`/"unrepresentable context/Raise" diagnostics appear anywhere in `mapperUnsupported`/`frontEndDiagnostics` for the real Arrow derivation (SC3). (88-01)
- [x] Skip-marker split: `RaiseKt.result`/`RaiseContextualKt.result`'s two markers moved to `SHADOWED_RESULT_FORWARDER_SKIP_MARKERS` (already-expected-skip category, mirroring `ordinaryResultOk`'s pattern); `flatMap`/`toResult`/`bind`'s six markers moved to `OPEN_RESULT_RECEIVER_SKIP_MARKERS` (88-01), later deleted entirely once the real jar measured skip-free (88-03).
- [x] A new mapper/emitter-level unit test pinning the receiver-position `kotlin.Result`-erasure gap: `ValueClassMappingTest` (5 cases) + `DirectBoxBridgeRuntimeBackingSpecTest` (9 cases). (88-02)
- [x] The mapper fix: `Scala3DefDef.directBridgeReceiver` extends receiver-aware marking; `RuntimeBackingSpec.buildDirectBoxBridge` rebuilt over the full context+receiver+params+trailing parameter list; shadowed-ordinary-forwarder suppression keyed on an actual bridge build. (88-02)
- [x] A dedicated, fresh real-jar measurement of `toResult` and `RaiseContextualKt.bind` AFTER the receiver fix landed: `0` skips measured (all 8 pre-fix markers gone), both `toResult` overloads and both `bind` forms (context-parameter and class-member) execute on a real JVM. `flatMap` is off the skip list too but blocked from a real Scala CALL by an unrelated Scala 3 cross-file toplevel-name collision — disclosed, not fixed (88-03).
- [x] `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md`'s Raise-DSL and `kotlin.Result` direct-position rows corrected to the measured boundary; `docs/USAGE.md` Scala call-site guidance section added. (88-04)
- No new test framework/config needed — every harness this phase needed (`ArrowConsumerProofTest`, mapper-level unit tests) already existed.

---

## Scope Notes (from research, for the planner)

- **RAISE-01 needs ZERO engine changes.** The `CONTEXT_RECEIVER_OR_RAISE`/`isOutOfScope` gate the ROADMAP names as the blocker is dead code on every real derivation path (`skippedParameterKinds` is populated for no kind by either real front end — confirmed by direct source read of `IrModuleExtractor.kt` and `MetadataMemberExtractor.kt`). A plan task that proposes editing `isOutOfScope`, `skippedParameterKinds` population, or the `CONTEXT_RECEIVER_OR_RAISE` enum constant is solving a problem that does not exist in the current tree — do not do this.
- **The real RAISE-01 blocker was a Scala-3 call-site SAM-conversion pitfall**, not an engine gap: Kotlin's declaration-site variance (`Raise<in Error>`, `Function1<in P1, out R>`) makes kotlinc emit a doubly-wildcarded generic signature (`Function1<? super Raise<? super Error>, ? extends A>`) that Scala 3.9.0 can only SAM-convert from an UN-ANNOTATED lambda literal, never an explicitly-parameter-typed one. Kettle's derived descriptor is a faithful, correct reproduction of kotlinc's real signature — this is consumer-facing guidance to document, not a Kettle defect.
- **Methodology trap — always use the unqualified package-call form.** Kettle's derived jar keeps the real, original `RaiseKt.class` alongside its own new `RaiseKt$package$.class` facade. Importing a bare `XxxKt` class name and calling `XxxKt.member(...)` resolves to the REAL class via ordinary Java/Kotlin interop, bypassing Kettle's derivation entirely — a false positive (or false negative for `result`, which looks "broken" only because the wrong, un-boxed method ran). Every new fixture/probe for this phase MUST use the unqualified package-member form or a specific named import, mirroring the already-shipped context-parameter `raise` test.
- **VALCLASS-12 is at least two distinct root causes — do not conflate them.** `RaiseKt.result`/`RaiseContextualKt.result` (no extension receiver) ALREADY WORK end-to-end today; their skip-list entries are harmless, expected duplicate-forwarder skips (same category as the already-shipped `ordinaryResultOk` fixture). `ResultKt.flatMap` (and likely `RaiseContextualKt.bind`, structurally identical) is the genuinely open gap: the direct-position box/unbox bridge (`directBridgeReturn`/`directBridgeParamIndices` in `KotlinToScala3Mapper.kt` lines ~1576-1591) checks only `returnType` and `valueParameters` for `kotlin.Result`-ness, never `extensionReceiver`.
- **`toResult` and `bind` need their OWN fresh measurement before being scoped as "fixed by the same patch."** `bind`'s shape is structurally identical to `flatMap`'s (MEDIUM confidence, not independently re-derived against a prototyped fix this session). `toResult`'s zero-argument "no such member" skip entry does not obviously follow from the receiver-erasure hypothesis alone and may have a third, independent cause (LOW confidence) — dedicate explicit re-measurement time during planning/execution, do not assume either is resolved without it.
- **Overload resolution for `recover`-family calls from Scala needs explicit type arguments** (`recover[String, Int](...)`) — without them, Scala 3's overload resolution can pick the wrong candidate across Arrow's sync/suspend/curried `recover` family. Bake this into any shipped acceptance fixture and consumer-facing documentation.
- **No overlap with Phases 85-87's already-fixed entries.** Confirm the current Arrow skip list no longer contains anything those phases already closed before targeting this phase's own entries.

---

## Scope Decision

Measured or decided during execution but deliberately left out of this phase's own fix, carried forward as
a disclosed Known gap rather than fixed here:

- **The dead `CONTEXT_RECEIVER_OR_RAISE`/`isOutOfScope` gate.** Confirmed unreachable from both real front
  ends on every real derivation path; not edited. A regression pin (88-01) asserts it stays unreachable.
- **The `Nothing`-typed class/interface-member gap (`Raise.raise`).** Measured in Phase 86, unchanged here —
  implementing or calling Arrow's own `Raise.raise` interface member directly still has no forwarder. The
  package-facade `raise`/`ensure`/`recover` helpers this phase proves are a different, already-working call
  site.
- **A suspend function with a `Result` receiver.** Unmeasured; 88-02's suspend forwarders keep their
  existing param-only bridging, no measured shape needs more.
- **A `$default` sibling of a Result-receiver function.** Unmeasured; recorded as a residual in 88-02.
- **A bounded type parameter in a bridged function.** The bridge still computes descriptors without
  `typeParamBounds`, pre-existing and unchanged by this phase.
- **`vararg` combined with a direct `Result` position.** Unmeasured; recorded as a residual in 88-02.
- **`ResultKt.flatMap`'s Scala 3 cross-file toplevel-name collision (88-03's own finding).** `flatMap` is
  genuinely runtime-backed (not skipped) but not independently callable from Scala, because Arrow's
  `Either.kt` and `Result.kt` each declare their own top-level `flatMap` in Kotlin package `arrow.core`,
  and Dotty refuses to merge the two separately-pickled `$package` facades that result. A Scala 3/Dotty
  cross-file package-merge limitation exposed by 88-02's fix, not a Kettle runtime-backing defect; fixing it
  would need a change to Kettle's own per-file facade-naming/merging strategy, out of scope here. Not named
  in VALCLASS-12's own wording, so it does not block the FULL tick.
- **The Scala call-site rules** (un-annotated lambda literal for a declaration-site-variant `Function1`
  parameter; explicit type arguments for an overloaded builder family; call the derived package member, not
  a bare `XxxKt` class). Consumer-facing guidance, not an engine defect — documented in `docs/USAGE.md`
  rather than fixed in the mapper/emitter.
- **The four duplicate-copy-probe candidates from 88-02** (`buildDefaultForwarder`, `buildOperatorAlias`,
  `buildValueClassMemberBridge`, `buildCtorDefaultForwarder` also build a descriptor from `def.params` alone,
  dropping `contextParams`/`trailingUsingParam` the same way `buildDirectBoxBridge` did before the fix) —
  explicitly out of this phase's scope guard, recorded as residuals, not exercised by any real-library case
  measured so far.
- **The shadowed-forwarder suppression** (88-02's decision to suppress the always-failing ordinary
  duplicate forwarder only when a bridge for that exact def actually builds) is a planning decision made so
  the skip list stops reporting already-working members as skipped, not a correctness fix to a defect.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification via mapper-level unit tests and the real derive→compile→JVM-invoke harness against the real Arrow jar.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** closed — `PHASE88-GATE: PASS (disclosed)`, RAISE-01 and VALCLASS-12 both ticked Complete in
`.planning/REQUIREMENTS.md` (see `88-GATE-EVIDENCE.md`).
