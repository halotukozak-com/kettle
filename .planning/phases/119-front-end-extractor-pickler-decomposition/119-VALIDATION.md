---
phase: 119
slug: front-end-extractor-pickler-decomposition
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-11-05
---

# Phase 119 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `test` tasks per module |
| **Config file** | each module's own `build.gradle.kts`; no shared root test config |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "*Scala3TreePicklerTest*" --rerun` (pickler); `./gradlew :kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --rerun` (IR); `./gradlew :kettle-metadata-frontend:test --tests "*MetadataClassExtractionTest*" --rerun` (metadata) |
| **Full suite command** | `./gradlew :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-metadata-frontend:test :kettle-consumer:test :kettle-testkit:test :kettle-mapper:test --rerun --continue` |
| **Estimated runtime** | ~15-20 minutes for the full suite command |

---

## Sampling Rate

- **After every task commit:** `./gradlew :MODULE:compileKotlin :MODULE:compileTestKotlin --rerun` per touched module — surfaces the metadata front end's missing `context(_: KSourceLocation)` header immediately if a helper extraction gets it wrong.
- **After every plan wave:** the relevant track's own targeted `--tests` run (see Test Infrastructure above), plus a full `:MODULE:test --rerun` once at the end of each track's extraction plan(s).
- **Phase gate:** two-detached-worktree before/after diff across `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`, `kettle-mapper` (control) — byte-identical pass/fail/skip apart from the 2 new GREEN-first pins this phase adds.
- **Max feedback latency:** ~300 seconds (compile-only gate)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 119-01-* | 01 | 1 | REFACTOR-04 | regression (GREEN-first) | `./gradlew :kettle-tasty-emitter:test --tests "*Scala3TreePicklerTest*" --rerun` (2 new pins with golden AST bytes: the standalone nested-object branch, and paired-then-standalone member order, before unification) | ❌ Wave 0 | ⬜ pending |
| 119-02-* | 02 | 2 | REFACTOR-04 | compile+integration | `./gradlew :kettle-tasty-emitter:test --rerun` (unifies `moduleClass`'s paired/standalone blocks into one private helper, e.g. `nestedObjectMembers`) | ✅ | ⬜ pending |
| 119-03-* | 03 | 1 | REFACTOR-05 | compile+integration | `./gradlew :kettle-compiler-plugin:test --rerun` (decomposes `IrModuleExtractor.extractClass` into its 3 named helpers; existing suite fully covers every branch, no new test) | ✅ | ⬜ pending |
| 119-04-* | 04 | 1 | REFACTOR-06 | regression (GREEN-first) | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataClassExtractionTest*" --rerun` (1 new pin for the uncovered secondary-constructor branch, before extraction) | ❌ Wave 0 | ⬜ pending |
| 119-05-* | 05 | 2 | REFACTOR-06 | compile+integration | `./gradlew :kettle-metadata-frontend:test --rerun` (decomposes `MetadataClassExtractor.extractClass` into 2 helpers named like the IR twins, `extractPrimaryConstructorParams`/`extractSecondaryConstructors`, each with `context(location: KSourceLocation, scope: TypeParameterScope)` since both call `toKotlin()`; the JVM internal name stays a direct `classFile.internalName` read; plus `:kettle-compiler-plugin:test --tests "*Differential*"` and `:kettle-testkit:test --tests "*InnerClassConsumerProofTest*"`) | ✅ | ⬜ pending |
| 119-06-* | 06 (closing) | 3 | REFACTOR-04, REFACTOR-05, REFACTOR-06 | acceptance | Two-detached-worktree before/after gate: `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`, `kettle-mapper` (control), all `--rerun --continue`; scope guard confined to the 3 target files + the 2 new pins; all 3 requirements ticked | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers REFACTOR-05 completely (`IrModuleExtractorTest.kt`'s 54 tests plus `InnerClass*Test*`/`ConstructorDefaultGroundTruthTest.kt`) and REFACTOR-06's ctor-param/outer-param-folding branch (`InnerClassConsumerProofTest.kt`). Two real coverage gaps, confirmed by repo-wide grep (not assumed), need a GREEN-first regression pin before their branch is touched, per this project's own precedent (Phases 116/117's own hazard pins):

1. **REFACTOR-04's standalone nested-object branch** (`Scala3TreePickler.kt`'s `moduleClass`) has zero unit-level pickler test coverage anywhere in the repo. Plan 119-01 must add one, confirmed GREEN on the unmodified code, before unifying the two blocks.
2. **REFACTOR-06's secondary-constructor extraction branch** (`MetadataClassExtractor.kt`) has zero coverage anywhere in the repo — no fixture under `kettle-metadata-frontend/` or `kettle-testkit/` even declares a secondary constructor. Plan 119-04 must add one, confirmed GREEN on the unmodified code, before extraction.

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (the 2 coverage gaps above are explicitly left for plans 119-01/119-04 to pin, not silently skipped)
- [x] No watch-mode flags
- [x] Feedback latency < 300s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-05
