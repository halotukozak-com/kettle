---
phase: 83
slug: value-class-position-reach
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-10-13
---

# Phase 83 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5, via Gradle (`kettle-compiler-plugin` and `kettle-mapper` modules each have their own `test` task) |
| **Config file** | Root `build.gradle.kts` (per-module `build.gradle.kts` for test task wiring); `-PscalaTestVersion=<version>` selects the Scala leg (default from `gradle.properties`'s `kettleScalaLatestVersion`, alt leg `3.3.8`) |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*" --tests "*ValueClassIrProbeTest*" --rerun` (and `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*" --rerun` for mapper-unit-level edits) |
| **Full suite command** | `./gradlew build --continue -PscalaTestVersion=3.3.8`, then repeat with the other Scala leg |
| **Estimated runtime** | ~30-60s per focused quick run; full suite per leg several minutes |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-compiler-plugin:test --tests "*ValueClass*" --rerun` (plus `:kettle-mapper:test` equivalent for mapper-unit-level edits)
- **After every plan wave:** `./gradlew build --continue -PscalaTestVersion=<leg>` for both Scala legs
- **Before `/gsd:verify-work`:** Full suite must be green on both legs
- **Max feedback latency:** ~60 seconds (quick run)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|--------------------|-------------|--------|
| 83-01-xx | 01 | 1 | VALCLASS-09 (SC1: Any-return) | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*Any*" --rerun` | ❌ Wave 0 — new test |
| 83-01-xx | 01 | 1 | VALCLASS-09 (SC1) | unit | `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*" --rerun` | ❌ Wave 0 — confirm during planning whether an Any-position assertion exists at this layer |
| 83-01-xx | 01 | 1 | VALCLASS-09 (SC1) | regression (flip) | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassIrProbeTest*" --rerun` | ✅ exists, needs editing (2 stale "stays refused" assertions) |
| 83-01-xx | 01 | 1 | VALCLASS-09 (SC2: nullable construction) | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*nullable*" --rerun` | ❌ Wave 0 — new test (regression + stale-doc correction only, no engine fix) |
| 83-02-xx | 02 | 2 | VALCLASS-11 (SC3: nested+interface) | acceptance (flip) | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*nested*" --rerun` | ✅ exists, needs flipping to a positive round-trip assertion |
| 83-02-xx | 02 | 2 | VALCLASS-11 (SC3) | unit (flip) | `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*" --rerun` | ✅ exists (~line 200), needs flipping |
| 83-02-xx | 02 | 2 | VALCLASS-11 (side-effect: plain nested construction, un-scoped but shared fix) | acceptance + unit | same commands as above, new case using unmodified fixture | ❌ Wave 0 — new test, document the un-scoped fix in `docs/FEATURE_PARITY.md` |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky — filled in by the planner/executor as tasks land.*

---

## Wave 0 Requirements

- [ ] New acceptance test(s) in `ValueClassAcceptanceTest.kt` for SC1 (`asAny`-shaped fixture) and SC2 (Scala-side construction through a nullable position) — both patterns fully proven live in `83-RESEARCH.md`, ready to transcribe.
- [ ] New acceptance + unit test(s) for SC3's plain-nested-construction side effect (not named in VALCLASS-11 but proven broken/fixed by the same patch).
- [ ] Flip (not delete) the three existing stale "stays refused" assertions: `ValueClassIrProbeTest.kt` ×2 (SC1), `ValueClassAcceptanceTest.kt` ×1 + `ValueClassMappingTest.kt` ×1 (SC3).
- No new test framework/config needed — the existing `KettleEmittedClasspath`/`ScalaOracle` harness already covers every shape this phase needs.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification via the real derive→compile→JVM-invoke harness.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
