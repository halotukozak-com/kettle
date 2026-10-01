---
phase: 65-kettle-coroutines-runtime-module-real-type-bindings
plan: 03
subsystem: coroutines-runtime
tags: [kotlin, kotlinx-coroutines, jvmstatic, dispatchers, real-jvm-proof, scala3]

requires:
  - phase: 65-01
    provides: "KPropertyDecl.jvmGetterIsStatic mapper fix -- makes ModuleFacadeRuntimeBacking's
      INVOKESTATIC branch fire for a plain object's @JvmStatic val instead of skipping"
  - phase: 65-02
    provides: "kettle-coroutines-runtime module, DeriveKettleSlice task, derived-jar-first classpath,
      kettle.coroutines.{derivedJar,derivationReport,plainJar} test system properties"
provides:
  - "Real-JVM proof that Dispatchers.Default/.IO/.Main/.Unconfined resolve and execute correctly from
    compiled Scala 3 through derived TASTY, on both Scala legs"
  - "Bytecode evidence (javap) that the derived Dispatchers$ module forwards each of the four members
    via INVOKESTATIC to the real static getter, closing SC2's Dispatchers half"
affects: [65-04]

tech-stack:
  added: []
  patterns:
    - "Derivation-report skip-line assertion as a real regression guard: DispatchersTest reads
      sys.props(\"kettle.coroutines.derivationReport\") at runtime and asserts no Dispatchers$.*
      skip line is present, so a future mapper regression on this shape fails the test suite
      directly instead of silently reappearing"

key-files:
  created:
    - kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/DispatchersTest.scala
    - .planning/phases/65-kettle-coroutines-runtime-module-real-type-bindings/evidence/65-03-dispatchers-forwarders.txt
  modified: []

key-decisions:
  - "No build.gradle.kts change was needed -- 65-02's tasks.test block already declared
    kettleCoroutinesDerivationReport as a tracked input via inputs.file(reportFile), so the test task
    already re-runs when the report changes. The plan's step 2 (\"add inputs.file(...) if not already
    wired\") was a no-op check, not a fix."
  - "Confirmed, not re-derived from scratch, that 65-01's fix already took effect on this exact jar:
    --rerun-tasks on deriveCoroutinesSlice after both 65-01 and 65-02 landed shows skipped=1
    (only Job.invokeOnCompletion$default), down from skipped=5 pre-65-01 -- no divergence between the
    synthetic fixture and the real kotlinx-coroutines-core-jvm 1.8.0 jar, so the plan's own
    divergence-diagnosis branch was never triggered."

patterns-established: []

requirements-completed: []

duration: ~20min
completed: 2026-09-30
---

# Phase 65 Plan 03: Dispatchers Real-JVM Proof Summary

**Proved SC2's `Dispatchers` half end-to-end: real compiled Scala 3 calling `Dispatchers.Default`/`.IO`/`.Main`/`.Unconfined` through derived TASTY executes correctly on a real JVM (both Scala legs), and `javap` confirms the derived `Dispatchers$` module forwards each member via `INVOKESTATIC` to the real static getter, with zero `Dispatchers$.*` derivation skips remaining.**

## Performance

- **Duration:** ~20 min (estimated; Task 1 commit `fad252ec` 16:05:36 CEST, Task 2 commit `92bd5a9b`
  16:07:40 CEST, plus prior derivation/read/investigation time)
- **Started:** ~2026-09-30T13:50:00Z (estimated)
- **Completed:** 2026-09-30T14:07:40Z (Task 2 commit)
- **Tasks:** 2
- **Files modified:** 2 created (1 test, 1 evidence)

## Accomplishments

- Re-derived the `kotlinx-coroutines-core-jvm` slice (`--rerun-tasks`) with both 65-01's mapper fix and
  65-02's module in place: derivation report shows `skipped=1` (only the pre-existing,
  research-disclosed `Job.invokeOnCompletion$default`), zero `Dispatchers$.*` skips, down from `skipped=5`
  before 65-01 landed
- `DispatchersTest.scala`: 4 real-JVM tests -- `Default`/`IO`/`Unconfined` resolve via `toString`,
  `Main` resolves without dispatching (`MissingMainCoroutineDispatcher` on a bare JVM), `Default`/`IO`
  are stable singletons across accesses, and a runtime assertion that the derivation report carries zero
  `Dispatchers$.` + `skipped` lines -- green 4/4 on both Scala legs (LTS 3.3.8, latest 3.9.0)
- `javap -c -p` of the derived `kotlinx/coroutines/Dispatchers$.class` shows all four members
  (`Default()`/`IO()`/`Main()`/`Unconfined()`) each compiling to a single `invokestatic ...
  kotlinx/coroutines/Dispatchers.get<Name>` + `areturn` -- no `getstatic ... INSTANCE` in any of those
  four bodies (that instruction only appears, correctly, in the untouched `shutdown()` instance
  forwarder, never called by any test)
- `javap -p` of the original, unmodified `kotlinx/coroutines/Dispatchers.class` confirms the real ABI
  ground truth: `getDefault()`/`getIO()`/`getMain()`/`getUnconfined()` are all `public static final`
  with no instance twin, matching 65-RESEARCH.md's measured shape exactly
- Module-wide `:kettle-coroutines-runtime:check :kettle-runtime:check` green on both Scala legs,
  `CoroutineTypesTest` (4/4) and `DispatchersTest` (4/4) both zero failures/skips each leg

## Task Commits

Each task was committed atomically:

1. **Task 1: DispatchersTest -- real JVM execution of all four @JvmStatic members and a zero-skip
   derivation assertion** - `fad252ec` (test)
2. **Task 2: Forwarder bytecode evidence and module-wide both-legs run** - `92bd5a9b` (docs)

_No plan-metadata commit yet -- SUMMARY/STATE/ROADMAP bookkeeping commit follows this file's own creation._

## Files Created/Modified

- `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/DispatchersTest.scala` - 4 real-JVM
  tests proving `Dispatchers.Default`/`.IO`/`.Main`/`.Unconfined` execute correctly and the derivation
  report carries zero `Dispatchers$.*` skips
- `.planning/phases/65-kettle-coroutines-runtime-module-real-type-bindings/evidence/65-03-dispatchers-forwarders.txt` -
  javap of the derived `Dispatchers$` module (4x INVOKESTATIC forwarder), javap of the original
  `Dispatchers` class (real ABI ground truth), the current derivation report, the RED reference quoted
  from research, and both-legs test-count evidence

## Decisions Made

- Did not modify `kettle-coroutines-runtime/build.gradle.kts` -- 65-02 already wired
  `inputs.file(reportFile).withPropertyName("kettleCoroutinesDerivationReport")` on `tasks.test`, so the
  plan's step 2 ("add it if not already wired") resolved to a verified no-op, not a change.
- Confirmed rather than re-derived the divergence question the plan's `<objective>` raised: re-running
  `deriveCoroutinesSlice --rerun-tasks` after both 65-01 and 65-02 landed shows the fix took effect
  cleanly on the real jar (zero `Dispatchers$.*` skips) -- no synthetic-fixture-vs-real-jar divergence,
  so the plan's diagnose-and-fix-in-65-01-only branch was never entered.

## Deviations from Plan

None - plan executed exactly as written. Both build-script wiring checks (Task 1 step 2) and the
divergence-diagnosis contingency (`<objective>`'s "if the fix does NOT take effect" clause) were verified
as not applicable rather than triggering any change.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- SC2's `Dispatchers` half is now proven by real scalac + real JVM execution, not typecheck alone,
  matching the `Job`/`CoroutineScope`/`Deferred` half 65-02 already proved.
- `.planning/REQUIREMENTS.md` intentionally NOT touched -- COROUTINES-02 is ticked only by the closing
  plan 65-04, per this plan's own explicit `<success_criteria>` instruction.
- The `CoroutineScope.coroutineContext` `IncompatibleClassChangeError` new finding 65-02 disclosed
  remains open and unaffected by this plan (out of this plan's own scope) -- still needs a scoping
  decision, carried forward for 65-04 to disclose.
- Ready for 65-04 (CLOSING): frozen boundary, blanket gate (429-aware), `65-GATE-EVIDENCE.md`,
  REQUIREMENTS.md bookkeeping for COROUTINES-02.

## Self-Check: PASSED

- `test -f kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/DispatchersTest.scala` -> FOUND
- `test -f .planning/phases/65-kettle-coroutines-runtime-module-real-type-bindings/evidence/65-03-dispatchers-forwarders.txt` -> FOUND
- `git log --oneline --all | grep -q fad252ec` -> FOUND
- `git log --oneline --all | grep -q 92bd5a9b` -> FOUND

---
*Phase: 65-kettle-coroutines-runtime-module-real-type-bindings*
*Completed: 2026-09-30*
