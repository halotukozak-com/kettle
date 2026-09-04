---
phase: 14
slug: default-argument-values-full
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-03
---

# Phase 14 — Validation Strategy

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), Kotlin, via Gradle's `useJUnitPlatform()` — already wired in every relevant module |
| **Config file** | none — plain `tasks.test { useJUnitPlatform() }` per module `build.gradle.kts`; matrix leg via `-PscalaTestVersion` |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.<Name>" -PscalaTestVersion=3.8.4` |
| **Full suite command** | `./gradlew build --continue -PscalaTestVersion=3.3.8` then `-PscalaTestVersion=3.8.4` (sequential — concurrent-Gradle-build hazard) |
| **Estimated runtime** | ~90s single test class (fast leg); ~7 min full gate per leg |

## Sampling Rate

- **After every task commit:** the quick, module-scoped test-class command for whatever file the task touched, fast leg
- **After every plan wave:** the relevant module's full `./gradlew :<module>:test -PscalaTestVersion=3.8.4`
- **Before phase close (closing plan):** full suite green on both legs, both showcases rebuilt, regression guard re-run
- **Max feedback latency:** ~120s

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 14-01-* | 01 | 1 | (none) | ground truth | new ground-truth classes: `copy`'s current TASTY/bytecode shape; a defaulted primary-constructor's real kotlinc JVM ABI; a hand-written Scala 3 aux-constructor's real TASTY shape (resolves Open Questions 1-2) | ❌ Wave 0 |
| 14-02-* | 02 | 2 | DEFARG-01 | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.CopyPartialApplicationAcceptanceTest"` | ❌ Wave 0 |
| 14-03-* | 03 | 2 | DEFARG-02 | acceptance (rung-3), extends existing | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgumentAcceptanceTest"` (flip the existing `middleDefault` negative-scope fixture to a positive assertion; add erasure-collision-refusal case) | ✅ existing file, extend |
| 14-04-* | 04 | 2 or 3 (depends on DEFARG-03 scope decision from ground truth) | DEFARG-03 | acceptance (rung-3) or refusal unit test | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.ConstructorDefaultAcceptanceTest"` | ❌ Wave 0 |
| 14-closing | closing | last | DEFARG-01/02/03 | phase-gate | full `./gradlew build --continue` both legs + both showcases both consumer legs + regression guard (existing `DefaultArgumentGroundTruthTest`/`DefaultArgumentAcceptanceTest`, unedited assertions unrelated to this phase) + a `TastyInspector`/name-table read-back assertion proving no `DefaultConstructorMarker`/int-mask shape leaked into emitted TASTY | derived |

## Wave 0 Requirements

- [ ] A ground-truth test class measuring `copy`'s CURRENT emitted TASTY/bytecode shape (no change yet) — covers DEFARG-01's ground-truth plan.
- [ ] A ground-truth test class extending `DefaultArgumentGroundTruthTest`'s pattern to a class with a defaulted PRIMARY-CONSTRUCTOR parameter (measures kotlinc's real constructor-default JVM ABI) — covers DEFARG-03's ground-truth plan, resolves Open Question 2.
- [ ] A ground-truth test measuring a hand-written Scala 3 auxiliary constructor's real TASTY shape — covers DEFARG-03's ground-truth plan, resolves Open Question 1.
- [ ] `CopyPartialApplicationAcceptanceTest` — covers DEFARG-01's rung-3 evidence.
- [ ] `ConstructorDefaultAcceptanceTest` — covers DEFARG-03's rung-3 evidence (or a documented refusal test, per the scope decision Open Question 3 forces).
- [ ] Extend the existing `DefaultArgumentAcceptanceTest` with a non-trailing-single-drop positive case and an erasure-collision-refusal case — covers DEFARG-02.
- [ ] Framework install: none — JUnit Jupiter already wired everywhere needed.

## Manual-Only Verifications

None — every behavior is rung-3 automated on both legs, or a deterministic refusal-diagnostic assertion, or a ground-truth measurement test.

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity maintained
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s
- [x] `nyquist_compliant: true` set

**Approval:** approved 2026-09-03 (orchestrator — derived from 14-RESEARCH.md § Validation Architecture)
