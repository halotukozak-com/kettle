---
phase: 99-kotlinx-collections-immutable-supertype-classifier-member-visibility
plan: 02
subsystem: kotlin-metadata-frontend
tags: [kotlin-metadata, supertype-resolution, kotlin-builtins, kettle-metadata-frontend]

# Dependency graph
requires:
  - phase: 99-01
    provides: "RED-first CollectionSupertypeClassifierExtractionTest (2 RED tests + 1 stability control) proving kotlin.collections.* built-in-interface supertypes are dropped"
provides:
  - "MetadataTypeMapper.KOTLIN_BUILTIN_INTERFACES widened from private to internal"
  - "MetadataClassExtractor.COLLECTION_SUPERTYPE_CLASSIFIERS constant + new when-branch admitting kotlin.collections.* built-in interfaces as real supertype candidates by name alone"
  - "99-01's 2 RED tests now GREEN; stability control stays GREEN; whole kettle-metadata-frontend module unregressed"
  - "Measured handoff artifact for 99-03: KotlinxCollectionsImmutableRealLibraryConsumerProofTest's 2 pinned-gap tests (BuilderProbe gap, MapProbe gap) now FAIL because the fix closed the exact gap they pinned"
affects: [99-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Name-only supertype-candidate recognition for compiler built-ins with no physical .class file (kotlin/Any, kotlin/Enum precedent extended to the whole kotlin.collections.* built-in-interface family via a shared, cross-file-reused table)"

key-files:
  created: []
  modified:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt

key-decisions:
  - "Implemented exactly as specified in the plan's <interfaces> block: one visibility widening (private -> internal) plus one new file-level constant and one new when-branch, zero new literal classifier names, zero new translation table"
  - "Did not touch KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt even though running it (regression-sweep curiosity, not a plan-mandated step) showed its 2 pinned-gap tests now fail because the fix closed the exact gap they pin -- documented as the handoff artifact for 99-03 per the plan's explicit scope guard"

requirements-completed: []

# Metrics
duration: ~15min
completed: 2026-10-23
---

# Phase 99 Plan 02: Admit kotlin.collections.* built-in interfaces as supertype candidates Summary

**Widened `MetadataTypeMapper.KOTLIN_BUILTIN_INTERFACES` to `internal` and added a name-only `COLLECTION_SUPERTYPE_CLASSIFIERS` when-branch in `MetadataClassExtractor`, admitting `kotlin.collections.List`/`Set`/`Map`/`Collection`/`Mutable*`/`Iterable`/`Iterator`/`ListIterator`/`Map.Entry` as real supertype candidates without ever calling `ClasspathIndex.resolve` or emitting a diagnostic -- closing COLL-01.**

## Performance

- **Duration:** ~15 min
- **Completed:** 2026-10-23T00:41:10Z
- **Tasks:** 2 completed
- **Files modified:** 2

## Accomplishments
- Widened `KOTLIN_BUILTIN_INTERFACES`'s visibility (private -> internal) in `MetadataTypeMapper.kt` -- zero other change to that file.
- Added the `COLLECTION_SUPERTYPE_CLASSIFIERS` constant and a new `when`-branch in `MetadataClassExtractor.kt`'s `extractClass` supertype-candidate loop, recognizing the `kotlin.collections.*` built-in-interface family by name alone, mirroring the existing `kotlin/Enum` precedent.
- Flipped 99-01's 2 RED tests (`BareListSupertype`/`BareSetSupertype`) to GREEN; the stability control (`ExplicitOverrideOnBareListSupertype`) stayed GREEN, unregressed.
- Confirmed the whole `kettle-metadata-frontend` module (`./gradlew :kettle-metadata-frontend:test --rerun`) and `:kettle-mapper:test --tests "*Scala3TypeMapping*"` both report `BUILD SUCCESSFUL`.
- Confirmed zero diff on `Scala3TypeMapping.kt`, `KotlinToScala3Mapper.kt`, and `InheritedPropertyNames.kt` -- the fix landed entirely inside the two named files.
- As a side-effect confirmed directly (not part of this plan's own mandated verification, but worth recording as the 99-03 handoff): `kettle-testkit`'s `KotlinxCollectionsImmutableRealLibraryConsumerProofTest`'s 2 pinned-gap tests now fail because the real gap they pinned is closed by this fix.

## Task Commits

Each task was committed atomically:

1. **Task 1: Implement the fix -- widen visibility, add the constant and the new branch** - `20cb6f34` (fix)
2. **Task 2: Module-wide regression sweep and zero-diff guard on the unchanged sibling files** - no code change; verification-only task, nothing to commit beyond this SUMMARY

**Plan metadata:** (this SUMMARY's own commit, immediately following)

## Files Created/Modified
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` - `private val KOTLIN_BUILTIN_INTERFACES` -> `internal val KOTLIN_BUILTIN_INTERFACES`; zero other change.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` - New `COLLECTION_SUPERTYPE_CLASSIFIERS` file-level constant (`KOTLIN_BUILTIN_INTERFACES - setOf("kotlin/CharSequence", "kotlin/Comparable", "kotlin/Annotation")`) and a new `in COLLECTION_SUPERTYPE_CLASSIFIERS ->` branch in `extractClass`'s supertype-candidate `when` block, inserted between the existing `"kotlin/Enum" ->` branch and the existing `else ->` branch.

### Exact diff (`commit 20cb6f34`)

```diff
--- a/kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt
+++ b/kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt
@@ -121,7 +121,7 @@ private fun ClassName.isKnownUnbackedBuiltin(): Boolean =

 /** Members of [KOTLIN_BUILTIN_CLASSIFIERS] that are interfaces; they never resolve, so their kind is known
  * by name. */
-private val KOTLIN_BUILTIN_INTERFACES: Set<ClassName> = setOf(
+internal val KOTLIN_BUILTIN_INTERFACES: Set<ClassName> = setOf(
     "kotlin/CharSequence",
     "kotlin/Comparable",
     "kotlin/Annotation",
```

```diff
--- a/kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
+++ b/kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
@@ -44,6 +44,15 @@ internal val PRIMITIVE_BOX_DESCRIPTORS: Map<ClassName, String> = mapOf(
  *  detection and `Scala3TypeMapping.NULLABLE_PRIMITIVE_BOXES` key on. */
 private val PRIMITIVE_BACKED_CLASS_NAMES: Set<ClassName> = PRIMITIVE_BOX_DESCRIPTORS.keys

+// Kotlin's own built-in collection-interface family -- like kotlin/Enum above, each of these has no
+// physical .class file in kotlin-stdlib, so ClasspathIndex.resolve can never succeed for one of them, on
+// any classpath, by construction. Reuses MetadataTypeMapper.KOTLIN_BUILTIN_INTERFACES (the sibling table
+// already proven correct for these exact names at the ordinary-type-reference layer, classifierRef),
+// minus the three entries outside this family (CharSequence/Comparable/Annotation stay on the unchanged
+// `else` branch below -- their own dropped-supertype behavior is a separate, not-yet-owned concern).
+private val COLLECTION_SUPERTYPE_CLASSIFIERS: Set<ClassName> =
+    KOTLIN_BUILTIN_INTERFACES - setOf("kotlin/CharSequence", "kotlin/Comparable", "kotlin/Annotation")
+
 /**
  * `KmClass` -> `KClassDecl`, mirroring `IrModuleExtractor.extractClass` structurally, with the metadata
  * source substituted per field: out-of-scope guard first (`ANNOTATION_CLASS`/`ENUM_ENTRY`/`isValue`), the
@@ -144,6 +153,13 @@ class MetadataClassExtractor(
                             SupertypeCandidate(supertype, isInterface = false, isAny = false)
                         }

+                        in COLLECTION_SUPERTYPE_CLASSIFIERS -> {
+                            // Same treatment as kotlin/Any and kotlin/Enum above: recognized by name alone, never
+                            // resolved through the classpath index, which can never succeed for one of these on any
+                            // classpath, by construction.
+                            SupertypeCandidate(supertype, isInterface = true, isAny = false)
+                        }
+
                         else -> {
                             val resolved = index.resolve(name.toAsmInternalName())
                             if (resolved == null) {
```

## RED-to-GREEN table (99-01's tests, `TEST-dev.kettle.metadata.CollectionSupertypeClassifierExtractionTest.xml`)

| Test | 99-01 (pre-fix) | 99-02 (post-fix) |
| --- | --- | --- |
| `BareListSupertype's List supertype is admitted as a superInterface with zero unresolved-classifier diagnostic` | FAILED (`decl.superInterfaces` was `[]`, expected `[kotlin.collections.List<E>]`) | **PASSED** |
| `BareSetSupertype's Set supertype is admitted as a superInterface with zero unresolved-classifier diagnostic` | FAILED (`decl.superInterfaces` was `[]`, expected `[kotlin.collections.Set<E>]`) | **PASSED** |
| `ExplicitOverrideOnBareListSupertype's explicitly declared size stays a single, correctly-overriding property -- stability control` | PASSED | **PASSED** (unregressed) |

Final JUnit summary: `tests="3" failures="0" errors="0"`.

## Module-wide and zero-diff verification

- `./gradlew :kettle-metadata-frontend:test --rerun` -> `BUILD SUCCESSFUL` (whole module, not just the new fixture).
- `./gradlew :kettle-mapper:test --tests "*Scala3TypeMapping*" --rerun` -> `BUILD SUCCESSFUL`.
- `git diff --stat 7c2e3ddf..HEAD -- kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/InheritedPropertyNames.kt` -> empty (zero diff on all 3 named sibling files).
- `git diff --stat 7c2e3ddf..HEAD -- '*/src/main/*'` -> lists exactly `MetadataTypeMapper.kt` and `MetadataClassExtractor.kt` (17 insertions, 1 deletion total).

## Decisions Made

1. Implemented the fix exactly to the letter of the plan's `<interfaces>` block -- one visibility widening, one new constant, one new `when`-branch, zero new literal classifier names, zero new translation table. No deviation needed.
2. While confirming this plan's scope guard did not require touching `KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`, ran it anyway (not a plan-mandated step, done purely to measure and document the exact 99-03 handoff state) and left the file completely untouched, as instructed.

## Deviations from Plan

None - plan executed exactly as written. Both tasks' acceptance criteria were met verbatim:
- Task 1: JUnit XML for `CollectionSupertypeClassifierExtractionTest` shows `tests="3" failures="0" errors="0"`; `grep -cF "internal val KOTLIN_BUILTIN_INTERFACES"` on `MetadataTypeMapper.kt` returns 1; `grep -cF "COLLECTION_SUPERTYPE_CLASSIFIERS"` on `MetadataClassExtractor.kt` returns 2; `git diff --stat` vs pre-plan HEAD on `*/src/main/*` lists exactly the two named files.
- Task 2: `:kettle-metadata-frontend:test --rerun` and `:kettle-mapper:test --tests "*Scala3TypeMapping*" --rerun` both report `BUILD SUCCESSFUL`; the zero-diff guard on the 3 named sibling files prints nothing; the `src/main` diff-stat guard still lists exactly the same two files.

## Issues Encountered

None in-scope. One out-of-scope, fully expected observation recorded below as the 99-03 handoff artifact (not an issue with this plan's own work -- the plan's own scope guard anticipated exactly this outcome and explicitly forbade fixing it here).

### Handoff artifact for 99-03: `KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt` changed state

Running `./gradlew :kettle-testkit:test --tests "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*" --rerun` against this fix (post-commit `20cb6f34`) produces:

```
KotlinxCollectionsImmutableRealLibraryConsumerProofTest > MapProbe gap -- PersistentMap put succeeds but containsKey and get are unreachable via the same unresolved supertype gap(Path) FAILED
    org.opentest4j.AssertionFailedError: expected the measured gap: PersistentMap.containsKey/.get should both fail to compile ==> expected: <false> but was: <true>

KotlinxCollectionsImmutableRealLibraryConsumerProofTest > BuilderProbe gap -- Builder add and PersistentList size are unreachable via an unresolved kotlin-collections supertype classifier(Path) FAILED
    org.opentest4j.AssertionFailedError: expected the measured gap: builder().add()/.build() and .size() should both fail to compile ==> expected: <false> but was: <true>

KotlinxCollectionsImmutableRealLibraryConsumerProofTest > BuilderProbe -- persistentListOf vararg and PersistentList's own immutable add grow a copy without mutating the original(Path) PASSED
KotlinxCollectionsImmutableRealLibraryConsumerProofTest > MutateProbe -- mutate batch-mutates a persistent list in one call without touching the original(Path) PASSED
KotlinxCollectionsImmutableRealLibraryConsumerProofTest > the real jar derives and none of the DSL smoke call sites is skipped or refused(Path) PASSED

5 tests completed, 2 failed
```

Exactly as the two gap tests' own KDoc predicted ("When this tripwire fails the gap is fixed"): this fix's `COLLECTION_SUPERTYPE_CLASSIFIERS` branch now admits `kotlin/collections/MutableList` (for `PersistentList.Builder`) and `kotlin/collections/Collection`/`kotlin/collections/Map` (for `PersistentList.size` and `PersistentMap.containsKey`/`.get`) as real superInterfaces, so the real Scala consumer compiles that previously should have failed now succeeds -- `-Werror` compile succeeds where the pinned assertion (`assertFalse(result.success, ...)`) expects failure, and the specific "value X is not a member of ..." compiler-error substring checks no longer find their expected text.

**This file was NOT modified** by this plan, per its explicit scope guard ("99-03's scope -- do not flip its pinned-gap tests in this plan"). 99-03's own job is to:
1. Replace the two `*Gap*` tests' `assertFalse`/error-substring-match bodies with the two KDoc comments' own named "when fixed" restoration:
   - `BuilderProbe gap`: restore `base.builder().apply { add(4) }.build()` as the growth mechanism and a direct `grown.size()` assertion (expected `4`), replacing the current `assertFalse`-based gap pin.
   - `MapProbe gap`: restore `m.containsKey("y").toString() + "|" + m2.get("x").toString() + "|" + m2.get("y").toString()` as a direct value assertion (expected `"false|1|2"`), replacing the current `assertFalse`-based gap pin.
2. Likely also rename/re-document these two test methods and their KDoc (no longer "gap" tests once the gap is closed), and re-verify the whole `kettle-testkit` module is green again.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `99-03` can proceed directly: the exact two test methods to rewrite, their exact current failure text, and their exact prescribed restoration (already spelled out in their own pre-existing KDoc, now confirmed triggered) are documented above.
- `kettle-metadata-frontend` and `kettle-mapper` (`Scala3TypeMapping`) are both fully green; `Scala3TypeMapping.kt`, `KotlinToScala3Mapper.kt`, and `InheritedPropertyNames.kt` carry zero diff from this plan.
- No blockers for 99-03.

---
*Phase: 99-kotlinx-collections-immutable-supertype-classifier-member-visibility*
*Completed: 2026-10-23*

## Self-Check: PASSED

- FOUND: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt (internal val KOTLIN_BUILTIN_INTERFACES present)
- FOUND: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt (COLLECTION_SUPERTYPE_CLASSIFIERS present x2)
- FOUND: .planning/phases/99-kotlinx-collections-immutable-supertype-classifier-member-visibility/99-02-SUMMARY.md
- FOUND commit 20cb6f34 (Task 1: the fix)
