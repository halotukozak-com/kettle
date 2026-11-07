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

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 135-01-01 | 01 | 1 | INVARIANT-06 | census (grep) | `grep -c "^PHASE_BASE: " 135-GATE-EVIDENCE.md && grep -c "^GATE_MODULES: " ... && grep -c "^CACHE_SERIAL: " ... && grep -cF "SealedHierarchySynthesis.kt" ...` | no, created by task | ⬜ pending |
| 135-01-02 | 01 | 1 | INVARIANT-06 | unit (GREEN pins) | `./gradlew :kettle-model:test --tests "dev.kettle.model.intermediate.KTypeRefTest" --tests "dev.kettle.model.intermediate.KotlinDeclsTest" --rerun` in `$S/wt-135-01`; plus `grep -cF "isTypeParameterRef=true" KTypeRefTest.kt` and `grep -c "^GATE_BASE: "` | yes, KTypeRefTest.kt | ⬜ pending |
| 135-02-01 | 02 | 2 | INVARIANT-06 | integration (baseline, full suites) | `for m in $GATE_MODULES; do ./gradlew :$m:test --rerun --continue --no-build-cache; done` in `$S/wt-135-base` at GATE_BASE; `wc -l baseline/base-*.cases`; `grep -c "KTypeRefTest#" baseline/base-kettle-model.cases` | yes, suites | ⬜ pending |
| 135-02-02 | 02 | 2 | INVARIANT-06 | evidence | `grep -c "^## Baseline (GATE_BASE)" 135-GATE-EVIDENCE.md` | no, created by task | ⬜ pending |
| 135-03-01 | 03 | 2 | INVARIANT-06 | unit (RED then GREEN) | RED: `./gradlew :kettle-model:compileTestKotlin --rerun` (expect BUILD FAILED); GREEN: `./gradlew :kettle-model:compileKotlin :kettle-model:compileTestKotlin --rerun-tasks --no-build-cache` then `./gradlew :kettle-model:test --rerun`; shape greps `grep -cF "sealed interface Shape"` etc. on KotlinDecls.kt | yes, KTypeRefTest.kt | ⬜ pending |
| 135-03-02 | 03 | 2 | INVARIANT-06 | unit + compile sweep | `./gradlew :kettle-mapper:test --tests "*PermittedSubclassesPrecedenceTest*" --tests "*SealedMappingTest*" --tests "*NestedObjectSealedChildTest*" --rerun`; `./gradlew <:m:testClasses for every gate module> --rerun-tasks --no-build-cache --continue`; `grep -cF "packageName == null" SealedHierarchySynthesis.kt` = 0 | yes, tests | ⬜ pending |
| 135-04-01 | 04 | 3 | INVARIANT-06 | integration (head run + per-testcase diff, both producers) | `for m in $GATE_MODULES; do ./gradlew :$m:test --rerun --continue --no-build-cache; done` in `$S/wt-135-head`; `diff baseline/base-$m.cases head/head-$m.cases`; `diff base-std.names head-std.names`; C2/C3 greps via `git show $PHASE_HEAD:<path>` | yes, suites | ⬜ pending |
| 135-04-02 | 04 | 3 | INVARIANT-06 | docs (grep) | `grep -n "\[x\] \*\*INVARIANT-06\*\*\|\| INVARIANT-06 \| 135 \| Complete \|" .planning/REQUIREMENTS.md`; `grep -n "\[x\] \*\*Phase 135:" .planning/ROADMAP.md` | yes | ⬜ pending |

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
