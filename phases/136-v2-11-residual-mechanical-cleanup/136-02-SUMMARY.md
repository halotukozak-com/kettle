---
phase: 136-v2-11-residual-mechanical-cleanup
plan: 02
subsystem: build-hygiene
tags: [dedup, asm, kotlin-metadata, kettle-metadata-frontend, worktree-collision]

requires: []
provides:
  - "PHASE_BASE for the phase-wide before/after gate that the closing plan 136-03 runs"
  - "2/6 classNodeOf, 1/5 metadataAnnotation(), and 1/5 reconstructMetadataAnnotation() duplicate-helper sites consolidated onto MetadataReader"
affects: ["136-03"]

tech-stack:
  added: []
  patterns:
    - "ClassNode.metadataAnnotation()/AnnotationNode.toKotlinMetadata() are now public top-level functions in dev.kettle.metadata, the same visibility-widening move DEDUP-01 made for METADATA_DESC/value()"

key-files:
  created: []
  modified:
    - "kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt"
    - "kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt"
    - "kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt"
    - "kettle-testkit/src/test/kotlin/dev/kettle/testkit/ActualTypeAliasFixtureHygieneTest.kt"
    - ".planning/phases/136-v2-11-residual-mechanical-cleanup/136-02-SUMMARY.md"

key-decisions:
  - "Recomputed PHASE_BASE fresh at this execution's start (8313d887) rather than reusing the first attempt's 2872fab2, because the first attempt's Task 1 never reached its own done criteria (no baselines were ever captured) -- the only artifact referencing 2872fab2 was the stale SUMMARY this run overwrites, and no 136-03 gate run had consumed it yet"
  - "Did all editing and all Gradle verification in a detached worktree at PHASE_BASE, then copied the 4 final files into the main tree and committed by explicit pathspec, per the plan's shared-worktree discipline"

patterns-established: []

requirements-completed: []

duration: ~9min
completed: 2026-11-07
---

# Phase 136 Plan 02: Residual Metadata-Helper Dedup (DEDUP-10) Summary

**Widened `MetadataReader.kt`'s `metadataAnnotation()`/`toKotlinMetadata()` to public and routed `PerUnitEmissionRobustnessTest.kt` and `ActualTypeAliasFixtureHygieneTest.kt` through them, removing 2/6 `classNodeOf`, 1/5 `metadataAnnotation()`, and 1/5 `reconstructMetadataAnnotation()` duplicate sites with identical per-testcase results before/after; the 4 live-writer files stay deferred.**

PHASE_BASE: 8313d8871748198d3424ef736c596a9281444072

A prior execution attempt of this plan (2026-11-07 ~11:43 CET) stopped at Task 1's own preflight check with zero source edits: one of its 4 target files, `ActualTypeAliasFixtureHygieneTest.kt`, was dirty again under a live foreign writer at that exact moment (full evidence in `deferred-items.md`'s "Plan 136-02 execution attempt" subsection, and in the now-superseded prior version of this file). That collision resolved on its own: the concurrent session's work on that file, and on the other 3 target files, was independently committed in `8313d887` ("style: repo-wide idiom sweep...") before this execution began. This run re-verified all 4 targets clean with mtimes well past the 10-minute threshold, then ran the plan's Tasks 1-3 to completion.

## Performance

- **Duration:** ~9 min
- **Started:** 2026-11-07T12:57:38Z
- **Completed:** 2026-11-07T13:06:35Z
- **Tasks:** 3 of 3
- **Files modified:** 4 source files, plus this SUMMARY

## Accomplishments

- Widened `MetadataReader.kt`'s private `ClassNode.metadataAnnotation()` and `AnnotationNode.toKotlinMetadata()` to public top-level functions (with a new one-line KDoc on the first), the same visibility move DEDUP-01 made for `METADATA_DESC`/`value()`. `readMetadataLenient`'s body is byte-for-byte unchanged.
- Deleted `MetadataFixtures.kt`'s now-overload-ambiguous `ClassNode.metadataAnnotation()` copy and turned its `reconstructMetadataAnnotation()` into a one-line delegate: `metadataAnnotation()?.toKotlinMetadata()`. Removed the now-unused `AnnotationNode` import.
- `PerUnitEmissionRobustnessTest.kt`: deleted the private `classNodeOf`; routed `injectDanglingClassTypeParameterBound` through `MetadataReader.classNodeOf` and `node.metadataAnnotation()`; replaced the 9-line manual `Metadata(...)` reconstruction with `annotation.toKotlinMetadata()`. Removed `METADATA_DESC`, `value`, `ClassReader`, `ClassNode`, and the `kotlin.metadata.jvm.Metadata` imports (all now unused); kept `ClassWriter` and `AnnotationNode` (still used by `setAnnotationValue`/the write-back). Updated the KDoc's cross-reference sentence.
- `ActualTypeAliasFixtureHygieneTest.kt`: deleted the private `classNodeOf`, `ClassNode.metadataAnnotation()`, and `ClassNode.reconstructMetadataAnnotation()` trio; routed `readMetadata()` through `MetadataReader.classNodeOf(...)` and `node.metadataAnnotation()?.toKotlinMetadata()`. Removed `METADATA_DESC`, `value`, `ClassReader`, `AnnotationNode`, `ClassNode`, and `kotlin.metadata.jvm.Metadata` imports (all now unused).
- Proved coexistence with the 4 still-deferred live-writer files: `:kettle-testkit:compileTestKotlin` compiled them at their committed state, unmodified, alongside the widened public helpers, with 0 ambiguity/conflicting-overload hits.
- Ran a 6-module compile gate (`kettle-metadata-frontend` main+test, `kettle-consumer` test, `kettle-testkit` test, and the two downstream consumers `kettle-tasty-emitter` test and `kettle-compiler-plugin` test) -- all 6 `BUILD SUCCESSFUL`, 0 ambiguity hits, no new warnings in any of the 4 touched files versus the base logs.
- Per-testcase PASS/FAIL/SKIP parity confirmed identical before/after for all 3 gate scopes (`kettle-metadata-frontend` full module: 152 cases; `PerUnitEmissionRobustnessTest`: 4 cases; `ActualTypeAliasFixtureHygieneTest`: 4 cases) -- all three diffs are 0 bytes.
- Repo-wide residual census confirms exactly the expected 16 remaining declarations (2 canonical in `MetadataReader.kt`, 2 module-local fixture in `MetadataFixtures.kt`, 3 each in the 4 deferred files) -- no undisclosed duplicate surfaced.

## Task Commits

1. **Task 1: Preflight, PHASE_BASE capture, before-baseline (3 gate modules, detached worktree)** - no commit (read-only measurement; outputs under the session scratchpad)
2. **Task 2: Widen production helpers, de-duplicate the 2 clean test files (in the worktree)** - no commit (worktree-only edit, copied out in Task 3)
3. **Task 3: Per-testcase parity, copy to main tree, commit by pathspec** - `ddb0e221` (refactor, `MetadataReader.kt`+`MetadataFixtures.kt`) and `8a796430` (refactor, `PerUnitEmissionRobustnessTest.kt`+`ActualTypeAliasFixtureHygieneTest.kt`)

**Plan metadata:** `<this commit>` (docs: add plan summary)

## Files Created/Modified

- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt` - `metadataAnnotation()`/`toKotlinMetadata()` widened from `private` to public top-level functions.
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt` - deleted its own `metadataAnnotation()` (now overload-ambiguous); `reconstructMetadataAnnotation()` is a one-line delegate.
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt` - deleted private `classNodeOf`; routed `injectDanglingClassTypeParameterBound` through the production helpers.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ActualTypeAliasFixtureHygieneTest.kt` - deleted the private `classNodeOf`/`metadataAnnotation()`/`reconstructMetadataAnnotation()` trio; `readMetadata()` routes through the production helpers.
- `.planning/phases/136-v2-11-residual-mechanical-cleanup/136-02-SUMMARY.md` - this file, overwriting the prior attempt's "stopped at preflight, 0/6 shipped" version with this run's real outcome.

**Deferred, confirmed untouched** (verified via `git log --format=%s PHASE_BASE..HEAD -- <each>` showing no `136-02` subject):
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ContextReceiverTypesMeasurementTest.kt`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt`

## Decisions Made

- **Recomputed PHASE_BASE instead of reusing `2872fab2`.** The first attempt's own Task 1 never reached its stated done criteria ("PHASE_BASE is recorded, per-testcase baselines exist for all 3 gate modules, and all 4 targets are confirmed clean") -- it stopped before any baseline build ran. No downstream artifact (136-03 has not executed; no `136-GATE-EVIDENCE.md` exists yet) had consumed `2872fab2`. Between that commit and this run's actual HEAD (`8313d887`), only docs-only `136-02` commits and unrelated foreign commits landed -- no phase-136 source work. Treating this as a fresh Task 1 run and setting `PHASE_BASE` to the current HEAD at execution time, exactly as the plan's own Task 1 step 2 instructs, correctly excludes those foreign commits from the phase-wide diff range 136-03 will compute.
- **Did all edits and all Gradle verification in a detached worktree, never in the live main tree.** Per the plan's own protocol: the main tree has had multiple concurrent sessions writing to `kettle-testkit` test files throughout this session (confirmed live again via a running `gradlew test` process observed at completion time). Editing and compiling only in `$WT` kept this plan's verification free of that churn; only the 4 final files were copied back and committed by explicit pathspec.
- **Kept `ClassWriter` and `AnnotationNode` imports in `PerUnitEmissionRobustnessTest.kt`.** Both are still used outside the deleted block (`setAnnotationValue`'s receiver type, and the `ClassWriter(0)` write-back), so deleting them would have been a build break, not a cleanup.

## Deviations from Plan

None - plan executed exactly as written, including the required side-edit to `MetadataFixtures.kt` and the disclosed scope extension that folds in `reconstructMetadataAnnotation()`.

## DEDUP-10 status: PARTIAL

`classNodeOf`: 2/6 duplicates removed (`PerUnitEmissionRobustnessTest.kt`, `ActualTypeAliasFixtureHygieneTest.kt`).
`metadataAnnotation()`: 1/5 duplicates removed (`ActualTypeAliasFixtureHygieneTest.kt`; `MetadataFixtures.kt`'s copy was deleted as the required side-edit, not counted as one of the 5 test-duplicate removals).
`reconstructMetadataAnnotation()` (disclosed scope extension): 1/5 duplicates removed (`ActualTypeAliasFixtureHygieneTest.kt`), plus `PerUnitEmissionRobustnessTest.kt`'s equivalent inline lookup-and-reconstruct fold-in.

4 files remain deferred, each still holding its private 3-declaration trio, confirmed by the repo-wide residual census (`$S/residual.txt`, 16 lines total, matching the expected table exactly):
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ContextReceiverTypesMeasurementTest.kt`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt`

These 4 were deferred for the same live-foreign-writer reason recorded in `deferred-items.md`'s `DEDUP-10` section (now historical: all 4 were independently committed clean in `8313d887`, but this plan's own `files_modified` frontmatter never named them, so they are out of scope here per the dispatch's explicit instruction -- a future plan can pick them up). `:kettle-testkit:compileTestKotlin` confirms they still compile unmodified alongside the now-public `metadataAnnotation()`/`toKotlinMetadata()`, with 0 ambiguity hits, because none of the 4 imports the widened names (same-package-wins reasoning in `deferred-items.md`).

It stays `[ ]` in `REQUIREMENTS.md`, marked PARTIAL.

## Scope extension (disclosed)

Folded `AnnotationNode.toKotlinMetadata()` (previously `private` in `MetadataReader.kt`) into the same visibility-widening pass as `metadataAnnotation()`, and used it to remove a third duplicated shape, `reconstructMetadataAnnotation(): Metadata?`, that DEDUP-10's literal requirement text does not name:
- `ActualTypeAliasFixtureHygieneTest.kt`'s private `reconstructMetadataAnnotation()` is deleted; `readMetadata()` now calls `node.metadataAnnotation()?.toKotlinMetadata()` directly.
- `PerUnitEmissionRobustnessTest.kt`'s inline `visibleAnnotations.orEmpty().firstOrNull { ... }` lookup plus its 9-line manual `Metadata(...)` reconstruction (the same recipe, written out longhand rather than as a named helper) is replaced by `node.metadataAnnotation()` and `annotation.toKotlinMetadata()`.
- The required side-edit this extension forces: `MetadataFixtures.kt`'s own public `fun ClassNode.metadataAnnotation()` is deleted, because once the production copy in the same package (`dev.kettle.metadata`) becomes public, two same-signature top-level functions in one package would make every call overload-ambiguous. Its `reconstructMetadataAnnotation()` stays as module-local fixture API (3 clean test-file callers), now a one-line delegate to the same production `toKotlinMetadata()`.

**REQUIREMENTS.md is not ticked.** This plan did not edit `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, or `.planning/STATE.md` -- they remain exactly as they were before this plan ran.

## Issues Encountered

None in this execution. The only issue in this plan's history was the prior attempt's preflight collision, which is now resolved (see the note at the top of this file and `deferred-items.md`'s "Plan 136-02 execution attempt" subsection, left in place as historical record).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

The closing plan 136-03 can read `PHASE_BASE` (`8313d887`) from this file for its phase-wide gate. The 4 deferred `kettle-testkit/.../consumer/` files remain candidates for a future DEDUP-10 follow-up plan, now that they are independently clean (confirmed via `8313d887`) -- but they are outside this plan's `files_modified` scope and were deliberately left untouched.

---
*Phase: 136-v2-11-residual-mechanical-cleanup*
*Completed: 2026-11-07*

## Self-Check: PASSED

- `git log --oneline --all | grep -q ddb0e221` and `... | grep -q 8a796430` both resolve: both refactor commits exist.
- `git show --stat ddb0e221` lists exactly `MetadataReader.kt` and `MetadataFixtures.kt`; `git show --stat 8a796430` lists exactly `PerUnitEmissionRobustnessTest.kt` and `ActualTypeAliasFixtureHygieneTest.kt`. Re-verified at write time.
- `grep -cE '^private fun (ClassNode\.)?(classNodeOf|metadataAnnotation|reconstructMetadataAnnotation)\('` on `PerUnitEmissionRobustnessTest.kt` and `ActualTypeAliasFixtureHygieneTest.kt` in the main tree both print `0`, re-checked after the copy-and-commit step.
- `$S/mf.diff`, `$S/consumer.diff`, `$S/testkit.diff` are all 0 bytes (re-confirmed via `wc -c`).
- `$S/residual.txt` has exactly 16 lines, matching the expected 2+2+3+3+3+3 breakdown.
- `git diff --cached --name-status` after both commits shows nothing staged beyond the commits themselves -- no foreign entries existed in this run's preflight, and none were introduced.
- `grep -cE '^- \[x\] \*\*DEDUP-10' .planning/REQUIREMENTS.md` prints `0`: confirmed `REQUIREMENTS.md` untouched.
- `git worktree list` no longer lists the plan's worktree; removed cleanly with `--force` after all copies completed.
- `PHASE_BASE: 8313d8871748198d3424ef736c596a9281444072` line present and matches `$S/PHASE_BASE` and `git rev-parse` at Task 1's start.
