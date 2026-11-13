# Phase 136 Gate Evidence

Two-detached-worktree before/after per-testcase comparison, per ROADMAP Success Criterion 4.

- `PHASE_BASE`: `8313d8871748198d3424ef736c596a9281444072` — 2026-11-07 13:51:35 +0100 — "style: repo-wide
  idiom sweep (asInstanceOf→as?, assertThrows modernization, Name/NonEmptyString migration, collection
  literals)" (recorded in `136-02-SUMMARY.md`).
- `PHASE_HEAD`: `0cc8d442e91765a1d11f146300be95ab0a85ebf8` — 2026-11-07 15:15:27 +0100 — "feat(136-03):
  consume kettle-util test fixtures from kettle-consumer tests".

## Commit classification, `PHASE_BASE..PHASE_HEAD`

| Commit | Subject | Class |
|---|---|---|
| `9292c3a2` | docs(131-01): record second-sweep probe resolution evidence | FOREIGN (`.planning/` only) |
| `ddb0e221` | refactor(136-02): make metadataAnnotation and toKotlinMetadata public in MetadataReader | OWN |
| `8a796430` | refactor(136-02): route duplicated metadata-reading test helpers through MetadataReader | OWN |
| `93c5e854` | docs(131-01): add plan summary | FOREIGN (`.planning/` only) |
| `6c466078` | docs(136-02): overwrite plan summary with the completed re-run outcome | OWN |
| `02f330c6` | docs: correct COMMENT-02 scope per 141-RESEARCH.md | FOREIGN (`.planning/` only) |
| `eabe8a81` | docs(131-02): lock the second-sweep acceptance template | FOREIGN (`.planning/` only) |
| `d94a6aa4` | docs(131-02): cite 429 mitigation and author the v2.12 scope override | FOREIGN (`.planning/` only) |
| `087ef95b` | docs(131): close Phase 131 — COMMUNITY2-01 candidate lock | FOREIGN (`.planning/` only) |
| `30fd9008` | test(136-03): add failing contract tests for a test-fixtures assertThrows helper | OWN |
| `899ca635` | feat(136-03): add reified assertThrows to kettle-util test fixtures | OWN |
| `0cc8d442` | feat(136-03): consume kettle-util test fixtures from kettle-consumer tests | OWN |

Every FOREIGN commit's `git show --stat` touches only paths under `.planning/` (verified individually —
Phase 131 closure docs and a COMMENT-02 scope correction for Phase 141). None touches any gate module's
`src/main` or `src/test`, so none is attributed in the per-module diff below.

## Scope guard

`git diff --name-only PHASE_BASE PHASE_HEAD -- . ':!.planning'` (every non-`.planning` file touched between
the endpoints, regardless of which commit):

```
kettle-consumer/build.gradle.kts
kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt
kettle-consumer/src/test/kotlin/dev/kettle/consumer/UtilTestFixturesConsumptionTest.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt
kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt
kettle-testkit/src/test/kotlin/dev/kettle/testkit/ActualTypeAliasFixtureHygieneTest.kt
kettle-util/build.gradle.kts
kettle-util/src/test/kotlin/dev/kettle/util/AssertThrowsTest.kt
kettle-util/src/testFixtures/kotlin/dev/kettle/util/AssertThrows.kt
```

9 files, exactly the union of 136-02's 4 code files and 136-03's 5 code files (`kettle-consumer/build.gradle.kts`
is touched by both plans and counted once). No file outside that union was touched by any OWN commit. Confirmed
subset.

## Per-module gate results

| Module | Base P/F/S | Head P/F/S | Diff verdict |
|---|---|---|---|
| kettle-util | 13/0/0 | 18/0/0 | PASS — exactly 5 head-only PASS additions (AssertThrowsTest) |
| kettle-metadata-frontend | 152/0/0 | 152/0/0 | PASS — byte-identical |
| kettle-tasty-emitter | 742/4/0 | 742/4/0 | PASS — byte-identical (4 pre-existing FAILs reproduce unchanged) |
| kettle-consumer | 43/1/0 | 44/1/0 | PASS — exactly 1 head-only PASS addition (UtilTestFixturesConsumptionTest); the 1 pre-existing FAIL reproduces unchanged |
| kettle-testkit | 360/10/1 | 360/10/1 | PASS — byte-identical (10 pre-existing FAILs + 1 pre-existing SKIP reproduce unchanged) |

All 10 gate logs (5 modules × 2 trees) contain a `BUILD` line; XML timestamps postdate each run's start.

### The 6 declared head-only PASS additions

- `dev.kettle.util.AssertThrowsTest#returns the thrown exception instance` — PASS
- `dev.kettle.util.AssertThrowsTest#accepts a subtype of the expected type` — PASS
- `dev.kettle.util.AssertThrowsTest#fails when nothing is thrown` — PASS
- `dev.kettle.util.AssertThrowsTest#fails when a different type is thrown` — PASS
- `dev.kettle.util.AssertThrowsTest#accepts a lambda ending in a non-Unit expression` — PASS
- `dev.kettle.consumer.UtilTestFixturesConsumptionTest#kettle-util test fixtures assertThrows is callable from this module` — PASS

`TEST-dev.kettle.util.AssertThrowsTest.xml`: `tests="5" skipped="0" failures="0" errors="0"`.
`TEST-dev.kettle.consumer.UtilTestFixturesConsumptionTest.xml`: `tests="1" skipped="0" failures="0" errors="0"`.

### Pre-existing failures (identical on both trees, not caused by this phase)

- `kettle-tasty-emitter` (4): `GenericTypeAliasGroundTruthTest#the generic alias is transparent to a real
  set-then-get round trip through a separately-compiled use site`,
  `IntersectionBoundGroundTruthTest#scalac ACCEPTS the dumped intersection bound — a consumer module resolves it`,
  `MutableObjectRuntimeBackingTest#assigning MixedMutableAndImmutableObjectFixture mutable compiles and
  executes, round-tripping the real assigned value`, `MutableObjectRuntimeBackingTest#assigning
  MutableObjectFixture x compiles and executes, round-tripping the real assigned value`.
- `kettle-consumer` (1): `SignedJarHygieneTest#stripSignature keeps a per-entry section that still has a
  real attribute after stripping`.
- `kettle-testkit` (10, incl. 1 SKIP counted separately above): `NativeScalaRuntimeShapeTest#a consumer of a
  native case class and enum reaches for exactly the frozen member set`,
  `NativeScalaRuntimeShapeTest#the native consumer executes and returns a real value`,
  `ActualTypeAliasConsumerProofTest#a real Scala 3 consumer compiles -Werror against the derived facade and
  executes on a real JVM`, `AllLibrariesCollisionTest#all nine derivable sweep libraries are checked
  together for namespace collision and a combined consumer compiles`,
  `CollectionsLoggingHtmlKoinCollisionTest#the four derived jars are checked together for namespace
  collision and a combined consumer compiles`, `CoroutinesDatetimeCollisionTest#the two wave-3 derived jars
  are checked together for namespace collision and a combined consumer compiles`,
  `JsonReflectiveLibrariesCollisionTest#the four derived jars are checked together for namespace collision
  and a combined consumer compiles`, `KotlinLoggingRealLibraryConsumerProofTest#setting
  KotlinLoggingConfiguration's derived var property from Scala compiles and executes correctly, reading back
  the real assigned value`, `KotlinxSerializationJsonRealLibraryConsumerProofTest#JsonObject's Map-style
  element access reached through interface delegation returns real values`,
  `MonomorphicActualTypeAliasConsumerProofTest#a real Scala 3 consumer names both monomorphic aliases,
  compiles -Werror and runs on a real JVM`.

All failing test methods on BASE reproduce byte-for-byte as FAIL on HEAD too (confirmed via the `.cases`
diffs above showing no removed or changed lines for these names), so none is a regression introduced by
this phase.

## Task 1 publication-parity verdict

`$S/pub.diff` (POM) and `$S/pub.diff.module` (Gradle module metadata) are both empty (0 bytes): `kettle-util`'s
published artifact is byte-identical before and after adding the `java-test-fixtures` plugin, confirming
the two `withVariantsFromConfiguration { skip() }` lines keep the test-fixtures variants out of the `java`
component.

## Worktree cleanup

```
$ git worktree list
/Users/bartlomiejkozak/IdeaProjects/kettle  0cc8d442 [master]
```

`$WT`, `$WB` and `$WH` removed with `git worktree remove --force`; only the main tree remains.

## Addendum 136-04/136-05

- DEDUP-09 grep `git grep -nE 'URLClassLoader\(' -- '*.kt' ':!.planning'`: only `kettle-util/.../ClassLoading.kt:8` and the KDoc mention at `DerivedStdlibSelfConsistencyTest.kt:57`.
- DEDUP-10 grep `git grep -nE 'fun (ClassNode\.)?(classNodeOf|metadataAnnotation|reconstructMetadataAnnotation)\(' -- '*.kt' ':!.planning'`: only `MetadataReader.kt:33,59` and the `MetadataFixtures.kt:20,30` delegates.
- Compile gate: `:kettle-metadata-frontend:compileTestKotlin :kettle-testkit:compileTestKotlin` BUILD SUCCESSFUL, zero `e:` lines.
- CI per-testcase comparison: 136-04 files covered by run 42900239944 (head 07c85d9e, green); 136-05 files: PENDING (no run yet).
