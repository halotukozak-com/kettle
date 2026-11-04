---
phase: 114
slug: early-low-risk-deduplication
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-04
---

# Phase 114 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle's `useJUnitPlatform()` |
| **Config file** | Per-module `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`); no root-level JUnit config file |
| **Quick run command** | `./gradlew :kettle-util:test :kettle-metadata-frontend:test --tests "*InnerClass*" --tests "*Nested*"` (adjust test-class filters per finding; see 114-RESEARCH.md's per-finding sections for exact affected test classes) |
| **Full suite command** | `./gradlew :kettle-util:test :kettle-compiler-plugin:test :kettle-metadata-frontend:test :kettle-testkit:test :kettle-consumer:test :kettle-tasty-emitter:test --continue` (always `--continue` so a pre-existing failure in one module doesn't hide results in the next) |
| **Estimated runtime** | ~15-20 minutes for the full suite command |

---

## Sampling Rate

- **After every task commit:** Run the narrowest test-class filter matching the file(s) just touched (see Per-Task Verification Map)
- **After every plan wave:** Run the owning module's full `:module:test`
- **Before `/gsd:verify-work` / phase close:** Full suite command above, `--continue`, PASS/FAIL/SKIP counts diffed against a pre-phase baseline captured before any DEDUP-0{1,2,5} edit lands
- **Max feedback latency:** ~300 seconds (single targeted `--tests` filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 114-01-01 | 01 | 1 | DEDUP-01 | unit (new) | `./gradlew :kettle-util:test --rerun` (FreshNamesTest, written first) | W0 (created by task) | ⬜ pending |
| 114-01-02 | 01 | 1 | DEDUP-01 | unit/acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*InnerClassIrProbeTest*" --tests "*InnerClassExtractionTest*" --tests "*InnerClassAcceptanceTest*" --tests "*InnerClassDifferentialTest*"` | ✅ | ⬜ pending |
| 114-01-* | 01 | 1 | DEDUP-01 | acceptance | `./gradlew :kettle-testkit:test --tests "*InnerClassConsumerProofTest*"` | ✅ | ⬜ pending |
| 114-02-01 | 02 | 2 | DEDUP-02 | unit (new) | `./gradlew :kettle-metadata-frontend:test --tests "*SplitClassNameTest*" --rerun` (written first) | W0 (created by task) | ⬜ pending |
| 114-02-02 | 02 | 2 | DEDUP-02 | unit/acceptance | `./gradlew :kettle-metadata-frontend:test --rerun` (full module, per-test status diff vs PHASE_BASE) | ✅ | ⬜ pending |
| 114-03-* | 03 | 1 | DEDUP-05 | acceptance | `./gradlew :kettle-testkit:test --tests "*CompanionFixtureTest*" --tests "*VarargFixtureTest*" --tests "*DataObjectFixtureTest*" --tests "*A1FixtureProofTest*" --tests "*DefaultBridgeFixtureTest*" --tests "*Http4kConsumerProofTest*"` | ✅ | ⬜ pending |

| 114-04-* | 04 | 3 | DEDUP-01/02/05 | full gate | full suite command, one module per `--rerun`, base worktree vs head worktree per-testcase diff + evidence diff | ✅ | ⬜ pending |

All Gradle runs happen in detached worktrees (`git worktree add --detach`), never the main tree, because the main tree carries a concurrent session's uncommitted edits. PHASE_BASE = the `docs(114): create phase plan` commit.

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] DECIDED (114-02 Task 1): ADD `SplitClassNameTest`, written before the merge, pinning both the dot-qualified type-reference shape and the bare declaration shape. Original note — Optional: a small unit test in `kettle-metadata-frontend` directly exercising `splitClassName`'s two current behaviors (bare vs. dot-qualified) before merging — makes the "zero behavior change" claim for DEDUP-02 independently verifiable rather than inferred only from whole-module extraction tests. The planner decides whether to require this or accept the existing indirect coverage as sufficient, and states the decision explicitly in the plan.
- [x] DECIDED (114-01 Task 1): ADD `FreshNamesTest`, written before `FreshNames.kt`. Original note — Optional: `kettle-util`'s first unit test, covering `freshName`/`OUTER_BASE_NAME` directly (the module currently has zero test files — DEDUP-01 adds real logic there for the first time). The planner decides whether to add this or rely entirely on the two consuming modules' existing acceptance tests as proof, and states the decision explicitly.
- None for DEDUP-05 — the 6 `deriveRecording` sites already have full acceptance-test coverage exercising the exact code path being refactored.

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [ ] All tasks have automated verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (the two optional items above are explicitly decided, not silently skipped)
- [ ] No watch-mode flags
- [ ] Feedback latency < 300s per targeted filter
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
