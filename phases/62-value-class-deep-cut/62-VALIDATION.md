---
phase: 62
slug: value-class-deep-cut
status: complete
nyquist_compliant: true
wave_0_complete: true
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
| **Full suite command** | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-consumer-support:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-runtime:test --rerun-tasks` (one matrix leg at a time; `kettle-runtime` was included in this contract for VALCLASS-05, ultimately unused since VALCLASS-05 was deferred to Phase 62.2 in full — zero `kettle-runtime/src/main` change occurred) |
| **Estimated runtime** | ~8-12 minutes per leg for the module set; both-legs `blanket-gate.sh` for closing measured ~63-66 minutes per leg in practice |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-mapper:test --tests "*ValueClass*"` (fast, mapper-scoped)
- **After every plan wave:** `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test :kettle-runtime:test --tests "*ValueClass*" --tests "*Result*" --tests "*Duration*"` (real-compiler-backed, one matrix leg)
- **Before `/gsd:verify-work`:** full both-legs blanket gate — required given `KotlinToScala3Mapper.kt`/`Scala3TreePickler.kt` are both touched (shared, wide blast radius by construction)
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 62-01-01, 62-01-02 | 62-01 | 1 | Wave-0 ground truth (member-dispatch signal, Any-members-free, constructor-visibility) | unit, real IR + real bytecode + kotlin-metadata | `ValueClassIrProbeTest` | ✅ file exists | ✅ green |
| 62-02-01, 62-02-02 | 62-02 | 1 | VALCLASS-03 (nested-at-direct-position, cheap win) | unit + real kotlinc + real JVM | `ValueClassMappingTest`/`ValueClassAcceptanceTest` | ✅ file exists | ✅ green |
| 62-03-01, 62-03-02, 62-03-03 | 62-03 | 2 | VALCLASS-03/04 foundation: ABI-aware `KClassDecl` extraction, both front-ends | unit + real kotlinc + real `kotlin.time.Duration` | `ValueClassIrProbeTest`/`ValueClassMetadataExtractionTest` | ✅ file exists | ✅ green |
| 62-04-01, 62-04-02 | 62-04 | 3 | VALCLASS-03/04 foundation: mapper derivation (narrowed refuse, real `Scala3ClassDef`, per-member bridge diagnostic `VALCLASS-07`) | unit + real kotlinc + real Arrow library | `ValueClassMappingTest`/`Scala3TypeMappingTest`/`ValueClassAcceptanceTest` | ✅ file exists | ✅ green |
| 62-06-01 | 62-06 | 5 | VALCLASS-03 (generic position, `List<UserId>`) — the real derivation capability | acceptance, real derived jar + real JVM | `ValueClassConsumerProofTest` | ✅ file exists | ✅ green |
| 62-06-01 | 62-06 | 5 | VALCLASS-03 (nullable position) | acceptance, real kotlinc + real JVM | `ValueClassAcceptanceTest` (`MAYBE_SHOW_FIXTURE`) | ✅ file exists | ✅ green |
| 62-06-01 | 62-06 | 5 | VALCLASS-03 (`Any` position) | acceptance, real kotlinc + real JVM | `ValueClassAcceptanceTest` (`ANY_VC_FIXTURE`) | ✅ file exists | ✅ green |
| 62-06-02 | 62-06 | 5 | VALCLASS-04 (interface dispatch, cheap half — real bridge method already exists) | acceptance, real kotlinc + real JVM | `ValueClassAcceptanceTest` (`DURATION_FIXTURE`, `ORDINAL_DISPATCH_FIXTURE`) | ✅ file exists | ✅ green |
| — | — | — | VALCLASS-04 (static-only-member bridging, hard half — new `RuntimeBackingKind` needed) | acceptance, real kotlinc + real JVM | (not built this phase) | ❌ not built | ⏸ deferred to Phase 62.1 (new requirement `VALCLASS-07`) |
| 62-05-02, 62-06-02 | 62-05 / 62-06 | 4 / 5 | VALCLASS-04 (construction via synthesized companion factory) | acceptance, real kotlinc + real JVM | `ValueClassRuntimeBackingSpecTest`/`ValueClassAcceptanceTest` (`CONSTRUCT_FIXTURE`) | ✅ file exists | ✅ green |
| — | — | — | VALCLASS-05 (`suspend fun f(): Result<T>` success — new `kettle-runtime` Continuation variant) | acceptance, real kotlinc + real JVM, new runtime code | (not built this phase) | ❌ not built | ⏸ deferred to Phase 62.2 |
| — | — | — | VALCLASS-05 (`Result.failure(...)` returned normally, must NOT surface as a `Future` failure — the root-caused collision) | acceptance, real kotlinc + real JVM | (not built this phase) | ❌ not built | ⏸ deferred to Phase 62.2 |
| — | — | — | VALCLASS-05 (genuine crash still surfaces as failure — regression guard) | regression, unchanged | `FutureContinuationOutcomesTest`/`CoroutineSuspendedIdentityTest` | ✅ exists, unchanged | ✅ green (regression-only; the NEW `Result`-specific capability itself is ⏸ deferred to Phase 62.2) |
| 62-07-01 | 62-07 | 6 | Golden-byte guard (zero movement on existing VALCLASS-01/02 table-stakes fixtures) | regression, byte comparison + both-legs blanket gate | `Scala3TreePicklerTest`/`InnerClassMappingTest`/`ArrowEitherAcceptanceTest`/`Http4kConsumerProofTest` + `evidence/62-07-blanket-gate.txt`/`evidence/62-07-frozen-boundary.txt` | ✅ exists | ✅ green (both legs, zero failures, zero golden movement) |
| 62-07-02 | 62-07 | 6 | `62-GATE-EVIDENCE.md`: SC1-SC4 verdicts, sizing decision, structurally-open section, bookkeeping call | docs | `62-GATE-EVIDENCE.md` | ✅ exists | ✅ complete |
| 62-07-03 | 62-07 | 6 | Hand-edited bookkeeping: REQUIREMENTS/ROADMAP/STATE/VALIDATION, Phase 62.1/62.2 inserted | docs | this file's own edits | ✅ exists | ✅ complete |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky · ⏸ deferred*

---

## Wave 0 Requirements

- [x] A real kotlinc-compile fixture (and test) for EACH of: nested-at-direct-position (cheap), nullable-
      position, `Any`-position, and companion construction — all built and green (62-02, 62-06, 62-05).
      Static-only-member bridging (`plus`-shaped) was NOT built this phase — deferred whole-cloth to
      newly-inserted Phase 62.1 (new requirement `VALCLASS-07`), per this phase's own explicit sizing
      decision (`62-GATE-EVIDENCE.md`).
- [x] A real kotlinc-compile fixture proving whether `OperatorAliasRuntimeBacking`'s existing mechanism and
      the new value-class bridge-method mechanism compose cleanly when both patch the same real root class
      (Open Question 3) — moot this phase (no new bridge-method mechanism was built; `RuntimeBackingKind.
      VALUE_CLASS`'s own companion-`apply` augmentation was proven not to collide with `MODULE_FACADE`'s
      own forwarder walk, `ValueClassRuntimeBackingSpecTest`). Re-open for real when Phase 62.1 builds the
      bridge-method mechanism.
- [x] A real measurement of whether kotlinc's compiled `.class` distinguishes `internal` vs `public`
      constructor visibility at the bytecode-access-flag level, or only via IR/metadata (Open Question 2) —
      measured 62-01: IR/metadata level is the only reliable signal; `box-impl` stays uniformly
      JVM-public even for a `private` Kotlin constructor.
- [ ] A new `kettle-runtime` fixture (`suspend fun f(): Result<T>` returning both success and
      `Result.failure(...)`) proving the new dedicated `Continuation` variant correctly disambiguates from a
      genuine crash — **deliberately NOT built this phase, deferred to Phase 62.2** per this phase's own
      explicit sizing decision (zero `kettle-runtime` change occurred anywhere in `BASE..HEAD`, confirmed
      by `evidence/62-07-frozen-boundary.txt`).
- [x] Explicit, recorded resolution (in the plan, not left implicit) of how much of the six sub-capabilities
      fits this phase's real wave budget — recorded in `62-07-PLAN.md`'s own objective and
      `62-GATE-EVIDENCE.md`'s `## Sizing decision`: sub-capabilities 1-3 and 5 delivered (representability +
      construction), sub-capabilities 4 and 6 deferred to newly-inserted Phase 62.1/62.2 respectively.
- [x] Framework install: none needed — JUnit 5 already wired in every touched module; `kettle-runtime` was
      never touched (VALCLASS-05 deferred in full).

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

**Approval:** approved 2026-09-29 (validation contract); phase closed 2026-09-29 via `62-07-PLAN.md`
(CLOSING) — SC1/SC2/SC4 PASS, SC3 explicitly DEFERRED to newly-inserted Phase 62.2, not silently dropped
or falsely claimed PASS. See `62-GATE-EVIDENCE.md` for the full, measured verdict.
