---
phase: 109
slug: kotlin-2-4-freeze
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-11-03
---

# Phase 109 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`org.junit.jupiter:junit-jupiter`), driven through Gradle's own `Test` task type |
| **Config file** | `kettle-compiler-plugin/build.gradle.kts` (no separate JUnit config file; `useJUnitPlatform()` set per `configureKettlePluginTest()`) |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:testKt24 --tests 'SomeSpecificTest' --rerun` (once the task exists) |
| **Full suite command** | `./gradlew :kettle-compiler-plugin:testKt24 --rerun` (run in background per `kettle-gradle-build-hygiene`, poll `grep -n '^BUILD' LOG`) |
| **Estimated runtime** | Unmeasured (flagged by research as an open question) — budget several minutes, run backgrounded |

---

## Sampling Rate

- **After every task commit (wiring tasks):** No build run needed until wiring is complete — `kt24.txt` must
  exist (header-only) before `build.gradle.kts` can even reference it at configuration time.
- **After wiring is complete (first real signal):** Run `./gradlew :kettle-compiler-plugin:testKt24 --rerun`
  once to get the FIRST real pass/fail signal — classify any failures into `kt24.txt`.
- **Per wave merge / phase gate:** Re-run `./gradlew :kettle-compiler-plugin:testKt24 --rerun` fresh (no
  up-to-date caching), citing JUnit XML pass/exclude counts from `build/test-results`, not console output alone.
- **Before `/gsd:verify-work`:** `testKt24` green (or every exclusion in `kt24.txt` carrying a real, reviewed,
  non-Kettle-bug reason).
- **Max feedback latency:** Several minutes (a real Gradle test task run) — not sub-second, inherent to this
  phase's nature (a real compiler-plugin test suite, not a docs edit).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 109-01-01 | 01 | 1 | KTMATRIX-01 | config | `grep -cxF 'kettleKotlinLine24Version=2.4.21' gradle.properties && grep -cF 'kctfork-core-kt24' gradle/libs.versions.toml && test -f kettle-compiler-plugin/kotlin-line-exclusions/kt24.txt` | ❌ W0 | ⬜ pending |
| 109-01-02 | 01 | 1 | KTMATRIX-01 | config + compile | `./gradlew :kettle-compiler-plugin:testKt24 --dry-run` (task exists, config-cache clean) + `dependencies --configuration testKt24RuntimeClasspath` (2.4.21, also with `-PkotlinVersion=2.4.20`) + `compileTestKt24Kotlin` (background, polled) | ❌ W0 | ⬜ pending |
| 109-01-03 | 01 | 1 | KTMATRIX-01 | integration | `./gradlew :kettle-compiler-plugin:testKt24 --rerun` (background, polled; verdict from JUnit XML under build/test-results/testKt24) | ✅ (after wiring) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `gradle.properties` — add `kettleKotlinLine24Version=2.4.21`
- [ ] `gradle/libs.versions.toml` — add `kctfork-core-kt24` catalog alias pinned to `0.14.0`
- [ ] `kettle-compiler-plugin/kotlin-line-exclusions/kt24.txt` — create, header-only, zero entries (must exist
  before `build.gradle.kts` references it — hard Gradle configuration-time prerequisite)
- [ ] `kettle-compiler-plugin/build.gradle.kts` — add `mainKt24`/`testKt24` source sets, `resolutionStrategy`
  branch (2.4.20→2.4.21 override), `kctforkFixtureKt24` detached probe, and the `testKt24` task registration
  with BOTH per-compilation opt-ins (`CompilerConfiguration.Internals` and `UnsafeDuringIrConstructionAPI`) —
  mirroring the default `test` compilation's opt-in set, NOT `testKt19`/`testKt20`'s narrower one (the 2.4.x
  line genuinely carries both markers, confirmed by direct jar inspection)

---

## Manual-Only Verifications

All phase behaviors have automated verification (a real Gradle test task run, grep-checked config wiring).

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (4 wiring items listed above)
- [x] No watch-mode flags
- [x] Feedback latency documented as several minutes (real build), not sub-second — inherent to phase nature
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-03
