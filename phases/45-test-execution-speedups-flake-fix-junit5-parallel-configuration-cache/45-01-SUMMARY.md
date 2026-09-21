---
phase: 45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache
plan: 01
subsystem: testing
tags: [junit5, test-lifecycle, flake-fix, dotc, classloader, tasty]

# Dependency graph
requires:
  - phase: 40
    provides: "The original flake characterization (combined `:kettle-tasty-emitter:test :kettle-testkit:test`
      invocation) and the `DerivedTastyLoadSweep` lazy-singleton-reader hypothesis"
  - phase: 40.1
    provides: "The refinement that the flake also fires in a standalone `:kettle-testkit:test`, plus the
      suggested follow-up this plan implemented (scope the reader per test class)"
provides:
  - "`DerivedTastyLoadSweep` as a per-test-class, `AutoCloseable` instance instead of a JVM-wide `object` —
    dotc's reflective `URLClassLoader` and the compiler state behind it no longer leak between test classes"
  - "A real N=5 repeat-execution measurement of ROADMAP Phase 45 SC1's exact invocation: 5/5 GREEN"
  - "evidence/45-01-flake-repeat.txt: per-run outcomes, JUnit-XML-grounded failure scan, machine-readable
    counts, working-tree hygiene record, Verdict PASS"
affects: [45-02, 45-03, 45-04]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "`@TestInstance(Lifecycle.PER_CLASS)` + a plain instance field + `@AfterAll` on a non-static member as
      the JUnit5-native way to scope an expensive, state-accumulating harness to ONE test class — chosen
      over Gradle `forkEvery`, which would have bought the same isolation at the cost of a JVM start per
      test class in the project's slowest test module"
    - "Reading pass/fail from `build/test-results/test/*.xml` rather than console grep when counting flakes"
    - "Capturing a loop's Gradle exit code explicitly (`RC=$?` on the command, not through a `tee` pipeline)
      so a per-run GREEN/RED tally cannot be corrupted by pipeline exit-status semantics"

key-files:
  created:
    - .planning/phases/45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache/evidence/45-01-flake-repeat.txt
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyLoadSweep.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/TargetNameSpikeTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt

key-decisions:
  - "Fixed the flake at its root cause (one JVM-lifetime dotc classloader shared by every test class) rather
    than working around it with `forkEvery`, retries, or an `@Disabled` — the plan's own explicit
    instruction, and the mechanism the Phase 40.1 deferred-items entry itself suggested"
  - "Verdict written from the measurement, not the hope: the transcript's PASS rests on 5/5 real green runs,
    and its closing section still discloses the honest scope limit (one machine, default Scala leg only)"
  - "No `build.gradle.kts` / `gradle.properties` touched anywhere in the plan (git-verified across both
    commits), keeping the build configuration free for plans 45-02 and 45-03"
  - "REQUIREMENTS.md / ROADMAP.md / STATE.md deliberately left untouched — SPEED-03 stays `[ ]`/Pending
    here; plan 45-04 (CLOSING) owns all phase bookkeeping"

requirements-completed: []

# Metrics
duration: 5 runs / 14m 26s of measured Gradle wall-clock (Task 2 loop)
completed: 2026-09-21
---

# Phase 45 Plan 01: DerivedTastyLoadSweep Flake Fix & N=5 Repeat-Execution Proof Summary

**Converted `DerivedTastyLoadSweep` from a JVM-wide `object` whose lazily-built dotc `URLClassLoader`
accumulated compiler state across every test class in a Gradle worker JVM into a per-test-class
`AutoCloseable` instance closed in `@AfterAll`, then proved the fix with five consecutive real
`--rerun-tasks` runs of `:kettle-tasty-emitter:test :kettle-testkit:test` — 5/5 GREEN, zero
`TargetNameSpikeTest` failures.**

## Performance

- **Measured Gradle wall-clock (Task 2 loop):** 14m 26s — 2026-09-21T16:28:35Z to 2026-09-21T16:43:01Z
  (per-run: 2m54s, 2m44s, 3m7s, 2m55s, 2m38s; every run `--rerun-tasks`, `59 actionable tasks: 59 executed`)
- **Tasks:** 2
- **Files modified:** 4 (1 created, 3 modified)

## Accomplishments

- Removed the flake's root cause: `internal object DerivedTastyLoadSweep` is now
  `internal class DerivedTastyLoadSweep : AutoCloseable`, with `override fun close()` closing the dotc
  `URLClassLoader` the instance owns. Two test classes that both use the harness now get two different
  classloaders, and neither can observe dotc global state the other produced. The `by lazy` fields stayed —
  they are now per-instance, so a test class that never touches the harness constructs nothing.
- Fixed a real secondary resource leak in the same file: the `URLClassLoader` was previously never closed.
- Switched `TargetNameSpikeTest` and `Http4kConsumerProofTest` to `@TestInstance(Lifecycle.PER_CLASS)`, each
  owning exactly one `DerivedTastyLoadSweep()` closed in an `@AfterAll`; zero occurrences of the old
  `DerivedTastyLoadSweep.` static-call spelling remain in either class.
- Ran the real N=5 loop and recorded every run: 5/5 GREEN, the specific previously-flaky test
  (`TargetNameSpikeTest > the TASTY shape of a targetName annotation on a DEFDEF is captured verbatim`)
  executing and passing in all five, and `TEST-...TargetNameSpikeTest.xml` reading
  `tests="2" skipped="0" failures="0" errors="0"`.
- Grounded the "no failures" claim in the JUnit XML, not console output: a `<failure`/`<error` scan of
  `kettle-testkit` and `kettle-tasty-emitter` test-results XML after each run returned no matching file, all
  five times.
- Kept the build configuration frozen: `git diff --name-only 52d5dc81~1 HEAD -- '*.gradle.kts'
  'gradle.properties'` is empty.

## Task Commits

1. **Task 1: Scope DerivedTastyLoadSweep per test class instead of per JVM** - `52d5dc81` (fix)
2. **Task 2: Prove SC1 with a real N=5 repeat-execution loop and commit the transcript** - `7e9947a5` (test)

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyLoadSweep.kt` - `object` -> `class
  ... : AutoCloseable` with `close()`; all members (`brokenMarkers`, `Reader`, `reader`, `readerDescription`,
  `readTasty`, `sweep`, `resolveReader`, `invokeCapturing`) otherwise unchanged
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/TargetNameSpikeTest.kt` - `PER_CLASS` lifecycle,
  one `tastySweep` instance field, `@AfterAll` close, both call sites rewritten
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` - same treatment,
  three call sites rewritten
- `.planning/phases/45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache/evidence/45-01-flake-repeat.txt` -
  SC1 quoted verbatim, cited BEFORE characterization (Phase 40 / 40.1 deferred-items, 41-05 both legs,
  Phase 44's gate evidence), the exact loop invocation, a five-row per-run outcome table with real UTC
  timestamps, `## Failures: None.`, the four machine-readable lines, working-tree hygiene, `Verdict: PASS`

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Untracked regenerated historical evidence had to be REMOVED, not `git checkout`-ed**

- **Found during:** Task 2 (working-tree hygiene, every run)
- **Issue:** The plan's cleanup recipe (`git checkout -- .planning/phases/ .planning/milestones/`) only
  reverts TRACKED files. The four phase directories the test run regenerates (38, 39, 40, 40.1) were archived
  to `.planning/milestones/v1.5-phases/` by commit `983b5793`, while `kettle-testkit`'s injected
  `kettle.*Evidence.dir` system properties still point at the old `.planning/phases/...` paths — so each run
  recreates them as UNTRACKED directories that `git checkout` cannot touch, and the task's own
  `test -z "$(git status --porcelain)"` clause could never pass without removing them.
- **Fix:** Verified by `diff -rq` against the archived tracked copies that the regenerated trees contain only
  evidence `.txt` files (no planning document, nothing unique to the regenerated copy), then removed the four
  directories after the final run. Recorded in the transcript's `## Working-tree hygiene` section.
- **Files modified:** none (untracked build byproducts only)
- **Commit:** n/a (nothing regenerated was committed)

**2. [Rule 3 - Blocking] Per-run exit code captured directly instead of through the `tee` pipeline**

- **Found during:** Task 2 Step 1
- **Issue:** The plan's own note flagged that `if ./gradlew ... | tee ...; then` branches on the pipeline's
  last command under default (`pipefail`-off) semantics, which would have counted a RED run as GREEN.
- **Fix:** Ran Gradle with output redirected to a per-run log, captured `RC=$?` from Gradle itself, and
  `tee`-ed the log into the aggregate transcript afterwards — the plan's own "capture the exit code
  explicitly rather than trusting the pipeline" fallback.
- **Files modified:** loop script only (scratchpad, not committed)
- **Commit:** n/a

### Process notes

- The loop was run as a single detached background job with per-run state persisted to disk, after a prior
  execution attempt of this same task was cut off by an agent-runtime watchdog partway through the loop. No
  partial results from that attempt were reused: the N=5 loop was re-run from scratch, all five runs in one
  uninterrupted session.
- Two verbatim quotes in the transcript were corrected after the first commit (ROADMAP SC1 and the Phase 44
  gate quote had had their em dashes normalized to `--`); the commit was amended so the quotes are
  byte-identical to their sources. Verified programmatically, not by eye.

## Authentication Gates

None.

## Verification

The plan's Task 2 `<automated>` verification was run verbatim and printed `TASK2-VERIFY: PASS`. It checks:
evidence file exists; `FLAKE-REPEAT-N: 5`; the three other machine-readable lines match their patterns; the
`## Success criterion` / `## Per-run outcomes` / `## Failures` / `## Verdict:` headings exist; a Node
consistency check that the verdict is PASS if and only if GREEN-RUNS is 5; that
`git diff --name-only HEAD~1 HEAD -- .planning/REQUIREMENTS.md .planning/ROADMAP.md .planning/STATE.md` is
empty; and that `git status --porcelain` is empty.

Plan-level verification:

- `internal class DerivedTastyLoadSweep : AutoCloseable` at `DerivedTastyLoadSweep.kt:41`, `override fun
  close()` at line 170; zero `internal object DerivedTastyLoadSweep`
- `git diff --name-only 52d5dc81~1 HEAD -- '*.gradle.kts' 'gradle.properties'` -> empty
- `git diff --name-only 52d5dc81~1 HEAD` -> exactly the four files this plan owns
- `git status --porcelain` -> empty

## Self-Check: PASSED

All three files this summary claims (`evidence/45-01-flake-repeat.txt`, `45-01-SUMMARY.md`,
`DerivedTastyLoadSweep.kt`) exist on disk, and all three commit hashes (`52d5dc81`, `7e9947a5`, `3648c75a`)
resolve in `git log`. `git diff --name-only 52d5dc81~1 HEAD` over `.planning/REQUIREMENTS.md`,
`.planning/ROADMAP.md`, `.planning/STATE.md` is empty.

## Notes for the phase's closing plan (45-04)

- SPEED-03 is deliberately still `[ ]`/Pending, and ROADMAP's Phase 45 row is untouched. The evidence for
  SC1 is `evidence/45-01-flake-repeat.txt` (`FLAKE-REPEAT-GREEN-RUNS: 5`, Verdict PASS).
- Honest scope limit worth carrying into the gate: the five runs were on one machine and on the default
  Scala leg only (`-PscalaTestVersion` at its `gradle.properties` default). The LTS 3.3.8 leg — on which
  this flake also fired historically (41-05) — is not exercised by this plan's invocation and is covered by
  the phase's own blanket gate.
- The Phase 40 and 40.1 `deferred-items.md` entries that tracked this flake can now be marked resolved by
  45-04 if it chooses; this plan did not edit archived milestone files.
