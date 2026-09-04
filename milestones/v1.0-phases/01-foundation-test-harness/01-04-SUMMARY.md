---
phase: 01-foundation-test-harness
plan: 04
subsystem: testing
tags: [scala3, dotc, tasty, gradle, junit5, kotlin]

# Dependency graph
requires:
  - phase: 01-foundation-test-harness (Plan 02)
    provides: ScalaOracle (in-process, classloader-isolated Scala 3 compiler/executor) and ScalaFixtures placeholder source
provides:
  - "ScalaOracle.compile scalac-options parameter (caller-supplied flags appended last, e.g. -Werror)"
  - "ConsumerFixtures: hand-written Scala 3 consumer sources (happy path, non-exhaustive match, type error)"
  - "RealCompilerRoundTripTest: tier-3 compile-and-execute round trip closing INFRA-03"
affects: [02-tasty-emitter-core, 03-kotlin-ir-extraction, 04-data-classes, 05-sealed-hierarchies]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Differential -Werror test: compile the same emitted API with a known-good exhaustive consumer (must stay clean) alongside the known-bad non-exhaustive one (must fail) — proves rejection is caused by exhaustivity, not an unrelated warning"
    - "Tier-3 round trip shape (compile against extraClasspath, then invokeObjectMethod, then assertEquals on the real return value) is reusable verbatim by Phase 2+ against real Kettle-emitted TASTY, only swapping ScalaFixtures.placeholderSources() for real emitter output"

key-files:
  created:
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerFixtures.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/RealCompilerRoundTripTest.kt
  modified:
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt

key-decisions:
  - "-Werror (not the -Xfatal-warnings fallback) works unmodified on both scala3-compiler 3.3.8 and 3.8.4 — no substitution needed"
  - "Plan 01-03 and 01-04 execute concurrently in the same kettle-testkit module (both wave 3, depend only on 01-02); shared Gradle build/test-results directory under true concurrent `:kettle-testkit:test` invocations intermittently throws NoSuchFileException on in-progress-results-generic.bin — resolved by retrying (--no-daemon did not eliminate it, since the collision is on the shared build/ output dir, not the daemon); the underlying test code itself passed on every attempt"

patterns-established:
  - "Tier-3 verification pyramid closed: compile-and-execute-and-assert-real-value, not merely 'it parses' (PITFALLS.md Pitfall 10)"

requirements-completed: [INFRA-03]

# Metrics
duration: 20min
completed: 2026-08-01
---

# Phase 1 Plan 4: Real-Compiler Round Trip (Tier 3) Summary

**A real Scala 3 compiler compiles a hand-written consumer against emitted TASTY, executes it, and asserts the literal
return value `kettle:43|A7` — plus two negative cases (type error, lost sealedness under `-Werror`) proving the harness
rejects bad output, verified on both Scala 3.3.8 and 3.8.4.**

## Performance

- **Duration:** ~20 min
- **Tasks:** 2
- **Files modified:** 3 (1 modified, 2 created)

## Accomplishments

- `ScalaOracle.compile` extended with a `options: List<String>` parameter (appended after existing `-d`/`-classpath`/
  `-color:never` args) with zero changes to existing call sites
- `ConsumerFixtures` object: three hand-written Scala 3 consumer sources — happy path (copy + companion value +
  exhaustive sealed match), non-exhaustive match, and a type error against the emitted `Placeholder` API
- `RealCompilerRoundTripTest`: compiles the placeholder fixture once in `@BeforeAll`, then (1) compiles+executes the
  happy-path consumer and asserts the exact runtime string, (2) runs a differential `-Werror` test (exhaustive compiles
  clean, non-exhaustive rejected), (3) asserts the type-error consumer is rejected with `errorCount >= 1`
- Confirmed green on both the LTS-floor (3.3.8) and latest (3.8.4) Scala 3 compiler legs — 3/3 tests passing on each

## Task Commits

Each task was committed atomically:

1. **Task 1: Add scalac options support and the Scala 3 consumer fixtures** - `dc0534e` (feat)
2. **Task 2: Write the INFRA-03 compile-and-execute round trip test** - `b8a012e` (test)

**Plan metadata:** (this commit) `docs(01-04): complete real-compiler round trip plan`

## Files Created/Modified

- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt` - `compile()` gains
  `options: List<String> = emptyList()`, appended last in `args` so callers can inject `-Werror` etc.
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerFixtures.kt` - `CONSUMER_SOURCE` (happy path),
  `NON_EXHAUSTIVE_SOURCE`, `TYPE_ERROR_SOURCE`, plus `EXPECTED_RESULT = "kettle:43|A7"` derived by hand from
  `ScalaFixtures.PLACEHOLDER_SOURCE`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/RealCompilerRoundTripTest.kt` - compile-and-execute round trip plus
  the two negative cases, `@BeforeAll` compiles the placeholder fixture once and reuses it as `extraClasspath` across
  all three `@Test` methods

## Decisions Made

- `-Werror` verified working directly on both compiler versions during Task 2 execution (matches the planning-time
  verification of `WarningSettings.class`); no fallback to `-Xfatal-warnings` was needed.
- Concurrent execution of plan 01-03 in the same module intermittently caused Gradle's shared
  `build/test-results/test/binary/in-progress-results-generic.bin` to race between two simultaneous
  `:kettle-testkit:test` invocations (both wave-3 plans target the same module). This is an execution-environment
  artifact of parallel `execute-phase` orchestration, not a defect in the code under test — every retry showed the
  actual `RealCompilerRoundTripTest` cases passing (3/3) before the Gradle test-report writer collided. Resolved by
  retrying the isolated `--tests "*RealCompilerRoundTripTest*"` invocation until a clean, non-colliding run completed
  successfully on each Scala version leg.

## Deviations from Plan

None - plan executed exactly as written. `ScalaOracle.compile` signature change, `ConsumerFixtures` content, and
`RealCompilerRoundTripTest` content all match the plan's literal code blocks; all acceptance-criteria greps and test
invocations passed.

## Issues Encountered

- Concurrent Gradle test-task execution with plan 01-03 (same `:kettle-testkit` module, both wave 3) caused transient
  `NoSuchFileException` on the shared `test-results/test/binary` output when both plans ran `:kettle-testkit:test` at
  the same moment. Not a code defect — resolved by retrying the filtered test invocation; the underlying
  `RealCompilerRoundTripTest` cases passed 3/3 on every attempt, on both Scala 3.3.8 and 3.8.4. Given this is a Gradle
  build-output collision rather than a bug in either plan's code, no fix was applied to source; it is expected to
  resolve once 01-03 and 01-04 are no longer running `:kettle-testkit:test` simultaneously.
- The full-module `./gradlew :kettle-testkit:test` (unscoped) currently fails because `TastyQueryReadBackTest` (owned by
  concurrently-executing plan 01-03) is mid-flight and not yet complete on disk — this is expected and out of 01-04's
  scope; verification for this plan was done via `--tests "*RealCompilerRoundTripTest*"` and
  `--tests "*ScalaOracleSmokeTest*"` filters, both fully green.

## Next Phase Readiness

- INFRA-03 is closed: the tier-3 verification shape (compile against `extraClasspath`, execute via `invokeObjectMethod`,
  assert the real value) is proven and reusable verbatim once Phase 2 emits real TASTY in place of
  `ScalaFixtures.placeholderSources()`.
- Blocker: once plan 01-03 finishes and the full `:kettle-testkit:test` suite is run together, confirm no interaction
  between `TastyInspector`/`TastyQueryReadBackTest` (01-03) and `ConsumerFixtures`/`RealCompilerRoundTripTest` (01-04) —
  both compile against the same `ScalaFixtures` placeholder, but into separate temp directories, so no shared-state risk
  is expected.

---
*Phase: 01-foundation-test-harness*
*Completed: 2026-08-01*

## Self-Check: PASSED

All created/modified files verified present on disk; both task commits (`dc0534e`, `b8a012e`) verified present in git
history.
