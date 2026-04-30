---
phase: 30
slug: runtime-array-shims
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-04-29
---

# Phase 30 — Validation Strategy

> Per-phase validation contract. Research skipped per autonomous-mode `--skip-research` flag (Phase 30 is mechanical hand-written runtime shims following DurationSyntax / ULongRangeSyntax precedent — no novel research deliverable beyond what milestone REQUIREMENTS.md + Phase 30 CONTEXT.md already capture).

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | munit 1.x (existing in runtime module) |
| **Config file** | `runtime/build.sbt` — already wired |
| **Quick run command** | `sbt "runtime/testOnly kotlin.collections.ArrayContentEqualsSyntaxTest"` |
| **Full suite command** | `sbt runtime/test plugin/test` |
| **Estimated runtime** | ~5s quick · ~2-3min full |

---

## Sampling Rate

- **After every task commit:** `sbt "runtime/testOnly kotlin.collections.ArrayContentEqualsSyntaxTest"` (< 5s)
- **After plan wave:** `sbt runtime/test plugin/test` (regression gate — confirms 10 NullableReceiver cases drop to inherent)
- **Before `/gsd:verify-work`:** Full multi-module suite green
- **Max feedback latency:** 5s for unit-level shim assertions

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 30-01-* | 01 (Shim) | 1 | NULLSHIM-01,02,03 | unit (munit) | `sbt "runtime/testOnly kotlin.collections.ArrayContentEqualsSyntaxTest"` | ❌ W0 (file new) | ⬜ pending |
| 30-02-* | 02 (Filter) | 2 | NULLSHIM-04 | integration | `sbt "plugin/testOnly kotlininterop.SkipReductionTest"` | ✅ extend | ⬜ pending |
| 30-03-* | 03 (Test count) | 2 | NULLSHIM-05 | unit (≥30 munit) | `sbt runtime/test` | ❌ W0 | ⬜ pending |

*Plan/Wave mapping is provisional — gsd-planner finalizes.*

---

## Wave 0 Requirements

- [ ] `runtime/src/main/scala/kotlin/collections/ArrayContentEqualsSyntax.scala` — new file containing 10 hand-written extensions on `Array[X] | Null` receivers
- [ ] `runtime/src/test/scala/kotlin/collections/ArrayContentEqualsSyntaxTest.scala` — new file with ≥ 30 munit tests covering all null/non-null + structural-equal/reference-different combinations across 9 typed array families + deep-equals nesting
- [ ] `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — modify `missingJvmClassMethods` to add 2 entries for `kotlin/collections/ArraysKt___ArraysJvmKt/contentEquals` and `kotlin/collections/ArraysKt___ArraysJvmKt/contentDeepEquals` with reason `"runtime shim provides extension"`

*Existing infrastructure: munit, sbt task wiring, fork settings, parallelExecution, MilestoneGateTest harness*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Generated example/test code can call `arr.contentEquals(other)` on `Array[X] | Null` receivers | NULLSHIM-01..03 | Cross-module integration; tested via runtime tests but spot-check with `sbt example/clean example/compile` after Phase 30 ships | After plan execution: write a 1-line use site in example, verify it compiles and behaves per Kotlin contract |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (ArrayContentEqualsSyntax + Test)
- [ ] No watch-mode flags
- [ ] Feedback latency < 5s for quick path
- [ ] `nyquist_compliant: true` set in frontmatter (after gsd-planner finalizes plan-task mapping)

**Approval:** pending
