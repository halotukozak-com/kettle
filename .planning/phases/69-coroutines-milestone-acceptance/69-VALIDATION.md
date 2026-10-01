---
phase: 69
slug: coroutines-milestone-acceptance
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-01
---

# Phase 69 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`kettle-coroutines-runtime`'s existing test setup, Phases 65-68 — `src/test/scala`) |
| **Config file** | `kettle-coroutines-runtime/build.gradle.kts` (`useJUnitPlatform()`) |
| **Quick run command** | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.<NewTestClass>" -PscalaTestVersion=<3.3.8\|3.9.0>` |
| **Full suite command** | `./gradlew check` (both Scala matrix legs) |
| **Estimated runtime** | A few minutes for the module set; full `blanket-gate.sh` for closing |

---

## Sampling Rate

- **After every task commit:** `./gradlew --offline :kettle-coroutines-runtime:test -PscalaTestVersion=3.9.0`
- **After every plan wave:** both legs (`-PscalaTestVersion=3.3.8` and `3.9.0`), plus
  `./gradlew --offline :kettle-runtime:checkRuntimePurity` (this phase touches zero `kettle-runtime`
  production files — composes existing `kettle-coroutines-runtime` symbols only)
- **Before `/gsd:verify-work`:** full both-legs blanket gate — Phase 68's own gate ran clean first attempt;
  Phases 65/66/67 remain independently PENDING on the Maven Central 429 condition. This phase's own closing
  plan must name Phase 65/66/67's status explicitly, not assume resolved.
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 69-01-T1/T2 | 69-01 | 1 | COROUTINES-06 (SC1/SC2 — permanent `CoroutinesMilestoneAcceptanceTest.scala`, the ONE coherent scenario: Scala-constructed Flow + launch + mid-collection cancellation) | unit, real JVM, both legs | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.CoroutinesMilestoneAcceptanceTest" -PscalaTestVersion=<3.3.8\|3.9.0>` | ✅ exists | ✅ green |
| 69-02-T1 | 69-02 | closing | Frozen boundary + milestone-status re-check (Phase 65/66/67 freshly re-grepped) + targeted both-legs runs, all nine SC-critical classes | integration, real JVM, both legs | `./gradlew --offline :kettle-runtime:check :kettle-coroutines-runtime:check -PscalaTestVersion=<3.3.8\|3.9.0>`; `./gradlew --offline :kettle-runtime:checkRuntimePurity` | ✅ exists (`evidence/69-02-frozen-boundary.txt`) | ✅ green |
| 69-02-T2 | 69-02 | closing | COROUTINES-06 (SC1-SC3 verdict) + both-legs blanket gate (narrow verdict rule) + `69-GATE-EVIDENCE.md` | integration + full-suite regression | `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` (already run by a prior agent instance this session; this plan's own Task 2 independently re-pulled and re-confirmed real JUnit XML from the kept worktrees rather than re-running) | ✅ exists (`evidence/69-02-blanket-gate.txt`, `69-GATE-EVIDENCE.md`) | ✅ green (all 9 SC-critical classes; overall gate exit FAIL/CANCELLED classified environmental, narrow rule applied) |
| 69-02-T3 | 69-02 | closing | COROUTINES-06 bookkeeping (Branch A: tick), honest Phase 65/66/67 status, phase-vs-milestone boundary | process/manual, verified via `git diff` review | `git diff --stat -- .planning/REQUIREMENTS.md .planning/ROADMAP.md .planning/STATE.md`; zero `gsd-tools` state/roadmap/requirements-mutating subcommand invoked | ✅ exists | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky/environmental*

---

## Wave 0 Requirements

- [x] A new, PERMANENT, honestly-labeled test file (`CoroutinesMilestoneAcceptanceTest.scala`) reconstructing
      research's own two real measurements as ONE coherent scenario: a Scala-constructed `Flow[Integer]`
      (via `FlowKt.flow(...)` + the EXISTING, unmodified `FlowOperatorBlock` — zero new bridge class, per
      research's own pitfall note: no wildcard cast needed at this fully-concrete call site, unlike
      `onEach`'s own abstract-type-parameter call site) collected inside a `launch`ed child coroutine, with
      the parent `Job` cancelled mid-collection — proving genuine early termination, not just typechecking.
      Must carry an explicit doc-comment disclosing the fixture's own purpose-built nature (mirroring
      `CancellationTest.scala`'s and `55-GATE-EVIDENCE.md`'s own disclosure convention — this is NOT a real
      external Kotlin library, by research's own time-boxed-search conclusion).
- [x] No production code gap — research found no bug and recommends no fix; every mechanism
      (`FlowOperatorBlock`, `suspendThen`, `launch`, `collectFlow`, `Job.cancel()`) is reused unmodified.
- [x] Framework install: none needed — JUnit 5 and the real kotlinc→Kettle→scalac→JVM harness already wired.

---

## Manual-Only Verifications

*SC3 (milestone-closing bookkeeping discipline) is process-verified via the closing plan's own `git diff`
review, not an automated test — matching this project's own established convention for bookkeeping-only
success criteria (e.g. Phase 63/62.1/62.2's own closing plans).*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies (SC3 is a documented manual/process exception)
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-01
