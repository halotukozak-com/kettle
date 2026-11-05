---
phase: 122
slug: milestone-closure
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-05
---

# Phase 122 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `test` tasks per module (10 modules; no new framework/config) |
| **Config file** | each module's own `build.gradle.kts`; unchanged by this phase |
| **Quick run command** | not expected to be needed — this phase adds no new test classes |
| **Full suite command** | `./gradlew :MODULE:test --rerun --continue --console=plain` per module, both worktrees |
| **Estimated runtime** | ~60-90 minutes for the full 10-module, two-worktree closing gate |

---

## Sampling Rate

- **After every task commit:** none expected — this phase's own commits are bookkeeping/evidence documents
  (`GATE-EVIDENCE.md`, `VALIDATION.md` sign-off, REQUIREMENTS/ROADMAP/STATE confirmation), not code.
- **Phase gate:** one whole-milestone two-detached-worktree before/after run across all 10 modules
  (`kettle-util`, `kettle-model`, `kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`,
  `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend`, `kettle-consumer-support`,
  `kettle-gradle-plugin`), `MILESTONE_BASE=e0f497b9` vs `MILESTONE_HEAD` (current HEAD at plan start).
  Expected case-list diff: byte-identical except the one disclosed Phase 120 exception
  (`JvmErasureTest`'s pure addition in `kettle-model`, 137→138) plus the ordinary net +25 new-coverage test
  additions already itemized module-by-module in `122-RESEARCH.md`'s case-count table — not unexpected
  exceptions, since they were each already disclosed and gated by their own phase.
- **Max feedback latency:** not applicable — this phase's "test" is the whole-milestone gate itself, run once
  at the end, per `122-RESEARCH.md`'s "Is Phase 122 Pure Verification?" section.

---

## Per-Task Verification Map

This phase owns no requirement IDs of its own (per ROADMAP: "this phase validates all 19 v1 requirements
together, it owns no requirement ID of its own"). Its single closing task's own acceptance criteria ARE the
verification map: the whole-milestone before/after gate, the `src/main` scope guard (with `f06e4903` named
and excluded as a disclosed foreign commit, not a v2.10 phase commit), the `emitter/{classfile,asm}` guard,
and the REQUIREMENTS.md/ROADMAP.md/STATE.md final-state confirmation.

*Status: ⬜ pending*

---

## Wave 0 Requirements

None. This phase adds zero new tests and zero new production code — it is a pure whole-milestone
verification/bookkeeping phase, mirroring Phase 121's own "None — existing infrastructure covers all phase
requirements" framing. Existing infrastructure (10 modules' own already-committed, already-gated JUnit
suites) fully covers what Phase 122 needs to re-measure.

---

## Manual-Only Verifications

All phase behaviors have automated verification (the before/after gate itself).

---

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify (phase has one closing task)
- [x] Wave 0 covers all MISSING references (none needed — no new behavior exists to test)
- [x] No watch-mode flags
- [x] Feedback latency not applicable (single end-of-phase gate, per research)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-05
