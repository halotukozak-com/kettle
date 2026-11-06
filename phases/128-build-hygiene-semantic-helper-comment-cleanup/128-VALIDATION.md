---
phase: 128
slug: build-hygiene-semantic-helper-comment-cleanup
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-06
---

# Phase 128 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`junit.jupiter`), via Gradle's `useJUnitPlatform()` |
| **Config file** | Each module's own `build.gradle.kts` `tasks.test { }` block (no central JUnit config file) |
| **Quick run command** | `./gradlew :MODULE:test --tests "*ClassName*" --rerun` |
| **Full suite command** | `./gradlew :MODULE:test --rerun` (per module; two-detached-worktree before/after protocol at the phase gate, per `kettle-gradle-build-hygiene`) |
| **Estimated runtime** | ~10-20s per targeted class; longer for the full 10-module-plus-buildSrc phase gate |

---

## Sampling Rate

- **After every task commit:** Run the targeted test class for the site just touched (map below).
- **After every plan wave:** Run the full suite for every directly-touched module.
- **Before `/gsd:verify-work` / phase close:** the full two-worktree before/after gate across the
  corrected closure: `buildSrc`, `kettle-mapper`, `kettle-metadata-frontend`, `kettle-model`,
  `kettle-runtime`, `kettle-coroutines-runtime`, `kettle-tasty-emitter`, `kettle-consumer`,
  `kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-testkit` (research corrected the ROADMAP's
  under-counted 4-module citation to this 10-module-plus-buildSrc set).
- **Max feedback latency:** ~20 seconds (targeted test class).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 128-01-01 | 01 | 1 | DEDUP-05 | integration | `./gradlew :kettle-mapper:test :kettle-metadata-frontend:test :kettle-model:test --rerun` | ✅ | ⬜ pending |
| 128-01-02 | 01 | 1 | DEDUP-06 | integration | `./gradlew :kettle-runtime:deriveStdlibJar :kettle-coroutines-runtime:deriveCoroutinesJar --rerun` | ✅ | ⬜ pending |
| 128-01-03 | 01 | 1 | BUILD-01 | manual | `./gradlew :kettle-runtime:deriveStdlibJar --build-cache` (run twice, grep cache outcome) | ❌ Wave 0 — no `buildSrc` test harness exists; accepted manual-only gap | ⬜ pending |
| 128-02-01 | 02 | 1 | HELPER-01 | unit | `./gradlew :kettle-mapper:test --tests "*OperatorAliasMappingTest*" --rerun` | ✅ | ⬜ pending |
| 128-03-01 | 03 | 1 | COMMENT-01 | unit/integration | `./gradlew :kettle-gradle-plugin:test --tests "*MillClasspathOverrideProbeTest*" --tests "*ShadowMavenRepoProbeTest*" --rerun` + the `kettle-testkit` classes covering the remaining cited sites | ✅ | ⬜ pending |
| 128-04-01 | 04 | 2 | DEDUP-05,06,BUILD-01,HELPER-01,COMMENT-01 | gate | two-worktree before/after, 10 modules + buildSrc | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] BUILD-01's cache-hit proof: no automated cache-hit/cache-miss test exists for any `buildSrc` custom
  task. Not worth building a `buildSrc` test harness for one annotation — accepted as a manual-only
  verification gap (a real `--build-cache` run, twice, console-grepped), stated explicitly rather than
  silently omitted.

All other phase requirements are covered by existing test infrastructure.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| `DeriveKettleJar` task is now cacheable (second run is a cache hit) | BUILD-01 | No `buildSrc` test harness exists in this repo; not worth building one for a single annotation | Run `./gradlew :kettle-runtime:deriveStdlibJar --build-cache` twice from a clean local build cache; the second run's console output must show the task as `FROM-CACHE` |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (BUILD-01's manual-only gap disclosed)
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-06
