---
phase: 63
slug: unsigned-arithmetic-semantics
status: complete
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-29
---

# Phase 63 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), Kotlin test sources (`kettle-compiler-plugin/src/test/kotlin`), reusing `KettleEmittedClasspath`/`ScalaOracle` (real kotlinc→Kettle→scalac→JVM pipeline harness) |
| **Config file** | `kettle-compiler-plugin/build.gradle.kts` (root test task config; no separate JUnit config file) |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests "*UnsignedArithmetic*"` |
| **Full suite command** | `./gradlew :kettle-compiler-plugin:test :kettle-mapper:test :kettle-tasty-emitter:test` |
| **Estimated runtime** | A few minutes for the module set; full `blanket-gate.sh` for closing |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-compiler-plugin:test --tests "*UnsignedArithmetic*"`
- **After every plan wave:** `./gradlew :kettle-compiler-plugin:test :kettle-mapper:test :kettle-tasty-emitter:test`
- **Before `/gsd:verify-work`:** full both-legs blanket gate (matching Phase 62's own `62-GATE-EVIDENCE.md` precedent) — required even for a test-only phase, since this project's own discipline runs the full gate before any phase closes.
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 63-0X-0Y | TBD | TBD | UNSIGNED-01 (Shape 1: boundary-value comparison/division/remainder INSIDE a derived Kotlin function body, all four types) | acceptance, real kotlinc→Kettle→scalac→JVM | `./gradlew :kettle-compiler-plugin:test --tests "*UnsignedArithmetic*"` | ❌ Wave 0 — port `evidence/63-00-Spike.kt`'s shape-1 fixture into a permanent test class | ⬜ pending |
| 63-0X-0Y | TBD | TBD | UNSIGNED-01 (`+`/`-` regression, already representation-invariant) | acceptance, same class | same command | ❌ Wave 0 — same fixture covers this | ⬜ pending |
| 63-0X-0Y | TBD | TBD | UNSIGNED-01 (disclosed residual, NOT required by ROADMAP's literal text): Shape 2 sub-case (a) — direct-position Scala-native comparison stays broken by design | regression/documentation | N/A — disclose in closing gate evidence, do not attempt a fix | N/A | ⬜ pending |
| 63-0X-0Y | TBD | TBD | UNSIGNED-01 (disclosed already-working capability): Shape 2 sub-case (b) — nullable/generic/`Any`-position `.compareTo` dispatch already correct via Phase 62's own mechanism | acceptance, same class | same command | ❌ Wave 0 — small additional regression fixture, proving not building | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] A new (or extended) acceptance-test class porting `evidence/63-00-Spike.kt`'s three fixture groups
      (shape 1's eleven real boundary-value cases; shape 2's direct-position broken case as a
      DOCUMENTED/disclosed expectation, not a passing assertion of correctness; shape 2b's
      nullable-position correct-dispatch case) into the project's permanent test tree — the standalone
      spike itself was deleted after evidence capture per research's own "research only, zero
      production/test-tree footprint" discipline, so nothing exists yet to extend.
- [ ] Explicit, recorded confirmation (in the plan, not left implicit) that shape 2's direct-position
      sub-case is a genuine, permanent, by-design structural residual — not silently "fixed" and not
      silently omitted from the closing gate evidence's own disclosure section.
- [ ] No production-code gap was identified by research for either shape 1 or shape 2b — confirm the
      planner does not invent unnecessary production-code tasks for a phase research found is genuinely
      verification-only (matching Phase 61's own VALCLASS-06 precedent of a capability already half-shipped).
- [ ] Framework install: none needed — JUnit 5 and the `KettleEmittedClasspath`/`ScalaOracle` harness are
      already wired in `kettle-compiler-plugin`.

---

## Manual-Only Verifications

*None — every phase behavior has automated verification (real kotlinc/scalac/JVM ground-truth, matching
this project's own established ground-truth-first convention). The one deliberately-not-fixed residual
(shape 2 direct position) is verified by an explicit DOCUMENTED-broken test case, not a manual judgment
call.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-29
