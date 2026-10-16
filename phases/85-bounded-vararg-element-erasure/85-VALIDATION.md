---
phase: 85
slug: bounded-vararg-element-erasure
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-16
---

# Phase 85 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via `libs.junit.jupiter`/`libs.junit.platform.launcher` — already declared in every touched module's `build.gradle.kts` |
| **Config file** | Gradle `build.gradle.kts` per module; `gradle.properties` pins `kettleKotlinVersion=2.4.20`, single Scala leg `3.9.0` (no `-PscalaTestVersion` override anywhere — this project's test matrix collapsed to one leg on 2026-10-02, commit `8c34f2c8`) |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest" --tests "dev.kettle.emitter.VarargOverloadDisambiguationTest" -q` |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| **Estimated runtime** | Quick run: seconds. Full suite: several minutes (single leg, well under the old two-leg timing). |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest" --tests "dev.kettle.emitter.VarargOverloadDisambiguationTest" -q` (plus `:kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest"` once that mirror lands)
- **After every plan wave:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --continue`, plus `:kettle-testkit:test --tests "*Vararg*" --tests "*Arrow*"` once the fixture/consumer tests exist
- **Before `/gsd:verify-work`:** Full suite must be green (or every failure disclosed as pre-existing, per this project's `kettle-gsd-phase-workflow` gate-evidence convention — see Phase 83/84's own `*-GATE-EVIDENCE.md` for the established baseline)
- **Max feedback latency:** ~30 seconds (quick run)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|--------------------|-------------|--------|
| 85-01-T1 | TBD | 1 | VARARG-02 (root-cause fix) | RED: `JvmDescriptorsTest` bounded-`Array[T]` case, `JvmErasureTest` mirror case, `VarargOverloadDisambiguationTest` bounded-vararg case | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest" --tests "dev.kettle.emitter.VarargOverloadDisambiguationTest"`; `:kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest"` | ✅ test files exist, ❌ new cases added by this task | ⬜ |
| 85-01-T2 | TBD | 1 | VARARG-02 (root-cause fix) | GREEN: `descriptorOf(ref.typeArguments[0], typeParamBounds)` fix mirrored in both `JvmDescriptors.kt` and `JvmErasure.kt` | same commands as T1, now green; plus `:kettle-tasty-emitter:test :kettle-mapper:test` full module run | ✅ after T1 | ⬜ |
| 85-02-T1 | TBD | 2 | VARARG-02 (SC1/SC2, end-to-end) | RED→GREEN: bounded-vararg function added to `Echo.kt`, new `VarargFixtureTest` method (real `T*` call + `javap`/ASM descriptor assertion) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.VarargFixtureTest"` | ❌ created by this task | ⬜ |
| 85-02-T2 | TBD | 2 | VARARG-02 (SC3, Arrow re-measurement) | `ArrowConsumerProofTest` re-measures `d.skipped` for `Comparison`/`sort`; positive assertion added once confirmed absent | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ harness exists, ❌ new assertion added | ⬜ |
| 85-02-T3 | TBD | 2 | VARARG-02 (SC4, zero regression) | Unbounded vararg mechanism (Phase 40) stays green, unmodified | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.RepeatedParamShapeAcceptanceTest" --tests "dev.kettle.emitter.VarargOverloadDisambiguationTest"`; `:kettle-testkit:test --tests "dev.kettle.testkit.consumer.VarargFixtureTest"` | ✅ exists, no gap | ⬜ |
| 85-03-T1 | TBD | 3 | VARARG-02 (docs + phase gate) | `docs/FEATURE_PARITY.md`'s "Bounded vararg element type erased to Object" bullet corrected; `ArrowConsumerProofTest`'s class KDoc corrected; single-leg closing gate | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` | ✅ | ⬜ |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky — filled in by the planner/executor as tasks land. Plan/wave numbers are TBD pending the planner's own split; research describes this as "a small, single-wave phase," so the planner may collapse these into fewer plans/waves than sketched here.*

---

## Wave 0 Requirements

- [ ] `JvmDescriptorsTest.kt` — add a bounded `Array[T]` case (e.g. `Comparable`-bound `T`) asserting erasure to `[Lbound;`, not `[Ljava/lang/Object;`.
- [ ] `JvmErasureTest.kt` — mirror the identical case, to keep the documented duplicate-pair's test coverage in sync (even though the production caller doesn't reach it with a non-empty bounds map today).
- [ ] `VarargOverloadDisambiguationTest.kt` — a bounded-vararg `Scala3DefDef` fixture whose `descriptorsOf(def).host`/`.varargElementInternalName` must reflect the bound, not `Object`.
- [ ] `kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt` — add a bounded-vararg function (e.g. `fun <T : Comparable<T>> sortedOf(vararg xs: T): List<T> = xs.sorted()`), doc-commented in the file's existing style.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt` — a new test method exercising the new fixture function with real `T*` call syntax on a real JVM, plus a descriptor assertion.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` — re-measure `d.skipped` for any `Comparison`/`sort` entry post-fix; add a positive assertion once confirmed absent.
- No new test framework/config needed — every harness this phase needs (`KettleCompilation`, `varargFixture`+`VarargFixtureTest`, `ArrowConsumerProofTest`) already exists.

---

## Scope Notes (from research, for the planner)

- Root cause is a ONE-LINE fix, mirrored in exactly two files: `JvmDescriptors.descriptorOf`'s `scala.Array[T]` branch drops the caller's `typeParamBounds` map when recursing into the element type; `JvmErasure.kt`'s own `scala.Array` branch has the identical (currently-dead, per that file's own documented hand-sync policy) bug and should be mirrored even though its only caller doesn't exercise it with a non-empty bounds map yet.
- No literal "skip list" data structure exists to edit — `ArrowConsumerProofTest` derives the real Arrow jar and prints `DerivedJar.skipped` dynamically. SC3 is a re-measurement after the fix, not a config/allowlist edit.
- Zero-regression boundary: Phase 37 (`FBOUND-01`, non-vararg single-bound case) and Phase 40 (unbounded vararg) mechanisms are untouched by the fix location. `FBoundedMethodTypeParamNarrowingTest`'s multi-bound refuse is a separate, permanent, v2-deferred boundary — unrelated, must not be widened.
- Open question for the planner: whether the SC1/SC2 end-to-end fixture should extend `Echo.kt` (fast isolated regression), drive it through `ArrowConsumerProofTest`'s real Arrow jar (SC1+SC3 together), or both — research recommends both.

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
