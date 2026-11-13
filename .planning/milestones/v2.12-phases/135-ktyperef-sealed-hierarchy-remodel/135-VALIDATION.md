---
phase: 135
slug: ktyperef-sealed-hierarchy-remodel
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-11-07
---

# Phase 135 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter) via `libs.junit.jupiter` / `libs.junit.platform.launcher` in each module's `build.gradle.kts` |
| **Config file** | per-module `build.gradle.kts`; no root-level JUnit config |
| **Quick run command** | `./gradlew :kettle-model:test --tests "dev.kettle.model.intermediate.KTypeRefTest" --tests "dev.kettle.model.intermediate.KotlinDeclsTest" --rerun --console=plain` (inside a detached worktree, see plans' verify-in-worktree) |
| **Full suite command** | per module in `GATE_MODULES` (10 at planning: kettle-model kettle-mapper kettle-metadata-frontend kettle-tasty-emitter kettle-consumer kettle-runtime kettle-testkit kettle-compiler-plugin kettle-coroutines-runtime kettle-gradle-plugin), one per invocation: `./gradlew :<m>:test --rerun --continue --no-build-cache --console=plain`, single Scala leg |
| **Estimated runtime** | quick ~60-120 s; full closure ~45-90 min per tree |

---

## Sampling Rate

- **After every task commit:** the quick run command, plus targeted mapper sealed-hierarchy tests after the SealedHierarchySynthesis.kt edit
- **After every plan wave:** wave 2 — compile sweep `:<m>:testClasses --rerun-tasks --no-build-cache` over every gate module (Plan 03) and the GATE_BASE baseline (Plan 02); wave 3 — full head run over every gate module
- **Before `/gsd:verify-work`:** per-testcase base/head diff empty apart from the 3 allowed Shape tests; derived-jar names identical
- **Max feedback latency:** ~120 seconds for per-task checks

---

## Per-Task Verification Map

`[verify]` = the task's `<verify><automated>` command; `[action]` = the Gradle run executed inside the task's `<action>` whose result the verify step reads.

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 135-01-01 | 01 | 1 | INVARIANT-06 | census (grep) | `[verify]` evidence greps: `grep -c "^PHASE_BASE: "`, `"^GATE_MODULES: "`, `"^CACHE_SERIAL: "`, `grep -cF "SealedHierarchySynthesis.kt"` on 135-GATE-EVIDENCE.md + `git show --stat HEAD`. `[action]` none (census greps only) | no, created by task | ⬜ pending |
| 135-01-02 | 01 | 1 | INVARIANT-06 | unit (GREEN pins) | `[verify]` `grep -cF "isTypeParameterRef=true"`/`=false`, `grep -c "@Test"`, hygiene grep on KTypeRefTest.kt; `grep -c "^GATE_BASE: "`; `git diff --name-only HEAD~2 HEAD`; `git worktree list`. `[action]` `./gradlew :kettle-model:test --tests "dev.kettle.model.intermediate.KTypeRefTest" --tests "dev.kettle.model.intermediate.KotlinDeclsTest" --rerun` in `$S/wt-135-01` | yes, KTypeRefTest.kt | ⬜ pending |
| 135-02-01 | 02 | 2 | INVARIANT-06 | integration (baseline, full suites) | `[verify]` `ls baseline/`, `wc -l base-*.cases`, `grep -c "KTypeRefTest#" base-kettle-model.cases`, `wc -l base-std.names base-std.crc`, `cat base-warnings.tsv`, `git worktree list`. `[action]` `for m in $GATE_MODULES; do ./gradlew :$m:test --rerun --continue --no-build-cache; done` in `$S/wt-135-base` at GATE_BASE | yes, suites | ⬜ pending |
| 135-02-02 | 02 | 2 | INVARIANT-06 | evidence | `[verify]` `grep -c "^## Baseline (GATE_BASE)"` on the evidence; `git show --name-only --format= HEAD` confined to the phase dir. `[action]` none | no, created by task | ⬜ pending |
| 135-03-01 | 03 | 2 | INVARIANT-06 | unit (RED then GREEN) | `[verify]` Shape greps on KotlinDecls.kt (`grep -cF "sealed interface Shape"`, `Named`, `TypeParam`, `val shape: Shape,`, computed props, `operator fun invoke(`, `typeParameter`, message prefix; awk `init {` = 0) + `git log -2`. `[action]` RED `./gradlew :kettle-model:compileTestKotlin --rerun` (expect BUILD FAILED); GREEN `./gradlew :kettle-model:compileKotlin :kettle-model:compileTestKotlin --rerun-tasks --no-build-cache` then `./gradlew :kettle-model:test --rerun`, all in `$S/wt-135-verify` | yes, KTypeRefTest.kt | ⬜ pending |
| 135-03-02 | 03 | 2 | INVARIANT-06 | unit + compile sweep | `[verify]` `grep -cF` for the `when (val refShape = shape)` lines and `"packageName == null"` = 0 on SealedHierarchySynthesis.kt; `git diff --name-only $GATE_BASE HEAD -- '*/src/*'`; `git worktree list`. `[action]` `./gradlew :kettle-mapper:test --tests "*PermittedSubclassesPrecedenceTest*" --tests "*SealedMappingTest*" --tests "*NestedObjectSealedChildTest*" --rerun`; `./gradlew <:m:testClasses per gate module> --rerun-tasks --no-build-cache --continue`, in `$S/wt-135-verify` | yes, tests | ⬜ pending |
| 135-04-01 | 04 | 3 | INVARIANT-06 | integration (head run + per-testcase diff, both producers) | `[verify]` `git diff --name-only $PHASE_BASE $PHASE_HEAD -- '*/src/*'`; per-module `diff base-$m.cases head-$m.cases | grep -c '^[<>]'`; `diff base-std.names head-std.names | wc -l`; `git show $PHASE_HEAD:` greps for Shape and `packageName == null`; `git worktree list`. `[action]` `for m in $GATE_MODULES; do ./gradlew :$m:test --rerun --continue --no-build-cache; done` in `$S/wt-135-head`, derived-jar listings, warning compiles, C2/C3 greps | yes, suites | ⬜ pending |
| 135-04-02 | 04 | 3 | INVARIANT-06 | docs (grep) | `[verify]` `grep -n` for `[x] **INVARIANT-06**` and `\| INVARIANT-06 \| 135 \| Complete \|` in REQUIREMENTS.md, `[x] **Phase 135:` and plan lines in ROADMAP.md, deferred-items items, `git show --stat HEAD`. `[action]` none (hand edits) | yes | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] Existing infrastructure covers all phase requirements: `KTypeRefTest.kt`, `KotlinDeclsTest.kt` and every gate module's test suite already exist; Plan 01 adds GREEN pins to an existing file, no new framework or scaffold.

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
</content>
</invoke>
