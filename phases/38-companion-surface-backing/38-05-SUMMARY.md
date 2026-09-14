---
phase: 38-companion-surface-backing
plan: 05
subsystem: testkit
tags: [rung-3, http4k, companion-object, jvmfield, jvmname, real-jar-proof, regression-test]

# Dependency graph
requires:
  - phase: 38-companion-surface-backing
    provides: "COMPANION-01's field-backed companion accessor runtime backing (plan 38-03) and
      COMPANION-02's alternate-@JvmName-member emission (plan 38-04), both already rung-3-proven
      against the synthetic companionFixture"
provides:
  - "Permanent, hard-asserted rung-3 regression tests in Http4kConsumerProofTest.kt proving
    COMPANION-01 and COMPANION-02 against the REAL, unmodified org.http4k:http4k-core:6.58.0.0 jar
    -- the literal wording both REQUIREMENTS.md entries and ROADMAP Phase 38 SC4 require"
  - "Discharges one of the two Rung-D blockers Phase 37's own GATE-EVIDENCE.md SC2 PARTIAL verdict
    named for LENS-01's real JVM execution (the COMPANION-02 half); the Query$ module-facade
    supertype-backing blocker remains open, still named, routed to Phase 41"
  - "Four committed per-matrix-leg evidence files plus a 38-05-matrix-legs.txt summary"
affects: [38-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Kettle exposes an ordinary Kotlin property under its idiomatic Scala name (.code,
      .description, .status), never the raw compiled JVM getter name (getCode(), getStatus())
      -- confirmed against real http4k bytecode via javap and against this file's own
      CompanionFixtureTest precedent (Signal.READY.code)"
    - "A runtime-backing skip filter that checks 'contains a method name substring' must match the
      exact pre-fix shape including the open paren (\"Companion.invoke(\") to avoid false-positively
      matching an unrelated bridge-method skip with the same name prefix (\"Companion.invoke$default(\"
      -- DEFAULTBRIDGE-01's own, separately-routed gap)"

key-files:
  created:
    - .planning/phases/38-companion-surface-backing/evidence/38-05-companion01-status-rung3-scala-3.9.0.txt
    - .planning/phases/38-companion-surface-backing/evidence/38-05-companion01-status-rung3-scala-3.3.8.txt
    - .planning/phases/38-companion-surface-backing/evidence/38-05-companion02-response-rung3-scala-3.9.0.txt
    - .planning/phases/38-companion-surface-backing/evidence/38-05-companion02-response-rung3-scala-3.3.8.txt
    - .planning/phases/38-companion-surface-backing/evidence/38-05-matrix-legs.txt
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt

key-decisions:
  - "Zero src/main files touched -- this plan is proof-only, extending the existing rung-3 test
    class with two new permanent test methods plus a targeted KDoc update on the pre-existing
    LENS-01 test, exactly as scoped"
  - "The COMPANION-02 test's invoke-skip filter matches only the exact pre-fix shape
    ('Response$Companion.invoke(' / 'Request$Companion.invoke(', open paren included) rather than a
    blanket 'contains invoke' check, so it does not false-positively fail on the unrelated, already-
    routed DEFAULTBRIDGE-01 invoke$default(...) skips genuinely still present in d.skipped"
  - "Both new probes read Status/Response members via Kettle's idiomatic property spelling
    (.code/.description/.status), not the raw compiled JVM getter names (getCode()/getStatus()) --
    confirmed via javap on the real jar and via this file's own CompanionFixtureTest precedent"
  - "The LENS-01 test's own KDoc is edited to record COMPANION-02 as closed (citing this plan and
    the new test method by name) while leaving the Query$ blocker sentence completely untouched;
    the test's own assertions are unchanged -- it still does not assert Rung D"

requirements-completed: []

# Metrics
duration: ~90min
completed: 2026-09-14
---

# Phase 38 Plan 05: Real-http4k Rung-3 Convergence for COMPANION-01/COMPANION-02 Summary

**Two new permanent, hard-asserted test methods in `Http4kConsumerProofTest.kt` prove COMPANION-01
(`Status.OK`/`Status.CREATED`) and COMPANION-02 (`Response(status, version)` invoke-sugar and
`Response.create(status, version)`) against the REAL, unmodified `org.http4k:http4k-core:6.58.0.0`
jar, compiling `-Werror` and executing on a real JVM on both Scala 3 matrix legs -- zero `src/main`
code touched.**

## Performance

- **Duration:** ~90 min
- **Tasks:** 3/3 completed
- **Files modified:** 1 test file extended (2 new test methods + 1 KDoc edit), 5 new evidence files

## Accomplishments

- **COMPANION-01 rung-3, real jar:** new test `a Scala 3 consumer reads and executes real http4k
  JvmField-hoisted Status constants (COMPANION-01)`. `statusGetterSkips` (filtered on
  `Status$Companion.get`) is empty across all 62 real `Status` constants -- the exact inverse of
  the measured pre-fix skip shape. Real JVM execution: `Status.OK.code == 200`,
  `Status.CREATED.code == 201`, `Status.OK.description == "OK"` (recorded).
- **COMPANION-02 rung-3, real jar:** new test `a Scala 3 consumer constructs real http4k Responses
  via invoke-sugar and via the real create name (COMPANION-02)`. `invokeSkips` (filtered on the
  exact `Response$Companion.invoke(`/`Request$Companion.invoke(` shape, open paren included) is
  empty; the real derived `Response.tasty` carries the ASCII name `create`
  (`tastyHasCreate = true`, the direct inverse of `38-RESEARCH.md`'s measured
  `containsNameCreate=false`); both `Response(Status.OK, "HTTP/1.1").status.code == 200`
  (invoke-sugar) and `Response.create(Status.CREATED, "HTTP/1.1").status.code == 201` (real
  `@JvmName`) compile `-Werror` and execute on a real JVM.
- Updated the pre-existing LENS-01 test's own KDoc: its COMPANION-02 Rung-D-blocker sentence now
  records the fix as closed, citing this plan and the new test method by name; the `Query$`
  module-facade blocker sentence is untouched and still named. No assertion in that test changed.
- Both new tests green on both Scala 3 matrix legs (default, resolved `3.9.0`; LTS floor `3.3.8`
  via explicit override) -- identical executed values on both legs, no version-gated divergence.
- Whole-module `:kettle-testkit:test` (all tests in the module, not just this class) also green:
  BUILD SUCCESSFUL, 0 failures, 0 errors.
- `git diff --name-only <phase-base>..HEAD -- '*/src/main/*'` is empty -- confirmed zero production
  code touched by this plan, as required.

## Task Commits

Each task was committed atomically:

1. **Task 1: COMPANION-01 rung-3 against real http4k Status** - `3c6be24` (test)
2. **Task 2: COMPANION-02 rung-3 against real http4k Response, and refresh the LENS-01 KDoc** - `6239489` (test)
3. **Task 3: Re-run both new tests on the 3.3.8 LTS floor and commit both legs' evidence** - `c93dbdd` (test)

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` - two new
  permanent rung-3 test methods (COMPANION-01, COMPANION-02) plus a KDoc edit on the existing
  LENS-01 test.
- `.planning/phases/38-companion-surface-backing/evidence/38-05-companion01-status-rung3-scala-3.9.0.txt`,
  `...-scala-3.3.8.txt` - full recorded evidence for the COMPANION-01 test, both matrix legs.
- `.planning/phases/38-companion-surface-backing/evidence/38-05-companion02-response-rung3-scala-3.9.0.txt`,
  `...-scala-3.3.8.txt` - full recorded evidence for the COMPANION-02 test, both matrix legs.
- `.planning/phases/38-companion-surface-backing/evidence/38-05-matrix-legs.txt` - per-leg summary
  (resolved Scala version, verdict, test counts, executed values).

## Decisions Made

- Read `Status`/`Response` real members via Kettle's idiomatic Scala property spelling
  (`.code`/`.description`/`.status`), not the raw compiled JVM getter names (`getCode()`/
  `getDescription()`/`getStatus()`) -- confirmed via `javap` on the real jar (the JVM methods
  genuinely exist under those names in the compiled bytecode) and via this file's own
  `CompanionFixtureTest` precedent (`Signal.READY.code`). The original probe drafts used the raw
  JVM getter spelling and failed to compile on the first run; corrected mid-task.
- Narrowed the COMPANION-02 invoke-skip filter to the exact pre-fix shape (`Companion.invoke(` with
  the open paren, not a blanket `contains("invoke")`) after the first run surfaced three genuine,
  unrelated `invoke$default(...)` skips -- `Response`/`Request`'s own `@JvmOverloads`-style
  default-parameter bridge methods, DEFAULTBRIDGE-01's own already-routed-to-Phase-39 territory
  (matches `38-RESEARCH.md`'s own Open Question 3 finding). This was a test-assertion-scope
  correction, not a production-code fix -- the bridge methods genuinely do not exist as real
  members on the real host class, so `RuntimeBackingSpec` correctly skips them; a blanket filter
  would have wrongly conflated that separate, expected residual with a COMPANION-02 regression.
- The LENS-01 test's own assertions are completely unchanged -- it still does not assert Rung D,
  and the `Query$` blocker (unrelated to this plan, routed to Phase 41) stays named exactly as
  Phase 37 left it.
- `Response.Companion.create(...)` (the deliberately-out-of-scope form per `38-RESEARCH.md`
  Pitfall 2) is not referenced anywhere in this plan's new code or prose.

## Deviations from Plan

### Auto-fixed Issues (Rule 3 - blocking issue, both caught by build feedback before commit)

**1. [Rule 3] Wrong accessor spelling in the COMPANION-01 probe**
- **Found during:** Task 1's first verification run
- **Issue:** The probe called `.getCode()`/`.getDescription()` (the raw JVM getter names, confirmed
  present in the real bytecode via `javap`), but Kettle's derived TASTY exposes an ordinary Kotlin
  property under its idiomatic Scala name (`.code`/`.description`), not the raw JVM method name --
  confirmed against this file's own `CompanionFixtureTest` precedent (`Signal.READY.code`). Compile
  failed: `value getCode is not a member of org.http4k.core.Status`.
- **Fix:** Changed the probe to `.code`/`.description`; updated the test's own KDoc to explain the
  correct convention explicitly, preempting the identical mistake in Task 2's `Response.status`
  probe.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt`
- **Commit:** `3c6be24`

**2. [Rule 3] Overly broad invoke-skip assertion in the COMPANION-02 probe**
- **Found during:** Task 2's first verification run
- **Issue:** The `invokeSkips` filter matched any skip containing `"Response$Companion.invoke"` (no
  trailing paren), which also matched three genuine, unrelated `invoke$default(...)` skips --
  `Response`/`Request`'s own default-parameter bridge methods (DEFAULTBRIDGE-01, already routed to
  Phase 39, per `38-RESEARCH.md` Open Question 3). The test failed on a residual it never claimed
  to fix.
- **Fix:** Narrowed the filter to the exact pre-fix shape (`"Response$Companion.invoke("` /
  `"Request$Companion.invoke("`, open paren included), which structurally excludes
  `invoke$default(...)`. Added an inline comment naming DEFAULTBRIDGE-01 explicitly so a future
  reader does not mistake the exclusion for a loosened bar.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt`
- **Commit:** `6239489`

## Issues Encountered

- The already-logged stale-evidence-dir regeneration bug (STATE.md, 37-03, 38-02, 38-03, 38-04)
  recurred during Task 3's whole-module `:kettle-testkit:test` verification run: it rewrote
  `38-01-red-baseline-scala-3.9.0.txt`, `38-03-companion01-rung3-scala-3.9.0.txt`, and
  `38-04-companion02-rung3-scala-3.9.0.txt` with fresh, non-deterministic temp-dir paths (and, for
  the 38-01/38-03 files, genuinely different content -- they now reflect the current, post-38-04
  state of `companionFixture`'s `Envelope` rather than the historical pre-fix snapshot those plans'
  own commits pinned). Reverted all three with `git checkout --`, the exact same mitigation as
  38-03's/38-04's own precedent. Not fixed -- out of this plan's own scope.
- The pre-existing, unrelated untracked directory (`examples/epfl-application/`, the user's own
  nested-git personal project) was observed throughout and never touched.
- The user's own uncommitted, in-progress edit to
  `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt` was
  verified untouched (`git status --porcelain`) before and after this plan's entire execution.

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- Both COMPANION-01 and COMPANION-02 are now proven at rung 3 against the REAL, unmodified
  `org.http4k:http4k-core:6.58.0.0` jar, on both Scala 3 matrix legs -- the literal REQUIREMENTS.md
  wording for both entries and ROADMAP Phase 38's own SC4.
- One of Phase 37's GATE-EVIDENCE.md two named Rung-D blockers for LENS-01 (the COMPANION-02 half)
  is discharged; the `Query$` module-facade supertype-backing blocker remains open, still named,
  routed to Phase 41 -- LENS-01's own test still correctly does not assert Rung D.
- COMPANION-01/COMPANION-02 remain unticked in `.planning/REQUIREMENTS.md` -- confirmed zero
  commits in this plan touch that file; only plan 38-06 (the phase's closing plan) does that.
- Plan 38-06 (CLOSING: full blanket gate on both Scala 3 matrix legs, `38-GATE-EVIDENCE.md`, and
  the COMPANION-01/COMPANION-02 tick in REQUIREMENTS.md) can now proceed.
- No blockers for 38-06.

---
*Phase: 38-companion-surface-backing*
*Completed: 2026-09-14*

## Self-Check: PASSED

All 7 claimed files found on disk; all 3 task commit hashes (3c6be24, 6239489, c93dbdd) found in git log.
