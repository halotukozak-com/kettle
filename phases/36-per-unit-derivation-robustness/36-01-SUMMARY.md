---
phase: 36-per-unit-derivation-robustness
plan: 01
subsystem: derivation-pipeline
tags: [kotlin, kctfork, junit5, tasty-emitter, robustness]

# Dependency graph
requires: []
provides:
  - "kctfork wired into kettle-consumer's test source set (test-scope only, checkConsumerPurity still green)"
  - "an in-process fixture-jar compilation harness (compileFixtureJar) proven to produce a real, loadable jar"
  - "a documented, measured BLOCKER: LENS-01 is no longer reachable at DerivedJarAssembler's emission-time catch site"
affects: [36-02, 37]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "kctfork bare-kotlinc (compilerPluginRegistrars = emptyList()) in-process compile -> zip -> real DerivedJarAssembler.assemble() fixture pattern, mirroring SealedRefusalTest's own 'real jar in, real assembler' convention"

key-files:
  created:
    - kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt
    - .planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix.txt
  modified:
    - kettle-consumer/build.gradle.kts

key-decisions:
  - "Added an ExperimentalCompilerApi opt-in to kettle-consumer/build.gradle.kts (Rule 3 auto-fix): kctfork's KotlinCompilation properties (compilerPluginRegistrars et al.) require it, mirroring kettle-compiler-plugin's own existing opt-in -- a real compile-blocking error, not a design choice."
  - "STOPPED at Task 2's own CONTINGENCY step 2 rather than guessing further: measured FOUR distinct LensInjector trigger shapes (the plan's literal fixture, the plan's own CONTINGENCY widening, that widening plus a BiDiLens companion, and 36-RESEARCH.md's own literal recommended shape) and none reach Scala3TreePickler.typeRef's requireNotNull(owner) throw -- kettle-mapper's Phase-31 ENCLOSING_CLASS_TYPE_PARAM_BOUND refuse (KotlinToScala3Mapper.kt:1620-1644) intercepts every one of them first. This is a scope decision (re-choose the trigger, e.g. a synthetic fault-injection seam per CONTEXT.md's own sanctioned fallback), not an executor decision, per the plan's own explicit instruction."

requirements-completed: []

# Metrics
duration: 55min
completed: 2026-09-12
---

# Phase 36 Plan 01: Per-Unit Derivation Robustness -- Task 1 done, Task 2 BLOCKED Summary

**kctfork wired into kettle-consumer + a working in-process fixture-jar harness (Task 1, done); Task 2's
regression fixture cannot reproduce LENS-01 at emission time because kettle-mapper already refuses that shape
upstream (Task 2, BLOCKED -- scope decision required, execution stopped before Task 3).**

## Performance

- **Duration:** ~55 min
- **Started:** 2026-09-12T17:20:00Z (approx, per session start)
- **Completed (partial):** 2026-09-12
- **Tasks:** 1 of 3 completed; Task 2 blocked mid-execution; Task 3 not started
- **Files modified:** 3 (`build.gradle.kts`, the new test class, the evidence file)

## Status: BLOCKED

This plan did **not** complete. Task 1 is done and committed. Task 2's own explicit CONTINGENCY protocol was
triggered and exhausted (see Decisions above and the evidence file), and per the plan's own instruction the
executing agent stopped rather than making a scope decision it is not authorized to make. Task 3 (the GREEN
fix) was never started -- there is no unproven-fixture GREEN to build on top of.

**ROBUST-01 remains NOT started/complete.** (This plan was never allowed to tick it anyway -- that is
36-02's job -- but it is worth stating plainly: the underlying per-unit `try/catch` production code change
described in this plan's objective has not been written yet.)

## Accomplishments (Task 1 only)

- `kettle-consumer/build.gradle.kts`: `testImplementation(libs.kctfork.core)`, `maxHeapSize = "4g"` on
  `tasks.test`, and an `-opt-in=org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi` compiler option
  (Rule 3 auto-fix -- kctfork's `KotlinCompilation` properties require it; mirrors
  `kettle-compiler-plugin/build.gradle.kts`'s own existing opt-in). `checkConsumerPurity` still passes --
  kctfork resolves no `gradle-*` artifact.
- `PerUnitEmissionRobustnessTest.kt` created with a working `compileFixtureJar(tmp)` helper: a bare kotlinc
  (`compilerPluginRegistrars = emptyList()`, no Kettle plugin at all) compiles a small fixture source
  in-process and the output tree is zipped into a real, loadable jar. The smoke test (`the in-process fixture
  jar compiles and carries all four units`) passes, proving the harness itself works.

## What was measured and why Task 2 stopped (BLOCKER)

Per `36-01-PLAN.md` Task 2, the fixture needed a unit whose emission genuinely throws
`IllegalArgumentException` from `Scala3TreePickler.typeRef`'s `requireNotNull(owner)` (the real, still-open
LENS-01 bug). Four shapes were compiled and run through the REAL `DerivedJarAssembler.assemble(...)`:

1. The plan's literal fixture source: `class LensInjector<IN, OUT> { fun <R : OUT> inject(value: R, target: IN): IN = target }`
2. The plan's own CONTINGENCY step 1 widening: `operator fun <R : OUT> invoke(value: R, target: IN): IN = target`
3. That widening plus a constructor-level `BiDiLens<IN, OUT>(val get: (IN) -> OUT) { fun <R : OUT> map(f: (OUT) -> R): R = f(get(TODO())) }` companion (also from the plan's own CONTINGENCY text)
4. `36-RESEARCH.md`'s own literal "Recommended shape of the fix" fixture: `fun <R : OUT> invoke(extract: (IN) -> R): R = TODO()`

**All four produced the identical result:** `assemble(...)` returned normally, `result.skipped.size == 0`,
and `LensInjector.tasty` WAS present in the derived jar -- i.e. `LensInjector` emitted cleanly every time, no
exception, no skip.

**Root cause (found by reading `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:
1620-1644`, a file `36-RESEARCH.md`'s own Sources list never cites):** Phase 31 already added a
mapper-level `refuse(UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND, ...)` for exactly this shape --
"a METHOD or CONSTRUCTOR type parameter whose upper bound references an ENCLOSING CLASS type parameter" --
which returns `null` from type-parameter mapping and drops the offending METHOD (not the whole class) before
`mapped.units` is ever built, i.e. before `Scala3TastyEmitter().writeTo(...)` is ever called for it. A
diagnostic read of `result.mapperUnsupported` on fixture shape 4 confirmed this directly:

```
[DIAGNOSTIC] skipped=[]
[DIAGNOSTIC] mapperUnsupported=[UnsupportedFeature(construct=ENCLOSING_CLASS_TYPE_PARAM_BOUND,
  declarationKind=type parameter, declarationName=kettle.robustness.LensInjector.invoke.R,
  reason=its upper bound references the enclosing class's type parameter 'OUT', which Kettle cannot
  qualify when pickling a method-level type parameter; the member is skipped (v1.5 candidate --
  see .planning/research/post-v1.4-candidates.md § Thread 2), location=RobustnessFixture.kt)]
```

**Conclusion: LENS-01 is structurally invisible to `DerivedJarAssembler`'s emission-time catch site today**
-- exactly like the A1 tag-confusion family already was (for a different, unrelated reason: A1 throws inside
dotc's unpickler, downstream of this module entirely). `36-RESEARCH.md` correctly ruled out A1 for that
reason but incorrectly treated LENS-01 as still reachable; it stopped being reachable the moment Phase 31's
mapper-level refuse landed (which predates this plan by several phases).

Per `36-01-PLAN.md` Task 2's own CONTINGENCY step 2: *"If it STILL does not throw: STOP. Do not proceed to
Task 3 with an unproven fixture. ... report back as a BLOCKER so the trigger can be re-chosen (a synthetic
fault-injection seam is CONTEXT.md-sanctioned fallback, but it is a scope decision, not an executor one)."*
The executing agent stopped here, exactly as instructed.

Full verbatim command output for all four measured shapes, plus the root-cause trace and diagnostic quote
above, is committed at
`.planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix.txt`.

## Task Commits

1. **Task 1: Wire kctfork into kettle-consumer's test source set and build the in-process fixture-jar harness** - `db00993` (test)
2. **Task 2 (BLOCKED — investigation + evidence only, no working RED fixture produced)** - `10feb48` (docs)

Task 3 was never started.

## Files Created/Modified
- `kettle-consumer/build.gradle.kts` - `testImplementation(libs.kctfork.core)`, `maxHeapSize = "4g"`, and an `ExperimentalCompilerApi` opt-in (Rule 3 auto-fix)
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt` - fixture-jar harness (working) + 3 RED tests (blocked, all fail for the reason above, not for "production code doesn't exist yet")
- `.planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix.txt` - verbatim RED output for all four measured trigger shapes + root-cause trace

## Decisions Made

See `key-decisions` in frontmatter. Summary: (1) a build-config opt-in was auto-fixed as a real compile
blocker (Rule 3); (2) execution stopped, per the plan's own explicit instruction, rather than picking a new
fault-injection trigger shape myself -- that is a scope decision for the next planning pass, not something an
executor should decide unilaterally.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Added ExperimentalCompilerApi opt-in to kettle-consumer/build.gradle.kts**
- **Found during:** Task 1
- **Issue:** `kctfork`'s `KotlinCompilation` properties (`compilerPluginRegistrars`, `sources`, etc.) are
  marked `@ExperimentalCompilerApi` by the Kotlin compiler itself; without an opt-in, `compileTestKotlin`
  fails with real compile errors, not warnings.
- **Fix:** Added `compilerOptions { freeCompilerArgs.add("-opt-in=org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi") }` to `kettle-consumer/build.gradle.kts`'s `kotlin { }` block, mirroring `kettle-compiler-plugin/build.gradle.kts`'s own existing identical opt-in for the identical reason.
- **Files modified:** `kettle-consumer/build.gradle.kts`
- **Verification:** `./gradlew :kettle-consumer:test --tests "dev.kettle.consumer.PerUnitEmissionRobustnessTest"` compiles and runs; `./gradlew :kettle-consumer:checkConsumerPurity` still green.
- **Committed in:** `db00993` (Task 1 commit)

---

**Total deviations:** 1 auto-fixed (1 blocking build-config fix)
**Impact on plan:** Necessary and minimal; does not touch the purity denylist or any fixture configuration the plan explicitly protected.

## Issues Encountered

**The core issue is the BLOCKER documented above and is not further resolved in this plan.** No other
issues were encountered in Task 1.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

**NOT ready for 36-02.** Before any further work on this plan:

1. A human/planning-level decision is needed on the regression fixture's trigger shape. Options per
   `36-CONTEXT.md`'s own sanctioned fallback and this plan's own text:
   - A synthetic fault-injection seam (e.g. a test-only hook that forces `Scala3TastyEmitter().writeTo(...)`
     to throw for a specifically-named unit) -- CONTEXT.md-sanctioned, guarantees reproducibility regardless
     of engine-gap lifecycle, but does not exercise a "real" gap.
   - A different, still-open, genuinely emission-time-throwing construct (if one exists that is NOT already
     intercepted by a `kettle-mapper` refuse) -- would need its own fresh research pass; none is currently
     known/confirmed emission-time-reachable per this session's measurement.
   - Re-scope Phase 37 (or this plan) to explicitly fix `KotlinToScala3Mapper`'s
     `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse into a real emission that DOES still hit the pickler bug (i.e.
     make the mapper stop refusing this shape), restoring LENS-01 as a reachable trigger -- but that
     conflates ROBUST-01's own scope with Phase 37's LENS-01 fix, which the roadmap deliberately sequences
     separately.
2. Once a trigger is chosen, Task 2 needs to be re-run with the new fixture shape to get a genuine RED
   (an uncaught exception propagating out of `DerivedJarAssembler.assemble(...)`), then Task 3 (the GREEN
   per-unit `try/catch` fix, already fully specified in `36-01-PLAN.md` and NOT invalidated by this blocker)
   can proceed unchanged.
3. `.planning/REQUIREMENTS.md` is untouched, as required (`git status --porcelain .planning/REQUIREMENTS.md`
   returns nothing).

The Task 1 infrastructure (kctfork wiring, `compileFixtureJar` harness) is reusable as-is for whatever trigger
shape is chosen next -- only `fixtureSource`'s `LensInjector` definition needs to change.

---
*Phase: 36-per-unit-derivation-robustness*
*Completed: 2026-09-12 (partial -- BLOCKED, see Status)*

## Self-Check: PASSED

- FOUND: kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt
- FOUND: .planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix.txt
- FOUND: commit db00993 (Task 1)
- FOUND: commit 10feb48 (Task 2 blocker docs)
