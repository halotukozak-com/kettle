---
phase: 83
slug: value-class-position-reach
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-13
---

# Phase 83 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5, via Gradle (`kettle-compiler-plugin` and `kettle-mapper` modules each have their own `test` task) |
| **Config file** | Root `build.gradle.kts` (per-module `build.gradle.kts` for test task wiring); `-PscalaTestVersion=<version>` overrides the single Scala leg from `gradle.properties`'s `kettleScalaLatestVersion` for one invocation. Note (corrected 2026-10-16): `kettleScalaLtsVersion` was bumped to match `kettleScalaLatestVersion` (both `3.9.0`) in commit `8c34f2c8` (2026-10-02), which collapsed CI's Scala 3 matrix to a single leg. The "alt leg 3.3.8" this document originally named here and below no longer exists in the real test matrix; it was stale carryover from before that bump, caught only during this phase's own closing gate. |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*" --tests "*ValueClassIrProbeTest*" --rerun` (and `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*" --rerun` for mapper-unit-level edits) |
| **Full suite command** | `./gradlew build --continue` (single leg, `kettleScalaLatestVersion` default — see note above) |
| **Estimated runtime** | ~30-60s per focused quick run; full suite per leg several minutes |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-compiler-plugin:test --tests "*ValueClass*" --rerun` (plus `:kettle-mapper:test` equivalent for mapper-unit-level edits)
- **After every plan wave:** `./gradlew build --continue` (single leg — see Test Infrastructure note)
- **Before `/gsd:verify-work`:** Full suite must be green (or every failure disclosed as pre-existing)
- **Max feedback latency:** ~60 seconds (quick run)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|--------------------|-------------|--------|
| 83-01-T1 | 01 | 1 | VALCLASS-09 (SC1) | RED: acceptance (new `ANY_POSITION_FIXTURE`), mapper-unit (`asAny` maps, `asT` control), IrProbe flips x2 | `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*" --rerun`; `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*" --tests "*ValueClassIrProbeTest*" --rerun` (both legs) | ❌ created by this task | ⬜ |
| 83-01-T2 | 01 | 1 | VALCLASS-09 (SC1) | GREEN: guard narrowed in `KotlinToScala3Mapper.kt` | `./gradlew :kettle-mapper:test --rerun`; compiler-plugin `*ValueClass*` + `*ResultValueClassRuntimeRoundTripTest*` both legs | ✅ after T1 | ⬜ |
| 83-01-T3 | 01 | 1 | VALCLASS-09 (SC2) | GREEN-first regression (no engine change) + stale doc/KDoc correction | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*" --rerun` (both legs) | ❌ created by this task | ⬜ |
| 83-02-T1 | 02 | 2 | VALCLASS-11 (SC3 + plain-nested side effect) | RED: acceptance flip + new plain-nested construction; mapper-unit flip + nested apply root type; Scala3TypeMappingTest flip (research-missed); emitter-unit nested spec | `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*" --tests "*Scala3TypeMappingTest*" --rerun`; `./gradlew :kettle-tasty-emitter:test --tests "*ValueClassRuntimeBackingSpecTest*" --rerun`; compiler-plugin `*ValueClassAcceptanceTest*` both legs | ❌/✅ mixed (new + flips) | ⬜ |
| 83-02-T2 | 02 | 2 | VALCLASS-11 (SC3) | GREEN: 3-site root-type patch | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test --rerun`; compiler-plugin `*ValueClass*` + `*ResultValueClassRuntimeRoundTripTest*` + `*UnsignedPrimitiveAcceptanceTest*` both legs | ✅ after T1 | ⬜ |
| 83-03-T1 | 03 | 3 | VALCLASS-11 (SC4 boxed positions) | RED + plain-nested control, then narrow `unrepresentableConstruct`/`unrepresentableReason` (measured, with fallback) | `./gradlew :kettle-mapper:test --rerun`; compiler-plugin `*ValueClassAcceptanceTest*` both legs | ❌ created by this task | ⬜ |
| 83-03-T2 | 03 | 3 | VALCLASS-11 (docs + phase gate) | full build (single leg) + doc greps | `./gradlew build --continue` | ✅ | ✅ |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky — filled in by the planner/executor as tasks land.*

---

## Wave 0 Requirements

- [ ] New acceptance test(s) in `ValueClassAcceptanceTest.kt` for SC1 (`asAny`-shaped fixture) and SC2 (Scala-side construction through a nullable position) — both patterns fully proven live in `83-RESEARCH.md`, ready to transcribe.
- [ ] New acceptance + unit test(s) for SC3's plain-nested-construction side effect (not named in VALCLASS-11 but proven broken/fixed by the same patch).
- [ ] Flip (not delete) the three existing stale "stays refused" assertions: `ValueClassIrProbeTest.kt` ×2 (SC1), `ValueClassAcceptanceTest.kt` ×1 + `ValueClassMappingTest.kt` ×1 (SC3).
- No new test framework/config needed — the existing `KettleEmittedClasspath`/`ScalaOracle` harness already covers every shape this phase needs.

---

## Scope Decision (planner, 2026-10-13)

In scope, beyond the literal requirement wording, because it shares the exact same fix:
- **Plain nested value-class construction from Scala** (no interface anywhere) — research reproduced the identical `NoSuchMethodError` the SC3 fix repairs. Tested in 83-02, disclosed in `docs/FEATURE_PARITY.md` "Known gaps ... found along the way" by 83-03.
- **Boxed-position nested+interface refusal** (`unrepresentableConstruct`/`unrepresentableReason` via `nestedValueClassChainHasInterfaceLevel`) — ROADMAP SC4 names this site and the helper only exists to mirror the direct-position guard 83-02 removes. NOT measured by research, so 83-03 Task 1 measures first and has an explicit fallback (keep the refusal, record a named residual, tick VALCLASS-11 PARTIAL).

Explicitly OUT of scope (every plan carries a scope guard):
- The `returnType.isTypeParameterRef` half of the SC1 guard (bare type-parameter return) — unmeasured, stays refused, documented as a named residual.
- `ValueClassRuntimeBacking.apply` verifying `box-impl` against real host bytes (research Open Question 2) — candidate follow-up tech debt.
- Nested value-class PROPERTY access from Scala (`Outer(5).i` → kotlinc `getI-K09Ub3g()I`) and nested value-class MEMBER-bridge descriptors — unmeasured; property/member position belongs to Phase 84 (VALCLASS-13).
- Own-type-parameter generic value classes — permanently out of this phase.

Research-missed stale assertions found during planning (both flipped, not deleted): `Scala3TypeMappingTest` `a nested value class with an interface-implementing intermediate level does not erase` (83-02) and `a single-level interface-implementing value class is representable, unlike a nested one` (83-03).

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification via the real derive→compile→JVM-invoke harness.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
