---
phase: 127
slug: remaining-requirenotnull-invariant-fixes
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-06
---

# Phase 127 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Gradle `test` task per module); no central JUnit config file |
| **Quick run command** | `./gradlew :MODULE:test --tests '<FullyQualifiedTestClass>' --rerun` |
| **Full suite command** | `./gradlew :MODULE:test --rerun` (per module; two-detached-worktree before/after protocol at the phase gate, per `kettle-gradle-build-hygiene`) |
| **Estimated runtime** | ~10-20s per targeted class; ~40-50 min per tree for the full 7-module phase gate |

---

## Sampling Rate

- **After every task commit:** Run the targeted test class for the site just touched (map below).
- **After every plan wave:** Run the full `:kettle-mapper:test --rerun` and `:kettle-tasty-emitter:test --rerun`
  for the 2 directly-touched modules.
- **Before `/gsd:verify-work` / phase close:** the full two-worktree before/after gate across all 7 gate
  modules (2 touched + 5 downstream), per `kettle-gradle-build-hygiene`'s protocol.
- **Max feedback latency:** ~20 seconds (targeted test class).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 127-01-01 | 01 | 1 | INVARIANT-02 | unit | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.Scala3TastyEmitterTest' --rerun` | ✅ | ⬜ pending |
| 127-02-01 | 02 | 1 | INVARIANT-03 | unit | `./gradlew :kettle-mapper:test --tests 'dev.kettle.mapper.InnerClassMappingTest' --rerun` | ✅ | ⬜ pending |
| 127-03-01 | 03 | 1 | INVARIANT-04 | unit | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.VarargOverloadDisambiguationTest' --rerun` | ✅ | ⬜ pending |
| 127-04-01 | 04 | 1 | INVARIANT-05 | unit | `./gradlew :kettle-mapper:test --tests 'dev.kettle.mapper.ExtensionMappingTest'` + `'dev.kettle.mapper.Scala3TypeMappingTest'` + `'dev.kettle.mapper.TypeAliasMappingTest'` + `'dev.kettle.mapper.AppliedGenericMappingTest'` + `'dev.kettle.mapper.PlatformTypeAliasMappingTest'` + `'dev.kettle.mapper.KotlinToScala3MapperTest'` --rerun | ✅ (all 6 files exist) | ⬜ pending |
| 127-05-01 | 05 | 2 | INVARIANT-02..05 | gate | two-worktree before/after, 7 modules | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers all phase requirements. All 6 cited test classes already exist and already
exercise each of the 4 sites — this phase is extraction/consolidation-only, no new test framework or
fixture scaffolding is needed.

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
