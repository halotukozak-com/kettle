---
phase: 121
slug: comment-cleanup
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-05
---

# Phase 121 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `test` tasks per module |
| **Config file** | each module's own `build.gradle.kts`; no shared root test config |
| **Quick run command** | `./gradlew :MODULE:test --tests '*Name*' --rerun` |
| **Full suite command** | `./gradlew :MODULE:test --continue --console=plain` per module, or a combined `--continue` run across all 9 gate modules |
| **Estimated runtime** | ~15-20 minutes for the full suite command |

---

## Sampling Rate

- **After every task commit:** `./gradlew :MODULE:compileKotlin --rerun` (comment edits can still break compilation if a stray unescaped `*/` or unbalanced bracket is introduced inside a rewritten KDoc block) plus a grep confirming the removed phrase is gone everywhere intended.
- **After every plan wave:** full `:MODULE:test` for every module the plan's files live in.
- **Phase gate:** the closing plan's fresh two-detached-worktree before/after full-suite run across all 9 gate modules (the largest gate set in this milestone — `kettle-model`, `kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-consumer-support` — new to this milestone's gate, `kettle-testkit`, `kettle-metadata-frontend`, `kettle-gradle-plugin` — new, transitively touched), byte-identical pass/fail/skip counts expected with zero exceptions (this phase makes zero behavior change, unlike every prior phase in this milestone).
- **Max feedback latency:** ~300 seconds (compile-only gate)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 121-01-* | 01 | 1 | COMMENT-01 | compile+diff | `./gradlew :kettle-mapper:compileKotlin :kettle-mapper:test --rerun` (rewrites refactor-history comments in `FunctionMapping.kt`, `ClassDefMapping.kt`, `NestedClassRouting.kt`, `Scala3TypeMapping.kt`, `KotlinDecls.kt`: audit items 1-5, 9 and 10 plus 10 planning-time same-file additions; `:kettle-mapper:compileKotlin` compiles kettle-model's `KotlinDecls.kt` transitively) | ✅ | ⬜ pending |
| 121-02-* | 02 | 1 | COMMENT-01 | compile+diff | `./gradlew :kettle-consumer-support:compileKotlin :kettle-consumer-support:test --rerun` (rewrites `KotlinJarClassifier.kt`; `UnsupportedFeature.kt`'s `trackedAs` data strings explicitly OUT OF SCOPE — not comments, a code/data change) | ✅ | ⬜ pending |
| 121-03-* | 03 | 1 | COMMENT-01 | compile+diff | `./gradlew :kettle-tasty-emitter:compileKotlin :kettle-tasty-emitter:test --rerun` (rewrites `Scala3TreePickler.kt`'s 15 refactor-history sites: research's 7 plus 8 planning-time additions; citations untouched) | ✅ | ⬜ pending |
| 121-04-* | 04 | 2 | COMMENT-02, COMMENT-03 | compile+diff | `./gradlew :kettle-model:compileKotlin :kettle-model:test --rerun :kettle-tasty-emitter:compileKotlin :kettle-tasty-emitter:test --rerun` (trims `Scala3Tree.kt`'s repeated per-field KDoc boilerplate, pointing each field at its real mechanism owner; consolidates `Scala3TreePickler.kt`'s repeated citation-trailer wording into a class KDoc glossary while keeping each site's specific test pointer, re-pointing 5 citations to test classes deleted in `e1423f07` at their `tastyDumpFixtures/` replacements) | ✅ | ⬜ pending |
| 121-05-* | 05 (closing) | 3 | COMMENT-01, COMMENT-02, COMMENT-03 | acceptance | Two-detached-worktree before/after gate: all 9 modules, `--rerun --continue`; scope guard confirms comment-only diffs (zero code/assertion-line changes, with the `UnsupportedFeature.kt` exclusion explicitly confirmed, not silently dropped); all 3 requirements ticked | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

None. This phase adds zero new tests — it is a pure comment/KDoc rewrite with no new or changed behavior to pin. Its own "test" is the before/after diff itself: every touched module's existing suite, re-run before and after, is the whole verification mechanism. Existing infrastructure covers all phase requirements.

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (none needed — no new behavior exists to test)
- [x] No watch-mode flags
- [x] Feedback latency < 300s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-05
