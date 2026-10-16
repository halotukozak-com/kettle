---
phase: 84
slug: value-class-member-property-ctor-param-reach
status: closed
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-16
closed: 2026-10-16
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
| 84-01-T1 | 84-01 | 1 | VALCLASS-13 (property read/write + ctor-param) | RED: acceptance (`ValueClassMemberPositionAcceptanceTest.kt`: `class Box(val m: Meters) { var mutM: Meters = m }`, Scala reads `b.m`, writes `b.mutM`, reads a data-class property), mapper-unit (`ValueClassMappingTest.kt`) | `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*" --rerun`; `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassMemberPositionAcceptanceTest*" --rerun` | ✅ created | ✅ |
| 84-01-T2 | 84-01 | 1 | VALCLASS-13 (property read/write + ctor-param) | GREEN: opt-in `eraseValueClass` erasure in `KPropertyDecl.map` + `mapClassDef`/`mapEnumClass`'s primary-ctor-param mapping | `./gradlew :kettle-mapper:test --rerun`; compiler-plugin `*ValueClass*` + `*ValueClassMemberBridgeAcceptanceTest*` (zero regression) | ✅ | ✅ |
| 84-01-T3 | 84-01 | 1 | VALCLASS-13 (generality sweep) | Measure 5 adjacent shapes (interface property, nullable property, parameterised enum, top-level property, object property); pin the 2 in-scope-working ones, record the rest | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassMemberPositionAcceptanceTest*" --rerun` | ✅ | ✅ |
| 84-02-T1 | 84-02 | 1 | VALCLASS-13 (member-fn-param, mangled-name dispatch) | RED: acceptance (`ValueClassMangledMemberAcceptanceTest.kt`: `b.lengthPlusOne(x)` dispatch on a mangled host method name), confirm `SuspendClassMemberRuntimeRoundTripTest`'s existing non-suspend-twin assertions stay green | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassMangledMemberAcceptanceTest*" --tests "*SuspendClassMemberRuntimeRoundTripTest*" --rerun` | ✅ created | ✅ |
| 84-02-T2 | 84-02 | 1 | VALCLASS-13 (member-fn-param, mangled-name dispatch) | GREEN: new `RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE` plus shared `ClassMemberTable.mangledCandidates`, patching a plain-name-to-mangled-name forwarder onto an ordinary class's own root | `./gradlew :kettle-tasty-emitter:test --rerun`; compiler-plugin `*ValueClass*` full selection | ✅ | ✅ |
| 84-02-T3 | 84-02 | 1 | VALCLASS-13 (delegated-property fallback) | GREEN: `PlainAccessorRuntimeBacking` resolves a delegated property's mangled getter/setter as a fallback | `./gradlew :kettle-tasty-emitter:test --rerun` | ✅ | ✅ |
| 84-03-T1 | 84-03 | 2 | VALCLASS-13 (construction) | RED: re-measure the hidden constructor on kotlinc 2.4.20; construction + delegated-property fixtures | `./gradlew :kettle-mapper:test --rerun`; `./gradlew :kettle-tasty-emitter:test --rerun` | ✅ created | ✅ |
| 84-03-T2 | 84-03 | 2 | VALCLASS-13 (construction) | GREEN: `Scala3ClassDef.valueClassErasedCtor` marker, `RuntimeBackingSpec.erasedCtorDescriptor`, `ClassFileEditor.widenToPublic` — verify-before-widen access-flag rewrite | `./gradlew :kettle-mapper:test --rerun`; `./gradlew :kettle-tasty-emitter:test --rerun`; compiler-plugin `*ValueClass*` full selection | ✅ | ✅ |
| 84-04-T1 | 84-04 | 3 | VALCLASS-13 (docs + stale KDoc) | `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` corrected from "unmeasured"/"only top-level functions ship" to the measured boundary; `SuspendClassMemberRuntimeRoundTripTest`'s KDoc corrected (comment-only) | `grep` sweep for stale claims; `./gradlew :kettle-compiler-plugin:test --tests "*SuspendClassMemberRuntimeRoundTripTest*" --rerun` | ✅ | ✅ |
| 84-04-T2 | 84-04 | 3 | VALCLASS-13 (closing gate + tick) | Full single-leg build gate; VALCLASS-13 ticked Complete; ROADMAP/STATE hand-edited | `./gradlew build --continue`; `./gradlew :kettle-compiler-plugin:test :kettle-mapper:test :kettle-tasty-emitter:test --rerun` | ✅ | ✅ |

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

## Scope Decision

The following residuals, surfaced during 84-01/84-02/84-03's own generality sweeps and scope guards, are
explicitly out of scope for this phase. Each is named with its measured-or-unmeasured label in
`docs/FEATURE_PARITY.md`'s Deferred table (commit `32b157df`), not left as a blanket claim:

- **Interface's own abstract value-class-typed property getter** — measured BROKEN (`NoSuchMethodError`
  naming the plain, un-mangled getter; the real accessor is kotlinc's own name-mangled `getM-<hash>()D`).
  Neither `VALUE_CLASS_ERASURE_BRIDGE` (scoped `!classDef.isTrait`) nor `PlainAccessorRuntimeBacking`'s
  fallback (concrete-class-root only) covers it. Surfaced independently by 84-01's and 84-02's own sweeps,
  confirmed still uncovered by 84-03's production diff.
- **Interface default (concrete-bodied) member functions, and abstract/open-override member functions** —
  unmeasured; `VALUE_CLASS_ERASURE_BRIDGE`'s own filter excludes an abstract member and a trait host by
  construction.
- **Nested-class members, properties, and constructor parameters** — unmeasured; `RuntimeBackingSpec.kt`'s
  `nestedSpecsFor` never calls into the erasure-bridge or constructor-widening spec logic for a nested class.
- **Member extension functions (a member with its own receiver)** — unmeasured; excluded by
  `receiverParam == null` in the erasure-bridge's own filter.
- **A value-class-erased constructor parameter that also carries a default value** — unmeasured; not
  exercised by any fixture in this phase.
- **Abstract/sealed hosts with a value-class-erased constructor parameter** — deliberately excluded from
  constructor widening by construction (`!it.isAbstract && !it.isSealed`); not a residual, since nothing a
  real `new` could call on such a host anyway.
- **Top-level and object/companion value-class-typed properties** — deliberately untouched by design (the
  call site was never edited, protecting already-working boxed consumption such as
  `kotlin.time.Duration.ZERO`); whether a NEW such property's boxed access round-trips end-to-end was not
  itself measured in this phase.
- **A parameterised enum's value-class ctor-param/property executing on a real JVM** — typechecks correctly
  (the erasure fix applies); execution hits a PRE-EXISTING, value-class-UNRELATED `EnumRuntimeBacking`
  limitation (no parameterised enum case has runtime-accessor backing yet, for any property type) — not a
  value-class defect, so not fixed here.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** closed — Phase 84 gate PASS (`84-GATE-EVIDENCE.md`), all per-task verification green.
