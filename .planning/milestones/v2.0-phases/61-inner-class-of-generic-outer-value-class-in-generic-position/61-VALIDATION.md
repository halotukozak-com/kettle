---
phase: 61
slug: inner-class-of-generic-outer-value-class-in-generic-position
status: complete
nyquist_compliant: true
wave_0_complete: true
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
| 61-01-01 | 61-01 | 1 | VALCLASS-06 (`class X : Interface<Concrete>`, IR-plugin-path, ROADMAP SC3's missing fixture) | acceptance, real kotlinc + real scalac + real JVM | `./gradlew :kettle-compiler-plugin:test --tests "*AppliedParentAcceptanceTest*"` | ✅ `AppliedParentAcceptanceTest.kt` (new) | ✅ green |
| 61-01-02 | 61-01 | 1 | VALCLASS-06 (`class X : Interface<Concrete>`, metadata path re-verify; `List<UserId>` refusal-consistency re-verify) | acceptance, real derived jar | `./gradlew :kettle-testkit:test --tests "*ValueClassConsumerProofTest*"` / `:kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*"` | ✅ re-run, both green | ✅ green |
| 61-02-01 | 61-02 | 1 | INNER-02 (Wave 0: outer/inner type-param name-collision probe, Open Question 1) | ground-truth, real kotlinc compile | `./gradlew :kettle-compiler-plugin:test --tests "*InnerClassIrProbeTest*"` (`SHADOWED_TYPE_PARAM_FIXTURE`) | ✅ `InnerClassIrProbeTest.kt` (extended) | ✅ green (kotlinc ACCEPTS the shadowing source — DECISION collision-handling: needs a rename/substitution pass) |
| 61-02-02 | 61-02 | 1 | INNER-02 (Wave 0: bare-outer-type-param-return ground truth, ROADMAP SC1's literal wording) | ground-truth, real kotlinc compile | `./gradlew :kettle-compiler-plugin:test --tests "*InnerClassIrProbeTest*"` (`GENERIC_OUTER_BARE_RETURN_FIXTURE`) | ✅ `InnerClassIrProbeTest.kt` (extended) | ✅ green (DECISION bare-return fixture: pre-existing dangling `KTypeRef.typeParameter` reference, closed by the promotion) |
| 61-03-01 | 61-03 | 1 | A10 (Wave 0: parameter-position primitive-in-override-position ground-truth spike, per Size/Risk Assessment) | ground-truth, real kotlinc + javap | `./gradlew :kettle-compiler-plugin:test --tests "*GenericOverrideBoxingGroundTruthTest*"` | ✅ `GenericOverrideBoxingGroundTruthTest.kt` (new) | ✅ green (DECISION parameter-position: needs a distinct, narrower rule than return position) |
| 61-03-02 | 61-03 | 1 | A10 (Wave 0: nullable-interaction measurement, cross-jar detection-scope feasibility, Open Question 4) | ground-truth + code-reading, real javap + `ClasspathIndex` inspection | evidence file `evidence/61-03-a10-wave0-ground-truth.txt` (5 `DECISION` lines) | ✅ evidence committed | ✅ green (DECISION detection-scope: FULL, feasible with zero new classpath-resolution capability) |
| 61-04-01 | 61-04 | 2 | INNER-02 (promoted-type-parameter mapper rewrite, RED-then-GREEN) | TDD, `kettle-mapper` unit | `./gradlew :kettle-mapper:test --tests "*InnerClassMappingTest*"` | ✅ `KotlinToScala3Mapper.kt`/`InnerClassMappingTest.kt` | ✅ green (real RED-then-GREEN via `git stash`, 7/7) |
| 61-04-02 | 61-04 | 2 | INNER-02 (real-compiler proof: IR extraction, cross-front-end parity, real derived jar + real JVM execution, no unchecked cast) | acceptance + differential, real kotlinc + real scalac + real JVM | `./gradlew :kettle-compiler-plugin:test --tests "*InnerClassIrProbeTest*" --tests "*InnerClassDifferentialTest*"` / `:kettle-testkit:test --tests "*InnerClassConsumerProofTest*"` | ✅ all extended/flipped | ✅ green (both legs; zero golden movement, `GOLDEN-MOVEMENT: none`) |
| 61-05-01 | 61-05 | 3 | A10 (model the override-boxing signal, detect on the IR front-end) | unit + extraction, real IR compile | `./gradlew :kettle-compiler-plugin:test --tests "*OverrideBoxingIrExtractionTest*"` | ✅ `KotlinDecls.kt`/`IrModuleExtractor.kt`/`OverrideBoxingIrExtractionTest.kt` (new) | ✅ green |
| 61-05-02 | 61-05 | 3 | A10 (detect the same signal on the metadata front-end) | unit + extraction, real classpath-resolved `KmClass` | `./gradlew :kettle-metadata-frontend:test --tests "*OverrideBoxingMetadataExtractionTest*"` | ✅ `MetadataClassExtractor.kt`/`OverrideBoxingMetadataExtractionTest.kt` (new) | ✅ green |
| 61-05-03 | 61-05 | 3 | A10 (wire the boxing trigger in `Scala3TypeMapping.kt`; `AppliedIntRepo.of()` hard-asserted, no `NoSuchMethodError`; zero golden-byte movement) | acceptance, real derived jar + real scalac + real JVM | `./gradlew :kettle-testkit:test --tests "*ValueClassConsumerProofTest*"` / `:kettle-mapper:test :kettle-tasty-emitter:test --rerun-tasks` | ✅ `Scala3TypeMapping.kt`/`ValueClassConsumerProofTest.kt` (hardened) | ✅ green (both legs; 862 tests, `GOLDEN-MOVEMENT: none`) |
| 61-06-01 | 61-06 | 4 | A10 (independently re-measure parameter-position and nullable-interaction claims on a real JVM) | acceptance, real derived jar + real scalac + real JVM | `./gradlew :kettle-testkit:test --tests "*ValueClassConsumerProofTest*"` (`IntComparator`/`IntBox`) | ✅ `InnerAndValue.kt`/`ValueClassConsumerProofTest.kt` (extended) | ✅ green (both legs) |
| 61-06-02 | 61-06 | 4 | A10 (multi-level interface-hierarchy fixture, full both-legs regression across the whole applied-generic-supertype family) | acceptance + regression, real IR-plugin path | `./gradlew :kettle-compiler-plugin:test --tests "*GenericOverrideBoxingAcceptanceTest*"` | ✅ `GenericOverrideBoxingAcceptanceTest.kt` (new) | ✅ green (both legs; two-level identity-passthrough hierarchy FIXED, not refused; zero golden movement) |
| 61-07-01 | 61-07 | 5 (CLOSING) | Both-legs blanket gate, frozen-boundary proof | gate, real `scripts/blanket-gate.sh` | `KETTLE_GATE_KEEP_WORKTREES=1 KETTLE_GATE_ALLOW_DIRTY=1 ./scripts/blanket-gate.sh` | ✅ `evidence/61-07-blanket-gate.txt`/`61-07-frozen-boundary.txt` | ✅ green (14/14 SC-critical classes, 28/28 leg-class combos; one classified foreign-commit failure, not Phase 61's own) |
| 61-07-02 | 61-07 | 5 (CLOSING) | `61-GATE-EVIDENCE.md`: SC1-SC3 verdicts, A10 status, Structurally open, Bookkeeping call | evidence synthesis from committed evidence | `grep -c "^### Verdict:" 61-GATE-EVIDENCE.md` = 3 | ✅ `61-GATE-EVIDENCE.md` | ✅ green |
| 61-07-03 | 61-07 | 5 (CLOSING) | Hand-edited bookkeeping (`REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`/`61-VALIDATION.md`) | hand-edit, no `gsd-tools` mutating subcommand | `grep -n "INNER-02\|VALCLASS-06\|VALCLASS-08" REQUIREMENTS.md` / `frontmatter get STATE.md --field progress` | ✅ this file, plus the three named files | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] A real kotlinc-compile probe for outer/inner type-parameter name shadowing (`class GOuter<P> { inner
      class GInner<P> { ... } }`) — Open Question 1, extending `InnerClassIrProbeTest`'s fixture family.
      Decides whether the promoted-type-parameter design's collision case needs any implementation at all.
      DONE (61-02-01): real kotlinc ACCEPTS the shadowing source — a rename/substitution pass was needed
      and 61-04 built it.
- [x] A new `InnerClassIrProbeTest`/`InnerClassGroundTruthTest` fixture: a generic-outer inner class with a
      member that RETURNS the outer's captured type parameter bare (`fun outerValue(): P = p`) — the current
      `GENERIC_OUTER_FIXTURE` only string-concatenates it, which does not exercise ROADMAP SC1's literal
      "used without an unchecked cast" wording. DONE (61-02-02): confirmed a pre-existing dangling
      `KTypeRef.typeParameter` reference, closed purely by 61-04's promotion.
- [x] A new `kettle-compiler-plugin` (IR-path) fixture for the literal `class X : Interface<Concrete>` shape
      (fully concrete type argument, not mixed with the class's own type param like `Either.Left`) — the one
      genuine gap in VALCLASS-06's "both example suites" (ROADMAP SC3) evidence. DONE (61-01-01):
      `AppliedParentAcceptanceTest.kt`.
- [x] A10's own ground-truth spike: a real kotlinc-compiled, javap-measured fixture for a PARAMETER-position
      (not just return-position) primitive binding in an override (e.g. implementing `Comparator<Int>`),
      per the research's own explicit flag that this sub-shape is reasoned-by-symmetry, not yet measured.
      DONE (61-03-01): parameter position needs a DISTINCT, narrower rule (kotlinc's own synthetic bridge
      absorbs the conversion) — the opposite of the return-position case.
- [x] A real measurement of whether A10's new override-detection boxing trigger interacts correctly with the
      existing `NULLABLE_PRIMITIVE_BOXES` trigger when a position is both overriding AND nullable — unmeasured
      per research. DONE (61-03-02): the two triggers compose without conflict, no ordering/precedence logic
      needed.
- [x] Explicit, recorded resolution of Open Question 4 (same-module-only vs. full override detection for A10)
      before the fix is coded — research recommends full detection by default, same-module-only + an honest
      refuse as a documented fallback if wave budget cannot absorb it. This is a locked design decision for
      the plan to state explicitly, not leave implicit. DONE (61-03-02): DECISION detection-scope: FULL,
      shipped literally by 61-05 on both front-ends.
- [x] Framework install: none needed — JUnit 5 already wired in every touched module. Confirmed unchanged
      throughout Phase 61's own execution.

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
