---
phase: 60
slug: f-bounded-class-level-type-parameter-pickler-fix
status: complete
nyquist_compliant: true
wave_0_complete: false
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
| 60-0X-0Y | TBD | 0 | BOUNDS-02 (class-level, `Sorter`/re-verify RED baseline) | unit/emitter-level acceptance | `./gradlew :kettle-tasty-emitter:test --tests "*A1ClassLevelFBoundShapeAcceptanceTest*"` | ✅ exists, needs flipping post-fix | ⬜ pending |
| 60-0X-0Y | TBD | 0 | BOUNDS-02 (class-level, native `Sorter` ground truth) | ground-truth/acceptance | `./gradlew :kettle-tasty-emitter:test --tests "*FBoundGroundTruthTest*"` | ✅ exists (both legs) | ⬜ pending |
| 60-0X-0Y | TBD | 0 | BOUNDS-02 (class-level, CRTP head-position ground truth) | ground-truth/acceptance | new test, extending `FBoundGroundTruthTest`'s idiom | ❌ W0 — new case needed | ⬜ pending |
| 60-0X-0Y | TBD | TBD | SC1 (`Builder<T : Builder<T>>` compiles, derives, executes on real JVM, no E046) | acceptance, real JVM execution | new `kettle-compiler-plugin`/`kettle-testkit` rung-3 test | ❌ W0 — new test needed | ⬜ pending |
| 60-0X-0Y | TBD | TBD | SC3 (zero golden-byte movement, non-self-referential `TYPEBOUNDS`) | regression/golden-byte audit | `./gradlew :kettle-tasty-emitter:test --rerun-tasks` (diff class/test counts before/after, matching `34.1-02-golden-movement-*.txt`/`37-01-golden-movement-*.txt` precedent) | ✅ existing suite | ⬜ pending |
| 60-0X-0Y | TBD | TBD | SC4 (LENS-01-shaped fixture re-verified in closing gate) | acceptance regression | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --tests "*EnclosingClassTypeParamBound*"` | ✅ existing suite (Phase 37) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] A new ground-truth test case for `class Builder[T <: Builder[T]]` (CRTP head-position self-reference —
      distinct from `Sorter`'s argument-position self-reference), extending `FBoundGroundTruthTest.kt`'s existing
      idiom, measured against REAL scalac-compiled TASTY before the writer is coded (Pitfall 7's own explicit
      instruction).
- [ ] A fresh re-run of `A1ClassLevelFBoundShapeAcceptanceTest` to reconfirm the RED `Cyclic reference` baseline
      is still current (do not trust the stale, self-contradictory KDoc in `FBoundGroundTruthTest.kt`).
- [ ] Confirmation (resolved during Phase 60's own research/planning, not open at execution time) that SC4's
      "constructor-level... enclosing class type parameter" shape means a REGRESSION check on the
      Phase-37-already-fixed `EnclosingClassTypeParamBound*` shape — "re-verified" in ROADMAP's own wording, not
      a new fix for a currently-broken shape.
- [ ] A new rung-3 (real derive + real scalac compile + real JVM execute) test for `Builder<T : Builder<T>>`,
      matching ROADMAP SC1's literal wording (compile AND execute, not just compile-failure-with-diagnostic like
      `Sorter`'s current KNOWN-GAP pin).
- [ ] Framework install: none needed — JUnit 5 already wired in every touched module.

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
