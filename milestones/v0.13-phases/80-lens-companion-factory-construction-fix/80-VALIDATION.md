---
phase: 80
slug: lens-companion-factory-construction-fix
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-11
---

# Phase 80 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter (`libs.junit.jupiter`), via Gradle `useJUnitPlatform()` — already wired repo-wide |
| **Config file** | `kettle-tasty-emitter/build.gradle.kts` / `kettle-testkit/build.gradle.kts` (module-local `dependencies`/`tasks.test` blocks); no separate JUnit config file |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.ModuleFacadeRuntimeBackingTest" --tests "dev.kettle.emitter.ClassFileEditorTest"` |
| **Full suite command** | `./gradlew :kettle-tasty-emitter:test :kettle-testkit:test` (both Scala 3 matrix legs for `kettle-testkit` via `-Dkettle.scalaOracle.version=<3.9.0\|3.3.8>`) |
| **Estimated runtime** | ~90 seconds (quick), ~6 minutes (full, both legs) |

---

## Sampling Rate

- **After every task commit:** Run the quick run command above.
- **After every plan wave:** Run `./gradlew :kettle-tasty-emitter:test :kettle-testkit:test` (both Scala 3 matrix legs).
- **Before `/gsd:verify-work`:** Full suite must be green, both legs.
- **Max feedback latency:** ~90 seconds.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 80-W0-01 | 01 | 0 | PATHOF-01 | smoke/real-JVM diagnostic | live derive + `ClassFileFacts`/`javap` read of current `Path$.class` `super_class` | ❌ W0 | ⬜ pending |
| 80-W0-02 | 01 | 0 | PATHOF-01 | spike | isolated ASM+real-JVM spike for the chosen fourth-tier mechanism (reflection-based field read) against a hand-built `BiDiPathLensSpec`-shaped fixture | ❌ W0 | ⬜ pending |
| 80-01-01 | 01 | 1 | PATHOF-01 | unit | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.ModuleFacadeRuntimeBackingTest"` | ❌ W0 | ⬜ pending |
| 80-01-02 | 01 | 1 | PATHOF-01 | unit | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.ClassFileEditorTest"` | ❌ W0 | ⬜ pending |
| 80-01-03 | 01 | 1 | PATHOF-01 | smoke/real-JVM acceptance | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.Http4kConsumerProofTest"` (both legs) | ❌ W0 | ⬜ pending |
| 80-01-04 | 01 | 1 | PATHOF-01 (regression) | smoke/real-JVM regression | `./gradlew :kettle-testkit:test --tests "*Http4kConsumerProofTest*" --tests "*ArrowConsumerProofTest*"` | ✅ exists | ⬜ pending |
| 80-01-05 | 01 | 1 | PATHOF-01 (showcase) | manual/docs | `examples/consumer-showcase` README/`EventApi` updated to reflect the fix | N/A docs-only | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] Live derive + `ClassFileFacts`/`javap` read of the CURRENT (post-40.1) `Path$.class`'s `super_class` —
      confirms or refutes the research's HIGH-confidence prediction (`java.lang.Object`, unchanged by 40.1)
      before any fix code is written. Cheapest, highest-value first step.
- [ ] A small, isolated ASM+real-JVM spike proving the chosen fourth-tier mechanism (reflection-based private
      field read recommended; augmented-accessor fallback if that spike finds a blocker) works end-to-end
      against a hand-built fixture class shaped like `BiDiPathLensSpec` — BEFORE wiring it into
      `getterSourcedSuperInit`/`moduleClass`.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| `examples/consumer-showcase` README/`EventApi` reflect the fix | PATHOF-01 (SC4) | Docs-only check, not independently testable by a unit/smoke test | Confirm the README section ("Path lens -- still blocked, a NEW engine gap") is updated once SC1-3 are proven; update `EventApi` if the construction half of the gap is closed |

---

## Validation Sign-Off

- [ ] All tasks have automated verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 90s (quick), < 6min (full)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
