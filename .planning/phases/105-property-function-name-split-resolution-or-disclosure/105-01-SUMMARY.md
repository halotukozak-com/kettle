---
phase: 105-property-function-name-split-resolution-or-disclosure
plan: 01
subsystem: mapper
tags: [kotlin, scala3, tasty, cross-file-merge, jvm-erasure, kotlinToScala3Mapper]

# Dependency graph
requires: []
provides:
  - "mergeCrossFileToplevelCollisions merges a top-level property with a same-named, differently-aritied top-level function across two files of one package into one derived $package facade"
  - "The zero-argument residual (a function overload whose erasure equals the property's own zero-arg getter) is skipped with a corrected, located MEMBER_NAME_COLLISION, never the old blanket 'val and a def' wording"
  - "A real two-file plain-kotlinc fixture (nameSplitFixture, package kettle.namesplit) plus its Scala consumer fixture folder proving the merge end to end on a real JVM"
  - "The pre-phase base SHA for 105-02 to use: 57a011e6b74f8c3ef59e0e304051f01eaf154225"
affects: [105-02-property-function-name-split-resolution-or-disclosure]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Property/function cross-file merge decided by comparing JvmErasure.overloadKey(method) against the property's own synthetic zero-arg key \"$name()\", mirroring the existing method-vs-method overload-key merge"
    - "A moved Scala3ValDef gets its jvmOwnerInternalName filled from its origin facade before the move, mirroring the existing Scala3DefDef owner-fill step, so RuntimeBackingSpec's ifEmpty fallback never resolves to the wrong class"

key-files:
  created:
    - kettle-testkit/src/nameSplitFixture/kotlin/kettle/namesplit/NameSplitValues.kt
    - kettle-testkit/src/nameSplitFixture/kotlin/kettle/namesplit/NameSplitFunctions.kt
    - kettle-testkit/src/test/resources/consumerFixtures/namesplit-property-function-cross-file-merge/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/namesplit-property-function-cross-file-merge/NameSplitConsumer.scala
    - kettle-testkit/src/test/resources/consumerFixtures/namesplit-property-function-cross-file-merge/expected.check
  modified:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt
    - kettle-testkit/build.gradle.kts
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt

key-decisions:
  - "Property-wins zero-argument resolution: the property is always kept; only the clashing zero-arg function overload (declared, or a Kettle-synthesized all-defaulted forwarder) is skipped and reported, rather than keeping the old blanket refusal"
  - "A new nameSplitFixture plain-kotlinc source set grounds the fix end to end, since no real kotlinx-html call site exercises this shape and coreFixture's file count is pinned elsewhere"

requirements-completed: [HTMLDSL-05]

# Metrics
duration: 25min
completed: 2026-10-25
---

# Phase 105 Plan 01: Property/Function Cross-File Merge Fix Summary

**Fixed `mergeCrossFileToplevelCollisions`'s blanket "property vs function" refusal to merge every differently-aritied pairing by erased signature, keeping the property and skipping only the genuinely clashing zero-argument function overload — RED-first, with a real two-file plain-kotlinc fixture and Scala consumer proof measuring `5|true|1|3|s|7|40` end to end on a real JVM.**

## Performance

- **Duration:** 25 min
- **Started:** 2026-10-25 (session start)
- **Completed:** 2026-10-25T00:08:00Z
- **Tasks:** 3
- **Files modified:** 8 (1 test file, 1 Gradle build script, 2 new fixture Kotlin files, 3 new consumer-fixture folder files, 1 production file)

## Accomplishments

- Replaced the mapper's blanket "a top-level property and a function sharing a name are left split and reported" refusal with an overload-key-based merge: every differently-aritied function overload now merges into one facade alongside the property; only a function overload whose erasure equals the property's own zero-arg getter (`"$name()"`) is skipped, with a corrected diagnostic that never says "val and a def."
- Confirmed the fix covers a mutable (`var`) property, a reverse file-sort-order pairing, the zero-argument residual (both orders), and a Kettle-synthesized all-defaulted function overload that also reduces to zero arguments — five new mapper unit tests, RED on the unmodified tree, GREEN with zero test edits after the fix.
- Added a new `nameSplitFixture` plain-kotlinc source set (package `kettle.namesplit`) and its Scala consumer fixture folder, proving the fix with a real `kotlinc` compile, a real `scalac -Werror` compile, and a real JVM run. Measured real value: `5|true|1|3|s|7|40` (exactly as predicted).
- Ran a stash-based RED re-proof after the fix: reverting only `KotlinToScala3Mapper.kt` reproduces the exact pre-fix `scalac` "Toplevel definition tag is defined in ... and also in ..." compile error against the real measured `expected.check`, confirming the GREEN run is not a cache artifact.

## Task Commits

1. **Task 1: RED mapper unit tests for property/function merge and the zero-argument clash** - `a406533` (test)
2. **Task 2: RED real two-file plain-kotlinc fixture and Scala consumer folder** - `3dd2402` (test)
3. **Task 3: GREEN — overload-key-based property/function merge, fixture value measured** - `248fe34` (fix)

**Plan metadata:** not committed via `gsd-tools commit` (interim plan; see "Deviations from Plan")

_Pre-phase base SHA (recorded before Task 1's commit):_ `57a011e6b74f8c3ef59e0e304051f01eaf154225`

## Files Created/Modified

- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt` - replaced the old refused-state test with 5 new tests (merge, reverse-order merge, mutable merge, zero-arg clash both orders, defaulted-overload clash)
- `kettle-testkit/build.gradle.kts` - wired a `nameSplitFixture` source set + `nameSplitFixtureJar` task, dependency, test-task input, captured jar-file `val`, and `-D` system property, mirroring `multifileFixture`
- `kettle-testkit/src/nameSplitFixture/kotlin/kettle/namesplit/NameSplitValues.kt` - plain Kotlin properties `tag`, `counter` (var), `stamp`, `level`
- `kettle-testkit/src/nameSplitFixture/kotlin/kettle/namesplit/NameSplitFunctions.kt` - plain Kotlin functions `tag(String)`, `counter(Int)`, `stamp()` (zero-arg), `level(Int = 3)` (all-defaulted)
- `kettle-testkit/src/test/resources/consumerFixtures/namesplit-property-function-cross-file-merge/` - `setup.properties`, `NameSplitConsumer.scala`, `expected.check` (measured `5|true|1|3|s|7|40`)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - the fix itself, inside `mergeCrossFileToplevelCollisions` and its KDoc

## Decisions Made

- Property-wins zero-argument resolution (recorded in the plan's own objective, not re-derived here): keep the property, skip only the clashing zero-arg function overload, with a diagnostic naming the real erased-signature cause. This was chosen over "keep today's refusal," because the old refusal leaves the name split across two facades and lets Scala 3 silently keep only one, hiding every non-clashing overload too.
- Two properties of the same name in two files remain refused (wording corrected to name the real "both getters erase to `name()`" cause, no behavior change).
- `RuntimeBackingSpec.kt` needed no change — its existing `jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }` fallback already covers a moved value once the mapper fills in the owner before the move.

## Deviations from Plan

None — plan executed exactly as written. Both measurement-deviation clauses in the plan (kotlinc rejecting a property/function pair in Task 2; the mapper not synthesizing a zero-arg default overload in Task 1's Test E) did not fire: every property/function pair in `NameSplitValues.kt`/`NameSplitFunctions.kt` compiled cleanly with plain `kotlinc`, and Test E's unmodified-mapper RED failure was the expected `expected: <1> but was: <0>` (the function never having moved into the host facade at all), not a missing-overload shape mismatch.

As an interim plan explicitly scoped to leave `docs/`, `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, and `.planning/STATE.md` untouched, and explicitly forbidding `gsd-tools` write subcommands, this SUMMARY is committed standalone rather than via the standard `update_current_position`/`update_requirements`/`update_roadmap`/`git_commit_metadata` workflow steps. This is per the plan's own "Standing project rules" section, not a deviation from it.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## RED/GREEN Evidence

### Task 1 RED (mapper unit tests, unmodified tree)

`./gradlew :kettle-mapper:test --tests "*CrossFileToplevelMergeTest*" --rerun` — 14 tests completed, 5 failed (exactly the 5 new tests; all 9 pre-existing tests passed):

- `a property and a differently-aritied function sharing a name across files merge into one facade()`:
  `AssertionFailedError: unexpected diagnostics: [UnsupportedFeature(construct=MEMBER_NAME_COLLISION, declarationKind=function, declarationName=kettle.sample.Specific$package.tag, reason=a top-level property and a function named tag are declared in different files of package kettle.sample; ... cannot hold both a val and a def of one name ...)] ==> expected: <true> but was: <false>`
- `a property moves into the function's facade when that file sorts first and keeps its own JVM owner()`: same shape, `declarationName=kettle.sample.Beta$package.tag`
- `a mutable property merges the same way and stays mutable()`: same shape, `declarationName=kettle.sample.Beta$package.count`
- `a zero-argument function sharing a property's name is skipped with a located diagnostic and the property is kept()`:
  `AssertionFailedError: Specific: [... Specific$package ... methods=[Scala3DefDef(name=tag, ...), Scala3DefDef(name=other, ...)] ...] ==> expected: <true> but was: <false>` (the `tag` method still present on `Specific$package`, never skipped)
- `a defaulted function keeps its full-arity overload and skips only its zero-argument default overload()`:
  `AssertionFailedError: expected: <1> but was: <0>` (the `tag` method never moved into `Generic$package` at all)

### Task 2 RED (real fixture, unmodified mapper)

`rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` — 95 tests completed, 1 failed (only `namesplit-property-function-cross-file-merge`; every other fixture folder passed):

```
java.lang.IllegalStateException: expected compilation to succeed but it failed:
-- Error: .../NameSplitConsumer.scala:7:17
7 |    val a: Int = tag
  |                 ^
  |Toplevel definition tag is defined in
  |  .../derived.jar(kettle/namesplit/NameSplitValues$package.tasty)
  |and also in
  |  .../derived.jar(kettle/namesplit/NameSplitFunctions$package.tasty)
  |One of these files should be removed from the classpath.
```
(repeated for `tag("x")`, `counter`, `counter(2)`, etc.) — a real `scalac` toplevel-definition collision, exactly as the research predicted, not a `PLACEHOLDER` mismatch.

Fixture jar listing (`kettle-testkit-0.1.0-SNAPSHOT-name-split-fixture.jar`): `kettle/namesplit/NameSplitFunctionsKt.class`, `kettle/namesplit/NameSplitValuesKt.class` (plus `META-INF/` entries).

`javap -p` on the fixture jar:
```
public final class kettle.namesplit.NameSplitValuesKt {
  private static final int tag;
  private static int counter;
  private static final java.lang.String stamp;
  private static final int level;
  public static final int getTag();
  public static final int getCounter();
  public static final void setCounter(int);
  public static final java.lang.String getStamp();
  public static final int getLevel();
}
public final class kettle.namesplit.NameSplitFunctionsKt {
  public static final boolean tag(java.lang.String);
  public static final int counter(int);
  public static final java.lang.String stamp();
  public static final int level(int);
  public static int level$default(int, int, java.lang.Object);
}
```
`./gradlew :kettle-testkit:help --console=plain | grep -i "configuration cache"` printed only `Configuration cache entry stored.` (no problem/incompatibility line).

### Task 3 GREEN

- `./gradlew :kettle-mapper:test --rerun` (whole module): `BUILD SUCCESSFUL`, `CrossFileToplevelMergeTest.xml` shows `tests="14" failures="0" errors="0"`; every other test class in the module also shows zero failures/errors. `git diff a4065332 HEAD -- kettle-mapper/src/test` is empty (zero test edits after RED).
- `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` with `expected.check` still `PLACEHOLDER`: 95 tests, 1 failed — `namesplit-property-function-cross-file-merge` — on the measured mismatch, not a compile/run error:
  ```
  actual output did not match expected.check.
  expected: PLACEHOLDER
  actual:   5|true|1|3|s|7|40
  ```
  Measured value matches the predicted `5|true|1|3|s|7|40` exactly (`tag`=5, `tag("x")`=true, `counter`=1, `counter(2)`=3, `stamp`="s", `level`=7, `level(4)`=40).
- `expected.check` updated to `5|true|1|3|s|7|40`; cleared cache and reran the same command: `BUILD SUCCESSFUL`, zero `FAILED` lines in the console log — the new folder passes and every other folder keeps its result.
- **Stash-based RED re-proof:** `git stash push -- kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (leaving the real, measured `expected.check` in place, not `PLACEHOLDER`), cleared the cache, reran the same fixture-factory command: 95 tests, 1 failed, the same real `scalac` "Toplevel definition tag is defined in ... and also in ..." compile error as Task 2's RED (not a value mismatch) — confirming the GREEN run genuinely depends on the fix file. `git stash pop` restored the fix; `git status --short` afterward showed only the fix commit's own files plus the owner's pre-existing untouched working-tree edits.

## Scope Confirmation

- `git diff --stat 57a011e6b74f8c3ef59e0e304051f01eaf154225..HEAD -- '*/src/main/*'` lists exactly one file: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`.
- The owner's pre-existing dirty files (`docs/FEATURE_PARITY.md`, `gradle.properties`, the `kettle-coroutines-runtime`/`kettle-tasty-emitter` test files including `support/TastyDump.kt` and `runtimeBackingSpecFixtures/README.md`) and the untracked `.planning/phases/{38,39,40,40.1}-*/` directories were never staged, reverted, or edited — confirmed by `git status --short` before each commit, which shows them unchanged throughout.
- No GSD phase/plan/task/requirement IDs or file:line pointers were added to any source/test/fixture/Gradle comment (`grep -cE "Phase [0-9]|105-0|HTMLDSL"` returns 0 on every new/changed line in the affected files).

## Next Phase Readiness

- Ready for 105-02, which uses the pre-phase base SHA `57a011e6b74f8c3ef59e0e304051f01eaf154225` recorded above for its fresh-gate and cross-library-reach work, and ticks `HTMLDSL-05` itself after that gate.
- No blockers.

---
*Phase: 105-property-function-name-split-resolution-or-disclosure*
*Completed: 2026-10-25*

## Self-Check: PASSED

- `.planning/phases/105-property-function-name-split-resolution-or-disclosure/105-01-SUMMARY.md` exists on disk.
- Commits `a4065332`, `3dd24020`, `248fe348` all found in `git log --oneline --all`.
- `git status --short` before this commit showed only the owner's original pre-existing dirty files and untracked phase directories — unchanged from the session's starting `git status --short`.
