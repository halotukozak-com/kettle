# Phase 136 Deferred Items

Recorded at planning time (2026-11-07 ~11:06 CET). A concurrent session is actively editing the shared
worktree. Each file below was dirty in `git status --short` with an mtime minutes old, so it has a live
writer. Per `shared-worktree-foreign-dirty-files`, this phase does not touch, stage, stash, or surgically edit
around any of them. Each one goes to a later pass with an explicit precondition. None is dropped silently.

## DEDUP-09: 2 of 6 `URLClassLoader(` sites deferred

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt`: 2 sites (planning-time
  lines 48 and 112, both `URLClassLoader(arrayOf(tmp.toUri().toURL()), ClassLoader.getPlatformClassLoader())`).
  - Why deferred: the file is ` M` in `git status --short` with mtime `Nov 7 11:05:36` (about one minute
    before planning). The concurrent session is converting `assertThrows(X::class.java) {}` to the reified
    form in this file right now.
  - Migration once unblocked: `urlClassLoaderOf([tmp], ClassLoader.getPlatformClassLoader())` plus
    `import dev.kettle.util.urlClassLoaderOf`. This is the same shape Plan 136-01 applies to the 4 clean sites.
    The factory needs no change.
  - Precondition to resume: `git status --short -- kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt`
    prints nothing, checked immediately before editing.

DEDUP-09 ships PARTIAL in this phase: 4 of 6 sites are migrated (`ModuleFacadeRuntimeBackingTest.kt` 1,
`RuntimeBackingPassTest.kt` 3). It stays `[ ]` in REQUIREMENTS.md until the 2 sites above land.

## DEDUP-10: 1 of 6 duplicate-helper files deferred

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ContextReceiverTypesMeasurementTest.kt`: one
  private `classNodeOf`, one private `ClassNode.metadataAnnotation()` and one private
  `ClassNode.reconstructMetadataAnnotation()` (planning-time lines 18, 22, 31).
  - Why deferred: the file is ` M` with mtime `Nov 7 10:56:26`, and the concurrent session is rewriting
    `reconstructMetadataAnnotation()` bodies to expression form in it.
  - Coexistence: once Plan 136-02 makes `dev.kettle.metadata.metadataAnnotation()` and
    `dev.kettle.metadata.toKotlinMetadata()` public, this file still compiles unchanged. Its own copies are
    private top-level declarations in package `dev.kettle.testkit.consumer`, and it does not import the
    `dev.kettle.metadata` names (its only `dev.kettle.metadata` imports are `METADATA_DESC` and `value`). A
    same-package declaration takes priority over a declaration it has not imported, so no overload ambiguity
    arises. Four sibling files in the same package already declare identical private copies today, which
    shows that private top-level copies in different files do not conflict.
  - Migration once unblocked: delete the 3 private helpers. Route `classNodeOf(x)` to
    `MetadataReader.classNodeOf(x)` and `n.reconstructMetadataAnnotation()` to
    `n.metadataAnnotation()?.toKotlinMetadata()`. Add the 3 `dev.kettle.metadata` imports and drop any that
    become unused. This is the same recipe Plan 136-02 applies to the 4 clean testkit files.
  - Precondition to resume: `git status --short -- kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ContextReceiverTypesMeasurementTest.kt`
    prints nothing, checked immediately before editing.

DEDUP-10 ships PARTIAL in this phase: 5 of 6 `classNodeOf` duplicates and 4 of 5 `metadataAnnotation()`
duplicates are removed. Separately, as a disclosed scope extension, 4 of 5 `reconstructMetadataAnnotation()`
duplicates go too, along with the inline lookup and `Metadata(...)` reconstruction in
`PerUnitEmissionRobustnessTest.kt`. DEDUP-10 stays `[ ]` until the file above lands.

## TESTUTIL-01: `ConsumerMainTest.kt` import migration deferred (out of TESTUTIL-01's own scope)

- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/ConsumerMainTest.kt` imports
  `org.junit.jupiter.api.assertThrows` (planning-time line 6).
  - Why deferred: the file is ` M` with mtime `Nov 7 10:41:06`, a live writer. TESTUTIL-01 only requires the
    helper to exist and be consumable from `kettle-consumer`. Plan 136-03 proves that with a new test file.
  - Migration once unblocked (optional; nothing requires it): switch the import to
    `dev.kettle.util.assertThrows`.
  - Precondition to resume: `git status --short -- kettle-consumer/src/test/kotlin/dev/kettle/consumer/ConsumerMainTest.kt`
    prints nothing.

## Hard rule for every precondition above

"Clean" means a fresh `git status --short -- <path>` with no output, taken at the moment of editing. Earlier
research or planning snapshots do not count. If a file shows clean but its mtime is under 10 minutes old
(`stat -f %Sm <path>`), treat it as still live and wait.

## Post-planning observation (2026-11-07 11:21 CET)

Right after the plans were committed, both of Plan 136-01's own targets became dirty with a live writer:
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt` (` M`, mtime 11:13:50)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt` (` M`, mtime 11:11:35)

The foreign diff is the concurrent session's `assertThrows(X::class.java)` to `assertThrows<X>` conversion. In
`RuntimeBackingPassTest.kt` it also changes a `getConstructor(...)` line, which looked mid-edit at observation
time. Neither diff touches the 4 `URLClassLoader(` lines. Plan 136-01's Task 1 preflight stops and re-defers
when its targets are dirty. Expect 136-01 to stop at preflight until both files are committed by their owner
and clean again. Plans 136-02 and 136-03 do not depend on 136-01's code edits. Their only dependency is
136-01's `PHASE_BASE` record. If 136-01 is re-deferred, its SUMMARY must still record `PHASE_BASE`.
