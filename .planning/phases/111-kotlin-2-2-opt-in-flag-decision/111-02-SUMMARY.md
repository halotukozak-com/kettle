---
phase: 111-kotlin-2-2-opt-in-flag-decision
plan: 02
subsystem: testing
tags: [kotlin, gradle, kctfork, compiler-plugin, version-matrix, opt-in, context-parameters]

requires:
  - phase: 111-kotlin-2-2-opt-in-flag-decision
    provides: "testKt22 Gradle task (111-01) and the real flag-off measurement (CTXFLAG=32, OTHER=36) this
      plan's decision and ledger are built from"
provides:
  - "The phase's one real decision -- thread -Xcontext-parameters on the 2.2.x line -- implemented as a
    per-line Gradle parameter, recorded at its own definition site and in kt22.txt's header"
  - "contextParametersFlagArgs(), the single shared reader six context-fixture helpers route through"
  - "An empirically populated kt22.txt (12 entries: 1 CONSTRUCT-ABSENT, 3 K1-BEHAVIOURAL, 8 OTHER covering
    33 testcases) and a green testKt22 (629 tests, 0 failures)"
  - "A disclosed, unfixed finding (deferred-items.md): the vendored Arrow fixture needs a second, separate
    compiler flag (-Xallow-holdsin-contract) this phase's decision does not cover"
affects: [111-03-phase-close, 112-kotlin-2-3-line]

tech-stack:
  added: []
  patterns:
    - "contextParametersNeedFlag: Boolean = false per-line Gradle parameter, mirroring
      embeddableCompilerOnlyAtTestRuntime's existing opt-in-by-line-only shape"
    - "A defaulted extraArgs: List<String> parameter on each context-fixture helper, defaulting to the
      shared contextParametersFlagArgs() reader except where a test deliberately overrides it to []"

key-files:
  created:
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/flag-threading-targeted.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/testKt22-flag-on-first-run.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/testKt22-final.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/testKt22-counts.txt
    - .planning/phases/111-kotlin-2-2-opt-in-flag-decision/deferred-items.md
  modified:
    - kettle-compiler-plugin/build.gradle.kts
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterIrProbeTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiConstructionAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendExtensionRuntimeRoundTripTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ResultValueClassRuntimeRoundTripTest.kt
    - kettle-compiler-plugin/kotlin-line-exclusions/kt22.txt

key-decisions:
  - "THREAD -Xcontext-parameters on the 2.2.x line rather than ledger-excluding its context-parameter tests,
    since the module already builds with other preview flags (-Xcollection-literals,
    -Xreturn-value-checker=full); recorded at registerKotlinLineTestTask's own definition and in kt22.txt's
    header, not inferred from which tests happen to be excluded"
  - "ContextParameterIrProbeTest's own no-flag test stays flag-free on every line by an explicit extraArgs
    override, so on 2.2.x it fails honestly (ledgered CONSTRUCT-ABSENT) instead of being silently skipped
    or made to pass vacuously"
  - "The 33 vendored-Arrow holdsIn-contract failures are ledgered OTHER, not fixed and not conflated with
    the CTXFLAG family -- they are gated by a separate, unthreaded -Xallow-holdsin-contract flag this plan's
    scope guard explicitly excludes"

requirements-completed: []

duration: ~75min
completed: 2026-11-04
---

# Phase 111 Plan 02: Kotlin 2.2.x -Xcontext-parameters Flag Decision Summary

**Threaded `-Xcontext-parameters` through a new per-line Gradle parameter and a single shared test-support
reader, recovering 31 of testKt22's 32 flag-gated failures, then populated `kt22.txt` from the real flag-on
run down to a green `testKt22` (629 tests, 0 failures).**

## Performance

- **Duration:** ~75 min
- **Completed:** 2026-11-04
- **Tasks:** 3
- **Files modified:** 14 (5 created, 9 modified)

## Accomplishments

- Added `contextParametersNeedFlag: Boolean = false` to `registerKotlinLineTestTask`, opted into only by the
  `line = "22"` call site, with the decision and its reasoning recorded as the function's own header comment
- Added `contextParametersFlagArgs()` to `KettleCompilation.kt` as the single reader of the
  `kettle.kctfork.contextParametersFlag` system property, and routed all six context-fixture helpers
  (`ContextParameterAcceptanceTest`, `ContextParameterIrProbeTest`, `IrModuleExtractorTest`'s six context
  cases, `SuspendAbiConstructionAcceptanceTest`, `SuspendExtensionRuntimeRoundTripTest`,
  `ResultValueClassRuntimeRoundTripTest`) through it
- Proved the mechanism additive-only with targeted runs: 31/32 first-run CTXFLAG failures now PASS on
  `testKt22` with the flag; the same six classes' results on the default `test` task are byte-identical to
  the pre-phase baseline (`default-six-class-diff: EMPTY`)
- Ran the full flag-on `testKt22` suite (666 tests, 37 failures), classified every failure from its own
  measured diagnostic, and populated `kt22.txt` (1 `CONSTRUCT-ABSENT`, 3 `K1-BEHAVIOURAL`, 8 `OTHER`
  entries covering 33 testcases)
- Re-ran `testKt22` fresh to `BUILD SUCCESSFUL`, 629 tests, 0 failures, 0 errors

## Task Commits

Each task was committed atomically:

1. **Task 1: Add the per-line flag parameter and shared reader** - `138678c5` (feat)
2. **Task 2: Route the six helpers, targeted proof runs** - `9a9e484c` (test)
3. **Task 3: Full flag-on run, populate kt22.txt, re-run to green** - `90e4bca9` (test)

No separate plan-metadata commit; `.planning/STATE.md`/`ROADMAP.md`/`REQUIREMENTS.md` are untouched by this
plan, per its own scope guard (confirmed: `git diff --stat 138678c5~1..90e4bca9 -- .planning/STATE.md
.planning/ROADMAP.md .planning/REQUIREMENTS.md` is empty).

## Files Created/Modified

- `kettle-compiler-plugin/build.gradle.kts` - `contextParametersNeedFlag` parameter, its decision comment,
  the conditional `systemProperty(...)` call, `contextParametersNeedFlag = true` on the `line = "22"` site
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt` -
  `contextParametersFlagArgs()`, the single reader of the property
- `ContextParameterAcceptanceTest.kt`, `SuspendAbiConstructionAcceptanceTest.kt`,
  `SuspendExtensionRuntimeRoundTripTest.kt`, `ResultValueClassRuntimeRoundTripTest.kt` - one `extraArgs =
  contextParametersFlagArgs()` each in their fixture helper(s)
- `IrModuleExtractorTest.kt` - `extract()` gained a defaulted `extraArgs` parameter; only its six
  `Context1`..`Context6` calls pass `contextParametersFlagArgs()`, every other call is untouched
- `ContextParameterIrProbeTest.kt` - `captureIrModule()` defaults to `contextParametersFlagArgs()`; its own
  no-flag test explicitly overrides with `extraArgs = []` and keeps a truthful one-line comment
- `kettle-compiler-plugin/kotlin-line-exclusions/kt22.txt` - decision header plus 12 measured entries
- `.planning/phases/111-kotlin-2-2-opt-in-flag-decision/evidence/*.txt` - four new evidence files
- `.planning/phases/111-kotlin-2-2-opt-in-flag-decision/deferred-items.md` - the Arrow holdsIn-contract
  finding, disclosed for a later plan/phase

## Decisions Made

See `key-decisions` in the frontmatter. In short: thread the flag (not exclude the tests), keep the no-flag
probe test honest on every line, and ledger the unrelated Arrow `holdsIn` gate as `OTHER` rather than
treating it as part of this phase's `-Xcontext-parameters` decision.

## Deviations from Plan

None - plan executed exactly as written. The one KDoc wording choice (dropping the literal property-name
string from `contextParametersFlagArgs()`'s own doc comment, to keep the acceptance grep's "exactly one
line" count true) was a phrasing adjustment to satisfy the plan's own stated acceptance criterion, not a
deviation from its intent.

## Disclosed Findings (informational, not fixed here)

`deferred-items.md` item 1: the vendored Arrow fixture (`arrow/arrow/core/Either.kt`) fails to compile on
`testKt22` with `'kotlin/contracts/ContractBuilder.holdsIn' is not part of the contracts DSL`, gated by a
separate, undocumented-by-111-RESEARCH.md compiler flag (`-Xallow-holdsin-contract`), unrelated to
`-Xcontext-parameters`. All 33 affected testcases (across `ArrowEitherAcceptanceTest`,
`ArrowExtensionFunctionAcceptanceTest`, `ArrowIorAcceptanceTest`, `ArrowModuleCompileSmokeTest`,
`ArrowOptionAcceptanceTest`, `ArrowSourceFixtureTest` (2 of 3 methods) and
`support.ArrowEmittedClasspathSmokeTest`) are ledgered `OTHER` in `kt22.txt` with the measured diagnostic.
This phase's scope guard explicitly forbids threading a second flag here; a later plan or phase (likely
112, which hits the same vendored Arrow source on its 2.3.x line) must make that separate decision.

## Issues Encountered

None.

## Next Phase Readiness

- `testKt22` is green (629 tests, 0 failures, 0 errors) with the flag threaded.
- `kt22.txt` is empirically populated, its header carries the decision and reasoning, and no entry claims
  context parameters are "stable ... from Kotlin 2.2" (`grep -ci 'stable[^|]*from Kotlin 2\.2'` = 0).
- `deferred-items.md` names the one open finding (Arrow `holdsIn`) for 111-03/a later phase to account for.
- Neither `KTMATRIX-03` nor any bookkeeping file (`STATE.md`/`ROADMAP.md`/`REQUIREMENTS.md`) was touched by
  this plan, per its own `<output>` instruction -- that is 111-03's job.

---
*Phase: 111-kotlin-2-2-opt-in-flag-decision*
*Completed: 2026-11-04*

## Self-Check: PASSED

All three cited commits (`138678c5`, `9a9e484c`, `90e4bca9`) resolve in `git cat-file -e`. All fourteen cited
key files exist on disk at HEAD. `head -1 evidence/testKt22-final.txt` confirms `TOTAL tests=629 failures=0
errors=0 skipped=0`. `grep -ci 'stable[^|]*from Kotlin 2\.2' kt22.txt` = 0. `git diff --stat
138678c5~1..90e4bca9 -- .planning/STATE.md .planning/ROADMAP.md .planning/REQUIREMENTS.md` is empty.
