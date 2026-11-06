---
phase: 130
slug: milestone-closure-scope-guard-validation
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-06
---

# Phase 130 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5, via Gradle `test` task, per module (12 modules + `buildSrc`'s own FROM-CACHE proof; no new framework/config needed) |
| **Config file** | Each module's own `build.gradle.kts` (unchanged by this phase) |
| **Quick run command** | Not expected to be needed — no new test classes |
| **Full suite command** | `./gradlew :MODULE:test --rerun --continue --no-build-cache --console=plain` per module, both worktrees, sequential |
| **Estimated runtime** | 110-160 minutes wall-clock for the full 12-module two-worktree sweep |

---

## Sampling Rate

- **Per task commit:** none expected — this phase's own commits are bookkeeping/evidence documents, not code.
- **Phase gate:** one whole-milestone, two-detached-worktree, 12-module sequential before/after run, `MILESTONE_BASE=388d2b84` vs `MILESTONE_HEAD` (re-verify fresh at execution time). Expected: zero unexpected exceptions, 59 disclosed net-new pure-coverage additions, each foreign-commit episode independently re-confirmed.
- **Before `/gsd:verify-work` / phase close:** full suite must be green across all 12 modules + buildSrc, with any pre-existing failure re-confirmed to reproduce on `MILESTONE_BASE` itself.

---

## Per-Task Verification Map

Not applicable in the usual per-requirement-ID sense — Phase 130 owns no requirement IDs. Its "test" is the whole-milestone before/after case-list diff itself, which **is** the verification artifact (`GATE-EVIDENCE.md`), per Phase 122's own precedent (v2.10's closing phase).

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 130-01-01 | 01 | 1 | (none — scope guard) | gate | per-commit `git show --stat` classification across `388d2b84..HEAD` | ✅ | ⬜ pending |
| 130-01-02 | 01 | 1 | (none — full gate) | gate | two-worktree before/after, 12 modules + buildSrc | ✅ | ⬜ pending |
| 130-02-01 | 02 | 2 | (none — closure bookkeeping) | doc | REQUIREMENTS/ROADMAP/STATE hand-edit + grep re-confirmation | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

None — existing infrastructure (12 modules' own already-committed, already-gated JUnit suites) fully covers what Phase 130 needs to re-measure. No new test file, fixture, or framework install required.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|--------------------|
| Whole-milestone scope guard (zero behavior-affecting `src/main` changes beyond declared refactors) | SC1 | Structural/provenance property across 128+ commits — no JUnit test checks commit provenance | Per-commit `git show --stat` classification (not filename-set subtraction, per research's methodology correction), cross-checked against each phase's own declared `files_modified` |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (none missing)
- [x] No watch-mode flags
- [x] Feedback latency < 60s (per-task); full gate is the authoritative, non-sampled check
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-06
