---
phase: 77
slug: ci-gate-matrix-finalization-compatibility-docs
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-10-09
---

# Phase 77 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (JUnit Platform), via Gradle `useJUnitPlatform()` — already configured for `test`/`testKt19`/`testKt20` in `kettle-compiler-plugin/build.gradle.kts` |
| **Config file** | `kettle-compiler-plugin/build.gradle.kts` (task definitions), `.github/workflows/ci.yml` (CI wiring — this phase's own change target) |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:testKt19 -PscalaTestVersion=3.9.0` |
| **Full suite command** | `./gradlew build testKt19 testKt20 --continue -PscalaTestVersion=<leg>` per Scala leg |
| **Estimated runtime** | ~minutes (in-process kotlinc + kctfork per line) |

---

## Sampling Rate

- **Per task commit:** local `./gradlew :kettle-compiler-plugin:testKt19`/`testKt20` run (already green at Phase 76's closing HEAD; re-run after any CI YAML or doc change)
- **Per wave merge:** a real CI run of the modified `ci.yml` on a branch/PR — the only way to observe whether the new coordinate resolution triggers a 429 in practice
- **Phase gate:** at least one clean (or honestly-disclosed-partial) CI run on real GitHub Actions infrastructure before closing KGATE-01/02

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 77-0x-xx | TBD | 1+ | KGATE-01 | integration | `./gradlew build testKt19 testKt20 --continue -PscalaTestVersion=<leg>` per leg, then real CI run | ❌ W0 — CI YAML change is the deliverable | ⬜ pending |
| 77-0x-xx | TBD | 1+ | KGATE-01 (429 mitigation) | manual/operational | disclose via gate evidence, same convention as prior `*-GATE-EVIDENCE.md` | ❌ W0 — external-condition, by design | ⬜ pending |
| 77-0x-xx | TBD | 1+ | KGATE-02 | manual (design-time) | `gh api user` + DAG concurrency count in `ci.yml` | ❌ W0 — already measured once in research (peak ~1-2 jobs, quota 20) | ⬜ pending |
| 77-0x-xx | TBD | 1+ | KDOC-01 | manual (docs review) | `grep -c "currently maintained" docs/COMPATIBILITY.md` == 0 | ❌ W0 — doc file not yet in final form | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] No existing automated assertion that the compatibility doc avoids "currently maintained by JetBrains" framing — a grep-based doc-lint step is optional, left to planner's discretion
- [ ] No CI dry-run mechanism short of an actual push/PR — structural limitation, not a phase-specific gap; established mitigation is "merge and observe the next real run"

*No framework-install gap: JUnit 5 + Gradle Test tasks are already fully wired for `test`/`testKt19`/`testKt20` by Phase 76; this phase only adds CI invocation, not new test infrastructure.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Real GitHub Actions 429 behavior under the new CI step | KGATE-01 | External condition (Maven Central rate-limiting), not deterministically unit-testable | Merge the CI change, observe the next real run; document outcome in gate evidence |
| GitHub Actions concurrent-job quota sufficiency | KGATE-02 | Account-tier/billing fact, not a code-level test | `gh api user` to confirm account type; count concurrently-eligible jobs in the DAG |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers the doc-lint discretion item and acknowledges the CI dry-run structural limitation
- [ ] No watch-mode flags
- [ ] Feedback latency acceptable given real in-process-kotlinc test runtimes
- [ ] `nyquist_compliant: true` set in frontmatter once the planner's plans satisfy the above

**Approval:** pending
