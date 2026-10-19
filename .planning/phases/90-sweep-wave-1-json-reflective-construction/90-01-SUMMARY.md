---
phase: 90-sweep-wave-1-json-reflective-construction
plan: 01
subsystem: testing
tags: [gradle, kotlin-reflect, jshell, kettle-testkit, fixture, jackson, moshi, kotlinx-serialization]

# Dependency graph
requires:
  - phase: 89-foundation-candidate-lock-harness
    provides: locked candidate list, probe Configurations, resolved classpaths, 4-way failure taxonomy, harness pattern (89-ACCEPTANCE-TEMPLATE.md)
provides:
  - "reflectiveTargetFixture Gradle source set + Jar task + *Elements configuration in kettle-testkit/build.gradle.kts"
  - "3-spot tasks.test wiring exposing -Dkettle.reflectiveTargetFixture.jar= to the test JVM, configuration-cache clean"
  - "A plain-kotlinc, real Kotlin @Metadata-bearing target types: sealed class Shape + data class Circle/Square (polymorphic JSON target), data class Widget(name, priority=5), data class Gadget(label, weight=7) (default-argument reflective-construction targets)"
  - "90-EVIDENCE-fixture.md: measured verdict that the fixture's default metadata (mv=[2,4,0]) is readable by both pinned kotlin-reflect versions (2.1.21, 1.8.21)"
affects: [90-03-kotlinx-serialization-json, 90-04-jackson-module-kotlin, 90-05-moshi-kotlin]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Shared plain-kotlinc fixture source set for 3 unrelated libraries' target types, following the existing defaultBridgeFixture/companionFixture/varargFixture Gradle pattern exactly (one new source set/jar/elements/3-spot-wiring instead of three)"
    - "Pre-flight kotlin-reflect compatibility measurement (jshell + javap) before any library consumer-proof test is written, so a metadata-version mismatch is never misattributed to the library or to Kettle"

key-files:
  created:
    - kettle-testkit/src/reflectiveTargetFixture/kotlin/kettle/reflectivetarget/Shape.kt
    - kettle-testkit/src/reflectiveTargetFixture/kotlin/kettle/reflectivetarget/Widget.kt
    - kettle-testkit/src/reflectiveTargetFixture/kotlin/kettle/reflectivetarget/Gadget.kt
    - .planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-fixture.md
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "One shared reflectiveTargetFixture source set (not three) holds all three libraries' target types -- a deliberate, plan-documented departure from 89-ACCEPTANCE-TEMPLATE.md §8's 'a wave edits no build.gradle.kts', justified because Scala case classes carry no Kotlin @Metadata and three of the four swept libraries cannot exercise their headline mechanism without a real Kotlin target type."
  - "No -Xmetadata-version override was needed: the fixture's default, unmodified kotlinc stamp (mv=[2,4,0]) is already readable by both kotlin-reflect-2.1.21 (jackson) and kotlin-reflect-1.8.21 (moshi), measured directly via jshell against the real cached jars rather than assumed."

patterns-established:
  - "Measure kotlin-reflect/@Metadata compatibility with a throwaway jshell probe against the exact pinned jars before any library-specific test depends on the fixture."

requirements-completed: [COMMUNITY-03, COMMUNITY-04, COMMUNITY-05]

# Metrics
duration: ~20min active work (session reset mid-execution; see Issues Encountered)
completed: 2026-10-19
---

# Phase 90 Plan 01: Reflective-target fixture + kotlin-reflect compatibility measurement Summary

**New plain-kotlinc `reflectiveTargetFixture` Gradle source set (sealed `Shape`/`Circle`/`Square` plus
default-valued `Widget`/`Gadget`) wired cache-clean into `kettle-testkit`'s test JVM, with both libraries'
own pinned kotlin-reflect versions measured and confirmed able to read its unmodified `@Metadata` stamp.**

## Performance

- **Duration:** ~20 min of active tool-calling (task 1 commit to task 2 commit: 3 min; total session
  included an unrelated session-limit reset mid-context-loading that added wall-clock time but no rework)
- **Completed:** 2026-10-19
- **Tasks:** 2/2 completed
- **Files modified:** 5 (1 modified, 4 created)

## Accomplishments
- Added the `reflectiveTargetFixture` Gradle source set, `Jar` task, `*Elements` configuration, and the
  full 3-spot `tasks.test` wiring (`inputs.files`, captured `Provider<RegularFile>` val,
  `-Dkettle.reflectiveTargetFixture.jar=` CommandLineArgumentProvider line), mirroring the existing
  `defaultBridgeFixture`/`varargFixture` precedent exactly.
- Wrote the three real, plain-`kotlinc`-compiled target types the wave's three libraries need:
  `sealed class Shape` + `data class Circle`/`Square` (polymorphic-JSON target for 90-03) and two
  independent `data class`es each with one defaulted constructor parameter, `Widget(name, priority=5)`
  (90-04/jackson) and `Gadget(label, weight=7)` (90-05/moshi).
- Confirmed the jar builds and holds exactly the 5 expected classes; confirmed the configuration cache
  reports zero problems on a real `:kettle-testkit:test --tests "*AtomicfuRealLibraryConsumerProofTest*"`
  run (both its tests PASSED, `BUILD SUCCESSFUL`).
- Measured the fixture's emitted `@Metadata` version (`mv=[2,4,0]`, the project's default unmodified
  stamp) via `javap -v`, then ran 4 jshell probes (`Widget`/`Gadget` crossed with `kotlin-reflect-2.1.21`/
  `kotlin-reflect-1.8.21`) against the real cached jars. All 4 printed `PARAMS=2 OPTIONAL2=true`: both
  pinned kotlin-reflect versions correctly read the primary constructor and correctly see the second
  (defaulted) parameter as optional. No Gradle metadata-version override was needed. Recorded verdict
  `FIXTURE-REFLECT-COMPAT: COMPATIBLE (default metadata)` in `90-EVIDENCE-fixture.md`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Add the reflectiveTargetFixture source set, its three Kotlin target types, and the 3-spot wiring** - `1342365c` (test)
2. **Task 2: Measure the fixture's @Metadata version against both pinned kotlin-reflect jars and record it** - `1b0a65a8` (docs)

No separate plan-metadata commit was made beyond this SUMMARY (per the standing project override: this
plan touches no STATE.md/ROADMAP.md/REQUIREMENTS.md and makes no `gsd-tools` state-mutating call).

## Files Created/Modified
- `kettle-testkit/build.gradle.kts` - New `reflectiveTargetFixture` source set/jar/elements block, one
  `"reflectiveTargetFixtureImplementation"(kotlin("stdlib"))` dependency line, and the 3-spot `tasks.test`
  wiring (`inputs.files`, captured val, `-D` line)
- `kettle-testkit/src/reflectiveTargetFixture/kotlin/kettle/reflectivetarget/Shape.kt` - `sealed class Shape`
  + `data class Circle(radius: Double)` + `data class Square(side: Double)`, top-level subclasses
- `kettle-testkit/src/reflectiveTargetFixture/kotlin/kettle/reflectivetarget/Widget.kt` -
  `data class Widget(val name: String, val priority: Int = 5)`
- `kettle-testkit/src/reflectiveTargetFixture/kotlin/kettle/reflectivetarget/Gadget.kt` -
  `data class Gadget(val label: String, val weight: Int = 7)`
- `.planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-fixture.md` - Fixture jar
  listing, verbatim `kotlin.Metadata` annotation, the 4-pair jshell compatibility table, and the single
  `FIXTURE-REFLECT-COMPAT:` verdict line

## Decisions Made
- One shared source set for all three libraries' target types, as the plan's own objective explicitly
  pre-authorized (a documented, deliberate departure from 89-ACCEPTANCE-TEMPLATE.md §8's "a wave edits no
  build.gradle.kts" sentence, which that template itself scopes to probe Configurations, not fixture source
  sets).
- No `-Xmetadata-version` compiler flag added: the decision rule in the plan's Task 2 only calls for one if
  either primary pair (Widget+2.1.21, Gadget+1.8.21) fails; both passed, so the fixture keeps the project's
  default, unmodified Kotlin compiler metadata stamp.

## Deviations from Plan

None - plan executed exactly as written. Both tasks' automated verification commands and acceptance
criteria passed without needing any Rule 1/2/3 auto-fix.

## Issues Encountered
- At session start, this worktree's branch (`worktree-agent-a71f0b2d2e4126e07`) was still at the phase-88
  HEAD and did not yet contain the phase-89/90 planning docs (`90-01-PLAN.md`, `90-RESEARCH.md`,
  `89-ACCEPTANCE-TEMPLATE.md`), even though `master` already had them. Confirmed via
  `git log master..HEAD` that the worktree branch had zero commits of its own ahead of that point (a pure
  ancestor relationship, no divergence), then fast-forward merged to `master`
  (`git merge --ff-only master`) to bring in the planning docs before any task work began. This surfaced no
  conflicts and introduced no risk of losing in-worktree work, since none existed yet.
- The agent session hit its token/session limit mid-way through reading the required context files
  (CLAUDE.md/skills/STATE.md) and was resumed by the coordinator. No code or commits existed yet at that
  point, so resumption required no rework -- execution proceeded from where context-loading had stopped.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- 90-03 (kotlinx-serialization-json), 90-04 (jackson-module-kotlin), and 90-05 (moshi-kotlin) can now read
  `-Dkettle.reflectiveTargetFixture.jar=` from the test JVM and rely on `kettle.reflectivetarget.Shape`/
  `Circle`/`Square`/`Widget`/`Gadget` being present, real, plain-`kotlinc`-compiled Kotlin classes with no
  kotlin-reflect-version compatibility risk (measured COMPATIBLE).
- 90-02 (exposed-core) does not depend on this plan's output at all, per the objective.
- No blockers. The fixture jar, its wiring, and its compatibility verdict are all independently verified
  (jar contents, configuration-cache cleanliness, and jshell-measured kotlin-reflect readability).

---
*Phase: 90-sweep-wave-1-json-reflective-construction*
*Completed: 2026-10-19*

## Self-Check: PASSED

- FOUND: kettle-testkit/build.gradle.kts
- FOUND: kettle-testkit/src/reflectiveTargetFixture/kotlin/kettle/reflectivetarget/Shape.kt
- FOUND: kettle-testkit/src/reflectiveTargetFixture/kotlin/kettle/reflectivetarget/Widget.kt
- FOUND: kettle-testkit/src/reflectiveTargetFixture/kotlin/kettle/reflectivetarget/Gadget.kt
- FOUND: .planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-fixture.md
- FOUND: .planning/phases/90-sweep-wave-1-json-reflective-construction/90-01-SUMMARY.md
- FOUND commit: 1342365c
- FOUND commit: 1b0a65a8
