---
phase: 49-ground-truth-spike-suspend-detection
plan: 01
subsystem: testing
tags: [kotlin, asm, coroutines, suspend, jvm-abi, ground-truth-spike, kctfork]

# Dependency graph
requires: []
provides:
  - "SuspendAbiGroundTruthTest: a committed, re-runnable JUnit 5 test pinning the suspend calling
    convention (SC1) and the real COROUTINE_SUSPENDED accessor (SC2) against the pinned kotlinc 2.4.0"
  - "49-VERDICT.md: the SC1/SC2 verdict Phase 50 and Phase 51 consume, naming the exact call form
    for binding the sentinel and the invariant suspend descriptor shape"
  - "evidence/49-01-suspend-abi-ground-truth.txt: the real run transcript backing the verdict"
affects: [50-kettle-runtime, 51-suspend-abi-construction-base-mapping]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Ground-truth spike test: compile a fixture once via KettleCompilation.compile, then read back
      every emitted .class file with ASM (SKIP_CODE/SKIP_DEBUG/SKIP_FRAMES) into a name->descriptor map"
    - "ClassReader(String binaryName) resolves real classpath .class resources (e.g. kotlin-stdlib) with
      no jar-path lookup needed"
    - "MethodHandles.publicLookup() as the real access path for a public-facade/package-private-impl
      accessor, contrasted against plain core reflection which fails with IllegalAccessException"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiGroundTruthTest.kt
    - .planning/phases/49-ground-truth-spike-suspend-detection/evidence/49-01-suspend-abi-ground-truth.txt
    - .planning/phases/49-ground-truth-spike-suspend-detection/49-VERDICT.md
  modified: []

key-decisions:
  - "SC1/SC2 verdict is PASS on both: the suspend descriptor (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;
    is suspension-point-shape-invariant and primitive-return-erasing, and the real accessor is
    kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED(), declared on the package-private
    IntrinsicsKt__IntrinsicsKt, reachable only via a normal compiled call or MethodHandles.publicLookup()
    -- never plain core reflection (IllegalAccessException)."
  - "49-RESEARCH.md's predicted IntrinsicsKt forwarder does not exist in the real bytecode -- the facade
    declares only a private constructor and inherits the accessor; recorded as a New Finding in 49-VERDICT.md."

patterns-established:
  - "Every ABI fact gets its own *GroundTruthTest, phase-owned and re-runnable, rather than citing a prior
    research session's measurement."

requirements-completed: [SUSPEND-01]

# Metrics
duration: 25min
completed: 2026-09-23
---

# Phase 49 Plan 01: Suspend ABI Ground Truth Spike Summary

**Committed ASM measurement proving the suspend descriptor `(...Lkotlin/coroutines/Continuation;)Ljava/lang/Object;` is suspension-shape-invariant, plus the real `COROUTINE_SUSPENDED` accessor call form Phase 50 must use.**

## Performance

- **Duration:** ~25 min
- **Started:** 2026-09-23T15:22:00Z (approx.)
- **Completed:** 2026-09-23T15:47:00Z
- **Tasks:** 3
- **Files modified:** 3 (1 new test file, 1 new evidence file, 1 new verdict file)

## Accomplishments
- A real, committed `SuspendAbiGroundTruthTest` compiles a genuinely-suspending fixture, a
  synchronous-fast-path fixture, a primitive-returning suspend fun, a non-suspend control, and a
  suspend-function-TYPE parameter through the real pinned kotlinc 2.4.0, then reads back every descriptor
  with ASM -- proving SC1's ABI-shape invariance and falsifiability.
- The same test class pins SC2: `IntrinsicsKt` (public facade) inherits `getCOROUTINE_SUSPENDED` from
  the package-private `IntrinsicsKt__IntrinsicsKt`; a `MethodHandles.publicLookup()` call proves singleton
  reference identity against the real `CoroutineSingletons.COROUTINE_SUSPENDED` enum constant; plain core
  reflection is proven NOT to work (`IllegalAccessException`), named as a trap for Phase 50.
- `49-VERDICT.md` gives Phase 50 and Phase 51 everything needed to bind the sentinel and shape TASTY
  emission without re-deriving anything, with every number quoted verbatim from the evidence transcript.

## Task Commits

Each task was committed atomically:

1. **Task 1: Pin the suspend calling convention with a real, committed ASM measurement (SC1)** - `befd87d8` (test)
2. **Task 2: Pin the real COROUTINE_SUSPENDED accessor (SC2)** - `771e45c7` (test)
3. **Task 3: Capture the run transcript and write 49-VERDICT.md** - `7dcf5372` (docs)

_Note: both TDD tasks landed as single `test` commits since the tests were written to pass against real,
already-existing compiler/stdlib behavior (there is no separate GREEN implementation step -- the "behavior
under test" is the JVM/kotlinc's own existing, unchangeable ABI)._

## Files Created/Modified
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiGroundTruthTest.kt` - 7 `@Test`
  methods: 4 for SC1 (descriptor invariance, primitive-return erasure, falsifiability control, SC4
  supporting evidence), 3 for SC2 (facade/declaring-class shape, MethodHandles identity, core-reflection trap)
- `.planning/phases/49-ground-truth-spike-suspend-detection/evidence/49-01-suspend-abi-ground-truth.txt` -
  real `--rerun-tasks` run transcript (7/7 passed), toolchain versions + stdlib jar SHA-256, exploratory
  `javap` corroboration, Kettle plugin diagnostics observation (none), machine-readable block
- `.planning/phases/49-ground-truth-spike-suspend-detection/49-VERDICT.md` - standalone SC1/SC2 verdict,
  both PASS, naming the exact accessor call form and the ABI's invariant descriptor

## Decisions Made
- No architectural decisions required -- the plan's pre-measured expected values matched every real
  measurement exactly, including the `ACC_FINAL` flag on the accessor (present, so the assertion was kept
  as written rather than dropped per the plan's own contingency).
- Combined the SC1/SC2 test class into a single file across two tasks/commits as the plan specified,
  rather than two separate test classes.

## Deviations from Plan

None - plan executed exactly as written. Every measured value matched the plan's pre-recorded expected
values (see 49-VERDICT.md's "New findings" section for what the *research session* got wrong before this
plan measured it -- that is a finding *this plan* recorded correctly per the plan's own instructions, not a
deviation from the plan itself).

## Issues Encountered

**Transient Gradle daemon/report-generation flakes (infra, not a real failure).** Several `:kettle-compiler-plugin:test`
invocations failed with `java.io.EOFException` immediately after all tests had already printed `PASSED`, or
with a stale-`btapi`-daemon-induced spurious `Unresolved reference` compile error in an unrelated module
(`kettle-tasty-emitter`'s `RuntimeBackingSpec.kt`, a file this plan never touched). Both are the same
resource-contention pattern this repository's own history already documents extensively (`.planning/STATE.md`,
multiple `*-SUMMARY.md` files under `.planning/milestones/v1.0-phases/`) and were explicitly anticipated by
this plan's own `important_context`: **plan 49-02 was running concurrently against the same checkout** (not
an isolated `git worktree`, as the plan recommends for genuine concurrency), leaving uncommitted `src/main`
changes visible via `git status` mid-execution and contending for the same Gradle/Kotlin daemons. Resolved
by retrying (`--no-configuration-cache` on some attempts); every retry that completed showed all tests
`PASSED` with `failures="0" errors="0"` in the real JUnit XML. The `SCOPE-MAIN-SRC-FILES` guard transiently
read `3` while 49-02's uncommitted work was in the tree; it read `0` (correctly attributable to this plan
alone) once 49-02 committed its own work and at every point this plan's own evidence/verdict were produced.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Phase 50 (`kettle-runtime`, SUSPEND-06/07) has the exact accessor call form it needs, quoted verbatim in
  `49-VERDICT.md`'s SC2 section.
- Phase 51 (SUSPEND-02) has the invariant suspend descriptor shape it needs to target with new TASTY
  emission, quoted verbatim in `49-VERDICT.md`'s SC1 section.
- No blockers. Plan 49-03 (closing, wave 2) still owns the full both-legs blanket gate and the SUSPEND-01
  bookkeeping call across all three of this wave's plans.

---
*Phase: 49-ground-truth-spike-suspend-detection*
*Completed: 2026-09-23*

## Self-Check: PASSED

All claimed files exist on disk and all claimed commit hashes exist in git history:
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiGroundTruthTest.kt` - FOUND
- `.planning/phases/49-ground-truth-spike-suspend-detection/evidence/49-01-suspend-abi-ground-truth.txt` - FOUND
- `.planning/phases/49-ground-truth-spike-suspend-detection/49-VERDICT.md` - FOUND
- `.planning/phases/49-ground-truth-spike-suspend-detection/49-01-SUMMARY.md` - FOUND
- `befd87d8`, `771e45c7`, `7dcf5372` - all FOUND in `git log --oneline --all`
