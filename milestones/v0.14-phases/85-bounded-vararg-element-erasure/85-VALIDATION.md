---
phase: 85
slug: bounded-vararg-element-erasure
status: closed
nyquist_compliant: true
wave_0_complete: true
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
| 85-01-T1 | 85-01 | 1 | VARARG-02 (root-cause fix) | RED: `JvmDescriptorsTest` bounded-`Array[T]` case, `JvmErasureTest` mirror case, `VarargOverloadDisambiguationTest` bounded-vararg case | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.JvmDescriptorsTest" --tests "dev.kettle.emitter.VarargOverloadDisambiguationTest"`; `:kettle-mapper:test --tests "dev.kettle.mapper.JvmErasureTest"` | ✅ | ✅ |
| 85-01-T2 | 85-01 | 1 | VARARG-02 (root-cause fix) | GREEN: `descriptorOf(ref.typeArguments[0], typeParamBounds)` fix mirrored in both `JvmDescriptors.kt` and `JvmErasure.kt` | same commands as T1, now green; plus `:kettle-tasty-emitter:test :kettle-mapper:test` full module run | ✅ | ✅ |
| 85-01-T3 | 85-01 | 1 | VARARG-02 (SC1/SC2, end-to-end fixture route) | End-to-end: bounded-vararg functions added to `Echo.kt` (`sortedOf`/`maxOfAll`/`totalLength`), new `VarargFixtureTest` method (real `T*` call + `javap`/ASM descriptor assertion) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.VarargFixtureTest"` | ✅ | ✅ |
| 85-02-T1 | 85-02 | 2 | VARARG-02 (SC3, Arrow re-measurement + SC1 real-library route) | `ArrowConsumerProofTest` re-measures `d.skipped` for `Comparison`/`sort` (pre/post-fix, measured verbatim); positive assertion added; new real-consumer `T*` test against `arrow.core.sort` | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ | ✅ |
| 85-02-T2 | 85-02 | 2 | VARARG-02 (docs) | `docs/FEATURE_PARITY.md`'s "Bounded vararg element type erased to Object" bullet removed; supported row extended; `docs/SUPPORT.md` corrected | `test "$(git show HEAD:docs/FEATURE_PARITY.md \| grep -c 'Bounded vararg element type erased')" = "0"` | ✅ | ✅ |
| 85-02-T3 | 85-02 | 2 | VARARG-02 (SC4 zero regression, closing gate, bookkeeping) | Single-leg closing gate; every failure attributed on this phase's own base `06361648`; VARARG-02 ticked | `./gradlew build --continue`; see `85-GATE-EVIDENCE.md` | ✅ | ✅ |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky.*

---

## Wave 0 Requirements

- [x] `JvmDescriptorsTest.kt` — added a bounded `Array[T]` case (`Comparable`-bound `T`) asserting erasure to `[Lbound;`, not `[Ljava/lang/Object;`.
- [x] `JvmErasureTest.kt` — mirrored the identical case, keeping the documented duplicate-pair's test coverage in sync.
- [x] `VarargOverloadDisambiguationTest.kt` — a bounded-vararg `Scala3DefDef` fixture whose `descriptorsOf(def).host`/`.varargElementInternalName` reflects the bound, not `Object`.
- [x] `kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt` — added `sortedOf`/`maxOfAll`/`totalLength`, doc-commented in the file's existing style.
- [x] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt` — new test method exercising all three fixture functions with real `T*` call syntax on a real JVM, plus a descriptor assertion.
- [x] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` — re-measured `d.skipped` for `Comparison`/`sort` pre/post-fix (verbatim, 85-02 Task 1); added the positive absence assertion and a real `arrow.core.sort` consumer test.
- No new test framework/config needed — every harness this phase needed (`KettleCompilation`, `varargFixture`+`VarargFixtureTest`, `ArrowConsumerProofTest`) already existed.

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

## Scope Decision

Measured but deliberately left out of this phase's fix, per 85-RESEARCH.md's own anti-patterns and this
plan's scope guards:

- **No other `sort` skip remained post-fix.** Task 1's re-measurement found the post-fix `d.skipped` list
  (10 entries) carries zero `sort`- or `Comparison`-naming entries — the only candidate for a "disclosed
  residual" bullet in `docs/FEATURE_PARITY.md` turned out not to exist, so none was added.
- **The multi-bound F-bounded refuse (`FBOUNDED_METHOD_TYPE_PARAMETER`) stays permanent.** Untouched by
  either 85-01 or 85-02; `FBoundedMethodTypeParamNarrowingTest`'s own multi-bound case re-confirmed green,
  unmodified, in this phase's closing gate.
- **`JvmErasure.overloadKey`'s `emptyMap()` default stays unchanged.** Its own KDoc calls widening it an
  anti-pattern; this phase's fix only threads the caller-supplied bounds one hop deeper into the `Array`
  branch's element-type recursion, never into `overloadKey`'s own default-argument-collision-guard call
  site.
- **`kotlin.Result`/`Nothing` Raise-DSL erasure mismatches stay open**, named in `docs/FEATURE_PARITY.md`'s
  remaining Known-gaps bullets and owned by Phases 86/88 (`ERASURE-02`, `RAISE-01`/`VALCLASS-12`), not this
  phase.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** closed 2026-10-16 — Phase 85 complete, `PHASE85-GATE: PASS (disclosed)`, see `85-GATE-EVIDENCE.md`.
