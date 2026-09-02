---
phase: 13
slug: inner-classes
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-09-02
---

# Phase 13 — Validation Strategy

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), Kotlin, via Gradle |
| **Config file** | per-module `build.gradle.kts`; matrix leg via `-PscalaTestVersion` |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.<Name>' -PscalaTestVersion=3.8.4` |
| **Full suite command** | `./gradlew build --continue -PscalaTestVersion=3.3.8` and `-PscalaTestVersion=3.8.4` (sequential), plus both showcases both consumer legs |
| **Estimated runtime** | ~90s single test (fast leg); ~13-20 min full gate per leg |

## Sampling Rate

- Per task commit: single affected test, fast leg
- Per plan: `./gradlew build --continue -PscalaTestVersion=3.8.4`
- Closing plan (13-03) gate: full build both legs + both showcases both consumer legs + regression guard (`NestedClassShapeAcceptanceTest`, `ArrowEitherAcceptanceTest`, `ArrowIorAcceptanceTest`, `NestedSubtypeAcceptanceTest`)

## Per-Task Verification Map

| Task | Plan | Wave | Requirement | Test Type | Command | File | Status |
|------|------|------|-------------|-----------|---------|------|--------|
| 13-01-* | 01 | 1 | (none) | ground truth + javap | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.InnerClassGroundTruthTest' -PscalaTestVersion=3.3.8` (and 3.8.4) | ❌ W0 | ⬜ |
| 13-02-* | 02 | 2 | (none) | unit | `./gradlew :kettle-model:test :kettle-compiler-plugin:test :kettle-mapper:test -PscalaTestVersion=3.8.4` | ❌ W0 `isInner` field + extraction/refusal | ⬜ |
| 13-03-* | 03 | 3 | INNER-01 | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.InnerClassAcceptanceTest' -PscalaTestVersion=3.3.8` (and 3.8.4) | ❌ W0 | ⬜ |
| 13-03-* | 03 | 3 | INNER-01 | regression guard | `NestedClassShapeAcceptanceTest`, `ArrowEitherAcceptanceTest`, `ArrowIorAcceptanceTest`, `NestedSubtypeAcceptanceTest` both legs | existing | ⬜ |
| 13-03-* | 03 | 3 | INNER-01 | full gate + showcases | both legs, 4 showcase runs | derived | ⬜ |

## Wave 0 Requirements

- [ ] `InnerClassGroundTruthTest.kt` (13-01)
- [ ] `KClassDecl.isInner` field + extraction outer-param-folding OR safe-refusal path (13-02)
- [ ] `InnerClassAcceptanceTest.kt` (13-03)
- [ ] No new framework — all present.

## Manual-Only Verifications

None — every behavior is rung-3 automated on both legs, or a deterministic refusal-diagnostic assertion.

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity maintained
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s
- [x] `nyquist_compliant: true` set

**Approval:** approved 2026-09-02 (orchestrator — derived from 13-RESEARCH.md § Validation Architecture)
