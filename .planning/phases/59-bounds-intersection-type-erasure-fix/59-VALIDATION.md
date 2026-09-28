---
phase: 59
slug: bounds-intersection-type-erasure-fix
status: complete
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-28
---

# Phase 59 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via `libs.junit.jupiter` / `libs.junit.platform.launcher`, per-module Gradle `test` tasks (unchanged project-wide convention) |
| **Config file** | Per-module `build.gradle.kts` (`kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-testkit`); parallel execution enabled via `junit.jupiter.execution.parallel.*` system properties |
| **Quick run command** | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --tests "*Bound*" --tests "*FBound*"` |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test` |
| **Estimated runtime** | ~5-8 minutes per leg for the module set; full `check` matches Phase 57/58 precedent |

---

## Sampling Rate

- **After every task commit:** targeted `--tests` run scoped to the touched module
  (`kettle-mapper`/`kettle-tasty-emitter`/`kettle-compiler-plugin`/`kettle-testkit`)
- **After every plan wave:** full `test` task for every touched module
- **Before `/gsd:verify-work`:** full blanket gate (`scripts/blanket-gate.sh`, both Scala legs), per this
  project's own established closing convention (every recent phase's `*-GATE-EVIDENCE.md`) — zero golden-byte
  movement on every existing non-multi-bound generic fixture (SC4)
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 59-0X-0Y | TBD | TBD | BOUNDS-01 (SC1, all-interface intersection dispatch) | acceptance (real kotlinc + real scalac + real JVM) | `./gradlew :kettle-compiler-plugin:test --tests "*IntersectionBound*"` | ❌ W0 (new class, model on `FBoundAcceptanceTest`) | ⬜ pending |
| 59-0X-0Y | TBD | TBD | BOUNDS-02 method-level (SC2, real stdlib `.sorted()`/`maxOf`/`minOf`) | acceptance (real stdlib jar, no derivation, real JVM) | `./gradlew :kettle-testkit:test --tests "*StdlibComparable*"` | ❌ W0 (new class) | ⬜ pending |
| 59-0X-0Y | TBD | TBD | SC3 (`JvmErasure.kt`/`JvmDescriptors.kt` in sync with 57-02 ground truth) | unit | `./gradlew :kettle-mapper:test --tests "JvmErasureTest"` / `:kettle-tasty-emitter:test --tests "JvmDescriptorsTest"` | ⚠️ partial — `JvmDescriptorsTest.kt` exists (extend); `JvmErasureTest.kt` likely does not exist (confirm Wave 0) | ⬜ pending |
| 59-0X-0Y | TBD | TBD | SC4 (zero golden-byte movement) | regression (existing golden-byte/differential guards) | `./gradlew :kettle-tasty-emitter:test --tests "*GroundTruthTest" --tests "*ShapeAcceptanceTest"` plus `git status` on golden-byte test dirs | ✅ exists (`Scala3TreePicklerTest`, every `*GroundTruthTest`, `TastyQueryReadBackTest`) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] New acceptance test class proving SC1 (all-interface intersection-bound, real JVM dispatch) — model
      directly on `FBoundAcceptanceTest`'s structure and on `15-02-SUMMARY.md`'s already-proven-safe pattern
      (construct the intersection-bound value in Kotlin, dispatch via Scala) — the general
      Scala-constructs-directly case is a structurally open dotc/kotlinc divergence (Phase 15's own "Problem
      A") and must be explicitly disclosed as still-open, not silently avoided.
- [ ] New acceptance test proving SC2 against the REAL `kotlin-stdlib` jar (no derivation step) — model on
      `StdlibPassThroughTest`'s nested-build pattern for obtaining the real jar, and on
      `FBoundAcceptanceTest`'s `ScalaOracle.compile`/`invokeObjectMethod` pattern for the real-JVM proof.
- [ ] Extend `JvmDescriptorsTest.kt` (and create a symmetrical `JvmErasureTest.kt` if one doesn't already
      exist — confirm during Wave 0) with all five 57-02 ground-truth shapes (MethodAB, MethodBA,
      MethodMixedInterfaceFirst, MethodMixedClassFirst, MethodFBoundPlusInterface) pinned to their exact
      `BOUNDS-*` descriptor strings, satisfying SC3.
- [ ] Confirm during Wave 0 whether `kettle-mapper` has ANY existing test file for `JvmErasure.kt` at all (this
      phase's own research found none); if none exists, creating one is itself new, in-scope work for SC3.
- [ ] Framework install: none needed — JUnit 5 already wired in every touched module.

*Every item in this phase's Requirements → Test Map has a Wave 0 gap except SC4 — this is primarily a
verification/acceptance-test phase (per 59-RESEARCH.md's own conclusion), not new erasure-table engineering.*

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (real kotlinc/scalac/JVM acceptance tests, matching
this project's own established ground-truth-first convention).*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-28
