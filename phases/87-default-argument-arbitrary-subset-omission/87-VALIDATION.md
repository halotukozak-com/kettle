---
phase: 87
slug: default-argument-arbitrary-subset-omission
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-16
---

# Phase 87 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle's `test` task per module |
| **Config file** | none per-module beyond Gradle's own JUnit Platform wiring |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.DefaultArgumentMappingTest"` (mapper-level, hand-built `KModule` fixtures, no kotlinc/scalac — sub-second) |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-tasty-emitter:test :kettle-testkit:test --continue` |
| **Estimated runtime** | Quick run: sub-second. Full single-leg `./gradlew build --continue` closing gate: roughly an hour (matching Phases 84/85's own measured runtimes; single Scala leg only, `kettleScalaLtsVersion`/`kettleScalaLatestVersion` both `3.9.0`). |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.DefaultArgumentMappingTest"` (fast unit tier)
- **After every plan wave:** `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgumentAcceptanceTest" --tests "dev.kettle.plugin.DefaultArgumentCollisionAcceptanceTest" --continue`
- **Before `/gsd:verify-work`:** `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` plus the full single-leg `./gradlew build --continue` gate, with every failure freshly reproduced on THIS phase's own pre-phase base commit in a disposable worktree
- **Max feedback latency:** ~1 second (quick run)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|--------------------|-------------|--------|
| 87-01-T1 | TBD | 1 | DEFARG-06 (function-path enumeration generalization) | RED: `DefaultArgumentMappingTest`'s `two non-trailing defaults each get their own overload` case extended to expect the new combined `[a, d]` sibling; a new 3-defaulted-parameter case added | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.DefaultArgumentMappingTest"` | ✅ file exists, ❌ new/updated cases added by this task | ⬜ |
| 87-01-T2 | TBD | 1 | DEFARG-06 (function-path enumeration generalization) | GREEN: the function/method enumeration loop (`KotlinToScala3Mapper.kt` ~1674-1729) generalized from single-index to power-set-of-non-trailing-indices, reusing the existing `Scala3DefaultForward`/mask shape, with `directBridgeParamIndices` reindexed for an arbitrary dropped-index SET (not cleared) | same command as T1, now green | ✅ after T1 | ⬜ |
| 87-01-T3 | TBD | 1 | DEFARG-06 (constructor-path enumeration generalization) | RED→GREEN: a dedicated unit test pinning `ctorOverloads`' multi-drop enumeration (new, per research's Wave 0 gap — no existing test found at this level); the constructor loop (`KotlinToScala3Mapper.kt` ~928-968) generalized identically | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.DefaultArgumentMappingTest"` (or a new ctor-specific test class, per planner's call) | ❌ test + fix both added by this task | ⬜ |
| 87-02-T1 | TBD | 2 | DEFARG-06 (SC1, real end-to-end proof) | acceptance: a new, genuinely mixed-JVM-type fixture (mirroring the measured `multi(a: Int, b: Boolean = true, c: String, d: Double = 2.5, e: Long)` probe) proving a non-adjacent, non-trailing, multi-parameter drop compiles and executes on a real JVM | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgumentAcceptanceTest"` | ✅ harness exists, ❌ new fixture/case added by this task | ⬜ |
| 87-02-T2 | TBD | 2 | DEFARG-06 (Pitfall 4 / Open Question 2 — `directBridgeParamIndices` multi-index reindex) | acceptance: a dedicated fixture combining a multi-parameter drop with a `kotlin.Result`-direct-position parameter at a shifting index, asserting the bridge targets the correct post-drop position | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgumentAcceptanceTest"` | ❌ new fixture added by this task | ⬜ |
| 87-03-T1 | TBD | 3 | DEFARG-06 (SC2, zero regression) | regression: full existing default-argument suite (`DefaultArgumentAcceptanceTest`, `DefaultArgumentCollisionAcceptanceTest`, `DefaultArgumentGroundTruthTest`, `DefaultArgumentMappingTest`) plus whatever test covers `CaseClassSynthesis.copyOverloads`/`copy()` partial application, confirmed untouched/green | `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgument*" --continue` | ✅ | ⬜ |
| 87-03-T2 | TBD | 3 | DEFARG-06 (SC3, Arrow regression) | acceptance: real `arrow-core-jvm:2.2.3` jar's `MemoizedDeepRecursiveFunction` cases re-run with the ACTUAL (not probe) fix in place — a pure regression check since that function has only one default parameter | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ | ⬜ |
| 87-03-T3 | TBD | 3 | DEFARG-06 (docs + phase gate) | `docs/FEATURE_PARITY.md` line ~245 corrected/narrowed (distinguishing the now-fixed function/ctor mechanism from `copy()`'s own still-open restriction); two now-false inline comments/KDoc blocks at the enumeration sites corrected (NOT `CaseClassSynthesis.copyOverloads`'s own, separate claim); single-leg closing gate | `./gradlew build --continue` | ✅ | ⬜ |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky — filled in by the planner/executor as tasks land. Plan/wave numbers are TBD pending the planner's own split.*

---

## Wave 0 Requirements

- [ ] `DefaultArgumentMappingTest.kt` — extend the `two non-trailing defaults each get their own overload` case (line ~130) to also expect the new combined `[a, d]` sibling; add a new case with 3 non-trailing defaulted parameters to pin a non-trivial power-set size.
- [ ] A dedicated unit test (new, or confirmed-existing during planning) pinning the constructor-path (`ctorOverloads`) multi-drop enumeration — research's search of `kettle-mapper/src/test` found none at this level.
- [ ] `DefaultArgumentAcceptanceTest.kt` — a new, genuinely mixed-JVM-type fixture and case for a multi-parameter, non-trailing, non-contiguous drop, run end-to-end real kotlinc → Kettle → scalac → JVM.
- [ ] A new acceptance fixture combining a multi-parameter drop with a `kotlin.Result`-direct-position parameter at a shifting index, covering the `directBridgeParamIndices` multi-index reindex (not yet implemented or exercised by research's probe).
- [ ] Re-run `ArrowConsumerProofTest`'s `MemoizedDeepRecursiveFunction` cases (lines 270-334) after the real fix lands, as a pure regression check.
- [ ] Correct the two now-measured-false inline comments/KDoc blocks at both enumeration sites (`KotlinToScala3Mapper.kt` ~1316-1332, ~1703-1710 function path; check the constructor path's own comment block ~912-926 too). Do NOT touch `CaseClassSynthesis.copyOverloads`'s own KDoc (lines 63-81) — separate, out-of-scope mechanism.
- [ ] `docs/FEATURE_PARITY.md` line ~245 — correct/narrow, distinguishing the now-fixed function/ctor mechanism from `copy()`'s own still-open restriction (must not claim the gap fully closed).
- No new test framework/config needed — every harness this phase needs (`DefaultArgumentMappingTest`, `DefaultArgumentAcceptanceTest`, `ArrowConsumerProofTest`) already exists.

---

## Scope Notes (from research, for the planner)

- **Headline finding**: this phase needs ZERO new runtime-backing code. `DefaultForwarderRuntimeBacking.emitBody`, `RuntimeBackingSpec.buildDefaultForwarder`/`buildCtorDefaultForwarder`, and `resolveDefaultOverloadCollisions` are ALL already mask-generic (confirmed by direct source read and a real, reverted end-to-end measurement this session) — the entire phase is an overload-ENUMERATION-policy change in `kettle-mapper`'s `KotlinToScala3Mapper.kt`, plus test/doc updates. Do not add any `Scala3TreePickler`/TASTY-shape work, `HASDEFAULT`/`DEFAULTGETTER` support, or new bytecode-emission logic — the two inline comments claiming this is needed are empirically false for this shape.
- **Measured fix shape**: generalize both enumeration loops (constructor ~928-968, function/method ~1674-1729) from "trailing suffixes + single non-trailing index" to "trailing suffixes + every non-empty subset of non-trailing defaulted indices" (power-set generalization; the existing single-index loop becomes the size-1 case and should be merged in, not left as a second parallel loop). Reuse the existing `Scala3DefaultForward(droppedParams, mask)` shape and `resolveDefaultOverloadCollisions` unchanged.
- **Pitfall — same-JVM-type fixtures hide bugs**: any multi-drop regression/acceptance fixture MUST use genuinely different JVM types across the parameters involved (mirroring Phase 82's own `MemoizedDeepRecursiveFunction`/mixed-type lesson) — an all-`Int` fixture hits an unrelated pre-existing `resolveDefaultOverloadCollisions` refusal between already-shipped single-drop siblings and proves nothing about the new mechanism.
- **`directBridgeParamIndices` reindex must generalize, not clear**: the existing single-index loop's reindex (`filter { it != index }.map { if (it > index) it - 1 else it }`) must become a multi-index-set generalization (`filter { it !in subsetIndices }.map { it - subsetIndices.count { d -> d < it } }`), not simply `emptySet()` — the research probe punted on this deliberately and flagged it as NOT production-ready as written.
- **Scope boundary — `copy()` stays untouched**: `CaseClassSynthesis.copyOverloads` is a structurally different, already-shipped mechanism (field-read body via kotlinc never compiles a `copy$default` for Kettle to forward to) with its own identical-looking but SEPARATE "needs real default-getters" doc-comment. ROADMAP SC2 requires zero regression to `copy()`, not an extension — do not touch `CaseClassSynthesis.kt` or `CaseClassRuntimeBacking.kt`, and do not correct `copyOverloads`'s own KDoc (that claim is unverified for `copy()` and out of this phase's scope).
- **Enumeration bound is a planner judgment call**: full power set (`2^D - 1` candidates for `D` non-trailing defaulted parameters, relying on `resolveDefaultOverloadCollisions`'s existing defensive dedupe) is research's recommendation — tractable for realistic `D` (2-4) and matches `copy()`'s own "generate candidates, dedupe by erasure" precedent. No correctness ceiling was found at any tested subset size; only a growth-rate concern for pathological `D`. The planner may cap subset size if preferred, but should document the reasoning either way.
- **No real third-party multi-default instance found** beyond Arrow's already-fixed single-default `MemoizedDeepRecursiveFunction` — a synthetic fixture is the right path for SC1, matching `DefaultArgumentAcceptanceTest`'s existing pattern.
- **Mirror, don't unify**: the constructor and function/method enumeration sites are structurally close but read from different sources and build different `Scala3DefDef` shapes; the project's own existing code keeps them as two independent parallel loops even for the single-index case — do not introduce a new shared helper as part of this fix.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification via mapper-level unit tests and the real derive→compile→JVM-invoke harness.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
