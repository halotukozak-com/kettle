---
phase: 89
slug: foundation-candidate-lock-harness
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-10-18
---

# Phase 89 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (JUnit Jupiter), via `kettle-testkit`'s existing `tasks.test { useJUnitPlatform() }` |
| **Config file** | `kettle-testkit/build.gradle.kts` (no separate JUnit config file; task-level config only) |
| **Quick run command** | `./gradlew :kettle-testkit:dependencies --configuration <lib>Probe` (per-candidate resolution spike) |
| **Full suite command** | `./gradlew :kettle-testkit:test --rerun` (module-scoped — NOT the full repo blanket gate, which is reserved for Phase 93's own close) |
| **Estimated runtime** | ~1-3 min per resolution spike; ~10-15 min for the module-scoped `:kettle-testkit:test` run |

Single Scala leg only (`kettleScalaLtsVersion`/`kettleScalaLatestVersion` both `3.9.0` since commit
`8c34f2c8`) — never add a `-PscalaTestVersion=3.3.8` invocation to any command this phase or Phases 90-92
write.

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-testkit:dependencies --configuration <lib>Probe` for
  whichever candidate(s) got a new probe declaration that task.
- **After every plan wave:** N/A — Phase 89 has no internal wave structure (single foundation phase).
- **Before `/gsd:verify-work`:** A scoped `./gradlew :kettle-testkit:test --rerun` confirming the new probe
  declarations resolve and do not break the 7 already-existing real-library probes.
- **Max feedback latency:** ~15 minutes (the module-scoped test run).

This phase deliberately does NOT run the full repo blanket gate — PITFALLS.md's own "Technical Debt
Patterns" table explicitly warns against running it after every library/probe; Phase 93 owns the one
reserved full gate for this milestone.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 89-01-01 | 01 | 1 | COMMUNITY-01 | integration (Gradle resolution spike) | `./gradlew :kettle-testkit:dependencies --configuration <lib>Probe` per candidate | ❌ W0 | ⬜ pending |
| 89-01-02 | 01 | 1 | COMMUNITY-02 | documentation / inspection | `grep` against `ROADMAP.md` (override text), `.github/workflows/ci.yml` (429 mitigation), and the phase's own locked-template artifact | ✅ (override/mitigation already exist; template artifact is this phase's own deliverable) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-testkit/build.gradle.kts` — add a `<lib>Probe` Gradle Configuration + dependency declaration
  + `CommandLineArgumentProvider` wiring for each of the 10 locked candidates (stubs for COMMUNITY-01),
  following the exact pattern the existing 7 probes (e.g. `atomicfuProbe`) already establish.
- [ ] A phase-owned, citable acceptance-template artifact (e.g.
  `.planning/phases/89-foundation-candidate-lock-harness/89-ACCEPTANCE-TEMPLATE.md` or equivalent) — stubs
  for COMMUNITY-02, since the template currently only lives at the milestone-research level
  (`.planning/research/FEATURES.md`) and Phases 90-92 need a phase-owned document to cite directly.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|--------------------|
| Confirming the 429 mitigation and Rule-1/Rule-3 override are still textually present and unmodified | COMMUNITY-02 | Documentation-presence check, not executable behavior | `grep` for the override sentence in `ROADMAP.md`'s v2.6 overview and the concurrency-group/stagger block in `.github/workflows/ci.yml`; confirm both still read as expected before closing this phase |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (the 10 `*Probe` declarations, the phase-owned template artifact)
- [ ] No watch-mode flags
- [ ] Feedback latency < 15 min
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
