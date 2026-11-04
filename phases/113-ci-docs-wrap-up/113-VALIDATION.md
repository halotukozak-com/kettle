---
phase: 113
slug: ci-docs-wrap-up
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-11-04
---

# Phase 113 — Validation Strategy

> Planner note (2026-11-04): research found no new test infrastructure is needed; this file exists because
> `workflow.nyquist_validation` is on, and it maps each task's automated check. Two planning-time findings beyond
> the research: (a) CI's "no version literal outside gradle.properties" gate is already red on `452e0176`
> (offender: the comment above `kotlinMetadataJvm` in `gradle/libs.versions.toml` names the pinned
> `kettleKotlinVersion` value), and extending it to the four new literals also matches four comments in
> `kettle-compiler-plugin/build.gradle.kts`, so plan 01 rewords those comments; (b) the 1.9.25/2.0.21 rows of
> `docs/COMPATIBILITY.md` still say `514`/`528` run, while every fresh gate measures `579`/`593` run with two known
> failures each, so plan 02 corrects them from plan 01's fresh measurement. Consumer-side skew fixtures exist only for
> 1.9/2.0/2.1 and the current line, so the 2.2.21/2.3.21/2.4.21 rows' consumer-side cells must say not tested.

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 through Gradle `Test` tasks (`test`, `testKt19`..`testKt24`) for the no-regression gate; the CI workflow's own shell grep gates, extracted verbatim from `.github/workflows/ci.yml` and run locally, for the gate checks |
| **Config file** | `kettle-compiler-plugin/build.gradle.kts` (task wiring), `.github/workflows/ci.yml` (gates) |
| **Quick run command** | `bash <(gate_script "Assert the compatibility table lists every tested version")` (helper defined in 113-01/113-02 `<interfaces>`), seconds |
| **Full suite command** | `./gradlew :kettle-compiler-plugin:testAllKotlinLines --no-build-cache --continue --max-workers=2` in a detached worktree at HEAD (background + bounded poll) |
| **Estimated runtime** | Gates and dry runs: seconds. Seven-line gate: 40-80 minutes, run once (plan 01 Task 3) |

---

## Sampling Rate

- **After every task commit:** the task's grep/dry-run/gate-script checks (seconds).
- **After wave 1:** the single seven-line `testAllKotlinLines` gate, each task's per-testcase listing diffed against
  its Phase 112 baseline (579/2, 593/2, 598/0, 629/0, 665/0, 666/0, 666/0).
- **Before `/gsd:verify-work`:** both CI gates exit 0 on the final tree, `printResolvedVersions` shows the
  seven-entry matrix, and `git diff --stat` proves no test input changed after the seven-line gate.
- **Max feedback latency:** seconds for every task except plan 01 Task 3.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 113-01-01 | 01 | 1 | KTMATRIX-06 | task-graph | `./gradlew :kettle-compiler-plugin:testAllKotlinLines --dry-run` (7 test tasks) + `./gradlew -q printResolvedVersions` (7-entry matrix) | ✅ | ⬜ pending |
| 113-01-02 | 01 | 1 | KTMATRIX-06 | smoke | literal gate extracted from ci.yml exits 0; `ruby -ryaml` parse | ✅ | ⬜ pending |
| 113-01-03 | 01 | 1 | KTMATRIX-06, KTMATRIX-09 | integration | one `testAllKotlinLines` run in a clean worktree, seven listings diffed against baselines; `dependencies --configuration testRuntimeClasspath` | ✅ | ⬜ pending |
| 113-02-01 | 02 | 2 | KTMATRIX-07, KTMATRIX-09 | doc-content | compat-table gate exits 0; per-value `grep -qF` loop; `doc-counts.txt` cross-checks | ✅ | ⬜ pending |
| 113-02-02 | 02 | 2 | KTMATRIX-07 | doc-content | per-string `grep -qF` loop on version-configuration.md; preserved sections diff empty | ✅ | ⬜ pending |
| 113-03-01 | 03 | 3 | KTMATRIX-06, KTMATRIX-07, KTMATRIX-09 | smoke | both gates exit 0 on the final tree; scope-guard `git diff --stat` commands | ✅ | ⬜ pending |
| 113-03-02 | 03 | 3 | KTMATRIX-06, KTMATRIX-07, KTMATRIX-09 | bookkeeping | `grep -F -- '- [x] **KTMATRIX-0N**'` and traceability rows | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers all phase requirements: the seven test tasks, the two CI gate scripts and
`printResolvedVersions` all exist; this phase only widens their lists.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Hosted CI runs the widened "Build and test" step | KTMATRIX-06 | Pushing is out of scope without the user's go-ahead; the phase proves the same commands locally | After a push, check one Scala-leg job's log lists `testKt19`..`testKt24` as executed |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s for every task except the single seven-line gate
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
