---
phase: 66
slug: launch-async-reverse-bridge
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-30
---

# Phase 66 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (`kettle-coroutines-runtime`'s existing test setup, Phase 65 — `src/test/scala`) |
| **Config file** | `kettle-coroutines-runtime/build.gradle.kts` (`useJUnitPlatform()`) |
| **Quick run command** | `./gradlew --offline :kettle-coroutines-runtime:test -PscalaTestVersion=<3.3.8\|3.9.0>` |
| **Full suite command** | `./gradlew check` (both Scala matrix legs) |
| **Estimated runtime** | A few minutes for the module set; full `blanket-gate.sh` for closing |

---

## Sampling Rate

- **After every task commit:** `./gradlew --offline :kettle-coroutines-runtime:test -PscalaTestVersion=3.9.0`
- **After every plan wave:** both legs (`-PscalaTestVersion=3.3.8` and `3.9.0`), plus
  `:kettle-runtime:checkRuntimePurity` to reconfirm the frozen-boundary claim
- **Before `/gsd:verify-work`:** full both-legs blanket gate — same Maven Central 429 caveat Phases
  62.1/62.2/63/65 are all independently blocked on; disclose the same way if it recurs, never force green
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 66-0X-0Y | TBD | TBD | COROUTINES-03 (SC1: `launch { ... }` with a Scala-constructed block executes correctly on a real JVM) | unit, real JVM | `./gradlew --offline :kettle-coroutines-runtime:test --tests "dev.kettle.coroutines.*ReverseBridge*"` | ❌ Wave 0 — permanent test file doesn't exist yet | ⬜ pending |
| 66-0X-0Y | TBD | TBD | COROUTINES-03 (SC2: bridge uses only stdlib `FunctionN`/`Continuation`/`IntrinsicsKt`, zero `checkRuntimePurity` relaxation) | structural | `grep` for non-stdlib imports in the new bridge file; `./gradlew --offline :kettle-runtime:checkRuntimePurity` stays green | ❌ Wave 0 | ⬜ pending |
| 66-0X-0Y | TBD | TBD | COROUTINES-03 (SC3: real `Deferred<T>.await()` consumable from Scala via existing `Future.fromSuspend`, correct result, real JVM) | unit, real JVM | same test file as SC1 | ❌ Wave 0 | ⬜ pending |
| 66-0X-0Y | TBD | TBD | COROUTINES-03 (multi-step continuation-chaining regression — Pattern 3 from research) | unit, real JVM | same test file, an explicit multi-suspend-call-in-one-block case | ❌ Wave 0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] A new, PERMANENT test file (e.g.
      `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/ReverseBridgeTest.scala`) — research's
      own spike proved the mechanism but was deleted (evidence-only); must be authored fresh, covering SC1
      (launch), SC3 (async + await via existing `Future.fromSuspend`), and the multi-step chaining pattern
      (Pattern 3) as an explicit regression case.
- [ ] The new bridge production file itself (name at planner's discretion) — does not exist yet; research
      proved the design in a throwaway test file only, never as production `src/main` code.
- [ ] A plain Scala wrapper for `launch`/`async` calling the already-proven, derivation-free 4-arg overload
      directly (no Kettle derivation of `BuildersKt` needed) — per the superseded-and-resolved CONTEXT.md
      decision (do NOT fix `DEFAULTBRIDGE-01`'s candidate-generation gap; disclose it as a residual instead).
- [ ] Framework install: none needed — JUnit 5 and the real kotlinc→Kettle→scalac→JVM harness are already
      wired in `kettle-coroutines-runtime` (Phase 65).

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
