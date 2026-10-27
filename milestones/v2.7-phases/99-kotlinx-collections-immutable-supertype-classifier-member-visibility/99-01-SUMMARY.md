---
phase: 99-kotlinx-collections-immutable-supertype-classifier-member-visibility
plan: 01
subsystem: testing
tags: [kotlin-metadata, kotlinx-collections-immutable, supertype-resolution, junit5, gradle-sourceset, kettle-metadata-frontend]

# Dependency graph
requires: []
provides:
  - "A new, real-kotlinc-compiled `collectionSupertypeFixture` Gradle source set/Jar task/system property in `kettle-metadata-frontend/build.gradle.kts`, mirroring the existing `overrideFixture` precedent"
  - "A new 3-type fixture (`kettle.collectionsupertype.*`): `BareListSupertype<E> : List<E>`, `BareSetSupertype<E> : Set<E>`, `ExplicitOverrideOnBareListSupertype<E> : List<E> { override val size: Int }`"
  - "A new RED-first/stability-control test class (`CollectionSupertypeClassifierExtractionTest`) with the exact pre-fix measured failure text recorded below, ready for 99-02's fix to flip"
affects: [99-02]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Local per-module Gradle fixture source set (SourceSet + Jar task + jvmArgumentProviders system property) as the preferred pattern over reusing a frozen, whole-jar-hygiene-tested fixture (kettle-testkit's coreFixture) when a deliberately-RED-pre-fix class would collide with that fixture's own existing all-green hygiene tests"

key-files:
  created:
    - kettle-metadata-frontend/src/collectionSupertypeFixture/kotlin/kettle/collectionsupertype/CollectionSupertypes.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CollectionSupertypeClassifierExtractionTest.kt
  modified:
    - kettle-metadata-frontend/build.gradle.kts

key-decisions:
  - "Used a new local collectionSupertypeFixture Gradle source set (mirroring overrideFixture verbatim) instead of 99-RESEARCH.md's suggested kettle-testkit coreFixture reuse, because coreFixture is frozen evidence whose own CoreFixtureHygieneTest/CoreSurfaceProofTest walk every entry in coreFixtureJar and assert zero front-end diagnostics across the whole jar -- adding a deliberately-RED-on-current-HEAD class there would fail those two already-passing, unrelated tests in Wave 1, before any fix exists to make them pass again"
  - "Measured the exact diagnostic subject spelling directly (kotlin/collections/List, kotlin/collections/Set -- internal-name slash form) via a temporary, uncommitted debug print rather than assuming it, then reverted the test file to the plan's exact prescribed verbatim content before committing"

requirements-completed: []

# Metrics
duration: ~20min
completed: 2026-10-23
---

# Phase 99 Plan 01: RED-first collection-supertype generalization fixture Summary

**New local `collectionSupertypeFixture` Gradle source set plus a 3-type real-kotlinc fixture and RED-first JUnit5 tests proving `List`/`Set` supertype candidates are still dropped from `superInterfaces` on current HEAD, while an explicit override on the same shape already stays correct pre-fix.**

## Performance

- **Duration:** ~20 min
- **Completed:** 2026-10-23T00:36:39Z
- **Tasks:** 2 completed
- **Files modified:** 3 (1 modified, 2 created)

## Accomplishments
- Wired a new, self-contained `collectionSupertypeFixture` Gradle source set/Jar task/system property in `kettle-metadata-frontend/build.gradle.kts`, confirmed building a real jar containing all 3 expected classes.
- Authored the 3-type regression fixture (`BareListSupertype`, `BareSetSupertype`, `ExplicitOverrideOnBareListSupertype`) generalizing COLL-01's bug beyond `kotlinx-collections-immutable`'s own exercised `MutableList`/`Collection`/`Map` classifiers to `List`/`Set`.
- Wrote and ran `CollectionSupertypeClassifierExtractionTest`, measuring (not assuming) the exact pre-fix RED state: 2 of 3 tests fail with `decl.superInterfaces` empty, each accompanied by exactly one `"unresolved supertype classifier on the classpath"` diagnostic; the explicit-override stability control already passes.

## Task Commits

Each task was committed atomically:

1. **Task 1: Wire the new collectionSupertypeFixture source set/jar/system-property and write the fixture** - `ff7d4cd2` (feat)
2. **Task 2: Write the RED-first + stability-control test, measure and record the exact pre-fix state** - `f58b372e` (test)

_Note: no plan-metadata commit separate from this SUMMARY's own commit yet (follows immediately after this file)._

## Files Created/Modified
- `kettle-metadata-frontend/build.gradle.kts` - Appended the `collectionSupertypeFixture` `SourceSet`, its `kotlin("stdlib")` dependency, the `collectionSupertypeFixtureJar` `Jar` task, and the `tasks.test` `inputs.files`/`jvmArgumentProviders` wiring exposing `-Dkettle.collectionSupertypeFixture.jar=...` — a verbatim mirror (names only) of the existing `overrideFixture` block it immediately follows.
- `kettle-metadata-frontend/src/collectionSupertypeFixture/kotlin/kettle/collectionsupertype/CollectionSupertypes.kt` - New fixture source: `BareListSupertype<E> : List<E>` and `BareSetSupertype<E> : Set<E>` (zero local members — every member inherited solely through the dropped supertype classifier), plus `ExplicitOverrideOnBareListSupertype<E> : List<E> { override val size: Int }` (negative/stability control).
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CollectionSupertypeClassifierExtractionTest.kt` - New sibling test class (mirroring `PropertyOverrideExtractionTest`'s pattern) with 2 RED-first generalization tests and 1 stability-control test, against the real `MetadataClassExtractor`/`ClasspathIndex`/`MetadataTypeMapperImpl` extraction pipeline.

### Exact Gradle diff region appended (`kettle-metadata-frontend/build.gradle.kts`, immediately after the existing `overrideFixture` block)

```kotlin
// A plain-kotlinc fixture compiled by this module itself (kettle.collectionsupertype.*): interfaces
// extending List<E>/Set<E> with zero/one local member -- a regression fixture generalizing the
// unresolved-supertype-classifier fix beyond kotlinx-collections-immutable's own exercised
// MutableList/Collection/Map classifiers. Its classpaths are not among the four checkFrontendPurity scans,
// and the jar is read as a FILE in tests.
val collectionSupertypeFixture: SourceSet = sourceSets.create("collectionSupertypeFixture")

dependencies {
    "collectionSupertypeFixtureImplementation"(kotlin("stdlib"))
}

val collectionSupertypeFixtureJar =
    tasks.register<Jar>("collectionSupertypeFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc collection-supertype fixture (kettle.collectionsupertype.*)."
        archiveClassifier.set("collection-supertype-fixture")
        from(collectionSupertypeFixture.output)
    }

tasks.test {
    inputs.files(collectionSupertypeFixtureJar).withPropertyName("collectionSupertypeFixtureJar")
    val collectionSupertypeFixtureJarFile = collectionSupertypeFixtureJar.flatMap { it.archiveFile }
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.collectionSupertypeFixture.jar=" +
                    "${collectionSupertypeFixtureJarFile.get().asFile.absolutePath}",
            )
        },
    )
}
```

### Fixture source in full (`kettle-metadata-frontend/src/collectionSupertypeFixture/kotlin/kettle/collectionsupertype/CollectionSupertypes.kt`)

```kotlin
package kettle.collectionsupertype

/** Zero local members -- every member (isEmpty/contains/get/size/...) is inherited SOLELY through the
 *  unresolved `kotlin.collections.List` supertype classifier. Generalizes the bug beyond
 *  kotlinx-collections-immutable's own exercised List/MutableList/Collection/Map classifiers to List itself. */
interface BareListSupertype<E> : List<E>

/** Same shape, a DIFFERENT named classifier -- kotlinx-collections-immutable itself never exercises
 *  Set/MutableSet. */
interface BareSetSupertype<E> : Set<E>

/** Negative control: an explicitly, directly declared member on the SAME supertype shape must stay visible,
 *  correctly flagged as a genuine override, and not duplicated/shadowed by any later fix. */
interface ExplicitOverrideOnBareListSupertype<E> : List<E> {
    override val size: Int
}
```

### Exact measured RED state (JUnit XML, `TEST-dev.kettle.metadata.CollectionSupertypeClassifierExtractionTest.xml`, `tests="3" failures="2" errors="0"`)

**Test 1 — `BareListSupertype's List supertype is admitted as a superInterface with zero unresolved-classifier diagnostic` — FAILED:**
```
org.opentest4j.AssertionFailedError: expected: <[kotlin.collections.List<E>]> but was: <[]>
	at ...
	at dev.kettle.metadata.CollectionSupertypeClassifierExtractionTest.BareListSupertype's List supertype is admitted as a superInterface with zero unresolved-classifier diagnostic(CollectionSupertypeClassifierExtractionTest.kt:39)
```

**Test 2 — `BareSetSupertype's Set supertype is admitted as a superInterface with zero unresolved-classifier diagnostic` — FAILED:**
```
org.opentest4j.AssertionFailedError: expected: <[kotlin.collections.Set<E>]> but was: <[]>
	at ...
	at dev.kettle.metadata.CollectionSupertypeClassifierExtractionTest.BareSetSupertype's Set supertype is admitted as a superInterface with zero unresolved-classifier diagnostic(CollectionSupertypeClassifierExtractionTest.kt:60)
```

Both failures confirm `decl.superInterfaces` is measured as the empty list `[]` on current HEAD, against the expected single-entry list — the supertype candidate is dropped entirely, exactly as `99-RESEARCH.md` predicted.

**Measured diagnostic subject spelling** (captured via a temporary, uncommitted debug `println` inside each test method, run once, then reverted before committing — the committed test file contains no debug output; this was purely a measurement step, not a change to the prescribed test content):
```
DEBUG_DIAGNOSTICS_BareListSupertype=[MetadataDiagnostic(subject=kotlin/collections/List, reason=unresolved supertype classifier on the classpath, location=CollectionSupertypes.kt)]
DEBUG_DIAGNOSTICS_BareSetSupertype=[MetadataDiagnostic(subject=kotlin/collections/Set, reason=unresolved supertype classifier on the classpath, location=CollectionSupertypes.kt)]
```
Each drop is accompanied by **exactly one** `"unresolved supertype classifier on the classpath"` diagnostic, whose `subject` is the internal-name slash form (`kotlin/collections/List`, `kotlin/collections/Set` — not the dotted `kotlin.collections.List` form used in `decl.superInterfaces`'s own `KTypeRef.packageName`). This confirms both drops are the SAME dropped-supertype mechanism, generalizing COLL-01 beyond `kotlinx-collections-immutable`'s own exercised `MutableList`/`Collection`/`Map` classifiers.

**Test 3 — `ExplicitOverrideOnBareListSupertype's explicitly declared size stays a single, correctly-overriding property -- stability control` — PASSED** (no `<failure>` element in the JUnit XML; `time="0.088"`). Confirmed pre-fix, as predicted by `99-RESEARCH.md`'s Pitfall 1: `InheritedPropertyNames`'s own independent `BUILTIN_JVM_CLASSES` table already correctly resolves `kotlin/collections/List` → `java/util/List` and walks its real no-arg methods, unaffected by `MetadataClassExtractor`'s separate, broken supertype-candidate loop. This is a stability control, not a RED/GREEN pair — it must stay green across 99-02's fix, proving zero regression/double-counting.

## Decisions Made

1. **coreFixture-vs-new-source-set scope-guard decision (the collision avoided):** `99-RESEARCH.md`'s own "Regression Fixture Design" section recommended extending `kettle-testkit`'s existing `coreFixture` Kotlin source set, as the lowest-cost option requiring zero new Gradle wiring. This plan's own objective/scope-guard section overrides that recommendation: `kettle-testkit`'s `CoreFixtureHygieneTest`/`CoreSurfaceProofTest` both walk EVERY entry in `coreFixtureJar` and assert zero front-end diagnostics across the WHOLE jar. Adding a class that is, by design, supposed to produce an "unresolved supertype classifier" diagnostic on current HEAD into that jar would make those two already-passing, unrelated tests fail in Wave 1, before any fix exists to make them pass again — a real collision the research session's suggestion did not check for. This plan instead mirrors `kettle-metadata-frontend/build.gradle.kts`'s own existing `overrideFixture` precedent (a local `SourceSet` + `Jar` task + system property, entirely inside this module, zero `kettle-testkit` change, zero cross-module Gradle wiring), confirmed simpler and lower-risk. `kettle-testkit`'s `coreFixture` source set was not touched by this plan.
2. **Measuring, not assuming, the diagnostic subject spelling:** rather than assuming the metadata `ClassName` spelling of the dropped supertype classifier, a temporary debug print was added to the (not-yet-committed) test file, run once, the output captured into this SUMMARY, and the debug print reverted before the file was staged/committed — the committed test file matches the plan's prescribed verbatim content exactly, with zero debug residue.

## Deviations from Plan

None — plan executed exactly as written. Both tasks' acceptance criteria were met verbatim:
- Task 1: `BUILD SUCCESSFUL` for `collectionSupertypeFixtureJar`; `unzip -l` grep-count of the 3 expected classes returned 3; `grep -cF "collectionSupertypeFixture"` on the build script returned 9 (≥ the required 5).
- Task 2: JUnit XML shows 3 tests, 2 of the `... is admitted as a superInterface ...` tests FAIL, the `... stability control` test PASSES; the failure messages for both RED tests show `decl.superInterfaces` as `[]` against the expected single-entry list; `grep -cF 'fun `BareListSupertype'` on the new test file returned 1.

## Issues Encountered

None. The RED state matched `99-RESEARCH.md`'s prediction exactly (same mechanism, same diagnostic reason text, same dropped-candidate shape), and the stability control passed pre-fix exactly as the research's Pitfall 1 analysis predicted.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `99-02` (the production fix) can now flip these 2 RED tests to GREEN by admitting `kotlin.collections.*` built-in-interface supertype candidates by name (reusing `MetadataTypeMapper.KOTLIN_BUILTIN_INTERFACES`, widened to `internal`), per `99-RESEARCH.md`'s "Concrete Fix Mechanism Proposal".
- The stability-control test (`ExplicitOverrideOnBareListSupertype`) must remain green, unchanged, after that fix — any regression there would indicate the fix leaked into `InheritedPropertyNames`'s independent, already-correct path.
- `kettle-testkit`'s frozen `coreFixture` and its hygiene tests remain completely untouched and unaffected by this plan, by construction.
- No blockers.

---
*Phase: 99-kotlinx-collections-immutable-supertype-classifier-member-visibility*
*Completed: 2026-10-23*

## Self-Check: PASSED

- FOUND: kettle-metadata-frontend/build.gradle.kts (modified, collectionSupertypeFixture block present)
- FOUND: kettle-metadata-frontend/src/collectionSupertypeFixture/kotlin/kettle/collectionsupertype/CollectionSupertypes.kt
- FOUND: kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CollectionSupertypeClassifierExtractionTest.kt
- FOUND commit ff7d4cd2 (Task 1)
- FOUND commit f58b372e (Task 2)
