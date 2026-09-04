---
phase: 10
slug: context-receivers-mirror-support
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-08-28
---

# Phase 10 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `test` task per module — already the project-wide standard |
| **Config file** | none dedicated — module-level `build.gradle.kts` `test { useJUnitPlatform() }` (unchanged by this phase) |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.<NewAcceptanceTestClass>"` (or `:kettle-tasty-emitter:test`/`:kettle-mapper:test` for lower-level unit tests) |
| **Full suite command** | `./gradlew build --continue` (both `-PscalaTestVersion=3.3.8` and `=3.8.4` legs) plus `:kettle-model:checkModelPurity` |
| **Estimated runtime** | ~5-6 minutes per leg (established this session) |

---

## Sampling Rate

- **Per task commit:** targeted `--tests` run for the new/changed test class(es).
- **Per wave merge:** full downstream gate (`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test
  :kettle-compiler-plugin:test :kettle-gradle-plugin:test`), both Scala matrix legs.
- **Phase gate:** full suite green (`./gradlew build --continue` both legs + `checkModelPurity`) before
  `/gsd:verify-work` — only the closing plan may mark CTXREC-01/MIRROR-01/PARITY-01 `[x]` in REQUIREMENTS.md.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|--------------------|-------------|--------|
| 10-01-01 | 01 | 1 | CTXREC-01 (IR ground truth) | unit (IR probe) | `./gradlew :kettle-compiler-plugin:test --tests "*ContextParameterIrProbeTest*"` | ❌ new | ⬜ pending |
| 10-01-02 | 01 | 1 | CTXREC-01 (real execution) | acceptance (real pipeline) | `./gradlew :kettle-compiler-plugin:test --tests "*ContextParameterAcceptanceTest*"` | ❌ new | ⬜ pending |
| 10-02-01 | 02 | 2 | MIRROR-01 | acceptance (real pipeline) | `./gradlew :kettle-compiler-plugin:test --tests "*MirrorAcceptanceTest*"` | ❌ new | ⬜ pending |
| 10-03-01 | 03 | 3 | PARITY-01 | manual (doc review) | n/a — reviewed by plan-checker/verifier reading the diff | n/a | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Task IDs are placeholders using the phase's expected wave shape (CTXREC-01 first since it's the harder new
mechanism, MIRROR-01 second as primarily verification, PARITY-01 last as closing bookkeeping) — the actual
planner-assigned task IDs supersede this table once plans exist.*

---

## Wave 0 Requirements

- [ ] `ContextParameterIrProbeTest.kt` (`kettle-compiler-plugin`) — freezes `IrParameterKind.Context`'s real
  name/order/kind shape as permanent constants (promoting this phase's research-time scratch probe to a real,
  permanent test) — covers CTXREC-01.
- [ ] `ContextParameterAcceptanceTest.kt` (`kettle-compiler-plugin`) — real pipeline, the `using`-clause shape
  and the mixed context+regular-params clause shape, EXECUTED (both implicit `given` auto-supply and explicit
  `using` application) — covers CTXREC-01.
- [ ] `MirrorAcceptanceTest.kt` (`kettle-compiler-plugin`) — `Mirror.Product`/`Mirror.Sum`/`derives`-equivalent
  derivation, including a generic case class and a nested sealed hierarchy — covers MIRROR-01.
- [ ] No new test framework/config needed — JUnit 5 + the existing `KettleCompilation`/`KettleEmittedClasspath`/
  `ScalaOracle` harnesses cover every shape this phase needs.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|--------------------|
| `FEATURE-PARITY.md` rows 132-135 and CTXREC-01 row/section accurately reflect the shipped behavior | PARITY-01 | Documentation accuracy, not a testable runtime behavior | Reviewer reads the diff against the real acceptance-test evidence cited in it |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies (CTXREC-01/MIRROR-01 both fully automated;
  PARITY-01 is the one legitimate manual-only doc-review item)
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (both new acceptance-test classes named above)
- [x] No watch-mode flags
- [x] Feedback latency < 90s (per-task targeted run); per-wave full-gate exceeds 30s by design, matching this
  project's established both-legs full-build convention
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-08-28 (derived from 10-RESEARCH.md's own Validation Architecture section)
