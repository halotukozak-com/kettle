---
phase: 77
slug: ci-gate-matrix-finalization-compatibility-docs
status: complete
nyquist_compliant: true
wave_0_complete: true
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
| 77-01 T1 / 77-03 T2 / 77-04 T2 | 77-01, 77-03, 77-04 | 1, 2, 3 | KGATE-01 | integration | `./gradlew build :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --continue -PscalaTestVersion=<leg>` per leg (77-03 T2, local), real CI run decision + disclosure (77-04 T2) | ✅ W0 resolved — CI YAML change delivered in 77-01 T1 (`ccc2009a`), local-equivalent run + evidence in 77-03 T2 (`cf706a1a`), real-run disclosure in 77-04 T2 | ✅ green (local); real Actions run not yet observed (user chose option-a, disclosed) |
| 77-03 T2 / 77-04 T2 | 77-03, 77-04 | 2, 3 | KGATE-01 (429 mitigation) | manual/operational | disclose via gate evidence, same convention as prior `*-GATE-EVIDENCE.md` | ✅ delivered — `77-GATE-EVIDENCE.md` SC1 (mitigation-to-mechanism table), "429 observations", and "Real GitHub Actions run" sections | ✅ green (disclosed) |
| 77-01 T2 | 77-01 | 1 | KGATE-02 | manual (design-time) | `gh api user` + DAG concurrency count in `ci.yml` | ✅ delivered — `evidence/77-01-kgate02-concurrency.txt` (`KGATE02-VERDICT: SUFFICIENT`) | ✅ green |
| 77-02 T1 / 77-03 T1 | 77-02, 77-03 | 1, 2 | KDOC-01 | manual (docs review) | `grep -c "currently maintained" docs/COMPATIBILITY.md` == 0 | ✅ delivered — `docs/COMPATIBILITY.md` (77-02 T1, `f3a2ece2`) plus the CI drift guard proving it red on a planted violation (77-03 T1, `cdda0c32`) | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] No existing automated assertion that the compatibility doc avoids "currently maintained by JetBrains" framing — delivered: 77-03 T1's CI drift guard step ("Assert the compatibility table lists every tested version", `.github/workflows/ci.yml`, `cdda0c32`) greps for the forbidden phrase and fails the build if present, proven red on a planted violation and restored byte-identical
- [x] No CI dry-run mechanism short of an actual push/PR — acknowledged as structural, not a phase-specific gap; 77-04 Task 1 (checkpoint:decision) gave the user the choice to merge/push and observe a real run (option-b/c) or close on local evidence with the gap explicitly disclosed (option-a, chosen) — see `77-GATE-EVIDENCE.md`'s "Real GitHub Actions run" section

*No framework-install gap: JUnit 5 + Gradle Test tasks are already fully wired for `test`/`testKt19`/`testKt20` by Phase 76; this phase only adds CI invocation, not new test infrastructure.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Real GitHub Actions 429 behavior under the new CI step | KGATE-01 | External condition (Maven Central rate-limiting), not deterministically unit-testable | Merge the CI change, observe the next real run; document outcome in gate evidence |
| GitHub Actions concurrent-job quota sufficiency | KGATE-02 | Account-tier/billing fact, not a code-level test | `gh api user` to confirm account type; count concurrently-eligible jobs in the DAG |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies — every auto task across 77-01..77-04 carries an `<automated>` verify block (ci.yml dry-run proofs, concurrency measurement, drift-guard planted-failure proofs, gate-evidence grep checks, requirements/roadmap/state grep checks); Task 1 of 77-04 is `checkpoint:decision`, satisfied via Wave 0's CI-dry-run acknowledgement above
- [x] Sampling continuity: no 3 consecutive tasks without automated verify — confirmed across all four plans' task lists (77-01 T1/T2, 77-02 T1/T2, 77-03 T1/T2, 77-04 T2/T3 all carry `<automated>` blocks; only 77-04 T1, a decision checkpoint, lacks one, and it is immediately followed by T2's automated verify)
- [x] Wave 0 covers the doc-lint discretion item and acknowledges the CI dry-run structural limitation — both items above ticked, both delivered (drift guard) or explicitly resolved via user decision (dry-run gap, option-a)
- [x] No watch-mode flags — none used anywhere in this phase (all commands are one-shot `./gradlew ... --continue` or `gh`/`git` invocations)
- [x] Feedback latency acceptable given real in-process-kotlinc test runtimes — confirmed in practice: the combined `build + testKt19 + testKt20` local gate run (77-03 T2) completed in ~1h5m, within the phase's own expectation for a real in-process-kotlinc suite at this scale
- [x] Frontmatter's `nyquist_compliant` flag flipped to `true` once the planner's plans satisfy the above — set by 77-04 T2

**Approval:** Approved — Phase 77 gate verdict `PHASE77-GATE: PASS (disclosed: local CI-equivalent only, real Actions run not yet observed)`, all four plans (77-01..77-04) complete, all three requirements (KGATE-01, KGATE-02, KDOC-01) delivered per `77-GATE-EVIDENCE.md`.
