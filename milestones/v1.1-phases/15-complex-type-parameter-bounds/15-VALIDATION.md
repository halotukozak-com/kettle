---
phase: 15
slug: complex-type-parameter-bounds
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-03
---

# Phase 15 — Validation Strategy

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), Kotlin, via Gradle `useJUnitPlatform()` — already wired in every relevant module |
| **Config file** | none — plain `tasks.test { useJUnitPlatform() }` per module `build.gradle.kts`; matrix leg via `-PscalaTestVersion` |
| **Quick run command** | `./gradlew :<module>:test --tests "dev.kettle.<pkg>.<Name>" -PscalaTestVersion=3.8.4` |
| **Full suite command (this phase)** | `./gradlew build --continue -PscalaTestVersion=3.8.4` — **fast leg only** per STATE.md § "v1.1 Phases 14-17 — fast-leg-only execution"; both-legs batched into Phase 18 |
| **Ground-truth exception** | ground-truth test classes run on BOTH legs (`3.8.4` then `3.3.8`, sequential — concurrent-Gradle-build hazard) because cross-leg comparison is their purpose |
| **Estimated runtime** | ~60-90s single test class (fast leg); ~7 min full gate (fast leg) |

## Sampling Rate

- **After every task commit:** the module-scoped `--tests` command for the file the task touched, fast leg
- **After every plan wave:** the touched module's full `./gradlew :<module>:test -PscalaTestVersion=3.8.4`, plus the golden-byte guard set (`Scala3TreePicklerTest`, `*GroundTruthTest`, `TastyQueryReadBackTest`, `MirrorAcceptanceTest`)
- **Phase gate (closing plan):** `./gradlew build --continue -PscalaTestVersion=3.8.4` green + both showcases rebuilt on the 3.8.4 consumer leg. Provisional BOUNDS-01 tick ("Validated (fast leg)").
- **Deferred to Phase 18:** both-legs full gate, both-legs regression guard, both-legs showcase rebuild.
- **Max feedback latency:** ~120s

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 15-01-* | 01 | 1 | (none) | ground truth, both legs | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.IntersectionBoundGroundTruthTest" -PscalaTestVersion=3.8.4` (then `3.3.8`) — native `T <: A & B`, `T <: A & B & C`, `class C[T <: A & B]` tag trees + native-construction execution value | ❌ Wave 0 |
| 15-02-* | 02 | 2 | (none) | unit + acceptance | mapper: relax the terminal `else -> refuse(MULTIPLE_UPPER_BOUNDS)` at `KotlinToScala3Mapper.kt:1238-1247` AND the parallel `typeParamIsMappable` `remaining.size <= 1` at `:801-805`; model: additive `Scala3TypeParam.additionalUpperBounds: List<Scala3TypeRef> = emptyList()`; pickler: new `ANDtype` writer (tag 165, binary) + left-nested fold, applied at all three writer sites (`classLevelTypeParam` `:805`, `constructorLevelTypeParam` `:836`, `selfAwareConstructorLevelTypeParam` `:863`) — extract one shared `upperBoundTree` helper. Quick: `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test -PscalaTestVersion=3.8.4` | ❌ Wave 0 |
| 15-03-* | 02 or 03 | 2-3 | (none) | reviewed test edits | flip the stale `MULTIPLE_UPPER_BOUNDS` refusal assertions: `KotlinToScala3MapperTest.kt:158-181`, `GenericSignatureAcceptanceTest.kt:63-76,233-265` (KDoc forbids just deleting the negative case — substitute another still-refused construct), `UnsupportedFeatureSkipAcceptanceTest.kt:39-58,90-100`, `KettleTastyPipelineTest.kt:244-269` | ✅ existing, must edit |
| 15-closing | closing | last | BOUNDS-01 | acceptance (rung-3) + phase gate | `MultipleUpperBoundsAcceptanceTest` (class multi-bound + method f-bound multi-bound + one-bound-only negative control + bad-bound refusal, dual-channel, `-Werror`, fast leg); `./gradlew build --continue -PscalaTestVersion=3.8.4`; both showcases 3.8.4 leg; golden-byte guard set green + unmoved; tick BOUNDS-01 "Validated (fast leg)"; FEATURE-PARITY.md row + dated footer | ❌ Wave 0 |

## Wave 0 Requirements

- [ ] `IntersectionBoundGroundTruthTest.kt` (MEASUREMENT ONLY, no req ID) — native `T <: A & B`, `T <: A & B & C`, `class C[T <: A & B]` tag trees on both legs + a native-construction execution assertion pinning the value the acceptance test must reproduce. Resolves Open Questions 1-2 (is `ANDtype` accepted unwrapped in hi-position; exact nesting / no inter-operand `SHAREDtype` for 3 bounds).
- [ ] `MultipleUpperBoundsAcceptanceTest.kt` — rung-3: class multi-bound + method f-bound multi-bound + one-bound-only negative control + bad-bound refusal, dual-channel under `-Werror`, fast leg.
- [ ] `Scala3TypeParam.additionalUpperBounds` model field (empty ⇒ byte-identical single-bound path, structurally guaranteed).
- [ ] Flip the four stale `MULTIPLE_UPPER_BOUNDS` refusal test sites (reviewed edits, not deletions).
- [ ] Framework install: none — JUnit Jupiter already wired everywhere.

## Manual-Only Verifications

None — every behavior is rung-3 automated (fast leg), a deterministic refusal-diagnostic assertion, a golden-byte regression guard, or a both-legs ground-truth measurement.

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity maintained
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s
- [x] `nyquist_compliant: true` set

**Approval:** approved 2026-09-03 (orchestrator — derived from 15-RESEARCH.md § Validation Architecture)
