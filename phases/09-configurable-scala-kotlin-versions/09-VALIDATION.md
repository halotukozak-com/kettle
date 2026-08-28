---
phase: 09
slug: configurable-scala-kotlin-versions
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-08-28
---

# Phase 09 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 Jupiter `5.14.4` (`org.junit.jupiter:junit-jupiter`, JUnit Platform `1.14.4`), Gradle TestKit (`gradleTestKit()`) for functional/plugin-behavior tests |
| **Config file** | None dedicated — `tasks.test { useJUnitPlatform() }` per module `build.gradle.kts` |
| **Quick run command** | `./gradlew :kettle-gradle-plugin:test --tests "*VersionConfig*"` (or whichever class this phase's plans name) |
| **Full suite command** | `./gradlew build --continue -PscalaTestVersion=3.3.8` **and** `-PscalaTestVersion=3.8.4` (both matrix legs), extended with `-PkotlinVersion=<value>` once that property exists |
| **Estimated runtime** | ~6 minutes per leg (measured this session: both-leg full gate ≈ 6m15s + 6m8s) |

---

## Sampling Rate

- **After every task commit:** Targeted module test (`./gradlew :kettle-<module>:test`) plus a single-value
  dependency-resolution assertion for whichever property was just wired up.
- **After every plan wave:** `./gradlew build --continue -PscalaTestVersion=3.3.8` then `=3.8.4` (both legs) —
  the project's own established full-gate pattern.
- **Before `/gsd:verify-work`:** Full suite green on both Scala legs, `checkModelPurity` green.
- **Max feedback latency:** ~90 seconds (module-scoped test) for per-task; ~6 minutes for per-wave full gate.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|--------------------|-------------|--------|
| 09-01-01 | 01 | 1 | SC-1 (Scala version configurable) | integration | `./gradlew :kettle-testkit:dependencies --configuration scalaOracle -PscalaTestVersion=<X> \| grep -q 'scala3-compiler_3:<X>'` | ✅ pattern exists (`ci.yml` guard step) | ⬜ pending |
| 09-01-02 | 01 | 1 | SC-2 (Kotlin version configurable) | integration | `./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath -PkotlinVersion=<X> \| grep -q 'kotlin-compiler:<X>'` | ❌ W0 — new test needed | ⬜ pending |
| 09-02-01 | 02 | 2 | SC-3 (EXT-02 SIP-54 floor revisit) | unit/integration | `./gradlew :kettle-compiler-plugin:test --tests "*ExtensionAmbiguityAcceptanceTest*" -PscalaTestVersion=3.3.8` | ✅ `ExtensionAmbiguityAcceptanceTest` exists (Phase 6) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Task IDs above are placeholders using the phase's expected wave shape (Gradle property plumbing first, EXT-02
revisit second) — the actual planner-assigned task IDs supersede this table once plans exist; this table's
purpose is to pin the per-success-criterion test command, not the exact task numbering.*

---

## Wave 0 Requirements

- [ ] A dependency-resolution assertion test/CI step for the Kotlin-version property (SC-2) — no existing file
  covers this; likely lands as a new CI step (mirroring the existing "assert the requested Scala 3 version is
  actually resolved" guard) rather than a JUnit test, since it's fundamentally a Gradle-resolution-report check.
- [ ] If `pluginManagement`'s plugin-version override is added (per RESEARCH.md's finding that a Gradle
  `plugins{}` block cannot read `findProperty()` directly), a functional test proving the override actually
  takes effect end-to-end — extend `KettleGradlePluginFunctionalTest`'s existing `GradleRunner` fixture pattern,
  since plugin *version* resolution isn't observable from a unit test alone.
- [ ] No new production/application test infrastructure beyond the above — this phase's "logic" is entirely
  build configuration, so its tests are Gradle-resolution assertions and CI steps, not new unit-test scaffolding.

---

## Manual-Only Verifications

All phase behaviors have automated verification (Gradle dependency-resolution reports and existing/extended
JUnit tests) — this is pure build-tooling configuration with no user-facing behavior requiring manual review.

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (SC-2's resolution assertion; plugin-version functional test if added)
- [ ] No watch-mode flags
- [ ] Feedback latency < 90s (per-task), < 6min (per-wave)
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
