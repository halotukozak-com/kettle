---
phase: 116
slug: classdefmapping-kt-decomposition-companion-dedup
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-05
---

# Phase 116 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `test` tasks per module |
| **Config file** | each module's own `build.gradle.kts`; no shared root test config |
| **Quick run command** | `./gradlew :kettle-mapper:test --rerun` |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-testkit:test :kettle-metadata-frontend:test --rerun --continue` |
| **Estimated runtime** | ~15-20 minutes for the full suite command |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun` (compile-only gate per extracted helper — this is a multi-step internal extraction, not one atomic change)
- **After every plan wave:** full `:kettle-mapper:test --rerun`
- **Phase gate:** two-detached-worktree before/after diff across `:kettle-mapper:test`, `:kettle-compiler-plugin:test`, `:kettle-tasty-emitter:test`, `:kettle-consumer:test`, `:kettle-testkit:test`, `:kettle-metadata-frontend:test` (control) — byte-identical pass/fail/skip, zero new tests expected beyond any defensive regression pins the planner adds
- **Max feedback latency:** ~300 seconds (compile-only gate)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 116-01-* | 01 | 1 | REFACTOR-02 | compile+regression | `./gradlew :kettle-mapper:compileKotlin :kettle-mapper:test --rerun` (pins the two DEDUP-03/04 hazards — owner-vs-top-level `selfType` shape, `mirrorTraitParents`/`mirrorTypeAliases`-absent value-class case — before any extraction) | ✅ | ⬜ pending |
| 116-02-* | 02 | 2 | REFACTOR-02 | compile+integration | `./gradlew :kettle-mapper:test --rerun` (extracts `validateValueClassShape`, `mapParentsAndInterfaces`, `mapCtorParams` from `mapClassDef`) | ✅ | ⬜ pending |
| 116-03-* | 03 | 3 | REFACTOR-02 | compile+integration | `./gradlew :kettle-mapper:test --rerun` (extracts `synthesizeCtorDefaultOverloads`, `diagnoseSecondaryConstructors`, `computeSealedAnnotations` from `mapClassDef`; `emitSealed`'s two downstream read sites both verified intact) | ✅ | ⬜ pending |
| 116-04-* | 04 | 4 | REFACTOR-03 | compile+integration | `./gradlew :kettle-mapper:test --rerun` (extracts `emittableNestedDecls`, `sealedChildObjects` (absorbing the ungrouped lines 247-269 diagnostic span), `buildCompanionObjectDef` from `mapTopLevelClass`'s `CLASS, INTERFACE` branch) | ✅ | ⬜ pending |
| 116-05-* | 05 | 5 | DEDUP-03, DEDUP-04 | compile+integration | `./gradlew :kettle-mapper:test --rerun` (one shared Mirror-surface-synthesis helper called from `mapDataClassCompanion` + `nestedCaseCompanion`; one shared collision-merge helper called from `mapDataClassCompanion` + `mapValueClassCompanion`, parameterized over the two sites' real differences) | ✅ | ⬜ pending |
| 116-06-* | 06 (closing) | 6 | REFACTOR-02, REFACTOR-03, DEDUP-03, DEDUP-04 | acceptance | Two-detached-worktree before/after gate: `:kettle-mapper:test`, `:kettle-compiler-plugin:test`, `:kettle-tasty-emitter:test`, `:kettle-consumer:test`, `:kettle-testkit:test`, `:kettle-metadata-frontend:test` (control), all `--rerun --continue`; scope guard confined to `ClassDefMapping.kt` + the pinned regression tests; all 4 requirements ticked | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers most phase behavior (`kettle-mapper`'s hand-built-fixture suite, plus `kettle-compiler-plugin`'s and `kettle-tasty-emitter`'s real-pipeline suites, already exercise `mapClassDef`/`mapTopLevelClass`/both companion paths). This phase adds no new production behavior, so no new test *infrastructure* is required — but research flagged two correctness hazards not confirmed as already pinned:

1. DEDUP-03's owner-vs-top-level `selfType` construction difference between `mapDataClassCompanion` and `mapValueClassCompanion`.
2. DEDUP-04's value-class site never merging `mirrorTraitParents`/`mirrorTypeAliases` (the data-class site does).

Plan 116-01 (Wave 1) must grep/read the relevant existing fixtures first; if either case is unpinned, add a GREEN-first regression test for it before extracting the shared helpers, mirroring Phase 115's own precedent for its two hazards.

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (the two hazards above are explicitly left for plan 116-01 to confirm/pin, not silently skipped)
- [x] No watch-mode flags
- [x] Feedback latency < 300s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-05
