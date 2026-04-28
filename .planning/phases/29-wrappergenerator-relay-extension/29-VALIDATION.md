---
phase: 29
slug: wrappergenerator-relay-extension
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-04-28
---

# Phase 29 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | munit 1.x (existing across plugin + runtime; FunSuite for plugin, FunSuite + assertNoDiff for runtime) |
| **Config file** | `plugin/build.sbt`, `runtime/build.sbt` (munit already wired; no install needed) |
| **Quick run command** | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest kotlininterop.SkipReductionTest"` |
| **Full suite command** | `sbt plugin/test runtime/test example/test` |
| **Estimated runtime** | ~10s quick · ~2-3min full (plugin compile-test gates this) |

---

## Sampling Rate

- **After every task commit:** Run `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest kotlininterop.SkipReductionTest"` (< 10s)
- **After every plan wave:** Run `sbt plugin/test` (full plugin suite, full pipeline scan)
- **Before `/gsd:verify-work`:** Full multi-module suite (`sbt plugin/test runtime/test example/test`) must be green
- **Max feedback latency:** 10s for unit-level dispatch-string assertions

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 29-01-* | 01 (UArray) | 1 | OPUARR-01..06 | unit (WrapperGenerator emission strings) | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` | ✅ extend | ⬜ pending |
| 29-01-* | 01 (UArray) | 1 | OPUARR-07 | unit (no `extension (self: Array[Byte])` for ops) | same | ✅ extend | ⬜ pending |
| 29-02-* | 02 (Arrow) | 1 | OPARROW-01..03 | unit (WrapperGenerator emission strings + companion proxies) | same | ✅ extend | ⬜ pending |
| 29-03-* | 03 (Runtime) | 2 | OPUARR-01..05, OPARROW-01..03 | runtime/munit (apply/update roundtrip + bounds + null + range) | `sbt runtime/test` | ❌ W0 | ⬜ pending |
| 29-04-* | 04 (Gate) | 3 | OPUARR-08, OPARROW-04 | integration (skip threshold flip) | `sbt "plugin/testOnly kotlininterop.SkipReductionTest"` | ✅ modify | ⬜ pending |

*Plan/Wave mapping is provisional — gsd-planner finalizes. Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `runtime/src/test/scala/kotlin/collections/unsigned/UArrayOperatorTest.scala` — new file; covers UByteArray/UIntArray/ULongArray/UShortArray apply+update roundtrip, IndexOutOfBoundsException propagation, value-range edges (0..255 for UByte; 0..65535 for UShort; signed-bit-pattern preserved for UInt/ULong)
- [ ] `runtime/src/test/scala/arrow/core/ArrowOperatorTest.scala` — new file; covers `nel(0)` head retrieval; `cache(k)` get; `cache(k) = v` set semantics for AtomicMemoizationCache + ConcurrentMapMemoizationCache
- [ ] `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` — extend (file exists per RESEARCH.md confirmation); add 13 emission-string assertions per relay generated
- [ ] `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` — modify 2 assertions: `SKIP-08f` threshold from `<= 13` to `== 0`; `PostPhaseAvoidableThreshold` from `41` to `28` (or whatever the post-phase floor becomes — confirmed by computation 36 - 13 = 23, but test threshold has +5 tolerance per existing convention; check exact arithmetic during implementation)

*Existing infrastructure covers: munit setup, sbt task wiring, fork settings, parallelExecution, MilestoneGateTest harness*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Generated wrapper file actually compiles via Pass 1 | OPUARR-01..05, OPARROW-01..03 | Compile-test executes inside generator pipeline; passes/fails as part of plugin test, but a manual `sbt example/compile` after generation gives ground truth on extension surface | After plan execution: `sbt example/clean example/compile` — verify 0 errors |
| Compile-test does NOT report new ScalaBuiltinShadow skip | OPUARR-07 | Negative shadow check is implicit (absence of new skip), surfaced only at full-pipeline level | After plan execution: inspect avoidable-skip diagnostic output for any new ScalaBuiltinShadow rows |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (UArrayOperatorTest, ArrowOperatorTest)
- [ ] No watch-mode flags
- [ ] Feedback latency < 10s for quick path
- [ ] `nyquist_compliant: true` set in frontmatter (after gsd-planner finalizes plan-task mapping)

**Approval:** pending
