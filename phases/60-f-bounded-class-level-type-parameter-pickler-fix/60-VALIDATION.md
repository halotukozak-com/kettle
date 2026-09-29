---
phase: 60
slug: f-bounded-class-level-type-parameter-pickler-fix
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-09-28
---

# Phase 60 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5, via Gradle (`./gradlew`); matrix leg selected via `-PscalaTestVersion=3.3.8` for LTS, default omitted for latest |
| **Config file** | Root `build.gradle.kts` + per-module `build.gradle.kts` — no dedicated JUnit config file |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "*FBound*" --tests "*A1ClassLevelFBound*"` |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-consumer-support:test :kettle-compiler-plugin:test :kettle-testkit:test --rerun-tasks` (one matrix leg at a time, never concurrently — this project's own established discipline for any `kettle-tasty-emitter/src/main` change) |
| **Estimated runtime** | ~5-8 minutes per leg for the module set; full `blanket-gate.sh` matches Phase 34.1/37 precedent for any pickler change |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-tasty-emitter:test --tests "*FBound*" --tests "*A1ClassLevel*"` (fast, isolated to the touched module)
- **After every plan wave:** the full 8-target module list above, one matrix leg
- **Before `/gsd:verify-work`:** full both-legs blanket gate (`scripts/blanket-gate.sh`) — matches Phase 34.1/37's own precedent for any `kettle-tasty-emitter/src/main` change, no dependency-scoping shortcut for a pickler change
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 60-01-01 | 60-01 | 1 | BOUNDS-02 (class-level, `Sorter`/re-verify RED baseline + pre-change emitter-suite baseline) | unit/emitter-level acceptance | `./gradlew :kettle-tasty-emitter:test --tests "*ClassLevelFBoundShapeAcceptanceTest*"` | ✅ exists | ✅ green |
| 60-01-02 | 60-01 | 1 | BOUNDS-02 (class-level, native `Sorter` + CRTP `Builder` ground truth, every address resolved) | ground-truth/acceptance | `./gradlew :kettle-tasty-emitter:test --tests "*FBoundGroundTruthTest*"` | ✅ exists (both legs) | ✅ green |
| 60-02-01 | 60-02 | 2 | BOUNDS-02 (class-level, RED — rename the known-gap pin into a real acceptance test for Sorter and Builder) | unit/emitter-level acceptance | `./gradlew :kettle-tasty-emitter:test --tests "*ClassLevelFBoundShapeAcceptanceTest*"` | ✅ exists | ✅ green |
| 60-02-02 | 60-02 | 2 | BOUNDS-02 (class-level, GREEN — `TYPEREFsymbol` writer via existing Picked/Patch machinery, SC3 golden audit) | unit + regression/golden-byte audit | `./gradlew :kettle-tasty-emitter:test --rerun-tasks` (diff class/test counts before/after, matching `34.1-02-golden-movement-*.txt`/`37-01-golden-movement-*.txt` precedent) | ✅ exists | ✅ green |
| 60-03-01 | 60-03 | 3 | BOUNDS-02 (class-level, `CLASS_LEVEL_APPLIED_FBOUND` guard narrowed to writer-supported shapes) | unit (mapper boundary test) | `./gradlew :kettle-mapper:test --tests "*ClassLevelFBoundNarrowingTest*"` | ✅ exists | ✅ green |
| 60-03-02 | 60-03 | 3 | SC1 (`Builder<T : Builder<T>>` compiles, derives, executes on real JVM, no E046) | acceptance, real kotlinc + Kettle plugin + scalac + JVM | `./gradlew :kettle-compiler-plugin:test --tests "*FBoundAcceptanceTest*"` | ✅ exists | ✅ green |
| 60-03-03 | 60-03 | 3 | Real-library check (real http4k `EnumParam` class-level bound no longer refused) | acceptance evidence, real http4k-core jar | `./gradlew :kettle-testkit:test --tests "*Http4kConsumerProofTest*"` | ✅ exists | ✅ green |
| 60-04-01 | 60-04 | 4 | SC4 (LENS-01-shaped fixture re-verified as a regression, unmodified test files) | acceptance regression, both legs | `./gradlew :kettle-mapper:test --tests "*EnclosingClassTypeParamBoundRefusalTest*" :kettle-tasty-emitter:test --tests "*EnclosingClassTypeParamBoundShapeAcceptanceTest*" :kettle-consumer:test --tests "*PerUnitEmissionRobustnessTest*" :kettle-testkit:test --tests "*Http4kConsumerProofTest*"` | ✅ exists | ✅ green |
| 60-04-02 | 60-04 | 4 | SC1-SC4 (both-legs blanket gate, closing) | regression (full `check`, both Scala legs) | `./scripts/blanket-gate.sh` | ✅ exists | ✅ green |
| 60-04-03 | 60-04 | 4 | BOUNDS-02 bookkeeping call (REQUIREMENTS/ROADMAP/STATE/VALIDATION hand-edited) | bookkeeping (hand-edited docs, no automated test) | N/A — see `60-GATE-EVIDENCE.md`'s own `## Bookkeeping call` | ✅ exists | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] A new ground-truth test case for `class Builder[T <: Builder[T]]` (CRTP head-position self-reference —
      distinct from `Sorter`'s argument-position self-reference), extending `FBoundGroundTruthTest.kt`'s existing
      idiom, measured against REAL scalac-compiled TASTY before the writer is coded (Pitfall 7's own explicit
      instruction). — 60-01, `184ea71a`.
- [x] A fresh re-run of `A1ClassLevelFBoundShapeAcceptanceTest` to reconfirm the RED `Cyclic reference` baseline
      is still current (do not trust the stale, self-contradictory KDoc in `FBoundGroundTruthTest.kt`). — 60-01,
      `79a36fe6`; renamed to `ClassLevelFBoundShapeAcceptanceTest` in 60-02.
- [x] Confirmation (resolved during Phase 60's own research/planning, not open at execution time) that SC4's
      "constructor-level... enclosing class type parameter" shape means a REGRESSION check on the
      Phase-37-already-fixed `EnclosingClassTypeParamBound*` shape — "re-verified" in ROADMAP's own wording, not
      a new fix for a currently-broken shape. — confirmed both in this phase's own planning and by 60-04's own
      Task 1 regression re-run (`60-GATE-EVIDENCE.md`, SC4).
- [x] A new rung-3 (real derive + real scalac compile + real JVM execute) test for `Builder<T : Builder<T>>`,
      matching ROADMAP SC1's literal wording (compile AND execute, not just compile-failure-with-diagnostic like
      `Sorter`'s current KNOWN-GAP pin). — 60-03, `1f1f208f` (`FBoundAcceptanceTest` RUNG3, both legs).
- [x] Framework install: none needed — JUnit 5 already wired in every touched module.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (real scalac/dotc TASTY ground-truth + real-JVM
acceptance tests, matching this project's own established ground-truth-first convention).*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-28
