---
phase: 86
slug: nothing-to-void-erasure
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-16
---

# Phase 86 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via `libs.junit.jupiter`/`libs.junit.platform.launcher` — already declared in every touched module's `build.gradle.kts` |
| **Config file** | Gradle `build.gradle.kts` per module; `gradle.properties` pins `kettleKotlinVersion=2.4.20`, single Scala leg `3.9.0` (no `-PscalaTestVersion` override anywhere — this project's test matrix collapsed to one leg on 2026-10-02, commit `8c34f2c8`) |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest" :kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest" -q` |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| **Estimated runtime** | Quick run: seconds. Full single-leg `./gradlew build --continue` closing gate: roughly an hour (per `kettle-gsd-phase-workflow`'s own estimate, matching Phase 85's own 1h1m measured run). |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest" :kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest" -q`
- **After every plan wave:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --continue`, plus `:kettle-testkit:test --tests "*Arrow*"` once the consumer-proof tests exist
- **Before `/gsd:verify-work`:** Full suite must be green (or every failure freshly reproduced on THIS phase's own pre-phase base commit in a disposable worktree — do NOT cite Phase 83/84/85's own gate-evidence reproductions, those ran on different base commits)
- **Max feedback latency:** ~30 seconds (quick run)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|--------------------|-------------|--------|
| 86-01-T1 | TBD | 1 | ERASURE-02 (root-cause fix) | RED: `JvmDescriptorsTest`/`JvmErasureTest` new `Scala3TypeRef.NOTHING` cases asserting `Ljava/lang/Void;`; a new table-agreement test (SC2) | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest"`; `:kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest"` | ✅ test files exist, ❌ new cases added by this task | ⬜ |
| 86-01-T2 | TBD | 1 | ERASURE-02 (root-cause fix) | GREEN: `REFERENCE_ALIASES["scala.Nothing"]` corrected to `"Ljava/lang/Void;"` in both `JvmDescriptors.kt` and `JvmErasure.kt`; `scala.Null`'s own row and every other table entry stays untouched | same commands as T1, now green; plus full `:kettle-tasty-emitter:test :kettle-mapper:test` module run | ✅ after T1 | ⬜ |
| 86-02-T1 | TBD | 2 | ERASURE-02 (SC1/SC3, Arrow re-measurement) | RED→GREEN: `ArrowConsumerProofTest` gets two new measured-marker constants for the pre-fix `RaiseKt.getValue`/`RaiseContextualKt.raise` skip text, 1-2 new consumer-call test methods on a real JVM, and an explicit assertion that the 8 unrelated (Phase-88-owned) skip entries stay present/unaffected | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ harness exists, ❌ new constants/methods added by this task | ⬜ |
| 86-03-T1 | TBD | 3 | ERASURE-02 (docs + phase gate) | `docs/FEATURE_PARITY.md`'s `Nothing`-erasure Known-gap bullet (lines ~274-277) corrected/removed; the adjacent `kotlin.Result` bullet (lines ~270-273) left untouched; single-leg closing gate | `./gradlew build --continue` | ✅ | ⬜ |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky — filled in by the planner/executor as tasks land. Plan/wave numbers are TBD pending the planner's own split; given the one-line, two-file fix plus a focused Arrow re-measurement and docs/gate close, this may collapse into fewer plans than sketched here (research's own assessment of Phase 85 was similarly small and ended up as 2 plans — this phase's fix is even more localized, with zero recursion/control-flow involved).*

---

## Wave 0 Requirements

- [ ] `JvmDescriptorsTest.kt` — add a dedicated case: `JvmDescriptors.descriptorOf(Scala3TypeRef.NOTHING)` erases to `"Ljava/lang/Void;"`, not `"Lscala/runtime/Nothing$;"`.
- [ ] `JvmErasureTest.kt` — mirror the identical case for the hand-synced duplicate's own `REFERENCE_ALIASES` table.
- [ ] A table-agreement test for SC2's literal wording ("Both erasure tables... updated in sync, confirmed by a test that pins the two tables' agreement") — a parameterized test over every shared `PRIMITIVES`/`REFERENCE_ALIASES` key, or at minimum a dedicated `Nothing`-specific agreement assertion.
- [ ] `ArrowConsumerProofTest.kt` — two new measured-marker constants (mirroring Phase 85's `COMPARISON_SORT_VARARG_SKIP_MARKER` pattern) for the `RaiseKt.getValue`/`RaiseContextualKt.raise` pre-fix skip text; an absence assertion post-fix; 1-2 new test methods driving a real Scala 3 consumer call through the derived facade (planner resolves the exact call shape — research recommends starting with a direct static call passing `null` for the `Void` arg, per Open Question 1).
- No new test framework/config needed — every harness this phase needs (`KettleCompilation`, `ArrowConsumerProofTest`) already exists.

---

## Scope Notes (from research, for the planner)

- Root cause is a flat, non-recursive table-value fix: `REFERENCE_ALIASES["scala.Nothing"]` maps to the wrong literal (`"Lscala/runtime/Nothing$;"` instead of `"Ljava/lang/Void;"`) in both `JvmDescriptors.kt` (line 46) and `JvmErasure.kt` (line 48) — no control flow involved, structurally different from Phase 85's recursion-dropped-a-parameter bug despite living in the same two hand-synced files.
- Measured three independent ways already (real kotlinc `javap`, real `arrow-core-jvm-2.2.3.jar` `javap`, a live unmodified `ArrowConsumerProofTest` run showing the real current 10-entry skip list, exactly 2 of which are this bug's targets).
- `Scala3TypeMapping.kt`'s `"kotlin.Nothing" to Scala3TypeRef.NOTHING` BUILTINS entry is a separate, correct, UNRELATED concern (the TASTY/facade-side type) — must not be touched. Only the HOST/JVM-descriptor side (`REFERENCE_ALIASES`) is wrong.
- Zero regression risk: no existing test asserts the wrong `Lscala/runtime/Nothing$;` value, so nothing currently depends on the bug. The adjacent `"scala.Null" to "Lscala/runtime/Null$;"` row is a negative control that must stay untouched (no Kotlin-originated derivation path ever produces a `scala.Null` ref).
- The real current Arrow skip list has exactly 10 entries: 2 are this phase's target (`RaiseKt.getValue`, `RaiseContextualKt.raise`), the other 8 are unrelated `kotlin.Result`-direct-position/`bind`-overload-ambiguity entries explicitly owned by Phase 88 (`VALCLASS-12`/`RAISE-01`) — must stay untouched/unaffected, confirmed by an explicit assertion, not just silently ignored.
- Docs correction should mirror Phase 85's 85-02 precedent exactly (see `docs/FEATURE_PARITY.md`'s current `Nothing`-erasure Known-gap bullet at lines ~274-277); the adjacent `kotlin.Result` bullet (lines ~270-273) belongs to a different phase and must not be touched.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification via the real derive→compile→JVM-invoke harness and real third-party-jar derivation.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
