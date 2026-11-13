---
phase: 122
slug: milestone-closure
status: complete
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
and excluded as a disclosed foreign commit, not a v0.19 phase commit), the `emitter/{classfile,asm}` guard,
and the REQUIREMENTS.md/ROADMAP.md/STATE.md final-state confirmation.

**Status: ✅ confirmed** — `122-GATE-EVIDENCE.md` (written by plan 122-01) carries the real verdict: a fresh
two-detached-worktree before/after gate across all 10 whole-milestone modules (`MILESTONE_BASE` `e0f497b9` vs
`MILESTONE_HEAD` `ad1c57e0`, 136 commits) found exactly the 26 expected net-new passing test additions (1 named
Phase-120 behavior-change exception plus 25 ordinary coverage additions) with **zero unexpected exceptions**
anywhere, and every one of the 10 modules' base/head BUILD verdict agreed. The `src/main` scope guard resolved
to exactly 57 raw diff entries minus `f06e4903`'s own 37-file foreign footprint, leaving a 20-file canonical
remainder matching every phase's declared `files_modified` exactly, zero discrepancy. The `emitter/{classfile,asm}`
guard found exactly one commit in range, `f06e4903` — a concurrent peer session's ASM-wrapper migration, not a
v0.19 phase commit — named and quoted explicitly rather than silently excluded. See `122-GATE-EVIDENCE.md` for
the full per-module table and figures; this file does not repeat them.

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

## Milestone-Wide Confirmation

All 19 v1 requirements (`REFACTOR-01..08`, `DEDUP-01..05`, `HELPER-01..03`, `COMMENT-01..03`) are re-confirmed
`[x]` Complete with correct phase mapping in `REQUIREMENTS.md`:
- `grep -cE '^- \[x\] \*\*(REFACTOR|DEDUP|HELPER|COMMENT)-[0-9]+\*\*' .planning/REQUIREMENTS.md` → `19`
- `grep -cE '^\| (REFACTOR|DEDUP|HELPER|COMMENT)-[0-9]+ \| Phase 1[0-9]+ \| Complete \|' .planning/REQUIREMENTS.md` → `19`

Zero orphaned or unmapped requirements remain. Two premise corrections carried into `ROADMAP.md`'s Phase 122
SC1/SC2 at planning time were re-confirmed by the real gate rather than merely re-asserted: the whole-milestone
gate module set is correctly 10 modules, not 9 (`kettle-util` re-added since its own `src/main` addition,
`FreshNames.kt`, was dropped from later phases' incremental gates once independently verified safe), and the
`f06e4903` concurrent-peer-session ASM-wrapper-migration commit is correctly disclosed and excluded as a
foreign, non-v0.19-phase commit rather than hidden or silently relied upon via an earlier phase's own narrower
`PHASE_HEAD` boundary.

---

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify (phase has one closing task)
- [x] Wave 0 covers all MISSING references (none needed — no new behavior exists to test)
- [x] No watch-mode flags
- [x] Feedback latency not applicable (single end-of-phase gate, per research)
- [x] `nyquist_compliant: true` set in frontmatter
- [x] Whole-milestone gate evidence (122-GATE-EVIDENCE.md) reviewed and matches this file's claims

**Approval:** approved 2026-11-05
