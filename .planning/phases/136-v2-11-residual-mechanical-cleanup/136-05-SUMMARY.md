---
phase: 136-v2-11-residual-mechanical-cleanup
plan: 05
subsystem: testing
tags: [dedup, kettle-testkit, kettle-metadata-frontend, MetadataReader]
requires:
  - phase: 136-02
    provides: public MetadataReader.classNodeOf, ClassNode.metadataAnnotation, AnnotationNode.toKotlinMetadata
  - phase: 136-04
    provides: DEDUP-09 call-site routing
provides:
  - DEDUP-10 sites removed (12 private declarations + MetadataFixtures.classNodeOf body)
affects: [142-02, 142-07, 142-12, 142-13]
key-files:
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ContextReceiverTypesMeasurementTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt
decisions:
  - classNodeWithCodeOf kept (reads with flag 0, not a duplicate)
metrics:
  completed: 2026-11-10
---

# Phase 136 Plan 05: DEDUP-10 testkit/metadata-frontend dedup Summary

Four kettle-testkit consumer tests now call `MetadataReader.classNodeOf`, `ClassNode.metadataAnnotation()` and
`AnnotationNode.toKotlinMetadata()` instead of 12 private copies; `MetadataFixtures.classNodeOf` is a one-line
delegate to `MetadataReader.classNodeOf`.

## Commits

- cd9715b2 refactor(136-05): route kettle-testkit consumer tests through MetadataReader helpers (Task 1)
- 4d5f8c8a refactor(136-05): MetadataFixtures.classNodeOf delegates to MetadataReader (Task 2)
- Task 3 bookkeeping (this SUMMARY, gate evidence, deferred-items): see the docs(136-05) commit that follows.

## Semantic check of copies (T-136-05-01)

All 12 private copies were compared with the production bodies before deletion: `classNodeOf` used
`ClassReader.SKIP_CODE`; `metadataAnnotation()` matched on `METADATA_DESC`; `reconstructMetadataAnnotation()`
built `Metadata(k, mv, d1, d2, xs, pn, xi)` identically to `toKotlinMetadata()`. No differing copy was found, so
none was kept. Call-site mapping: `n.reconstructMetadataAnnotation()` -> `n.metadataAnnotation()?.toKotlinMetadata()`.
Imports were tidied (`ClassReader`/`ClassNode` kept in MultiFileClassGroundTruthTest for `classNodeWithCodeOf`).

## Verification

- `./gradlew --no-daemon :kettle-metadata-frontend:compileTestKotlin :kettle-testkit:compileTestKotlin`:
  BUILD SUCCESSFUL, no `e:` lines, no ambiguity/Conflicting overloads.
- Closing grep (a) `git grep -nE 'URLClassLoader\(' -- '*.kt' ':!.planning'`:
  ```
  kettle-testkit/.../DerivedStdlibSelfConsistencyTest.kt:57:  (KDoc mention)
  kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt:8:  URLClassLoader(paths.map ...
  ```
- Closing grep (b) `git grep -nE 'fun (ClassNode\.)?(classNodeOf|metadataAnnotation|reconstructMetadataAnnotation)\(' -- '*.kt' ':!.planning'`:
  ```
  kettle-metadata-frontend/src/main/.../MetadataReader.kt:33 classNodeOf
  kettle-metadata-frontend/src/main/.../MetadataReader.kt:59 metadataAnnotation
  kettle-metadata-frontend/src/test/.../MetadataFixtures.kt:20 classNodeOf (delegate)
  kettle-metadata-frontend/src/test/.../MetadataFixtures.kt:30 reconstructMetadataAnnotation (delegate)
  ```
  Only the expected sites remain.

## Open item

CI per-testcase parity: PENDING. 136-04 files are covered by CI run 42900239944 (head 07c85d9e, green, as reported by
the orchestrator), but the 136-05 files (kettle-testkit 4 classes, kettle-metadata-frontend module) and the new
head have no CI run yet. REQUIREMENTS.md / ROADMAP.md ticks for DEDUP-09/DEDUP-10 and Phase 136 are NOT done here.

## Deviations from Plan

None - plan executed as written, except that the compile gate ran in the main tree (targeted
`compileTestKotlin`, per orchestrator instruction) rather than a detached worktree.

## Self-Check: PASSED
