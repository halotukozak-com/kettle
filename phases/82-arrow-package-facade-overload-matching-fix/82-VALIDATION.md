---
phase: 82
slug: arrow-package-facade-overload-matching-fix
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-10-12
---

# Phase 82 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle's `test` task per module |
| **Config file** | none per-module beyond Gradle's own JUnit Platform wiring |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.RuntimeBackingSpecTest" --rerun` |
| **Full suite command** | `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-compiler-plugin:test :kettle-testkit:test --rerun` |
| **Estimated runtime** | ~10-15 minutes per leg |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.RuntimeBackingSpecTest" --rerun`
- **After every plan wave:** `./gradlew :kettle-tasty-emitter:test :kettle-mapper:test :kettle-compiler-plugin:test --rerun` (one Scala leg at a time, never concurrently against the same Gradle daemon)
- **Before `/gsd:verify-work`:** `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest"` on both legs, plus the three sbt/Gradle/Mill Arrow validation spikes, full suite green
- **Max feedback latency:** ~60 seconds for the quick unit tier

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 82-01-01 | 01 | 0/1 | ARROWFACADE-01 | unit | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.RuntimeBackingSpecTest" --rerun` | ❌ Wave 0 — new mixed-type non-trailing-drop case needed |
| 82-01-02 | 01 | 0/1 | ARROWFACADE-01 | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DefaultArgumentAcceptanceTest" --rerun` | ❌ Wave 0 — new mixed-type fixture needed (existing `middleDefault`/`tag` are same-typed, insufficient to regress-guard this bug) |
| 82-02-01 | 02 | 2 | ARROWFACADE-01 | acceptance | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.ArrowConsumerProofTest" --rerun` (both legs) | ✅ exists, needs the fix to flip a sub-assertion; the front-end-health test already prints the full skip list for before/after diffing |
| 82-02-02 | 02 | 2 | ARROWFACADE-01 SC2 | acceptance | `./gradlew :kettle-gradle-plugin:test --tests "dev.kettle.gradle.spike.SbtPluginArrowValidationTest"` + `...MillPluginArrowValidationTest` + `:kettle-gradle-plugin:test --tests "dev.kettle.gradle.ArrowTransformAcceptanceTest"` | ✅ all three exist; fix lives in shared `kettle-tasty-emitter` core, so rerunning proves generalization across delivery paths without new per-path tests |
| 82-02-03 | 02 | 2 | ARROWFACADE-01 SC4 | unit + acceptance | Same commands as 82-01-01/02, using a synthetic non-Arrow fixture with the identical shape | ❌ Wave 0/1 — the generality probe `kettle-measurement-first-planning` calls for |

*Status: ⬜ pending — filled in by the planner's actual task IDs; this table's Task IDs are placeholders pending plan creation.*

---

## Wave 0 Requirements

- [ ] `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` — new case: hand-built `Scala3DefDef` + `Scala3DefaultForward` for a non-trailing single drop where kept and dropped parameter types DIFFER (one `FunctionN`-shaped, one not), asserting `DefaultForwarder.defaultMethodDescriptor` carries them in TRUE original order. RED against current code, GREEN after the fix.
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt` — new mixed-type non-trailing-drop fixture (existing `middleDefault`/`tag` fixtures are same-typed and cannot regress-guard this bug). This is the permanent regression fixture SC3 asks for, run on both Scala matrix legs.

---

## Manual-Only Verifications

*None — all phase behaviors have automated verification (unit + real-Arrow-jar acceptance + cross-delivery-path spikes).*

---

## Scope Decision (resolves 82-RESEARCH.md's Open Question 2)

Phase 82 is scoped strictly to ARROWFACADE-01's literal description: a Kotlin package-facade member whose
signature accepts (or default-argument-bridges to) a `kotlin.jvm.functions.FunctionN` parameter. Fresh
measurement in 82-RESEARCH.md found this matches exactly ONE of Arrow's 12 currently-skipped members
(`MemoizedDeepRecursiveFunction$default`) — root cause: `RuntimeBackingSpec.Companion.buildDefaultForwarder`
concatenates "supplied params, then dropped params" instead of preserving true original parameter order for
a non-trailing default-argument drop, so the computed `$default` descriptor never matches the real
kotlinc-compiled host method.

The other three measured-real gaps the research found while deriving the full skip list are explicitly OUT
of this phase's scope — distinct root causes, tracked separately, not folded in to avoid scope creep:
- `Comparison.kt`'s `sort` family: a vararg bound-erasure mismatch (Object vs Comparable), unrelated to FunctionN.
- The `Raise`-DSL surface's `kotlin.Result`-related skips: a direct-position box-bridge gap.
- Other `Raise`-DSL skips: a `kotlin.Nothing`/`Void` erasure mismatch.
- `Either$package$.NicheAPI`/`RedundantAPI` (cited in the original ROADMAP SC1 text): stale — a full-jar
  grep against the currently-pinned `arrow-core-jvm:2.2.3` found zero hits; these members don't exist in the
  jar Kettle actually validates against today.

ROADMAP.md's Phase 82 SC1 wording will be corrected by the closing plan to name only the confirmed, in-scope
symptom, with the three out-of-scope findings recorded as new entries in `docs/FEATURE_PARITY.md`'s "Known
gaps and limitations found along the way" section (same treatment the Arrow package-facade bug itself
already received before this phase).

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s (unit tier)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-12
