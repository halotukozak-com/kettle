---
phase: 11
slug: retroactive-formalization-row-27-spike
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-08-30
---

# Phase 11 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), Kotlin, via Gradle |
| **Config file** | per-module `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`); matrix leg via `-PscalaTestVersion` |
| **Quick run command** | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.<Name>AcceptanceTest' -PscalaTestVersion=3.8.4` |
| **Full suite command** | `./gradlew build --continue -PscalaTestVersion=3.3.8` **and** `./gradlew build --continue -PscalaTestVersion=3.8.4` (sequential), then `examples/feature-showcase/run.sh` + `examples/arrow-showcase/run.sh` on both consumer legs |
| **Estimated runtime** | ~90s single hardened test (fast leg); ~15–25 min full gate per leg |

---

## Sampling Rate

- **After every task commit:** Run the single hardened/affected test on the fast leg — `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.<Name>' -PscalaTestVersion=3.8.4`
- **After every plan wave:** Run `./gradlew build --continue -PscalaTestVersion=3.8.4` (fast-leg full gate)
- **Before closing plan ticks requirement IDs (11-03):** `./gradlew build --continue` on **3.3.8** *and* **3.8.4**, green, plus both showcases rebuilt on both consumer legs
- **Max feedback latency:** ~120 seconds (single test, fast leg)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 11-01-* | 01 | 1 | FIDELITY-01a | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.NamedArgumentAcceptanceTest'` | ✅ (add `skipped` assertion) | ⬜ pending |
| 11-01-* | 01 | 1 | FIDELITY-02 | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.OperatorOverloadAcceptanceTest'` | ✅ (add `skipped` + `minus`/`times`/`not`/`unaryPlus`/`set` cases) | ⬜ pending |
| 11-01-* | 01 | 1 | FIDELITY-03 | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.NullableTypeAcceptanceTest'` | ✅ (add `skipped` + `Int?`→`java.lang.Integer` assertion) | ⬜ pending |
| 11-01-* | 01 | 1 | FIDELITY-04 | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.DelegatedPropertyAcceptanceTest'` | ✅ (add `skipped` + self-contained `var`-delegated case) | ⬜ pending |
| 11-01-* | 01 | 1 | FIDELITY-05 | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.CompanionFactoryAcceptanceTest'` | ✅ SOLID | ⬜ pending |
| 11-01-* | 01 | 1 | FIDELITY-06 | acceptance (rung-3 + negative) | `... --tests 'dev.kettle.plugin.InternalVisibilityAcceptanceTest'` | ✅ (add `skipped` assertion) | ⬜ pending |
| 11-01-* | 01 | 1 | FIDELITY-14 | acceptance (rung-3) + ground truth | `... --tests 'dev.kettle.plugin.MutablePropertyAcceptanceTest'` + `:kettle-tasty-emitter:test --tests '*MutablePropertyGroundTruthTest'` | ✅ SOLID | ⬜ pending |
| 11-01-* | 01 | 1 | FUTURE-07 | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.FunctionLiteralWithReceiverAcceptanceTest'` | ✅ (add `skipped` assertion) | ⬜ pending |
| 11-01-* | 01 | 1 | FUTURE-10 | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.CallableReferenceAcceptanceTest'` | ✅ (add `skipped` assertion) | ⬜ pending |
| 11-01-* | 01 | 1 | FUTURE-11 | acceptance (rung-3) | `... --tests 'dev.kettle.plugin.FunInterfaceAcceptanceTest'` | ✅ (add `skipped` assertion) | ⬜ pending |
| 11-02-* | 02 | 2 | (no ID — spike) | ground truth + spike | `./gradlew :kettle-tasty-emitter:test --tests '*Row27GroundTruthTest' -PscalaTestVersion=3.3.8` (and `3.8.4`); throwaway-branch full-suite run; verdict `.md` | ❌ W0 — new ground-truth test + verdict doc | ⬜ pending |
| 11-03-* | 03 | 3 | GENINFER-01 + all 10 FIDELITY/FUTURE | full gate both legs + traceability | `./gradlew build --continue` on 3.3.8 and 3.8.4 + both showcases; then tick IDs in `REQUIREMENTS.md` and diff | derived | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `Row27GroundTruthTest.kt` (`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/`) — measures the `SHAREDtype` cross-scope shape for `class Box[T]` and `class Pair[A, B]` on both legs (copy the `ArrowShapeGroundTruthTest` idiom: `ScalaOracle.compile` → `TastyDump.parse` → `AstDecoder.decode`). Covers GENINFER-01 deliverable 1. **No requirement ID.**
- [ ] Row 27 verdict document (`.md` under `.planning/phases/11-retroactive-formalization-row-27-spike/`) — go/no-go recommendation + per-leg answer + measured regression list. Covers GENINFER-01 deliverable 4.
- [ ] `out.attribution.runtimeBacking.skipped.isEmpty()` assertion added to 8 acceptance tests (FIDELITY-01a/02/03/04/06, FUTURE-07/10/11) — closes the systematic signal gap the 2026-08-29 `facadeForwarders` bug hid in.
- [ ] FIDELITY-02 operator coverage extended: `minus`/`times`/`not`/`unaryPlus` + `set`→`update` cases.
- [ ] FIDELITY-03 `Int?`→`java.lang.Integer` boxed-primitive type assertion.
- [ ] FIDELITY-04 self-contained `var`-delegated read/write case in `DelegatedPropertyAcceptanceTest`.
- [ ] No new framework install — JUnit 5 + Gradle + `ScalaOracle` + `TastyDump`/`AstDecoder` all present.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Row 27 go/no-go recommendation is sound | GENINFER-01 | A judgment call on regression risk vs. value — the verdict doc records evidence, a human ratifies the call in Phase 16 planning | Read the verdict `.md`; confirm it states a per-leg `SHAREDtype`-acceptance answer, a measured regression list from the throwaway-branch full-suite run, and a clear go/no-go with rationale |

*All other phase behaviors have automated verification.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references (`Row27GroundTruthTest.kt`, verdict doc)
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-08-30 (gsd-plan-checker: plans satisfy the strategy substantively)
