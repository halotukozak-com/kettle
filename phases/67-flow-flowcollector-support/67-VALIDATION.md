---
phase: 67
slug: flow-flowcollector-support
status: gate-pending
nyquist_compliant: true
wave_0_complete: true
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
| 67-01-01 | 67-01 | 0 | COROUTINES-04 (SC1 RED — `FlowCollectorTest.scala`) | unit, real JVM | `./gradlew --offline :kettle-coroutines-runtime:compileTestScala` (confirmed failing, 4 errors, "Wrong number of parameters, expected: 2" at the 4 `.collect(...)` call sites) | ✅ `FlowCollectorTest.scala` | ✅ green |
| 67-01-02 | 67-01 | 0 | COROUTINES-04 (SC1 GREEN — `ScalaFlowCollector[T]` directly implements real `FlowCollector[T]`, `Flow[T].collectFlow` collects real `flowOf`, suspending `emit` body, failure propagation) | unit, real JVM, both legs | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.FlowCollectorTest"` | ✅ `FlowCollector.scala`/`Flow.scala` | ✅ green (4/4 both legs) |
| 67-02-01 | 67-02 | 1 | COROUTINES-04 (SC2 RED — `FlowOperatorTest.scala`, `FlowReifiedNegativeControlTest.scala`) | unit, real JVM + structural | `./gradlew --offline :kettle-coroutines-runtime:compileTestScala` (confirmed failing, 2 errors: `onEach`/`dev.kettle.testkit` not found) | ✅ both test files | ✅ green |
| 67-02-02 | 67-02 | 1 | COROUTINES-04 (SC2 GREEN — `FlowOperatorBlock`/`onEach` non-reified operator end-to-end + `filterIsInstance` reified negative control, both refusal mechanisms: compile-time via `ScalaOracle`, runtime via reflection-forced `UnsupportedOperationException`) | unit, real JVM + structural (compile-error assertion) | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.FlowOperatorTest" --tests "dev.kettle.coroutines.FlowReifiedNegativeControlTest"` | ✅ `FlowOperatorBlock.scala`/`FlowOperators.scala` | ✅ green (3/3 both legs) |
| 67-03-01 | 67-03 | closing | COROUTINES-04 (frozen boundary + SC3 structural re-proof, independently re-verified) | structural/manual + unit, real JVM, both legs | `git diff --stat -- kettle-runtime/ kettle-mapper/src/main kettle-tasty-emitter/src/main kettle-consumer/src/main kettle-testkit/`; `grep -rnE "Subscription\|Subscriber\|Publisher\|request\(" <5 facade files>`; `./gradlew --offline :kettle-runtime:check :kettle-coroutines-runtime:check --rerun-tasks` (both legs) | ✅ `evidence/67-03-frozen-boundary.txt` | ✅ green (29/29 both legs, zero Reactive-Streams vocabulary) |
| 67-03-02 | 67-03 | closing | COROUTINES-04 (both-legs blanket gate + `67-GATE-EVIDENCE.md`) | integration + full-suite regression | `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh`; retry `KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --offline"` | ✅ `evidence/67-03-blanket-gate.txt`, `67-GATE-EVIDENCE.md` | ⚠️ environmental (Maven Central 429, both attempts; zero Phase 67 test failures either attempt) |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky/environmental*

---

## Wave 0 Requirements

- [x] New, PERMANENT test files (`FlowCollectorTest.scala`, `FlowOperatorTest.scala`,
      `FlowReifiedNegativeControlTest.scala`) covering SC1 (`FlowCollector` implementation +
      `collectFlow`), SC2 (`onEach` non-reified proof + `filterIsInstance` reified negative control, both
      refusal mechanisms — compile-time unreachability AND reflection-forced runtime exception), and the
      suspending-`emit` case (research's Open Question 1, closed) — all committed, all green both legs.
- [x] The new production facade files: `ScalaFlowCollector[T]` (`FlowCollector.scala`), the value-threading
      `FlowOperatorBlock[T, R]` sibling bridge (`FlowOperatorBlock.scala`, distinct from Phase 66's
      `ReverseSuspendBlock`), `Flow[T].collectFlow`/`Flow[T].onEach` (`Flow.scala`/`FlowOperators.scala`),
      and `Flow[+T]`/`FlowCollector[-T]` type aliases in `types.scala` matching the existing `Deferred[+T]`
      convention — all committed.
- [x] No pre-existing "assert this does not compile" test harness convention was found; the compile-time
      `filterIsInstance` negative control instead reuses `kettle-testkit`'s own `ScalaOracle` directly (a
      real, isolated Scala 3 compiler invocation), via a new test-only dependency edge, disclosed explicitly
      in `67-GATE-EVIDENCE.md`.
- [x] Framework install: none needed — JUnit 5 and the real kotlinc→Kettle→scalac→JVM harness already wired,
      zero build-file changes needed for the framework itself (the `scalaOracle` configuration addition was
      phase-specific wiring, not a framework install).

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
