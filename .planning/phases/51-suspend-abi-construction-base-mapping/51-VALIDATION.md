---
phase: 51
slug: suspend-abi-construction-base-mapping
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-24
---

# Phase 51 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 Jupiter (already pinned project-wide, `libs.junit.jupiter`) |
| **Config file** | none dedicated — existing `tasks.test { useJUnitPlatform() }` blocks in `kettle-tasty-emitter/build.gradle.kts`, `kettle-mapper/build.gradle.kts` |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.*Suspend*"` and `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.*Suspend*"` |
| **Full suite command** | `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-model:test` |
| **Estimated runtime** | ~1-2 minutes (quick), ~5-8 minutes (full three-module suite) |

---

## Sampling Rate

- **After every task commit:** targeted `--tests` run for the file(s) touched (quick-run commands above).
- **After every plan wave:** `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-model:test`
  (the three modules this phase's own `src/main` work touches).
- **Before `/gsd:verify-work`:** full three-module suite green, PLUS one real-JVM-execution run of the SC3/SC4
  fixtures through `kettle-testkit` (rung-3, this project's own non-negotiable "measured, not typechecked"
  bar for any success criterion naming real execution).
- **Max feedback latency:** 60 seconds for per-task commands.

**Blanket gate scope note:** this phase touches only `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`
`src/main` (pure engine work, no `kettle-compiler-plugin`/`kettle-metadata-frontend`/`kettle-consumer*`/
`kettle-gradle-plugin` changes) — matching the "frozen-engine boundary" every v1.7 phase so far has
respected. The repo-wide both-legs blanket gate is NOT required for this phase's own gate; reserve it for
Phase 55's milestone-closing acceptance run.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| TBD | TBD | TBD | SUSPEND-02 (SC1) | golden-byte + real-scalac-readback | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.UnionReturnTypeShapeAcceptanceTest"` | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | SUSPEND-02 (SC1, positioning spike) | golden-byte + real-scalac-readback | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.TrailingUsingClauseGroundTruthTest"` | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | SUSPEND-02 (SC2) | unit (real-bytecode-backed) | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.classfile.SuspendRuntimeBackingTest"` | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | SUSPEND-02 (SC3) | integration (rung-3, real JVM execution) | `./gradlew :kettle-testkit:test --tests "*Suspend*PrimitiveReturn*"` | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | SUSPEND-02 (SC4) | integration + unit (refusal diagnostics) | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendCompoundingFeatureTest"` + `./gradlew :kettle-testkit:test --tests "*SuspendCompounding*"` | ❌ W0 | ⬜ pending |
| TBD | TBD | TBD | SUSPEND-02 (mapper) | unit | `./gradlew :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest"` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Exact task IDs/plan/wave finalized by the planner against the real plan split.*

---

## Wave 0 Requirements

- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/UnionReturnTypeShapeAcceptanceTest.kt` — new;
  the SC1 golden-byte + readback proof for the new `ORtype` writer.
- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TrailingUsingClauseGroundTruthTest.kt` — new;
  settles the `SPLITCLAUSE`-placement open question before the mapper is wired (modeled on
  `ContextParameterGroundTruthTest.kt`/`IntersectionBoundShapeAcceptanceTest`).
- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/SuspendRuntimeBacking.kt` — new; the
  new `RuntimeBackingKind.SUSPEND_FORWARD` sibling to `DefaultForwarderRuntimeBacking.kt`.
- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/SuspendRuntimeBackingTest.kt` — new;
  mirrors `DefaultForwarderRuntimeBackingTest.kt`'s own structure.
- [ ] `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt` — new; mirrors
  `ContextParameterMappingTest.kt`'s own structure for the new `isSuspend`-gated mapper branch.
- [ ] `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendCompoundingFeatureTest.kt` — new; SC4's three
  named-combination measurements (pass-or-refuse).
- [ ] A new real-JVM-execution fixture in `kettle-testkit` exercising `suspend fun answer(): Int` — SC3's own
  acceptance mechanism; no existing fixture in `examples/consumer-showcase` or `kettle-testkit` exercises
  `suspend fun` at all.
- [ ] Framework install: none — JUnit 5, `kctfork`, `ScalaOracle`/`Scala3TastyEmitter` test support are all
  already pinned and already used by the exact precedent tests this phase's new tests are modeled on.

---

## Manual-Only Verifications

*None — all phase success criteria (SC1-SC4) have automated, real-bytecode/real-JVM-backed verification
paths per `51-RESEARCH.md`'s Validation Architecture section.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (7 new test/source files listed above)
- [x] No watch-mode flags
- [x] Feedback latency < 60s for the per-task commands
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved at planning time 2026-09-24 (pending real plan split from the planner)
