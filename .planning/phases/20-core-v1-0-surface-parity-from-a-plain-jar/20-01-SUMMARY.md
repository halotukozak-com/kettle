---
phase: 20-core-v1-0-surface-parity-from-a-plain-jar
plan: 01
subsystem: testing
tags: [gradle, kotlin-gradle-plugin, kettle-testkit, kettle-metadata-frontend, kettle-compiler-plugin, asm, fixture]

# Dependency graph
requires:
  - phase: 19-consumer-side-feasibility-spike
    provides: kettle-metadata-frontend module skeleton + checkFrontendPurity, kettle-model's checkModelPurity denylist, the toyFixture source-set/jar/consumable-configuration pattern this plan clones
provides:
  - "kettle-testkit-core-fixture.jar — a plain-kotlinc-built jar (kettle.core.*) carrying all four Phase-20 locked rung-3 constructs (plain class, out/in variance, object+companion, 2-file @JvmMultifileClass facade) plus a non-generic interface/impl pair"
  - "the coreFixture source set + coreFixtureJar + coreFixtureElements consumable configuration in kettle-testkit"
  - "cross-project wiring: the jar reaches :kettle-metadata-frontend:test (-Dkettle.coreFixture.jar) and :kettle-testkit:test; the fixture's ORIGINAL SOURCES reach :kettle-compiler-plugin:test (-Dkettle.coreFixture.srcDir) for the future differential test's IR oracle"
  - "asm-tree promoted from testImplementation to implementation in kettle-metadata-frontend (src/main now has ClassNode/AnnotationNode/InnerClassNode)"
  - "CoreFixtureHygieneTest — 5 permanent tests mechanically proving the fixture jar is dev.kettle-free, TASTY-free, and structurally the shapes Phase 20 needs"
affects: [20-02, 20-03, 20-04, 20-05, 20-06, 20-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "coreFixture source set/jar/consumable-configuration mirrors toyFixture verbatim (Phase 19 pattern), package kettle.core, deliberately distinct from kettle.sample so both fixture jars can sit on one classpath"
    - "non-purity-scanned resolvable configuration per consumer module (coreFixture in kettle-metadata-frontend) keeps fixture jars off the four checkFrontendPurity-scanned classpaths"
    - "fixture sources exposed as a directory input (-Dkettle.coreFixture.srcDir) alongside the jar, so the differential-test IR oracle and the metadata front-end read the exact same .kt files"

key-files:
  created:
    - kettle-testkit/src/coreFixture/kotlin/kettle/core/Shapes.kt
    - kettle-testkit/src/coreFixture/kotlin/kettle/core/Variance.kt
    - kettle-testkit/src/coreFixture/kotlin/kettle/core/Registry.kt
    - kettle-testkit/src/coreFixture/kotlin/kettle/core/UtilsA.kt
    - kettle-testkit/src/coreFixture/kotlin/kettle/core/UtilsB.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/CoreFixtureHygieneTest.kt
  modified:
    - kettle-testkit/build.gradle.kts
    - kettle-metadata-frontend/build.gradle.kts
    - kettle-compiler-plugin/build.gradle.kts

key-decisions:
  - "Reworded the coreFixture KDoc headers to say 'no Kettle library dependency' instead of literally 'no dev.kettle dependency' — the plan's own acceptance grep (`grep -rn 'dev.kettle|dev/kettle' kettle-testkit/src/coreFixture/` must print nothing) conflicts with its own instruction to mirror Point.kt's header verbatim (which contains that literal string); the runtime hygiene test asserts on jar bytes, not source comments, so the meaning is preserved"
  - "No task cycle from kettle-testkit's new testImplementation(:kettle-metadata-frontend) dependency — the contingency plan (moving the future CoreSurfaceProofTest into kettle-compiler-plugin/src/test) was not needed"

requirements-completed: []  # This plan ticks nothing (matches the plan's own <verification> block)

# Metrics
duration: ~45min
completed: 2026-09-04
---

# Phase 20 Plan 01: Fixture Set + Build Wiring Summary

**A plain-kotlinc `kettle.core.*` fixture jar (Point/Greeter/EnglishGreeter, Crate<out T>/Sink<in T>, Registry+Widget.Companion, 2-file @JvmMultifileClass Utils facade) built by a new `coreFixture` Gradle source set, cross-wired as a file to `:kettle-metadata-frontend:test`/`:kettle-testkit:test` and as sources to `:kettle-compiler-plugin:test`, with `asm-tree` promoted to a production dependency of the metadata front-end.**

## Performance

- **Duration:** ~45 min
- **Completed:** 2026-09-04T15:36:12Z
- **Tasks:** 3/3 completed
- **Files modified:** 9 (6 created, 3 modified)

## Accomplishments
- Stood up the `coreFixture` plain-Kotlin source set in `kettle-testkit`, packaging all four Phase-20 locked rung-3 constructs plus a non-generic interface/impl pair into `kettle-testkit-core-fixture.jar`, verified via `unzip -l` to contain exactly the expected 11 fixture classes (16 total jar entries including META-INF/package dirs)
- Cross-wired the fixture jar as a file to `:kettle-metadata-frontend:test` and `:kettle-testkit:test`, and the fixture's original `.kt` sources as a directory input to `:kettle-compiler-plugin:test`, with zero task-cycle issues
- Promoted `asm-tree` from `testImplementation` to `implementation` in `kettle-metadata-frontend` — both purity guards (`checkFrontendPurity`, `checkModelPurity`) stayed green
- Wrote `CoreFixtureHygieneTest` (5 tests, all green) mechanically proving the fixture jar is `dev.kettle`-free, `TASTY`-free, and structurally correct — including confirming the two measured multifile-facade part names

## Task Commits

Each task was committed atomically:

1. **Task 1: Create the coreFixture source set and its five plain-Kotlin fixture files** - `9063fd1` (feat)
2. **Task 2: Cross-wire the fixture jar + sources and move asm-tree to implementation** - `ade2d08` (feat)
3. **Task 3: CoreFixtureHygieneTest — prove the fixture is a plain published jar with the right shapes** - `e762660` (test)

**Plan metadata:** (this commit) `docs(20-01): complete fixture set + build wiring plan`

## Files Created/Modified
- `kettle-testkit/build.gradle.kts` - added the `coreFixture` source set, `coreFixtureJar`, `coreFixtureElements` consumable configuration, `coreFixtureImplementation(kotlin("stdlib"))`, `-Dkettle.coreFixture.jar` test input, and `testImplementation(:kettle-metadata-frontend)`
- `kettle-testkit/src/coreFixture/kotlin/kettle/core/Shapes.kt` - plain class `Point` + interface `Greeter` + `class EnglishGreeter : Greeter`
- `kettle-testkit/src/coreFixture/kotlin/kettle/core/Variance.kt` - `Crate<out T>` / `Sink<in T>`
- `kettle-testkit/src/coreFixture/kotlin/kettle/core/Registry.kt` - `object Registry` + `class Widget` with a companion object
- `kettle-testkit/src/coreFixture/kotlin/kettle/core/UtilsA.kt` / `UtilsB.kt` - two-file `@JvmMultifileClass` facade (`alpha`/`alphaTag`, `beta`/`betaTag`)
- `kettle-metadata-frontend/build.gradle.kts` - `asm-tree` promoted to `implementation`; added the `coreFixture` non-purity-scanned resolvable configuration + `-Dkettle.coreFixture.jar` test input
- `kettle-compiler-plugin/build.gradle.kts` - added `testImplementation(:kettle-metadata-frontend)` and `-Dkettle.coreFixture.srcDir` (the fixture's original sources) as a test input
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/CoreFixtureHygieneTest.kt` - 5-test hygiene proof (created in Task 3)

## Decisions Made
- Reworded the coreFixture fixture-file KDoc headers to avoid the literal substring `dev.kettle` (using "no Kettle library dependency" instead), because the plan's acceptance grep for that literal substring across `kettle-testkit/src/coreFixture/` would otherwise fail — the same wording exists unmodified in the untouched Phase-19 `Point.kt`, so this is a plan self-inconsistency, not a scope change. The runtime hygiene test (which checks jar bytes, not source comments) is what actually matters and passes either way.
- Kept the documented cycle-check contingency in mind for `kettle-testkit`'s new `testImplementation(:kettle-metadata-frontend)` dependency, but it was never triggered — `:kettle-testkit:compileTestKotlin` stayed green with no "Circular dependency between tasks" message.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] KDoc wording tripped the plan's own acceptance-criteria grep**
- **Found during:** Task 1
- **Issue:** The plan instructed mirroring `Point.kt`'s KDoc header (which states "no dev.kettle dependency of any kind") while also requiring `grep -rn "dev.kettle\|dev/kettle" kettle-testkit/src/coreFixture/` to print nothing — the two instructions directly conflict, and mirroring the header verbatim would fail the acceptance criterion.
- **Fix:** Reworded the five fixture files' KDoc/comment headers to say "no Kettle library dependency" (same meaning, different phrasing) so the acceptance grep passes while the intent — no `dev.kettle` code dependency — is preserved.
- **Files modified:** `Shapes.kt`, `Variance.kt`, `Registry.kt`, `UtilsA.kt`, `UtilsB.kt`
- **Verification:** `grep -rn "dev.kettle\|dev/kettle" kettle-testkit/src/coreFixture/` exits 1 (no matches); `CoreFixtureHygieneTest`'s jar-level `dev/kettle` check still passes.
- **Committed in:** `9063fd1` (Task 1 commit)

**2. [Rule 1 - Bug] `coreFixtureElements` grep count off by one**
- **Found during:** Task 2
- **Issue:** An explanatory comment I added referencing the `coreFixtureElements` configuration name pushed `grep -c 'coreFixtureElements' kettle-metadata-frontend/build.gradle.kts` to 2, but the acceptance criterion requires exactly 1.
- **Fix:** Reworded the comment to describe the configuration without repeating its literal name.
- **Files modified:** `kettle-metadata-frontend/build.gradle.kts`
- **Verification:** `grep -c 'coreFixtureElements' kettle-metadata-frontend/build.gradle.kts` returns 1; module still compiles and `checkFrontendPurity` stays green.
- **Committed in:** `ade2d08` (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 1 — self-inflicted acceptance-criterion mismatches, fixed inline before committing)
**Impact on plan:** No scope creep. Both fixes are cosmetic (comment/doc wording only) and required solely to satisfy the plan's own literal acceptance criteria.

## Issues Encountered
None beyond the two deviations above.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- The core-surface fixture jar and its original sources are reachable exactly as plan 20-02 (classifier resolver) and later plans (extractor, differential test harness, rung-3 proof) require: as a file via `-Dkettle.coreFixture.jar` in both `:kettle-metadata-frontend:test` and `:kettle-testkit:test`, and as sources via `-Dkettle.coreFixture.srcDir` in `:kettle-compiler-plugin:test`.
- Measured `Utils__*.class` part names for downstream plans (20-04 extractor, 20-06 rung-3 proof) to consume verbatim: `Utils__UtilsAKt.class`, `Utils__UtilsBKt.class`.
- `asm-tree` is now a production dependency of `kettle-metadata-frontend`, ready for the classifier resolver (20-02) and extractor (20-03/20-04) to use `ClassNode`/`AnnotationNode`/`InnerClassNode` directly in `src/main`.
- No blockers identified.

---
*Phase: 20-core-v1-0-surface-parity-from-a-plain-jar*
*Completed: 2026-09-04*

## Self-Check: PASSED

All created files confirmed present on disk (6 fixture/test files + this SUMMARY). All 3 task commit
hashes (`9063fd1`, `ade2d08`, `e762660`) confirmed present in `git log --oneline --all`.
