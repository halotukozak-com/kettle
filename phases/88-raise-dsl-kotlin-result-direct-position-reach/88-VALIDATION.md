---
phase: 88
slug: raise-dsl-kotlin-result-direct-position-reach
status: draft
nyquist_compliant: true
wave_0_complete: false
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
| 88-01-T1 | TBD | 1 | RAISE-01 (SC1/SC2, zero engine change) | acceptance: new permanent `ArrowConsumerProofTest` methods for `either`/`ensure` (SC1) and `recover` (SC2), unqualified package-call form, un-annotated lambda literal, real JVM | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ harness exists, ❌ new test methods added by this task | ⬜ |
| 88-01-T2 | TBD | 1 | RAISE-01 (SC3, dead-gate regression pin) | regression: explicit assertion (not just println) that zero `CONTEXT_RECEIVER_OR_RAISE`/"unrepresentable context/Raise" diagnostics appear in `mapperUnsupported`/`frontEndDiagnostics` for the real Arrow derivation | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ❌ assertion added by this task | ⬜ |
| 88-01-T3 | TBD | 1 | VALCLASS-12 (already-working half) | acceptance: new permanent test methods for `RaiseKt.result`/`RaiseContextualKt.result`, unqualified package-call form, asserting a genuine boxed `kotlin.Result`; `UNRELATED_RAISE_DSL_SKIP_MARKERS`/skip-marker test updated to move these two markers into the already-expected-skip category | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ❌ new methods + marker split added by this task | ⬜ |
| 88-02-T1 | TBD | 2 | VALCLASS-12 (`flatMap` fix, RED) | unit: new mapper-level test pinning the receiver-position `kotlin.Result`-erasure gap — no existing test exercises this | new test in `kettle-mapper/src/test/kotlin/dev/kettle/mapper/` (exact name TBD) | ❌ new test added by this task | ⬜ |
| 88-02-T2 | TBD | 2 | VALCLASS-12 (`flatMap` fix, GREEN) | unit+runtime: `directBridgeParamIndices`-equivalent coverage extended to `extensionReceiver`; `DirectBoxBridgeRuntimeBacking.emitBody` extended to unbox-impl the receiver slot when bridged | same command as T1, now green | ✅ after T1 | ⬜ |
| 88-02-T3 | TBD | 2 | VALCLASS-12 (`flatMap`, real-jar re-measurement) | acceptance: real `arrow-core-jvm:2.2.3`'s `ResultKt.flatMap` re-measured no longer in the skip list, real Scala 3 consumer call executes correctly | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ❌ new test method added by this task | ⬜ |
| 88-02-T4 | TBD | 2 | VALCLASS-12 (`bind`/`toResult`, Open Questions 1-2) | measurement + decision: fresh real-jar re-measurement of `toResult`/`RaiseContextualKt.bind` against the `flatMap` fix; either extend the same fix, scope a second fix, or explicitly defer with a recorded reason | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ❌ outcome TBD during planning/execution | ⬜ |
| 88-03-T1 | TBD | 3 | RAISE-01 + VALCLASS-12 (docs + phase gate) | `docs/FEATURE_PARITY.md`'s "Raise DSL surface... unaddressed" row corrected (dead-gate framing removed); the `kotlin.Result` direct-position row split into "already working" (`result`) vs "genuinely open"/"fixed" (`flatMap`, and `bind`/`toResult` per 88-02-T4's outcome); optional SAM-conversion ergonomics note; single-leg closing gate | `./gradlew build --continue` | ✅ | ⬜ |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky — filled in by the planner/executor as tasks land. Plan/wave numbers are TBD pending the planner's own split.*

---

## Wave 0 Requirements

- [ ] `ArrowConsumerProofTest.kt` — new permanent test methods for SC1 (`either`/`ensure`), SC2 (`recover`), and VALCLASS-12's already-working half (`RaiseKt.result`/`RaiseContextualKt.result`), all using the UNQUALIFIED package-call form (never a bare `XxxKt` class import — that silently resolves to the real, un-derived class) and an un-annotated lambda literal (explicit param types break Scala 3's SAM conversion against Kotlin's doubly-wildcarded generic signature). `kettleRuntimeJar` must be added to `extraRuntimeJars` for each, mirroring the existing context-parameter `raise` test.
- [ ] An explicit assertion (not a `println`) that zero `CONTEXT_RECEIVER_OR_RAISE`/"unrepresentable context/Raise" diagnostics appear anywhere in `mapperUnsupported`/`frontEndDiagnostics` for the real Arrow derivation (SC3).
- [ ] `UNRELATED_RAISE_DSL_SKIP_MARKERS` (or equivalent) split: `RaiseKt.result`/`RaiseContextualKt.result`'s two markers move to an already-expected-skip category (mirroring `ordinaryResultOk`'s `assertOnlyExpectedSkips` pattern); `flatMap`/`toResult`/`bind`'s markers stay genuinely open until their own fix lands.
- [ ] A new mapper-level unit test pinning the receiver-position `kotlin.Result`-erasure gap (`flatMap`'s shape) — no existing test in `kettle-mapper/src/test` exercises this.
- [ ] The mapper fix: extend `directBridgeParamIndices`-equivalent coverage to `extensionReceiver`, plus the matching `DirectBoxBridgeRuntimeBacking.emitBody` change to unbox-impl the receiver slot when bridged.
- [ ] A dedicated, fresh real-jar measurement of `toResult` and `RaiseContextualKt.bind` AFTER the receiver fix is prototyped — do not assume either is resolved without re-measuring (Open Questions 1-2).
- [ ] `docs/FEATURE_PARITY.md`'s Raise-DSL and `kotlin.Result` direct-position rows corrected/split.
- No new test framework/config needed — every harness this phase needs (`ArrowConsumerProofTest`, mapper-level unit tests) already exists.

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

## Manual-Only Verifications

*None — all phase behaviors have automated verification via mapper-level unit tests and the real derive→compile→JVM-invoke harness against the real Arrow jar.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
