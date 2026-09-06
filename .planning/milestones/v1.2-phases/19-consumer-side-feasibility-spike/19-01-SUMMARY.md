---
phase: 19-consumer-side-feasibility-spike
plan: 01
subsystem: testing
tags: [kotlin-metadata-jvm, gradle-module-topology, scala3, tasty, consumer-jar-spike]

# Dependency graph
requires:
  - phase: 18-milestone-validation
    provides: v1.1 shipped/audited/archived baseline (22/22 requirements), both-legs gate discipline
provides:
  - kettle-metadata-frontend module skeleton (registered, compiles, checkFrontendPurity enforced)
  - kettle-model's checkModelPurity denylist extended with kotlin-metadata / asm tripwires
  - plain-kotlinc toy fixture jar (kettle.sample.Point/Box/Pair2/Color/Out/describe) with zero dev.kettle anywhere
  - ConsumerJarOracle — the rung-3 published-jar harness (compile -Werror + real JVM execution)
  - the falsifiable "before" (pre-derived-jar) Java-interop control for Blocker A, pinned on both matrix legs
affects: [19-02-derived-jar-proof, 19-03-metadata-skew-ground-truth, 19-04-cspike-verdict]

# Tech tracking
tech-stack:
  added: ["org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.0", "org.ow2.asm:asm-tree (reuses existing asm=9.10.1 pin)"]
  patterns:
    - "checkFrontendPurity mirrors checkModelPurity exactly (4 classpaths, substring-match denylist, doLast collect+throw)"
    - "toyFixtureElements consumable configuration + -Dkettle.toyFixture.jar sysprop cross-project wiring, copying the existing scalaOracle CommandLineArgumentProvider pattern"
    - "ConsumerJarOracle as a decoupled sibling of ScalaOracle: takes a DerivedJarResult value object, never depends on what produced the jar"

key-files:
  created:
    - kettle-metadata-frontend/build.gradle.kts
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReaderCeiling.kt
    - kettle-testkit/src/toyFixture/kotlin/kettle/sample/Point.kt
    - kettle-testkit/src/toyFixture/kotlin/kettle/sample/Probes.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/ToyFixtureHygieneTest.kt
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/ConsumerJarOracleSmokeTest.kt
  modified:
    - gradle/libs.versions.toml
    - settings.gradle.kts
    - kettle-model/build.gradle.kts
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "MetadataReaderCeiling exposes JvmMetadataVersion.LATEST_STABLE_SUPPORTED via major/minor/patch accessors, not toIntArray() (that method is internal to Kotlin's own callers on the pinned kotlin-metadata-jvm 2.4.0 API) — a minor deviation from the plan's suggested toArray(), same intent (compile-time proof the dependency resolves)."

patterns-established:
  - "Pattern 1: A new pure/leaf module gets its own <name>-scoped denylist task (checkFrontendPurity) built from the same doLast+throw shape as checkModelPurity, registered on `check`."
  - "Pattern 2: A cross-project test-input jar (never a compile/runtime dependency) is exposed via a dedicated consumable configuration + CommandLineArgumentProvider sysprop, kept out of the four purity-scanned classpaths by construction."

requirements-completed: []

# Metrics
duration: ~95min (includes a prior session's 3 task commits + this session's verification-only resume)
completed: 2026-09-04
---

# Phase 19 Plan 01: Module Topology + Toy Fixture + ConsumerJarOracle Summary

**Stood up `kettle-metadata-frontend` (compiler-free, purity-guarded) and the plain-kotlinc toy fixture jar + `ConsumerJarOracle` rung-3 harness, proving on both Scala 3 matrix legs that an un-derived jar exposes only the Java-interop shape (`getX()` compiles, `.x` does not) — the falsifiable "before" control for Blocker A.**

## Performance

- **Duration:** ~95 min total (prior session executed and committed all 3 tasks before hitting a rate limit; this session re-verified all 3 tasks' acceptance criteria on disk, then ran the plan-level both-legs verification gate and closed out bookkeeping)
- **Tasks:** 3/3 complete
- **Files modified:** 11 (7 created, 4 modified)

## Accomplishments

- `kettle-metadata-frontend` module registered, compiles, and `checkFrontendPurity` passes — its four classpaths resolve `kotlin-metadata-jvm:2.4.0`, `asm`, and `kotlin-stdlib` and ZERO `kotlin-compiler*`/dotc/Scala artifact (measured: `grep -c kotlin-compiler` on `runtimeClasspath` prints `0`).
- `kettle-model`'s `forbiddenModelArtifacts` denylist gained `"kotlin-metadata"` and `"asm"` tripwires; `checkModelPurity` still passes — the seam between "reads bytecode/metadata" (frontend, future) and "the pure IR model" (kettle-model) is now enforced, not just documented.
- A plain-kotlinc toy fixture jar (`kettle-testkit-*-toy-fixture.jar`, 12 entries: `Point.class`, `Box.class`, `Pair2.class`, `Color.class`/`Color$GREEN.class`, `Out.class`, `ProbesKt.class`) is produced by an ordinary Kotlin Gradle Plugin source set with no `dev.kettle` dependency anywhere in its build, and injected into both `:kettle-testkit:test` and `:kettle-metadata-frontend:test` as `-Dkettle.toyFixture.jar`.
- `ConsumerJarOracle` (no JUnit import) compiles a `-Werror` Scala 3 consumer against a derived-jar value object and EXECUTES it on a real JVM; `ConsumerJarOracleSmokeTest` proves `new Point(1,2); p.getX() + p.sum() == 4` on both legs.
- **The falsifiable "before" control for Blocker A is pinned on both legs**: against the un-derived toy jar, `p.getX()` compiles and `p.x` does NOT — exact scalac error text (identical on 3.3.8 and 3.8.4):
  ```
  -- [E008] Not Found Error: .../FieldShapeConsumer.scala:6:6
  6 |    p.x
    |    ^^^
    |    value x is not a member of kettle.sample.Point
  1 error found
  ```

## Task Commits

Each task was committed atomically (all 3 committed in the prior session before it hit a rate limit; re-verified against the plan's acceptance criteria in this session, no rework needed):

1. **Task 1: Scaffold kettle-metadata-frontend + checkFrontendPurity + extend the kettle-model denylist** - `f2d6511` (feat)
2. **Task 2: Build the plain-kotlinc toy fixture jar and expose it to both test modules** - `3be80f6` (feat)
3. **Task 3: Write ConsumerJarOracle and prove it rung-3 executes on both legs (Java-interop "before" control)** - `9844e9f` (feat)

## Files Created/Modified

- `gradle/libs.versions.toml` - `kotlinMetadataJvm = "2.4.0"` version + `kotlin-metadata-jvm` / `asm-tree` library aliases
- `settings.gradle.kts` - registers `kettle-metadata-frontend`
- `kettle-metadata-frontend/build.gradle.kts` - module skeleton (3 real deps, no kotlinc) + `checkFrontendPurity` (denylist: `kotlin-compiler`, `kotlin-scripting`, `scala3-`, `scala-library`, `scala-reflect`, `tasty-`, `dotty`, `kctfork` — deliberately excludes `asm`/`kotlin-metadata`) + the cross-project `toyFixture` resolvable configuration
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReaderCeiling.kt` - `LATEST_STABLE_SUPPORTED` constant proving `kotlin-metadata-jvm` resolves and compiles
- `kettle-model/build.gradle.kts` - `forbiddenModelArtifacts` gains `"kotlin-metadata"` and `"asm"`
- `kettle-testkit/build.gradle.kts` - `toyFixture` source set, `toyFixtureJar` task, `toyFixtureElements` consumable configuration, `-Dkettle.toyFixture.jar` sysprop wiring on `tasks.test`
- `kettle-testkit/src/toyFixture/kotlin/kettle/sample/Point.kt` - `class Point(x, y)` + `class Box<T>`, plain kotlinc, no `dev.kettle`
- `kettle-testkit/src/toyFixture/kotlin/kettle/sample/Probes.kt` - `Pair2`, `Color` enum, `Name` typealias, `Out<out T>`, `describe(...)` — probe shapes for 19-03
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ToyFixtureHygieneTest.kt` - 3 tests: jar contains the plain classes, no `dev/kettle`/`TASTY` bytes, no `dev.kettle` in the toyFixture build wiring
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` - `DerivedJarResult`, `compile`/`compileAgainst`/`run`/`assertRoundTrips` — the rung-3 published-jar harness
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ConsumerJarOracleSmokeTest.kt` - 3 tests: harness round-trips `4` on the toy jar, `p.x` fails to compile (Blocker A "before" control), reports the running Scala version

## Decisions Made

- `MetadataReaderCeiling` exposes `JvmMetadataVersion.LATEST_STABLE_SUPPORTED` via its major/minor/patch accessors rather than the plan's suggested `.toArray()`/`.toIntArray()` — that method is internal to Kotlin's own callers on the pinned `kotlin-metadata-jvm:2.4.0` API. Same intent preserved (compile-time proof the dependency genuinely resolves and the `kotlin.metadata.jvm` package is usable); this is a mechanical API-shape adjustment, not a design change, so it was made inline per the plan's own guidance ("do NOT invent a parser... expose the value with whatever accessor the pinned API actually provides").

## Deviations from Plan

None beyond the `MetadataReaderCeiling` accessor adjustment documented above (already covered by the plan's own escape-hatch wording, so not tracked as a Rule 1-4 deviation).

## Issues Encountered

- The prior execution session died to a rate-limit error immediately after Task 3's commit, before running the plan-level `<verification>` block or writing this SUMMARY. This session verified all 3 commits exist and each task's acceptance criteria still hold on disk (module registration, denylist entries, toy jar contents, `ConsumerJarOracle`/`DerivedJarResult` shape, both smoke-test files), then ran the plan's both-legs gate fresh — no rework was needed.
- To capture the exact scalac error text for the Blocker-A "before" control (required by this plan's `<output>` instructions), a temporary `System.err.println` was added to `ConsumerJarOracleSmokeTest.kt`, the test was run on both legs to capture the CDATA test-report output, and the file was reverted byte-for-byte before any commit (`git diff` confirmed empty). No production or test code was left changed by this.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `kettle-metadata-frontend`, the toy fixture jar, and `ConsumerJarOracle` are all in place and proven on both matrix legs — 19-02 (derived-jar proof) can now flip the `p.x` control by producing a real TASTY-carrying derived jar and re-running `ConsumerJarOracleSmokeTest`'s assertions.
- 19-03 (metadata-skew ground truth) has its probe shapes (`Pair2`, `Color`, `Name`, `Out`, `describe`) already sitting in the toy fixture, untouched by this plan.
- No blockers. Full `./gradlew build --continue` green on BOTH legs (3.8.4: 6s, cache-heavy; 3.3.8: 9m 17s, 0 failures); `checkFrontendPurity` + `checkModelPurity` both green; zero `src/main` changes in `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`; `.planning/REQUIREMENTS.md` untouched (this plan ticks nothing — only 19-04 ticks CSPIKE-01).

---
*Phase: 19-consumer-side-feasibility-spike*
*Completed: 2026-09-04*

## Self-Check: PASSED

All 7 created files confirmed present on disk; all 3 task commits (`f2d6511`, `3be80f6`, `9844e9f`) confirmed in `git log`.
