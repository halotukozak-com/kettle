---
phase: 141
slug: comment-02-comment-citation-re-sweep
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-11-10
---

# Phase 141 - Validation Strategy

> Per-phase validation contract. Derived retroactively from the `## Validation Architecture` section of `141-RESEARCH.md`; nothing below is green until an executor ran it. Unsigned.

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter) via Gradle's `test` task; this phase adds zero new tests by design (comment-only edits) |
| **Config file** | per-module `build.gradle.kts`; no root-level JUnit config |
| **Quick run command** | `./gradlew :MODULE:compileTestKotlin --rerun` (per-file compile check after each edit; `:compileKotlin`/`:compileScala` for the two `src/main` plugin files) |
| **Full suite command** | `./gradlew :MODULE:test --rerun --continue` per module, in the two-worktree before/after procedure (PHASE_BASE vs PHASE_HEAD), then a per-testcase `cases.py` diff |
| **Estimated runtime** | compile check 1-5 min per module; full suite per module 5-30 min; the repo's CI comparison is the authoritative parity source |

## Sampling Rate

- **Per file edit:** read the hit in context, classify against the taxonomy table, edit only if it is a real comment/KDoc.
- **Per module batch:** `./gradlew :MODULE:compileTestKotlin --rerun`, commit with an explicit pathspec.
- **Per wave/plan close:** `./gradlew :MODULE:test --rerun --continue` on that wave's modules.
- **Phase gate:** full two-worktree per-testcase diff across every touched module (must be exactly empty), plus the closing repo-wide re-grep.
- **Max feedback latency:** about 5 min for the compile check; the module suite is gate-only.

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 141-01-* | 01 | 1 | COMMENT-02 | diff-based structural check | `git diff -U0 <base> HEAD -- <file> \| grep -E '^[+-]' \| grep -v '^[+-][+-][+-]'`, every changed line is a comment/KDoc line; plus `./gradlew :kettle-compiler-plugin:compileTestKotlin --rerun` | ✅ | ⬜ pending |
| 141-02-* | 02 | 1 | COMMENT-02 | diff-based structural check | same diff check per touched file; per-module `:compileTestKotlin --rerun` (`:compileKotlin`/`:compileScala` for the two `src/main` plugin files) | ✅ | ⬜ pending |
| 141-03-1 | 03 | 2 | COMMENT-02 | smoke / repo-grep | the 5 shape greps from the "Real, Freshly-Measured Count" section of `141-RESEARCH.md`, re-run at close: zero unexplained matches (minus the 2 protected string literals) | ✅ | ⬜ pending |
| 141-03-2 | 03 | 2 | COMMENT-02 | integration (two-worktree) | `./gradlew :MODULE:test --rerun --continue` on `wt-base` and `wt-head`, then a diff of the JUnit XML per-testcase lists: exactly empty | ✅ | ⬜ pending |
| 141-04-1 | 04 | 3 | COMMENT-02 | grep | `git grep -nE '24-03\|CVALID-01\|\.planning/' -- KettleConsumerSampleProject.kt Main.scala` = 0 lines | ✅ | ⬜ pending |
| 141-04-2 | 04 | 3 | COMMENT-02 | census | `141-04-PLAN-ID-CENSUS.tsv` exists, every plan-ID-shaped hit in `kettle-compiler-plugin/src/test` classified (blocked until Phase 140 closed) | ❌ W0 (created by the task) | ⬜ pending |
| 141-04-3 | 04 | 3 | COMMENT-02 | grep + comment-only diff + parity | closing re-grep leaves only census `leave` rows; comment-only diff proof prints nothing; CI per-testcase comparison empty for kettle-compiler-plugin and kettle-gradle-plugin | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

## Wave 0 Requirements

None: existing JUnit 5 + Gradle infrastructure covers all requirements; the phase adds zero new tests by design (comment-only edits must not change test counts). Plan 04 creates its own census file in Task 2.

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Each stripped citation kept the non-obvious technical why | COMMENT-02 | Judgment call per `kettle-code-comment-hygiene`, not machine-checkable | Read each hit's surrounding 2 lines before editing and in the diff review; a sentence that only named history is deleted whole |

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 1800s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
