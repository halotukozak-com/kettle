---
phase: 61
slug: inner-class-of-generic-outer-value-class-in-generic-position
status: complete
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-29
---

# Phase 61 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5, via Gradle (`./gradlew`); matrix leg selected via `-PscalaTestVersion=3.3.8` for LTS, default omitted for latest |
| **Config file** | Root `build.gradle.kts` + per-module `build.gradle.kts` — no dedicated JUnit config file |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "*InnerClass*" --tests "*ValueClass*"` |
| **Full suite command** | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-consumer-support:test :kettle-compiler-plugin:test :kettle-testkit:test --rerun-tasks` (one matrix leg at a time, never concurrently) |
| **Estimated runtime** | ~5-8 minutes per leg for the module set; full `blanket-gate.sh` for closing, matching this project's own `KotlinToScala3Mapper.kt`/`Scala3TypeMapping.kt`-change precedent (wide blast radius by construction — both files are used by every type reference in the mapper) |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-mapper:test --tests "*InnerClass*" --tests "*ValueClass*"` (fast, mapper-scoped)
- **After every plan wave:** `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test --tests "*InnerClass*" --tests "*ValueClass*"` (real-compiler-backed, one matrix leg)
- **Before `/gsd:verify-work`:** full both-legs blanket gate (`scripts/blanket-gate.sh`) — required given `Scala3TypeMapping.kt`'s `toScala3()` (A10's fix location) is the single function every type reference in the mapper flows through
- **Max feedback latency:** ~60 seconds (targeted test filter)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 61-0X-0Y | TBD | 0 | INNER-02 (Wave 0: outer/inner type-param name-collision probe, Open Question 1) | ground-truth, real kotlinc compile | new fixture, extending `InnerClassIrProbeTest`'s idiom | ❌ W0 — new case needed | ⬜ pending |
| 61-0X-0Y | TBD | TBD | INNER-02 (promoted-type-parameter mapper rewrite; `GOuter$GInner` real JVM execution, no unchecked cast) | acceptance, real kotlinc + real scalac + real JVM | `./gradlew :kettle-compiler-plugin:test --tests "*InnerClassIrProbeTest*"` / `:kettle-testkit:test --tests "*InnerClassConsumerProofTest*"` | ✅ exists, needs the fix + a bare-`P`-returning-member fixture extension | ⬜ pending |
| 61-0X-0Y | TBD | TBD | INNER-02 (cross-front-end parity, promoted design) | differential, real kotlinc + real metadata read | `./gradlew :kettle-compiler-plugin:test --tests "*InnerClassDifferentialTest*"` | ✅ exists, flips once the fix lands | ⬜ pending |
| 61-0X-0Y | TBD | TBD | VALCLASS-06 (`class X : Interface<Concrete>`, IR-plugin-path, ROADMAP SC3's missing fixture) | acceptance, real kotlinc compile | new test, mirroring `ArrowEitherAcceptanceTest`'s idiom with a fully-concrete `Interface<Concrete>` shape | ❌ W0 — new case needed | ⬜ pending |
| 61-0X-0Y | TBD | TBD | VALCLASS-06 (`class X : Interface<Concrete>`, metadata path re-verify; `List<UserId>` refusal-consistency re-verify) | acceptance, real derived jar | `./gradlew :kettle-testkit:test --tests "*ValueClassConsumerProofTest*"` / `:kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*"` | ✅ both exist, re-run only | ⬜ pending |
| 61-0X-0Y | TBD | 0 | A10 (Wave 0: parameter-position primitive-in-override-position ground-truth spike, per Size/Risk Assessment) | ground-truth, real kotlinc + javap | new fixture (e.g. a `Comparator<Int>`-implementing class), javap-measured | ❌ W0 — new case needed | ⬜ pending |
| 61-0X-0Y | TBD | TBD | A10 (override-detection capability + boxing-trigger fix in `Scala3TypeMapping.kt`; `AppliedIntRepo.of()` real JVM execution, no `NoSuchMethodError`) | acceptance, real derived jar + real scalac + real JVM | `./gradlew :kettle-testkit:test --tests "*ValueClassConsumerProofTest*"` (the currently-recorded-not-asserted A10 block flips to a hard assertion) | ✅ exists (assertion currently soft), needs the fix + hardening | ⬜ pending |
| 61-0X-0Y | TBD | TBD | A10 (interaction with `NULLABLE_PRIMITIVE_BOXES`; zero golden-byte movement on every existing applied-generic-supertype fixture — `Handshake`/`MediaType`/`RoutingHttpHandler`/`Either.Left`) | regression | `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test --rerun-tasks --tests "*Handshake*" --tests "*MediaType*" --tests "*RoutingHttpHandler*" --tests "*Either*"` | ✅ existing suites | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] A real kotlinc-compile probe for outer/inner type-parameter name shadowing (`class GOuter<P> { inner
      class GInner<P> { ... } }`) — Open Question 1, extending `InnerClassIrProbeTest`'s fixture family.
      Decides whether the promoted-type-parameter design's collision case needs any implementation at all.
- [ ] A new `InnerClassIrProbeTest`/`InnerClassGroundTruthTest` fixture: a generic-outer inner class with a
      member that RETURNS the outer's captured type parameter bare (`fun outerValue(): P = p`) — the current
      `GENERIC_OUTER_FIXTURE` only string-concatenates it, which does not exercise ROADMAP SC1's literal
      "used without an unchecked cast" wording.
- [ ] A new `kettle-compiler-plugin` (IR-path) fixture for the literal `class X : Interface<Concrete>` shape
      (fully concrete type argument, not mixed with the class's own type param like `Either.Left`) — the one
      genuine gap in VALCLASS-06's "both example suites" (ROADMAP SC3) evidence.
- [ ] A10's own ground-truth spike: a real kotlinc-compiled, javap-measured fixture for a PARAMETER-position
      (not just return-position) primitive binding in an override (e.g. implementing `Comparator<Int>`),
      per the research's own explicit flag that this sub-shape is reasoned-by-symmetry, not yet measured.
- [ ] A real measurement of whether A10's new override-detection boxing trigger interacts correctly with the
      existing `NULLABLE_PRIMITIVE_BOXES` trigger when a position is both overriding AND nullable — unmeasured
      per research.
- [ ] Explicit, recorded resolution of Open Question 4 (same-module-only vs. full override detection for A10)
      before the fix is coded — research recommends full detection by default, same-module-only + an honest
      refuse as a documented fallback if wave budget cannot absorb it. This is a locked design decision for
      the plan to state explicitly, not leave implicit.
- [ ] Framework install: none needed — JUnit 5 already wired in every touched module.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (real kotlinc/scalac/JVM ground-truth + acceptance
tests, matching this project's own established ground-truth-first convention).*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-09-29
