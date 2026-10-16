---
phase: 84
slug: value-class-member-property-ctor-param-reach
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-16
---

# Phase 84 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5, via Gradle (`kettle-compiler-plugin` and `kettle-mapper` modules each have their own `test` task) |
| **Config file** | Root `build.gradle.kts` + per-module `build.gradle.kts`; Scala leg comes from `gradle.properties`'s `kettleScalaLatestVersion`/`kettleScalaLtsVersion`, both `3.9.0` — a SINGLE leg. Do NOT add a `-PscalaTestVersion=3.3.8` second leg: that leg was retired project-wide on 2026-10-02 (commit `8c34f2c8`), caught and corrected during Phase 83's own closing gate. |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClass*"` (plus `:kettle-mapper:test --tests "*ValueClassMappingTest*"` for mapper-unit-level edits) |
| **Full suite command** | `./gradlew build --continue` (single leg) |
| **Estimated runtime** | ~15-30s per focused quick run (measured during research); full suite several minutes |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-compiler-plugin:test --tests "*ValueClass*"` (plus `:kettle-mapper:test --tests "*ValueClassMappingTest*"` for mapper-unit-level edits)
- **After every plan wave:** `./gradlew build --continue` (single leg)
- **Before `/gsd:verify-work`:** Full suite must be green (or every failure disclosed as pre-existing, per `kettle-gsd-phase-workflow`'s gate-evidence convention — see Phase 83's own `83-GATE-EVIDENCE.md` for the established pattern and baseline)
- **Max feedback latency:** ~30 seconds (quick run)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|--------------------|-------------|--------|
| 84-0X-T1 | TBD | TBD | VALCLASS-13 (property read/write + ctor-param) | RED: acceptance (`class Box(val m: Meters) { var mutM: Meters = m }`, Scala reads `b.m`, writes `b.mutM`, constructs `Box(Meters(x))`), mapper-unit (`KPropertyDecl.map`/`mapClassDef`'s ctor-param mapping now call `tableStakesValueClassUnderlying`) | `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*" --rerun`; `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*" --rerun` | ❌ created by this task | ⬜ |
| 84-0X-T2 | TBD | TBD | VALCLASS-13 (property read/write + ctor-param) | GREEN: shared erasure-declaration fix in `KPropertyDecl.map` + `mapClassDef`/`mapEnumClass`'s primary-ctor-param mapping | `./gradlew :kettle-mapper:test --rerun`; compiler-plugin `*ValueClass*` + `*ValueClassMemberBridgeAcceptanceTest*` (zero regression) | ✅ after T1 | ⬜ |
| 84-0X-T3 | TBD | TBD | VALCLASS-13 (delegated-property + enum-ctor-param follow-up) | RED→GREEN: `val m: Meters by lazy { ... }` fixture (Open Question 2) and an enum-with-value-class-ctor-param fixture (Pitfall 1, `mapEnumClass`'s own separately-coded block) to confirm the fix generalizes | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*" --rerun` | ❌ created by this task | ⬜ |
| 84-0Y-T1 | TBD | TBD | VALCLASS-13 (member-fn-param, mangled-name dispatch) | RED: acceptance (`b.lengthPlusOne(x)` dispatch on a mangled host method name), confirm `SuspendClassMemberRuntimeRoundTripTest`'s existing non-suspend-twin assertions stay green (regression, not a flip) | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*" --tests "*SuspendClassMemberRuntimeRoundTripTest*" --rerun` | ❌ created by this task; ✅ existing regression test | ⬜ |
| 84-0Y-T2 | TBD | TBD | VALCLASS-13 (member-fn-param, mangled-name dispatch) | GREEN: new `RuntimeBackingKind` (sibling of `OPERATOR_ALIAS`/`DIRECT_BOX_BRIDGE`) patching a plain-name-to-mangled-name forwarder onto an ordinary class's own root for a value-class-typed member-function parameter | `./gradlew :kettle-tasty-emitter:test --rerun`; compiler-plugin `*ValueClass*` full selection | ✅ after T1 | ⬜ |
| 84-0Z-T1 | TBD | TBD | VALCLASS-13 (docs + phase gate) | `docs/FEATURE_PARITY.md` line ~238 corrected from "unmeasured" to the measured boundary; full single-leg build gate | `./gradlew build --continue` | ✅ | ⬜ |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky — filled in by the planner/executor as tasks land. Plan/wave numbers are TBD pending the planner's own split (research recommends at least 2 plans/waves: the shared property/ctor-param erasure fix, and the separate member-function-parameter mangled-name forwarder mechanism — conflating them risks under- or over-scoping per the research's own recommendation.)*

---

## Wave 0 Requirements

- [ ] New acceptance test(s) in `ValueClassAcceptanceTest.kt` (or a new file in the same package) for: property read, property write, constructor-parameter construction, and member-function-parameter dispatch — all four patterns fully proven live in `84-RESEARCH.md`'s own measurement session, ready to transcribe.
- [ ] New mapper-unit-level assertion(s) in `ValueClassMappingTest.kt` confirming `KPropertyDecl.map` and `mapClassDef`'s ctor-param mapping now erase a table-stakes value class.
- [ ] A delegated-property fixture (`val m: Meters by lazy { ... }`) to close Open Question 2 before declaring the property fix general.
- [ ] An enum-with-value-class-ctor-param fixture to close Pitfall 1 (`mapEnumClass`'s own, separately-coded ctor-param block) before declaring the constructor-parameter fix general.
- No new test framework/config needed — the existing `KettleEmittedClasspath`/`ScalaOracle` harness already covers every shape this phase needs (same harness used for every measurement in `84-RESEARCH.md`).

---

## Scope Notes (from research, for the planner)

- All four measured shapes are **genuinely broken** (confirmed via real `NoSuchMethodError` on a real JVM), not merely unmeasured — this phase is a real fix, not just a measurement-and-document exercise like Phase 83's SC2 turned out to be.
- Three shapes (property read, property write, constructor-parameter) share ONE root cause: `KPropertyDecl.map` and `mapClassDef`'s/`mapEnumClass`'s primary-ctor-param mapping never call `tableStakesValueClassUnderlying` the way `KFunctionDecl.map` already does. `PlainAccessorRuntimeBacking`'s injected forwarders are already correctly erased, so this fix is likely TASTY-declaration-only — no runtime-backing mechanism change expected for these three shapes.
- The fourth shape (member-function parameter) is a **structurally different, bigger fix**: the parameter type is already correctly erased in TASTY, but kotlinc mangles the host method name (e.g. `lengthPlusOne` → `lengthPlusOne-WBzxQrk`), and no existing `RuntimeBackingKind` patches a plain-name-to-mangled-name forwarder onto an ORDINARY class's own root (only a value class's own members and module/top-level facades have this today). This needs a new `RuntimeBackingKind`.
- Three Open Questions remain for the planner/executor to trace before finalizing task-level detail (see `84-RESEARCH.md`'s own "Open Questions" section): (1) why `CaseClassRuntimeBacking`'s injected accessor already lands on the correct erased descriptor despite apparently using the unerased type directly, (2) whether `PlainAccessorRuntimeBacking`'s Java-bean-getter fallback (delegated properties) also gets the fix, (3) the exact `RuntimeBackingSpec.kt` code path that decides an ordinary class member needs no backing spec today (must be traced before wiring in the new `RuntimeBackingKind`).
- Zero regression guard: `ValueClassMemberBridgeAcceptanceTest.kt`'s existing Duration/Distance shapes (a value class's OWN member functions, a different mechanism — `VALUE_CLASS_MEMBER_BRIDGE`) must stay green and unmodified.
- No stale "stays refused" test assertions exist for these three/four shapes anywhere in `ValueClassMappingTest.kt`/`ValueClassIrProbeTest.kt`/`ValueClassAcceptanceTest.kt` (grepped during research, zero hits) — this is genuinely new test-writing ground, not assertion-flipping like most of Phase 83's work.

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
