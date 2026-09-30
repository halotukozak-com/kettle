---
phase: 67
slug: flow-flowcollector-support
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-30
---

# Phase 67 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`kettle-coroutines-runtime`'s existing test setup, Phases 65/66 — `src/test/scala`) |
| **Config file** | `kettle-coroutines-runtime/build.gradle.kts` (`useJUnitPlatform()`) |
| **Quick run command** | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.<NewTestClass>"` |
| **Full suite command** | `./gradlew check` (both Scala matrix legs) |
| **Estimated runtime** | A few minutes for the module set; full `blanket-gate.sh` for closing |

---

## Sampling Rate

- **After every task commit:** `./gradlew --offline :kettle-coroutines-runtime:test -PscalaTestVersion=3.9.0`
- **After every plan wave:** both legs (`-PscalaTestVersion=3.3.8` and `3.9.0`), plus
  `./gradlew --offline :kettle-runtime:checkRuntimePurity` to reconfirm the frozen-boundary claim
- **Before `/gsd:verify-work`:** full both-legs blanket gate — same Maven Central 429 caveat Phases
  62.1/62.2/63/65/66 are all independently blocked on; disclose the same way if it recurs, never force green
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 67-0X-01 | TBD | 0 | COROUTINES-04 (SC1/SC2/SC3 RED — permanent `FlowTest.scala`) | unit, real JVM | `./gradlew --offline :kettle-coroutines-runtime:compileTestScala` (MUST fail, errors naming only the new Flow facade types) | ❌ pending planner | ⬜ pending |
| 67-0X-02 | TBD | 0 | COROUTINES-04 (SC1 GREEN — Scala `FlowCollector[T]` implementation collects real `flowOf`) | unit, real JVM, both legs | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.FlowTest"` | ❌ pending planner | ⬜ pending |
| 67-0X-03 | TBD | 0/1 | COROUTINES-04 (SC2 GREEN — `onEach` non-reified operator + `filterIsInstance` reified negative control, both refusal mechanisms) | unit, real JVM + structural (compile-error assertion) | same test file; `grep` for the reified `UnsupportedOperationException` message | ❌ pending planner | ⬜ pending |
| 67-0X-04 | TBD | 1 | COROUTINES-04 (SC3 — zero Reactive-Streams vocabulary) | structural/manual | `grep -n "Subscription\|Subscriber\|Publisher\|request(" <new files>` — expect empty | ❌ pending planner | ⬜ pending |
| 67-0X-05 | TBD | closing | COROUTINES-04 (frozen boundary + both-legs blanket gate + `67-GATE-EVIDENCE.md`) | integration + full-suite regression | `git diff --stat -- kettle-runtime/ kettle-tasty-emitter/src/main kettle-consumer/src/main`; `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` | ❌ pending planner | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky/environmental*

---

## Wave 0 Requirements

- [ ] A new, PERMANENT test file (`FlowTest.scala`, or similar) covering SC1 (`FlowCollector` implementation +
      `collect`), SC2 (`onEach` non-reified proof + `filterIsInstance` reified negative control, both
      refusal mechanisms — compile-time unreachability AND reflection-forced runtime exception), and the
      suspending-`emit` case (research's Open Question 1) — the research spike proved the mechanism but was
      deleted per researcher convention; none of this exists as kept code yet.
- [ ] The new production facade files: a `FlowCollector`-implementing class, the value-threading `Function2`
      sibling bridge (distinct from Phase 66's `ReverseSuspendBlock`, which ignores its first arg — this one
      must thread the emitted value), a `collect` consumption helper (reusing `Future.fromSuspend` +
      explicit `Continuation`, mirroring `TestCoroutines.delay`'s existing pattern), and `Flow[+T]`/
      `FlowCollector[-T]` type aliases in `types.scala` matching the existing `Deferred[+T]` convention.
- [ ] Check whether this project already has a "assert this does not compile" test harness convention
      (research did not locate one) before inventing a new one for the `filterIsInstance` negative control.
- [ ] Framework install: none needed — JUnit 5 and the real kotlinc→Kettle→scalac→JVM harness already wired
      (confirmed by research, zero build-file changes needed).

---

## Manual-Only Verifications

*None — every phase behavior has automated verification (real kotlinc/scalac/JVM ground-truth, matching
this project's own established ground-truth-first convention).*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-30
