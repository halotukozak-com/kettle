---
phase: 99-kotlinx-collections-immutable-supertype-classifier-member-visibility
plan: 03
subsystem: kettle-testkit
tags: [real-library-proof, kotlinx-collections-immutable, consumer-jar-oracle]

# Dependency graph
requires:
  - phase: 99-02
    provides: "The supertype-classifier fix landed; the handoff artifact naming exactly which 2 pinned-gap tests now fail and their prescribed restoration"
provides:
  - "KotlinxCollectionsImmutableRealLibraryConsumerProofTest's 2 pinned-gap tests flipped to real value assertions (5/5 green)"
affects: [99-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Gap-test flip: assertFalse/error-substring tripwire -> compileAgainst(-Werror)+run value assertion, same ConsumerJarOracle/ScalaOracle plumbing already used by the file's own other passing tests"

key-files:
  created: []
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt

key-decisions:
  - "Followed 99-02-SUMMARY.md's exact prescribed restoration verbatim for both probes, confirmed against the file's own pre-existing KDoc before committing"
  - "Dropped the now-unused org.junit.jupiter.api.Assertions.assertFalse import once both assertFalse call sites were replaced"

requirements-completed: []

# Metrics
duration: ~20min (across two sessions; see Deviations)
completed: 2026-10-23
---

# Phase 99 Plan 03: Flip kotlinx-collections-immutable's 2 pinned-gap tests to real value assertions Summary

**Replaced both `assertFalse`/error-substring tripwires in `KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt` with real compile-then-run value assertions against the real published `kotlinx-collections-immutable-jvm:0.5.2` jar, now that 99-02's fix makes `PersistentList.Builder.add`/`.size` and `PersistentMap.containsKey`/`.get` genuinely reachable and correct.**

## Performance

- **Duration:** ~20 min total, across two sessions (Task 1 completed by the dispatched executor agent; Task 2 completed and committed by the orchestrator after the executor agent was terminated mid-task by a session rate limit — see Deviations below)
- **Completed:** 2026-10-23
- **Tasks:** 2 completed
- **Files modified:** 1

## Accomplishments

- **BuilderProbe** (formerly `BuilderProbe gap -- Builder add and PersistentList size are unreachable via an unresolved kotlin-collections supertype classifier`, renamed `BuilderProbe -- builder add grows the builder and the built PersistentList size reads 4`): restored `base.builder().apply { add(4) }.build()` + a direct `grown.size()` value assertion, expected `"4"`. Compiles clean under `-Werror`, executes on a real JVM.
- **MapProbe** (formerly `MapProbe gap -- PersistentMap put succeeds but containsKey and get are unreachable via the same unresolved supertype gap`, renamed `MapProbe -- put succeeds and containsKey and get are both reachable on the grown map`): restored `m.containsKey("y").toString() + "|" + m2.get("x").toString() + "|" + m2.get("y").toString()` as a direct value assertion, expected `"false|1|2"`. Compiles clean under `-Werror`, executes on a real JVM.
- Both KDoc comments rewritten from "gap-pinning policy, taxonomy 2 / when this tripwire fails" framing to a plain description of what is now true and why (the supertype classifier is admitted by name, reaching the already-correct downstream `java.util.List`/`Map` mapping).
- Dropped the now-unused `assertFalse` import (zero remaining `assertFalse` call sites in the file).
- Final `./gradlew :kettle-testkit:test --tests "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*" --rerun` → `BUILD SUCCESSFUL`, 5/5 green.

## Before/After assertion shape

**BuilderProbe:**
- Before: `assertFalse(result.success, "expected the measured gap: builder().add()/.build() and .size() should both fail to compile")` + two `result.output.contains("value ... is not a member of ...")` substring checks.
- After:
  ```kotlin
  assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
  val value = ConsumerJarOracle.run(
      DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
      outDir,
      "kettle.consumer.kxci.BuilderAddSizeProbe",
      "run",
  )
  assertEquals("4", value, ...)
  ```
  Measured runtime value: `"4"`.

**MapProbe:**
- Before: `assertFalse(result.success, "expected the measured gap: PersistentMap.containsKey/.get should both fail to compile")` + two `result.output.contains("value ... is not a member of ...")` substring checks.
- After:
  ```kotlin
  assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
  val value = ConsumerJarOracle.run(
      DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
      outDir,
      "kettle.consumer.kxci.MapProbe",
      "run",
  )
  assertEquals("false|1|2", value, "containsKey(y) on the ORIGINAL map | get(x)/get(y) on the grown map")
  ```
  Measured runtime value: `"false|1|2"`.

## Task Commits

1. **Task 1: flip BuilderProbe gap test** — `99cf5f9c` (test), by the dispatched `gsd-executor` agent.
2. **Task 2: flip MapProbe gap test** — `8f60adce` (test), landed by the orchestrator (see Deviations).

**Plan metadata:** (this SUMMARY's own commit, immediately following)

## Final JUnit XML count

`TEST-dev.kettle.testkit.consumer.KotlinxCollectionsImmutableRealLibraryConsumerProofTest.xml`: `tests="5" failures="0" errors="0"`.

```
BuilderProbe -- persistentListOf vararg and PersistentList's own immutable add grow a copy without mutating the original  PASSED
MutateProbe -- mutate batch-mutates a persistent list in one call without touching the original                          PASSED
BuilderProbe -- builder add grows the builder and the built PersistentList size reads 4                                   PASSED
the real jar derives and none of the DSL smoke call sites is skipped or refused                                           PASSED
MapProbe -- put succeeds and containsKey and get are both reachable on the grown map                                      PASSED
```

Zero `assertThrows`/`assertFalse` tripwires remain in the file.

## Deviations from Plan

**Process deviation (not a plan-content deviation): the dispatched executor agent was terminated mid-task by a genuine session rate limit (HTTP 429), not an authoring or correctness issue.** Its last recorded action was "Now Task 2: flip MapProbe's gap test." Per `subagent-session-limit-recovery`, the orchestrator inspected disk state before re-dispatching or writing anything: `git log` showed Task 1 (`99cf5f9c`) fully committed and clean; `git status --short`/`git diff` showed Task 2's edit to `MapProbe` already present in the working tree, uncommitted, and — on inspection — complete and correct (the exact prescribed restoration from 99-02-SUMMARY.md's handoff, matching the file's own KDoc verbatim). The orchestrator:
1. Ran `./gradlew :kettle-testkit:test --tests "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*" --rerun` against the uncommitted edit — 5/5 green, confirming the dead agent's in-progress work was already correct.
2. Removed the one remaining defect: the now-unused `assertFalse` import (the dead agent had not yet reached its own cleanup pass).
3. Re-ran the same test command — still 5/5 green.
4. Committed Task 2 (`8f60adce`) with an explicit pathspec, ending `Co-Authored-By: Claude Sonnet 5 <noreply@anthropic.com>`.
5. Wrote this SUMMARY.md itself (the dead agent never reached its own `<output>` step).

No plan content was changed; no task was redone from scratch; the only orchestrator-authored code change was deleting one now-dead import line.

## Issues Encountered

None beyond the session-limit interruption described above, which left no incorrect or partial code on disk — only an unfinished cleanup/commit/SUMMARY step.

## User Setup Required

None.

## Next Phase Readiness

- `kettle-testkit:test --tests "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*"` is fully green (5/5).
- `git diff --stat 20cb6f34..HEAD -- '*/src/main/*'` is empty — this plan touched exactly one test file, as scoped.
- 99-04 (closing) can proceed: run the full fresh cache-cleared gate, update `docs/FEATURE_PARITY.md`'s kotlinx-collections-immutable row (closing the supertype-classifier mechanism while preserving the still-open `CharSequence`/`Function1` residual note), tick COLL-01 after the precondition check, finalize `99-VALIDATION.md`, update ROADMAP/STATE.
- No blockers.

---
*Phase: 99-kotlinx-collections-immutable-supertype-classifier-member-visibility*
*Completed: 2026-10-23*

## Self-Check: PASSED

- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt (zero `assertFalse` occurrences)
- FOUND commit 99cf5f9c (Task 1: BuilderProbe flip)
- FOUND commit 8f60adce (Task 2: MapProbe flip)
- CONFIRMED: `./gradlew :kettle-testkit:test --tests "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*" --rerun` → BUILD SUCCESSFUL, 5 tests, 0 failures, 0 errors
- CONFIRMED: `git diff --stat 20cb6f34..HEAD -- '*/src/main/*'` → empty
