---
phase: 53
slug: suspend-class-interface-members
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-09-24
---

# Phase 53 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 Jupiter (already pinned project-wide, `libs.junit.jupiter`) |
| **Config file** | none dedicated — existing `tasks.test { useJUnitPlatform() }` blocks in each module's `build.gradle.kts` |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.*Suspend*"` (unit/spec-level) |
| **Full suite command** | `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-compiler-plugin:test :kettle-testkit:test` |
| **Estimated runtime** | ~4-6 minutes |

---

## Sampling Rate

- **After every task commit:** Run the targeted `--tests` filter for the file(s) touched (quick run command above).
- **After every plan wave:** Run `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-compiler-plugin:test`
  (the three modules this phase's own `src/main` work is predicted to touch).
- **Before `/gsd:verify-work`:** The new end-to-end test class green on the default Scala leg at minimum, PLUS
  the new `ClassMemberSuspendRuntimeBackingTest` unit suite green — matching Phase 51/52's own "blanket
  both-legs gate reserved for Phase 55" precedent, since this phase is not predicted to touch
  `kettle-metadata-frontend`/`kettle-consumer*`/`kettle-gradle-plugin` `src/main` at all.
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 53-02-01 | 53-02 | 1 | SUSPEND-04 (SC1, concrete class member) | integration | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendClassMemberRuntimeRoundTripTest"` | ✅ | ✅ green |
| 53-02-01 | 53-02 | 1 | SUSPEND-04 (SC2, abstract interface member) | integration | same test class, additional `@Test`s | ✅ | ✅ green (1 disclosed finding -- Unit-returning member resumes with `kotlin.Unit`, a `kettle-runtime` adapter gap out of this phase's scope; see `53-GATE-EVIDENCE.md`) |
| 53-02-02 | 53-02 | 1 | SUSPEND-04 (SC3, interface default method) | integration | same test class, direct + override `@Test`s | ✅ | ✅ green |
| 53-02-02 | 53-02 | 1 | SUSPEND-04 (SC4, open/override virtual dispatch) | integration | same test class, subclass-dispatch `@Test`s | ✅ | ✅ green |
| 53-01-01, 53-01-02 | 53-01 | 0 | SUSPEND-04 (runtime-backing, new `SUSPEND_FORWARD` direct-root-patch spec) | unit (real-bytecode-backed) | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.classfile.ClassMemberSuspendRuntimeBackingTest"` | ✅ | ✅ green |
| 53-03-01 | 53-03 | 3 | SUSPEND-04 (mapper negative control + real-fixture measurement, value-class-mangled class member) | unit + integration | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest" :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendClassMemberRuntimeRoundTripTest"` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] A real, minimal compiled fixture (`javap`/ASM-confirmed) proving the "pure verification, zero new
      bytecode" expectation AND the `-jvm-default=all` interface-default-method shape — 53-01's Wave 0 Task 1
      measured this against a real fixture, confirmed (with the `Greeting$DefaultImpls` correction).
- [x] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — new
      spec-builder function mirroring `defaultForwardSpec`/`operatorAliasSpec`, producing a
      `RuntimeBackingKind.SUSPEND_FORWARD` spec from `classDef.methods.filter { it.isSuspend }` — shipped as
      `suspendMemberSpec`/`classMemberSuspendForwarder` in 53-01 Task 2.
- [x] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` — the
      `SUSPEND_FORWARD` branch's real implementation (verify-only), shipped in 53-01 Task 2.
- [x] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ClassMemberSuspendRuntimeBackingTest.kt`
      — created in 53-01 Task 2, 8/8 green.
- [x] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt` —
      created in 53-01 Task 1 (Wave 0 ground truth), extended by 53-02 (SC1-SC4 real-JVM proofs) and 53-03
      (value-class measurement).
- [x] A negative-control test confirming `SUSPEND_VALUE_CLASS_COMPOUNDING` fires for a value-class-mangled
      class-body suspend member — added in 53-03 Task 1, `SuspendMappingTest.kt`.
- [x] Framework install: none — every framework needed (JUnit 5, `ScalaOracle`, `KettleEmittedClasspath`,
      `ConsumerJarOracle`, `TastyInspector`) was already pinned and already used by precedent tests.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved — Phase 53 closed 2026-09-24, SUSPEND-04 Validated via `53-GATE-EVIDENCE.md`.
