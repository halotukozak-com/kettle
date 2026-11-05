---
phase: 124
slug: model-mapper-core-duplication-cleanup
status: approved
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-05
---

# Phase 124 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), `useJUnitPlatform()` in every touched module |
| **Config file** | Each module's own `build.gradle.kts` (`kettle-util`, `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`); no root-level shared config |
| **Quick run command** | `./gradlew :MODULE:compileKotlin :MODULE:compileTestKotlin --rerun` per touched module, plus `./gradlew :MODULE:test --tests '<fqcn>' --rerun` for the touched test classes |
| **Full suite command** | `./gradlew :MODULE:test --rerun --continue --console=plain`, one module per invocation (never a combined multi-module `--rerun --tests` call, per `kettle-gradle-build-hygiene`) |
| **Estimated runtime** | ~20-60s per targeted run; Plan 124-03's two-worktree gate over 4 modules plus downstream compiles takes several minutes per tree |

---

## Sampling Rate

- **After every task commit:** compile-only gate for the touched module(s) plus the targeted `--tests` run for any test class the task added or depends on (`QualifiedNameTest`, `CrossFileToplevelMergeTest`, `CompanionFactoryRelocationTest`, `JvmStaticObjectMemberMappingTest`).
- **After every plan wave:** full `:MODULE:test --rerun` for every module touched in that wave (124-01: kettle-util, kettle-model; 124-02: kettle-mapper, kettle-model).
- **Before `/gsd:verify-work`:** Plan 124-03 runs the two-detached-worktree gate (PHASE_BASE vs PHASE_HEAD) over kettle-util, kettle-model, kettle-mapper and kettle-tasty-emitter, diffed per `<testcase>`. It also compiles every downstream importer of `dev.kettle.model`/`dev.kettle.mapper` on head (kettle-compiler-plugin, kettle-consumer, kettle-gradle-plugin, kettle-metadata-frontend, kettle-testkit).
- **Foreign-edit rule:** a failure in a file the phase did not edit is reproduced in a detached worktree at HEAD, never patched in the shared tree.
- **Max feedback latency:** ~60s (one module's targeted run).

---

## Per-Task Verification Map

| Plan | Task | Requirement | Test Type | Automated Command | File Exists | Status |
|------|------|-------------|-----------|--------------------|-------------|--------|
| 124-01 | 1 | DEDUP-08 | unit, TDD (RED then GREEN) | `./gradlew :kettle-util:test --tests 'dev.kettle.util.QualifiedNameTest' --rerun` | ❌ W0: created RED-first in this task | ⬜ pending |
| 124-01 | 2 | DEDUP-08 | compile + existing suite + grep on HEAD content | `./gradlew :kettle-model:compileKotlin :kettle-model:compileTestKotlin --rerun`, `:kettle-tasty-emitter:compileKotlin --rerun`, `:kettle-model:test --rerun`; `git show HEAD:<file> \| grep -c 'qualifiedName(packageName, '` = 3/2/1 | ✅ existing suites | ⬜ pending |
| 124-02 | 1 | DEDUP-07 | unit, GREEN-first pins on unmodified ModuleMapping.kt | `./gradlew :kettle-mapper:test --tests 'dev.kettle.mapper.CrossFileToplevelMergeTest' --rerun`, then the same for `CompanionFactoryRelocationTest` | ✅ files exist; up to 5 new methods | ⬜ pending |
| 124-02 | 2 | DEDUP-07 | pins + grep-to-zero | `grep -cE '\$pkg\.\$\{(facade\|originFacade)\.simpleName\}' ModuleMapping.kt` = 0; the same two `--tests` runs | ✅ | ⬜ pending |
| 124-02 | 3 | DEDUP-03 | compile across model/mapper/emitter + targeted tests + grep on HEAD | compile `:kettle-model`, `:kettle-mapper`, `:kettle-tasty-emitter` (`--rerun`); `:kettle-mapper:test --tests '*CompanionFactoryRelocationTest' --tests '*JvmStaticObjectMemberMappingTest' --rerun`; HEAD grep `all=3 abstract=1 overrides=2 kdoc=1` | ✅ | ⬜ pending |
| 124-03 | 1 | DEDUP-03, DEDUP-07, DEDUP-08 | phase gate (two detached worktrees) + downstream compile + criterion greps | `./gradlew :M:test --rerun --continue --no-build-cache` per M in {kettle-util, kettle-model, kettle-mapper, kettle-tasty-emitter} in both trees, per-testcase TSV diff; `:D:compileKotlin :D:compileTestKotlin` per downstream D on head | ✅ | ⬜ pending |
| 124-03 | 2 | DEDUP-03, DEDUP-07, DEDUP-08 | bookkeeping grep | `grep -cE '^- \[x\] \*\*DEDUP-0(3\|7\|8)\*\*' .planning/REQUIREMENTS.md` = 3 | ✅ | ⬜ pending |

Gate pass bar: kettle-model and kettle-tasty-emitter identical per testcase. kettle-util differs only by the 4 added `QualifiedNameTest` cases, and kettle-mapper only by the new pin methods named in 124-02-SUMMARY.md, all PASS.

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `kettle-util/src/test/kotlin/dev/kettle/util/QualifiedNameTest.kt`: written failing first inside 124-01 Task 1, before `QualifiedName.kt` exists.

No new framework, fixture or config is needed. The pin tests in 124-02 Task 1 go into the existing `CrossFileToplevelMergeTest.kt` and `CompanionFactoryRelocationTest.kt` and reuse their own fixture style.

---

## Manual-Only Verifications

All phase behaviors have automated verification. Each success criterion can be checked mechanically:
- the declaration count of `jvmOwnerIsStatic`;
- the ModuleMapping re-derivation grep returning zero;
- `fun qualifiedName` being the single definition with 6 callers;
- a per-testcase before/after diff.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (only `QualifiedNameTest.kt`, created RED-first in 124-01 Task 1)
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-05
