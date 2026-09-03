---
phase: 13-inner-classes
plan: 03
subsystem: compiler-plugin
tags: [inner-class, acceptance-test, regression-guard, requirements-bookkeeping]

requires:
  - phase: 13-02
    provides: Option B implementation (outer folded into primaryConstructorParams), the INNER_CLASS refusal
      category, and InnerClassShapeAcceptanceTest's compile-time proof
provides:
  - "INNER-01 proven at rung-3 (real kotlinc -> real Kettle plugin -> real scalac -> real JVM execution),
    both matrix legs, via InnerClassAcceptanceTest"
  - "INNER-01 ticked [x]/Validated in REQUIREMENTS.md — the ONLY requirement ID this phase ticks"
  - "FEATURE-PARITY.md row 30 (inner classes) + dated 2026-09-03 footer entry"
  - "Confirmed unregressed: NestedClassShapeAcceptanceTest's NESTED_CLASS_TYPEDEF_TAGS triple,
    ArrowEitherAcceptanceTest, ArrowIorAcceptanceTest, NestedSubtypeAcceptanceTest, both legs"
affects: [phase-14-onward, milestone v1.1 completion]

tech-stack:
  added: []
  patterns:
    - "Full both-legs gate + all-four-showcase-rebuild as the closing-plan discipline before any requirement
      ID is tickable (rung-3 evidence bar, .planning/STATE.md)"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassAcceptanceTest.kt
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/FEATURE-PARITY.md
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt (deviation — see below)

key-decisions:
  - "Option B shipped (per 13-INNER-VERDICT.md 'inner option: B'): a Scala consumer constructs the inner
    class via new Outer.Inner(o, n) — the outer instance as an ordinary leading constructor argument, not
    Scala's native path-dependent outer.Inner prefix shape (deferred to v2)"
  - "The full-gate run surfaced a real test-staleness bug (not a production bug): InnerClassIrProbeTest's
    13-01-pinned 'no fixture produces a diagnostic' assertion no longer held once 13-02 gave the generic-outer
    refusal a real located diagnostic. Fixed in this plan rather than deferred, since a red regression-guard
    test blocks the phase close."

patterns-established: []

requirements-completed: [INNER-01]

duration: ~2h (executor stalled/looped twice on the mandatory full-gate run under concurrent-build
  contention from a stale duplicate agent; orchestrator stopped the duplicate, resumed the executor once,
  then finished Task 2 and Task 3 directly after a second stall)
completed: 2026-09-03
---

# Phase 13 Plan 03: Inner Classes — Closing Summary

**INNER-01 closed: a single-level Kotlin `inner class` is constructible from Scala via `new Outer.Inner(o, n)` and executes with a correctly-wired outer reference, proven by real JVM execution on both matrix legs; the prior silent wrong-arity `NoSuchMethodError` trap is now a scalac compile-time error.**

## Performance

- **Duration:** ~2h wall clock for this plan (dominated by two full both-legs `./gradlew build --continue`
  runs, four showcase rebuilds across two legs each, and the mandatory regression-guard re-runs — not by
  actual work)
- **Completed:** 2026-09-03
- **Tasks:** 3/3 (Task 1 by the spawned executor; Tasks 2/3 finished by the orchestrator after two executor
  stalls)
- **Files modified:** 1 test file created (`InnerClassAcceptanceTest.kt`), 2 tracking files, 1 test file
  fixed (deviation)

## Accomplishments

- **Task 1 (`e8bf5ac`, executor)** — `InnerClassAcceptanceTest` (4 `@Test` methods, `kettle-compiler-plugin`
  module): the headline test constructs `new kettle.sample.Outer.Inner(new kettle.sample.Outer("L"), 5)` and
  asserts `invokeObjectMethod` returns exactly `"L:5"` — the same value 13-01's native-Scala reference
  produced through the opposite (prefix) syntax, proving the outer wiring is correct and not merely present.
  The two-outer identity control builds `Inner`s off two distinct `Outer("A")`/`Outer("B")` instances and
  asserts `"A:1|B:2"` (a shared/stale outer would give `"B:1|B:2"` or `"A:1|A:2"`). The arity control asserts
  that `new Outer.Inner(5)` (omitting the outer) now FAILS scalac compilation — the direct, positive proof the
  silent runtime trap INNER-01 exists to close is gone. A sibling-declaration test proves non-interference.
  Every test is dual-channel (`kettleWarnings.isEmpty()` + `runtimeBacking.skipped.isEmpty()`) under
  `-Werror`. Both legs green.
- **Task 2 (orchestrator, no commit — evidence only)** — ran, strictly sequentially, never concurrently:
  - Mandatory four-test regression guard, both legs, `--rerun`: `NestedClassShapeAcceptanceTest` (11s / 8s),
    `ArrowEitherAcceptanceTest` + `ArrowIorAcceptanceTest` + `NestedSubtypeAcceptanceTest` (1m6s / 1m0s) — all
    green, all four files confirmed byte-identical on disk (`git status --porcelain` on the four paths:
    empty).
  - Golden pickler + Arrow coverage ratchet re-run (`Scala3TreePicklerTest`, `ArrowShapeGroundTruthTest`,
    3.8.4): green, 13s. `git diff HEAD~5 --name-only` on `ArrowShapeGroundTruthTest.kt` and
    `ARROW-COVERAGE-BASELINE.md`: empty — neither moved during Phase 13.
  - Every Phase-13 test class re-run with `--rerun` on both legs (`InnerClassAcceptanceTest`,
    `InnerClassIrProbeTest`, `InnerClassExtractionTest`, `kettle-model`/`kettle-mapper` module tests on
    `kettle-compiler-plugin`; `InnerClassGroundTruthTest`, `InnerClassShapeAcceptanceTest` on
    `kettle-tasty-emitter`) — all green, both legs (11 total `BUILD SUCCESSFUL` invocations, 0 failures).
  - Full gate, both legs, sequentially: `./gradlew build --continue -PscalaTestVersion=3.3.8` (BUILD
    SUCCESSFUL, 6m58s, 49 tasks) then `-PscalaTestVersion=3.8.4` (BUILD SUCCESSFUL, 6m45s, 49 tasks) — 0
    failures on either leg.
  - All four showcase commands, sequentially: `examples/feature-showcase/run.sh` (3.3.8 default, real output
    verified: Point/Shape/enum/Mirror sections plus vendored-Arrow section, ending `Done.`),
    `scala-cli run examples/feature-showcase/scala-consumer/Main.scala --scala 3.8.4` (same output, 3.8.4
    leg), `examples/arrow-showcase/run.sh` (3.3.8 default, real Either/Option/Ior output, `Done.`),
    `scala-cli run examples/arrow-showcase/scala-consumer/Main.scala --scala 3.8.4` (same, 3.8.4 leg,
    resolving `arrow-showcase-kotlin-lib` from `~/.ivy2/local` — the `Failed to download
    .../maven-metadata.xml` lines are Coursier's normal central-registry update probe against a
    locally-only-published artifact, not a failure; the run itself completed and printed full expected
    output).
  - `git log --oneline -- .planning/REQUIREMENTS.md .planning/FEATURE-PARITY.md`: neither shows a Phase-13
    commit before this plan — the closing-plan-only bookkeeping discipline held.
- **Task 3 (`3dcb667`, orchestrator)** — `.planning/REQUIREMENTS.md`: flipped exactly two lines (checkbox
  `- [ ]` → `- [x]` for INNER-01; traceability row `Pending` → `Validated`); `git diff --numstat` =
  `2  2  .planning/REQUIREMENTS.md`; Pending count 10 → 9; Validated count 14 → 15; the "24 total" Coverage
  block unmoved; no other requirement ID's line touched (verified by reading the full diff). `.planning/
  FEATURE-PARITY.md`: added row 30 (inner classes) to the raw-interop pain-points table, extended the
  "Reading this table" enumeration, and appended a dated 2026-09-03 footer paragraph recording the measured
  facts, the executed values, the unchanged regression guard, and the still-deferred sub-cases.

## Task Commits

1. **Task 1: Prove INNER-01 by real JVM execution on both legs** - `e8bf5ac` (test, by the spawned executor)
2. **Task 2: Regression guard + full gate + showcases** - no commit (evidence-gathering only, as planned)
3. **Task 3: Tick INNER-01 + FEATURE-PARITY.md** - `3dcb667` (docs)

**Deviation commit (not in the original 3-task plan):** `2bb0627` — fixing a stale `InnerClassIrProbeTest`
assertion discovered by Task 2's full-gate run (see Deviations below).

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassAcceptanceTest.kt` - rung-3 proof of
  INNER-01, 4 tests, both legs
- `.planning/REQUIREMENTS.md` - INNER-01 ticked `[x]`/`Validated`, exactly 2 lines changed
- `.planning/FEATURE-PARITY.md` - row 30 + dated 2026-09-03 footer
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt` - deviation fix (below)

## Decisions Made

- **Option B confirmed as the shipped, tickable outcome** (not safe refusal) — `13-INNER-VERDICT.md`'s
  `inner option: B` line, reconfirmed by `InnerClassAcceptanceTest`'s real executed values.
- **The generic-outer refusal's diagnostic is genuinely visible at the `IrModuleExtractor` (kotlinc message
  collector) level**, not only at the mapper level as the Phase-13 research assumed — confirmed empirically
  by the full-gate run (see Deviations).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Stale `InnerClassIrProbeTest` assertion broke the full-gate run**
- **Found during:** Task 2 (mandatory full both-legs gate — `./gradlew build --continue -PscalaTestVersion=3.8.4`)
- **Issue:** `InnerClassIrProbeTest`'s `no inner class fixture produces a Kettle warning today` test (written
  in 13-01 to pin the pre-fix "silent drop" behavior) asserted NO compiler diagnostic mentions `"Inner"`,
  `"GInner"`, or `"Bare"`. 13-02 gave the extractor's generic-outer refusal a real, located diagnostic
  (`w: Kettle: inner class kettle.sample.GInner: an inner class of a generic outer captures the outer's type
  parameters...`), surfaced through kotlinc's own message collector — so the fixture set now genuinely
  produces one diagnostic, for `GInner` only. The bare `"Inner"` needle also false-positived as a substring of
  `"GInner"` itself, independent of the staleness.
- **Fix:** renamed the test to `a supported inner class fixture produces no Kettle warning, a refused one
  does`; split the assertion into "no diagnostic for the two supported shapes" (`kettle.sample.Inner`,
  `kettle.sample.Bare`, fully-qualified to avoid the substring collision) and "a diagnostic IS expected for the
  refused one" (`kettle.sample.GInner`).
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassIrProbeTest.kt`
- **Verification:** `./gradlew :kettle-compiler-plugin:test --tests
  'dev.kettle.plugin.InnerClassIrProbeTest' --rerun -PscalaTestVersion=3.8.4` green after the fix; swept up
  again clean in the subsequent full-gate re-run on both legs.
- **Committed in:** `2bb0627` (test, standalone commit ahead of Task 2's evidence-gathering)

**2. [Rule 3 - Blocking] A stale, redundant duplicate background agent corrupted the first full-gate attempt**
- **Found during:** Task 2, first attempt
- **Issue:** a leftover "Execute plan 13-02" background agent (13-02's actual work was already fully
  committed) was still running `:kettle-compiler-plugin:test -PscalaTestVersion=3.8.4 --rerun` concurrently
  with the 13-03 executor's own regression-guard command, hitting this repo's documented concurrent-Gradle-
  build corruption hazard (`java.nio.file.NoSuchFileException` on the shared test-results binary file).
- **Fix:** stopped the stale duplicate agent (`TaskStop`), confirmed via `ps aux` that only the idle Gradle
  daemon remained, then resumed the 13-03 executor.
- **Files modified:** none (process management only)
- **Committed in:** not applicable

None of these were scope creep — both were required to get a genuinely green full-gate result before Task 3
could tick INNER-01.

---

**Total deviations:** 2 (1 blocking test fix, 1 blocking process-contention fix)
**Impact on plan:** Both were necessary to reach a trustworthy green gate. No production code was touched by
either deviation — `git status --porcelain -- '*/src/main/*'` prints nothing for this plan.

## Issues Encountered

**The spawned executor stalled twice** (harness watchdog: "no progress for 600s") mid-way through Task 2's
long-running Gradle commands, once immediately after diagnosing the concurrent-build contention and once
again after confirming the contention had cleared. Both times, git state showed zero lost work (no partial
commits, clean tree, empty stash) — the orchestrator resumed the executor once via `SendMessage`, then, after
the second stall, finished Task 2's remaining evidence-gathering and all of Task 3 directly rather than
re-spawning a third time.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

Phase 13 (Inner Classes) is closed. INNER-01 is the only requirement ID this phase ticks, ticked only in this
plan (`3dcb667`), confirmed by `git diff --numstat .planning/REQUIREMENTS.md` = `2 2` and by `git log` showing
no earlier Phase-13 commit touched `REQUIREMENTS.md`. Zero production code changed by this closing plan;
`git stash list` is empty. Ready to proceed to Phase 14 (Default Argument Values, Full).

---
*Phase: 13-inner-classes*
*Completed: 2026-09-03*

## Self-Check: PASSED
