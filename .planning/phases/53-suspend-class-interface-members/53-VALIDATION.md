---
phase: 53
slug: suspend-class-interface-members
status: draft
nyquist_compliant: false
wave_0_complete: false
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
| 53-0X-0Y | TBD | TBD | SUSPEND-04 (SC1, concrete class member) | integration | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendClassMemberRuntimeRoundTripTest"` (new) | ❌ W0 | ⬜ pending |
| 53-0X-0Y | TBD | TBD | SUSPEND-04 (SC2, abstract interface member) | integration | same new test class, additional `@Test` | ❌ W0 | ⬜ pending |
| 53-0X-0Y | TBD | TBD | SUSPEND-04 (SC3, interface default method) | integration | same new test class, direct + override `@Test`s | ❌ W0 | ⬜ pending |
| 53-0X-0Y | TBD | TBD | SUSPEND-04 (SC4, open/override virtual dispatch) | integration | same new test class, subclass-dispatch `@Test` | ❌ W0 | ⬜ pending |
| 53-0X-0Y | TBD | TBD | SUSPEND-04 (runtime-backing, new `SUSPEND_FORWARD` direct-root-patch spec) | unit (real-bytecode-backed) | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.classfile.ClassMemberSuspendRuntimeBackingTest"` (new) | ❌ W0 | ⬜ pending |
| 53-0X-0Y | TBD | TBD | SUSPEND-04 (mapper negative control, value-class-mangled class member) | unit | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` (extend) | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] A real, minimal compiled fixture (`javap`/ASM-confirmed) proving the "pure verification, zero new
      bytecode" expectation AND the `-jvm-default=all` interface-default-method shape — recommended as the
      first concrete step before any production code changes.
- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — new
      spec-builder function mirroring `defaultForwardSpec`/`operatorAliasSpec`, producing a
      `RuntimeBackingKind.SUSPEND_FORWARD` spec from `classDef.methods.filter { it.isSuspend }`.
- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` — the
      `SUSPEND_FORWARD` branch (lines 180-191) needs its real implementation (verify-only), replacing today's
      unconditional-skip placeholder.
- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ClassMemberSuspendRuntimeBackingTest.kt`
      — does not exist; mirrors `DefaultForwarderRuntimeBackingTest.kt`'s own structure.
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt` —
      does not exist; SC1-SC4's own real end-to-end proof, modeled on `SuspendAbiConstructionAcceptanceTest.kt`
      + `CoreSurfaceProofTest`'s `Greeter`/`EnglishGreeter` shape + a new base/subclass fixture for SC4.
- [ ] A negative-control test confirming `SUSPEND_VALUE_CLASS_COMPOUNDING` fires for a value-class-mangled
      class-body suspend member — new test method in `SuspendMappingTest.kt`.
- [ ] Framework install: none — every framework needed (JUnit 5, `ScalaOracle`, `KettleEmittedClasspath`,
      `ConsumerJarOracle`, `TastyInspector`) is already pinned and already used by precedent tests.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
