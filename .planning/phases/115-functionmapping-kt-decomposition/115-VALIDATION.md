---
phase: 115
slug: functionmapping-kt-decomposition
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-04
---

# Phase 115 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `test` tasks per module |
| **Config file** | each module's own `build.gradle.kts`; no shared root test config |
| **Quick run command** | `./gradlew :kettle-mapper:test --rerun` |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-tasty-emitter:test --rerun --continue` (optionally add `:kettle-consumer:test`) |
| **Estimated runtime** | ~15-20 minutes for the full suite command |

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun` (compile-only gate per extracted helper — this is a multi-step internal extraction, not one atomic change)
- **After every plan wave:** full `:kettle-mapper:test --rerun`
- **Phase gate:** two-detached-worktree before/after diff across `:kettle-mapper:test`, `:kettle-compiler-plugin:test`, `:kettle-tasty-emitter:test` — byte-identical pass/fail/skip, zero new tests expected
- **Max feedback latency:** ~300 seconds (compile-only gate)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 115-01-* | 01 | 1 | REFACTOR-01 | compile+regression | `./gradlew :kettle-mapper:compileKotlin :kettle-mapper:test --rerun` (4 new GREEN-first regression tests + 35-file hand-built-fixture suite; extracts refuseUnsupportedShapes + computeDirectResultBridges) | ✅ | ⬜ pending |
| 115-02-* | 02 | 2 | REFACTOR-01 | compile+integration | `./gradlew :kettle-mapper:test --rerun` (valueClassMangledHost→valueClassInSignature rename; extracts erasePrimarySignature + refuseCompoundingShapes) | ✅ | ⬜ pending |
| 115-03-* | 03 | 3 | REFACTOR-01 | compile+integration | `./gradlew :kettle-mapper:test --rerun` (extracts buildPrimaryDefDef + synthesizeDefaultOverloads; non-local `return [primary]` stays inside toScala3) | ✅ | ⬜ pending |
| 115-04-* | 04 | 4 | REFACTOR-01 | compile+integration | `./gradlew :kettle-mapper:test --rerun` (extracts synthesizeOperatorAlias + synthesizeJvmNameAlias; re-verifies single return/valueClassMangledHost occurrence) | ✅ | ⬜ pending |
| 115-05-* | 05 (closing) | 5 | REFACTOR-01 | acceptance | Two-detached-worktree before/after gate: `:kettle-mapper:test`, `:kettle-compiler-plugin:test`, `:kettle-tasty-emitter:test`, `:kettle-consumer:test`, `:kettle-testkit:test`, `:kettle-metadata-frontend:test` (control), all `--rerun --continue`; scope guard + REFACTOR-01 ticked | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers all phase requirements. `kettle-mapper`'s 35-file hand-built-fixture suite, plus `kettle-compiler-plugin`'s and `kettle-tasty-emitter`'s own real-pipeline suites, already exercise all 8 helper groups' behavior. This phase adds no new production behavior, so no new test files are strictly required.

One open decision for the planner: whether to add a defensive regression test pinning the non-local-return hazard (the `context(location)`-wrapped early return inside `toScala3`) and the `valueClassMangledHost` broad-local-vs-narrow-field naming collision, so a future refactor cannot silently reintroduce either bug. Recommended: add one small targeted regression test for each hazard in `kettle-mapper`'s existing test source set, since both are subtle, non-obvious correctness traps the research explicitly flagged — state this decision explicitly in the plan rather than leaving it implicit.

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (the one open decision above is explicitly left for the planner, not silently skipped)
- [x] No watch-mode flags
- [x] Feedback latency < 300s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-04
