---
phase: 131
slug: foundation-candidate-lock-harness
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-07
---

# Phase 131 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

Phase 131 is foundation/documentation work (coordinate verification, template lock, override authorship), not
code-under-test. Its only executable check is the Gradle resolution spike plus one filtered `tasks.test` run
proving the new probe wiring; the per-library smoke tests belong to Phases 132/133.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (JUnit Jupiter), via `kettle-testkit`'s existing `tasks.test { useJUnitPlatform() }` |
| **Config file** | `kettle-testkit/build.gradle.kts` (task-level config only, no separate JUnit config file) |
| **Quick run command** | `./gradlew :kettle-testkit:dependencies --configuration <name>Probe --console=plain` (per-probe resolution) |
| **Full suite command** | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.KotlinxCollectionsImmutableRealLibraryConsumerProofTest' --rerun --info` in a clean detached worktree of the build-script commit (module-scoped wiring check; the full repo blanket gate is reserved for Phase 134) |
| **Estimated runtime** | ~30-90 s per resolution spike; ~3-6 min for the filtered worktree test run (cold buildSrc) |

Single Scala leg only (`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0`). Never add
`-PscalaTestVersion=3.3.8`.

Why a worktree and not the live tree: the live tree carries a concurrent session's uncommitted WIP inside
`kettle-testkit/src` (e.g. `ScalaOracle.kt`, `ScalaVersions.kt`, `consumer/DerivedJarAssembler.kt`), so a
live-tree test result would measure foreign state, not this phase's build-script change.

---

## Sampling Rate

- **After every task commit:** Task 131-01-01: `./gradlew :kettle-testkit:dependencies --configuration <name>` for
  the new probes. Tasks 131-01-02 and all of 131-02: the task's own `grep -F` acceptance checks.
- **After every plan wave:** wave 1 = plan 131-01 (build script + spike + evidence); wave 2 = plan 131-02
  (template, override authorship, closing). 131-02 reads 131-01's evidence file.
- **Before `/gsd:verify-work`:** the filtered clean-worktree test run (131-01-02 Step E) is green and
  configuration-cache clean, and all 9 new `-Dkettle.*.files` properties appear on the test JVM command line.
- **Max feedback latency:** ~6 minutes.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 131-01-01 | 01 | 1 | COMMUNITY2-01 | integration (Gradle resolution) | `./gradlew :kettle-testkit:dependencies --configuration <ktorServerCoreProbe/mockkProbe/cliktProbe/sqldelightRuntimeProbe> --console=plain`, per probe `grep -cF -- '<artifact:version>'` ≥ 1 and a separate `grep -E '^BUILD (SUCCESSFUL\|FAILED)'`; `grep -cF 'resolvableProbe("' kettle-testkit/build.gradle.kts` = 31 | ✅ (probes added, commit `79b96e15`) | ✅ green |
| 131-01-02 | 01 | 1 | COMMUNITY2-01 | integration (9-probe resolution spike + filtered clean-worktree test run) | init-script `printProbeFiles` + `./gradlew :kettle-testkit:test --tests '...KotlinxCollectionsImmutableRealLibraryConsumerProofTest' --rerun --info` (worktree); `grep -E '^PHASE131-RESOLUTION: (PASS\|PARTIAL)'` + 9 headline `FILE` greps, each scoped to its own `PROBE <name>` block (`sed -n '/^PROBE <name>$/,/^PROBE /p'`), on 131-RESOLUTION-EVIDENCE.md; bookkeeping untouched since the plan-01 base (guarded: base SHA read from `/private/tmp/claude-501/kettle-131/131-01-base.sha`, non-empty and `git cat-file -e` valid, then `git diff --stat` of REQUIREMENTS/ROADMAP/STATE prints `BOOKKEEPING_DIFF_LINES=0`; `BASE_SHA_MISSING` = fail; `- [ ] **COMMUNITY2-01**` still present) | ✅ (evidence file, commit `9292c3a2`; PASS verdict, 1 disclosed cliktProbe filename anomaly) | ✅ green |
| 131-02-01 | 02 | 2 | COMMUNITY2-01 | documentation / inspection | `grep -qF` loop over the 11 headings and 9 coordinates of 131-ACCEPTANCE-TEMPLATE.md; whitespace-normalized (`tr '\n' ' ' \| tr -s ' ' \| grep -oF`) verbatim spot checks; section-1-scoped (`sed -n '/^## 1\. Locked candidate list/,/^## 2\. .../p'`) numbered-row count `grep -cE '^\| [1-8] \| '` = 8 and section-6-scoped taxonomy-row count = 4; no residual `FEATURES.md lines 264-277`; Scope-Decision-section-scoped `arrow-core-jvm-<measured version>` row grep | ✅ (template, commit `eabe8a81`) | ✅ green |
| 131-02-02 | 02 | 2 | COMMUNITY2-01 | documentation / inspection | whitespace-normalized `grep -oF 'explicitly OVERRIDDEN for Phases 132, 133, and 134'` = 1 in template and ROADMAP.md; `grep -F 'CITE-429: CONFIRMED at '`; `git diff --quiet HEAD -- .github/workflows/ci.yml` | ✅ ci.yml mitigation exists at HEAD; ✅ override paragraph authored, commit `d94a6aa4` | ✅ green |
| 131-02-03 | 02 | 2 | COMMUNITY2-01 | bookkeeping | `grep -E '^\| COMMUNITY2-01 \| 131 \| (Complete\|Partial) \|'` REQUIREMENTS.md; `grep -E '^\| 131\. Foundation, Candidate Lock & Harness \| 2/2 \|'` ROADMAP.md; `nyquist_compliant: true` here; `PHASE 131 COMPLETE` under STATE.md `## Current Position` (research paragraph gone, `Previously:` count ≤ baseline); first STATE.md `status:` line names Phase 131 complete; closing-commit scope check `[ "$(git show --stat --format= HEAD \| grep -cE 'src/\|...')" = 0 ] && echo SCOPE_OK` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `kettle-testkit/build.gradle.kts` — 9 new `*Probe` Configurations via the one-line `resolvableProbe(...)`
  helper (8 candidates + `ktorServerTestHostProbe`), exact pins, `tasks.test` wiring (plan 131-01 Task 1).
- [x] `.planning/phases/131-foundation-candidate-lock-harness/131-RESOLUTION-EVIDENCE.md` — measured manifest (plan 131-01 Task 2).
- [x] `.planning/phases/131-foundation-candidate-lock-harness/131-ACCEPTANCE-TEMPLATE.md` — phase-owned,
  citable template for Phases 132-134 (plan 131-02 Task 1).
- [x] A fresh v0.21 Rule-1/Rule-3 override paragraph in ROADMAP.md's v0.21 overview and the template (plan 131-02 Task 2).

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| The override paragraph reads correctly in context (overview placement, names Phases 132-134, excludes Threads B/C) | COMMUNITY2-01 | Prose placement and meaning, beyond what a phrase grep proves | Read ROADMAP.md lines 40-60 after plan 131-02 Task 2; confirm the paragraph sits between the overview and `## Milestones` |
| MockK/Kotest stretch-candidate disclosure quotes the real archived v0.15 row | COMMUNITY2-01 | Quote fidelity against an archived document | `grep -nF 'Tier-2/3' .planning/milestones/v0.15-REQUIREMENTS.md` and compare with the template's section 1 note (d) |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 6 min
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-07
