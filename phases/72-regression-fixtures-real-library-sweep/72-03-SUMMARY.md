---
phase: 72-regression-fixtures-real-library-sweep
plan: 03
subsystem: testing
tags: [kotlin-multiplatform, expect-actual, typealias, tasty, scala3, gradle]

requires:
  - phase: 71-engine-fixes
    provides: "actualTypeAliasFixture (generic alias), DerivedJarAssembler/ConsumerJarOracle harness, jar-locality alias-name-preservation mechanism"
provides:
  - "ActualTypeAliasAcceptanceTest: monomorphic actual typealias proven on the kettle-compiler-plugin path, with tasty-set parity against a plain-typealias control"
  - "actualMonoAliasFixture: a real -Xmulti-platform kotlinc-compiled fixture jar (kettle.monoalias.*) for the consumer path"
  - "MonomorphicActualTypeAliasConsumerProofTest: the same fixture proven through DerivedJarAssembler/ConsumerJarOracle"
  - "atomicfuProbe/kotlinxSerializationCoreProbe/ktorClientCoreProbe Gradle configurations wired into kettle-testkit's test task, exposing the real atomicfu-jvm:0.33.0, kotlinx-serialization-core-jvm:1.11.0 and ktor-client-core-jvm:3.6.0 file lists as system properties"
affects: [72-04-real-library-consumer-sweep, 72-05-real-library-consumer-sweep]

tech-stack:
  added: []
  patterns:
    - "Monomorphic actual typealias regression fixture: one JDK-platform-class expansion (Lock = ReentrantLock) and one Kotlin-authored-class expansion in the same module (Clock = FixedClock), distinct from the generic AtomicRef<T> fixture"
    - "Tasty-set parity check: comparing an actual-typealias kmp compile's sorted .tasty file list against a plain, non-actual typealias control (actual/expect keywords stripped) as direct proof of mechanism reuse"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ActualTypeAliasAcceptanceTest.kt
    - kettle-testkit/src/actualMonoAliasFixture/common/kettle/monoalias/Clock.kt
    - kettle-testkit/src/actualMonoAliasFixture/jvm/kettle/monoalias/ClockJvm.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MonomorphicActualTypeAliasConsumerProofTest.kt
    - .planning/phases/72-regression-fixtures-real-library-sweep/evidence/72-03-actual-typealias-both-paths.txt
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "Used a monomorphic shape distinct from Phase 71's generic AtomicRef<T> fixture, per REQUIREMENTS.md's explicit scope boundary (actual typealias needs no resolution logic distinct from ordinary typealias)"
  - "Picked Lock = ReentrantLock (JDK platform class, atomicfu's real shape) and Clock = FixedClock (Kotlin-authored class, kotlinx-coroutines' real CloseableCoroutineDispatcher shape) to cover both jar-locality-gate outcomes in one fixture"
  - "Reworded all new KDoc/build-script comments to drop phase/requirement-ID citations, per this project's own comment-style discipline -- fixed forward in a small refactor commit after the first task commit"

requirements-completed: []

duration: 30min
completed: 2026-10-07
---

# Phase 72 Plan 03: Actual Typealias Regression Fixtures (Both Front-Ends) Summary

**A monomorphic `actual typealias` (one JDK-platform-class expansion, one Kotlin-authored-class expansion) derives correctly through both `kettle-compiler-plugin` and `kettle-metadata-frontend`, confirmed via a tasty-set parity check against a plain, non-`actual` typealias control; real-library Gradle probes for 72-04/72-05 are wired.**

## Performance

- **Duration:** ~30 min
- **Started:** 2026-10-07T21:30:00Z (approx)
- **Completed:** 2026-10-07T21:53:44Z
- **Tasks:** 3
- **Files modified:** 6 (5 created, 1 modified)

## Accomplishments
- A dedicated, monomorphic `actual typealias` regression fixture on the `kettle-compiler-plugin` path, with a tasty-set parity assertion proving the `actual`-qualified case reuses the ordinary typealias mechanism verbatim (byte-for-byte identical `.tasty` file set vs. a plain-typealias control)
- A real, `-Xmulti-platform`-kotlinc-compiled fixture jar (`actualMonoAliasFixture`) and its own dedicated consumer-path test, proving the same shape through the real `DerivedJarAssembler`/`ConsumerJarOracle` pipeline, including a real Scala 3 `-Werror` consumer executing on a real JVM
- TASTY read-back confirming the jar-local platform-class alias (`Lock`) keeps its name in the derived facade while the Kotlin-authored-class alias (`Clock`) correctly falls outside that mechanism's scope
- Three new Gradle probe configurations (`atomicfuProbe`, `kotlinxSerializationCoreProbe`, `ktorClientCoreProbe`) resolving the real pinned library jars and exposing them as system properties for the next wave's real-library consumer sweep

## Task Commits

1. **Task 1: Compiler-plugin leg — ActualTypeAliasAcceptanceTest** - `52562e5a` (test)
2. **Task 2: kettle-testkit Gradle wiring — fixture jar + three real-library probes** - `1aa0295c` (build)
   - (KDoc comment-style fix-forward on Task 1's file) - `c17b9001` (refactor)
3. **Task 3: Consumer leg — MonomorphicActualTypeAliasConsumerProofTest + evidence** - `16f2b992` (test)

_No TDD-style multi-commit tasks; every task's tests were green on first run (expected GREEN per the plan's own genuine-gap protocol)._

## Files Created/Modified
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ActualTypeAliasAcceptanceTest.kt` - 3 tests: E2E execution, no-classfile-of-its-own, tasty-set parity vs. a plain-typealias control
- `kettle-testkit/src/actualMonoAliasFixture/common/kettle/monoalias/Clock.kt` - common fragment: `expect class Clock`/`Lock`, `stamp(c: Clock)`
- `kettle-testkit/src/actualMonoAliasFixture/jvm/kettle/monoalias/ClockJvm.kt` - jvm fragment: `FixedClock`, both `actual typealias` declarations, `newClock()`/`newLock()`
- `kettle-testkit/build.gradle.kts` - `actualMonoAliasFixtureClasses`/`actualMonoAliasFixtureJar` tasks (reusing the existing `kotlinPinnedCompiler`/`kotlinPinnedStdlib` configurations), three new probe configurations + dependencies + `tasks.test` wiring (four new system properties)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MonomorphicActualTypeAliasConsumerProofTest.kt` - 3 tests: derivation hygiene, real Scala 3 -Werror execution, TASTY declared-type read-back
- `.planning/phases/72-regression-fixtures-real-library-sweep/evidence/72-03-actual-typealias-both-paths.txt` - both legs' machine-readable markers + mechanism note

## Decisions Made
- Monomorphic shape chosen deliberately distinct from Phase 71's generic `AtomicRef<T>` fixture, since KMP-05's generic-alias-preservation mechanism is a separate, already-closed requirement; conflating the two would blur what this plan's own fixture proves.
- Covered both jar-locality-gate outcomes (platform-class alias kept named; Kotlin-class alias recorded but not asserted) in one fixture rather than two, since both expansions already exist together in the plan's own `<interfaces>` shape.
- Fixed a self-introduced comment-style violation (phase/requirement-ID citations in new KDoc/build-script comments) forward in a small, separate `refactor` commit rather than amending the already-pushed Task 1 commit, per this project's own "never amend, always a new commit" discipline.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug/Scope] Removed self-introduced phase/requirement-ID citations from new KDoc and build-script comments**
- **Found during:** Task 2 (reviewing the diff against the plan's own explicit "No new build-script comment matches `Phase [0-9]|KMP-|72-0`" acceptance criterion)
- **Issue:** The first drafts of the Task 1 KDoc and the Task 2 build-script comments followed the codebase's OLD convention (citing `Phase 72 / KMP-03`, `72-03`, etc.), which this plan's own `<important_context>` explicitly forbids for new comments.
- **Fix:** Reworded every new comment to describe behavior only, with zero phase/plan/requirement-ID citations. `println("KMP-03-...")` evidence markers were left untouched, per the same instruction's explicit carve-out.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ActualTypeAliasAcceptanceTest.kt`, `kettle-testkit/build.gradle.kts`, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MonomorphicActualTypeAliasConsumerProofTest.kt` (the latter two were fixed before their first commit; the former needed a small follow-up `refactor` commit since Task 1 was already committed)
- **Verification:** `grep -Ei 'Phase [0-9]|KMP-|72-0'` over each commit's own diff confirms zero matches outside `println` marker strings
- **Committed in:** `c17b9001` (follow-up refactor commit for Task 1's file); the build-script and consumer-test fixes were folded into their own first commits (`1aa0295c`, `16f2b992`) before ever being committed with the citation

---

**Total deviations:** 1 auto-fixed (comment-style self-correction)
**Impact on plan:** No scope creep — a pure wording fix with zero behavioral or test-assertion change, verified by re-running the affected test suites unchanged (green before and after).

## Issues Encountered
- Two transient Gradle failures (`java.io.EOFException` on `:kettle-testkit:test`'s report-writing step; a `compileTestKotlin` compilation error on `:kettle-compiler-plugin`) occurred while concurrent Wave-1 sibling plans (72-01/72-02) were also running `./gradlew` in the same working directory/shared Gradle daemon pool. Both resolved cleanly on an immediate re-run with `--rerun-tasks`, and the re-run's JUnit XML (`tests="3" failures="0" errors="0"` both times) confirms neither was a real regression — consistent with this phase's own documented parallel-wave git-index/build-contention risk, not an actual-typealias derivation defect.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `kettle-testkit/build.gradle.kts`'s `actualMonoAliasFixture.jar`, `atomicfuJvm.files`, `kotlinxSerializationCoreJvm.files` and `ktorClientCoreJvm.files` system properties are now wired and verified resolvable — plans 72-04/72-05 (real-library consumer sweep) can consume them directly with zero further Gradle wiring.
- SC2 (KMP-03) is now fully proven on both front-ends for this plan's own scope; the phase-level KMP-03 requirement tick is deferred to this phase's own closing plan, per this project's own multi-plan bookkeeping discipline (this plan does not touch `REQUIREMENTS.md`).
- No blockers for the next wave.

---
*Phase: 72-regression-fixtures-real-library-sweep*
*Completed: 2026-10-07*

## Self-Check: PASSED

All 6 created/modified files confirmed present on disk; all 4 commit hashes (`52562e5a`, `1aa0295c`,
`c17b9001`, `16f2b992`) confirmed present in `git log --oneline --all`.
