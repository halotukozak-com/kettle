---
phase: 12
slug: type-aliases-interface-delegation
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-08-31
---

# Phase 12 — Validation Strategy

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), Kotlin, via Gradle |
| **Config file** | per-module `build.gradle.kts`; matrix leg via `-PscalaTestVersion` |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.<Name>AcceptanceTest' -PscalaTestVersion=3.8.4` |
| **Full suite command** | `./gradlew build --continue -PscalaTestVersion=3.3.8` **and** `-PscalaTestVersion=3.8.4` (sequential), then `examples/feature-showcase/run.sh` + `examples/arrow-showcase/run.sh` + `scala-cli run … --scala 3.8.4` for both |
| **Estimated runtime** | ~90s single acceptance test (fast leg); ~13–20 min full gate per leg |

## Sampling Rate

- **After every task commit:** the single affected test on the fast leg (`-PscalaTestVersion=3.8.4`)
- **After every plan:** `./gradlew build --continue -PscalaTestVersion=3.8.4`
- **Closing plan (12-03) gate:** full `build --continue` on **3.3.8** and **3.8.4**, plus both showcases on both consumer legs
- **Max feedback latency:** ~120 s

## Per-Task Verification Map

| Task | Plan | Wave | Requirement | Test Type | Automated Command | File | Status |
|------|------|------|-------------|-----------|-------------------|------|--------|
| 12-01-* | 01 | 1 | (none — measurement) | ground truth | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.TypeAliasGroundTruthTest' -PscalaTestVersion=3.3.8` (and 3.8.4) | ❌ W0 `TypeAliasGroundTruthTest.kt` | ⬜ |
| 12-01-* | 01 | 1 | (none — probe) | javap probe | inside plan; `12-DELEGATION-PROBE.md` findings | ❌ W0 | ⬜ |
| 12-02-* | 02 | 2 | (none — impl) | unit (mapper + emitter) | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test -PscalaTestVersion=3.8.4` | ❌ W0 `KTypeAliasDecl`, mapper wiring | ⬜ |
| 12-03-* | 03 | 3 | TYPEALIAS-01 | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.TypeAliasAcceptanceTest' -PscalaTestVersion=3.3.8` (and 3.8.4) | ❌ W0 `TypeAliasAcceptanceTest.kt` | ⬜ |
| 12-03-* | 03 | 3 | TYPEALIAS-02 | acceptance (rung-3) | same class, function-type-alias `@Test` | ❌ W0 | ⬜ |
| 12-03-* | 03 | 3 | DELEG-01 | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.InterfaceDelegationAcceptanceTest' -PscalaTestVersion=3.3.8` (and 3.8.4) | ❌ W0 `InterfaceDelegationAcceptanceTest.kt` | ⬜ |
| 12-03-* | 03 | 3 | all 3 | full gate both legs + showcases | `./gradlew build --continue` × 2 legs + 4 showcase runs | derived | ⬜ |

## Wave 0 Requirements

- [ ] `TypeAliasGroundTruthTest.kt` (12-01) — package `TYPEDEF` shape, function-type-alias RHS, `Mirror`/`match`-through-alias, both legs
- [ ] `12-DELEGATION-PROBE.md` (12-01) — javap findings: forwarder flags/origin/descriptors, `$$delegate_0` absence, generic-supertype behavior; explicit "zero-code: yes/no"
- [ ] `KTypeAliasDecl` model type + `KFileDecl.topLevelTypeAliases` field + `hasTopLevelDeclarations` extension (12-02)
- [ ] `TypeAliasAcceptanceTest.kt`, `InterfaceDelegationAcceptanceTest.kt` (12-03)
- [ ] No new framework — JUnit 5 + Gradle + `ScalaOracle` + `TastyDump`/`AstDecoder` all present

## Manual-Only Verifications

None — every phase behavior is rung-3 automated on both matrix legs.

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120 s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-08-31 (orchestrator — derived from 12-RESEARCH.md § Validation Architecture)
