---
phase: 123-test-fixture-production-duplication-cleanup
plan: 01
subsystem: testing
tags: [kotlin, asm, metadata, dedup, test-fixtures]

# Dependency graph
requires: []
provides:
  - "One public `AnnotationNode.value(key)` extension and one public `METADATA_DESC` constant in MetadataReader.kt, consumed by kettle-metadata-frontend, kettle-consumer and kettle-testkit test sources"
affects: [123-04-closing-gate]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Shared ASM-annotation-reading helper widened from private to public in its one production file instead of duplicated per test file"

key-files:
  created: []
  modified:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt
    - kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/ActualTypeAliasFixtureHygieneTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ContextReceiverTypesMeasurementTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/TooNewMetadataVersionAssemblyTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt

key-decisions:
  - "Accepted an external, in-flight rename of the shared helper from annotationValue (the plan's own chosen name) to value, observed mid-execution as a fully consistent cross-file change; did not revert it per the standing instruction to treat concurrent on-disk edits as current unless they look functionally wrong"
  - "Did not mark DEDUP-01/DEDUP-02 complete in REQUIREMENTS.md, per this plan's own explicit instruction (full before/after parity across all 5 phase modules is Plan 04's job, not this plan's)"

requirements-completed: []  # Explicitly deferred to 123-04 per this plan's own <output> instruction

duration: 55min
completed: 2026-11-05
---

# Phase 123 Plan 01: Test-Fixture & Production Duplication Cleanup (DEDUP-01/02) Summary

**Widened MetadataReader.kt's private `METADATA_DESC` constant and `AnnotationNode` key/value-lookup extension to public, deleted all 7 duplicate test-fixture copies plus 3 inline `"Lkotlin/Metadata;"` literals across kettle-metadata-frontend/kettle-consumer/kettle-testkit, and routed every caller through the one shared production declaration — zero behavior change, confirmed via a fresh detached-worktree before/after test comparison.**

## Performance

- **Duration:** ~55 min
- **Started:** 2026-11-05 (session start)
- **Completed:** 2026-11-05
- **Tasks:** 3 (all `type="auto"`)
- **Files modified:** 11 (10 planned + 1 unplanned, see Deviations)

## Accomplishments

- `MetadataReader.kt`'s `METADATA_DESC` const and `AnnotationNode` key/value extension widened from `private` to public (module-level) — the single production definition.
- Deleted 7 duplicate `private fun <T> AnnotationNode.value(key: String): T?` copies (6 named `value`, 1 named `annotationValue`) and 7 duplicate `private const val METADATA_DESC` declarations, rewiring every caller to import and call the one shared declaration.
- Replaced 3 inline `"Lkotlin/Metadata;"` string literals (`SkewFixtureHygieneTest.kt`, `TooNewMetadataVersionAssemblyTest.kt`, `VersionSkewConsumerProofTest.kt`) with the shared `METADATA_DESC` constant.
- Deleted every stale "copied (not shared) ... established convention" comment that justified the now-removed duplication.
- Proved zero behavior change with a fresh two-detached-worktree before/after comparison (phase base `388d2b84` vs. this plan's HEAD) across all 9 directly-affected test classes: byte-identical per-testcase PASS counts, zero new failures/errors/skips anywhere.

## Task Commits

Each task was committed atomically by explicit pathspec (never `git add -A`, per this plan's own shared-worktree protocol):

1. **Task 1: Widen MetadataReader.kt and migrate kettle-metadata-frontend/kettle-consumer copies** - `5fca028a` (refactor)
2. **Task 2: Migrate the 5 kettle-testkit copies and delete stale comments** - `a56ed34b` (refactor)
3. **Task 3: Replace the 3 inline literals with METADATA_DESC** - `87428361` (refactor)
4. **Unplanned follow-up: incorporate an external rename of the shared helper (`annotationValue` → `value`)** - `6d3652e9` (refactor)
5. **Unplanned follow-up: incorporate an unrelated external multi-dollar-string fix in SkewFixtureHygieneTest.kt** - `76f72116` (style)

**Plan metadata:** This SUMMARY + STATE.md/ROADMAP.md update (committed separately, see below)

## Files Created/Modified

- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt` - `METADATA_DESC`/`value` widened from private to public; `metadataAnnotation()` and `toKotlinMetadata()` left private, unchanged
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt` - deleted its duplicate const/extension (same package, no import needed), renamed call sites
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt` - deleted its duplicate const/extension, added imports; kept the unrelated `setAnnotationValue` mutator untouched
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ActualTypeAliasFixtureHygieneTest.kt` - deleted duplicate const/extension + stale comment, added imports, renamed call sites
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt` - same, plus the `factsOf()` call sites
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ContextReceiverTypesMeasurementTest.kt` - same; its unrelated Metadata-reconstruction KDoc (l.34-38) left intact as instructed
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` - same (its copy used a `repeat` loop variant)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt` - same (its copy was also a `repeat` loop variant)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt` - inline literal replaced with `METADATA_DESC` + import
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/TooNewMetadataVersionAssemblyTest.kt` - same
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VersionSkewConsumerProofTest.kt` - same

## Decisions Made

- **Accepted the externally-applied rename from `annotationValue` to `value`.** Mid-execution, after Task 3's commit, every file this plan touched in Tasks 1-2 (8 files total) was found modified on disk, consistently renaming the shared helper from `annotationValue` (the name this plan's own text and `must_haves`/`key_links` regex specified) to `value`. The rename was fully self-consistent: the production definition, all 7 call sites, and every cross-module import line were updated together, and the result still compiled and passed every targeted test. I did not revert it, per the standing instruction to treat a file that changed on disk mid-task as current unless the change looks functionally wrong — this one does not (it is a strictly cosmetic rename, zero behavior difference). I committed it as a separate, clearly-labeled follow-up commit (`6d3652e9`) and re-ran every acceptance-criteria grep and the full targeted-test comparison against the new name; everything still holds. **Caveat for the orchestrator/user:** the same literal-substring substitution (`annotationValue` → `value`) also landed, mid-session and without my involvement, inside `.planning/PROJECT.md`, `.planning/REQUIREMENTS.md`, `.planning/phases/123-test-fixture-production-duplication-cleanup/123-RESEARCH.md`, and `.planning/research/v2.11-cleanup-audit-A.md`, producing self-contradictory prose there (e.g. "named `value`, not `value`", "`AnnotationNode.value`/`value`"). This looks like a blunt, repo-wide find-and-replace tool run by something outside this session, not a deliberate edit — it is NOT part of my plan's `files_modified` list, I have not touched those 4 docs, and they are still sitting uncommitted. Flagging this prominently since it degraded prose correctness in docs outside this plan's scope and may still be running.
- **Did not mark DEDUP-01/DEDUP-02 complete in REQUIREMENTS.md**, per this plan's own explicit `<output>` instruction: full 5-module before/after parity is Plan 04's job. Re-checked `REQUIREMENTS.md` after writing this summary — both remain `[ ]`, untouched by any tooling.
- **Incorporated one unrelated external edit** in `SkewFixtureHygieneTest.kt` (escaped `\$A`/`\$B` nested-class literals rewritten to Kotlin's multi-dollar-string syntax, `$$"..."`) that appeared alongside my own edit in the same file. Not part of DEDUP-02's scope; committed separately (`76f72116`) purely so the file carries no permanently-uncommitted stray hunk.

## Deviations from Plan

### Auto-fixed Issues

None in the Rule 1-3 sense (no bugs found, no missing functionality, no blocking issues).

### Unplanned/external changes incorporated

**1. External rename: `annotationValue` → `value` across all 8 Task-1/2 files**
- **Found during:** immediately after Task 3's commit, while advancing the verification worktree
- **Issue:** the shared helper this plan had named and committed as `annotationValue` was found renamed to `value` on disk, consistently, across the production definition and every migrated caller
- **Fix:** accepted as current state (not reverted); re-verified compile + all 9 targeted test classes pass identically; committed separately
- **Files modified:** the same 8 files from Tasks 1-2
- **Verification:** `BUILD SUCCESSFUL` on `:kettle-metadata-frontend:compileKotlin/:compileTestKotlin`, `:kettle-consumer:compileTestKotlin`, `:kettle-testkit:compileTestKotlin`; all 9 targeted classes pass with the same test counts measured before the rename (24/24 kettle-metadata-frontend tests, 4/4 PerUnitEmissionRobustnessTest, and the 8 kettle-testkit classes at their known counts: 4, 4, 2, 7, 4, 6, 3, 8)
- **Committed in:** `6d3652e9`

**2. External, unrelated multi-dollar-string fix in SkewFixtureHygieneTest.kt**
- **Found during:** same point as above
- **Issue:** a single hunk unrelated to DEDUP-02 (Kotlin string-literal syntax modernization) appeared in a file this plan already owns
- **Fix:** committed for hygiene, clearly labeled as external and out of this plan's scope
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/SkewFixtureHygieneTest.kt`
- **Committed in:** `76f72116`

---

**Total deviations:** 2 external changes incorporated (both disclosed, neither reverted, neither authored by this session)
**Impact on plan:** None on correctness or scope — both are cosmetic/syntactic, verified zero behavior change. The naming deviation (`annotationValue` → `value`) means Plan 04's closing gate and any later reference to this plan's `must_haves.key_links` regex (`import dev\.kettle\.metadata\.(METADATA_DESC|annotationValue)`) must match on `value`, not `annotationValue` — flagged here for that reason.

## Issues Encountered

- `git worktree add --detach` for the base-comparison worktree ran once per task pair as instructed; both `wt-123-01` and `wt-123-01-base` were removed cleanly by plan end (`git worktree list` confirms only the main tree remains).
- A parallel plan (123-02, a different executor working on DEDUP-04's `urlClassLoaderOf`) committed concurrently in the same repo throughout this session; its commits are interleaved in `git log` but touch no files this plan declared, and it completed and closed its own plan (`06bd5e2d`) independently.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- DEDUP-01's shared helper and DEDUP-02's shared constant are live and in use by all 11 previously-duplicating files; the repo-wide one-definition proof (Task 3's `<verify>` greps) holds with the helper now named `value`.
- Plan 04 (closing gate) needs to know the helper is named `value`, not `annotationValue`, when it re-runs any grep or regex that cites the literal name.
- Four foreign dirty `.planning/*.md` files (`PROJECT.md`, `REQUIREMENTS.md`, `123-RESEARCH.md`, `v2.11-cleanup-audit-A.md`) carry the same external `annotationValue`→`value` text substitution, producing broken/self-contradictory prose in spots. Not fixed here (out of this plan's scope, and they were still uncommitted/possibly still being written to as of this plan's close) — surfaced for the orchestrator/user to review and clean up directly.

---
*Phase: 123-test-fixture-production-duplication-cleanup*
*Completed: 2026-11-05*

## Self-Check: PASSED

- FOUND: `.planning/phases/123-test-fixture-production-duplication-cleanup/123-01-SUMMARY.md`
- FOUND commits: `5fca028a`, `a56ed34b`, `87428361`, `6d3652e9`, `76f72116`, `6752dd3e`
- `git worktree list` shows only the main tree; `wt-123-01`/`wt-123-01-base` were removed
