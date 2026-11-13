---
phase: 21
slug: data-enum-sealed-derived-jar-assembly
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-05
---

# Phase 21 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`libs.junit.jupiter`), consistent across every Kettle module |
| **Config file** | each module's own `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`) — no central config |
| **Quick run command** | `./gradlew :kettle-metadata-frontend:test --tests "*<NewTestClass>*"` (single module, single class) |
| **Full suite command** | `./gradlew build --continue -PscalaTestVersion=3.3.8` then `-PscalaTestVersion=3.8.4` (both legs, strictly sequential) |
| **Estimated runtime** | ~9 min per leg for the full gate; ~60-90s for module-scoped quick runs |

---

## Sampling Rate

- **After every task commit:** the single-class `--tests "*<Class>*"` quick-run command for
  whatever test class that task's own acceptance criteria name.
- **After every plan wave:** the full both-legs `./gradlew build --continue` gate, strictly
  sequential; `git status --porcelain` on `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`
  `src/main` confirmed empty.
- **Phase gate (closing plan):** full suite green on both legs; DJAR-03's checksum/determinism
  assertions; both showcases rebuilt.
- **Max feedback latency:** ~90 seconds (quick run).

---

## Per-Task Verification Map

*Task IDs are provisional — planner assigns final IDs.*

| Req ID | Behaviour | Test Type | Automated Command | File Exists | Status |
|---|---|---|---|---|---|
| DJAR-01 | Real `kettle-consumer` assembler produces a loadable derived jar from a plain jar, both legs | integration (rung-3) | `./gradlew :kettle-consumer:test --tests "*ConsumerAssemblerProofTest*" -PscalaTestVersion={3.3.8,3.8.4}` | ❌ W0 | ⬜ pending |
| DJAR-02 | `runtimeBacking.skipped` empty for data class/enum/sealed constructs, real JVM execution | integration (rung-3) | same test class, additional assertions | ❌ W0 | ⬜ pending |
| DJAR-03 | Derived jar byte-identical for byte-identical inputs; original jar byte-unchanged after generation | unit/structural | `./gradlew :kettle-consumer:test --tests "*DeterministicAssemblyTest*"` | ❌ W0 | ⬜ pending |
| CPARITY-02 | `apply`/`unapply`/`copy` (data class), `values`/`fromOrdinal` (enum) execute via real Scala 3 consumer, both legs | integration (rung-3) | `./gradlew :kettle-testkit:test --tests "*DataEnumSealedProofTest*" -PscalaTestVersion={3.3.8,3.8.4}` | ❌ W0 | ⬜ pending |
| CPARITY-03 | Exhaustive `match` at every level of a multi-file nested sealed hierarchy; missing-subclass negative control refuses-to-seal | integration (rung-3) + unit | same test class + `./gradlew :kettle-metadata-frontend:test --tests "*SealedRefusalTest*"` | ❌ W0 | ⬜ pending |
| regression | 0 `src/main` changes to `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` | full gate + `git status --porcelain` | `./gradlew build --continue` both legs | ✅ existing suites | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-consumer/` module (build.gradle.kts, settings.gradle.kts registration, `src/main`
  package) — does not exist yet; promotes the throwaway `DerivedJarAssembler`.
- [ ] A new `kettle-testkit` fixture source set (parallel to `coreFixture`) for the data
  class/enum/sealed fixtures.
- [ ] A `MemberKind.SYNTHESIZED` probe test (Open Question 1) — must run BEFORE committing to the
  synthesized-member filter's final shape.
- [ ] The negative-control fixture variant (one sealed subclass's `.class` entry deliberately
  missing) — a small jar-assembly test helper, not a new production mechanism.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit + rung-3 acceptance + negative controls).*

---

## Validation Sign-Off

- [x] All tasks have an `<automated>` verify command or a Wave 0 dependency — confirmed by
  `gsd-plan-checker` across all 6 plans (21-01 through 21-06).
- [x] Sampling continuity: no 3 consecutive tasks without automated verify — confirmed.
- [x] Wave 0 covers all MISSING references — confirmed, no `MISSING` sentinel used.
- [x] No watch-mode flags — confirmed.
- [x] Feedback latency < 90s (quick run) — module-scoped `--tests` runs stay in this range.
- [x] `nyquist_compliant: true` set in frontmatter.

**Approval:** approved 2026-09-05 (post-plan-checker pass; 0 blockers, 1 non-blocking doc-hygiene
note fixed in-place here)
