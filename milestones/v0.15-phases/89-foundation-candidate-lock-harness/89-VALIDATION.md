---
phase: 89
slug: foundation-candidate-lock-harness
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-18
---

# Phase 89 — Validation Strategy

> **Superseded by measurement (2026-10-18, at planning):** this file says `kotlinx-coroutines-core-jvm:1.11.0` is
> "already in `kettle-testkit/build.gradle.kts`". It is not. `kettle-testkit` has no coroutines probe, and the only
> repo pin is `gradle/libs.versions.toml` `kotlinxCoroutinesCore = "1.8.0"` (used by `kettle-coroutines-runtime`).
> Plan 89-01 adds a new `kotlinxCoroutinesCoreProbe` pinned to `1.11.0` (current Central release). Phase 92 owns
> reconciling the two pins. The plan objectives, not this file, are what executors follow.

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
- **After every plan wave:** wave 1 = plan 89-01 (build script + spike), wave 2 = plan 89-02 (template + closing); 89-02 reads 89-01's evidence file.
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
| 89-01-01 | 01 | 1 | COMMUNITY-01 | integration (Gradle resolution) | `./gradlew :kettle-testkit:dependencies --configuration koinCoreProbe` (and `kotlinxCoroutinesCoreProbe`) | ❌ W0 (probes added by this task) | ✅ green |
| 89-01-02 | 01 | 1 | COMMUNITY-01 | integration (10-probe resolution spike + scoped module test run) | init-script `printProbeFiles` task + `./gradlew :kettle-testkit:test --rerun`; grep 89-RESOLUTION-EVIDENCE.md for the 10 headline jar names | ❌ W0 (evidence file created by this task) | ✅ green |
| 89-02-01 | 02 | 2 | COMMUNITY-02 | documentation / inspection | grep 89-ACCEPTANCE-TEMPLATE.md for its 11 headings, 10 coordinates, Koin/Exposed decisions | ❌ W0 (template created by this task) | ✅ green |
| 89-02-02 | 02 | 2 | COMMUNITY-02 | documentation / inspection | `grep -nF` against `.github/workflows/ci.yml` (concurrency group, stagger, combined invocation) and ROADMAP.md (override + 3 scope notes); `CITE-429`/`CITE-OVERRIDE` lines | ✅ (both mechanisms exist at HEAD) | ✅ green |
| 89-02-03 | 02 | 2 | COMMUNITY-01, COMMUNITY-02 | bookkeeping | grep REQUIREMENTS.md traceability rows, ROADMAP progress row, VALIDATION frontmatter | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `kettle-testkit/build.gradle.kts` — add a `<lib>Probe` Gradle Configuration + dependency declaration
  + `CommandLineArgumentProvider` wiring for each of the 10 locked candidates (stubs for COMMUNITY-01),
  following the exact pattern the existing 7 probes (e.g. `atomicfuProbe`) already establish.
- [x] A phase-owned, citable acceptance-template artifact (e.g.
  `.planning/phases/89-foundation-candidate-lock-harness/89-ACCEPTANCE-TEMPLATE.md` or equivalent) — stubs
  for COMMUNITY-02, since the template currently only lives at the milestone-research level
  (`.planning/research/FEATURES.md`) and Phases 90-92 need a phase-owned document to cite directly.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|--------------------|
| Confirming the 429 mitigation and Rule-1/Rule-3 override are still textually present and unmodified | COMMUNITY-02 | Documentation-presence check, not executable behavior | `grep` for the override sentence in `ROADMAP.md`'s v0.15 overview and the concurrency-group/stagger block in `.github/workflows/ci.yml`; confirm both still read as expected before closing this phase |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (the 10 `*Probe` declarations, the phase-owned template artifact)
- [x] No watch-mode flags
- [x] Feedback latency < 15 min
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-18
