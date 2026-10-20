---
phase: 94
slug: shared-test-infra-resolution-derived-stdlib-self-consistency
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-10-20
---

# Phase 94 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`org.junit.jupiter`) via Gradle, with Scala 3 compiled consumer-proof sources (`ScalaCompile`) |
| **Config file** | No dedicated JUnit config file; wired via each module's own `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`) |
| **Quick run command** | `./gradlew :kettle-testkit:test --tests "*ConsumerJarOracle*"` (TESTINFRA-01) / `./gradlew :kettle-runtime:test --tests "*ArrayDeque*"` (STDLIB-01) |
| **Full suite command** | `./gradlew :kettle-testkit:test --rerun` and `./gradlew :kettle-runtime:test --rerun` (both modules touched) |
| **Estimated runtime** | ~5-10 minutes (both modules, with `--rerun-tasks` on `:kettle-runtime:deriveStdlibJar` to avoid stale-cache false negatives) |

---

## Sampling Rate

- **After every task commit:** Run the quick run command for whichever requirement that task's own commit touches
- **After every plan wave:** Run both full suite commands above, with `--rerun-tasks` on `:kettle-runtime:deriveStdlibJar` specifically (stale-cache hazard, see Pitfall 3 in 94-RESEARCH.md) and `~/.kettle/consumer-cache` cleared
- **Before `/gsd:verify-work`:** Both full suites green, PLUS a fresh (`--rerun-tasks`) re-derivation of the whole stdlib jar with zero new `IncompatibleClassChangeError`-shaped entries in `kettle-runtime/build/kettle-derived/derivation-report.txt`
- **Max feedback latency:** ~600 seconds (10 minutes) — both modules' full suites

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 94-01-01 | 01 | 1 | TESTINFRA-01 | unit/integration | `./gradlew :kettle-testkit:test --tests "*ConsumerJarOracleKotlinStdlibJarTest*"` | ❌ W0 | ⬜ pending |
| 94-01-02 | 01 | 1 | STDLIB-01 | integration (real re-derivation + real JVM execution) | `./gradlew :kettle-runtime:test --tests "*ArrayDeque*"` (or planner's chosen class name) | ❌ W0 | ⬜ pending |
| 94-01-03 | 01 | 1 | TESTINFRA-01 (SC3) | regression | `./gradlew :kettle-testkit:test --tests "*KoinCoreRealLibraryConsumerProofTest*" --rerun` | ✅ exists today | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*(Exact task IDs/plan numbers above are provisional — the planner assigns real ones; this map's requirement/command/file-exists columns are the binding contract.)*

---

## Wave 0 Requirements

- [ ] A new regression test file asserting `ConsumerJarOracle.kotlinStdlibJar`'s returned path's sha256 matches the real Gradle-resolved `kotlin-stdlib` artifact's sha256, run from inside `kettle-testkit`'s own test JVM (satisfies ROADMAP SC1) — covers TESTINFRA-01
- [ ] A new regression test (location per planner's choice — `kettle-runtime` vs `kettle-testkit`, see 94-RESEARCH.md Open Question 2) deriving the real stdlib jar fresh and executing a real JVM call path through `ArrayDeque`'s `AbstractMutableList`-typed supertype (`size`, add/remove) (satisfies ROADMAP SC2) — covers STDLIB-01
- [ ] No new test framework/config needed — both modules already have working JUnit 5 + Gradle test wiring

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 600s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
