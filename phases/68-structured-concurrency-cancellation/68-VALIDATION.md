---
phase: 68
slug: structured-concurrency-cancellation
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-01
---

# Phase 68 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`kettle-coroutines-runtime`'s existing test setup, Phases 65-67 — `src/test/scala`) |
| **Config file** | `kettle-coroutines-runtime/build.gradle.kts` (`useJUnitPlatform()`) |
| **Quick run command** | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.<NewTestClass>" -PscalaTestVersion=<3.3.8\|3.9.0>` |
| **Full suite command** | `./gradlew check` (both Scala matrix legs) |
| **Estimated runtime** | A few minutes for the module set; full `blanket-gate.sh` for closing |

---

## Sampling Rate

- **After every task commit:** `./gradlew --offline :kettle-coroutines-runtime:test -PscalaTestVersion=3.9.0`
- **After every plan wave:** both legs (`-PscalaTestVersion=3.3.8` and `3.9.0`), plus
  `./gradlew --offline :kettle-runtime:checkRuntimePurity` to reconfirm the frozen-boundary claim (this phase
  touches zero `kettle-runtime` production files per research's own finding — both its files were only read)
- **Before `/gsd:verify-work`:** full both-legs blanket gate — same Maven Central 429 caveat Phases
  62.1/62.2/63/65/66/67 have all hit; disclose the same way if it recurs, never force green
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 68-0X-01 | TBD | 0 | COROUTINES-05 (SC1/SC2/SC3 RED — permanent `CancellationTest.scala`) | unit, real JVM | `./gradlew --offline :kettle-coroutines-runtime:compileTestScala` (MUST fail, errors naming only the new cancellation test's own not-yet-existing helpers, if any) | ❌ pending planner | ⬜ pending |
| 68-0X-02 | TBD | 0 | COROUTINES-05 (SC1 GREEN — real exception-class + timing proof via `launch()` wrapper) | unit, real JVM, both legs | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.CancellationTest"` | ❌ pending planner | ⬜ pending |
| 68-0X-03 | TBD | 0 | COROUTINES-05 (SC2 GREEN — forward-bridge `recover`/`transform` + reverse-bridge `suspendThen` cancellation-not-swallowed proofs, plus the disclosed "generic recover absorbs cancellation" non-bug demonstration) | unit, real JVM, both legs | same test file | ❌ pending planner | ⬜ pending |
| 68-0X-04 | TBD | 0/1 | COROUTINES-05 (SC3 GREEN — `withContext(Dispatchers.Default)` thread-affinity assertion) | unit, real JVM, both legs | same test file | ❌ pending planner | ⬜ pending |
| 68-0X-05 | TBD | closing | COROUTINES-05 (frozen boundary + both-legs blanket gate + `68-GATE-EVIDENCE.md`) | integration + full-suite regression | `git diff --stat -- kettle-runtime/ kettle-tasty-emitter/src/main kettle-consumer/src/main`; `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` | ❌ pending planner | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky/environmental*

---

## Wave 0 Requirements

- [ ] A new, PERMANENT test file (`CancellationTest.scala`, or similar) covering all six of research's own
      real measurements: (1) the real exception-class hierarchy via `invokeOnCompletion`, (2) SC1 timing proof
      through the project's own `launch()` wrapper, (3) the forward-bridge (`Future.fromSuspend`/`recover`/
      `transform`) cancellation-distinct-from-failure proof, (4) the reverse-bridge (`suspendThen`)
      cancellation-not-swallowed proof, (5) the disclosed, clearly-labeled "generic `NonFatal` recover absorbs
      cancellation" non-bug demonstration (not a regression guard — an inherent `scala.concurrent.Future` fact,
      not a Kettle defect), and (6) the SC3 `withContext` thread-affinity proof (captured real thread names).
- [ ] No production code gap — research found no bug in `kettle-coroutines-runtime` or `kettle-runtime`; this
      phase is test-authorship only.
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

**Approval:** approved 2026-10-01
