---
phase: 64
slug: coroutines-ground-truth-spike
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-09-29
---

# Phase 64 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | None — this is a pure ground-truth measurement phase (matching Phase 57's own precedent). Success criteria are evidence-file existence plus an explicit recorded verdict, not a runnable test suite. All four required measurements were already performed for real during research (real `javap` dumps, a real offline three-way Gradle/sbt/Mill resolution proof, a real JVM-executed `Job`-cancellation round-trip) and committed as evidence files, not merely planned. |
| **Config file** | N/A — no build-file/test-runner config is touched. Production code (`kettle-runtime`, `kettle-mapper`, etc.) is explicitly untouched this phase. |
| **Quick run command** | N/A |
| **Full suite command** | N/A — this phase's own "verification" is re-reading the committed evidence files under `.planning/phases/64-coroutines-ground-truth-spike/evidence/` and confirming each of the four `DECISION`-style conclusions is present and internally consistent, not re-running a build. |
| **Estimated runtime** | Minutes (evidence read-back + closing bookkeeping only) |

---

## Sampling Rate

- **After every task commit:** re-read the relevant evidence file(s) this task's own closing prose cites, confirm the quoted conclusion is verbatim/faithful to what's on disk.
- **After every plan wave:** N/A — single-wave, closing-only phase.
- **Before `/gsd:verify-work`:** confirm `64-RESEARCH.md`'s own GO/NO-GO verdict section is carried forward faithfully into whatever closing artifact this phase's plan produces, and that REQUIREMENTS.md/ROADMAP.md/STATE.md bookkeeping accurately reflects a ground-truth-spike phase (no shipped code, evidence + verdict only) rather than implying a shipped feature.
- **Max feedback latency:** N/A (no test loop)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 64-01-0X | TBD | 1 | COROUTINES-01 (suspend-lambda ABI shape) | evidence read-back | `grep -c "^DECISION" evidence/64-01-suspend-lambda-abi-javap.txt` | ✅ exists (`a3121122`) | ✅ green |
| 64-01-0X | TBD | 1 | COROUTINES-01 (cross-build-tool resolution) | evidence read-back | `grep -c "^DECISION" evidence/64-02-cross-build-tool-resolution.txt` | ✅ exists (`a3121122`) | ✅ green |
| 64-01-0X | TBD | 1 | COROUTINES-01 (Job-cancellation round-trip) | evidence read-back | `grep -c "^DECISION" evidence/64-03-job-cancellation-proof.txt` | ✅ exists (`a3121122`) | ✅ green |
| 64-01-0X | TBD | 1 | COROUTINES-01 (GO/NO-GO verdict, feeds Phase 65+) | doc read-back | `grep -n "GO/NO-GO VERDICT" 64-RESEARCH.md` | ✅ exists (`a3121122`) | ✅ green |
| 64-01-0X | TBD | 1 | Closing bookkeeping (REQUIREMENTS/ROADMAP/STATE reflect a completed spike, not a shipped feature) | doc read-back | manual read of the three hand-edited files | ❌ not yet written | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] All four real measurements (ABI shape, cross-build-tool resolution, Job-cancellation, GO/NO-GO
      verdict) were already performed during research, not deferred to planning/execution — confirmed via
      `git show a3121122 --stat` (9 files, including 5 evidence files under `evidence/`) and the `DECISION`
      lines quoted in the research hand-back report.
- [ ] The planner must decide, and state plainly, what this phase's own plan(s) actually DO given there is
      no code to write: at minimum, a closing plan that (a) re-verifies the evidence is internally
      consistent and faithfully summarized, (b) writes a phase-closing artifact analogous to other phases'
      `*-GATE-EVIDENCE.md` (adapted for a no-code spike — no blanket gate applies since nothing was built),
      and (c) hand-edits REQUIREMENTS.md/ROADMAP.md/STATE.md to mark COROUTINES-01 satisfied and record the
      GO verdict for Phase 65+ to consume. Do not invent code-shipping tasks this phase's own ROADMAP
      success criteria never asked for.
- [ ] Framework install: none needed.

---

## Manual-Only Verifications

*None — every one of this phase's four real measurements already has committed, automated (real
javap/Gradle/sbt/Mill/JVM-executed) evidence on disk from the research pass; the only remaining work is
closing bookkeeping, which is itself verified by direct file read-back, not a manual judgment call.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify (evidence-file read-back) or Wave 0 dependencies
- [x] Sampling continuity: not applicable — single, tiny closing wave
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s (evidence read-back only)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-29
