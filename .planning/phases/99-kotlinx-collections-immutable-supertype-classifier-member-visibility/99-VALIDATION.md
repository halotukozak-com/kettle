---
phase: 99
slug: kotlinx-collections-immutable-supertype-classifier-member-visibility
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-23
---

# Phase 99 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 via Gradle; direct JVM-side assertions for `kettle-metadata-frontend`'s own unit-level regression fixture (mirrors `MetadataClassExtractionTest.kt`'s existing pattern); `ScalaOracle`/`ConsumerJarOracle` real scalac 3.9.0 (`-Werror`) + real JVM execution for the kotlinx-collections-immutable real-library proof |
| **Config file** | None dedicated. The new synthetic fixture (`BareListSupertype`/`BareSetSupertype`/`ExplicitOverrideOnBareListSupertype`) lives in the EXISTING `kettle-testkit/src/coreFixture/kotlin/kettle/core/` source set (already wired via `coreFixtureJar` — zero new Gradle configuration) |
| **Quick run command** | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataClassExtraction*" --rerun` (fix + unit fixture) / `./gradlew :kettle-testkit:test --tests "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*" --rerun` (real-jar proof flip) |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| **Estimated runtime** | Quick commands: well under 5 minutes each. Full suite: comparable to Phase 98's measured baseline. |

---

## Sampling Rate

- **After every task commit:** the quick run command for the layer the task touches.
- **After every plan wave:** both quick commands, plus `./gradlew :kettle-mapper:test --tests "*Scala3TypeMapping*"` (confirm `BUILTINS`/`unrepresentableReason` genuinely untouched — this phase should produce a zero-diff on that file).
- **Before `/gsd:verify-work`:** full suite (fresh, `~/.kettle/consumer-cache` cleared) must be green.
- **Max feedback latency:** ~900 seconds (full suite).

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 99-01-xx | — | 0 | COLL-01 (SC2) | unit | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataClassExtraction*"` (BareListSupertype/BareSetSupertype generalization) | ❌ W0 | ⬜ pending |
| 99-01-xx | — | 0 | COLL-01 (SC3) | unit | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataClassExtraction*"` (explicit-override stability control) | ❌ W0 | ⬜ pending |
| 99-0x-xx | — | — | COLL-01 (SC1) | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*" --rerun` | ✅ (flip 2 pinned-gap tests) | ⬜ pending |
| 99-0x-xx | — | — | COLL-01 (SC3, explicit members unaffected) | real-library consumer proof | same command | ✅ (BuilderProbe/MapProbe `put`) | ⬜ pending |
| 99-0x-xx | — | — | COLL-01 (SC4, both legs) | real-library consumer proof | same command | ✅ (single leg currently, 3.9.0==3.9.0) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*(Exact task IDs assigned by gsd-planner; mirrors 99-RESEARCH.md's "Phase Requirements → Test Map" and "Wave 0 Gaps".)*

---

## Wave 0 Requirements

- [ ] New synthetic fixture source in `kettle-testkit/src/coreFixture/kotlin/kettle/core/` (e.g. `CollectionSupertypes.kt`): `BareListSupertype<E> : List<E>`, `BareSetSupertype<E> : Set<E>`, `ExplicitOverrideOnBareListSupertype<E> : List<E> { override val size: Int }` — reuses `coreFixtureJar`, zero new Gradle wiring.
- [ ] New test methods in `MetadataClassExtractionTest.kt` (or a sibling test class) asserting: `List`/`Set` present in `superInterfaces` with zero "unresolved supertype classifier" diagnostic (generalization, 2 classifiers the real library doesn't itself exercise), and the explicit-override stability control stays a single correctly-overriding property.
- [ ] `KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`'s 2 existing pinned-gap tests flipped to real value assertions (plan-time edit to an existing file, mirroring Phase 95/97/98's precedent).
- [ ] `docs/FEATURE_PARITY.md`'s kotlinx-collections-immutable Known-gap bullet (~lines 390-413) closed for the supertype-classifier mechanism, while PRESERVING the still-open, still-separate `CharSequence`/`Function1` upcast residual note (out of this phase's scope).

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 900s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-23 (research-derived, orchestrator-transcribed per `kettle-gsd-phase-workflow`)
