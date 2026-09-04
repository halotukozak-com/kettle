---
phase: 1
slug: foundation-test-harness
status: planned
nyquist_compliant: true
wave_0_complete: false
created: 2026-08-01
---

# Phase 1 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property               | Value                                                                                             |
|------------------------|---------------------------------------------------------------------------------------------------|
| **Framework**          | JUnit 5 (Jupiter) 5.14.4, run via Gradle's built-in JUnit Platform support (`useJUnitPlatform()`) |
| **Config file**        | none yet — Wave 0 creates `build.gradle.kts` per module with `tasks.test { useJUnitPlatform() }`  |
| **Quick run command**  | `./gradlew :kettle-testkit:test --tests "*RoundTripTest*"`                                        |
| **Full suite command** | `./gradlew build --continue`                                                                      |
| **Estimated runtime**  | ~60-120 seconds (includes in-process `dotc` Driver invocation for round-trip tests)               |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew :kettle-testkit:test` (fast leg, uses local default/latest Scala 3
  version)
- **After every plan wave:** Run `./gradlew build --continue` (full suite, all modules)
- **Before `/gsd:verify-work`:** Full suite must be green on **both** matrix legs — LTS floor (3.3.8) and latest
  (3.8.4) — via `-PscalaTestVersion=3.3.8` and `-PscalaTestVersion=3.8.4`, or CI matrix results
- **Max feedback latency:** 120 seconds

---

## Per-Task Verification Map

| Task ID  | Plan | Wave | Requirement | Test Type                        | Automated Command                                                                             | File Exists | Status     |
|----------|------|------|-------------|----------------------------------|-----------------------------------------------------------------------------------------------|-------------|------------|
| 01-01-01 | 01   | 1    | INFRA-04    | structural/build-graph           | `./gradlew projects` (assert 6 `kettle-*` subprojects)                                        | ❌ W0       | ⬜ pending |
| 01-01-02 | 01   | 1    | INFRA-04    | build                            | `./gradlew build --continue`                                                                  | ❌ W0       | ⬜ pending |
| 01-01-03 | 01   | 1    | INFRA-04    | structural/build-graph           | `./gradlew :kettle-model:check` (runs `checkModelPurity`)                                     | ❌ W0       | ⬜ pending |
| 01-02-01 | 02   | 2    | INFRA-03    | build-graph                      | `./gradlew :kettle-testkit:dependencies --configuration scalaOracle -PscalaTestVersion=3.3.8` | ❌ W0       | ⬜ pending |
| 01-02-02 | 02   | 2    | INFRA-03    | compile                          | `./gradlew :kettle-testkit:compileKotlin`                                                     | ❌ W0       | ⬜ pending |
| 01-02-03 | 02   | 2    | INFRA-03    | integration                      | `./gradlew :kettle-testkit:test --tests "*ScalaOracleSmokeTest*"`                             | ❌ W0       | ⬜ pending |
| 01-03-01 | 03   | 3    | INFRA-02    | compile                          | `./gradlew :kettle-testkit:compileKotlin`                                                     | ❌ W0       | ⬜ pending |
| 01-03-02 | 03   | 3    | INFRA-02    | unit/integration                 | `./gradlew :kettle-testkit:test --tests "*TastyQueryReadBackTest*"`                           | ❌ W0       | ⬜ pending |
| 01-04-01 | 04   | 3    | INFRA-03    | compile                          | `./gradlew :kettle-testkit:compileTestKotlin`                                                 | ❌ W0       | ⬜ pending |
| 01-04-02 | 04   | 3    | INFRA-03    | integration                      | `./gradlew :kettle-testkit:test --tests "*RealCompilerRoundTripTest*"`                        | ❌ W0       | ⬜ pending |
| 01-05-01 | 05   | 4    | INFRA-01    | CI config + full suite both legs | `./gradlew build --continue -PscalaTestVersion=3.3.8` and `... -PscalaTestVersion=3.8.4`      | ❌ W0       | ⬜ pending |
| 01-05-02 | 05   | 4    | INFRA-01    | docs check                       | `grep -q 'PscalaTestVersion=3.3.8' README.md`                                                 | ❌ W0       | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `settings.gradle.kts`, root `build.gradle.kts`, `gradle/libs.versions.toml` — none exist yet (greenfield repo,
  confirmed via filesystem scan)
- [ ] Six module directories + their `build.gradle.kts` files (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`,
  `kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-testkit`)
- [ ] Gradle wrapper (`gradlew`, `gradle-wrapper.properties` pinned to 9.6.1) — needs generating
- [ ] `kettle-testkit` fixture helper wrapping `dotty.tools.dotc.Driver().process(...)` for in-process Scala 3
  compilation (no test infra exists yet)
- [ ] `.github/workflows/ci.yml` — no CI config exists yet

*This is a from-zero Wave 0 for the entire repo — no existing test infrastructure to build on, consistent with the
greenfield status recorded in STATE.md/01-CONTEXT.md.*

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-08-01 (gsd-plan-checker verification passed, no blockers)
