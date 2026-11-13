---
phase: 121
slug: comment-cleanup
status: complete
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
| 121-01-* | 01 | 1 | COMMENT-01 | compile+diff | `./gradlew :kettle-mapper:compileKotlin :kettle-mapper:test --rerun` (rewrites refactor-history comments in `FunctionMapping.kt`, `ClassDefMapping.kt`, `NestedClassRouting.kt`, `Scala3TypeMapping.kt`, `KotlinDecls.kt`: audit items 1-5, 9 and 10 plus 10 planning-time same-file additions; `:kettle-mapper:compileKotlin` compiles kettle-model's `KotlinDecls.kt` transitively) | ✅ | ✅ green |
| 121-02-* | 02 | 1 | COMMENT-01 | compile+diff | `./gradlew :kettle-consumer-support:compileKotlin :kettle-consumer-support:test --rerun` (rewrites `KotlinJarClassifier.kt`; `UnsupportedFeature.kt`'s `trackedAs` data strings explicitly OUT OF SCOPE — not comments, a code/data change) | ✅ | ✅ green |
| 121-03-* | 03 | 1 | COMMENT-01 | compile+diff | `./gradlew :kettle-tasty-emitter:compileKotlin :kettle-tasty-emitter:test --rerun` (rewrites `Scala3TreePickler.kt`'s 15 refactor-history sites: research's 7 plus 8 planning-time additions; citations untouched) | ✅ | ✅ green |
| 121-04-* | 04 | 2 | COMMENT-02, COMMENT-03 | compile+diff | `./gradlew :kettle-model:compileKotlin :kettle-model:test --rerun :kettle-tasty-emitter:compileKotlin :kettle-tasty-emitter:test --rerun` (trims `Scala3Tree.kt`'s repeated per-field KDoc boilerplate, pointing each field at its real mechanism owner; consolidates `Scala3TreePickler.kt`'s repeated citation-trailer wording into a class KDoc glossary while keeping each site's specific test pointer, re-pointing 5 citations to test classes deleted in `e1423f07` at their `tastyDumpFixtures/` replacements) | ✅ | ✅ green |
| 121-05-* | 05 (closing) | 3 | COMMENT-01, COMMENT-02, COMMENT-03 | acceptance | Two-detached-worktree before/after gate: all 9 modules, `--rerun --continue`; scope guard confirms comment-only diffs (zero code/assertion-line changes, with the `UnsupportedFeature.kt` exclusion explicitly confirmed, not silently dropped); all 3 requirements ticked | ✅ | ✅ green |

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

---

## Scope Decision Outcome

- **`UnsupportedFeature.kt` exclusion.** `trackedAs` is a real `val trackedAs: String` enum-constructor field, read by `UnsupportedFeature.render()` and printed verbatim into every refusal diagnostic (`" [${construct.label}; tracked as ${construct.trackedAs}]"`). Rewriting its three data strings (`"v0.6 candidate"`, `"BOUNDS-02 residual (v2)"` x2) would be a genuine code/data change, not a comment edit, and would break SC4 (comment-only diffs). 121-02 recorded this exclusion with grep evidence; this plan re-proves the file has a zero diff across the whole phase (`git diff --name-only PHASE_BASE..PHASE_HEAD -- UnsupportedFeature.kt` prints nothing) and that all three `trackedAs` strings and the `render()` format string are still present. Two disclosed-but-unedited KDoc lines (`UnsupportedFeature.kt:47`, `:122`) remain out of this milestone's scope, left for a later pass.
- **SC1 file-list correction.** The sealed-object `superClass` comment research originally attributed to `ClassDefMapping.kt` actually lives in `NestedClassRouting.kt` (moved there by Phase 118's file split). `Scala3TreePickler.kt` (audit item 6) was missing from the original SC1 file list entirely and was added at planning time; its 15 refactor-history sites (research's 7 plus 8 planning-time additions) were closed by 121-03.
- **Planning-time same-file additions.** A fresh same-kind grep over each already-touched file found additional refactor-history/version-citation comments beyond the audit's original item list: 10 in 121-01 (mapper/model cluster), 8 in 121-03 (`Scala3TreePickler.kt`), and 1 in 121-04 (a stray "keeps the original byte path" phrase in `Scala3TypeAlias.typeParams`'s KDoc). All were rewritten in the same pass as their host file's other sites, with no new files touched beyond the 8 declared in `files_modified`.
- **COMMENT-02 per-field owner correction.** Each `Scala3DefDef`/`Scala3ObjectDef` field KDoc now points at its real mechanism owner: the TASTY-shape field group points at `Scala3TreePickler.defDef()` (confirmed by a fresh `grep -oE '\bdef\.[a-zA-Z]+'` against the live pickler before any field KDoc was touched), while the runtime-backing field group (`jvmOwnerInternalName`, `jvmOwnerIsStatic`, `synthesis`, etc.) points at `RuntimeBackingSpecBuilders` in plain backtick text, not a KDoc `[link]` — `kettle-model` cannot resolve a cross-module link into `kettle-tasty-emitter`, and `RuntimeBackingSpecBuilders` lives in the excluded `emitter/classfile/` directory, which this plan may name but not edit.
- **COMMENT-03 information-preserving reading and the 5 re-pointed dangling citations.** The 14 per-call-site `*GroundTruthTest`/`*AcceptanceTest` citation trailers in `Scala3TreePickler.kt` were consolidated into one class-KDoc `(proof: X)` glossary paragraph plus 13 bare `(proof: X)` pointers (one true duplicate collapsed into a cross-reference), stating the proof pointer once per site rather than repeating preamble wording ("Ground-truth measured...", "Tag measured by...") everywhere. 5 of those citations named test classes/constants deleted by commit `e1423f07` (`TrailingUsingClauseGroundTruthTest`, `MutablePropertyGroundTruthTest` x2, `GenericTypeAliasGroundTruthTest.GENERIC_ALIAS_TAGS`, `CaseClassGroundTruthTest`); each was re-pointed at its live `tastyDumpFixtures/` replacement folder (confirmed to exist on disk by this plan's closing gate), so no dangling reference remains.
- **The 9-module gate, zero exceptions.** Plan 121-05's fresh two-detached-worktree before/after gate ran all 9 ROADMAP SC5 modules (`kettle-model`, `kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend`, `kettle-consumer-support`, `kettle-gradle-plugin`) with `--rerun --continue`, PHASE_BASE `2de94901` vs PHASE_HEAD `d45cb335`: every module's per-testcase diff was empty (zero `<`/`>` lines), the widest and cleanest gate in this milestone, confirming this phase's own stated premise that it changes zero behavior anywhere. See `121-05-SUMMARY.md` for the full per-module table and both named pre-existing-failure clusters (`kettle-testkit`'s `MultiFileFacadeFixtureTest`/`ContextReuseCanaryTest` pair, reproduced from Phase 114 onward; `kettle-gradle-plugin`'s 22 external-tool-dependent sbt/mill/scala-cli failures, new to this milestone's gate and reproduced identically on both trees).
