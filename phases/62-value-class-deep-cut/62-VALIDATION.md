---
phase: 62
slug: value-class-deep-cut
status: complete
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-29
---

# Phase 62 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5, via Gradle (`./gradlew`); matrix leg selected via `-PscalaTestVersion=3.3.8` for LTS, default omitted for latest |
| **Config file** | Root `build.gradle.kts` + per-module `build.gradle.kts`; `kettle-testkit`'s `reachFixture` source set for real-consumer-jar proof |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*"` (mapper-level, fastest signal) |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-consumer-support:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-runtime:test --rerun-tasks` (one matrix leg at a time; `kettle-runtime` included this phase for VALCLASS-05) |
| **Estimated runtime** | ~8-12 minutes per leg for the module set (wider than Phase 59-61 — `kettle-runtime` added); full `blanket-gate.sh` for closing |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-mapper:test --tests "*ValueClass*"` (fast, mapper-scoped)
- **After every plan wave:** `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test :kettle-runtime:test --tests "*ValueClass*" --tests "*Result*" --tests "*Duration*"` (real-compiler-backed, one matrix leg)
- **Before `/gsd:verify-work`:** full both-legs blanket gate — required given `KotlinToScala3Mapper.kt`/`Scala3TreePickler.kt` are both touched (shared, wide blast radius by construction) plus `kettle-runtime`'s own suite for VALCLASS-05
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 62-0X-0Y | TBD | TBD | VALCLASS-03 (nested-at-direct-position, cheap win) | unit + real kotlinc + real JVM | extend `ValueClassMappingTest`/`ValueClassAcceptanceTest`/`ValueClassConsumerProofTest` | ❌ W0 — new fixture, existing test files | ⬜ pending |
| 62-0X-0Y | TBD | TBD | VALCLASS-03 (generic position, `List<UserId>`) — the real derivation capability | acceptance, real derived jar + real JVM | extend `ValueClassConsumerProofTest` (currently asserts REFUSAL for this exact fixture — flips to SHIPPED) | ✅ file exists (refusal test), flips this phase | ⬜ pending |
| 62-0X-0Y | TBD | TBD | VALCLASS-03 (nullable position) | acceptance, real kotlinc + real JVM | new fixture + test | ❌ W0 — new case needed | ⬜ pending |
| 62-0X-0Y | TBD | TBD | VALCLASS-03 (`Any` position) | acceptance, real kotlinc + real JVM | new fixture + test | ❌ W0 — new case needed | ⬜ pending |
| 62-0X-0Y | TBD | TBD | VALCLASS-04 (interface dispatch, cheap half — real bridge method already exists) | acceptance, real kotlinc + real JVM | new fixture + test | ❌ W0 — new case needed | ⬜ pending |
| 62-0X-0Y | TBD | TBD | VALCLASS-04 (static-only-member bridging, hard half — new `RuntimeBackingKind` needed) | acceptance, real kotlinc + real JVM | new fixture + test | ❌ W0 — new case needed, new capability first | ⬜ pending |
| 62-0X-0Y | TBD | TBD | VALCLASS-04 (construction via synthesized companion factory) | acceptance, real kotlinc + real JVM | new fixture + test | ❌ W0 — new case needed | ⬜ pending |
| 62-0X-0Y | TBD | TBD | VALCLASS-05 (`suspend fun f(): Result<T>` success — new `kettle-runtime` Continuation variant) | acceptance, real kotlinc + real JVM, new runtime code | new fixture + test in `kettle-runtime`/`kettle-testkit` | ❌ W0 — new runtime code needed first | ⬜ pending |
| 62-0X-0Y | TBD | TBD | VALCLASS-05 (`Result.failure(...)` returned normally, must NOT surface as a `Future` failure — the root-caused collision) | acceptance, real kotlinc + real JVM | new fixture + test | ❌ W0 — this is the bug this research root-caused | ⬜ pending |
| 62-0X-0Y | TBD | TBD | VALCLASS-05 (genuine crash still surfaces as failure — regression guard) | acceptance, real kotlinc + real JVM | re-run `FutureContinuationOutcomesTest`/`CoroutineSuspendedIdentityTest` unchanged | ✅ exists, regression-only | ⬜ pending |
| 62-0X-0Y | TBD | TBD | Golden-byte guard (zero movement on existing VALCLASS-01/02 table-stakes fixtures) | regression, byte comparison | re-run `ValueClassAcceptanceTest`/`ValueClassMappingTest`/`ValueClassGroundTruthTest` unchanged | ✅ exists | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] A real kotlinc-compile fixture (and test) for EACH of: nested-at-direct-position (cheap), nullable-
      position, `Any`-position, static-only-member bridging (`plus`-shaped), and companion construction —
      none has an existing test file to extend; all are genuinely new. (Most of the underlying ABI ground
      truth was already measured by research — see RESEARCH.md's own Wave 0 Gaps `[x]` items — this is about
      turning that ground truth into committed test fixtures, not re-measuring.)
- [ ] A real kotlinc-compile fixture proving whether `OperatorAliasRuntimeBacking`'s existing mechanism and
      the new value-class bridge-method mechanism compose cleanly when both patch the same real root class
      (Open Question 3).
- [ ] A real measurement of whether kotlinc's compiled `.class` distinguishes `internal` vs `public`
      constructor visibility at the bytecode-access-flag level, or only via IR/metadata (Open Question 2) —
      needed before designing the construction-refuse boundary.
- [ ] A new `kettle-runtime` fixture (`suspend fun f(): Result<T>` returning both success and
      `Result.failure(...)`) proving the new dedicated `Continuation` variant correctly disambiguates from a
      genuine crash — the concrete, previously-unmeasured collision this research root-caused.
- [ ] Explicit, recorded resolution (in the plan, not left implicit) of how much of the six sub-capabilities
      fits this phase's real wave budget — per the user's own explicit delegation, the planner decides the
      split (one phase vs. splitting VALCLASS-05 out, full generality vs. representability-first with an
      honestly-disclosed residual), but whichever choice is made must be stated plainly, not silently
      defaulted.
- [ ] Framework install: none needed — JUnit 5 already wired in every touched module, including `kettle-runtime`.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (real kotlinc/scalac/JVM ground-truth + acceptance
tests, matching this project's own established ground-truth-first convention).*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-29
