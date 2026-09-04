---
phase: 17
slug: value-classes-unsigned-primitives
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-03
---

# Phase 17 — Validation Strategy

Derived from `17-RESEARCH.md` § Validation Architecture.

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), Kotlin, via Gradle `useJUnitPlatform()` — already wired everywhere relevant |
| **Config file** | none — `tasks.test { useJUnitPlatform() }` per module; matrix leg via `-PscalaTestVersion` |
| **Quick run** | `./gradlew :<module>:test --tests "dev.kettle.<pkg>.<Name>" --rerun -PscalaTestVersion=3.8.4` |
| **Full suite (this phase)** | `./gradlew build --continue -PscalaTestVersion=3.8.4` — **fast leg only** per STATE.md § "v1.1 Phases 14-17"; both legs batched to Phase 18 |
| **Ground-truth exception** | 17-01 (`ValueClassIrProbeTest` + `ValueClassGroundTruthTest` + the native `opaque type` dump) runs BOTH legs sequentially (`3.8.4` then `3.3.8` — concurrent-Gradle hazard) |
| **Estimated runtime** | ~60-120 s single test class (fast leg); ~7-12 min full fast-leg gate |

## Sampling Rate

- **After every task commit:** the module-scoped `--tests` command for the file(s) touched, fast leg, `--rerun`.
- **After every plan wave:** the touched module's full `./gradlew :<module>:test -PscalaTestVersion=3.8.4`, PLUS the golden-byte guard set (`Scala3TreePicklerTest`, all `*GroundTruthTest`, `TastyQueryReadBackTest`, `MirrorAcceptanceTest`, `IntersectionBoundGroundTruthTest`, `Row27GroundTruthTest`) green + byte-unmoved on disk, PLUS `ARROW-COVERAGE-BASELINE.md` unmoved (protects the 111 Arrow `@JvmInline` refusals).
- **Phase gate (closing plan):** `./gradlew build --continue -PscalaTestVersion=3.8.4` green + both showcases rebuilt on the 3.8.4 consumer leg + the full mandatory regression guard `--rerun` green. Provisional VALCLASS-01/02 tick ("Validated (fast leg)").
- **17-01 exception:** `ValueClassIrProbeTest` + `ValueClassGroundTruthTest` on BOTH legs sequentially.
- **Deferred to Phase 18:** both-legs full gate, both-legs regression guard, both-legs showcase rebuild.
- **Max feedback latency:** ~120 s.

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 17-01-* | 01 | 1 | (none) | ground truth, both legs | `ValueClassIrProbeTest` (kotlinc + ASM: full `constructor-impl`/`box-impl`/`unbox-impl` set, `-<hash>impl` mangled names, box-vs-erase matrix, access flags, unmangled-bridge presence, for `Meters` / a `String`-underlying class / nullable+generic+interface-impl fixtures / `kotlin.UInt`); `ValueClassGroundTruthTest` (native `opaque type Meters = Double` TASTY shape + probe execution, comparison reference NOT a target); today's refusal pinned. Writes `17-VALUE-CLASS-VERDICT.md`. Resolves Open Questions 1-4. | ❌ Wave 0 |
| 17-02-* | 02 | 2 | (none) | VALCLASS-01 impl — `KTypeRef.valueClassUnderlying` (new, from `classSymbol.owner.primaryConstructor`); `Scala3TypeMapping` erases a value-class type to its underlying at the mapper call sites (position-scoped, so generic-position stays refused automatically); a new `RuntimeBackingSpec` forwarder kind reading the real `-<hash>impl` mangled name from the compiled `.class` at `RuntimeBackingPass` time (ASM scan — the FIDELITY-10 `hostName` precedent); `Scala3TreePickler.kt` expected byte-identical | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test -PscalaTestVersion=3.8.4` + golden guard set; flip `ValueClassAcceptanceTest`'s refusal assertions for `stretch`/`raw` | ❌ Wave 0 |
| 17-03-* | 03 | 3 | (none) | VALCLASS-02 impl — apply the 17-02 mechanism to `kotlin.UInt`/`ULong`/`UByte`/`UShort` (may be small if stdlib IR exposes the primary ctor / underlying like source IR — 17-01 measures); new guards for nullable / non-primitive-underlying / interface-implementing / `kotlin.Result` sub-cases that the position-scoped erase doesn't already refuse | new `UnsignedPrimitiveAcceptanceTest` (rung-3, dual-channel, `-Werror`, fast leg) | ❌ Wave 0 |
| 17-closing | closing | last | VALCLASS-01, VALCLASS-02 | phase gate | full fast-leg gate + both showcases 3.8.4 + mandatory regression guard `--rerun` (incl. `ARROW-COVERAGE-BASELINE.md` refusal count unmoved at 111, `Row27GroundTruthTest`, `IntersectionBoundGroundTruthTest`); tick both IDs "Validated (fast leg)" — OR, per the "refuse more, ship less" fork, tick with a scoping note / leave refused-with-better-diagnostic; FEATURE-PARITY.md rows 3/4 + the `@JvmInline`/unsigned Extended Fidelity rows + dated footer | ❌ Wave 0 |

## Wave 0 Requirements

- [ ] `ValueClassIrProbeTest.kt` (MEASUREMENT ONLY, no req ID) — kotlinc 2.4.0 + ASM read-back of the full `-impl` / mangled method set + box-vs-erase matrix for `Meters`, a `String`-underlying value class, nullable/generic/interface-impl fixtures, and `kotlin.UInt`.
- [ ] `ValueClassGroundTruthTest.kt` — native `opaque type Meters = Double` TASTY shape + probe execution, both legs (comparison reference).
- [ ] `UnsignedPrimitiveAcceptanceTest.kt` — VALCLASS-02 rung-3.
- [ ] `ValueClassAcceptanceTest.kt` — flip the `stretch`/`raw` refusal assertions to positive execution; keep/extend the deep-cut refusal assertions.
- [ ] `KTypeRef.valueClassUnderlying` model field + `Scala3TypeMapping` erase path + a new `.class`-scanning forwarder kind.
- [ ] Framework install: none.

## Manual-Only Verifications

None — every behavior is rung-3 automated (fast leg), a deterministic refusal assertion, a golden-byte regression guard, or a both-legs ground-truth measurement. Showcase rebuilds are scripted.

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity maintained
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s
- [x] `nyquist_compliant: true` set

**Approval:** approved 2026-09-03 (orchestrator — derived from 17-RESEARCH.md § Validation Architecture)
