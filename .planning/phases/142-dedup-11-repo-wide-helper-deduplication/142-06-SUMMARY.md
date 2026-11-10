---
phase: 142-dedup-11-repo-wide-helper-deduplication
plan: 06
requirements: [DEDUP-11]
key-files:
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CollisionClasspathHelpers.kt
    - seven *CollisionTest.kt files in the same directory
---

# Phase 142 Plan 06: Collision-test helper dedup Summary

filesFor, selectHeadline, artifactKey and dedupeByHighestVersion now live once in CollisionClasspathHelpers.kt (collisionFilesFor, collisionSelectHeadline, collisionArtifactKey, collisionDedupeByHighestVersion); the seven collision tests call them.

Commit: 57a2b69f (refactor(142-06)). 78 insertions, 223 deletions, only files_modified touched.

## Verdicts

| Group | Verdict | Copies removed |
|-------|---------|----------------|
| artifactKey | CONSOLIDATE (existing shared fn) | 6 |
| dedupeByHighestVersion | CONSOLIDATE (existing shared fn) | 6 |
| filesFor | CONSOLIDATE (new shared fn) | 7 |
| selectHeadline | CONSOLIDATE (new shared fn) | 7 |

No KEEPs. Bodies were identical to the shared versions; only KDoc differed (JsonReflectiveLibraries had longer prose KDoc, dropped in favour of the shared KDoc). Unused java.io.File imports were removed from the files that no longer use it.

## Deviations

- Worked directly in the main tree (instructed by the orchestrator) with explicit-pathspec commit instead of the worktree and temp-index recipe. Foreign dirty files seen and untouched: kettle-consumer-support (KettleDoctorReportTest, KotlinJarClassifierTest, untracked ClassFileFixtures.kt) and kettle-metadata-frontend (DataEnumSealedExtractionTest, MetadataFixtures, PermittedSubclassesExtractionTest).

## Unverified

- Group-check scan scripts not run; replaced by grep confirming no private copies remain.
- Targeted `:kettle-testkit:compileTestKotlin` failed in an upstream module (`:kettle-consumer:compileKotlin`, "Unresolved reference 'util'" at DerivedJarAssembler.kt:13), caused by foreign in-progress edits, not this plan; testkit test sources were not compiled locally.
- CI run id and before/after JUnit totals: not recorded (no push). IDE duplicate cross-check unavailable (idea MCP connection refused).
