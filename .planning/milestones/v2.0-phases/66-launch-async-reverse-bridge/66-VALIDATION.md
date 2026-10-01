---
phase: 66
slug: launch-async-reverse-bridge
status: gate-pending
nyquist_compliant: true
wave_0_complete: true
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
| 66-01-01 | 66-01 | 1 | COROUTINES-03 (SC1/SC3 RED — permanent `ReverseBridgeTest.scala` + shared `TestCoroutines.scala` helpers) | unit, real JVM | `./gradlew --offline :kettle-coroutines-runtime:compileTestScala` (MUST fail, errors naming only `ReverseSuspendBlock`/`launch`/`async`) | ✅ `ReverseBridgeTest.scala`, `TestCoroutines.scala` | ✅ red as expected (commit `08c63508`) |
| 66-01-02 | 66-01 | 1 | COROUTINES-03 (SC1 launch + SC3 async/await GREEN — `ReverseSuspendBlock`, `Builders.scala`) | unit, real JVM, both legs | `./gradlew --offline :kettle-coroutines-runtime:test` (`ReverseBridgeTest`), both `-PscalaTestVersion` legs | ✅ `ReverseSuspendBlock.scala`, `Builders.scala` | ✅ green, both legs, 16/16 (commit `e76fee4b`) |
| 66-02-01 | 66-02 | 2 | COROUTINES-03 (multi-step continuation-chaining RED — permanent `SuspendChainTest.scala`) | unit, real JVM | `./gradlew --offline :kettle-coroutines-runtime:compileTestScala` (MUST fail, errors naming only `suspendThen`) | ✅ `SuspendChainTest.scala` | ✅ red as expected (commit `09fef43a`) |
| 66-02-02 | 66-02 | 2 | COROUTINES-03 (multi-step continuation-chaining GREEN — generic `suspendThen[A, T]`) | unit, real JVM, both legs | `./gradlew --offline :kettle-coroutines-runtime:test` (`SuspendChainTest`), both legs | ✅ `SuspendChain.scala` | ✅ green, both legs, 22/22 (commit `73df9d84`) |
| 66-03-01 | 66-03 | 3 | COROUTINES-03 (frozen boundary; SC2 stdlib-only structural proof; targeted both-legs offline runs) | integration (Gradle build-level) + structural (`javap`) | `git diff --stat` against `kettle-runtime/`/mapper/emitter/consumer `src/main`; `javap -c -p` zero-`kotlinx` scan; `./gradlew --offline :kettle-runtime:check :kettle-coroutines-runtime:check` both legs | ✅ `evidence/66-03-frozen-boundary.txt` | ✅ green, both legs (commit `34fa5436`) |
| 66-03-02 | 66-03 | 3 | COROUTINES-03 (both-legs blanket gate + `66-GATE-EVIDENCE.md`) | full-suite regression (`./gradlew check`, both legs, ephemeral worktrees) | `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` (two attempts) | ✅ `evidence/66-03-blanket-gate.txt`, `66-GATE-EVIDENCE.md` | ⚠️ gate PENDING (environmental: Maven Central 429) — zero Phase 66 file implicated; a separate, non-blocking `ReverseBridgeTest` timing flake classified (CPU-contention-triggered, not a Phase 66 defect); this task's own verify command (`grep -c "^### Verdict:"`) itself green (commit `f5348f26`) |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky/environmental*

---

## Wave 0 Requirements

- [x] A new, PERMANENT test file — `ReverseBridgeTest.scala` covers SC1 (launch), SC3 (async + await via
      existing `Future.fromSuspend`), and `SuspendChainTest.scala` covers the multi-step chaining pattern
      (Pattern 3) as an explicit regression case. — built 66-01/66-02.
- [x] The new bridge production files — `ReverseSuspendBlock.scala` (the stdlib-only `Function2`
      erased-invoke bridge) and `SuspendChain.scala` (the generic `suspendThen[A, T]` chaining helper). —
      built 66-01/66-02.
- [x] A plain Scala wrapper for `launch`/`async` calling the already-proven, derivation-free 4-arg overload
      directly (no Kettle derivation of `BuildersKt` needed) — `Builders.scala`, per the
      superseded-and-resolved CONTEXT.md decision; `DEFAULTBRIDGE-01`'s own candidate-generation gap not
      fixed, disclosed as a residual instead (`66-GATE-EVIDENCE.md`'s own Structurally open #1). — built
      66-01.
- [x] Framework install: none needed — JUnit 5 and the real kotlinc→Kettle→scalac→JVM harness were already
      wired in `kettle-coroutines-runtime` (Phase 65). — confirmed true, no framework install was needed
      anywhere in the phase.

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

**Closing status (2026-09-30):** All 6 tasks across 66-01..66-03 verified, 5/6 unconditionally green (both
legs where applicable), 1/6 (`66-03-02`, the both-legs blanket gate) `PENDING (environmental: Maven Central
429)` — the same external condition independently blocking Phases 62.1/62.2/63/65's own closing gates
today. A separate, non-blocking `ReverseBridgeTest` timing flake (CPU-contention-triggered kotlinx
suspend-intrinsic early-resume race, alternating legs across both gate attempts, clean on both legs in this
plan's own lighter-load targeted runs) was also classified and disclosed, not a Phase 66 code defect. See
`66-GATE-EVIDENCE.md` for the full SC1-SC3 verdicts (all PASS, pre-gate) and the gate's own two-attempt
disclosure. `status: gate-pending` (not `complete`) per this project's own "measured, not forced"
bookkeeping discipline — `COROUTINES-03` stays Pending in `REQUIREMENTS.md` until the blanket gate itself
runs clean.
