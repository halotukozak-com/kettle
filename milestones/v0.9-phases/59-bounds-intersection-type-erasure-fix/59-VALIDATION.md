---
phase: 59
slug: bounds-intersection-type-erasure-fix
status: complete
nyquist_compliant: true
wave_0_complete: true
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
| 59-01-01 | 59-01 | 1 | BOUNDS-01 (consumer-path parity, RED — isInterface unit tests + differential capture) | unit + differential | `./gradlew :kettle-metadata-frontend:test --tests "MetadataTypeMappingTest"` / `:kettle-compiler-plugin:test --tests "DifferentialEquivalenceTest" --tests "NestedClassifierDifferentialTest"` | ✅ exists | ✅ green |
| 59-01-02 | 59-01 | 1 | BOUNDS-01 (consumer-path parity, GREEN — `MetadataTypeMapper.classifierRef` populates `isInterface`) | unit + differential | same as above | ✅ exists | ✅ green |
| 59-02-01 | 59-02 | 1 | SC3 (`JvmErasure.kt`/`JvmDescriptors.kt` pinned to 57-02 ground truth, table-level + mapper pipeline) | unit | `./gradlew :kettle-mapper:test --tests "JvmErasureTest"` / `:kettle-tasty-emitter:test --tests "JvmDescriptorsTest"` | ✅ exists | ✅ green |
| 59-02-02 | 59-02 | 1 | SC3 (synchronized comment-only KDoc correction, both erasure tables, plus `evidence/59-02-erasure-sync.txt`) | unit (regression, zero functional change) | same as above | ✅ exists | ✅ green |
| 59-03-01 | 59-03 | 1 | SC1 (real-JVM intersection-bound dispatch: safe pattern, aligned direct call, mixed bound order) | acceptance (real kotlinc + real scalac + real JVM) | `./gradlew :kettle-compiler-plugin:test --tests "IntersectionBoundDispatchAcceptanceTest"` | ✅ exists | ✅ green |
| 59-03-02 | 59-03 | 1 | SC1 (javap evidence: host vs forwarder descriptors, pinned open-case `NoSuchMethodError`) | acceptance evidence | same as above | ✅ exists | ✅ green |
| 59-04-01 | 59-04 | 1 | BOUNDS-02 method-level (SC2, real stdlib `.sorted()`/`maxOf`/`minOf` through Kettle F-bounded wrappers) | acceptance (real stdlib jar, no derivation, real JVM) | `./gradlew :kettle-compiler-plugin:test --tests "*StdlibComparableAcceptanceTest"` | ✅ exists | ✅ green |
| 59-04-02 | 59-04 | 1 | BOUNDS-02 method-level (SC2, stdlib facade/part javap + measured direct-reach rejection, both legs) | acceptance evidence | same as above | ✅ exists | ✅ green |
| 59-05-01 | 59-05 | 2 | SC1-SC4 (both-legs blanket gate, closing) | regression (full `check`, both Scala legs) | `./scripts/blanket-gate.sh` | ✅ exists | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] New acceptance test class proving SC1 (all-interface intersection-bound, real JVM dispatch) — model
      directly on `FBoundAcceptanceTest`'s structure and on `15-02-SUMMARY.md`'s already-proven-safe pattern
      (construct the intersection-bound value in Kotlin, dispatch via Scala) — the general
      Scala-constructs-directly case is a structurally open dotc/kotlinc divergence (Phase 15's own "Problem
      A") and must be explicitly disclosed as still-open, not silently avoided. DONE:
      `IntersectionBoundDispatchAcceptanceTest.kt` (59-03), 5/5 green both legs.
- [x] New acceptance test proving SC2 against the REAL `kotlin-stdlib` jar (no derivation step) — model on
      `StdlibPassThroughTest`'s nested-build pattern for obtaining the real jar, and on
      `FBoundAcceptanceTest`'s `ScalaOracle.compile`/`invokeObjectMethod` pattern for the real-JVM proof. DONE:
      `StdlibComparableAcceptanceTest.kt` (59-04), 3/3 green both legs, SC2 PARTIAL (table-stakes half PASS,
      direct stdlib reach measured unreachable by design).
- [x] Extend `JvmDescriptorsTest.kt` (and create a symmetrical `JvmErasureTest.kt` if one doesn't already
      exist — confirm during Wave 0) with all five 57-02 ground-truth shapes (MethodAB, MethodBA,
      MethodMixedInterfaceFirst, MethodMixedClassFirst, MethodFBoundPlusInterface) pinned to their exact
      `BOUNDS-*` descriptor strings, satisfying SC3. DONE (59-02): `ERASURE-SYNC-ALL-MATCH: yes`.
- [x] Confirm during Wave 0 whether `kettle-mapper` has ANY existing test file for `JvmErasure.kt` at all (this
      phase's own research found none); if none exists, creating one is itself new, in-scope work for SC3.
      CONFIRMED none existed; `JvmErasureTest.kt` created (59-02), kettle-mapper's first direct test file for
      `JvmErasure`.
- [x] Framework install: none needed — JUnit 5 already wired in every touched module.
- [x] Consumer-path parity (59-01, added mid-phase): `8ff33b52` populated `isInterface` only on the IR path,
      leaving the metadata (consumer) front end's own class-first bound sort with no real data to sort on —
      4 real `DifferentialEquivalenceTest`/`NestedClassifierDifferentialTest` failures resulted. DONE:
      `MetadataTypeMapper.classifierRef` now populates `isInterface` identically to the IR front end (commit
      `442bd7fc`); all 4 differential tests green on both legs, confirmed again by this plan's own gate.

*Every item in this phase's Requirements → Test Map has a Wave 0 gap except SC4 — this is primarily a
verification/acceptance-test phase (per 59-RESEARCH.md's own conclusion), not new erasure-table engineering.
All Wave 0 items closed by 59-01..59-04; confirmed both legs by this plan's own gate (59-05).*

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
