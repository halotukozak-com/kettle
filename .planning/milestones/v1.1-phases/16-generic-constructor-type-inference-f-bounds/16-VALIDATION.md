---
phase: 16
slug: generic-constructor-type-inference-f-bounds
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-03
---

# Phase 16 — Validation Strategy

Derived from `16-RESEARCH.md` § Validation Architecture.

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), Kotlin, via Gradle `useJUnitPlatform()` — already wired in every relevant module |
| **Config file** | none — `tasks.test { useJUnitPlatform() }` per module `build.gradle.kts`; matrix leg via `-PscalaTestVersion` |
| **Quick run** | `./gradlew :<module>:test --tests "dev.kettle.<pkg>.<Name>" --rerun -PscalaTestVersion=3.8.4` |
| **Full suite (this phase)** | `./gradlew build --continue -PscalaTestVersion=3.8.4` — **fast leg only** per STATE.md § "v1.1 Phases 14-17"; both legs batched to Phase 18 |
| **Ground-truth / prototype exception** | 16-01's `Row27GroundTruthTest` re-run + the class-level-f-bound probe + the `GenericConstructorInferenceAcceptanceTest` current-red confirmation run on BOTH legs (`3.8.4` then `3.3.8`, sequential — concurrent-Gradle hazard) |
| **Estimated runtime** | ~60-90 s single test class (fast leg); ~7 min full fast-leg gate; ~7 min/leg for 16-01's both-legs runs |

## Sampling Rate

- **After every task commit:** the module-scoped `--tests` command for the file(s) touched, fast leg, `--rerun`.
- **After every plan wave:** the touched module's full `./gradlew :<module>:test -PscalaTestVersion=3.8.4`, PLUS the golden-byte guard set (`Scala3TreePicklerTest`, all `*GroundTruthTest`, `TastyQueryReadBackTest`, `MirrorAcceptanceTest`, `IntersectionBoundGroundTruthTest`, `Row27GroundTruthTest`) green + byte-unmoved on disk.
- **Phase gate (closing plan):** `./gradlew build --continue -PscalaTestVersion=3.8.4` green + both showcases rebuilt on the 3.8.4 consumer leg + the full mandatory regression guard `--rerun` green. Provisional GENINFER-02 + BOUNDS-02 tick ("Validated (fast leg)").
- **16-01 exception:** `Row27GroundTruthTest` + the f-bound probe + `GenericConstructorInferenceAcceptanceTest` current-state run on BOTH legs sequentially.
- **Deferred to Phase 18:** both-legs full gate, both-legs regression guard, both-legs showcase rebuild — **flagged as the #1 Phase-18 item** (this is the milestone's one Invariant-1-adjacent change).
- **Max feedback latency:** ~120 s.

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 16-01-* | 01 | 1 | (none) | ground truth + prototype, both legs | `Row27GroundTruthTest` re-run; new `FBoundGroundTruthTest` (`assertThrows` on the current `class Sorter<T : Comparable<T>>` Kettle emit + a hand-built-model probe of the fix accepted by real scalac both legs); `GenericConstructorInferenceAcceptanceTest` current-red confirmation; throwaway prototype (`primaryConstructor` → `Picked`) proving 0 golden movement, then discarded | ❌ Wave 0 |
| 16-02-* | 02 | 2 | (none) | GENINFER-02 impl — `primaryConstructor` pickles like a generic method (own `patchScopeCounter` scope, fresh labelled `TYPEPARAM`s, `selfAwareTpt` param types); NO `Scala3TypeMapping` change; NO cross-scope address bookkeeping beyond the 08-06 exception | `./gradlew :kettle-tasty-emitter:test :kettle-testkit:test -PscalaTestVersion=3.8.4` + the golden guard set; flip `GenericConstructorInferenceAcceptanceTest`'s 2 pinned tests + add `Pair[A,B]` | ❌ Wave 0 |
| 16-03-* | 03 | 3 (may merge with 02 if one pickler change) | (none) | BOUNDS-02 impl — class-level f-bound via the same owner/label scope; method-level f-bound self-reference (ship if `selfAwareConstructorLevelTypeParam` handles it, else refuse-with-diagnostic); `where T : Comparable<T>, T : Serializable` multi-bound confirms Phase 15's `ANDtype` unmoved. **Known gap from 15-02:** `JvmErasure` erases a bounded method type-param to `Object` in forwarders — if the method-level f-bound case hits this, refuse it (don't fix `JvmErasure` here, that's v2) | new `FBoundAcceptanceTest` (rung-3, dual-channel, `-Werror`, fast leg) | ❌ Wave 0 |
| 16-closing | closing | last | GENINFER-02, BOUNDS-02 | phase gate | full fast-leg gate + both showcases 3.8.4 + mandatory regression guard `--rerun`; a new `Scala3TreePicklerTest` `GOLDEN_GENERIC_CTOR_ASTS` (don't edit an existing golden); tick both IDs "Validated (fast leg)"; FEATURE-PARITY.md row 27 + f-bounds row + dated footer | ❌ Wave 0 |

## Wave 0 Requirements

- [ ] `FBoundGroundTruthTest.kt` (MEASUREMENT ONLY, no req ID) — pins the current `class Sorter<T : Comparable<T>>` Kettle-emit throw + a hand-built-model probe of the fix accepted by real scalac on both legs. Resolves Open Question 1.
- [ ] `FBoundAcceptanceTest.kt` — rung-3, fast leg: class-level f-bound executes + negative control + a `where T : Comparable<T>, T : Serializable` multi-bound + the method-level `fun <T : Comparable<T>>` case (ship or refuse), all dual-channel under `-Werror`.
- [ ] `Scala3TreePicklerTest.kt` — ADD a new `GOLDEN_GENERIC_CTOR_ASTS` array + test for a generic class WITH a `T`-typed ctor value param (a shape no existing golden covers). Do not edit an existing golden.
- [ ] `GenericConstructorInferenceAcceptanceTest.kt` — flip the 2 pinned tests to `assertTrue` + `-Werror` + `invokeObjectMethod`; add a `Pair[A,B]` case; rewrite the class KDoc.
- [ ] Prototype (16-01, throwaway): the `primaryConstructor` → `Picked` change, confirm 0 golden movement + `Row27GroundTruthTest` + both showcases clean, then discard (re-implement in 16-02 from the verdict + research — do NOT resurrect a branch).
- [ ] Framework install: none.

## Manual-Only Verifications

None — every behavior is rung-3 automated (fast leg), a deterministic throw/refusal assertion, a golden-byte regression guard, or a both-legs ground-truth measurement. Showcase rebuilds are scripted.

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity maintained
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s
- [x] `nyquist_compliant: true` set

**Approval:** approved 2026-09-03 (orchestrator — derived from 16-RESEARCH.md § Validation Architecture)
