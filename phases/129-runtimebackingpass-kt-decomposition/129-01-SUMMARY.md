---
phase: 129-runtimebackingpass-kt-decomposition
plan: 01
subsystem: testing
tags: [kotlin, junit, runtime-backing, bytecode, asm]

# Dependency graph
requires: []
provides:
  - "A GREEN-first pin for each of the 6 RuntimeBackingPass.run() dispatch branches that no test previously reached through run() (DefaultForward, CtorDefaultForward, OperatorAliasRoot, DirectBoxBridgeRoot, ValueClass, ValueClassErasureBridge)"
  - "A committed per-testcase baseline (129-emitter-baseline.cases) of the whole kettle-tasty-emitter module, pins included, for Plan 02's before/after extraction gate"
affects: [129-runtimebackingpass-kt-decomposition]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "pass integration -- RuntimeBackingPass dispatches a <KIND> sidecar to <Xxx>RuntimeBacking: write a real sidecar + class file(s) to a @TempDir, compute an independent expected result by calling the branch's own XxxRuntimeBacking.apply(...) directly, then assert RuntimeBackingPass.run(tempDir)'s report and on-disk bytes match that independent expectation."

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CtorDefaultForwarderRuntimeBackingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/OperatorAliasRuntimeBackingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/DirectBoxBridgeRuntimeBackingSpecTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBackingSpecTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBackingTest.kt
    - .planning/phases/129-runtimebackingpass-kt-decomposition/129-emitter-baseline.cases

key-decisions:
  - "Three of the six pins (in dev.kettle.emitter) needed an explicit import dev.kettle.emitter.classfile.render for RuntimeBackingSpec.render -- that extension function is declared as a same-package-only 'companion fun' in RuntimeBackingSpecCodec.kt, and dev.kettle.emitter's own RuntimeBackingPassTest.kt already carries that same import for the same reason."
  - "The pins placed directly before an existing companion block only when that companion sits at the literal end of the class (ValueClassRuntimeBackingSpecTest.kt, ValueClassErasureBridgeRuntimeBackingTest.kt); in the two files whose companion sits mid-file (CtorDefaultForwarderRuntimeBackingTest.kt, and the ASM-instruction companion in DefaultForwarderRuntimeBackingTest.kt), the pin went after the last real @Test and before the class's own closing brace instead."

requirements-completed: [DECOMP-01]

duration: 15min
completed: 2026-11-06
---

# Phase 129 Plan 01: RuntimeBackingPass.kt run() dispatch pins Summary

**6 new GREEN-first `RuntimeBackingPass.run()` integration pins (one per previously-unreached dispatch branch) plus a 746-line, zero-FAIL/SKIP per-testcase baseline for `kettle-tasty-emitter`, all on unmodified `src/main` code.**

## Performance

- **Duration:** ~15 min
- **Started:** 2026-11-06T11:28Z (approx, first plan read)
- **Completed:** 2026-11-06T11:41Z
- **Tasks:** 2
- **Files modified:** 7 (6 test files + 1 new baseline file)

## Accomplishments
- Added one `pass integration -- RuntimeBackingPass dispatches a <KIND> sidecar to <Xxx>RuntimeBacking` test per branch for DEFAULT_FORWARD, CTOR_DEFAULT_FORWARD, OPERATOR_ALIAS, DIRECT_BOX_BRIDGE, VALUE_CLASS, and VALUE_CLASS_ERASURE_BRIDGE.
- Every pin computes its own expectation independently (calling the branch's `XxxRuntimeBacking.apply(...)` directly on the pre-`run()` bytes), then asserts `RuntimeBackingPass.run(tempDir)`'s `Report` and the real on-disk bytes match that independent expectation -- a miswire in Plan 02's extraction (wrong `apply` call, dropped write, dropped skipped-reason line) will fail the matching pin.
- Captured and committed a full `:kettle-tasty-emitter:test --rerun` per-testcase baseline (`129-emitter-baseline.cases`, 746 lines) for Plan 02's before/after extraction gate. All 6 new pins appear in it as `PASS`; the file carries zero `FAIL`/`SKIP` lines overall.
- Confirmed via `git diff --stat <plan base> HEAD -- '*/src/main/*'` (empty) and `git diff ... --name-only -- '*/src/*'` (exactly the 6 listed test files, never `RuntimeBackingPassTest.kt`) that `src/main` and the off-limits file were untouched.

## Task Commits

Each task was committed atomically:

1. **Task 1: GREEN-first run() pins for DefaultForward, CtorDefaultForward, OperatorAliasRoot** - `204a5a0d` (test)
2. **Task 2: GREEN-first run() pins for DirectBoxBridgeRoot, ValueClass, ValueClassErasureBridge** - `bd2319df` (test)
3. **Baseline capture** - `32ef115a` (docs)

**Plan metadata:** this SUMMARY's own commit (docs: complete plan)

## Before/After XML Counts

| Test class | Before `tests=` | After `tests=` | failures/errors | Pin testcase count |
|---|---|---|---|---|
| DefaultForwarderRuntimeBackingTest | 10 | 11 | 0/0 | 1 |
| CtorDefaultForwarderRuntimeBackingTest | 4 | 5 | 0/0 | 1 |
| OperatorAliasRuntimeBackingTest | 8 | 9 | 0/0 | 1 |
| DirectBoxBridgeRuntimeBackingSpecTest | 17 | 18 | 0/0 | 1 |
| ValueClassRuntimeBackingSpecTest | 6 | 7 | 0/0 | 1 |
| ValueClassErasureBridgeRuntimeBackingTest | 25 | 26 | 0/0 | 1 |

Before counts were measured by stashing the 3 files of each task, running `--rerun` on the unmodified committed tree, then restoring the stash and re-running.

## Baseline

`.planning/phases/129-runtimebackingpass-kt-decomposition/129-emitter-baseline.cases`: 746 lines, built from `:kettle-tasty-emitter:test --rerun --continue` (`BUILD SUCCESSFUL in 1m 48s`) via `python3 -I .planning/phases/118-classdefmapping-kt-file-split/scripts/cases.py kettle-tasty-emitter | sort`.

- 6 lines match `#pass integration -- RuntimeBackingPass dispatches a .* PASS$` -- all 6 new pins, all `PASS`.
- 0 lines match ` (FAIL|SKIP)$` -- the baseline carries no failing or skipped testcase at all (not merely "none attributable to this plan"; the whole module is clean).

## Files Created/Modified
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt` - added the DEFAULT_FORWARD run() pin
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CtorDefaultForwarderRuntimeBackingTest.kt` - added the CTOR_DEFAULT_FORWARD run() pin
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/OperatorAliasRuntimeBackingTest.kt` - added the OPERATOR_ALIAS run() pin
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/DirectBoxBridgeRuntimeBackingSpecTest.kt` - added the DIRECT_BOX_BRIDGE run() pin
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassRuntimeBackingSpecTest.kt` - added the VALUE_CLASS run() pin
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBackingTest.kt` - added the VALUE_CLASS_ERASURE_BRIDGE run() pin
- `.planning/phases/129-runtimebackingpass-kt-decomposition/129-emitter-baseline.cases` - new pre-extraction per-testcase baseline

## Decisions Made
- Same-package `render`/`sidecarKindTag` extension functions (declared `companion fun RuntimeBackingSpec.render(...)` in `RuntimeBackingSpecCodec.kt`, package `dev.kettle.emitter.classfile`) need an explicit `import dev.kettle.emitter.classfile.render` from the `dev.kettle.emitter` package; the 3 Task 2 files are already in `dev.kettle.emitter.classfile` and needed no such import.
- Pin placement followed the plan's "last @Test, before companion if present" rule literally: in the two files where the companion sits at the true end of the class, the pin goes immediately before it; in the two files where a companion sits mid-file (holding only ASM-opcode/instruction helpers), the pin goes after the last real `@Test`, before the class's closing brace, since that is where "last @Test" actually falls.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Added a missing `render` import to all 3 Task 1 files**
- **Found during:** Task 1 (compile step after adding the pins)
- **Issue:** `RuntimeBackingSpec.render(spec)` is an extension function declared in the same package as `RuntimeBackingSpec` itself (`dev.kettle.emitter.classfile`); the 3 Task 1 files live in `dev.kettle.emitter` and failed to compile with `Unresolved reference 'render'`.
- **Fix:** Added `import dev.kettle.emitter.classfile.render` to each of the 3 files, matching the existing pattern already used by `RuntimeBackingPassTest.kt` in the same package.
- **Files modified:** DefaultForwarderRuntimeBackingTest.kt, CtorDefaultForwarderRuntimeBackingTest.kt, OperatorAliasRuntimeBackingTest.kt
- **Verification:** `./gradlew :kettle-tasty-emitter:test --tests ... --rerun` went from `compileTestKotlin FAILED` to `BUILD SUCCESSFUL`.
- **Committed in:** `204a5a0d` (Task 1 commit)

**2. [Rule 3 - Blocking] Wrapped an over-120-column line in the DIRECT_BOX_BRIDGE pin**
- **Found during:** Task 2 (ktlint before/after comparison)
- **Issue:** The new pin's sidecar-path line (`tempDir.resolve("kettle/sample/Container.direct_box_bridge.${RuntimeBackingSpec.SIDECAR_EXTENSION}")`) exceeded ktlint's 120-column `max-line-length` rule, adding 4 new warnings (`max-line-length`, `chain-method-continuation`, 2x `argument-list-wrapping`) on top of the file's 4 pre-existing warnings.
- **Fix:** Split the assignment across two lines (`val sidecar =` / indented `tempDir.resolve(...)`), matching the project's existing style for long `resolve(...)` calls.
- **Files modified:** DirectBoxBridgeRuntimeBackingSpecTest.kt
- **Verification:** `ktlint` warning count returned to the pre-existing baseline of 4 (all 4 pre-existing, at the original lines shifted by the new imports); the pin still passes.
- **Committed in:** `bd2319df` (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 3 - blocking compile/lint issues, no behavior or scope change)
**Impact on plan:** Both fixes were mechanical (an import, a line wrap) with zero effect on the pins' assertions or on `src/main`. No scope creep.

## Observed, not changed

None -- every one of the 6 branches behaved exactly as its pin expects, on the first GREEN run, with no surprising current behavior to flag for Plan 02.

## Issues Encountered

None beyond the two auto-fixed deviations above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

All 12 `RuntimeBackingPass.run()` dispatch branches now have at least one test reaching them through `run()` itself: the 6 pinned here (DefaultForward, CtorDefaultForward, OperatorAliasRoot, DirectBoxBridgeRoot, ValueClass, ValueClassErasureBridge), plus the 6 already covered before this plan (CaseClass, PlainAccessors, EnumClass, SuspendForward, ValueClassMemberBridgeRoot, ModuleFacade). `129-emitter-baseline.cases` is committed and ready for Plan 02 to diff its own post-extraction run against. No blockers for Plan 02.

---
*Phase: 129-runtimebackingpass-kt-decomposition*
*Completed: 2026-11-06*

## Self-Check: PASSED

- Commits `204a5a0d`, `bd2319df`, `32ef115a` all found in `git log --oneline --all`.
- All 6 modified test files and the new `129-emitter-baseline.cases` file found on disk.
