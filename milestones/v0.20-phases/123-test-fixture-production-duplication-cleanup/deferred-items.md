# Phase 123 Deferred Items

## DEDUP-04 sites deferred (live peer-session edit zone)

These 6 sites across 3 files are structurally identical to the 14 sites / 11 files already migrated in
Plans 02 and 03, but sit inside a concurrent peer session's own in-progress, uncommitted edit zone (an
ASM-wrapper → real ASM migration touching `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/
{classfile,asm}/` and the top-level test files directly under `kettle-tasty-emitter/src/test/kotlin/
dev/kettle/emitter/*.kt`). They were deliberately left untouched throughout Plans 02, 03, and this closing
plan, per each plan's own explicit scope boundary.

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt` (1 site, l.56)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt` (3 sites, l.555 with a
  `null` parent, l.710, l.1043)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt` (2 sites, l.44, l.108)

**Migration path once unblocked:** each site migrates to `urlClassLoaderOf(listOf(tmp), <same parent>)`
(the shared factory in `kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt`, built by Plan 02).
`urlClassLoaderOf`'s `parent` parameter is nullable precisely so `RuntimeBackingPassTest.kt:555`'s `null`
parent is expressible once migrated — no further factory change is needed to support these 6 sites.

**Preconditions before touching these files:**
1. The concurrent ASM-wrapper → real ASM migration must be committed (not just in progress).
2. Re-check `git status --short` immediately before editing — these 3 files must show clean (no
   uncommitted foreign edits) at that time.
3. Get the user's explicit go-ahead before touching them, per this plan's own instruction. Do not migrate
   them opportunistically just because they appear clean on a given day.

This deferral is recorded durably here, not silently dropped: ROADMAP Phase 123 Success Criterion 3's
corrected scope (21 real sites / 15 files, not the original 23/14 estimate) explicitly carves these 6 sites
out of the grep-to-zero check, and `123-GATE-EVIDENCE.md`'s hazard-excluded DEDUP-04 grep confirms zero
raw `URLClassLoader(` construction remains outside `urlClassLoaderOf`'s own body and these 3 named files.

## Follow-up candidates observed, out of scope

These were noticed during Phase 123's execution but are outside DEDUP-01/02/04's own declared scope, and
are not tracked by any current v0.20 requirement:

- **Still-duplicated local `classNodeOf`/`metadataAnnotation()`/Metadata-reconstruction helpers** across
  the `kettle-testkit` metadata fixtures (observed during Plan 01's work on `MetadataReader.kt`/
  `MetadataFixtures.kt` — `metadataAnnotation()` and `toKotlinMetadata()` were deliberately left private and
  unchanged by Plan 01, per its own scope boundary, but each still has its own local re-implementation
  pattern repeated across test fixtures). A future dedup pass could consolidate these the same way
  DEDUP-01/02 consolidated `value`/`METADATA_DESC`.
- **Externally-applied, repo-wide literal find-and-replace side effects** (Plan 01's SUMMARY): the
  `annotationValue` → `value` rename that an external process applied mid-session to this plan's own 8
  files also landed, without this session's involvement, inside `.planning/PROJECT.md`,
  `.planning/REQUIREMENTS.md`, `.planning/phases/123-test-fixture-production-duplication-cleanup/
  123-RESEARCH.md`, and `.planning/research/v0.20-cleanup-audit-A.md`, producing self-contradictory prose
  there (e.g. "named `value`, not `value`"). This was out of every Phase 123 plan's own scope and was never
  fixed by any of them; it is flagged here again for direct review, since it degrades those docs' prose
  correctness and was still uncommitted as of Plan 01's close.
- **`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedStdlibSelfConsistencyTest.kt:57`'s
  KDoc comment** still describes the pre-migration `URLClassLoader([jar] + [ScalaOracle.classpathEntries],
  platform)` shape in prose. It is not a construction site (confirmed in `123-GATE-EVIDENCE.md`'s
  hazard-excluded grep) and so does not block DEDUP-04's closure, but the comment itself is now stale prose
  describing code that no longer exists in that form. A future comment-hygiene pass (Phase 128's
  COMMENT-01, or a direct fix) could update or remove it.
