---
phase: 69
slug: coroutines-milestone-acceptance
status: approved
nyquist_compliant: true
wave_0_complete: false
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
| 69-0X-01 | TBD | 1 | COROUTINES-06 (SC1/SC2 — permanent `CoroutinesMilestoneAcceptanceTest.scala`, the ONE coherent scenario: Scala-constructed Flow + launch + mid-collection cancellation) | unit, real JVM, both legs | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.CoroutinesMilestoneAcceptanceTest"` | ❌ pending planner | ⬜ pending |
| 69-0X-02 | TBD | closing | COROUTINES-06 (SC3 — milestone-level bookkeeping, hand-edited, naming Phase 65/66/67's own still-open status explicitly) + frozen boundary + both-legs blanket gate + `69-GATE-EVIDENCE.md` | integration + full-suite regression | `git diff --stat -- kettle-runtime/ kettle-tasty-emitter/src/main kettle-consumer/src/main`; `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` | ❌ pending planner | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky/environmental*

---

## Wave 0 Requirements

- [ ] A new, PERMANENT, honestly-labeled test file (`CoroutinesMilestoneAcceptanceTest.scala`) reconstructing
      research's own two real measurements as ONE coherent scenario: a Scala-constructed `Flow[Integer]`
      (via `FlowKt.flow(...)` + the EXISTING, unmodified `FlowOperatorBlock` — zero new bridge class, per
      research's own pitfall note: no wildcard cast needed at this fully-concrete call site, unlike
      `onEach`'s own abstract-type-parameter call site) collected inside a `launch`ed child coroutine, with
      the parent `Job` cancelled mid-collection — proving genuine early termination, not just typechecking.
      Must carry an explicit doc-comment disclosing the fixture's own purpose-built nature (mirroring
      `CancellationTest.scala`'s and `55-GATE-EVIDENCE.md`'s own disclosure convention — this is NOT a real
      external Kotlin library, by research's own time-boxed-search conclusion).
- [ ] No production code gap — research found no bug and recommends no fix; every mechanism
      (`FlowOperatorBlock`, `suspendThen`, `launch`, `collectFlow`, `Job.cancel()`) is reused unmodified.
- [ ] Framework install: none needed — JUnit 5 and the real kotlinc→Kettle→scalac→JVM harness already wired.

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
