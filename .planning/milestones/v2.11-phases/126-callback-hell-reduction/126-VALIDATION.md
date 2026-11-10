---
phase: 126
slug: callback-hell-reduction
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-06
---

# Phase 126 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `useJUnitPlatform()` |
| **Config file** | Per-module `build.gradle.kts` (e.g. `kettle-mapper/build.gradle.kts:28`); no root-level JUnit config file |
| **Quick run command** | `./gradlew :MODULE:test --tests '<FQCN or glob>' --rerun` |
| **Full suite command** | `./gradlew :MODULE:test --rerun` (per touched module) |
| **Estimated runtime** | ~10-20s per targeted class; ~45 min per tree for the full 8-module phase gate |

---

## Sampling Rate

- **After every task commit:** Run the targeted test class for the file just touched (see map below).
- **After every plan wave:** Run the full `:MODULE:test --rerun` for each of the 4 directly-touched
  modules (`kettle-testkit`, `kettle-consumer-support`, `kettle-consumer`, `kettle-mapper`).
- **Before `/gsd:verify-work` / phase close:** the full two-worktree before/after gate across all 8
  modules (4 touched + 4 downstream), per `kettle-gradle-build-hygiene`'s protocol.
- **Max feedback latency:** ~20 seconds (targeted test class).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 126-01-01 | 01 | 1 | CALLBACK-01 | unit | `./gradlew :kettle-testkit:test --tests '*ClassFileFactsTest*' --rerun` | ✅ | ⬜ pending |
| 126-01-02 | 01 | 1 | CALLBACK-02 | unit | `./gradlew :kettle-testkit:test --tests '*ClassFileFactsTest*' --rerun` | ✅ | ⬜ pending |
| 126-02-01 | 02 | 1 | CALLBACK-03 | unit | `./gradlew :kettle-consumer-support:test --tests '*KotlinJarClassifierTest*' --rerun` | ✅ | ⬜ pending |
| 126-03-01 | 03 | 1 | CALLBACK-04 | unit/integration | `./gradlew :kettle-consumer:test --tests '*DerivedJarAssemblerTest*' --rerun` | ✅ | ⬜ pending |
| 126-04-01 | 04 | 1 | CALLBACK-05 | unit | `./gradlew :kettle-mapper:test --tests '*CrossFileToplevelMergeTest*' --rerun` | ✅ | ⬜ pending |
| 126-05-01 | 05 | 2 | CALLBACK-01..05 | gate | two-worktree before/after, 8 modules | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers all phase requirements. `ClassFileFactsTest`, `KotlinJarClassifierTest`,
`DerivedJarAssemblerTest` and `CrossFileToplevelMergeTest` already exercise every behavior each
CALLBACK-0x requirement touches, with GREEN baselines to diff against. No new test framework or fixture
scaffolding is needed — this phase is extraction-only.

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (none missing)
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-06
