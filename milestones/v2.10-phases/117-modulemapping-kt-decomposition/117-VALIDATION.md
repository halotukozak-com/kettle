---
phase: 117
slug: modulemapping-kt-decomposition
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-05
---

# Phase 117 — Validation Strategy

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

- **After every task commit:** `./gradlew :kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun` (compile-only gate — local-function extraction inside `resolveNameCollision` is a multi-step internal change, not one atomic edit)
- **After every plan wave:** full `:kettle-mapper:test --rerun`
- **Phase gate:** two-detached-worktree before/after diff across `:kettle-mapper:test`, `:kettle-compiler-plugin:test`, `:kettle-tasty-emitter:test`, `:kettle-consumer:test`, `:kettle-testkit:test`, `:kettle-metadata-frontend:test` (control) — byte-identical pass/fail/skip, plus the two new GREEN-first regression pins for the uncovered value-vs-value collision pass
- **Max feedback latency:** ~300 seconds (compile-only gate)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 117-01-* | 01 | 1 | REFACTOR-07 | regression | `./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun` (2 GREEN-first pins for the uncovered value-vs-value top-level collision pass, before any extraction; baseline recorded) | ✅ | ✅ green |
| 117-02-* | 02 | 2 | REFACTOR-07 | compile+integration | `./gradlew :kettle-mapper:test --rerun` (extracts `refuseValueValueCollisions(ordered, valueContributors)` and `filterErasureClashes(methodContributors, valueContributors): FacadeRef?` as local `fun`s at the top of `resolveNameCollision`'s `breakable` body -- no modifier, no `context(...)`; verbatim-move check per helper) | ✅ | ✅ green |
| 117-03-* | 03 | 3 | REFACTOR-07 | compile+integration | `./gradlew :kettle-mapper:test --rerun` (extracts `backfillOwnership(ordered)`, `migrateMethods(hostRef, nonHostRefs)`, `migrateValue(valueRef, hostRef)` as local `fun`s; all 5 helpers exist; exact 17-line orchestration diff) | ✅ | ✅ green |
| 117-04-* | 04 (closing) | 4 | REFACTOR-07 | acceptance | Two-detached-worktree before/after gate: `:kettle-mapper:test`, `:kettle-compiler-plugin:test`, `:kettle-tasty-emitter:test`, `:kettle-consumer:test`, `:kettle-testkit:test`, `:kettle-metadata-frontend:test` (control), all `--rerun --continue`; scope guard confined to `ModuleMapping.kt` + the 2 new pins in `CrossFileToplevelMergeTest.kt`; REFACTOR-07 ticked | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure (`CrossFileToplevelMergeTest.kt`'s 14 tests) covers the property/method erasure-clash pass extensively but has **zero coverage** for the value-vs-value top-level collision pass (confirmed by a repo-wide grep for its diagnostic string, matching only the production file). Plan 117-01 (Wave 1) adds two GREEN-first regression tests pinning this pass's current behavior (the second adds a function contributor, proving the refusal iterates every later-sorting contributor and that `abort()` stops the later passes) before any extraction, per this project's own tripwire-pin discipline (same precedent as Phase 115's two hazard pins and Phase 116's five dedup pins).

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Scope Decision

The five `resolveNameCollision` passes (`refuseValueValueCollisions`, `filterErasureClashes`,
`backfillOwnership`, `migrateMethods`, `migrateValue`) are local `fun`s declared at the top of
`resolveNameCollision`'s `breakable` body, not top-level `private fun`s: `FacadeRef` is a local class
(declared inside `mergeCrossFileToplevelCollisions`), and Kotlin forbids a visibility modifier on a local
declaration, so `private`/`internal`/`public` was never an available option for these helpers — confirmed
by `grep -cE "(private|internal|public) fun (refuseValueValueCollisions|filterErasureClashes|
backfillOwnership|migrateMethods|migrateValue)"` == 0 against the committed file. `pkg` and `name` are read
from the enclosing `resolveNameCollision` scope rather than passed as parameters to any of the five
helpers. Orchestration setup (building `ordered`, `methodContributors`, `valueContributors`) and the
`hostRef`/`nonHostRefs` derivation stay inline in `resolveNameCollision`'s own body, not extracted into a
sixth helper. The re-indented diagnostic strings were not re-wrapped to fit under 120 columns: six lines
exceed 120 columns in the final committed file (106, 134-136 inside `refuseValueValueCollisions` and
`filterErasureClashes`; 335 and 504 pre-existing and unrelated to this phase, shifted down only by this
phase's own net line growth), all recorded in 117-03-SUMMARY.md.

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (the value-vs-value coverage gap is explicitly left for plan 117-01 to pin, not silently skipped)
- [x] No watch-mode flags
- [x] Feedback latency < 300s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-05
