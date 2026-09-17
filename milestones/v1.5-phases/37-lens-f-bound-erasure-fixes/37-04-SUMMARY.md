---
phase: 37-lens-f-bound-erasure-fixes
plan: 04
subsystem: testkit
tags: [scala3, http4k, lens, consumer-proof, real-library, requirement-attribution]

# Dependency graph
requires:
  - phase: 37-lens-f-bound-erasure-fixes
    provides: "Plan 37-01's pickler owner-threading fix + Plan 37-03's mapper refuse removal -- together
      these make real org.http4k.lens.{LensExtractor, LensInjector, BiDiLens} derive with a real, correct
      TASTY chain (zero ENCLOSING_CLASS_TYPE_PARAM_BOUND refusals) instead of being refused."
provides:
  - "A rung-by-rung (A/B/C/D), honestly-measured record of exactly how far a real Scala 3 consumer gets
    against real, unmodified org.http4k:http4k-core:6.58.0.0's Lens API: bare reference (A), the literal
    LENS-01 fun<R:OUT> acceptance surface (B), and SC2's literal Query.string()/Path.of() DSL construction
    (C) all compile cleanly; real JVM execution (D) is blocked by two gaps that are NOT LENS-01 -- an
    unnamed Query$ module-facade supertype-backing defect (new finding, no existing requirement ID), and
    COMPANION-02 (Request.create(...) companion-factory-sibling bridging, Phase 38's own named scope)."
  - "A permanent, anti-vacuity-guarded regression test (`a Scala 3 consumer compiles and executes against
    real http4k Lens generic methods (LENS-01)`) asserting Rung C, green on both Scala 3 matrix legs (3.9.0
    default, 3.3.8 LTS floor)."
affects: [37-07, 38-01, 41-01]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Rung-by-rung honest measurement (A/B/C/D escalation): each rung is compiled/executed independently,
      every outcome (pass or fail) is recorded verbatim with a BLOCKED BY: <requirement-id | UNKNOWN> line,
      and the permanent regression test asserts only the highest rung that is unconditionally, cleanly
      achievable -- never weakened to force a pass, never silently skipping a failing rung."
    - "Extension-function call-shape discovery via javap on the pre-derivation original jar: a Kotlin
      top-level extension function (`fun BiDiLensSpec<IN,String>.string()`) is NOT exposed as a Scala 3
      `extension` clause by Kettle's mapper (receiver becomes a plain leading parameter,
      KotlinToScala3Mapper.kt:1262); its real derived Scala call shape is `<FileFacadeKt>.string(receiver)`,
      discovered here by reading the ORIGINAL http4k jar's own file-facade class name (`LensSpecKt`, not the
      call-site's own object name `QueryKt`) before writing consumer source, rather than guessing."
    - "Root-causing a Rung-D JVM failure by extracting and javap'ing the ACTUAL derived jar (not just reading
      compiler/JVM diagnostics): copying `d.jar` out of the `@TempDir` before assertions let this task
      inspect `Query$.class`'s real super_class (`java/lang/Object`, not `BiDiLensSpec`) and
      `Request$.class`'s real forwarded-member set (`invoke`/`apply` only, no `create`), turning two opaque
      runtime failures into two precisely attributed root causes."

key-files:
  created:
    - .planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-04-lens-rung3-scala-3.8.4.txt
    - .planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-04-lens-rung3-scala-3.3.8.txt
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt

key-decisions:
  - "Rung D (real JVM execution) is measured but deliberately NOT asserted by the permanent test -- it is
    blocked by two real, distinct, non-LENS-01 gaps (a new unnamed Query$ module-facade supertype defect, and
    COMPANION-02's Request.create bridging), and forcing either a pass or a hard failure on either would
    misrepresent this phase's own scope. The permanent test asserts Rung C's compile only, with its KDoc and
    the evidence file naming both blockers explicitly for Phase 38/41 to pick up."
  - "This phase's evidence-file version label ('3.8.4' in the filename and the in-file 'Scala matrix leg:'
    line) is a nominal label already established by 37-01/37-02/37-03's own evidence files, kept for
    filename/grep consistency with this plan's own literal acceptance criteria -- but the actual measured
    default leg is Scala 3.9.0 (bumped by Phase 35, predating this whole Phase 37). The evidence file's own
    opening paragraph discloses this explicitly rather than silently mislabeling the real measurement."
  - "Body.auto() (SC2's third named DSL example) was not attempted at all: it belongs to a separate
    http4k-format-* artifact never resolved into this plan's http4kProbe classpath. This is an
    artifact-availability fact, not a Kettle engine gap, and is recorded as such rather than invented or
    substituted with a different method."

requirements-completed: []

# Metrics
duration: 30min
completed: 2026-09-13
---

# Phase 37 Plan 04: LENS-01 rung-3 consumer-surface measurement Summary

**A real Scala 3 consumer compiles the literal LENS-01 `fun <R : OUT> inject(...)` surface AND SC2's literal
`Query.string()`/`Path.of()` DSL construction against real, unmodified http4k-core -- but real JVM execution
of that same surface is blocked by two OTHER, precisely root-caused gaps (an unnamed `Query$` module-facade
supertype defect, and COMPANION-02's `Request.create` bridging), neither of which is LENS-01.**

## Performance

- **Duration:** ~30 min
- **Started:** 2026-09-13 (continuing directly from plan 37-03)
- **Completed:** 2026-09-13
- **Tasks:** 2/2 completed
- **Files modified:** 1 test file; 2 evidence files created

## Accomplishments

- Measured all four planned rungs (A: bare reference, B: the literal LENS-01 `fun <R : OUT> inject` surface,
  C: SC2's literal `Query.string()`/`Path.of()` DSL construction, D: real JVM execution) against real,
  unmodified `org.http4k:http4k-core:6.58.0.0`. Rungs A/B/C all compile `-Werror` clean with zero
  `enclosing class` diagnostics -- LENS-01 itself is fully proven at compile time, including SC2's own named
  construction examples.
- Root-caused BOTH Rung-D execution failures down to the actual derived-jar bytecode (not just the surface
  diagnostic): (1) `org/http4k/lens/Query$.class`'s real `super_class` is `java/lang/Object`, not
  `BiDiLensSpec` -- a JVM `VerifyError` despite clean compile-time typechecking from the `.tasty` signature;
  this is a genuinely new, unnamed finding (no existing v1.5 requirement ID covers it). (2)
  `org/http4k/core/Request$.class`'s forwarded member set is `invoke`/`apply` only -- `create(...)` (present
  and correct on the real `Request$Companion`) is never forwarded, an exact match for COMPANION-02's own
  `Response.create(...)` example.
- Landed one permanent, anti-vacuity-guarded regression test asserting Rung C (the highest cleanly,
  unconditionally achievable rung), green on both Scala 3 matrix legs (3.9.0 default: 7/7 tests, 0
  failures/errors; 3.3.8 LTS floor: 7/7 tests, 0 failures/errors) -- zero regressions in the other 6
  pre-existing `Http4kConsumerProofTest` cases on either leg.

## Task Commits

Each task was committed atomically:

1. **Task 1: measure the reachable Lens consumer surface, escalating rung by rung** - `af36072` (docs)
2. **Task 2: land the highest achievable rung as a permanent test on both matrix legs** - `14e3fe2` (test)

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` - Task 1 added a
  throwaway `SCRATCH` probe exercising rungs A-D; Task 2 replaced it with one permanent test asserting Rung
  C's compile success plus an anti-vacuity guard (references `BiDiLens`/`Query`/`Path`, no `enclosing class`
  diagnostic), with a KDoc naming both Rung-D blockers and citing the evidence file.
- `.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-04-lens-rung3-scala-3.8.4.txt` - the full
  rung-by-rung measurement: exact sources compiled, `result.success`/`errorCount`, full compiler output for
  every rung, the real derived-jar bytecode excerpts (`Query$`/`Request$`/`Request$Companion` via javap) that
  root-cause both Rung-D failures, and the `BLOCKED BY:` lines (`UNKNOWN` for the Query$ defect, `COMPANION-02`
  for `Request.create`). Also carries an explicit honesty disclosure about the "3.8.4" nominal version label
  vs. the actually-measured 3.9.0 default leg, and the Task 2 default-leg addendum.
- `.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-04-lens-rung3-scala-3.3.8.txt` - the 3.3.8
  LTS-floor matrix-leg run: command, verbatim console tail, JUnit-XML counts (7/7, 0 failures/errors).

## Decisions Made

See `key-decisions` in frontmatter: Rung D deliberately unasserted (named blockers only), the "3.8.4" label
honesty disclosure, and `Body.auto()` correctly out-of-scope (separate artifact, not attempted).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - blocking] Rung C's first-attempt call shape for `Query.string()` guessed the wrong facade class**
- **Found during:** Task 1
- **Issue:** Initial Rung C source called `org.http4k.lens.QueryKt.string(Query)`, guessing the Kotlin
  top-level extension function `string()` lived in the same file-facade class as the `Query` object it
  extends. Real dotc rejected it: `value string is not a member of object org.http4k.lens.QueryKt`.
- **Fix:** Extracted and `javap`'d the real, pre-derivation http4k-core-6.58.0.0.jar directly, found `string`
  is actually declared in `org/http4k/lens/LensSpecKt.class` (compiled from `lensSpec.kt`, a DIFFERENT source
  file than `query.kt`), and corrected the call to `LensSpecKt.string(Query)`. Rung C then compiled clean.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt`
  (scratch probe, Task 1; carried into the permanent test, Task 2)
- **Commit:** `af36072`

**2. [Rule 3 - blocking] Rung D's first-attempt `Request` construction used a defaulted-parameter overload**
- **Found during:** Task 1
- **Issue:** Initial Rung D source called `org.http4k.core.Request(Method.GET, "/")`, relying on Kotlin's
  2-of-3-args default-parameter bridging for the `version` parameter -- unavailable in Scala
  (DEFAULTBRIDGE-01 is a separate, still-open v1.5 requirement), producing an overload-resolution error
  naming all 3 required params.
- **Fix:** Switched to `Request.create(Method, String)`, a real, non-defaulted 2-arg overload confirmed
  present on the real `Request$Companion` via javap -- this correctly isolated the ACTUAL, different blocker
  (the derived `Request$` facade never forwards `create` at all, COMPANION-02) instead of conflating it with
  DEFAULTBRIDGE-01.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt`
- **Commit:** `af36072`

## Issues Encountered

None beyond the two auto-fixed measurement-shape corrections above (both resolved within Task 1's own
measurement loop, before any commit).

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- LENS-01 is now proven at rung 3 for its own literal, in-scope surface: real compile of the `fun <R : OUT>
  inject(...)` acceptance shape AND of SC2's literal `Query.string()`/`Path.of()` DSL construction, on both
  Scala 3 matrix legs, zero `enclosing class` diagnostics. Per this project's own multi-plan-requirements
  bookkeeping discipline, LENS-01 is NOT ticked in REQUIREMENTS.md by this plan -- only plan 37-07 (the
  phase's closing plan) does that, and it should render SC2 as SATISFIED for the compile-time surface with
  the two named Rung-D execution blockers carried forward explicitly (not silently dropped).
- **New finding for Phase 41 (EXAMPLE-02) and possibly Phase 38 to widen its own scope check:** the derived
  `Query$` module-facade class (Kettle's synthetic Scala-module wrapper for a plain Kotlin `object X :
  SomeGenericSuperclass(...)`) does not propagate that object's own real supertype onto the facade -- a JVM
  `VerifyError`, not caught by any existing `frontEndDiagnostics`/`mapperUnsupported`/`skipped` diagnostic.
  This is DIFFERENT from COMPANION-01 (constant getters) and COMPANION-02 (invoke-style factories) by their
  own REQUIREMENTS.md definitions; it has no requirement ID today. Full technical detail (real bytecode,
  `javap` output, exact VerifyError) is in `evidence/37-04-lens-rung3-scala-3.8.4.txt`.
- **Confirmed, not just suspected:** `Request.create(...)`'s real derived-jar unreachability is exactly
  COMPANION-02's own named shape (`Response.create(...)`), now backed by direct measurement against
  `Request` rather than inferred from `Response` alone -- useful corroborating evidence for Phase 38's own
  root-cause investigation.
- No blockers for plan 37-05 (FBOUND-01 continues in the same pickler/mapper territory per 37-RESEARCH.md's
  wave plan).

---
*Phase: 37-lens-f-bound-erasure-fixes*
*Completed: 2026-09-13*

## Self-Check: PASSED

All 4 claimed files found on disk (test file, both evidence files, this summary); both task commit hashes
(af36072, 14e3fe2) found in git log.
