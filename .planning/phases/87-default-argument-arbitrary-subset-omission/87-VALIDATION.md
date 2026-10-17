---
phase: 87
slug: default-argument-arbitrary-subset-omission
status: closed
nyquist_compliant: true
wave_0_complete: true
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
| 87-01-T1 | 87-01 | 1 | DEFARG-06 (function/constructor-path enumeration contract, RED) | RED: `DefaultArgumentMappingTest`/`ConstructorDefaultMappingTest` extended with the new combined-subset, 3-defaulted-parameter, budget, and `kotlin.Result`-bridge-reindex cases — 8 failures confirmed on the unmodified tree | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.DefaultArgumentMappingTest" --tests "dev.kettle.mapper.ConstructorDefaultMappingTest"` | ✅ | ✅ (commit `2a85e82a`) |
| 87-01-T2 | 87-01 | 1 | DEFARG-06 (function-path enumeration generalization, GREEN) | GREEN: the function/method enumeration loop (`KotlinToScala3Mapper.kt` ~1674-1729) generalized to power-set-of-non-trailing-indices via the shared `defaultOverloadDroppedIndexSets` helper, reusing the existing `Scala3DefaultForward`/mask shape; `directBridgeParamIndices` reindexed for an arbitrary dropped-index SET (not cleared) — pinned by the same mapper-level `DefaultArgumentMappingTest` `bridged`/Result-bridge case, not by a new acceptance fixture (see "Result-reindex" note below) | same command as T1, now green | ✅ | ✅ (commit `ecee5f7f`) |
| 87-01-T3 | 87-01 | 1 | DEFARG-06 (constructor-path enumeration generalization, GREEN) | GREEN: the constructor loop (`KotlinToScala3Mapper.kt` ~928-968) generalized identically, sharing only the budget constant and the pure index-set helper; `ConstructorDefaultMappingTest`'s pre-existing `Clash` collision tripwire updated to its measured 3-survivor set | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.ConstructorDefaultMappingTest"` | ✅ | ✅ (commit `cde81a0d`) |
| 87-02-T1 | 87-02 | 2 | DEFARG-06 (SC1, real end-to-end proof — function/method path) | acceptance: `MULTI_DROP_FIXTURE_SOURCE` (`multi`/`multiTail`/`triple`/`Formatter`), six new real kotlinc→Kettle→scalac→JVM test methods; RED-confirmed on the mapper reverted to `ecee5f7f~1` (scalac `[E134]` overloaded-alternatives error) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgumentAcceptanceTest"` | ✅ | ✅ (commit `b02b24a1`) |
| 87-02-T2 | 87-02 | 2 | DEFARG-06 (SC1, real end-to-end proof — constructor path) | acceptance: `MULTI_CTOR_FIXTURE_SOURCE` (`Multi`/`Tail`), two new real kotlinc→Kettle→scalac→JVM test methods; RED-confirmed identically on the same reverted mapper | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.ConstructorDefaultAcceptanceTest"` | ✅ | ✅ (commit `23a40cc2`) |
| 87-02-T3 | 87-02 | 2 | DEFARG-06 (SC2 zero-regression sweep, SC3 Arrow regression, real-library diagnostic delta) | regression + acceptance: full existing default-argument/constructor-default/`copy()`/abstract-member/expect-actual suites green; `ArrowConsumerProofTest` `MemoizedDeepRecursiveFunction` (single-default path) green 15/15; base-vs-HEAD diagnostic delta on Arrow/http4k/fidelity suites byte-identical | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgument*" --tests "dev.kettle.plugin.ConstructorDefault*" --continue` and `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` | ✅ | ✅ (commit `3f381973`) |
| 87-03-T1 | 87-03 | 3 | DEFARG-06 (docs narrowed to the measured residuals) | docs: `docs/FEATURE_PARITY.md` intro/supported-row/Deferred-row and `docs/SUPPORT.md` working-list/could-change rows narrowed to the shipped multi-omission mechanism, with `copy()`'s own trailing + single non-final drop kept visible as a separate, unchanged mechanism | `git show HEAD:docs/FEATURE_PARITY.md \| grep -c 'plus a single non-trailing drop; true Scala default-getters'` == 0 | ✅ | ✅ (commit `9c61b24e`) |
| 87-03-T2 | 87-03 | 3 | DEFARG-06 (closing gate + evidence + bookkeeping) | gate: single-leg `./gradlew build --continue` with every failure attributed on this phase's own base in a disposable worktree; `87-GATE-EVIDENCE.md` written; DEFARG-06 ticked Complete only after the verdict | `./gradlew build --continue` | ✅ | ✅ |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky.*

**Result-reindex note:** Wave 0's fourth bullet (below) originally called for a dedicated ACCEPTANCE
fixture to pin the `directBridgeParamIndices` multi-index reindex against a `kotlin.Result`-direct-position
parameter. The shipped 87-01-T2 instead pinned it with a mapper-level `DefaultArgumentMappingTest` unit case
(the `bridged` fixture): the reindex is a pure index-arithmetic concern inside the mapper's own enumeration
loop, with zero interaction with the bytecode-emission/runtime-backing layer (already mask-generic, per
research), so a unit-level assertion on the computed `directBridgeParamIndices` set is sufficient and faster
than a full kotlinc→scalac→JVM round trip; 87-02 added no separate acceptance fixture for this case because
none of its real end-to-end fixtures happen to combine a multi-drop with a `kotlin.Result`-direct-position
parameter, and none was needed to close DEFARG-06.

---

## Wave 0 Requirements

- [x] `DefaultArgumentMappingTest.kt` — extend the `two non-trailing defaults each get their own overload` case (line ~130) to also expect the new combined `[a, d]` sibling; add a new case with 3 non-trailing defaulted parameters to pin a non-trivial power-set size. (87-01-T1)
- [x] A dedicated unit test (new, or confirmed-existing during planning) pinning the constructor-path (`ctorOverloads`) multi-drop enumeration — delivered by extending the already-existing `ConstructorDefaultMappingTest.kt`, not a new file. (87-01-T1/T3)
- [x] `DefaultArgumentAcceptanceTest.kt` — a new, genuinely mixed-JVM-type fixture and case for a multi-parameter, non-trailing, non-contiguous drop, run end-to-end real kotlinc → Kettle → scalac → JVM. (87-02-T1)
- [x] A new acceptance fixture combining a multi-parameter drop with a `kotlin.Result`-direct-position parameter at a shifting index, covering the `directBridgeParamIndices` multi-index reindex — delivered instead as a mapper-level unit case (87-01-T2's `bridged` fixture), not a separate acceptance fixture; see the "Result-reindex note" above for why that substitution is sufficient.
- [x] Re-run `ArrowConsumerProofTest`'s `MemoizedDeepRecursiveFunction` cases (lines 270-334) after the real fix lands, as a pure regression check. (87-02-T3)
- [x] Correct the two now-measured-false inline comments/KDoc blocks at both enumeration sites (`KotlinToScala3Mapper.kt` ~1316-1332, ~1703-1710 function path; check the constructor path's own comment block ~912-926 too). Do NOT touch `CaseClassSynthesis.copyOverloads`'s own KDoc (lines 63-81) — separate, out-of-scope mechanism. (87-01-T2, confirmed untouched for `copyOverloads`)
- [x] `docs/FEATURE_PARITY.md` line ~245 — correct/narrow, distinguishing the now-fixed function/ctor mechanism from `copy()`'s own still-open restriction (must not claim the gap fully closed). (87-03-T1)
- No new test framework/config needed — every harness this phase needs (`DefaultArgumentMappingTest`, `DefaultArgumentAcceptanceTest`, `ArrowConsumerProofTest`) already existed, confirmed unchanged in kind.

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

## Scope Decision

Measured or decided during this phase and deliberately left out of DEFARG-06's own closure:

- **`copy()` partial-application arbitrary subsets** — a separate, field-read mechanism
  (`CaseClassSynthesis.copyOverloads`) from the function/method/constructor mechanism this phase
  generalized. Its own trailing-run + single non-final drop scope is unverified beyond that and was not
  touched or extended here (scope guard, both this phase's plans and this closing plan).
- **Trailing-run-interior, non-suffix subsets** — a subset made only of trailing-run defaulted parameters
  that is not itself a suffix (for example omitting only `b` of `f(a, b = 1, c = 2)`) gets no synthesized
  overload. Measured as a real residual, not pursued (the enumeration's union design only ever combines a
  non-trailing subset with a trailing suffix, by the planner's own decision 1 and decision 5 — mirror, don't
  unify — in 87-01-PLAN.md).
- **The candidate budget fallback** — `MAX_DEFAULT_SUBSET_CANDIDATES = 64` silently falls back to today's
  trailing-plus-single-drop set for a pathological signature (`(2^D - 1) * (K + 1) > 64`); no diagnostic is
  raised. A real-world signature this wide was not found and is not expected.
- **Positional-call ambiguity between equal-arity siblings with assignment-compatible types** — a property
  of the overload-enumeration design that already existed between single-drop and suffix siblings before
  this phase (measured in 87-02 via the `g = 3.toShort` fixture-authoring fix); named calls are unambiguous.
  Not a regression introduced by this phase, and not something this phase's scope covers fixing.
- **The class-level resolver's declaration-order dependence** — observed in 87-01 while enumerating
  siblings; pre-existing behavior of `resolveDefaultOverloadCollisions`, not changed or newly exercised by
  this phase's generalization.
- **The `kotlin.Result` direct-position + default end-to-end shape** — the multi-index reindex for a
  `kotlin.Result`-direct-position parameter under a multi-drop sibling is pinned at mapper level (87-01-T2);
  no acceptance fixture combining it with a default omission exists. Owned by Phase 88
  (`VALCLASS-12`/`RAISE-01`'s own `kotlin.Result`-direct-position re-diagnosis), not this phase.
- **Real-library `DEFAULT_ARGUMENT` diagnostics from 87-02** — none were found. The base-vs-HEAD diagnostic
  delta across `ArrowConsumerProofTest`/`Http4kConsumerProofTest`/`FidelityReachProofTest` was byte-identical
  (zero new `DEFAULT_ARGUMENT`-tracked skips, zero new runtime-backing skips) — the generalization is a pure
  policy change with no observed real-world collision instance.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** closed — Phase 87 complete, DEFARG-06 ticked in `.planning/REQUIREMENTS.md`.
