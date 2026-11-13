# Phase 136 Deferred Items

A concurrent session is actively editing the shared worktree. Each file below was dirty (` M`) in
`git status --short`, and its mtime was minutes old when measured, so someone is still writing to it. Per
`shared-worktree-foreign-dirty-files`, this phase does not touch, stage, stash, or surgically edit around any
of them. Each one is deferred with an explicit precondition. None was dropped silently.

Measurements were taken at planning time (2026-11-07 ~11:06 CET) and re-taken at plan revision (2026-11-07
11:26 CET, HEAD `9c525a9a`).

## DEDUP-09: all 6 `URLClassLoader(` sites deferred (Plan 136-01 WITHDRAWN)

Every site migrates the same way, with no factory change:
`URLClassLoader(arrayOf(tmp.toUri().toURL()), <parent>)` (or `java.net.URLClassLoader(...)`) becomes
`urlClassLoaderOf([tmp], <same parent>)`, plus `import dev.kettle.util.urlClassLoaderOf`. The `null` parent
stays `null`, since `urlClassLoaderOf` takes `ClassLoader?`. Keep `import java.net.URLClassLoader` wherever a
type annotation still names it.

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt`: 2 sites (planning-time
  lines 48 and 112, parent `ClassLoader.getPlatformClassLoader()`).
  - Status ` M`, mtime `Nov 7 11:05:36` at planning and `Nov 7 11:13:50` at revision.
  - Reason: a live `assertThrows(X::class.java) {}` to `assertThrows<X> {}` conversion.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt`: 1 site
  (planning-time line 60, inside `classpathLoader()`, parent `ClassLoader.getPlatformClassLoader()`).
  - Clean at planning. Status ` M`, mtime `Nov 7 11:13:50` at revision.
  - Reason: the same live `assertThrows<X>` conversion.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt`: 3 sites (planning-time
  line 559 with a `null` parent, and lines 714 and 1047 with `ClassLoader.getPlatformClassLoader()`).
  - Clean at planning. Status ` M`, mtime `Nov 7 11:11:35` at revision.
  - Reason: the same live `assertThrows<X>` conversion. It also rewrites a `getConstructor(...)` line, which
    looked half-edited when observed.
- Resume precondition, for each file: `git status --short -- <path>` prints nothing at the moment of editing,
  and the mtime is at least 10 minutes old.

DEDUP-09 ships 0/6 in this phase; all 6 sites deferred. It stays `[ ]` in REQUIREMENTS.md, marked PARTIAL.
The closing plan 136-03 keeps it in `requirements` so it stays covered.

## DEDUP-10: 4 of 6 duplicate-helper files deferred

The migration is the same for every file:
- Delete the private `classNodeOf`, `ClassNode.metadataAnnotation()` and
  `ClassNode.reconstructMetadataAnnotation()`.
- Replace `classNodeOf(x)` with `MetadataReader.classNodeOf(x)`.
- Replace `n.reconstructMetadataAnnotation()` with `n.metadataAnnotation()?.toKotlinMetadata()`. Where a local
  `ann = n.metadataAnnotation()` already exists, use `ann?.toKotlinMetadata()`.
- Add imports for `dev.kettle.metadata.{MetadataReader,metadataAnnotation,toKotlinMetadata}`, and drop any
  import that becomes unused.
- In `MultiFileClassGroundTruthTest.kt`, keep `classNodeWithCodeOf`: it reads with flag `0`, not SKIP_CODE, so
  it is not a duplicate.

Coexistence once Plan 136-02 makes `dev.kettle.metadata.metadataAnnotation()` and `toKotlinMetadata()` public:
- Each deferred file's 3 copies are private top-level declarations in package `dev.kettle.testkit.consumer`.
- None of the 4 files imports the widened names. Measured at revision, their `dev.kettle.metadata` imports
  are only `METADATA_DESC`, `value`, `MetadataExtractionResult` and `MetadataModuleExtractor`.
- A same-package declaration wins over a name the file has not imported, so no overload ambiguity arises.
- Private top-level copies in different files of one package do not conflict. These files already prove it
  today.

Deferred files (each held 3 duplicate declarations at revision):
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ContextReceiverTypesMeasurementTest.kt`
  - Status ` M`, mtime `Nov 7 10:56:26`.
  - Reason: the live session is rewriting the `reconstructMetadataAnnotation()` bodies to expression form.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt`
  - Clean at planning. Status ` M` at revision, mtime `Nov 7 11:23:46` (first seen `11:22:02`).
  - Reason: a live destructuring rewrite.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt`
  - Clean at planning. Status ` M` at revision, mtime `Nov 7 11:21:51`.
  - Reason: the same live idiom pass.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt`
  - Clean at planning and at checker time. Status ` M` at revision, mtime `Nov 7 11:23:46`.
  - Reason: the same live idiom pass.
- Resume precondition, for each file: `git status --short -- <path>` prints nothing at the moment of editing,
  and the mtime is at least 10 minutes old.

### Plan 136-02 execution attempt (2026-11-07 ~11:43 CET, PHASE_BASE `2872fab2`): collision found, no edits made

Plan 136-02's own Task 1 preflight (immediately before any edit) re-checked `git status --short` and the mtime
of its own 4 target files. `ActualTypeAliasFixtureHygieneTest.kt` -- clean at plan revision (`9c525a9a`,
11:26 CET) -- had gone dirty again: status ` M`, mtime `Nov 7 11:42:14`, under two minutes before the check.
The diff is a live reflow of a `println(...)` string-template call elsewhere in the file (wrapping
`atomicRef.typeParameters.map { it.name }` onto its own `${ ... }` block), not a touch on the
`classNodeOf`/`metadataAnnotation`/`reconstructMetadataAnnotation` declarations themselves, but it proves an
active writer, so the file is still live per the hard rule below.

Per the plan's own Task 1 instruction ("If any of the 4 shows ANY status ... STOP without editing") and the
dispatch's explicit same-scenario override, execution stopped at preflight. Task 2 (widen the production
helpers, de-duplicate the 2 clean test files) and Task 3 were not run. `MetadataReader.kt`,
`MetadataFixtures.kt`, and `PerUnitEmissionRobustnessTest.kt` were re-confirmed clean at the same moment and
were not touched either, because Tasks 2-3 are one coupled edit-and-compile-gate batch across all 4 files
(the public-visibility widening and the downstream-ambiguity compile check assume all 4 land together).

- Resume precondition for `ActualTypeAliasFixtureHygieneTest.kt`: `git status --short -- <path>` prints
  nothing at the moment of editing, and the mtime is at least 10 minutes old.

What shipped in DEDUP-10 this wave: 0/6. All 6 duplicate-helper sites remain, across all 4 originally-planned
files, deferred. `classNodeOf` is 0/6 removed (not the 2/6 the plan intended), `metadataAnnotation()` is 0/5
removed, and the disclosed scope extension (`reconstructMetadataAnnotation()`) is 0/5. It stays `[ ]` in
REQUIREMENTS.md, marked PARTIAL. See `136-02-SUMMARY.md` for the full collision evidence and `PHASE_BASE`.

## TESTUTIL-01: `ConsumerMainTest.kt` import migration deferred (outside TESTUTIL-01's scope)

- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/ConsumerMainTest.kt` imports
  `org.junit.jupiter.api.assertThrows` (planning-time line 6).
  - Status ` M`, mtime `Nov 7 10:41:06`.
  - TESTUTIL-01 only requires the helper to exist and to be consumable from `kettle-consumer`. Plan 136-03
    proves both with a new test file.
  - Optional migration once unblocked: switch the import to `dev.kettle.util.assertThrows`.
  - Resume precondition: `git status --short -- <path>` prints nothing.

## Hard rule for every precondition above

"Clean" means a fresh `git status --short -- <path>` with no output, taken when you are about to edit. A
research, planning or revision snapshot does not count. If a file shows clean but its mtime is under 10
minutes old (`stat -f %Sm <path>`), treat it as still live and wait.

## Status at phase close (2026-11-07 17:46 CET, PHASE_HEAD `0cc8d442`)

Re-measured at phase close, `git status --short` and `stat -f %Sm`, for all 8 deferred files:

- `kettle-tasty-emitter/.../ClassFileEditorTest.kt` — CLEAN, mtime `Nov 7 11:41:40` — resume precondition met.
- `kettle-tasty-emitter/.../ModuleFacadeRuntimeBackingTest.kt` — CLEAN, mtime `Nov 7 11:41:39` — resume precondition met.
- `kettle-tasty-emitter/.../RuntimeBackingPassTest.kt` — CLEAN, mtime `Nov 7 13:26:22` — resume precondition met.
- `kettle-testkit/.../consumer/ContextReceiverTypesMeasurementTest.kt` — CLEAN, mtime `Nov 7 15:25:50` — resume precondition met.
- `kettle-testkit/.../consumer/MultiFileClassGroundTruthTest.kt` — CLEAN, mtime `Nov 7 16:56:41` — resume precondition met.
- `kettle-testkit/.../consumer/MultiFileFacadeFixtureTest.kt` — CLEAN, mtime `Nov 7 16:57:14` — resume precondition met.
- `kettle-testkit/.../consumer/KotlinxDatetimeConsumerProofTest.kt` — CLEAN, mtime `Nov 7 16:56:57` — resume precondition met.
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/ConsumerMainTest.kt` — STILL ` M` (dirty), mtime
  `Nov 7 15:01:25` — resume precondition NOT met; this is the `org.junit.jupiter.api.assertThrows` import
  migration named under TESTUTIL-01 above, still outside this phase's scope.

All 7 DEDUP-09/DEDUP-10 files are now clean with mtimes well past the 10-minute threshold: they are
candidates for a future follow-up plan, but Phase 136 itself closes with DEDUP-09/DEDUP-10 PARTIAL per
REQUIREMENTS.md, since neither was in scope for a re-attempt in this phase's own plans.

## Closed by 136-04/136-05

The 7 DEDUP-09/DEDUP-10 files are closed in code (136-04 commits 09a7e65d, 2b703f5a, 5c8f0de8; 136-05 commits cd9715b2, 4d5f8c8a). Requirement ticks wait for the CI per-testcase comparison. The ConsumerMainTest.kt TESTUTIL-01 item stays deferred.
