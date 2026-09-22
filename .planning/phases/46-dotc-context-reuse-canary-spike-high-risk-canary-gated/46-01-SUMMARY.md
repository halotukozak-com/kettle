---
phase: 46-dotc-context-reuse-canary-spike-high-risk-canary-gated
plan: 01
subsystem: testing
tags: [dotc, scala3, junit5, reflection, classloader, test-infrastructure, spike]

# Dependency graph
requires:
  - phase: 45-test-suite-speed
    provides: "the @TestInstance(PER_CLASS) + AutoCloseable + @AfterAll lifecycle shape, and the measured
      baselines this spike's speed question is judged against"
provides:
  - "ContextReuseOracle: a second, self-contained dotc driver that compiles real Scala 3 through
     Driver.process(String[], Contexts$Context) over either a per-compile or a shared Contexts$ContextBase"
  - "ContextReuseCanaryTest: a @TestInstance(PER_CLASS) class holding a two-strategy smoke test plus both
     leakage canaries, each canary's whole sequence inside one @Test"
  - "kettle.spike.contextReuse.{mode,bench,out} forwarded from -PkettleContextReuseMode /
     -PkettleContextReuseBench, defaulting to the isolated/no-bench arm"
affects: [46-02, 46-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Spike mechanisms live in their own test package with their own URLClassLoader, so they cannot
       contaminate the shared ScalaOracle or any existing test"
    - "A shared, never-closed companion-object URLClassLoader per worker JVM; close() releases only
       per-instance compiler state"
    - "Canary tests run an always-isolated control arm first, then the arm under test, in one @Test method"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/ContextReuseOracle.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/ContextReuseCanaryTest.kt
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "The reuse unit is the ContextBase, not the Context: Driver.setup does rootCtx.fresh regardless, so the
     class names and documents ContextBase throughout"
  - "Both arms run one code path and differ only in which ContextBase reaches dotc, so the comparison is honest"
  - "The Driver is shared in REUSE and fresh in ISOLATED, matching the ContextBase it is paired with"
  - "Assertions check dotc's own diagnostic text (Not found: c1lib, Found: (Int, String) / Required: Int),
     never just the success boolean"

patterns-established:
  - "Spike isolation: new package + own classloader + zero edits to the shared oracle"
  - "Canary shape: control arm first, mode-under-test second, disjoint package prefix per canary"

requirements-completed: []  # SPEED-06 spans the whole phase; plan 46-03 owns the bookkeeping.

# Metrics
duration: 35min
completed: 2026-09-22
---

# Phase 46 Plan 01: dotc Context-Reuse Mechanism and Canaries Summary

**A real dotc `ContextBase`-reuse path driving `Driver.process(String[], Contexts$Context)` on its own
classloader, plus two leakage canaries that are green under per-compile isolation and demonstrably red under
reuse — with `ScalaOracle.kt` byte-unchanged.**

## Performance

- **Duration:** ~35 min
- **Tasks:** 3
- **Files modified:** 3 (2 created, 1 modified)

## Accomplishments

- `ContextReuseOracle` compiles real Scala 3 through the 2-arg `Driver.process` seam over a `ContextBase` it
  either creates per compile (`ISOLATED`) or holds for its lifetime (`REUSE`). The reflective recipe from
  research worked unmodified — the `process(String[], Contexts$Context)` overload resolved first try.
- The dotc classes are loaded once per worker JVM: the `URLClassLoader` is a private `companion object`
  `by lazy` shared by every instance and never closed, so the roughly five-second second load is paid once
  rather than per oracle. `close()` drops only this instance's `ContextBase`/`Driver` references.
- Canary 1 (cross-package leakage) and Canary 2 (classpath shadowing) each keep their whole sequence in one
  `@Test`, each runs an always-isolated control arm first, and each owns a disjoint package prefix
  (`c1*`, `c2*`; the smoke test owns `c0*`).
- The committed default arm is isolation, so the suite stays green with no flags.

## Task Commits

1. **Task 1: Context-reuse mechanism + mode switch + two-strategy smoke test** — `e0704009` (test)
2. **Task 2: Canary 1, unrelated later compile must not resolve a leaked symbol** — `a8761fc6` (test)
3. **Task 3: Canary 2, stale source symbol must not shadow the classpath artifact** — `520ce1b7` (test)

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/ContextReuseOracle.kt` — the `AutoCloseable`
  two-strategy dotc driver wrapper, with its own shared classloader.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/ContextReuseCanaryTest.kt` — the
  `@TestInstance(PER_CLASS)` class: mode parse (loud on an unknown value), smoke test, Canary 1, Canary 2.
- `kettle-testkit/build.gradle.kts` — three forwarded spike system properties, added directly after
  `useJUnitPlatform()`; nothing else in the file changed.

## Verification Evidence

Default (no flags), rerun after the final commit with the JUnit XML deleted first:

```
<testsuite name="dev.kettle.testkit.spike.ContextReuseCanaryTest" tests="3" skipped="0" failures="0" errors="0"
```

Scope proofs since the phase base `82b72a2b`:

- `git log 82b72a2b..HEAD -- .../ScalaOracle.kt` — empty
- `git log 82b72a2b..HEAD --name-only -- 'kettle-*/src/main'` — empty
- `grep -rl ContextReuseOracle kettle-testkit/src` — exactly the two new spike files
- the only `*Test.kt` touched since the base is `spike/ContextReuseCanaryTest.kt`

Mechanism sanity check (`-PkettleContextReuseMode=reuse`, run locally, NOT captured as evidence — plan 46-02
owns the recorded red runs): the smoke test stayed green while both canaries went red, with the control arms
green in both, and Canary 2 failed with dotc's own

```
|                                            Found:    (Int, String)
|                                            Required: Int
```

confirming the reuse path really shares the symbol table and that both canaries are load-bearing rather than
decorative.

## Decisions Made

- `reporterClass` is used for the `hasErrors`/`errorCount` lookups rather than `usedReporter.javaClass`, since
  the handle is cached anyway and the methods are declared on `Reporter`.
- The smoke test builds its own local oracles in both strategies rather than using the class-scoped one, so it
  is green in either class mode and cannot seed the class-scoped `ContextBase` with `c0*` symbols.
- Canary 1's two arms share one private helper parameterised by oracle, root directory, and message label —
  identical assertions for both arms, with the arm named in every failure message.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

- Task 2's automated verify initially failed on `test -z "$(grep -n 'Werror' "$C")"`: the class KDoc explained
  *why* a fatal-warnings flag must not be used and therefore contained the literal token the check forbids.
  Reworded to "No fatal-warnings compiler flag may appear anywhere in this class" and amended into the same
  commit; the verify then passed. Worth knowing for 46-02/46-03 — the ban is on the token, not just the option.

## Next Phase Readiness

- The mechanism and both canaries exist and are exercised, so plan 46-02 can capture the red runs and the
  order-balanced timings without writing any new compiler plumbing.
- `kettle.spike.contextReuse.bench` and `.out` are forwarded but not yet read by any test — 46-02 owns the
  benchmark method that consumes them.
- Untouched by design, for 46-03: `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`.
- Only the 3.9.0 default leg has been run here; the 3.3.8 LTS leg remains an open question from research.

## Self-Check: PASSED

All three claimed files exist on disk and all three task commits (`e0704009`, `a8761fc6`, `520ce1b7`) are
present in `git log`.

---
*Phase: 46-dotc-context-reuse-canary-spike-high-risk-canary-gated*
*Completed: 2026-09-22*
